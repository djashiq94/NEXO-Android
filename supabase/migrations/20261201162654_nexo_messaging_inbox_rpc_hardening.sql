begin;

grant update (archived_at, last_read_at, marked_unread_at)
on public.conversation_members to authenticated;

drop policy if exists "Members can update own inbox controls"
on public.conversation_members;

create policy "Members can update own inbox controls"
on public.conversation_members
for update
to authenticated
using (user_id = auth.uid() and left_at is null)
with check (user_id = auth.uid() and left_at is null);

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
security invoker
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
security invoker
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
security invoker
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
        (select max(m.created_at) - interval '1 microsecond'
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

revoke all on function public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) from public, anon;
revoke all on function public.nexo_messaging_set_conversation_archived(uuid,boolean) from public, anon;
revoke all on function public.nexo_messaging_mark_conversation_unread(uuid) from public, anon;

grant execute on function public.nexo_messaging_get_my_conversation_memberships(boolean,integer,integer) to authenticated;
grant execute on function public.nexo_messaging_set_conversation_archived(uuid,boolean) to authenticated;
grant execute on function public.nexo_messaging_mark_conversation_unread(uuid) to authenticated;

commit;