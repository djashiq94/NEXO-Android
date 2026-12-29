-- Secure poll state invalidation broadcasts.
-- Never publish vote rows or voter identities; clients receive only a message id.
-- Private topic authorization is enforced by realtime.nexo_rt_select_conversation.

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
BEGIN
  v_row := CASE WHEN TG_OP = 'DELETE' THEN to_jsonb(OLD) ELSE to_jsonb(NEW) END;
  v_message_id := (v_row ->> CASE
    WHEN TG_TABLE_NAME = 'message_poll_votes' THEN 'poll_message_id'
    ELSE 'message_id'
  END)::uuid;

  SELECT m.conversation_id
    INTO v_conversation_id
  FROM public.messages m
  WHERE m.id = v_message_id
    AND m.deleted_at IS NULL;

  IF v_conversation_id IS NOT NULL THEN
    PERFORM realtime.send(
      jsonb_build_object('message_id', v_message_id, 'kind', 'poll_changed'),
      'messenger_poll_changed',
      'conversation:' || v_conversation_id::text,
      true
    );
  END IF;

  IF TG_OP = 'DELETE' THEN
    RETURN OLD;
  END IF;
  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION private.nexo_broadcast_messenger_poll_change() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER nexo_messenger_poll_state_broadcast
AFTER UPDATE OF closed_at ON public.message_polls
FOR EACH ROW
EXECUTE FUNCTION private.nexo_broadcast_messenger_poll_change();

CREATE TRIGGER nexo_messenger_poll_vote_broadcast
AFTER INSERT OR UPDATE OR DELETE ON public.message_poll_votes
FOR EACH ROW
EXECUTE FUNCTION private.nexo_broadcast_messenger_poll_change();
