-- Source record of the already-applied destination migration 20261229090317.
-- Do not edit the live migration ledger. This file preserves the forward-only
-- poll/location read-RPC hardening in repository history.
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
  GROUP BY p.message_id, p.question, p.allows_multiple, p.closes_at, p.closed_at,
           o.id, o.option_index, o.option_text
  ORDER BY o.option_index;
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_poll(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_poll(uuid) TO authenticated, service_role;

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
    AND public.nexo_messaging_can_view_message(m.id);
$function$;

REVOKE ALL ON FUNCTION public.nexo_messaging_get_location(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_location(uuid) TO authenticated, service_role;
