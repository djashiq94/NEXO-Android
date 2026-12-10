-- Facebook-inspired NEXO feed scopes, profile media gallery, and profile identity privacy.
-- Applied to Supabase project ruerfdxpbywfyqtgzopi on 3 December 2026.

begin;

create or replace function public.nexo_posts_get_member_profile(
    p_member_user_id uuid,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    post_id uuid, author_id uuid, author_name text, username text,
    profile_photo_url text, content text, visibility text, created_at timestamptz,
    reaction_count bigint, comment_count bigint, viewer_reaction text
)
language plpgsql stable security definer set search_path = ''
as $function$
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
    select p.id, p.author_id,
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
        (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = v_viewer_id limit 1)
      from public.posts p
      join public.profiles pr on pr.id = p.author_id
      left join public.profile_privacy author_priv on author_priv.user_id = pr.id
     where p.author_id = p_member_user_id
       and p.status = 'active' and p.deleted_at is null
       and pr.account_status = 'active'
       and public.nexo_posts_can_view_post(p.id)
     order by p.created_at desc, p.id desc
     limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_posts_get_feed_scoped(
    p_limit integer default 30,
    p_offset integer default 0,
    p_scope text default 'all'
)
returns table (
    post_id uuid, author_id uuid, author_name text, username text,
    profile_photo_url text, content text, visibility text, created_at timestamptz,
    reaction_count bigint, comment_count bigint, viewer_reaction text
)
language plpgsql stable security definer set search_path = ''
as $function$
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
    select p.id, p.author_id,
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
        (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = v_viewer_id limit 1)
      from public.posts p
      join public.profiles pr on pr.id = p.author_id
      left join public.profile_privacy pp on pp.user_id = pr.id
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
$function$;

create or replace function public.nexo_posts_get_member_media(
    p_member_user_id uuid,
    p_limit integer default 60,
    p_offset integer default 0
)
returns table (
    attachment_id uuid, post_id uuid, media_type text, mime_type text,
    storage_bucket text, storage_path text, file_name text,
    file_size_bytes bigint, sort_order integer, created_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $function$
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
    if p_limit is null or p_limit not between 1 and 60
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid profile media page';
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
    select a.id, a.post_id, a.media_type, a.mime_type, a.storage_bucket,
           a.storage_path, a.file_name, a.file_size_bytes, a.sort_order, a.created_at
      from public.post_attachments a
      join public.posts p on p.id = a.post_id
     where p.author_id = p_member_user_id
       and p.status = 'active' and p.deleted_at is null
       and public.nexo_posts_can_view_post(p.id)
     order by p.created_at desc, p.id desc, a.sort_order, a.created_at
     limit p_limit offset p_offset;
end;
$function$;

revoke all on function public.nexo_posts_get_member_profile(uuid, integer, integer) from public, anon;
grant execute on function public.nexo_posts_get_member_profile(uuid, integer, integer) to authenticated;
revoke all on function public.nexo_posts_get_feed_scoped(integer, integer, text) from public, anon;
grant execute on function public.nexo_posts_get_feed_scoped(integer, integer, text) to authenticated;
revoke all on function public.nexo_posts_get_member_media(uuid, integer, integer) from public, anon;
grant execute on function public.nexo_posts_get_member_media(uuid, integer, integer) to authenticated;

comment on function public.nexo_posts_get_feed_scoped(integer, integer, text)
    is 'Paginated For you, Friends, or Following feed with post audience, mutual-block, discovery, and profile-photo privacy checks.';
comment on function public.nexo_posts_get_member_media(uuid, integer, integer)
    is 'Returns only member media from visible posts after profile-audience, block, and per-post audience checks.';

commit;
