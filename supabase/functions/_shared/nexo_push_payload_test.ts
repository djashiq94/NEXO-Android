import { buildNexoFcmRequest } from "./nexo_push_payload.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

Deno.test("builds data-only Android messages for custom notification handling", () => {
  const request = buildNexoFcmRequest(
    "fcm-token",
    {
      id: "queue-job-1",
      notification_type: "post_comment",
      payload: {
        event_id: "comment-1",
        event_type: "post_comment",
        target_id: "post-1",
        target_type: "post",
      },
    },
    "New comment",
    "Someone commented on your post.",
  );

  assert(!("notification" in request.message), "FCM must not auto-display a background notification.");
  assert(request.message.data.title === "New comment", "Expected title in the data payload.");
  assert(
    request.message.data.body === "Someone commented on your post.",
    "Expected body in the data payload.",
  );
  assert(request.message.android.priority === "HIGH", "Expected high-priority delivery.");
});

Deno.test("forwards only the explicit push payload allowlist", () => {
  const request = buildNexoFcmRequest(
    "fcm-token",
    {
      id: "queue-job-2",
      notification_type: "message",
      payload: {
        event_id: "message-1",
        event_type: "message",
        conversation_id: "conversation-1",
        target_id: "member-1",
        target_type: "conversation",
        message_body: "must not be forwarded",
        encrypted: true,
        service_role_secret: "must not be forwarded",
      },
    },
    "New message",
    "You have a new message.",
  );

  const keys = Object.keys(request.message.data).sort();
  const expected = [
    "body",
    "conversation_id",
    "event_id",
    "event_type",
    "notification_id",
    "notification_type",
    "target_id",
    "target_type",
    "title",
  ].sort();

  assert(
    JSON.stringify(keys) === JSON.stringify(expected),
    "Unexpected FCM data keys were forwarded.",
  );
  assert(
    !JSON.stringify(request.message.data).includes("must not be forwarded"),
    "Unapproved payload content was forwarded.",
  );
});

Deno.test("retains the short TTL for incoming calls only", () => {
  const incomingCall = buildNexoFcmRequest(
    "fcm-token",
    { id: "queue-call", notification_type: "incoming_call" },
    "Incoming NEXO call",
    "Incoming audio call",
  );
  const ordinary = buildNexoFcmRequest(
    "fcm-token",
    { id: "queue-message", notification_type: "message" },
    "New message",
    "You have a new message.",
  );

  assert(incomingCall.message.android.ttl === "90s", "Incoming calls must retain the 90-second TTL.");
  assert(!("ttl" in ordinary.message.android), "Ordinary notifications must not inherit the call TTL.");
});
