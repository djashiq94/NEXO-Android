
-- Restrict is discreet for existing friends: messages remain deliverable,
-- but the restrictor receives no push notification while restriction is active.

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
    v_are_friends boolean;
    v_is_restricted boolean;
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
    ) THEN
        RETURN FALSE;
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.message_requests mr
        WHERE mr.status = 'accepted'
          AND (
              (mr.requester_id = p_sender_id AND mr.recipient_id = p_recipient_id)
              OR
              (mr.requester_id = p_recipient_id AND mr.recipient_id = p_sender_id)
          )
    ) THEN
        RETURN TRUE;
    END IF;

    v_are_friends := public.nexo_are_friends(p_sender_id, p_recipient_id);

    SELECT EXISTS (
        SELECT 1 FROM public.user_restrictions ur
        WHERE ur.restrictor_id = p_recipient_id
          AND ur.restricted_id = p_sender_id
    ) INTO v_is_restricted;

    -- A restricted existing friend may continue messaging silently.
    -- Restrict does not turn non-friends into accepted contacts.
    IF v_is_restricted AND NOT v_are_friends THEN
        RETURN FALSE;
    END IF;

    SELECT COALESCE(
        (SELECT s.allow_messages_from
         FROM public.message_privacy_settings s
         WHERE s.user_id = p_recipient_id),
        'friends_only'
    ) INTO v_allow_messages_from;

    IF v_allow_messages_from = 'everyone' THEN
        RETURN TRUE;
    ELSIF v_allow_messages_from = 'friends_only' THEN
        RETURN v_are_friends;
    ELSE
        RETURN FALSE;
    END IF;
END;
$function$;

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

    -- Remove only legacy pending request rows previously created by Restrict.
    DELETE FROM public.message_requests mr
    WHERE mr.requester_id = p_restricted_user_id
      AND mr.recipient_id = v_user_id
      AND mr.status = 'pending'
      AND EXISTS (
          SELECT 1
          FROM public.conversation_members a
          JOIN public.conversation_members b
            ON b.conversation_id = a.conversation_id
          WHERE a.conversation_id = mr.conversation_id
            AND a.user_id = v_user_id AND a.left_at IS NULL
            AND b.user_id = p_restricted_user_id AND b.left_at IS NULL
      );

    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_unrestrict_user(p_restricted_user_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;
    IF p_restricted_user_id IS NULL OR p_restricted_user_id = auth.uid() THEN
        RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023';
    END IF;

    DELETE FROM public.user_restrictions
    WHERE restrictor_id = auth.uid()
      AND restricted_id = p_restricted_user_id;

    -- Clean up legacy Restrict-generated pending requests so unrestricting
    -- restores the original conversation without an acceptance step.
    DELETE FROM public.message_requests mr
    WHERE mr.requester_id = p_restricted_user_id
      AND mr.recipient_id = auth.uid()
      AND mr.status = 'pending'
      AND EXISTS (
          SELECT 1
          FROM public.conversation_members a
          JOIN public.conversation_members b
            ON b.conversation_id = a.conversation_id
          WHERE a.conversation_id = mr.conversation_id
            AND a.user_id = auth.uid() AND a.left_at IS NULL
            AND b.user_id = p_restricted_user_id AND b.left_at IS NULL
      );

    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_send_text(
    p_conversation_id uuid,
    p_body text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_message_id uuid;
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000';
    END IF;
    IF p_conversation_id IS NULL
       OR p_body IS NULL
       OR pg_catalog.btrim(p_body) = ''
       OR pg_catalog.length(p_body) > 10000 THEN
        RAISE EXCEPTION 'Invalid message request' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active account required' USING ERRCODE = '42501';
    END IF;

    SELECT c.conversation_type
    INTO v_conversation_type
    FROM public.conversations c
    WHERE c.id = p_conversation_id;

    IF v_conversation_type = 'group' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Active group membership required' USING ERRCODE = '42501';
        END IF;
    ELSIF v_conversation_type = 'direct' THEN
        IF (
            SELECT pg_catalog.count(*)
            FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id AND cm.left_at IS NULL
        ) <> 2 OR NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Invalid direct conversation membership' USING ERRCODE = '42501';
        END IF;

        SELECT cm.user_id INTO v_recipient_id
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id <> v_sender_id AND cm.left_at IS NULL
        LIMIT 1;

        IF v_recipient_id IS NULL OR NOT EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = v_recipient_id AND p.account_status = 'active'
        ) THEN
            RAISE EXCEPTION 'Recipient account unavailable' USING ERRCODE = '42501';
        END IF;

        IF NOT public.nexo_messaging_can_send_private_message(v_sender_id, v_recipient_id) THEN
            RAISE EXCEPTION 'Recipient is not accepting messages' USING ERRCODE = '42501';
        END IF;
    ELSE
        RAISE EXCEPTION 'Conversation unavailable' USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.messages (conversation_id, sender_id, message_type, body)
    VALUES (p_conversation_id, v_sender_id, 'text', p_body)
    RETURNING id INTO v_message_id;

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_conversation_id;

    RETURN v_message_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_push_on_new_message()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_conversation_type text;
    v_recipient record;
    v_notification_type text;
    v_title text;
    v_body text;
BEGIN
    IF NEW.sender_id IS NULL
       OR NEW.message_type = 'system'
       OR NEW.deleted_at IS NOT NULL
       OR (NEW.expires_at IS NOT NULL AND NEW.expires_at <= now())
    THEN
        RETURN NEW;
    END IF;

    SELECT c.conversation_type
    INTO v_conversation_type
    FROM public.conversations c
    WHERE c.id = NEW.conversation_id;

    IF NOT FOUND THEN
        RETURN NEW;
    END IF;

    IF v_conversation_type = 'group' THEN
        v_notification_type := 'group_message';
        v_title := 'New group message';
        v_body := 'You have a new message in a group.';
    ELSE
        v_notification_type := 'message';
        v_title := 'New message';
        v_body := 'You have received a new message.';
    END IF;

    FOR v_recipient IN
        SELECT cm.user_id
        FROM public.conversation_members cm
        LEFT JOIN public.notification_preferences np
          ON np.user_id = cm.user_id
        WHERE cm.conversation_id = NEW.conversation_id
          AND cm.user_id <> NEW.sender_id
          AND cm.left_at IS NULL
          AND (
              (v_conversation_type = 'group'
               AND COALESCE(np.group_notifications_enabled, true))
              OR
              (v_conversation_type <> 'group'
               AND COALESCE(np.messages_enabled, true))
          )
          AND NOT EXISTS (
              SELECT 1
              FROM public.conversation_notification_settings cs
              WHERE cs.user_id = cm.user_id
                AND cs.conversation_id = NEW.conversation_id
                AND cs.muted_until > now()
          )
          AND (cm.muted_until IS NULL OR cm.muted_until <= now())
          -- Suppress notifications only for the person who restricted
          -- this sender; message remains in the normal conversation inbox.
          AND NOT (
              v_conversation_type = 'direct'
              AND EXISTS (
                  SELECT 1 FROM public.user_restrictions ur
                  WHERE ur.restrictor_id = cm.user_id
                    AND ur.restricted_id = NEW.sender_id
              )
          )
    LOOP
        PERFORM public.nexo_push_enqueue_to_active_devices(
            v_recipient.user_id,
            v_notification_type,
            v_title,
            v_body,
            jsonb_build_object(
                'event_id', NEW.id::text,
                'event_type', v_notification_type,
                'conversation_id', NEW.conversation_id::text,
                'sender_id', NEW.sender_id::text
            )
        );
    END LOOP;

    RETURN NEW;
END;
$function$;

-- Remove old Restrict-created pending requests. Genuine pending requests
-- unrelated to an active restriction remain untouched.
DELETE FROM public.message_requests mr
USING public.user_restrictions ur
WHERE mr.requester_id = ur.restricted_id
  AND mr.recipient_id = ur.restrictor_id
  AND mr.status = 'pending'
  AND EXISTS (
      SELECT 1
      FROM public.conversation_members a
      JOIN public.conversation_members b
        ON b.conversation_id = a.conversation_id
      WHERE a.conversation_id = mr.conversation_id
        AND a.user_id = ur.restrictor_id AND a.left_at IS NULL
        AND b.user_id = ur.restricted_id AND b.left_at IS NULL
  );
