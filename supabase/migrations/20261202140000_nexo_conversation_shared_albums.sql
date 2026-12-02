-- Private, conversation-scoped shared albums. Storage remains capped at 10 MiB.
create table if not exists public.conversation_albums (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    title text not null check (char_length(btrim(title)) between 1 and 80),
    created_by uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
create index if not exists conversation_albums_conversation_created_idx
    on public.conversation_albums(conversation_id, created_at desc, id desc);

create table if not exists public.conversation_album_items (
    id uuid primary key default gen_random_uuid(),
    album_id uuid not null references public.conversation_albums(id) on delete cascade,
    storage_bucket text not null default 'nexo-message-media' check (storage_bucket = 'nexo-message-media'),
    storage_path text not null unique,
    file_name text not null check (char_length(file_name) between 1 and 120),
    mime_type text not null check (mime_type in ('image/jpeg','image/png','image/webp','image/gif','video/mp4')),
    file_size_bytes bigint not null check (file_size_bytes between 1 and 10485760),
    added_by uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now()
);
create index if not exists conversation_album_items_album_created_idx
    on public.conversation_album_items(album_id, created_at desc, id desc);
alter table public.conversation_albums enable row level security;
alter table public.conversation_album_items enable row level security;
revoke all on public.conversation_albums, public.conversation_album_items from anon, authenticated;
revoke all on public.conversation_albums, public.conversation_album_items from public;

create or replace function public.nexo_albums_is_active_member(p_conversation_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select auth.uid() is not null and exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = p_conversation_id
      and cm.user_id = auth.uid() and cm.left_at is null
  );
$$;

create or replace function public.nexo_albums_can_upload(p_object_path text)
returns boolean language plpgsql stable security definer set search_path = ''
as $$
declare v_parts text[]; v_conversation uuid; v_album uuid;
begin
  if auth.uid() is null then return false; end if;
  v_parts := storage.foldername(p_object_path);
  if coalesce(array_length(v_parts,1),0) <> 4
     or v_parts[1] <> auth.uid()::text or v_parts[3] <> 'albums' then return false; end if;
  begin v_conversation := v_parts[2]::uuid; v_album := v_parts[4]::uuid;
  exception when others then return false; end;
  return public.nexo_albums_is_active_member(v_conversation)
    and exists (select 1 from public.conversation_albums a
      where a.id=v_album and a.conversation_id=v_conversation);
end;
$$;

create or replace function public.nexo_albums_can_view(p_object_path text)
returns boolean language sql stable security definer set search_path = ''
as $$
  select auth.uid() is not null and exists (
    select 1 from public.conversation_album_items i
    join public.conversation_albums a on a.id=i.album_id
    join public.conversation_members cm on cm.conversation_id=a.conversation_id
    where i.storage_path=p_object_path and i.storage_bucket='nexo-message-media'
      and cm.user_id=auth.uid() and cm.left_at is null
  );
$$;

create or replace function public.nexo_albums_can_delete(p_object_path text)
returns boolean language plpgsql stable security definer set search_path = ''
as $$
declare v_parts text[]; v_conversation uuid; v_album uuid;
begin
  if auth.uid() is null then return false; end if;
  v_parts := storage.foldername(p_object_path);
  if coalesce(array_length(v_parts,1),0) <> 4
     or v_parts[1] <> auth.uid()::text or v_parts[3] <> 'albums' then return false; end if;
  begin v_conversation := v_parts[2]::uuid; v_album := v_parts[4]::uuid;
  exception when others then return false; end;
  return public.nexo_albums_is_active_member(v_conversation)
    and exists (select 1 from public.conversation_albums a
      where a.id=v_album and a.conversation_id=v_conversation);
end;
$$;

create or replace function public.nexo_albums_create(p_conversation_id uuid,p_title text)
returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_id uuid;
begin
  if auth.uid() is null or not public.nexo_albums_is_active_member(p_conversation_id) then
    raise exception 'Conversation unavailable';
  end if;
  if char_length(btrim(coalesce(p_title,''))) not between 1 and 80 then
    raise exception 'Album title must be 1 to 80 characters';
  end if;
  insert into public.conversation_albums(conversation_id,title,created_by)
  values(p_conversation_id,btrim(p_title),auth.uid()) returning id into v_id;
  return v_id;
end;
$$;

create or replace function public.nexo_albums_list(p_conversation_id uuid)
returns table(id uuid,conversation_id uuid,title text,created_by uuid,created_at timestamptz,item_count bigint)
language sql stable security definer set search_path = ''
as $$
  select a.id,a.conversation_id,a.title,a.created_by,a.created_at,
    (select count(*) from public.conversation_album_items i where i.album_id=a.id)
  from public.conversation_albums a
  where a.conversation_id=p_conversation_id
    and public.nexo_albums_is_active_member(p_conversation_id)
  order by a.created_at desc,a.id desc;
$$;

create or replace function public.nexo_albums_items(p_album_id uuid)
returns table(id uuid,album_id uuid,storage_bucket text,storage_path text,file_name text,mime_type text,file_size_bytes bigint,added_by uuid,created_at timestamptz)
language sql stable security definer set search_path = ''
as $$
  select i.id,i.album_id,i.storage_bucket,i.storage_path,i.file_name,i.mime_type,i.file_size_bytes,i.added_by,i.created_at
  from public.conversation_album_items i
  join public.conversation_albums a on a.id=i.album_id
  where a.id=p_album_id and public.nexo_albums_is_active_member(a.conversation_id)
  order by i.created_at desc,i.id desc;
$$;

create or replace function public.nexo_albums_add_item(
 p_album_id uuid,p_storage_path text,p_file_name text,p_mime_type text,p_file_size_bytes bigint
) returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_id uuid; v_parts text[]; v_conversation uuid;
begin
  if auth.uid() is null then raise exception 'Sign in required'; end if;
  v_parts := storage.foldername(p_storage_path);
  if coalesce(array_length(v_parts,1),0) <> 4
     or v_parts[1] <> auth.uid()::text or v_parts[3] <> 'albums'
     or v_parts[4] <> p_album_id::text then raise exception 'Invalid album upload path'; end if;
  begin v_conversation := v_parts[2]::uuid;
  exception when others then raise exception 'Invalid conversation path'; end;
  if not public.nexo_albums_is_active_member(v_conversation)
     or not exists(select 1 from public.conversation_albums a where a.id=p_album_id and a.conversation_id=v_conversation)
  then raise exception 'Album unavailable'; end if;
  if p_mime_type not in ('image/jpeg','image/png','image/webp','image/gif','video/mp4')
     or p_file_size_bytes not between 1 and 10485760
     or char_length(coalesce(p_file_name,'')) not between 1 and 120 then
    raise exception 'Unsupported album media or file size'; end if;
  insert into public.conversation_album_items(album_id,storage_path,file_name,mime_type,file_size_bytes,added_by)
  values(p_album_id,p_storage_path,p_file_name,p_mime_type,p_file_size_bytes,auth.uid())
  returning id into v_id;
  return v_id;
end;
$$;

create or replace function public.nexo_albums_remove_item(p_item_id uuid)
returns text language plpgsql security definer set search_path = ''
as $$
declare v_path text;
begin
  delete from public.conversation_album_items i using public.conversation_albums a
  where i.album_id=a.id and i.id=p_item_id and i.added_by=auth.uid()
    and public.nexo_albums_is_active_member(a.conversation_id)
  returning i.storage_path into v_path;
  return v_path;
end;
$$;

create or replace function public.nexo_albums_delete(p_album_id uuid)
returns boolean language plpgsql security definer set search_path = ''
as $$
begin
  delete from public.conversation_albums a
  where a.id=p_album_id and a.created_by=auth.uid()
    and public.nexo_albums_is_active_member(a.conversation_id);
  return found;
end;
$$;

revoke all on function public.nexo_albums_is_active_member(uuid) from public,anon;
revoke all on function public.nexo_albums_can_upload(text) from public,anon;
revoke all on function public.nexo_albums_can_view(text) from public,anon;
revoke all on function public.nexo_albums_can_delete(text) from public,anon;
revoke all on function public.nexo_albums_create(uuid,text) from public,anon;
revoke all on function public.nexo_albums_list(uuid) from public,anon;
revoke all on function public.nexo_albums_items(uuid) from public,anon;
revoke all on function public.nexo_albums_add_item(uuid,text,text,text,bigint) from public,anon;
revoke all on function public.nexo_albums_remove_item(uuid) from public,anon;
revoke all on function public.nexo_albums_delete(uuid) from public,anon;
grant execute on function public.nexo_albums_is_active_member(uuid) to authenticated;
grant execute on function public.nexo_albums_can_upload(text) to authenticated;
grant execute on function public.nexo_albums_can_view(text) to authenticated;
grant execute on function public.nexo_albums_can_delete(text) to authenticated;
grant execute on function public.nexo_albums_create(uuid,text) to authenticated;
grant execute on function public.nexo_albums_list(uuid) to authenticated;
grant execute on function public.nexo_albums_items(uuid) to authenticated;
grant execute on function public.nexo_albums_add_item(uuid,text,text,text,bigint) to authenticated;
grant execute on function public.nexo_albums_remove_item(uuid) to authenticated;
grant execute on function public.nexo_albums_delete(uuid) to authenticated;

drop policy if exists "Members upload permitted conversation album media" on storage.objects;
create policy "Members upload permitted conversation album media" on storage.objects
for insert to authenticated with check (
 bucket_id='nexo-message-media' and owner=(select auth.uid()) and public.nexo_albums_can_upload(name)
);
drop policy if exists "Members view permitted conversation album media" on storage.objects;
create policy "Members view permitted conversation album media" on storage.objects
for select to authenticated using (
 bucket_id='nexo-message-media' and public.nexo_albums_can_view(name)
);
drop policy if exists "Members delete own conversation album media" on storage.objects;
create policy "Members delete own conversation album media" on storage.objects
for delete to authenticated using (
 bucket_id='nexo-message-media' and owner=(select auth.uid()) and public.nexo_albums_can_delete(name)
);
