-- Fix the idempotent text-message RPC to use the current profiles status column.
-- The previous 3-argument overload referenced a removed profiles.is_active column,
-- causing all client_message_id-based text sends to fail after the migration.
create or replace function public.nexo_messaging_send_text(
  p_conversation_id uuid,
  p_body text,
  p_client_message_id uuid
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_sender_id uuid := auth.uid();
  v_conversation_type text;
  v_recipient_id uuid;
  v_message_id uuid;
  v_existing_message_type text;
  v_existing_body text;
  v_clean_body text := pg_catalog.btrim(p_body);
begin
  if v_sender_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;
  if p_conversation_id is null
     or p_client_message_id is null
     or p_body is null
     or v_clean_body = ''
     or pg_catalog.length(p_body) > 10000 then
    raise exception 'Invalid message request' using errcode = '22023';
  end if;
  if not exists (
    select 1 from public.profiles p
    where p.id = v_sender_id and p.account_status = 'active'
  ) then
    raise exception 'Active account required' using errcode = '42501';
  end if;

  select c.conversation_type into v_conversation_type
  from public.conversations c
  where c.id = p_conversation_id
    and exists (
      select 1 from public.conversation_members cm
      where cm.conversation_id = c.id
        and cm.user_id = v_sender_id
        and cm.left_at is null
    );

  if v_conversation_type is null then
    raise exception 'Conversation unavailable' using errcode = '42501';
  end if;

  if v_conversation_type = 'channel' and not exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id = v_sender_id
      and cm.left_at is null
      and cm.member_role in ('admin', 'moderator')
  ) then
    raise exception 'Only channel administrators can post messages' using errcode = '42501';
  end if;

  if v_conversation_type = 'direct' then
    select cm.user_id into v_recipient_id
    from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id <> v_sender_id
      and cm.left_at is null
    limit 1;

    if v_recipient_id is null
       or not public.nexo_messaging_can_send_private_message(v_sender_id, v_recipient_id) then
      raise exception 'This conversation is unavailable for messaging' using errcode = '42501';
    end if;
  end if;

  select m.id, m.message_type, m.body
    into v_message_id, v_existing_message_type, v_existing_body
  from public.messages m
  where m.conversation_id = p_conversation_id
    and m.sender_id = v_sender_id
    and m.client_message_id = p_client_message_id
  for update;

  if v_message_id is not null then
    if v_existing_message_type <> 'text'
       or v_existing_body is distinct from v_clean_body then
      raise exception 'Client message ID has already been used for different content'
        using errcode = '23505';
    end if;
    return v_message_id;
  end if;

  insert into public.messages (
    conversation_id, sender_id, message_type, body, client_message_id
  )
  values (
    p_conversation_id, v_sender_id, 'text', v_clean_body, p_client_message_id
  )
  on conflict (conversation_id, sender_id, client_message_id)
    where client_message_id is not null
    do nothing
  returning id into v_message_id;

  if v_message_id is null then
    select m.id, m.message_type, m.body
      into v_message_id, v_existing_message_type, v_existing_body
    from public.messages m
    where m.conversation_id = p_conversation_id
      and m.sender_id = v_sender_id
      and m.client_message_id = p_client_message_id
    for update;

    if v_message_id is null then
      raise exception 'Could not resolve the idempotent message send' using errcode = '40001';
    end if;
    if v_existing_message_type <> 'text'
       or v_existing_body is distinct from v_clean_body then
      raise exception 'Client message ID has already been used for different content'
        using errcode = '23505';
    end if;
    return v_message_id;
  end if;

  update public.conversations
  set updated_at = pg_catalog.now()
  where id = p_conversation_id;

  return v_message_id;
end;
$function$;

revoke all on function public.nexo_messaging_send_text(uuid,text,uuid) from public, anon;
grant execute on function public.nexo_messaging_send_text(uuid,text,uuid) to authenticated, service_role;
