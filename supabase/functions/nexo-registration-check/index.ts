
import { createClient } from "npm:@supabase/supabase-js@2";
import { getTrustedNexoClientIp } from "../_shared/nexo_registration_client_ip.ts";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(
  body: Record<string, unknown>,
  status = 200
) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...corsHeaders,
      "Content-Type": "application/json",
    },
  });
}

function getDefaultKey(
  variableName: string
): string | null {
  const raw = Deno.env.get(variableName);

  if (!raw) return null;

  try {
    const parsed = JSON.parse(raw);
    return parsed.default ?? null;
  } catch {
    return raw;
  }
}

async function hashIp(ip: string): Promise<string> {
  const bytes = new TextEncoder().encode(ip);
  const digest = await crypto.subtle.digest("SHA-256", bytes);

  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") {
    return new Response("ok", {
      headers: corsHeaders,
    });
  }

  if (request.method !== "POST") {
    return jsonResponse(
      { error: "Method not allowed" },
      405
    );
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");

    const publishableKey =
      getDefaultKey("SUPABASE_PUBLISHABLE_KEYS") ??
      Deno.env.get("SUPABASE_ANON_KEY");

    const secretKey =
      getDefaultKey("SUPABASE_SECRET_KEYS") ??
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");

    if (!supabaseUrl || !publishableKey || !secretKey) {
      return jsonResponse(
        { error: "Server configuration error" },
        500
      );
    }

    // Require the app's public Supabase API key.
    // This is not a substitute for rate limiting or CAPTCHA.
    const suppliedKey = request.headers.get("apikey");

    if (suppliedKey !== publishableKey) {
      return jsonResponse(
        { error: "Unauthorized" },
        401
      );
    }

    const body = await request.json();

    const email =
      typeof body.email === "string"
        ? body.email.trim().toLowerCase()
        : "";

    const mobile =
      typeof body.mobile === "string"
        ? body.mobile.trim()
        : "";

    if (
      email.length < 5 ||
      email.length > 320 ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)
    ) {
      return jsonResponse(
        { error: "Invalid email address" },
        400
      );
    }

    if (!/^\+[1-9]\d{7,14}$/.test(mobile)) {
      return jsonResponse(
        { error: "Invalid mobile number" },
        400
      );
    }

    // Only trust the Cloudflare edge-provided client address. Never use
    // the first X-Forwarded-For value: a caller can prepend a forged address.
    const clientIp = getTrustedNexoClientIp(request.headers);

    if (!clientIp) {
      return jsonResponse(
        { error: "Unable to validate request" },
        503
      );
    }

    const ipHash = await hashIp(clientIp);

    // This privileged client is used only inside the Edge Function.
    const supabaseAdmin = createClient(
      supabaseUrl,
      secretKey,
      {
        auth: {
          persistSession: false,
          autoRefreshToken: false,
        },
      }
    );

    const { data, error } = await supabaseAdmin.rpc(
      "nexo_check_registration_availability",
      {
        p_email: email,
        p_mobile: mobile,
        p_ip_hash: ipHash,
      }
    );

    if (error) {
      console.error(
        "Registration availability check failed:",
        error instanceof Error ? error.name : "unknown",
      );

      return jsonResponse(
        { error: "Availability check failed" },
        500
      );
    }

    if (data?.rate_limited === true) {
      return jsonResponse(
        { error: "Too many checks. Please wait and try again." },
        429
      );
    }

    return jsonResponse({
      email_taken: data?.email_taken === true,
      mobile_taken: data?.mobile_taken === true,
    });

  } catch {
    return jsonResponse(
      { error: "Invalid request" },
      400
    );
  }
});
