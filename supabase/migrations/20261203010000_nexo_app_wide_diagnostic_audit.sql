-- App-wide metadata-only audit trail for authenticated user database writes.
-- Never stores row values, message bodies, credentials, or personal field values.
create table if not exists public.nexo_diagnostic_audit (
    id bigint generated always as identity primary key,
    actor_id uuid not null,
    table_name text not null,
    operation text not null check (operation in ('INSERT', 'UPDATE', 'DELETE')),
    changed_columns text[] not null default '{}',
    transaction_id text not null,
    occurred_at timestamptz not null default now()
);

alter table public.nexo_diagnostic_audit enable row level security;

drop policy if exists "Users can read their own diagnostic audit events"
    on public.nexo_diagnostic_audit;
create policy "Users can read their own diagnostic audit events"
    on public.nexo_diagnostic_audit
    for select to authenticated
    using (actor_id = auth.uid());

revoke all on public.nexo_diagnostic_audit from anon, authenticated;
grant select on public.nexo_diagnostic_audit to authenticated;
revoke all on sequence public.nexo_diagnostic_audit_id_seq from anon, authenticated;

create or replace function public.nexo_capture_diagnostic_audit()
returns trigger
language plpgsql
security definer
set search_path = pg_catalog, public, auth
as $$
declare
    v_actor uuid;
    v_old jsonb;
    v_new jsonb;
    v_columns text[] := array[]::text[];
    v_row jsonb;
begin
    v_actor := auth.uid();
    -- Service-role/background writes without an authenticated actor are not
    -- attributed to a user and are intentionally omitted from this user log.
    if v_actor is null then
        if tg_op = 'DELETE' then return old; else return new; end if;
    end if;

    if tg_op = 'INSERT' then
        v_new := to_jsonb(new);
        v_row := v_new;
        select coalesce(array_agg(key order by key), array[]::text[])
          into v_columns
          from jsonb_object_keys(v_new) as key;
    elsif tg_op = 'UPDATE' then
        v_old := to_jsonb(old);
        v_new := to_jsonb(new);
        v_row := v_new;
        select coalesce(array_agg(n.key order by n.key), array[]::text[])
          into v_columns
          from jsonb_each(v_new) as n(key, value)
         where v_old -> n.key is distinct from n.value;
    else
        v_old := to_jsonb(old);
        v_row := v_old;
        select coalesce(array_agg(key order by key), array[]::text[])
          into v_columns
          from jsonb_object_keys(v_old) as key;
    end if;

    insert into public.nexo_diagnostic_audit
        (actor_id, table_name, operation, changed_columns, transaction_id)
    values
        (v_actor, tg_table_name, tg_op, v_columns, txid_current()::text);

    if tg_op = 'DELETE' then return old; else return new; end if;
end;
$$;

do $$
declare
    t record;
begin
    for t in
        select tablename
          from pg_tables
         where schemaname = 'public'
           and tablename <> 'nexo_diagnostic_audit'
    loop
        execute format(
            'drop trigger if exists nexo_diagnostic_audit_trigger on public.%I',
            t.tablename
        );
        execute format(
            'create trigger nexo_diagnostic_audit_trigger after insert or update or delete on public.%I for each row execute function public.nexo_capture_diagnostic_audit()',
            t.tablename
        );
    end loop;
end;
$$;
