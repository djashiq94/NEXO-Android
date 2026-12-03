import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const PUBLIC_KEY_URL = "https://api.realtime.cloudflare.com/.well-known/webhooks.json";

function decodeBase64(value: string): Uint8Array {
  const binary = atob(value);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

async function verifyRealtimeKitSignature(rawBody: Uint8Array, signature: string): Promise<boolean> {
  const keyResponse = await fetch(PUBLIC_KEY_URL, { method: "GET" });
  if (!keyResponse.ok) throw new Error(`RealtimeKit public key fetch failed: HTTP ${keyResponse.status}`);
  const keyPayload = await keyResponse.json();
  const pem = keyPayload?.data?.publicKey;
  if (typeof pem !== "string" || !pem.includes("BEGIN PUBLIC KEY")) {
    throw new Error("RealtimeKit public key response was invalid.");
  }

  const base64Key = pem
    .replace(/-----BEGIN PUBLIC KEY-----/g, "")
    .replace(/-----END PUBLIC KEY-----/g, "")
    .replace(/\\s+/g, "");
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
  if (request.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }

  const signature = request.headers.get("rtk-signature");
  if (!signature) return new Response("Missing RealtimeKit signature", { status: 401 });

  const rawBody = new Uint8Array(await request.arrayBuffer());
  try {
    const verified = await verifyRealtimeKitSignature(rawBody, signature);
    if (!verified) return new Response("Invalid RealtimeKit signature", { status: 401 });

    const payload = JSON.parse(new TextDecoder().decode(rawBody));
    const meeting = payload?.meeting ?? {};
    const participant = payload?.participant ?? {};

    // Keep logs minimal: no display names, email addresses, phone numbers, tokens, or message content.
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
    return new Response(JSON.stringify({ success: true }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (error) {
    console.error("[nexo-realtimekit-webhook] verification_or_processing_failed", String(error));
    return new Response("Webhook verification unavailable", { status: 503 });
  }
});
