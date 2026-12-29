-- NEXO Messenger group polls and time-limited location sharing.
-- Forward-only and idempotent. Existing message/realtime/security contracts remain authoritative.

DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM pg_constraint
    WHERE conrelid = 'public.messages'::regclass
      AND conname = 'messages_message_type_check'
  ) THEN
    ALTER TABLE public.messages DROP CONSTRAINT messages_message_type_check;
  END IF;

  ALTER TABLE public.messages
    ADD CONSTRAINT messages_message_type_check
    CHECK (
      message_type = ANY (
        ARRAY[
          'text','image','video','file','voice','audio','system',
          'post_share','call_event','poll','location'
        ]::text[]
      )
    );
END $$;

CREATE TABLE IF NOT EXISTS public.message_polls (
  message_id uuid PRIMARY KEY REFERENCES public.messages(id) ON DELETE CASCADE,
  question text NOT NULL CHECK (char_length(btrim(question)) BETWEEN 1 AND 300),
  allows_multiple boolean NOT NULL DEFAULT false,
  closes_at timestamptz,
  closed_at timestamptz,
  created_by uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT message_polls_close_order CHECK (
    closed_at IS NULL OR closes_at IS NULL OR closed_at >= closes_at
  )
);

CREATE TABLE IF NOT EXISTS public.message_poll_options (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  message_id uuid NOT NULL REFERENCES public.message_polls(message_id) ON DELETE CASCADE,
  option_index integer NOT NULL CHECK (option_index BETWEEN 0 AND 9),
  option_text text NOT NULL CHECK (char_length(btrim(option_text)) BETWEEN 1 AND 120),
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (message_id, option_index)
);

CREATE TABLE IF NOT EXISTS public.message_poll_votes (
  poll_message_id uuid NOT NULL REFERENCES public.message_polls(message_id) ON DELETE CASCADE,
  option_id uuid NOT NULL REFERENCES public.message_poll_options(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (poll_message_id, option_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_message_poll_options_message
  ON public.message_poll_options(message_id, option_index);

CREATE INDEX IF NOT EXISTS idx_message_poll_votes_user
  ON public.message_poll_votes(user_id, poll_message_id);

CREATE INDEX IF NOT EXISTS idx_message_poll_votes_option
  ON public.message_poll_votes(option_id);

ALTER TABLE public.message_polls ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_poll_options ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.message_poll_votes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS message_polls_select_member ON public.message_polls;
CREATE POLICY message_polls_select_member ON public.message_polls
FOR SELECT TO authenticated
USING (
  EXISTS (
    SELECT 1
    FROM public.messages m
    JOIN public.conversation_members cm
      ON cm.conversation_id = m.conversation_id
     AND cm.user_id = (SELECT auth.uid())
     AND cm.left_at IS NULL
     AND cm.deleted_at IS NULL
    WHERE m.id = message_polls.message_id
      AND m.deleted_at IS NULL
      AND (m.expires_at IS NULL OR m.expires_at > now())
      AND public.nexo_messaging_can_view_message(m.id)
  )
);

DROP POLICY IF EXISTS message_poll_options_select_member ON public.message_poll_options;
CREATE POLICY message_poll_options_select_member ON public.message_poll_options
FOR SELECT TO authenticated
USING (
  EXISTS (
    SELECT 1
    FROM public.message_polls p
    JOIN public.messages m ON m.id = p.message_id
    JOIN public.conversation_members cm
      ON cm.conversation_id = m.conversation_id
     AND cm.user_id = (SELECT auth.uid())
     AND cm.left_at IS NULL
    WHERE p.message_id = message_poll_options.message_id
      AND m.deleted_at IS NULL
      AND (m.expires_at IS NULL OR m.expires_at > now())
      AND public.nexo_messaging_can_view_message(m.id)
  )
);

DROP POLICY IF EXISTS message_poll_votes_select_member ON public.message_poll_votes;
CREATE POLICY message_poll_votes_select_member ON public.message_poll_votes
FOR SELECT TO authenticated
USING (
  EXISTS (
    SELECT 1
    FROM public.message_polls p
    JOIN public.messages m ON m.id = p.message_id
    JOIN public.conversation_members cm
      ON cm.conversation_id = m.conversation_id
     AND cm.user_id = (SELECT auth.uid())
     AND cm.left_at IS NULL
    WHERE p.message_id = message_poll_votes.poll_message_id
      AND m.deleted_at IS NULL
      AND (m.expires_at IS NULL OR m.expires_at > now())
      AND public.nexo_messaging_can_view_message(m.id)
  )
);

REVOKE ALL ON TABLE public.message_polls, public.message_poll_options, public.message_poll_votes FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.nexo_messaging_create_poll(
  p_conversation_id uuid,
  p_question text,
  p_options text[],
  p_allows_multiple boolean DEFAULT false,
  p_closes_at timestamptz DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_user_id uuid := (SELECT auth.uid());
  v_message_id uuid;
  v_question text := pg_catalog.btrim(COALESCE(p_question, ''));
  v_options text[];
  v_count integer;
  v_idx integer;
BEGIN
  IF v_user_id IS NULL OR p_conversation_id IS NULL THEN
    RAISE EXCEPTION 'Authentication and conversation are required' USING ERRCODE = '42501';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.profiles p
    WHERE p.id = v_user_id AND p.account_status = 'active'
  ) THEN
    RAISE EXCEPTION 'Active authenticated profile required' USING ERRCODE = '42501';
  END IF;

  IF NOT EXISTS (
    SELECT 1
    FROM public.conversations c
    JOIN public.conversation_members cm
      ON cm.conversation_id = c.id
     AND cm.user_id = v_user_id
     AND cm.left_at IS NULL
     AND cm.deleted_at IS NULL
    WHERE c.id = p_conversation_id
      AND c.conversation_type = 'group'
  ) THEN
    RAISE EXCEPTION 'Polls are available only in active group conversations' USING ERRCODE = '42501';
  END IF;

  IF pg_catalog.char_length(v_question) < 1 OR pg_catalog.char_length(v_question) > 300 THEN
    RAISE EXCEPTION 'Poll question must be 1 to 300 characters' USING ERRCODE = '22023';
  END IF;

  v_options := ARRAY(
    SELECT pg_catalog.btrim(x)
    FROM unnest(COALESCE(p_options, ARRAY[]::text[])) x
    WHERE pg_catalog.btrim(x) <> ''
  );
  v_count := COALESCE(pg_catalog.array_length(v_options, 1), 0);

  IF v_count < 2 OR v_count > 10 THEN
    RAISE EXCEPTION 'A poll needs 2 to 10 options' USING ERRCODE = '22023';
  END IF;

  IF EXISTS (
    SELECT 1 FROM unnest(v_options) x
    GROUP BY pg_catalog.lower(x)
    HAVING count(*) > 1
  ) THEN
    RAISE EXCEPTION 'Poll options must be unique' USING ERRCODE = '22023';
  END IF;

  IF p_closes_at IS NOT NULL AND p_closes_at <= now() THEN
    RAISE EXCEPTION 'Poll closing time must be in the future' USING ERRCODE = '22023';
  END IF;

  INSERT INTO public.messages(conversation_id, sender_id, message_type, body)
  VALUES (p_conversation_id, v_user_id, 'poll', v_question)
  RETURNING id INTO v_message_id;

  INSERT INTO public.message_polls(message_id, question, allows_multiple, closes_at, created_by)
  VALUES (v_message_id, v_question, COALESCE(p_allows_multiple, false), p_closes_at, v_user_id);

  FOR v_idx IN 1..v_count LOOP
    INSERT INTO public.message_poll_options(message_id, option_index, option_text)
    VALUES (v_message_id, v_idx - 1, v_options[v_idx]);
  END LOOP;

  RETURN v_message_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_create_poll(uuid,text,text[],boolean,timestamptz) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_create_poll(uuid,text,text[],boolean,timestamptz) TO authenticated, service_role;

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
SECURITY INVOKER
SET search_path = ''
AS $function$
  SELECT
    p.message_id,
    p.question,
    p.allows_multiple,
    p.closes_at,
    CASE WHEN p.closed_at IS NOT NULL OR (p.closes_at IS NOT NULL AND p.closes_at <= now())
      THEN COALESCE(p.closed_at, p.closes_at) ELSE NULL END,
    o.id,
    o.option_index,
    o.option_text,
    count(v.user_id)::bigint,
    bool_or(v.user_id = (SELECT auth.uid()))
  FROM public.message_polls p
  JOIN public.message_poll_options o ON o.message_id = p.message_id
  JOIN public.messages m ON m.id = p.message_id
  LEFT JOIN public.message_poll_votes v
    ON v.poll_message_id = p.message_id AND v.option_id = o.id
  WHERE p.message_id = p_message_id
    AND m.deleted_at IS NULL
    AND (m.expires_at IS NULL OR m.expires_at > now())
    AND public.nexo_messaging_can_view_message(m.id)
  GROUP BY p.message_id, p.question, p.allows_multiple, p.closes_at, p.closed_at,
           o.id, o.option_index, o.option_text
  ORDER BY o.option_index;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_poll(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_poll(uuid) TO authenticated, service_role;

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
BEGIN
  IF v_user_id IS NULL OR p_message_id IS NULL OR p_option_id IS NULL THEN
    RAISE EXCEPTION 'Authentication, poll and option are required' USING ERRCODE = '42501';
  END IF;

  SELECT p.allows_multiple, COALESCE(p.closed_at, CASE WHEN p.closes_at <= now() THEN p.closes_at ELSE NULL END),
         m.conversation_id
    INTO v_multiple, v_closed, v_conversation_id
  FROM public.message_polls p
  JOIN public.messages m ON m.id = p.message_id
  WHERE p.message_id = p_message_id;

  IF v_conversation_id IS NULL OR NOT public.nexo_messaging_can_view_message(p_message_id) THEN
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

REVOKE ALL ON FUNCTION public.nexo_messaging_vote_poll(uuid,uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_vote_poll(uuid,uuid) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION public.nexo_messaging_close_poll(
  p_message_id uuid
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_user_id uuid := (SELECT auth.uid());
  v_owner uuid;
  v_conversation_id uuid;
BEGIN
  SELECT p.created_by, m.conversation_id
    INTO v_owner, v_conversation_id
  FROM public.message_polls p
  JOIN public.messages m ON m.id = p.message_id
  WHERE p.message_id = p_message_id;

  IF v_conversation_id IS NULL THEN
    RAISE EXCEPTION 'Poll is unavailable' USING ERRCODE = '42501';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.conversation_members cm
    WHERE cm.conversation_id = v_conversation_id
      AND cm.user_id = v_user_id
      AND cm.left_at IS NULL
      AND cm.deleted_at IS NULL
  ) THEN
    RAISE EXCEPTION 'Conversation membership is required' USING ERRCODE = '42501';
  END IF;

  IF v_user_id <> v_owner AND NOT EXISTS (
    SELECT 1 FROM public.conversation_members cm
    WHERE cm.conversation_id = v_conversation_id
      AND cm.user_id = v_user_id
      AND cm.member_role IN ('admin','owner')
      AND cm.left_at IS NULL
      AND cm.deleted_at IS NULL
  ) THEN
    RAISE EXCEPTION 'Only the poll creator or group admin can close this poll' USING ERRCODE = '42501';
  END IF;

  UPDATE public.message_polls
  SET closed_at = COALESCE(closed_at, now())
  WHERE message_id = p_message_id;

  RETURN true;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_close_poll(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_close_poll(uuid) TO authenticated, service_role;

CREATE TABLE IF NOT EXISTS public.message_locations (
  message_id uuid PRIMARY KEY REFERENCES public.messages(id) ON DELETE CASCADE,
  latitude double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
  longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
  accuracy_meters double precision CHECK (accuracy_meters IS NULL OR (accuracy_meters >= 0 AND accuracy_meters <= 10000)),
  expires_at timestamptz NOT NULL,
  created_by uuid NOT NULL REFERENCES public.profiles(id) ON DELETE RESTRICT,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_message_locations_expires_at
  ON public.message_locations(expires_at);

ALTER TABLE public.message_locations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS message_locations_select_member ON public.message_locations;
CREATE POLICY message_locations_select_member ON public.message_locations
FOR SELECT TO authenticated
USING (
  expires_at > now()
  AND EXISTS (
    SELECT 1
    FROM public.messages m
    JOIN public.conversation_members cm
      ON cm.conversation_id = m.conversation_id
     AND cm.user_id = (SELECT auth.uid())
     AND cm.left_at IS NULL
     AND cm.deleted_at IS NULL
    WHERE m.id = message_locations.message_id
      AND m.deleted_at IS NULL
      AND public.nexo_messaging_can_view_message(m.id)
  )
);

REVOKE ALL ON TABLE public.message_locations FROM anon, authenticated;

CREATE OR REPLACE FUNCTION public.nexo_messaging_send_location(
  p_conversation_id uuid,
  p_latitude double precision,
  p_longitude double precision,
  p_accuracy_meters double precision DEFAULT NULL,
  p_ttl_seconds integer DEFAULT 3600
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_user_id uuid := (SELECT auth.uid());
  v_message_id uuid;
  v_ttl integer := COALESCE(p_ttl_seconds, 3600);
BEGIN
  IF v_user_id IS NULL OR p_conversation_id IS NULL THEN
    RAISE EXCEPTION 'Authentication and conversation are required' USING ERRCODE = '42501';
  END IF;

  IF p_latitude IS NULL OR p_longitude IS NULL
     OR p_latitude NOT BETWEEN -90 AND 90
     OR p_longitude NOT BETWEEN -180 AND 180 THEN
    RAISE EXCEPTION 'Invalid location coordinates' USING ERRCODE = '22023';
  END IF;

  IF v_ttl < 300 OR v_ttl > 86400 THEN
    RAISE EXCEPTION 'Location sharing must expire between 5 minutes and 24 hours' USING ERRCODE = '22023';
  END IF;

  IF p_accuracy_meters IS NOT NULL AND (p_accuracy_meters < 0 OR p_accuracy_meters > 10000) THEN
    RAISE EXCEPTION 'Invalid location accuracy' USING ERRCODE = '22023';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.conversation_members cm
    JOIN public.conversations c ON c.id = cm.conversation_id
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id = v_user_id
      AND cm.left_at IS NULL
      AND cm.deleted_at IS NULL
      AND c.conversation_type IN ('direct','group')
  ) THEN
    RAISE EXCEPTION 'Active conversation membership is required' USING ERRCODE = '42501';
  END IF;

  INSERT INTO public.messages(conversation_id, sender_id, message_type, body, expires_at)
  VALUES (p_conversation_id, v_user_id, 'location', 'Location shared', now() + make_interval(secs => v_ttl))
  RETURNING id INTO v_message_id;

  INSERT INTO public.message_locations(
    message_id, latitude, longitude, accuracy_meters, expires_at, created_by
  )
  VALUES (
    v_message_id, p_latitude, p_longitude, p_accuracy_meters,
    now() + make_interval(secs => v_ttl), v_user_id
  );

  RETURN v_message_id;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_send_location(uuid,double precision,double precision,integer,integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_send_location(uuid,double precision,double precision,double precision,integer) TO authenticated, service_role;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'message_polls'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.message_polls;
    END IF;
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'message_poll_options'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.message_poll_options;
    END IF;
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime' AND schemaname = 'public' AND tablename = 'message_poll_votes'
    ) THEN
      ALTER PUBLICATION supabase_realtime ADD TABLE public.message_poll_votes;
    END IF;
  END IF;
END $$;
