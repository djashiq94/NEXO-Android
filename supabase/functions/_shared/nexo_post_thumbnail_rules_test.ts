import {
  buildPostThumbnailPath,
  isSafeSourceImage,
  isSafeThumbnailOutput,
  isSupportedPostImageMime,
  isUuid,
  MAX_THUMBNAIL_SOURCE_BYTES,
  MAX_THUMBNAIL_OUTPUT_BYTES,
} from "./nexo_post_thumbnail_rules.ts";

Deno.test("accepts UUID identities and rejects malformed values", () => {
  if (!isUuid("2b4d5e6f-1234-4234-9234-123456789abc")) throw new Error("valid UUID rejected");
  if (isUuid("../another-user")) throw new Error("path input accepted as UUID");
  if (isUuid(null)) throw new Error("null accepted as UUID");
});

Deno.test("allows only supported post image MIME types", () => {
  for (const mime of ["image/jpeg", "image/png", "image/webp"]) {
    if (!isSupportedPostImageMime(mime)) throw new Error(`MIME rejected: ${mime}`);
  }
  for (const mime of ["video/mp4", "image/gif", "application/pdf"]) {
    if (isSupportedPostImageMime(mime)) throw new Error(`MIME accepted: ${mime}`);
  }
});

Deno.test("enforces source byte, dimension and pixel budgets", () => {
  if (!isSafeSourceImage(1, 1, 1)) throw new Error("minimum source rejected");
  if (!isSafeSourceImage(MAX_THUMBNAIL_SOURCE_BYTES, 2800, 2800)) throw new Error("valid source rejected");
  if (isSafeSourceImage(MAX_THUMBNAIL_SOURCE_BYTES + 1, 100, 100)) throw new Error("oversized source accepted");
  if (isSafeSourceImage(100, 8193, 1)) throw new Error("oversized width accepted");
  if (isSafeSourceImage(100, 3000, 3000)) throw new Error("pixel budget exceeded");
  if (isSafeSourceImage(100, 0, 10)) throw new Error("zero dimension accepted");
});

Deno.test("enforces thumbnail output byte and dimension budgets", () => {
  if (!isSafeThumbnailOutput(1, 480, 320)) throw new Error("valid output rejected");
  if (isSafeThumbnailOutput(MAX_THUMBNAIL_OUTPUT_BYTES + 1, 320, 240)) throw new Error("oversized output accepted");
  if (isSafeThumbnailOutput(100, 481, 240)) throw new Error("oversized output width accepted");
  if (isSafeThumbnailOutput(100, 320, 0)) throw new Error("zero output dimension accepted");
});

Deno.test("builds a fixed author/post-scoped derivative path", () => {
  const path = buildPostThumbnailPath(
    "2b4d5e6f-1234-4234-9234-123456789abc",
    "3c5e6f70-2345-4345-a345-23456789abcd",
    "4d6f7081-3456-4456-b456-3456789abcde",
  );
  if (path !== "2b4d5e6f-1234-4234-9234-123456789abc/3c5e6f70-2345-4345-a345-23456789abcd/thumb_4d6f7081-3456-4456-b456-3456789abcde.jpg") {
    throw new Error("thumbnail path contract changed");
  }
  let rejected = false;
  try {
    buildPostThumbnailPath("../bad", "3c5e6f70-2345-4345-a345-23456789abcd", "4d6f7081-3456-4456-b456-3456789abcde");
  } catch {
    rejected = true;
  }
  if (!rejected) throw new Error("invalid identity accepted for path");
});
