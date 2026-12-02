alter table public.conversation_members
  add column if not exists chat_theme text not null default 'default';

alter table public.conversation_members
  drop constraint if exists conversation_members_chat_theme_check;

alter table public.conversation_members
  add constraint conversation_members_chat_theme_check
  check (chat_theme in ('default','ocean','forest','sunset','lavender','midnight'));

create or replace function public.nexo_messaging_get_chat_theme(p_conversation_id uuid)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_theme text;
begin
  if (select auth.uid()) is null then
    raise exception 'Authentication required';
  end if;

  select cm.chat_theme
    into v_theme
  from public.conversation_members cm
  where cm.conversation_id = p_conversation_id
    and cm.user_id = (select auth.uid())
    and cm.left_at is null
  limit 1;

  if v_theme is null then
    raise exception 'Conversation unavailable';
  end if;

  return v_theme;
end;
$$;

create or replace function public.nexo_messaging_set_chat_theme(
  p_conversation_id uuid,
  p_theme text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_updated integer;
begin
  if (select auth.uid()) is null then
    raise exception 'Authentication required';
  end if;

  if p_theme not in ('default','ocean','forest','sunset','lavender','midnight') then
    raise exception 'Invalid chat theme';
  end if;

  update public.conversation_members cm
  set chat_theme = p_theme
  where cm.conversation_id = p_conversation_id
    and cm.user_id = (select auth.uid())
    and cm.left_at is null;

  get diagnostics v_updated = row_count;
  return v_updated = 1;
end;
$$;

revoke all on function public.nexo_messaging_get_chat_theme(uuid) from public, anon;
revoke all on function public.nexo_messaging_set_chat_theme(uuid,text) from public, anon;
grant execute on function public.nexo_messaging_get_chat_theme(uuid) to authenticated;
grant execute on function public.nexo_messaging_set_chat_theme(uuid,text) to authenticated;
