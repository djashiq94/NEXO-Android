\set ON_ERROR_STOP on
INSERT INTO public.profiles(id,account_status,first_name,last_name,username,profile_photo_url) VALUES
('00000000-0000-0000-0000-000000000001','active','Viewer','A','viewer_a','https://local.invalid/a.png'),
('00000000-0000-0000-0000-000000000002','active','Author','B','author_b','https://local.invalid/b.png'),
('00000000-0000-0000-0000-000000000003','active','Author','C','author_c','https://local.invalid/c.png');
INSERT INTO public.profile_privacy(user_id,profile_visibility,profile_locked,allow_name_discovery,allow_username_discovery) VALUES
('00000000-0000-0000-0000-000000000001','public',false,true,true),
('00000000-0000-0000-0000-000000000002','public',true,false,false),
('00000000-0000-0000-0000-000000000003','public',false,true,true);
INSERT INTO public.posts(id,author_id,content,visibility,created_at) VALUES
('00000000-0000-0000-0000-000000001001','00000000-0000-0000-0000-000000000002','B public','public','2026-12-01T10:00:00Z'),
('00000000-0000-0000-0000-000000001002','00000000-0000-0000-0000-000000000002','B friends','friends','2026-12-01T09:00:00Z'),
('00000000-0000-0000-0000-000000001003','00000000-0000-0000-0000-000000000002','B followers','followers','2026-12-01T08:00:00Z'),
('00000000-0000-0000-0000-000000001004','00000000-0000-0000-0000-000000000002','B only-me','only_me','2026-12-01T07:00:00Z'),
('00000000-0000-0000-0000-000000001005','00000000-0000-0000-0000-000000000003','C friends original','friends','2026-12-01T06:00:00Z'),
('00000000-0000-0000-0000-000000001007','00000000-0000-0000-0000-000000000001','A own only-me','only_me','2026-12-01T04:00:00Z');
INSERT INTO public.posts(id,author_id,content,visibility,shared_post_id,created_at) VALUES
('00000000-0000-0000-0000-000000001006','00000000-0000-0000-0000-000000000002','B repost of C','public','00000000-0000-0000-0000-000000001005','2026-12-01T05:00:00Z');
INSERT INTO public.post_reactions VALUES('00000000-0000-0000-0000-000000002001','00000000-0000-0000-0000-000000001001','00000000-0000-0000-0000-000000000001','like');
INSERT INTO public.post_comments(id,post_id,status) VALUES('00000000-0000-0000-0000-000000003001','00000000-0000-0000-0000-000000001001','active');
DO $tests$
DECLARE
 a uuid:='00000000-0000-0000-0000-000000000001'; b uuid:='00000000-0000-0000-0000-000000000002'; c uuid:='00000000-0000-0000-0000-000000000003';
 n bigint; r record; photo text;
 v_volatility "char"; v_security_definer boolean; v_config text[]; v_defaults smallint;
 v_output_names text[]; v_output_types text[];
 v_comment_id uuid; v_reacted boolean; v_reaction_count bigint;
BEGIN
 SELECT p.provolatile,p.prosecdef,p.proconfig,p.pronargdefaults
   INTO v_volatility,v_security_definer,v_config,v_defaults
   FROM pg_catalog.pg_proc p
   JOIN pg_catalog.pg_namespace ns ON ns.oid=p.pronamespace
  WHERE ns.nspname='public' AND p.proname='nexo_posts_get_feed'
    AND pg_catalog.oidvectortypes(p.proargtypes)='integer, integer';
 IF NOT FOUND THEN RAISE EXCEPTION 'legacy feed RPC missing from PostgreSQL catalog'; END IF;
 IF v_volatility<>'s' OR NOT v_security_definer OR v_defaults<>2
    OR NOT coalesce(v_config @> ARRAY['search_path=""']::text[],false) THEN
   RAISE EXCEPTION 'legacy feed execution contract changed: expected STABLE SECURITY DEFINER, empty search_path, and two defaults';
 END IF;
 SELECT array_agg(arg.arg_name ORDER BY arg.ordinality),
        array_agg(pg_catalog.format_type(arg.arg_type,NULL) ORDER BY arg.ordinality)
   INTO v_output_names,v_output_types
   FROM pg_catalog.pg_proc p
   JOIN pg_catalog.pg_namespace ns ON ns.oid=p.pronamespace
   CROSS JOIN LATERAL unnest(p.proargnames,p.proallargtypes,p.proargmodes)
        WITH ORDINALITY AS arg(arg_name,arg_type,arg_mode,ordinality)
  WHERE ns.nspname='public' AND p.proname='nexo_posts_get_feed'
    AND pg_catalog.oidvectortypes(p.proargtypes)='integer, integer'
    AND arg.arg_mode='t';
 IF v_output_names IS DISTINCT FROM ARRAY[
   'post_id','author_id','author_name','username','profile_photo_url','content',
   'visibility','created_at','reaction_count','comment_count','viewer_reaction'
 ]::text[] OR v_output_types IS DISTINCT FROM ARRAY[
   'uuid','uuid','text','text','text','text','text','timestamp with time zone',
   'bigint','bigint','text'
 ]::text[] THEN
   RAISE EXCEPTION 'legacy feed eleven-column PostgreSQL return contract changed';
 END IF;
 RAISE NOTICE 'PASS: PostgreSQL catalog signature, return columns, defaults, volatility, and security context';
 PERFORM pg_catalog.set_config('request.jwt.claim.sub',a::text,false);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF n<>0 THEN RAISE EXCEPTION 'locked non-friend saw public post'; END IF;
 RAISE NOTICE 'PASS: profile lock blocks non-friend';
 INSERT INTO public.friendships VALUES(a,b);
 SELECT profile_photo_url INTO photo FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF photo IS DISTINCT FROM 'https://local.invalid/b.png' THEN RAISE EXCEPTION 'friends profile photo hidden from friend'; END IF;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id IN ('00000000-0000-0000-0000-000000001001','00000000-0000-0000-0000-000000001002');
 IF n<>2 THEN RAISE EXCEPTION 'friend could not see locked profile posts'; END IF;
 INSERT INTO public.user_blocks VALUES(a,b);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE author_id=b;
 IF n<>0 THEN RAISE EXCEPTION 'blocked author remained visible'; END IF;
 DELETE FROM public.user_blocks WHERE blocker_id=a AND blocked_id=b;
 INSERT INTO public.user_blocks VALUES(b,a);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE author_id=b;
 IF n<>0 THEN RAISE EXCEPTION 'reverse-direction block did not hide author'; END IF;
 DELETE FROM public.user_blocks WHERE blocker_id=b AND blocked_id=a;
 RAISE NOTICE 'PASS: mutual block overrides friendship';
 DELETE FROM public.friendships WHERE user_one_id=a AND user_two_id=b;
 UPDATE public.profile_privacy SET profile_locked=false,profile_visibility='friends' WHERE user_id=b;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF n<>1 THEN RAISE EXCEPTION 'unlocked public post not visible to non-friend'; END IF;
 SELECT profile_photo_url INTO photo FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF photo IS NOT NULL THEN RAISE EXCEPTION 'friends-only profile photo exposed to non-friend'; END IF;
 UPDATE public.profile_privacy SET profile_visibility='public' WHERE user_id=b;
 SELECT profile_photo_url INTO photo FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF photo IS DISTINCT FROM 'https://local.invalid/b.png' THEN RAISE EXCEPTION 'public profile photo hidden from non-friend'; END IF;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id IN ('00000000-0000-0000-0000-000000001002','00000000-0000-0000-0000-000000001003','00000000-0000-0000-0000-000000001004');
 IF n<>0 THEN RAISE EXCEPTION 'restricted audience leaked'; END IF;
 INSERT INTO public.friendships VALUES(a,b);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001002';
 IF n<>1 THEN RAISE EXCEPTION 'friends audience denied'; END IF;
 INSERT INTO public.user_follows VALUES(a,b);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001003';
 IF n<>1 THEN RAISE EXCEPTION 'followers audience denied'; END IF;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001004';
 IF n<>0 THEN RAISE EXCEPTION 'only-me post leaked'; END IF;
 RAISE NOTICE 'PASS: friends/followers/only-me audience';
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001006';
 IF n<>0 THEN RAISE EXCEPTION 'repost bypassed inaccessible original'; END IF;
 INSERT INTO public.friendships VALUES(a,c);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001006';
 IF n<>1 THEN RAISE EXCEPTION 'repost stayed hidden after original became visible'; END IF;
 RAISE NOTICE 'PASS: recursive shared-original visibility';
 SELECT * INTO r FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF NOT FOUND OR r.author_name<>'NEXO member' OR r.username IS NOT NULL THEN RAISE EXCEPTION 'discovery flags not applied'; END IF;
 IF r.reaction_count<>1 OR r.comment_count<>1 OR r.viewer_reaction<>'like' THEN RAISE EXCEPTION 'legacy aggregates changed'; END IF;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001007';
 IF n<>1 THEN RAISE EXCEPTION 'owner could not see own only-me post'; END IF;
 PERFORM pg_catalog.set_config('request.jwt.claim.sub',b::text,false);
 SELECT profile_photo_url INTO photo FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF photo IS DISTINCT FROM 'https://local.invalid/b.png' THEN RAISE EXCEPTION 'owner profile photo hidden from owner'; END IF;
 PERFORM pg_catalog.set_config('request.jwt.claim.sub',a::text,false);
 RAISE NOTICE 'PASS: discovery redaction, profile-photo visibility, aggregates, and owner-only visibility';
 UPDATE public.profiles SET account_status='suspended' WHERE id=b;
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE author_id=b;
 IF n<>0 THEN RAISE EXCEPTION 'inactive author visible'; END IF;
 UPDATE public.profiles SET account_status='active' WHERE id=b;
 UPDATE public.posts SET deleted_at=now() WHERE id='00000000-0000-0000-0000-000000001001';
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0) WHERE post_id='00000000-0000-0000-0000-000000001001';
 IF n<>0 THEN RAISE EXCEPTION 'deleted post visible'; END IF;
 RAISE NOTICE 'PASS: inactive author and deleted post';
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(0,-10);
 IF n<>1 THEN RAISE EXCEPTION 'pagination clamp changed'; END IF;
 PERFORM pg_catalog.set_config('request.jwt.claim.sub','',false);
 SELECT count(*) INTO n FROM public.nexo_posts_get_feed(30,0);
 IF n<>0 THEN RAISE EXCEPTION 'anonymous feed returned rows'; END IF;
 IF NOT pg_catalog.has_function_privilege('authenticated','public.nexo_posts_get_feed(integer,integer)','EXECUTE') THEN RAISE EXCEPTION 'authenticated EXECUTE missing'; END IF;
 IF pg_catalog.has_function_privilege('anon','public.nexo_posts_get_feed(integer,integer)','EXECUTE') THEN RAISE EXCEPTION 'anon EXECUTE retained'; END IF;
 IF NOT pg_catalog.has_function_privilege('service_role','public.nexo_posts_get_feed(integer,integer)','EXECUTE') THEN RAISE EXCEPTION 'service_role EXECUTE missing from legacy feed'; END IF;
 IF NOT pg_catalog.has_function_privilege('service_role','public.nexo_posts_add_comment(uuid,text)','EXECUTE') THEN RAISE EXCEPTION 'service_role EXECUTE missing from comment RPC'; END IF;
 IF NOT pg_catalog.has_function_privilege('service_role','public.nexo_posts_toggle_reaction(uuid,text)','EXECUTE') THEN RAISE EXCEPTION 'service_role EXECUTE missing from reaction RPC'; END IF;
 RAISE NOTICE 'PASS: anonymous denial and authenticated/service-role grants';

 -- SECURITY DEFINER must reject an inactive viewer, not merely filter inactive authors.
 PERFORM pg_catalog.set_config('request.jwt.claim.sub',a::text,false);
 UPDATE public.profiles SET account_status='suspended' WHERE id=a;
 BEGIN
   PERFORM * FROM public.nexo_posts_get_feed(30,0);
   RAISE EXCEPTION 'inactive viewer unexpectedly accessed the legacy feed';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: inactive viewer denied';
 END;
 UPDATE public.profiles SET account_status='active' WHERE id=a;

 -- Post reactions and comment creation must share the same visibility boundary.
 SELECT public.nexo_posts_add_comment('00000000-0000-0000-0000-000000001002',
   'legacy feed fixture interaction check') INTO v_comment_id;
 IF v_comment_id IS NULL THEN RAISE EXCEPTION 'visible post comment was not created'; END IF;
 SELECT reacted,reaction_count INTO v_reacted,v_reaction_count
   FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','like');
 IF v_reacted IS DISTINCT FROM true OR v_reaction_count<>1 THEN
   RAISE EXCEPTION 'post reaction creation contract changed';
 END IF;
 SELECT reacted,reaction_count INTO v_reacted,v_reaction_count
   FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','love');
 IF v_reacted IS DISTINCT FROM true OR v_reaction_count<>1 THEN
   RAISE EXCEPTION 'post reaction replacement contract changed';
 END IF;
 SELECT reacted,reaction_count INTO v_reacted,v_reaction_count
   FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','love');
 IF v_reacted IS DISTINCT FROM false OR v_reaction_count<>0 THEN
   RAISE EXCEPTION 'post reaction removal contract changed';
 END IF;
 RAISE NOTICE 'PASS: visible post comment and reaction toggle contracts';

 DELETE FROM public.friendships WHERE user_one_id=a AND user_two_id=b;
 UPDATE public.profile_privacy SET profile_locked=true WHERE user_id=b;
 BEGIN
   PERFORM public.nexo_posts_add_comment('00000000-0000-0000-0000-000000001002','must be denied');
   RAISE EXCEPTION 'locked profile post comment unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: profile lock blocks comment creation';
 END;
 BEGIN
   PERFORM * FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','wow');
   RAISE EXCEPTION 'locked profile post reaction unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: profile lock blocks post reaction';
 END;
 UPDATE public.profile_privacy SET profile_locked=false WHERE user_id=b;
 INSERT INTO public.friendships VALUES(a,b);

 INSERT INTO public.user_blocks VALUES(a,b);
 BEGIN
   PERFORM public.nexo_posts_add_comment('00000000-0000-0000-0000-000000001002','must be denied');
   RAISE EXCEPTION 'blocked post comment unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: mutual block blocks comment creation';
 END;
 BEGIN
   PERFORM * FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','wow');
   RAISE EXCEPTION 'blocked post reaction unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: mutual block blocks post reaction';
 END;
 DELETE FROM public.user_blocks WHERE blocker_id=a AND blocked_id=b;

 DELETE FROM public.friendships WHERE user_one_id=a AND user_two_id=c;
 BEGIN
   PERFORM public.nexo_posts_add_comment('00000000-0000-0000-0000-000000001006','must be denied');
   RAISE EXCEPTION 'repost with hidden source comment unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: hidden shared source blocks comment creation';
 END;
 BEGIN
   PERFORM * FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001006','wow');
   RAISE EXCEPTION 'repost with hidden source reaction unexpectedly succeeded';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: hidden shared source blocks post reaction';
 END;
 INSERT INTO public.friendships VALUES(a,c);

 UPDATE public.profiles SET account_status='suspended' WHERE id=a;
 BEGIN
   PERFORM public.nexo_posts_add_comment('00000000-0000-0000-0000-000000001002','must be denied');
   RAISE EXCEPTION 'inactive viewer unexpectedly created a comment';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: inactive viewer denied comment creation';
 END;
 BEGIN
   PERFORM * FROM public.nexo_posts_toggle_reaction('00000000-0000-0000-0000-000000001002','wow');
   RAISE EXCEPTION 'inactive viewer unexpectedly reacted to a post';
 EXCEPTION WHEN insufficient_privilege THEN
   RAISE NOTICE 'PASS: inactive viewer denied post reaction';
 END;
 UPDATE public.profiles SET account_status='active' WHERE id=a;
END;
$tests$;
