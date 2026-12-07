/**
 * Reads the client IP from the Cloudflare edge header used by the default
 * hosted Supabase Functions endpoint. Do not fall back to X-Forwarded-For:
 * callers may supply an arbitrary first value there.
 *
 * When the trusted edge header is absent or malformed, fail closed instead
 * of hashing an attacker-controlled proxy-chain value.
 */
export function getTrustedNexoClientIp(headers: Headers): string | null {
  const value = headers.get("cf-connecting-ip")?.trim() ?? "";
  if (!value || value.includes(",") || /\s/.test(value)) return null;
  return value;
}
