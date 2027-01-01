-- Facebook & Messenger parity Phase 1-2 backend foundation:
-- 1. Covering FK indexes for post_custom_audience, story_custom_audience, post_tags.
-- 2. Unified Saved / Bookmarks Collections (Posts, Reels, Marketplace listings).
-- 3. Unified Cross-Domain Global Search RPC (People, Posts, Marketplace, Channels).
-- 4. Post Feeling/Activity and Location Check-in metadata columns + RPCs.

begin;

-- 1. Covering FK indexes flagged by Supabase Performance Advisor
create index if not exists post_custom_audience_owner_user_id_idx
    on public.post_custom_audience(owner_user_id);
create index if not exists story_custom_audience_owner_user_id_idx
    on public.story_custom_audience(owner_user_id);
create index if not exists post_tags_tagger_user_id_idx
    on public.post_tags(tagger_user_id);

-- 2. Unified Saved / Bookmarks Collections
create table if not exists public.saved_collections (
    id uuid primary key default gen_random_uuid(),
    owner_user_id uuid not null references public.profiles(id) on delete cascade,
    name text not null check (pg_catalog.char_length(pg_catalog.btrim(name)) between 1 and 60),
    created_at timestamptz not null default pg_catalog.now(),
    constraint saved_collections_owner_name_unique unique (owner_user_id, name)
);

create index if not exists saved_collections_owner_created_idx
    on public.saved_collections(owner_user_id, created_at desc);

alter table public.saved_collections enable row level security;
revoke all on table public.saved_collections from public, anon, authenticated;

create table if not exists public.saved_items (
    id uuid primary key default gen_random_uuid(),
    owner_user_id uuid not null references public.profiles(id) on delete cascade,
    item_type text not null check (item_type in ('post', 'reel', 'marketplace_listing')),
    item_id uuid not null,
    collection_id uuid references public.saved_collections(id) on delete set null,
    created_at timestamptz not null default pg_catalog.now(),
    constraint saved_items_owner_type_item_unique unique (owner_user_id, item_type, item_id)
);

create index if not exists saved_items_owner_created_idx
    on public.saved_items(owner_user_id, created_at desc);
create index if not exists saved_items_collection_idx
    on public.saved_items(collection_id);

alter table public.saved_items enable row level security;
revoke all on table public.saved_items from public, anon, authenticated;

create or replace function public.nexo_saved_create_collection(p_name text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_clean_name text := pg_catalog.btrim(coalesce(p_name, ''));
    v_collection_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if pg_catalog.char_length(v_clean_name) not between 1 and 60 then
        raise exception 'Collection name must be between 1 and 60 characters' using errcode = '22023';
    end if;

    insert into public.saved_collections(owner_user_id, name)
    values (v_user_id, v_clean_name)
    on conflict (owner_user_id, name) do update
        set name = excluded.name
    returning id into v_collection_id;

    return v_collection_id;
end;
$function$;

create or replace function public.nexo_saved_list_collections()
returns table (
    id uuid,
    name text,
    item_count bigint,
    created_at timestamptz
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
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    return query
    select
        c.id,
        c.name,
        (select pg_catalog.count(*) from public.saved_items s where s.collection_id = c.id and s.owner_user_id = v_user_id),
        c.created_at
    from public.saved_collections c
    where c.owner_user_id = v_user_id
    order by c.created_at desc, c.id desc;
end;
$function$;

create or replace function public.nexo_saved_delete_collection(p_collection_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    delete from public.saved_collections c
    where c.id = p_collection_id
      and c.owner_user_id = v_user_id;

    return found;
end;
$function$;

create or replace function public.nexo_saved_toggle_item(
    p_item_type text,
    p_item_id uuid,
    p_collection_id uuid default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_existing_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if p_item_type is null or p_item_type not in ('post', 'reel', 'marketplace_listing') or p_item_id is null then
        raise exception 'Invalid saved item' using errcode = '22023';
    end if;

    if p_collection_id is not null and not exists (
        select 1 from public.saved_collections c
        where c.id = p_collection_id and c.owner_user_id = v_user_id
    ) then
        raise exception 'Collection not found' using errcode = '42501';
    end if;

    select s.id into v_existing_id
    from public.saved_items s
    where s.owner_user_id = v_user_id
      and s.item_type = p_item_type
      and s.item_id = p_item_id;

    if v_existing_id is not null then
        delete from public.saved_items where id = v_existing_id;
        return false;
    end if;

    if p_item_type in ('post', 'reel') then
        if not public.nexo_posts_can_view_post(p_item_id) then
            raise exception 'Content unavailable' using errcode = '42501';
        end if;
    elsif p_item_type = 'marketplace_listing' then
        if not exists (
            select 1
            from public.marketplace_listings ml
            join public.profiles seller on seller.id = ml.seller_user_id
            where ml.id = p_item_id
              and ml.status = 'active'
              and seller.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = ml.seller_user_id)
                     or (b.blocker_id = ml.seller_user_id and b.blocked_id = v_user_id)
              )
        ) then
            raise exception 'Listing unavailable' using errcode = '42501';
        end if;
    end if;

    insert into public.saved_items(owner_user_id, item_type, item_id, collection_id)
    values (v_user_id, p_item_type, p_item_id, p_collection_id);

    return true;
end;
$function$;

create or replace function public.nexo_saved_list_items(
    p_item_type text default null,
    p_collection_id uuid default null,
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    saved_id uuid,
    item_type text,
    item_id uuid,
    collection_id uuid,
    collection_name text,
    title text,
    subtitle text,
    preview_text text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 100));
    v_offset integer := greatest(0, least(coalesce(p_offset, 0), 10000));
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if p_item_type is not null and p_item_type not in ('post', 'reel', 'marketplace_listing') then
        raise exception 'Invalid item filter' using errcode = '22023';
    end if;

    return query
    select
        s.id as saved_id,
        s.item_type,
        s.item_id,
        s.collection_id,
        c.name as collection_name,
        case
            when s.item_type in ('post', 'reel') then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(author.first_name, '') || ' ' || coalesce(author.last_name, '')), ''),
                    'NEXO member'
                )
            when s.item_type = 'marketplace_listing' then
                coalesce(ml.title, 'Marketplace listing')
            else 'Saved item'
        end as title,
        case
            when s.item_type = 'reel' then 'Reel'
            when s.item_type = 'post' then 'Post'
            when s.item_type = 'marketplace_listing' then
                coalesce(ml.currency || ' ' || ml.price::text, 'Marketplace')
            else ''
        end as subtitle,
        case
            when s.item_type in ('post', 'reel') then coalesce(pg_catalog.left(p.content, 200), '')
            when s.item_type = 'marketplace_listing' then coalesce(pg_catalog.left(ml.description, 200), '')
            else ''
        end as preview_text,
        s.created_at
    from public.saved_items s
    left join public.saved_collections c on c.id = s.collection_id and c.owner_user_id = v_user_id
    left join public.posts p on s.item_type in ('post', 'reel') and p.id = s.item_id
    left join public.profiles author on author.id = p.author_id
    left join public.marketplace_listings ml on s.item_type = 'marketplace_listing' and ml.id = s.item_id
    left join public.profiles seller on seller.id = ml.seller_user_id
    where s.owner_user_id = v_user_id
      and (p_item_type is null or s.item_type = p_item_type)
      and (p_collection_id is null or s.collection_id = p_collection_id)
      and (
          (s.item_type in ('post', 'reel') and public.nexo_posts_can_view_post(s.item_id))
          or (
              s.item_type = 'marketplace_listing'
              and ml.id is not null
              and ml.status = 'active'
              and seller.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = ml.seller_user_id)
                     or (b.blocker_id = ml.seller_user_id and b.blocked_id = v_user_id)
              )
          )
      )
    order by s.created_at desc, s.id desc
    limit v_limit offset v_offset;
end;
$function$;

-- 3. Unified Cross-Domain Global Search RPC
create or replace function public.nexo_global_search(
    p_query text,
    p_scope text default 'all',
    p_limit integer default 20
)
returns table (
    result_type text,
    result_id uuid,
    title text,
    subtitle text,
    avatar_url text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_clean text := pg_catalog.btrim(coalesce(p_query, ''));
    v_escaped text;
    v_pattern text;
    v_scope text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_scope), ''), 'all'));
    v_limit integer := greatest(1, least(coalesce(p_limit, 20), 50));
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_viewer_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if v_scope not in ('all', 'people', 'posts', 'marketplace', 'channels') then
        raise exception 'Invalid search scope' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_clean) < 2 or pg_catalog.char_length(v_clean) > 120 then
        return;
    end if;

    v_escaped := pg_catalog.replace(
        pg_catalog.replace(
            pg_catalog.replace(v_clean, '\', '\\'),
            '%', '\%'
        ),
        '_', '\_'
    );
    v_pattern := '%' || v_escaped || '%';

    return query
    with combined as (
        -- People (strict discovery & block compliance)
        select
            'person'::text as result_type,
            pr.id as result_id,
            case
                when pr.id = v_viewer_id or coalesce(pp.allow_name_discovery, false)
                then nullif(pg_catalog.btrim(coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')), '')
                else null
            end as title,
            case
                when pr.id = v_viewer_id or coalesce(pp.allow_username_discovery, false)
                then '@' || pr.username::text
                else coalesce(pr.city, 'NEXO member')
            end as subtitle,
            case
                when pr.id = v_viewer_id
                     or (
                         not public.nexo_profile_lock_blocks_view(pr.id, v_viewer_id)
                         and (
                             coalesce(pp.profile_visibility, 'friends') = 'public'
                             or (
                                 coalesce(pp.profile_visibility, 'friends') = 'friends'
                                 and exists (
                                     select 1 from public.friendships f
                                     where (f.user_one_id = v_viewer_id and f.user_two_id = pr.id)
                                        or (f.user_two_id = v_viewer_id and f.user_one_id = pr.id)
                                 )
                             )
                         )
                     )
                then pr.profile_photo_url::text
                else null::text
            end as avatar_url,
            pr.joined_at as created_at,
            1 as sort_rank
        from public.profiles pr
        left join public.profile_privacy pp on pp.user_id = pr.id
        where v_scope in ('all', 'people')
          and pr.account_status = 'active'
          and not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = v_viewer_id and b.blocked_id = pr.id)
                 or (b.blocker_id = pr.id and b.blocked_id = v_viewer_id)
          )
          and (
              (
                  (pr.id = v_viewer_id or coalesce(pp.allow_name_discovery, false))
                  and (coalesce(pr.first_name, '') || ' ' || coalesce(pr.last_name, '')) ilike v_pattern escape '\'
              )
              or (
                  (pr.id = v_viewer_id or coalesce(pp.allow_username_discovery, false))
                  and pr.username ilike v_pattern escape '\'
              )
          )

        union all

        -- Visible Posts
        select
            'post'::text as result_type,
            p.id as result_id,
            case
                when p.author_id = v_viewer_id or coalesce(ap.allow_name_discovery, false)
                then coalesce(nullif(pg_catalog.btrim(coalesce(a.first_name, '') || ' ' || coalesce(a.last_name, '')), ''), 'NEXO member')
                else 'NEXO member'
            end as title,
            pg_catalog.left(coalesce(p.content, ''), 160) as subtitle,
            null::text as avatar_url,
            p.created_at as created_at,
            2 as sort_rank
        from public.posts p
        join public.profiles a on a.id = p.author_id
        left join public.profile_privacy ap on ap.user_id = a.id
        where v_scope in ('all', 'posts')
          and p.status = 'active'
          and p.deleted_at is null
          and p.content ilike v_pattern escape '\'
          and public.nexo_posts_can_view_post(p.id)

        union all

        -- Active Marketplace Listings
        select
            'marketplace'::text as result_type,
            ml.id as result_id,
            ml.title as title,
            coalesce(ml.currency || ' ' || ml.price::text, '') ||
                case when coalesce(ml.location_text, '') <> '' then ' · ' || ml.location_text else '' end as subtitle,
            null::text as avatar_url,
            ml.created_at as created_at,
            3 as sort_rank
        from public.marketplace_listings ml
        join public.profiles seller on seller.id = ml.seller_user_id
        where v_scope in ('all', 'marketplace')
          and ml.status = 'active'
          and seller.account_status = 'active'
          and not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = v_viewer_id and b.blocked_id = ml.seller_user_id)
                 or (b.blocker_id = ml.seller_user_id and b.blocked_id = v_viewer_id)
          )
          and (
              ml.title ilike v_pattern escape '\'
              or coalesce(ml.description, '') ilike v_pattern escape '\'
              or coalesce(ml.category, '') ilike v_pattern escape '\'
              or coalesce(ml.location_text, '') ilike v_pattern escape '\'
          )

        union all

        -- Public Broadcast Channels
        select
            'channel'::text as result_type,
            c.id as result_id,
            coalesce(c.title, 'NEXO Channel') as title,
            coalesce(pg_catalog.left(c.description, 140), 'Public channel') as subtitle,
            null::text as avatar_url,
            c.created_at as created_at,
            4 as sort_rank
        from public.broadcast_channel_settings bcs
        join public.conversations c on c.id = bcs.conversation_id
        where v_scope in ('all', 'channels')
          and bcs.is_public = true
          and (
              coalesce(c.title, '') ilike v_pattern escape '\'
              or coalesce(c.description, '') ilike v_pattern escape '\'
          )
    )
    select
        combined.result_type,
        combined.result_id,
        coalesce(combined.title, 'NEXO member') as title,
        coalesce(combined.subtitle, '') as subtitle,
        combined.avatar_url,
        combined.created_at
    from combined
    order by combined.sort_rank asc, combined.created_at desc
    limit v_limit;
end;
$function$;

-- 4. Post Feeling/Activity and Check-in Location Metadata
alter table public.posts
    add column if not exists feeling_activity text
        check (feeling_activity is null or pg_catalog.char_length(pg_catalog.btrim(feeling_activity)) between 1 and 80),
    add column if not exists location_name text
        check (location_name is null or pg_catalog.char_length(pg_catalog.btrim(location_name)) between 1 and 120);

create or replace function public.nexo_posts_set_meta(
    p_post_id uuid,
    p_feeling_activity text default null,
    p_location_name text default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_feeling text := nullif(pg_catalog.btrim(coalesce(p_feeling_activity, '')), '');
    v_location text := nullif(pg_catalog.btrim(coalesce(p_location_name, '')), '');
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if v_feeling is not null and pg_catalog.char_length(v_feeling) > 80 then
        raise exception 'Feeling/activity must be 80 characters or fewer' using errcode = '22023';
    end if;
    if v_location is not null and pg_catalog.char_length(v_location) > 120 then
        raise exception 'Location must be 120 characters or fewer' using errcode = '22023';
    end if;

    update public.posts p
       set feeling_activity = v_feeling,
           location_name = v_location,
           updated_at = pg_catalog.now()
     where p.id = p_post_id
       and p.author_id = v_user_id
       and p.status in ('draft', 'active')
       and p.deleted_at is null;

    return found;
end;
$function$;

create or replace function public.nexo_posts_get_meta(p_post_ids uuid[])
returns table (
    post_id uuid,
    feeling_activity text,
    location_name text
)
language sql
stable
security definer
set search_path = ''
as $function$
    select
        p.id as post_id,
        p.feeling_activity,
        p.location_name
    from public.posts p
    where p_post_ids is not null
      and p.id = any(p_post_ids)
      and (p.feeling_activity is not null or p.location_name is not null)
      and public.nexo_posts_can_view_post(p.id);
$function$;

revoke all on function public.nexo_saved_create_collection(text) from public, anon;
revoke all on function public.nexo_saved_list_collections() from public, anon;
revoke all on function public.nexo_saved_delete_collection(uuid) from public, anon;
revoke all on function public.nexo_saved_toggle_item(text,uuid,uuid) from public, anon;
revoke all on function public.nexo_saved_list_items(text,uuid,integer,integer) from public, anon;
revoke all on function public.nexo_global_search(text,text,integer) from public, anon;
revoke all on function public.nexo_posts_set_meta(uuid,text,text) from public, anon;
revoke all on function public.nexo_posts_get_meta(uuid[]) from public, anon;

grant execute on function public.nexo_saved_create_collection(text) to authenticated;
grant execute on function public.nexo_saved_list_collections() to authenticated;
grant execute on function public.nexo_saved_delete_collection(uuid) to authenticated;
grant execute on function public.nexo_saved_toggle_item(text,uuid,uuid) to authenticated;
grant execute on function public.nexo_saved_list_items(text,uuid,integer,integer) to authenticated;
grant execute on function public.nexo_global_search(text,text,integer) to authenticated;
grant execute on function public.nexo_posts_set_meta(uuid,text,text) to authenticated;
grant execute on function public.nexo_posts_get_meta(uuid[]) to authenticated;

commit;
