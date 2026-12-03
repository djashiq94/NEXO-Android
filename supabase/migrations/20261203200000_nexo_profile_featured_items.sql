-- Owner-curated Featured profile items. Each entry references its source row;
-- content and media are never duplicated, and source visibility is rechecked on read.
begin;

create table public.profile_featured_items(
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  item_type text not null check(item_type in ('post','album','photo')),
  post_id uuid references public.posts(id) on delete cascade,
  album_id uuid references public.profile_photo_albums(id) on delete cascade,
  attachment_id uuid references public.post_attachments(id) on delete cascade,
  sort_order integer not null default 0 check(sort_order between 0 and 5),
  created_at timestamptz not null default now(),
  constraint profile_featured_items_one_source check(
    (item_type='post' and post_id is not null and album_id is null and attachment_id is null)
    or (item_type='album' and album_id is not null and post_id is null and attachment_id is null)
    or (item_type='photo' and attachment_id is not null and post_id is null and album_id is null)
  )
);

create unique index profile_featured_items_owner_post_unique
  on public.profile_featured_items(owner_id,post_id) where post_id is not null;
create unique index profile_featured_items_owner_album_unique
  on public.profile_featured_items(owner_id,album_id) where album_id is not null;
create unique index profile_featured_items_owner_attachment_unique
  on public.profile_featured_items(owner_id,attachment_id) where attachment_id is not null;
create index profile_featured_items_owner_order_idx
  on public.profile_featured_items(owner_id,sort_order,created_at);

alter table public.profile_featured_items enable row level security;
revoke all on public.profile_featured_items from public,anon,authenticated;

create or replace function public.nexo_profile_featured_list(p_member_user_id uuid)
returns table(
  featured_id uuid,item_type text,source_id uuid,title text,summary text,
  media_bucket text,media_path text,file_name text,mime_type text,
  source_post_id uuid,source_album_id uuid,source_attachment_id uuid,sort_order integer
)
language plpgsql stable security definer set search_path=''
as $$
declare
  v_viewer_id uuid:=auth.uid();
  v_profile_visibility text;
  v_is_friend boolean:=false;
begin
  if v_viewer_id is null or p_member_user_id is null then return; end if;
  select pp.profile_visibility into v_profile_visibility
  from public.profiles pr join public.profile_privacy pp on pp.user_id=pr.id
  where pr.id=p_member_user_id and pr.account_status='active';
  if not found then return; end if;

  if v_viewer_id<>p_member_user_id then
    if exists(
      select 1 from public.user_blocks b
      where (b.blocker_id=v_viewer_id and b.blocked_id=p_member_user_id)
         or (b.blocker_id=p_member_user_id and b.blocked_id=v_viewer_id)
    ) then return; end if;
    select exists(
      select 1 from public.friendships f
      where (f.user_one_id=v_viewer_id and f.user_two_id=p_member_user_id)
         or (f.user_one_id=p_member_user_id and f.user_two_id=v_viewer_id)
    ) into v_is_friend;
    if not (v_profile_visibility='public' or (v_profile_visibility='friends' and v_is_friend)) then
      return;
    end if;
  end if;

  return query
  select fi.id,'post'::text,p.id,'Post'::text,left(p.content,240),
         null::text,null::text,null::text,null::text,
         p.id,null::uuid,null::uuid,fi.sort_order
  from public.profile_featured_items fi
  join public.posts p on p.id=fi.post_id
  where fi.owner_id=p_member_user_id and fi.item_type='post'
    and p.author_id=p_member_user_id and public.nexo_posts_can_view_post(p.id)

  union all

  select fi.id,'album'::text,a.id,a.title,a.description,
         cover.storage_bucket,cover.storage_path,cover.file_name,cover.mime_type,
         null::uuid,a.id,null::uuid,fi.sort_order
  from public.profile_featured_items fi
  join public.profile_photo_albums a on a.id=fi.album_id
  left join public.profile_photo_album_items cover
    on cover.id=coalesce(a.cover_item_id,(
      select i.id from public.profile_photo_album_items i
      where i.album_id=a.id order by i.sort_order,i.created_at limit 1
    ))
  where fi.owner_id=p_member_user_id and fi.item_type='album'
    and a.owner_id=p_member_user_id
    and public.nexo_profile_albums_can_view_album(a.id)

  union all

  select fi.id,'photo'::text,pa.id,pa.file_name,left(p.content,240),
         pa.storage_bucket,pa.storage_path,pa.file_name,pa.mime_type,
         p.id,null::uuid,pa.id,fi.sort_order
  from public.profile_featured_items fi
  join public.post_attachments pa on pa.id=fi.attachment_id
  join public.posts p on p.id=pa.post_id
  where fi.owner_id=p_member_user_id and fi.item_type='photo'
    and pa.author_id=p_member_user_id and pa.media_type='image'
    and public.nexo_posts_can_view_post(p.id)
  order by sort_order,featured_id;
end;
$$;

create or replace function public.nexo_profile_featured_candidates(p_owner_id uuid)
returns table(
  item_type text,source_id uuid,title text,summary text,
  media_bucket text,media_path text,file_name text,mime_type text,
  source_post_id uuid,source_album_id uuid,source_attachment_id uuid,created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
declare v_user_id uuid:=auth.uid();
begin
  if v_user_id is null or p_owner_id is distinct from v_user_id then
    raise exception 'Only your own profile can manage Featured items' using errcode='42501';
  end if;
  if not exists(select 1 from public.profiles p where p.id=v_user_id and p.account_status='active') then
    raise exception 'Active account required' using errcode='42501';
  end if;

  return query
  select 'post'::text,p.id,'Post'::text,left(p.content,240),
         null::text,null::text,null::text,null::text,
         p.id,null::uuid,null::uuid,p.created_at
  from public.posts p
  where p.author_id=v_user_id and p.status='active' and p.deleted_at is null
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.post_id=p.id)

  union all

  select 'album'::text,a.id,a.title,a.description,
         cover.storage_bucket,cover.storage_path,cover.file_name,cover.mime_type,
         null::uuid,a.id,null::uuid,a.created_at
  from public.profile_photo_albums a
  left join public.profile_photo_album_items cover
    on cover.id=coalesce(a.cover_item_id,(
      select i.id from public.profile_photo_album_items i
      where i.album_id=a.id order by i.sort_order,i.created_at limit 1
    ))
  where a.owner_id=v_user_id
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.album_id=a.id)

  union all

  select 'photo'::text,pa.id,pa.file_name,left(p.content,240),
         pa.storage_bucket,pa.storage_path,pa.file_name,pa.mime_type,
         p.id,null::uuid,pa.id,pa.created_at
  from public.post_attachments pa
  join public.posts p on p.id=pa.post_id
  where pa.author_id=v_user_id and pa.media_type='image'
    and p.status='active' and p.deleted_at is null
    and not exists(select 1 from public.profile_featured_items fi where fi.owner_id=v_user_id and fi.attachment_id=pa.id)
  order by created_at desc,source_id
  limit 300;
end;
$$;

create or replace function public.nexo_profile_featured_add(p_item_type text,p_source_id uuid)
returns uuid
language plpgsql security definer set search_path=''
as $$
declare
  v_user_id uuid:=auth.uid();
  v_featured_id uuid;
  v_count integer;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if p_item_type not in ('post','album','photo') or p_source_id is null then
    raise exception 'Invalid Featured item' using errcode='22023';
  end if;
  perform 1 from public.profiles p where p.id=v_user_id and p.account_status='active' for update;
  if not found then raise exception 'Active account required' using errcode='42501'; end if;
  select count(*)::integer into v_count from public.profile_featured_items fi where fi.owner_id=v_user_id;
  if v_count>=6 then raise exception 'You can feature up to 6 items' using errcode='22023'; end if;

  if p_item_type='post' then
    if not exists(select 1 from public.posts p where p.id=p_source_id and p.author_id=v_user_id and p.status='active' and p.deleted_at is null) then
      raise exception 'Choose one of your available posts' using errcode='42501';
    end if;
    insert into public.profile_featured_items(owner_id,item_type,post_id,sort_order)
    values(v_user_id,'post',p_source_id,v_count) returning id into v_featured_id;
  elsif p_item_type='album' then
    if not exists(select 1 from public.profile_photo_albums a where a.id=p_source_id and a.owner_id=v_user_id) then
      raise exception 'Choose one of your own albums' using errcode='42501';
    end if;
    insert into public.profile_featured_items(owner_id,item_type,album_id,sort_order)
    values(v_user_id,'album',p_source_id,v_count) returning id into v_featured_id;
  else
    if not exists(
      select 1 from public.post_attachments pa join public.posts p on p.id=pa.post_id
      where pa.id=p_source_id and pa.author_id=v_user_id and pa.media_type='image'
        and p.author_id=v_user_id and p.status='active' and p.deleted_at is null
    ) then raise exception 'Choose one of your own post photos' using errcode='42501'; end if;
    insert into public.profile_featured_items(owner_id,item_type,attachment_id,sort_order)
    values(v_user_id,'photo',p_source_id,v_count) returning id into v_featured_id;
  end if;
  return v_featured_id;
exception when unique_violation then
  raise exception 'This item is already Featured' using errcode='23505';
end;
$$;

create or replace function public.nexo_profile_featured_remove(p_featured_id uuid)
returns boolean
language plpgsql security definer set search_path=''
as $$
begin
  delete from public.profile_featured_items fi
  where fi.id=p_featured_id and fi.owner_id=auth.uid();
  return found;
end;
$$;

create or replace function public.nexo_profile_featured_reorder(p_item_ids uuid[])
returns boolean
language plpgsql security definer set search_path=''
as $$
declare v_count integer; v_unique integer;
begin
  if auth.uid() is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if p_item_ids is null or cardinality(p_item_ids)>6 then raise exception 'Invalid Featured order' using errcode='22023'; end if;
  select count(*)::integer into v_count from public.profile_featured_items fi where fi.owner_id=auth.uid();
  select count(distinct x)::integer into v_unique from unnest(p_item_ids) x;
  if v_count<>cardinality(p_item_ids) or v_unique<>cardinality(p_item_ids)
     or exists(select 1 from unnest(p_item_ids) x
       where not exists(select 1 from public.profile_featured_items fi where fi.id=x and fi.owner_id=auth.uid())) then
    raise exception 'Featured order does not match your current items' using errcode='22023';
  end if;
  update public.profile_featured_items fi
  set sort_order=(ordered.ordinality-1)::integer
  from unnest(p_item_ids) with ordinality as ordered(item_id,ordinality)
  where fi.id=ordered.item_id and fi.owner_id=auth.uid();
  return true;
end;
$$;

revoke all on function public.nexo_profile_featured_list(uuid) from public,anon;
revoke all on function public.nexo_profile_featured_candidates(uuid) from public,anon;
revoke all on function public.nexo_profile_featured_add(text,uuid) from public,anon;
revoke all on function public.nexo_profile_featured_remove(uuid) from public,anon;
revoke all on function public.nexo_profile_featured_reorder(uuid[]) from public,anon;
grant execute on function public.nexo_profile_featured_list(uuid) to authenticated;
grant execute on function public.nexo_profile_featured_candidates(uuid) to authenticated;
grant execute on function public.nexo_profile_featured_add(text,uuid) to authenticated;
grant execute on function public.nexo_profile_featured_remove(uuid) to authenticated;
grant execute on function public.nexo_profile_featured_reorder(uuid[]) to authenticated;

commit;
