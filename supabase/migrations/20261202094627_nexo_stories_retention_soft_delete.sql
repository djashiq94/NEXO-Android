-- Hide removed Stories immediately and retain their metadata until media cleanup
-- succeeds. The scheduled worker deletes Storage media before deleting these rows.

alter table public.stories
  add column if not exists deleted_at timestamptz;

create index if not exists stories_cleanup_idx
  on public.stories(expires_at, id)
  where deleted_at is not null;

create or replace function public.nexo_stories_can_view(
  p_story_id uuid,
  p_viewer_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select
    p_viewer_id is not null
    and exists (
      select 1
      from public.stories s
      join public.profiles owner_profile on owner_profile.id = s.user_id
      join public.profiles viewer_profile on viewer_profile.id = p_viewer_id
      where s.id = p_story_id
        and s.deleted_at is null
        and s.expires_at > pg_catalog.now()
        and owner_profile.account_status = 'active'
        and viewer_profile.account_status = 'active'
        and (
          s.user_id = p_viewer_id
          or (
            not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = s.user_id and b.blocked_id = p_viewer_id)
                 or (b.blocker_id = p_viewer_id and b.blocked_id = s.user_id)
            )
            and case s.visibility
              when 'public' then true
              when 'friends' then exists (
                select 1 from public.friendships f
                where (f.user_one_id = s.user_id and f.user_two_id = p_viewer_id)
                   or (f.user_one_id = p_viewer_id and f.user_two_id = s.user_id)
              )
              when 'followers' then exists (
                select 1 from public.user_follows uf
                where uf.follower_id = p_viewer_id and uf.following_id = s.user_id
              )
              else false
            end
          )
        )
    );
$function$;

create or replace function public.nexo_stories_delete(p_story_id uuid)
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare v_media_path text;
begin
  if auth.uid() is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.stories s
  set deleted_at = pg_catalog.now()
  where s.id = p_story_id
    and s.user_id = auth.uid()
    and s.deleted_at is null
  returning s.media_path into v_media_path;
  if not found then raise exception 'Story unavailable' using errcode = '42501'; end if;
  return v_media_path;
end;
$function$;

revoke all on function public.nexo_stories_can_view(uuid,uuid) from public, anon;
revoke all on function public.nexo_stories_delete(uuid) from public, anon;
grant execute on function public.nexo_stories_can_view(uuid,uuid) to authenticated;
grant execute on function public.nexo_stories_delete(uuid) to authenticated;
