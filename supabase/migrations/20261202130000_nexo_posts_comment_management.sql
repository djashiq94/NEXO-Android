-- NEXO post comment management: authors may edit their own comments;
-- the comment author or parent post author may soft-delete a comment.
create or replace function public.nexo_posts_update_comment(
    p_comment_id uuid,
    p_body text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_post_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;
    if p_body is null or char_length(btrim(p_body)) < 1 or char_length(btrim(p_body)) > 2000 then
        raise exception 'Comment must contain between 1 and 2,000 characters';
    end if;

    select c.post_id into v_post_id
    from public.post_comments c
    where c.id = p_comment_id
      and c.author_id = v_user_id
      and c.status = 'active'
    for update;

    if v_post_id is null then
        return false;
    end if;
    if not public.nexo_posts_can_view_post(v_post_id) then
        return false;
    end if;

    update public.post_comments
    set body = btrim(p_body),
        updated_at = now()
    where id = p_comment_id
      and author_id = v_user_id
      and status = 'active';

    return found;
end;
$function$;

create or replace function public.nexo_posts_delete_comment(
    p_comment_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_changed integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    update public.post_comments c
    set status = 'deleted',
        updated_at = now()
    from public.posts p
    where c.id = p_comment_id
      and p.id = c.post_id
      and c.status = 'active'
      and p.status = 'active'
      and p.deleted_at is null
      and (c.author_id = v_user_id or p.author_id = v_user_id)
      and public.nexo_posts_can_view_post(p.id);

    get diagnostics v_changed = row_count;
    return v_changed > 0;
end;
$function$;

revoke all on function public.nexo_posts_update_comment(uuid,text) from public, anon;
revoke all on function public.nexo_posts_delete_comment(uuid) from public, anon;
grant execute on function public.nexo_posts_update_comment(uuid,text) to authenticated;
grant execute on function public.nexo_posts_delete_comment(uuid) to authenticated;
