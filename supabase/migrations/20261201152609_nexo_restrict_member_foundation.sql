-- NEXO restrict-member foundation. Restriction is directional and does not
-- remove friendship or follow relationships.
CREATE TABLE IF NOT EXISTS public.user_restrictions (
    restrictor_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    restricted_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT user_restrictions_pk PRIMARY KEY (restrictor_id, restricted_id),
    CONSTRAINT user_restrictions_distinct_users CHECK (restrictor_id <> restricted_id)
);
ALTER TABLE public.user_restrictions ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.user_restrictions FROM PUBLIC, anon, authenticated;
CREATE INDEX IF NOT EXISTS user_restrictions_restricted_created_idx
    ON public.user_restrictions (restricted_id, created_at DESC);

CREATE OR REPLACE FUNCTION public.nexo_restrict_user(p_restricted_user_id uuid)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
DECLARE v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_restricted_user_id IS NULL OR p_restricted_user_id = v_user_id THEN
        RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = v_user_id AND account_status = 'active')
       OR NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = p_restricted_user_id AND account_status = 'active') THEN
        RAISE EXCEPTION 'Member unavailable' USING ERRCODE = '42501';
    END IF;
    IF EXISTS (
        SELECT 1 FROM public.user_blocks
        WHERE (blocker_id = v_user_id AND blocked_id = p_restricted_user_id)
           OR (blocker_id = p_restricted_user_id AND blocked_id = v_user_id)
    ) THEN RAISE EXCEPTION 'This member is already blocked' USING ERRCODE = '22023'; END IF;
    INSERT INTO public.user_restrictions (restrictor_id, restricted_id)
    VALUES (v_user_id, p_restricted_user_id)
    ON CONFLICT (restrictor_id, restricted_id) DO NOTHING;
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_unrestrict_user(p_restricted_user_id uuid)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO ''
AS $function$
BEGIN
    IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    IF p_restricted_user_id IS NULL OR p_restricted_user_id = auth.uid() THEN
        RAISE EXCEPTION 'Invalid member' USING ERRCODE = '22023';
    END IF;
    DELETE FROM public.user_restrictions
    WHERE restrictor_id = auth.uid() AND restricted_id = p_restricted_user_id;
    RETURN true;
END;
$function$;

CREATE OR REPLACE FUNCTION public.nexo_is_user_restricted_by_me(p_other_user_id uuid)
RETURNS boolean LANGUAGE sql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
    SELECT auth.uid() IS NOT NULL AND p_other_user_id IS NOT NULL
       AND p_other_user_id <> auth.uid()
       AND EXISTS (
           SELECT 1 FROM public.user_restrictions ur
           WHERE ur.restrictor_id = auth.uid() AND ur.restricted_id = p_other_user_id
       );
$function$;

CREATE OR REPLACE FUNCTION public.nexo_get_restricted_users()
RETURNS TABLE (
    restricted_user_id uuid, username text, first_name text, last_name text,
    profile_photo_url text, restricted_at timestamptz
)
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path TO ''
AS $function$
BEGIN
    IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501'; END IF;
    RETURN QUERY
    SELECT p.id, p.username::text, p.first_name::text, p.last_name::text,
           p.profile_photo_url, ur.created_at
    FROM public.user_restrictions ur
    JOIN public.profiles p ON p.id = ur.restricted_id
    WHERE ur.restrictor_id = auth.uid()
    ORDER BY ur.created_at DESC LIMIT 500;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_restrict_user(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_restrict_user(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_unrestrict_user(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_unrestrict_user(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_is_user_restricted_by_me(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_is_user_restricted_by_me(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.nexo_get_restricted_users() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_get_restricted_users() TO authenticated;
