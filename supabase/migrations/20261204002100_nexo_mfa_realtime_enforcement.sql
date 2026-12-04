begin;

-- Realtime authorization is evaluated by RLS on realtime.messages, not by
-- PostgREST's db_pre_request hook. Apply the same opt-in AAL2 requirement.
do $$
begin
    if not exists (
        select 1 from pg_policies
        where schemaname = 'realtime'
          and tablename = 'messages'
          and policyname = 'nexo_require_aal2_for_enrolled_users'
    ) then
        create policy nexo_require_aal2_for_enrolled_users
            on realtime.messages
            as restrictive
            for all
            to authenticated
            using (public.nexo_mfa_access_allowed())
            with check (public.nexo_mfa_access_allowed());
    end if;
end;
$$;

commit;
