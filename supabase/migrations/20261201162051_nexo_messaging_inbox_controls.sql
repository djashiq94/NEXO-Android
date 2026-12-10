begin;

alter table public.conversation_members
  add column if not exists marked_unread_at timestamptz;

create index if not exists idx_conversation_members_inbox_active
  on public.conversation_members(user_id, archived_at, joined_at desc)
  where left_at is null;

create or replace function public.nexo_messaging_get_my_conversation_memberships(
  p_archived boolean default false,
  p_limit integer default 30,
  p_offset integer default 0
)
returns table(
  id uuid,
  conversation_id uuid,
  user_id uuid,
  member_role text,
  joined_at timestamptz,
  last_read_at timestamptz,
  archived_at timestamptz,
  left_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.account_status = 'active'
  ) then
    raise exception 'Active profile required' using errcode = '42501';
  end if;
  if p_limit is null or p_limit < 1 or p_limit > 100 then
    raise exception 'Limit must be between 1 and 100';
  end if;
  if p_offset is null or p_offset < 0 or p_offset > 100000 then
    raise exception 'Invalid inbox offset';
  end if;

  return query
  select cm.id, cm.conversation_id, cm.user_id, cm.member_role,
         cm.joined_at, cm.last_read_at, cm.archived_at, cm.left_at
  from public.conversation_members cm
  where cm.user_id = auth.uid()
    and cm.left_at is null
    and ((coalesce(p_archived,false) and cm.archived_at is not null)
      or (not coalesce(p_archived,false) and cm.archived_at is null))
  order by coalesce(
    (select max(m.created_at)
     from public.messages m
     where m.conversation_id = cm.conversation_id
       and m.deleted_at is null
       and (m.expires_at is null or m.expires_at > pg_catalog.now())),
    cm.joined_at
  ) desc, cm.conversation_id desc
  limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_messaging_set_conversation_archived(
  p_conversation_id uuid,
  p_archived boolean
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if p_conversation_id is null or p_archived is null then
    raise exception 'Conversation and archive state are required';
  end if;

  update public.conversation_members cm
  set archived_at = case when p_archived then pg_catalog.now() else null end
  where cm.conversation_id = p_conversation_id
    and cm.user_id = auth.uid()
    and cm.left_at is null;

  if not found then
    raise exception 'Active conversation membership required' using errcode = '42501';
  end if;
  return true;
end;
$$;

create or replace function public.nexo_messaging_mark_conversation_unread(
  p_conversation_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if p_conversation_id is null then
    raise exception 'Conversation ID is required';
  end if;

  update public.conversation_members cm
  set last_read_at = coalesce(
        (select pg_catalog.max(m.created_at) - interval '1 microsecond'
         from public.messages m
         where m.conversation_id = p_conversation_id
           and m.deleted_at is null
           and (m.expires_at is null or m.expires_at > pg_catalog.now())),
        cm.joined_at
      ),
      marked_unread_at = pg_catalog.now()
  where cm.conversation_id = p_conversation_id
    and cm.user_id = auth.uid()
    and cm.left_at is null;

  if not found then
    raise exception 'Active conversation membership required' using errcode = '42501';
  end if;
  return true;
end;
$$;

create or replace function public.nexo_messaging_get_unread_counts()
returns table(conversation_id uuid, unread_count bigint)
language sql
stable
security definer
set search_path = ''
as $$
  select
    cm.conversation_id,
    greatest(
      pg_catalog.count(m.id)::bigint,
      case when cm.marked_unread_at is not null then 1::bigint else 0::bigint end
    ) as unread_count
  from public.conversation_members cm
  left join public.messages m
    on m.conversation_id = cm.conversation_id
    and m.sender_id is distinct from auth.uid()
    and m.created_at > coalesce(cm.last_read_at, cm.joined_at)
    and public.nexo_messaging_can_view_message(m.id)
  where auth.uid() is not null
    and cm.user_id = auth.uid()
    and cm.left_at is null
    and cm.archived_at is null
    and exists (
      select 1 from public.profiles p
      where p.id = auth.uid() and p.account_status = 'active'
    )
  group by cm.conversation_id, cm.marked_unread_at;
$$;

-- Reading a conversation clears its manual unread marker.
create or replace function public.nexo_messaging_mark_conversation_read(p_conversation_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_now timestamptz := pg_catalog.now();
  v_timer_seconds integer := 0;
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;
  if p_conversation_id is null then
    raise exception 'Conversation ID is required';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id = v_user_id and p.account_status = 'active'
  ) then
    raise exception 'Active profile required' using errcode = '42501';
  end if;
  if not exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id = v_user_id and cm.left_at is null
  ) then
    raise exception 'Active conversation membership required' using errcode = '42501';
  end if;

  select c.disappearing_timer_seconds into v_timer_seconds
  from public.conversations c where c.id = p_conversation_id;

  if coalesce(v_timer_seconds, 0) > 0 then
    update public.messages m
    set expires_at = v_now + pg_catalog.make_interval(secs => v_timer_seconds)
    where m.conversation_id = p_conversation_id
      and m.sender_id is distinct from v_user_id
      and m.expires_at is null
      and public.nexo_messaging_can_view_message(m.id)
      and not exists (
        select 1 from public.message_receipts mr
        where mr.message_id = m.id and mr.read_at is not null
      );
  end if;

  insert into public.message_receipts(message_id, user_id, delivered_at, read_at)
  select m.id, v_user_id, v_now, v_now
  from public.messages m
  where m.conversation_id = p_conversation_id
    and m.sender_id is distinct from v_user_id
    and public.nexo_messaging_can_view_message(m.id)
  on conflict (message_id, user_id)
  do update set
    delivered_at = coalesce(public.message_receipts.delivered_at, excluded.delivered_at),
    read_at = coalesce(public.message_receipts.read_at, excluded.read_at);

  update public.conversation_members
  set last_read_at = v_now, marked_unread_at = null
  where conversation_id = p_conversation_id
    and user_id = v_user_id
    and left_at is null;

  return true;
end;
$$;

revoke all on function public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) from public, anon;
revoke all on function public.nexo_messaging_set_conversation_archived(uuid,boolean) from public, anon;
revoke all on function public.nexo_messaging_mark_conversation_unread(uuid) from public, anon;
revoke all on function public.nexo_messaging_get_unread_counts() from public, anon;
revoke all on function public.nexo_messaging_mark_conversation_read(uuid) from public, anon;

grant execute on function public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) to authenticated;
grant execute on function public.nexo_messaging_set_conversation_archived(uuid,boolean) to authenticated;
grant execute on function public.nexo_messaging_mark_conversation_unread(uuid) to authenticated;
grant execute on function public.nexo_messaging_get_unread_counts() to authenticated;
grant execute on function public.nexo_messaging_mark_conversation_read(uuid) to authenticated;

commit;