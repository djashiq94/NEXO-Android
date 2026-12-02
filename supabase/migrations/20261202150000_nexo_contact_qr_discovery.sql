-- NEXO revocable QR contact discovery.
-- The code is an opaque public lookup handle, not an authentication credential.
-- Table contents are available only through owner-checked RPCs.

begin;

create table public.member_contact_qr_codes (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    contact_code uuid not null unique default pg_catalog.gen_random_uuid(),
    created_at timestamptz not null default pg_catalog.now(),
    updated_at timestamptz not null default pg_catalog.now()
);

alter table public.member_contact_qr_codes enable row level security;
revoke all on table public.member_contact_qr_codes from public, anon, authenticated;

create or replace function public.nexo_contact_qr_get_or_create()
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_code uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required.';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = v_user_id
          and p.account_status = 'active'
    ) then
        raise exception 'Active account required.';
    end if;

    insert into public.member_contact_qr_codes (user_id)
    values (v_user_id)
    on conflict (user_id) do nothing;

    select q.contact_code
      into v_code
      from public.member_contact_qr_codes q
     where q.user_id = v_user_id;

    if v_code is null then
        raise exception 'Unable to create contact code.';
    end if;

    return v_code::text;
end;
$function$;

create or replace function public.nexo_contact_qr_rotate()
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_code uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required.';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = v_user_id
          and p.account_status = 'active'
    ) then
        raise exception 'Active account required.';
    end if;

    insert into public.member_contact_qr_codes (user_id)
    values (v_user_id)
    on conflict (user_id) do update
       set contact_code = pg_catalog.gen_random_uuid(),
           updated_at = pg_catalog.now()
    returning contact_code into v_code;

    return v_code::text;
end;
$function$;

create or replace function public.nexo_contact_qr_revoke()
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_deleted integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required.';
    end if;

    delete from public.member_contact_qr_codes q
     where q.user_id = v_user_id;

    get diagnostics v_deleted = row_count;
    return v_deleted > 0;
end;
$function$;

create or replace function public.nexo_contact_qr_resolve(p_contact_code text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_code_text text := pg_catalog.btrim(coalesce(p_contact_code, ''));
    v_code uuid;
    v_target_user_id uuid;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required.';
    end if;

    if v_code_text !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' then
        raise exception 'This NEXO contact code is unavailable.';
    end if;

    v_code := v_code_text::uuid;

    select q.user_id
      into v_target_user_id
      from public.member_contact_qr_codes q
      join public.profiles p
        on p.id = q.user_id
      join public.profile_privacy pp
        on pp.user_id = p.id
     where q.contact_code = v_code
       and p.id <> v_viewer_id
       and p.account_status = 'active'
       and (pp.allow_name_discovery is true or pp.allow_username_discovery is true)
       and not exists (
            select 1
              from public.user_blocks b
             where (b.blocker_id = v_viewer_id and b.blocked_id = p.id)
                or (b.blocker_id = p.id and b.blocked_id = v_viewer_id)
       );

    if v_target_user_id is null then
        raise exception 'This NEXO contact code is invalid or the member is not available.';
    end if;

    return v_target_user_id;
end;
$function$;

revoke all on function public.nexo_contact_qr_get_or_create() from public, anon, authenticated;
revoke all on function public.nexo_contact_qr_rotate() from public, anon, authenticated;
revoke all on function public.nexo_contact_qr_revoke() from public, anon, authenticated;
revoke all on function public.nexo_contact_qr_resolve(text) from public, anon, authenticated;

grant execute on function public.nexo_contact_qr_get_or_create() to authenticated;
grant execute on function public.nexo_contact_qr_rotate() to authenticated;
grant execute on function public.nexo_contact_qr_revoke() to authenticated;
grant execute on function public.nexo_contact_qr_resolve(text) to authenticated;

commit;
