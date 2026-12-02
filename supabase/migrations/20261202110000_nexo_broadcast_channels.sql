
-- NEXO broadcast channels use the existing conversation/message pipeline.
-- Public read/follow, publisher-only posts, and private subscriber identity.
begin;

alter table public.conversations
    drop constraint if exists conversations_conversation_type_check;
alter table public.conversations
    add constraint conversations_conversation_type_check
    check (conversation_type in ('direct', 'group', 'channel'));

create table public.broadcast_channel_settings (
    conversation_id uuid primary key references public.conversations(id) on delete cascade,
    created_by uuid not null references auth.users(id) on delete restrict,
    is_public boolean not null default true,
    created_at timestamptz not null default pg_catalog.now()
);
create index broadcast_channel_settings_public_created_idx
    on public.broadcast_channel_settings (created_at desc)
    where is_public is true;

alter table public.broadcast_channel_settings enable row level security;
revoke all on table public.broadcast_channel_settings from public, anon, authenticated;

create or replace function public.nexo_channels_create(p_title text, p_description text default null)
returns uuid language plpgsql security definer set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_conversation_id uuid;
    v_owned_count integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active') then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if p_title is null or pg_catalog.btrim(p_title) = ''
       or pg_catalog.length(pg_catalog.btrim(p_title)) > 80
       or pg_catalog.length(coalesce(p_description, '')) > 500 then
        raise exception 'Enter a channel name up to 80 characters and description up to 500 characters'
            using errcode = '22023';
    end if;

    select pg_catalog.count(*)::integer into v_owned_count
    from public.broadcast_channel_settings s where s.created_by = v_user_id;
    if v_owned_count >= 10 then
        raise exception 'You can create up to 10 broadcast channels' using errcode = '42501';
    end if;

    insert into public.conversations (conversation_type, title, description, created_by, member_invite_policy)
    values ('channel', pg_catalog.btrim(p_title),
            nullif(pg_catalog.btrim(coalesce(p_description, '')), ''),
            v_user_id, 'admins_only')
    returning id into v_conversation_id;

    insert into public.conversation_members (conversation_id, user_id, member_role)
    values (v_conversation_id, v_user_id, 'admin');

    insert into public.broadcast_channel_settings (conversation_id, created_by, is_public)
    values (v_conversation_id, v_user_id, true);

    return v_conversation_id;
end;
$function$;

create or replace function public.nexo_channels_discover(
    p_search text default null,
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    conversation_id uuid,
    channel_title text,
    channel_description text,
    subscriber_count bigint,
    is_subscribed boolean,
    is_publisher boolean,
    created_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (select 1 from public.profiles p where p.id = auth.uid() and p.account_status = 'active') then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if p_limit is null or p_limit < 1 or p_limit > 50
       or p_offset is null or p_offset < 0 or p_offset > 5000 then
        raise exception 'Invalid channel page request' using errcode = '22023';
    end if;

    return query
    select
        c.id,
        c.title,
        c.description,
        (select pg_catalog.count(*) from public.conversation_members cm_count
         where cm_count.conversation_id = c.id and cm_count.left_at is null),
        exists (select 1 from public.conversation_members cm_me
                where cm_me.conversation_id = c.id and cm_me.user_id = auth.uid() and cm_me.left_at is null),
        exists (select 1 from public.conversation_members cm_admin
                where cm_admin.conversation_id = c.id and cm_admin.user_id = auth.uid()
                  and cm_admin.left_at is null and cm_admin.member_role = 'admin'),
        c.created_at
    from public.broadcast_channel_settings s
    join public.conversations c on c.id = s.conversation_id
    where s.is_public is true and c.conversation_type = 'channel'
      and (nullif(pg_catalog.btrim(coalesce(p_search, '')), '') is null
           or c.title ilike '%' || pg_catalog.btrim(p_search) || '%'
           or coalesce(c.description, '') ilike '%' || pg_catalog.btrim(p_search) || '%')
      and not exists (
          select 1
          from public.conversation_members publisher
          join public.user_blocks ub
            on (ub.blocker_id = auth.uid() and ub.blocked_id = publisher.user_id)
            or (ub.blocker_id = publisher.user_id and ub.blocked_id = auth.uid())
          where publisher.conversation_id = c.id
            and publisher.left_at is null and publisher.member_role = 'admin'
      )
    order by c.created_at desc, c.id desc
    limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_channels_join(p_conversation_id uuid)
returns boolean language plpgsql security definer set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active') then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if p_conversation_id is null or not exists (
        select 1 from public.broadcast_channel_settings s
        join public.conversations c on c.id = s.conversation_id
        where s.conversation_id = p_conversation_id and s.is_public is true and c.conversation_type = 'channel'
    ) then
        raise exception 'This public channel is unavailable' using errcode = '42501';
    end if;
    if exists (
        select 1
        from public.conversation_members publisher
        join public.user_blocks ub
          on (ub.blocker_id = v_user_id and ub.blocked_id = publisher.user_id)
          or (ub.blocker_id = publisher.user_id and ub.blocked_id = v_user_id)
        where publisher.conversation_id = p_conversation_id
          and publisher.left_at is null and publisher.member_role = 'admin'
    ) then
        raise exception 'This channel is unavailable for this account' using errcode = '42501';
    end if;

    if exists (select 1 from public.conversation_members cm
               where cm.conversation_id = p_conversation_id and cm.user_id = v_user_id and cm.left_at is null) then
        return true;
    end if;

    if exists (select 1 from public.conversation_members cm
               where cm.conversation_id = p_conversation_id and cm.user_id = v_user_id) then
        update public.conversation_members
        set left_at = null, joined_at = pg_catalog.now(), last_read_at = pg_catalog.now(),
            archived_at = null, marked_unread_at = null
        where conversation_id = p_conversation_id and user_id = v_user_id;
    else
        insert into public.conversation_members (conversation_id, user_id, member_role, last_read_at)
        values (p_conversation_id, v_user_id, 'member', pg_catalog.now());
    end if;
    return true;
end;
$function$;

create or replace function public.nexo_channels_leave(p_conversation_id uuid)
returns boolean language plpgsql security definer set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_role text;
    v_other_publishers integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active') then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if not exists (select 1 from public.conversations c where c.id = p_conversation_id and c.conversation_type = 'channel') then
        raise exception 'Channel unavailable' using errcode = '42501';
    end if;

    select cm.member_role into v_role
    from public.conversation_members cm
    where cm.conversation_id = p_conversation_id and cm.user_id = v_user_id and cm.left_at is null
    for update;
    if not found then return false; end if;

    if v_role = 'admin' then
        select pg_catalog.count(*)::integer into v_other_publishers
        from public.conversation_members cm
        where cm.conversation_id = p_conversation_id and cm.left_at is null
          and cm.member_role = 'admin' and cm.user_id <> v_user_id;
        if v_other_publishers = 0 then
            raise exception 'Promote another publisher before leaving this channel' using errcode = '42501';
        end if;
    end if;

    update public.conversation_members
    set left_at = pg_catalog.now(), archived_at = null
    where conversation_id = p_conversation_id and user_id = v_user_id and left_at is null;
    return true;
end;
$function$;

create or replace function public.nexo_channels_get_members(
    p_conversation_id uuid,
    p_limit integer default 100,
    p_offset integer default 0
)
returns table (user_id uuid, display_name text, member_role text, joined_at timestamptz)
language plpgsql stable security definer set search_path = ''
as $function$
begin
    if auth.uid() is null then raise exception 'Authentication required' using errcode = '28000'; end if;
    if not exists (
        select 1 from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = p_conversation_id and cm.user_id = auth.uid()
          and cm.left_at is null and cm.member_role = 'admin' and c.conversation_type = 'channel'
    ) then
        raise exception 'Only channel publishers can manage subscribers' using errcode = '42501';
    end if;
    if p_limit is null or p_limit < 1 or p_limit > 100
       or p_offset is null or p_offset < 0 or p_offset > 5000 then
        raise exception 'Invalid channel member page' using errcode = '22023';
    end if;

    return query
    select
        cm.user_id,
        case
          when cm.user_id = auth.uid() or coalesce(pp.allow_name_discovery, false)
            then coalesce(nullif(pg_catalog.btrim(coalesce(p.first_name, '') || ' ' || coalesce(p.last_name, '')), ''), 'NEXO member')
          when coalesce(pp.allow_username_discovery, false)
            then coalesce(nullif(p.username, ''), 'NEXO member')
          else 'NEXO member'
        end,
        cm.member_role,
        cm.joined_at
    from public.conversation_members cm
    join public.profiles p on p.id = cm.user_id and p.account_status = 'active'
    left join public.profile_privacy pp on pp.user_id = p.id
    where cm.conversation_id = p_conversation_id and cm.left_at is null
    order by case when cm.member_role = 'admin' then 0 else 1 end, cm.joined_at asc
    limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_channels_set_publisher(
    p_conversation_id uuid,
    p_target_user_id uuid,
    p_is_publisher boolean
)
returns boolean language plpgsql security definer set search_path = ''
as $function$
declare
    v_target_role text;
    v_other_publishers integer;
begin
    if auth.uid() is null then raise exception 'Authentication required' using errcode = '28000'; end if;
    if p_conversation_id is null or p_target_user_id is null or p_is_publisher is null then
        raise exception 'Invalid publisher change' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p where p.id = auth.uid() and p.account_status = 'active'
    ) then raise exception 'Active account required' using errcode = '42501'; end if;
    if not exists (
        select 1 from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = p_conversation_id and cm.user_id = auth.uid()
          and cm.left_at is null and cm.member_role = 'admin' and c.conversation_type = 'channel'
    ) then raise exception 'Only channel publishers can change publisher access' using errcode = '42501'; end if;

    select cm.member_role into v_target_role
    from public.conversation_members cm
    where cm.conversation_id = p_conversation_id and cm.user_id = p_target_user_id and cm.left_at is null
    for update;
    if not found then raise exception 'Channel subscriber unavailable' using errcode = '42501'; end if;

    if not p_is_publisher and v_target_role = 'admin' then
        select pg_catalog.count(*)::integer into v_other_publishers
        from public.conversation_members cm
        where cm.conversation_id = p_conversation_id and cm.left_at is null
          and cm.member_role = 'admin' and cm.user_id <> p_target_user_id;
        if v_other_publishers = 0 then
            raise exception 'A channel must keep at least one publisher' using errcode = '42501';
        end if;
    end if;

    update public.conversation_members
    set member_role = case when p_is_publisher then 'admin' else 'member' end
    where conversation_id = p_conversation_id and user_id = p_target_user_id and left_at is null;
    return true;
end;
$function$;

create or replace function public.nexo_messaging_can_view_conversation_member(
    p_conversation_id uuid,
    p_target_user_id uuid
)
returns boolean language sql stable security definer set search_path = ''
as $function$
    select auth.uid() is not null
       and p_conversation_id is not null
       and p_target_user_id is not null
       and exists (
           select 1
           from public.conversations c
           join public.conversation_members mine
             on mine.conversation_id = c.id
            and mine.user_id = auth.uid()
            and mine.left_at is null
           join public.conversation_members target_member
             on target_member.conversation_id = c.id
            and target_member.user_id = p_target_user_id
            and target_member.left_at is null
           where c.id = p_conversation_id
             and (c.conversation_type <> 'channel'
                  or p_target_user_id = auth.uid()
                  or target_member.member_role = 'admin')
       );
$function$;

revoke all on function public.nexo_messaging_can_view_conversation_member(uuid, uuid) from public, anon, authenticated;
grant execute on function public.nexo_messaging_can_view_conversation_member(uuid, uuid) to authenticated;

drop policy if exists "Members can view participants in their conversations" on public.conversation_members;
create policy "Members can view permitted conversation participants"
on public.conversation_members for select to authenticated
using (public.nexo_messaging_can_view_conversation_member(conversation_id, user_id));

revoke all on function public.nexo_channels_create(text, text) from public, anon, authenticated;
revoke all on function public.nexo_channels_discover(text, integer, integer) from public, anon, authenticated;
revoke all on function public.nexo_channels_join(uuid) from public, anon, authenticated;
revoke all on function public.nexo_channels_leave(uuid) from public, anon, authenticated;
revoke all on function public.nexo_channels_get_members(uuid, integer, integer) from public, anon, authenticated;
revoke all on function public.nexo_channels_set_publisher(uuid, uuid, boolean) from public, anon, authenticated;
grant execute on function public.nexo_channels_create(text, text) to authenticated;
grant execute on function public.nexo_channels_discover(text, integer, integer) to authenticated;
grant execute on function public.nexo_channels_join(uuid) to authenticated;
grant execute on function public.nexo_channels_leave(uuid) to authenticated;
grant execute on function public.nexo_channels_get_members(uuid, integer, integer) to authenticated;
grant execute on function public.nexo_channels_set_publisher(uuid, uuid, boolean) to authenticated;


CREATE OR REPLACE FUNCTION public.nexo_messaging_send_text(p_conversation_id uuid, p_body text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_message_id uuid;
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '28000';
    END IF;
    IF p_conversation_id IS NULL
       OR p_body IS NULL
       OR pg_catalog.btrim(p_body) = ''
       OR pg_catalog.length(p_body) > 10000 THEN
        RAISE EXCEPTION 'Invalid message request' USING ERRCODE = '22023';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active account required' USING ERRCODE = '42501';
    END IF;

    SELECT c.conversation_type
    INTO v_conversation_type
    FROM public.conversations c
    WHERE c.id = p_conversation_id;

    IF v_conversation_type = 'group' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Active group membership required' USING ERRCODE = '42501';
        END IF;
    ELSIF v_conversation_type = 'channel' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
              AND cm.member_role = 'admin'
        ) THEN
            RAISE EXCEPTION 'Only channel publishers can post' USING ERRCODE = '42501';
        END IF;

    ELSIF v_conversation_type = 'direct' THEN
        IF (
            SELECT pg_catalog.count(*)
            FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id AND cm.left_at IS NULL
        ) <> 2 OR NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id AND cm.left_at IS NULL
        ) THEN
            RAISE EXCEPTION 'Invalid direct conversation membership' USING ERRCODE = '42501';
        END IF;

        SELECT cm.user_id INTO v_recipient_id
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id <> v_sender_id AND cm.left_at IS NULL
        LIMIT 1;

        IF v_recipient_id IS NULL OR NOT EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = v_recipient_id AND p.account_status = 'active'
        ) THEN
            RAISE EXCEPTION 'Recipient account unavailable' USING ERRCODE = '42501';
        END IF;

        IF NOT public.nexo_messaging_can_send_private_message(v_sender_id, v_recipient_id) THEN
            RAISE EXCEPTION 'Recipient is not accepting messages' USING ERRCODE = '42501';
        END IF;
    ELSE
        RAISE EXCEPTION 'Conversation unavailable' USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.messages (conversation_id, sender_id, message_type, body)
    VALUES (p_conversation_id, v_sender_id, 'text', p_body)
    RETURNING id INTO v_message_id;

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_conversation_id;

    RETURN v_message_id;
END;
$function$


CREATE OR REPLACE FUNCTION public.nexo_messaging_reply_text(p_conversation_id uuid, p_reply_to_message_id uuid, p_body text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_privacy text;
    v_message_id uuid;
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '28000';
    END IF;

    IF p_conversation_id IS NULL
       OR p_reply_to_message_id IS NULL
       OR p_body IS NULL
       OR pg_catalog.btrim(p_body) = ''
       OR pg_catalog.length(p_body) > 10000 THEN
        RAISE EXCEPTION 'Invalid reply request'
            USING ERRCODE = '22023';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id
          AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active account required'
            USING ERRCODE = '42501';
    END IF;

    SELECT c.conversation_type INTO v_conversation_type
    FROM public.conversations c
    WHERE c.id = p_conversation_id;

    IF NOT EXISTS (
        SELECT 1 FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id = v_sender_id
          AND cm.left_at IS NULL
    ) THEN
        RAISE EXCEPTION 'Active conversation membership required'
            USING ERRCODE = '42501';
    END IF;

    IF v_conversation_type = 'direct' THEN
        IF (
            SELECT pg_catalog.count(*)
            FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.left_at IS NULL
        ) <> 2 THEN
            RAISE EXCEPTION 'Invalid direct conversation'
                USING ERRCODE = '42501';
        END IF;

        SELECT cm.user_id INTO v_recipient_id
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id <> v_sender_id
          AND cm.left_at IS NULL
        LIMIT 1;

        IF v_recipient_id IS NULL
           OR NOT EXISTS (
               SELECT 1 FROM public.profiles p
               WHERE p.id = v_recipient_id
                 AND p.account_status = 'active'
           ) THEN
            RAISE EXCEPTION 'Recipient unavailable'
                USING ERRCODE = '42501';
        END IF;

        SELECT mps.allow_messages_from INTO v_privacy
        FROM public.message_privacy_settings mps
        WHERE mps.user_id = v_recipient_id;

        v_privacy := COALESCE(v_privacy, 'friends_only');

        IF v_privacy = 'nobody'
           OR (
               v_privacy = 'friends_only'
               AND NOT public.nexo_are_friends(v_sender_id, v_recipient_id)
           )
           OR v_privacy NOT IN ('everyone', 'friends_only') THEN
            RAISE EXCEPTION 'Recipient is not accepting messages'
                USING ERRCODE = '42501';
        END IF;

    ELSIF v_conversation_type = 'channel' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
              AND cm.member_role = 'admin'
        ) THEN
            RAISE EXCEPTION 'Only channel publishers can post' USING ERRCODE = '42501';
        END IF;

    ELSIF v_conversation_type <> 'group' THEN
        RAISE EXCEPTION 'Conversation unavailable'
            USING ERRCODE = '42501';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM public.messages original
        WHERE original.id = p_reply_to_message_id
          AND original.conversation_id = p_conversation_id
          AND original.message_type = 'text'
          AND public.nexo_messaging_can_view_message(original.id)
    ) THEN
        RAISE EXCEPTION 'Original message unavailable'
            USING ERRCODE = '42501';
    END IF;

    INSERT INTO public.messages (
        conversation_id, sender_id, message_type, body,
        reply_to_message_id
    )
    VALUES (
        p_conversation_id, v_sender_id, 'text', p_body,
        p_reply_to_message_id
    )
    RETURNING id INTO v_message_id;

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_conversation_id;

    RETURN v_message_id;
END;
$function$


CREATE OR REPLACE FUNCTION public.nexo_messaging_forward_text(p_source_message_id uuid, p_destination_conversation_id uuid)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_source public.messages%ROWTYPE;
    v_destination_type text;
    v_recipient_id uuid;
    v_privacy text;
    v_new_message_id uuid;
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '42501';
    END IF;

    IF p_source_message_id IS NULL
       OR p_destination_conversation_id IS NULL THEN
        RAISE EXCEPTION 'Invalid forwarding request'
            USING ERRCODE = '22023';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id
          AND p.account_status = 'active'
    ) THEN
        RAISE EXCEPTION 'Active profile required'
            USING ERRCODE = '42501';
    END IF;

    SELECT m.* INTO v_source
    FROM public.messages m
    WHERE m.id = p_source_message_id
      AND m.message_type = 'text'
      AND m.deleted_at IS NULL
      AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now());

    IF NOT FOUND
       OR NOT public.nexo_messaging_can_view_message(p_source_message_id)
       OR v_source.body IS NULL
       OR pg_catalog.btrim(v_source.body) = '' THEN
        RAISE EXCEPTION 'Original message is unavailable';
    END IF;

    SELECT c.conversation_type INTO v_destination_type
    FROM public.conversations c
    WHERE c.id = p_destination_conversation_id;

    IF NOT EXISTS (
        SELECT 1 FROM public.conversation_members cm
        WHERE cm.conversation_id = p_destination_conversation_id
          AND cm.user_id = v_sender_id
          AND cm.left_at IS NULL
    ) THEN
        RAISE EXCEPTION 'Destination membership required'
            USING ERRCODE = '42501';
    END IF;

    IF v_destination_type = 'direct' THEN
        IF (
            SELECT pg_catalog.count(*)
            FROM public.conversation_members cm
            WHERE cm.conversation_id = p_destination_conversation_id
              AND cm.left_at IS NULL
        ) <> 2 THEN
            RAISE EXCEPTION 'Invalid direct conversation';
        END IF;

        SELECT cm.user_id INTO v_recipient_id
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_destination_conversation_id
          AND cm.user_id <> v_sender_id
          AND cm.left_at IS NULL
        LIMIT 1;

        IF v_recipient_id IS NULL
           OR NOT EXISTS (
               SELECT 1 FROM public.profiles p
               WHERE p.id = v_recipient_id
                 AND p.account_status = 'active'
           ) THEN
            RAISE EXCEPTION 'Recipient unavailable';
        END IF;

        SELECT mps.allow_messages_from INTO v_privacy
        FROM public.message_privacy_settings mps
        WHERE mps.user_id = v_recipient_id;

        v_privacy := COALESCE(v_privacy, 'friends_only');

        IF v_privacy = 'nobody'
           OR (
               v_privacy = 'friends_only'
               AND NOT public.nexo_are_friends(v_sender_id, v_recipient_id)
           )
           OR v_privacy NOT IN ('everyone', 'friends_only') THEN
            RAISE EXCEPTION 'Recipient does not accept messages'
                USING ERRCODE = '42501';
        END IF;

    ELSIF v_destination_type = 'channel' THEN
        IF NOT EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_destination_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
              AND cm.member_role = 'admin'
        ) THEN
            RAISE EXCEPTION 'Only channel publishers can post' USING ERRCODE = '42501';
        END IF;

    ELSIF v_destination_type <> 'group' THEN
        RAISE EXCEPTION 'Invalid destination conversation';
    END IF;

    INSERT INTO public.messages (
        conversation_id, sender_id, message_type,
        body, forwarded_from_message_id
    )
    VALUES (
        p_destination_conversation_id, v_sender_id, 'text',
        v_source.body, v_source.id
    )
    RETURNING id INTO v_new_message_id;

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_destination_conversation_id;

    RETURN v_new_message_id;
END;
$function$


CREATE OR REPLACE FUNCTION public.nexo_messaging_can_upload_to_conversation(p_conversation_id uuid, p_storage_path text)
 RETURNS boolean
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_conversation_type text;
    v_recipient_id uuid;
    v_folders text[];
BEGIN
    IF v_sender_id IS NULL
       OR p_conversation_id IS NULL
       OR p_storage_path IS NULL THEN
        RETURN FALSE;
    END IF;

    v_folders := storage.foldername(p_storage_path);

    IF pg_catalog.cardinality(v_folders) <> 2
       OR v_folders[1] IS DISTINCT FROM v_sender_id::text
       OR v_folders[2] IS DISTINCT FROM p_conversation_id::text THEN
        RETURN FALSE;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.id = v_sender_id
          AND p.account_status = 'active'
    ) THEN
        RETURN FALSE;
    END IF;

    SELECT c.conversation_type
    INTO v_conversation_type
    FROM public.conversations c
    WHERE c.id = p_conversation_id;

    IF v_conversation_type = 'group' THEN
        RETURN EXISTS (
            SELECT 1
            FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
        );
    END IF;

    IF v_conversation_type = 'channel' THEN
        RETURN EXISTS (
            SELECT 1 FROM public.conversation_members cm
            WHERE cm.conversation_id = p_conversation_id
              AND cm.user_id = v_sender_id
              AND cm.left_at IS NULL
              AND cm.member_role = 'admin'
        );
    END IF;

    IF v_conversation_type <> 'direct' THEN
        RETURN FALSE;
    END IF;

    IF (
        SELECT pg_catalog.count(*)
        FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.left_at IS NULL
    ) <> 2 THEN
        RETURN FALSE;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.conversation_members cm
        WHERE cm.conversation_id = p_conversation_id
          AND cm.user_id = v_sender_id
          AND cm.left_at IS NULL
    ) THEN
        RETURN FALSE;
    END IF;

    SELECT cm.user_id INTO v_recipient_id
    FROM public.conversation_members cm
    WHERE cm.conversation_id = p_conversation_id
      AND cm.user_id <> v_sender_id
      AND cm.left_at IS NULL
    LIMIT 1;

    IF v_recipient_id IS NULL
       OR NOT EXISTS (
           SELECT 1 FROM public.profiles p
           WHERE p.id = v_recipient_id
             AND p.account_status = 'active'
       ) THEN
        RETURN FALSE;
    END IF;

    RETURN public.nexo_messaging_can_send_private_message(
        v_sender_id,
        v_recipient_id
    );
END;
$function$


CREATE OR REPLACE FUNCTION public.nexo_messaging_can_view_message(p_message_id uuid)
 RETURNS boolean
 LANGUAGE sql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
    SELECT
        auth.uid() IS NOT NULL
        AND p_message_id IS NOT NULL
        AND EXISTS (
            SELECT 1
            FROM public.messages m
            JOIN public.conversation_members cm
              ON cm.conversation_id = m.conversation_id
            WHERE m.id = p_message_id
              AND m.deleted_at IS NULL
              AND (m.expires_at IS NULL OR m.expires_at > pg_catalog.now())
              AND cm.user_id = auth.uid()
              AND cm.left_at IS NULL
              AND NOT EXISTS (
                  SELECT 1
                  FROM public.message_deletions md
                  WHERE md.message_id = m.id
                    AND md.user_id = auth.uid()
              )
              AND NOT EXISTS (
                  SELECT 1
                  FROM public.conversations c
                  JOIN public.conversation_members other_member
                    ON other_member.conversation_id = c.id
                   AND other_member.user_id <> auth.uid()
                   AND other_member.left_at IS NULL
                  JOIN public.user_blocks ub
                    ON (ub.blocker_id = auth.uid() AND ub.blocked_id = other_member.user_id)
                    OR (ub.blocker_id = other_member.user_id AND ub.blocked_id = auth.uid())
                  WHERE c.id = m.conversation_id
                    AND c.conversation_type = 'direct'
              )
              AND NOT EXISTS (
                  SELECT 1
                  FROM public.conversations c
                  JOIN public.conversation_members publisher
                    ON publisher.conversation_id = c.id
                   AND publisher.left_at IS NULL
                   AND publisher.member_role = 'admin'
                  JOIN public.user_blocks ub
                    ON (ub.blocker_id = auth.uid() AND ub.blocked_id = publisher.user_id)
                    OR (ub.blocker_id = publisher.user_id AND ub.blocked_id = auth.uid())
                  WHERE c.id = m.conversation_id
                    AND c.conversation_type = 'channel'
              )
        );
$function$


CREATE OR REPLACE FUNCTION public.nexo_messaging_pin_message(p_message_id uuid)
 RETURNS boolean
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
    v_conversation_id uuid;
    v_conversation_type text;
    v_member_role text;
    v_rows integer;
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    SELECT
        m.conversation_id,
        c.conversation_type
    INTO
        v_conversation_id,
        v_conversation_type
    FROM public.messages m
    JOIN public.conversations c
      ON c.id = m.conversation_id
    WHERE m.id = p_message_id
      AND m.deleted_at IS NULL
      AND (
          m.expires_at IS NULL
          OR m.expires_at > pg_catalog.now()
      );

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Message not found or unavailable';
    END IF;

    SELECT cm.member_role
    INTO v_member_role
    FROM public.conversation_members cm
    WHERE cm.conversation_id = v_conversation_id
      AND cm.user_id = auth.uid()
      AND cm.left_at IS NULL;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Not an active conversation member';
    END IF;

    IF v_conversation_type IN ('group', 'channel')
       AND v_member_role <> 'admin'
    THEN
        RAISE EXCEPTION 'Only group or channel publishers can pin messages';
    END IF;

    INSERT INTO public.message_pins (
        message_id,
        conversation_id,
        pinned_by
    )
    VALUES (
        p_message_id,
        v_conversation_id,
        auth.uid()
    )
    ON CONFLICT (message_id) DO NOTHING;

    GET DIAGNOSTICS v_rows = ROW_COUNT;

    RETURN v_rows > 0;
END;
$function$;

commit;