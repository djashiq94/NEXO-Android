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
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;
    IF p_recipient_id IS NULL OR p_recipient_id = v_sender_id THEN
        RAISE EXCEPTION 'Invalid recipient' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id AND p.account_status = 'active'
    ) OR NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = p_recipient_id AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.user_blocks ub
        WHERE (ub.blocker_id = v_sender_id AND ub.blocked_id = p_recipient_id)
           OR (ub.blocker_id = p_recipient_id AND ub.blocked_id = v_sender_id)
    ) INTO v_is_blocked;
    IF v_is_blocked THEN
        RAISE EXCEPTION 'This conversation is unavailable' USING ERRCODE = '42501';
    END IF;

    v_are_friends := public.nexo_are_friends(v_sender_id, p_recipient_id);

    SELECT EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id
          AND ur.restricted_id = v_sender_id
    ) INTO v_is_restricted;

    -- Existing friends continue in their normal conversation while restricted.
    -- Never create or expose a Message Request for this discreet case.
    IF v_is_restricted AND v_are_friends THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );
    END IF;

    IF v_is_restricted THEN
        v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );

        INSERT INTO public.message_requests AS existing_request (
            conversation_id, requester_id, recipient_id, status
        )
        VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
        ON CONFLICT (conversation_id) DO UPDATE
           SET requester_id = EXCLUDED.requester_id,
               recipient_id = EXCLUDED.recipient_id,
               status = CASE
                   WHEN existing_request.status = 'accepted' THEN 'accepted'
                   ELSE 'pending'
               END,
               created_at = CASE
                   WHEN existing_request.status = 'accepted'
                   THEN existing_request.created_at
                   ELSE pg_catalog.now()
               END,
               responded_at = CASE
                   WHEN existing_request.status = 'accepted'
                   THEN existing_request.responded_at
                   ELSE NULL
               END;

        RETURN v_conversation_id;
    END IF;

    IF public.nexo_messaging_can_send_private_message(v_sender_id, p_recipient_id) THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );
    END IF;

    SELECT COALESCE(
        (SELECT s.allow_messages_from
         FROM public.message_privacy_settings s
         WHERE s.user_id = p_recipient_id),
        'friends_only'
    ) INTO v_privacy;

    IF v_privacy = 'nobody' OR v_privacy NOT IN ('everyone', 'friends_only') THEN
        RAISE EXCEPTION 'This member is not accepting message requests' USING ERRCODE = '42501';
    END IF;

    IF v_privacy = 'everyone' OR v_are_friends THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );
    END IF;

    v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(
        v_sender_id, p_recipient_id
    );

    INSERT INTO public.message_requests AS existing_request (
        conversation_id, requester_id, recipient_id, status
    )
    VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
    ON CONFLICT (conversation_id) DO UPDATE
       SET requester_id = EXCLUDED.requester_id,
           recipient_id = EXCLUDED.recipient_id,
           status = CASE
               WHEN existing_request.status = 'accepted' THEN 'accepted'
               ELSE 'pending'
           END,
           created_at = CASE
               WHEN existing_request.status = 'accepted'
               THEN existing_request.created_at
               ELSE pg_catalog.now()
           END,
           responded_at = CASE
               WHEN existing_request.status = 'accepted'
               THEN existing_request.responded_at
               ELSE NULL
               END;

    RETURN v_conversation_id;
END;
$function$;
