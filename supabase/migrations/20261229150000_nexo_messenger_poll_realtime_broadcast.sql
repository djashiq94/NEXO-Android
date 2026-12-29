-- Secure Messenger poll and location state invalidation broadcasts.
-- Payloads contain only a message id and a coarse event kind; never vote rows,
-- voter identities, or location coordinates.
-- Private topic access is limited to active conversation members with MFA access.

CREATE OR REPLACE FUNCTION private.nexo_broadcast_messenger_poll_change()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_row jsonb;
  v_message_id uuid;
  v_conversation_id uuid;
  v_event text;
  v_kind text;
BEGIN
  v_row := CASE WHEN TG_OP = 'DELETE' THEN to_jsonb(OLD) ELSE to_jsonb(NEW) END;
  v_message_id := (v_row ->> CASE
    WHEN TG_TABLE_NAME = 'message_poll_votes' THEN 'poll_message_id'
    ELSE 'message_id'
  END)::uuid;

  v_event := CASE
    WHEN TG_TABLE_NAME = 'message_locations' THEN 'messenger_location_changed'
    ELSE 'messenger_poll_changed'
  END;
  v_kind := CASE
    WHEN TG_TABLE_NAME = 'message_locations' THEN 'location_changed'
    ELSE 'poll_changed'
  END;

  SELECT m.conversation_id
    INTO v_conversation_id
  FROM public.messages m
  WHERE m.id = v_message_id
    AND m.deleted_at IS NULL;

  IF v_conversation_id IS NOT NULL THEN
    PERFORM realtime.send(
      jsonb_build_object('message_id', v_message_id, 'kind', v_kind),
      v_event,
      'conversation-poll:' || v_conversation_id::text,
      true
    );
  END IF;

  IF TG_OP = 'DELETE' THEN
    RETURN OLD;
  END IF;
  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION private.nexo_broadcast_messenger_poll_change()
FROM PUBLIC, anon, authenticated;

-- A separate private topic avoids colliding with the existing typing channel.
DROP POLICY IF EXISTS nexo_rt_select_conversation_poll ON realtime.messages;
CREATE POLICY nexo_rt_select_conversation_poll
ON realtime.messages
FOR SELECT
TO authenticated
USING (
  extension = 'broadcast'
  AND event IN ('messenger_poll_changed', 'messenger_location_changed')
  AND private.nexo_mfa_access_allowed()
  AND (SELECT realtime.topic()) ~
    '^conversation-poll:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
  AND private.nexo_messaging_is_active_conversation_member(
    CAST(split_part((SELECT realtime.topic()), ':', 2) AS uuid)
  )
);

DROP TRIGGER IF EXISTS nexo_messenger_poll_state_broadcast ON public.message_polls;
CREATE TRIGGER nexo_messenger_poll_state_broadcast
AFTER UPDATE OF closed_at ON public.message_polls
FOR EACH ROW
EXECUTE FUNCTION private.nexo_broadcast_messenger_poll_change();

DROP TRIGGER IF EXISTS nexo_messenger_poll_vote_broadcast ON public.message_poll_votes;
CREATE TRIGGER nexo_messenger_poll_vote_broadcast
AFTER INSERT OR UPDATE OR DELETE ON public.message_poll_votes
FOR EACH ROW
EXECUTE FUNCTION private.nexo_broadcast_messenger_poll_change();

DROP TRIGGER IF EXISTS nexo_messenger_location_broadcast ON public.message_locations;
CREATE TRIGGER nexo_messenger_location_broadcast
AFTER INSERT OR UPDATE OR DELETE ON public.message_locations
FOR EACH ROW
EXECUTE FUNCTION private.nexo_broadcast_messenger_poll_change();
