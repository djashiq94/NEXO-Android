-- Add message_locations to Supabase Realtime publication.
-- The row is protected by RLS; Realtime publication does not grant table access.
DO $$
BEGIN
    IF to_regclass('public.message_locations') IS NOT NULL THEN
        BEGIN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.message_locations;
        EXCEPTION
            WHEN duplicate_object THEN NULL;
        END;
    END IF;
END
$$;

-- Guardrail: this migration only changes Realtime publication membership.
-- It does not create, alter, or delete data, tables, policies, or functions.
