-- Correct function argument types: the shared notification writer accepts smallint priority.
create or replace function public.nexo_notifications_on_follow()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
    v_notification_id uuid;
begin
    if new.follower_id is null or new.following_id is null
       or new.follower_id = new.following_id then
        return new;
    end if;

    select coalesce(np.follows_enabled, true)
    into v_enabled
    from public.notification_preferences np
    where np.user_id = new.following_id;

    if not coalesce(v_enabled, true) then
        return new;
    end if;

    v_notification_id := public.nexo_notifications_record(
        new.following_id,
        new.follower_id,
        'new_follower',
        'social',
        1::smallint,
        'New follower',
        'started following you.',
        'profile',
        new.follower_id,
        'new_follower:' || new.id::text
    );

    if v_notification_id is not null then
        perform public.nexo_push_enqueue_to_active_devices(
            new.following_id,
            'new_follower',
            'New follower',
            'Someone started following you.',
            jsonb_build_object(
                'event_id', new.id::text,
                'event_type', 'new_follower',
                'target_id', new.follower_id::text,
                'target_type', 'profile'
            )
        );
    end if;

    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_missed_call()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_participant record;
    v_enabled boolean;
    v_notification_id uuid;
    v_title text;
    v_body text;
begin
    if new.status <> 'missed' or old.status = 'missed' then
        return new;
    end if;

    if new.call_type = 'video' then
        v_title := 'Missed video call';
        v_body := 'You missed an incoming video call.';
    else
        v_title := 'Missed audio call';
        v_body := 'You missed an incoming audio call.';
    end if;

    for v_participant in
        select cp.user_id
        from public.call_participants cp
        where cp.call_id = new.id
          and cp.user_id <> new.initiated_by
          and cp.joined_at is null
          and cp.status in ('invited', 'missed')
    loop
        select coalesce(np.calls_enabled, true)
        into v_enabled
        from public.notification_preferences np
        where np.user_id = v_participant.user_id;

        if not coalesce(v_enabled, true) then
            continue;
        end if;

        v_notification_id := public.nexo_notifications_record(
            v_participant.user_id,
            new.initiated_by,
            'missed_call',
            'calls',
            2::smallint,
            v_title,
            v_body,
            'conversation',
            new.conversation_id,
            'missed_call:' || new.id::text || ':' || v_participant.user_id::text
        );

        if v_notification_id is not null then
            perform public.nexo_push_enqueue_to_active_devices(
                v_participant.user_id,
                'missed_call',
                v_title,
                v_body,
                jsonb_build_object(
                    'event_id', new.id::text,
                    'event_type', 'missed_call',
                    'target_id', new.conversation_id::text,
                    'target_type', 'conversation'
                )
            );
        end if;
    end loop;

    return new;
end;
$function$;
