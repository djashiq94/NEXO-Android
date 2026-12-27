-- Extend the existing private post-media Storage predicate to cover
-- server-generated thumbnail paths without changing bucket policy scope.
-- Depends on 20261227112000 thumbnail metadata columns.
begin;

create or replace function private.nexo_posts_can_view_media(p_storage_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select exists (
    select 1
    from public.post_attachments a
    where a.storage_bucket = 'nexo-post-media'
      and (
        a.storage_path = p_storage_path
        or (
          a.thumbnail_storage_bucket = 'nexo-post-media'
          and a.thumbnail_storage_path = p_storage_path
        )
      )
      and public.nexo_posts_can_view_post(a.post_id)
  );
$function$;

commit;
