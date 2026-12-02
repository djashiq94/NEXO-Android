-- Allow an author to edit the text and audience of an active post.
-- Attachments are deliberately untouched by this RPC.
create or replace function public.nexo_posts_update(
    p_post_id uuid,
    p_content text,
    p_visibility text
)
returns boolean
language plpgsql
security definer
set search_path to ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_content text := btrim(coalesce(p_content, ''));
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    if char_length(v_content) > 5000 then
        raise exception 'Post text can contain up to 5,000 characters';
    end if;

    if p_visibility not in ('public', 'friends', 'followers', 'only_me') then
        raise exception 'Invalid post visibility';
    end if;

    update public.posts p
       set content = v_content,
           visibility = p_visibility,
           updated_at = now()
     where p.id = p_post_id
       and p.author_id = v_user_id
       and p.status = 'active'
       and p.deleted_at is null
       and (
           char_length(v_content) > 0
           or exists (
               select 1
                 from public.post_attachments a
                where a.post_id = p.id
           )
       );

    return found;
end;
$function$;

revoke all on function public.nexo_posts_update(uuid, text, text) from public;
revoke all on function public.nexo_posts_update(uuid, text, text) from anon;
grant execute on function public.nexo_posts_update(uuid, text, text) to authenticated;
