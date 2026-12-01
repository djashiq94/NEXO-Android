-- NEXO post photo/video attachments.
-- Media is stored privately and is only signed for viewers authorized by post visibility.
begin;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'nexo-post-media',
  'nexo-post-media',
  false,
  26214400,
  array['image/jpeg','image/png','image/webp','video/mp4']::text[]
)
on conflict (id) do update
set public = false,
    file_size_limit = 26214400,
    allowed_mime_types = array['image/jpeg','image/png','image/webp','video/mp4']::text[];

alter table public.posts drop constraint if exists posts_status_check;
alter table public.posts
  add constraint posts_status_check
  check (status in ('draft','active','hidden','deleted'));

alter table public.posts drop constraint if exists posts_content_length;
alter table public.posts
  add constraint posts_content_length
  check (char_length(btrim(content)) between 0 and 5000);

create table public.post_attachments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  author_id uuid not null references auth.users(id) on delete cascade,
  media_type text not null check (media_type in ('image','video')),
  mime_type text not null check (mime_type in ('image/jpeg','image/png','image/webp','video/mp4')),
  storage_bucket text not null default 'nexo-post-media'
    check (storage_bucket = 'nexo-post-media'),
  storage_path text not null unique,
  file_name text not null check (char_length(file_name) between 1 and 180),
  file_size_bytes bigint not null check (file_size_bytes between 1 and 26214400),
  sort_order integer not null default 0 check (sort_order between 0 and 9),
  created_at timestamptz not null default now(),
  constraint post_attachments_media_mime_match
    check ((media_type = 'image' and mime_type like 'image/%')
        or (media_type = 'video' and mime_type like 'video/%'))
);

create index post_attachments_post_order_idx
  on public.post_attachments(post_id, sort_order, created_at);

alter table public.post_attachments enable row level security;
revoke all on public.post_attachments from anon, authenticated;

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
    where p.id = p_post_id
      and p.status = 'active'
      and p.deleted_at is null
      and auth.uid() is not null
      and (
        p.author_id = auth.uid()
        or p.visibility = 'public'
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
  );
$$;

create or replace function public.nexo_posts_can_view_media(p_storage_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
    from public.post_attachments a
    where a.storage_bucket = 'nexo-post-media'
      and a.storage_path = p_storage_path
      and public.nexo_posts_can_view_post(a.post_id)
  );
$$;

create or replace function public.nexo_posts_can_upload_media(p_storage_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select
    auth.uid() is not null
    and cardinality(storage.foldername(p_storage_path)) = 2
    and (storage.foldername(p_storage_path))[1] = auth.uid()::text
    and exists (
      select 1
      from public.posts p
      where p.id::text = (storage.foldername(p_storage_path))[2]
        and p.author_id = auth.uid()
        and p.status in ('draft','active')
        and p.deleted_at is null
    );
$$;

create or replace function public.nexo_posts_create_draft(
  p_content text default '',
  p_visibility text default 'friends'
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_post_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  if char_length(btrim(coalesce(p_content,''))) > 5000 then
    raise exception 'Post text can contain up to 5,000 characters';
  end if;
  if p_visibility not in ('public','friends','followers','only_me') then
    raise exception 'Invalid post visibility';
  end if;

  insert into public.posts(author_id, content, visibility, status)
  values (v_user_id, btrim(coalesce(p_content,'')), p_visibility, 'draft')
  returning id into v_post_id;

  return v_post_id;
end;
$$;

create or replace function public.nexo_posts_register_attachment(
  p_post_id uuid,
  p_storage_path text,
  p_file_name text,
  p_mime_type text,
  p_file_size_bytes bigint,
  p_sort_order integer default 0
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_media_type text;
  v_attachment_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  if p_mime_type not in ('image/jpeg','image/png','image/webp','video/mp4') then
    raise exception 'Unsupported post media type';
  end if;
  if p_file_size_bytes not between 1 and 26214400 then
    raise exception 'Post media must be 25 MB or smaller';
  end if;
  if p_sort_order not between 0 and 9 then raise exception 'Invalid media order'; end if;
  if p_file_name is null or char_length(p_file_name) not between 1 and 180
     or p_file_name !~ '^[A-Za-z0-9._-]+$' then
    raise exception 'Invalid media filename';
  end if;
  if p_storage_path !~ ('^' || v_user_id::text || '/' || p_post_id::text || '/[A-Za-z0-9._-]{1,180}$') then
    raise exception 'Invalid post media path';
  end if;
  if not exists (
    select 1 from public.posts p
    where p.id = p_post_id and p.author_id = v_user_id
      and p.status in ('draft','active') and p.deleted_at is null
  ) then raise exception 'Post unavailable'; end if;
  if not exists (
    select 1 from storage.objects o
    where o.bucket_id = 'nexo-post-media' and o.name = p_storage_path
  ) then raise exception 'Uploaded media object was not found'; end if;

  v_media_type := case when p_mime_type like 'image/%' then 'image' else 'video' end;
  insert into public.post_attachments(
    post_id, author_id, media_type, mime_type, storage_path,
    file_name, file_size_bytes, sort_order
  )
  values (
    p_post_id, v_user_id, v_media_type, p_mime_type, p_storage_path,
    p_file_name, p_file_size_bytes, p_sort_order
  )
  returning id into v_attachment_id;

  return v_attachment_id;
end;
$$;

create or replace function public.nexo_posts_publish_draft(p_post_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
  update public.posts p
  set status = 'active', updated_at = now()
  where p.id = p_post_id
    and p.author_id = auth.uid()
    and p.status = 'draft'
    and p.deleted_at is null
    and (
      char_length(btrim(p.content)) > 0
      or exists (select 1 from public.post_attachments a where a.post_id = p.id)
    );
  return found;
end;
$$;

create or replace function public.nexo_posts_discard_draft(p_post_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
begin
  delete from public.posts
  where id = p_post_id and author_id = auth.uid() and status = 'draft';
  return found;
end;
$$;

create or replace function public.nexo_posts_get_attachments(p_post_id uuid)
returns table(
  attachment_id uuid,
  post_id uuid,
  media_type text,
  mime_type text,
  storage_bucket text,
  storage_path text,
  file_name text,
  file_size_bytes bigint,
  sort_order integer,
  created_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
  select a.id, a.post_id, a.media_type, a.mime_type, a.storage_bucket,
         a.storage_path, a.file_name, a.file_size_bytes, a.sort_order, a.created_at
  from public.post_attachments a
  where a.post_id = p_post_id
    and public.nexo_posts_can_view_post(p_post_id)
  order by a.sort_order, a.created_at;
$$;

revoke all on function public.nexo_posts_can_view_post(uuid) from public, anon;
revoke all on function public.nexo_posts_can_view_media(text) from public, anon;
revoke all on function public.nexo_posts_can_upload_media(text) from public, anon;
revoke all on function public.nexo_posts_create_draft(text,text) from public, anon;
revoke all on function public.nexo_posts_register_attachment(uuid,text,text,text,bigint,integer) from public, anon;
revoke all on function public.nexo_posts_publish_draft(uuid) from public, anon;
revoke all on function public.nexo_posts_discard_draft(uuid) from public, anon;
revoke all on function public.nexo_posts_get_attachments(uuid) from public, anon;

grant execute on function public.nexo_posts_can_view_post(uuid) to authenticated;
grant execute on function public.nexo_posts_can_view_media(text) to authenticated;
grant execute on function public.nexo_posts_can_upload_media(text) to authenticated;
grant execute on function public.nexo_posts_create_draft(text,text) to authenticated;
grant execute on function public.nexo_posts_register_attachment(uuid,text,text,text,bigint,integer) to authenticated;
grant execute on function public.nexo_posts_publish_draft(uuid) to authenticated;
grant execute on function public.nexo_posts_discard_draft(uuid) to authenticated;
grant execute on function public.nexo_posts_get_attachments(uuid) to authenticated;

drop policy if exists "Members upload own post media" on storage.objects;
create policy "Members upload own post media"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'nexo-post-media'
  and public.nexo_posts_can_upload_media(name)
);

drop policy if exists "Members view permitted post media" on storage.objects;
create policy "Members view permitted post media"
on storage.objects for select to authenticated
using (
  bucket_id = 'nexo-post-media'
  and public.nexo_posts_can_view_media(name)
);

drop policy if exists "Authors delete own post media" on storage.objects;
create policy "Authors delete own post media"
on storage.objects for delete to authenticated
using (
  bucket_id = 'nexo-post-media'
  and (storage.foldername(name))[1] = auth.uid()::text
  and exists (
    select 1 from public.post_attachments a
    join public.posts p on p.id = a.post_id
    where a.storage_path = objects.name
      and p.author_id = auth.uid()
  )
);

commit;