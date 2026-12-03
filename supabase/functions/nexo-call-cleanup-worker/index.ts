import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const CLOUDFLARE_API_TOKEN = Deno.env.get("CLOUDFLARE_API_TOKEN")!;
const CLOUDFLARE_ACCOUNT_ID = Deno.env.get("CLOUDFLARE_ACCOUNT_ID")!;
const CLOUDFLARE_REALTIMEKIT_APP_ID = Deno.env.get("CLOUDFLARE_REALTIMEKIT_APP_ID")!;

const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false },
});

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function requestRole(request: Request): string | null {
  const authorization = request.headers.get("Authorization") || "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);
  if (!match) return null;

  const parts = match[1].split(".");
  if (parts.length !== 3) return null;

  try {
    const payloadPart = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = payloadPart + "=".repeat((4 - payloadPart.length % 4) % 4);
    const payload = JSON.parse(atob(padded));
    return typeof payload.role === "string" ? payload.role : null;
  } catch {
    return null;
  }
}

function json(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

async function processJob(job: {
  id: string;
  provider_meeting_id: string;
  attempts: number;
}): Promise<"completed" | "retrying" | "failed"> {
  const url =
    "https://api.cloudflare.com/client/v4/accounts/" +
    encodeURIComponent(CLOUDFLARE_ACCOUNT_ID) +
    "/realtime/kit/" +
    encodeURIComponent(CLOUDFLARE_REALTIMEKIT_APP_ID) +
    "/meetings/" +
    encodeURIComponent(job.provider_meeting_id);

  try {
    console.info("[nexo-call-cleanup-worker] deactivating provider meeting", JSON.stringify({ cleanup_job_id: job.id, provider_meeting_id: job.provider_meeting_id, attempt: job.attempts, at: new Date().toISOString() }));
    const response = await fetch(url, {
      method: "PATCH",
      headers: {
        Authorization: `Bearer ${CLOUDFLARE_API_TOKEN}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ status: "INACTIVE" }),
    });

    // A meeting that is already gone is also fully cleaned up.
    if (response.ok || response.status === 404) {
      console.info("[nexo-call-cleanup-worker] provider meeting deactivated", JSON.stringify({ cleanup_job_id: job.id, provider_meeting_id: job.provider_meeting_id, http_status: response.status }));
      const { data, error } = await supabase.rpc(
        "nexo_call_cleanup_complete",
        { p_job_id: job.id },
      );
      if (error || data !== true) {
        throw new Error("Could not confirm provider cleanup completion");
      }
      return "completed";
    }

    console.warn("[nexo-call-cleanup-worker] provider deactivation rejected", JSON.stringify({ cleanup_job_id: job.id, provider_meeting_id: job.provider_meeting_id, http_status: response.status }));
    const retryable = response.status === 408 ||
      response.status === 429 ||
      response.status >= 500;
    const { data, error } = await supabase.rpc(
      "nexo_call_cleanup_fail",
      {
        p_job_id: job.id,
        p_error: `Cloudflare returned HTTP ${response.status}`,
        p_retryable: retryable,
      },
    );
    if (error || data !== true) {
      throw new Error("Could not record provider cleanup failure");
    }
    return retryable ? "retrying" : "failed";
  } catch (_) {
    const { error } = await supabase.rpc(
      "nexo_call_cleanup_fail",
      {
        p_job_id: job.id,
        p_error: "Cloudflare cleanup request failed",
        p_retryable: true,
      },
    );
    if (error) {
      console.error("Unable to record cleanup retry state", job.id);
    }
    return "retrying";
  }
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (request.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  // Supabase Gateway verifies the JWT signature; this additional role check
  // prevents authenticated end users from invoking the privileged worker.
  if (requestRole(request) !== "service_role") {
    return json({ error: "Forbidden" }, 403);
  }

  if (
    !SUPABASE_URL ||
    !SERVICE_ROLE_KEY ||
    !CLOUDFLARE_API_TOKEN ||
    !CLOUDFLARE_ACCOUNT_ID ||
    !CLOUDFLARE_REALTIMEKIT_APP_ID
  ) {
    return json({ error: "Cleanup worker is not configured" }, 503);
  }

  let batchSize = 10;
  try {
    const body = await request.json();
    if (Number.isInteger(body?.batch_size)) {
      batchSize = Math.max(1, Math.min(25, body.batch_size));
    }
  } catch {
    // An empty body uses the safe default batch size.
  }

  const { data: jobs, error } = await supabase.rpc(
    "nexo_call_cleanup_claim",
    { p_batch_size: batchSize },
  );
  if (error) {
    console.error("Could not claim call cleanup jobs");
    return json({ error: "Unable to claim cleanup jobs" }, 500);
  }

  const counts = { completed: 0, retrying: 0, failed: 0 };
  for (const job of jobs || []) {
    const result = await processJob(job);
    counts[result] += 1;
  }

  return json({
    success: true,
    claimed: (jobs || []).length,
    ...counts,
  });
});
