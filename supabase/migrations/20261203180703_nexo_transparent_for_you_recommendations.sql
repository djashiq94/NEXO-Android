-- Transparent, deterministic For You ranking. Latest/Friends/Following remain chronological.
begin;

create or replace function public.nexo_posts_get_feed_recommended(
  p_limit integer default 30,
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
  shared_created_at timestamptz,
  recommendation_reason text,
  is_suggested boolean
)
language plpgsql
stable
security definer
set search_path=''
as $$
declare
  v_viewer_id uuid := auth.uid();
begin
  if v_viewer_id is null then
    raise exception 'Authentication required' using errcode='42501';
  end if;
  if p_limit is null or p_limit not between 1 and 50
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid feed page' using errcode='22023';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id=v_viewer_id and p.account_status='active'
  ) then
    raise exception 'Active profile required' using errcode='42501';
  end if;

  return query
  with candidates as (
    select
      p.id as candidate_post_id,
      p.author_id as candidate_author_id,
      p.content as candidate_content,
      p.visibility as candidate_visibility,
      p.created_at as candidate_created_at,
      p.shared_post_id as candidate_shared_post_id,
      pr.first_name,
      pr.last_name,
      pr.username,
      pr.profile_photo_url,
      pp.profile_visibility,
      pp.allow_name_discovery,
      pp.allow_username_discovery,
      exists (
        select 1 from public.friendships f
        where (f.user_one_id=v_viewer_id and f.user_two_id=p.author_id)
           or (f.user_one_id=p.author_id and f.user_two_id=v_viewer_id)
      ) as is_friend,
      exists (
        select 1 from public.user_follows uf
        where uf.follower_id=v_viewer_id and uf.following_id=p.author_id
      ) as is_following,
      (select count(*) from public.post_reactions r where r.post_id=p.id) as reactions,
      (select count(*) from public.post_comments c where c.post_id=p.id and c.status='active') as comments
    from public.posts p
    join public.profiles pr on pr.id=p.author_id
    left join public.profile_privacy pp on pp.user_id=pr.id
    where p.status='active'
      and p.deleted_at is null
      and pr.account_status='active'
      and public.nexo_posts_can_view_post(p.id)
      and (
        p.author_id=v_viewer_id
        or not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id=v_viewer_id and b.blocked_id=p.author_id)
             or (b.blocker_id=p.author_id and b.blocked_id=v_viewer_id)
        )
      )
  ),
  scored as (
    select c.*,
      case
        when c.candidate_author_id=v_viewer_id then 300.0
        when c.is_friend then 180.0
        when c.is_following then 150.0
        else 0.0
      end
      + (100.0 / (1.0 + greatest(0.0,
          extract(epoch from (pg_catalog.now()-c.candidate_created_at))/3600.0
        )/24.0))
      + least(24.0, 4.0 * ln(1.0 + c.reactions + c.comments)) as ranking_score,
      case
        when c.candidate_author_id=v_viewer_id then 'Your post'
        when c.is_friend then 'From a friend'
        when c.is_following then 'From someone you follow'
        when c.reactions + c.comments >= 5 then 'Popular on NEXO'
        else 'Recent public post'
      end as reason
    from candidates c
  )
  select
    s.candidate_post_id,
    s.candidate_author_id,
    case when s.candidate_author_id=v_viewer_id or coalesce(s.allow_name_discovery,false)
      then pg_catalog.btrim(coalesce(s.first_name,'')||' '||coalesce(s.last_name,''))
      else 'NEXO member' end,
    case when s.candidate_author_id=v_viewer_id or coalesce(s.allow_username_discovery,false)
      then s.username::text else null::text end,
    case when s.candidate_author_id=v_viewer_id or s.profile_visibility='public'
      or (s.profile_visibility='friends' and s.is_friend)
      then s.profile_photo_url::text else null::text end,
    s.candidate_content,
    s.candidate_visibility,
    s.candidate_created_at,
    s.reactions,
    s.comments,
    (select r.reaction from public.post_reactions r
      where r.post_id=s.candidate_post_id and r.user_id=v_viewer_id limit 1),
    s.candidate_shared_post_id,
    case when original.id is null then null
      when original.author_id=v_viewer_id or coalesce(original_priv.allow_name_discovery,false)
      then pg_catalog.btrim(coalesce(original_author.first_name,'')||' '||coalesce(original_author.last_name,''))
      else 'NEXO member' end,
    original.content,
    original.created_at,
    s.reason,
    (s.candidate_author_id<>v_viewer_id and not s.is_friend and not s.is_following)
  from scored s
  left join public.posts original on original.id=s.candidate_shared_post_id
  left join public.profiles original_author on original_author.id=original.author_id
  left join public.profile_privacy original_priv on original_priv.user_id=original.author_id
  order by s.ranking_score desc,s.candidate_created_at desc,s.candidate_post_id desc
  limit p_limit offset p_offset;
end;
$$;

revoke all on function public.nexo_posts_get_feed_recommended(integer,integer) from public,anon;
grant execute on function public.nexo_posts_get_feed_recommended(integer,integer) to authenticated;

comment on function public.nexo_posts_get_feed_recommended(integer,integer)
  is 'Deterministic For You feed using recency, the viewer relationship, and visible aggregate engagement; all candidates pass the existing post visibility and mutual-block checks.';

commit;