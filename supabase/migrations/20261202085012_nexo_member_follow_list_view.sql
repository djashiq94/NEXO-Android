CREATE OR REPLACE FUNCTION public.nexo_get_member_follow_list(
    p_target_user_id uuid,
    p_list_type text,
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
    bio text,
    city text,
    hometown text,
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
        RAISE EXCEPTION 'Member follow list is unavailable.';
    END IF;

    IF p_list_type NOT IN ('followers', 'following') THEN
        RAISE EXCEPTION 'Invalid follow-list type.';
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
        RAISE EXCEPTION 'Member follow list is unavailable.';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.user_blocks b
        WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = p_target_user_id)
           OR (b.blocker_id = p_target_user_id AND b.blocked_id = v_viewer_id)
    ) THEN
        RAISE EXCEPTION 'Member follow list is unavailable.';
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
        RAISE EXCEPTION 'Member follow list is unavailable.';
    END IF;

    RETURN QUERY
    SELECT
        listed.id,
        listed.member_id,
        CASE WHEN COALESCE(listed_priv.allow_username_discovery, false)
             THEN listed.username::text ELSE NULL::text END,
        CASE WHEN COALESCE(listed_priv.allow_name_discovery, false)
             THEN listed.first_name::text ELSE NULL::text END,
        CASE WHEN COALESCE(listed_priv.allow_name_discovery, false)
             THEN listed.last_name::text ELSE NULL::text END,
        CASE
            WHEN listed_priv.profile_visibility = 'public'
              OR (
                    listed_priv.profile_visibility = 'friends'
                    AND EXISTS (
                        SELECT 1
                        FROM public.friendships vf
                        WHERE (vf.user_one_id = v_viewer_id AND vf.user_two_id = listed.id)
                           OR (vf.user_one_id = listed.id AND vf.user_two_id = v_viewer_id)
                    )
                 )
            THEN listed.profile_photo_url::text
            ELSE NULL::text
        END,
        NULL::text,
        NULL::text,
        NULL::text,
        rel.created_at,
        EXISTS (
            SELECT 1
            FROM public.user_follows uf
            WHERE uf.follower_id = v_viewer_id
              AND uf.following_id = listed.id
        ),
        EXISTS (
            SELECT 1
            FROM public.user_follows uf
            WHERE uf.follower_id = listed.id
              AND uf.following_id = v_viewer_id
        )
    FROM public.user_follows rel
    JOIN public.profiles listed
      ON listed.id = CASE
          WHEN p_list_type = 'followers' THEN rel.follower_id
          ELSE rel.following_id
      END
    LEFT JOIN public.profile_privacy listed_priv
      ON listed_priv.user_id = listed.id
    WHERE (
          (p_list_type = 'followers' AND rel.following_id = p_target_user_id)
       OR (p_list_type = 'following' AND rel.follower_id = p_target_user_id)
    )
      AND listed.account_status = 'active'
      AND NOT EXISTS (
          SELECT 1
          FROM public.user_blocks b
          WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = listed.id)
             OR (b.blocker_id = listed.id AND b.blocked_id = v_viewer_id)
      )
    ORDER BY
        rel.created_at DESC,
        listed.id
    LIMIT p_limit
    OFFSET p_offset;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_get_member_follow_list(uuid, text, integer, integer)
FROM PUBLIC, anon, authenticated;

GRANT EXECUTE ON FUNCTION public.nexo_get_member_follow_list(uuid, text, integer, integer)
TO authenticated;