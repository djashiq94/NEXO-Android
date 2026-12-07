-- NEXO security integration invariants.
-- Run against a Supabase project as the postgres role. This test performs no
-- persistent writes: all synthetic JWT claims are transaction-local.
begin;

do $$
declare
    v_definition text;
    v_policy_count integer;
    v_detail text;
    v_message text;
    v_user_id uuid := '00000000-0000-4000-8000-000000000001';
    v_session_id uuid := '00000000-0000-4000-8000-000000000002';
begin
    -- Verify that PostgREST rejects stale/revoked session IDs before RPC access.
    select pg_get_functiondef('public.nexo_mfa_pre_request()'::regprocedure)
      into v_definition;
    if position('auth.sessions' in v_definition) = 0
       or position('NEXO_SESSION_REVOKED' in v_definition) = 0
       or position('auth.mfa_factors' in v_definition) = 0
       or position('NEXO_MFA_REQUIRED' in v_definition) = 0 then
        raise exception 'PostgREST pre-request security contract is incomplete';
    end if;

    -- Realtime presence has explicit own-publish and authorized-viewer policies,
    -- and both are additionally constrained by the restrictive AAL2/session policy.
    if not exists (
        select 1 from pg_policies
        where schemaname = 'realtime' and tablename = 'messages'
          and policyname = 'NEXO users publish own presence' and cmd = 'INSERT'
    ) or not exists (
        select 1 from pg_policies
        where schemaname = 'realtime' and tablename = 'messages'
          and policyname = 'NEXO presence authorized viewers' and cmd = 'SELECT'
    ) then
        raise exception 'Realtime presence authorization policies are missing';
    end if;

    -- The same live-session and verified-factor predicate protects RLS services.
    select pg_get_functiondef('public.nexo_mfa_access_allowed()'::regprocedure)
      into v_definition;
    if position('auth.sessions' in v_definition) = 0
       or position('auth.mfa_factors' in v_definition) = 0 then
        raise exception 'Shared database security predicate is incomplete';
    end if;

    -- Every exposed authenticated policy surface must carry the restrictive gate.
    select count(*) into v_policy_count
    from pg_policies
    where policyname = 'nexo_require_aal2_for_enrolled_users'
      and permissive = 'RESTRICTIVE'
      and roles @> array['authenticated']::name[]
      and (
        (schemaname = 'public')
        or (schemaname = 'storage' and tablename = 'objects')
        or (schemaname = 'realtime' and tablename = 'messages')
      );
    if v_policy_count < 19 then
        raise exception 'Expected at least 19 restrictive MFA/session policies; found %', v_policy_count;
    end if;

    -- Profile pinning is one-per-owner, owner-only, and limited to active own posts.
    if to_regclass('public.profile_pinned_posts') is null then
        raise exception 'Profile pinned-post table is missing';
    end if;
    select pg_get_functiondef('public.nexo_profile_pin_post(uuid)'::regprocedure)
      into v_definition;
    if position('p.author_id = v_user_id' in v_definition) = 0
       or position('p.status = ''active''' in v_definition) = 0
       or position('p.deleted_at is null' in v_definition) = 0 then
        raise exception 'Profile pin RPC does not enforce post ownership and active state';
    end if;

    select pg_get_functiondef('public.nexo_profile_pinned_post_get(uuid)'::regprocedure)
      into v_definition;
    if position('nexo_profile_lock_blocks_view' in v_definition) = 0
       or position('nexo_posts_can_view_post' in v_definition) = 0
       or position('user_blocks' in v_definition) = 0 then
        raise exception 'Pinned-post lookup does not enforce profile and post privacy';
    end if;

    select pg_get_functiondef('public.nexo_posts_get_member_reels(uuid,integer,integer)'::regprocedure)
      into v_definition;
    if position('nexo_profile_lock_blocks_view' in v_definition) = 0
       or position('nexo_posts_can_view_post' in v_definition) = 0
       or position('p.author_id = p_member_user_id' in v_definition) = 0 then
        raise exception 'Member Reels RPC does not enforce owner and privacy filters';
    end if;

    if not exists (
        select 1 from pg_policies
        where schemaname = 'public'
          and tablename = 'profile_pinned_posts'
          and policyname = 'nexo_require_aal2_for_enrolled_users'
          and permissive = 'RESTRICTIVE'
          and roles @> array['authenticated']::name[]
    ) then
        raise exception 'Profile pinned-post table is missing the restrictive MFA/session policy';
    end if;

    -- Message insert notifications pass an integer literal priority.
    -- Keep the compatibility overload present and private so the AFTER INSERT
    -- trigger cannot roll back a message because of function resolution drift.
    if to_regprocedure(
        'public.nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text)'
    ) is null or to_regprocedure(
        'public.nexo_notifications_record(uuid,uuid,text,text,smallint,text,text,text,uuid,text)'
    ) is null then
        raise exception 'Notification writer priority overloads are missing';
    end if;

    if has_function_privilege(
        'anon',
        'public.nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text)',
        'EXECUTE'
    ) or has_function_privilege(
        'authenticated',
        'public.nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text)',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'public.nexo_notifications_record(uuid,uuid,text,text,smallint,text,text,text,uuid,text)',
        'EXECUTE'
    ) or has_function_privilege(
        'authenticated',
        'public.nexo_notifications_record(uuid,uuid,text,text,smallint,text,text,text,uuid,text)',
        'EXECUTE'
    ) then
        raise exception 'Internal notification writer overloads are exposed to client roles';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_message()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('0,' in v_definition) = 0
       or position('conversation' in v_definition) = 0 then
        raise exception 'Message notification trigger contract changed unexpectedly';
    end if;

    -- Feed social notifications must remain attached to both event tables.
    -- Each trigger writes the in-app inbox row first, then enqueues push only
    -- when the internal writer returns a valid notification ID.
    if not exists (
        select 1
        from pg_trigger t
        where t.tgrelid = 'public.post_reactions'::regclass
          and t.tgname = 'nexo_notifications_post_reaction_insert'
          and not t.tgisinternal
          and t.tgenabled <> 'D'
    ) or not exists (
        select 1
        from pg_trigger t
        where t.tgrelid = 'public.post_comments'::regclass
          and t.tgname = 'nexo_notifications_post_comment_insert'
          and not t.tgisinternal
          and t.tgenabled <> 'D'
    ) then
        raise exception 'Post reaction/comment notification triggers are missing or disabled';
    end if;

    -- Friend-request and group-invitation pushes use one normalized enqueue path.
    -- The legacy push-only triggers must be absent after the forward migration,
    -- while the inbox triggers remain enabled. The legacy SECURITY DEFINER trigger
    -- functions stay private even though PostgreSQL no longer invokes them.
    if not exists (
        select 1 from pg_trigger t
        where t.tgrelid = 'public.friend_requests'::regclass
          and t.tgname = 'nexo_notifications_friend_request_insert'
          and not t.tgisinternal and t.tgenabled <> 'D'
    ) or not exists (
        select 1 from pg_trigger t
        where t.tgrelid = 'public.group_invitations'::regclass
          and t.tgname = 'nexo_notifications_group_invitation_insert'
          and not t.tgisinternal and t.tgenabled <> 'D'
    ) then
        raise exception 'Friend-request/group-invitation inbox triggers are missing or disabled';
    end if;

    if exists (
        select 1 from pg_trigger t
        where not t.tgisinternal
          and (
            (t.tgrelid = 'public.friend_requests'::regclass
             and t.tgname = 'nexo_push_friend_request_insert')
            or
            (t.tgrelid = 'public.group_invitations'::regclass
             and t.tgname = 'nexo_push_group_invitation_insert')
          )
    ) then
        raise exception 'Legacy friend-request/group-invitation push-only triggers remain attached';
    end if;

    if to_regclass('public.uq_nexo_push_event_device') is null then
        raise exception 'Per-device push event idempotency index is missing';
    end if;

    if has_function_privilege(
        'anon',
        'public.nexo_push_on_friend_request()',
        'EXECUTE'
    ) or has_function_privilege(
        'authenticated',
        'public.nexo_push_on_friend_request()',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'public.nexo_push_on_group_invitation()',
        'EXECUTE'
    ) or has_function_privilege(
        'authenticated',
        'public.nexo_push_on_group_invitation()',
        'EXECUTE'
    ) then
        raise exception 'Legacy push-only SECURITY DEFINER functions are exposed to client roles';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_friend_request_accepted()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'friend_request_accepted' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'profile' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('new.receiver_id::text' in v_definition) = 0 then
        raise exception 'Accepted friend request push target contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_friend_request()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'friend_request' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'profile' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('new.sender_id::text' in v_definition) = 0 then
        raise exception 'Friend request notification/push target contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_group_invitation()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position('group_notifications_enabled' in v_definition) = 0
       or position(chr(39) || 'event_id' || chr(39) in v_definition) = 0
       or position('new.id::text' in v_definition) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'group_invitation' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'conversation' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('new.conversation_id::text' in v_definition) = 0 then
        raise exception 'Group invitation notification/push target contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_mention()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'mention' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'post' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('v_post_id::text' in v_definition) = 0 then
        raise exception 'Mention notification/push post target contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_daily_birthdays()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'friend_birthday' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'profile' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('v_birthday.id::text' in v_definition) = 0 then
        raise exception 'Birthday notification/push profile target contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_post_reaction()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'post_reaction:' || chr(39) in v_definition) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'post_reaction' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'post' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('new.post_id::text' in v_definition) = 0 then
        raise exception 'Post reaction notification/push grouping contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_post_comment()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position(chr(39) || 'post_comment:' || chr(39) in v_definition) = 0
       or position(chr(39) || 'event_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'post_comment' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_type' || chr(39) in v_definition) = 0
       or position(chr(39) || 'post' || chr(39) in v_definition) = 0
       or position(chr(39) || 'target_id' || chr(39) in v_definition) = 0
       or position('new.post_id::text' in v_definition) = 0 then
        raise exception 'Post comment notification/push grouping contract changed unexpectedly';
    end if;

    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post_reaction:'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
event_type'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post_reaction'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
target_type'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
target_id'$needle$ in v_definition) = 0
       or position('new.post_id::text' in v_definition) = 0 then
        raise exception 'Post reaction notification/push grouping contract changed unexpectedly';
    end if;

    select pg_get_functiondef('public.nexo_notifications_on_post_comment()'::regprocedure)
      into v_definition;
    if position('nexo_notifications_record' in v_definition) = 0
       or position('nexo_push_enqueue_to_active_devices' in v_definition) = 0
       or position('v_notification_id is not null' in lower(v_definition)) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post_comment:'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
event_type'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post_comment'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
target_type'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
post'$needle$ in v_definition) = 0
       or position($needle
    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
target_id'$needle$ in v_definition) = 0
       or position('new.post_id::text' in v_definition) = 0 then
        raise exception 'Post comment notification/push grouping contract changed unexpectedly';
    end if;

    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    if has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Session RPCs must be callable by authenticated users and not anon/public.
    if not has_function_privilege('authenticated', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_get_my(integer,integer)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_auth_sessions_revoke(uuid)', 'EXECUTE') then
        raise exception 'Session RPC execute grants are not least-privilege';
    end if;

    -- Simulate a correctly shaped but already-revoked access JWT. The
    -- pre-request hook must reject it before PostgREST executes an RPC.
    perform set_config(
      'request.jwt.claims',
      json_build_object(
        'sub', v_user_id::text,
        'role', 'authenticated',
        'session_id', v_session_id::text,
        'aal', 'aal1'
      )::text,
      true
    );
    perform set_config('request.jwt.claim.sub', v_user_id::text, true);
    if public.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform public.nexo_mfa_pre_request();
        raise exception 'Revoked session unexpectedly passed the PostgREST pre-request hook';
    exception when insufficient_privilege then
        get stacked diagnostics v_detail = pg_exception_detail;
        if v_detail <> 'NEXO_SESSION_REVOKED' then
            raise exception 'Unexpected pre-request rejection detail: %', v_detail;
        end if;
    end;

    -- The current session cannot be revoked through the per-session endpoint.
    begin
        perform public.nexo_auth_sessions_revoke(v_session_id);
        raise exception 'Current-session revocation unexpectedly succeeded';
    exception when invalid_parameter_value then
        get stacked diagnostics v_message = message_text;
        if position('current session' in lower(v_message)) = 0 then
            raise exception 'Unexpected current-session protection message: %', v_message;
        end if;
    end;
end;
$$;

rollback;
