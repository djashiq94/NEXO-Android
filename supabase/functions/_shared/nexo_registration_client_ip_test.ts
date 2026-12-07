import { getTrustedNexoClientIp } from "./nexo_registration_client_ip.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

Deno.test("uses CF-Connecting-IP ahead of a caller-supplied X-Forwarded-For value", () => {
  const headers = new Headers({
    "cf-connecting-ip": "198.51.100.42",
    "x-forwarded-for": "203.0.113.77, 198.51.100.42",
    "x-real-ip": "203.0.113.88",
  });
  assert(
    getTrustedNexoClientIp(headers) === "198.51.100.42",
    "The rate limiter did not prefer the Cloudflare client IP header.",
  );
});

Deno.test("does not fall back to X-Forwarded-For or X-Real-IP when trusted IP is absent", () => {
  const headers = new Headers({
    "x-forwarded-for": "203.0.113.77",
    "x-real-ip": "203.0.113.88",
  });
  assert(
    getTrustedNexoClientIp(headers) === null,
    "An untrusted proxy header was accepted as the client IP.",
  );
});

Deno.test("rejects missing, empty and multi-value Cloudflare IP headers", () => {
  assert(getTrustedNexoClientIp(new Headers()) === null, "A missing IP header was accepted.");
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "   " })) === null,
    "An empty IP header was accepted.",
  );
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "198.51.100.1, 198.51.100.2" })) === null,
    "A multi-value IP header was accepted.",
  );
});

Deno.test("accepts a single IPv6 client address", () => {
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "2001:db8::1" })) === "2001:db8::1",
    "A valid single IPv6 address was rejected.",
  );
});
