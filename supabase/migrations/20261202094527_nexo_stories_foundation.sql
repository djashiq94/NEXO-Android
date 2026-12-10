-- NEXO 24-hour Stories. Media remains private and is accessible only to
-- authenticated viewers who pass the story audience and block checks.

create table if not exists public.stories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  story_type text not null check (story_type in ('text','image','video')),
  caption text not null default '',
  media_path text,
  mime_type text,
  visibility text not null default 'friends'
    check (visibility in ('public','friends','followers')),
  created_at timestamptz not null default pg_catalog.now(),
  expires_at timestamptz not null default (pg_catalog.now() + interval '24 hours'),
  constraint stories_caption_length check (char_length(caption) <= 1000),
  constraint stories_media_shape check (
    (story_type = 'text' and media_path is null and mime_type is null and pg_catalog.btrim(caption) <> '')
    or
    (story_type = 'image' and media_path is not null and mime_type in ('image/jpeg','image/png','image/webp'))
    or
    (story_type = 'video' and media_path is not null and mime_type = 'video/mp4')
  )
);

create table if not exists public.story_views (
  story_id uuid not null references public.stories(id) on delete cascade,
  viewer_id uuid not null references auth.users(id) on delete cascade,
  viewed_at timestamptz not null default pg_catalog.now(),
  primary key (story_id, viewer_id)
);

create index if not exists stories_user_created_idx
  on public.stories(user_id, created_at desc, id desc);
create index if not exists stories_expiry_idx
  on public.stories(expires_at);
create index if not exists story_views_viewer_idx
  on public.story_views(viewer_id, viewed_at desc);

alter table public.stories enable row level security;
alter table public.story_views enable row level security;
revoke all on table public.stories from public, anon, authenticated;
revoke all on table public.story_views from public, anon, authenticated;

insert into storage.buckets(id, name, public, file_size_limit, allowed_mime_types)
values (
  'nexo-story-media',
  'nexo-story-media',
  false,
  26214400,
  array['image/jpeg','image/png','image/webp','video/mp4']::text[]
)
on conflict (id) do update
set public = false,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

create or replace function public.nexo_stories_can_view(
  p_story_id uuid,
  p_viewer_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select
    p_viewer_id is not null
    and exists (
      select 1
      from public.stories s
      join public.profiles owner_profile
        on owner_profile.id = s.user_id
      join public.profiles viewer_profile
        on viewer_profile.id = p_viewer_id
      where s.id = p_story_id
        and s.expires_at > pg_catalog.now()
        and owner_profile.account_status = 'active'
        and viewer_profile.account_status = 'active'
        and (
          s.user_id = p_viewer_id
          or (
            not exists (
              select 1
              from public.user_blocks b
              where (b.blocker_id = s.user_id and b.blocked_id = p_viewer_id)
                 or (b.blocker_id = p_viewer_id and b.blocked_id = s.user_id)
            )
            and case s.visibility
              when 'public' then true
              when 'friends' then exists (
                select 1
                from public.friendships f
                where (f.user_one_id = s.user_id and f.user_two_id = p_viewer_id)
                   or (f.user_one_id = p_viewer_id and f.user_two_id = s.user_id)
              )
              when 'followers' then exists (
                select 1
                from public.user_follows uf
                where uf.follower_id = p_viewer_id
                  and uf.following_id = s.user_id
              )
              else false
            end
          )
        )
    );
$function$;

create or replace function public.nexo_stories_can_view_storage_path(
  p_object_path text
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
  select
    auth.uid() is not null
    and p_object_path is not null
    and exists (
      select 1
      from public.stories s
      where s.media_path = p_object_path
        and public.nexo_stories_can_view(s.id, auth.uid())
    );
$function$;

create or replace function public.nexo_stories_feed(
  p_limit integer default 50,
  p_offset integer default 0
)
returns table (
  story_id uuid,
  user_id uuid,
  first_name text,
  last_name text,
  username text,
  story_type text,
  caption text,
  media_path text,
  mime_type text,
  visibility text,
  created_at timestamptz,
  expires_at timestamptz,
  viewed_by_me boolean,
  view_count bigint
)
language sql
stable
security definer
set search_path = ''
as $function$
  select
    s.id,
    s.user_id,
    p.first_name::text,
    p.last_name::text,
    p.username::text,
    s.story_type,
    s.caption,
    s.media_path,
    s.mime_type,
    s.visibility,
    s.created_at,
    s.expires_at,
    exists (
      select 1 from public.story_views sv
      where sv.story_id = s.id and sv.viewer_id = auth.uid()
    ),
    case when s.user_id = auth.uid() then
      (select pg_catalog.count(*) from public.story_views sv where sv.story_id = s.id)
    else 0::bigint end
  from public.stories s
  join public.profiles p on p.id = s.user_id
  where public.nexo_stories_can_view(s.id, auth.uid())
  order by s.created_at desc, s.id desc
  limit least(greatest(coalesce(p_limit, 50), 1), 100)
  offset greatest(coalesce(p_offset, 0), 0);
$function$;

create or replace function public.nexo_stories_create(
  p_story_type text,
  p_caption text,
  p_visibility text default 'friends',
  p_media_path text default null,
  p_mime_type text default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  v_size_text text;
  v_size bigint;
  v_story_id uuid;
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  if not exists (
    select 1 from public.profiles p
    where p.id = v_user_id and p.account_status = 'active'
  ) then
    raise exception 'Active account required' using errcode = '42501';
  end if;

  if p_story_type not in ('text','image','video')
     or p_visibility not in ('public','friends','followers')
     or char_length(coalesce(p_caption,'')) > 1000 then
    raise exception 'Invalid story information' using errcode = '22023';
  end if;

  if p_story_type = 'text' then
    if pg_catalog.btrim(coalesce(p_caption,'')) = ''
       or p_media_path is not null or p_mime_type is not null then
      raise exception 'Text story requires text only' using errcode = '22023';
    end if;
  else
    if p_media_path is null
       or pg_catalog.split_part(p_media_path, '/', 1) <> v_user_id::text
       or (p_story_type = 'image' and p_mime_type not in ('image/jpeg','image/png','image/webp'))
       or (p_story_type = 'video' and p_mime_type <> 'video/mp4') then
      raise exception 'Invalid story media' using errcode = '22023';
    end if;

    select o.metadata ->> 'size'
    into v_size_text
    from storage.objects o
    where o.bucket_id = 'nexo-story-media'
      and o.name = p_media_path
      and o.owner = v_user_id;

    if not found or v_size_text is null or v_size_text !~ '^[0-9]+$' then
      raise exception 'Story upload not found' using errcode = '42501';
    end if;

    v_size := v_size_text::bigint;
    if v_size < 1 or v_size > 26214400 then
      raise exception 'Story media must be 25 MB or smaller' using errcode = '22023';
    end if;
  end if;

  insert into public.stories(user_id, story_type, caption, media_path, mime_type, visibility)
  values(v_user_id, p_story_type, coalesce(p_caption,''), p_media_path, p_mime_type, p_visibility)
  returning id into v_story_id;

  return v_story_id;
end;
$function$;

create or replace function public.nexo_stories_mark_viewed(p_story_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;
  if not public.nexo_stories_can_view(p_story_id, v_user_id) then
    raise exception 'Story unavailable' using errcode = '42501';
  end if;
  if exists(select 1 from public.stories s where s.id=p_story_id and s.user_id=v_user_id) then
    return true;
  end if;

  insert into public.story_views(story_id, viewer_id, viewed_at)
  values(p_story_id, v_user_id, pg_catalog.now())
  on conflict (story_id, viewer_id)
  do update set viewed_at = excluded.viewed_at;

  return true;
end;
$function$;

create or replace function public.nexo_stories_delete(p_story_id uuid)
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_media_path text;
begin
  if auth.uid() is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  delete from public.stories s
  where s.id = p_story_id
    and s.user_id = auth.uid()
  returning s.media_path into v_media_path;

  if not found then
    raise exception 'Story unavailable' using errcode = '42501';
  end if;

  return v_media_path;
end;
$function$;

revoke all on function public.nexo_stories_can_view(uuid,uuid) from public, anon;
revoke all on function public.nexo_stories_can_view_storage_path(text) from public, anon;
revoke all on function public.nexo_stories_feed(integer,integer) from public, anon;
revoke all on function public.nexo_stories_create(text,text,text,text,text) from public, anon;
revoke all on function public.nexo_stories_mark_viewed(uuid) from public, anon;
revoke all on function public.nexo_stories_delete(uuid) from public, anon;

grant execute on function public.nexo_stories_can_view(uuid,uuid) to authenticated;
grant execute on function public.nexo_stories_can_view_storage_path(text) to authenticated;
grant execute on function public.nexo_stories_feed(integer,integer) to authenticated;
grant execute on function public.nexo_stories_create(text,text,text,text,text) to authenticated;
grant execute on function public.nexo_stories_mark_viewed(uuid) to authenticated;
grant execute on function public.nexo_stories_delete(uuid) to authenticated;

drop policy if exists nexo_story_media_insert_own on storage.objects;
create policy nexo_story_media_insert_own
on storage.objects for insert to authenticated
with check (
  bucket_id = 'nexo-story-media'
  and pg_catalog.split_part(name, '/', 1) = auth.uid()::text
);

drop policy if exists nexo_story_media_view_allowed on storage.objects;
create policy nexo_story_media_view_allowed
on storage.objects for select to authenticated
using (
  bucket_id = 'nexo-story-media'
  and public.nexo_stories_can_view_storage_path(name)
);

drop policy if exists nexo_story_media_delete_own on storage.objects;
create policy nexo_story_media_delete_own
on storage.objects for delete to authenticated
using (
  bucket_id = 'nexo-story-media'
  and pg_catalog.split_part(name, '/', 1) = auth.uid()::text
);

do $cron$
begin
  if exists (select 1 from cron.job where jobname = 'nexo-stories-expiry-every-five-minutes') then
    perform cron.unschedule(jobid)
    from cron.job
    where jobname = 'nexo-stories-expiry-every-five-minutes';
  end if;

  perform cron.schedule(
    'nexo-stories-expiry-every-five-minutes',
    '*/5 * * * *',
    $command$
      select net.http_post(
        url := rtrim(
          (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_supabase_url'),
          '/'
        ) || '/functions/v1/nexo-stories-expiry-worker',
        headers := jsonb_build_object(
          'Content-Type', 'application/json',
          'Authorization', 'Bearer ' || (
            select decrypted_secret from vault.decrypted_secrets
            where name = 'nexo_push_worker_service_role_key'
          ),
          'apikey', (
            select decrypted_secret from vault.decrypted_secrets
            where name = 'nexo_push_worker_service_role_key'
          )
        ),
        body := '{}'::jsonb
      );
    $command$
  );
end;
$cron$;

comment on table public.stories is
  'Private 24-hour NEXO Stories; accessed only through authenticated RPCs and audience-checked Storage policies.';
comment on table public.story_views is
  'Private per-viewer story view records; accessed only through authenticated story RPCs.';
