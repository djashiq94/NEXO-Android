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

Deno.test("accepts canonical IPv4 and rejects malformed IPv4 or hostnames", () => {
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "198.51.100.42" })) === "198.51.100.42",
    "A valid IPv4 address was rejected.",
  );
  for (const invalid of ["198.51.100", "198.051.100.42", "256.51.100.42", "client.example"]) {
    assert(
      getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": invalid })) === null,
      "An invalid client IP was accepted: " + invalid,
    );
  }
});

Deno.test("validates and canonicalizes a single IPv6 client address", () => {
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "2001:0DB8:0:0:0:0:0:1" })) === "2001:db8::1",
    "A valid IPv6 address was not normalized.",
  );
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "2001:db8::1" })) === "2001:db8::1",
    "A compressed IPv6 address was not preserved.",
  );
  assert(
    getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": "::ffff:192.0.2.128" })) === "::ffff:c000:280",
    "An IPv4-mapped IPv6 address was not normalized.",
  );
  for (const invalid of ["2001:db8:::1", "not:an:ip", "2001:db8::1%eth0", "2001:db8::99999", "::ffff:999.0.2.1"]) {
    assert(
      getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": invalid })) === null,
      "An invalid IPv6 address was accepted: " + invalid,
    );
  }
});

Deno.test("canonicalizes IPv6 zero runs and embedded IPv4 tails consistently", () => {
  const validCases: Array<[string, string]> = [
    ["::", "::"],
    ["2001:db8:0:0:0:0:0:1", "2001:db8::1"],
    ["2001:0:0:1:0:0:1:1", "2001::1:0:0:1:1"],
    ["2001:db8::192.0.2.1", "2001:db8::c000:201"],
    ["0:0:0:0:0:ffff:192.0.2.128", "::ffff:c000:280"],
  ];

  for (const [input, expected] of validCases) {
    assert(
      getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": input })) === expected,
      "IPv6 address was not normalized as expected: " + input,
    );
  }
});

Deno.test("rejects IPv6 addresses with invalid group counts or ambiguous compression", () => {
  const invalidCases = [
    "2001:db8:1:1:1:1:1",
    "2001:db8:0:0:0:0:0:1:1",
    "1:2:3:4:5:6:7:8::",
    "1::2::3",
    "2001:db8::192.0.2.999",
    "2001:db8::192.0.2.01",
    "2001:db8::gggg",
  ];

  for (const input of invalidCases) {
    assert(
      getTrustedNexoClientIp(new Headers({ "cf-connecting-ip": input })) === null,
      "An invalid IPv6 address was accepted: " + input,
    );
  }
});
