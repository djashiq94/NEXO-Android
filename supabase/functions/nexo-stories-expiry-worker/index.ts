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
    const payload = JSON.parse(
      atob(payloadPart + "=".repeat((4 - (payloadPart.length % 4)) % 4)),
    );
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
    const cutoff = new Date().toISOString();
    const cleanupFilter = `expires_at.lte.${cutoff},deleted_at.not.is.null`;

    const { data: pending, error: pendingError } = await supabase
      .from("stories")
      .select("id,media_path")
      .or(cleanupFilter)
      .order("expires_at", { ascending: true })
      .order("id", { ascending: true })
      .limit(100);

    if (pendingError) throw pendingError;

    const rows = pending || [];
    const ids = rows.map((row: { id: string }) => row.id);
    const mediaPaths = [...new Set(
      rows
        .map((row: { media_path: string | null }) => row.media_path)
        .filter((path: string | null): path is string => Boolean(path)),
    )];

    let deletedFiles = 0;
    let deletedStories = 0;

    // Remove private media first. If Storage fails, leave the story metadata
    // intact so the next scheduled invocation can retry safely.
    for (let offset = 0; offset < mediaPaths.length; offset += 100) {
      const chunk = mediaPaths.slice(offset, offset + 100);
      const { error } = await supabase.storage.from("nexo-story-media").remove(chunk);
      if (error) throw new Error("Story media cleanup failed");
      deletedFiles += chunk.length;
    }

    if (ids.length) {
      const { data: deleted, error: deleteError } = await supabase
        .from("stories")
        .delete()
        .in("id", ids)
        .or(cleanupFilter)
        .select("id");

      if (deleteError) throw deleteError;
      deletedStories = deleted?.length || 0;
    }

    return Response.json({
      success: true,
      processed_stories: ids.length,
      deleted_stories: deletedStories,
      deleted_story_files: deletedFiles,
    });
  } catch {
    return Response.json(
      { success: false, error: "Story expiry cleanup failed" },
      { status: 500 },
    );
  }
});
