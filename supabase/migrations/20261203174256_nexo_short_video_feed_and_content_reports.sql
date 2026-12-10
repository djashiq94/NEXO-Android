-- Secure chronological video feed and first-class content reporting.
begin;

create or replace function public.nexo_posts_get_video_feed_scoped(
  p_limit integer default 20,
  p_offset integer default 0,
  p_scope text default 'all'
)
returns table(
  post_id uuid,
  author_id uuid,
  author_name text,
  username text,
  profile_photo_url text,
  content text,
  visibility text,
  created_at timestamptz,
  reaction_count bigint,
  comment_count bigint,
  viewer_reaction text,
  shared_post_id uuid,
  shared_author_name text,
  shared_content text,
  shared_created_at timestamptz,
  video_attachment_id uuid,
  video_post_id uuid,
  video_storage_bucket text,
  video_storage_path text,
  video_file_name text,
  video_mime_type text,
  video_file_size_bytes bigint,
  video_sort_order integer,
  video_created_at timestamptz
)
language plpgsql
stable
security definer
set search_path=''
as $$
declare v_viewer_id uuid:=auth.uid();
begin
  if v_viewer_id is null then raise exception 'Authentication required' using errcode='42501'; end if;
  if p_limit is null or p_limit not between 1 and 30
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid video feed page' using errcode='22023';
  end if;
  if p_scope is null or p_scope not in ('all','friends','following') then
    raise exception 'Invalid video feed scope' using errcode='22023';
  end if;
  if not exists(
    select 1 from public.profiles p
    where p.id=v_viewer_id and p.account_status='active'
  ) then raise exception 'Active profile required' using errcode='42501'; end if;

  return query
  select
    p.id,
    p.author_id,
    case when p.author_id=v_viewer_id or coalesce(pp.allow_name_discovery,false)
      then pg_catalog.btrim(coalesce(pr.first_name,'')||' '||coalesce(pr.last_name,''))
      else 'NEXO member' end,
    case when p.author_id=v_viewer_id or coalesce(pp.allow_username_discovery,false)
      then pr.username::text else null::text end,
    case when p.author_id=v_viewer_id or pp.profile_visibility='public'
      or (pp.profile_visibility='friends' and exists(
        select 1 from public.friendships f
        where (f.user_one_id=v_viewer_id and f.user_two_id=p.author_id)
           or (f.user_one_id=p.author_id and f.user_two_id=v_viewer_id)
      )) then pr.profile_photo_url::text else null::text end,
    p.content,
    p.visibility,
    p.created_at,
    (select pg_catalog.count(*) from public.post_reactions r where r.post_id=p.id),
    (select pg_catalog.count(*) from public.post_comments c where c.post_id=p.id and c.status='active'),
    (select r.reaction from public.post_reactions r where r.post_id=p.id and r.user_id=v_viewer_id limit 1),
    p.shared_post_id,
    case when original.id is null then null
      when original.author_id=v_viewer_id or coalesce(original_priv.allow_name_discovery,false)
      then pg_catalog.btrim(coalesce(original_author.first_name,'')||' '||coalesce(original_author.last_name,''))
      else 'NEXO member' end,
    original.content,
    original.created_at,
    pa.id,
    source_post.id,
    pa.storage_bucket,
    pa.storage_path,
    pa.file_name,
    pa.mime_type,
    pa.file_size_bytes,
    pa.sort_order,
    pa.created_at
  from public.posts p
  join public.profiles pr on pr.id=p.author_id
  left join public.profile_privacy pp on pp.user_id=pr.id
  left join public.posts original on original.id=p.shared_post_id
  left join public.profiles original_author on original_author.id=original.author_id
  left join public.profile_privacy original_priv on original_priv.user_id=original.author_id
  join public.posts source_post on source_post.id=coalesce(p.shared_post_id,p.id)
  join public.post_attachments pa on pa.post_id=source_post.id
    and pa.author_id=source_post.author_id
    and pa.media_type='video'
    and pa.mime_type='video/mp4'
    and pa.storage_bucket='nexo-post-media'
  where p.status='active' and p.deleted_at is null
    and pr.account_status='active'
    and source_post.status='active' and source_post.deleted_at is null
    and public.nexo_posts_can_view_post(p.id)
    and public.nexo_posts_can_view_post(source_post.id)
    and (
      p.author_id=v_viewer_id
      or p_scope='all'
      or (p_scope='friends' and exists(
        select 1 from public.friendships f
        where (f.user_one_id=v_viewer_id and f.user_two_id=p.author_id)
           or (f.user_one_id=p.author_id and f.user_two_id=v_viewer_id)
      ))
      or (p_scope='following' and exists(
        select 1 from public.user_follows uf
        where uf.follower_id=v_viewer_id and uf.following_id=p.author_id
      ))
    )
  order by p.created_at desc,p.id desc,pa.sort_order,pa.id
  limit p_limit offset p_offset;
end;
$$;

create table public.content_reports(
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references auth.users(id) on delete cascade,
  reported_user_id uuid not null references auth.users(id) on delete cascade,
  post_id uuid references public.posts(id) on delete set null,
  attachment_id uuid references public.post_attachments(id) on delete set null,
  reason text not null check(reason in (
    'spam','harassment','hate','violence','sexual_content','scam','misinformation','other'
  )),
  details text check(details is null or char_length(details)<=1000),
  content_snapshot text not null default '',
  attachment_file_name text,
  attachment_mime_type text,
  status text not null default 'pending'
    check(status in ('pending','reviewing','resolved','dismissed')),
  created_at timestamptz not null default now(),
  reviewed_by uuid references auth.users(id) on delete set null,
  reviewed_at timestamptz,
  resolution_note text check(resolution_note is null or char_length(resolution_note)<=2000)
);

create unique index content_reports_reporter_content_unique
  on public.content_reports(
    reporter_id,
    coalesce(post_id,'00000000-0000-0000-0000-000000000000'::uuid),
    coalesce(attachment_id,'00000000-0000-0000-0000-000000000000'::uuid)
  );
create index content_reports_status_created_idx
  on public.content_reports(status,created_at desc);

alter table public.content_reports enable row level security;
revoke all on public.content_reports from public,anon,authenticated;

create or replace function public.nexo_content_submit_report(
  p_post_id uuid,
  p_attachment_id uuid default null,
  p_reason text default 'other',
  p_details text default null
)
returns uuid
language plpgsql
security definer
set search_path=''
as $$
declare
  v_user_id uuid:=auth.uid();
  v_reported_user_id uuid;
  v_content text;
  v_file_name text;
  v_mime_type text;
  v_report_id uuid;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if not exists(select 1 from public.profiles p where p.id=v_user_id and p.account_status='active') then
    raise exception 'Active account required' using errcode='42501';
  end if;
  if p_reason not in ('spam','harassment','hate','violence','sexual_content','scam','misinformation','other') then
    raise exception 'Choose a valid report reason' using errcode='22023';
  end if;
  if p_details is not null and char_length(p_details)>1000 then
    raise exception 'Report details can contain up to 1,000 characters' using errcode='22023';
  end if;

  select p.author_id,p.content
  into v_reported_user_id,v_content
  from public.posts p
  where p.id=p_post_id and p.status='active' and p.deleted_at is null
    and public.nexo_posts_can_view_post(p.id);
  if not found then raise exception 'This content is no longer available to report' using errcode='42501'; end if;
  if v_reported_user_id=v_user_id then raise exception 'You cannot report your own post' using errcode='22023'; end if;

  if p_attachment_id is not null then
    select pa.file_name,pa.mime_type
    into v_file_name,v_mime_type
    from public.post_attachments pa
    where pa.id=p_attachment_id and pa.post_id=p_post_id
      and pa.author_id=v_reported_user_id;
    if not found then raise exception 'This media is not part of the selected post' using errcode='22023'; end if;
  end if;

  insert into public.content_reports(
    reporter_id,reported_user_id,post_id,attachment_id,reason,details,
    content_snapshot,attachment_file_name,attachment_mime_type
  )
  values(
    v_user_id,v_reported_user_id,p_post_id,p_attachment_id,p_reason,
    nullif(pg_catalog.btrim(p_details),''),
    coalesce(v_content,''),
    v_file_name,v_mime_type
  )
  returning id into v_report_id;
  return v_report_id;
exception when unique_violation then
  raise exception 'You have already reported this content' using errcode='23505';
end;
$$;

create or replace function public.nexo_moderation_get_content_reports(
  p_status text default null,
  p_limit integer default 50,
  p_offset integer default 0
)
returns table(
  report_id uuid,reporter_id uuid,reported_user_id uuid,post_id uuid,attachment_id uuid,
  reason text,details text,content_snapshot text,attachment_file_name text,
  attachment_mime_type text,status text,created_at timestamptz,
  reviewed_by uuid,reviewed_at timestamptz,resolution_note text
)
language plpgsql
security definer
set search_path=''
as $$
begin
  if not public.nexo_moderation_is_platform_admin() then
    raise exception 'Administrator permission required' using errcode='42501';
  end if;
  if p_status is not null and p_status not in ('pending','reviewing','resolved','dismissed') then
    raise exception 'Invalid report status' using errcode='22023';
  end if;
  if p_limit is null or p_limit not between 1 and 100
     or p_offset is null or p_offset not between 0 and 10000 then
    raise exception 'Invalid report page' using errcode='22023';
  end if;
  return query
  select r.id,r.reporter_id,r.reported_user_id,r.post_id,r.attachment_id,
         r.reason,r.details,r.content_snapshot,r.attachment_file_name,
         r.attachment_mime_type,r.status,r.created_at,r.reviewed_by,
         r.reviewed_at,r.resolution_note
  from public.content_reports r
  where p_status is null or r.status=p_status
  order by r.created_at desc
  limit p_limit offset p_offset;
end;
$$;

create or replace function public.nexo_moderation_review_content_report(
  p_report_id uuid,
  p_new_status text,
  p_resolution_note text default null
)
returns boolean
language plpgsql
security definer
set search_path=''
as $$
declare
  v_user_id uuid:=auth.uid();
  v_old_status text;
begin
  if v_user_id is null or not public.nexo_moderation_is_platform_admin() then
    raise exception 'Administrator permission required' using errcode='42501';
  end if;
  if p_new_status not in ('reviewing','resolved','dismissed') then
    raise exception 'Invalid review status' using errcode='22023';
  end if;
  if p_resolution_note is not null and char_length(p_resolution_note)>2000 then
    raise exception 'Resolution note is too long' using errcode='22023';
  end if;

  select r.status into v_old_status
  from public.content_reports r where r.id=p_report_id for update;
  if not found then raise exception 'Report not found' using errcode='P0002'; end if;
  if v_old_status in ('resolved','dismissed') then
    raise exception 'This report has already been closed' using errcode='22023';
  end if;

  update public.content_reports
  set status=p_new_status,reviewed_by=v_user_id,reviewed_at=pg_catalog.now(),
      resolution_note=nullif(pg_catalog.btrim(p_resolution_note),'')
  where id=p_report_id;

  insert into public.nexo_moderation_audit_log(
    actor_id,action_type,target_type,target_id,report_id,reason,metadata
  ) values(
    v_user_id,'content_report_status_changed','content_report',p_report_id,p_report_id,
    p_resolution_note,
    pg_catalog.jsonb_build_object('old_status',v_old_status,'new_status',p_new_status)
  );
  return true;
end;
$$;

revoke all on function public.nexo_posts_get_video_feed_scoped(integer,integer,text) from public,anon;
revoke all on function public.nexo_content_submit_report(uuid,uuid,text,text) from public,anon;
revoke all on function public.nexo_moderation_get_content_reports(text,integer,integer) from public,anon;
revoke all on function public.nexo_moderation_review_content_report(uuid,text,text) from public,anon;

grant execute on function public.nexo_posts_get_video_feed_scoped(integer,integer,text) to authenticated;
grant execute on function public.nexo_content_submit_report(uuid,uuid,text,text) to authenticated;
grant execute on function public.nexo_moderation_get_content_reports(text,integer,integer) to authenticated;
grant execute on function public.nexo_moderation_review_content_report(uuid,text,text) to authenticated;

commit;
