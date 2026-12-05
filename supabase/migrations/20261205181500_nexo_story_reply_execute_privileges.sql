begin;
revoke all on function public.nexo_stories_get_replies(uuid) from public, anon;
grant execute on function public.nexo_stories_get_replies(uuid) to authenticated;
commit;