-- Share original posts into NEXO Stories by reference, never by copying content.
begin;

alter table public.stories
    add column if not exists shared_post_id uuid
    references public.posts(id) on delete cascade;

alter table public.stories
    drop constraint if exists stories_story_type_check;
alter table public.stories
    add constraint stories_story_type_check
    check (story_type in ('text','image','video','post_share'));

alter table public.stories
    drop constraint if exists stories_media_shape;
alter table public.stories
    add constraint stories_media_shape
    check (
        (
            story_type = 'text'
            and shared_post_id is null
            and media_path is null
            and mime_type is null
            and pg_catalog.btrim(caption) <> ''
        )
        or (
            story_type = 'image'
            and shared_post_id is null
            and media_path is not null
            and mime_type in ('image/jpeg','image/png','image/webp')
        )
        or (
            story_type = 'video'
            and shared_post_id is null
            and media_path is not null
            and mime_type = 'video/mp4'
        )
        or (
            story_type = 'post_share'
            and shared_post_id is not null
            and media_path is null
            and mime_type is null
        )
    );

create index if not exists stories_shared_post_id_idx
    on public.stories(shared_post_id)
    where shared_post_id is not null;

create or replace function public.nexo_stories_can_view(
    p_story_id uuid,
    p_viewer_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select
        p_viewer_id is not null
        and p_viewer_id = auth.uid()
        and exists (
            select 1
            from public.stories s
            join public.profiles owner_profile on owner_profile.id = s.user_id
            join public.profiles viewer_profile on viewer_profile.id = p_viewer_id
            where s.id = p_story_id
              and s.deleted_at is null
              and s.expires_at > pg_catalog.now()
              and owner_profile.account_status = 'active'
              and viewer_profile.account_status = 'active'
              and (
                  s.user_id = p_viewer_id
                  or (
                      not exists (
                          select 1 from public.user_blocks b
                          where (b.blocker_id = s.user_id and b.blocked_id = p_viewer_id)
                             or (b.blocker_id = p_viewer_id and b.blocked_id = s.user_id)
                      )
                      and case s.visibility
                          when 'public' then true
                          when 'friends' then exists (
                              select 1 from public.friendships f
                              where (f.user_one_id = s.user_id and f.user_two_id = p_viewer_id)
                                 or (f.user_one_id = p_viewer_id and f.user_two_id = s.user_id)
                          )
                          when 'followers' then exists (
                              select 1 from public.user_follows uf
                              where uf.follower_id = p_viewer_id
                                and uf.following_id = s.user_id
                          )
                          else false
                      end
                  )
              )
              and (
                  s.shared_post_id is null
                  or public.nexo_posts_can_view_post(s.shared_post_id)
              )
        );
$function$;

create or replace function public.nexo_stories_create_post_share(
    p_post_id uuid,
    p_caption text default '',
    p_visibility text default 'friends'
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_story_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if p_post_id is null
       or p_visibility is null
       or p_visibility not in ('public','friends','followers')
       or pg_catalog.char_length(coalesce(p_caption,'')) > 1000 then
        raise exception 'Invalid story share information' using errcode = '22023';
    end if;

    -- This uses the caller's live post audience, profile-lock and block rules.
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Original post is unavailable' using errcode = '42501';
    end if;

    insert into public.stories(
        user_id, story_type, caption, media_path, mime_type,
        visibility, shared_post_id
    )
    values (
        v_user_id, 'post_share', coalesce(p_caption,''), null, null,
        p_visibility, p_post_id
    )
    returning id into v_story_id;

    return v_story_id;
end;
$function$;

drop function if exists public.nexo_stories_feed(integer,integer);

create function public.nexo_stories_feed(
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    story_id uuid,
    user_id uuid,
    first_name text,
    last_name text,
    username text,
    story_type text,
    caption text,
    media_path text,
    mime_type text,
    visibility text,
    created_at timestamptz,
    expires_at timestamptz,
    viewed_by_me boolean,
    view_count bigint,
    shared_post_id uuid,
    shared_post_author_name text,
    shared_post_content text,
    shared_post_created_at timestamptz,
    shared_post_visibility text
)
language sql
stable
security definer
set search_path = ''
as $function$
    select
        s.id,
        s.user_id,
        p.first_name::text,
        p.last_name::text,
        p.username::text,
        s.story_type,
        s.caption,
        s.media_path,
        s.mime_type,
        s.visibility,
        s.created_at,
        s.expires_at,
        exists (
            select 1 from public.story_views sv
            where sv.story_id = s.id and sv.viewer_id = auth.uid()
        ),
        case when s.user_id = auth.uid() then
            (select pg_catalog.count(*) from public.story_views sv where sv.story_id = s.id)
        else 0::bigint end,
        sp.id,
        case when sp.id is null then null::text
             else coalesce(
                 nullif(pg_catalog.btrim(coalesce(spp.first_name,'') || ' ' || coalesce(spp.last_name,'')), ''),
                 spp.username::text,
                 'NEXO member'
             )
        end,
        sp.content::text,
        sp.created_at,
        sp.visibility::text
    from public.stories s
    join public.profiles p on p.id = s.user_id
    left join public.posts sp on sp.id = s.shared_post_id
    left join public.profiles spp on spp.id = sp.author_id
    where public.nexo_stories_can_view(s.id, auth.uid())
    order by s.created_at desc, s.id desc
    limit least(greatest(coalesce(p_limit, 50), 1), 100)
    offset greatest(coalesce(p_offset, 0), 0);
$function$;

revoke all on function public.nexo_stories_create_post_share(uuid,text,text)
    from public, anon;
grant execute on function public.nexo_stories_create_post_share(uuid,text,text)
    to authenticated;

revoke all on function public.nexo_stories_feed(integer,integer)
    from public, anon;
grant execute on function public.nexo_stories_feed(integer,integer)
    to authenticated;

commit;
