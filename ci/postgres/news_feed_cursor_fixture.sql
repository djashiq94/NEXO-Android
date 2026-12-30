-- Synthetic cursor-RPC fixture sourced from the mapped deployed function body.
-- This is not a replay of the historical migration and writes no migration ledger.
\set ON_ERROR_STOP on

CREATE TABLE IF NOT EXISTS public.feed_member_favorites (
  viewer_id uuid NOT NULL REFERENCES public.profiles(id),
  member_id uuid NOT NULL REFERENCES public.profiles(id),
  PRIMARY KEY (viewer_id, member_id)
);
CREATE TABLE IF NOT EXISTS public.feed_post_feedback (
  viewer_id uuid NOT NULL REFERENCES public.profiles(id),
  post_id uuid NOT NULL REFERENCES public.posts(id),
  action text NOT NULL CHECK (action IN ('hide','show_more','show_less')),
  PRIMARY KEY (viewer_id, post_id)
);
CREATE TABLE IF NOT EXISTS public.feed_member_snoozes (
  viewer_id uuid NOT NULL REFERENCES public.profiles(id),
  member_id uuid NOT NULL REFERENCES public.profiles(id),
  snoozed_until timestamptz NOT NULL,
  PRIMARY KEY (viewer_id, member_id)
);

create or replace function public.nexo_posts_get_feed_cursor(
    p_scope text default 'all',
    p_limit integer default 30,
    p_after_score double precision default null,
    p_after_favorite_priority integer default null,
    p_after_feedback_priority integer default null,
    p_after_created_at timestamptz default null,
    p_after_post_id uuid default null,
    p_ranking_as_of timestamptz default null
)
returns table (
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
    is_suggested boolean,
    page_has_more boolean,
    next_cursor_score double precision,
    next_cursor_favorite_priority integer,
    next_cursor_feedback_priority integer,
    next_cursor_ranked_at timestamptz,
    next_cursor_created_at timestamptz,
    next_cursor_post_id uuid
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_has_cursor boolean;
    v_ranking_as_of timestamptz := coalesce(p_ranking_as_of, pg_catalog.now());
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_viewer_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if p_scope is null or p_scope not in ('all','latest','friends','following','favorites') then
        raise exception 'Invalid feed scope' using errcode = '22023';
    end if;
    if p_limit is null or p_limit not between 1 and 50 then
        raise exception 'Invalid feed page size' using errcode = '22023';
    end if;

    v_has_cursor := p_after_created_at is not null or p_after_post_id is not null
        or p_after_score is not null or p_after_favorite_priority is not null
        or p_after_feedback_priority is not null;

    if p_scope = 'all' then
        if v_has_cursor and (
            p_after_created_at is null or p_after_post_id is null
            or p_after_score is null or p_after_favorite_priority is null
            or p_after_feedback_priority is null or p_ranking_as_of is null
        ) then
            raise exception 'All recommended-feed cursor fields and ranking snapshot are required together' using errcode = '22023';
        end if;
        if not v_has_cursor and p_ranking_as_of is not null then
            raise exception 'A ranking snapshot cannot be supplied without a cursor' using errcode = '22023';
        end if;
        if p_after_favorite_priority is not null and p_after_favorite_priority not in (0,1) then
            raise exception 'Invalid favorite cursor priority' using errcode = '22023';
        end if;
        if p_after_feedback_priority is not null and p_after_feedback_priority not in (0,1,2) then
            raise exception 'Invalid feedback cursor priority' using errcode = '22023';
        end if;
    else
        if (p_after_created_at is null) <> (p_after_post_id is null)
           or p_after_score is not null
           or p_after_favorite_priority is not null
           or p_after_feedback_priority is not null
           or p_ranking_as_of is not null then
            raise exception 'Non-recommended feeds require only the timestamp and post ID cursor' using errcode = '22023';
        end if;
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
                where (f.user_one_id = v_viewer_id and f.user_two_id = p.author_id)
                   or (f.user_one_id = p.author_id and f.user_two_id = v_viewer_id)
            ) as is_friend,
            exists (
                select 1 from public.user_follows uf
                where uf.follower_id = v_viewer_id and uf.following_id = p.author_id
            ) as is_following,
            (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id) as reactions,
            (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active') as comments
        from public.posts p
        join public.profiles pr on pr.id = p.author_id
        left join public.profile_privacy pp on pp.user_id = pr.id
        where p.status = 'active'
          and p.deleted_at is null
          and pr.account_status = 'active'
          and public.nexo_posts_can_view_post(p.id)
          and (
              p.author_id = v_viewer_id
              or not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_viewer_id and b.blocked_id = p.author_id)
                     or (b.blocker_id = p.author_id and b.blocked_id = v_viewer_id)
              )
          )
          and (
              p_scope not in ('friends','following')
              or p.author_id = v_viewer_id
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
          and (
              p_scope <> 'favorites'
              or exists (
                  select 1 from public.feed_member_favorites fav
                  where fav.viewer_id = v_viewer_id and fav.member_id = p.author_id
              )
          )
          and not exists (
              select 1 from public.feed_post_feedback hidden
              where hidden.viewer_id = v_viewer_id
                and hidden.post_id = p.id
                and hidden.action = 'hide'
          )
          and not exists (
              select 1 from public.feed_member_snoozes snooze
              where snooze.viewer_id = v_viewer_id
                and snooze.member_id = p.author_id
                and snooze.snoozed_until > pg_catalog.now()
          )
    ),
    scored as (
        select c.*,
            (
                case
                    when c.candidate_author_id = v_viewer_id then 300.0
                    when c.is_friend then 180.0
                    when c.is_following then 150.0
                    else 0.0
                end
                + (100.0 / (1.0 + greatest(0.0,
                    extract(epoch from (v_ranking_as_of - c.candidate_created_at)) / 3600.0
                ) / 24.0))
                + least(24.0, 4.0 * ln(1.0 + c.reactions + c.comments))
            )::double precision as relevance_score,
            case
                when c.candidate_author_id = v_viewer_id then 'Your post'
                when c.is_friend then 'From a friend'
                when c.is_following then 'From someone you follow'
                when c.reactions + c.comments >= 5 then 'Popular on NEXO'
                else 'Recent public post'
            end as base_reason
        from candidates c
    ),
    ranked as (
        select
            s.*,
            case when fav.member_id is not null then 0 else 1 end as favorite_priority,
            case fb.action when 'show_more' then 0 when 'show_less' then 2 else 1 end as feedback_priority,
            case when fb.action = 'show_more' then 'You asked to see more like this'
                 when fb.action = 'show_less' then 'Adjusted to show less like this'
                 else s.base_reason end as final_reason
        from scored s
        left join public.feed_member_favorites fav
          on fav.viewer_id = v_viewer_id
         and fav.member_id = s.candidate_author_id
        left join public.feed_post_feedback fb
          on fb.viewer_id = v_viewer_id
         and fb.post_id = s.candidate_post_id
    ),
    after_cursor as (
        select r.*
        from ranked r
        where (
            p_scope <> 'all'
            and (
                p_after_created_at is null
                or (r.candidate_created_at, r.candidate_post_id) < (p_after_created_at, p_after_post_id)
            )
        ) or (
            p_scope = 'all'
            and (
                not v_has_cursor
                or r.favorite_priority > p_after_favorite_priority
                or (r.favorite_priority = p_after_favorite_priority
                    and r.feedback_priority > p_after_feedback_priority)
                or (r.favorite_priority = p_after_favorite_priority
                    and r.feedback_priority = p_after_feedback_priority
                    and (r.relevance_score, r.candidate_created_at, r.candidate_post_id)
                        < (p_after_score, p_after_created_at, p_after_post_id)
                )
            )
        )
    ),
    fetched_page as (
        select *
        from after_cursor r
        order by
            case when p_scope = 'all' then r.favorite_priority end asc nulls first,
            case when p_scope = 'all' then r.feedback_priority end asc nulls first,
            case when p_scope = 'all' then r.relevance_score end desc nulls last,
            r.candidate_created_at desc,
            r.candidate_post_id desc
        limit (p_limit + 1)
    ),
    page_meta as (
        select pg_catalog.count(*) > p_limit as has_more from fetched_page
    ),
    page_rows as (
        select *
        from fetched_page
        order by
            case when p_scope = 'all' then favorite_priority end asc nulls first,
            case when p_scope = 'all' then feedback_priority end asc nulls first,
            case when p_scope = 'all' then relevance_score end desc nulls last,
            candidate_created_at desc,
            candidate_post_id desc
        limit p_limit
    ),
    next_cursor as (
        select
            r.relevance_score,
            r.favorite_priority,
            r.feedback_priority,
            v_ranking_as_of as ranking_as_of,
            r.candidate_created_at,
            r.candidate_post_id
        from page_rows r
        order by
            case when p_scope = 'all' then r.favorite_priority end desc nulls last,
            case when p_scope = 'all' then r.feedback_priority end desc nulls last,
            case when p_scope = 'all' then r.relevance_score end asc nulls first,
            r.candidate_created_at asc,
            r.candidate_post_id asc
        limit 1
    )
    select
        r.candidate_post_id,
        r.candidate_author_id,
        case when r.candidate_author_id = v_viewer_id or coalesce(r.allow_name_discovery, false)
             then pg_catalog.btrim(coalesce(r.first_name, '') || ' ' || coalesce(r.last_name, ''))
             else 'NEXO member' end,
        case when r.candidate_author_id = v_viewer_id or coalesce(r.allow_username_discovery, false)
             then r.username::text else null::text end,
        case when r.candidate_author_id = v_viewer_id or r.profile_visibility = 'public'
             or (r.profile_visibility = 'friends' and r.is_friend)
             then r.profile_photo_url::text else null::text end,
        r.candidate_content,
        r.candidate_visibility,
        r.candidate_created_at,
        r.reactions,
        r.comments,
        (select reaction from public.post_reactions pr
         where pr.post_id = r.candidate_post_id and pr.user_id = v_viewer_id limit 1),
        r.candidate_shared_post_id,
        case when original.id is null then null
             when original.author_id = v_viewer_id or coalesce(original_priv.allow_name_discovery, false)
             then pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
             else 'NEXO member' end,
        original.content,
        original.created_at,
        r.final_reason,
        (r.candidate_author_id <> v_viewer_id and not r.is_friend and not r.is_following),
        pm.has_more,
        nc.relevance_score,
        nc.favorite_priority,
        nc.feedback_priority,
        nc.ranking_as_of,
        nc.candidate_created_at,
        nc.candidate_post_id
    from page_rows r
    cross join page_meta pm
    left join next_cursor nc on true
    left join public.posts original
      on original.id = r.candidate_shared_post_id
     and original.status = 'active'
     and original.deleted_at is null
     and public.nexo_posts_can_view_post(original.id)
    left join public.profiles original_author on original_author.id = original.author_id
    left join public.profile_privacy original_priv on original_priv.user_id = original_author.id
    order by
        case when p_scope = 'all' then r.favorite_priority end asc nulls first,
        case when p_scope = 'all' then r.feedback_priority end asc nulls first,
        case when p_scope = 'all' then r.relevance_score end desc nulls last,
        r.candidate_created_at desc,
        r.candidate_post_id desc;
end;
$function$;

REVOKE ALL ON FUNCTION public.nexo_posts_get_feed_cursor(text,integer,double precision,integer,integer,timestamptz,uuid,timestamptz)
  FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_posts_get_feed_cursor(text,integer,double precision,integer,integer,timestamptz,uuid,timestamptz)
  TO authenticated;
