-- Ensure the new persistent notification inbox participates in NEXO's
-- metadata-only audit trail, just like the other public tables.
drop trigger if exists nexo_diagnostic_audit_trigger on public.member_notifications;

create trigger nexo_diagnostic_audit_trigger
after insert or update or delete on public.member_notifications
for each row execute function public.nexo_capture_diagnostic_audit();
