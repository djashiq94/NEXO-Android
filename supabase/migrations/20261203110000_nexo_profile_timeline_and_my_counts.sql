-- NEXO profile timelines and own-profile relationship counts.
-- Profile timelines reuse the existing per-post visibility helper and additionally
-- enforce the target member's profile visibility and block relationship.

create or replace function public.nexo_posts_get_member_profile(
    p_member_user_id uuid,
    p_limit integer default 20,
    p_offset integer default 0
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
    viewer_reaction text
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_profile_visibility text;
    v_is_friend boolean := false;
    v_is_owner boolean := false;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required'
            using errcode = '42501';
    end if;

    if p_member_user_id is null then
        raise exception 'Member profile is unavailable';
    end if;

    if p_limit is null or p_limit not between 1 and 50
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid profile post page';
    end if;

    v_is_owner := p_member_user_id = v_viewer_id;

    select pp.profile_visibility
      into v_profile_visibility
      from public.profiles pr
      join public.profile_privacy pp on pp.user_id = pr.id
     where pr.id = p_member_user_id
       and pr.account_status = 'active';

    if not found then
        raise exception 'Member profile is unavailable';
    end if;

    if not v_is_owner then
        -- A block in either direction hides the profile timeline.
        if exists (
            select 1
              from public.user_blocks b
             where (b.blocker_id = v_viewer_id and b.blocked_id = p_member_user_id)
                or (b.blocker_id = p_member_user_id and b.blocked_id = v_viewer_id)
        ) then
            return;
        end if;

        select exists (
            select 1
              from public.friendships f
             where (f.user_one_id = v_viewer_id and f.user_two_id = p_member_user_id)
                or (f.user_one_id = p_member_user_id and f.user_two_id = v_viewer_id)
        ) into v_is_friend;

        -- Profile visibility is an outer gate; every individual post still
        -- passes through nexo_posts_can_view_post below.
        if not (
            v_profile_visibility = 'public'
            or (v_profile_visibility = 'friends' and v_is_friend)
        ) then
            return;
        end if;
    end if;

    return query
    select
        p.id,
        p.author_id,
        pg_catalog.btrim(
            pg_catalog.coalesce(pr.first_name, '') || ' ' ||
            pg_catalog.coalesce(pr.last_name, '')
        ),
        pr.username::text,
        pr.profile_photo_url::text,
        p.content,
        p.visibility,
        p.created_at,
        (
            select pg_catalog.count(*)
              from public.post_reactions r
             where r.post_id = p.id
        ),
        (
            select pg_catalog.count(*)
              from public.post_comments c
             where c.post_id = p.id
               and c.status = 'active'
        ),
        (
            select r.reaction
              from public.post_reactions r
             where r.post_id = p.id
               and r.user_id = v_viewer_id
             limit 1
        )
      from public.posts p
      join public.profiles pr on pr.id = p.author_id
     where p.author_id = p_member_user_id
       and p.status = 'active'
       and p.deleted_at is null
       and pr.account_status = 'active'
       and public.nexo_posts_can_view_post(p.id)
     order by p.created_at desc, p.id desc
     limit p_limit
    offset p_offset;
end;
$function$;

revoke all on function public.nexo_posts_get_member_profile(uuid, integer, integer)
    from public, anon;
grant execute on function public.nexo_posts_get_member_profile(uuid, integer, integer)
    to authenticated;

comment on function public.nexo_posts_get_member_profile(uuid, integer, integer)
    is 'Returns a paginated member timeline. Enforces profile visibility, block rules, and each post audience.';

create or replace function public.nexo_get_my_profile_counts()
returns table (
    friends_count bigint,
    followers_count bigint,
    following_count bigint
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required'
            using errcode = '42501';
    end if;

    if not exists (
        select 1
          from public.profiles p
         where p.id = v_user_id
           and p.account_status = 'active'
    ) then
        raise exception 'Active profile required'
            using errcode = '42501';
    end if;

    return query
    select
        (
            select pg_catalog.count(distinct
                case
                    when f.user_one_id = v_user_id then f.user_two_id
                    else f.user_one_id
                end
            )
              from public.friendships f
              join public.profiles member_profile
                on member_profile.id = case
                    when f.user_one_id = v_user_id then f.user_two_id
                    else f.user_one_id
                end
             where (f.user_one_id = v_user_id or f.user_two_id = v_user_id)
               and member_profile.account_status = 'active'
        ),
        (
            select pg_catalog.count(distinct uf.follower_id)
              from public.user_follows uf
              join public.profiles follower
                on follower.id = uf.follower_id
             where uf.following_id = v_user_id
               and follower.account_status = 'active'
        ),
        (
            select pg_catalog.count(distinct uf.following_id)
              from public.user_follows uf
              join public.profiles following
                on following.id = uf.following_id
             where uf.follower_id = v_user_id
               and following.account_status = 'active'
        );
end;
$function$;

revoke all on function public.nexo_get_my_profile_counts()
    from public, anon;
grant execute on function public.nexo_get_my_profile_counts()
    to authenticated;

comment on function public.nexo_get_my_profile_counts()
    is 'Returns only the signed-in member relationship totals for their own profile.';
