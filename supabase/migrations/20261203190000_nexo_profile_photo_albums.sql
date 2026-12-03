-- Dedicated profile photo albums. These are separate from conversation albums
-- because ownership and visibility follow the profile owner's privacy settings.
begin;

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values(
  'nexo-profile-album-media',
  'nexo-profile-album-media',
  false,
  26214400,
  array['image/jpeg','image/png','image/webp','image/gif']::text[]
)
on conflict(id) do update
set public=false,
    file_size_limit=26214400,
    allowed_mime_types=array['image/jpeg','image/png','image/webp','image/gif']::text[];

create table public.profile_photo_albums(
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  title text not null check(char_length(btrim(title)) between 1 and 80),
  description text not null default '' check(char_length(description) <= 500),
  visibility text not null default 'friends'
    check(visibility in ('public','friends','followers','only_me')),
  cover_item_id uuid,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.profile_photo_album_items(
  id uuid primary key default gen_random_uuid(),
  album_id uuid not null references public.profile_photo_albums(id) on delete cascade,
  owner_id uuid not null references auth.users(id) on delete cascade,
  storage_bucket text not null default 'nexo-profile-album-media'
    check(storage_bucket='nexo-profile-album-media'),
  storage_path text not null unique,
  file_name text not null check(char_length(file_name) between 1 and 180),
  mime_type text not null
    check(mime_type in ('image/jpeg','image/png','image/webp','image/gif')),
  file_size_bytes bigint not null check(file_size_bytes between 1 and 26214400),
  sort_order integer not null default 0 check(sort_order between 0 and 999),
  created_at timestamptz not null default now()
);

alter table public.profile_photo_albums
  add constraint profile_photo_albums_cover_item_fkey
  foreign key(cover_item_id) references public.profile_photo_album_items(id)
  on delete set null;

create index profile_photo_albums_owner_created_idx
  on public.profile_photo_albums(owner_id,created_at desc,id desc);
create index profile_photo_album_items_album_order_idx
  on public.profile_photo_album_items(album_id,sort_order,id);
create unique index profile_photo_albums_owner_title_unique
  on public.profile_photo_albums(owner_id,lower(title));

alter table public.profile_photo_albums enable row level security;
alter table public.profile_photo_album_items enable row level security;
revoke all on public.profile_photo_albums,public.profile_photo_album_items from public,anon,authenticated;

create or replace function public.nexo_profile_albums_can_view_album(p_album_id uuid)
returns boolean
language sql stable security definer set search_path=''
as $$
  select exists(
    select 1
    from public.profile_photo_albums a
    join public.profiles owner_profile on owner_profile.id=a.owner_id
    join public.profile_privacy pp on pp.user_id=a.owner_id
    where a.id=p_album_id
      and owner_profile.account_status='active'
      and auth.uid() is not null
      and (
        a.owner_id=auth.uid()
        or (
          not exists(
            select 1 from public.user_blocks b
            where (b.blocker_id=auth.uid() and b.blocked_id=a.owner_id)
               or (b.blocker_id=a.owner_id and b.blocked_id=auth.uid())
          )
          and (
            pp.profile_visibility='public'
            or (
              pp.profile_visibility='friends'
              and exists(
                select 1 from public.friendships f
                where (f.user_one_id=auth.uid() and f.user_two_id=a.owner_id)
                   or (f.user_one_id=a.owner_id and f.user_two_id=auth.uid())
              )
            )
          )
          and (
            a.visibility='public'
            or (
              a.visibility='friends'
              and exists(
                select 1 from public.friendships f
                where (f.user_one_id=auth.uid() and f.user_two_id=a.owner_id)
                   or (f.user_one_id=a.owner_id and f.user_two_id=auth.uid())
              )
            )
            or (
              a.visibility='followers'
              and exists(
                select 1 from public.user_follows uf
                where uf.follower_id=auth.uid() and uf.following_id=a.owner_id
              )
            )
          )
        )
      )
  );
$$;

create or replace function public.nexo_profile_albums_can_upload(p_object_path text)
returns boolean
language plpgsql stable security definer set search_path=''
as $$
declare v_parts text[]; v_album_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_parts:=storage.foldername(p_object_path);
  if coalesce(array_length(v_parts,1),0)<>2 or v_parts[1]<>auth.uid()::text then return false; end if;
  begin v_album_id:=v_parts[2]::uuid;
  exception when others then return false; end;
  return exists(
    select 1 from public.profile_photo_albums a
    join public.profiles p on p.id=a.owner_id
    where a.id=v_album_id and a.owner_id=auth.uid() and p.account_status='active'
  );
end;
$$;

create or replace function public.nexo_profile_albums_can_view_media(p_object_path text)
returns boolean
language sql stable security definer set search_path=''
as $$
  select exists(
    select 1 from public.profile_photo_album_items i
    where i.storage_bucket='nexo-profile-album-media'
      and i.storage_path=p_object_path
      and public.nexo_profile_albums_can_view_album(i.album_id)
  );
$$;

create or replace function public.nexo_profile_albums_can_delete_media(p_object_path text)
returns boolean
language plpgsql stable security definer set search_path=''
as $$
declare v_parts text[]; v_album_id uuid;
begin
  if auth.uid() is null then return false; end if;
  v_parts:=storage.foldername(p_object_path);
  if coalesce(array_length(v_parts,1),0)<>2 or v_parts[1]<>auth.uid()::text then return false; end if;
  begin v_album_id:=v_parts[2]::uuid;
  exception when others then return false; end;
  -- This deliberately does not require the item metadata row: remove-item first
  -- deletes metadata, then the owner deletes the orphaned object from Storage.
  return exists(
    select 1 from public.profile_photo_albums a
    where a.id=v_album_id and a.owner_id=auth.uid()
  );
end;
$$;

create or replace function public.nexo_profile_albums_create(
  p_title text,
  p_description text default '',
  p_visibility text default 'friends'
)
returns uuid
language plpgsql security definer set search_path=''
as $$
declare v_album_id uuid; v_user_id uuid:=auth.uid();
begin
  if v_user_id is null or not exists(
    select 1 from public.profiles p where p.id=v_user_id and p.account_status='active'
  ) then raise exception 'Active account required' using errcode='42501'; end if;
  if char_length(btrim(coalesce(p_title,''))) not between 1 and 80
     or char_length(coalesce(p_description,''))>500 then
    raise exception 'Album title must be 1–80 characters and description up to 500 characters' using errcode='22023';
  end if;
  if p_visibility not in ('public','friends','followers','only_me') then
    raise exception 'Invalid album audience' using errcode='22023';
  end if;
  insert into public.profile_photo_albums(owner_id,title,description,visibility)
  values(v_user_id,btrim(p_title),btrim(coalesce(p_description,'')),p_visibility)
  returning id into v_album_id;
  return v_album_id;
end;
$$;

create or replace function public.nexo_profile_albums_update(
  p_album_id uuid,
  p_title text,
  p_description text,
  p_visibility text,
  p_cover_item_id uuid default null
)
returns boolean
language plpgsql security definer set search_path=''
as $$
begin
  if auth.uid() is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if char_length(btrim(coalesce(p_title,''))) not between 1 and 80
     or char_length(coalesce(p_description,''))>500
     or p_visibility not in ('public','friends','followers','only_me') then
    raise exception 'Invalid album details' using errcode='22023';
  end if;
  if p_cover_item_id is not null and not exists(
    select 1 from public.profile_photo_album_items i
    where i.id=p_cover_item_id and i.album_id=p_album_id and i.owner_id=auth.uid()
  ) then raise exception 'Cover photo must belong to this album' using errcode='22023'; end if;
  update public.profile_photo_albums
  set title=btrim(p_title),description=btrim(coalesce(p_description,'')),
      visibility=p_visibility,cover_item_id=p_cover_item_id,updated_at=pg_catalog.now()
  where id=p_album_id and owner_id=auth.uid();
  return found;
end;
$$;

create or replace function public.nexo_profile_albums_list(p_member_user_id uuid)
returns table(
  album_id uuid,owner_id uuid,title text,description text,visibility text,
  cover_item_id uuid,created_at timestamptz,updated_at timestamptz,item_count bigint,
  cover_storage_path text,cover_file_name text,cover_mime_type text
)
language sql stable security definer set search_path=''
as $$
  select a.id,a.owner_id,a.title,a.description,a.visibility,a.cover_item_id,
         a.created_at,a.updated_at,
         (select pg_catalog.count(*) from public.profile_photo_album_items i where i.album_id=a.id),
         cover.storage_path,cover.file_name,cover.mime_type
  from public.profile_photo_albums a
  left join public.profile_photo_album_items cover
    on cover.id=coalesce(a.cover_item_id,(
      select i2.id from public.profile_photo_album_items i2
      where i2.album_id=a.id order by i2.sort_order,i2.created_at limit 1
    ))
  where a.owner_id=p_member_user_id
    and public.nexo_profile_albums_can_view_album(a.id)
  order by a.created_at desc,a.id desc;
$$;

create or replace function public.nexo_profile_albums_items(
  p_album_id uuid,p_limit integer default 200,p_offset integer default 0
)
returns table(
  item_id uuid,album_id uuid,storage_bucket text,storage_path text,
  file_name text,mime_type text,file_size_bytes bigint,sort_order integer,created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
begin
  if p_limit is null or p_limit not between 1 and 200
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid album item page' using errcode='22023';
  end if;
  if not public.nexo_profile_albums_can_view_album(p_album_id) then
    raise exception 'Album unavailable' using errcode='42501';
  end if;
  return query
  select i.id,i.album_id,i.storage_bucket,i.storage_path,i.file_name,
         i.mime_type,i.file_size_bytes,i.sort_order,i.created_at
  from public.profile_photo_album_items i
  where i.album_id=p_album_id
  order by i.sort_order,i.created_at,i.id
  limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_profile_albums_register_item(
  p_album_id uuid,p_storage_path text,p_file_name text,p_mime_type text,
  p_file_size_bytes bigint,p_sort_order integer default 0
)
returns uuid
language plpgsql security definer set search_path=''
as $$
declare v_user_id uuid:=auth.uid(); v_item_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if p_mime_type not in ('image/jpeg','image/png','image/webp','image/gif')
     or p_file_size_bytes not between 1 and 26214400
     or p_sort_order not between 0 and 999
     or p_file_name is null or char_length(p_file_name) not between 1 and 180
     or p_file_name !~ '^[A-Za-z0-9._-]+$' then
    raise exception 'Unsupported photo or file size' using errcode='22023';
  end if;
  if p_storage_path !~ ('^'||v_user_id::text||'/'||p_album_id::text||'/[A-Za-z0-9._-]{1,180}$')
     or not public.nexo_profile_albums_can_upload(p_storage_path) then
    raise exception 'Invalid album upload path' using errcode='42501';
  end if;
  if not exists(
    select 1 from storage.objects o
    where o.bucket_id='nexo-profile-album-media' and o.name=p_storage_path
  ) then raise exception 'Uploaded photo object was not found' using errcode='22023'; end if;
  insert into public.profile_photo_album_items(
    album_id,owner_id,storage_path,file_name,mime_type,file_size_bytes,sort_order
  )
  values(p_album_id,v_user_id,p_storage_path,p_file_name,p_mime_type,p_file_size_bytes,p_sort_order)
  returning id into v_item_id;
  return v_item_id;
end;
$$;

create or replace function public.nexo_profile_albums_remove_item(p_item_id uuid)
returns text
language plpgsql security definer set search_path=''
as $$
declare v_path text;
begin
  delete from public.profile_photo_album_items i
  using public.profile_photo_albums a
  where i.album_id=a.id and i.id=p_item_id
    and i.owner_id=auth.uid() and a.owner_id=auth.uid()
  returning i.storage_path into v_path;
  return coalesce(v_path,'');
end;
$$;

create or replace function public.nexo_profile_albums_reorder_items(
  p_album_id uuid,p_item_ids uuid[]
)
returns boolean
language plpgsql security definer set search_path=''
as $$
declare v_total bigint; v_unique bigint;
begin
  if not exists(select 1 from public.profile_photo_albums a where a.id=p_album_id and a.owner_id=auth.uid()) then
    raise exception 'Album unavailable' using errcode='42501';
  end if;
  if p_item_ids is null or cardinality(p_item_ids)>200 then
    raise exception 'Invalid album order' using errcode='22023';
  end if;
  select count(*) into v_total from public.profile_photo_album_items i where i.album_id=p_album_id;
  select count(distinct x) into v_unique from unnest(p_item_ids) x;
  if v_total<>cardinality(p_item_ids) or v_unique<>cardinality(p_item_ids)
     or exists(
       select 1 from unnest(p_item_ids) x
       where not exists(select 1 from public.profile_photo_album_items i where i.id=x and i.album_id=p_album_id)
     ) then raise exception 'Album order does not match its photos' using errcode='22023'; end if;
  update public.profile_photo_album_items i
  set sort_order=(ordered.ordinality-1)::integer
  from unnest(p_item_ids) with ordinality as ordered(item_id,ordinality)
  where i.id=ordered.item_id and i.album_id=p_album_id;
  update public.profile_photo_albums set updated_at=pg_catalog.now() where id=p_album_id;
  return true;
end;
$$;

create or replace function public.nexo_profile_albums_delete_empty(p_album_id uuid)
returns boolean
language plpgsql security definer set search_path=''
as $$
begin
  if exists(select 1 from public.profile_photo_album_items i where i.album_id=p_album_id) then
    raise exception 'Remove all photos before deleting this album' using errcode='22023';
  end if;
  delete from public.profile_photo_albums a where a.id=p_album_id and a.owner_id=auth.uid();
  return found;
end;
$$;

revoke all on function public.nexo_profile_albums_can_view_album(uuid) from public,anon;
revoke all on function public.nexo_profile_albums_can_upload(text) from public,anon;
revoke all on function public.nexo_profile_albums_can_view_media(text) from public,anon;
revoke all on function public.nexo_profile_albums_can_delete_media(text) from public,anon;
revoke all on function public.nexo_profile_albums_create(text,text,text) from public,anon;
revoke all on function public.nexo_profile_albums_update(uuid,text,text,text,uuid) from public,anon;
revoke all on function public.nexo_profile_albums_list(uuid) from public,anon;
revoke all on function public.nexo_profile_albums_items(uuid,integer,integer) from public,anon;
revoke all on function public.nexo_profile_albums_register_item(uuid,text,text,text,bigint,integer) from public,anon;
revoke all on function public.nexo_profile_albums_remove_item(uuid) from public,anon;
revoke all on function public.nexo_profile_albums_reorder_items(uuid,uuid[]) from public,anon;
revoke all on function public.nexo_profile_albums_delete_empty(uuid) from public,anon;

grant execute on function public.nexo_profile_albums_can_view_album(uuid) to authenticated;
grant execute on function public.nexo_profile_albums_can_upload(text) to authenticated;
grant execute on function public.nexo_profile_albums_can_view_media(text) to authenticated;
grant execute on function public.nexo_profile_albums_can_delete_media(text) to authenticated;
grant execute on function public.nexo_profile_albums_create(text,text,text) to authenticated;
grant execute on function public.nexo_profile_albums_update(uuid,text,text,text,uuid) to authenticated;
grant execute on function public.nexo_profile_albums_list(uuid) to authenticated;
grant execute on function public.nexo_profile_albums_items(uuid,integer,integer) to authenticated;
grant execute on function public.nexo_profile_albums_register_item(uuid,text,text,text,bigint,integer) to authenticated;
grant execute on function public.nexo_profile_albums_remove_item(uuid) to authenticated;
grant execute on function public.nexo_profile_albums_reorder_items(uuid,uuid[]) to authenticated;
grant execute on function public.nexo_profile_albums_delete_empty(uuid) to authenticated;

drop policy if exists "Members upload own profile album photos" on storage.objects;
create policy "Members upload own profile album photos" on storage.objects
for insert to authenticated with check(
  bucket_id='nexo-profile-album-media'
  and owner=(select auth.uid())
  and public.nexo_profile_albums_can_upload(name)
);
drop policy if exists "Members view permitted profile album photos" on storage.objects;
create policy "Members view permitted profile album photos" on storage.objects
for select to authenticated using(
  bucket_id='nexo-profile-album-media'
  and public.nexo_profile_albums_can_view_media(name)
);
drop policy if exists "Members delete own profile album photos" on storage.objects;
create policy "Members delete own profile album photos" on storage.objects
for delete to authenticated using(
  bucket_id='nexo-profile-album-media'
  and owner=(select auth.uid())
  and public.nexo_profile_albums_can_delete_media(name)
);

commit;
