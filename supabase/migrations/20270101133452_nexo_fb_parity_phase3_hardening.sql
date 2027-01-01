-- Forward hardening migration for Phase 3 Community Groups Feed, Events & RSVPs, and Pages.
-- Fixes post-author block/approval/active checks in comments/reactions/moderation,
-- adds advisory transaction locks for concurrent toggles and page creation quota,
-- filters aggregate counts by active non-blocked users, caps page search length,
-- and inlines event visibility in nexo_events_list.
begin;

-- Covering feed sort index matching nexo_group_feed_list_posts ORDER BY
create index if not exists community_group_posts_feed_order_idx
    on public.community_group_posts (
        conversation_id,
        approval_status,
        is_pinned desc,
        is_announcement desc,
        created_at desc,
        id desc
    );

-- 1. Harden nexo_group_feed_list_posts: filter reaction_count and comment_count by active/non-blocked users
create or replace function public.nexo_group_feed_list_posts(
    p_conversation_id uuid,
    p_status text default 'approved',
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    post_id uuid,
    conversation_id uuid,
    author_id uuid,
    author_name text,
    content text,
    is_pinned boolean,
    is_announcement boolean,
    approval_status text,
    reaction_count bigint,
    comment_count bigint,
    viewer_reaction text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_role text;
    v_status text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_status), ''), 'approved'));
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 50));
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
    if v_status not in ('approved', 'pending') then
        raise exception 'Invalid group post filter' using errcode = '22023';
    end if;

    select cm.member_role into v_role
    from public.conversation_members cm
    join public.conversations c on c.id = cm.conversation_id
    where cm.conversation_id = p_conversation_id
      and cm.user_id = v_user_id
      and cm.left_at is null
      and c.conversation_type = 'group';

    if v_role is null then
        raise exception 'Group membership required' using errcode = '42501';
    end if;

    return query
    select
        gp.id as post_id,
        gp.conversation_id,
        gp.author_id,
        case
            when gp.author_id = v_user_id or coalesce(ap.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(a.first_name, '') || ' ' || coalesce(a.last_name, '')), ''),
                    'NEXO member'
                )
            else 'NEXO member'
        end as author_name,
        gp.content,
        gp.is_pinned,
        gp.is_announcement,
        gp.approval_status,
        (
            select pg_catalog.count(*)
            from public.community_group_post_reactions r
            join public.profiles rp on rp.id = r.user_id
            where r.post_id = gp.id
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        ) as reaction_count,
        (
            select pg_catalog.count(*)
            from public.community_group_post_comments gc
            join public.profiles cp on cp.id = gc.author_id
            where gc.post_id = gp.id
              and gc.deleted_at is null
              and cp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = gc.author_id)
                     or (b.blocker_id = gc.author_id and b.blocked_id = v_user_id)
              )
        ) as comment_count,
        (
            select r.reaction
            from public.community_group_post_reactions r
            where r.post_id = gp.id and r.user_id = v_user_id
            limit 1
        ) as viewer_reaction,
        gp.created_at
    from public.community_group_posts gp
    join public.profiles a on a.id = gp.author_id
    left join public.profile_privacy ap on ap.user_id = a.id
    where gp.conversation_id = p_conversation_id
      and gp.deleted_at is null
      and a.account_status = 'active'
      and gp.approval_status = v_status
      and (
          v_status = 'approved'
          or v_role = 'admin'
          or gp.author_id = v_user_id
      )
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = v_user_id and b.blocked_id = gp.author_id)
             or (b.blocker_id = gp.author_id and b.blocked_id = v_user_id)
      )
    order by gp.is_pinned desc, gp.is_announcement desc, gp.created_at desc, gp.id desc
    limit v_limit offset v_offset;
end;
$function$;

-- 2. Harden nexo_group_feed_moderate_post: remove post-ID oracle, require approved for pin/unpin, clear pin on reject
create or replace function public.nexo_group_feed_moderate_post(
    p_post_id uuid,
    p_action text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_action text := pg_catalog.lower(pg_catalog.btrim(coalesce(p_action, '')));
    v_conv_id uuid;
    v_author_id uuid;
    v_approval_status text;
    v_role text;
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
    if v_action not in ('approve', 'reject', 'pin', 'unpin', 'delete') then
        raise exception 'Invalid moderation action' using errcode = '22023';
    end if;

    select gp.conversation_id, gp.author_id, gp.approval_status, cm.member_role
      into v_conv_id, v_author_id, v_approval_status, v_role
      from public.community_group_posts gp
      join public.conversations c on c.id = gp.conversation_id and c.conversation_type = 'group'
      join public.conversation_members cm
        on cm.conversation_id = gp.conversation_id
       and cm.user_id = v_user_id
       and cm.left_at is null
     where gp.id = p_post_id
       and gp.deleted_at is null;

    if v_conv_id is null or v_role is null then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    if v_action = 'delete' then
        if v_role <> 'admin' and v_author_id <> v_user_id then
            raise exception 'Not permitted to delete this post' using errcode = '42501';
        end if;
        update public.community_group_posts
           set deleted_at = pg_catalog.now(), is_pinned = false, updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
        return found;
    end if;

    if v_role <> 'admin' then
        raise exception 'Group admin role required' using errcode = '42501';
    end if;

    if v_action = 'approve' then
        update public.community_group_posts
           set approval_status = 'approved', reviewed_by = v_user_id, reviewed_at = pg_catalog.now(), updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
    elsif v_action = 'reject' then
        update public.community_group_posts
           set approval_status = 'rejected', is_pinned = false, reviewed_by = v_user_id, reviewed_at = pg_catalog.now(), updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
    elsif v_action = 'pin' then
        if v_approval_status <> 'approved' then
            raise exception 'Only approved posts can be pinned' using errcode = '22023';
        end if;
        update public.community_group_posts
           set is_pinned = true, updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null and approval_status = 'approved';
    elsif v_action = 'unpin' then
        if v_approval_status <> 'approved' then
            raise exception 'Only approved posts can be unpinned' using errcode = '22023';
        end if;
        update public.community_group_posts
           set is_pinned = false, updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null and approval_status = 'approved';
    end if;

    return found;
end;
$function$;

-- 3. Harden nexo_group_feed_toggle_reaction: check active post author, serialize concurrent toggles, filter reaction_count
create or replace function public.nexo_group_feed_toggle_reaction(
    p_post_id uuid,
    p_reaction text default 'like'
)
returns table (
    reacted boolean,
    viewer_reaction text,
    reaction_count bigint
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_reaction text := pg_catalog.lower(pg_catalog.btrim(coalesce(p_reaction, 'like')));
    v_conv_id uuid;
    v_author_id uuid;
    v_existing text;
    v_now_reacted boolean := false;
    v_final_reaction text := null;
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
    if v_reaction not in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry') then
        raise exception 'Unsupported reaction' using errcode = '22023';
    end if;

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
      join public.profiles post_author on post_author.id = gp.author_id
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved'
       and post_author.account_status = 'active';

    if v_conv_id is null then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'group'
    ) or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
           or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Cannot react to this group post' using errcode = '42501';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_group_react:' || p_post_id::text || ':' || v_user_id::text, 0)
    );

    select r.reaction into v_existing
      from public.community_group_post_reactions r
     where r.post_id = p_post_id and r.user_id = v_user_id;

    if v_existing = v_reaction then
        delete from public.community_group_post_reactions
         where post_id = p_post_id and user_id = v_user_id;
        v_now_reacted := false;
        v_final_reaction := null;
    else
        insert into public.community_group_post_reactions (post_id, user_id, reaction)
        values (p_post_id, v_user_id, v_reaction)
        on conflict (post_id, user_id) do update
            set reaction = excluded.reaction, created_at = pg_catalog.now();
        v_now_reacted := true;
        v_final_reaction := v_reaction;
    end if;

    return query
    select
        v_now_reacted,
        v_final_reaction,
        (
            select pg_catalog.count(*)
            from public.community_group_post_reactions r
            join public.profiles rp on rp.id = r.user_id
            where r.post_id = p_post_id
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        );
end;
$function$;

-- 4. Harden nexo_group_feed_add_comment: check active post author
create or replace function public.nexo_group_feed_add_comment(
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
    v_clean text := pg_catalog.btrim(coalesce(p_body, ''));
    v_conv_id uuid;
    v_author_id uuid;
    v_comment_id uuid;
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
    if pg_catalog.char_length(v_clean) < 1 or pg_catalog.char_length(v_clean) > 2000 then
        raise exception 'Comment must be between 1 and 2,000 characters' using errcode = '22023';
    end if;

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
      join public.profiles post_author on post_author.id = gp.author_id
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved'
       and post_author.account_status = 'active';

    if v_conv_id is null then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'group'
    ) or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
           or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Cannot comment on this group post' using errcode = '42501';
    end if;

    insert into public.community_group_post_comments (post_id, author_id, body)
    values (p_post_id, v_user_id, v_clean)
    returning id into v_comment_id;

    return v_comment_id;
end;
$function$;

-- 5. Critical Fix #1: Harden nexo_group_feed_list_comments with post-author block, approval_status, and active status
create or replace function public.nexo_group_feed_list_comments(
    p_post_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    comment_id uuid,
    post_id uuid,
    author_id uuid,
    author_name text,
    body text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_conv_id uuid;
    v_author_id uuid;
    v_limit integer := greatest(1, least(coalesce(p_limit, 50), 100));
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

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
      join public.profiles post_author on post_author.id = gp.author_id
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved'
       and post_author.account_status = 'active';

    if v_conv_id is null
       or not exists (
           select 1
           from public.conversation_members cm
           join public.conversations c on c.id = cm.conversation_id
           where cm.conversation_id = v_conv_id
             and cm.user_id = v_user_id
             and cm.left_at is null
             and c.conversation_type = 'group'
       )
       or exists (
           select 1 from public.user_blocks b
           where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
              or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
       ) then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    return query
    select
        gc.id as comment_id,
        gc.post_id,
        gc.author_id,
        case
            when gc.author_id = v_user_id or coalesce(ap.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(a.first_name, '') || ' ' || coalesce(a.last_name, '')), ''),
                    'NEXO member'
                )
            else 'NEXO member'
        end as author_name,
        gc.body,
        gc.created_at
    from public.community_group_post_comments gc
    join public.profiles a on a.id = gc.author_id
    left join public.profile_privacy ap on ap.user_id = a.id
    where gc.post_id = p_post_id
      and gc.deleted_at is null
      and a.account_status = 'active'
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = v_user_id and b.blocked_id = gc.author_id)
             or (b.blocker_id = gc.author_id and b.blocked_id = v_user_id)
      )
    order by gc.created_at asc, gc.id asc
    limit v_limit offset v_offset;
end;
$function$;

-- 6. Harden nexo_events_list: inline visibility/blocks predicate & filter RSVP counts by active/non-blocked users
create or replace function public.nexo_events_list(
    p_filter text default 'upcoming',
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    event_id uuid,
    creator_user_id uuid,
    host_name text,
    group_id uuid,
    title text,
    description text,
    location_text text,
    is_online boolean,
    starts_at timestamptz,
    ends_at timestamptz,
    visibility text,
    status text,
    going_count bigint,
    interested_count bigint,
    viewer_rsvp text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_filter text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_filter), ''), 'upcoming'));
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 50));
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
    if v_filter not in ('upcoming', 'hosting', 'going', 'interested', 'past') then
        raise exception 'Invalid events filter' using errcode = '22023';
    end if;

    return query
    select
        e.id as event_id,
        e.creator_user_id,
        case
            when e.creator_user_id = v_user_id or coalesce(hp.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(h.first_name, '') || ' ' || coalesce(h.last_name, '')), ''),
                    'NEXO member'
                )
            else 'NEXO member'
        end as host_name,
        e.group_id,
        e.title,
        e.description,
        e.location_text,
        e.is_online,
        e.starts_at,
        e.ends_at,
        e.visibility,
        e.status,
        (
            select pg_catalog.count(*)
            from public.event_rsvps r
            join public.profiles rp on rp.id = r.user_id
            where r.event_id = e.id
              and r.rsvp_status = 'going'
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        ) as going_count,
        (
            select pg_catalog.count(*)
            from public.event_rsvps r
            join public.profiles rp on rp.id = r.user_id
            where r.event_id = e.id
              and r.rsvp_status = 'interested'
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        ) as interested_count,
        my_rsvp.rsvp_status as viewer_rsvp,
        e.created_at
    from public.events e
    join public.profiles h on h.id = e.creator_user_id
    left join public.profile_privacy hp on hp.user_id = h.id
    left join public.event_rsvps my_rsvp on my_rsvp.event_id = e.id and my_rsvp.user_id = v_user_id
    where h.account_status = 'active'
      and (
          e.creator_user_id = v_user_id
          or (
              not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = e.creator_user_id)
                     or (b.blocker_id = e.creator_user_id and b.blocked_id = v_user_id)
              )
              and (
                  e.visibility = 'public'
                  or (
                      e.visibility = 'friends'
                      and exists (
                          select 1 from public.friendships f
                          where (f.user_one_id = v_user_id and f.user_two_id = e.creator_user_id)
                             or (f.user_two_id = v_user_id and f.user_one_id = e.creator_user_id)
                      )
                  )
                  or (
                      e.visibility = 'group'
                      and e.group_id is not null
                      and exists (
                          select 1
                          from public.conversation_members cm
                          join public.conversations c on c.id = cm.conversation_id
                          where cm.conversation_id = e.group_id
                            and cm.user_id = v_user_id
                            and cm.left_at is null
                            and c.conversation_type = 'group'
                      )
                  )
              )
          )
      )
      and (
          (v_filter = 'upcoming' and e.status = 'active' and coalesce(e.ends_at, e.starts_at) >= pg_catalog.now() - interval '2 hours')
          or (v_filter = 'hosting' and e.creator_user_id = v_user_id)
          or (v_filter = 'going' and my_rsvp.rsvp_status = 'going' and e.status = 'active')
          or (v_filter = 'interested' and my_rsvp.rsvp_status = 'interested' and e.status = 'active')
          or (v_filter = 'past' and coalesce(e.ends_at, e.starts_at) < pg_catalog.now() - interval '2 hours')
      )
    order by
        case when v_filter = 'past' then null else e.starts_at end asc,
        case when v_filter = 'past' then e.starts_at else null end desc,
        e.id desc
    limit v_limit offset v_offset;
end;
$function$;

-- 7. Harden nexo_events_set_rsvp: serialize per-user/event RSVP updates & filter counts
create or replace function public.nexo_events_set_rsvp(
    p_event_id uuid,
    p_status text
)
returns table (
    viewer_rsvp text,
    going_count bigint,
    interested_count bigint
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_status text := pg_catalog.lower(pg_catalog.btrim(coalesce(p_status, '')));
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
    if v_status not in ('going', 'interested', 'not_going', 'none') then
        raise exception 'Invalid RSVP status' using errcode = '22023';
    end if;
    if not public.nexo_events_can_view(p_event_id) then
        raise exception 'Event is unavailable' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.events e
        where e.id = p_event_id and e.status = 'active'
    ) then
        raise exception 'Cancelled events cannot accept RSVPs' using errcode = '42501';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_event_rsvp:' || p_event_id::text || ':' || v_user_id::text, 0)
    );

    if v_status = 'none' then
        delete from public.event_rsvps
         where event_id = p_event_id and user_id = v_user_id;
    else
        insert into public.event_rsvps (event_id, user_id, rsvp_status, updated_at)
        values (p_event_id, v_user_id, v_status, pg_catalog.now())
        on conflict (event_id, user_id) do update
            set rsvp_status = excluded.rsvp_status,
                updated_at = excluded.updated_at;
    end if;

    return query
    select
        case when v_status = 'none' then null::text else v_status end,
        (
            select pg_catalog.count(*)
            from public.event_rsvps r
            join public.profiles rp on rp.id = r.user_id
            where r.event_id = p_event_id
              and r.rsvp_status = 'going'
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        ),
        (
            select pg_catalog.count(*)
            from public.event_rsvps r
            join public.profiles rp on rp.id = r.user_id
            where r.event_id = p_event_id
              and r.rsvp_status = 'interested'
              and rp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = r.user_id)
                     or (b.blocker_id = r.user_id and b.blocked_id = v_user_id)
              )
        );
end;
$function$;

-- 8. Harden nexo_pages_create: serialize 10-page quota, tighten handle & website validation
create or replace function public.nexo_pages_create(
    p_name text,
    p_handle text,
    p_category text default 'Community',
    p_bio text default '',
    p_website_url text default '',
    p_location_text text default ''
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_name text := pg_catalog.btrim(coalesce(p_name, ''));
    v_handle text := pg_catalog.lower(pg_catalog.btrim(coalesce(p_handle, '')));
    v_category text := pg_catalog.btrim(coalesce(nullif(pg_catalog.btrim(p_category), ''), 'Community'));
    v_bio text := pg_catalog.btrim(coalesce(p_bio, ''));
    v_website text := pg_catalog.btrim(coalesce(p_website_url, ''));
    v_location text := pg_catalog.btrim(coalesce(p_location_text, ''));
    v_page_id uuid;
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
    if pg_catalog.char_length(v_name) < 2 or pg_catalog.char_length(v_name) > 80 then
        raise exception 'Page name must be between 2 and 80 characters' using errcode = '22023';
    end if;
    if v_handle !~ '^[a-z0-9_.-]{3,40}$' or v_handle !~ '[a-z0-9]' then
        raise exception 'Page handle must be 3-40 lowercase letters, numbers, dots, underscores, or hyphens' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_category) < 2 or pg_catalog.char_length(v_category) > 60 then
        raise exception 'Choose a category between 2 and 60 characters' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_bio) > 1000 then
        raise exception 'Page bio must be 1,000 characters or fewer' using errcode = '22023';
    end if;
    if v_website <> '' and (pg_catalog.char_length(v_website) > 240 or v_website !~* '^https?://[^[:space:]]+$') then
        raise exception 'Website URL must start with http:// or https://' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_location) > 120 then
        raise exception 'Location must be 120 characters or fewer' using errcode = '22023';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_pages_create:' || v_user_id::text, 0)
    );

    if (select pg_catalog.count(*) from public.pages pg where pg.owner_user_id = v_user_id and pg.status = 'active') >= 10 then
        raise exception 'Maximum 10 active pages per account' using errcode = '22023';
    end if;

    insert into public.pages (
        owner_user_id, name, handle, category, bio, website_url, location_text
    )
    values (
        v_user_id, v_name, v_handle, v_category, v_bio, v_website, v_location
    )
    returning id into v_page_id;

    insert into public.page_followers (page_id, user_id)
    values (v_page_id, v_user_id)
    on conflict do nothing;

    return v_page_id;
end;
$function$;

-- 9. Harden nexo_pages_list: cap p_search to 120 chars & filter follower_count
create or replace function public.nexo_pages_list(
    p_filter text default 'discover',
    p_search text default null,
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    page_id uuid,
    owner_user_id uuid,
    name text,
    handle text,
    category text,
    bio text,
    website_url text,
    location_text text,
    follower_count bigint,
    post_count bigint,
    is_following boolean,
    is_owner boolean,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_filter text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_filter), ''), 'discover'));
    v_clean_search text := nullif(pg_catalog.left(pg_catalog.btrim(coalesce(p_search, '')), 120), '');
    v_pattern text;
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 50));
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
    if v_filter not in ('discover', 'following', 'mine') then
        raise exception 'Invalid pages filter' using errcode = '22023';
    end if;

    if v_clean_search is not null then
        v_pattern := '%' || pg_catalog.replace(
            pg_catalog.replace(
                pg_catalog.replace(v_clean_search, '\', '\\'),
                '%', '\%'
            ),
            '_', '\_'
        ) || '%';
    end if;

    return query
    select
        pg.id as page_id,
        pg.owner_user_id,
        pg.name,
        pg.handle,
        pg.category,
        pg.bio,
        pg.website_url,
        pg.location_text,
        (
            select pg_catalog.count(*)
            from public.page_followers pf
            join public.profiles fp on fp.id = pf.user_id
            where pf.page_id = pg.id
              and fp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = pf.user_id)
                     or (b.blocker_id = pf.user_id and b.blocked_id = v_user_id)
              )
        ) as follower_count,
        (
            select pg_catalog.count(*)
            from public.page_posts pp
            where pp.page_id = pg.id and pp.deleted_at is null
        ) as post_count,
        exists (
            select 1 from public.page_followers me
            where me.page_id = pg.id and me.user_id = v_user_id
        ) as is_following,
        (pg.owner_user_id = v_user_id) as is_owner,
        pg.created_at
    from public.pages pg
    join public.profiles owner_prof on owner_prof.id = pg.owner_user_id
    where pg.status = 'active'
      and owner_prof.account_status = 'active'
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = v_user_id and b.blocked_id = pg.owner_user_id)
             or (b.blocker_id = pg.owner_user_id and b.blocked_id = v_user_id)
      )
      and (
          v_filter = 'discover'
          or (v_filter = 'mine' and pg.owner_user_id = v_user_id)
          or (v_filter = 'following' and exists (
              select 1 from public.page_followers f where f.page_id = pg.id and f.user_id = v_user_id
          ))
      )
      and (
          v_pattern is null
          or pg.name ilike v_pattern escape '\'
          or pg.handle ilike v_pattern escape '\'
          or pg.category ilike v_pattern escape '\'
          or pg.bio ilike v_pattern escape '\'
      )
    order by pg.created_at desc, pg.id desc
    limit v_limit offset v_offset;
end;
$function$;

-- 10. Harden nexo_pages_toggle_follow: advisory xact lock + ON CONFLICT + active/block filtered follower_count
create or replace function public.nexo_pages_toggle_follow(p_page_id uuid)
returns table (
    is_following boolean,
    follower_count bigint
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_owner_id uuid;
    v_now_following boolean := false;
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

    select pg.owner_user_id into v_owner_id
      from public.pages pg
      join public.profiles op on op.id = pg.owner_user_id
     where pg.id = p_page_id
       and pg.status = 'active'
       and op.account_status = 'active';

    if v_owner_id is null or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_owner_id)
           or (b.blocker_id = v_owner_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Page is unavailable' using errcode = '42501';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_page_follow:' || p_page_id::text || ':' || v_user_id::text, 0)
    );

    if exists (
        select 1 from public.page_followers pf
        where pf.page_id = p_page_id and pf.user_id = v_user_id
    ) then
        delete from public.page_followers
         where page_id = p_page_id and user_id = v_user_id;
        v_now_following := false;
    else
        insert into public.page_followers (page_id, user_id)
        values (p_page_id, v_user_id)
        on conflict (page_id, user_id) do nothing;
        v_now_following := true;
    end if;

    return query
    select
        v_now_following,
        (
            select pg_catalog.count(*)
            from public.page_followers pf
            join public.profiles fp on fp.id = pf.user_id
            where pf.page_id = p_page_id
              and fp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = pf.user_id)
                     or (b.blocker_id = pf.user_id and b.blocked_id = v_user_id)
              )
        );
end;
$function$;

-- 11. Harden nexo_pages_list_posts & nexo_pages_toggle_post_like: advisory lock + active/block filtered like_count
create or replace function public.nexo_pages_list_posts(
    p_page_id uuid,
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    post_id uuid,
    page_id uuid,
    page_name text,
    page_handle text,
    content text,
    like_count bigint,
    viewer_liked boolean,
    is_owner boolean,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_owner_id uuid;
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 50));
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

    select pg.owner_user_id into v_owner_id
      from public.pages pg
      join public.profiles op on op.id = pg.owner_user_id
     where pg.id = p_page_id
       and pg.status = 'active'
       and op.account_status = 'active';

    if v_owner_id is null or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_owner_id)
           or (b.blocker_id = v_owner_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Page is unavailable' using errcode = '42501';
    end if;

    return query
    select
        pp.id as post_id,
        pp.page_id,
        pg.name as page_name,
        pg.handle as page_handle,
        pp.content,
        (
            select pg_catalog.count(*)
            from public.page_post_likes l
            join public.profiles lp on lp.id = l.user_id
            where l.post_id = pp.id
              and lp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = l.user_id)
                     or (b.blocker_id = l.user_id and b.blocked_id = v_user_id)
              )
        ) as like_count,
        exists (
            select 1 from public.page_post_likes l
            where l.post_id = pp.id and l.user_id = v_user_id
        ) as viewer_liked,
        (pg.owner_user_id = v_user_id) as is_owner,
        pp.created_at
    from public.page_posts pp
    join public.pages pg on pg.id = pp.page_id
    where pp.page_id = p_page_id
      and pp.deleted_at is null
    order by pp.created_at desc, pp.id desc
    limit v_limit offset v_offset;
end;
$function$;

create or replace function public.nexo_pages_toggle_post_like(p_post_id uuid)
returns table (
    liked boolean,
    like_count bigint
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_owner_id uuid;
    v_liked boolean := false;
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

    select pg.owner_user_id into v_owner_id
      from public.page_posts pp
      join public.pages pg on pg.id = pp.page_id
      join public.profiles op on op.id = pg.owner_user_id
     where pp.id = p_post_id
       and pp.deleted_at is null
       and pg.status = 'active'
       and op.account_status = 'active';

    if v_owner_id is null or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_owner_id)
           or (b.blocker_id = v_owner_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Page post is unavailable' using errcode = '42501';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_page_like:' || p_post_id::text || ':' || v_user_id::text, 0)
    );

    if exists (
        select 1 from public.page_post_likes l
        where l.post_id = p_post_id and l.user_id = v_user_id
    ) then
        delete from public.page_post_likes
         where post_id = p_post_id and user_id = v_user_id;
        v_liked := false;
    else
        insert into public.page_post_likes (post_id, user_id)
        values (p_post_id, v_user_id)
        on conflict (post_id, user_id) do nothing;
        v_liked := true;
    end if;

    return query
    select
        v_liked,
        (
            select pg_catalog.count(*)
            from public.page_post_likes l
            join public.profiles lp on lp.id = l.user_id
            where l.post_id = p_post_id
              and lp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = l.user_id)
                     or (b.blocker_id = l.user_id and b.blocked_id = v_user_id)
              )
        );
end;
$function$;

-- Re-affirm explicit RPC ACLs
revoke all on function public.nexo_group_feed_list_posts(uuid,text,integer,integer) from public, anon;
revoke all on function public.nexo_group_feed_moderate_post(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_toggle_reaction(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_add_comment(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_list_comments(uuid,integer,integer) from public, anon;
revoke all on function public.nexo_events_list(text,integer,integer) from public, anon;
revoke all on function public.nexo_events_set_rsvp(uuid,text) from public, anon;
revoke all on function public.nexo_pages_create(text,text,text,text,text,text) from public, anon;
revoke all on function public.nexo_pages_list(text,text,integer,integer) from public, anon;
revoke all on function public.nexo_pages_toggle_follow(uuid) from public, anon;
revoke all on function public.nexo_pages_list_posts(uuid,integer,integer) from public, anon;
revoke all on function public.nexo_pages_toggle_post_like(uuid) from public, anon;

grant execute on function public.nexo_group_feed_list_posts(uuid,text,integer,integer) to authenticated;
grant execute on function public.nexo_group_feed_moderate_post(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_toggle_reaction(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_add_comment(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_list_comments(uuid,integer,integer) to authenticated;
grant execute on function public.nexo_events_list(text,integer,integer) to authenticated;
grant execute on function public.nexo_events_set_rsvp(uuid,text) to authenticated;
grant execute on function public.nexo_pages_create(text,text,text,text,text,text) to authenticated;
grant execute on function public.nexo_pages_list(text,text,integer,integer) to authenticated;
grant execute on function public.nexo_pages_toggle_follow(uuid) to authenticated;
grant execute on function public.nexo_pages_list_posts(uuid,integer,integer) to authenticated;
grant execute on function public.nexo_pages_toggle_post_like(uuid) to authenticated;

commit;
