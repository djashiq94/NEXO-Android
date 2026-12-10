create or replace function public.nexo_albums_add_item(
 p_album_id uuid,p_storage_path text,p_file_name text,p_mime_type text,p_file_size_bytes bigint
) returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_id uuid; v_parts text[]; v_conversation uuid;
begin
  if auth.uid() is null then raise exception 'Sign in required'; end if;
  v_parts := storage.foldername(p_storage_path);
  if coalesce(array_length(v_parts,1),0) <> 4
     or v_parts[1] <> auth.uid()::text or v_parts[3] <> 'albums'
     or v_parts[4] <> p_album_id::text then raise exception 'Invalid album upload path'; end if;
  begin v_conversation := v_parts[2]::uuid;
  exception when others then raise exception 'Invalid conversation path'; end;
  if not public.nexo_albums_is_active_member(v_conversation)
     or not exists(select 1 from public.conversation_albums a where a.id=p_album_id and a.conversation_id=v_conversation)
  then raise exception 'Album unavailable'; end if;
  if p_mime_type not in ('image/jpeg','image/png','image/webp','image/gif','video/mp4')
     or p_file_size_bytes not between 1 and 10485760
     or char_length(coalesce(p_file_name,'')) not between 1 and 120 then
    raise exception 'Unsupported album media or file size'; end if;
  if not exists (
    select 1 from storage.objects o
    where o.bucket_id='nexo-message-media' and o.name=p_storage_path
      and o.owner=auth.uid()
  ) then raise exception 'Uploaded media object not found'; end if;
  insert into public.conversation_album_items(album_id,storage_path,file_name,mime_type,file_size_bytes,added_by)
  values(p_album_id,p_storage_path,p_file_name,p_mime_type,p_file_size_bytes,auth.uid())
  returning id into v_id;
  return v_id;
end;
$$;
revoke all on function public.nexo_albums_add_item(uuid,text,text,text,bigint) from public,anon;
grant execute on function public.nexo_albums_add_item(uuid,text,text,text,bigint) to authenticated;