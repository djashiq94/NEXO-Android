-- Secure post sharing in conversations. Shared posts remain references to the
-- original post and are re-authorized every time the preview or its media is read.
begin;

alter table public.messages
  add column if not exists shared_post_id uuid
  references public.posts(id) on delete set null;

alter table public.messages
  drop constraint if exists messages_message_type_check;

alter table public.messages
  add constraint messages_message_type_check
  check (message_type = any (array[
    'text','image','video','file','voice','system','post_share'
  ]::text[]));

create index if not exists messages_shared_post_id_idx
  on public.messages(shared_post_id)
  where shared_post_id is not null;

create or replace function public.nexo_posts_can_view_post(p_post_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
      from public.posts p
      join public.profiles author_profile on author_profile.id = p.author_id
     where p.id = p_post_id
       and p.status = 'active'
       and p.deleted_at is null
       and author_profile.account_status = 'active'
       and auth.uid() is not null
       and (
         p.author_id = auth.uid()
         or (
           not exists (
             select 1 from public.user_blocks b
              where (b.blocker_id = auth.uid() and b.blocked_id = p.author_id)
                 or (b.blocker_id = p.author_id and b.blocked_id = auth.uid())
           )
           and (
             p.visibility = 'public'
             or (
               p.visibility = 'friends'
               and exists (
                 select 1 from public.friendships f
                  where (f.user_one_id = auth.uid() and f.user_two_id = p.author_id)
                     or (f.user_two_id = auth.uid() and f.user_one_id = p.author_id)
               )
             )
             or (
               p.visibility = 'followers'
               and exists (
                 select 1 from public.user_follows uf
                  where uf.follower_id = auth.uid()
                    and uf.following_id = p.author_id
               )
             )
           )
         )
       )
  );
$$;

create or replace function public.nexo_messaging_send_post_share(
  p_conversation_id uuid,
  p_post_id uuid
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_sender_id uuid := auth.uid();
  v_conversation_type text;
  v_recipient_id uuid;
  v_message_id uuid;
begin
  if v_sender_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;
  if p_conversation_id is null or p_post_id is null then
    raise exception 'Invalid post share request' using errcode = '22023';
  end if;
  if not exists (
    select 1 from public.profiles p
     where p.id = v_sender_id and p.account_status = 'active'
  ) then
    raise exception 'Active account required' using errcode = '42501';
  end if;

  -- This check also rejects private, deleted, inactive-author and blocked posts.
  if not public.nexo_posts_can_view_post(p_post_id) then
    raise exception 'Post unavailable' using errcode = '42501';
  end if;

  select c.conversation_type
    into v_conversation_type
    from public.conversations c
   where c.id = p_conversation_id;

  if v_conversation_type = 'group' then
    if not exists (
      select 1 from public.conversation_members cm
       where cm.conversation_id = p_conversation_id
         and cm.user_id = v_sender_id
         and cm.left_at is null
    ) then
      raise exception 'Active group membership required' using errcode = '42501';
    end if;
  elsif v_conversation_type = 'direct' then
    if (
      select pg_catalog.count(*)
        from public.conversation_members cm
       where cm.conversation_id = p_conversation_id
         and cm.left_at is null
    ) <> 2 or not exists (
      select 1 from public.conversation_members cm
       where cm.conversation_id = p_conversation_id
         and cm.user_id = v_sender_id
         and cm.left_at is null
    ) then
      raise exception 'Invalid direct conversation membership' using errcode = '42501';
    end if;

    select cm.user_id
      into v_recipient_id
      from public.conversation_members cm
     where cm.conversation_id = p_conversation_id
       and cm.user_id <> v_sender_id
       and cm.left_at is null
     limit 1;

    if v_recipient_id is null or not exists (
      select 1 from public.profiles p
       where p.id = v_recipient_id and p.account_status = 'active'
    ) then
      raise exception 'Recipient account unavailable' using errcode = '42501';
    end if;

    if not public.nexo_messaging_can_send_private_message(v_sender_id, v_recipient_id) then
      raise exception 'Recipient is not accepting messages' using errcode = '42501';
    end if;
  else
    raise exception 'Conversation unavailable' using errcode = '42501';
  end if;

  insert into public.messages(
    conversation_id, sender_id, message_type, body, shared_post_id
  )
  values (
    p_conversation_id, v_sender_id, 'post_share', 'Shared a post', p_post_id
  )
  returning id into v_message_id;

  update public.conversations
     set updated_at = pg_catalog.now()
   where id = p_conversation_id;

  return v_message_id;
end;
$$;

revoke all on function public.nexo_messaging_send_post_share(uuid,uuid) from public, anon;
grant execute on function public.nexo_messaging_send_post_share(uuid,uuid) to authenticated;

commit;
