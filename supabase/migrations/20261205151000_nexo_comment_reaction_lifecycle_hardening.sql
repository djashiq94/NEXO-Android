-- Serialize per-user comment reaction toggles and clean up reaction rows when content is soft-deleted.
begin;

create or replace function public.nexo_posts_toggle_comment_reaction(
    p_comment_id uuid,
    p_reaction text
)
returns table (
    comment_id uuid,
    reaction_count bigint,
    viewer_reaction text
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_post_id uuid;
    v_existing text;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    if p_reaction is null
       or p_reaction not in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry') then
        raise exception 'Invalid reaction' using errcode = '22023';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext(p_comment_id::text),
        pg_catalog.hashtext(v_user_id::text)
    );

    select c.post_id
      into v_post_id
      from public.post_comments c
     where c.id = p_comment_id
       and c.status = 'active'
       and (
           c.parent_comment_id is null
           or exists (
               select 1
                 from public.post_comments parent
                where parent.id = c.parent_comment_id
                  and parent.status = 'active'
           )
       )
     for share of c;

    if v_post_id is null or not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Comment unavailable' using errcode = '42501';
    end if;

    select r.reaction
      into v_existing
      from public.post_comment_reactions r
     where r.comment_id = p_comment_id
       and r.user_id = v_user_id;

    if v_existing is null then
        insert into public.post_comment_reactions (comment_id, user_id, reaction)
        values (p_comment_id, v_user_id, p_reaction);
    elsif v_existing = p_reaction then
        delete from public.post_comment_reactions
         where comment_id = p_comment_id
           and user_id = v_user_id;
    else
        update public.post_comment_reactions
           set reaction = p_reaction,
               created_at = now()
         where comment_id = p_comment_id
           and user_id = v_user_id;
    end if;

    return query
    select
        p_comment_id,
        pg_catalog.count(r.user_id),
        pg_catalog.max(r.reaction) filter (where r.user_id = v_user_id)
      from public.post_comment_reactions r
     where r.comment_id = p_comment_id;
end;
$function$;

create or replace function public.nexo_posts_cleanup_comment_reactions_after_comment_status()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if old.status = 'active' and new.status <> 'active' then
        delete from public.post_comment_reactions r
         where r.comment_id = new.id
            or r.comment_id in (
                select child.id
                  from public.post_comments child
                 where child.parent_comment_id = new.id
            );
    end if;
    return new;
end;
$function$;

create or replace function public.nexo_posts_cleanup_comment_reactions_after_post_visibility()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if (old.status = 'active' and new.status <> 'active')
       or (old.deleted_at is null and new.deleted_at is not null) then
        delete from public.post_comment_reactions r
         using public.post_comments c
         where r.comment_id = c.id
           and c.post_id = new.id;
    end if;
    return new;
end;
$function$;

drop trigger if exists trg_nexo_comment_reactions_cleanup_comment
    on public.post_comments;
create trigger trg_nexo_comment_reactions_cleanup_comment
after update of status on public.post_comments
for each row
when (old.status = 'active' and new.status <> 'active')
execute function public.nexo_posts_cleanup_comment_reactions_after_comment_status();

drop trigger if exists trg_nexo_comment_reactions_cleanup_post
    on public.posts;
create trigger trg_nexo_comment_reactions_cleanup_post
after update of status, deleted_at on public.posts
for each row
when (
    (old.status = 'active' and new.status <> 'active')
    or (old.deleted_at is null and new.deleted_at is not null)
)
execute function public.nexo_posts_cleanup_comment_reactions_after_post_visibility();

revoke all on function public.nexo_posts_toggle_comment_reaction(uuid, text) from public, anon;
grant execute on function public.nexo_posts_toggle_comment_reaction(uuid, text) to authenticated;

revoke all on function public.nexo_posts_cleanup_comment_reactions_after_comment_status() from public, anon, authenticated;
revoke all on function public.nexo_posts_cleanup_comment_reactions_after_post_visibility() from public, anon, authenticated;

commit;
