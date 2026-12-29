begin;

-- Content-specific allowlists extend the existing audience model. The owner,
-- friendship, account-status and reciprocal-block rules remain authoritative.
create table if not exists public.post_custom_audience (
    post_id uuid not null references public.posts(id) on delete cascade,
    owner_user_id uuid not null references auth.users(id) on delete cascade,
    viewer_user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default pg_catalog.now(),
    primary key (post_id, viewer_user_id),
    constraint post_custom_audience_not_owner check (owner_user_id <> viewer_user_id)
);
create index if not exists post_custom_audience_viewer_idx
    on public.post_custom_audience(viewer_user_id, post_id);
alter table public.post_custom_audience enable row level security;
revoke all on public.post_custom_audience from public, anon, authenticated;

create table if not exists public.story_custom_audience (
    story_id uuid not null references public.stories(id) on delete cascade,
    owner_user_id uuid not null references auth.users(id) on delete cascade,
    viewer_user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default pg_catalog.now(),
    primary key (story_id, viewer_user_id),
    constraint story_custom_audience_not_owner check (owner_user_id <> viewer_user_id)
);
create index if not exists story_custom_audience_viewer_idx
    on public.story_custom_audience(viewer_user_id, story_id);
alter table public.story_custom_audience enable row level security;
revoke all on public.story_custom_audience from public, anon, authenticated;

alter table public.posts drop constraint if exists posts_visibility_check;
alter table public.posts add constraint posts_visibility_check
    check (visibility = any (array['public','friends','followers','only_me','custom']));

alter table public.stories drop constraint if exists stories_visibility_check;
alter table public.stories add constraint stories_visibility_check
    check (visibility = any (array['public','friends','followers','only_me','custom']));

-- Persist the user's default composer choices in the existing profile privacy row.
alter table public.profile_privacy
    add column if not exists default_post_visibility text not null default 'friends'
        check (default_post_visibility in ('public','friends','followers','only_me'));
alter table public.profile_privacy
    add column if not exists default_story_visibility text not null default 'friends'
        check (default_story_visibility in ('public','friends','followers','only_me'));

create or replace function public.nexo_posts_can_view_post(p_post_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select exists (
        select 1
        from public.posts p
        join public.profiles author_profile on author_profile.id = p.author_id
        where p.id = p_post_id
          and p.status = 'active'
          and p.deleted_at is null
          and author_profile.account_status = 'active'
          and auth.uid() is not null
          and not public.nexo_profile_lock_blocks_view(p.author_id, auth.uid())
          and (
              p.author_id = auth.uid()
              or (
                  not exists (
                      select 1 from public.user_blocks b
                      where (b.blocker_id = auth.uid() and b.blocked_id = p.author_id)
                         or (b.blocker_id = p.author_id and b.blocked_id = auth.uid())
                  )
                  and (
                      p.visibility = 'public'
                      or (
                          p.visibility = 'friends'
                          and exists (
                              select 1 from public.friendships f
                              where (f.user_one_id = auth.uid() and f.user_two_id = p.author_id)
                                 or (f.user_two_id = auth.uid() and f.user_one_id = p.author_id)
                          )
                      )
                      or (
                          p.visibility = 'followers'
                          and exists (
                              select 1 from public.user_follows uf
                              where uf.follower_id = auth.uid()
                                and uf.following_id = p.author_id
                          )
                      )
                      or (
                          p.visibility = 'custom'
                          and exists (
                              select 1
                              from public.post_custom_audience a
                              join public.friendships f
                                on (f.user_one_id = p.author_id and f.user_two_id = a.viewer_user_id)
                                or (f.user_two_id = p.author_id and f.user_one_id = a.viewer_user_id)
                              where a.post_id = p.id
                                and a.owner_user_id = p.author_id
                                and a.viewer_user_id = auth.uid()
                          )
                      )
                  )
              )
          )
          and (p.shared_post_id is null or public.nexo_posts_can_view_post(p.shared_post_id))
    );
$function$;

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
              and not public.nexo_profile_lock_blocks_view(s.user_id, p_viewer_id)
              and (
                  s.user_id = p_viewer_id
                  or (
                      not exists (
                          select 1 from public.user_blocks b
                          where (b.blocker_id = s.user_id and b.blocked_id = p_viewer_id)
                             or (b.blocker_id = p_viewer_id and b.blocked_id = s.user_id)
                      )
                      and (
                          s.visibility = 'public'
                          or (
                              s.visibility = 'friends'
                              and exists (
                                  select 1 from public.friendships f
                                  where (f.user_one_id = s.user_id and f.user_two_id = p_viewer_id)
                                     or (f.user_one_id = p_viewer_id and f.user_two_id = s.user_id)
                              )
                          )
                          or (
                              s.visibility = 'followers'
                              and exists (
                                  select 1 from public.user_follows uf
                                  where uf.follower_id = p_viewer_id
                                    and uf.following_id = s.user_id
                              )
                          )
                          or (
                              s.visibility = 'custom'
                              and exists (
                                  select 1
                                  from public.story_custom_audience a
                                  join public.friendships f
                                    on (f.user_one_id = s.user_id and f.user_two_id = a.viewer_user_id)
                                    or (f.user_two_id = s.user_id and f.user_one_id = a.viewer_user_id)
                                  where a.story_id = s.id
                                    and a.owner_user_id = s.user_id
                                    and a.viewer_user_id = p_viewer_id
                              )
                          )
                      )
                  )
              )
              and (
                  s.shared_post_id is null
                  or public.nexo_posts_can_view_post(s.shared_post_id)
              )
        );
$function$;

-- Validate custom audience IDs against the live friend/block graph at write time.
create or replace function public.nexo_posts_set_custom_audience(
    p_post_id uuid,
    p_viewer_user_ids uuid[]
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_owner uuid := auth.uid();
    v_count integer;
begin
    if v_owner is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_viewer_user_ids is null
       or pg_catalog.cardinality(p_viewer_user_ids) not between 1 and 500
       or (select pg_catalog.count(distinct x) from pg_catalog.unnest(p_viewer_user_ids) x) <> pg_catalog.cardinality(p_viewer_user_ids)
       or exists (select 1 from pg_catalog.unnest(p_viewer_user_ids) x where x is null or x = v_owner) then
        raise exception 'Choose between 1 and 500 unique friends for the custom audience' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles pr
        where pr.id = v_owner and pr.account_status = 'active'
    ) then
        raise exception 'Active account required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.posts p
        where p.id = p_post_id and p.author_id = v_owner
          and p.status in ('draft','active') and p.deleted_at is null
    ) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;
    if exists (
        select 1
        from pg_catalog.unnest(p_viewer_user_ids) x
        where not exists (
            select 1 from public.profiles pr
            where pr.id = x and pr.account_status = 'active'
        )
        or not exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_owner and f.user_two_id = x)
               or (f.user_two_id = v_owner and f.user_one_id = x)
        )
        or exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_owner and b.blocked_id = x)
               or (b.blocker_id = x and b.blocked_id = v_owner)
        )
    ) then
        raise exception 'Custom audiences can contain only active, unblocked friends' using errcode = '22023';
    end if;

    update public.posts set visibility = 'custom', updated_at = pg_catalog.now()
    where id = p_post_id and author_id = v_owner;
    delete from public.post_custom_audience where post_id = p_post_id;
    insert into public.post_custom_audience(post_id, owner_user_id, viewer_user_id)
    select p_post_id, v_owner, x from pg_catalog.unnest(p_viewer_user_ids) x;
    get diagnostics v_count = row_count;
    return v_count = pg_catalog.cardinality(p_viewer_user_ids);
end;
$function$;

create or replace function public.nexo_posts_update(
    p_post_id uuid,
    p_content text,
    p_visibility text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_content text := pg_catalog.btrim(coalesce(p_content, ''));
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if pg_catalog.char_length(v_content) > 5000 then
        raise exception 'Post text can contain up to 5,000 characters' using errcode = '22023';
    end if;
    if p_visibility not in ('public','friends','followers','only_me') then
        raise exception 'Invalid post visibility' using errcode = '22023';
    end if;
    update public.posts p
    set content = v_content, visibility = p_visibility, updated_at = pg_catalog.now()
    where p.id = p_post_id
      and p.author_id = v_user_id
      and p.status = 'active'
      and p.deleted_at is null
      and (
          pg_catalog.char_length(v_content) > 0
          or exists (select 1 from public.post_attachments a where a.post_id = p.id)
      );
    if not found then
        return false;
    end if;
    delete from public.post_custom_audience where post_id = p_post_id;
    return true;
end;
$function$;

create or replace function public.nexo_posts_create_custom(
    p_content text,
    p_viewer_user_ids uuid[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_post_id uuid;
begin
    if p_content is null or pg_catalog.char_length(pg_catalog.btrim(p_content)) not between 1 and 5000 then
        raise exception 'Post text must be between 1 and 5,000 characters' using errcode = '22023';
    end if;
    v_post_id := public.nexo_posts_create(p_content, 'only_me');
    perform public.nexo_posts_set_custom_audience(v_post_id, p_viewer_user_ids);
    return v_post_id;
end;
$function$;

create or replace function public.nexo_posts_update_custom(
    p_post_id uuid,
    p_content text,
    p_viewer_user_ids uuid[]
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if not public.nexo_posts_update(p_post_id, p_content, 'only_me') then
        return false;
    end if;
    return public.nexo_posts_set_custom_audience(p_post_id, p_viewer_user_ids);
end;
$function$;

create or replace function public.nexo_posts_create_with_background_custom(
    p_content text,
    p_background_style text,
    p_viewer_user_ids uuid[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_post_id uuid;
begin
    if p_content is null or pg_catalog.char_length(pg_catalog.btrim(p_content)) not between 1 and 280 then
        raise exception 'Background posts must contain between 1 and 280 characters' using errcode = '22023';
    end if;
    if p_background_style is null or p_background_style not in ('sunset','ocean','violet','mint','rose','midnight') then
        raise exception 'Choose a valid post background' using errcode = '22023';
    end if;
    v_post_id := public.nexo_posts_create_custom(p_content, p_viewer_user_ids);
    insert into public.post_background_styles(post_id, background_style)
    values (v_post_id, p_background_style);
    return v_post_id;
end;
$function$;

create or replace function public.nexo_posts_publish_draft(p_post_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
    update public.posts p
    set status = 'active', updated_at = pg_catalog.now()
    where p.id = p_post_id
      and p.author_id = auth.uid()
      and p.status = 'draft'
      and p.deleted_at is null
      and (p.visibility <> 'custom' or exists (
          select 1 from public.post_custom_audience a
          where a.post_id = p.id and a.owner_user_id = p.author_id
      ))
      and (
          pg_catalog.char_length(pg_catalog.btrim(p.content)) > 0
          or exists (select 1 from public.post_attachments a where a.post_id = p.id)
      );
    return found;
end;
$function$;

-- Keep old authenticated RPC signatures but route their visibility checks
-- through the one shared policy predicate.
create or replace function public.nexo_posts_get_feed(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table(
    post_id uuid, author_id uuid, author_name text, username text,
    profile_photo_url text, content text, visibility text,
    created_at timestamptz, reaction_count bigint, comment_count bigint,
    viewer_reaction text
)
language sql
stable
security definer
set search_path = ''
as $function$
    select p.id, p.author_id,
        pg_catalog.btrim(coalesce(pr.first_name,'') || ' ' || coalesce(pr.last_name,'')),
        pr.username::text, pr.profile_photo_url, p.content, p.visibility, p.created_at,
        (select pg_catalog.count(*) from public.post_reactions r where r.post_id = p.id),
        (select pg_catalog.count(*) from public.post_comments c where c.post_id = p.id and c.status = 'active'),
        (select r.reaction from public.post_reactions r where r.post_id = p.id and r.user_id = auth.uid())
    from public.posts p
    join public.profiles pr on pr.id = p.author_id
    where auth.uid() is not null
      and public.nexo_posts_can_view_post(p.id)
    order by p.created_at desc, p.id desc
    limit greatest(1, least(coalesce(p_limit, 30), 50))
    offset greatest(coalesce(p_offset, 0), 0);
$function$;

create or replace function public.nexo_posts_add_comment(p_post_id uuid, p_body text)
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
    if p_body is null or pg_catalog.char_length(pg_catalog.btrim(p_body)) not between 1 and 2000 then
        raise exception 'Comment must be between 1 and 2,000 characters' using errcode = '22023';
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
    if p_reaction is null or p_reaction not in ('like','love','care','haha','wow','sad','angry') then
        raise exception 'Invalid reaction' using errcode = '22023';
    end if;
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;
    select r.reaction into v_existing
    from public.post_reactions r
    where r.post_id = p_post_id and r.user_id = v_user_id;
    if v_existing is null then
        insert into public.post_reactions(post_id, user_id, reaction)
        values (p_post_id, v_user_id, p_reaction);
        reacted := true;
    elsif v_existing = p_reaction then
        delete from public.post_reactions
        where post_id = p_post_id and user_id = v_user_id;
        reacted := false;
    else
        update public.post_reactions
        set reaction = p_reaction
        where post_id = p_post_id and user_id = v_user_id;
        reacted := true;
    end if;
    select pg_catalog.count(*) into reaction_count
    from public.post_reactions where post_id = p_post_id;
    return next;
end;
$function$;

-- Story creation wrappers keep legacy APIs compatible while making the custom
-- audience assignment atomic with the visibility change.
create or replace function public.nexo_stories_create_with_custom_audience(
    p_story_type text,
    p_caption text,
    p_media_path text,
    p_mime_type text,
    p_viewer_user_ids uuid[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_owner uuid := auth.uid();
    v_story_id uuid;
begin
    if v_owner is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_viewer_user_ids is null
       or pg_catalog.cardinality(p_viewer_user_ids) not between 1 and 500
       or (select pg_catalog.count(distinct x) from pg_catalog.unnest(p_viewer_user_ids) x) <> pg_catalog.cardinality(p_viewer_user_ids)
       or exists (select 1 from pg_catalog.unnest(p_viewer_user_ids) x where x is null or x = v_owner) then
        raise exception 'Choose between 1 and 500 unique friends for the custom audience' using errcode = '22023';
    end if;
    if exists (
        select 1 from pg_catalog.unnest(p_viewer_user_ids) x
        where not exists (select 1 from public.profiles pr where pr.id = x and pr.account_status = 'active')
           or not exists (
               select 1 from public.friendships f
               where (f.user_one_id = v_owner and f.user_two_id = x)
                  or (f.user_two_id = v_owner and f.user_one_id = x)
           )
           or exists (
               select 1 from public.user_blocks b
               where (b.blocker_id = v_owner and b.blocked_id = x)
                  or (b.blocker_id = x and b.blocked_id = v_owner)
           )
    ) then
        raise exception 'Custom audiences can contain only active, unblocked friends' using errcode = '22023';
    end if;

    v_story_id := public.nexo_stories_create(
        p_story_type, p_caption, 'friends', p_media_path, p_mime_type
    );
    update public.stories set visibility = 'custom'
    where id = v_story_id and user_id = v_owner;
    insert into public.story_custom_audience(story_id, owner_user_id, viewer_user_id)
    select v_story_id, v_owner, x from pg_catalog.unnest(p_viewer_user_ids) x;
    return v_story_id;
end;
$function$;

create or replace function public.nexo_stories_create_post_share_custom(
    p_post_id uuid,
    p_caption text,
    p_viewer_user_ids uuid[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_owner uuid := auth.uid();
    v_story_id uuid;
begin
    if v_owner is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Original post is unavailable' using errcode = '42501';
    end if;
    if p_viewer_user_ids is null
       or pg_catalog.cardinality(p_viewer_user_ids) not between 1 and 500
       or (select pg_catalog.count(distinct x) from pg_catalog.unnest(p_viewer_user_ids) x) <> pg_catalog.cardinality(p_viewer_user_ids)
       or exists (select 1 from pg_catalog.unnest(p_viewer_user_ids) x where x is null or x = v_owner) then
        raise exception 'Choose between 1 and 500 unique friends for the custom audience' using errcode = '22023';
    end if;
    if exists (
        select 1 from pg_catalog.unnest(p_viewer_user_ids) x
        where not exists (select 1 from public.profiles pr where pr.id = x and pr.account_status = 'active')
           or not exists (
               select 1 from public.friendships f
               where (f.user_one_id = v_owner and f.user_two_id = x)
                  or (f.user_two_id = v_owner and f.user_one_id = x)
           )
           or exists (
               select 1 from public.user_blocks b
               where (b.blocker_id = v_owner and b.blocked_id = x)
                  or (b.blocker_id = x and b.blocked_id = v_owner)
           )
    ) then
        raise exception 'Custom audiences can contain only active, unblocked friends' using errcode = '22023';
    end if;

    v_story_id := public.nexo_stories_create_post_share(p_post_id, p_caption, 'friends');
    update public.stories set visibility = 'custom'
    where id = v_story_id and user_id = v_owner;
    insert into public.story_custom_audience(story_id, owner_user_id, viewer_user_id)
    select v_story_id, v_owner, x from pg_catalog.unnest(p_viewer_user_ids) x;
    return v_story_id;
end;
$function$;

-- Story 'only me' is a valid private audience; custom content is published
-- only through the atomic custom-audience wrappers above.
do $function$
declare
    v_def text;
begin
    v_def := pg_catalog.pg_get_functiondef('public.nexo_stories_create(text,text,text,text,text)'::regprocedure);
    v_def := pg_catalog.replace(v_def, 'p_visibility not in (''public'',''friends'',''followers'')', 'p_visibility not in (''public'',''friends'',''followers'',''only_me'')');
    if v_def = pg_catalog.pg_get_functiondef('public.nexo_stories_create(text,text,text,text,text)'::regprocedure) then
        raise exception 'Could not extend Story create audience validation';
    end if;
    execute v_def;

    v_def := pg_catalog.pg_get_functiondef('public.nexo_stories_create_post_share(uuid,text,text)'::regprocedure);
    v_def := pg_catalog.replace(v_def, 'p_visibility not in (''public'',''friends'',''followers'')', 'p_visibility not in (''public'',''friends'',''followers'',''only_me'')');
    if v_def = pg_catalog.pg_get_functiondef('public.nexo_stories_create_post_share(uuid,text,text)'::regprocedure) then
        raise exception 'Could not extend Story post-share audience validation';
    end if;
    execute v_def;
end;
$function$;

-- RPCs are explicit APIs; private audience membership tables are never exposed.
revoke all on function public.nexo_posts_set_custom_audience(uuid,uuid[]) from public, anon;
revoke all on function public.nexo_posts_create_custom(text,uuid[]) from public, anon;
revoke all on function public.nexo_posts_update_custom(uuid,text,uuid[]) from public, anon;
revoke all on function public.nexo_posts_create_with_background_custom(text,text,uuid[]) from public, anon;
revoke all on function public.nexo_stories_create_with_custom_audience(text,text,text,text,uuid[]) from public, anon;
revoke all on function public.nexo_stories_create_post_share_custom(uuid,text,uuid[]) from public, anon;
grant execute on function public.nexo_posts_set_custom_audience(uuid,uuid[]) to authenticated;
grant execute on function public.nexo_posts_create_custom(text,uuid[]) to authenticated;
grant execute on function public.nexo_posts_update_custom(uuid,text,uuid[]) to authenticated;
grant execute on function public.nexo_posts_create_with_background_custom(text,text,uuid[]) to authenticated;
grant execute on function public.nexo_stories_create_with_custom_audience(text,text,text,text,uuid[]) to authenticated;
grant execute on function public.nexo_stories_create_post_share_custom(uuid,text,uuid[]) to authenticated;

commit;
