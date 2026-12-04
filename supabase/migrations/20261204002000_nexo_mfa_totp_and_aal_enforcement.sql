begin;

-- Only accounts with a verified TOTP factor require aal2. Existing accounts
-- without MFA continue to use the current login flow.
create or replace function public.nexo_mfa_access_allowed()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select case
        when auth.uid() is null then true
        when coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2' then true
        else not exists (
            select 1
            from auth.mfa_factors f
            where f.user_id = auth.uid()
              and f.status = 'verified'
        )
    end;
$$;

revoke all on function public.nexo_mfa_access_allowed() from public, anon;
grant execute on function public.nexo_mfa_access_allowed() to authenticated, service_role;

-- PostgREST pre-request enforcement covers direct table requests AND RPC
-- calls, including SECURITY DEFINER functions which otherwise bypass RLS.
create or replace function public.nexo_mfa_pre_request()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_claims jsonb := auth.jwt();
    v_user_id uuid := auth.uid();
    v_role text := coalesce(v_claims ->> 'role', '');
begin
    if v_role <> 'authenticated' or v_user_id is null then
        return;
    end if;

    if coalesce(v_claims ->> 'aal', 'aal1') <> 'aal2'
       and exists (
           select 1
           from auth.mfa_factors f
           where f.user_id = v_user_id
             and f.status = 'verified'
       ) then
        raise insufficient_privilege
            using message = 'Additional authentication is required. Verify your authenticator code to continue.',
                  detail = 'NEXO_MFA_REQUIRED';
    end if;
end;
$$;

revoke all on function public.nexo_mfa_pre_request() from public;
grant execute on function public.nexo_mfa_pre_request() to anon, authenticated, service_role;

alter role authenticator
    set pgrst.db_pre_request = 'public.nexo_mfa_pre_request';
notify pgrst, 'reload config';

-- Apply the same opt-in gate to every existing public table that has an
-- authenticated policy. RLS remains the owner of row-level authorization.
do $$
declare
    v_table text;
    v_policy constant text := 'nexo_require_aal2_for_enrolled_users';
begin
    for v_table in
        select distinct tablename
        from pg_policies
        where schemaname = 'public'
          and 'authenticated' = any(roles)
    loop
        if not exists (
            select 1 from pg_policies
            where schemaname = 'public'
              and tablename = v_table
              and policyname = v_policy
        ) then
            execute format(
                'create policy %I on public.%I as restrictive for all to authenticated using (public.nexo_mfa_access_allowed()) with check (public.nexo_mfa_access_allowed())',
                v_policy, v_table
            );
        end if;
    end loop;
end;
$$;

-- Storage is a separate service and does not execute PostgREST pre-request hooks.
do $$
begin
    if not exists (
        select 1 from pg_policies
        where schemaname = 'storage'
          and tablename = 'objects'
          and policyname = 'nexo_require_aal2_for_enrolled_users'
    ) then
        create policy nexo_require_aal2_for_enrolled_users
            on storage.objects
            as restrictive
            for all
            to authenticated
            using (public.nexo_mfa_access_allowed())
            with check (public.nexo_mfa_access_allowed());
    end if;
end;
$$;

commit;
