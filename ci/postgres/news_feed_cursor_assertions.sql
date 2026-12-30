\set ON_ERROR_STOP on

DO $cursor_tests$
DECLARE
  viewer_id uuid := '00000000-0000-0000-0000-000000000004';
  viewer_two_id uuid := '00000000-0000-0000-0000-000000000010';
  friend_id uuid := '00000000-0000-0000-0000-000000000005';
  locked_id uuid := '00000000-0000-0000-0000-000000000006';
  follower_id uuid := '00000000-0000-0000-0000-000000000007';
  blocked_id uuid := '00000000-0000-0000-0000-000000000008';
  snoozed_id uuid := '00000000-0000-0000-0000-000000000009';
  p1 uuid := '00000000-0000-0000-0000-000000004001';
  p2 uuid := '00000000-0000-0000-0000-000000004002';
  p3 uuid := '00000000-0000-0000-0000-000000004003';
  p4 uuid := '00000000-0000-0000-0000-000000004004';
  p_hidden uuid := '00000000-0000-0000-0000-000000004005';
  p_locked uuid := '00000000-0000-0000-0000-000000004006';
  p_blocked uuid := '00000000-0000-0000-0000-000000004007';
  p_repost uuid := '00000000-0000-0000-0000-000000004008';
  p_following uuid := '00000000-0000-0000-0000-000000004009';
  p_snoozed uuid := '00000000-0000-0000-0000-000000004010';
  page_one_ids uuid[];
  page_two_ids uuid[];
  page_has_more boolean;
  legacy_ids uuid[];
  cursor_ids uuid[];
  cursor_row record;
  page_two_ranked_at timestamptz;
BEGIN
  INSERT INTO public.profiles(id,account_status,first_name,last_name,username,profile_photo_url)
  VALUES
    (viewer_id,'active','Cursor','Viewer','cursor_viewer','https://local.invalid/cursor-viewer.png'),
    (friend_id,'active','Cursor','Friend','cursor_friend','https://local.invalid/cursor-friend.png'),
    (locked_id,'active','Locked','Author','cursor_locked','https://local.invalid/cursor-locked.png'),
    (follower_id,'active','Followed','Author','cursor_followed','https://local.invalid/cursor-followed.png'),
    (blocked_id,'active','Blocked','Author','cursor_blocked','https://local.invalid/cursor-blocked.png'),
    (snoozed_id,'active','Snoozed','Author','cursor_snoozed','https://local.invalid/cursor-snoozed.png'),
    (viewer_two_id,'active','Second','Viewer','cursor_viewer_two','https://local.invalid/cursor-viewer-two.png');

  INSERT INTO public.profile_privacy(user_id,profile_visibility,profile_locked,allow_name_discovery,allow_username_discovery)
  VALUES
    (viewer_id,'public',false,true,true),
    (friend_id,'public',false,true,true),
    (locked_id,'public',true,true,true),
    (follower_id,'public',false,true,true),
    (blocked_id,'public',false,true,true),
    (snoozed_id,'public',false,true,true),
    (viewer_two_id,'public',false,true,true);

  INSERT INTO public.friendships(user_one_id,user_two_id) VALUES(viewer_id,friend_id);
  INSERT INTO public.user_follows(follower_id,following_id) VALUES(viewer_id,follower_id);
  INSERT INTO public.user_blocks(blocker_id,blocked_id) VALUES(viewer_id,blocked_id);

  INSERT INTO public.posts(id,author_id,content,visibility,created_at)
  VALUES
    (p1,friend_id,'cursor page 1','public','2026-12-30T03:59:00Z'),
    (p2,friend_id,'cursor page 2','public','2026-12-30T03:58:00Z'),
    (p3,friend_id,'cursor page 3','public','2026-12-30T03:57:00Z'),
    (p4,friend_id,'cursor page 4','public','2026-12-30T03:56:00Z'),
    (p_hidden,friend_id,'hidden by viewer','public','2026-12-30T03:55:00Z'),
    (p_locked,locked_id,'locked profile post','public','2026-12-30T03:54:00Z'),
    (p_blocked,blocked_id,'blocked author post','public','2026-12-30T03:53:00Z'),
    (p_following,follower_id,'following scope post','public','2026-12-30T03:52:00Z'),
    (p_snoozed,snoozed_id,'snoozed author post','public','2026-12-30T03:51:00Z');

  INSERT INTO public.posts(id,author_id,content,visibility,shared_post_id,created_at)
  VALUES(p_repost,friend_id,'repost of locked source','public',p_locked,'2026-12-30T03:50:00Z');

  INSERT INTO public.feed_member_favorites(viewer_id,member_id) VALUES(viewer_id,friend_id);
  INSERT INTO public.feed_post_feedback(viewer_id,post_id,action) VALUES(viewer_id,p_hidden,'hide');
  INSERT INTO public.feed_member_snoozes(viewer_id,member_id,snoozed_until)
  VALUES(viewer_id,snoozed_id,'2099-01-01T00:00:00Z');

  PERFORM pg_catalog.set_config('request.jwt.claim.sub',viewer_id::text,false);

  -- Timestamp/ID keyset: exact pages, no duplicates, correct has_more.
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC),
         bool_and(q.page_has_more)
    INTO page_one_ids,page_has_more
    FROM public.nexo_posts_get_feed_cursor('latest',2,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF page_one_ids IS DISTINCT FROM ARRAY[p1,p2]::uuid[] OR page_has_more IS DISTINCT FROM true THEN
    RAISE EXCEPTION 'latest first page or has_more contract changed';
  END IF;

  SELECT * INTO cursor_row
    FROM public.nexo_posts_get_feed_cursor('latest',2,NULL,NULL,NULL,NULL,NULL,NULL)
    LIMIT 1;
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC),
         bool_and(q.page_has_more)
    INTO page_two_ids,page_has_more
    FROM public.nexo_posts_get_feed_cursor(
      'latest',3,NULL,NULL,NULL,cursor_row.next_cursor_created_at,
      cursor_row.next_cursor_post_id,NULL
    ) q;
  IF page_two_ids IS DISTINCT FROM ARRAY[p3,p4,p_following]::uuid[]
     OR page_has_more IS DISTINCT FROM false THEN
    RAISE EXCEPTION 'latest second page duplicated, skipped, or misreported has_more';
  END IF;
  RAISE NOTICE 'PASS: latest timestamp/ID pagination and terminal page';

  -- Recommended ranking: favorites first; the same ranking snapshot must flow
  -- through the cursor and keep the next page in the same ordering domain.
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC),
         bool_and(q.page_has_more)
    INTO page_one_ids,page_has_more
    FROM public.nexo_posts_get_feed_cursor('all',4,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF page_one_ids IS DISTINCT FROM ARRAY[p1,p2,p3,p4]::uuid[]
     OR page_has_more IS DISTINCT FROM true THEN
    RAISE EXCEPTION 'recommended first page priority/order contract changed';
  END IF;
  SELECT * INTO cursor_row
    FROM public.nexo_posts_get_feed_cursor('all',4,NULL,NULL,NULL,NULL,NULL,NULL)
    LIMIT 1;
  IF cursor_row.next_cursor_ranked_at IS NULL THEN
    RAISE EXCEPTION 'recommended page did not return a ranking snapshot';
  END IF;

  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC),
         bool_and(q.page_has_more),
         min(q.next_cursor_ranked_at)
    INTO page_two_ids,page_has_more,page_two_ranked_at
    FROM public.nexo_posts_get_feed_cursor(
      'all',4,cursor_row.next_cursor_score,cursor_row.next_cursor_favorite_priority,
      cursor_row.next_cursor_feedback_priority,cursor_row.next_cursor_created_at,
      cursor_row.next_cursor_post_id,cursor_row.next_cursor_ranked_at
    ) q;
  IF page_two_ids IS DISTINCT FROM ARRAY[p_following]::uuid[]
     OR page_has_more IS DISTINCT FROM false THEN
    RAISE EXCEPTION 'recommended second page duplicated, skipped, or misreported has_more';
  END IF;
  IF page_two_ranked_at IS DISTINCT FROM cursor_row.next_cursor_ranked_at THEN
    RAISE EXCEPTION 'recommended ranking snapshot changed across pages';
  END IF;
  RAISE NOTICE 'PASS: recommended priority ordering, keyset continuation, and ranking snapshot';

  -- Each remaining scope must enforce its own relationship boundary.
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO page_one_ids
    FROM public.nexo_posts_get_feed_cursor('friends',50,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF page_one_ids IS DISTINCT FROM ARRAY[p1,p2,p3,p4]::uuid[] THEN
    RAISE EXCEPTION 'friends scope leaked a non-friend or hid a friend';
  END IF;

  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO page_one_ids
    FROM public.nexo_posts_get_feed_cursor('following',50,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF page_one_ids IS DISTINCT FROM ARRAY[p_following]::uuid[] THEN
    RAISE EXCEPTION 'following scope leaked a non-followed member or hid a followed member';
  END IF;

  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO page_one_ids
    FROM public.nexo_posts_get_feed_cursor('favorites',50,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF page_one_ids IS DISTINCT FROM ARRAY[p1,p2,p3,p4]::uuid[] THEN
    RAISE EXCEPTION 'favorites scope did not restrict results to favorited members';
  END IF;
  RAISE NOTICE 'PASS: friends/following/favorites scope boundaries';

  -- Hidden posts, snoozes, profile locks, blocks and hidden repost sources
  -- must not leak into any recommended page.
  IF EXISTS (
    SELECT 1 FROM public.nexo_posts_get_feed_cursor('all',50,NULL,NULL,NULL,NULL,NULL,NULL) q
    WHERE q.post_id IN (p_hidden,p_locked,p_blocked,p_repost,p_snoozed)
  ) THEN
    RAISE EXCEPTION 'hidden, snoozed, locked, blocked, or inaccessible repost leaked';
  END IF;
  RAISE NOTICE 'PASS: hidden/snoozed/profile-lock/block/shared-source privacy';

  -- Compare both RPCs over the same post matrix for two synthetic viewers.
  -- Hide/snooze are cursor-only controls, so remove them after their negative
  -- cases above to compare the shared audience/lock/block visibility boundary.
  DELETE FROM public.feed_post_feedback AS feedback
   WHERE feedback.viewer_id='00000000-0000-0000-0000-000000000004';
  DELETE FROM public.feed_member_snoozes AS snooze
   WHERE snooze.viewer_id='00000000-0000-0000-0000-000000000004';

  PERFORM pg_catalog.set_config('request.jwt.claim.sub',viewer_id::text,false);
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO legacy_ids
    FROM public.nexo_posts_get_feed(50,0) q;
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO cursor_ids
    FROM public.nexo_posts_get_feed_cursor('latest',50,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF legacy_ids IS DISTINCT FROM cursor_ids THEN
    RAISE EXCEPTION 'legacy and cursor RPC visibility diverged for first synthetic viewer';
  END IF;

  PERFORM pg_catalog.set_config('request.jwt.claim.sub',viewer_two_id::text,false);
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO legacy_ids
    FROM public.nexo_posts_get_feed(50,0) q;
  SELECT array_agg(q.post_id ORDER BY q.created_at DESC,q.post_id DESC)
    INTO cursor_ids
    FROM public.nexo_posts_get_feed_cursor('latest',50,NULL,NULL,NULL,NULL,NULL,NULL) q;
  IF legacy_ids IS DISTINCT FROM cursor_ids THEN
    RAISE EXCEPTION 'legacy and cursor RPC visibility diverged for second synthetic viewer';
  END IF;
  RAISE NOTICE 'PASS: legacy/cursor visibility parity for the same two-viewer post matrix';

  PERFORM pg_catalog.set_config('request.jwt.claim.sub',viewer_id::text,false);

  -- Partial and cross-scope cursors must be rejected with SQLSTATE 22023.
  BEGIN
    PERFORM * FROM public.nexo_posts_get_feed_cursor('all',2,1.0,NULL,NULL,NULL,NULL,NULL);
    RAISE EXCEPTION 'partial recommended cursor unexpectedly accepted';
  EXCEPTION WHEN invalid_parameter_value THEN
    NULL;
  END;
  BEGIN
    PERFORM * FROM public.nexo_posts_get_feed_cursor('latest',2,1.0,NULL,NULL,NULL,NULL,NULL);
    RAISE EXCEPTION 'ranked cursor unexpectedly accepted by latest scope';
  EXCEPTION WHEN invalid_parameter_value THEN
    NULL;
  END;
  BEGIN
    PERFORM * FROM public.nexo_posts_get_feed_cursor('unknown',2,NULL,NULL,NULL,NULL,NULL,NULL);
    RAISE EXCEPTION 'invalid feed scope unexpectedly accepted';
  EXCEPTION WHEN invalid_parameter_value THEN
    NULL;
  END;
  BEGIN
    PERFORM * FROM public.nexo_posts_get_feed_cursor('latest',0,NULL,NULL,NULL,NULL,NULL,NULL);
    RAISE EXCEPTION 'invalid feed page size unexpectedly accepted';
  EXCEPTION WHEN invalid_parameter_value THEN
    NULL;
  END;
  RAISE NOTICE 'PASS: cursor validation rejects incomplete, cross-scope, and invalid requests';

  UPDATE public.profiles SET account_status='suspended' WHERE id=viewer_id;
  BEGIN
    PERFORM * FROM public.nexo_posts_get_feed_cursor('latest',10,NULL,NULL,NULL,NULL,NULL,NULL);
    RAISE EXCEPTION 'inactive cursor viewer unexpectedly accessed the feed';
  EXCEPTION WHEN insufficient_privilege THEN
    NULL;
  END;
  RAISE NOTICE 'PASS: cursor RPC rejects inactive viewer';
END;
$cursor_tests$;
