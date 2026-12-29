-- NEXO Messenger poll/location authorization fixture.
-- Execute against the destination as postgres. All synthetic rows are rolled back.
BEGIN;
DO $$
DECLARE
  a uuid; b uuid;
  group_id uuid := gen_random_uuid();
  direct_id uuid := gen_random_uuid();
  poll_id uuid; close_poll_id uuid; option_id uuid; location_id uuid;
  rows_count integer;
BEGIN
  SELECT id INTO a FROM public.profiles WHERE account_status='active' ORDER BY joined_at, id LIMIT 1;
  SELECT id INTO b FROM public.profiles WHERE account_status='active' AND id <> a ORDER BY joined_at, id LIMIT 1;
  IF a IS NULL OR b IS NULL THEN RAISE EXCEPTION 'Need two active profiles'; END IF;

  INSERT INTO public.conversations(id,conversation_type,title,created_by) VALUES(group_id,'group','NEXO transactional auth test',a);
  INSERT INTO public.conversation_members(conversation_id,user_id,member_role)
  VALUES(group_id,a,'admin'),(group_id,b,'member');

  PERFORM set_config('request.jwt.claims', json_build_object('sub',a::text,'role','authenticated')::text,true);
  SET LOCAL ROLE authenticated;
  poll_id := public.nexo_messaging_create_poll(group_id,'Transactional poll',ARRAY['Yes','No'],false,NULL);
  SET LOCAL ROLE postgres;
  SELECT id INTO option_id FROM public.message_poll_options WHERE message_id=poll_id ORDER BY option_index LIMIT 1;

  UPDATE public.conversation_members SET left_at=now() WHERE conversation_id=group_id AND user_id=b;
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_poll(poll_id);
  IF rows_count <> 0 THEN RAISE EXCEPTION 'non-member poll read returned % rows',rows_count; END IF;
  BEGIN
    PERFORM public.nexo_messaging_vote_poll(poll_id,option_id);
    RAISE EXCEPTION 'non-member poll vote unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'non-member poll vote unexpectedly succeeded' THEN RAISE; END IF;
  END;

  SET LOCAL ROLE postgres;
  UPDATE public.conversation_members SET left_at=NULL WHERE conversation_id=group_id AND user_id=b;
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',a::text,'role','authenticated')::text,true);
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_poll(poll_id);
  IF rows_count <> 2 THEN RAISE EXCEPTION 'active member poll read returned % rows',rows_count; END IF;
  PERFORM public.nexo_messaging_vote_poll(poll_id,option_id);
  SET LOCAL ROLE postgres;
  IF NOT EXISTS (
    SELECT 1 FROM realtime.messages rm
    WHERE rm.topic='conversation-poll:' || group_id::text
      AND rm.event='messenger_poll_changed'
      AND rm.private IS TRUE
      AND rm.payload->>'message_id'=poll_id::text
      AND NOT (rm.payload ? 'user_id')
      AND NOT (rm.payload ? 'latitude')
      AND NOT (rm.payload ? 'longitude')
  ) THEN RAISE EXCEPTION 'poll vote did not emit a private, sanitized broadcast'; END IF;
  SET LOCAL ROLE authenticated;

  close_poll_id := public.nexo_messaging_create_poll(group_id,'Close authorization?',ARRAY['Keep','Close'],false,NULL);
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  BEGIN
    PERFORM public.nexo_messaging_close_poll(close_poll_id);
    RAISE EXCEPTION 'non-creator close unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'non-creator close unexpectedly succeeded' THEN RAISE; END IF;
  END;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',a::text,'role','authenticated')::text,true);
  IF NOT public.nexo_messaging_close_poll(close_poll_id) THEN
    RAISE EXCEPTION 'creator close returned false';
  END IF;
  SET LOCAL ROLE postgres;
  IF NOT EXISTS (
    SELECT 1 FROM realtime.messages rm
    WHERE rm.topic='conversation-poll:' || group_id::text
      AND rm.event='messenger_poll_changed'
      AND rm.private IS TRUE
      AND rm.payload->>'message_id'=close_poll_id::text
  ) THEN RAISE EXCEPTION 'poll close did not emit a private state broadcast'; END IF;
  SET LOCAL ROLE authenticated;

  direct_id := gen_random_uuid();
  SET LOCAL ROLE postgres;
  INSERT INTO public.conversations(id,conversation_type,created_by) VALUES(direct_id,'direct',a);
  INSERT INTO public.conversation_members(conversation_id,user_id,member_role) VALUES(direct_id,a,'admin'),(direct_id,b,'member');
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',a::text,'role','authenticated')::text,true);
  BEGIN
    PERFORM public.nexo_messaging_create_poll(direct_id,'Direct poll',ARRAY['A','B'],false,NULL);
    RAISE EXCEPTION 'direct-chat poll creation unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'direct-chat poll creation unexpectedly succeeded' THEN RAISE; END IF;
  END;
  BEGIN
    PERFORM public.nexo_messaging_create_poll(group_id,'One option',ARRAY['A'],false,NULL);
    RAISE EXCEPTION 'one-option poll unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'one-option poll unexpectedly succeeded' THEN RAISE; END IF;
  END;
  BEGIN
    PERFORM public.nexo_messaging_create_poll(group_id,'Eleven options',ARRAY['1','2','3','4','5','6','7','8','9','10','11'],false,NULL);
    RAISE EXCEPTION 'eleven-option poll unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'eleven-option poll unexpectedly succeeded' THEN RAISE; END IF;
  END;

  PERFORM set_config('request.jwt.claims', json_build_object('sub',a::text,'role','authenticated')::text,true);
  location_id := public.nexo_messaging_send_location(group_id,23.8103,90.4125,15,300);
  SET LOCAL ROLE postgres;
  IF NOT EXISTS (
    SELECT 1 FROM realtime.messages rm
    WHERE rm.topic='conversation-poll:' || group_id::text
      AND rm.event='messenger_location_changed'
      AND rm.private IS TRUE
      AND rm.payload->>'message_id'=location_id::text
      AND NOT (rm.payload ? 'latitude')
      AND NOT (rm.payload ? 'longitude')
  ) THEN RAISE EXCEPTION 'location insert did not emit a private, coordinate-free broadcast'; END IF;
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  SELECT count(*) INTO rows_count
  FROM public.nexo_messaging_get_location(location_id)
  WHERE latitude=23.8103 AND longitude=90.4125;
  IF rows_count <> 1 THEN RAISE EXCEPTION 'active group member could not read the shared location coordinates'; END IF;

  -- An active group member who is removed must lose coordinate access immediately.
  SET LOCAL ROLE postgres;
  UPDATE public.conversation_members SET left_at=now()
  WHERE conversation_id=group_id AND user_id=b;
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_location(location_id);
  IF rows_count <> 0 THEN RAISE EXCEPTION 'non-member location returned % rows',rows_count; END IF;

  -- Restore membership only to isolate the independent TTL-expiry assertion.
  SET LOCAL ROLE postgres;
  UPDATE public.conversation_members SET left_at=NULL
  WHERE conversation_id=group_id AND user_id=b;
  UPDATE public.message_locations SET expires_at=now()-interval '1 minute' WHERE message_id=location_id;
  UPDATE public.messages SET expires_at=now()-interval '1 minute' WHERE id=location_id;
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_location(location_id);
  IF rows_count <> 0 THEN RAISE EXCEPTION 'expired location returned % rows',rows_count; END IF;

  SET LOCAL ROLE postgres;
  INSERT INTO public.user_blocks(blocker_id,blocked_id) VALUES(a,b);
  SET LOCAL ROLE authenticated;
  PERFORM set_config('request.jwt.claims', json_build_object('sub',b::text,'role','authenticated')::text,true);
  BEGIN
    PERFORM public.nexo_messaging_vote_poll(poll_id,option_id);
    RAISE EXCEPTION 'blocked-member vote unexpectedly succeeded';
  EXCEPTION WHEN OTHERS THEN
    IF SQLERRM = 'blocked-member vote unexpectedly succeeded' THEN RAISE; END IF;
  END;
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_poll(poll_id);
  IF rows_count <> 0 THEN RAISE EXCEPTION 'blocked member returned % poll rows',rows_count; END IF;

  SET LOCAL ROLE postgres;
  UPDATE public.conversation_members SET left_at=now() WHERE conversation_id=group_id AND user_id=b;
  SET LOCAL ROLE authenticated;
  SELECT count(*) INTO rows_count FROM public.nexo_messaging_get_poll(poll_id);
  IF rows_count <> 0 THEN RAISE EXCEPTION 'removed member returned % poll rows',rows_count; END IF;

  RAISE NOTICE 'MESSENGER_POLL_LOCATION_TRANSACTIONAL_TEST: PASS';
END $$;
ROLLBACK;