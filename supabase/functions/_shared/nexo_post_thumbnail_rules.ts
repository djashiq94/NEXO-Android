export const MAX_THUMBNAIL_SOURCE_BYTES = 5 * 1024 * 1024;
export const MAX_THUMBNAIL_OUTPUT_BYTES = 5 * 1024 * 1024;
export const MAX_SOURCE_DIMENSION = 8192;
export const MAX_SOURCE_PIXELS = 16_000_000;
export const THUMBNAIL_MAX_EDGE = 480;

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export function isUuid(value: unknown): value is string {
  return typeof value === "string" && UUID_PATTERN.test(value);
}

export function isSupportedPostImageMime(value: unknown): value is "image/jpeg" | "image/png" | "image/webp" {
  return value === "image/jpeg" || value === "image/png" || value === "image/webp";
}

export function isSafeSourceImage(bytes: number, width: number, height: number): boolean {
  return Number.isSafeInteger(bytes) && bytes > 0 && bytes <= MAX_THUMBNAIL_SOURCE_BYTES &&
    Number.isSafeInteger(width) && Number.isSafeInteger(height) &&
    width > 0 && height > 0 &&
    width <= MAX_SOURCE_DIMENSION && height <= MAX_SOURCE_DIMENSION &&
    width * height <= MAX_SOURCE_PIXELS;
}

export function isSafeThumbnailOutput(bytes: number, width: number, height: number): boolean {
  return Number.isSafeInteger(bytes) && bytes > 0 && bytes <= MAX_THUMBNAIL_OUTPUT_BYTES &&
    Number.isSafeInteger(width) && Number.isSafeInteger(height) &&
    width > 0 && height > 0 && width <= THUMBNAIL_MAX_EDGE &&
    height <= THUMBNAIL_MAX_EDGE;
}

export function buildPostThumbnailPath(userId: string, postId: string, attachmentId: string): string {
  if (!isUuid(userId) || !isUuid(postId) || !isUuid(attachmentId)) {
    throw new Error("Invalid post thumbnail identity.");
  }
  return `${userId}/${postId}/thumb_${attachmentId}.jpg`;
}
