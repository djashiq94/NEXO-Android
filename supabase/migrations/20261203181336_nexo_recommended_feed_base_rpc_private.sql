begin;
revoke all on function public.nexo_posts_get_feed_recommended_base(integer,integer) from public,anon,authenticated;
revoke all on function public.nexo_posts_get_feed_recommended(integer,integer) from public,anon;
grant execute on function public.nexo_posts_get_feed_recommended(integer,integer) to authenticated;
commit;