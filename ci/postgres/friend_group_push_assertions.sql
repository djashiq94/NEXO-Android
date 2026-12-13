\set ON_ERROR_STOP on

INSERT INTO public.profiles (id, account_status, first_name, last_name) VALUES
    ('00000000-0000-0000-0000-000000000001', 'active', 'Account', 'A'),
    ('00000000-0000-0000-0000-000000000002', 'active', 'Account', 'B');

INSERT INTO public.notification_preferences (
    user_id, friend_requests_enabled, group_notifications_enabled
) VALUES
    ('00000000-0000-0000-0000-000000000001', true, true),
    ('00000000-0000-0000-0000-000000000002', true, true);

INSERT INTO public.user_devices (id, user_id, is_active) VALUES
    ('00000000-0000-0000-0000-000000004001', '00000000-0000-0000-0000-000000000001', true),
    ('00000000-0000-0000-0000-000000004002', '00000000-0000-0000-0000-000000000002', true),
    ('00000000-0000-0000-0000-000000004003', '00000000-0000-0000-0000-000000000002', true),
    ('00000000-0000-0000-0000-000000004004', '00000000-0000-0000-0000-000000000002', false);

INSERT INTO public.conversations (id, title) VALUES
    ('00000000-0000-0000-0000-000000002001', 'NEXO PostgreSQL Test Group'),
    ('00000000-0000-0000-0000-000000002002', 'NEXO Suppressed Test Group');

DO $tests$
DECLARE
    v_a uuid := '00000000-0000-0000-0000-000000000001';
    v_b uuid := '00000000-0000-0000-0000-000000000002';
    v_request uuid;
    v_acceptance_request uuid;
    v_group_invitation uuid;
    v_group_conversation uuid := '00000000-0000-0000-0000-000000002001';
    v_suppressed_conversation uuid := '00000000-0000-0000-0000-000000002002';
    v_count bigint;
    v_row public.member_notifications%ROWTYPE;
    v_has_secure_search_path boolean;
BEGIN
    -- 1. Real friend-request trigger -> central inbox writer -> real push enqueue helper.
    v_request := '00000000-0000-0000-0000-000000001001';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_b, 'pending');

    SELECT count(*) INTO v_count
    FROM public.member_notifications
    WHERE recipient_id = v_b
      AND actor_id = v_a
      AND notification_type = 'friend_request'
      AND group_key = 'friend_request:' || v_request::text
      AND target_type = 'profile'
      AND target_id = v_a;
    IF v_count <> 1 THEN
        RAISE EXCEPTION 'friend request inbox event expected once; found %', v_count;
    END IF;

    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE recipient_id = v_b
      AND notification_type = 'friend_request'
      AND payload ->> 'event_id' = v_request::text
      AND payload ->> 'event_type' = 'friend_request'
      AND payload ->> 'target_id' = v_a::text
      AND payload ->> 'target_type' = 'profile';
    IF v_count <> 2 THEN
        RAISE EXCEPTION 'friend request push expected once per two active devices; found %', v_count;
    END IF;

    -- 2. The actual enqueue helper must deduplicate repeated work per event/device.
    PERFORM public.nexo_push_enqueue_to_active_devices(
        v_b,
        'friend_request',
        'Friend request',
        'Someone sent you a friend request.',
        jsonb_build_object(
            'event_id', v_request::text,
            'event_type', 'friend_request',
            'target_id', v_a::text,
            'target_type', 'profile'
        )
    );
    PERFORM public.nexo_push_enqueue_to_active_devices(
        v_b,
        'friend_request',
        'Friend request',
        'Someone sent you a friend request.',
        jsonb_build_object(
            'event_id', v_request::text,
            'event_type', 'friend_request',
            'target_id', v_a::text,
            'target_type', 'profile'
        )
    );
    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE recipient_id = v_b
      AND notification_type = 'friend_request'
      AND payload ->> 'event_id' = v_request::text;
    IF v_count <> 2 THEN
        RAISE EXCEPTION 'duplicate enqueue changed two-device queue cardinality: %', v_count;
    END IF;

    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE payload ->> 'event_type' IN ('friend_request_legacy', 'group_invitation_legacy');
    IF v_count <> 0 THEN
        RAISE EXCEPTION 'legacy push-only trigger unexpectedly enqueued % rows', v_count;
    END IF;
    RAISE NOTICE 'PASS: friend request inbox, route payload, active-device fan-out and per-device deduplication';

    -- 3. Recipient preference suppresses both inbox and push.
    UPDATE public.notification_preferences
    SET friend_requests_enabled = false
    WHERE user_id = v_b;
    v_request := '00000000-0000-0000-0000-000000001002';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_b, 'pending');
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE group_key = 'friend_request:' || v_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_request::text
    ) THEN
        RAISE EXCEPTION 'disabled friend-request preference did not suppress notification and push';
    END IF;
    UPDATE public.notification_preferences
    SET friend_requests_enabled = true
    WHERE user_id = v_b;
    RAISE NOTICE 'PASS: friend-request preference suppression';

    -- 4. The central writer suppresses bidirectionally blocked accounts before push enqueue.
    INSERT INTO public.user_blocks (blocker_id, blocked_id) VALUES (v_b, v_a);
    v_request := '00000000-0000-0000-0000-000000001003';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_b, 'pending');
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE group_key = 'friend_request:' || v_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_request::text
    ) THEN
        RAISE EXCEPTION 'blocked friend request was not suppressed';
    END IF;
    DELETE FROM public.user_blocks WHERE blocker_id = v_b AND blocked_id = v_a;
    RAISE NOTICE 'PASS: bidirectional block suppression';

    -- 5. Inactive actor, inactive recipient and self-events are suppressed.
    UPDATE public.profiles SET account_status = 'suspended' WHERE id = v_a;
    v_request := '00000000-0000-0000-0000-000000001004';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_b, 'pending');
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE group_key = 'friend_request:' || v_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_request::text
    ) THEN
        RAISE EXCEPTION 'inactive actor was not suppressed';
    END IF;
    UPDATE public.profiles SET account_status = 'active' WHERE id = v_a;

    UPDATE public.profiles SET account_status = 'suspended' WHERE id = v_b;
    v_request := '00000000-0000-0000-0000-000000001005';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_b, 'pending');
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE group_key = 'friend_request:' || v_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_request::text
    ) THEN
        RAISE EXCEPTION 'inactive recipient was not suppressed';
    END IF;
    UPDATE public.profiles SET account_status = 'active' WHERE id = v_b;

    v_request := '00000000-0000-0000-0000-000000001006';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_request, v_a, v_a, 'pending');
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE group_key = 'friend_request:' || v_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_request::text
    ) THEN
        RAISE EXCEPTION 'self-event was not suppressed';
    END IF;
    RAISE NOTICE 'PASS: inactive actor/recipient and self-event suppression';

    -- 6. Acceptance targets the original requester and uses normalized route metadata.
    v_acceptance_request := '00000000-0000-0000-0000-000000001007';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_acceptance_request, v_a, v_b, 'pending');
    UPDATE public.friend_requests
    SET status = 'accepted'
    WHERE id = v_acceptance_request;

    SELECT count(*) INTO v_count
    FROM public.member_notifications
    WHERE recipient_id = v_a
      AND actor_id = v_b
      AND notification_type = 'friend_request_accepted'
      AND group_key = 'friend_request_accepted:' || v_acceptance_request::text
      AND target_type = 'profile'
      AND target_id = v_b;
    IF v_count <> 1 THEN
        RAISE EXCEPTION 'acceptance inbox event expected once; found %', v_count;
    END IF;

    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE recipient_id = v_a
      AND notification_type = 'friend_request_accepted'
      AND payload ->> 'event_id' = v_acceptance_request::text
      AND payload ->> 'event_type' = 'friend_request_accepted'
      AND payload ->> 'target_id' = v_b::text
      AND payload ->> 'target_type' = 'profile'
      AND NOT (payload ? 'sender_id');
    IF v_count <> 1 THEN
        RAISE EXCEPTION 'acceptance push route expected once without legacy sender_id; found %', v_count;
    END IF;

    -- A repeated UPDATE of an already-accepted request must not emit the
    -- acceptance inbox event or push a second time.
    UPDATE public.friend_requests
    SET status = 'accepted'
    WHERE id = v_acceptance_request;

    SELECT event_count INTO v_count
    FROM public.member_notifications
    WHERE recipient_id = v_a
      AND group_key = 'friend_request_accepted:' || v_acceptance_request::text;
    IF v_count <> 1 THEN
        RAISE EXCEPTION 'repeated accepted status update must not increment inbox event_count; found %', v_count;
    END IF;

    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE recipient_id = v_a
      AND notification_type = 'friend_request_accepted'
      AND payload ->> 'event_id' = v_acceptance_request::text;
    IF v_count <> 1 THEN
        RAISE EXCEPTION 'repeated accepted status update must not duplicate push; found %', v_count;
    END IF;
    RAISE NOTICE 'PASS: accepted-request recipient, normalized route and repeated-update deduplication';

    -- 7. The accepting-recipient preference is checked before writing or enqueueing.
    UPDATE public.notification_preferences
    SET friend_requests_enabled = false
    WHERE user_id = v_a;
    v_acceptance_request := '00000000-0000-0000-0000-000000001008';
    INSERT INTO public.friend_requests (id, sender_id, receiver_id, status)
    VALUES (v_acceptance_request, v_a, v_b, 'pending');
    UPDATE public.friend_requests
    SET status = 'accepted'
    WHERE id = v_acceptance_request;
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE recipient_id = v_a
          AND group_key = 'friend_request_accepted:' || v_acceptance_request::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE recipient_id = v_a
          AND payload ->> 'event_id' = v_acceptance_request::text
          AND payload ->> 'event_type' = 'friend_request_accepted'
    ) THEN
        RAISE EXCEPTION 'disabled acceptance preference did not suppress inbox and push';
    END IF;
    UPDATE public.notification_preferences
    SET friend_requests_enabled = true
    WHERE user_id = v_a;
    RAISE NOTICE 'PASS: accepted-request preference suppression';

    -- 8. Group invitations group inbox rows by conversation but retain invitation IDs in FCM.
    v_group_invitation := '00000000-0000-0000-0000-000000003001';
    INSERT INTO public.group_invitations (
        id, invited_by, invited_user_id, conversation_id, status
    ) VALUES (
        v_group_invitation, v_a, v_b, v_group_conversation, 'pending'
    );

    INSERT INTO public.group_invitations (
        id, invited_by, invited_user_id, conversation_id, status
    ) VALUES (
        '00000000-0000-0000-0000-000000003002',
        v_a, v_b, v_group_conversation, 'pending'
    );

    SELECT * INTO v_row
    FROM public.member_notifications
    WHERE recipient_id = v_b
      AND group_key = 'group_invitation:' || v_group_conversation::text;
    IF NOT FOUND OR v_row.event_count <> 2
       OR v_row.notification_type <> 'group_invitation'
       OR v_row.target_type <> 'conversation'
       OR v_row.target_id <> v_group_conversation THEN
        RAISE EXCEPTION 'group invitation inbox grouping or conversation target is incorrect';
    END IF;

    SELECT count(*) INTO v_count
    FROM public.push_notification_queue
    WHERE recipient_id = v_b
      AND notification_type = 'group_invitation'
      AND payload ->> 'event_type' = 'group_invitation'
      AND payload ->> 'target_id' = v_group_conversation::text
      AND payload ->> 'target_type' = 'conversation'
      AND payload ->> 'event_id' IN (
          '00000000-0000-0000-0000-000000003001',
          '00000000-0000-0000-0000-000000003002'
      );
    IF v_count <> 4 THEN
        RAISE EXCEPTION 'two group invitation events should enqueue to two active devices each; found %', v_count;
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_group_conversation::text
          AND payload ->> 'event_type' = 'group_invitation'
    ) THEN
        RAISE EXCEPTION 'group push event_id must be the invitation row, not the conversation';
    END IF;
    RAISE NOTICE 'PASS: group inbox grouping key, invitation event IDs and conversation route';

    -- 9. Group notification preference and non-pending status suppress both outputs.
    UPDATE public.notification_preferences
    SET group_notifications_enabled = false
    WHERE user_id = v_b;
    v_group_invitation := '00000000-0000-0000-0000-000000003003';
    INSERT INTO public.group_invitations (
        id, invited_by, invited_user_id, conversation_id, status
    ) VALUES (
        v_group_invitation, v_a, v_b, v_suppressed_conversation, 'pending'
    );
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE recipient_id = v_b
          AND group_key = 'group_invitation:' || v_suppressed_conversation::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_group_invitation::text
    ) THEN
        RAISE EXCEPTION 'disabled group preference did not suppress inbox and push';
    END IF;

    UPDATE public.notification_preferences
    SET group_notifications_enabled = true
    WHERE user_id = v_b;
    v_group_invitation := '00000000-0000-0000-0000-000000003004';
    INSERT INTO public.group_invitations (
        id, invited_by, invited_user_id, conversation_id, status
    ) VALUES (
        v_group_invitation, v_a, v_b, v_suppressed_conversation, 'accepted'
    );
    IF EXISTS (
        SELECT 1 FROM public.member_notifications
        WHERE recipient_id = v_b
          AND group_key = 'group_invitation:' || v_suppressed_conversation::text
    ) OR EXISTS (
        SELECT 1 FROM public.push_notification_queue
        WHERE payload ->> 'event_id' = v_group_invitation::text
    ) THEN
        RAISE EXCEPTION 'non-pending group invitation was not suppressed';
    END IF;
    RAISE NOTICE 'PASS: group preference and pending-state suppression';

    -- 10. The candidate migration removes only the two obsolete push-only triggers
    -- while preserving all three existing inbox trigger bindings.
    SELECT count(*) INTO v_count
    FROM pg_catalog.pg_trigger
    WHERE NOT tgisinternal
      AND tgname IN ('nexo_push_friend_request_insert', 'nexo_push_group_invitation_insert');
    IF v_count <> 0 THEN
        RAISE EXCEPTION 'expected both legacy push-only triggers removed; found %', v_count;
    END IF;

    SELECT count(*) INTO v_count
    FROM pg_catalog.pg_trigger t
    JOIN pg_catalog.pg_proc p ON p.oid = t.tgfoid
    WHERE NOT t.tgisinternal
      AND (
          (t.tgname = 'nexo_notifications_friend_request_insert'
           AND p.proname = 'nexo_notifications_on_friend_request')
          OR
          (t.tgname = 'nexo_notifications_friend_request_accepted_update'
           AND p.proname = 'nexo_notifications_on_friend_request_accepted')
          OR
          (t.tgname = 'nexo_notifications_group_invitation_insert'
           AND p.proname = 'nexo_notifications_on_group_invitation')
      );
    IF v_count <> 3 THEN
        RAISE EXCEPTION 'expected three preserved inbox trigger bindings; found %', v_count;
    END IF;
    RAISE NOTICE 'PASS: legacy trigger removal and existing trigger binding preservation';

    -- 11. Replacement handlers remain internal SECURITY DEFINER functions.
    IF has_function_privilege('anon', 'public.nexo_notifications_on_friend_request()', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.nexo_notifications_on_friend_request()', 'EXECUTE')
       OR has_function_privilege('anon', 'public.nexo_notifications_on_friend_request_accepted()', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.nexo_notifications_on_friend_request_accepted()', 'EXECUTE')
       OR has_function_privilege('anon', 'public.nexo_notifications_on_group_invitation()', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.nexo_notifications_on_group_invitation()', 'EXECUTE')
       OR has_function_privilege('anon', 'public.nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb)', 'EXECUTE')
       OR has_function_privilege('authenticated', 'public.nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb)', 'EXECUTE') THEN
        RAISE EXCEPTION 'internal trigger or push helper is executable by anon/authenticated';
    END IF;

    SELECT bool_and(p.prosecdef AND COALESCE(p.proconfig, ARRAY[]::text[]) @> ARRAY['search_path=""'])
    INTO v_has_secure_search_path
    FROM pg_catalog.pg_proc p
    JOIN pg_catalog.pg_namespace n ON n.oid = p.pronamespace
    WHERE n.nspname = 'public'
      AND p.proname IN (
          'nexo_notifications_on_friend_request',
          'nexo_notifications_on_friend_request_accepted',
          'nexo_notifications_on_group_invitation',
          'nexo_push_enqueue_to_active_devices'
      );
    IF v_has_secure_search_path IS DISTINCT FROM true THEN
        RAISE EXCEPTION 'all four internal functions must be SECURITY DEFINER with an empty search_path';
    END IF;
    RAISE NOTICE 'PASS: function grants, SECURITY DEFINER and empty search_path';

    -- 12. Vault is empty and the HTTP shim recorded no outbound dispatch request.
    SELECT count(*) INTO v_count FROM vault.decrypted_secrets;
    IF v_count <> 0 THEN
        RAISE EXCEPTION 'test Vault unexpectedly contains credentials';
    END IF;
    SELECT count(*) INTO v_count FROM net.http_post_calls;
    IF v_count <> 0 THEN
        RAISE EXCEPTION 'test attempted % outbound worker HTTP calls', v_count;
    END IF;
    RAISE NOTICE 'PASS: outbound worker dispatch disabled and no external HTTP request made';

    RAISE NOTICE 'PASS: isolated friend/group PostgreSQL integration checks complete';
END;
$tests$;
