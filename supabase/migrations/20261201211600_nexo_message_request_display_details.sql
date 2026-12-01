-- Return safe requester display fields for the authenticated user's request inbox.
DROP FUNCTION IF EXISTS public.nexo_messaging_get_my_message_requests();
CREATE FUNCTION public.nexo_messaging_get_my_message_requests()
RETURNS TABLE (
    request_id uuid, conversation_id uuid, requester_id uuid, recipient_id uuid,
    status text, created_at timestamptz, responded_at timestamptz, direction text,
    requester_name text, requester_photo_url text
)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
BEGIN
    IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    RETURN QUERY
    SELECT mr.id, mr.conversation_id, mr.requester_id, mr.recipient_id, mr.status, mr.created_at, mr.responded_at,
           CASE WHEN mr.recipient_id = auth.uid() THEN 'incoming' ELSE 'outgoing' END,
           pg_catalog.concat_ws(' ', requester.first_name, requester.last_name),
           requester.profile_photo_url
    FROM public.message_requests mr
    JOIN public.profiles requester ON requester.id = mr.requester_id
    WHERE mr.requester_id = auth.uid() OR mr.recipient_id = auth.uid()
    ORDER BY mr.created_at DESC LIMIT 200;
END;
$function$;
REVOKE ALL ON FUNCTION public.nexo_messaging_get_my_message_requests() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_get_my_message_requests() TO authenticated;
