-- Check post visibility before inspecting reply-parent identifiers.
begin;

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
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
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

revoke all on function public.nexo_posts_add_comment_reply(uuid, text, uuid) from public, anon;
grant execute on function public.nexo_posts_add_comment_reply(uuid, text, uuid) to authenticated;

commit;