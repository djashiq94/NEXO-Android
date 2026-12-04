begin;

-- The PostgREST pre-request hook runs as the request role. NEXO's data API
-- requires authenticated sessions; anonymous data requests are intentionally
-- denied rather than exposing this SECURITY DEFINER hook as a callable RPC.
revoke all on function public.nexo_mfa_pre_request() from public, anon;
grant execute on function public.nexo_mfa_pre_request() to authenticated, service_role;

-- Trigger-only function: it must not be callable as a client RPC.
revoke all on function public.nexo_security_event_on_device_registration() from public, anon, authenticated;

-- This RPC was recreated when session_id was added. Reapply its least-privilege
-- grants because CREATE FUNCTION restores PUBLIC EXECUTE by default.
revoke all on function public.nexo_security_events_get_my(integer, integer) from public, anon;
grant execute on function public.nexo_security_events_get_my(integer, integer) to authenticated;

commit;
