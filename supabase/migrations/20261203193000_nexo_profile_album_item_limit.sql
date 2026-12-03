-- Bound album size to the UI's fully loaded/reorderable page and serialize
-- concurrent uploads by locking the album row.
begin;

create or replace function public.nexo_profile_albums_register_item(
  p_album_id uuid,
  p_storage_path text,
  p_file_name text,
  p_mime_type text,
  p_file_size_bytes bigint,
  p_sort_order integer default 0
)
returns uuid
language plpgsql
security definer
set search_path=''
as $$
declare
  v_user_id uuid:=auth.uid();
  v_item_id uuid;
  v_count integer;
  v_next_order integer;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if p_mime_type not in ('image/jpeg','image/png','image/webp','image/gif')
     or p_file_size_bytes not between 1 and 26214400
     or p_sort_order not between 0 and 999
     or p_file_name is null or char_length(p_file_name) not between 1 and 180
     or p_file_name !~ '^[A-Za-z0-9._-]+$' then
    raise exception 'Unsupported photo or file size' using errcode='22023';
  end if;
  if p_storage_path !~ ('^'||v_user_id::text||'/'||p_album_id::text||'/[A-Za-z0-9._-]{1,180}$')
     or not public.nexo_profile_albums_can_upload(p_storage_path) then
    raise exception 'Invalid album upload path' using errcode='42501';
  end if;

  perform 1 from public.profile_photo_albums a
   where a.id=p_album_id and a.owner_id=v_user_id
   for update;
  if not found then raise exception 'Album unavailable' using errcode='42501'; end if;

  select pg_catalog.count(*)::integer into v_count
    from public.profile_photo_album_items i where i.album_id=p_album_id;
  if v_count>=200 then raise exception 'An album can contain up to 200 photos' using errcode='22023'; end if;
  v_next_order:=v_count;

  if not exists(
    select 1 from storage.objects o
    where o.bucket_id='nexo-profile-album-media' and o.name=p_storage_path
  ) then raise exception 'Uploaded photo object was not found' using errcode='22023'; end if;

  insert into public.profile_photo_album_items(
    album_id,owner_id,storage_path,file_name,mime_type,file_size_bytes,sort_order
  ) values(
    p_album_id,v_user_id,p_storage_path,p_file_name,p_mime_type,p_file_size_bytes,v_next_order
  ) returning id into v_item_id;
  return v_item_id;
end;
$$;

commit;
