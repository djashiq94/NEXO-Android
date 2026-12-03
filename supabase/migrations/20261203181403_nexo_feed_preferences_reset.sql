begin;
create or replace function public.nexo_feed_reset_preferences()
returns boolean language plpgsql security definer set search_path='' as $$
declare v_viewer uuid:=auth.uid();
begin
 if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
 delete from public.feed_member_favorites where viewer_id=v_viewer;
 delete from public.feed_post_feedback where viewer_id=v_viewer;
 delete from public.feed_member_snoozes where viewer_id=v_viewer;
 return true;
end $$;
revoke all on function public.nexo_feed_reset_preferences() from public,anon;
grant execute on function public.nexo_feed_reset_preferences() to authenticated;
commit;