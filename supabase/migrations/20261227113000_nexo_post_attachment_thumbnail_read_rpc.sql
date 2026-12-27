-- Authorized metadata projection for persistent post attachment thumbnails.
-- This RPC never returns a thumbnail path unless the caller can currently view
-- the parent post. Storage remains private; clients must sign the returned path
-- through the existing authorized Supabase Storage client flow.

begin;

create or replace function public.nexo_posts_get_attachment_thumbnails(p_post_id uuid)
returns table(
  attachment_id uuid,
  thumbnail_storage_bucket text,
  thumbnail_storage_path text,
  thumbnail_mime_type text,
  thumbnail_file_size_bytes bigint,
  thumbnail_width integer,
  thumbnail_height integer
)
language sql
stable
security definer
set search_path = ''
as $function$
  select
    a.id,
    a.thumbnail_storage_bucket,
    a.thumbnail_storage_path,
    a.thumbnail_mime_type,
    a.thumbnail_file_size_bytes,
    a.thumbnail_width,
    a.thumbnail_height
  from public.post_attachments a
  where a.post_id = p_post_id
    and a.thumbnail_storage_path is not null
    and public.nexo_posts_can_view_post(p_post_id)
  order by a.sort_order, a.created_at, a.id;
$function$;

revoke all on function public.nexo_posts_get_attachment_thumbnails(uuid) from public, anon;
grant execute on function public.nexo_posts_get_attachment_thumbnails(uuid) to authenticated;

commit;
