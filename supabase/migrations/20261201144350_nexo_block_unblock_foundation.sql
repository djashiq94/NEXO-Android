-- Block/unblock foundation for NEXO.
CREATE TABLE IF NOT EXISTS public.user_blocks (
    blocker_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    blocked_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT pg_catalog.now(),
    CONSTRAINT user_blocks_pkey PRIMARY KEY (blocker_id, blocked_id),
    CONSTRAINT user_blocks_no_self CHECK (blocker_id <> blocked_id)
);
ALTER TABLE public.user_blocks ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.user_blocks FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.nexo_block_user(p_blocked_user_id uuid)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_blocked_user_id IS NULL OR p_blocked_user_id = v_user_id THEN RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023'; END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = v_user_id AND account_status = 'active')
       OR NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = p_blocked_user_id AND account_status = 'active') THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;
    PERFORM pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext(LEAST(v_user_id::text, p_blocked_user_id::text)), pg_catalog.hashtext(GREATEST(v_user_id::text, p_blocked_user_id::text)));
    INSERT INTO public.user_blocks (blocker_id, blocked_id) VALUES (v_user_id, p_blocked_user_id) ON CONFLICT (blocker_id, blocked_id) DO NOTHING;
    DELETE FROM public.friendships WHERE user_one_id = LEAST(v_user_id, p_blocked_user_id) AND user_two_id = GREATEST(v_user_id, p_blocked_user_id);
    DELETE FROM public.friend_requests WHERE status = 'pending' AND ((sender_id = v_user_id AND receiver_id = p_blocked_user_id) OR (sender_id = p_blocked_user_id AND receiver_id = v_user_id));
    DELETE FROM public.user_follows WHERE (follower_id = v_user_id AND following_id = p_blocked_user_id) OR (follower_id = p_blocked_user_id AND following_id = v_user_id);
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_unblock_user(p_blocked_user_id uuid)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_blocked_user_id IS NULL OR p_blocked_user_id = v_user_id THEN RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023'; END IF;
    DELETE FROM public.user_blocks WHERE blocker_id = v_user_id AND blocked_id = p_blocked_user_id;
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_is_user_blocked_by_me(p_other_user_id uuid)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
    SELECT auth.uid() IS NOT NULL AND p_other_user_id IS NOT NULL AND p_other_user_id <> auth.uid()
       AND EXISTS (SELECT 1 FROM public.user_blocks ub WHERE ub.blocker_id = auth.uid() AND ub.blocked_id = p_other_user_id);
$function$;

CREATE OR REPLACE FUNCTION public.nexo_get_blocked_users()
RETURNS TABLE (blocked_user_id uuid, username text, first_name text, last_name text, profile_photo_url text, blocked_at timestamptz)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
    SELECT p.id, p.username::text, p.first_name::text, p.last_name::text, p.profile_photo_url, ub.created_at
    FROM public.user_blocks ub JOIN public.profiles p ON p.id = ub.blocked_id
    WHERE ub.blocker_id = auth.uid() ORDER BY ub.created_at DESC;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_can_send_private_message(p_sender_id uuid, p_recipient_id uuid)
RETURNS boolean LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_allow_messages_from text;
BEGIN
    IF auth.uid() IS NULL OR p_sender_id IS DISTINCT FROM auth.uid() OR p_recipient_id IS NULL OR p_sender_id = p_recipient_id THEN RETURN FALSE; END IF;
    IF EXISTS (SELECT 1 FROM public.user_blocks ub WHERE (ub.blocker_id = p_sender_id AND ub.blocked_id = p_recipient_id) OR (ub.blocker_id = p_recipient_id AND ub.blocked_id = p_sender_id)) THEN RETURN FALSE; END IF;
    SELECT COALESCE((SELECT s.allow_messages_from FROM public.message_privacy_settings s WHERE s.user_id = p_recipient_id), 'friends_only') INTO v_allow_messages_from;
    IF v_allow_messages_from = 'everyone' THEN RETURN TRUE;
    ELSIF v_allow_messages_from = 'friends_only' THEN RETURN public.nexo_are_friends(p_sender_id, p_recipient_id);
    ELSE RETURN FALSE;
    END IF;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_is_active_conversation_member(p_conversation_id uuid)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
    SELECT auth.uid() IS NOT NULL AND p_conversation_id IS NOT NULL
       AND EXISTS (SELECT 1 FROM public.conversation_members cm WHERE cm.conversation_id = p_conversation_id AND cm.user_id = auth.uid() AND cm.left_at IS NULL)
       AND NOT EXISTS (
           SELECT 1 FROM public.conversations c
           JOIN public.conversation_members mine ON mine.conversation_id = c.id AND mine.user_id = auth.uid() AND mine.left_at IS NULL
           JOIN public.conversation_members other_member ON other_member.conversation_id = c.id AND other_member.user_id <> auth.uid() AND other_member.left_at IS NULL
           JOIN public.user_blocks ub ON (ub.blocker_id = auth.uid() AND ub.blocked_id = other_member.user_id) OR (ub.blocker_id = other_member.user_id AND ub.blocked_id = auth.uid())
           WHERE c.id = p_conversation_id AND c.conversation_type = 'direct'
       );
$function$;

CREATE OR REPLACE FUNCTION public.nexo_messaging_can_view_message(p_message_id uuid)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
    SELECT auth.uid() IS NOT NULL AND p_message_id IS NOT NULL
       AND EXISTS (
           SELECT 1 FROM public.messages m
           JOIN public.conversation_members cm ON cm.conversation_id = m.conversation_id
           WHERE m.id = p_message_id AND m.deleted_at IS NULL
             AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now())
             AND cm.user_id = auth.uid() AND cm.left_at IS NULL
             AND NOT EXISTS (SELECT 1 FROM public.message_deletions md WHERE md.message_id = m.id AND md.user_id = auth.uid())
             AND NOT EXISTS (
                 SELECT 1 FROM public.conversations c
                 JOIN public.conversation_members other_member ON other_member.conversation_id = c.id AND other_member.user_id <> auth.uid() AND other_member.left_at IS NULL
                 JOIN public.user_blocks ub ON (ub.blocker_id = auth.uid() AND ub.blocked_id = other_member.user_id) OR (ub.blocker_id = other_member.user_id AND ub.blocked_id = auth.uid())
                 WHERE c.id = m.conversation_id AND c.conversation_type = 'direct'
             )
       );
$function$;

CREATE OR REPLACE FUNCTION public.nexo_guard_blocked_relationship()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_left uuid; v_right uuid;
BEGIN
    IF TG_TABLE_NAME = 'friend_requests' THEN v_left := NEW.sender_id; v_right := NEW.receiver_id;
    ELSIF TG_TABLE_NAME = 'friendships' THEN v_left := NEW.user_one_id; v_right := NEW.user_two_id;
    ELSIF TG_TABLE_NAME = 'user_follows' THEN v_left := NEW.follower_id; v_right := NEW.following_id;
    ELSE RETURN NEW;
    END IF;
    IF EXISTS (SELECT 1 FROM public.user_blocks ub WHERE (ub.blocker_id = v_left AND ub.blocked_id = v_right) OR (ub.blocker_id = v_right AND ub.blocked_id = v_left)) THEN
        RAISE EXCEPTION 'This relationship is unavailable' USING ERRCODE = '42501';
    END IF;
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS nexo_guard_blocked_friend_requests ON public.friend_requests;
CREATE TRIGGER nexo_guard_blocked_friend_requests BEFORE INSERT ON public.friend_requests FOR EACH ROW EXECUTE FUNCTION public.nexo_guard_blocked_relationship();
DROP TRIGGER IF EXISTS nexo_guard_blocked_friendships ON public.friendships;
CREATE TRIGGER nexo_guard_blocked_friendships BEFORE INSERT ON public.friendships FOR EACH ROW EXECUTE FUNCTION public.nexo_guard_blocked_relationship();
DROP TRIGGER IF EXISTS nexo_guard_blocked_follows ON public.user_follows;
CREATE TRIGGER nexo_guard_blocked_follows BEFORE INSERT ON public.user_follows FOR EACH ROW EXECUTE FUNCTION public.nexo_guard_blocked_relationship();

CREATE OR REPLACE FUNCTION public.nexo_guard_blocked_direct_message()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_other_user_id uuid; v_conversation_type text;
BEGIN
    IF NEW.sender_id IS NULL OR NEW.conversation_id IS NULL THEN RETURN NEW; END IF;
    SELECT c.conversation_type INTO v_conversation_type FROM public.conversations c WHERE c.id = NEW.conversation_id;
    IF v_conversation_type <> 'direct' THEN RETURN NEW; END IF;
    SELECT cm.user_id INTO v_other_user_id FROM public.conversation_members cm
    WHERE cm.conversation_id = NEW.conversation_id AND cm.user_id <> NEW.sender_id AND cm.left_at IS NULL LIMIT 1;
    IF v_other_user_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM public.user_blocks ub
        WHERE (ub.blocker_id = NEW.sender_id AND ub.blocked_id = v_other_user_id)
           OR (ub.blocker_id = v_other_user_id AND ub.blocked_id = NEW.sender_id)
    ) THEN RAISE EXCEPTION 'This conversation is unavailable' USING ERRCODE = '42501'; END IF;
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS nexo_guard_blocked_direct_messages ON public.messages;
CREATE TRIGGER nexo_guard_blocked_direct_messages BEFORE INSERT ON public.messages FOR EACH ROW EXECUTE FUNCTION public.nexo_guard_blocked_direct_message();

REVOKE ALL ON FUNCTION public.nexo_block_user(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_block_user(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_unblock_user(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_unblock_user(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_is_user_blocked_by_me(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_is_user_blocked_by_me(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_get_blocked_users() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_get_blocked_users() TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_can_send_private_message(uuid, uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_is_active_conversation_member(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_is_active_conversation_member(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_messaging_can_view_message(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_can_view_message(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_guard_blocked_relationship() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.nexo_guard_blocked_direct_message() FROM PUBLIC, anon, authenticated;
