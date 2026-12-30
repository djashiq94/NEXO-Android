-- Keep post reactions and comment creation on the same live visibility boundary as Home.
-- Forward-only correction; preserve RPC signatures, result shapes, owner and client ACL posture.
begin;

create or replace function public.nexo_posts_add_comment(
    p_post_id uuid,
    p_body text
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

    if not exists (
        select 1
          from public.profiles viewer_profile
         where viewer_profile.id = v_user_id
           and viewer_profile.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    if p_body is null
       or pg_catalog.char_length(pg_catalog.btrim(p_body)) not between 1 and 2000 then
        raise exception 'Comment must be between 1 and 2000 characters' using errcode = '22023';
    end if;

    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;

    insert into public.post_comments(post_id, author_id, body)
    values (p_post_id, v_user_id, pg_catalog.btrim(p_body))
    returning id into v_comment_id;

    return v_comment_id;
end;
$function$;

create or replace function public.nexo_posts_toggle_reaction(
    p_post_id uuid,
    p_reaction text default 'like'
)
returns table(reacted boolean, reaction_count bigint)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_existing text;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if not exists (
        select 1
          from public.profiles viewer_profile
         where viewer_profile.id = v_user_id
           and viewer_profile.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    if p_reaction is null
       or p_reaction not in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry') then
        raise exception 'Invalid reaction' using errcode = '22023';
    end if;

    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;

    select r.reaction
      into v_existing
      from public.post_reactions r
     where r.post_id = p_post_id
       and r.user_id = v_user_id;

    if v_existing is null then
        insert into public.post_reactions(post_id, user_id, reaction)
        values (p_post_id, v_user_id, p_reaction);
        reacted := true;
    elsif v_existing = p_reaction then
        delete from public.post_reactions
         where post_id = p_post_id
           and user_id = v_user_id;
        reacted := false;
    else
        update public.post_reactions
           set reaction = p_reaction
         where post_id = p_post_id
           and user_id = v_user_id;
        reacted := true;
    end if;

    select pg_catalog.count(*)
      into reaction_count
      from public.post_reactions r
     where r.post_id = p_post_id;

    return next;
end;
$function$;

revoke all on function public.nexo_posts_add_comment(uuid, text) from public, anon;
revoke all on function public.nexo_posts_toggle_reaction(uuid, text) from public, anon;
grant execute on function public.nexo_posts_add_comment(uuid, text) to authenticated, service_role;
grant execute on function public.nexo_posts_toggle_reaction(uuid, text) to authenticated, service_role;

commit;
