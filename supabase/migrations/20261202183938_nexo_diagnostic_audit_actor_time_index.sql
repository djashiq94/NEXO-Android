-- Efficiently retrieve the current authenticated user's most recent audit rows.
create index if not exists nexo_diagnostic_audit_actor_time_idx
    on public.nexo_diagnostic_audit (actor_id, occurred_at desc);
