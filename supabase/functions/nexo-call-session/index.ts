import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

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
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const payload = await response.json();
  if (!response.ok || payload?.success === false) {
    throw new Error("Calling service could not complete the request.");
  }
  return payload;
}

async function addProviderParticipant(
  meetingId: string,
  userId: string,
  displayName: string,
  presetName: string,
) {
  const accountId = env("CLOUDFLARE_ACCOUNT_ID");
  const appId = env("CLOUDFLARE_REALTIMEKIT_APP_ID");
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

      const { data: conversation, error: conversationError } = await admin
        .from("conversations")
        .select("id, conversation_type, title")
        .eq("id", conversationId)
        .maybeSingle();
      if (conversationError || !conversation) return json({ error: "Conversation not found." }, 404);

      const { data: members, error: membersError } = await admin
        .from("conversation_members")
        .select("user_id")
        .eq("conversation_id", conversationId)
        .is("left_at", null);
      if (membersError) throw membersError;
      const memberIds = [...new Set((members ?? []).map((row: { user_id: string }) => row.user_id))];
      if (!memberIds.includes(userId)) return json({ error: "You are not an active member of this conversation." }, 403);
      if (memberIds.length < 2 || memberIds.length > 30) return json({ error: "This conversation cannot start a call right now." }, 400);

      if (conversation.conversation_type === "direct") {
        const peerId = memberIds.find((id) => id !== userId);
        if (!peerId) return json({ error: "Call participant unavailable." }, 400);

        // One-to-one calls are limited to established friends. Accepted
        // message requests alone do not grant permission to call.
        const { data: friendship } = await admin.from("friendships")
          .select("id")
          .or(`and(user_one_id.eq.${userId},user_two_id.eq.${peerId}),and(user_one_id.eq.${peerId},user_two_id.eq.${userId})`)
          .limit(1);
        if (!friendship?.length) return json({ error: "One-to-one calls are available between friends only." }, 403);

        const { data: blocks } = await admin.from("user_blocks")
          .select("blocker_id, blocked_id")
          .or(`and(blocker_id.eq.${userId},blocked_id.eq.${peerId}),and(blocker_id.eq.${peerId},blocked_id.eq.${userId})`);
        if (blocks?.length) return json({ error: "This conversation is unavailable for calls." }, 403);

        const { data: restrictions } = await admin.from("user_restrictions")
          .select("restrictor_id, restricted_id")
          .or(`and(restrictor_id.eq.${userId},restricted_id.eq.${peerId}),and(restrictor_id.eq.${peerId},restricted_id.eq.${userId})`);
        if (restrictions?.length) return json({ error: "Calls are unavailable in this conversation." }, 403);

        const { data: pendingRequests } = await admin.from("message_requests")
          .select("id")
          .eq("conversation_id", conversationId)
          .in("status", ["pending", "declined"])
          .limit(1);
        if (pendingRequests?.length) return json({ error: "Accept the message request before calling." }, 403);
      }

      const { count: recentCalls } = await admin.from("call_sessions")
        .select("id", { count: "exact", head: true })
        .eq("initiated_by", userId)
        .gte("created_at", new Date(Date.now() - 60_000).toISOString());
      if ((recentCalls ?? 0) >= 5) return json({ error: "Please wait before starting another call." }, 429);

      const { data: profile } = await admin.from("profiles")
        .select("first_name, last_name, account_status")
        .eq("id", userId)
        .maybeSingle();
      if (!profile || profile.account_status !== "active") return json({ error: "This account cannot start calls." }, 403);
      const displayName = [profile.first_name, profile.last_name].filter(Boolean).join(" ").slice(0, 80) || "NEXO member";

      const accountId = env("CLOUDFLARE_ACCOUNT_ID");
      const appId = env("CLOUDFLARE_REALTIMEKIT_APP_ID");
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
      if (insertCallError) throw insertCallError;

      const participantRows = memberIds.map((memberId) => ({
        call_id: call.id,
        user_id: memberId,
        status: memberId === userId ? "joined" : "invited",
        joined_at: memberId === userId ? new Date().toISOString() : null,
      }));
      const { error: insertParticipantsError } = await admin.from("call_participants").insert(participantRows);
      if (insertParticipantsError) {
        await admin.from("call_sessions").delete().eq("id", call.id);
        throw insertParticipantsError;
      }

      try {
        const authToken = await addProviderParticipant(meetingId, userId, displayName, "group_call_host");
        const { error: activateCallError } = await admin.from("call_sessions")
          .update({ status: "active", started_at: new Date().toISOString() })
          .eq("id", call.id);
        if (activateCallError) throw activateCallError;

        // Queue a short-lived push for each invited member. The normal NEXO
        // worker applies the recipient's calls preference and mute/quiet-hour rules.
        for (const recipientId of memberIds.filter((id) => id !== userId)) {
          const { error: enqueueError } = await admin.rpc(
            "nexo_push_enqueue_to_active_devices",
            {
              p_recipient_id: recipientId,
              p_notification_type: "incoming_call",
              p_title: "Incoming NEXO call",
              p_body: callType === "video" ? "Incoming video call" : "Incoming audio call",
              p_payload: {
                event_id: call.id,
                event_type: "incoming_call",
                conversation_id: conversationId,
              },
            },
          );
          if (enqueueError) {
            console.warn("Incoming call notification could not be queued.");
          }
        }

        return json({ call_id: call.id, call_type: callType, auth_token: authToken });
      } catch (error) {
        await admin.from("call_sessions").update({ status: "cancelled", ended_at: new Date().toISOString() }).eq("id", call.id);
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
      .select("id, provider_meeting_id, call_type, status, created_at, initiated_by")
      .eq("id", callId)
      .maybeSingle();
    if (callError || !call) return json({ error: "Call not found." }, 404);

    if (action === "join") {
      if (participant.status !== "invited" && participant.status !== "joined") {
        return json({ error: "This call invitation is no longer available." }, 409);
      }
      if (!["ringing", "active"].includes(call.status)) return json({ error: "This call has ended." }, 409);
      if (participant.status === "invited" && Date.now() - new Date(call.created_at).getTime() > 90_000) {
        const now = new Date().toISOString();
        await admin.from("call_participants")
          .update({ status: "missed", left_at: now })
          .eq("id", participant.id)
          .eq("status", "invited");
        const { count: otherJoined } = await admin.from("call_participants")
          .select("id", { count: "exact", head: true })
          .eq("call_id", callId)
          .not("joined_at", "is", null)
          .neq("user_id", call.initiated_by);
        if ((otherJoined ?? 0) === 0) {
          await admin.from("call_participants")
            .update({ status: "missed", left_at: now })
            .eq("call_id", callId)
            .eq("status", "invited");
          await admin.from("call_sessions")
            .update({ status: "missed", ended_at: now })
            .eq("id", callId)
            .in("status", ["ringing", "active"]);
        }
        return json({ error: "This call invitation has expired." }, 410);
      }
      const { data: profile } = await admin.from("profiles")
        .select("first_name, last_name, account_status")
        .eq("id", userId)
        .maybeSingle();
      if (!profile || profile.account_status !== "active") return json({ error: "This account cannot join calls." }, 403);
      const displayName = [profile.first_name, profile.last_name].filter(Boolean).join(" ").slice(0, 80) || "NEXO member";
      const authToken = await addProviderParticipant(
        call.provider_meeting_id,
        userId,
        displayName,
        "group_call_guest",
      );
      await admin.from("call_participants")
        .update({ status: "joined", joined_at: new Date().toISOString(), left_at: null })
        .eq("id", participant.id);
      await admin.from("call_sessions")
        .update({ status: "active", started_at: call.status === "active" ? undefined : new Date().toISOString() })
        .eq("id", callId);
      return json({ call_id: callId, call_type: call.call_type, auth_token: authToken });
    }

    if (action === "decline") {
      if (participant.status !== "invited") return json({ error: "This invitation is no longer pending." }, 409);
      if (!["ringing", "active"].includes(call.status)) {
        return json({ error: "This call has already ended." }, 409);
      }
      const now = new Date().toISOString();
      const { error: declineError } = await admin.from("call_participants")
        .update({ status: "declined", left_at: now })
        .eq("id", participant.id)
        .eq("status", "invited");
      if (declineError) throw declineError;
      const { count: remaining } = await admin.from("call_participants")
        .select("id", { count: "exact", head: true })
        .eq("call_id", callId)
        .eq("status", "invited");
      const { count: otherJoined } = await admin.from("call_participants")
        .select("id", { count: "exact", head: true })
        .eq("call_id", callId)
        .not("joined_at", "is", null)
        .neq("user_id", call.initiated_by);
      if ((remaining ?? 0) === 0 && (otherJoined ?? 0) === 0) {
        await admin.from("call_sessions")
          .update({ status: "declined", ended_at: now })
          .eq("id", callId)
          .in("status", ["ringing", "active"]);
      }
      return json({ success: true });
    }

    if (action === "cancel") {
      if (call.initiated_by !== userId) {
        return json({ error: "Only the caller can cancel this call." }, 403);
      }
      if (["ended", "cancelled", "declined", "missed"].includes(call.status)) {
        return json({ success: true });
      }
      const { count: otherJoined } = await admin.from("call_participants")
        .select("id", { count: "exact", head: true })
        .eq("call_id", callId)
        .not("joined_at", "is", null)
        .neq("user_id", call.initiated_by);
      if ((otherJoined ?? 0) > 0) {
        return json({ error: "Someone has already joined. End the call instead." }, 409);
      }
      const now = new Date().toISOString();
      const { error: cancelError } = await admin.from("call_sessions")
        .update({ status: "cancelled", ended_at: now, ended_by: userId })
        .eq("id", callId)
        .in("status", ["ringing", "active"]);
      if (cancelError) throw cancelError;
      await admin.from("call_participants")
        .update({ status: "missed", left_at: now })
        .eq("call_id", callId)
        .eq("status", "invited");
      await admin.from("call_participants")
        .update({ status: "left", left_at: now })
        .eq("call_id", callId)
        .eq("user_id", userId)
        .eq("status", "joined");
      try {
        const accountId = env("CLOUDFLARE_ACCOUNT_ID");
        const appId = env("CLOUDFLARE_REALTIMEKIT_APP_ID");
        await cloudflareRequest(
          `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
          "PATCH",
          { status: "INACTIVE" },
        );
      } catch (_) {
        console.warn("Call cancellation completed; provider cleanup will be retried by call lifecycle handling.");
      }
      return json({ success: true });
    }

    if (action === "end") {
      if (["ended", "cancelled", "declined", "missed"].includes(call.status)) {
        return json({ success: true });
      }
      const now = new Date().toISOString();
      if (call.initiated_by === userId) {
        const { count: otherJoined } = await admin.from("call_participants")
          .select("id", { count: "exact", head: true })
          .eq("call_id", callId)
          .not("joined_at", "is", null)
          .neq("user_id", call.initiated_by);
        const terminalStatus = (otherJoined ?? 0) === 0 ? "cancelled" : "ended";
        const { error: endError } = await admin.from("call_sessions")
          .update({ status: terminalStatus, ended_at: now, ended_by: userId })
          .eq("id", callId)
          .in("status", ["ringing", "active"]);
        if (endError) throw endError;
        await admin.from("call_participants")
          .update({ status: terminalStatus === "cancelled" ? "missed" : "left", left_at: now })
          .eq("call_id", callId)
          .in("status", ["invited", "joined"]);
        const accountId = env("CLOUDFLARE_ACCOUNT_ID");
        const appId = env("CLOUDFLARE_REALTIMEKIT_APP_ID");
        try {
          await cloudflareRequest(
            `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
            "PATCH",
            { status: "INACTIVE" },
          );
        } catch (_) {
          console.warn("Call state ended; provider meeting cleanup did not complete.");
        }
      } else {
        const { data: leaveResult, error: leaveError } = await admin.rpc(
          "nexo_call_participant_leave",
          { p_call_id: callId, p_user_id: userId },
        );
        if (leaveError) throw leaveError;
        if (!leaveResult?.success) {
          return json({ error: "This call is no longer active." }, 409);
        }
        if (leaveResult.call_status === "ended") {
          try {
            const accountId = env("CLOUDFLARE_ACCOUNT_ID");
            const appId = env("CLOUDFLARE_REALTIMEKIT_APP_ID");
            await cloudflareRequest(
              `/accounts/${accountId}/realtime/kit/${appId}/meetings/${call.provider_meeting_id}`,
              "PATCH",
              { status: "INACTIVE" },
            );
          } catch (_) {
            console.warn("Last participant left; provider meeting cleanup did not complete.");
          }
        }
      }
      return json({ success: true });
    }

    return json({ error: "Unsupported call action." }, 400);
  } catch (error) {
    console.error("nexo-call-session failed:", error);
    const message = error instanceof Error ? error.message : "";
    if (message.includes("Missing server configuration")) {
      return json({ error: "Calling is not configured yet. Please try again later." }, 503);
    }
    return json({ error: "Unable to process this call. Please try again." }, 500);
  }
});
