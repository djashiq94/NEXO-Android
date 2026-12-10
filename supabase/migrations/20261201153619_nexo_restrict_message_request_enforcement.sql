-- Route direct messages from a restricted member into Message Requests.
-- Restriction remains directional and does not alter friendships/follows.

CREATE OR REPLACE FUNCTION public.nexo_restrict_user(p_restricted_user_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;
    IF p_restricted_user_id IS NULL OR p_restricted_user_id = v_user_id THEN
        RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = v_user_id AND account_status = 'active'
    ) OR NOT EXISTS (
        SELECT 1 FROM public.profiles
        WHERE id = p_restricted_user_id AND account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_blocks
        WHERE (blocker_id = v_user_id AND blocked_id = p_restricted_user_id)
           OR (blocker_id = p_restricted_user_id AND blocked_id = v_user_id)
    ) THEN
        RAISE EXCEPTION 'This member is already blocked' USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.user_restrictions (restrictor_id, restricted_id)
    VALUES (v_user_id, p_restricted_user_id)
    ON CONFLICT (restrictor_id, restricted_id) DO NOTHING;

    -- Move any existing one-to-one chat into the restrictor's incoming
    -- requests. This prevents an existing chat from bypassing Restrict.
    INSERT INTO public.message_requests (
        conversation_id, requester_id, recipient_id, status, created_at, responded_at
    )
    SELECT c.id, p_restricted_user_id, v_user_id, 'pending', pg_catalog.now(), NULL
    FROM public.conversations c
    WHERE c.conversation_type = 'direct'
      AND EXISTS (
          SELECT 1 FROM public.conversation_members cm
          WHERE cm.conversation_id = c.id
            AND cm.user_id = v_user_id AND cm.left_at IS NULL
      )
      AND EXISTS (
          SELECT 1 FROM public.conversation_members cm
          WHERE cm.conversation_id = c.id
            AND cm.user_id = p_restricted_user_id AND cm.left_at IS NULL
      )
      AND (
          SELECT pg_catalog.count(*)
          FROM public.conversation_members cm
          WHERE cm.conversation_id = c.id AND cm.left_at IS NULL
      ) = 2
    ON CONFLICT (conversation_id) DO UPDATE
       SET requester_id = EXCLUDED.requester_id,
           recipient_id = EXCLUDED.recipient_id,
           status = 'pending',
           created_at = pg_catalog.now(),
           responded_at = NULL;

    RETURN true;
END;
$function$;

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
    ) OR EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id
          AND ur.restricted_id = p_sender_id
    ) THEN
        RETURN FALSE;
    END IF;

    SELECT COALESCE(
        (SELECT s.allow_messages_from
         FROM public.message_privacy_settings s
         WHERE s.user_id = p_recipient_id),
        'friends_only'
    )
    INTO v_allow_messages_from;

    IF v_allow_messages_from = 'everyone' THEN
        RETURN TRUE;
    ELSIF v_allow_messages_from = 'friends_only' THEN
        RETURN public.nexo_are_friends(p_sender_id, p_recipient_id);
    ELSE
        RETURN FALSE;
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

    -- If the recipient has restricted this sender, the conversation must
    -- be pending in Message Requests regardless of friendship or privacy.
    SELECT EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id
          AND ur.restricted_id = v_sender_id
    ) INTO v_is_restricted;

    IF v_is_restricted THEN
        v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );

        INSERT INTO public.message_requests (
            conversation_id, requester_id, recipient_id, status
        )
        VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
        ON CONFLICT (conversation_id) DO UPDATE
           SET requester_id = EXCLUDED.requester_id,
               recipient_id = EXCLUDED.recipient_id,
               status = CASE
                   WHEN public.message_requests.status = 'accepted' THEN 'accepted'
                   ELSE 'pending'
               END,
               created_at = CASE
                   WHEN public.message_requests.status = 'accepted'
                   THEN public.message_requests.created_at
                   ELSE pg_catalog.now()
               END,
               responded_at = CASE
                   WHEN public.message_requests.status = 'accepted'
                   THEN public.message_requests.responded_at
                   ELSE NULL
               END;

        RETURN v_conversation_id;
    END IF;

    -- Preserve existing direct conversations that are permitted by privacy.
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

    v_are_friends := public.nexo_are_friends(v_sender_id, p_recipient_id);
    IF v_privacy = 'everyone' OR v_are_friends THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(
            v_sender_id, p_recipient_id
        );
    END IF;

    v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(
        v_sender_id, p_recipient_id
    );

    INSERT INTO public.message_requests (
        conversation_id, requester_id, recipient_id, status
    )
    VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
    ON CONFLICT (conversation_id) DO UPDATE
       SET requester_id = EXCLUDED.requester_id,
           recipient_id = EXCLUDED.recipient_id,
           status = CASE
               WHEN public.message_requests.status = 'accepted' THEN 'accepted'
               ELSE 'pending'
           END,
           created_at = CASE
               WHEN public.message_requests.status = 'accepted'
               THEN public.message_requests.created_at
               ELSE pg_catalog.now()
           END,
           responded_at = CASE
               WHEN public.message_requests.status = 'accepted'
               THEN public.message_requests.responded_at
               ELSE NULL
           END;

    RETURN v_conversation_id;
END;
$function$;

-- Ensure only authenticated users can invoke the updated RPCs.
REVOKE ALL ON FUNCTION public.nexo_restrict_user(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_restrict_user(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) TO authenticated;
