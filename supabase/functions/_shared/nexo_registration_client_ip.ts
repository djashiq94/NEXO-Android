/**
 * Reads and validates the client IP from the Cloudflare edge header used by
 * the default hosted Supabase Functions endpoint. Do not fall back to
 * X-Forwarded-For: callers may supply an arbitrary first value there.
 *
 * Canonicalize the address before hashing so alternate textual IPv6 forms
 * cannot create separate rate-limit buckets for the same client.
 */
export function getTrustedNexoClientIp(headers: Headers): string | null {
  const value = headers.get("cf-connecting-ip")?.trim() ?? "";
  if (!value || value.includes(",") || /\s/.test(value)) return null;

  // Require ordinary dotted-decimal IPv4; reject shorthand, octal-looking,
  // out-of-range and hostname values rather than hashing arbitrary strings.
  if (/^[0-9.]+$/.test(value)) {
    const octets = value.split(".");
    if (
      octets.length !== 4 ||
      octets.some((part) =>
        !/^(0|[1-9]\d{0,2})$/.test(part) ||
        Number(part) > 255
      )
    ) {
      return null;
    }
    return octets.join(".");
  }

  // The URL parser validates IPv6 syntax and returns a normalized bracketed
  // hostname. Requiring a colon prevents ordinary DNS names from being used.
  if (!value.includes(":")) return null;

  try {
    const hostname = new URL("http://[" + value + "]/").hostname;
    if (!hostname.startsWith("[") || !hostname.endsWith("]")) return null;
    return hostname.slice(1, -1).toLowerCase();
  } catch {
    return null;
  }
}
