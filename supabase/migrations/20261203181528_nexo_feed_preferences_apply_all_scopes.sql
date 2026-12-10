begin;

alter function public.nexo_posts_get_feed_scoped(integer,integer,text)
  rename to nexo_posts_get_feed_scoped_base;

create or replace function public.nexo_posts_get_feed_scoped(
  p_limit integer default 30,
  p_offset integer default 0,
  p_scope text default 'all'
)
returns table(
  post_id uuid,author_id uuid,author_name text,username text,profile_photo_url text,
  content text,visibility text,created_at timestamptz,reaction_count bigint,comment_count bigint,
  viewer_reaction text,shared_post_id uuid,shared_author_name text,shared_content text,shared_created_at timestamptz
)
language sql stable security definer set search_path=''
as $$
  select b.post_id,b.author_id,b.author_name,b.username,b.profile_photo_url,b.content,b.visibility,
    b.created_at,b.reaction_count,b.comment_count,b.viewer_reaction,b.shared_post_id,
    b.shared_author_name,b.shared_content,b.shared_created_at
  from public.nexo_posts_get_feed_scoped_base(50,p_offset,p_scope) b
  left join public.feed_post_feedback f on f.viewer_id=auth.uid() and f.post_id=b.post_id
  where coalesce(f.action,'') <> 'hide'
    and not exists(select 1 from public.feed_member_snoozes s
      where s.viewer_id=auth.uid() and s.member_id=b.author_id and s.snoozed_until>pg_catalog.now())
  order by b.created_at desc,b.post_id desc
  limit p_limit;
$$;

revoke all on function public.nexo_posts_get_feed_scoped(integer,integer,text) from public,anon;
grant execute on function public.nexo_posts_get_feed_scoped(integer,integer,text) to authenticated;
revoke all on function public.nexo_posts_get_feed_scoped_base(integer,integer,text) from public,anon,authenticated;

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
  from public.nexo_posts_get_feed_recommended_base(50,p_offset) b
  left join public.feed_post_feedback f on f.viewer_id=auth.uid() and f.post_id=b.post_id
  where coalesce(f.action,'') <> 'hide'
    and not exists(select 1 from public.feed_member_snoozes s
      where s.viewer_id=auth.uid() and s.member_id=b.author_id and s.snoozed_until>pg_catalog.now())
  order by
    case when exists(select 1 from public.feed_member_favorites fav
      where fav.viewer_id=auth.uid() and fav.member_id=b.author_id) then 0 else 1 end,
    case f.action when 'show_more' then 0 when 'show_less' then 2 else 1 end,
    b.created_at desc,b.post_id desc
  limit p_limit;
$$;
revoke all on function public.nexo_posts_get_feed_recommended(integer,integer) from public,anon;
grant execute on function public.nexo_posts_get_feed_recommended(integer,integer) to authenticated;
revoke all on function public.nexo_posts_get_feed_recommended_base(integer,integer) from public,anon,authenticated;

commit;