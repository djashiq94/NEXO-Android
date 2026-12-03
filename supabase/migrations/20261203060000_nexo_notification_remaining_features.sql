alter table public.notification_preferences
    add column if not exists follows_enabled boolean not null default true,
    add column if not exists system_notifications_enabled boolean not null default true;

-- Extend the existing preference RPC without allowing arbitrary column updates.
create or replace function public.nexo_notifications_update_preferences(p_preferences jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_row public.notification_preferences%rowtype;
    v_key text;
    v_allowed text[] := array[
        'messages_enabled',
        'group_notifications_enabled',
        'calls_enabled',
        'friend_requests_enabled',
        'reactions_enabled',
        'comments_enabled',
        'follows_enabled',
        'system_notifications_enabled',
        'quiet_hours_enabled',
        'quiet_hours_start',
        'quiet_hours_end',
        'timezone'
    ];
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and lower(coalesce(p.account_status, '')) = 'active'
    ) then
        raise exception 'Active account required';
    end if;

    if p_preferences is null
       or jsonb_typeof(p_preferences) <> 'object'
       or p_preferences = '{}'::jsonb then
        raise exception 'A non-empty preferences object is required';
    end if;

    for v_key in select jsonb_object_keys(p_preferences)
    loop
        if not (v_key = any(v_allowed)) then
            raise exception 'Unsupported preference: %', v_key;
        end if;
    end loop;

    foreach v_key in array array[
        'messages_enabled',
        'group_notifications_enabled',
        'calls_enabled',
        'friend_requests_enabled',
        'reactions_enabled',
        'comments_enabled',
        'follows_enabled',
        'system_notifications_enabled',
        'quiet_hours_enabled'
    ]
    loop
        if p_preferences ? v_key
           and jsonb_typeof(p_preferences->v_key) <> 'boolean' then
            raise exception 'Invalid boolean preference: %', v_key;
        end if;
    end loop;

    if p_preferences ? 'timezone' then
        if jsonb_typeof(p_preferences->'timezone') <> 'string'
           or not exists (
               select 1 from pg_catalog.pg_timezone_names tz
               where tz.name = p_preferences->>'timezone'
           ) then
            raise exception 'Invalid timezone';
        end if;
    end if;

    if p_preferences ? 'quiet_hours_start'
       and p_preferences->'quiet_hours_start' <> 'null'::jsonb
       and (
           jsonb_typeof(p_preferences->'quiet_hours_start') <> 'string'
           or (p_preferences->>'quiet_hours_start') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
       ) then
        raise exception 'Invalid quiet_hours_start';
    end if;

    if p_preferences ? 'quiet_hours_end'
       and p_preferences->'quiet_hours_end' <> 'null'::jsonb
       and (
           jsonb_typeof(p_preferences->'quiet_hours_end') <> 'string'
           or (p_preferences->>'quiet_hours_end') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
       ) then
        raise exception 'Invalid quiet_hours_end';
    end if;

    insert into public.notification_preferences (user_id)
    values (v_user_id)
    on conflict (user_id) do nothing;

    update public.notification_preferences
    set
        messages_enabled = case when p_preferences ? 'messages_enabled' then (p_preferences->>'messages_enabled')::boolean else messages_enabled end,
        group_notifications_enabled = case when p_preferences ? 'group_notifications_enabled' then (p_preferences->>'group_notifications_enabled')::boolean else group_notifications_enabled end,
        calls_enabled = case when p_preferences ? 'calls_enabled' then (p_preferences->>'calls_enabled')::boolean else calls_enabled end,
        friend_requests_enabled = case when p_preferences ? 'friend_requests_enabled' then (p_preferences->>'friend_requests_enabled')::boolean else friend_requests_enabled end,
        reactions_enabled = case when p_preferences ? 'reactions_enabled' then (p_preferences->>'reactions_enabled')::boolean else reactions_enabled end,
        comments_enabled = case when p_preferences ? 'comments_enabled' then (p_preferences->>'comments_enabled')::boolean else comments_enabled end,
        follows_enabled = case when p_preferences ? 'follows_enabled' then (p_preferences->>'follows_enabled')::boolean else follows_enabled end,
        system_notifications_enabled = case when p_preferences ? 'system_notifications_enabled' then (p_preferences->>'system_notifications_enabled')::boolean else system_notifications_enabled end,
        quiet_hours_enabled = case when p_preferences ? 'quiet_hours_enabled' then (p_preferences->>'quiet_hours_enabled')::boolean else quiet_hours_enabled end,
        quiet_hours_start = case when p_preferences ? 'quiet_hours_start' then (p_preferences->>'quiet_hours_start')::time else quiet_hours_start end,
        quiet_hours_end = case when p_preferences ? 'quiet_hours_end' then (p_preferences->>'quiet_hours_end')::time else quiet_hours_end end,
        timezone = case when p_preferences ? 'timezone' then p_preferences->>'timezone' else timezone end,
        updated_at = now()
    where user_id = v_user_id
    returning * into v_row;

    return to_jsonb(v_row);
end;
$function$;

revoke all on function public.nexo_notifications_update_preferences(jsonb) from public, anon;
grant execute on function public.nexo_notifications_update_preferences(jsonb) to authenticated;

-- System announcements are private, admin-published records. The only write
-- path is the privileged RPC below; members receive regular inbox rows.
create table if not exists public.nexo_system_announcements (
    id uuid primary key default gen_random_uuid(),
    published_by uuid not null references public.profiles(id) on delete restrict,
    title text not null check (char_length(btrim(title)) between 1 and 120),
    body text not null check (char_length(btrim(body)) between 1 and 240),
    priority smallint not null default 1 check (priority between 0 and 3),
    created_at timestamptz not null default now()
);

alter table public.nexo_system_announcements enable row level security;
revoke all on table public.nexo_system_announcements from public, anon, authenticated;

create or replace function public.nexo_notifications_can_publish_system()
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select auth.uid() is not null
       and exists (
           select 1
           from public.nexo_platform_admins a
           join public.profiles p on p.id = a.user_id
           where a.user_id = auth.uid()
             and a.is_active = true
             and a.admin_role = 'admin'
             and p.account_status = 'active'
       );
$function$;

revoke all on function public.nexo_notifications_can_publish_system() from public, anon;
grant execute on function public.nexo_notifications_can_publish_system() to authenticated;

create or replace function public.nexo_notifications_publish_system(
    p_title text,
    p_body text,
    p_priority smallint default 1
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_announcement_id uuid;
    v_recipient record;
    v_notification_id uuid;
    v_title text := btrim(coalesce(p_title, ''));
    v_body text := btrim(coalesce(p_body, ''));
    v_priority smallint := coalesce(p_priority, 1);
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    if not public.nexo_notifications_can_publish_system() then
        raise exception 'Active platform admin permission required';
    end if;

    if char_length(v_title) not between 1 and 120
       or char_length(v_body) not between 1 and 240
       or v_priority not between 0 and 3 then
        raise exception 'Invalid announcement content';
    end if;

    insert into public.nexo_system_announcements (published_by, title, body, priority)
    values (v_user_id, v_title, v_body, v_priority)
    returning id into v_announcement_id;

    for v_recipient in
        select p.id
        from public.profiles p
        left join public.notification_preferences np on np.user_id = p.id
        where p.account_status = 'active'
          and coalesce(np.system_notifications_enabled, true) = true
    loop
        v_notification_id := public.nexo_notifications_record(
            v_recipient.id,
            null,
            'system_announcement',
            'system',
            v_priority,
            v_title,
            v_body,
            'none',
            null,
            'system_announcement:' || v_announcement_id::text || ':' || v_recipient.id::text
        );

        if v_notification_id is not null then
            perform public.nexo_push_enqueue_to_active_devices(
                v_recipient.id,
                'system_announcement',
                v_title,
                v_body,
                jsonb_build_object(
                    'event_id', v_announcement_id::text,
                    'event_type', 'system_announcement',
                    'target_type', 'none'
                )
            );
        end if;
    end loop;

    return v_announcement_id;
end;
$function$;

revoke all on function public.nexo_notifications_publish_system(text, text, smallint) from public, anon;
grant execute on function public.nexo_notifications_publish_system(text, text, smallint) to authenticated;

-- New-follower events obey the recipient's preference and the central
-- notification writer's active-account/block/self protections.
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
        1,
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

revoke all on function public.nexo_notifications_on_follow() from public, anon, authenticated;

drop trigger if exists nexo_notifications_follow_insert on public.user_follows;
create trigger nexo_notifications_follow_insert
    after insert on public.user_follows
    for each row execute function public.nexo_notifications_on_follow();

-- Only an authoritative call-session transition to missed generates a
-- missed-call notification. Participant rows can also be marked missed by
-- cancellation/decline flows and are intentionally not used as the trigger.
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
            2,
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

revoke all on function public.nexo_notifications_on_missed_call() from public, anon, authenticated;

drop trigger if exists nexo_notifications_call_missed on public.call_sessions;
create trigger nexo_notifications_call_missed
    after update of status on public.call_sessions
    for each row
    when (new.status = 'missed' and old.status is distinct from new.status)
    execute function public.nexo_notifications_on_missed_call();

-- This RPC uses the same visibility predicate as the current feed, so a
-- notification deep link cannot reveal a private, deleted or inactive post.
create or replace function public.nexo_posts_get_by_id(p_post_id uuid)
returns table (
    post_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    content text,
    visibility text,
    created_at timestamptz,
    reaction_count bigint,
    comment_count bigint,
    viewer_reaction text
)
language sql
stable
security definer
set search_path = ''
as $function$
    select
        p.id,
        p.author_id,
        btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')),
        pr.username::text,
        pr.profile_photo_url,
        p.content,
        p.visibility,
        p.created_at,
        (select count(*) from public.post_reactions r where r.post_id = p.id),
        (select count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
        (select r.reaction from public.post_reactions r
          where r.post_id = p.id and r.user_id = auth.uid())
    from public.posts p
    join public.profiles pr on pr.id = p.author_id
    where p.id = p_post_id
      and pr.account_status = 'active'
      and public.nexo_posts_can_view_post(p.id);
$function$;

revoke all on function public.nexo_posts_get_by_id(uuid) from public, anon;
grant execute on function public.nexo_posts_get_by_id(uuid) to authenticated;

-- Add actor photo data only when the notification recipient may view the
-- actor's profile details; the client then signs this approved private path.
drop function if exists public.nexo_notifications_get_feed(integer, integer, text);

create function public.nexo_notifications_get_feed(
    p_limit integer default 30,
    p_offset integer default 0,
    p_category text default null
)
returns table (
    notification_id uuid,
    notification_type text,
    category text,
    priority smallint,
    title text,
    body text,
    actor_id uuid,
    actor_name text,
    actor_photo_path text,
    target_type text,
    target_id uuid,
    event_count integer,
    created_at timestamptz,
    last_event_at timestamptz,
    read_at timestamptz
)
language plpgsql
security definer
set search_path = ''
stable
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active account required' using errcode = '42501';
    end if;

    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid notification page';
    end if;

    if p_category is not null
       and p_category not in ('social','messages','groups','calls','system') then
        raise exception 'Invalid notification category';
    end if;

    return query
    select
        n.id,
        n.notification_type,
        n.category,
        n.priority,
        n.title,
        n.body,
        n.actor_id,
        case
            when n.actor_id is null then null
            else coalesce(nullif(pg_catalog.btrim(concat_ws(' ', a.first_name, a.last_name)), ''), 'NEXO member')
        end,
        case
            when a.profile_photo_url = a.id::text || '/profile/profile.jpg'
             and (
                 pp.profile_visibility = 'public'
                 or (
                     pp.profile_visibility = 'friends'
                     and exists (
                         select 1 from public.friendships f
                         where (f.user_one_id = v_user_id and f.user_two_id = a.id)
                            or (f.user_one_id = a.id and f.user_two_id = v_user_id)
                     )
                 )
             )
            then a.profile_photo_url
            else null
        end,
        n.target_type,
        n.target_id,
        n.event_count,
        n.created_at,
        n.last_event_at,
        n.read_at
    from public.member_notifications n
    left join public.profiles a
      on a.id = n.actor_id and a.account_status = 'active'
    left join public.profile_privacy pp on pp.user_id = a.id
    where n.recipient_id = v_user_id
      and n.deleted_at is null
      and (p_category is null or n.category = p_category)
    order by n.last_event_at desc, n.id desc
    limit p_limit offset p_offset;
end;
$function$;

revoke all on function public.nexo_notifications_get_feed(integer, integer, text) from public, anon;
grant execute on function public.nexo_notifications_get_feed(integer, integer, text) to authenticated;
