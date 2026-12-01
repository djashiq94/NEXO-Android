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
    if (!pendingCleanup?.length) {
      return Response.json({ success: true, deleted_messages: 0, deleted_files: 0 });
    }

    const ids = pendingCleanup.map((row: { id: string }) => row.id);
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

    let deletedFiles = 0;
    for (const [bucket, paths] of grouped.entries()) {
      for (let offset = 0; offset < paths.length; offset += 100) {
        const chunk = paths.slice(offset, offset + 100);
        const { error } = await supabase.storage.from(bucket).remove(chunk);
        if (error) throw new Error("Expired attachment cleanup failed");
        deletedFiles += chunk.length;
      }
    }

    const { data: deleted, error: deleteError } = await supabase
      .from("messages")
      .delete()
      .in("id", ids)
      .lte("expires_at", new Date().toISOString())
      .select("id");
    if (deleteError) throw deleteError;

    return Response.json({
      success: true,
      deleted_messages: deleted?.length || 0,
      deleted_files: deletedFiles,
    });
  } catch {
    return Response.json({ success: false, error: "Message expiry cleanup failed" }, { status: 500 });
  }
});
