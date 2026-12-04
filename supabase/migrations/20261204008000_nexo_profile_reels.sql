begin;

create or replace function public.nexo_posts_get_member_reels(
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
    shared_created_at timestamptz,
    video_attachment_id uuid,
    video_post_id uuid,
    video_storage_bucket text,
    video_storage_path text,
    video_file_name text,
    video_mime_type text,
    video_file_size_bytes bigint,
    video_sort_order integer,
    video_created_at timestamptz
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
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_member_user_id is null then
        raise exception 'Member profile is unavailable';
    end if;
    if p_limit is null or p_limit not between 1 and 30
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid profile Reels page' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_viewer_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    select pp.profile_visibility
    into v_profile_visibility
    from public.profiles pr
    join public.profile_privacy pp on pp.user_id = pr.id
    where pr.id = p_member_user_id
      and pr.account_status = 'active';

    if not found then
        raise exception 'Member profile is unavailable';
    end if;

    if p_member_user_id <> v_viewer_id then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_viewer_id and b.blocked_id = p_member_user_id)
               or (b.blocker_id = p_member_user_id and b.blocked_id = v_viewer_id)
        ) then
            return;
        end if;

        if public.nexo_profile_lock_blocks_view(p_member_user_id, v_viewer_id) then
            return;
        end if;

        select exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_viewer_id and f.user_two_id = p_member_user_id)
               or (f.user_one_id = p_member_user_id and f.user_two_id = v_viewer_id)
        ) into v_is_friend;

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
        case when p.author_id = v_viewer_id or coalesce(pp.allow_name_discovery, false)
            then pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, ''))
            else 'NEXO member' end,
        case when p.author_id = v_viewer_id or coalesce(pp.allow_username_discovery, false)
            then pr.username::text else null::text end,
        case when p.author_id = v_viewer_id or v_profile_visibility = 'public'
            or (v_profile_visibility = 'friends' and v_is_friend)
            then pr.profile_photo_url::text else null::text end,
        p.content,
        p.visibility,
        p.created_at,
        (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id),
        (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
        (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = v_viewer_id limit 1),
        p.shared_post_id,
        case when original.id is null then null
            when original.author_id = v_viewer_id or coalesce(original_priv.allow_name_discovery, false)
            then pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
            else 'NEXO member' end,
        original.content,
        original.created_at,
        pa.id,
        source_post.id,
        pa.storage_bucket,
        pa.storage_path,
        pa.file_name,
        pa.mime_type,
        pa.file_size_bytes,
        pa.sort_order,
        pa.created_at
    from public.posts p
    join public.profiles pr on pr.id = p.author_id
    left join public.profile_privacy pp on pp.user_id = pr.id
    left join public.posts original on original.id = p.shared_post_id
    left join public.profiles original_author on original_author.id = original.author_id
    left join public.profile_privacy original_priv on original_priv.user_id = original.author_id
    join public.posts source_post on source_post.id = coalesce(p.shared_post_id, p.id)
    join public.post_attachments pa on pa.post_id = source_post.id
        and pa.author_id = source_post.author_id
        and pa.media_type = 'video'
        and pa.mime_type = 'video/mp4'
        and pa.storage_bucket = 'nexo-post-media'
    where p.author_id = p_member_user_id
      and p.status = 'active' and p.deleted_at is null
      and pr.account_status = 'active'
      and source_post.status = 'active' and source_post.deleted_at is null
      and public.nexo_posts_can_view_post(p.id)
      and public.nexo_posts_can_view_post(source_post.id)
    order by p.created_at desc, p.id desc, pa.sort_order, pa.id
    limit p_limit offset p_offset;
end;
$$;

revoke all on function public.nexo_posts_get_member_reels(uuid,integer,integer) from public, anon;
grant execute on function public.nexo_posts_get_member_reels(uuid,integer,integer) to authenticated;

commit;
