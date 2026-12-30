-- Correct arbitrary-viewer profile-lock evaluation for internal Post/tag checks.
-- The public helper intentionally binds its viewer argument to auth.uid(); internal
-- server authorization must use this private evaluator instead of weakening that ACL.

begin;

create or replace function private.nexo_profile_lock_blocks_view_for_viewer(
    p_owner_user_id uuid,
    p_viewer_user_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select case
        when p_owner_user_id is null or p_viewer_user_id is null then true
        when not exists (
            select 1 from public.profiles viewer
            where viewer.id = p_viewer_user_id
              and viewer.account_status = 'active'
        ) then true
        when p_owner_user_id = p_viewer_user_id then false
        when not exists (
            select 1 from public.profiles owner_profile
            where owner_profile.id = p_owner_user_id
              and owner_profile.account_status = 'active'
        ) then true
        when exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = p_owner_user_id and b.blocked_id = p_viewer_user_id)
               or (b.blocker_id = p_viewer_user_id and b.blocked_id = p_owner_user_id)
        ) then true
        else coalesce((
            select privacy.profile_locked
            from public.profile_privacy privacy
            where privacy.user_id = p_owner_user_id
        ), false)
        and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = p_owner_user_id and f.user_two_id = p_viewer_user_id)
               or (f.user_two_id = p_owner_user_id and f.user_one_id = p_viewer_user_id)
        )
    end;
$function$;

revoke all on function private.nexo_profile_lock_blocks_view_for_viewer(uuid,uuid)
    from public, anon, authenticated;

do $migration$
declare
    v_definition text;
    v_old_call text := 'public.nexo_profile_lock_blocks_view(';
    v_new_call text := 'private.nexo_profile_lock_blocks_view_for_viewer(';
    v_old_count integer;
begin
    v_definition := pg_get_functiondef(
        'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure
    );

    v_old_count := (
        length(v_definition) - length(replace(v_definition, v_old_call, ''))
    ) / length(v_old_call);

    if v_old_count = 0 then
        if position(v_new_call in v_definition) = 0 then
            raise exception 'Internal Post visibility evaluator has no recognized profile-lock call';
        end if;
        return;
    end if;

    v_definition := replace(v_definition, v_old_call, v_new_call);
    execute v_definition;
end;
$migration$;

do $assert$
declare
    v_definition text;
begin
    select pg_get_functiondef(
        'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure
    ) into v_definition;

    if position(
        'private.nexo_profile_lock_blocks_view_for_viewer(' in lower(v_definition)
    ) = 0 or position(
        'public.nexo_profile_lock_blocks_view(' in lower(v_definition)
    ) > 0 then
        raise exception 'Internal Post visibility evaluator was not repointed to the private arbitrary-viewer profile-lock helper';
    end if;

    if has_function_privilege(
        'authenticated',
        'private.nexo_profile_lock_blocks_view_for_viewer(uuid,uuid)',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'private.nexo_profile_lock_blocks_view_for_viewer(uuid,uuid)',
        'EXECUTE'
    ) then
        raise exception 'Private arbitrary-viewer profile-lock helper must not be executable by client roles';
    end if;
end;
$assert$;

commit;
