begin;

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
    select sr.reaction into v_previous from public.story_reactions sr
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
    with counts as (
        select sr.reaction,pg_catalog.count(*)::bigint as total
        from public.story_reactions sr
        where sr.story_id=p_story_id
        group by sr.reaction
    ), mine as (
        select sr.reaction from public.story_reactions sr
        where sr.story_id=p_story_id and sr.user_id=v_viewer
    )
    select counts.reaction,counts.total,mine.reaction
    from (select 1) seed
    left join counts on true
    left join mine on true;
end;
$function$;

drop function if exists public.nexo_stories_get_replies(uuid);

create function public.nexo_stories_get_replies(p_story_id uuid)
returns table(
    reply_id uuid,
    story_id uuid,
    sender_id uuid,
    sender_name text,
    sender_photo_url text,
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
      p.profile_photo_url::text,r.body,r.created_at
    from public.story_replies r
    join public.profiles p on p.id=r.sender_id
    where r.story_id=p_story_id
      and (r.sender_id=auth.uid() or exists (
          select 1 from public.stories s where s.id=r.story_id and s.user_id=auth.uid()
      ))
    order by r.created_at asc,r.id asc;
end;
$function$;

commit;