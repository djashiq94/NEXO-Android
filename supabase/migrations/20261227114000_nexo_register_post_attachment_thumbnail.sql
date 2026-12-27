-- Narrow service-role-only registration for server-generated post thumbnails.
-- Depends on the additive thumbnail metadata contract in 20261227112000.
begin;

create or replace function public.nexo_posts_register_attachment_thumbnail(
  p_attachment_id uuid,
  p_storage_path text,
  p_mime_type text,
  p_file_size_bytes bigint,
  p_width integer,
  p_height integer
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_author_id uuid;
  v_post_id uuid;
  v_original_mime_type text;
  v_original_size bigint;
  v_post_status text;
  v_deleted_at timestamptz;
begin
  if current_setting('request.jwt.claim.role', true) is distinct from 'service_role' then
    raise exception 'Service role required';
  end if;

  if p_mime_type is distinct from 'image/jpeg'
     or p_file_size_bytes is null or p_file_size_bytes not between 1 and 5242880
     or p_width is null or p_width not between 1 and 4096
     or p_height is null or p_height not between 1 and 4096 then
    raise exception 'Invalid post thumbnail metadata';
  end if;

  select a.author_id, a.post_id, a.mime_type, a.file_size_bytes
    into v_author_id, v_post_id, v_original_mime_type, v_original_size
  from public.post_attachments a
  where a.id = p_attachment_id;

  if not found then
    raise exception 'Post attachment unavailable';
  end if;

  if v_original_mime_type not in ('image/jpeg','image/png','image/webp')
     or v_original_size not between 1 and 5242880 then
    raise exception 'Original image is outside thumbnail processing limits';
  end if;

  if p_storage_path is null or p_storage_path !~ (
    '^' || v_author_id::text || '/' || v_post_id::text ||
    '/thumb_[A-Za-z0-9._-]{1,180}$'
  ) then
    raise exception 'Invalid post thumbnail path';
  end if;

  select p.status, p.deleted_at
    into v_post_status, v_deleted_at
  from public.posts p
  where p.id = v_post_id
    and p.author_id = v_author_id;

  if not found or v_post_status <> 'active' or v_deleted_at is not null then
    raise exception 'Post is unavailable for thumbnail registration';
  end if;

  if not exists (
    select 1
    from storage.objects o
    where o.bucket_id = 'nexo-post-media'
      and o.name = p_storage_path
  ) then
    raise exception 'Uploaded thumbnail object was not found';
  end if;

  update public.post_attachments
  set thumbnail_storage_bucket = 'nexo-post-media',
      thumbnail_storage_path = p_storage_path,
      thumbnail_mime_type = p_mime_type,
      thumbnail_file_size_bytes = p_file_size_bytes,
      thumbnail_width = p_width,
      thumbnail_height = p_height
  where id = p_attachment_id;

  return found;
end;
$function$;

revoke all on function public.nexo_posts_register_attachment_thumbnail(uuid,text,text,bigint,integer,integer)
  from public, anon, authenticated;
grant execute on function public.nexo_posts_register_attachment_thumbnail(uuid,text,text,bigint,integer,integer)
  to service_role;

commit;
