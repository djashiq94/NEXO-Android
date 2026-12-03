-- Attributed feed reposts. A repost references the original post; it never
-- duplicates original text or media. Visibility is checked recursively.
begin;

alter table public.posts
  add column if not exists shared_post_id uuid
  references public.posts(id) on delete set null;

alter table public.posts
  drop constraint if exists posts_shared_post_not_self;

alter table public.posts
  add constraint posts_shared_post_not_self
  check (shared_post_id is null or shared_post_id <> id);

create unique index if not exists posts_author_shared_post_unique
  on public.posts(author_id, shared_post_id)
  where shared_post_id is not null;

create or replace function public.nexo_posts_can_view_post(p_post_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
      from public.posts p
      join public.profiles author_profile on author_profile.id = p.author_id
     where p.id = p_post_id
       and p.status = 'active'
       and p.deleted_at is null
       and author_profile.account_status = 'active'
       and auth.uid() is not null
       and (
         p.author_id = auth.uid()
         or (
           not exists (
             select 1 from public.user_blocks b
              where (b.blocker_id = auth.uid() and b.blocked_id = p.author_id)
                 or (b.blocker_id = p.author_id and b.blocked_id = auth.uid())
           )
           and (
             p.visibility = 'public'
             or (
               p.visibility = 'friends'
               and exists (
                 select 1 from public.friendships f
                  where (f.user_one_id = auth.uid() and f.user_two_id = p.author_id)
                     or (f.user_two_id = auth.uid() and f.user_one_id = p.author_id)
               )
             )
             or (
               p.visibility = 'followers'
               and exists (
                 select 1 from public.user_follows uf
                  where uf.follower_id = auth.uid()
                    and uf.following_id = p.author_id
               )
             )
           )
         )
       )
       and (
         p.shared_post_id is null
         or public.nexo_posts_can_view_post(p.shared_post_id)
       )
  );
$$;

create or replace function public.nexo_posts_create_repost(
  p_post_id uuid,
  p_comment text default '',
  p_visibility text default 'friends'
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_repost_id uuid;
  v_comment text := pg_catalog.btrim(coalesce(p_comment, ''));
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;
  if p_post_id is null then
    raise exception 'Choose a post to share' using errcode = '22023';
  end if;
  if v_comment is null or pg_catalog.char_length(v_comment) > 5000 then
    raise exception 'Repost commentary can contain up to 5,000 characters' using errcode = '22023';
  end if;
  if p_visibility not in ('public','friends','followers','only_me') then
    raise exception 'Invalid repost audience' using errcode = '22023';
  end if;
  if not exists (
    select 1 from public.profiles p
     where p.id = v_user_id and p.account_status = 'active'
  ) then
    raise exception 'Active account required' using errcode = '42501';
  end if;
  if not public.nexo_posts_can_view_post(p_post_id) then
    raise exception 'This post is no longer available to share' using errcode = '42501';
  end if;
  if exists (
    select 1 from public.posts p
     where p.id = p_post_id and p.shared_post_id is not null
  ) then
    raise exception 'A repost cannot be reposted again. Share the original post instead.' using errcode = '22023';
  end if;

  insert into public.posts(author_id, content, visibility, status, shared_post_id)
  values (v_user_id, v_comment, p_visibility, 'active', p_post_id)
  returning id into v_repost_id;

  return v_repost_id;
exception
  when unique_violation then
    raise exception 'You have already shared this post' using errcode = '23505';
end;
$$;

drop function if exists public.nexo_posts_get_by_id(uuid);
create function public.nexo_posts_get_by_id(p_post_id uuid)
returns table(
  post_id uuid,
  author_id uuid,
  author_name text,
  username text,
  profile_photo_url text,
  content text,
  visibility text,
  created_at timestamptz,
  reaction_count bigint,
  comment_count bigint,
  viewer_reaction text,
  shared_post_id uuid,
  shared_author_name text,
  shared_content text,
  shared_created_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    p.id,
    p.author_id,
    pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')),
    pr.username::text,
    pr.profile_photo_url,
    p.content,
    p.visibility,
    p.created_at,
    (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id),
    (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
    (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = auth.uid()),
    p.shared_post_id,
    case
      when original.id is null then null
      when original.author_id = auth.uid() or coalesce(original_priv.allow_name_discovery, false)
        then pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
      else 'NEXO member'
    end,
    original.content,
    original.created_at
  from public.posts p
  join public.profiles pr on pr.id = p.author_id
  left join public.posts original on original.id = p.shared_post_id
  left join public.profiles original_author on original_author.id = original.author_id
  left join public.profile_privacy original_priv on original_priv.user_id = original.author_id
  where p.id = p_post_id
    and pr.account_status = 'active'
    and public.nexo_posts_can_view_post(p.id);
$$;

drop function if exists public.nexo_posts_get_feed_scoped(integer,integer,text);
create function public.nexo_posts_get_feed_scoped(
  p_limit integer default 30,
  p_offset integer default 0,
  p_scope text default 'all'
)
returns table(
  post_id uuid,
  author_id uuid,
  author_name text,
  username text,
  profile_photo_url text,
  content text,
  visibility text,
  created_at timestamptz,
  reaction_count bigint,
  comment_count bigint,
  viewer_reaction text,
  shared_post_id uuid,
  shared_author_name text,
  shared_content text,
  shared_created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_viewer_id uuid := auth.uid();
begin
  if v_viewer_id is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if p_limit is null or p_limit not between 1 and 50
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid feed page';
  end if;
  if p_scope is null or p_scope not in ('all', 'friends', 'following') then
    raise exception 'Invalid feed scope';
  end if;
  if not exists (
    select 1 from public.profiles p
     where p.id = v_viewer_id and p.account_status = 'active'
  ) then
    raise exception 'Active profile required' using errcode = '42501';
  end if;

  return query
  select
    p.id, p.author_id,
    case when p.author_id = v_viewer_id or coalesce(pp.allow_name_discovery, false)
      then pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, ''))
      else 'NEXO member' end,
    case when p.author_id = v_viewer_id or coalesce(pp.allow_username_discovery, false)
      then pr.username::text else null::text end,
    case when p.author_id = v_viewer_id
              or pp.profile_visibility = 'public'
              or (pp.profile_visibility = 'friends' and exists (
                select 1 from public.friendships f
                 where (f.user_one_id = v_viewer_id and f.user_two_id = p.author_id)
                    or (f.user_one_id = p.author_id and f.user_two_id = v_viewer_id)
              ))
      then pr.profile_photo_url::text else null::text end,
    p.content, p.visibility, p.created_at,
    (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id),
    (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
    (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = v_viewer_id limit 1),
    p.shared_post_id,
    case
      when original.id is null then null
      when original.author_id = v_viewer_id or coalesce(original_priv.allow_name_discovery, false)
        then pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
      else 'NEXO member'
    end,
    original.content,
    original.created_at
  from public.posts p
  join public.profiles pr on pr.id = p.author_id
  left join public.profile_privacy pp on pp.user_id = pr.id
  left join public.posts original on original.id = p.shared_post_id
  left join public.profiles original_author on original_author.id = original.author_id
  left join public.profile_privacy original_priv on original_priv.user_id = original.author_id
  where p.status = 'active' and p.deleted_at is null
    and pr.account_status = 'active'
    and public.nexo_posts_can_view_post(p.id)
    and (p.author_id = v_viewer_id or not exists (
      select 1 from public.user_blocks b
       where (b.blocker_id = v_viewer_id and b.blocked_id = p.author_id)
          or (b.blocker_id = p.author_id and b.blocked_id = v_viewer_id)
    ))
    and (
      p.author_id = v_viewer_id
      or p_scope = 'all'
      or (p_scope = 'friends' and exists (
        select 1 from public.friendships f
         where (f.user_one_id = v_viewer_id and f.user_two_id = p.author_id)
            or (f.user_one_id = p.author_id and f.user_two_id = v_viewer_id)
      ))
      or (p_scope = 'following' and exists (
        select 1 from public.user_follows uf
         where uf.follower_id = v_viewer_id and uf.following_id = p.author_id
      ))
    )
  order by p.created_at desc, p.id desc
  limit p_limit offset p_offset;
end;
$$;

drop function if exists public.nexo_posts_get_member_profile(uuid,integer,integer);
create function public.nexo_posts_get_member_profile(
  p_member_user_id uuid,
  p_limit integer default 20,
  p_offset integer default 0
)
returns table(
  post_id uuid,
  author_id uuid,
  author_name text,
  username text,
  profile_photo_url text,
  content text,
  visibility text,
  created_at timestamptz,
  reaction_count bigint,
  comment_count bigint,
  viewer_reaction text,
  shared_post_id uuid,
  shared_author_name text,
  shared_content text,
  shared_created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_viewer_id uuid := auth.uid();
  v_profile_visibility text;
  v_is_friend boolean := false;
  v_is_owner boolean := false;
begin
  if v_viewer_id is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if p_member_user_id is null then raise exception 'Member profile is unavailable'; end if;
  if p_limit is null or p_limit not between 1 and 50
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid profile post page';
  end if;

  v_is_owner := p_member_user_id = v_viewer_id;
  select pp.profile_visibility into v_profile_visibility
    from public.profiles pr
    join public.profile_privacy pp on pp.user_id = pr.id
   where pr.id = p_member_user_id and pr.account_status = 'active';
  if not found then raise exception 'Member profile is unavailable'; end if;

  if not v_is_owner then
    if exists (
      select 1 from public.user_blocks b
       where (b.blocker_id = v_viewer_id and b.blocked_id = p_member_user_id)
          or (b.blocker_id = p_member_user_id and b.blocked_id = v_viewer_id)
    ) then return; end if;
    select exists (
      select 1 from public.friendships f
       where (f.user_one_id = v_viewer_id and f.user_two_id = p_member_user_id)
          or (f.user_one_id = p_member_user_id and f.user_two_id = v_viewer_id)
    ) into v_is_friend;
    if not (v_profile_visibility = 'public'
         or (v_profile_visibility = 'friends' and v_is_friend)) then
      return;
    end if;
  end if;

  return query
  select
    p.id, p.author_id,
    case when p.author_id = v_viewer_id or coalesce(author_priv.allow_name_discovery, false)
      then pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, ''))
      else 'NEXO member' end,
    case when p.author_id = v_viewer_id or coalesce(author_priv.allow_username_discovery, false)
      then pr.username::text else null::text end,
    case when p.author_id = v_viewer_id or v_profile_visibility = 'public'
              or (v_profile_visibility = 'friends' and v_is_friend)
      then pr.profile_photo_url::text else null::text end,
    p.content, p.visibility, p.created_at,
    (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id),
    (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
    (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = v_viewer_id limit 1),
    p.shared_post_id,
    case
      when original.id is null then null
      when original.author_id = v_viewer_id or coalesce(original_priv.allow_name_discovery, false)
        then pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
      else 'NEXO member'
    end,
    original.content,
    original.created_at
  from public.posts p
  join public.profiles pr on pr.id = p.author_id
  left join public.profile_privacy author_priv on author_priv.user_id = pr.id
  left join public.posts original on original.id = p.shared_post_id
  left join public.profiles original_author on original_author.id = original.author_id
  left join public.profile_privacy original_priv on original_priv.user_id = original.author_id
  where p.author_id = p_member_user_id
    and p.status = 'active' and p.deleted_at is null
    and pr.account_status = 'active'
    and public.nexo_posts_can_view_post(p.id)
  order by p.created_at desc, p.id desc
  limit p_limit offset p_offset;
end;
$$;

revoke all on function public.nexo_posts_create_repost(uuid,text,text) from public, anon;
revoke all on function public.nexo_posts_get_by_id(uuid) from public, anon;
revoke all on function public.nexo_posts_get_feed_scoped(integer,integer,text) from public, anon;
revoke all on function public.nexo_posts_get_member_profile(uuid,integer,integer) from public, anon;

grant execute on function public.nexo_posts_create_repost(uuid,text,text) to authenticated;
grant execute on function public.nexo_posts_get_by_id(uuid) to authenticated;
grant execute on function public.nexo_posts_get_feed_scoped(integer,integer,text) to authenticated;
grant execute on function public.nexo_posts_get_member_profile(uuid,integer,integer) to authenticated;

commit;
