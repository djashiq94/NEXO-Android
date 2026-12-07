-- Complete FCM delivery for the two existing inbox event triggers that
-- previously wrote member_notifications rows without enqueueing device pushes.
-- Keep the central notification writer as the authority for account/block rules.

create or replace function public.nexo_notifications_on_friend_request_accepted()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
    v_notification_id uuid;
begin
    if old.status = 'pending' and new.status = 'accepted' then
        select coalesce(np.friend_requests_enabled, true)
          into v_enabled
        from public.notification_preferences np
        where np.user_id = new.sender_id;

        if coalesce(v_enabled, true) then
            v_notification_id := public.nexo_notifications_record(
                new.sender_id,
                new.receiver_id,
                'friend_request_accepted',
                'social',
                1,
                'Friend request accepted',
                'accepted your friend request.',
                'profile',
                new.receiver_id,
                'friend_request_accepted:' || new.id::text
            );

            if v_notification_id is not null then
                perform public.nexo_push_enqueue_to_active_devices(
                    new.sender_id,
                    'friend_request_accepted',
                    'Friend request accepted',
                    'Your friend request was accepted.',
                    jsonb_build_object(
                        'event_id', new.id::text,
                        'event_type', 'friend_request_accepted',
                        'target_id', new.receiver_id::text,
                        'target_type', 'profile'
                    )
                );
            end if;
        end if;
    end if;

    return new;
end;
$function$;

revoke all on function public.nexo_notifications_on_friend_request_accepted()
    from public, anon, authenticated;

create or replace function public.nexo_notifications_on_friend_request()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
    v_notification_id uuid;
begin
    if new.status <> 'pending' then
        return new;
    end if;

    select coalesce(np.friend_requests_enabled, true)
      into v_enabled
    from public.notification_preferences np
    where np.user_id = new.receiver_id;

    if not coalesce(v_enabled, true) then
        return new;
    end if;

    v_notification_id := public.nexo_notifications_record(
        new.receiver_id,
        new.sender_id,
        'friend_request',
        'social',
        2,
        'Friend request',
        'sent you a friend request.',
        'profile',
        new.sender_id,
        'friend_request:' || new.id::text
    );

    -- Only queue a push when the central writer accepts the inbox event.
    -- This preserves active-account, self-event and bidirectional block checks.
    if v_notification_id is not null then
        perform public.nexo_push_enqueue_to_active_devices(
            new.receiver_id,
            'friend_request',
            'Friend request',
            'Someone sent you a friend request.',
            jsonb_build_object(
                'event_id', new.id::text,
                'event_type', 'friend_request',
                'target_id', new.sender_id::text,
                'target_type', 'profile'
            )
        );
    end if;

    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_group_invitation()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
    v_group_title text;
    v_notification_id uuid;
begin
    if new.status <> 'pending' then
        return new;
    end if;

    select coalesce(np.group_notifications_enabled, true)
      into v_enabled
    from public.notification_preferences np
    where np.user_id = new.invited_user_id;

    if not coalesce(v_enabled, true) then
        return new;
    end if;

    select c.title
      into v_group_title
    from public.conversations c
    where c.id = new.conversation_id;

    v_notification_id := public.nexo_notifications_record(
        new.invited_user_id,
        new.invited_by,
        'group_invitation',
        'groups',
        2,
        'Group invitation',
        case
            when nullif(v_group_title, '') is null
                then 'invited you to join a group.'
            else 'invited you to join ' || left(v_group_title, 140) || '.'
        end,
        'conversation',
        new.conversation_id,
        'group_invitation:' || new.conversation_id::text
    );

    if v_notification_id is not null then
        perform public.nexo_push_enqueue_to_active_devices(
            new.invited_user_id,
            'group_invitation',
            'Group invitation',
            case
                when nullif(v_group_title, '') is null
                    then 'Someone invited you to join a group.'
                else 'Someone invited you to join ' || left(v_group_title, 140) || '.'
            end,
            jsonb_build_object(
                'event_id', new.id::text,
                'event_type', 'group_invitation',
                'target_id', new.conversation_id::text,
                'target_type', 'conversation'
            )
        );
    end if;

    return new;
end;
$function$;

-- Older deployments also have dedicated push-only insert triggers. The unified
-- notification triggers above now enqueue the normalized route payload after
-- the central inbox writer accepts the event, so remove the legacy enqueue path.
drop trigger if exists nexo_push_friend_request_insert on public.friend_requests;
drop trigger if exists nexo_push_group_invitation_insert on public.group_invitations;

revoke all on function public.nexo_notifications_on_friend_request()
    from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_group_invitation()
    from public, anon, authenticated;
