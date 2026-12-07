import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const SERVICE_ACCOUNT_JSON = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON")!;

const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false },
});

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

let cachedAccessToken = "";
let tokenExpiry = 0;

function base64url(input: Uint8Array | string): string {
  const bytes = typeof input === "string"
    ? new TextEncoder().encode(input)
    : input;

  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);

  return btoa(binary)
    .replace(/=/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_");
}

function decodeBase64Url(value: string): string {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  return atob(padded);
}

// Supabase Gateway JWT verification must remain ENABLED.
// This role check is an additional check, not signature verification.
function getRequestRole(request: Request): string | null {
  const header = request.headers.get("Authorization") || "";
  const match = header.match(/^Bearer\s+(.+)$/i);

  if (!match) return null;

  const parts = match[1].split(".");
  if (parts.length !== 3) return null;

  try {
    const payload = JSON.parse(decodeBase64Url(parts[1]));
    return payload.role || null;
  } catch {
    return null;
  }
}

function pemToBytes(pem: string): Uint8Array {
  const contents = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s/g, "");

  const binary = atob(contents);
  return Uint8Array.from(binary, (c) => c.charCodeAt(0));
}

async function getFirebaseAccessToken(): Promise<string> {
  if (cachedAccessToken && Date.now() < tokenExpiry - 60000) {
    return cachedAccessToken;
  }

  const account = JSON.parse(SERVICE_ACCOUNT_JSON);
  const now = Math.floor(Date.now() / 1000);

  const header = base64url(JSON.stringify({
    alg: "RS256",
    typ: "JWT",
  }));

  const claim = base64url(JSON.stringify({
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));

  const unsignedToken = `${header}.${claim}`;

  const privateKey = await crypto.subtle.importKey(
    "pkcs8",
    pemToBytes(account.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );

  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    new TextEncoder().encode(unsignedToken),
  );

  const jwt = `${unsignedToken}.${base64url(
    new Uint8Array(signature),
  )}`;

  const response = await fetch(
    "https://oauth2.googleapis.com/token",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
      },
      body: new URLSearchParams({
        grant_type:
          "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion: jwt,
      }),
    },
  );

  const result = await response.json().catch(() => ({}));

  if (!response.ok || !result.access_token) {
    throw new Error("Firebase authentication failed");
  }

  cachedAccessToken = result.access_token;
  tokenExpiry = Date.now() +
    (Number(result.expires_in) || 3600) * 1000;

  return cachedAccessToken;
}

function getNotificationCategory(type: string): string | null {
  const value = type.toLowerCase();

  if (value.includes("call")) {
    return "calls_enabled";
  }

  if (value.includes("follow")) {
    return "follows_enabled";
  }

  if (value.includes("mention")) {
    return "mentions_enabled";
  }

  if (value.includes("birthday")) {
    return "birthdays_enabled";
  }

  if (value.includes("story")) {
    return "story_views_enabled";
  }

  if (value.includes("system")) {
    return "system_notifications_enabled";
  }

  if (value.includes("friend") || value.includes("request")) {
    return "friend_requests_enabled";
  }

  if (value.includes("reaction") || value.includes("like")) {
    return "reactions_enabled";
  }

  if (value.includes("comment")) {
    return "comments_enabled";
  }

  if (value.includes("group")) {
    return "group_notifications_enabled";
  }

  if (
    value.includes("message") ||
    value.includes("chat") ||
    value.includes("conversation")
  ) {
    return "messages_enabled";
  }

  return null;
}

function parseTime(value: unknown): number | null {
  if (typeof value !== "string") return null;

  const match = value.match(
    /^(\d{1,2}):(\d{2})(?::\d{2}(?:\.\d+)?)?$/,
  );

  if (!match) return null;

  const hour = Number(match[1]);
  const minute = Number(match[2]);

  if (
    !Number.isInteger(hour) ||
    !Number.isInteger(minute) ||
    hour < 0 ||
    hour > 23 ||
    minute < 0 ||
    minute > 59
  ) {
    return null;
  }

  return hour * 60 + minute;
}

function isWithinQuietHours(preferences: any): boolean {
  if (!preferences?.quiet_hours_enabled) return false;

  const start = parseTime(preferences.quiet_hours_start);
  const end = parseTime(preferences.quiet_hours_end);

  // Invalid or incomplete settings must not block notifications.
  if (start === null || end === null) return false;

  try {
    const timezone = preferences.timezone || "Asia/Dhaka";

    const parts = new Intl.DateTimeFormat("en-GB", {
      timeZone: timezone,
      hour: "2-digit",
      minute: "2-digit",
      hourCycle: "h23",
    }).formatToParts(new Date());

    const hour = Number(
      parts.find((p) => p.type === "hour")?.value,
    );
    const minute = Number(
      parts.find((p) => p.type === "minute")?.value,
    );

    if (
      !Number.isInteger(hour) ||
      !Number.isInteger(minute)
    ) {
      return false;
    }

    const current = hour * 60 + minute;

    if (start === end) return true;

    if (start < end) {
      return current >= start && current < end;
    }

    return current >= start || current < end;
  } catch {
    return false;
  }
}

// Only update a job that is currently claimed by this worker.
async function updateProcessingQueue(
  id: string,
  values: Record<string, unknown>,
): Promise<void> {
  const { data, error } = await supabase
    .from("push_notification_queue")
    .update(values)
    .eq("id", id)
    .eq("delivery_status", "processing")
    .select("id")
    .maybeSingle();

  if (error) throw error;

  if (!data) {
    throw new Error("Notification queue state changed");
  }
}

async function markDelivered(id: string): Promise<void> {
  const { data, error } = await supabase.rpc(
    "nexo_push_mark_delivered",
    { p_notification_id: id },
  );

  if (error) throw error;

  if (data !== true) {
    throw new Error("Delivery confirmation was not accepted");
  }
}

async function markFailed(
  id: string,
  reason: string,
): Promise<void> {
  const { data, error } = await supabase.rpc(
    "nexo_push_mark_failed",
    {
      p_notification_id: id,
      p_failure_reason: reason.substring(0, 1000),
    },
  );

  if (error) throw error;

  if (data !== "pending" && data !== "failed") {
    throw new Error("Unexpected retry status");
  }
}

// Deferrals use the database RPC so they do not consume
// delivery attempts. The RPC reverses the claim increment.
async function deferNotification(
  id: string,
  nextAttempt: Date,
  reason: string,
): Promise<void> {
  const { data, error } = await supabase.rpc(
    "nexo_push_defer",
    {
      p_notification_id: id,
      p_next_attempt_at: nextAttempt.toISOString(),
      p_reason: reason.substring(0, 1000),
    },
  );

  if (error) throw error;

  if (data !== true) {
    throw new Error("Notification deferral was not accepted");
  }
}

async function cancelNotification(
  id: string,
  reason: string,
): Promise<void> {
  await updateProcessingQueue(id, {
    delivery_status: "cancelled",
    failure_reason: reason.substring(0, 1000),
    updated_at: new Date().toISOString(),
  });
}

// Strict allowlist: arbitrary queue payload fields are never forwarded.
function buildData(
  payload: any,
  notification: any,
  title: string,
  body: string,
): Record<string, string> {
  // This is intentionally a data-only FCM payload. Android must run
  // NexoFirebaseMessagingService in foreground and background so it can
  // apply target routing and stable notification grouping consistently.
  const data: Record<string, string> = {
    notification_id: String(notification.id),
    notification_type: String(
      notification.notification_type || "general",
    ),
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

  const allowedFields = [
    "event_id",
    "event_type",
    "conversation_id",
    "target_id",
    "target_type",
  ];

  for (const key of allowedFields) {
    const value = payload[key];

    if (
      typeof value === "string" ||
      typeof value === "number"
    ) {
      data[key] = String(value);
    }
  }

  return data;
}

async function sendFCM(
  token: string,
  notification: any,
  accessToken: string,
  projectId: string,
): Promise<{
  success: boolean;
  invalidToken: boolean;
  error?: string;
}> {
  const payload = notification.payload || {};
  const encrypted = payload.encrypted === true;

  const title = encrypted
    ? "New message"
    : String(notification.title || "NEXO");

  const body = encrypted
    ? "You have a new message."
    : String(
        notification.body || "You have a notification.",
      );

  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          data: buildData(payload, notification, title, body),
          android: {
            priority: "HIGH",
            ...(String(notification.notification_type || "").startsWith("incoming_call")
              ? { ttl: "90s" }
              : {}),
          },
        },
      }),
    },
  );

  if (response.ok) {
    return { success: true, invalidToken: false };
  }

  const result = await response.json().catch(() => ({}));

  const details = Array.isArray(result?.error?.details)
    ? result.error.details
    : [];

  const errorCode = details.find(
    (item: any) => typeof item?.errorCode === "string",
  )?.errorCode;

  // Do not deactivate a device for generic HTTP 404 or
  // INVALID_ARGUMENT responses.
  const invalidToken = errorCode === "UNREGISTERED";

  return {
    success: false,
    invalidToken,
    error: `FCM request failed: HTTP ${response.status}` +
      (errorCode ? ` (${errorCode})` : ""),
  };
}

async function processNotification(
  notification: any,
  accessToken: string,
  projectId: string,
): Promise<string> {
  const recipientId = notification.recipient_id;

  const { data: preferences, error: preferenceError } =
    await supabase
      .from("notification_preferences")
      .select("*")
      .eq("user_id", recipientId)
      .maybeSingle();

  if (preferenceError) throw preferenceError;

  const category = getNotificationCategory(
    notification.notification_type || "",
  );

  if (
    category &&
    preferences &&
    preferences[category] === false
  ) {
    await cancelNotification(
      notification.id,
      "Disabled by recipient notification preferences",
    );

    return "cancelled";
  }

  const payload = notification.payload || {};
  const isIncomingCall = String(notification.notification_type || "").startsWith("incoming_call");

  if (isIncomingCall) {
    const callId = payload.event_id;
    if (typeof callId !== "string" || !callId) {
      await cancelNotification(notification.id, "Incoming call reference is missing");
      return "cancelled";
    }

    const { data: call, error: callError } = await supabase
      .from("call_sessions")
      .select("status, created_at")
      .eq("id", callId)
      .maybeSingle();

    if (callError) throw callError;

    const callIsCurrent = call &&
      ["ringing", "active"].includes(call.status) &&
      Date.now() - new Date(call.created_at).getTime() <= 90_000;

    if (!callIsCurrent) {
      await cancelNotification(notification.id, "Call invitation has expired or ended");
      return "cancelled";
    }
  }

  const conversationId = payload.conversation_id;

  if (typeof conversationId === "string" && conversationId) {
    const { data: mute, error: muteError } = await supabase
      .from("conversation_notification_settings")
      .select("muted_until")
      .eq("user_id", recipientId)
      .eq("conversation_id", conversationId)
      .maybeSingle();

    if (muteError) throw muteError;

    if (
      mute?.muted_until &&
      new Date(mute.muted_until) > new Date()
    ) {
      if (String(notification.notification_type || "").startsWith("incoming_call")) {
        await cancelNotification(notification.id, "Conversation is muted");
        return "cancelled";
      }

      await deferNotification(
        notification.id,
        new Date(mute.muted_until),
        "Conversation is muted",
      );

      return "deferred";
    }
  }

  if (isWithinQuietHours(preferences)) {
    if (String(notification.notification_type || "").startsWith("incoming_call")) {
      // Never defer a ringing-call alert until after the invitation expires.
      await cancelNotification(notification.id, "Recipient quiet hours are active");
      return "cancelled";
    }

    await deferNotification(
      notification.id,
      new Date(Date.now() + 15 * 60 * 1000),
      "Recipient quiet hours are active",
    );

    return "deferred";
  }

  let deviceQuery = supabase
    .from("user_devices")
    .select("id, device_token")
    .eq("user_id", recipientId)
    .eq("is_active", true);

  if (notification.device_id) {
    deviceQuery = deviceQuery.eq("id", notification.device_id);
  }

  const { data: devices, error: deviceError } =
    await deviceQuery;

  if (deviceError) throw deviceError;

  if (!devices || devices.length === 0) {
    await cancelNotification(
      notification.id,
      "No active registered device found",
    );

    return "cancelled";
  }

  let delivered = false;
  const errors: string[] = [];

  for (const device of devices) {
    if (
      typeof device.device_token !== "string" ||
      !device.device_token.trim()
    ) {
      errors.push("Device has no valid registration token");
      continue;
    }

    const result = await sendFCM(
      device.device_token,
      notification,
      accessToken,
      projectId,
    );

    if (result.success) {
      delivered = true;
      continue;
    }

    errors.push(result.error || "FCM delivery failed");

    if (result.invalidToken) {
      const { error: deactivateError } = await supabase
        .from("user_devices")
        .update({ is_active: false })
        .eq("id", device.id);

      if (deactivateError) throw deactivateError;
    }
  }

  if (delivered) {
    await markDelivered(notification.id);
    return "delivered";
  }

  throw new Error(
    errors.join("; ") || "All device deliveries failed",
  );
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }

  if (request.method !== "POST") {
    return Response.json(
      { error: "Method not allowed" },
      { status: 405, headers: corsHeaders },
    );
  }

  // Supabase Gateway must verify the JWT signature first.
  if (getRequestRole(request) !== "service_role") {
    return Response.json(
      { error: "Unauthorized" },
      { status: 401, headers: corsHeaders },
    );
  }

  try {
    if (
      !SUPABASE_URL ||
      !SERVICE_ROLE_KEY ||
      !SERVICE_ACCOUNT_JSON
    ) {
      throw new Error("Required configuration is missing");
    }

    const account = JSON.parse(SERVICE_ACCOUNT_JSON);

    if (
      !account.project_id ||
      !account.private_key ||
      !account.client_email
    ) {
      throw new Error("Firebase configuration is incomplete");
    }

    const body = await request.json().catch(() => ({}));

    const requestedBatchSize = Number(body?.batch_size);
    const batchSize = Number.isFinite(requestedBatchSize)
      ? Math.min(25, Math.max(1, Math.floor(requestedBatchSize)))
      : 10;

    const { data: jobs, error: claimError } =
      await supabase.rpc(
        "nexo_push_claim_batch",
        { p_batch_size: batchSize },
      );

    if (claimError) throw claimError;

    if (!jobs || jobs.length === 0) {
      return Response.json(
        {
          success: true,
          message: "No pending notifications",
          processed: 0,
        },
        { headers: corsHeaders },
      );
    }

    const accessToken = await getFirebaseAccessToken();

    const results = {
      processed: 0,
      delivered: 0,
      deferred: 0,
      cancelled: 0,
      failed: 0,
    };

    for (const job of jobs) {
      results.processed++;

      try {
        const status = await processNotification(
          job,
          accessToken,
          account.project_id,
        );

        if (status === "delivered") {
          results.delivered++;
        } else if (status === "deferred") {
          results.deferred++;
        } else if (status === "cancelled") {
          results.cancelled++;
        }
      } catch (error) {
        results.failed++;

        const message = error instanceof Error
          ? error.message
          : "Notification processing failed";

        // If this RPC fails, leave the job in processing.
        // The scheduled stale-job recovery will handle it.
        try {
          await markFailed(job.id, message);
        } catch {
          console.error(
            "Could not update failed notification; recovery will handle it.",
          );
        }
      }
    }

    return Response.json(
      { success: true, results },
      { headers: corsHeaders },
    );
  } catch {
    // Do not expose credentials, provider responses or internal errors.
    return Response.json(
      {
        success: false,
        error: "Push notification worker failed",
      },
      { status: 500, headers: corsHeaders },
    );
  }
});
