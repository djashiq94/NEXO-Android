ALTER TABLE public.conversations
  ADD COLUMN IF NOT EXISTS disappearing_timer_seconds integer NOT NULL DEFAULT 0;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'conversations_disappearing_timer_seconds_check'
      AND conrelid = 'public.conversations'::regclass
  ) THEN
    ALTER TABLE public.conversations
      ADD CONSTRAINT conversations_disappearing_timer_seconds_check
      CHECK (disappearing_timer_seconds IN (0, 86400, 604800, 7776000));
  END IF;
END
$$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_set_disappearing_timer(
  p_conversation_id uuid,
  p_timer_seconds integer
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_user_id uuid := auth.uid();
  v_conversation_type text;
  v_member_role text;
BEGIN
  IF v_user_id IS NULL THEN
    RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
  END IF;

  IF p_conversation_id IS NULL
     OR p_timer_seconds IS NULL
     OR p_timer_seconds NOT IN (0, 86400, 604800, 7776000) THEN
    RAISE EXCEPTION 'Invalid disappearing-message timer'
      USING ERRCODE = '22023';
  END IF;

  IF NOT EXISTS (
    SELECT 1
    FROM public.profiles p
    WHERE p.id = v_user_id
      AND p.account_status = 'active'
  ) THEN
    RAISE EXCEPTION 'Active profile required' USING ERRCODE = '42501';
  END IF;

  SELECT c.conversation_type
  INTO v_conversation_type
  FROM public.conversations c
  WHERE c.id = p_conversation_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Conversation unavailable' USING ERRCODE = '42501';
  END IF;

  SELECT cm.member_role
  INTO v_member_role
  FROM public.conversation_members cm
  WHERE cm.conversation_id = p_conversation_id
    AND cm.user_id = v_user_id
    AND cm.left_at IS NULL;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Active conversation membership required'
      USING ERRCODE = '42501';
  END IF;

  IF v_conversation_type = 'group' AND v_member_role <> 'admin' THEN
    RAISE EXCEPTION 'Only group admins can change this timer'
      USING ERRCODE = '42501';
  END IF;

  IF v_conversation_type NOT IN ('direct', 'group') THEN
    RAISE EXCEPTION 'Unsupported conversation type'
      USING ERRCODE = '22023';
  END IF;

  IF v_conversation_type = 'direct'
     AND (
       SELECT count(*)
       FROM public.conversation_members cm
       WHERE cm.conversation_id = p_conversation_id
         AND cm.left_at IS NULL
     ) <> 2 THEN
    RAISE EXCEPTION 'Invalid direct conversation membership'
      USING ERRCODE = '42501';
  END IF;

  UPDATE public.conversations
  SET disappearing_timer_seconds = p_timer_seconds,
      updated_at = pg_catalog.now()
  WHERE id = p_conversation_id;

  RETURN true;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_set_disappearing_timer(uuid, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_set_disappearing_timer(uuid, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_messaging_mark_read(p_message_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_user_id uuid := auth.uid();
  v_sender_id uuid;
  v_conversation_id uuid;
  v_timer_seconds integer := 0;
  v_now timestamptz := pg_catalog.now();
BEGIN
  IF v_user_id IS NULL THEN
    RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
  END IF;

  IF p_message_id IS NULL THEN
    RAISE EXCEPTION 'Message ID is required';
  END IF;

  IF NOT EXISTS (
    SELECT 1
    FROM public.profiles p
    WHERE p.id = v_user_id
      AND p.account_status = 'active'
  ) THEN
    RAISE EXCEPTION 'Active profile required' USING ERRCODE = '42501';
  END IF;

  IF NOT public.nexo_messaging_can_view_message(p_message_id) THEN
    RAISE EXCEPTION 'Message is unavailable' USING ERRCODE = '42501';
  END IF;

  SELECT m.sender_id, m.conversation_id
  INTO v_sender_id, v_conversation_id
  FROM public.messages m
  WHERE m.id = p_message_id;

  IF v_sender_id IS NULL OR v_sender_id = v_user_id THEN
    RAISE EXCEPTION 'Only recipients can mark messages read'
      USING ERRCODE = '42501';
  END IF;

  SELECT c.disappearing_timer_seconds
  INTO v_timer_seconds
  FROM public.conversations c
  WHERE c.id = v_conversation_id;

  IF COALESCE(v_timer_seconds, 0) > 0
     AND NOT EXISTS (
       SELECT 1
       FROM public.message_receipts mr
       WHERE mr.message_id = p_message_id
         AND mr.read_at IS NOT NULL
     ) THEN
    UPDATE public.messages
    SET expires_at = v_now + pg_catalog.make_interval(secs => v_timer_seconds)
    WHERE id = p_message_id
      AND expires_at IS NULL;
  END IF;

  INSERT INTO public.message_receipts (
    message_id, user_id, delivered_at, read_at
  )
  VALUES (p_message_id, v_user_id, v_now, v_now)
  ON CONFLICT (message_id, user_id)
  DO UPDATE SET
    delivered_at = COALESCE(public.message_receipts.delivered_at, EXCLUDED.delivered_at),
    read_at = COALESCE(public.message_receipts.read_at, EXCLUDED.read_at);

  RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_mark_conversation_read(p_conversation_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
  v_user_id uuid := auth.uid();
  v_now timestamptz := pg_catalog.now();
  v_timer_seconds integer := 0;
BEGIN
  IF v_user_id IS NULL THEN
    RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
  END IF;

  IF p_conversation_id IS NULL THEN
    RAISE EXCEPTION 'Conversation ID is required';
  END IF;

  IF NOT EXISTS (
    SELECT 1
    FROM public.profiles p
    WHERE p.id = v_user_id
      AND p.account_status = 'active'
  ) THEN
    RAISE EXCEPTION 'Active profile required' USING ERRCODE = '42501';
  END IF;

  IF NOT EXISTS (
    SELECT 1
    FROM public.conversation_members cm
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id = v_user_id
      AND cm.left_at IS NULL
  ) THEN
    RAISE EXCEPTION 'Active conversation membership required'
      USING ERRCODE = '42501';
  END IF;

  SELECT c.disappearing_timer_seconds
  INTO v_timer_seconds
  FROM public.conversations c
  WHERE c.id = p_conversation_id;

  IF COALESCE(v_timer_seconds, 0) > 0 THEN
    UPDATE public.messages m
    SET expires_at = v_now + pg_catalog.make_interval(secs => v_timer_seconds)
    WHERE m.conversation_id = p_conversation_id
      AND m.sender_id IS DISTINCT FROM v_user_id
      AND m.expires_at IS NULL
      AND public.nexo_messaging_can_view_message(m.id)
      AND NOT EXISTS (
        SELECT 1
        FROM public.message_receipts mr
        WHERE mr.message_id = m.id
          AND mr.read_at IS NOT NULL
      );
  END IF;

  INSERT INTO public.message_receipts (
    message_id, user_id, delivered_at, read_at
  )
  SELECT
    m.id, v_user_id, v_now, v_now
  FROM public.messages m
  WHERE m.conversation_id = p_conversation_id
    AND m.sender_id IS DISTINCT FROM v_user_id
    AND public.nexo_messaging_can_view_message(m.id)
  ON CONFLICT (message_id, user_id)
  DO UPDATE SET
    delivered_at = COALESCE(public.message_receipts.delivered_at, EXCLUDED.delivered_at),
    read_at = COALESCE(public.message_receipts.read_at, EXCLUDED.read_at);

  UPDATE public.conversation_members
  SET last_read_at = v_now
  WHERE conversation_id = p_conversation_id
    AND user_id = v_user_id
    AND left_at IS NULL;

  RETURN true;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_mark_read(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_mark_read(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_mark_conversation_read(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_mark_conversation_read(uuid) TO authenticated;
