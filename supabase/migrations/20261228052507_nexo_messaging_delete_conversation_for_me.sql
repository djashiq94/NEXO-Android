-- Per-member conversation deletion. Other participants and shared messages remain untouched.
CREATE OR REPLACE FUNCTION public.nexo_messaging_get_my_conversation_memberships(
    p_archived boolean DEFAULT false,
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id uuid,
    conversation_id uuid,
    user_id uuid,
    member_role text,
    joined_at timestamptz,
    last_read_at timestamptz,
    archived_at timestamptz,
    left_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
    v_user_id uuid := (SELECT auth.uid());
BEGIN
    IF v_user_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_user_id AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active authenticated profile required' USING ERRCODE = '42501';
    END IF;
    IF p_limit IS NULL OR p_limit < 1 OR p_limit > 100
       OR p_offset IS NULL OR p_offset < 0 OR p_offset > 100000 THEN
        RAISE EXCEPTION 'Invalid inbox page request' USING ERRCODE = '22023';
    END IF;

    RETURN QUERY
    SELECT cm.id, cm.conversation_id, cm.user_id, cm.member_role,
           cm.joined_at, cm.last_read_at, cm.archived_at, cm.left_at
    FROM public.conversation_members cm
    WHERE cm.user_id = v_user_id
      AND cm.left_at IS NULL
      AND cm.deleted_at IS NULL
      AND (
          (COALESCE(p_archived, false) AND cm.archived_at IS NOT NULL)
          OR (NOT COALESCE(p_archived, false) AND cm.archived_at IS NULL)
      )
    ORDER BY COALESCE(
        (
            SELECT max(m.created_at)
            FROM public.messages m
            WHERE m.conversation_id = cm.conversation_id
              AND m.deleted_at IS NULL
              AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now())
        ),
        cm.joined_at
    ) DESC, cm.conversation_id DESC
    LIMIT p_limit OFFSET p_offset;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_delete_conversation_for_me(
    p_conversation_id uuid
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

    UPDATE public.conversation_members cm
    SET deleted_at = pg_catalog.now(),
        archived_at = NULL
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id = v_user_id
      AND cm.left_at IS NULL
      AND cm.deleted_at IS NULL;

    GET DIAGNOSTICS v_updated = ROW_COUNT;
    RETURN v_updated = 1;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) TO authenticated, service_role;
REVOKE ALL ON FUNCTION public.nexo_messaging_delete_conversation_for_me(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_delete_conversation_for_me(uuid) TO authenticated, service_role;
