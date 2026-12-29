export type NexoPushQueueNotification = {
  id: string;
  recipient_id?: string | null;
  notification_type?: string | null;
  title?: unknown;
  body?: unknown;
  payload?: unknown;
};

export type NexoFcmRequest = {
  message: {
    token: string;
    data: Record<string, string>;
    android: {
      priority: "HIGH";
      ttl?: "90s";
    };
  };
};

function asRecord(value: unknown): Record<string, unknown> | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  return value as Record<string, unknown>;
}

/** Preserve the existing privacy rule for encrypted message notifications. */
export function getNexoPushDisplayText(
  notification: NexoPushQueueNotification,
): { title: string; body: string } {
  const payload = asRecord(notification.payload);
  const notificationType = String(notification.notification_type || "").toLowerCase();
  if (
    payload?.encrypted === true ||
    notificationType === "message" ||
    notificationType === "group_message"
  ) {
    return {
      title: "New message",
      body: "You have a new message.",
    };
  }

  return {
    title: String(notification.title || "NEXO"),
    body: String(notification.body || "You have a notification."),
  };
}

/** Builds only the approved Android data fields; queue payloads are never spread. */
export function buildNexoPushData(
  payload: unknown,
  notification: NexoPushQueueNotification,
  title: string,
  body: string,
): Record<string, string> {
  const data: Record<string, string> = {
    notification_id: String(notification.id),
    ...(notification.recipient_id ? { recipient_id: String(notification.recipient_id) } : {}),
    notification_type: String(notification.notification_type || "general"),
    title,
    body,
  };

  const source = asRecord(payload);
  if (!source) return data;

  const allowedFields = [
    "event_id",
    "event_type",
    "conversation_id",
    "target_id",
    "target_type",
  ] as const;

  for (const key of allowedFields) {
    const value = source[key];
    if (typeof value === "string" || typeof value === "number") {
      data[key] = String(value);
    }
  }

  return data;
}

/**
 * Builds a data-only HTTP v1 message so the app's FirebaseMessagingService
 * creates the notification in both foreground and background states.
 */
export function buildNexoFcmRequest(
  token: string,
  notification: NexoPushQueueNotification,
): NexoFcmRequest {
  const { title, body } = getNexoPushDisplayText(notification);
  const notificationType = String(notification.notification_type || "");
  return {
    message: {
      token,
      data: buildNexoPushData(
        notification.payload,
        notification,
        title,
        body,
      ),
      android: {
        priority: "HIGH",
        ...(notificationType.startsWith("incoming_call")
          ? { ttl: "90s" as const }
          : {}),
      },
    },
  };
}
