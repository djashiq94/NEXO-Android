create or replace function public.nexo_albums_remove_item(p_item_id uuid)
returns text language plpgsql security definer set search_path = ''
as $$
declare v_path text;
begin
  delete from public.conversation_album_items i using public.conversation_albums a
  where i.album_id=a.id and i.id=p_item_id and i.added_by=auth.uid()
    and public.nexo_albums_is_active_member(a.conversation_id)
  returning i.storage_path into v_path;
  return coalesce(v_path, '');
end;
$$;
revoke all on function public.nexo_albums_remove_item(uuid) from public,anon;
grant execute on function public.nexo_albums_remove_item(uuid) to authenticated;