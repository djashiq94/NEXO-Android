begin;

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



commit;