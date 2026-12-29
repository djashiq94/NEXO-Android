-- Make profile companion rows resilient without backfilling or mutating existing accounts.
-- Missing privacy is treated conservatively by the profile RPC until the owner row exists.

begin;

create or replace function public.nexo_ensure_profile_companion_rows()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    insert into public.member_private (user_id)
    values (new.id)
    on conflict (user_id) do nothing;

    insert into public.profile_privacy (user_id)
    values (new.id)
    on conflict (user_id) do nothing;

    return new;
end;
$function$;

revoke all on function public.nexo_ensure_profile_companion_rows() from public, anon, authenticated;

drop trigger if exists nexo_profile_companion_rows_after_insert on public.profiles;
create trigger nexo_profile_companion_rows_after_insert
after insert on public.profiles
for each row
execute function public.nexo_ensure_profile_companion_rows();

create or replace function public.nexo_get_member_profile(p_member_user_id uuid)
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
    can_view_friend_list boolean
)
language plpgsql
stable
security definer
set search_path to ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_target_id uuid;
    v_member_id bigint;
    v_username text;
    v_first_name text;
    v_last_name text;
    v_profile_photo_url text;
    v_cover_photo_url text;
    v_bio text;
    v_city text;
    v_hometown text;
    v_date_of_birth date;
    v_profile_visibility text;
    v_dob_visibility text;
    v_friend_list_visibility text;
    v_allow_name_discovery boolean;
    v_allow_username_discovery boolean;
    v_is_friend boolean := false;
    v_can_view_details boolean := false;
    v_can_view_dob boolean := false;
    v_can_view_friend_list boolean := false;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required';
    end if;
    if p_member_user_id is null or p_member_user_id = v_viewer_id then
        raise exception 'Profile is unavailable';
    end if;

    select
        p.id, p.member_id, p.username, p.first_name, p.last_name,
        p.profile_photo_url, p.cover_photo_url, p.bio, p.city, p.hometown,
        mp.date_of_birth,
        coalesce(pp.profile_visibility, 'friends'),
        coalesce(pp.dob_visibility, 'only_me'),
        coalesce(pp.friend_list_visibility, 'friends'),
        coalesce(pp.allow_name_discovery, false),
        coalesce(pp.allow_username_discovery, false)
    into
        v_target_id, v_member_id, v_username, v_first_name, v_last_name,
        v_profile_photo_url, v_cover_photo_url, v_bio, v_city, v_hometown,
        v_date_of_birth, v_profile_visibility, v_dob_visibility,
        v_friend_list_visibility, v_allow_name_discovery,
        v_allow_username_discovery
    from public.profiles p
    left join public.profile_privacy pp on pp.user_id = p.id
    left join public.member_private mp on mp.user_id = p.id
    where p.id = p_member_user_id
      and p.id <> v_viewer_id
      and p.account_status = 'active';

    if not found then
        raise exception 'Profile is unavailable';
    end if;

    select exists (
        select 1 from public.friendships f
        where (f.user_one_id = v_viewer_id and f.user_two_id = v_target_id)
           or (f.user_one_id = v_target_id and f.user_two_id = v_viewer_id)
    ) into v_is_friend;

    v_can_view_details :=
        not public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        and (
            v_profile_visibility = 'public'
            or (v_profile_visibility = 'friends' and v_is_friend)
        );

    v_can_view_dob :=
        not public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        and (
            v_dob_visibility = 'public'
            or (v_dob_visibility = 'friends' and v_is_friend)
        );

    v_can_view_friend_list :=
        not public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        and (
            v_friend_list_visibility = 'public'
            or (v_friend_list_visibility = 'friends' and v_is_friend)
            or (
                v_friend_list_visibility = 'custom'
                and v_is_friend
                and exists (
                    select 1
                    from public.friend_list_custom_audience a
                    where a.owner_user_id = v_target_id
                      and a.viewer_user_id = v_viewer_id
                )
            )
        );

    return query
    select
        v_target_id,
        v_member_id,
        case when v_allow_username_discovery then v_username else null end,
        case when v_allow_name_discovery then v_first_name else null end,
        case when v_allow_name_discovery then v_last_name else null end,
        case when v_can_view_details then v_profile_photo_url else null end,
        case when v_can_view_details then v_cover_photo_url else null end,
        case when v_can_view_details then v_bio else null end,
        case when v_can_view_details then v_city else null end,
        case when v_can_view_details then v_hometown else null end,
        case when v_can_view_dob then v_date_of_birth else null end,
        v_is_friend,
        exists (
            select 1 from public.user_follows uf
            where uf.follower_id = v_viewer_id and uf.following_id = v_target_id
        ),
        exists (
            select 1 from public.user_follows uf
            where uf.follower_id = v_target_id and uf.following_id = v_viewer_id
        ),
        exists (
            select 1 from public.friend_requests fr
            where fr.sender_id = v_viewer_id and fr.receiver_id = v_target_id
              and fr.status = 'pending'
        ),
        exists (
            select 1 from public.friend_requests fr
            where fr.sender_id = v_target_id and fr.receiver_id = v_viewer_id
              and fr.status = 'pending'
        ),
        case when v_can_view_friend_list then (
            select count(distinct case
                when f.user_one_id = v_target_id then f.user_two_id
                else f.user_one_id
            end)
            from public.friendships f
            where f.user_one_id = v_target_id or f.user_two_id = v_target_id
        ) else null::bigint end,
        case when v_can_view_friend_list then (
            select count(distinct uf.follower_id)
            from public.user_follows uf
            where uf.following_id = v_target_id
        ) else null::bigint end,
        case when v_can_view_friend_list then (
            select count(distinct uf.following_id)
            from public.user_follows uf
            where uf.follower_id = v_target_id
        ) else null::bigint end,
        v_can_view_details,
        v_can_view_friend_list;
end;
$function$;

revoke all on function public.nexo_get_member_profile(uuid) from public, anon;
grant execute on function public.nexo_get_member_profile(uuid) to authenticated;

commit;
