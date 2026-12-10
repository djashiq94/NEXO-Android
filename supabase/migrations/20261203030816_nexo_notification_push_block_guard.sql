-- Do not enqueue a push when the inbox writer suppresses an event
-- (for example, because the actor/recipient is inactive or blocked).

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
        select coalesce(np.friend_requests_enabled, true) into v_enabled
        from public.notification_preferences np where np.user_id = new.sender_id;
        if coalesce(v_enabled, true) then
            v_notification_id := public.nexo_notifications_record(
                new.sender_id, new.receiver_id, 'friend_request_accepted', 'social', 1,
                'Friend request accepted', 'accepted your friend request.',
                'profile', new.receiver_id, 'friend_request_accepted:' || new.id::text
            );
            if v_notification_id is not null then
                perform public.nexo_push_enqueue_to_active_devices(
                    new.sender_id, 'friend_request_accepted', 'Friend request accepted',
                    'Your friend request was accepted.',
                    jsonb_build_object('event_id', new.id::text, 'event_type', 'friend_request_accepted', 'sender_id', new.receiver_id::text)
                );
            end if;
        end if;
    end if;
    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_post_reaction()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_author_id uuid;
    v_enabled boolean;
    v_notification_id uuid;
begin
    select p.author_id into v_author_id
    from public.posts p
    where p.id = new.post_id and p.status = 'active' and p.deleted_at is null;
    if v_author_id is null or v_author_id = new.user_id then return new; end if;

    select coalesce(np.reactions_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = v_author_id;
    if not coalesce(v_enabled, true) then return new; end if;

    v_notification_id := public.nexo_notifications_record(
        v_author_id, new.user_id, 'post_reaction', 'social', 1,
        'New reaction', 'reacted to your post.',
        'post', new.post_id, 'post_reaction:' || new.post_id::text
    );

    if v_notification_id is not null then
        perform public.nexo_push_enqueue_to_active_devices(
            v_author_id, 'post_reaction', 'New reaction', 'Someone reacted to your post.',
            jsonb_build_object('event_id', new.id::text, 'event_type', 'post_reaction', 'target_id', new.post_id::text, 'target_type', 'post')
        );
    end if;
    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_post_comment()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_author_id uuid;
    v_enabled boolean;
    v_notification_id uuid;
begin
    if new.status <> 'active' then return new; end if;
    select p.author_id into v_author_id
    from public.posts p
    where p.id = new.post_id and p.status = 'active' and p.deleted_at is null;
    if v_author_id is null or v_author_id = new.author_id then return new; end if;

    select coalesce(np.comments_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = v_author_id;
    if not coalesce(v_enabled, true) then return new; end if;

    v_notification_id := public.nexo_notifications_record(
        v_author_id, new.author_id, 'post_comment', 'social', 1,
        'New comment', 'commented on your post.',
        'post', new.post_id, 'post_comment:' || new.post_id::text
    );

    if v_notification_id is not null then
        perform public.nexo_push_enqueue_to_active_devices(
            v_author_id, 'post_comment', 'New comment', 'Someone commented on your post.',
            jsonb_build_object('event_id', new.id::text, 'event_type', 'post_comment', 'target_id', new.post_id::text, 'target_type', 'post')
        );
    end if;
    return new;
end;
$function$;

revoke all on function public.nexo_notifications_on_friend_request_accepted() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_post_reaction() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_post_comment() from public, anon, authenticated;
