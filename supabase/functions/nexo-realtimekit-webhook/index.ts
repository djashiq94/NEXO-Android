import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "jsr:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, { auth: { persistSession: false } });

const PUBLIC_KEY_URL = "https://api.realtime.cloudflare.com/.well-known/webhooks.json";

function decodeBase64(value: string): Uint8Array {
  const binary = atob(value);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

async function verifyRealtimeKitSignature(rawBody: Uint8Array, signature: string): Promise<boolean> {
  const keyResponse = await fetch(PUBLIC_KEY_URL, {
    signal: AbortSignal.timeout(10000),
  });
  if (!keyResponse.ok) throw new Error(`RealtimeKit public key fetch failed: HTTP ${keyResponse.status}`);
  const keyPayload = await keyResponse.json();
  const pem = keyPayload?.data?.publicKey;
  if (typeof pem !== "string" || !pem.includes("BEGIN PUBLIC KEY")) {
    throw new Error("RealtimeKit public key response was invalid.");
  }

  const base64Key = pem
    .replaceAll("-----BEGIN PUBLIC KEY-----", "")
    .replaceAll("-----END PUBLIC KEY-----", "")
    .replaceAll(String.fromCharCode(10), "")
    .replaceAll(String.fromCharCode(13), "")
    .replaceAll(String.fromCharCode(9), "")
    .replaceAll(" ", "");
  const key = await crypto.subtle.importKey(
    "spki",
    decodeBase64(base64Key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"],
  );
  return await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    key,
    decodeBase64(signature),
    rawBody,
  );
}

Deno.serve(async (request: Request) => {
  if (request.method !== "POST") return new Response("Method not allowed", { status: 405 });
  const signature = request.headers.get("rtk-signature");
  if (!signature) return new Response("Missing RealtimeKit signature", { status: 401 });

  const rawBody = new Uint8Array(await request.arrayBuffer());
  try {
    if (!await verifyRealtimeKitSignature(rawBody, signature)) {
      return new Response("Invalid RealtimeKit signature", { status: 401 });
    }

    const payload = JSON.parse(new TextDecoder().decode(rawBody));
    const meeting = payload?.meeting ?? {};
    const participant = payload?.participant ?? {};
    const diagnostic = {
      source: "realtimekit_webhook",
      event: typeof payload?.event === "string" ? payload.event : "unknown",
      delivery_id: request.headers.get("rtk-uuid"),
      webhook_id: request.headers.get("rtk-webhook-id"),
      meeting_id: typeof meeting?.id === "string" ? meeting.id : null,
      provider_session_id: typeof meeting?.sessionId === "string" ? meeting.sessionId : null,
      meeting_status: typeof meeting?.status === "string" ? meeting.status : null,
      end_reason: typeof payload?.reason === "string" ? payload.reason : null,
      participant_id: typeof participant?.customParticipantId === "string"
        ? participant.customParticipantId
        : null,
      peer_id: typeof participant?.peerId === "string" ? participant.peerId : null,
      joined_at: typeof participant?.joinedAt === "string" ? participant.joinedAt : null,
      left_at: typeof participant?.leftAt === "string" ? participant.leftAt : null,
      received_at: new Date().toISOString(),
    };
    console.info("[nexo-realtimekit-webhook]", JSON.stringify(diagnostic));

    const meetingId = diagnostic.meeting_id;
    if (meetingId) {
      const { data: call } = await supabase
        .from("call_sessions")
        .select("id, status")
        .eq("provider_meeting_id", meetingId)
        .maybeSingle();

      if (call) {
        if (diagnostic.event === "meeting.participantJoined" && diagnostic.participant_id) {
          await supabase
            .from("call_participants")
            .update({ status: "joined", joined_at: diagnostic.joined_at ?? new Date().toISOString(), left_at: null })
            .eq("call_id", call.id)
            .eq("user_id", diagnostic.participant_id)
            .in("status", ["invited", "joined"]);
        } else if (diagnostic.event === "meeting.participantLeft" && diagnostic.participant_id) {
          const { error } = await supabase.rpc(
            "nexo_call_participant_leave",
            { p_call_id: call.id, p_user_id: diagnostic.participant_id },
          );
          if (error) {
            console.warn("[nexo-realtimekit-webhook] participant leave reconciliation failed", JSON.stringify({ event: diagnostic.event }));
          }
        } else if (diagnostic.event === "meeting.ended") {
          const endedAt = diagnostic.left_at ?? new Date().toISOString();
          await supabase
            .from("call_sessions")
            .update({ status: "ended", ended_at: endedAt })
            .eq("id", call.id)
            .in("status", ["ringing", "active"]);
          await supabase
            .from("call_participants")
            .update({ status: "missed", left_at: endedAt })
            .eq("call_id", call.id)
            .eq("status", "invited");
          await supabase
            .from("call_participants")
            .update({ status: "left", left_at: endedAt })
            .eq("call_id", call.id)
            .eq("status", "joined");
        }
      }
    }

    return new Response(JSON.stringify({ success: true }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (error) {
    console.error(
      "[nexo-realtimekit-webhook] verification_or_processing_failed",
      error instanceof Error ? error.name : "unknown",
    );
    return new Response("Webhook verification unavailable", { status: 503 });
  }
});
