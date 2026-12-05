-- Stable root-thread pagination and comment-aware content reports.
begin;

alter table public.content_reports
    add column if not exists comment_id uuid
    references public.post_comments(id) on delete set null;

create unique index if not exists uq_content_reports_reporter_comment
    on public.content_reports(reporter_id, comment_id)
    where comment_id is not null;

create index if not exists idx_content_reports_comment_moderation
    on public.content_reports(status, created_at desc, id desc)
    where comment_id is not null;

create index if not exists idx_post_comments_root_cursor
    on public.post_comments(post_id, created_at, id)
    where status = 'active' and parent_comment_id is null;

create index if not exists idx_post_comments_reply_cursor
    on public.post_comments(parent_comment_id, created_at, id)
    where status = 'active' and parent_comment_id is not null;

create or replace function public.nexo_posts_get_comments_threaded_cursor(
    p_post_id uuid,
    p_after_created_at timestamptz default null,
    p_after_comment_id uuid default null,
    p_limit integer default 20
)
returns table (
    comment_id uuid,
    parent_comment_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    body text,
    created_at timestamptz,
    is_own_comment boolean,
    page_has_more boolean,
    next_cursor_created_at timestamptz,
    next_cursor_comment_id uuid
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
    if p_limit is null or p_limit not between 1 and 50 then
        raise exception 'Invalid comment page size' using errcode = '22023';
    end if;
    if (p_after_created_at is null) <> (p_after_comment_id is null) then
        raise exception 'Both comment cursor fields are required' using errcode = '22023';
    end if;
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;

    return query
    with roots_with_more as (
        select c.id, c.created_at
        from public.post_comments c
        where c.post_id = p_post_id
          and c.status = 'active'
          and c.parent_comment_id is null
          and (
              p_after_created_at is null
              or (c.created_at, c.id) > (p_after_created_at, p_after_comment_id)
          )
        order by c.created_at asc, c.id asc
        limit (p_limit + 1)
    ),
    page_info as (
        select pg_catalog.count(*) > p_limit as has_more
        from roots_with_more
    ),
    page_roots as (
        select r.id, r.created_at
        from roots_with_more r
        order by r.created_at asc, r.id asc
        limit p_limit
    ),
    next_cursor as (
        select r.created_at, r.id
        from page_roots r
        order by r.created_at desc, r.id desc
        limit 1
    ),
    visible_comments as (
        select
            c.id,
            c.parent_comment_id,
            c.author_id,
            pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')) as author_name,
            pr.username::text as username,
            pr.profile_photo_url::text as profile_photo_url,
            c.body,
            c.created_at,
            c.author_id = v_user_id as is_own_comment,
            coalesce(root.created_at, c.created_at) as thread_created_at,
            coalesce(root.id, c.id) as thread_id,
            case when c.parent_comment_id is null then 0 else 1 end as reply_order
        from public.post_comments c
        join public.profiles pr on pr.id = c.author_id
        left join public.post_comments root on root.id = c.parent_comment_id
        where c.post_id = p_post_id
          and c.status = 'active'
          and (
              c.parent_comment_id is null
              or (root.status = 'active' and root.parent_comment_id is null)
          )
          and (
              c.id in (select r.id from page_roots r)
              or c.parent_comment_id in (select r.id from page_roots r)
          )
    )
    select
        v.id,
        v.parent_comment_id,
        v.author_id,
        v.author_name,
        v.username,
        v.profile_photo_url,
        v.body,
        v.created_at,
        v.is_own_comment,
        pi.has_more,
        nc.created_at,
        nc.id
    from visible_comments v
    cross join page_info pi
    left join next_cursor nc on true
    order by v.thread_created_at asc, v.thread_id asc, v.reply_order asc, v.created_at asc, v.id asc;
end;
$function$;

create or replace function public.nexo_content_submit_comment_report(
    p_comment_id uuid,
    p_reason text default 'other',
    p_details text default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_reported_user_id uuid;
    v_post_id uuid;
    v_content text;
    v_report_id uuid;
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
    if p_reason is null or p_reason not in (
        'spam','harassment','hate','violence','sexual_content','scam','misinformation','other'
    ) then
        raise exception 'Choose a valid report reason' using errcode = '22023';
    end if;
    if p_details is not null and pg_catalog.char_length(p_details) > 1000 then
        raise exception 'Report details can contain up to 1,000 characters' using errcode = '22023';
    end if;

    select c.author_id, c.post_id, c.body
      into v_reported_user_id, v_post_id, v_content
      from public.post_comments c
      join public.posts p on p.id = c.post_id
      left join public.post_comments parent on parent.id = c.parent_comment_id
     where c.id = p_comment_id
       and c.status = 'active'
       and p.status = 'active'
       and p.deleted_at is null
       and (c.parent_comment_id is null or parent.status = 'active')
       and public.nexo_posts_can_view_post(p.id);

    if not found then
        raise exception 'This comment is no longer available to report' using errcode = '42501';
    end if;
    if v_reported_user_id = v_user_id then
        raise exception 'You cannot report your own comment' using errcode = '22023';
    end if;

    insert into public.content_reports(
        reporter_id, reported_user_id, post_id, comment_id,
        reason, details, content_snapshot
    )
    values (
        v_user_id, v_reported_user_id, v_post_id, p_comment_id,
        p_reason, nullif(pg_catalog.btrim(p_details), ''), coalesce(v_content, '')
    )
    returning id into v_report_id;

    return v_report_id;
exception
    when unique_violation then
        raise exception 'You have already reported this comment' using errcode = '23505';
end;
$function$;

create or replace function public.nexo_moderation_get_comment_reports(
    p_status text default null,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    report_id uuid,
    reporter_id uuid,
    reported_user_id uuid,
    post_id uuid,
    comment_id uuid,
    reason text,
    details text,
    content_snapshot text,
    status text,
    created_at timestamptz,
    reviewed_by uuid,
    reviewed_at timestamptz,
    resolution_note text
)
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if not public.nexo_moderation_is_platform_admin() then
        raise exception 'Administrator permission required' using errcode = '42501';
    end if;
    if p_status is not null and p_status not in ('pending','reviewing','resolved','dismissed') then
        raise exception 'Invalid report status' using errcode = '22023';
    end if;
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid report page' using errcode = '22023';
    end if;

    return query
    select
        r.id, r.reporter_id, r.reported_user_id, r.post_id, r.comment_id,
        r.reason, r.details, r.content_snapshot, r.status, r.created_at,
        r.reviewed_by, r.reviewed_at, r.resolution_note
    from public.content_reports r
    where r.comment_id is not null
      and (p_status is null or r.status = p_status)
    order by r.created_at desc, r.id desc
    limit p_limit
    offset p_offset;
end;
$function$;

revoke all on function public.nexo_posts_get_comments_threaded_cursor(uuid,timestamptz,uuid,integer)
    from public, anon;
grant execute on function public.nexo_posts_get_comments_threaded_cursor(uuid,timestamptz,uuid,integer)
    to authenticated;

revoke all on function public.nexo_content_submit_comment_report(uuid,text,text)
    from public, anon;
grant execute on function public.nexo_content_submit_comment_report(uuid,text,text)
    to authenticated;

revoke all on function public.nexo_moderation_get_comment_reports(text,integer,integer)
    from public, anon;
grant execute on function public.nexo_moderation_get_comment_reports(text,integer,integer)
    to authenticated;

commit;
