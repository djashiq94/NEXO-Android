begin;
create or replace function public.nexo_stories_get_viewers(
    p_story_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table(
    viewer_id uuid,
    viewer_name text,
    viewer_photo_url text,
    viewed_at timestamptz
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
        where s.id=p_story_id and s.user_id=auth.uid()
    ) then
        raise exception 'Only the story owner can view viewer identities' using errcode = '42501';
    end if;
    return query
    select sv.viewer_id,
      coalesce(
        nullif(pg_catalog.btrim(coalesce(p.first_name,'')||' '||coalesce(p.last_name,'')),''),
        p.username::text,
        'NEXO member'
      ),
      p.profile_photo_url::text,
      sv.viewed_at
    from public.story_views sv
    join public.profiles p on p.id=sv.viewer_id
    where sv.story_id=p_story_id
      and p.account_status='active'
    order by sv.viewed_at desc,sv.viewer_id
    limit least(greatest(coalesce(p_limit,50),1),100)
    offset greatest(coalesce(p_offset,0),0);
end;
$function$;
revoke all on function public.nexo_stories_get_viewers(uuid,integer,integer) from public,anon;
grant execute on function public.nexo_stories_get_viewers(uuid,integer,integer) to authenticated;
commit;