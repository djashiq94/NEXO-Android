-- NEXO persistent in-app notification center.
-- Notifications are recipient-scoped, RPC-managed, and safe for Realtime delivery.

create table if not exists public.member_notifications (
    id uuid primary key default gen_random_uuid(),
    recipient_id uuid not null references public.profiles(id) on delete cascade,
    actor_id uuid null references public.profiles(id) on delete set null,
    notification_type text not null,
    category text not null check (category in ('social','messages','groups','calls','system')),
    priority smallint not null default 1 check (priority between 0 and 3),
    title text not null check (char_length(title) between 1 and 120),
    body text not null default '' check (char_length(body) <= 240),
    target_type text null check (target_type in ('profile','conversation','group','post','call','none')),
    target_id uuid null,
    group_key text not null check (char_length(group_key) between 1 and 200),
    event_count integer not null default 1 check (event_count between 1 and 999),
    created_at timestamptz not null default now(),
    last_event_at timestamptz not null default now(),
    read_at timestamptz null,
    deleted_at timestamptz null,
    updated_at timestamptz not null default now()
);

create index if not exists member_notifications_recipient_recent_idx
    on public.member_notifications (recipient_id, last_event_at desc, id desc)
    where deleted_at is null;

create index if not exists member_notifications_recipient_unread_idx
    on public.member_notifications (recipient_id, last_event_at desc)
    where read_at is null and deleted_at is null;

create unique index if not exists member_notifications_unread_group_uidx
    on public.member_notifications (recipient_id, group_key)
    where read_at is null and deleted_at is null;

alter table public.member_notifications enable row level security;

drop policy if exists "Members can read their own notifications" on public.member_notifications;
create policy "Members can read their own notifications"
    on public.member_notifications
    for select to authenticated
    using (recipient_id = auth.uid() and deleted_at is null);

revoke all on public.member_notifications from anon, authenticated;
grant select on public.member_notifications to authenticated;

-- The internal writer is callable only by the trigger functions below.
create or replace function public.nexo_notifications_record(
    p_recipient_id uuid,
    p_actor_id uuid,
    p_notification_type text,
    p_category text,
    p_priority smallint,
    p_title text,
    p_body text,
    p_target_type text,
    p_target_id uuid,
    p_group_key text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_id uuid;
begin
    if p_recipient_id is null
       or p_notification_type is null
       or p_category not in ('social','messages','groups','calls','system')
       or p_group_key is null
       or char_length(p_group_key) not between 1 and 200 then
        return null;
    end if;

    if p_actor_id is not null and p_actor_id = p_recipient_id then
        return null;
    end if;

    if not exists (
        select 1 from public.profiles p
        where p.id = p_recipient_id
          and p.account_status = 'active'
    ) then
        return null;
    end if;

    if p_actor_id is not null and (
        not exists (
            select 1 from public.profiles p
            where p.id = p_actor_id
              and p.account_status = 'active'
        )
        or exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = p_recipient_id and b.blocked_id = p_actor_id)
               or (b.blocker_id = p_actor_id and b.blocked_id = p_recipient_id)
        )
    ) then
        return null;
    end if;

    insert into public.member_notifications (
        recipient_id, actor_id, notification_type, category, priority,
        title, body, target_type, target_id, group_key
    )
    values (
        p_recipient_id, p_actor_id, p_notification_type, p_category,
        coalesce(p_priority, 1),
        left(coalesce(nullif(p_title, ''), 'NEXO notification'), 120),
        left(coalesce(p_body, ''), 240),
        p_target_type, p_target_id, p_group_key
    )
    on conflict (recipient_id, group_key)
        where read_at is null and deleted_at is null
    do update set
        actor_id = coalesce(excluded.actor_id, public.member_notifications.actor_id),
        notification_type = excluded.notification_type,
        category = excluded.category,
        priority = greatest(public.member_notifications.priority, excluded.priority),
        title = excluded.title,
        body = excluded.body,
        target_type = excluded.target_type,
        target_id = excluded.target_id,
        event_count = least(public.member_notifications.event_count + 1, 999),
        last_event_at = now(),
        updated_at = now()
    returning id into v_id;

    return v_id;
end;
$function$;

revoke all on function public.nexo_notifications_record(uuid,uuid,text,text,smallint,text,text,text,uuid,text) from public, anon, authenticated;

create or replace function public.nexo_notifications_get_feed(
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
        n.target_type,
        n.target_id,
        n.event_count,
        n.created_at,
        n.last_event_at,
        n.read_at
    from public.member_notifications n
    left join public.profiles a on a.id = n.actor_id and a.account_status = 'active'
    where n.recipient_id = v_user_id
      and n.deleted_at is null
      and (p_category is null or n.category = p_category)
      and (
          n.actor_id is null
          or not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = v_user_id and b.blocked_id = n.actor_id)
                 or (b.blocker_id = n.actor_id and b.blocked_id = v_user_id)
          )
      )
    order by n.last_event_at desc, n.id desc
    limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_notifications_get_unread_count()
returns bigint
language plpgsql
security definer
set search_path = ''
stable
as $function$
declare
    v_user_id uuid := auth.uid();
    v_count bigint;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    select coalesce(sum(n.event_count), 0)::bigint into v_count
    from public.member_notifications n
    where n.recipient_id = v_user_id
      and n.read_at is null
      and n.deleted_at is null;
    return v_count;
end;
$function$;

create or replace function public.nexo_notifications_mark_read(p_notification_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    update public.member_notifications
    set read_at = coalesce(read_at, now()), updated_at = now()
    where id = p_notification_id
      and recipient_id = v_user_id
      and deleted_at is null;
    return found;
end;
$function$;

create or replace function public.nexo_notifications_mark_all_read()
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_count integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    update public.member_notifications
    set read_at = now(), updated_at = now()
    where recipient_id = v_user_id
      and read_at is null
      and deleted_at is null;
    get diagnostics v_count = row_count;
    return v_count;
end;
$function$;

create or replace function public.nexo_notifications_delete(p_notification_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    update public.member_notifications
    set deleted_at = now(), updated_at = now()
    where id = p_notification_id
      and recipient_id = v_user_id
      and deleted_at is null;
    return found;
end;
$function$;

revoke all on function public.nexo_notifications_get_feed(integer,integer,text) from public, anon;
revoke all on function public.nexo_notifications_get_unread_count() from public, anon;
revoke all on function public.nexo_notifications_mark_read(uuid) from public, anon;
revoke all on function public.nexo_notifications_mark_all_read() from public, anon;
revoke all on function public.nexo_notifications_delete(uuid) from public, anon;
grant execute on function public.nexo_notifications_get_feed(integer,integer,text) to authenticated;
grant execute on function public.nexo_notifications_get_unread_count() to authenticated;
grant execute on function public.nexo_notifications_mark_read(uuid) to authenticated;
grant execute on function public.nexo_notifications_mark_all_read() to authenticated;
grant execute on function public.nexo_notifications_delete(uuid) to authenticated;

create or replace function public.nexo_notifications_on_friend_request()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
begin
    if new.status <> 'pending' then return new; end if;
    select coalesce(np.friend_requests_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = new.receiver_id;
    if coalesce(v_enabled, true) then
        perform public.nexo_notifications_record(
            new.receiver_id, new.sender_id, 'friend_request', 'social', 2,
            'Friend request', 'sent you a friend request.',
            'profile', new.sender_id, 'friend_request:' || new.id::text
        );
    end if;
    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_friend_request_accepted()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_enabled boolean;
begin
    if old.status = 'pending' and new.status = 'accepted' then
        select coalesce(np.friend_requests_enabled, true) into v_enabled
        from public.notification_preferences np where np.user_id = new.sender_id;
        if coalesce(v_enabled, true) then
            perform public.nexo_notifications_record(
                new.sender_id, new.receiver_id, 'friend_request_accepted', 'social', 1,
                'Friend request accepted', 'accepted your friend request.',
                'profile', new.receiver_id, 'friend_request_accepted:' || new.id::text
            );
            perform public.nexo_push_enqueue_to_active_devices(
                new.sender_id, 'friend_request_accepted', 'Friend request accepted',
                'Your friend request was accepted.',
                jsonb_build_object('event_id', new.id::text, 'event_type', 'friend_request_accepted', 'sender_id', new.receiver_id::text)
            );
        end if;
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
begin
    if new.status <> 'pending' then return new; end if;
    select coalesce(np.group_notifications_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = new.invited_user_id;
    if not coalesce(v_enabled, true) then return new; end if;

    select c.title into v_group_title
    from public.conversations c
    where c.id = new.conversation_id;

    perform public.nexo_notifications_record(
        new.invited_user_id, new.invited_by, 'group_invitation', 'groups', 2,
        'Group invitation',
        case when nullif(v_group_title, '') is null then 'invited you to join a group.' else 'invited you to join ' || left(v_group_title, 140) || '.' end,
        'conversation', new.conversation_id, 'group_invitation:' || new.conversation_id::text
    );
    return new;
end;
$function$;

create or replace function public.nexo_notifications_on_message()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_conversation_type text;
    v_recipient record;
    v_category text;
    v_type text;
begin
    if new.sender_id is null
       or new.message_type = 'system'
       or new.deleted_at is not null
       or (new.expires_at is not null and new.expires_at <= now()) then
        return new;
    end if;

    select c.conversation_type into v_conversation_type
    from public.conversations c where c.id = new.conversation_id;

    if v_conversation_type not in ('direct','group') then return new; end if;

    if v_conversation_type = 'group' then
        v_category := 'groups';
        v_type := 'group_message';
    else
        v_category := 'messages';
        v_type := 'message';
    end if;

    for v_recipient in
        select cm.user_id
        from public.conversation_members cm
        left join public.notification_preferences np on np.user_id = cm.user_id
        where cm.conversation_id = new.conversation_id
          and cm.user_id <> new.sender_id
          and cm.left_at is null
          and (
              (v_conversation_type = 'group' and coalesce(np.group_notifications_enabled, true))
              or (v_conversation_type = 'direct' and coalesce(np.messages_enabled, true))
          )
          and not exists (
              select 1 from public.conversation_notification_settings cs
              where cs.user_id = cm.user_id
                and cs.conversation_id = new.conversation_id
                and cs.muted_until > now()
          )
          and (cm.muted_until is null or cm.muted_until <= now())
          and not (
              v_conversation_type = 'direct'
              and exists (
                  select 1 from public.user_restrictions ur
                  where ur.restrictor_id = cm.user_id
                    and ur.restricted_id = new.sender_id
              )
          )
    loop
        perform public.nexo_notifications_record(
            v_recipient.user_id, new.sender_id, v_type, v_category, 0,
            case when v_category = 'groups' then 'New group message' else 'New message' end,
            case when v_category = 'groups' then 'sent a message in your group.' else 'sent you a message.' end,
            'conversation', new.conversation_id,
            v_type || ':' || new.conversation_id::text
        );
    end loop;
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
begin
    select p.author_id into v_author_id
    from public.posts p
    where p.id = new.post_id and p.status = 'active' and p.deleted_at is null;
    if v_author_id is null or v_author_id = new.user_id then return new; end if;

    select coalesce(np.reactions_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = v_author_id;
    if not coalesce(v_enabled, true) then return new; end if;

    perform public.nexo_notifications_record(
        v_author_id, new.user_id, 'post_reaction', 'social', 1,
        'New reaction', 'reacted to your post.',
        'post', new.post_id, 'post_reaction:' || new.post_id::text
    );

    perform public.nexo_push_enqueue_to_active_devices(
        v_author_id, 'post_reaction', 'New reaction', 'Someone reacted to your post.',
        jsonb_build_object('event_id', new.id::text, 'event_type', 'post_reaction', 'target_id', new.post_id::text, 'target_type', 'post')
    );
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
begin
    if new.status <> 'active' then return new; end if;
    select p.author_id into v_author_id
    from public.posts p
    where p.id = new.post_id and p.status = 'active' and p.deleted_at is null;
    if v_author_id is null or v_author_id = new.author_id then return new; end if;

    select coalesce(np.comments_enabled, true) into v_enabled
    from public.notification_preferences np where np.user_id = v_author_id;
    if not coalesce(v_enabled, true) then return new; end if;

    perform public.nexo_notifications_record(
        v_author_id, new.author_id, 'post_comment', 'social', 1,
        'New comment', 'commented on your post.',
        'post', new.post_id, 'post_comment:' || new.post_id::text
    );

    perform public.nexo_push_enqueue_to_active_devices(
        v_author_id, 'post_comment', 'New comment', 'Someone commented on your post.',
        jsonb_build_object('event_id', new.id::text, 'event_type', 'post_comment', 'target_id', new.post_id::text, 'target_type', 'post')
    );
    return new;
end;
$function$;

revoke all on function public.nexo_notifications_on_friend_request() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_friend_request_accepted() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_group_invitation() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_message() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_post_reaction() from public, anon, authenticated;
revoke all on function public.nexo_notifications_on_post_comment() from public, anon, authenticated;

drop trigger if exists nexo_notifications_friend_request_insert on public.friend_requests;
create trigger nexo_notifications_friend_request_insert
    after insert on public.friend_requests
    for each row execute function public.nexo_notifications_on_friend_request();

drop trigger if exists nexo_notifications_friend_request_accepted on public.friend_requests;
create trigger nexo_notifications_friend_request_accepted
    after update of status on public.friend_requests
    for each row execute function public.nexo_notifications_on_friend_request_accepted();

drop trigger if exists nexo_notifications_group_invitation_insert on public.group_invitations;
create trigger nexo_notifications_group_invitation_insert
    after insert on public.group_invitations
    for each row execute function public.nexo_notifications_on_group_invitation();

drop trigger if exists nexo_notifications_message_insert on public.messages;
create trigger nexo_notifications_message_insert
    after insert on public.messages
    for each row execute function public.nexo_notifications_on_message();

drop trigger if exists nexo_notifications_post_reaction_insert on public.post_reactions;
create trigger nexo_notifications_post_reaction_insert
    after insert on public.post_reactions
    for each row execute function public.nexo_notifications_on_post_reaction();

drop trigger if exists nexo_notifications_post_comment_insert on public.post_comments;
create trigger nexo_notifications_post_comment_insert
    after insert on public.post_comments
    for each row execute function public.nexo_notifications_on_post_comment();

do $publication$
begin
    if exists (select 1 from pg_catalog.pg_publication where pubname = 'supabase_realtime')
       and not exists (
           select 1 from pg_catalog.pg_publication_tables
           where pubname = 'supabase_realtime'
             and schemaname = 'public'
             and tablename = 'member_notifications'
       ) then
        execute 'alter publication supabase_realtime add table public.member_notifications';
    end if;
end;
$publication$;
