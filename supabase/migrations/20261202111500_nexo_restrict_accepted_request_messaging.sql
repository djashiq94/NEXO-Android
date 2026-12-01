-- An accepted message request is an explicit permission to resume a
-- restricted conversation. Block rules always take precedence.
CREATE OR REPLACE FUNCTION public.nexo_messaging_can_send_private_message(
    p_sender_id uuid,
    p_recipient_id uuid
)
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_allow_messages_from text;
BEGIN
    IF auth.uid() IS NULL
       OR p_sender_id IS DISTINCT FROM auth.uid()
       OR p_recipient_id IS NULL
       OR p_sender_id = p_recipient_id THEN
        RETURN FALSE;
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_blocks ub
        WHERE (ub.blocker_id = p_sender_id AND ub.blocked_id = p_recipient_id)
           OR (ub.blocker_id = p_recipient_id AND ub.blocked_id = p_sender_id)
    ) THEN RETURN FALSE; END IF;

    IF EXISTS (
        SELECT 1 FROM public.message_requests mr
        WHERE mr.status = 'accepted'
          AND (
              (mr.requester_id = p_sender_id AND mr.recipient_id = p_recipient_id)
              OR (mr.requester_id = p_recipient_id AND mr.recipient_id = p_sender_id)
          )
    ) THEN RETURN TRUE; END IF;

    IF EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id
          AND ur.restricted_id = p_sender_id
    ) THEN RETURN FALSE; END IF;

    SELECT COALESCE(
        (SELECT s.allow_messages_from FROM public.message_privacy_settings s
         WHERE s.user_id = p_recipient_id),
        'friends_only'
    ) INTO v_allow_messages_from;

    IF v_allow_messages_from = 'everyone' THEN RETURN TRUE;
    ELSIF v_allow_messages_from = 'friends_only' THEN
        RETURN public.nexo_are_friends(p_sender_id, p_recipient_id);
    ELSE RETURN FALSE;
    END IF;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_start_direct_conversation(p_recipient_id uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_id uuid;
    v_privacy text;
    v_is_blocked boolean;
    v_are_friends boolean;
    v_is_restricted boolean;
BEGIN
    IF v_sender_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_recipient_id IS NULL OR p_recipient_id = v_sender_id THEN
        RAISE EXCEPTION 'Invalid recipient' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_sender_id AND p.account_status = 'active')
       OR NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = p_recipient_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;
    SELECT EXISTS (
        SELECT 1 FROM public.user_blocks ub
        WHERE (ub.blocker_id = v_sender_id AND ub.blocked_id = p_recipient_id)
           OR (ub.blocker_id = p_recipient_id AND ub.blocked_id = v_sender_id)
    ) INTO v_is_blocked;
    IF v_is_blocked THEN RAISE EXCEPTION 'This conversation is unavailable' USING ERRCODE = '42501'; END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id AND ur.restricted_id = v_sender_id
    ) INTO v_is_restricted;

    IF v_is_restricted THEN
        v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
        INSERT INTO public.message_requests AS existing_request (
            conversation_id, requester_id, recipient_id, status
        )
        VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
        ON CONFLICT (conversation_id) DO UPDATE
           SET requester_id = EXCLUDED.requester_id,
               recipient_id = EXCLUDED.recipient_id,
               status = CASE WHEN existing_request.status = 'accepted' THEN 'accepted' ELSE 'pending' END,
               created_at = CASE WHEN existing_request.status = 'accepted' THEN existing_request.created_at ELSE pg_catalog.now() END,
               responded_at = CASE WHEN existing_request.status = 'accepted' THEN existing_request.responded_at ELSE NULL END;
        RETURN v_conversation_id;
    END IF;

    IF public.nexo_messaging_can_send_private_message(v_sender_id, p_recipient_id) THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    END IF;

    SELECT COALESCE(
        (SELECT s.allow_messages_from FROM public.message_privacy_settings s WHERE s.user_id = p_recipient_id),
        'friends_only'
    ) INTO v_privacy;
    IF v_privacy = 'nobody' OR v_privacy NOT IN ('everyone', 'friends_only') THEN
        RAISE EXCEPTION 'This member is not accepting message requests' USING ERRCODE = '42501';
    END IF;

    v_are_friends := public.nexo_are_friends(v_sender_id, p_recipient_id);
    IF v_privacy = 'everyone' OR v_are_friends THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    END IF;

    v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    INSERT INTO public.message_requests AS existing_request (
        conversation_id, requester_id, recipient_id, status
    )
    VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
    ON CONFLICT (conversation_id) DO UPDATE
       SET requester_id = EXCLUDED.requester_id,
           recipient_id = EXCLUDED.recipient_id,
           status = CASE WHEN existing_request.status = 'accepted' THEN 'accepted' ELSE 'pending' END,
           created_at = CASE WHEN existing_request.status = 'accepted' THEN existing_request.created_at ELSE pg_catalog.now() END,
           responded_at = CASE WHEN existing_request.status = 'accepted' THEN existing_request.responded_at ELSE NULL END;
    RETURN v_conversation_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_send_text(p_conversation_id uuid, p_body text)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_privacy text;
    v_message_id uuid;
    v_has_accepted_request boolean := false;
BEGIN
    IF v_sender_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000'; END IF;
    IF p_conversation_id IS NULL OR p_body IS NULL OR pg_catalog.btrim(p_body) = ''
       OR pg_catalog.length(p_body) > 10000 THEN
        RAISE EXCEPTION 'Invalid message request' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_sender_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Active account required' USING ERRCODE = '42501';
    END IF;

    SELECT c.conversation_type INTO v_conversation_type
    FROM public.conversations c WHERE c.id = p_conversation_id;

    IF v_conversation_type = 'group' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN RAISE EXCEPTION 'Active group membership required' USING ERRCODE = '42501'; END IF;
    ELSIF v_conversation_type = 'direct' THEN
        IF (SELECT pg_catalog.count(*) FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id AND cm.left_at IS NULL) <> 2
           OR NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN RAISE EXCEPTION 'Invalid direct conversation membership' USING ERRCODE = '42501'; END IF;

        SELECT cm.user_id INTO v_recipient_id
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id AND cm.user_id <> v_sender_id AND cm.left_at IS NULL
        LIMIT 1;
        IF v_recipient_id IS NULL OR NOT EXISTS (
            SELECT 1 FROM public.profiles p WHERE p.id = v_recipient_id AND p.account_status = 'active'
        ) THEN RAISE EXCEPTION 'Recipient account unavailable' USING ERRCODE = '42501'; END IF;

        IF EXISTS (
            SELECT 1 FROM public.user_blocks ub
            WHERE (ub.blocker_id = v_sender_id AND ub.blocked_id = v_recipient_id)
               OR (ub.blocker_id = v_recipient_id AND ub.blocked_id = v_sender_id)
        ) THEN RAISE EXCEPTION 'This conversation is unavailable' USING ERRCODE = '42501'; END IF;

        SELECT EXISTS (
            SELECT 1 FROM public.message_requests mr
            WHERE mr.conversation_id = p_conversation_id AND mr.status = 'accepted'
        ) INTO v_has_accepted_request;

        SELECT COALESCE(
            (SELECT mps.allow_messages_from FROM public.message_privacy_settings mps WHERE mps.user_id = v_recipient_id),
            'friends_only'
        ) INTO v_privacy;

        IF NOT v_has_accepted_request AND (
            v_privacy = 'nobody'
            OR (v_privacy = 'friends_only' AND NOT public.nexo_are_friends(v_sender_id, v_recipient_id))
            OR v_privacy NOT IN ('everyone', 'friends_only')
            OR EXISTS (
                SELECT 1 FROM public.user_restrictions ur
                WHERE ur.restrictor_id = v_recipient_id AND ur.restricted_id = v_sender_id
            )
        ) THEN RAISE EXCEPTION 'Recipient is not accepting messages' USING ERRCODE = '42501'; END IF;
    ELSE
        RAISE EXCEPTION 'Conversation unavailable' USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.messages (conversation_id, sender_id, message_type, body)
    VALUES (p_conversation_id, v_sender_id, 'text', p_body)
    RETURNING id INTO v_message_id;
    UPDATE public.conversations SET updated_at = pg_catalog.now() WHERE id = p_conversation_id;
    RETURN v_message_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_send_text(uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_send_text(uuid, text) TO authenticated;
