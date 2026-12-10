-- NEXO message requests foundation.
CREATE TABLE IF NOT EXISTS public.message_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id uuid NOT NULL UNIQUE REFERENCES public.conversations(id) ON DELETE CASCADE,
    requester_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    recipient_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'accepted', 'declined')),
    created_at timestamptz NOT NULL DEFAULT now(),
    responded_at timestamptz,
    CONSTRAINT message_requests_distinct_users CHECK (requester_id <> recipient_id)
);
ALTER TABLE public.message_requests ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.message_requests FROM PUBLIC, anon, authenticated;
CREATE INDEX IF NOT EXISTS message_requests_recipient_status_created_idx ON public.message_requests (recipient_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS message_requests_requester_status_created_idx ON public.message_requests (requester_id, status, created_at DESC);

CREATE OR REPLACE FUNCTION public.nexo_messaging_start_direct_conversation(p_recipient_id uuid)
RETURNS uuid LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_id uuid;
    v_privacy text;
    v_is_blocked boolean;
    v_are_friends boolean;
BEGIN
    IF v_sender_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_recipient_id IS NULL OR p_recipient_id = v_sender_id THEN RAISE EXCEPTION 'Invalid recipient' USING ERRCODE = '22023'; END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_sender_id AND p.account_status = 'active')
       OR NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = p_recipient_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;
    SELECT EXISTS (
        SELECT 1 FROM public.user_blocks ub
        WHERE (ub.blocker_id = v_sender_id AND ub.blocked_id = p_recipient_id)
           OR (ub.blocker_id = p_recipient_id AND ub.blocked_id = v_sender_id)
    ) INTO v_is_blocked;
    IF v_is_blocked THEN RAISE EXCEPTION 'This conversation is unavailable' USING ERRCODE = '42501'; END IF;

    IF public.nexo_messaging_can_send_private_message(v_sender_id, p_recipient_id) THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    END IF;

    SELECT COALESCE((SELECT s.allow_messages_from FROM public.message_privacy_settings s WHERE s.user_id = p_recipient_id), 'friends_only')
    INTO v_privacy;
    IF v_privacy = 'nobody' OR v_privacy NOT IN ('everyone', 'friends_only') THEN
        RAISE EXCEPTION 'This member is not accepting message requests' USING ERRCODE = '42501';
    END IF;
    v_are_friends := public.nexo_are_friends(v_sender_id, p_recipient_id);
    IF v_privacy = 'everyone' OR v_are_friends THEN
        RETURN public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    END IF;

    v_conversation_id := public.nexo_messaging_get_or_create_direct_conversation(v_sender_id, p_recipient_id);
    INSERT INTO public.message_requests (conversation_id, requester_id, recipient_id, status)
    VALUES (v_conversation_id, v_sender_id, p_recipient_id, 'pending')
    ON CONFLICT (conversation_id) DO NOTHING;
    RETURN v_conversation_id;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_get_my_message_requests()
RETURNS TABLE (request_id uuid, conversation_id uuid, requester_id uuid, recipient_id uuid, status text, created_at timestamptz, responded_at timestamptz, direction text)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
BEGIN
    IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    RETURN QUERY
    SELECT mr.id, mr.conversation_id, mr.requester_id, mr.recipient_id, mr.status, mr.created_at, mr.responded_at,
           CASE WHEN mr.recipient_id = auth.uid() THEN 'incoming' ELSE 'outgoing' END
    FROM public.message_requests mr
    WHERE mr.requester_id = auth.uid() OR mr.recipient_id = auth.uid()
    ORDER BY mr.created_at DESC LIMIT 200;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_respond_to_message_request(p_request_id uuid, p_accept boolean)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_recipient_id uuid := auth.uid(); v_status text;
BEGIN
    IF v_recipient_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_request_id IS NULL OR p_accept IS NULL THEN RAISE EXCEPTION 'Invalid request response' USING ERRCODE = '22023'; END IF;
    SELECT mr.status INTO v_status FROM public.message_requests mr
    WHERE mr.id = p_request_id AND mr.recipient_id = v_recipient_id FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Message request not found' USING ERRCODE = '42501'; END IF;
    IF v_status <> 'pending' THEN RAISE EXCEPTION 'Message request has already been answered' USING ERRCODE = '22023'; END IF;
    UPDATE public.message_requests
    SET status = CASE WHEN p_accept THEN 'accepted' ELSE 'declined' END, responded_at = now()
    WHERE id = p_request_id;
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_guard_pending_message_request()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_conversation_type text; v_request_status text;
BEGIN
    IF NEW.sender_id IS NULL OR NEW.conversation_id IS NULL THEN RETURN NEW; END IF;
    SELECT c.conversation_type INTO v_conversation_type FROM public.conversations c WHERE c.id = NEW.conversation_id;
    IF v_conversation_type IS DISTINCT FROM 'direct' THEN RETURN NEW; END IF;
    SELECT mr.status INTO v_request_status FROM public.message_requests mr WHERE mr.conversation_id = NEW.conversation_id;
    IF v_request_status = 'pending' THEN
        RAISE EXCEPTION 'Message request must be accepted before messaging' USING ERRCODE = '42501';
    ELSIF v_request_status = 'declined' THEN
        RAISE EXCEPTION 'This message request was declined' USING ERRCODE = '42501';
    END IF;
    RETURN NEW;
END;
$function$;
DROP TRIGGER IF EXISTS nexo_guard_pending_message_request ON public.messages;
CREATE TRIGGER nexo_guard_pending_message_request BEFORE INSERT ON public.messages
FOR EACH ROW EXECUTE FUNCTION public.nexo_guard_pending_message_request();

REVOKE ALL ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_start_direct_conversation(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_get_my_message_requests() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_my_message_requests() TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_respond_to_message_request(uuid, boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_respond_to_message_request(uuid, boolean) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_guard_pending_message_request() FROM PUBLIC, anon, authenticated;
