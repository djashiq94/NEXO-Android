-- Forward migration: Facebook-style Profile / Timeline parity
-- Adds RLS-locked profile_notes, profile_links, profile_experience_items,
-- profile_preferences, plus authenticated RPCs for extended details, archive,
-- filtered Reels (saved/liked/shared), and tagged photos.

-- 1. Profile Notes (24-hour status bubble above profile photo)
CREATE TABLE IF NOT EXISTS public.profile_notes (
    user_id uuid PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    note_text text NOT NULL CHECK (char_length(btrim(note_text)) BETWEEN 1 AND 60),
    visibility text NOT NULL DEFAULT 'friends' CHECK (visibility IN ('public', 'friends', 'followers', 'only_me')),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL DEFAULT (now() + interval '24 hours')
);

ALTER TABLE public.profile_notes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS profile_notes_owner_all ON public.profile_notes;
CREATE POLICY profile_notes_owner_all
    ON public.profile_notes
    FOR ALL
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- 2. Profile Links (e.g., LinkedIn, Website, GitHub, Instagram)
CREATE TABLE IF NOT EXISTS public.profile_links (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    platform text NOT NULL CHECK (char_length(btrim(platform)) BETWEEN 1 AND 40),
    label text NOT NULL CHECK (char_length(btrim(label)) BETWEEN 1 AND 80),
    url text NOT NULL CHECK (url ~* '^https?://[^\s]+$' AND char_length(url) <= 500),
    visibility text NOT NULL DEFAULT 'friends' CHECK (visibility IN ('public', 'friends', 'only_me')),
    sort_order integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_profile_links_user_sort
    ON public.profile_links (user_id, sort_order, created_at);

ALTER TABLE public.profile_links ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS profile_links_owner_all ON public.profile_links;
CREATE POLICY profile_links_owner_all
    ON public.profile_links
    FOR ALL
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- 3. Structured Work & Education Experience Items
CREATE TABLE IF NOT EXISTS public.profile_experience_items (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
    entry_type text NOT NULL CHECK (entry_type IN ('work', 'education')),
    organization text NOT NULL CHECK (char_length(btrim(organization)) BETWEEN 1 AND 120),
    role_or_degree text CHECK (role_or_degree IS NULL OR char_length(btrim(role_or_degree)) <= 120),
    subtitle text CHECK (subtitle IS NULL OR char_length(btrim(subtitle)) <= 120),
    is_current boolean NOT NULL DEFAULT false,
    visibility text NOT NULL DEFAULT 'friends' CHECK (visibility IN ('public', 'friends', 'only_me')),
    sort_order integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_profile_experience_user_type_sort
    ON public.profile_experience_items (user_id, entry_type, sort_order, created_at);

ALTER TABLE public.profile_experience_items ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS profile_experience_items_owner_all ON public.profile_experience_items;
CREATE POLICY profile_experience_items_owner_all
    ON public.profile_experience_items
    FOR ALL
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- 4. Profile Display & Memories Preferences
CREATE TABLE IF NOT EXISTS public.profile_preferences (
    user_id uuid PRIMARY KEY REFERENCES public.profiles(id) ON DELETE CASCADE,
    pro_mode_enabled boolean NOT NULL DEFAULT false,
    verified_badge_visible boolean NOT NULL DEFAULT true,
    action_button_label text NOT NULL DEFAULT '' CHECK (char_length(action_button_label) <= 40),
    action_button_url text CHECK (action_button_url IS NULL OR (action_button_url ~* '^https?://[^\s]+$' AND char_length(action_button_url) <= 500)),
    camera_roll_suggestions_enabled boolean NOT NULL DEFAULT true,
    updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.profile_preferences ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS profile_preferences_owner_all ON public.profile_preferences;
CREATE POLICY profile_preferences_owner_all
    ON public.profile_preferences
    FOR ALL
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

-- 5. Privacy-gated extended details loader
CREATE OR REPLACE FUNCTION public.nexo_profile_get_extended_details(p_member_user_id uuid)
RETURNS jsonb
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_viewer_id uuid := auth.uid();
    v_is_owner boolean := false;
    v_is_friend boolean := false;
    v_is_following boolean := false;
    v_profile_visibility text := 'friends';
    v_profile_locked boolean := false;
    v_can_view_details boolean := false;
    v_note jsonb := NULL;
    v_links jsonb := '[]'::jsonb;
    v_experience jsonb := '[]'::jsonb;
    v_prefs jsonb := NULL;
BEGIN
    IF v_viewer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF p_member_user_id IS NULL THEN
        RAISE EXCEPTION 'Member profile is unavailable' USING errcode = '22023';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles vp
        WHERE vp.id = v_viewer_id AND vp.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;

    v_is_owner := v_viewer_id = p_member_user_id;

    SELECT
        coalesce(pp.profile_visibility, 'friends'),
        coalesce(pp.profile_locked, false)
    INTO v_profile_visibility, v_profile_locked
    FROM public.profiles pr
    LEFT JOIN public.profile_privacy pp ON pp.user_id = pr.id
    WHERE pr.id = p_member_user_id
      AND pr.account_status = 'active';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Member profile is unavailable' USING errcode = '42501';
    END IF;

    IF NOT v_is_owner THEN
        IF EXISTS (
            SELECT 1 FROM public.user_blocks b
            WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = p_member_user_id)
               OR (b.blocker_id = p_member_user_id AND b.blocked_id = v_viewer_id)
        ) THEN
            RETURN jsonb_build_object(
                'note', NULL,
                'links', '[]'::jsonb,
                'experience_items', '[]'::jsonb,
                'preferences', jsonb_build_object(
                    'pro_mode_enabled', false,
                    'verified_badge_visible', true,
                    'action_button_label', '',
                    'action_button_url', NULL,
                    'camera_roll_suggestions_enabled', false
                )
            );
        END IF;

        SELECT EXISTS (
            SELECT 1 FROM public.friendships f
            WHERE (f.user_one_id = v_viewer_id AND f.user_two_id = p_member_user_id)
               OR (f.user_one_id = p_member_user_id AND f.user_two_id = v_viewer_id)
        ) INTO v_is_friend;

        SELECT EXISTS (
            SELECT 1 FROM public.user_follows uf
            WHERE uf.follower_id = v_viewer_id AND uf.following_id = p_member_user_id
        ) INTO v_is_following;

        v_can_view_details :=
            (NOT v_profile_locked OR v_is_friend)
            AND (v_profile_visibility = 'public' OR (v_profile_visibility = 'friends' AND v_is_friend));
    ELSE
        v_can_view_details := true;
    END IF;

    SELECT jsonb_build_object(
        'note_text', n.note_text,
        'visibility', n.visibility,
        'created_at', n.created_at,
        'expires_at', n.expires_at
    )
    INTO v_note
    FROM public.profile_notes n
    WHERE n.user_id = p_member_user_id
      AND n.expires_at > pg_catalog.now()
      AND (
          v_is_owner
          OR (
              v_can_view_details
              AND (
                  n.visibility = 'public'
                  OR (n.visibility = 'friends' AND v_is_friend)
                  OR (n.visibility = 'followers' AND (v_is_friend OR v_is_following))
              )
          )
      );

    IF v_can_view_details THEN
        SELECT coalesce(jsonb_agg(
            jsonb_build_object(
                'id', l.id,
                'platform', l.platform,
                'label', l.label,
                'url', l.url,
                'visibility', l.visibility,
                'sort_order', l.sort_order
            ) ORDER BY l.sort_order, l.created_at
        ), '[]'::jsonb)
        INTO v_links
        FROM public.profile_links l
        WHERE l.user_id = p_member_user_id
          AND (
              v_is_owner
              OR l.visibility = 'public'
              OR (l.visibility = 'friends' AND v_is_friend)
          );

        SELECT coalesce(jsonb_agg(
            jsonb_build_object(
                'id', e.id,
                'entry_type', e.entry_type,
                'organization', e.organization,
                'role_or_degree', e.role_or_degree,
                'subtitle', e.subtitle,
                'is_current', e.is_current,
                'visibility', e.visibility,
                'sort_order', e.sort_order
            ) ORDER BY e.sort_order, e.created_at
        ), '[]'::jsonb)
        INTO v_experience
        FROM public.profile_experience_items e
        WHERE e.user_id = p_member_user_id
          AND (
              v_is_owner
              OR e.visibility = 'public'
              OR (e.visibility = 'friends' AND v_is_friend)
          );
    END IF;

    SELECT jsonb_build_object(
        'pro_mode_enabled', p.pro_mode_enabled,
        'verified_badge_visible', p.verified_badge_visible,
        'action_button_label', CASE WHEN v_can_view_details OR v_is_owner THEN p.action_button_label ELSE '' END,
        'action_button_url', CASE WHEN v_can_view_details OR v_is_owner THEN p.action_button_url ELSE NULL END,
        'camera_roll_suggestions_enabled', CASE WHEN v_is_owner THEN p.camera_roll_suggestions_enabled ELSE false END
    )
    INTO v_prefs
    FROM public.profile_preferences p
    WHERE p.user_id = p_member_user_id;

    IF v_prefs IS NULL THEN
        v_prefs := jsonb_build_object(
            'pro_mode_enabled', false,
            'verified_badge_visible', true,
            'action_button_label', '',
            'action_button_url', NULL,
            'camera_roll_suggestions_enabled', true
        );
    END IF;

    RETURN jsonb_build_object(
        'note', v_note,
        'links', v_links,
        'experience_items', v_experience,
        'preferences', v_prefs
    );
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_get_extended_details(uuid) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_get_extended_details(uuid) TO authenticated;

-- 6. Profile Note CRUD
CREATE OR REPLACE FUNCTION public.nexo_profile_upsert_note(
    p_note_text text,
    p_visibility text DEFAULT 'friends'
)
RETURNS public.profile_notes
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
    v_clean_note text := pg_catalog.btrim(coalesce(p_note_text, ''));
    v_clean_vis text := coalesce(nullif(pg_catalog.btrim(p_visibility), ''), 'friends');
    v_row public.profile_notes;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_user_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;
    IF char_length(v_clean_note) NOT BETWEEN 1 AND 60 THEN
        RAISE EXCEPTION 'Note must be between 1 and 60 characters.' USING errcode = '22023';
    END IF;
    IF v_clean_vis NOT IN ('public', 'friends', 'followers', 'only_me') THEN
        RAISE EXCEPTION 'Invalid note visibility.' USING errcode = '22023';
    END IF;

    INSERT INTO public.profile_notes (user_id, note_text, visibility, created_at, expires_at)
    VALUES (v_user_id, v_clean_note, v_clean_vis, pg_catalog.now(), pg_catalog.now() + interval '24 hours')
    ON CONFLICT (user_id) DO UPDATE
    SET note_text = excluded.note_text,
        visibility = excluded.visibility,
        created_at = excluded.created_at,
        expires_at = excluded.expires_at
    RETURNING * INTO v_row;

    RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_upsert_note(text, text) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_upsert_note(text, text) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_profile_clear_note()
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    DELETE FROM public.profile_notes WHERE user_id = v_user_id;
    RETURN true;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_clear_note() FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_clear_note() TO authenticated;

-- 7. Profile Links CRUD
CREATE OR REPLACE FUNCTION public.nexo_profile_upsert_link(
    p_id uuid DEFAULT NULL,
    p_platform text DEFAULT 'Website',
    p_label text DEFAULT '',
    p_url text DEFAULT '',
    p_visibility text DEFAULT 'friends'
)
RETURNS public.profile_links
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
    v_platform text := pg_catalog.btrim(coalesce(p_platform, ''));
    v_label text := pg_catalog.btrim(coalesce(p_label, ''));
    v_url text := pg_catalog.btrim(coalesce(p_url, ''));
    v_vis text := coalesce(nullif(pg_catalog.btrim(p_visibility), ''), 'friends');
    v_next_sort integer;
    v_row public.profile_links;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_user_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;
    IF char_length(v_platform) NOT BETWEEN 1 AND 40 OR char_length(v_label) NOT BETWEEN 1 AND 80 THEN
        RAISE EXCEPTION 'Invalid link platform or label.' USING errcode = '22023';
    END IF;
    IF v_url !~* '^https?://[^\s]+$' OR char_length(v_url) > 500 THEN
        RAISE EXCEPTION 'Link URL must start with http:// or https://.' USING errcode = '22023';
    END IF;
    IF v_vis NOT IN ('public', 'friends', 'only_me') THEN
        RAISE EXCEPTION 'Invalid link visibility.' USING errcode = '22023';
    END IF;

    PERFORM pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext('nexo_profile_links:' || v_user_id::text));

    IF p_id IS NULL THEN
        IF (SELECT pg_catalog.count(*) FROM public.profile_links WHERE user_id = v_user_id) >= 12 THEN
            RAISE EXCEPTION 'You can add up to 12 profile links.' USING errcode = '22023';
        END IF;
        SELECT coalesce(pg_catalog.max(sort_order) + 1, 0) INTO v_next_sort
        FROM public.profile_links WHERE user_id = v_user_id;

        INSERT INTO public.profile_links (user_id, platform, label, url, visibility, sort_order)
        VALUES (v_user_id, v_platform, v_label, v_url, v_vis, v_next_sort)
        RETURNING * INTO v_row;
    ELSE
        UPDATE public.profile_links
        SET platform = v_platform,
            label = v_label,
            url = v_url,
            visibility = v_vis
        WHERE id = p_id AND user_id = v_user_id
        RETURNING * INTO v_row;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Profile link not found.' USING errcode = '42501';
        END IF;
    END IF;

    RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_upsert_link(uuid, text, text, text, text) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_upsert_link(uuid, text, text, text, text) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_profile_delete_link(p_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    DELETE FROM public.profile_links WHERE id = p_id AND user_id = v_user_id;
    RETURN FOUND;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_delete_link(uuid) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_delete_link(uuid) TO authenticated;

-- 8. Structured Work & Education CRUD
CREATE OR REPLACE FUNCTION public.nexo_profile_upsert_experience(
    p_id uuid DEFAULT NULL,
    p_entry_type text DEFAULT 'work',
    p_organization text DEFAULT '',
    p_role_or_degree text DEFAULT NULL,
    p_subtitle text DEFAULT NULL,
    p_is_current boolean DEFAULT false,
    p_visibility text DEFAULT 'friends'
)
RETURNS public.profile_experience_items
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
    v_type text := lower(pg_catalog.btrim(coalesce(p_entry_type, 'work')));
    v_org text := pg_catalog.btrim(coalesce(p_organization, ''));
    v_role text := nullif(pg_catalog.btrim(coalesce(p_role_or_degree, '')), '');
    v_sub text := nullif(pg_catalog.btrim(coalesce(p_subtitle, '')), '');
    v_vis text := coalesce(nullif(pg_catalog.btrim(p_visibility), ''), 'friends');
    v_next_sort integer;
    v_row public.profile_experience_items;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_user_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;
    IF v_type NOT IN ('work', 'education') THEN
        RAISE EXCEPTION 'Invalid experience type.' USING errcode = '22023';
    END IF;
    IF char_length(v_org) NOT BETWEEN 1 AND 120 THEN
        RAISE EXCEPTION 'Organization name must be 1 to 120 characters.' USING errcode = '22023';
    END IF;
    IF (v_role IS NOT NULL AND char_length(v_role) > 120) OR (v_sub IS NOT NULL AND char_length(v_sub) > 120) THEN
        RAISE EXCEPTION 'Role and dates must each be 120 characters or fewer.' USING errcode = '22023';
    END IF;
    IF v_vis NOT IN ('public', 'friends', 'only_me') THEN
        RAISE EXCEPTION 'Invalid visibility.' USING errcode = '22023';
    END IF;

    PERFORM pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext('nexo_profile_exp:' || v_user_id::text));

    IF p_id IS NULL THEN
        IF (SELECT pg_catalog.count(*) FROM public.profile_experience_items WHERE user_id = v_user_id) >= 20 THEN
            RAISE EXCEPTION 'You can add up to 20 work and education entries.' USING errcode = '22023';
        END IF;
        SELECT coalesce(pg_catalog.max(sort_order) + 1, 0) INTO v_next_sort
        FROM public.profile_experience_items WHERE user_id = v_user_id;

        INSERT INTO public.profile_experience_items (
            user_id, entry_type, organization, role_or_degree, subtitle, is_current, visibility, sort_order
        )
        VALUES (
            v_user_id, v_type, v_org, v_role, v_sub, coalesce(p_is_current, false), v_vis, v_next_sort
        )
        RETURNING * INTO v_row;
    ELSE
        UPDATE public.profile_experience_items
        SET entry_type = v_type,
            organization = v_org,
            role_or_degree = v_role,
            subtitle = v_sub,
            is_current = coalesce(p_is_current, false),
            visibility = v_vis
        WHERE id = p_id AND user_id = v_user_id
        RETURNING * INTO v_row;
        IF NOT FOUND THEN
            RAISE EXCEPTION 'Experience item not found.' USING errcode = '42501';
        END IF;
    END IF;

    RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_upsert_experience(uuid, text, text, text, text, boolean, text) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_upsert_experience(uuid, text, text, text, text, boolean, text) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_profile_delete_experience(p_id uuid)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    DELETE FROM public.profile_experience_items WHERE id = p_id AND user_id = v_user_id;
    RETURN FOUND;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_delete_experience(uuid) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_delete_experience(uuid) TO authenticated;

-- 9. Profile Preferences Update
CREATE OR REPLACE FUNCTION public.nexo_profile_update_preferences(
    p_pro_mode_enabled boolean,
    p_verified_badge_visible boolean,
    p_action_button_label text DEFAULT '',
    p_action_button_url text DEFAULT NULL,
    p_camera_roll_suggestions_enabled boolean DEFAULT true
)
RETURNS public.profile_preferences
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
    v_action_label text := pg_catalog.btrim(coalesce(p_action_button_label, ''));
    v_action_url text := nullif(pg_catalog.btrim(coalesce(p_action_button_url, '')), '');
    v_row public.profile_preferences;
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = v_user_id AND p.account_status = 'active') THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;
    IF char_length(v_action_label) > 40 THEN
        RAISE EXCEPTION 'Action button label must be 40 characters or fewer.' USING errcode = '22023';
    END IF;
    IF v_action_url IS NOT NULL AND (v_action_url !~* '^https?://[^\s]+$' OR char_length(v_action_url) > 500) THEN
        RAISE EXCEPTION 'Action button URL must start with http:// or https://.' USING errcode = '22023';
    END IF;

    INSERT INTO public.profile_preferences (
        user_id, pro_mode_enabled, verified_badge_visible,
        action_button_label, action_button_url, camera_roll_suggestions_enabled, updated_at
    )
    VALUES (
        v_user_id,
        coalesce(p_pro_mode_enabled, false),
        coalesce(p_verified_badge_visible, true),
        v_action_label,
        v_action_url,
        coalesce(p_camera_roll_suggestions_enabled, true),
        pg_catalog.now()
    )
    ON CONFLICT (user_id) DO UPDATE
    SET pro_mode_enabled = excluded.pro_mode_enabled,
        verified_badge_visible = excluded.verified_badge_visible,
        action_button_label = excluded.action_button_label,
        action_button_url = excluded.action_button_url,
        camera_roll_suggestions_enabled = excluded.camera_roll_suggestions_enabled,
        updated_at = excluded.updated_at
    RETURNING * INTO v_row;

    RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_update_preferences(boolean, boolean, text, text, boolean) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_update_preferences(boolean, boolean, text, text, boolean) TO authenticated;

-- 10. Post Archive & Stories Archive
CREATE OR REPLACE FUNCTION public.nexo_profile_archive_post(
    p_post_id uuid,
    p_archive boolean DEFAULT true
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    UPDATE public.posts
    SET status = CASE WHEN coalesce(p_archive, true) THEN 'hidden' ELSE 'active' END,
        updated_at = pg_catalog.now()
    WHERE id = p_post_id
      AND author_id = v_user_id
      AND deleted_at IS NULL
      AND status IN ('active', 'hidden');
    RETURN FOUND;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_archive_post(uuid, boolean) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_archive_post(uuid, boolean) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_profile_get_archive(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE(
    post_id uuid,
    content text,
    visibility text,
    created_at timestamp with time zone,
    updated_at timestamp with time zone
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 50 OR p_offset IS NULL OR p_offset NOT BETWEEN 0 AND 10000 THEN
        RAISE EXCEPTION 'Invalid archive page' USING errcode = '22023';
    END IF;
    RETURN QUERY
    SELECT p.id, p.content, p.visibility, p.created_at, p.updated_at
    FROM public.posts p
    WHERE p.author_id = v_user_id
      AND p.deleted_at IS NULL
      AND p.status = 'hidden'
    ORDER BY p.updated_at DESC, p.created_at DESC
    LIMIT p_limit OFFSET p_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_profile_get_archive(integer, integer) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_profile_get_archive(integer, integer) TO authenticated;

CREATE OR REPLACE FUNCTION public.nexo_stories_my_archive(
    p_limit integer DEFAULT 30,
    p_offset integer DEFAULT 0
)
RETURNS TABLE(
    story_id uuid,
    story_type text,
    caption text,
    media_path text,
    mime_type text,
    visibility text,
    created_at timestamp with time zone,
    expires_at timestamp with time zone
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 50 OR p_offset IS NULL OR p_offset NOT BETWEEN 0 AND 10000 THEN
        RAISE EXCEPTION 'Invalid story archive page' USING errcode = '22023';
    END IF;
    RETURN QUERY
    SELECT s.id, s.story_type, s.caption, s.media_path, s.mime_type, s.visibility, s.created_at, s.expires_at
    FROM public.stories s
    WHERE s.user_id = v_user_id
      AND s.deleted_at IS NULL
    ORDER BY s.created_at DESC, s.id DESC
    LIMIT p_limit OFFSET p_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_stories_my_archive(integer, integer) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_stories_my_archive(integer, integer) TO authenticated;

-- 11. Filtered Owner Reels (all / saved / liked / shared)
CREATE OR REPLACE FUNCTION public.nexo_posts_get_my_reels_filtered(
    p_filter text DEFAULT 'all',
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE(
    post_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    content text,
    visibility text,
    created_at timestamp with time zone,
    reaction_count bigint,
    comment_count bigint,
    viewer_reaction text,
    shared_post_id uuid,
    shared_author_name text,
    shared_content text,
    shared_created_at timestamp with time zone,
    video_attachment_id uuid,
    video_post_id uuid,
    video_storage_bucket text,
    video_storage_path text,
    video_file_name text,
    video_mime_type text,
    video_file_size_bytes bigint,
    video_sort_order integer,
    video_created_at timestamp with time zone
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_viewer_id uuid := auth.uid();
    v_filter text := lower(pg_catalog.btrim(coalesce(p_filter, 'all')));
BEGIN
    IF v_viewer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF v_filter NOT IN ('all', 'saved', 'liked', 'shared') THEN
        RAISE EXCEPTION 'Invalid Reels filter' USING errcode = '22023';
    END IF;
    IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 30 OR p_offset IS NULL OR p_offset NOT BETWEEN 0 AND 10000 THEN
        RAISE EXCEPTION 'Invalid Reels page' USING errcode = '22023';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles vp WHERE vp.id = v_viewer_id AND vp.account_status = 'active') THEN
        RAISE EXCEPTION 'Active profile required' USING errcode = '42501';
    END IF;

    RETURN QUERY
    SELECT
        p.id,
        p.author_id,
        CASE WHEN p.author_id = v_viewer_id OR coalesce(pp.allow_name_discovery, false)
            THEN pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, ''))
            ELSE 'NEXO member' END,
        CASE WHEN p.author_id = v_viewer_id OR coalesce(pp.allow_username_discovery, false)
            THEN pr.username::text ELSE NULL::text END,
        pr.profile_photo_url::text,
        p.content,
        p.visibility,
        p.created_at,
        (SELECT pg_catalog.count(*) FROM public.post_reactions r WHERE r.post_id = p.id),
        (SELECT pg_catalog.count(*) FROM public.post_comments c WHERE c.post_id = p.id AND c.status = 'active'),
        (SELECT r.reaction FROM public.post_reactions r WHERE r.post_id = p.id AND r.user_id = v_viewer_id LIMIT 1),
        p.shared_post_id,
        CASE WHEN original.id IS NULL THEN NULL
            WHEN original.author_id = v_viewer_id OR coalesce(original_priv.allow_name_discovery, false)
            THEN pg_catalog.btrim(coalesce(original_author.first_name, '') || ' ' || coalesce(original_author.last_name, ''))
            ELSE 'NEXO member' END,
        original.content,
        original.created_at,
        pa.id,
        source_post.id,
        pa.storage_bucket,
        pa.storage_path,
        pa.file_name,
        pa.mime_type,
        pa.file_size_bytes,
        pa.sort_order,
        pa.created_at
    FROM public.posts p
    JOIN public.profiles pr ON pr.id = p.author_id
    LEFT JOIN public.profile_privacy pp ON pp.user_id = pr.id
    LEFT JOIN public.posts original ON original.id = p.shared_post_id
    LEFT JOIN public.profiles original_author ON original_author.id = original.author_id
    LEFT JOIN public.profile_privacy original_priv ON original_priv.user_id = original.author_id
    JOIN public.posts source_post ON source_post.id = coalesce(p.shared_post_id, p.id)
    JOIN public.post_attachments pa ON pa.post_id = source_post.id
        AND pa.author_id = source_post.author_id
        AND pa.media_type = 'video'
        AND pa.mime_type = 'video/mp4'
        AND pa.storage_bucket = 'nexo-post-media'
    WHERE p.status = 'active'
      AND p.deleted_at IS NULL
      AND pr.account_status = 'active'
      AND source_post.status = 'active'
      AND source_post.deleted_at IS NULL
      AND public.nexo_posts_can_view_post(p.id)
      AND public.nexo_posts_can_view_post(source_post.id)
      AND (
          (v_filter = 'all' AND p.author_id = v_viewer_id)
          OR (v_filter = 'shared' AND p.author_id = v_viewer_id AND p.shared_post_id IS NOT NULL)
          OR (v_filter = 'saved' AND EXISTS (
              SELECT 1 FROM public.saved_items si
              WHERE si.owner_user_id = v_viewer_id
                AND si.item_type = 'post'
                AND si.item_id = p.id
          ))
          OR (v_filter = 'liked' AND EXISTS (
              SELECT 1 FROM public.post_reactions prx
              WHERE prx.user_id = v_viewer_id
                AND prx.post_id = p.id
          ))
      )
    ORDER BY p.created_at DESC, p.id DESC, pa.sort_order, pa.id
    LIMIT p_limit OFFSET p_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_posts_get_my_reels_filtered(text, integer, integer) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_posts_get_my_reels_filtered(text, integer, integer) TO authenticated;

-- 12. Tagged Photos for Member Profile Photos Tab
CREATE OR REPLACE FUNCTION public.nexo_posts_get_tagged_photos(
    p_member_user_id uuid,
    p_limit integer DEFAULT 60,
    p_offset integer DEFAULT 0
)
RETURNS TABLE(
    attachment_id uuid,
    post_id uuid,
    media_type text,
    mime_type text,
    storage_bucket text,
    storage_path text,
    file_name text,
    file_size_bytes bigint,
    sort_order integer,
    created_at timestamp with time zone
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_viewer_id uuid := auth.uid();
    v_is_owner boolean := false;
    v_is_friend boolean := false;
    v_profile_visibility text := 'friends';
    v_profile_locked boolean := false;
BEGIN
    IF v_viewer_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING errcode = '42501';
    END IF;
    IF p_member_user_id IS NULL THEN
        RAISE EXCEPTION 'Member profile is unavailable';
    END IF;
    IF p_limit IS NULL OR p_limit NOT BETWEEN 1 AND 60 OR p_offset IS NULL OR p_offset NOT BETWEEN 0 AND 10000 THEN
        RAISE EXCEPTION 'Invalid tagged photos page';
    END IF;

    v_is_owner := p_member_user_id = v_viewer_id;

    SELECT coalesce(pp.profile_visibility, 'friends'), coalesce(pp.profile_locked, false)
    INTO v_profile_visibility, v_profile_locked
    FROM public.profiles pr
    LEFT JOIN public.profile_privacy pp ON pp.user_id = pr.id
    WHERE pr.id = p_member_user_id AND pr.account_status = 'active';
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Member profile is unavailable';
    END IF;

    IF NOT v_is_owner THEN
        IF EXISTS (
            SELECT 1 FROM public.user_blocks b
            WHERE (b.blocker_id = v_viewer_id AND b.blocked_id = p_member_user_id)
               OR (b.blocker_id = p_member_user_id AND b.blocked_id = v_viewer_id)
        ) THEN
            RETURN;
        END IF;

        SELECT EXISTS (
            SELECT 1 FROM public.friendships f
            WHERE (f.user_one_id = v_viewer_id AND f.user_two_id = p_member_user_id)
               OR (f.user_one_id = p_member_user_id AND f.user_two_id = v_viewer_id)
        ) INTO v_is_friend;

        IF (v_profile_locked AND NOT v_is_friend)
           OR NOT (v_profile_visibility = 'public' OR (v_profile_visibility = 'friends' AND v_is_friend)) THEN
            RETURN;
        END IF;
    END IF;

    RETURN QUERY
    SELECT a.id, a.post_id, a.media_type, a.mime_type, a.storage_bucket,
           a.storage_path, a.file_name, a.file_size_bytes, a.sort_order, a.created_at
    FROM public.post_tags pt
    JOIN public.posts p ON p.id = pt.post_id
    JOIN public.post_attachments a ON a.post_id = p.id
    WHERE pt.tagged_user_id = p_member_user_id
      AND pt.status = 'approved'
      AND a.media_type = 'image'
      AND p.status = 'active'
      AND p.deleted_at IS NULL
      AND public.nexo_posts_can_view_post(p.id)
    ORDER BY p.created_at DESC, p.id DESC, a.sort_order, a.created_at
    LIMIT p_limit OFFSET p_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.nexo_posts_get_tagged_photos(uuid, integer, integer) FROM public, anon;
GRANT EXECUTE ON FUNCTION public.nexo_posts_get_tagged_photos(uuid, integer, integer) TO authenticated;
