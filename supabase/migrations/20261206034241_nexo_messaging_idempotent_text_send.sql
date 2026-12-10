-- Idempotent text sends for retry-safe mobile messaging.
-- Existing two-argument RPC remains unchanged for older clients.

ALTER TABLE public.messages
    ADD COLUMN IF NOT EXISTS client_message_id uuid;

COMMENT ON COLUMN public.messages.client_message_id IS
    'Client-generated idempotency key for a text message send. Scoped to conversation and sender.';

CREATE UNIQUE INDEX IF NOT EXISTS messages_conversation_sender_client_message_uidx
    ON public.messages (conversation_id, sender_id, client_message_id)
    WHERE client_message_id IS NOT NULL;

CREATE OR REPLACE FUNCTION public.nexo_messaging_send_text(
    p_conversation_id uuid,
    p_body text,
    p_client_message_id uuid
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_message_id uuid;
    v_existing_message_type text;
    v_existing_body text;
    v_clean_body text := pg_catalog.btrim(p_body);
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '28000';
    END IF;

    IF p_conversation_id IS NULL
       OR p_client_message_id IS NULL
       OR p_body IS NULL
       OR v_clean_body = ''
       OR pg_catalog.length(p_body) > 10000 THEN
        RAISE EXCEPTION 'Invalid message request'
            USING ERRCODE = '22023';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.profiles AS p
        WHERE p.id = v_sender_id
          AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active account required'
            USING ERRCODE = '42501';
    END IF;

    -- Preserve all conversation and privacy checks from the existing RPC
    -- before allowing a retry to resolve to an earlier send.
    SELECT c.conversation_type
    INTO v_conversation_type
    FROM public.conversations AS c
    WHERE c.id = p_conversation_id;

    IF v_conversation_type = 'group' THEN
        IF NOT EXISTS (
            SELECT 1
            FROM public.conversation_members AS cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Active group membership required'
                USING ERRCODE = '42501';
        END IF;

    ELSIF v_conversation_type = 'channel' THEN
        IF NOT EXISTS (
            SELECT 1
            FROM public.conversation_members AS cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
              AND cm.member_role = 'admin'
        ) THEN
            RAISE EXCEPTION 'Only channel publishers can post'
                USING ERRCODE = '42501';
        END IF;

    ELSIF v_conversation_type = 'direct' THEN
        IF (
            SELECT pg_catalog.count(*)
            FROM public.conversation_members AS cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.left_at IS NULL
        ) <> 2 OR NOT EXISTS (
            SELECT 1
            FROM public.conversation_members AS cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Invalid direct conversation membership'
                USING ERRCODE = '42501';
        END IF;

        SELECT cm.user_id
        INTO v_recipient_id
        FROM public.conversation_members AS cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id <> v_sender_id
          AND cm.left_at IS NULL
        LIMIT 1;

        IF v_recipient_id IS NULL OR NOT EXISTS (
            SELECT 1
            FROM public.profiles AS p
            WHERE p.id = v_recipient_id
              AND p.account_status = 'active'
        ) THEN
            RAISE EXCEPTION 'Recipient account unavailable'
                USING ERRCODE = '42501';
        END IF;

        IF NOT public.nexo_messaging_can_send_private_message(
            v_sender_id,
            v_recipient_id
        ) THEN
            RAISE EXCEPTION 'Recipient is not accepting messages'
                USING ERRCODE = '42501';
        END IF;

    ELSE
        RAISE EXCEPTION 'Conversation unavailable'
            USING ERRCODE = '42501';
    END IF;

    -- Return the original row for a retry. The body check prevents accidental
    -- reuse of a key for different content; soft-deleted rows retain their body.
    SELECT m.id, m.message_type, m.body
    INTO v_message_id, v_existing_message_type, v_existing_body
    FROM public.messages AS m
    WHERE m.conversation_id = p_conversation_id
      AND m.sender_id = v_sender_id
      AND m.client_message_id = p_client_message_id
    FOR UPDATE;

    IF v_message_id IS NOT NULL THEN
        IF v_existing_message_type <> 'text'
           OR v_existing_body IS DISTINCT FROM v_clean_body THEN
            RAISE EXCEPTION 'Client message ID has already been used for different content'
                USING ERRCODE = '23505';
        END IF;

        RETURN v_message_id;
    END IF;

    -- The unique partial index arbitrates concurrent retries. DO NOTHING
    -- means a losing retry does not fire the messages INSERT notification
    -- triggers a second time.
    INSERT INTO public.messages (
        conversation_id,
        sender_id,
        message_type,
        body,
        client_message_id
    )
    VALUES (
        p_conversation_id,
        v_sender_id,
        'text',
        v_clean_body,
        p_client_message_id
    )
    ON CONFLICT (conversation_id, sender_id, client_message_id)
        WHERE client_message_id IS NOT NULL
        DO NOTHING
    RETURNING id INTO v_message_id;

    IF v_message_id IS NULL THEN
        -- A concurrent transaction inserted the same key while this request
        -- was waiting on the unique index. Resolve to that committed row.
        SELECT m.id, m.message_type, m.body
        INTO v_message_id, v_existing_message_type, v_existing_body
        FROM public.messages AS m
        WHERE m.conversation_id = p_conversation_id
          AND m.sender_id = v_sender_id
          AND m.client_message_id = p_client_message_id
        FOR UPDATE;

        IF v_message_id IS NULL THEN
            RAISE EXCEPTION 'Could not resolve the idempotent message send'
                USING ERRCODE = '40001';
        END IF;

        IF v_existing_message_type <> 'text'
           OR v_existing_body IS DISTINCT FROM v_clean_body THEN
            RAISE EXCEPTION 'Client message ID has already been used for different content'
                USING ERRCODE = '23505';
        END IF;

        RETURN v_message_id;
    END IF;

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_conversation_id;

    RETURN v_message_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_send_text(uuid, text, uuid)
    FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_send_text(uuid, text, uuid)
    TO authenticated, service_role;

COMMENT ON FUNCTION public.nexo_messaging_send_text(uuid, text, uuid) IS
    'Sends a text message with a sender/conversation-scoped client idempotency key. Repeated requests with the same key and body return the original message UUID without inserting or notifying twice.';
