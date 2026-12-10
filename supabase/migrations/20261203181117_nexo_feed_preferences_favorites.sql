begin;

create table if not exists public.feed_member_favorites (
  viewer_id uuid not null references auth.users(id) on delete cascade,
  member_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (viewer_id, member_id),
  check (viewer_id <> member_id)
);

create table if not exists public.feed_post_feedback (
  viewer_id uuid not null references auth.users(id) on delete cascade,
  post_id uuid not null references public.posts(id) on delete cascade,
  action text not null check (action in ('hide','show_more','show_less')),
  updated_at timestamptz not null default now(),
  primary key (viewer_id, post_id)
);

create table if not exists public.feed_member_snoozes (
  viewer_id uuid not null references auth.users(id) on delete cascade,
  member_id uuid not null references auth.users(id) on delete cascade,
  snoozed_until timestamptz not null,
  created_at timestamptz not null default now(),
  primary key (viewer_id, member_id),
  check (viewer_id <> member_id)
);

alter table public.feed_member_favorites enable row level security;
alter table public.feed_post_feedback enable row level security;
alter table public.feed_member_snoozes enable row level security;

revoke all on public.feed_member_favorites, public.feed_post_feedback, public.feed_member_snoozes from anon, authenticated;

create or replace function public.nexo_feed_toggle_favorite(p_member_id uuid)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare v_viewer uuid := auth.uid(); v_exists boolean;
begin
  if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_member_id is null or p_member_id=v_viewer then raise exception 'Invalid member' using errcode='22023'; end if;
  if not exists(select 1 from public.profiles where id=p_member_id and account_status='active') then
    raise exception 'Member unavailable' using errcode='22023';
  end if;
  if exists(select 1 from public.user_blocks b where
      (b.blocker_id=v_viewer and b.blocked_id=p_member_id) or
      (b.blocker_id=p_member_id and b.blocked_id=v_viewer)) then
    raise exception 'This member cannot be added to Favorites' using errcode='42501';
  end if;
  delete from public.feed_member_favorites where viewer_id=v_viewer and member_id=p_member_id;
  if found then return false; end if;
  insert into public.feed_member_favorites(viewer_id,member_id) values(v_viewer,p_member_id);
  return true;
end $$;

create or replace function public.nexo_feed_set_post_feedback(p_post_id uuid,p_action text)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare v_viewer uuid := auth.uid(); v_author uuid;
begin
  if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_action not in ('hide','show_more','show_less') then raise exception 'Invalid preference' using errcode='22023'; end if;
  select author_id into v_author from public.posts
    where id=p_post_id and status='active' and deleted_at is null
      and public.nexo_posts_can_view_post(id);
  if v_author is null then raise exception 'Post unavailable' using errcode='42501'; end if;
  if v_author=v_viewer then raise exception 'Cannot set feed preference on your own post' using errcode='22023'; end if;
  insert into public.feed_post_feedback(viewer_id,post_id,action,updated_at)
    values(v_viewer,p_post_id,p_action,pg_catalog.now())
    on conflict(viewer_id,post_id) do update set action=excluded.action,updated_at=excluded.updated_at;
  return true;
end $$;

create or replace function public.nexo_feed_snooze_member(p_member_id uuid,p_days integer default 30)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare v_viewer uuid := auth.uid();
begin
  if v_viewer is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_member_id is null or p_member_id=v_viewer or p_days not between 1 and 30 then
    raise exception 'Invalid snooze request' using errcode='22023';
  end if;
  if not exists(select 1 from public.profiles where id=p_member_id and account_status='active') then
    raise exception 'Member unavailable' using errcode='22023';
  end if;
  if exists(select 1 from public.user_blocks b where
      (b.blocker_id=v_viewer and b.blocked_id=p_member_id) or
      (b.blocker_id=p_member_id and b.blocked_id=v_viewer)) then
    raise exception 'Member unavailable' using errcode='42501';
  end if;
  insert into public.feed_member_snoozes(viewer_id,member_id,snoozed_until)
    values(v_viewer,p_member_id,pg_catalog.now()+pg_catalog.make_interval(days=>p_days))
    on conflict(viewer_id,member_id) do update
      set snoozed_until=excluded.snoozed_until,created_at=pg_catalog.now();
  return true;
end $$;

create or replace function public.nexo_feed_get_favorites()
returns table(member_id uuid)
language sql stable security definer set search_path=''
as $$
  select f.member_id from public.feed_member_favorites f
  join public.profiles p on p.id=f.member_id and p.account_status='active'
  where f.viewer_id=auth.uid()
    and not exists(select 1 from public.user_blocks b where
      (b.blocker_id=auth.uid() and b.blocked_id=f.member_id) or
      (b.blocker_id=f.member_id and b.blocked_id=auth.uid()))
  order by f.created_at desc
$$;

alter function public.nexo_posts_get_feed_recommended(integer,integer)
  rename to nexo_posts_get_feed_recommended_base;

create or replace function public.nexo_posts_get_feed_recommended(
  p_limit integer default 30,p_offset integer default 0
)
returns table(
  post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,
  content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,
  viewer_reaction text,shared_post_id uuid,shared_author_name text,shared_content text,
  shared_created_at timestamptz,recommendation_reason text,is_suggested boolean
)
language sql stable security definer set search_path=''
as $$
  select b.post_id,b.author_id,b.author_name,b.username,b.profile_photo_url,b.content,b.visibility,
    b.created_at,b.reaction_count,b.comment_count,b.viewer_reaction,b.shared_post_id,
    b.shared_author_name,b.shared_content,b.shared_created_at,
    case when f.action='show_more' then 'You asked to see more like this'
         when f.action='show_less' then 'Adjusted to show less like this'
         else b.recommendation_reason end,
    b.is_suggested
  from public.nexo_posts_get_feed_recommended_base(p_limit,p_offset) b
  left join public.feed_post_feedback f on f.viewer_id=auth.uid() and f.post_id=b.post_id
  where coalesce(f.action,'') <> 'hide'
    and not exists(select 1 from public.feed_member_snoozes s
      where s.viewer_id=auth.uid() and s.member_id=b.author_id and s.snoozed_until>pg_catalog.now())
  order by
    case when exists(select 1 from public.feed_member_favorites fav
      where fav.viewer_id=auth.uid() and fav.member_id=b.author_id) then 0 else 1 end,
    case f.action when 'show_more' then 0 when 'show_less' then 2 else 1 end,
    b.created_at desc,b.post_id desc
$$;

revoke all on function public.nexo_feed_toggle_favorite(uuid) from public,anon;
revoke all on function public.nexo_feed_set_post_feedback(uuid,text) from public,anon;
revoke all on function public.nexo_feed_snooze_member(uuid,integer) from public,anon;
revoke all on function public.nexo_feed_get_favorites() from public,anon;
grant execute on function public.nexo_feed_toggle_favorite(uuid) to authenticated;
grant execute on function public.nexo_feed_set_post_feedback(uuid,text) to authenticated;
grant execute on function public.nexo_feed_snooze_member(uuid,integer) to authenticated;
grant execute on function public.nexo_feed_get_favorites() to authenticated;

commit;