-- Support one-level threaded replies while retaining the existing comment API.
begin;

alter table public.post_comments
    add column if not exists parent_comment_id uuid
    references public.post_comments(id) on delete cascade;

create index if not exists idx_post_comments_thread_order
    on public.post_comments(post_id, parent_comment_id, created_at, id);

create or replace function public.nexo_posts_add_comment_reply(
    p_post_id uuid,
    p_body text,
    p_parent_comment_id uuid
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_comment_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_parent_comment_id is null then
        raise exception 'Choose a comment to reply to' using errcode = '22023';
    end if;
    if not exists (
        select 1
        from public.post_comments parent
        where parent.id = p_parent_comment_id
          and parent.post_id = p_post_id
          and parent.parent_comment_id is null
          and parent.status = 'active'
    ) then
        raise exception 'Comment is unavailable' using errcode = '42501';
    end if;

    v_comment_id := public.nexo_posts_add_comment(p_post_id, p_body);

    update public.post_comments
       set parent_comment_id = p_parent_comment_id
     where id = v_comment_id
       and author_id = v_user_id;

    if not found then
        raise exception 'Reply could not be linked to its parent';
    end if;
    return v_comment_id;
end;
$function$;

create or replace function public.nexo_posts_get_comments_threaded(
    p_post_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table(
    comment_id uuid,
    parent_comment_id uuid,
    author_id uuid,
    author_name text,
    username text,
    profile_photo_url text,
    body text,
    created_at timestamptz,
    is_own_comment boolean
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
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid comment page' using errcode = '22023';
    end if;
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;

    return query
    select
        c.id,
        c.parent_comment_id,
        c.author_id,
        pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')),
        pr.username::text,
        pr.profile_photo_url::text,
        c.body,
        c.created_at,
        c.author_id = v_user_id
    from public.post_comments c
    join public.profiles pr on pr.id = c.author_id
    left join public.post_comments parent on parent.id = c.parent_comment_id
    where c.post_id = p_post_id
      and c.status = 'active'
      and (c.parent_comment_id is null or parent.status = 'active')
    order by
        coalesce(parent.created_at, c.created_at) asc,
        case when c.parent_comment_id is null then 0 else 1 end,
        c.created_at asc,
        c.id asc
    limit p_limit
    offset p_offset;
end;
$function$;

revoke all on function public.nexo_posts_add_comment_reply(uuid, text, uuid) from public, anon;
grant execute on function public.nexo_posts_add_comment_reply(uuid, text, uuid) to authenticated;

revoke all on function public.nexo_posts_get_comments_threaded(uuid, integer, integer) from public, anon;
grant execute on function public.nexo_posts_get_comments_threaded(uuid, integer, integer) to authenticated;

commit;