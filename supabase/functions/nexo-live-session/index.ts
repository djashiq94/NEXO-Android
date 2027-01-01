import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";
import { getActiveSessionFailure, getMfaGateFailure } from "./security.ts";

const CLOUDFLARE_ACCOUNT_ID = "1861fb32a640006ee72b42dbcdbcc35a";
const CLOUDFLARE_REALTIMEKIT_APP_ID = "29abb298-410e-4765-b9f9-04d9dc7ca92a";
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: corsHeaders });

class PublicHttpError extends Error {
  readonly status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

const env = (name: string) => {
  const value = Deno.env.get(name);
  if (!value) {
    console.error(`nexo-live-session missing required env var: ${name}`);
    throw new PublicHttpError("Live video service is temporarily unavailable.", 503);
  }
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
  const payload = await response.json().catch(() => ({}));
  if (!response.ok || payload?.success === false) {
    console.error("nexo-live-session Cloudflare request failed:", response.status);
    throw new PublicHttpError("Live streaming service could not complete the request.", 502);
  }
  return payload;
}

async function deactivateProviderMeeting(meetingId: string): Promise<void> {
  await cloudflareRequest(
    `/accounts/${CLOUDFLARE_ACCOUNT_ID}/realtime/kit/${CLOUDFLARE_REALTIMEKIT_APP_ID}/meetings/${meetingId}`,
    "PATCH",
    { status: "INACTIVE" },
  );
}

async function addLivestreamParticipant(
  meetingId: string,
  userId: string,
  displayName: string,
  presetName: "livestream_host" | "livestream_viewer",
) {
  const result = await cloudflareRequest(
    `/accounts/${CLOUDFLARE_ACCOUNT_ID}/realtime/kit/${CLOUDFLARE_REALTIMEKIT_APP_ID}/meetings/${meetingId}/participants`,
    "POST",
    {
      name: displayName,
      preset_name: presetName,
      custom_participant_id: userId,
      token: { expires_on: new Date(Date.now() + 2 * 60 * 60 * 1000).toISOString() },
    },
  );
  const token = result?.data?.authToken ?? result?.data?.token;
  if (typeof token !== "string" || !token) {
    throw new PublicHttpError("Live streaming service did not return a participant token.", 502);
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
    if (authError || !authData.user) {
      return json({ error: "Your session has expired. Sign in again." }, 401);
    }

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

    const { error: activeSessionError } = await authClient.rpc(
      "nexo_auth_sessions_get_my",
      { p_limit: 1, p_offset: 0 },
    );
    const sessionFailure = getActiveSessionFailure(activeSessionError);
    if (sessionFailure) {
      return json({ error: sessionFailure.message, code: sessionFailure.code }, sessionFailure.status);
    }

    const userId = authData.user.id;
    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const [{ data: profile, error: profileError }, { data: privacy, error: privacyError }] =
      await Promise.all([
        admin
          .from("profiles")
          .select("first_name, last_name, username, account_status")
          .eq("id", userId)
          .maybeSingle(),
        admin
          .from("profile_privacy")
          .select("allow_name_discovery")
          .eq("user_id", userId)
          .maybeSingle(),
      ]);

    if (profileError || privacyError) {
      return json({ error: "Unable to verify your profile right now. Please try again." }, 503);
    }
    if (!profile || profile.account_status !== "active") {
      return json({ error: "Active profile required for Live video." }, 403);
    }
    const allowFullName = privacy?.allow_name_discovery !== false;
    const fullName = [profile.first_name, profile.last_name].filter(Boolean).join(" ").trim();
    const handleFallback =
      typeof profile.username === "string" && profile.username.trim()
        ? `@${profile.username.trim()}`
        : "NEXO member";
    const displayName = (allowFullName && fullName ? fullName : handleFallback).slice(0, 80);

    const body = await request.json().catch(() => ({}));
    const action = String(body.action ?? "").trim().toLowerCase();

    if (action === "start") {
      const title = String(body.title ?? "").trim();
      const description = String(body.description ?? "").trim();
      const visibility = String(body.visibility ?? "friends").trim().toLowerCase();

      if (title.length < 2 || title.length > 120) {
        return json({ error: "Live title must be between 2 and 120 characters." }, 400);
      }
      if (description.length > 500) {
        return json({ error: "Live description must be 500 characters or fewer." }, 400);
      }
      if (visibility !== "public" && visibility !== "friends") {
        return json({ error: "Choose Public or Friends visibility." }, 400);
      }

      const { count: recentStreams, error: rateError } = await admin
        .from("live_streams")
        .select("id", { count: "exact", head: true })
        .eq("host_user_id", userId)
        .gte("created_at", new Date(Date.now() - 60_000).toISOString());

      if (rateError) {
        return json({ error: "Unable to start Live video right now. Please try again." }, 503);
      }
      if ((recentStreams ?? 0) >= 3) {
        return json({ error: "Please wait a moment before starting another Live stream." }, 429);
      }

      const { data: activeOwned, error: activeError } = await admin
        .from("live_streams")
        .select("id, provider_meeting_id")
        .eq("host_user_id", userId)
        .eq("status", "live");

      if (activeError) {
        return json({ error: "Unable to start Live video right now. Please try again." }, 503);
      }

      for (const stale of activeOwned ?? []) {
        const { error: staleEndError } = await admin
          .from("live_streams")
          .update({ status: "ended", ended_at: new Date().toISOString() })
          .eq("id", stale.id);
        if (staleEndError) {
          return json({ error: "Unable to reset your previous broadcast. Please try again." }, 503);
        }
        try {
          await deactivateProviderMeeting(stale.provider_meeting_id);
        } catch (_) {
          // Best-effort cleanup of previous stream meeting.
        }
      }

      const meetingResult = await cloudflareRequest(
        `/accounts/${CLOUDFLARE_ACCOUNT_ID}/realtime/kit/${CLOUDFLARE_REALTIMEKIT_APP_ID}/meetings`,
        "POST",
        {
          title: title.slice(0, 80),
          persist_chat: false,
          record_on_start: false,
          live_stream_on_start: false,
          transcribe_on_end: false,
          summarize_on_end: false,
        },
      );
      const meetingId = meetingResult?.data?.id;
      if (typeof meetingId !== "string" || !meetingId) {
        throw new PublicHttpError("Live streaming service did not create a broadcast room.", 502);
      }

      const { data: stream, error: insertError } = await admin
        .from("live_streams")
        .insert({
          host_user_id: userId,
          title,
          description,
          visibility,
          status: "live",
          provider_meeting_id: meetingId,
          viewer_count: 1,
          peak_viewer_count: 1,
        })
        .select("id")
        .single();

      if (insertError || !stream) {
        try {
          await deactivateProviderMeeting(meetingId);
        } catch (_) {
          // Best-effort cleanup.
        }
        if (insertError?.code === "23505") {
          return json({ error: "You already have an active live broadcast in progress." }, 409);
        }
        throw new PublicHttpError("Could not create live stream record.", 500);
      }

      try {
        const authToken = await addLivestreamParticipant(
          meetingId,
          userId,
          displayName,
          "livestream_host",
        );
        return json({
          stream_id: stream.id,
          auth_token: authToken,
          role: "host",
          title,
          visibility,
        });
      } catch (tokenError) {
        await admin
          .from("live_streams")
          .update({ status: "ended", ended_at: new Date().toISOString() })
          .eq("id", stream.id);
        try {
          await deactivateProviderMeeting(meetingId);
        } catch (_) {
          // Best-effort cleanup.
        }
        throw tokenError;
      }
    }

    if (action === "join") {
      const streamId = String(body.stream_id ?? "").trim();
      if (!UUID_RE.test(streamId)) return json({ error: "Select a valid live stream to watch." }, 400);

      const { data: stream, error: streamError } = await admin
        .from("live_streams")
        .select("id, host_user_id, title, visibility, status, provider_meeting_id")
        .eq("id", streamId)
        .maybeSingle();

      if (streamError) {
        return json({ error: "Unable to load live stream right now. Please try again." }, 503);
      }
      if (!stream || stream.status !== "live") {
        return json({ error: "This live stream has ended or is unavailable." }, 404);
      }

      const isHost = stream.host_user_id === userId;
      if (!isHost) {
        const [
          { data: hostProfile, error: hostProfileError },
          { data: blocks, error: blocksError },
        ] = await Promise.all([
          admin.from("profiles").select("account_status").eq("id", stream.host_user_id).maybeSingle(),
          admin
            .from("user_blocks")
            .select("blocker_id")
            .or(
              `and(blocker_id.eq.${userId},blocked_id.eq.${stream.host_user_id}),and(blocker_id.eq.${stream.host_user_id},blocked_id.eq.${userId})`,
            )
            .limit(1),
        ]);
        if (hostProfileError || blocksError) {
          return json({ error: "Unable to verify live stream access right now. Please try again." }, 503);
        }
        if (!hostProfile || hostProfile.account_status !== "active" || blocks?.length) {
          return json({ error: "This live stream is unavailable." }, 403);
        }
        if (stream.visibility === "friends") {
          const { data: friendship, error: friendshipError } = await admin
            .from("friendships")
            .select("id")
            .or(
              `and(user_one_id.eq.${userId},user_two_id.eq.${stream.host_user_id}),and(user_one_id.eq.${stream.host_user_id},user_two_id.eq.${userId})`,
            )
            .limit(1);
          if (friendshipError) {
            return json({ error: "Unable to verify live stream audience right now. Please try again." }, 503);
          }
          if (!friendship?.length) {
            return json({ error: "This live stream is only visible to friends." }, 403);
          }
        }
      }

      const presetName = isHost ? "livestream_host" : "livestream_viewer";
      const authToken = await addLivestreamParticipant(
        stream.provider_meeting_id,
        userId,
        displayName,
        presetName,
      );

      if (!isHost) {
        const { error: viewerJoinError } = await admin.rpc("nexo_live_record_viewer_join", {
          p_stream_id: stream.id,
          p_viewer_user_id: userId,
        });
        if (viewerJoinError) {
          console.error("nexo-live-session viewer join count update failed:", viewerJoinError.code);
        }
      }

      return json({
        stream_id: stream.id,
        auth_token: authToken,
        role: isHost ? "host" : "viewer",
        title: stream.title,
      });
    }

    if (action === "leave") {
      const streamId = String(body.stream_id ?? "").trim();
      if (!UUID_RE.test(streamId)) return json({ error: "Missing or invalid live stream ID." }, 400);

      const { error: viewerLeaveError } = await admin.rpc("nexo_live_record_viewer_leave", {
        p_stream_id: streamId,
        p_viewer_user_id: userId,
      });
      if (viewerLeaveError) {
        return json({ error: "Unable to update live viewer status." }, 503);
      }
      return json({ stream_id: streamId, left: true });
    }

    if (action === "end") {
      const streamId = String(body.stream_id ?? "").trim();
      if (!UUID_RE.test(streamId)) return json({ error: "Missing or invalid live stream ID." }, 400);

      const { data: stream, error: streamError } = await admin
        .from("live_streams")
        .select("id, host_user_id, provider_meeting_id, status")
        .eq("id", streamId)
        .maybeSingle();

      if (streamError) {
        return json({ error: "Unable to end live stream right now. Please try again." }, 503);
      }
      if (!stream || stream.host_user_id !== userId) {
        return json({ error: "Only the broadcast host can end this live stream." }, 403);
      }

      if (stream.status === "live") {
        const { error: endUpdateError } = await admin
          .from("live_streams")
          .update({ status: "ended", ended_at: new Date().toISOString() })
          .eq("id", stream.id);
        if (endUpdateError) {
          return json({ error: "Could not end this live stream. Please try again." }, 503);
        }
        try {
          await deactivateProviderMeeting(stream.provider_meeting_id);
        } catch (_) {
          // Best-effort deactivation.
        }
      }
      return json({ stream_id: stream.id, ended: true });
    }

    return json({ error: "Unsupported live session action." }, 400);
  } catch (error) {
    if (error instanceof PublicHttpError) {
      return json({ error: error.message }, error.status);
    }
    console.error("nexo-live-session unexpected error:", error instanceof Error ? error.name : "unknown");
    return json({ error: "Live video request could not be completed. Please try again." }, 500);
  }
});
