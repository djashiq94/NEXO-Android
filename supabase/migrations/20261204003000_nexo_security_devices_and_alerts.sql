begin;

create table if not exists public.nexo_security_events (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    event_type text not null check (event_type in ('new_device_registered')),
    device_id uuid references public.user_devices(id) on delete set null,
    device_name text,
    platform text,
    app_version text,
    created_at timestamptz not null default now(),
    read_at timestamptz
);

create index if not exists nexo_security_events_user_created_idx
    on public.nexo_security_events(user_id, created_at desc);

alter table public.nexo_security_events enable row level security;

revoke all on table public.nexo_security_events from anon, authenticated;
grant select, update(read_at) on table public.nexo_security_events to authenticated;

create policy nexo_security_events_select_own
    on public.nexo_security_events
    for select to authenticated
    using (user_id = auth.uid());

create policy nexo_security_events_mark_own_read
    on public.nexo_security_events
    for update to authenticated
    using (user_id = auth.uid())
    with check (user_id = auth.uid());

create policy nexo_security_events_require_aal2
    on public.nexo_security_events
    as restrictive
    for all to authenticated
    using (public.nexo_mfa_access_allowed())
    with check (public.nexo_mfa_access_allowed());

create or replace function public.nexo_security_event_on_device_registration()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if tg_op = 'INSERT' then
        insert into public.nexo_security_events (
            user_id, event_type, device_id, device_name, platform, app_version
        ) values (
            new.user_id, 'new_device_registered', new.id, new.device_name, new.platform, new.app_version
        );
    elsif old.user_id is distinct from new.user_id
       or (old.is_active = false and new.is_active = true) then
        insert into public.nexo_security_events (
            user_id, event_type, device_id, device_name, platform, app_version
        ) values (
            new.user_id, 'new_device_registered', new.id, new.device_name, new.platform, new.app_version
        );
    end if;
    return new;
end;
$$;

drop trigger if exists nexo_security_event_on_device_registration on public.user_devices;
create trigger nexo_security_event_on_device_registration
    after insert or update of user_id, is_active
    on public.user_devices
    for each row
    execute function public.nexo_security_event_on_device_registration();

create or replace function public.nexo_push_deactivate_other_devices(
    p_keep_device_id uuid default null
)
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

    update public.user_devices
    set is_active = false,
        updated_at = now()
    where user_id = v_user_id
      and is_active = true
      and (p_keep_device_id is null or id <> p_keep_device_id);

    return true;
end;
$$;

revoke all on function public.nexo_push_deactivate_other_devices(uuid) from public, anon;
grant execute on function public.nexo_push_deactivate_other_devices(uuid) to authenticated;

commit;
