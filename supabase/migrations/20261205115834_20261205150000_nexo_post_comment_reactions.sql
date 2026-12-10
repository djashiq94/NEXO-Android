-- Authenticated, visibility-aware reactions for threaded post comments.
begin;

create table if not exists public.post_comment_reactions (
    comment_id uuid not null
        references public.post_comments(id) on delete cascade,
    user_id uuid not null
        references auth.users(id) on delete cascade,
    reaction text not null
        check (reaction in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry')),
    created_at timestamptz not null default now(),
    constraint post_comment_reactions_pkey primary key (comment_id, user_id)
);

alter table public.post_comment_reactions enable row level security;
revoke all on table public.post_comment_reactions from public, anon, authenticated;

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
       );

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

create or replace function public.nexo_posts_get_comment_reaction_summaries(
    p_comment_ids uuid[]
)
returns table (
    comment_id uuid,
    reaction_count bigint,
    viewer_reaction text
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
        c.id,
        pg_catalog.count(r.user_id),
        pg_catalog.max(r.reaction) filter (where r.user_id = v_user_id)
    from public.post_comments c
    left join public.post_comments parent
      on parent.id = c.parent_comment_id
    left join public.post_comment_reactions r
      on r.comment_id = c.id
    where c.id = any (p_comment_ids)
      and c.status = 'active'
      and (c.parent_comment_id is null or parent.status = 'active')
      and public.nexo_posts_can_view_post(c.post_id)
    group by c.id;
end;
$function$;

revoke all on function public.nexo_posts_toggle_comment_reaction(uuid, text) from public, anon;
grant execute on function public.nexo_posts_toggle_comment_reaction(uuid, text) to authenticated;

revoke all on function public.nexo_posts_get_comment_reaction_summaries(uuid[]) from public, anon;
grant execute on function public.nexo_posts_get_comment_reaction_summaries(uuid[]) to authenticated;

commit;
