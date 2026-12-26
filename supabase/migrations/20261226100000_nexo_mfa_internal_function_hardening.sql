begin;

-- Keep MFA implementation helpers outside the exposed Data API schema.
create schema if not exists private;
revoke all on schema private from public;
grant usage on schema private to anon, authenticated, service_role;

alter function public.nexo_mfa_access_allowed() set schema private;
alter function public.nexo_mfa_pre_request() set schema private;

-- The policy helper is only needed by authenticated RLS evaluation and
-- trusted service-role operations; it must not be a direct anonymous RPC.
revoke all on function private.nexo_mfa_access_allowed()
    from public, anon, authenticated, service_role;
grant execute on function private.nexo_mfa_access_allowed()
    to authenticated, service_role;

-- PostgREST invokes this hook internally for each Data API request. Keep
-- execution available to request roles, but hide the function in an
-- unexposed schema so it is not an RPC endpoint.
revoke all on function private.nexo_mfa_pre_request()
    from public, anon, authenticated, service_role;
grant execute on function private.nexo_mfa_pre_request()
    to anon, authenticated, service_role;

-- Repoint every NEXO MFA restrictive policy without changing its scope or
-- permissive/restrictive mode.
do $$
declare
    v_policy record;
begin
    for v_policy in
        select schemaname, tablename, policyname
        from pg_catalog.pg_policies
        where schemaname = 'public'
          and policyname = 'nexo_require_aal2_for_enrolled_users'
    loop
        execute format(
            'alter policy %I on %I.%I using (private.nexo_mfa_access_allowed()) with check (private.nexo_mfa_access_allowed())',
            v_policy.policyname,
            v_policy.schemaname,
            v_policy.tablename
        );
    end loop;
end;
$$;

alter policy nexo_require_aal2_for_enrolled_users
    on storage.objects
    using (private.nexo_mfa_access_allowed())
    with check (private.nexo_mfa_access_allowed());

alter role authenticator
    set pgrst.db_pre_request = 'private.nexo_mfa_pre_request';
notify pgrst, 'reload config';

commit;
