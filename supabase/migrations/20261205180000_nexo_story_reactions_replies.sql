begin;

create table if not exists public.story_reactions (
    story_id uuid not null references public.stories(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    reaction text not null check (reaction in ('like','love','haha','wow','sad','angry')),
    created_at timestamptz not null default pg_catalog.now(),
    updated_at timestamptz not null default pg_catalog.now(),
    primary key (story_id, user_id)
);
create index if not exists story_reactions_story_idx
    on public.story_reactions(story_id, created_at desc);

create table if not exists public.story_replies (
    id uuid primary key default gen_random_uuid(),
    story_id uuid not null references public.stories(id) on delete cascade,
    sender_id uuid not null references auth.users(id) on delete cascade,
    body text not null check (char_length(pg_catalog.btrim(body)) between 1 and 1000),
    created_at timestamptz not null default pg_catalog.now()
);
create index if not exists story_replies_story_created_idx
    on public.story_replies(story_id, created_at asc, id asc);
create index if not exists story_replies_sender_idx
    on public.story_replies(sender_id, created_at desc);

alter table public.story_reactions enable row level security;
alter table public.story_replies enable row level security;
revoke all on table public.story_reactions, public.story_replies from public, anon, authenticated;

create or replace function public.nexo_stories_set_reaction(
    p_story_id uuid,
    p_reaction text default null
)
returns table(reaction text, reaction_count bigint, viewer_reaction text)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_viewer uuid := auth.uid();
    v_owner uuid;
    v_previous text;
begin
    if v_viewer is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_reaction is not null and p_reaction not in ('like','love','haha','wow','sad','angry') then
        raise exception 'Invalid story reaction' using errcode = '22023';
    end if;
    if not public.nexo_stories_can_view(p_story_id, v_viewer) then
        raise exception 'Story unavailable' using errcode = '42501';
    end if;
    select s.user_id into v_owner from public.stories s where s.id=p_story_id;
    select sr.reaction into v_previous
    from public.story_reactions sr
    where sr.story_id=p_story_id and sr.user_id=v_viewer;

    if p_reaction is null then
        delete from public.story_reactions sr
        where sr.story_id=p_story_id and sr.user_id=v_viewer;
    else
        insert into public.story_reactions(story_id,user_id,reaction)
        values(p_story_id,v_viewer,p_reaction)
        on conflict (story_id,user_id) do update
        set reaction=excluded.reaction, updated_at=pg_catalog.now();
        if v_owner <> v_viewer and v_previous is distinct from p_reaction then
            perform public.nexo_notifications_record(
                v_owner, v_viewer, 'story_reaction', 'social', 1,
                'Story reaction', 'Reacted to your story',
                'story', p_story_id, 'story-reaction:'||p_story_id::text||':'||v_viewer::text
            );
        end if;
    end if;

    return query
    select sr.reaction, pg_catalog.count(*) over(), mine.reaction
    from public.story_reactions sr
    left join public.story_reactions mine
      on mine.story_id=p_story_id and mine.user_id=v_viewer
    where sr.story_id=p_story_id
    union all
    select null::text, 0::bigint, mine.reaction
    from (select sr.reaction from public.story_reactions sr
          where sr.story_id=p_story_id and sr.user_id=v_viewer) mine
    where not exists(select 1 from public.story_reactions sr where sr.story_id=p_story_id);
end;
$function$;

create or replace function public.nexo_stories_get_reactions(p_story_id uuid)
returns table(reaction text, reaction_count bigint, viewer_reaction text)
language plpgsql
stable
security definer
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.nexo_stories_can_view(p_story_id, auth.uid()) then
        raise exception 'Story unavailable' using errcode = '42501';
    end if;
    return query
    with counts as (
        select sr.reaction,pg_catalog.count(*)::bigint as total
        from public.story_reactions sr
        where sr.story_id=p_story_id
        group by sr.reaction
    ), mine as (
        select sr.reaction from public.story_reactions sr
        where sr.story_id=p_story_id and sr.user_id=auth.uid()
    )
    select counts.reaction,counts.total,mine.reaction
    from counts cross join (select 1) seed
    left join mine on true;
    if not found then
        return query select null::text,0::bigint,
          (select sr.reaction from public.story_reactions sr
           where sr.story_id=p_story_id and sr.user_id=auth.uid());
    end if;
end;
$function$;

create or replace function public.nexo_stories_reply(
    p_story_id uuid,
    p_body text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_sender uuid := auth.uid();
    v_owner uuid;
    v_reply uuid;
begin
    if v_sender is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_body is null or pg_catalog.char_length(pg_catalog.btrim(p_body)) not between 1 and 1000 then
        raise exception 'Story replies must contain 1–1,000 characters' using errcode = '22023';
    end if;
    if not public.nexo_stories_can_view(p_story_id,v_sender) then
        raise exception 'Story unavailable' using errcode = '42501';
    end if;
    select s.user_id into v_owner from public.stories s where s.id=p_story_id;
    insert into public.story_replies(story_id,sender_id,body)
    values(p_story_id,v_sender,pg_catalog.btrim(p_body))
    returning id into v_reply;
    if v_owner <> v_sender then
        perform public.nexo_notifications_record(
            v_owner, v_sender, 'story_reply', 'social', 2,
            'Story reply', 'Replied to your story',
            'story', p_story_id, 'story-reply:'||v_reply::text
        );
    end if;
    return v_reply;
end;
$function$;

create or replace function public.nexo_stories_get_replies(p_story_id uuid)
returns table(
    reply_id uuid,
    story_id uuid,
    sender_id uuid,
    sender_name text,
    sender_photo_path text,
    body text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.nexo_stories_can_view(p_story_id,auth.uid()) then
        raise exception 'Story unavailable' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.stories s
        where s.id=p_story_id
          and (s.user_id=auth.uid() or exists (
              select 1 from public.story_replies own_reply
              where own_reply.story_id=s.id and own_reply.sender_id=auth.uid()
          ))
    ) then
        raise exception 'Story replies are private' using errcode = '42501';
    end if;
    return query
    select r.id,r.story_id,r.sender_id,
      coalesce(nullif(pg_catalog.btrim(coalesce(p.first_name,'')||' '||coalesce(p.last_name,'')),''),p.username::text,'NEXO member'),
      p.profile_photo_path::text,r.body,r.created_at
    from public.story_replies r
    join public.profiles p on p.id=r.sender_id
    where r.story_id=p_story_id
      and (r.sender_id=auth.uid() or exists (
          select 1 from public.stories s where s.id=r.story_id and s.user_id=auth.uid()
      ))
    order by r.created_at asc,r.id asc;
end;
$function$;

revoke all on function public.nexo_stories_set_reaction(uuid,text) from public,anon;
revoke all on function public.nexo_stories_get_reactions(uuid) from public,anon;
revoke all on function public.nexo_stories_reply(uuid,text) from public,anon;
revoke all on function public.nexo_stories_get_replies(uuid) from public,anon;
grant execute on function public.nexo_stories_set_reaction(uuid,text) to authenticated;
grant execute on function public.nexo_stories_get_reactions(uuid) to authenticated;
grant execute on function public.nexo_stories_reply(uuid,text) to authenticated;
grant execute on function public.nexo_stories_get_replies(uuid) to authenticated;

commit;