-- Forward privacy & correctness hardening for Global Search, Saved Items, and Post Meta RPCs.
begin;

-- 1. Harden nexo_saved_list_collections to count only currently visible saved items.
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
        (
            select pg_catalog.count(*)
            from public.saved_items s
            left join public.marketplace_listings ml
                on s.item_type = 'marketplace_listing' and ml.id = s.item_id
            left join public.profiles seller
                on seller.id = ml.seller_user_id
            where s.collection_id = c.id
              and s.owner_user_id = v_user_id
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
        ),
        c.created_at
    from public.saved_collections c
    where c.owner_user_id = v_user_id
    order by c.created_at desc, c.id desc;
end;
$function$;

-- 2. Harden nexo_saved_list_items to respect author_priv.allow_name_discovery.
create or replace function public.nexo_saved_list_items(
    p_item_type text default null,
    p_collection_id uuid default null,
    p_limit integer default 40,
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
    v_limit integer := greatest(1, least(coalesce(p_limit, 40), 100));
    v_offset integer := greatest(0, coalesce(p_offset, 0));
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
                case
                    when p.author_id = v_user_id or coalesce(author_priv.allow_name_discovery, false) then
                        coalesce(
                            nullif(pg_catalog.btrim(coalesce(author.first_name, '') || ' ' || coalesce(author.last_name, '')), ''),
                            'NEXO member'
                        )
                    else 'NEXO member'
                end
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
    left join public.profile_privacy author_priv on author_priv.user_id = author.id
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

-- 3. Batch saved-item lookup RPC so feed screens hydrate Save/Unsave labels in one round-trip.
create or replace function public.nexo_saved_get_saved_item_ids(
    p_item_type text,
    p_item_ids uuid[]
)
returns table (
    item_id uuid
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
    if p_item_type not in ('post', 'reel', 'marketplace_listing') then
        raise exception 'Invalid item type' using errcode = '22023';
    end if;
    if p_item_ids is null or coalesce(pg_catalog.cardinality(p_item_ids), 0) = 0 then
        return;
    end if;
    if pg_catalog.cardinality(p_item_ids) > 100 then
        raise exception 'Maximum 100 item IDs allowed per lookup' using errcode = '22023';
    end if;

    return query
    select s.item_id
    from public.saved_items s
    where s.owner_user_id = v_user_id
      and s.item_type = p_item_type
      and s.item_id = any(p_item_ids);
end;
$function$;

-- 4. Harden nexo_global_search: gate pr.city behind profile lock/visibility, filter channel type & blocked admins/creators, and balance 'all' results per domain.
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
    v_per_domain_cap integer;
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

    v_per_domain_cap := case
        when v_scope = 'all' then greatest(3, pg_catalog.ceil(v_limit::numeric / 4.0)::integer)
        else v_limit
    end;

    v_escaped := pg_catalog.replace(
        pg_catalog.replace(
            pg_catalog.replace(v_clean, '\', '\\'),
            '%', '\%'
        ),
        '_', '\_'
    );
    v_pattern := '%' || v_escaped || '%';

    return query
    with people_matches as (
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
                when (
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
                then coalesce(nullif(pg_catalog.btrim(pr.city), ''), 'NEXO member')
                else 'NEXO member'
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
        order by pr.joined_at desc
        limit v_per_domain_cap
    ),
    post_matches as (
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
        order by p.created_at desc
        limit v_per_domain_cap
    ),
    marketplace_matches as (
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
        order by ml.created_at desc
        limit v_per_domain_cap
    ),
    channel_matches as (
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
          and c.conversation_type = 'channel'
          and not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = v_viewer_id and b.blocked_id = bcs.created_by)
                 or (b.blocker_id = bcs.created_by and b.blocked_id = v_viewer_id)
          )
          and not exists (
              select 1
              from public.conversation_members publisher
              join public.user_blocks ub
                on (ub.blocker_id = v_viewer_id and ub.blocked_id = publisher.user_id)
                or (ub.blocker_id = publisher.user_id and ub.blocked_id = v_viewer_id)
              where publisher.conversation_id = c.id
                and publisher.left_at is null
                and publisher.member_role = 'admin'
          )
          and (
              coalesce(c.title, '') ilike v_pattern escape '\'
              or coalesce(c.description, '') ilike v_pattern escape '\'
          )
        order by c.created_at desc
        limit v_per_domain_cap
    ),
    combined as (
        select * from people_matches
        union all
        select * from post_matches
        union all
        select * from marketplace_matches
        union all
        select * from channel_matches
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

-- 5. Bound p_post_ids cardinality in nexo_posts_get_meta to 100 entries.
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
      and coalesce(pg_catalog.cardinality(p_post_ids), 0) between 1 and 100
      and p.id = any(p_post_ids)
      and (p.feeling_activity is not null or p.location_name is not null)
      and public.nexo_posts_can_view_post(p.id);
$function$;

-- 6. Clean up any legacy duplicate message-expiry cron job names if present.
do $cron_cleanup$
declare
    v_job record;
begin
    if exists (select 1 from pg_extension where extname = 'pg_cron') then
        for v_job in
            select jobid from cron.job
            where jobname in (
                'nexo-message-expiry-worker',
                'nexo-message-expiry-cleanup-every-five-minutes'
            )
        loop
            perform cron.unschedule(v_job.jobid);
        end loop;
    end if;
end;
$cron_cleanup$;

revoke all on function public.nexo_saved_get_saved_item_ids(text,uuid[]) from public, anon;
grant execute on function public.nexo_saved_get_saved_item_ids(text,uuid[]) to authenticated;

commit;
