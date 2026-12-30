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
    v_message_id uuid;
    v_poll_message_id uuid;
    v_location_message_id uuid;
    v_target_user_id uuid;
    v_viewer_user_id uuid;
    v_profile_record record;
    v_private_count integer;
    v_privacy_count integer;
    v_table_name text;
    v_rls_enabled boolean;
    v_feed_function_oid oid;
    v_feed_security_definer boolean;
    v_feed_config text[];
begin
    -- Passwords must never be represented in NEXO's custom public/private schema.
    if exists (
        select 1
        from information_schema.columns
        where table_schema in ('public', 'private')
          and (
            column_name ilike '%password%'
            or column_name ilike '%passwd%'
            or column_name ilike '%password_hash%'
            or column_name ilike '%password_digest%'
          )
    ) then
        raise exception 'Custom NEXO schema contains a password-like column';
    end if;

    -- Verify that PostgREST rejects stale/revoked session IDs before RPC access.
    select pg_get_functiondef('private.nexo_mfa_pre_request()'::regprocedure)
      into v_definition;
    if position('auth.sessions' in v_definition) = 0
       or position('NEXO_SESSION_REVOKED' in v_definition) = 0
       or position('auth.mfa_factors' in v_definition) = 0
       or position('NEXO_MFA_REQUIRED' in v_definition) = 0 then
        raise exception 'PostgREST pre-request security contract is incomplete';
    end if;

    -- Realtime presence has explicit own-publish and authorized-viewer policies,
    -- and both are additionally constrained by the restrictive AAL2/session policy.
    -- Policy names are implementation details; assert the current semantic contract
    -- rather than depending on a stale historical name.
    if not exists (
        select 1 from pg_policies
        where schemaname = 'realtime' and tablename = 'messages'
          and cmd = 'INSERT'
          and roles @> array['authenticated']::name[]
          and coalesce(with_check, '') like '%private.nexo_realtime_presence_can_publish%'
          and coalesce(with_check, '') like '%private.nexo_mfa_access_allowed%'
    ) or not exists (
        select 1 from pg_policies
        where schemaname = 'realtime' and tablename = 'messages'
          and cmd = 'SELECT'
          and roles @> array['authenticated']::name[]
          and coalesce(qual, '') like '%private.nexo_realtime_presence_can_view%'
          and coalesce(qual, '') like '%private.nexo_mfa_access_allowed%'
    ) then
        raise exception 'Realtime presence authorization policies are missing';
    end if;

    -- The same live-session and verified-factor predicate protects RLS services.
    select pg_get_functiondef('private.nexo_mfa_access_allowed()'::regprocedure)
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

    -- News Feed tables stay behind the RPC boundary: RLS remains enabled and
    -- anon/authenticated receive no direct table privileges.
    foreach v_table_name in array array[
        'posts',
        'post_reactions',
        'post_comments',
        'post_attachments',
        'post_comment_reactions',
        'post_background_styles',
        'feed_member_favorites',
        'feed_post_feedback',
        'feed_member_snoozes'
    ] loop
        select c.relrowsecurity
          into v_rls_enabled
          from pg_catalog.pg_class c
          join pg_catalog.pg_namespace n on n.oid = c.relnamespace
         where n.nspname = 'public'
           and c.relname = v_table_name
           and c.relkind = 'r';
        if not found or not coalesce(v_rls_enabled, false) then
            raise exception 'News Feed table % is missing or has RLS disabled', v_table_name;
        end if;
        if has_table_privilege('anon', format('public.%I', v_table_name), 'SELECT')
           or has_table_privilege('anon', format('public.%I', v_table_name), 'INSERT')
           or has_table_privilege('anon', format('public.%I', v_table_name), 'UPDATE')
           or has_table_privilege('anon', format('public.%I', v_table_name), 'DELETE')
           or has_table_privilege('authenticated', format('public.%I', v_table_name), 'SELECT')
           or has_table_privilege('authenticated', format('public.%I', v_table_name), 'INSERT')
           or has_table_privilege('authenticated', format('public.%I', v_table_name), 'UPDATE')
           or has_table_privilege('authenticated', format('public.%I', v_table_name), 'DELETE') then
            raise exception 'News Feed table % has a direct client grant; use its RPC boundary', v_table_name;
        end if;
    end loop;

    -- Cursor and legacy offset feeds must enforce the same active-viewer and
    -- shared-post visibility boundary. These assertions intentionally fail until
    -- the forward-only legacy-feed and post-interaction corrections are applied.
    select p.oid, p.prosecdef, p.proconfig
      into v_feed_function_oid, v_feed_security_definer, v_feed_config
      from pg_catalog.pg_proc p
      join pg_catalog.pg_namespace n on n.oid = p.pronamespace
     where n.nspname = 'public'
       and p.oid = 'public.nexo_posts_get_feed_cursor(text,integer,double precision,integer,integer,timestamptz,uuid,timestamptz)'::regprocedure;
    if v_feed_function_oid is null or not v_feed_security_definer
       or not coalesce(v_feed_config @> ARRAY['search_path=""']::text[], false)
       or not has_function_privilege('authenticated', v_feed_function_oid, 'EXECUTE')
       or has_function_privilege('anon', v_feed_function_oid, 'EXECUTE') then
        raise exception 'News Feed cursor RPC execution/ACL contract is incomplete';
    end if;
    select pg_get_functiondef(v_feed_function_oid) into v_definition;
    if position('account_status = ''active''' in v_definition) = 0
       or position('nexo_posts_can_view_post' in v_definition) = 0
       or position('user_blocks' in v_definition) = 0
       or position('feed_post_feedback' in v_definition) = 0
       or position('feed_member_snoozes' in v_definition) = 0
       or position('ranking_as_of' in v_definition) = 0
       or position('limit (p_limit + 1)' in v_definition) = 0 then
        raise exception 'News Feed cursor visibility/filter/pagination contract is incomplete';
    end if;

    select p.oid, p.prosecdef, p.proconfig
      into v_feed_function_oid, v_feed_security_definer, v_feed_config
      from pg_catalog.pg_proc p
      join pg_catalog.pg_namespace n on n.oid = p.pronamespace
     where n.nspname = 'public'
       and p.oid = 'public.nexo_posts_get_feed(integer,integer)'::regprocedure;
    if v_feed_function_oid is null or not v_feed_security_definer
       or not coalesce(v_feed_config @> ARRAY['search_path=""']::text[], false)
       or not has_function_privilege('authenticated', v_feed_function_oid, 'EXECUTE')
       or has_function_privilege('anon', v_feed_function_oid, 'EXECUTE') then
        raise exception 'Legacy News Feed RPC execution/ACL contract is incomplete';
    end if;
    select pg_get_functiondef(v_feed_function_oid) into v_definition;
    if position('viewer_profile.account_status = ''active''' in v_definition) = 0
       or position('nexo_posts_can_view_post(p.id)' in v_definition) = 0 then
        raise exception 'Legacy News Feed RPC does not enforce active viewer and shared post visibility';
    end if;

    -- Post mutations use the same helper as the cursor feed and reject inactive viewers.
    foreach v_table_name in array array['nexo_posts_add_comment', 'nexo_posts_toggle_reaction'] loop
        if v_table_name = 'nexo_posts_add_comment' then
            v_feed_function_oid := 'public.nexo_posts_add_comment(uuid,text)'::regprocedure;
        else
            v_feed_function_oid := 'public.nexo_posts_toggle_reaction(uuid,text)'::regprocedure;
        end if;
        select p.prosecdef, p.proconfig
          into v_feed_security_definer, v_feed_config
          from pg_catalog.pg_proc p
         where p.oid = v_feed_function_oid;
        if not v_feed_security_definer
           or not coalesce(v_feed_config @> ARRAY['search_path=""']::text[], false)
           or not has_function_privilege('authenticated', v_feed_function_oid, 'EXECUTE')
           or has_function_privilege('anon', v_feed_function_oid, 'EXECUTE') then
            raise exception 'News Feed mutation % execution/ACL contract is incomplete', v_table_name;
        end if;
        select pg_get_functiondef(v_feed_function_oid) into v_definition;
        if position('viewer_profile.account_status = ''active''' in v_definition) = 0
           or position('nexo_posts_can_view_post(p_post_id)' in v_definition) = 0 then
            raise exception 'News Feed mutation % does not enforce active viewer and shared post visibility', v_table_name;
        end if;
    end loop;

    select pg_get_functiondef('public.nexo_posts_can_view_post(uuid)'::regprocedure)
      into v_definition;
    if position('private.nexo_posts_can_view_post_for_viewer(p_post_id, auth.uid())' in lower(v_definition)) = 0 then
        raise exception 'Public News Feed visibility helper must delegate to the internal arbitrary-viewer evaluator';
    end if;
    select pg_get_functiondef('private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure)
      into v_definition;
    if position('user_blocks' in lower(v_definition)) = 0
       or position('nexo_profile_lock_blocks_view' in lower(v_definition)) = 0
       or position('shared_post_id is null' in lower(v_definition)) = 0
       or position('private.nexo_posts_can_view_post_for_viewer(p.shared_post_id, p_viewer_id)' in lower(v_definition)) = 0
       or position('account_status = ''active''' in lower(v_definition)) = 0
       or position('post_custom_audience' in lower(v_definition)) = 0 then
        raise exception 'Internal News Feed visibility evaluator is missing block/profile-lock/custom/shared-source checks';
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

    -- A single normalized inbox trigger owns friend-request/group-invitation enqueueing.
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

    -- Normalize social-event routing and assert every trigger guards the push enqueue.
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
        raise exception 'Post reaction notification/push contract changed unexpectedly';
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

    -- Policy-only SECURITY DEFINER helpers must be private-schema functions.
    -- The private copies remain executable by authenticated RLS evaluation, while
    -- the public copies lose client-role EXECUTE to eliminate direct RPC oracles.
    declare
        v_helper record;
        v_signature text;
        v_private_signature text;
    begin
        for v_helper in
            select p.proname, p.oid as public_oid
            from pg_proc p
            join pg_namespace n on n.oid = p.pronamespace
            where n.nspname = 'public'
              and p.prosecdef
              and p.proname = any(array[
                'nexo_albums_can_delete',
                'nexo_albums_can_upload',
                'nexo_albums_can_view',
                'nexo_can_view_member_profile_media',
                'nexo_comments_can_delete_media',
                'nexo_comments_can_upload_media',
                'nexo_comments_can_view_media',
                'nexo_groups_can_delete_avatar',
                'nexo_groups_can_upload_avatar',
                'nexo_groups_can_view_avatar',
                'nexo_messaging_can_delete_unregistered_media',
                'nexo_messaging_can_upload_to_conversation',
                'nexo_messaging_can_view_conversation_member',
                'nexo_messaging_can_view_message',
                'nexo_messaging_is_active_conversation_member',
                'nexo_posts_can_delete_unregistered_media',
                'nexo_posts_can_upload_media',
                'nexo_posts_can_view_media',
                'nexo_profile_albums_can_delete_media',
                'nexo_profile_albums_can_upload',
                'nexo_profile_albums_can_view_media',
                'nexo_realtime_presence_can_publish',
                'nexo_realtime_presence_can_view',
                'nexo_stories_can_view_storage_path'
              ])
        loop
            select p2.oid::regprocedure::text into v_signature
            from pg_proc p2 join pg_namespace n2 on n2.oid = p2.pronamespace
            where n2.nspname = 'public' and p2.proname = v_helper.proname and p2.proargtypes = (select p3.proargtypes from pg_proc p3 where p3.oid = v_helper.public_oid)
            order by p2.oid limit 1;
            select p2.oid::regprocedure::text into v_private_signature
            from pg_proc p2 join pg_namespace n2 on n2.oid = p2.pronamespace
            where n2.nspname = 'private' and p2.proname = v_helper.proname and p2.proargtypes = (select p3.proargtypes from pg_proc p3 where p3.oid = v_helper.public_oid)
            order by p2.oid limit 1;
            if to_regprocedure(v_private_signature) is null then
                raise exception 'Private policy helper is missing: %', v_private_signature;
            end if;
            if has_function_privilege('anon', v_signature, 'EXECUTE')
               or has_function_privilege('authenticated', v_signature, 'EXECUTE') then
                raise exception 'Public policy helper remains client-callable: %', v_signature;
            end if;
            if not has_function_privilege('authenticated', v_private_signature, 'EXECUTE') then
                raise exception 'Authenticated policy evaluation cannot execute: %', v_private_signature;
            end if;
            if not exists (
                select 1
                from pg_proc p2
                where p2.oid = to_regprocedure(v_private_signature)
                  and p2.prosecdef
                  and coalesce(p2.proconfig, '{}') @> array['search_path=""']::text[]
            ) then
                raise exception 'Private policy helper search_path is not locked: %', v_private_signature;
            end if;
            if exists (
                select 1
                from pg_policies
                where (
                    (qual is not null and qual like '%' || v_helper.proname || '(%'
                     and qual not like '%private.' || v_helper.proname || '(%')
                    or
                    (with_check is not null and with_check like '%' || v_helper.proname || '(%'
                     and with_check not like '%private.' || v_helper.proname || '(%')
                )
            ) then
                raise exception 'Policy still references public helper: %', v_helper.proname;
            end if;
        end loop;
    end;

    -- The hardened Messenger surface must not depend on the legacy public
    -- policy helper, even when a SECURITY DEFINER RPC remains client-callable.
    if exists (
        select 1
        from pg_policies
        where (coalesce(qual, '') like '%nexo_messaging_can_view_message(%'
               and coalesce(qual, '') not like '%private.nexo_messaging_can_view_message(%')
           or (coalesce(with_check, '') like '%nexo_messaging_can_view_message(%'
               and coalesce(with_check, '') not like '%private.nexo_messaging_can_view_message(%')
    ) then
        raise exception 'RLS policy still references the legacy public Messenger helper';
    end if;

    if exists (
        select 1
        from pg_proc p
        join pg_namespace n on n.oid = p.pronamespace
        where n.nspname = 'public'
          and p.prokind = 'f'
          and p.prosecdef
          and p.proname <> 'nexo_messaging_can_view_message'
          and has_function_privilege('authenticated', p.oid, 'EXECUTE')
          and pg_get_functiondef(p.oid) like '%public.nexo_messaging_can_view_message(%'
    ) then
        raise exception 'Client-callable SECURITY DEFINER Messenger RPC still references public helper';
    end if;

    -- Materialize temporary poll/location fixtures on an existing message.
    -- The outer transaction rolls these rows back, so this test never persists data.
    select id into v_message_id
    from public.messages
    order by id
    limit 1;

    if v_message_id is not null then
        select sender_id into v_user_id
        from public.messages
        where id = v_message_id;

        delete from public.message_poll_options
        where message_id = v_message_id;
        delete from public.message_polls
        where message_id = v_message_id;
        delete from public.message_locations
        where message_id = v_message_id;

        insert into public.message_polls(
            message_id,
            question,
            allows_multiple,
            closes_at,
            created_by
        )
        values (
            v_message_id,
            'Security invariant temporary poll',
            false,
            pg_catalog.now() + interval '1 hour',
            v_user_id
        );

        insert into public.message_poll_options(
            message_id,
            option_index,
            option_text
        )
        values (
            v_message_id,
            0,
            'Temporary option'
        )
        returning message_id into v_poll_message_id;

        insert into public.message_locations(
            message_id,
            latitude,
            longitude,
            accuracy_meters,
            expires_at,
            created_by
        )
        values (
            v_message_id,
            0,
            0,
            1,
            pg_catalog.now() + interval '1 hour',
            v_user_id
        )
        returning message_id into v_location_message_id;
    end if;

    -- Negative authorization case: an unrelated authenticated subject must not
    -- be able to view an existing message through the shared private helper.
    select id into v_message_id
    from public.messages
    order by id
    limit 1;

    if v_message_id is not null then
        perform set_config(
          'request.jwt.claims',
          json_build_object(
            'sub', '00000000-0000-4000-8000-000000000099',
            'role', 'authenticated',
            'session_id', v_session_id::text,
            'aal', 'aal2'
          )::text,
          true
        );
        perform set_config(
          'request.jwt.claim.sub',
          '00000000-0000-4000-8000-000000000099',
          true
        );

        if private.nexo_messaging_can_view_message(v_message_id) then
            raise exception 'Unauthorized synthetic user can view a Messenger message';
        end if;
    end if;

    select message_id into v_poll_message_id
    from public.message_polls
    order by message_id
    limit 1;

    if v_poll_message_id is not null
       and exists (
         select 1
         from public.nexo_messaging_get_poll(v_poll_message_id)
       ) then
        raise exception 'Unauthorized synthetic user can read a Messenger poll';
    end if;

    select message_id into v_location_message_id
    from public.message_locations
    order by message_id
    limit 1;

    if v_location_message_id is not null
       and exists (
         select 1
         from public.nexo_messaging_get_location(v_location_message_id)
       ) then
        raise exception 'Unauthorized synthetic user can read a Messenger location';
    end if;

    -- MFA helpers and arbitrary-viewer predicates must not be public client RPCs.
    if (to_regprocedure('public.nexo_mfa_access_allowed()') is not null and
       (has_function_privilege('anon', 'public.nexo_mfa_access_allowed()', 'EXECUTE') or
        has_function_privilege('authenticated', 'public.nexo_mfa_access_allowed()', 'EXECUTE')))
       or (to_regprocedure('public.nexo_mfa_pre_request()') is not null and
       (has_function_privilege('anon', 'public.nexo_mfa_pre_request()', 'EXECUTE') or
        has_function_privilege('authenticated', 'public.nexo_mfa_pre_request()', 'EXECUTE'))) then
        raise exception 'MFA helpers remain exposed in public schema';
    end if;
    if not has_function_privilege('authenticated', 'private.nexo_mfa_access_allowed()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'private.nexo_mfa_pre_request()', 'EXECUTE') then
        raise exception 'Private MFA helper execution grants are incomplete';
    end if;

    if has_function_privilege('anon', 'public.nexo_profile_lock_blocks_view(uuid,uuid)', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_profile_lock_blocks_view(uuid,uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_stories_can_view(uuid,uuid)', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_stories_can_view(uuid,uuid)', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_profile_albums_can_view_album(uuid)', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_profile_albums_can_view_album(uuid)', 'EXECUTE') then
        raise exception 'Internal arbitrary-viewer helpers remain client-callable';
    end if;

    if has_function_privilege('anon', 'public.nexo_check_registration_availability(text,text,text)', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_check_registration_availability(text,text,text)', 'EXECUTE') then
        raise exception 'Registration availability RPC remains directly client-callable';
    end if;

    if to_regprocedure('public.nexo_realtime_broadcast_feed_hint()') is not null
       and (has_function_privilege('anon', 'public.nexo_realtime_broadcast_feed_hint()', 'EXECUTE')
            or has_function_privilege('authenticated', 'public.nexo_realtime_broadcast_feed_hint()', 'EXECUTE')) then
        raise exception 'Realtime feed trigger helper remains client-callable';
    end if;
    if to_regprocedure('public.nexo_realtime_broadcast_message_event()') is not null
       and (has_function_privilege('anon', 'public.nexo_realtime_broadcast_message_event()', 'EXECUTE')
            or has_function_privilege('authenticated', 'public.nexo_realtime_broadcast_message_event()', 'EXECUTE')) then
        raise exception 'Realtime message trigger helper remains client-callable';
    end if;
    if to_regprocedure('public.nexo_realtime_broadcast_notification_event()') is not null
       and (has_function_privilege('anon', 'public.nexo_realtime_broadcast_notification_event()', 'EXECUTE')
            or has_function_privilege('authenticated', 'public.nexo_realtime_broadcast_notification_event()', 'EXECUTE')) then
        raise exception 'Realtime notification trigger helper remains client-callable';
    end if;

    -- Profile lookups must tolerate absent companion rows without relaxing privacy.
    select pg_get_functiondef('public.nexo_get_member_profile(uuid)'::regprocedure)
      into v_definition;
    if position('left join public.profile_privacy pp' in lower(v_definition)) = 0
       or position('left join public.member_private mp' in lower(v_definition)) = 0
       or position('coalesce(pp.profile_visibility, ''friends'')' in lower(v_definition)) = 0
       or position('coalesce(pp.dob_visibility, ''only_me'')' in lower(v_definition)) = 0
       or position('coalesce(pp.friend_list_visibility, ''friends'')' in lower(v_definition)) = 0
       or position('nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)' in lower(v_definition)) = 0 then
        raise exception 'Member profile RPC does not safely handle missing companion rows and profile locks';
    end if;

    if not exists (
        select 1 from pg_trigger t
        where t.tgrelid = 'public.profiles'::regclass
          and t.tgname = 'nexo_profile_companion_rows_after_insert'
          and not t.tgisinternal
          and t.tgenabled <> 'D'
    ) then
        raise exception 'Profile companion-row provisioning trigger is missing or disabled';
    end if;

    if has_function_privilege(
        'authenticated',
        'public.nexo_ensure_profile_companion_rows()',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'public.nexo_ensure_profile_companion_rows()',
        'EXECUTE'
    ) then
        raise exception 'Profile companion-row trigger function is exposed as a client RPC';
    end if;

    -- Exercise the actual provisioning trigger against isolated fixture
    -- tables in this transaction; no production profile rows are inserted.
    execute 'create schema nexo_profile_companion_fixture';
    execute 'create table nexo_profile_companion_fixture.profiles(id uuid primary key)';
    execute 'create table nexo_profile_companion_fixture.member_private(user_id uuid primary key)';
    execute 'create table nexo_profile_companion_fixture.profile_privacy(user_id uuid primary key)';

    v_definition := pg_get_functiondef('public.nexo_ensure_profile_companion_rows()'::regprocedure);
    v_definition := replace(
        v_definition,
        'public.nexo_ensure_profile_companion_rows',
        'nexo_profile_companion_fixture.nexo_ensure_profile_companion_rows'
    );
    v_definition := replace(v_definition, 'public.member_private', 'nexo_profile_companion_fixture.member_private');
    v_definition := replace(v_definition, 'public.profile_privacy', 'nexo_profile_companion_fixture.profile_privacy');
    execute v_definition;
    execute 'create trigger ensure_companion_rows after insert on nexo_profile_companion_fixture.profiles for each row execute function nexo_profile_companion_fixture.nexo_ensure_profile_companion_rows()';

    execute 'insert into nexo_profile_companion_fixture.profiles(id) values (''10000000-0000-0000-0000-000000000001'')';
    execute 'select count(*) from nexo_profile_companion_fixture.member_private' into v_private_count;
    execute 'select count(*) from nexo_profile_companion_fixture.profile_privacy' into v_privacy_count;
    if v_private_count <> 1 or v_privacy_count <> 1 then
        raise exception 'New profile did not receive both companion rows';
    end if;

    execute 'insert into nexo_profile_companion_fixture.member_private(user_id) values (''10000000-0000-0000-0000-000000000002'')';
    execute 'insert into nexo_profile_companion_fixture.profile_privacy(user_id) values (''10000000-0000-0000-0000-000000000002'')';
    execute 'insert into nexo_profile_companion_fixture.profiles(id) values (''10000000-0000-0000-0000-000000000002'')';
    execute 'select count(*) from nexo_profile_companion_fixture.member_private' into v_private_count;
    execute 'select count(*) from nexo_profile_companion_fixture.profile_privacy' into v_privacy_count;
    if v_private_count <> 2 or v_privacy_count <> 2 then
        raise exception 'Companion provisioning was not idempotent for pre-existing rows';
    end if;

    execute 'insert into nexo_profile_companion_fixture.member_private(user_id) values (''10000000-0000-0000-0000-000000000003'')';
    execute 'insert into nexo_profile_companion_fixture.profiles(id) values (''10000000-0000-0000-0000-000000000003'')';
    execute 'select count(*) from nexo_profile_companion_fixture.member_private' into v_private_count;
    execute 'select count(*) from nexo_profile_companion_fixture.profile_privacy' into v_privacy_count;
    if v_private_count <> 3 or v_privacy_count <> 3 then
        raise exception 'Companion provisioning did not create a single missing companion row';
    end if;

    -- Exercise a real active profile that lacks its privacy companion, if one
    -- exists in this test target. This is read-only and does not backfill rows.
    select target.id, viewer.id
      into v_target_user_id, v_viewer_user_id
    from public.profiles target
    cross join public.profiles viewer
    left join public.profile_privacy target_privacy
      on target_privacy.user_id = target.id
    where target.account_status = 'active'
      and target_privacy.user_id is null
      and viewer.account_status = 'active'
      and viewer.id <> target.id
      and not exists (
          select 1 from public.friendships f
          where (f.user_one_id = target.id and f.user_two_id = viewer.id)
             or (f.user_one_id = viewer.id and f.user_two_id = target.id)
      )
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = target.id and b.blocked_id = viewer.id)
             or (b.blocker_id = viewer.id and b.blocked_id = target.id)
      )
    limit 1;

    if v_target_user_id is not null and v_viewer_user_id is not null then
        perform set_config(
            'request.jwt.claims',
            json_build_object('sub', v_viewer_user_id::text, 'role', 'authenticated')::text,
            true
        );
        perform set_config('request.jwt.claim.sub', v_viewer_user_id::text, true);

        select * into v_profile_record
        from public.nexo_get_member_profile(v_target_user_id);

        if v_profile_record.user_id is null
           or v_profile_record.can_view_profile_details
           or v_profile_record.can_view_friend_list
           or v_profile_record.date_of_birth is not null
           or v_profile_record.friends_count is not null
           or v_profile_record.followers_count is not null
           or v_profile_record.following_count is not null then
            raise exception 'Missing privacy companion did not fail closed for a non-friend viewer';
        end if;
    end if;

    -- "View as others" is an owner-only preview API. It may evaluate only
    -- public audience or an actual active, unblocked friend of the owner.
    if to_regprocedure('public.nexo_get_my_profile_preview(uuid)') is null then
        raise exception 'Owner profile preview RPC is missing';
    end if;
    select pg_get_functiondef('public.nexo_get_my_profile_preview(uuid)'::regprocedure)
      into v_definition;
    if position('v_owner_id uuid := auth.uid()' in lower(v_definition)) = 0
       or position('from public.friendships f' in lower(v_definition)) = 0
       or position('from public.user_blocks b' in lower(v_definition)) = 0
       or position('coalesce(pp.profile_visibility, ''friends'')' in lower(v_definition)) = 0
       or position('coalesce(pp.dob_visibility, ''only_me'')' in lower(v_definition)) = 0
       or position('coalesce(pp.friend_list_visibility, ''friends'')' in lower(v_definition)) = 0 then
        raise exception 'Owner profile preview does not enforce the live profile audience rules';
    end if;
    if has_function_privilege('anon', 'public.nexo_get_my_profile_preview(uuid)', 'EXECUTE')
       or not has_function_privilege('authenticated', 'public.nexo_get_my_profile_preview(uuid)', 'EXECUTE') then
        raise exception 'Owner profile preview RPC grants are not least-privilege';
    end if;

    -- Work and education remain owner-only unless their individual audience
    -- settings explicitly allow the current friend/public viewer.
    if not exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'profile_privacy'
          and column_name = 'workplace_visibility'
          and is_nullable = 'YES' and column_default is null
    ) or not exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'profile_privacy'
          and column_name = 'education_visibility'
          and is_nullable = 'YES' and column_default is null
    ) then
        raise exception 'Work and education privacy columns must be nullable without backfill defaults';
    end if;

    if to_regprocedure('public.nexo_get_member_profile_v2(uuid)') is null
       or to_regprocedure('public.nexo_get_my_profile_preview_v2(uuid)') is null then
        raise exception 'Field-level profile and preview RPCs are missing';
    end if;
    select pg_get_functiondef('public.nexo_get_member_profile_v2(uuid)'::regprocedure)
      into v_definition;
    if position('public.nexo_get_member_profile(p_member_user_id)' in lower(v_definition)) = 0
       or position('v_profile.can_view_profile_details' in lower(v_definition)) = 0
       or position('coalesce(pp.workplace_visibility, ''only_me'')' in lower(v_definition)) = 0
       or position('coalesce(pp.education_visibility, ''only_me'')' in lower(v_definition)) = 0 then
        raise exception 'Other-member work and education fields do not reuse profile visibility';
    end if;

    select pg_get_functiondef('public.nexo_get_my_profile_preview_v2(uuid)'::regprocedure)
      into v_definition;
    if position('public.nexo_get_my_profile_preview(p_viewer_user_id)' in lower(v_definition)) = 0
       or position('v_profile.can_view_profile_details' in lower(v_definition)) = 0 then
        raise exception 'Work and education preview does not reuse owner-only audience evaluation';
    end if;

    if has_function_privilege('anon','public.nexo_get_member_profile_v2(uuid)','EXECUTE')
       or not has_function_privilege('authenticated','public.nexo_get_member_profile_v2(uuid)','EXECUTE')
       or has_function_privilege('anon','public.nexo_get_my_profile_preview_v2(uuid)','EXECUTE')
       or not has_function_privilege('authenticated','public.nexo_get_my_profile_preview_v2(uuid)','EXECUTE') then
        raise exception 'Field-level profile RPC grants are not least-privilege';
    end if;

    -- Profile-lock visibility helper is internal; caller-supplied viewer IDs must not be a client RPC.
    if has_function_privilege(
        'authenticated',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) or not has_function_privilege(
        'service_role',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) then
        raise exception 'Profile-lock helper grants are not least-privilege';
    end if;

    -- Its current callers must retain owner-context execution after the client grant is removed.
    select count(*) into v_policy_count
    from pg_proc p
    where p.oid in (
        'public.nexo_can_view_member_profile_media(text)'::regprocedure,
        'public.nexo_get_member_friends(uuid,integer,integer)'::regprocedure,
        'public.nexo_get_member_profile(uuid)'::regprocedure,
        'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure,
        'public.nexo_posts_get_member_profile(uuid,integer,integer)'::regprocedure,
        'public.nexo_posts_get_member_reels(uuid,integer,integer)'::regprocedure,
        'public.nexo_profile_albums_can_view_album(uuid)'::regprocedure,
        'public.nexo_profile_pinned_post_get(uuid)'::regprocedure
    )
      and p.prosecdef
      and pg_get_userbyid(p.proowner) = 'postgres'
      and position('nexo_profile_lock_blocks_view' in pg_get_functiondef(p.oid)) > 0;
    if v_policy_count <> 8 then
        raise exception 'Expected eight SECURITY DEFINER profile-lock helper callers; found %', v_policy_count;
    end if;

    -- Internal security hooks and trigger functions must not be exposed as client RPCs.
    -- MFA helpers must live outside the exposed public RPC schema. The
    -- PostgREST hook remains executable by request roles internally, while
    -- the RLS predicate is limited to authenticated/service-role evaluation.
    if to_regprocedure('public.nexo_mfa_pre_request()') is not null
       or to_regprocedure('public.nexo_mfa_access_allowed()') is not null
       or not has_function_privilege('anon', 'private.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'private.nexo_mfa_pre_request()', 'EXECUTE')
       or not has_function_privilege('service_role', 'private.nexo_mfa_pre_request()', 'EXECUTE')
       or has_function_privilege('anon', 'private.nexo_mfa_access_allowed()', 'EXECUTE')
       or not has_function_privilege('authenticated', 'private.nexo_mfa_access_allowed()', 'EXECUTE')
       or not has_function_privilege('service_role', 'private.nexo_mfa_access_allowed()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('authenticated', 'public.nexo_security_event_on_device_registration()', 'EXECUTE')
       or has_function_privilege('anon', 'public.nexo_security_events_get_my(integer,integer)', 'EXECUTE') then
        raise exception 'Internal security function grants are not least-privilege';
    end if;

    -- Confirm PostgREST is configured to invoke the private hook for API requests.
    if not exists (
        select 1
        from pg_catalog.pg_db_role_setting s
        join pg_catalog.pg_roles r on r.oid = s.setrole
        cross join lateral unnest(s.setconfig) as cfg(setting)
        where r.rolname = 'authenticator'
          and cfg.setting = 'pgrst.db_pre_request=private.nexo_mfa_pre_request'
    ) then
        raise exception 'Authenticator role is not configured with the private MFA pre-request hook';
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
    if private.nexo_mfa_access_allowed() then
        raise exception 'Revoked session unexpectedly passed the RLS predicate';
    end if;

    begin
        perform private.nexo_mfa_pre_request();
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


-- Post/Story content audiences must use server-enforced allowlists, never client table access.
do $$
declare
    v_definition text;
begin
    if to_regclass('public.post_custom_audience') is null
       or to_regclass('public.story_custom_audience') is null then
        raise exception 'Post/Story custom audience tables are missing';
    end if;
    if not exists (
        select 1 from pg_class c
        join pg_namespace n on n.oid=c.relnamespace
        where n.nspname='public' and c.relname='post_custom_audience' and c.relrowsecurity
    ) or not exists (
        select 1 from pg_class c
        join pg_namespace n on n.oid=c.relnamespace
        where n.nspname='public' and c.relname='story_custom_audience' and c.relrowsecurity
    ) then
        raise exception 'Post/Story custom audience RLS is not enabled';
    end if;
    if has_table_privilege('authenticated','public.post_custom_audience','SELECT')
       or has_table_privilege('authenticated','public.post_custom_audience','INSERT')
       or has_table_privilege('authenticated','public.story_custom_audience','SELECT')
       or has_table_privilege('authenticated','public.story_custom_audience','INSERT') then
        raise exception 'Authenticated clients can directly access private content audience tables';
    end if;
    if not exists (
        select 1 from information_schema.columns
        where table_schema='public' and table_name='profile_privacy'
          and column_name='default_post_visibility'
    ) or not exists (
        select 1 from information_schema.columns
        where table_schema='public' and table_name='profile_privacy'
          and column_name='default_story_visibility'
    ) then
        raise exception 'Default content audience preferences are missing from profile_privacy';
    end if;

    v_definition := pg_get_functiondef('private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure);
    if position('p.visibility = ''custom''' in lower(v_definition)) = 0
       or position('public.post_custom_audience' in lower(v_definition)) = 0
       or position('public.user_blocks' in lower(v_definition)) = 0
       or position('public.nexo_profile_lock_blocks_view' in lower(v_definition)) = 0 then
        raise exception 'Internal post visibility evaluator is missing custom audience, block or profile-lock enforcement';
    end if;

    v_definition := pg_get_functiondef('public.nexo_stories_can_view(uuid,uuid)'::regprocedure);
    if position('s.visibility = ''custom''' in v_definition) = 0
       or position('public.story_custom_audience' in v_definition) = 0
       or position('public.user_blocks' in v_definition) = 0
       or position('public.nexo_profile_lock_blocks_view' in v_definition) = 0 then
        raise exception 'Shared story visibility helper is missing custom audience, block or profile-lock enforcement';
    end if;

    foreach v_definition in array array[
        pg_get_functiondef('public.nexo_posts_get_feed(integer,integer)'::regprocedure),
        pg_get_functiondef('public.nexo_posts_add_comment(uuid,text)'::regprocedure),
        pg_get_functiondef('public.nexo_posts_toggle_reaction(uuid,text)'::regprocedure)
    ] loop
        if position('nexo_posts_can_view_post' in v_definition) = 0 then
            raise exception 'Legacy Post read/interaction RPC bypasses the shared visibility helper';
        end if;
    end loop;
    v_definition := pg_get_functiondef('public.nexo_stories_feed(integer,integer)'::regprocedure);
    if position('nexo_stories_can_view' in v_definition) = 0 then
        raise exception 'Story feed does not use the shared Story visibility helper';
    end if;

    v_definition := pg_get_functiondef('public.nexo_stories_can_view_storage_path(text)'::regprocedure);
    if position('nexo_stories_can_view' in v_definition) = 0 then
        raise exception 'Story media Storage authorization bypasses the shared Story visibility helper';
    end if;

    foreach v_definition in array array[
        pg_get_functiondef('public.nexo_posts_get_feed_cursor(text,integer,double precision,integer,integer,timestamptz,uuid,timestamptz)'::regprocedure),
        pg_get_functiondef('public.nexo_posts_get_member_profile(uuid,integer,integer)'::regprocedure),
        pg_get_functiondef('public.nexo_posts_get_member_reels(uuid,integer,integer)'::regprocedure),
        pg_get_functiondef('public.nexo_posts_can_view_media(text)'::regprocedure)
    ] loop
        if position('nexo_posts_can_view_post' in v_definition) = 0 then
            raise exception 'A Post feed/profile/Reels/media read path bypasses the shared Post visibility helper';
        end if;
    end loop;

end;
$$;

-- Profile wall-post and tag-review privacy contracts.
do $profile_tag_review$
declare
    v_oid oid;
    v_security_definer boolean;
    v_config text[];
    v_signature text;
    v_definition text;
begin
    if not exists (
        select 1 from information_schema.columns
        where table_schema='public' and table_name='profile_privacy'
          and column_name in ('who_can_post_on_profile','who_can_tag_me',
                              'review_profile_posts_before_appearing','review_tags_before_appearing')
        group by table_schema, table_name
        having count(*) = 4
    ) then
        raise exception 'Profile post/tag privacy settings are incomplete';
    end if;
    if not exists (
        select 1 from information_schema.columns
        where table_schema='public' and table_name='posts'
          and column_name in ('profile_target_user_id','profile_review_status','profile_reviewed_at')
        group by table_schema, table_name
        having count(*) = 3
    ) then
        raise exception 'Profile wall-post review metadata is incomplete';
    end if;
    if to_regclass('public.post_tags') is null
       or not (select relrowsecurity from pg_class where oid='public.post_tags'::regclass)
       or has_table_privilege('authenticated','public.post_tags','SELECT')
       or has_table_privilege('authenticated','public.post_tags','INSERT')
       or has_table_privilege('authenticated','public.post_tags','UPDATE') then
        raise exception 'Post tags table must be RLS-enabled and unavailable to direct client access';
    end if;
    if exists (select 1 from pg_policies where schemaname='public' and tablename='post_tags') then
        raise exception 'Post tags table must expose no direct client RLS policies';
    end if;

    select pg_get_functiondef('public.nexo_posts_can_view_post(uuid)'::regprocedure)
      into v_definition;
    if position('private.nexo_posts_can_view_post_for_viewer(p_post_id, auth.uid())' in lower(v_definition)) = 0 then
        raise exception 'Public post visibility helper does not delegate to profile-aware authorization';
    end if;
    select pg_get_functiondef('public.nexo_posts_get_member_profile(uuid,integer,integer)'::regprocedure)
      into v_definition;
    if position('profile_target_user_id = p_member_user_id' in lower(v_definition)) = 0 then
        raise exception 'Profile timeline does not include approved profile-wall posts';
    end if;

    select p.oid, p.prosecdef, p.proconfig
      into v_oid, v_security_definer, v_config
      from pg_proc p
     where p.oid = 'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure;
    if v_oid is null or not v_security_definer
       or not coalesce(v_config @> ARRAY['search_path=""']::text[], false)
       or has_function_privilege('authenticated',v_oid,'EXECUTE')
       or has_function_privilege('anon',v_oid,'EXECUTE') then
        raise exception 'Internal arbitrary-viewer post evaluator must be private, locked and non-client-callable';
    end if;

    select p.oid, p.prosecdef, p.proconfig
      into v_oid, v_security_definer, v_config
      from pg_proc p
     where p.oid = 'private.nexo_profile_lock_blocks_view_for_viewer(uuid,uuid)'::regprocedure;
    if v_oid is null or not v_security_definer
       or not coalesce(v_config @> ARRAY['search_path=""']::text[], false)
       or has_function_privilege('authenticated',v_oid,'EXECUTE')
       or has_function_privilege('anon',v_oid,'EXECUTE') then
        raise exception 'Private arbitrary-viewer profile-lock helper must be locked and non-client-callable';
    end if;

    select pg_get_functiondef(
        'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure
    ) into v_definition;
    if position(
        'private.nexo_profile_lock_blocks_view_for_viewer(' in lower(v_definition)
    ) = 0 or position(
        'public.nexo_profile_lock_blocks_view(' in lower(v_definition)
    ) > 0 then
        raise exception 'Internal Post evaluator must use the arbitrary-viewer profile-lock helper';
    end if;

    foreach v_signature in array array[
        'public.nexo_profile_can_post_on_profile(uuid)',
        'public.nexo_posts_create_on_profile(uuid,text)',
        'public.nexo_posts_get_profile_post_reviews(integer,integer)',
        'public.nexo_posts_review_profile_post(uuid,text)',
        'public.nexo_posts_tag_member(uuid,uuid)',
        'public.nexo_posts_get_my_pending_tags(integer,integer)',
        'public.nexo_posts_review_tag(uuid,text)',
        'public.nexo_posts_get_approved_tags(uuid)',
        'public.nexo_posts_remove_my_tag(uuid)'
    ] loop
        v_oid := to_regprocedure(v_signature);
        if v_oid is null then
            raise exception 'Missing profile post/tag RPC: %', v_signature;
        end if;
        select p.prosecdef, p.proconfig into v_security_definer, v_config
          from pg_proc p where p.oid = v_oid;
        if not v_security_definer
           or not coalesce(v_config @> ARRAY['search_path=""']::text[], false)
           or not has_function_privilege('authenticated',v_oid,'EXECUTE')
           or has_function_privilege('anon',v_oid,'EXECUTE') then
            raise exception 'Profile post/tag RPC ACL or search_path is unsafe: %', v_signature;
        end if;
    end loop;
end;
$profile_tag_review$;

rollback;
