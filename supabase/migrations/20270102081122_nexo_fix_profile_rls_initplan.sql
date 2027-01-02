-- Forward migration: wrap auth.uid() with (select auth.uid()) in owner-all RLS policies
-- to eliminate per-row initplan re-evaluation warnings on profile_notes, profile_links,
-- profile_experience_items, and profile_preferences.

DROP POLICY IF EXISTS profile_notes_owner_all ON public.profile_notes;
CREATE POLICY profile_notes_owner_all
    ON public.profile_notes
    FOR ALL
    TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS profile_links_owner_all ON public.profile_links;
CREATE POLICY profile_links_owner_all
    ON public.profile_links
    FOR ALL
    TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS profile_experience_items_owner_all ON public.profile_experience_items;
CREATE POLICY profile_experience_items_owner_all
    ON public.profile_experience_items
    FOR ALL
    TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS profile_preferences_owner_all ON public.profile_preferences;
CREATE POLICY profile_preferences_owner_all
    ON public.profile_preferences
    FOR ALL
    TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);
