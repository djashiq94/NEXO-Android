-- NEXO Messenger metadata foundation
-- Additive/idempotent only. Existing RPC-driven messaging security remains authoritative.

create table if not exists public.user_notes (
  user_id uuid primary key references public.profiles(id) on delete cascade,
  note_text text not null,
  expires_at timestamptz not null default (now() + interval '24 hours'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint user_notes_text_length check (char_length(trim(note_text)) between 1 and 80)
);

create index if not exists idx_user_notes_expires_at on public.user_notes(expires_at);
alter table public.user_notes enable row level security;

drop policy if exists user_notes_select_active on public.user_notes;
create policy user_notes_select_active on public.user_notes
for select to authenticated
using (
  expires_at > now()
  and (
    user_id = auth.uid()
    or (
      exists (
        select 1
        from public.conversation_members cm_me
        join public.conversation_members cm_other
          on cm_other.conversation_id = cm_me.conversation_id
         and cm_other.user_id = user_notes.user_id
         and cm_other.left_at is null
        where cm_me.user_id = auth.uid()
          and cm_me.left_at is null
      )
      and not exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = auth.uid() and b.blocked_id = user_notes.user_id)
           or (b.blocker_id = user_notes.user_id and b.blocked_id = auth.uid())
      )
    )
  )
);

drop policy if exists user_notes_insert_own on public.user_notes;
create policy user_notes_insert_own on public.user_notes
for insert to authenticated
with check (user_id = auth.uid());

drop policy if exists user_notes_update_own on public.user_notes;
create policy user_notes_update_own on public.user_notes
for update to authenticated
using (user_id = auth.uid())
with check (user_id = auth.uid());

drop policy if exists user_notes_delete_own on public.user_notes;
create policy user_notes_delete_own on public.user_notes
for delete to authenticated
using (user_id = auth.uid());

alter table public.conversations
  add column if not exists bubble_color text,
  add column if not exists theme text,
  add column if not exists is_priority boolean not null default false,
  add column if not exists is_request boolean not null default false,
  add column if not exists disappearing_ttl_seconds integer,
  add column if not exists last_message_at timestamptz,
  add column if not exists last_message_preview text;

alter table public.conversation_members
  add column if not exists nickname text,
  add column if not exists notifications_enabled boolean not null default true,
  add column if not exists auto_save_photos boolean not null default false,
  add column if not exists read_receipts_enabled boolean not null default true,
  add column if not exists typing_indicator_enabled boolean not null default true,
  add column if not exists last_read_message_id uuid,
  add column if not exists deleted_at timestamptz;

create index if not exists idx_conversations_last_message_at
  on public.conversations(last_message_at desc nulls last);

create index if not exists idx_conversation_members_user_conversation
  on public.conversation_members(user_id, conversation_id);

create table if not exists public.message_permissions (
  conversation_id uuid primary key references public.conversations(id) on delete cascade,
  can_send_messages boolean not null default true,
  can_send_media boolean not null default true,
  can_send_voice boolean not null default true,
  can_send_links boolean not null default true,
  updated_by uuid references public.profiles(id) on delete set null,
  updated_at timestamptz not null default now()
);

alter table public.message_permissions enable row level security;

drop policy if exists message_permissions_select_member on public.message_permissions;
create policy message_permissions_select_member on public.message_permissions
for select to authenticated
using (
  exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = message_permissions.conversation_id
      and cm.user_id = auth.uid()
      and cm.left_at is null
  )
);

drop policy if exists message_permissions_write_member on public.message_permissions;
create policy message_permissions_write_member on public.message_permissions
for update to authenticated
using (
  exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = message_permissions.conversation_id
      and cm.user_id = auth.uid()
      and cm.left_at is null
      and cm.member_role in ('admin','owner')
  )
)
with check (
  exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = message_permissions.conversation_id
      and cm.user_id = auth.uid()
      and cm.left_at is null
      and cm.member_role in ('admin','owner')
  )
);

insert into public.message_permissions(conversation_id)
select c.id from public.conversations c
on conflict (conversation_id) do nothing;

create or replace function public.nexo_messenger_touch_last_message()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if tg_op = 'INSERT' then
    update public.conversations
       set last_message_at = new.created_at,
           last_message_preview = case
             when new.deleted_at is not null then null
             when new.message_type = 'text' then left(new.body, 240)
             when new.message_type = 'image' then 'sent an attachment.'
             when new.message_type = 'file' then 'sent a file.'
             when new.message_type = 'audio' then 'sent a voice message.'
             when new.message_type = 'call_event' then coalesce(left(new.body, 240), 'Call event')
             else left(coalesce(new.body, 'Message'), 240)
           end
     where id = new.conversation_id;
  elsif tg_op = 'UPDATE' and (
    old.deleted_at is distinct from new.deleted_at or old.body is distinct from new.body
  ) then
    update public.conversations
       set last_message_at = new.created_at,
           last_message_preview = case
             when new.deleted_at is not null then null
             when new.message_type = 'text' then left(new.body, 240)
             when new.message_type = 'image' then 'sent an attachment.'
             when new.message_type = 'file' then 'sent a file.'
             when new.message_type = 'audio' then 'sent a voice message.'
             when new.message_type = 'call_event' then coalesce(left(new.body, 240), 'Call event')
             else left(coalesce(new.body, 'Message'), 240)
           end
     where id = new.conversation_id;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_nexo_messenger_touch_last_message on public.messages;
create trigger trg_nexo_messenger_touch_last_message
after insert or update of body, deleted_at on public.messages
for each row execute function public.nexo_messenger_touch_last_message();

update public.conversations c
set last_message_at = x.created_at,
    last_message_preview = x.preview
from (
  select distinct on (m.conversation_id)
    m.conversation_id,
    m.created_at,
    case
      when m.deleted_at is not null then null
      when m.message_type = 'text' then left(m.body, 240)
      when m.message_type = 'image' then 'sent an attachment.'
      when m.message_type = 'file' then 'sent a file.'
      when m.message_type = 'audio' then 'sent a voice message.'
      when m.message_type = 'call_event' then coalesce(left(m.body, 240), 'Call event')
      else left(coalesce(m.body, 'Message'), 240)
    end as preview
  from public.messages m
  order by m.conversation_id, m.created_at desc
) x
where c.id = x.conversation_id
  and (c.last_message_at is null or x.created_at >= c.last_message_at);

create index if not exists idx_messages_conversation_created_desc
  on public.messages(conversation_id, created_at desc);

create index if not exists idx_message_reactions_message
  on public.message_reactions(message_id);
