begin;

alter table public.profile_privacy
    add column if not exists profile_locked boolean not null default false;

create or replace function public.nexo_profile_lock_blocks_view(
    p_owner_user_id uuid,
    p_viewer_user_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select case
        when p_owner_user_id is null or p_viewer_user_id is null then true
        when p_owner_user_id = p_viewer_user_id then false
        when not exists (
            select 1 from public.profile_privacy pp
            where pp.user_id = p_owner_user_id
        ) then true
        when exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = p_owner_user_id and b.blocked_id = p_viewer_user_id)
               or (b.blocker_id = p_viewer_user_id and b.blocked_id = p_owner_user_id)
        ) then true
        else coalesce((
            select pp.profile_locked
            from public.profile_privacy pp
            where pp.user_id = p_owner_user_id
        ), false)
        and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = p_owner_user_id and f.user_two_id = p_viewer_user_id)
               or (f.user_two_id = p_owner_user_id and f.user_one_id = p_viewer_user_id)
        )
    end;
$$;

revoke all on function public.nexo_profile_lock_blocks_view(uuid, uuid) from public, anon;
grant execute on function public.nexo_profile_lock_blocks_view(uuid, uuid) to authenticated, service_role;

do $$
declare
    v_def text;
    v_old text;
    v_new text;
begin
    -- Member profile details, DOB and friend counts.
    v_def := pg_get_functiondef('public.nexo_get_member_profile(uuid)'::regprocedure);
    v_old := 'v_can_view_details :=
        v_profile_visibility = ''public''
        OR (v_profile_visibility = ''friends'' AND v_is_friend);';
    v_new := 'v_can_view_details :=
        NOT public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        AND (v_profile_visibility = ''public''
        OR (v_profile_visibility = ''friends'' AND v_is_friend));';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch member profile detail visibility'; end if;
    v_def := replace(v_def, v_old, v_new);

    v_old := 'v_can_view_dob :=
        v_dob_visibility = ''public''
        OR (v_dob_visibility = ''friends'' AND v_is_friend);';
    v_new := 'v_can_view_dob :=
        NOT public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        AND (v_dob_visibility = ''public''
        OR (v_dob_visibility = ''friends'' AND v_is_friend));';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch member profile date-of-birth visibility'; end if;
    v_def := replace(v_def, v_old, v_new);

    v_old := 'v_can_view_friend_list :=
        v_friend_list_visibility = ''public''
        OR (v_friend_list_visibility = ''friends'' AND v_is_friend)
        OR (
            v_friend_list_visibility = ''custom''
            AND v_is_friend
            AND EXISTS (
                SELECT 1
                FROM public.friend_list_custom_audience a
                WHERE a.owner_user_id = v_target_id
                  AND a.viewer_user_id = v_viewer_id
            )
        );';
    v_new := 'v_can_view_friend_list :=
        NOT public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)
        AND (
            v_friend_list_visibility = ''public''
            OR (v_friend_list_visibility = ''friends'' AND v_is_friend)
            OR (
                v_friend_list_visibility = ''custom''
                AND v_is_friend
                AND EXISTS (
                    SELECT 1
                    FROM public.friend_list_custom_audience a
                    WHERE a.owner_user_id = v_target_id
                      AND a.viewer_user_id = v_viewer_id
                )
            )
        );';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch member friend-list visibility'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;

    -- All post surfaces, including profile timeline and Reels, inherit the lock.
    v_def := pg_get_functiondef('public.nexo_posts_can_view_post(uuid)'::regprocedure);
    v_old := 'and author_profile.account_status = ''active'' and auth.uid() is not null
      and (';
    v_new := 'and author_profile.account_status = ''active'' and auth.uid() is not null
      and not public.nexo_profile_lock_blocks_view(p.author_id, auth.uid())
      and (';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch post visibility helper'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;

    -- Albums and album media.
    v_def := pg_get_functiondef('public.nexo_profile_albums_can_view_album(uuid)'::regprocedure);
    v_old := 'and auth.uid() is not null
      and (';
    v_new := 'and auth.uid() is not null
      and not public.nexo_profile_lock_blocks_view(a.owner_id, auth.uid())
      and (';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch profile album visibility'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;

    -- Profile/cover photos in private storage.
    v_def := pg_get_functiondef('public.nexo_can_view_member_profile_media(text)'::regprocedure);
    v_old := 'WHERE pp.user_id::text = v_target_user_id
          AND (';
    v_new := 'WHERE pp.user_id::text = v_target_user_id
          AND NOT public.nexo_profile_lock_blocks_view(pp.user_id, auth.uid())
          AND (';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch profile media storage authorization'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;

    -- Direct friend-list RPC access must obey profile lock too.
    v_def := pg_get_functiondef('public.nexo_get_member_friends(uuid,integer,integer)'::regprocedure);
    v_old := '    v_can_view :=
        v_visibility = ''public''';
    v_new := '    IF public.nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id) THEN
        RAISE EXCEPTION ''Member friend list is unavailable.'';
    END IF;

    v_can_view :=
        v_visibility = ''public''';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch member friends RPC'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;

    -- Story feeds and private story-media URLs follow the same lock rule.
    v_def := pg_get_functiondef('public.nexo_stories_can_view(uuid,uuid)'::regprocedure);
    v_old := 'and viewer_profile.account_status = ''active''
        and (';
    v_new := 'and viewer_profile.account_status = ''active''
        and not public.nexo_profile_lock_blocks_view(s.user_id, p_viewer_id)
        and (';
    if position(v_old in v_def) = 0 then raise exception 'Could not patch story visibility helper'; end if;
    v_def := replace(v_def, v_old, v_new);
    execute v_def;
end;
$$;

commit;
