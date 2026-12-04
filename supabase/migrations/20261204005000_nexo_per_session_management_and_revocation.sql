begin;

-- Bind notification devices to the Supabase Auth session that registered them.
-- This enables a selected session revocation to disable its associated push token.
alter table public.user_devices
    add column if not exists auth_session_id uuid;

create or replace function public.nexo_push_register_device(
    p_device_token text,
    p_platform text default 'android',
    p_device_name text default null,
    p_app_version text default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_session_id uuid;
    v_device_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and lower(coalesce(p.account_status, '')) = 'active'
    ) then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if p_device_token is null or length(p_device_token) not between 20 and 4096 then
        raise exception 'Invalid device token' using errcode = '22023';
    end if;
    if p_platform not in ('android', 'ios', 'web') then
        raise exception 'Unsupported platform' using errcode = '22023';
    end if;
    if p_device_name is not null and length(p_device_name) > 200 then
        raise exception 'Device name too long' using errcode = '22023';
    end if;
    if p_app_version is not null and length(p_app_version) > 100 then
        raise exception 'App version too long' using errcode = '22023';
    end if;

    v_session_id := nullif(auth.jwt() ->> 'session_id', '')::uuid;

    insert into public.user_devices (
        user_id, device_token, platform, device_name, app_version,
        auth_session_id, is_active, last_seen_at, updated_at
    )
    values (
        v_user_id, p_device_token, p_platform, p_device_name, p_app_version,
        v_session_id, true, now(), now()
    )
    on conflict (device_token)
    do update set
        user_id = excluded.user_id,
        platform = excluded.platform,
        device_name = excluded.device_name,
        app_version = excluded.app_version,
        auth_session_id = excluded.auth_session_id,
        is_active = true,
        last_seen_at = now(),
        updated_at = now()
    returning id into v_device_id;

    return v_device_id;
end;
$$;

revoke all on function public.nexo_push_register_device(text, text, text, text) from public, anon;
grant execute on function public.nexo_push_register_device(text, text, text, text) to authenticated;

-- Extend the private security event inbox to include session revocations.
alter table public.nexo_security_events
    add column if not exists session_id uuid;

alter table public.nexo_security_events
    drop constraint if exists nexo_security_events_event_type_check;

alter table public.nexo_security_events
    add constraint nexo_security_events_event_type_check
    check (event_type in ('new_device_registered', 'session_revoked'));

drop function if exists public.nexo_security_events_get_my(integer, integer);

create function public.nexo_security_events_get_my(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table(
    event_id uuid,
    event_type text,
    device_id uuid,
    session_id uuid,
    device_name text,
    platform text,
    app_version text,
    created_at timestamptz,
    read_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid security event page' using errcode = '22023';
    end if;

    return query
    select e.id, e.event_type, e.device_id, e.session_id, e.device_name,
           e.platform, e.app_version, e.created_at, e.read_at
    from public.nexo_security_events e
    where e.user_id = v_user_id
    order by e.created_at desc, e.id desc
    limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_auth_sessions_get_my(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table(
    session_id uuid,
    created_at timestamptz,
    updated_at timestamptz,
    refreshed_at timestamp without time zone,
    not_after timestamptz,
    aal text,
    user_agent text,
    is_current boolean
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_current_session_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid session page' using errcode = '22023';
    end if;

    v_current_session_id := nullif(auth.jwt() ->> 'session_id', '')::uuid;

    return query
    select s.id, s.created_at, s.updated_at, s.refreshed_at, s.not_after,
           s.aal::text, left(coalesce(s.user_agent, ''), 300),
           s.id = v_current_session_id
    from auth.sessions s
    where s.user_id = v_user_id
      and (s.not_after is null or s.not_after > now())
    order by coalesce(s.refreshed_at, s.updated_at, s.created_at) desc nulls last
    limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_auth_sessions_revoke(p_session_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_current_session_id uuid;
    v_user_agent text;
    v_deleted integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_session_id is null then
        raise exception 'Session ID is required' using errcode = '22023';
    end if;

    v_current_session_id := nullif(auth.jwt() ->> 'session_id', '')::uuid;
    if p_session_id = v_current_session_id then
        raise exception 'Use the sign-out action to end your current session.' using errcode = '22023';
    end if;

    select left(coalesce(s.user_agent, ''), 300)
    into v_user_agent
    from auth.sessions s
    where s.id = p_session_id and s.user_id = v_user_id
    for update;

    if not found then
        return false;
    end if;

    update public.user_devices
    set is_active = false,
        auth_session_id = null,
        updated_at = now()
    where user_id = v_user_id
      and auth_session_id = p_session_id
      and is_active = true;

    delete from auth.sessions
    where id = p_session_id and user_id = v_user_id;
    get diagnostics v_deleted = row_count;

    if v_deleted > 0 then
        insert into public.nexo_security_events (
            user_id, event_type, session_id, device_name
        ) values (
            v_user_id, 'session_revoked', p_session_id,
            coalesce(nullif(v_user_agent, ''), 'Other signed-in session')
        );
        return true;
    end if;

    return false;
end;
$$;

revoke all on function public.nexo_auth_sessions_get_my(integer, integer) from public, anon;
revoke all on function public.nexo_auth_sessions_revoke(uuid) from public, anon;
grant execute on function public.nexo_auth_sessions_get_my(integer, integer) to authenticated;
grant execute on function public.nexo_auth_sessions_revoke(uuid) to authenticated;

-- Require a live auth.sessions row for every authenticated PostgREST request.
-- This makes per-session revocation effective before the access JWT expires.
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
    v_session_text text := coalesce(v_claims ->> 'session_id', '');
    v_session_id uuid;
begin
    if v_role <> 'authenticated' or v_user_id is null then
        return;
    end if;

    if v_session_text !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
        raise insufficient_privilege
            using message = 'This login session is no longer active. Sign in again.',
                  detail = 'NEXO_SESSION_REVOKED';
    end if;

    v_session_id := v_session_text::uuid;

    if not exists (
        select 1 from auth.sessions s
        where s.id = v_session_id and s.user_id = v_user_id
          and (s.not_after is null or s.not_after > now())
    ) then
        raise insufficient_privilege
            using message = 'This login session is no longer active. Sign in again.',
                  detail = 'NEXO_SESSION_REVOKED';
    end if;

    if coalesce(v_claims ->> 'aal', 'aal1') <> 'aal2'
       and exists (
           select 1 from auth.mfa_factors f
           where f.user_id = v_user_id and f.status = 'verified'
       ) then
        raise insufficient_privilege
            using message = 'Additional authentication is required. Verify your authenticator code to continue.',
                  detail = 'NEXO_MFA_REQUIRED';
    end if;
end;
$$;

create or replace function public.nexo_mfa_access_allowed()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select case
        when auth.uid() is null then true
        when coalesce(auth.jwt() ->> 'session_id', '') !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then false
        when not exists (
            select 1 from auth.sessions s
            where s.id = (auth.jwt() ->> 'session_id')::uuid
              and s.user_id = auth.uid()
              and (s.not_after is null or s.not_after > now())
        ) then false
        when coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2' then true
        else not exists (
            select 1 from auth.mfa_factors f
            where f.user_id = auth.uid() and f.status = 'verified'
        )
    end;
$$;

commit;
