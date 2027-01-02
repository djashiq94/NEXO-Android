import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { getActiveSessionFailure, getMfaGateFailure } from "./security.ts";

const CLOUDFLARE_ACCOUNT_ID = "1861fb32a640006ee72b42dbcdbcc35a";
const CLOUDFLARE_REALTIMEKIT_APP_ID = "29abb298-410e-4765-b9f9-04d9dc7ca92a";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: corsHeaders });

const env = (name: string) => {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing server configuration: ${name}`);
  return value;
};

async function cloudflareRequest(path: string, method: string, body?: unknown) {
  const response = await fetch(`https://api.cloudflare.com/client/v4${path}`, {
    method,
    headers: {
      Authorization: `Bearer ${env("CLOUDFLARE_API_TOKEN")}`,
      "Content-Type": "application/json",
    },
    signal: AbortSignal.timeout(10000),
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const payload = await response.json();
  if (!response.ok || payload?.success === false) {
    throw new Error("Calling service could not complete the request.");
  }
  return payload;
}

async function deactivateProviderMeeting(meetingId: string): Promise<void> {
  const accountId = CLOUDFLARE_ACCOUNT_ID;
  const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
  await cloudflareRequest(
    `/accounts/${accountId}/realtime/kit/${appId}/meetings/${meetingId}`,
    "PATCH",
    { status: "INACTIVE" },
  );
}

async function addProviderParticipant(
  meetingId: string,
  userId: string,
  displayName: string,
  presetName: string,
) {
  const accountId = CLOUDFLARE_ACCOUNT_ID;
  const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
  const result = await cloudflareRequest(
    `/accounts/${accountId}/realtime/kit/${appId}/meetings/${meetingId}/participants`,
    "POST",
    {
      name: displayName,
      preset_name: presetName,
      custom_participant_id: userId,
      token: { expires_on: new Date(Date.now() + 60 * 60 * 1000).toISOString() },
    },
  );
  const token = result?.data?.authToken ?? result?.data?.token;
  if (typeof token !== "string" || !token) {
    throw new Error("Calling service did not return a participant token.");
  }
  return token;
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);

  try {
    const authorization = request.headers.get("Authorization");
    if (!authorization?.startsWith("Bearer ")) return json({ error: "Sign in to continue." }, 401);

    const supabaseUrl = env("SUPABASE_URL");
    const anonKey = env("SUPABASE_ANON_KEY");
    const serviceKey = env("SUPABASE_SERVICE_ROLE_KEY");
    const authClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await authClient.auth.getUser();
    if (authError || !authData.user) return json({ error: "Your session has expired. Sign in again." }, 401);

    // This function uses a service-role client for call lifecycle operations, so
    // enforce the user's opted-in MFA requirement before crossing that boundary.
    const { data: assurance, error: assuranceError } =
      await authClient.auth.mfa.getAuthenticatorAssuranceLevel();
    const mfaFailure = getMfaGateFailure(
      assuranceError,
      assurance?.nextLevel,
      assurance?.currentLevel,
    );
    if (mfaFailure) {
      return json({ error: mfaFailure.message, code: mfaFailure.code }, mfaFailure.status);
    }

    // Confirm that this JWT's session still exists. Supabase access JWTs can
    // remain cryptographically valid until expiry after a session is revoked.
    const { error: activeSessionError } = await authClient.rpc(
      "nexo_auth_sessions_get_my",
      { p_limit: 1, p_offset: 0 },
    );
    const sessionFailure = getActiveSessionFailure(activeSessionError);
    if (sessionFailure) {
      return json({ error: sessionFailure.message, code: sessionFailure.code }, sessionFailure.status);
    }

    const user = authData.user;
    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const body = await request.json().catch(() => ({}));
    const action = String(body.action ?? "");
    const userId = user.id;

    if (action === "start") {
      const conversationId = String(body.conversation_id ?? "");
      const callType = String(body.call_type ?? "");
      if (!conversationId || !["audio", "video"].includes(callType)) {
        return json({ error: "Choose a valid conversation and call type." }, 400);
      }
      const [
        { data: conversation, error: conversationError },
        { data: members, error: membersError },
      ] = await Promise.all([
        admin.from("conversations")
          .select("id, conversation_type, title")
          .eq("id", conversationId)
          .maybeSingle(),
        admin.from("conversation_members")
          .select("user_id")
          .eq("conversation_id", conversationId)
          .is("left_at", null),
      ]);
            if (conversationError || !conversation) return json({ error: "Conversation not found." }, 404);
      if (membersError) throw membersError;
      const memberIds = [...new Set((members ?? []).map((row: { user_id: string }) => row.user_id))];
      if (!memberIds.includes(userId)) return json({ error: "You are not an active member of this conversation." }, 403);
      if (memberIds.length < 2 || memberIds.length > 30) return json({ error: "This conversation cannot start a call right now." }, 400);

      if (conversation.conversation_type === "direct") {
        const peerId = memberIds.find((id) => id !== userId);
        if (!peerId) return json({ error: "Call participant unavailable." }, 400);

        // One-to-one calls are limited to established friends. Accepted
        // message requests alone do not grant permission to call.
        const [
          { data: friendship },
          { data: blocks },
          { data: restrictions },
          { data: pendingRequests },
          { data: peerCallRows },
        ] = await Promise.all([
          admin.from("friendships")
            .select("id")
            .or(`and(user_one_id.eq.${userId},user_two_id.eq.${peerId}),and(user_one_id.eq.${peerId},user_two_id.eq.${userId})`)
            .limit(1),
          admin.from("user_blocks")
            .select("blocker_id, blocked_id")
            .or(`and(blocker_id.eq.${userId},blocked_id.eq.${peerId}),and(blocker_id.eq.${peerId},blocked_id.eq.${userId})`),
          admin.from("user_restrictions")
            .select("restrictor_id, restricted_id")
            .or(`and(restrictor_id.eq.${userId},restricted_id.eq.${peerId}),and(restrictor_id.eq.${peerId},restricted_id.eq.${userId})`),
          admin.from("message_requests")
            .select("id")
            .eq("conversation_id", conversationId)
            .in("status", ["pending", "declined"])
            .limit(1),
          admin.from("call_participants")
            .select("status, call_sessions!inner(id, conversation_id, status, created_at, ended_at)")
            .eq("user_id", peerId)
            .in("status", ["joined", "invited"])
            .limit(20),
        ]);
        if (!friendship?.length) return json({ error: "One-to-one calls are available between friends only." }, 403);
        if (blocks?.length) return json({ error: "This conversation is unavailable for calls." }, 403);
        if (restrictions?.length) return json({ error: "Calls are unavailable in this conversation." }, 403);
        if (pendingRequests?.length) return json({ error: "Accept the message request before calling." }, 403);

        const nowMs = Date.now();
        const isPeerInAnotherCall = (peerCallRows ?? []).some((row: {
          status?: string;
          call_sessions?: {
            conversation_id?: string;
            status?: string;
            created_at?: string;
            ended_at?: string | null;
          } | Array<{
            conversation_id?: string;
            status?: string;
            created_at?: string;
            ended_at?: string | null;
          }>;
        }) => {
          const session = Array.isArray(row.call_sessions)
            ? row.call_sessions[0]
            : row.call_sessions;
          if (!session || session.ended_at != null) return false;
          if (session.conversation_id === conversationId) return false;
          const createdMs = Date.parse(String(session.created_at ?? ""));
          if (!Number.isFinite(createdMs)) return false;
          const ageMs = nowMs - createdMs;
          if (session.status === "active" && row.status === "joined" && ageMs <= 2 * 60 * 60 * 1000) {
            return true;
          }
          if ((session.status === "ringing" || session.status === "active") && ageMs <= 90_000) {
            return true;
          }
          return false;
        });
        if (isPeerInAnotherCall) {
          return json({
            success: false,
            error: "In another call",
            error_code: "in_another_call",
          });
        }
      }
      const [
        { count: recentCalls },
        { data: profile },
      ] = await Promise.all([
        admin.from("call_sessions")
          .select("id", { count: "exact", head: true })
          .eq("initiated_by", userId)
          .gte("created_at", new Date(Date.now() - 60_000).toISOString()),
        admin.from("profiles")
          .select("first_name, last_name, account_status")
          .eq("id", userId)
          .maybeSingle(),
      ]);
      if ((recentCalls ?? 0) >= 5) return json({ error: "Please wait before starting another call." }, 429);
      if (!profile || profile.account_status !== "active") return json({ error: "This account cannot start calls." }, 403);
      const displayName = [profile.first_name, profile.last_name].filter(Boolean).join(" ").slice(0, 80) || "NEXO member";

      const accountId = CLOUDFLARE_ACCOUNT_ID;
      const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
      const meetingResult = await cloudflareRequest(
        `/accounts/${accountId}/realtime/kit/${appId}/meetings`,
        "POST",
        {
          title: conversation.conversation_type === "direct" ? "NEXO call" : (conversation.title || "NEXO group call"),
          persist_chat: false,
          record_on_start: false,
          live_stream_on_start: false,
          transcribe_on_end: false,
          summarize_on_end: false,
        },
      );
      const meetingId = meetingResult?.data?.id;
      if (typeof meetingId !== "string" || !meetingId) throw new Error("Calling service did not create a meeting.");

      const { data: call, error: insertCallError } = await admin.from("call_sessions")
        .insert({
          conversation_id: conversationId,
          provider_meeting_id: meetingId,
          call_type: callType,
          initiated_by: userId,
          status: "ringing",
        })
        .select("id")
        .single();
      if (insertCallError) {
        try {
          await deactivateProviderMeeting(meetingId);
        } catch (_) {
          console.warn("[nexo-call-session] provider cleanup failed after call-session insert failure.");
        }
        throw insertCallError;
      }

      const participantRows = memberIds.map((memberId) => ({
        call_id: call.id,
        user_id: memberId,
        status: memberId === userId ? "joined" : "invited",
        joined_at: memberId === userId ? new Date().toISOString() : null,
      }));
      const { error: insertParticipantsError } = await admin.from("call_participants").insert(participantRows);
      if (insertParticipantsError) {
        await admin.from("call_sessions").delete().eq("id", call.id);
        try {
          await deactivateProviderMeeting(meetingId);
        } catch (_) {
          console.warn("[nexo-call-session] provider cleanup failed after participant insert failure.");
        }
        throw insertParticipantsError;
      }

      try {
        const authToken = await addProviderParticipant(meetingId, userId, displayName, "group_call_host");

        // Record the call invitation in the in-app notification feed as well as
        // the push queue. This keeps Notifications and the OS notification path
        // consistent; the shared recorder handles deduplication and blocking.
        const callTitle = "Incoming NEXO call";
        const callBody = callType === "video" ? "Incoming video call" : "Incoming audio call";
        const notificationResults = await Promise.all(memberIds
          .filter((id) => id !== userId)
          .map(async (recipientId) => {
            const { data: preferences } = await admin
              .from("notification_preferences")
              .select("calls_enabled")
              .eq("user_id", recipientId)
              .maybeSingle();
            if (preferences?.calls_enabled === false) {
              return { error: null };
            }

            const { data: notificationId, error: notificationError } = await admin.rpc(
              "nexo_notifications_record",
              {
                p_recipient_id: recipientId,
                p_actor_id: userId,
                p_notification_type: "incoming_call",
                p_category: "calls",
                p_priority: 2,
                p_title: callTitle,
                p_body: callBody,
                p_target_type: "conversation",
                p_target_id: conversationId,
                p_group_key: `incoming_call:${call.id}:${recipientId}`,
              },
            );
            if (notificationError || !notificationId) {
              return { error: notificationError ?? new Error("Notification was not recorded.") };
            }
            const { error: pushError } = await admin.rpc(
              "nexo_push_enqueue_to_active_devices",
              {
                p_recipient_id: recipientId,
                p_notification_type: "incoming_call",
                p_title: callTitle,
                p_body: callBody,
                p_payload: {
                  event_id: call.id,
                  event_type: "incoming_call",
                  conversation_id: conversationId,
                  target_type: "conversation",
                  target_id: conversationId,
                  call_id: call.id,
                  call_type: callType,
                },
              },
            );
            return { error: pushError };
          }));
        if (notificationResults.some((result) => result.error)) {
          console.warn("[nexo-call-session] one or more incoming call notifications could not be recorded or queued.");
        }

        return json({ success: true, call_id: call.id, call_type: callType, auth_token: authToken });
      } catch (error) {
        await admin.from("call_sessions").update({ status: "cancelled", ended_at: new Date().toISOString(), ended_reason: "error" }).eq("id", call.id);
        await admin.from("call_participants").update({ status: "missed", left_at: new Date().toISOString() }).eq("call_id", call.id);
        throw error;
      }
    }

    const callId = String(body.call_id ?? "");
    if (!callId) return json({ error: "Call not found." }, 400);
    const { data: participant } = await admin.from("call_participants")
      .select("id, status, call_id")
      .eq("call_id", callId)
      .eq("user_id", userId)
      .maybeSingle();
    if (!participant) return json({ error: "You are not invited to this call." }, 403);

    const { data: call, error: callError } = await admin.from("call_sessions")
      .select("id, provider_meeting_id, call_type, status, created_at, initiated_by, callee_ringing_at, ended_at")
      .eq("id", callId)
      .maybeSingle();
    if (callError || !call) return json({ error: "Call not found." }, 404);

    if (action === "ack_ringing") {
      if (call.initiated_by === userId) {
        return json({ error: "Caller cannot acknowledge ringing." }, 403);
      }
      if (!["ringing", "active"].includes(call.status) || call.ended_at != null) {
        return json({ error: "This call is no longer active." }, 409);
      }
      if (Date.now() - Date.parse(call.created_at) > 90_000) {
        return json({ error: "This call invitation has expired." }, 410);
      }
      const ringingAt = call.callee_ringing_at ?? new Date().toISOString();
      if (!call.callee_ringing_at) {
        await admin
          .from("call_sessions")
          .update({ callee_ringing_at: ringingAt })
          .eq("id", callId)
          .is("callee_ringing_at", null);
      }
      return json({ success: true, call_id: callId });
    }

    if (action === "join") {
      const { data: profile } = await admin.from("profiles")
        .select("first_name, last_name, account_status")
        .eq("id", userId)
        .maybeSingle();
      if (!profile || profile.account_status !== "active") {
        return json({ error: "This account cannot join calls." }, 403);
      }
      const displayName = [profile.first_name, profile.last_name].filter(Boolean).join(" ").slice(0, 80) || "NEXO member";

      // Claim the invitation atomically before issuing a provider token. This
      // serializes acceptance against decline/cancel/end and centralizes expiry.
      const { data: transition, error: transitionError } = await admin.rpc(
        "nexo_call_transition_v2",
        { p_call_id: callId, p_user_id: userId, p_action: "join", p_reason: null },
      );
      if (transitionError) throw transitionError;
      if (!transition?.success) {
        const expired = transition?.error === "invitation_expired";
        return json(
          { error: expired ? "This call invitation has expired." : "This call is no longer available." },
          expired ? 410 : 409,
        );
      }

      try {
        const authToken = await addProviderParticipant(
          call.provider_meeting_id,
          userId,
          displayName,
          "group_call_guest",
        );
        return json({ success: true, call_id: callId, call_type: call.call_type, auth_token: authToken });
      } catch (error) {
        // Roll back only a newly claimed join. A repeated join must not leave
        // a participant who was already connected before this request.
        if (!transition.already_joined) {
          const { error: rollbackError } = await admin.rpc(
            "nexo_call_transition_v2",
            { p_call_id: callId, p_user_id: userId, p_action: "end", p_reason: "error" },
          );
          if (rollbackError) console.warn("Could not roll back a failed provider join.");
        }
        throw error;
      }
    }

    const reasonArg = typeof body.reason === "string" && body.reason.trim().length > 0
      ? body.reason.trim()
      : null;

    if (action === "decline") {
      const { data: transition, error: transitionError } = await admin.rpc(
        "nexo_call_transition_v2",
        { p_call_id: callId, p_user_id: userId, p_action: "decline", p_reason: reasonArg },
      );
      if (transitionError) throw transitionError;
      if (!transition?.success) return json({ error: "This invitation is no longer available." }, 409);
      if (transition.provider_cleanup) {
        try {
          const accountId = CLOUDFLARE_ACCOUNT_ID;
          const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
          await cloudflareRequest(
            `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
            "PATCH",
            { status: "INACTIVE" },
          );
        } catch (_) {
          console.warn("Declined call provider cleanup did not complete.");
        }
      }
      return json({ success: true });
    }

    if (action === "cancel") {
      const { data: transition, error: transitionError } = await admin.rpc(
        "nexo_call_transition_v2",
        { p_call_id: callId, p_user_id: userId, p_action: "cancel", p_reason: reasonArg },
      );
      if (transitionError) throw transitionError;
      if (!transition?.success) {
        const status = transition?.error === "caller_only" ? 403 : 409;
        const message = transition?.error === "caller_only"
          ? "Only the caller can cancel this call."
          : "Someone has already joined, or this call is no longer available. End the call instead.";
        return json({ error: message }, status);
      }
      if (transition.provider_cleanup) {
        try {
          const accountId = CLOUDFLARE_ACCOUNT_ID;
          const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
          await cloudflareRequest(
            `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
            "PATCH",
            { status: "INACTIVE" },
          );
        } catch (_) {
          console.warn("Call cancellation completed; provider cleanup did not complete.");
        }
      }
      return json({ success: true });
    }

    if (action === "end") {
      const { data: transition, error: transitionError } = await admin.rpc(
        "nexo_call_transition_v2",
        { p_call_id: callId, p_user_id: userId, p_action: "end", p_reason: reasonArg },
      );
      if (transitionError) throw transitionError;
      if (!transition?.success) {
        return json({ error: "This call is no longer active." }, 409);
      }
      if (transition.provider_cleanup) {
        try {
          const accountId = CLOUDFLARE_ACCOUNT_ID;
          const appId = CLOUDFLARE_REALTIMEKIT_APP_ID;
          await cloudflareRequest(
            `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
            "PATCH",
            { status: "INACTIVE" },
          );
        } catch (_) {
          console.warn("Call state ended; provider meeting cleanup did not complete.");
        }
      }
      return json({ success: true });
    }

    return json({ error: "Unsupported call action." }, 400);
  } catch (error) {
    console.error(
      "nexo-call-session failed",
      error instanceof Error ? error.name : "unknown",
    );
    const message = error instanceof Error ? error.message : "";
    if (message.includes("Missing server configuration")) {
      return json({ error: "Calling is not configured yet. Please try again later." }, 503);
    }
    return json({ error: "Unable to process this call. Please try again." }, 500);
  }
});
