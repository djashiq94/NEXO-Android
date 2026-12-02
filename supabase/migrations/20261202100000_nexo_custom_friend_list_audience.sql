-- Custom friend-list audience support.
-- Only currently accepted friends can be selected; unfriend removes both directions.
-- Direct table access is denied. All access is through authenticated SECURITY DEFINER RPCs.

CREATE TABLE IF NOT EXISTS public.friend_list_custom_audience (
    owner_user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    viewer_user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT friend_list_custom_audience_pkey PRIMARY KEY (owner_user_id, viewer_user_id),
    CONSTRAINT friend_list_custom_audience_not_self CHECK (owner_user_id <> viewer_user_id)
);

ALTER TABLE public.friend_list_custom_audience ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.friend_list_custom_audience FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.nexo_friend_list_custom_audience_list(
    p_limit integer DEFAULT 100,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    user_id uuid,
    member_id bigint,
    username text,
    first_name text,
    last_name text,
    profile_photo_url text,
    is_selected boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;
    IF p_limit IS NULL OR p_limit < 1 OR p_limit > 100 THEN
        RAISE EXCEPTION 'Limit must be between 1 and 100.';
    END IF;
    IF p_offset IS NULL OR p_offset < 0 THEN
        RAISE EXCEPTION 'Offset cannot be negative.';
    END IF;

    RETURN QUERY
    SELECT
        p.id,
        p.member_id,
        p.username::text,
        p.first_name::text,
        p.last_name::text,
        p.profile_photo_url::text,
        EXISTS (
            SELECT 1
            FROM public.friend_list_custom_audience a
            WHERE a.owner_user_id = v_user_id
              AND a.viewer_user_id = p.id
        )
    FROM public.friendships f
    JOIN public.profiles p
      ON p.id = CASE
          WHEN f.user_one_id = v_user_id THEN f.user_two_id
          ELSE f.user_one_id
      END
    WHERE (f.user_one_id = v_user_id OR f.user_two_id = v_user_id)
      AND p.account_status = 'active'
      AND NOT EXISTS (
          SELECT 1 FROM public.user_blocks b
          WHERE (b.blocker_id = v_user_id AND b.blocked_id = p.id)
             OR (b.blocker_id = p.id AND b.blocked_id = v_user_id)
      )
    ORDER BY lower(p.first_name), lower(p.last_name), p.id
    LIMIT p_limit OFFSET p_offset;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_friend_list_custom_audience_list(integer, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_friend_list_custom_audience_list(integer, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_friend_list_custom_audience_save(
    p_viewer_user_ids uuid[]
)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_user_id uuid := auth.uid();
    v_requested_count integer;
    v_valid_count integer;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;
    IF p_viewer_user_ids IS NULL THEN
        RAISE EXCEPTION 'Audience selection is required.';
    END IF;
    IF cardinality(p_viewer_user_ids) > 500 THEN
        RAISE EXCEPTION 'You can select up to 500 friends.';
    END IF;
    IF array_position(p_viewer_user_ids, NULL) IS NOT NULL THEN
        RAISE EXCEPTION 'Invalid audience selection.';
    END IF;

    SELECT count(DISTINCT x)::integer
      INTO v_requested_count
    FROM unnest(p_viewer_user_ids) AS x;

    SELECT count(DISTINCT requested.user_id)::integer
      INTO v_valid_count
    FROM unnest(p_viewer_user_ids) AS requested(user_id)
    JOIN public.profiles p
      ON p.id = requested.user_id
     AND p.account_status = 'active'
    WHERE requested.user_id <> v_user_id
      AND EXISTS (
          SELECT 1
          FROM public.friendships f
          WHERE (f.user_one_id = v_user_id AND f.user_two_id = requested.user_id)
             OR (f.user_two_id = v_user_id AND f.user_one_id = requested.user_id)
      )
      AND NOT EXISTS (
          SELECT 1
          FROM public.user_blocks b
          WHERE (b.blocker_id = v_user_id AND b.blocked_id = requested.user_id)
             OR (b.blocker_id = requested.user_id AND b.blocked_id = v_user_id)
      );

    IF v_valid_count <> v_requested_count THEN
        RAISE EXCEPTION 'Audience contains a member who is no longer an eligible friend.';
    END IF;

    DELETE FROM public.friend_list_custom_audience
    WHERE owner_user_id = v_user_id;

    INSERT INTO public.friend_list_custom_audience (owner_user_id, viewer_user_id)
    SELECT v_user_id, DISTINCT_IDS.user_id
    FROM (
        SELECT DISTINCT x AS user_id
        FROM unnest(p_viewer_user_ids) AS x
    ) AS DISTINCT_IDS;

    RETURN v_requested_count;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_friend_list_custom_audience_save(uuid[]) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_friend_list_custom_audience_save(uuid[]) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_cleanup_custom_friend_list_audience_on_unfriend()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
BEGIN
    DELETE FROM public.friend_list_custom_audience
    WHERE (owner_user_id = OLD.user_one_id AND viewer_user_id = OLD.user_two_id)
       OR (owner_user_id = OLD.user_two_id AND viewer_user_id = OLD.user_one_id);
    RETURN OLD;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_cleanup_custom_friend_list_audience_on_unfriend() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_nexo_cleanup_custom_friend_list_audience_on_unfriend
ON public.friendships;

CREATE TRIGGER trg_nexo_cleanup_custom_friend_list_audience_on_unfriend
AFTER DELETE ON public.friendships
FOR EACH ROW
EXECUTE FUNCTION public.nexo_cleanup_custom_friend_list_audience_on_unfriend();

CREATE OR REPLACE FUNCTION public.nexo_get_member_profile(p_member_user_id uuid)
RETURNS TABLE (
    user_id uuid,
    member_id bigint,
    username text,
    first_name text,
    last_name text,
    profile_photo_url text,
    cover_photo_url text,
    bio text,
    city text,
    hometown text,
    date_of_birth date,
    is_friend boolean,
    is_following boolean,
    is_followed_by boolean,
    outgoing_request_pending boolean,
    incoming_request_pending boolean,
    friends_count bigint,
    followers_count bigint,
    following_count bigint,
    can_view_profile_details boolean,
    can_view_friend_list boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_viewer_id uuid := auth.uid();
    v_target_id uuid;
    v_member_id bigint;
    v_username text;
    v_first_name text;
    v_last_name text;
    v_profile_photo_url text;
    v_cover_photo_url text;
    v_bio text;
    v_city text;
    v_hometown text;
    v_date_of_birth date;
    v_profile_visibility text;
    v_dob_visibility text;
    v_friend_list_visibility text;
    v_allow_name_discovery boolean;
    v_allow_username_discovery boolean;
    v_is_friend boolean := false;
    v_can_view_details boolean := false;
    v_can_view_dob boolean := false;
    v_can_view_friend_list boolean := false;
BEGIN
    IF v_viewer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;
    IF p_member_user_id IS NULL OR p_member_user_id = v_viewer_id THEN
        RAISE EXCEPTION 'Profile is unavailable';
    END IF;

    SELECT
        p.id, p.member_id, p.username, p.first_name, p.last_name,
        p.profile_photo_url, p.cover_photo_url, p.bio, p.city, p.hometown,
        mp.date_of_birth, pp.profile_visibility, pp.dob_visibility,
        pp.friend_list_visibility, pp.allow_name_discovery,
        pp.allow_username_discovery
    INTO
        v_target_id, v_member_id, v_username, v_first_name, v_last_name,
        v_profile_photo_url, v_cover_photo_url, v_bio, v_city, v_hometown,
        v_date_of_birth, v_profile_visibility, v_dob_visibility,
        v_friend_list_visibility, v_allow_name_discovery,
        v_allow_username_discovery
    FROM public.profiles p
    INNER JOIN public.profile_privacy pp ON pp.user_id = p.id
    LEFT JOIN public.member_private mp ON mp.user_id = p.id
    WHERE p.id = p_member_user_id
      AND p.id <> v_viewer_id
      AND p.account_status = 'active';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Profile is unavailable';
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.friendships f
        WHERE (f.user_one_id = v_viewer_id AND f.user_two_id = v_target_id)
           OR (f.user_one_id = v_target_id AND f.user_two_id = v_viewer_id)
    ) INTO v_is_friend;

    v_can_view_details :=
        v_profile_visibility = 'public'
        OR (v_profile_visibility = 'friends' AND v_is_friend);

    v_can_view_dob :=
        v_dob_visibility = 'public'
        OR (v_dob_visibility = 'friends' AND v_is_friend);

    v_can_view_friend_list :=
        v_friend_list_visibility = 'public'
        OR (v_friend_list_visibility = 'friends' AND v_is_friend)
        OR (
            v_friend_list_visibility = 'custom'
            AND v_is_friend
            AND EXISTS (
                SELECT 1
                FROM public.friend_list_custom_audience a
                WHERE a.owner_user_id = v_target_id
                  AND a.viewer_user_id = v_viewer_id
            )
        );

    RETURN QUERY
    SELECT
        v_target_id,
        v_member_id,
        CASE WHEN v_allow_username_discovery THEN v_username ELSE NULL END,
        CASE WHEN v_allow_name_discovery THEN v_first_name ELSE NULL END,
        CASE WHEN v_allow_name_discovery THEN v_last_name ELSE NULL END,
        CASE WHEN v_can_view_details THEN v_profile_photo_url ELSE NULL END,
        CASE WHEN v_can_view_details THEN v_cover_photo_url ELSE NULL END,
        CASE WHEN v_can_view_details THEN v_bio ELSE NULL END,
        CASE WHEN v_can_view_details THEN v_city ELSE NULL END,
        CASE WHEN v_can_view_details THEN v_hometown ELSE NULL END,
        CASE WHEN v_can_view_dob THEN v_date_of_birth ELSE NULL END,
        v_is_friend,
        EXISTS (
            SELECT 1 FROM public.user_follows uf
            WHERE uf.follower_id = v_viewer_id AND uf.following_id = v_target_id
        ),
        EXISTS (
            SELECT 1 FROM public.user_follows uf
            WHERE uf.follower_id = v_target_id AND uf.following_id = v_viewer_id
        ),
        EXISTS (
            SELECT 1 FROM public.friend_requests fr
            WHERE fr.sender_id = v_viewer_id AND fr.receiver_id = v_target_id
              AND fr.status = 'pending'
        ),
        EXISTS (
            SELECT 1 FROM public.friend_requests fr
            WHERE fr.sender_id = v_target_id AND fr.receiver_id = v_viewer_id
              AND fr.status = 'pending'
        ),
        CASE WHEN v_can_view_friend_list THEN (
            SELECT count(DISTINCT CASE
                WHEN f.user_one_id = v_target_id THEN f.user_two_id
                ELSE f.user_one_id
            END)
            FROM public.friendships f
            WHERE f.user_one_id = v_target_id OR f.user_two_id = v_target_id
        ) ELSE NULL::bigint END,
        CASE WHEN v_can_view_friend_list THEN (
            SELECT count(DISTINCT uf.follower_id)
            FROM public.user_follows uf
            WHERE uf.following_id = v_target_id
        ) ELSE NULL::bigint END,
        CASE WHEN v_can_view_friend_list THEN (
            SELECT count(DISTINCT uf.following_id)
            FROM public.user_follows uf
            WHERE uf.follower_id = v_target_id
        ) ELSE NULL::bigint END,
        v_can_view_details,
        v_can_view_friend_list;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_get_member_profile(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_get_member_profile(uuid) TO authenticated;
