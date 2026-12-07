export type NexoPushQueueNotification = {
  id: string;
  notification_type?: string | null;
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

/** Builds only the approved Android data fields; queue payloads are never spread. */
export function buildNexoPushData(
  payload: unknown,
  notification: NexoPushQueueNotification,
  title: string,
  body: string,
): Record<string, string> {
  const data: Record<string, string> = {
    notification_id: String(notification.id),
    notification_type: String(notification.notification_type || "general"),
    title,
    body,
  };

  if (
    !payload ||
    typeof payload !== "object" ||
    Array.isArray(payload)
  ) {
    return data;
  }

  const source = payload as Record<string, unknown>;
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
  title: string,
  body: string,
): NexoFcmRequest {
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
