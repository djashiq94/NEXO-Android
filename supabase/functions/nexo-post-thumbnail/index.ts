import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
import {
  buildPostThumbnailPath,
  isSafeSourceImage,
  isSafeThumbnailOutput,
  isSupportedPostImageMime,
  isUuid,
  MAX_THUMBNAIL_SOURCE_BYTES,
} from "../_shared/nexo_post_thumbnail_rules.ts";
import { ImageMagick, initializeImageMagick, MagickFormat } from "npm:@imagemagick/magick-wasm@0.0.47";

const wasmSpecifier = "npm:@imagemagick/magick-wasm@0.0.47";

type ProfileRecord = { account_status: string | null };
type AttachmentRecord = {
  id: string;
  post_id: string;
  author_id: string;
  mime_type: string;
  file_size_bytes: number;
  storage_bucket: string;
  storage_path: string;
  thumbnail_storage_path: string | null;
};
type PostRecord = {
  author_id: string;
  status: string;
  deleted_at: string | null;
};
const wasmBytes = await Deno.readFile(
  new URL("magick.wasm", import.meta.resolve(wasmSpecifier)),
);
await initializeImageMagick(wasmBytes);

// Deploy this authenticated endpoint with verify_jwt = true.
const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", "Cache-Control": "no-store" },
  });

const env = (name: string): string => {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing server configuration: ${name}`);
  return value;
};

Deno.serve(async (request: Request) => {
  if (request.method !== "POST") return json({ error: "Method not allowed." }, 405);

  let uploadedPath: string | null = null;
  let admin: ReturnType<typeof createClient> | null = null;

  try {
    const authorization = request.headers.get("Authorization") ?? "";
    if (!/^Bearer\s+\S+$/i.test(authorization)) {
      return json({ error: "Sign in to continue." }, 401);
    }
    if (Number(request.headers.get("content-length") ?? "0") > 4096) {
      return json({ error: "Request is too large." }, 413);
    }

    const supabaseUrl = env("SUPABASE_URL");
    const anonKey = env("SUPABASE_ANON_KEY");
    const serviceRoleKey = env("SUPABASE_SERVICE_ROLE_KEY");
    const authClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await authClient.auth.getUser();
    if (authError || !authData.user) {
      return json({ error: "Your session has expired. Sign in again." }, 401);
    }

    // Reject revoked sessions before crossing into service-role operations.
    const { error: sessionError } = await authClient.rpc(
      "nexo_auth_sessions_get_my",
      { p_limit: 1, p_offset: 0 },
    );
    if (sessionError) return json({ error: "Your session is no longer active." }, 401);

    admin = createClient(supabaseUrl, serviceRoleKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    const body = await request.json().catch(() => ({}));
    const attachmentId = body?.attachment_id;
    if (!isUuid(attachmentId)) {
      return json({ error: "A valid attachment ID is required." }, 400);
    }

    const userId = authData.user.id;
    const { data: profileData, error: profileError } = await admin
      .from("profiles")
      .select("account_status")
      .eq("id", userId)
      .maybeSingle();
    if (profileError) throw profileError;
    const profile = profileData as ProfileRecord | null;
    if (!profile || profile.account_status !== "active") {
      return json({ error: "This account cannot process post media." }, 403);
    }

    const { data: attachmentData, error: attachmentError } = await admin
      .from("post_attachments")
      .select("id,post_id,author_id,mime_type,file_size_bytes,storage_bucket,storage_path,thumbnail_storage_path")
      .eq("id", attachmentId)
      .eq("author_id", userId)
      .maybeSingle();
    if (attachmentError) throw attachmentError;
    const attachment = attachmentData as AttachmentRecord | null;
    if (!attachment || attachment.storage_bucket !== "nexo-post-media" ||
        !isSupportedPostImageMime(attachment.mime_type)) {
      return json({ error: "Post image attachment is unavailable." }, 404);
    }

    const { data: postData, error: postError } = await admin
      .from("posts")
      .select("author_id,status,deleted_at")
      .eq("id", attachment.post_id)
      .maybeSingle();
    if (postError) throw postError;
    const post = postData as PostRecord | null;
    if (!post || post.author_id !== userId ||
        post.status !== "active" || post.deleted_at !== null) {
      return json({ error: "Post is unavailable." }, 404);
    }

    const thumbnailPath = buildPostThumbnailPath(userId, attachment.post_id, attachment.id);
    if (attachment.thumbnail_storage_path === thumbnailPath) {
      const { data: existingObject, error: existingError } = await admin.storage
        .from("nexo-post-media")
        .info(thumbnailPath);
      if (!existingError && existingObject) {
        return json({ generated: true, already_exists: true });
      }
    }

    if (attachment.file_size_bytes > MAX_THUMBNAIL_SOURCE_BYTES) {
      return json({ generated: false, reason: "source_too_large" }, 202);
    }

    // Check authoritative Storage metadata before downloading bytes. This prevents
    // a client-supplied attachment size from causing an oversized object download.
    const { data: sourceInfo, error: sourceInfoError } = await admin.storage
      .from("nexo-post-media")
      .info(attachment.storage_path);
    if (sourceInfoError || !sourceInfo) {
      return json({ error: "Original post image could not be loaded." }, 404);
    }
    const actualSourceSize = Number(sourceInfo.size);
    if (!Number.isSafeInteger(actualSourceSize) || actualSourceSize < 1 ||
        actualSourceSize > MAX_THUMBNAIL_SOURCE_BYTES ||
        actualSourceSize !== Number(attachment.file_size_bytes)) {
      return json({ generated: false, reason: "source_size_mismatch" }, 202);
    }

    const { data: original, error: downloadError } = await admin.storage
      .from("nexo-post-media")
      .download(attachment.storage_path);
    if (downloadError || !original || original.size !== actualSourceSize) {
      return json({ error: "Original post image could not be loaded." }, 404);
    }

    const originalBytes = new Uint8Array(await original.arrayBuffer());
    const transformed = await ImageMagick.read(originalBytes, async (image) => {
      const sourceWidth = image.width;
      const sourceHeight = image.height;
      if (!isSafeSourceImage(originalBytes.byteLength, sourceWidth, sourceHeight)) {
        throw new Error("Source image dimensions exceed the thumbnail processing limits.");
      }

      const sourceFormat = String(image.format).toUpperCase();
      const expectedFormats: Record<string, string> = {
        "image/jpeg": "JPEG",
        "image/png": "PNG",
        "image/webp": "WEBP",
      };
      if (sourceFormat !== expectedFormats[attachment.mime_type]) {
        throw new Error("Image bytes do not match the registered MIME type.");
      }

      image.resize(480, 480);
      image.quality = 80;
      const outputBytes = await new Promise<Uint8Array>((resolve) => {
        image.write(MagickFormat.Jpeg, (data) => resolve(new Uint8Array(data)));
      });
      const width = image.width;
      const height = image.height;
      if (!isSafeThumbnailOutput(outputBytes.byteLength, width, height)) {
        throw new Error("Generated thumbnail is outside the allowed output limits.");
      }
      return { bytes: outputBytes, width, height };
    });

    const { error: uploadError } = await admin.storage
      .from("nexo-post-media")
      .upload(thumbnailPath, transformed.bytes, {
        contentType: "image/jpeg",
        cacheControl: "31536000",
        upsert: true,
      });
    if (uploadError) throw uploadError;
    uploadedPath = thumbnailPath;

    const { data: registered, error: registerError } = await (admin as any).rpc(
      "nexo_posts_register_attachment_thumbnail",
      {
        p_attachment_id: attachment.id,
        p_storage_path: thumbnailPath,
        p_mime_type: "image/jpeg",
        p_file_size_bytes: transformed.bytes.byteLength,
        p_width: transformed.width,
        p_height: transformed.height,
      },
    );
    if (registerError || registered !== true) {
      throw registerError ?? new Error("Thumbnail metadata registration was rejected.");
    }

    uploadedPath = null;
    return json({
      generated: true,
      width: transformed.width,
      height: transformed.height,
      file_size_bytes: transformed.bytes.byteLength,
    });
  } catch (error) {
    if (uploadedPath && admin) {
      try {
        await admin.storage.from("nexo-post-media").remove([uploadedPath]);
      } catch {
        // Preserve the processing/registration failure; cleanup can be retried.
      }
    }
    console.error("[nexo-post-thumbnail] processing failed", error);
    return json({ error: "Post thumbnail generation failed." }, 500);
  }
});
