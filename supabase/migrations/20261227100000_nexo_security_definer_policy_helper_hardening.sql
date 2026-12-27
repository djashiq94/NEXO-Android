-- NEXO SECURITY DEFINER hardening.
-- Forward-only migration. Existing applied migrations are immutable.
-- Policy-only helpers are moved behind an unexposed schema while preserving
-- the authenticated execution required by RLS/Storage policy evaluation.

begin;

create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to anon, authenticated, service_role;

-- Move the shared MFA/session helpers out of the public API schema.
do $do$
begin
  if to_regprocedure('private.nexo_mfa_access_allowed()') is null
     and to_regprocedure('public.nexo_mfa_access_allowed()') is not null then
    alter function public.nexo_mfa_access_allowed() set schema private;
  end if;
  if to_regprocedure('private.nexo_mfa_pre_request()') is null
     and to_regprocedure('public.nexo_mfa_pre_request()') is not null then
    alter function public.nexo_mfa_pre_request() set schema private;
  end if;
end;
$do$;

revoke all on function private.nexo_mfa_access_allowed()
  from public, anon, authenticated, service_role;
grant execute on function private.nexo_mfa_access_allowed()
  to authenticated, service_role;

revoke all on function private.nexo_mfa_pre_request()
  from public, anon, authenticated, service_role;
grant execute on function private.nexo_mfa_pre_request()
  to anon, authenticated, service_role;

do $do$
begin
  if to_regprocedure('public.nexo_mfa_access_allowed()') is not null then
    revoke all on function public.nexo_mfa_access_allowed() from public, anon, authenticated;
  end if;
  if to_regprocedure('public.nexo_mfa_pre_request()') is not null then
    revoke all on function public.nexo_mfa_pre_request() from public, anon, authenticated;
  end if;
end;
$do$;

alter function private.nexo_mfa_access_allowed() set search_path to '';
alter function private.nexo_mfa_pre_request() set search_path to '';

-- Repoint every NEXO restrictive MFA policy without changing its scope.
do $do$
declare
  v_policy record;
begin
  for v_policy in
    select schemaname, tablename, policyname, qual, with_check
    from pg_catalog.pg_policies
    where coalesce(qual, '') like '%nexo_mfa_access_allowed(%'
       or coalesce(with_check, '') like '%nexo_mfa_access_allowed(%'
  loop
    if v_policy.qual is not null then
      execute format(
        'alter policy %I on %I.%I using (%s)',
        v_policy.policyname,
        v_policy.schemaname,
        v_policy.tablename,
        case when v_policy.qual like '%private.nexo_mfa_access_allowed(%' then v_policy.qual else replace(v_policy.qual, 'nexo_mfa_access_allowed(', 'private.nexo_mfa_access_allowed(') end
      );
    end if;
    if v_policy.with_check is not null then
      execute format(
        'alter policy %I on %I.%I with check (%s)',
        v_policy.policyname,
        v_policy.schemaname,
        v_policy.tablename,
        case when v_policy.with_check like '%private.nexo_mfa_access_allowed(%' then v_policy.with_check else replace(v_policy.with_check, 'nexo_mfa_access_allowed(', 'private.nexo_mfa_access_allowed(') end
      );
    end if;
  end loop;
end;
$do$;

alter role authenticator
  set pgrst.db_pre_request = 'private.nexo_mfa_pre_request';
notify pgrst, 'reload config';

-- Copy policy-only SECURITY DEFINER helpers into the unexposed schema.
do $do$
declare
  v_name text;
  v_args text;
  v_definition text;
  v_policy record;
  v_policy_expr text;
  v_public_signature text;
  v_private_signature text;
  v_policy_helpers constant text[] := array[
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
  ];
begin
  foreach v_name in array v_policy_helpers loop
    select pg_get_function_identity_arguments(p.oid), pg_get_functiondef(p.oid)
      into v_args, v_definition
    from pg_proc p
    join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public'
      and p.proname = v_name
      and p.prosecdef
    order by p.oid
    limit 1;

    if v_definition is null then
      raise exception 'Required SECURITY DEFINER policy helper is missing: public.%(%)', v_name, v_args;
    end if;

    v_definition := replace(
      v_definition,
      'FUNCTION public.' || v_name || '(',
      'FUNCTION private.' || v_name || '('
    );
    execute v_definition;

    v_public_signature := format('public.%s(%s)', v_name, v_args);
    v_private_signature := format('private.%s(%s)', v_name, v_args);

    execute format('revoke all on function %s from public, anon, authenticated', v_public_signature);
    execute format('grant execute on function %s to postgres, service_role', v_public_signature);
    execute format('revoke all on function %s from public, anon', v_private_signature);
    execute format('grant execute on function %s to authenticated, service_role', v_private_signature);

    execute format('alter function %s set search_path to %L', v_private_signature, '');

    for v_policy in
      select schemaname, tablename, policyname, qual, with_check
      from pg_policies
      where coalesce(qual, '') like '%' || v_name || '(%'
         or coalesce(with_check, '') like '%' || v_name || '(%'
    loop
      if v_policy.qual is not null then
        v_policy_expr := case when v_policy.qual like '%private.' || v_name || '(%' then v_policy.qual else replace(v_policy.qual, v_name || '(', 'private.' || v_name || '(') end;
        execute format(
          'alter policy %I on %I.%I using (%s)',
          v_policy.policyname, v_policy.schemaname, v_policy.tablename, v_policy_expr
        );
      end if;
      if v_policy.with_check is not null then
        v_policy_expr := case when v_policy.with_check like '%private.' || v_name || '(%' then v_policy.with_check else replace(v_policy.with_check, v_name || '(', 'private.' || v_name || '(') end;
        execute format(
          'alter policy %I on %I.%I with check (%s)',
          v_policy.policyname, v_policy.schemaname, v_policy.tablename, v_policy_expr
        );
      end if;
    end loop;
  end loop;
end;
$do$;

-- Internal caller-supplied-viewer predicates are not client RPCs.
do $do$
begin
  if to_regprocedure('public.nexo_profile_lock_blocks_view(uuid,uuid)') is not null then
    revoke all on function public.nexo_profile_lock_blocks_view(uuid,uuid) from public, anon, authenticated;
    grant execute on function public.nexo_profile_lock_blocks_view(uuid,uuid) to postgres, service_role;
    alter function public.nexo_profile_lock_blocks_view(uuid,uuid) set search_path to '';
  end if;
  if to_regprocedure('public.nexo_stories_can_view(uuid,uuid)') is not null then
    revoke all on function public.nexo_stories_can_view(uuid,uuid) from public, anon, authenticated;
    grant execute on function public.nexo_stories_can_view(uuid,uuid) to postgres, service_role;
    alter function public.nexo_stories_can_view(uuid,uuid) set search_path to '';
  end if;
  if to_regprocedure('public.nexo_profile_albums_can_view_album(uuid)') is not null then
    revoke all on function public.nexo_profile_albums_can_view_album(uuid) from public, anon, authenticated;
    grant execute on function public.nexo_profile_albums_can_view_album(uuid) to postgres, service_role;
    alter function public.nexo_profile_albums_can_view_album(uuid) set search_path to '';
  end if;
end;
$do$;

-- Edge Function-only registration availability RPC.
do $do$
begin
  if to_regprocedure('public.nexo_check_registration_availability(text,text,text)') is not null then
    revoke all on function public.nexo_check_registration_availability(text,text,text) from public, anon, authenticated;
    grant execute on function public.nexo_check_registration_availability(text,text,text) to postgres, service_role;
    alter function public.nexo_check_registration_availability(text,text,text) set search_path to '';
  end if;
end;
$do$;

-- Live Realtime trigger helpers with no tracked client caller.
do $do$
begin
  if to_regprocedure('public.nexo_realtime_broadcast_feed_hint()') is not null then
    revoke all on function public.nexo_realtime_broadcast_feed_hint() from public, anon, authenticated;
    grant execute on function public.nexo_realtime_broadcast_feed_hint() to postgres, service_role;
    alter function public.nexo_realtime_broadcast_feed_hint() set search_path to '';
  end if;
  if to_regprocedure('public.nexo_realtime_broadcast_message_event()') is not null then
    revoke all on function public.nexo_realtime_broadcast_message_event() from public, anon, authenticated;
    grant execute on function public.nexo_realtime_broadcast_message_event() to postgres, service_role;
    alter function public.nexo_realtime_broadcast_message_event() set search_path to '';
  end if;
  if to_regprocedure('public.nexo_realtime_broadcast_notification_event()') is not null then
    revoke all on function public.nexo_realtime_broadcast_notification_event() from public, anon, authenticated;
    grant execute on function public.nexo_realtime_broadcast_notification_event() to postgres, service_role;
    alter function public.nexo_realtime_broadcast_notification_event() set search_path to '';
  end if;
end;
$do$;

commit;
