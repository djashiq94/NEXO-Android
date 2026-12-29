-- NEXO Messenger poll/location block-boundary hardening.
-- Forward-only: preserve existing poll/location contracts while denying access
-- when the caller is blocked by, or has blocked, the message/location creator.

CREATE OR REPLACE FUNCTION public.nexo_messaging_get_poll(
  p_message_id uuid
)
RETURNS TABLE (
  message_id uuid,
  question text,
  allows_multiple boolean,
  closes_at timestamptz,
  closed_at timestamptz,
  option_id uuid,
  option_index integer,
  option_text text,
  vote_count bigint,
  viewer_voted boolean
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT
    p.message_id,
    p.question,
    p.allows_multiple,
    p.closes_at,
    CASE
      WHEN p.closed_at IS NOT NULL OR (p.closes_at IS NOT NULL AND p.closes_at <= pg_catalog.now())
      THEN COALESCE(p.closed_at, p.closes_at)
      ELSE NULL
    END,
    o.id,
    o.option_index,
    o.option_text,
    count(v.user_id)::bigint,
    COALESCE(bool_or(v.user_id = (SELECT auth.uid())), false)
  FROM public.message_polls p
  JOIN public.message_poll_options o ON o.message_id = p.message_id
  JOIN public.messages m ON m.id = p.message_id
  LEFT JOIN public.message_poll_votes v
    ON v.poll_message_id = p.message_id AND v.option_id = o.id
  WHERE p.message_id = p_message_id
    AND (SELECT auth.uid()) IS NOT NULL
    AND m.deleted_at IS NULL
    AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now())
    AND public.nexo_messaging_can_view_message(m.id)
    AND NOT EXISTS (
      SELECT 1
      FROM public.user_blocks ub
      WHERE (ub.blocker_id = (SELECT auth.uid()) AND ub.blocked_id = m.sender_id)
         OR (ub.blocker_id = m.sender_id AND ub.blocked_id = (SELECT auth.uid()))
    )
  GROUP BY p.message_id, p.question, p.allows_multiple, p.closes_at, p.closed_at,
           o.id, o.option_index, o.option_text
  ORDER BY o.option_index;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_vote_poll(
  p_message_id uuid,
  p_option_id uuid
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_user_id uuid := (SELECT auth.uid());
  v_multiple boolean;
  v_closed timestamptz;
  v_conversation_id uuid;
  v_sender_id uuid;
BEGIN
  IF v_user_id IS NULL OR p_message_id IS NULL OR p_option_id IS NULL THEN
    RAISE EXCEPTION 'Authentication, poll and option are required' USING ERRCODE = '42501';
  END IF;

  SELECT p.allows_multiple,
         COALESCE(p.closed_at, CASE WHEN p.closes_at <= pg_catalog.now() THEN p.closes_at ELSE NULL END),
         m.conversation_id,
         m.sender_id
    INTO v_multiple, v_closed, v_conversation_id, v_sender_id
  FROM public.message_polls p
  JOIN public.messages m ON m.id = p.message_id
  WHERE p.message_id = p_message_id;

  IF v_conversation_id IS NULL OR NOT public.nexo_messaging_can_view_message(p_message_id) THEN
    RAISE EXCEPTION 'Poll is unavailable' USING ERRCODE = '42501';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM public.user_blocks ub
    WHERE (ub.blocker_id = v_user_id AND ub.blocked_id = v_sender_id)
       OR (ub.blocker_id = v_sender_id AND ub.blocked_id = v_user_id)
  ) THEN
    RAISE EXCEPTION 'Poll is unavailable' USING ERRCODE = '42501';
  END IF;

  IF v_closed IS NOT NULL THEN
    RAISE EXCEPTION 'Poll is closed' USING ERRCODE = '22023';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.message_poll_options o
    WHERE o.id = p_option_id AND o.message_id = p_message_id
  ) THEN
    RAISE EXCEPTION 'Poll option is invalid' USING ERRCODE = '22023';
  END IF;

  IF NOT v_multiple THEN
    DELETE FROM public.message_poll_votes
    WHERE poll_message_id = p_message_id AND user_id = v_user_id;
  END IF;

  INSERT INTO public.message_poll_votes(poll_message_id, option_id, user_id)
  VALUES (p_message_id, p_option_id, v_user_id)
  ON CONFLICT (poll_message_id, option_id, user_id) DO NOTHING;

  RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_get_location(
  p_message_id uuid
)
RETURNS TABLE (
  message_id uuid,
  latitude double precision,
  longitude double precision,
  accuracy_meters double precision,
  expires_at timestamptz,
  created_by uuid,
  created_at timestamptz
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT
    ml.message_id,
    ml.latitude,
    ml.longitude,
    ml.accuracy_meters,
    ml.expires_at,
    ml.created_by,
    ml.created_at
  FROM public.message_locations ml
  JOIN public.messages m ON m.id = ml.message_id
  WHERE ml.message_id = p_message_id
    AND (SELECT auth.uid()) IS NOT NULL
    AND ml.expires_at > pg_catalog.now()
    AND m.deleted_at IS NULL
    AND public.nexo_messaging_can_view_message(m.id)
    AND NOT EXISTS (
      SELECT 1
      FROM public.user_blocks ub
      WHERE (ub.blocker_id = (SELECT auth.uid()) AND ub.blocked_id = m.sender_id)
         OR (ub.blocker_id = m.sender_id AND ub.blocked_id = (SELECT auth.uid()))
    );
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_poll(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_poll(uuid) TO authenticated, service_role;

REVOKE ALL ON FUNCTION public.nexo_messaging_vote_poll(uuid,uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_vote_poll(uuid,uuid) TO authenticated, service_role;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_location(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_location(uuid) TO authenticated, service_role;
