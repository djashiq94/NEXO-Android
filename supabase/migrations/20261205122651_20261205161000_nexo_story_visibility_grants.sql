-- Preserve authenticated execution for the story visibility helper after replacement.
begin;
revoke all on function public.nexo_stories_can_view(uuid,uuid) from public, anon;
grant execute on function public.nexo_stories_can_view(uuid,uuid) to authenticated;

revoke all on function public.nexo_stories_can_view_storage_path(text) from public, anon;
grant execute on function public.nexo_stories_can_view_storage_path(text) to authenticated;
commit;