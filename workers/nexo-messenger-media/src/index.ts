interface Env {
  MESSENGER_MEDIA: R2Bucket;
  SUPABASE_URL: string;
  SUPABASE_PUBLISHABLE_KEY: string;
  MEDIA_URL_SIGNING_SECRET: string;
  MEDIA_INTERNAL_SECRET: string;
}
interface R2ObjectBody {
  body: ReadableStream<Uint8Array>;
  size: number;
  etag?: string;
  customMetadata?: Record<string, string>;
  writeHttpMetadata(headers: Headers): void;
}
interface R2Bucket {
  put(key: string, value: ReadableStream<Uint8Array>, options: {
    httpMetadata?: { contentType?: string };
    customMetadata?: Record<string, string>;
  }): Promise<unknown>;
  get(key: string): Promise<R2ObjectBody | null>;
  delete(keys: string | string[]): Promise<void>;
}
const MAX_UPLOAD_BYTES = 50 * 1024 * 1024;
const SIGNED_URL_SECONDS = 15 * 60;
const ALLOWED_TYPES = new Set([
  "image/jpeg", "image/png", "image/webp", "image/gif",
  "video/mp4", "audio/mp4", "audio/aac", "audio/mpeg",
  "audio/ogg", "audio/webm", "application/pdf",
]);
const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Authorization, Content-Type, X-NEXO-Internal-Secret",
  "Access-Control-Max-Age": "86400",
};
function json(data: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...CORS_HEADERS, "Content-Type": "application/json", "Cache-Control": "no-store" },
  });
}
function safeFileName(value: string): string {
  const name = value.split(/[\\/]/).pop()?.replace(/[^A-Za-z0-9._-]/g, "_").slice(0, 80) ?? "";
  return name || "attachment";
}
function decodeBase64Url(value: string): Uint8Array {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(normalized + "=".repeat((4 - normalized.length % 4) % 4));
  return Uint8Array.from(binary, (character) => character.charCodeAt(0));
}
function encodeBase64Url(value: ArrayBuffer): string {
  const bytes = new Uint8Array(value);
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}
async function signingKey(env: Env): Promise<CryptoKey> {
  if (!env.MEDIA_URL_SIGNING_SECRET || env.MEDIA_URL_SIGNING_SECRET.length < 32) {
    throw new Error("Media signing secret is not configured");
  }
  return crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(env.MEDIA_URL_SIGNING_SECRET),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign", "verify"],
  );
}
async function signPath(env: Env, path: string, expires: number): Promise<string> {
  const key = await signingKey(env);
  return encodeBase64Url(await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(path + "\n" + expires)));
}
async function verifyPath(env: Env, path: string, expires: number, signature: string): Promise<boolean> {
  const now = Math.floor(Date.now() / 1000);
  if (expires <= now || expires > now + 3600) return false;
  const key = await signingKey(env);
  try {
    return await crypto.subtle.verify("HMAC", key, decodeBase64Url(signature), new TextEncoder().encode(path + "\n" + expires));
  } catch { return false; }
}
async function authenticatedUser(request: Request, env: Env): Promise<string | null> {
  const authorization = request.headers.get("Authorization") ?? "";
  if (!/^Bearer\s+\S+/i.test(authorization)) return null;
  const response = await fetch(env.SUPABASE_URL + "/auth/v1/user", {
    headers: { apikey: env.SUPABASE_PUBLISHABLE_KEY, Authorization: authorization },
    signal: AbortSignal.timeout(10000),
  });
  if (!response.ok) return null;
  const user = await response.json() as { id?: string };
  return typeof user.id === "string" ? user.id : null;
}
async function isConversationMember(request: Request, env: Env, userId: string, conversationId: string): Promise<boolean> {
  const authorization = request.headers.get("Authorization") ?? "";
  const query = new URLSearchParams({
    select: "user_id", conversation_id: "eq." + conversationId, user_id: "eq." + userId,
    left_at: "is.null", deleted_at: "is.null", limit: "1",
  });
  const response = await fetch(env.SUPABASE_URL + "/rest/v1/conversation_members?" + query.toString(), {
    headers: { apikey: env.SUPABASE_PUBLISHABLE_KEY, Authorization: authorization },
    signal: AbortSignal.timeout(10000),
  });
  if (!response.ok) return false;
  const rows = await response.json() as Array<{ user_id: string }>;
  return rows.some((row) => row.user_id === userId);
}
async function peekStream(stream: ReadableStream<Uint8Array>): Promise<{ prefix: Uint8Array; body: ReadableStream<Uint8Array> }> {
  const reader = stream.getReader();
  const chunks: Uint8Array[] = [];
  let bufferedRemainder: Uint8Array | null = null;
  let total = 0;

  while (total < 16) {
    const next = await reader.read();
    if (next.done) break;

    const needed = 16 - total;
    if (next.value.byteLength <= needed) {
      chunks.push(next.value);
      total += next.value.byteLength;
      continue;
    }

    chunks.push(next.value.slice(0, needed));
    bufferedRemainder = next.value.slice(needed);
    total += needed;
    break;
  }

  const prefix = new Uint8Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    prefix.set(chunk, offset);
    offset += chunk.byteLength;
  }

  const body = new ReadableStream<Uint8Array>({
    start(controller) {
      if (prefix.length) controller.enqueue(prefix);
      if (bufferedRemainder?.length) controller.enqueue(bufferedRemainder);
    },
    async pull(controller) {
      const next = await reader.read();
      if (next.done) controller.close();
      else controller.enqueue(next.value);
    },
    cancel(reason) {
      return reader.cancel(reason);
    },
  });

  return { prefix, body };
}

function boundedUploadStream(
  stream: ReadableStream<Uint8Array>,
  maxBytes: number,
): { stream: ReadableStream<Uint8Array>; size: () => number } {
  const reader = stream.getReader();
  let total = 0;
  let failed = false;

  const bounded = new ReadableStream<Uint8Array>({
    async pull(controller) {
      if (failed) return;

      try {
        const next = await reader.read();
        if (next.done) {
          controller.close();
          return;
        }

        total += next.value.byteLength;
        if (total > maxBytes) {
          failed = true;
          await reader.cancel("upload exceeds size limit");
          controller.error(new Error("Upload exceeds size limit."));
          return;
        }

        controller.enqueue(next.value);
      } catch (error) {
        failed = true;
        controller.error(error);
      }
    },
    cancel(reason) {
      failed = true;
      return reader.cancel(reason);
    },
  });

  return { stream: bounded, size: () => total };
}
function hasValidMagic(mimeType: string, bytes: Uint8Array): boolean {
  const ascii = (start: number, length: number) => new TextDecoder().decode(bytes.slice(start, start + length));
  switch (mimeType) {
    case "image/jpeg": return bytes[0] === 0xff && bytes[1] === 0xd8 && bytes[2] === 0xff;
    case "image/png": return bytes.slice(0, 8).join(",") === "137,80,78,71,13,10,26,10";
    case "image/webp": return ascii(0, 4) === "RIFF" && ascii(8, 4) === "WEBP";
    case "image/gif": return ["GIF87a", "GIF89a"].includes(ascii(0, 6));
    case "video/mp4":
    case "audio/mp4": return ascii(4, 4) === "ftyp";
    case "application/pdf": return ascii(0, 5) === "%PDF-";
    case "audio/ogg": return ascii(0, 4) === "OggS";
    case "audio/webm": return bytes[0] === 0x1a && bytes[1] === 0x45 && bytes[2] === 0xdf && bytes[3] === 0xa3;
    case "audio/mpeg": return ascii(0, 3) === "ID3" || (bytes[0] === 0xff && (bytes[1] & 0xe0) === 0xe0);
    case "audio/aac": return bytes[0] === 0xff && (bytes[1] === 0xf1 || bytes[1] === 0xf9);
    default: return false;
  }
}
function validObjectPath(path: string): boolean {
  return /^[0-9a-f-]{36}\/[0-9a-f-]{36}\/[A-Za-z0-9._-]{1,120}$/.test(path);
}
async function upload(request: Request, env: Env): Promise<Response> {
  const userId = await authenticatedUser(request, env);
  if (!userId) return json({ error: "Sign in before uploading attachments." }, 401);
  const url = new URL(request.url);
  const conversationId = url.searchParams.get("conversation_id") ?? "";
  const fileName = safeFileName(url.searchParams.get("file_name") ?? "");
  const mimeType = (request.headers.get("Content-Type") ?? "").split(";")[0].trim().toLowerCase();
  const contentLengthHeader = request.headers.get("Content-Length");
  const declaredSize = contentLengthHeader === null ? null : Number(contentLengthHeader);
  if (contentLengthHeader !== null &&
      (!Number.isSafeInteger(declaredSize) || declaredSize < 1 || declaredSize > MAX_UPLOAD_BYTES)) {
    return json({ error: "Attachments must be between 1 byte and 50 MB." }, 413);
  }
  if (!request.body) return json({ error: "Upload body is missing." }, 400);
  if (!await isConversationMember(request, env, userId, conversationId)) return json({ error: "You are not an active member of this conversation." }, 403);
  const peeked = await peekStream(request.body);
  if (!hasValidMagic(mimeType, peeked.prefix)) return json({ error: "The file contents do not match the declared file type." }, 415);

  const bounded = boundedUploadStream(peeked.body, MAX_UPLOAD_BYTES);
  const storagePath = userId + "/" + conversationId + "/" + crypto.randomUUID() + "_" + fileName;

  await env.MESSENGER_MEDIA.put(storagePath, bounded.stream, {
    httpMetadata: { contentType: mimeType },
    customMetadata: { ownerId: userId, conversationId, fileName },
  });

  const actualSize = bounded.size();
  if (actualSize < 1 || actualSize > MAX_UPLOAD_BYTES) {
    await env.MESSENGER_MEDIA.delete(storagePath).catch(() => undefined);
    return json({ error: "Attachments must be between 1 byte and 50 MB." }, 413);
  }

  return json({
    storage_path: storagePath,
    file_name: fileName,
    mime_type: mimeType,
    file_size_bytes: actualSize,
  });
}
async function signDownload(request: Request, env: Env): Promise<Response> {
  const userId = await authenticatedUser(request, env);
  if (!userId) return json({ error: "Sign in to view attachments." }, 401);
  const url = new URL(request.url);
  const conversationId = url.searchParams.get("conversation_id") ?? "";
  const path = url.searchParams.get("storage_path") ?? "";
  if (!validObjectPath(path) || path.split("/")[1] !== conversationId) return json({ error: "Invalid attachment path." }, 400);
  if (!await isConversationMember(request, env, userId, conversationId)) return json({ error: "You are not an active member of this conversation." }, 403);
  const object = await env.MESSENGER_MEDIA.get(path);
  if (!object || object.customMetadata?.conversationId !== conversationId) return json({ error: "Attachment is no longer available." }, 404);
  const expires = Math.floor(Date.now() / 1000) + SIGNED_URL_SECONDS;
  const signature = await signPath(env, path, expires);
  const signed = new URL("/v1/media", url.origin);
  signed.searchParams.set("path", path);
  signed.searchParams.set("exp", String(expires));
  signed.searchParams.set("sig", signature);
  return json({ signed_url: signed.toString(), expires_at: expires });
}
async function download(request: Request, env: Env): Promise<Response> {
  const url = new URL(request.url);
  const path = url.searchParams.get("path") ?? "";
  const expires = Number(url.searchParams.get("exp") ?? 0);
  const signature = url.searchParams.get("sig") ?? "";
  if (!validObjectPath(path) || !Number.isSafeInteger(expires) || !signature || !await verifyPath(env, path, expires, signature)) {
    return json({ error: "This attachment link has expired or is invalid." }, 403);
  }
  const object = await env.MESSENGER_MEDIA.get(path);
  if (!object) return json({ error: "Attachment is no longer available." }, 404);
  const headers = new Headers(CORS_HEADERS);
  object.writeHttpMetadata(headers);
  headers.set("Content-Length", String(object.size));
  headers.set("Cache-Control", "private, max-age=60");
  headers.set("X-Content-Type-Options", "nosniff");
  headers.set("Content-Disposition", "inline");
  if (object.etag) headers.set("ETag", object.etag);
  return new Response(object.body, { headers });
}
async function deleteOwnUpload(request: Request, env: Env): Promise<Response> {
  const userId = await authenticatedUser(request, env);
  if (!userId) return json({ error: "Sign in to delete attachments." }, 401);
  const url = new URL(request.url);
  const conversationId = url.searchParams.get("conversation_id") ?? "";
  const path = url.searchParams.get("storage_path") ?? "";
  if (!validObjectPath(path) || path.split("/")[0] !== userId || path.split("/")[1] !== conversationId) return json({ error: "Invalid attachment path." }, 400);
  if (!await isConversationMember(request, env, userId, conversationId)) return json({ error: "You are not an active member of this conversation." }, 403);
  const object = await env.MESSENGER_MEDIA.get(path);
  if (object && object.customMetadata?.ownerId !== userId) return json({ error: "You cannot delete this attachment." }, 403);
  await env.MESSENGER_MEDIA.delete(path);
  return json({ success: true });
}
async function internalDelete(request: Request, env: Env): Promise<Response> {
  const supplied = request.headers.get("X-NEXO-Internal-Secret") ?? "";
  const expected = env.MEDIA_INTERNAL_SECRET ?? "";
  if (!expected || supplied.length !== expected.length) return json({ error: "Unauthorized." }, 401);
  let difference = 0;
  for (let i = 0; i < supplied.length; i++) difference |= supplied.charCodeAt(i) ^ expected.charCodeAt(i);
  if (difference !== 0) return json({ error: "Unauthorized." }, 401);
  const body = await request.json().catch(() => ({})) as { paths?: unknown };
  const paths = Array.isArray(body.paths) ? body.paths.filter((value): value is string => typeof value === "string" && validObjectPath(value)) : [];
  if (!paths.length || paths.length > 100) return json({ error: "Invalid cleanup batch." }, 400);
  await env.MESSENGER_MEDIA.delete(paths);
  return json({ success: true, deleted: paths.length });
}
export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS_HEADERS });
    try {
      const path = new URL(request.url).pathname;
      if (request.method === "GET" && path === "/health") return json({ status: "ok", service: "nexo-messenger-media" });
      if (request.method === "POST" && path === "/v1/upload") return await upload(request, env);
      if (request.method === "GET" && path === "/v1/sign") return await signDownload(request, env);
      if (request.method === "GET" && path === "/v1/media") return await download(request, env);
      if (request.method === "DELETE" && path === "/v1/delete") return await deleteOwnUpload(request, env);
      if (request.method === "POST" && path === "/v1/internal/delete") return await internalDelete(request, env);
      return json({ error: "Not found." }, 404);
    } catch (error) {
      console.error("NEXO media worker error:", error instanceof Error ? error.name : "unknown");
      return json({ error: "Media service could not complete this request." }, 500);
    }
  },
};
