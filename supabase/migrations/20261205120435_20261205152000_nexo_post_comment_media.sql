-- Private photo/video/GIF media attached to an authorized post comment.
begin;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
  'nexo-comment-media',
  'nexo-comment-media',
  false,
  26214400,
  array['image/jpeg','image/png','image/webp','image/gif','video/mp4']::text[]
)
on conflict (id) do update
set name = excluded.name,
    public = false,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

create table if not exists public.post_comment_attachments (
    id uuid primary key default gen_random_uuid(),
    comment_id uuid not null references public.post_comments(id) on delete cascade,
    post_id uuid not null references public.posts(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete cascade,
    media_type text not null check (media_type in ('image','video')),
    mime_type text not null check (mime_type in ('image/jpeg','image/png','image/webp','image/gif','video/mp4')),
    storage_bucket text not null default 'nexo-comment-media'
        check (storage_bucket = 'nexo-comment-media'),
    storage_path text not null unique,
    file_name text not null,
    file_size_bytes bigint not null check (file_size_bytes between 1 and 26214400),
    sort_order integer not null default 0 check (sort_order between 0 and 3),
    created_at timestamptz not null default now(),
    constraint post_comment_attachments_comment_sort_key unique (comment_id, sort_order)
);

create index if not exists idx_post_comment_attachments_post_comment
    on public.post_comment_attachments(post_id, comment_id, sort_order);

alter table public.post_comment_attachments enable row level security;
revoke all on table public.post_comment_attachments from public, anon, authenticated;

create table if not exists public.post_comment_media_cleanup_queue (
    id uuid primary key default gen_random_uuid(),
    storage_bucket text not null check (storage_bucket = 'nexo-comment-media'),
    storage_path text not null unique,
    created_at timestamptz not null default now(),
    attempts integer not null default 0 check (attempts >= 0),
    last_error text
);

alter table public.post_comment_media_cleanup_queue enable row level security;
revoke all on table public.post_comment_media_cleanup_queue from public, anon, authenticated;

create or replace function public.nexo_comments_can_upload_media(p_storage_path text)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_parts text[];
begin
    if v_user_id is null or p_storage_path is null then
        return false;
    end if;

    v_parts := storage.foldername(p_storage_path);
    if pg_catalog.cardinality(v_parts) <> 3
       or v_parts[1] <> v_user_id::text then
        return false;
    end if;

    return exists (
        select 1
        from public.post_comments c
        join public.posts p on p.id = c.post_id
        where c.id::text = v_parts[3]
          and p.id::text = v_parts[2]
          and c.author_id = v_user_id
          and c.status = 'active'
          and p.status = 'active'
          and p.deleted_at is null
          and (
              c.parent_comment_id is null
              or exists (
                  select 1 from public.post_comments parent
                  where parent.id = c.parent_comment_id
                    and parent.post_id = c.post_id
                    and parent.status = 'active'
                    and parent.parent_comment_id is null
              )
          )
          and public.nexo_posts_can_view_post(p.id)
    );
end;
$function$;

create or replace function public.nexo_comments_can_view_media(p_storage_path text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select exists (
        select 1
        from public.post_comment_attachments a
        join public.post_comments c on c.id = a.comment_id
        left join public.post_comments parent on parent.id = c.parent_comment_id
        where a.storage_bucket = 'nexo-comment-media'
          and a.storage_path = p_storage_path
          and c.status = 'active'
          and (c.parent_comment_id is null or parent.status = 'active')
          and public.nexo_posts_can_view_post(a.post_id)
    );
$function$;

create or replace function public.nexo_comments_can_delete_media(p_storage_path text)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_parts text[];
begin
    if v_user_id is null or p_storage_path is null then
        return false;
    end if;

    if exists (
        select 1
        from public.post_comment_attachments a
        join public.post_comments c on c.id = a.comment_id
        join public.posts p on p.id = a.post_id
        where a.storage_bucket = 'nexo-comment-media'
          and a.storage_path = p_storage_path
          and (a.author_id = v_user_id or p.author_id = v_user_id)
    ) then
        return true;
    end if;

    v_parts := storage.foldername(p_storage_path);
    return pg_catalog.cardinality(v_parts) = 3
       and v_parts[1] = v_user_id::text
       and exists (
           select 1
           from storage.objects o
           where o.bucket_id = 'nexo-comment-media'
             and o.name = p_storage_path
             and o.owner = v_user_id
       )
       and not exists (
           select 1
           from public.post_comment_attachments a
           where a.storage_bucket = 'nexo-comment-media'
             and a.storage_path = p_storage_path
       );
end;
$function$;

create or replace function public.nexo_posts_register_comment_attachment(
    p_comment_id uuid,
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
as $function$
declare
    v_user_id uuid := auth.uid();
    v_post_id uuid;
    v_media_type text;
    v_attachment_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if p_mime_type is null
       or p_mime_type not in ('image/jpeg','image/png','image/webp','image/gif','video/mp4') then
        raise exception 'Unsupported comment media type' using errcode = '22023';
    end if;
    if p_file_size_bytes is null or p_file_size_bytes not between 1 and 26214400 then
        raise exception 'Comment media must be 25 MB or smaller' using errcode = '22023';
    end if;
    if p_sort_order is null or p_sort_order not between 0 and 3 then
        raise exception 'A comment can contain up to four media files' using errcode = '22023';
    end if;
    if p_file_name is null or pg_catalog.char_length(p_file_name) not between 1 and 180
       or p_file_name !~ '^[A-Za-z0-9._-]+$' then
        raise exception 'Invalid comment media filename' using errcode = '22023';
    end if;

    select c.post_id
      into v_post_id
      from public.post_comments c
      join public.posts p on p.id = c.post_id
      left join public.post_comments parent on parent.id = c.parent_comment_id
     where c.id = p_comment_id
       and c.author_id = v_user_id
       and c.status = 'active'
       and p.status = 'active'
       and p.deleted_at is null
       and (c.parent_comment_id is null or parent.status = 'active')
       and public.nexo_posts_can_view_post(p.id);

    if v_post_id is null then
        raise exception 'Comment unavailable' using errcode = '42501';
    end if;

    if p_storage_path !~ (
        '^' || v_user_id::text || '/' || v_post_id::text || '/' ||
        p_comment_id::text || '/[A-Za-z0-9._-]{1,180}$'
    ) then
        raise exception 'Invalid comment media path' using errcode = '22023';
    end if;

    if not exists (
        select 1
        from storage.objects o
        where o.bucket_id = 'nexo-comment-media'
          and o.name = p_storage_path
          and o.owner = v_user_id
    ) then
        raise exception 'Uploaded comment media object was not found' using errcode = '22023';
    end if;

    if (
        select pg_catalog.count(*)
        from public.post_comment_attachments a
        where a.comment_id = p_comment_id
    ) >= 4 then
        raise exception 'A comment can contain up to four media files' using errcode = '22023';
    end if;

    v_media_type := case when p_mime_type like 'image/%' then 'image' else 'video' end;

    insert into public.post_comment_attachments(
        comment_id, post_id, author_id, media_type, mime_type,
        storage_bucket, storage_path, file_name, file_size_bytes, sort_order
    )
    values (
        p_comment_id, v_post_id, v_user_id, v_media_type, p_mime_type,
        'nexo-comment-media', p_storage_path, p_file_name, p_file_size_bytes, p_sort_order
    )
    returning id into v_attachment_id;

    return v_attachment_id;
end;
$function$;

create or replace function public.nexo_posts_get_comment_attachments(p_comment_ids uuid[])
returns table (
    attachment_id uuid,
    comment_id uuid,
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
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_comment_ids is null or pg_catalog.cardinality(p_comment_ids) > 100 then
        raise exception 'Invalid comment list' using errcode = '22023';
    end if;

    return query
    select
        a.id, a.comment_id, a.post_id, a.media_type, a.mime_type,
        a.storage_bucket, a.storage_path, a.file_name, a.file_size_bytes,
        a.sort_order, a.created_at
    from public.post_comment_attachments a
    join public.post_comments c on c.id = a.comment_id
    left join public.post_comments parent on parent.id = c.parent_comment_id
    where a.comment_id = any(p_comment_ids)
      and c.status = 'active'
      and (c.parent_comment_id is null or parent.status = 'active')
      and public.nexo_posts_can_view_post(a.post_id)
    order by a.comment_id, a.sort_order, a.created_at, a.id;
end;
$function$;

create or replace function public.nexo_posts_enqueue_comment_media_cleanup()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if old.status = 'active' and new.status <> 'active' then
        insert into public.post_comment_media_cleanup_queue(storage_bucket, storage_path)
        select a.storage_bucket, a.storage_path
        from public.post_comment_attachments a
        where a.comment_id = new.id
           or a.comment_id in (
               select child.id
               from public.post_comments child
               where child.parent_comment_id = new.id
           )
        on conflict (storage_path) do nothing;
    end if;
    return new;
end;
$function$;

create or replace function public.nexo_posts_enqueue_post_comment_media_cleanup()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if (old.status = 'active' and new.status <> 'active')
       or (old.deleted_at is null and new.deleted_at is not null) then
        insert into public.post_comment_media_cleanup_queue(storage_bucket, storage_path)
        select a.storage_bucket, a.storage_path
        from public.post_comment_attachments a
        where a.post_id = new.id
        on conflict (storage_path) do nothing;
    end if;
    return new;
end;
$function$;

drop trigger if exists trg_nexo_comment_media_cleanup_comment on public.post_comments;
create trigger trg_nexo_comment_media_cleanup_comment
after update of status on public.post_comments
for each row
when (old.status = 'active' and new.status <> 'active')
execute function public.nexo_posts_enqueue_comment_media_cleanup();

drop trigger if exists trg_nexo_comment_media_cleanup_post on public.posts;
create trigger trg_nexo_comment_media_cleanup_post
after update of status, deleted_at on public.posts
for each row
when (
    (old.status = 'active' and new.status <> 'active')
    or (old.deleted_at is null and new.deleted_at is not null)
)
execute function public.nexo_posts_enqueue_post_comment_media_cleanup();

drop policy if exists "Members upload own comment media" on storage.objects;
create policy "Members upload own comment media"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'nexo-comment-media'
    and public.nexo_comments_can_upload_media(name)
);

drop policy if exists "Members view permitted comment media" on storage.objects;
create policy "Members view permitted comment media"
on storage.objects for select to authenticated
using (
    bucket_id = 'nexo-comment-media'
    and public.nexo_comments_can_view_media(name)
);

drop policy if exists "Authors delete own comment media" on storage.objects;
create policy "Authors delete own comment media"
on storage.objects for delete to authenticated
using (
    bucket_id = 'nexo-comment-media'
    and public.nexo_comments_can_delete_media(name)
);

revoke all on function public.nexo_comments_can_upload_media(text) from public, anon;
grant execute on function public.nexo_comments_can_upload_media(text) to authenticated;
revoke all on function public.nexo_comments_can_view_media(text) from public, anon;
grant execute on function public.nexo_comments_can_view_media(text) to authenticated;
revoke all on function public.nexo_comments_can_delete_media(text) from public, anon;
grant execute on function public.nexo_comments_can_delete_media(text) to authenticated;

revoke all on function public.nexo_posts_register_comment_attachment(uuid, text, text, text, bigint, integer) from public, anon;
grant execute on function public.nexo_posts_register_comment_attachment(uuid, text, text, text, bigint, integer) to authenticated;
revoke all on function public.nexo_posts_get_comment_attachments(uuid[]) from public, anon;
grant execute on function public.nexo_posts_get_comment_attachments(uuid[]) to authenticated;

revoke all on function public.nexo_posts_enqueue_comment_media_cleanup() from public, anon, authenticated;
revoke all on function public.nexo_posts_enqueue_post_comment_media_cleanup() from public, anon, authenticated;

commit;
