-- Trigger-only maintenance function must not be callable through PostgREST.
REVOKE ALL ON FUNCTION public.nexo_messenger_touch_last_message() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.nexo_messenger_touch_last_message() TO service_role;
