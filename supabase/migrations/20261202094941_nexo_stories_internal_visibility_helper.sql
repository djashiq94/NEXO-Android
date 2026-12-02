-- Keep the arbitrary-viewer audience helper internal. Exposed clients can only
-- ask about their own story-feed results; helper calls remain available to the
-- SECURITY DEFINER feed, storage and view-count functions.
revoke all on function public.nexo_stories_can_view(uuid,uuid)
  from public, anon, authenticated;
