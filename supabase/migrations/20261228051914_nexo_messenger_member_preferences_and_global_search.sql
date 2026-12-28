-- NEXO Messenger member preferences and cross-conversation search.
-- Additive only: reuses existing conversation_members columns and existing message visibility rules.

CREATE OR REPLACE FUNCTION public.nexo_messaging_get_my_member_preferences(
    p_conversation_id uuid
)
RETURNS TABLE (
    nickname text,
    typing_indicator_enabled boolean,
    auto_save_photos boolean
)
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $function$
    SELECT cm.nickname, cm.typing_indicator_enabled, cm.auto_save_photos
    FROM public.conversation_members cm
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id = (SELECT auth.uid())
      AND cm.left_at IS NULL
    LIMIT 1;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_my_member_preferences(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_my_member_preferences(uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_messaging_update_member_preferences(
    p_conversation_id uuid,
    p_nickname text DEFAULT NULL,
    p_typing_indicator_enabled boolean DEFAULT NULL,
    p_auto_save_photos boolean DEFAULT NULL
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
    v_user_id uuid := (SELECT auth.uid());
    v_updated integer := 0;
BEGIN
    IF v_user_id IS NULL OR p_conversation_id IS NULL THEN
        RAISE EXCEPTION 'Authentication and conversation are required' USING ERRCODE = '42501';
    END IF;

    IF p_nickname IS NOT NULL AND pg_catalog.char_length(pg_catalog.btrim(p_nickname)) > 40 THEN
        RAISE EXCEPTION 'Nickname must be 40 characters or fewer' USING ERRCODE = '22023';
    END IF;

    UPDATE public.conversation_members cm
    SET nickname = CASE
            WHEN p_nickname IS NULL THEN cm.nickname
            ELSE NULLIF(pg_catalog.btrim(p_nickname), '')
        END,
        typing_indicator_enabled = COALESCE(p_typing_indicator_enabled, cm.typing_indicator_enabled),
        auto_save_photos = COALESCE(p_auto_save_photos, cm.auto_save_photos)
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id = v_user_id
      AND cm.left_at IS NULL;

    GET DIAGNOSTICS v_updated = ROW_COUNT;
    RETURN v_updated = 1;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_update_member_preferences(uuid,text,boolean,boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_update_member_preferences(uuid,text,boolean,boolean) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_messaging_can_use_typing_channel(
    p_conversation_id uuid
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
    SELECT
        (SELECT auth.uid()) IS NOT NULL
        AND p_conversation_id IS NOT NULL
        AND EXISTS (
            SELECT 1
            FROM public.conversation_members cm
            JOIN public.profiles p ON p.id = cm.user_id
            JOIN public.conversations c ON c.id = cm.conversation_id
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = (SELECT auth.uid())
              AND cm.left_at IS NULL
              AND cm.typing_indicator_enabled = true
              AND p.account_status = 'active'
              AND c.conversation_type IN ('direct', 'group')
        );
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_can_use_typing_channel(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_can_use_typing_channel(uuid) TO authenticated, service_role;

DROP POLICY IF EXISTS nexo_rt_insert_typing ON realtime.messages;
CREATE POLICY nexo_rt_insert_typing ON realtime.messages
FOR INSERT TO authenticated
WITH CHECK (
    extension = 'broadcast'
    AND event = 'typing'
    AND (payload ->> 'user_id') = (SELECT auth.uid())::text
    AND private.nexo_mfa_access_allowed()
    AND CASE
        WHEN (SELECT realtime.topic()) ~ '^conversation:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
        THEN public.nexo_messaging_can_use_typing_channel(
            (pg_catalog.split_part((SELECT realtime.topic()), ':', 2))::uuid
        )
        ELSE false
    END
);

DROP POLICY IF EXISTS nexo_rt_select_conversation ON realtime.messages;
CREATE POLICY nexo_rt_select_conversation ON realtime.messages
FOR SELECT TO authenticated
USING (
    private.nexo_mfa_access_allowed()
    AND CASE
        WHEN (SELECT realtime.topic()) ~ '^conversation:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
        THEN
            (
                extension = 'broadcast'
                AND (
                    (event = 'typing' AND public.nexo_messaging_can_use_typing_channel(
                        (pg_catalog.split_part((SELECT realtime.topic()), ':', 2))::uuid
                    ))
                    OR
                    (event IS DISTINCT FROM 'typing' AND private.nexo_messaging_is_active_conversation_member(
                        (pg_catalog.split_part((SELECT realtime.topic()), ':', 2))::uuid
                    ))
                )
            )
            OR
            (
                extension = 'presence'
                AND private.nexo_messaging_is_active_conversation_member(
                    (pg_catalog.split_part((SELECT realtime.topic()), ':', 2))::uuid
                )
            )
        ELSE false
    END
);

CREATE OR REPLACE FUNCTION public.nexo_messaging_search_my_messages(
    p_search_query text,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    message_id uuid,
    conversation_id uuid,
    conversation_title text,
    message_body text,
    message_created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id uuid := (SELECT auth.uid());
    v_query text := pg_catalog.btrim(COALESCE(p_search_query, ''));
BEGIN
    IF v_user_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_user_id AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active authenticated profile required' USING ERRCODE = '42501';
    END IF;

    IF pg_catalog.length(v_query) < 2
       OR pg_catalog.length(v_query) > 200
       OR p_limit IS NULL OR p_limit < 1 OR p_limit > 100
       OR p_offset IS NULL OR p_offset < 0 OR p_offset > 10000 THEN
        RAISE EXCEPTION 'Invalid message search request' USING ERRCODE = '22023';
    END IF;

    RETURN QUERY
    SELECT m.id, m.conversation_id, c.title, m.body, m.created_at
    FROM public.messages m
    JOIN public.conversations c ON c.id = m.conversation_id
    JOIN public.conversation_members cm
      ON cm.conversation_id = m.conversation_id
     AND cm.user_id = v_user_id
     AND cm.left_at IS NULL
    WHERE m.body IS NOT NULL
      AND m.body <> ''
      AND m.deleted_at IS NULL
      AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now())
      AND m.body ILIKE '%' || v_query || '%'
      AND public.nexo_messaging_can_view_message(m.id)
    ORDER BY m.created_at DESC, m.id DESC
    LIMIT p_limit OFFSET p_offset;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_search_my_messages(text,integer,integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_search_my_messages(text,integer,integer) TO authenticated, service_role;
