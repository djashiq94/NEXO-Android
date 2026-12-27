-- Enable Postgres Changes for the tables used by NEXO's existing Realtime listeners.
-- Production was configured directly during the Realtime audit; this migration records
-- the forward-safe source change without copying production data or secrets.
DO $$
DECLARE
    table_name text;
BEGIN
    IF to_regclass('public.messages') IS NOT NULL
       AND EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        FOREACH table_name IN ARRAY ARRAY[
            'public.messages',
            'public.message_receipts',
            'public.conversation_members',
            'public.call_participants',
            'public.member_notifications'
        ] LOOP
            IF to_regclass(table_name) IS NOT NULL
               AND NOT EXISTS (
                   SELECT 1
                   FROM pg_publication_tables
                   WHERE pubname = 'supabase_realtime'
                     AND schemaname = split_part(table_name, '.', 1)
                     AND tablename = split_part(table_name, '.', 2)
               ) THEN
                EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE %s', table_name);
            END IF;
        END LOOP;
    END IF;
END
$$;