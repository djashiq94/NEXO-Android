-- NEXO Messenger RPC and trigger ACL hardening.
DO $migration$
DECLARE v_signature regprocedure;
BEGIN
  FOR v_signature IN
    SELECT DISTINCT p.oid::regprocedure
    FROM pg_catalog.pg_trigger t
    JOIN pg_catalog.pg_proc p ON p.oid=t.tgfoid
    JOIN pg_catalog.pg_namespace n ON n.oid=p.pronamespace
    WHERE NOT t.tgisinternal AND n.nspname='public' AND p.prorettype='trigger'::regtype
  LOOP
    EXECUTE pg_catalog.format('REVOKE ALL ON FUNCTION %s FROM PUBLIC, anon, authenticated',v_signature);
  END LOOP;
END;
$migration$;
REVOKE ALL ON FUNCTION public.nexo_messaging_get_my_inbox_summaries(boolean,integer,integer) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_my_inbox_summaries(boolean,integer,integer) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_mark_conversation_unread(uuid) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_mark_conversation_unread(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_set_conversation_archived(uuid,boolean) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_set_conversation_archived(uuid,boolean) TO authenticated;
DO $verify$
DECLARE v_bad_count integer;
BEGIN
  SELECT count(*) INTO v_bad_count
  FROM pg_catalog.pg_proc p JOIN pg_catalog.pg_namespace n ON n.oid=p.pronamespace
  WHERE n.nspname='public' AND p.prorettype='trigger'::regtype
    AND (has_function_privilege('anon',p.oid,'EXECUTE') OR has_function_privilege('authenticated',p.oid,'EXECUTE'));
  IF v_bad_count<>0 THEN RAISE EXCEPTION 'Messenger trigger function client grants remain: %',v_bad_count; END IF;
  IF has_function_privilege('anon','public.nexo_messaging_get_my_inbox_summaries(boolean,integer,integer)','EXECUTE')
    OR has_function_privilege('anon','public.nexo_messaging_mark_conversation_unread(uuid)','EXECUTE')
    OR has_function_privilege('anon','public.nexo_messaging_set_conversation_archived(uuid,boolean)','EXECUTE') THEN
    RAISE EXCEPTION 'Anonymous Messenger RPC execution remains enabled';
  END IF;
  IF NOT has_function_privilege('authenticated','public.nexo_messaging_get_my_inbox_summaries(boolean,integer,integer)','EXECUTE')
    OR NOT has_function_privilege('authenticated','public.nexo_messaging_mark_conversation_unread(uuid)','EXECUTE')
    OR NOT has_function_privilege('authenticated','public.nexo_messaging_set_conversation_archived(uuid,boolean)','EXECUTE') THEN
    RAISE EXCEPTION 'Authenticated Messenger RPC grants are missing';
  END IF;
END;
$verify$;
