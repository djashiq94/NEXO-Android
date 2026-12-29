-- NEXO Messenger policy-helper repoint hardening.
-- Forward-only: applied migrations are immutable. Repoint existing policies and
-- SECURITY DEFINER RPCs from the legacy public helper to the private helper.

begin;

do $$
declare
  v_policy record;
  v_expr text;
begin
  for v_policy in
    select schemaname, tablename, policyname, qual, with_check
    from pg_catalog.pg_policies
    where coalesce(qual, '') like '%nexo_messaging_can_view_message(%'
       or coalesce(with_check, '') like '%nexo_messaging_can_view_message(%'
  loop
    if v_policy.qual is not null
       and v_policy.qual not like '%private.nexo_messaging_can_view_message(%' then
      v_expr := replace(
        v_policy.qual,
        'nexo_messaging_can_view_message(',
        'private.nexo_messaging_can_view_message('
      );
      execute pg_catalog.format(
        'alter policy %I on %I.%I using (%s)',
        v_policy.policyname,
        v_policy.schemaname,
        v_policy.tablename,
        v_expr
      );
    end if;

    if v_policy.with_check is not null
       and v_policy.with_check not like '%private.nexo_messaging_can_view_message(%' then
      v_expr := replace(
        v_policy.with_check,
        'nexo_messaging_can_view_message(',
        'private.nexo_messaging_can_view_message('
      );
      execute pg_catalog.format(
        'alter policy %I on %I.%I with check (%s)',
        v_policy.policyname,
        v_policy.schemaname,
        v_policy.tablename,
        v_expr
      );
    end if;
  end loop;
end;
$$;

do $$
declare
  v_row record;
  v_definition text;
begin
  for v_row in
    select p.oid, pg_catalog.pg_get_functiondef(p.oid) as definition
    from pg_catalog.pg_proc p
    join pg_catalog.pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public'
      and p.prokind = 'f'
      and p.prosecdef
      and p.proname <> 'nexo_messaging_can_view_message'
      and pg_catalog.pg_get_functiondef(p.oid)
          like '%public.nexo_messaging_can_view_message(%'
  loop
    v_definition := replace(
      v_row.definition,
      'public.nexo_messaging_can_view_message(',
      'private.nexo_messaging_can_view_message('
    );
    execute v_definition;
  end loop;
end;
$$;

do $$
begin
  if exists (
    select 1
    from pg_catalog.pg_policies
    where (coalesce(qual, '') like '%nexo_messaging_can_view_message(%'
           and coalesce(qual, '') not like '%private.nexo_messaging_can_view_message(%')
       or (coalesce(with_check, '') like '%nexo_messaging_can_view_message(%'
           and coalesce(with_check, '') not like '%private.nexo_messaging_can_view_message(%')
  ) then
    raise exception 'Messenger RLS policies still reference the legacy public helper';
  end if;

  if exists (
    select 1
    from pg_catalog.pg_proc p
    join pg_catalog.pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public'
      and p.prokind = 'f'
      and p.prosecdef
      and p.proname <> 'nexo_messaging_can_view_message'
      and has_function_privilege('authenticated', p.oid, 'EXECUTE')
      and pg_catalog.pg_get_functiondef(p.oid)
          like '%public.nexo_messaging_can_view_message(%'
  ) then
    raise exception 'Client-callable Messenger SECURITY DEFINER RPC still references the public helper';
  end if;
end;
$$;

commit;
