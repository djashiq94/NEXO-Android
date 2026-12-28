import { createClient } from "https://esm.sh/@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const supabase = createClient(SUPABASE_URL, SERVICE_ROLE_KEY, {
  auth: { persistSession: false },
});

function requestRole(request: Request): string | null {
  const token = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  try {
    const payloadPart = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const payload = JSON.parse(atob(payloadPart + "=".repeat((4 - payloadPart.length % 4) % 4)));
    return payload.role || null;
  } catch {
    return null;
  }
}

Deno.serve(async (request: Request) => {
  if (request.method !== "POST") {
    return Response.json({ error: "Method not allowed" }, { status: 405 });
  }
  if (requestRole(request) !== "service_role") {
    return Response.json({ error: "Unauthorized" }, { status: 401 });
  }

  try {
    const cleanupCutoff = new Date().toISOString();
    // Expired messages and "delete for everyone" tombstones both need their
    // private attachment objects removed before their rows are purged.
    // "Delete for me" only writes message_deletions and is intentionally excluded.
    const cleanupFilter = `expires_at.lte.${cleanupCutoff},deleted_at.not.is.null`;
    const { data: pendingCleanup, error: messageError } = await supabase
      .from("messages")
      .select("id")
      .or(cleanupFilter)
      .order("created_at", { ascending: true })
      .order("id", { ascending: true })
      .limit(100);
    if (messageError) throw messageError;
    const ids = (pendingCleanup || []).map((row: { id: string }) => row.id);
    let deletedFiles = 0;
    let deletedMessages = 0;

    if (ids.length) {
      const { data: attachments, error: attachmentError } = await supabase
        .from("message_attachments")
        .select("storage_bucket,storage_path")
        .in("message_id", ids);
      if (attachmentError) throw attachmentError;

      const grouped = new Map<string, string[]>();
      for (const item of attachments || []) {
        if (!item.storage_bucket || !item.storage_path) continue;
        const paths = grouped.get(item.storage_bucket) || [];
        paths.push(item.storage_path);
        grouped.set(item.storage_bucket, paths);
      }

      for (const [bucket, paths] of grouped.entries()) {
        for (let offset = 0; offset < paths.length; offset += 100) {
          const chunk = paths.slice(offset, offset + 100);
          if (bucket === "nexo-r2") {
            const workerUrl = (Deno.env.get("NEXO_MESSENGER_MEDIA_WORKER_URL") || "").replace(/\\/+$/, "");
            const internalSecret = Deno.env.get("NEXO_MESSENGER_MEDIA_INTERNAL_SECRET") || "";
            if (!workerUrl || !internalSecret) throw new Error("Cloudflare R2 cleanup is not configured");
            const response = await fetch(`${workerUrl}/v1/internal/delete`, {
              method: "POST",
              headers: { "Content-Type": "application/json", "X-NEXO-Internal-Secret": internalSecret },
              body: JSON.stringify({ paths: chunk }),
            });
            if (!response.ok) throw new Error("Cloudflare R2 attachment cleanup failed");
            deletedFiles += chunk.length;
          } else if (bucket === "nexo-message-media") {
            const { error } = await supabase.storage.from(bucket).remove(chunk);
            if (error) throw new Error("Expired attachment cleanup failed");
            deletedFiles += chunk.length;
          } else {
            throw new Error("Unexpected message attachment storage bucket");
          }
        }
      }

      const { data: deleted, error: deleteError } = await supabase
        .from("messages")
        .delete()
        .in("id", ids)
        .or(cleanupFilter)
        .select("id");
      if (deleteError) throw deleteError;
      deletedMessages = deleted?.length || 0;
    }

    // Soft-deleted posts retain their post row, but their private media is no
    // longer viewable and should not remain in Storage indefinitely. Keep
    // attachment metadata until every corresponding object removal succeeds,
    // so a failed Storage request is retried by the next scheduled run.
    const { data: deletedPosts, error: postError } = await supabase
      .from("posts")
      .select("id")
      .eq("status", "deleted")
      .not("deleted_at", "is", null)
      .order("deleted_at", { ascending: true })
      .order("id", { ascending: true })
      .limit(100);
    if (postError) throw postError;

    const postIds = (deletedPosts || []).map((row: { id: string }) => row.id);
    let deletedPostFiles = 0;
    let deletedPostAttachments = 0;

    if (postIds.length) {
      const { data: postAttachments, error: postAttachmentError } = await supabase
        .from("post_attachments")
        .select("id,post_id,storage_bucket,storage_path,thumbnail_storage_bucket,thumbnail_storage_path")
        .in("post_id", postIds);
      if (postAttachmentError) throw postAttachmentError;

      const attachmentIds: string[] = [];
      const postMediaPaths: string[] = [];
      for (const item of postAttachments || []) {
        if (item.storage_bucket !== "nexo-post-media" || !item.storage_path) {
          throw new Error("Unexpected post media storage location");
        }
        attachmentIds.push(item.id);
        postMediaPaths.push(item.storage_path);

        if (item.thumbnail_storage_path) {
          const expectedPrefix = item.storage_path.split("/").slice(0, 2).join("/") + "/thumb_";
          if (item.thumbnail_storage_bucket !== "nexo-post-media" ||
              !item.thumbnail_storage_path.startsWith(expectedPrefix)) {
            throw new Error("Unexpected post thumbnail storage location");
          }
          postMediaPaths.push(item.thumbnail_storage_path);
        } else if (item.thumbnail_storage_bucket) {
          throw new Error("Incomplete post thumbnail storage metadata");
        }
      }

      for (let offset = 0; offset < postMediaPaths.length; offset += 100) {
        const chunk = postMediaPaths.slice(offset, offset + 100);
        const { error } = await supabase.storage.from("nexo-post-media").remove(chunk);
        if (error) throw new Error("Deleted post media cleanup failed");
        deletedPostFiles += chunk.length;
      }

      // Remove metadata only after all Storage removals succeeded. If removal
      // fails, both the object path and metadata remain available for retry.
      if (attachmentIds.length) {
        const { data: removedAttachments, error: metadataError } = await supabase
          .from("post_attachments")
          .delete()
          .in("id", attachmentIds)
          .select("id");
        if (metadataError) throw metadataError;
        deletedPostAttachments = removedAttachments?.length || 0;
      }
    }

    // Comment media is queued transactionally when a comment or its
    // parent post becomes unavailable. Process the queue through Storage's
    // API (never delete storage.objects rows directly) and retain queue rows
    // until both object removal and metadata cleanup succeed.
    const { data: pendingCommentMedia, error: commentMediaError } = await supabase
      .from("post_comment_media_cleanup_queue")
      .select("id,storage_bucket,storage_path")
      .order("created_at", { ascending: true })
      .order("id", { ascending: true })
      .limit(100);
    if (commentMediaError) throw commentMediaError;

    const commentCleanupRows = pendingCommentMedia || [];
    const commentCleanupIds = commentCleanupRows.map((row: { id: string }) => row.id);
    const commentMediaPaths = commentCleanupRows.map((row: {
      storage_bucket: string;
      storage_path: string;
    }) => {
      if (row.storage_bucket !== "nexo-comment-media") {
        throw new Error("Unexpected comment media storage location");
      }
      return row.storage_path;
    });

    let deletedCommentMediaFiles = 0;
    let deletedCommentAttachments = 0;
    let clearedCommentMediaQueueRows = 0;

    for (let offset = 0; offset < commentMediaPaths.length; offset += 100) {
      const chunk = commentMediaPaths.slice(offset, offset + 100);
      const { error } = await supabase.storage.from("nexo-comment-media").remove(chunk);
      if (error) throw new Error("Comment media cleanup failed");
      deletedCommentMediaFiles += chunk.length;
    }

    if (commentMediaPaths.length) {
      const { data: removedAttachments, error: attachmentCleanupError } = await supabase
        .from("post_comment_attachments")
        .delete()
        .in("storage_path", commentMediaPaths)
        .select("id");
      if (attachmentCleanupError) throw attachmentCleanupError;
      deletedCommentAttachments = removedAttachments?.length || 0;
    }

    if (commentCleanupIds.length) {
      const { data: clearedQueueRows, error: queueCleanupError } = await supabase
        .from("post_comment_media_cleanup_queue")
        .delete()
        .in("id", commentCleanupIds)
        .select("id");
      if (queueCleanupError) throw queueCleanupError;
      clearedCommentMediaQueueRows = clearedQueueRows?.length || 0;
    }

    // Uploads are registered immediately after Storage completes. Sweep
    // unregistered objects older than one hour to recover from app termination
    // or cancellation between upload and metadata registration.
    const orphanCutoff = new Date(Date.now() - 60 * 60 * 1000).toISOString();
    const { data: orphanRows, error: orphanLookupError } = await supabase.rpc(
      "nexo_comments_get_orphan_media_paths",
      { p_older_than: orphanCutoff, p_limit: 100 },
    );
    if (orphanLookupError) throw orphanLookupError;
    const orphanCommentMediaPaths = (orphanRows || []).map(
      (row: { storage_path: string }) => row.storage_path,
    );
    let deletedOrphanCommentMediaFiles = 0;
    for (let offset = 0; offset < orphanCommentMediaPaths.length; offset += 100) {
      const chunk = orphanCommentMediaPaths.slice(offset, offset + 100);
      const { error } = await supabase.storage.from("nexo-comment-media").remove(chunk);
      if (error) throw new Error("Abandoned comment media cleanup failed");
      deletedOrphanCommentMediaFiles += chunk.length;
    }

    return Response.json({
      success: true,
      deleted_messages: deletedMessages,
      deleted_message_files: deletedFiles,
      processed_deleted_posts: postIds.length,
      deleted_post_files: deletedPostFiles,
      deleted_post_attachments: deletedPostAttachments,
      queued_comment_media: commentCleanupRows.length,
      deleted_comment_media_files: deletedCommentMediaFiles,
      deleted_comment_attachments: deletedCommentAttachments,
      cleared_comment_media_queue_rows: clearedCommentMediaQueueRows,
      deleted_orphan_comment_media_files: deletedOrphanCommentMediaFiles,
    });
  } catch {
    return Response.json({ success: false, error: "Message expiry cleanup failed" }, { status: 500 });
  }
});
