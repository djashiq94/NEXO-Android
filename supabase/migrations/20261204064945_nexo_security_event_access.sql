begin;

create or replace function public.nexo_security_events_get_my(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table(
    event_id uuid,
    event_type text,
    device_id uuid,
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
    select e.id, e.event_type, e.device_id, e.device_name, e.platform,
           e.app_version, e.created_at, e.read_at
    from public.nexo_security_events e
    where e.user_id = v_user_id
    order by e.created_at desc, e.id desc
    limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_security_events_mark_read(p_event_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    update public.nexo_security_events
    set read_at = coalesce(read_at, now())
    where id = p_event_id and user_id = v_user_id;

    return found;
end;
$$;

revoke all on function public.nexo_security_events_get_my(integer, integer) from public, anon;
revoke all on function public.nexo_security_events_mark_read(uuid) from public, anon;
grant execute on function public.nexo_security_events_get_my(integer, integer) to authenticated;
grant execute on function public.nexo_security_events_mark_read(uuid) to authenticated;

commit;
