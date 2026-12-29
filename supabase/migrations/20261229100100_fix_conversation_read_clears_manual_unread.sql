-- Keep conversation unread state consistent with opening a conversation.
-- Reading a conversation must clear a manual "mark unread" flag.
-- This migration is intentionally separate from the historical poll/location migration.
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

revoke all on function public.nexo_messaging_mark_conversation_read(uuid) from public, anon;
grant execute on function public.nexo_messaging_mark_conversation_read(uuid) to authenticated;
