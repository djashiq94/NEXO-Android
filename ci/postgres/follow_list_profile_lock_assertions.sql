\set ON_ERROR_STOP on
INSERT INTO public.profiles(id,account_status,member_id,username,first_name,last_name,profile_photo_url) VALUES
 ('10000000-0000-0000-0000-000000000001','active',1,'viewer','Viewer','A','https://local.invalid/a'),
 ('10000000-0000-0000-0000-000000000002','active',2,'locked_owner','Locked','Owner','https://local.invalid/b'),
 ('10000000-0000-0000-0000-000000000003','active',3,'listed','Listed','Member','https://local.invalid/c'),
 ('10000000-0000-0000-0000-000000000004','active',4,'inactive','Inactive','Member','https://local.invalid/d');
INSERT INTO public.profile_privacy(user_id,profile_locked,friend_list_visibility,profile_visibility,allow_username_discovery,allow_name_discovery) VALUES
 ('10000000-0000-0000-0000-000000000001',false,'public','public',true,true),
 ('10000000-0000-0000-0000-000000000002',true,'public','public',false,false),
 ('10000000-0000-0000-0000-000000000003',false,'public','friends',false,false),
 ('10000000-0000-0000-0000-000000000004',false,'public','public',true,true);
INSERT INTO public.user_follows(follower_id,following_id) VALUES
 ('10000000-0000-0000-0000-000000000003','10000000-0000-0000-0000-000000000002'),
 ('10000000-0000-0000-0000-000000000002','10000000-0000-0000-0000-000000000003'),
 ('10000000-0000-0000-0000-000000000004','10000000-0000-0000-0000-000000000002');

DO $tests$
DECLARE
 a uuid:='10000000-0000-0000-0000-000000000001';
 b uuid:='10000000-0000-0000-0000-000000000002';
 c uuid:='10000000-0000-0000-0000-000000000003';
 d uuid:='10000000-0000-0000-0000-000000000004';
 n bigint; r record; v_blocked boolean;
BEGIN
 PERFORM pg_catalog.set_config('request.jwt.claim.sub',a::text,true);
 IF NOT public.nexo_profile_lock_blocks_view(b,a) THEN
  RAISE EXCEPTION 'fixture invalid: non-friend viewer should be blocked by profile-lock helper';
 END IF;
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'followers');
  RAISE EXCEPTION 'locked non-friend unexpectedly received followers list';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'following');
  RAISE EXCEPTION 'locked non-friend unexpectedly received following list';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 RAISE NOTICE 'PASS: profile lock denies both follow-list directions for non-friend';

 INSERT INTO public.friendships VALUES(a,b);
 IF public.nexo_profile_lock_blocks_view(b,a) THEN
  RAISE EXCEPTION 'eligible friend should pass profile-lock helper';
 END IF;
 SELECT count(*) INTO n FROM public.nexo_get_member_follow_list(b,'followers');
 IF n<>2 THEN RAISE EXCEPTION 'eligible friend should receive both active followers, got %',n; END IF;
 RAISE NOTICE 'PASS: eligible friend retains list access and inactive listed accounts are filtered';
 DELETE FROM public.friendships WHERE user_one_id=a AND user_two_id=b;

 -- Independent audience restrictions still apply when the target is not locked.
 UPDATE public.profile_privacy SET profile_locked=false,friend_list_visibility='friends' WHERE user_id=b;
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'followers');
  RAISE EXCEPTION 'friends-only list unexpectedly allowed non-friend';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 INSERT INTO public.friendships VALUES(a,b);
 UPDATE public.profile_privacy SET friend_list_visibility='custom' WHERE user_id=b;
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'followers');
  RAISE EXCEPTION 'custom list unexpectedly allowed non-member';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 INSERT INTO public.friend_list_custom_audience VALUES(b,a);
 SELECT count(*) INTO n FROM public.nexo_get_member_follow_list(b,'followers');
 IF n<>2 THEN RAISE EXCEPTION 'custom audience member should see both active followers, got %',n; END IF;
 RAISE NOTICE 'PASS: friends and custom audience gates remain effective';
 DELETE FROM public.friendships WHERE user_one_id=a AND user_two_id=b;
 DELETE FROM public.friend_list_custom_audience WHERE owner_user_id=b AND viewer_user_id=a;

 -- Restore public audience and locked target for reciprocal block checks.
 UPDATE public.profile_privacy SET profile_locked=true,friend_list_visibility='public' WHERE user_id=b;
 INSERT INTO public.user_blocks VALUES(a,b);
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'followers');
  RAISE EXCEPTION 'viewer-to-target block unexpectedly allowed list';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 DELETE FROM public.user_blocks WHERE blocker_id=a AND blocked_id=b;
 INSERT INTO public.user_blocks VALUES(b,a);
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'following');
  RAISE EXCEPTION 'target-to-viewer block unexpectedly allowed list';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 DELETE FROM public.user_blocks WHERE blocker_id=b AND blocked_id=a;
 RAISE NOTICE 'PASS: both block directions suppress follow-list access';

 -- Listed-user field redaction remains in force for rows returned by the vulnerable source.
 UPDATE public.profile_privacy SET profile_locked=false,friend_list_visibility='public' WHERE user_id=b;
 SELECT * INTO r FROM public.nexo_get_member_follow_list(b,'followers') WHERE user_id=c;
 IF NOT FOUND THEN RAISE EXCEPTION 'expected active listed user missing'; END IF;
 IF r.username IS NOT NULL OR r.first_name IS NOT NULL OR r.last_name IS NOT NULL THEN
  RAISE EXCEPTION 'listed-user discovery redaction failed';
 END IF;
 IF r.profile_photo_url IS NOT NULL THEN RAISE EXCEPTION 'friends-only listed profile photo exposed'; END IF;
 IF r.bio IS NOT NULL OR r.city IS NOT NULL OR r.hometown IS NOT NULL THEN
  RAISE EXCEPTION 'unavailable optional fields unexpectedly populated';
 END IF;
 RAISE NOTICE 'PASS: listed-member field redaction and profile-photo visibility';
 
 UPDATE public.profiles SET account_status='suspended' WHERE id=b;
 BEGIN
  PERFORM * FROM public.nexo_get_member_follow_list(b,'followers');
  RAISE EXCEPTION 'inactive target unexpectedly allowed list';
 EXCEPTION WHEN raise_exception THEN
  IF SQLERRM<>'Member follow list is unavailable.' THEN RAISE; END IF;
 END;
 RAISE NOTICE 'PASS: inactive target is unavailable';
END;
$tests$;
