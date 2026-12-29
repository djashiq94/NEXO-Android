-- Field-level privacy for workplace and education, reusing existing profile tables.
-- New columns are nullable and intentionally have no default/backfill; NULL is
-- interpreted as only_me so existing accounts remain private without row writes.

begin;

alter table public.profile_privacy
    add column if not exists workplace_visibility text
        check (workplace_visibility is null or workplace_visibility in ('public','friends','only_me'));
alter table public.profile_privacy
    add column if not exists education_visibility text
        check (education_visibility is null or education_visibility in ('public','friends','only_me'));

create or replace function public.nexo_get_member_profile_v2(p_member_user_id uuid)
returns table (
    user_id uuid,
    member_id bigint,
    username text,
    first_name text,
    last_name text,
    profile_photo_url text,
    cover_photo_url text,
    bio text,
    city text,
    hometown text,
    date_of_birth date,
    is_friend boolean,
    is_following boolean,
    is_followed_by boolean,
    outgoing_request_pending boolean,
    incoming_request_pending boolean,
    friends_count bigint,
    followers_count bigint,
    following_count bigint,
    can_view_profile_details boolean,
    can_view_friend_list boolean,
    workplace text,
    education text
)
language plpgsql
stable
security definer
set search_path to ''
as $function$
declare
    v_profile record;
    v_workplace text;
    v_education text;
    v_workplace_visibility text;
    v_education_visibility text;
begin
    select * into v_profile
    from public.nexo_get_member_profile(p_member_user_id);

    if not found then
        raise exception 'Profile is unavailable' using errcode = '42501';
    end if;

    select
        mp.workplace,
        mp.education,
        coalesce(pp.workplace_visibility, 'only_me'),
        coalesce(pp.education_visibility, 'only_me')
    into
        v_workplace,
        v_education,
        v_workplace_visibility,
        v_education_visibility
    from public.profiles p
    left join public.member_private mp on mp.user_id = p.id
    left join public.profile_privacy pp on pp.user_id = p.id
    where p.id = p_member_user_id
      and p.account_status = 'active';

    if not found then
        raise exception 'Profile is unavailable' using errcode = '42501';
    end if;

    if v_profile.can_view_profile_details then
        if v_workplace_visibility = 'public'
           or (v_workplace_visibility = 'friends' and v_profile.is_friend) then
            null;
        else
            v_workplace := null;
        end if;

        if v_education_visibility = 'public'
           or (v_education_visibility = 'friends' and v_profile.is_friend) then
            null;
        else
            v_education := null;
        end if;
    else
        v_workplace := null;
        v_education := null;
    end if;

    return query
    select
        v_profile.user_id,
        v_profile.member_id,
        v_profile.username,
        v_profile.first_name,
        v_profile.last_name,
        v_profile.profile_photo_url,
        v_profile.cover_photo_url,
        v_profile.bio,
        v_profile.city,
        v_profile.hometown,
        v_profile.date_of_birth,
        v_profile.is_friend,
        v_profile.is_following,
        v_profile.is_followed_by,
        v_profile.outgoing_request_pending,
        v_profile.incoming_request_pending,
        v_profile.friends_count,
        v_profile.followers_count,
        v_profile.following_count,
        v_profile.can_view_profile_details,
        v_profile.can_view_friend_list,
        v_workplace,
        v_education;
end;
$function$;

create or replace function public.nexo_get_my_profile_preview_v2(
    p_viewer_user_id uuid default null
)
returns table (
    user_id uuid,
    member_id bigint,
    username text,
    first_name text,
    last_name text,
    profile_photo_url text,
    cover_photo_url text,
    bio text,
    city text,
    hometown text,
    date_of_birth date,
    is_friend boolean,
    is_following boolean,
    is_followed_by boolean,
    outgoing_request_pending boolean,
    incoming_request_pending boolean,
    friends_count bigint,
    followers_count bigint,
    following_count bigint,
    can_view_profile_details boolean,
    can_view_friend_list boolean,
    workplace text,
    education text
)
language plpgsql
stable
security definer
set search_path to ''
as $function$
declare
    v_profile record;
    v_owner_id uuid := auth.uid();
    v_workplace text;
    v_education text;
    v_workplace_visibility text;
    v_education_visibility text;
begin
    select * into v_profile
    from public.nexo_get_my_profile_preview(p_viewer_user_id);

    if not found then
        raise exception 'Profile preview is unavailable' using errcode = '42501';
    end if;

    select
        mp.workplace,
        mp.education,
        coalesce(pp.workplace_visibility, 'only_me'),
        coalesce(pp.education_visibility, 'only_me')
    into
        v_workplace,
        v_education,
        v_workplace_visibility,
        v_education_visibility
    from public.profiles p
    left join public.member_private mp on mp.user_id = p.id
    left join public.profile_privacy pp on pp.user_id = p.id
    where p.id = v_owner_id
      and p.account_status = 'active';

    if not found then
        raise exception 'Active profile is unavailable' using errcode = '42501';
    end if;

    if v_profile.can_view_profile_details then
        if v_workplace_visibility = 'public'
           or (v_workplace_visibility = 'friends' and v_profile.is_friend) then
            null;
        else
            v_workplace := null;
        end if;

        if v_education_visibility = 'public'
           or (v_education_visibility = 'friends' and v_profile.is_friend) then
            null;
        else
            v_education := null;
        end if;
    else
        v_workplace := null;
        v_education := null;
    end if;

    return query
    select
        v_profile.user_id,
        v_profile.member_id,
        v_profile.username,
        v_profile.first_name,
        v_profile.last_name,
        v_profile.profile_photo_url,
        v_profile.cover_photo_url,
        v_profile.bio,
        v_profile.city,
        v_profile.hometown,
        v_profile.date_of_birth,
        v_profile.is_friend,
        v_profile.is_following,
        v_profile.is_followed_by,
        v_profile.outgoing_request_pending,
        v_profile.incoming_request_pending,
        v_profile.friends_count,
        v_profile.followers_count,
        v_profile.following_count,
        v_profile.can_view_profile_details,
        v_profile.can_view_friend_list,
        v_workplace,
        v_education;
end;
$function$;

revoke all on function public.nexo_get_member_profile_v2(uuid) from public, anon;
grant execute on function public.nexo_get_member_profile_v2(uuid) to authenticated;
revoke all on function public.nexo_get_my_profile_preview_v2(uuid) from public, anon;
grant execute on function public.nexo_get_my_profile_preview_v2(uuid) to authenticated;

commit;
