from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase" / "migrations" / "20261227114000_nexo_register_post_attachment_thumbnail.sql"
FUNCTION = ROOT / "supabase" / "functions" / "nexo-post-thumbnail" / "index.ts"
RULES = ROOT / "supabase" / "functions" / "_shared" / "nexo_post_thumbnail_rules.ts"
STORAGE_VISIBILITY = ROOT / "supabase" / "migrations" / "20261227115000_nexo_posts_thumbnail_storage_visibility.sql"


def main() -> None:
    sql = MIGRATION.read_text(encoding="utf-8").lower()
    function = FUNCTION.read_text(encoding="utf-8")
    rules = RULES.read_text(encoding="utf-8")
    cleanup_worker = (ROOT / "supabase" / "functions" / "nexo-message-expiry-worker" / "index.ts").read_text(encoding="utf-8")
    storage_visibility = STORAGE_VISIBILITY.read_text(encoding="utf-8").lower()
    feed_screen = (ROOT / "app" / "src" / "main" / "java" / "com" / "nexo" / "community" / "LiveFeedScreen.kt").read_text(encoding="utf-8")

    for token in [
        "nexo_posts_register_attachment_thumbnail(",
        "security definer",
        "set search_path = ''",
        "current_setting('request.jwt.claim.role', true) is distinct from 'service_role'",
        "v_post_status <> 'active'",
        "v_original_size not between 1 and 5242880",
        "p_file_size_bytes is null or p_file_size_bytes not between 1 and 5242880",
        "p_mime_type is distinct from 'image/jpeg'",
        "p_storage_path is null or p_storage_path !~",
        "p_storage_path !~",
        "from storage.objects",
        "thumbnail_storage_path = p_storage_path",
        "revoke all on function public.nexo_posts_register_attachment_thumbnail(uuid,text,text,bigint,integer,integer)",
        "to service_role",
    ]:
        assert token in sql, f"missing service-only thumbnail registration contract: {token}"

    for token in [
        "verify_jwt",
        "auth.getuser()",
        "nexo_auth_sessions_get_my",
        'post.status !== "active"',
        "isSafeSourceImage(originalBytes.byteLength",
        "isSafeThumbnailOutput(outputBytes.byteLength",
        '.eq("author_id", userId)',
        'from("nexo-post-media")',
        "nexo_posts_register_attachment_thumbnail",
        "magick-wasm@0.0.47",
        "image.resize(480, 480)",
        "uploadedPath",
        ".info(attachment.storage_path)",
        "sourceInfo.size",
    ]:
        assert token.lower() in function.lower(), f"missing trusted processor contract: {token}"

    assert "sharp" not in function.lower(), "native image processing dependency is not supported in Supabase Edge Functions"
    assert "MAX_THUMBNAIL_SOURCE_BYTES = 5 * 1024 * 1024" in rules
    assert "MAX_THUMBNAIL_OUTPUT_BYTES = 5 * 1024 * 1024" in rules
    assert "MAX_SOURCE_PIXELS = 8_000_000" in rules
    assert "buildPostThumbnailPath" in rules
    assert "drop policy" not in sql and "create policy" not in sql
    for token in [
        "private.nexo_posts_can_view_media(p_storage_path text)",
        "security definer",
        "set search_path = ''",
        "a.storage_path = p_storage_path",
        "a.thumbnail_storage_bucket = 'nexo-post-media'",
        "a.thumbnail_storage_path = p_storage_path",
        "public.nexo_posts_can_view_post(a.post_id)",
    ]:
        assert token in storage_visibility, f"missing private Storage thumbnail authorization contract: {token}"
    assert "create policy" not in storage_visibility and "drop policy" not in storage_visibility
    assert "delete from storage.objects" not in sql
    normalized_cleanup = cleanup_worker.replace(" ", "").replace("\\n", "")
    assert "thumbnail_storage_bucket,thumbnail_storage_path" in normalized_cleanup, "deleted-post cleanup must include thumbnail objects"
    assert "postMediaPaths.push(item.thumbnail_storage_path)" in cleanup_worker
    feed_collage = (ROOT / "app" / "src" / "main" / "java" / "com" / "nexo" / "community" / "NexoFeedFacebookComponents.kt").read_text(encoding="utf-8")
    assert "model = media.thumbnailSignedUrl ?: media.signedUrl" in feed_screen, "feed mixed-media photo layout must prefer thumbnails"
    assert "model = media.thumbnailSignedUrl ?: media.signedUrl" in feed_collage, "feed collage photo layout must prefer thumbnails"
    assert "if (media.signedUrl.isNullOrBlank())" in feed_screen, "full media viewer must continue requiring the original signed URL"
    print("Trusted post-thumbnail processor and service-role registration guards passed.")


if __name__ == "__main__":
    main()
