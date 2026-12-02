CREATE OR REPLACE FUNCTION public.nexo_get_member_friends(
    p_target_user_id uuid,
    p_limit integer DEFAULT 50,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    user_id uuid,
    member_id bigint,
    username text,
    first_name text,
    last_name text,
    profile_photo_url text,
    friend_since timestamp with time zone,
    is_following boolean,
    is_followed_by boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_viewer_id uuid := auth.uid();
    v_visibility text;
    v_is_friend boolean := false;
    v_can_view boolean := false;
BEGIN
    IF v_viewer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required.';
    END IF;

    IF p_target_user_id IS NULL OR p_target_user_id = v_viewer_id THEN
        RAISE EXCEPTION 'Member friend list is unavailable.';
    END IF;

    IF p_limit IS NULL OR p_limit < 1 OR p_limit > 100 THEN
        RAISE EXCEPTION 'Limit must be between 1 and 100.';
    END IF;

    IF p_offset IS NULL OR p_offset < 0 THEN
        RAISE EXCEPTION 'Offset cannot be negative.';
    END IF;

    SELECT pp.friend_list_visibility
    INTO v_visibility
    FROM public.profiles target
    JOIN public.profile_privacy pp ON pp.user_id = target.id
    WHERE target.id = p_target_user_id
      AND target.account_status = 'active';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Member friend list is unavailable.';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.user_blocks b
        WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = p_target_user_id)
           OR (b.blocker_id = p_target_user_id AND b.blocked_id = v_viewer_id)
    ) THEN
        RAISE EXCEPTION 'Member friend list is unavailable.';
    END IF;

    SELECT EXISTS (
        SELECT 1
        FROM public.friendships f
        WHERE (f.user_one_id = v_viewer_id AND f.user_two_id = p_target_user_id)
           OR (f.user_one_id = p_target_user_id AND f.user_two_id = v_viewer_id)
    ) INTO v_is_friend;

    v_can_view :=
        v_visibility = 'public'
        OR (v_visibility = 'friends' AND v_is_friend)
        OR (
            v_visibility = 'custom'
            AND v_is_friend
            AND EXISTS (
                SELECT 1
                FROM public.friend_list_custom_audience a
                WHERE a.owner_user_id = p_target_user_id
                  AND a.viewer_user_id = v_viewer_id
            )
        );

    IF NOT v_can_view THEN
        RAISE EXCEPTION 'Member friend list is unavailable.';
    END IF;

    RETURN QUERY
    SELECT
        friend.id,
        friend.member_id,
        CASE WHEN COALESCE(friend_priv.allow_username_discovery, false)
             THEN friend.username::text ELSE NULL::text END,
        CASE WHEN COALESCE(friend_priv.allow_name_discovery, false)
             THEN friend.first_name::text ELSE NULL::text END,
        CASE WHEN COALESCE(friend_priv.allow_name_discovery, false)
             THEN friend.last_name::text ELSE NULL::text END,
        CASE
            WHEN friend_priv.profile_visibility = 'public'
              OR (
                    friend_priv.profile_visibility = 'friends'
                    AND EXISTS (
                        SELECT 1
                        FROM public.friendships vf
                        WHERE (vf.user_one_id = v_viewer_id AND vf.user_two_id = friend.id)
                           OR (vf.user_one_id = friend.id AND vf.user_two_id = v_viewer_id)
                    )
                 )
            THEN friend.profile_photo_url::text
            ELSE NULL::text
        END,
        f.created_at,
        EXISTS (
            SELECT 1
            FROM public.user_follows uf
            WHERE uf.follower_id = v_viewer_id
              AND uf.following_id = friend.id
        ),
        EXISTS (
            SELECT 1
            FROM public.user_follows uf
            WHERE uf.follower_id = friend.id
              AND uf.following_id = v_viewer_id
        )
    FROM public.friendships f
    JOIN public.profiles friend
      ON friend.id = CASE
          WHEN f.user_one_id = p_target_user_id THEN f.user_two_id
          ELSE f.user_one_id
      END
    LEFT JOIN public.profile_privacy friend_priv
      ON friend_priv.user_id = friend.id
    WHERE (f.user_one_id = p_target_user_id OR f.user_two_id = p_target_user_id)
      AND friend.account_status = 'active'
      AND NOT EXISTS (
          SELECT 1
          FROM public.user_blocks b
          WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = friend.id)
             OR (b.blocker_id = friend.id AND b.blocked_id = v_viewer_id)
      )
    ORDER BY
        pg_catalog.lower(COALESCE(friend.first_name, '')),
        pg_catalog.lower(COALESCE(friend.last_name, '')),
        f.created_at DESC,
        friend.id
    LIMIT p_limit
    OFFSET p_offset;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_get_member_friends(uuid, integer, integer)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.nexo_get_member_friends(uuid, integer, integer)
TO authenticated;