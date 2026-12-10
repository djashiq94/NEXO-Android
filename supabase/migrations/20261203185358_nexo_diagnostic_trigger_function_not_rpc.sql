begin;
-- This function is invoked by row-level triggers only. It is not an application RPC.
-- Trigger execution does not require exposing EXECUTE to API roles.
revoke all on function public.nexo_capture_diagnostic_audit() from public, anon, authenticated;
grant execute on function public.nexo_capture_diagnostic_audit() to postgres, service_role;
commit;
