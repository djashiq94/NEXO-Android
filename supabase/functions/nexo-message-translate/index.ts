import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SUPABASE_ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY") ?? "";
const CLOUDFLARE_API_TOKEN = Deno.env.get("CLOUDFLARE_API_TOKEN") ?? "";
const CLOUDFLARE_ACCOUNT_ID = Deno.env.get("CLOUDFLARE_ACCOUNT_ID") ?? "1861fb32a640006ee72b42dbcdbcc35a";
const MAX_TEXT_LENGTH = 5000;
const LANGUAGE_NAMES: Record<string, string> = { en: "english", bn: "bengali", hi: "hindi", es: "spanish", fr: "french" };
const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}
function extractTranslation(payload: any): string | null {
  const result = payload?.result ?? payload;
  const candidates = [
    result?.translated_text, result?.translation,
    result?.translations?.[0]?.translation,
    result?.translations?.[0]?.translated_text,
    result?.translations?.[0]?.text,
  ];
  return candidates.find((value) => typeof value === "string" && value.trim())?.trim() ?? null;
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return jsonResponse({ error: "Method not allowed" }, 405);
  const authorization = request.headers.get("Authorization") ?? "";
  if (!/^Bearer\s+\S+/i.test(authorization)) return jsonResponse({ error: "Please sign in to translate messages." }, 401);
  if (!SUPABASE_URL || !SUPABASE_ANON_KEY) return jsonResponse({ error: "Translation is temporarily unavailable. App backend configuration is incomplete." }, 503);
  if (!CLOUDFLARE_API_TOKEN || !CLOUDFLARE_ACCOUNT_ID) {
    return jsonResponse({ error: "Translation is not configured yet. Set CLOUDFLARE_API_TOKEN in Supabase Edge Function secrets." }, 503);
  }

  try {
    const body = await request.json().catch(() => ({}));
    const messageId = typeof body?.message_id === "string" ? body.message_id.trim() : "";
    const targetLanguage = typeof body?.target_language === "string" ? body.target_language.trim().toLowerCase() : "bn";
    if (!messageId || !/^[0-9a-f-]{36}$/i.test(messageId)) return jsonResponse({ error: "Select a valid message to translate." }, 400);
    if (!(targetLanguage in LANGUAGE_NAMES)) return jsonResponse({ error: "Choose a supported translation language." }, 400);

    const userClient = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await userClient.auth.getUser();
    if (authError || !authData?.user?.id) return jsonResponse({ error: "Your session may have expired. Please sign in again." }, 401);

    const { data: message, error: messageError } = await userClient
      .from("messages").select("body,message_type").eq("id", messageId).maybeSingle();
    if (messageError || !message) return jsonResponse({ error: "This message is unavailable or you no longer have access to it." }, 404);
    if (message.message_type !== "text" || typeof message.body !== "string" || !message.body.trim()) {
      return jsonResponse({ error: "Only text messages can be translated." }, 400);
    }
    if (message.body.trimStart().startsWith("nexo:e2ee:v1:")) {
      return jsonResponse({ error: "End-to-end encrypted messages cannot be translated on the server." }, 400);
    }
    if (message.body.length > MAX_TEXT_LENGTH) return jsonResponse({ error: "This message is too long to translate (maximum 5,000 characters)." }, 413);

    const detectedSource = /[\u0980-\u09FF]/u.test(message.body) ? "bn" : "en";
    const sourceLanguage = typeof body?.source_language === "string" && body.source_language in LANGUAGE_NAMES
      ? body.source_language : detectedSource;
    if (sourceLanguage === targetLanguage) {
      return jsonResponse({ translation: message.body, source_language: sourceLanguage, target_language: targetLanguage, unchanged: true });
    }

    let model = "@cf/meta/m2m100-1.2b";
    let input: Record<string, string> = {
      text: message.body,
      source_lang: LANGUAGE_NAMES[sourceLanguage],
      target_lang: LANGUAGE_NAMES[targetLanguage],
    };
    if (sourceLanguage === "en" && targetLanguage === "bn") {
      model = "@cf/ai4bharat/indictrans2-en-indic-1B";
      input = { text: message.body, target_language: "ben_Beng" };
    }

    const response = await fetch(
      "https://api.cloudflare.com/client/v4/accounts/" + CLOUDFLARE_ACCOUNT_ID + "/ai/run/" + model,
      {
        method: "POST",
        headers: { Authorization: "Bearer " + CLOUDFLARE_API_TOKEN, "Content-Type": "application/json" },
        body: JSON.stringify(input),
        signal: AbortSignal.timeout(25000),
      },
    );
    const providerPayload = await response.json().catch(() => ({}));
    if (!response.ok || providerPayload?.success === false) {
      return jsonResponse({ error: "The translation service could not complete this request. Please try again." }, 502);
    }
    const translation = extractTranslation(providerPayload);
    if (!translation) return jsonResponse({ error: "The translation service returned an empty result. Please try again." }, 502);
    return jsonResponse({ translation, source_language: sourceLanguage, target_language: targetLanguage, model });
  } catch (error) {
    console.error("NEXO message translation failed:", error instanceof Error ? error.name : "unknown");
    return jsonResponse({ error: "Translation could not be completed. Please try again." }, 502);
  }
});
