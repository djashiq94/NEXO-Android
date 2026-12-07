function isValidNexoIpv4(value: string): boolean {
  const octets = value.split(".");
  return octets.length === 4 && octets.every((part) =>
    /^(0|[1-9]\d{0,2})$/.test(part) && Number(part) <= 255
  );
}

function normalizeNexoIpv6(value: string): string | null {
  if (!value.includes(":") || value.includes("%")) return null;

  // Support IPv4-mapped/embedded IPv6 by converting the dotted tail to
  // the equivalent final two hexadecimal groups before parsing.
  let address = value;
  if (address.includes(".")) {
    const separator = address.lastIndexOf(":");
    if (separator < 0) return null;
    const ipv4 = address.slice(separator + 1);
    if (!isValidNexoIpv4(ipv4)) return null;
    const octets = ipv4.split(".").map(Number);
    const high = ((octets[0] << 8) | octets[1]).toString(16);
    const low = ((octets[2] << 8) | octets[3]).toString(16);
    address = address.slice(0, separator + 1) + high + ":" + low;
  }

  const compressionIndex = address.indexOf("::");
  if (
    compressionIndex !== -1 &&
    address.indexOf("::", compressionIndex + 2) !== -1
  ) return null;

  let groups: string[];
  if (compressionIndex === -1) {
    groups = address.split(":");
    if (groups.length !== 8) return null;
  } else {
    const leftText = address.slice(0, compressionIndex);
    const rightText = address.slice(compressionIndex + 2);
    const left = leftText ? leftText.split(":") : [];
    const right = rightText ? rightText.split(":") : [];
    if (left.length + right.length >= 8) return null;
    groups = [
      ...left,
      ...Array(8 - left.length - right.length).fill("0"),
      ...right,
    ];
  }

  if (groups.length !== 8 || groups.some((group) => !/^[0-9a-fA-F]{1,4}$/.test(group))) {
    return null;
  }

  const numbers = groups.map((group) => parseInt(group, 16));
  let bestStart = -1;
  let bestLength = 1;
  for (let index = 0; index < 8;) {
    if (numbers[index] !== 0) {
      index++;
      continue;
    }
    let end = index;
    while (end < 8 && numbers[end] === 0) end++;
    if (end - index > bestLength) {
      bestStart = index;
      bestLength = end - index;
    }
    index = end;
  }

  const normalized = numbers.map((number) => number.toString(16));
  if (bestStart === -1) return normalized.join(":");
  const left = normalized.slice(0, bestStart).join(":");
  const right = normalized.slice(bestStart + bestLength).join(":");
  return left + "::" + right;
}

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

  if (/^[0-9.]+$/.test(value)) {
    return isValidNexoIpv4(value) ? value : null;
  }

  return normalizeNexoIpv6(value);
}
