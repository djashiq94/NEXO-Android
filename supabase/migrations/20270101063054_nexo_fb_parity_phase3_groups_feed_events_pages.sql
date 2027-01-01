-- Phase 3 Facebook Parity Backend: Community Groups Feed, Events & RSVPs, and Pages / Creator Profiles.
-- All tables are RLS-locked with covering foreign-key indexes; all access goes through hardened SECURITY DEFINER RPCs.
begin;

-- ============================================================================
-- 1. COMMUNITY GROUPS FEED & MODERATION
-- ============================================================================
create table if not exists public.community_group_settings (
    conversation_id uuid primary key references public.conversations(id) on delete cascade,
    require_post_approval boolean not null default false,
    group_rules text not null default ''
        check (pg_catalog.char_length(group_rules) <= 2000),
    updated_by uuid references auth.users(id) on delete set null,
    updated_at timestamptz not null default pg_catalog.now()
);

create index if not exists community_group_settings_updated_by_idx
    on public.community_group_settings (updated_by);

create table if not exists public.community_group_posts (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete cascade,
    content text not null
        check (pg_catalog.char_length(pg_catalog.btrim(content)) between 1 and 5000),
    is_pinned boolean not null default false,
    is_announcement boolean not null default false,
    approval_status text not null default 'approved'
        check (approval_status in ('approved', 'pending', 'rejected')),
    reviewed_by uuid references auth.users(id) on delete set null,
    reviewed_at timestamptz,
    created_at timestamptz not null default pg_catalog.now(),
    updated_at timestamptz not null default pg_catalog.now(),
    deleted_at timestamptz
);

create index if not exists community_group_posts_feed_idx
    on public.community_group_posts (conversation_id, approval_status, is_pinned desc, created_at desc);
create index if not exists community_group_posts_author_id_idx
    on public.community_group_posts (author_id);
create index if not exists community_group_posts_reviewed_by_idx
    on public.community_group_posts (reviewed_by);

create table if not exists public.community_group_post_reactions (
    post_id uuid not null references public.community_group_posts(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    reaction text not null
        check (reaction in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry')),
    created_at timestamptz not null default pg_catalog.now(),
    primary key (post_id, user_id)
);

create index if not exists community_group_post_reactions_user_id_idx
    on public.community_group_post_reactions (user_id);

create table if not exists public.community_group_post_comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.community_group_posts(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete cascade,
    body text not null
        check (pg_catalog.char_length(pg_catalog.btrim(body)) between 1 and 2000),
    created_at timestamptz not null default pg_catalog.now(),
    deleted_at timestamptz
);

create index if not exists community_group_post_comments_post_created_idx
    on public.community_group_post_comments (post_id, created_at asc);
create index if not exists community_group_post_comments_author_id_idx
    on public.community_group_post_comments (author_id);

alter table public.community_group_settings enable row level security;
alter table public.community_group_posts enable row level security;
alter table public.community_group_post_reactions enable row level security;
alter table public.community_group_post_comments enable row level security;

revoke all on table public.community_group_settings from public, anon, authenticated;
revoke all on table public.community_group_posts from public, anon, authenticated;
revoke all on table public.community_group_post_reactions from public, anon, authenticated;
revoke all on table public.community_group_post_comments from public, anon, authenticated;

create or replace function public.nexo_group_feed_get_settings(p_conversation_id uuid)
returns table (
    conversation_id uuid,
    require_post_approval boolean,
    group_rules text,
    my_role text
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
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
        p_conversation_id,
        coalesce(s.require_post_approval, false),
        coalesce(s.group_rules, ''),
        v_role
    from (select 1) dummy
    left join public.community_group_settings s
        on s.conversation_id = p_conversation_id;
end;
$function$;

create or replace function public.nexo_group_feed_update_settings(
    p_conversation_id uuid,
    p_require_post_approval boolean,
    p_group_rules text default ''
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_clean_rules text := pg_catalog.btrim(coalesce(p_group_rules, ''));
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
    if pg_catalog.char_length(v_clean_rules) > 2000 then
        raise exception 'Group rules must be 2,000 characters or fewer' using errcode = '22023';
    end if;
    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = p_conversation_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and cm.member_role = 'admin'
          and c.conversation_type = 'group'
    ) then
        raise exception 'Group admin role required' using errcode = '42501';
    end if;

    insert into public.community_group_settings (
        conversation_id, require_post_approval, group_rules, updated_by, updated_at
    )
    values (
        p_conversation_id, coalesce(p_require_post_approval, false), v_clean_rules, v_user_id, pg_catalog.now()
    )
    on conflict (conversation_id) do update
        set require_post_approval = excluded.require_post_approval,
            group_rules = excluded.group_rules,
            updated_by = excluded.updated_by,
            updated_at = excluded.updated_at;

    return true;
end;
$function$;

create or replace function public.nexo_group_feed_create_post(
    p_conversation_id uuid,
    p_content text,
    p_is_announcement boolean default false
)
returns table (
    post_id uuid,
    approval_status text
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_role text;
    v_require_approval boolean := false;
    v_clean text := pg_catalog.btrim(coalesce(p_content, ''));
    v_status text;
    v_id uuid;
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
    if pg_catalog.char_length(v_clean) < 1 or pg_catalog.char_length(v_clean) > 5000 then
        raise exception 'Post content must be between 1 and 5,000 characters' using errcode = '22023';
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

    select coalesce(s.require_post_approval, false)
      into v_require_approval
      from public.community_group_settings s
     where s.conversation_id = p_conversation_id;

    v_status := case
        when v_role = 'admin' or not coalesce(v_require_approval, false) then 'approved'
        else 'pending'
    end;

    insert into public.community_group_posts (
        conversation_id,
        author_id,
        content,
        is_announcement,
        approval_status
    )
    values (
        p_conversation_id,
        v_user_id,
        v_clean,
        (v_role = 'admin' and coalesce(p_is_announcement, false)),
        v_status
    )
    returning id into v_id;

    return query select v_id, v_status;
end;
$function$;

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
            where r.post_id = gp.id
        ) as reaction_count,
        (
            select pg_catalog.count(*)
            from public.community_group_post_comments gc
            where gc.post_id = gp.id and gc.deleted_at is null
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

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
     where gp.id = p_post_id
       and gp.deleted_at is null;

    if v_conv_id is null then
        return false;
    end if;

    select cm.member_role into v_role
    from public.conversation_members cm
    join public.conversations c on c.id = cm.conversation_id
    where cm.conversation_id = v_conv_id
      and cm.user_id = v_user_id
      and cm.left_at is null
      and c.conversation_type = 'group';

    if v_role is null then
        raise exception 'Group membership required' using errcode = '42501';
    end if;

    if v_action = 'delete' then
        if v_role <> 'admin' and v_author_id <> v_user_id then
            raise exception 'Not permitted to delete this post' using errcode = '42501';
        end if;
        update public.community_group_posts
           set deleted_at = pg_catalog.now(), updated_at = pg_catalog.now()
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
           set approval_status = 'rejected', reviewed_by = v_user_id, reviewed_at = pg_catalog.now(), updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
    elsif v_action = 'pin' then
        update public.community_group_posts
           set is_pinned = true, updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
    elsif v_action = 'unpin' then
        update public.community_group_posts
           set is_pinned = false, updated_at = pg_catalog.now()
         where id = p_post_id and deleted_at is null;
    end if;

    return found;
end;
$function$;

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
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved';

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
        (select pg_catalog.count(*) from public.community_group_post_reactions r where r.post_id = p_post_id);
end;
$function$;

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
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved';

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

    select gp.conversation_id into v_conv_id
      from public.community_group_posts gp
     where gp.id = p_post_id and gp.deleted_at is null;

    if v_conv_id is null or not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'group'
    ) then
        raise exception 'Group membership required' using errcode = '42501';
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

-- ============================================================================
-- 2. FACEBOOK EVENTS & RSVPS
-- ============================================================================
create table if not exists public.events (
    id uuid primary key default gen_random_uuid(),
    creator_user_id uuid not null references auth.users(id) on delete cascade,
    group_id uuid references public.conversations(id) on delete set null,
    title text not null
        check (pg_catalog.char_length(pg_catalog.btrim(title)) between 2 and 120),
    description text not null default ''
        check (pg_catalog.char_length(description) <= 3000),
    location_text text not null default ''
        check (pg_catalog.char_length(location_text) <= 160),
    is_online boolean not null default false,
    starts_at timestamptz not null,
    ends_at timestamptz,
    visibility text not null default 'friends'
        check (visibility in ('public', 'friends', 'group')),
    status text not null default 'active'
        check (status in ('active', 'cancelled')),
    created_at timestamptz not null default pg_catalog.now(),
    updated_at timestamptz not null default pg_catalog.now(),
    check (ends_at is null or ends_at >= starts_at)
);

create index if not exists events_creator_user_id_idx
    on public.events (creator_user_id);
create index if not exists events_group_id_idx
    on public.events (group_id);
create index if not exists events_starts_at_idx
    on public.events (starts_at asc);

create table if not exists public.event_rsvps (
    event_id uuid not null references public.events(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    rsvp_status text not null
        check (rsvp_status in ('going', 'interested', 'not_going')),
    updated_at timestamptz not null default pg_catalog.now(),
    primary key (event_id, user_id)
);

create index if not exists event_rsvps_user_id_idx
    on public.event_rsvps (user_id);

alter table public.events enable row level security;
alter table public.event_rsvps enable row level security;
revoke all on table public.events from public, anon, authenticated;
revoke all on table public.event_rsvps from public, anon, authenticated;

create or replace function public.nexo_events_can_view(p_event_id uuid)
returns boolean
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_event record;
begin
    if v_user_id is null then
        return false;
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        return false;
    end if;

    select e.id, e.creator_user_id, e.group_id, e.visibility, e.status, creator.account_status as creator_status
      into v_event
      from public.events e
      join public.profiles creator on creator.id = e.creator_user_id
     where e.id = p_event_id;

    if v_event.id is null or v_event.creator_status <> 'active' then
        return false;
    end if;
    if v_event.creator_user_id = v_user_id then
        return true;
    end if;
    if exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_event.creator_user_id)
           or (b.blocker_id = v_event.creator_user_id and b.blocked_id = v_user_id)
    ) then
        return false;
    end if;

    if v_event.visibility = 'public' then
        return true;
    elsif v_event.visibility = 'friends' then
        return exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_user_id and f.user_two_id = v_event.creator_user_id)
               or (f.user_two_id = v_user_id and f.user_one_id = v_event.creator_user_id)
        );
    elsif v_event.visibility = 'group' and v_event.group_id is not null then
        return exists (
            select 1
            from public.conversation_members cm
            join public.conversations c on c.id = cm.conversation_id
            where cm.conversation_id = v_event.group_id
              and cm.user_id = v_user_id
              and cm.left_at is null
              and c.conversation_type = 'group'
        );
    end if;
    return false;
end;
$function$;

create or replace function public.nexo_events_create(
    p_title text,
    p_description text default '',
    p_location_text text default '',
    p_is_online boolean default false,
    p_starts_at timestamptz default null,
    p_ends_at timestamptz default null,
    p_visibility text default 'friends',
    p_group_id uuid default null
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_title text := pg_catalog.btrim(coalesce(p_title, ''));
    v_desc text := pg_catalog.btrim(coalesce(p_description, ''));
    v_loc text := pg_catalog.btrim(coalesce(p_location_text, ''));
    v_vis text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_visibility), ''), 'friends'));
    v_event_id uuid;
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
    if pg_catalog.char_length(v_title) < 2 or pg_catalog.char_length(v_title) > 120 then
        raise exception 'Event title must be between 2 and 120 characters' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_desc) > 3000 then
        raise exception 'Event description must be 3,000 characters or fewer' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_loc) > 160 then
        raise exception 'Event location must be 160 characters or fewer' using errcode = '22023';
    end if;
    if p_starts_at is null then
        raise exception 'Event start time is required' using errcode = '22023';
    end if;
    if p_ends_at is not null and p_ends_at < p_starts_at then
        raise exception 'Event end time cannot be before start time' using errcode = '22023';
    end if;
    if v_vis not in ('public', 'friends', 'group') then
        raise exception 'Invalid event visibility' using errcode = '22023';
    end if;
    if v_vis = 'group' then
        if p_group_id is null or not exists (
            select 1
            from public.conversation_members cm
            join public.conversations c on c.id = cm.conversation_id
            where cm.conversation_id = p_group_id
              and cm.user_id = v_user_id
              and cm.left_at is null
              and c.conversation_type = 'group'
        ) then
            raise exception 'Active group membership required for group events' using errcode = '42501';
        end if;
    end if;

    insert into public.events (
        creator_user_id, group_id, title, description, location_text,
        is_online, starts_at, ends_at, visibility
    )
    values (
        v_user_id,
        case when v_vis = 'group' then p_group_id else null end,
        v_title,
        v_desc,
        v_loc,
        coalesce(p_is_online, false),
        p_starts_at,
        p_ends_at,
        v_vis
    )
    returning id into v_event_id;

    insert into public.event_rsvps (event_id, user_id, rsvp_status)
    values (v_event_id, v_user_id, 'going')
    on conflict (event_id, user_id) do nothing;

    return v_event_id;
end;
$function$;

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
        (select pg_catalog.count(*) from public.event_rsvps r where r.event_id = e.id and r.rsvp_status = 'going') as going_count,
        (select pg_catalog.count(*) from public.event_rsvps r where r.event_id = e.id and r.rsvp_status = 'interested') as interested_count,
        my_rsvp.rsvp_status as viewer_rsvp,
        e.created_at
    from public.events e
    join public.profiles h on h.id = e.creator_user_id
    left join public.profile_privacy hp on hp.user_id = h.id
    left join public.event_rsvps my_rsvp on my_rsvp.event_id = e.id and my_rsvp.user_id = v_user_id
    where public.nexo_events_can_view(e.id)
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
        (select pg_catalog.count(*) from public.event_rsvps r where r.event_id = p_event_id and r.rsvp_status = 'going'),
        (select pg_catalog.count(*) from public.event_rsvps r where r.event_id = p_event_id and r.rsvp_status = 'interested');
end;
$function$;

create or replace function public.nexo_events_cancel(p_event_id uuid)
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

    update public.events e
       set status = 'cancelled', updated_at = pg_catalog.now()
     where e.id = p_event_id
       and e.creator_user_id = v_user_id
       and e.status = 'active';

    return found;
end;
$function$;

-- ============================================================================
-- 3. FACEBOOK PAGES & CREATOR PROFILES
-- ============================================================================
create table if not exists public.pages (
    id uuid primary key default gen_random_uuid(),
    owner_user_id uuid not null references auth.users(id) on delete cascade,
    name text not null
        check (pg_catalog.char_length(pg_catalog.btrim(name)) between 2 and 80),
    handle text not null
        check (handle ~ '^[a-z0-9_.-]{3,40}$'),
    category text not null default 'Community'
        check (pg_catalog.char_length(pg_catalog.btrim(category)) between 2 and 60),
    bio text not null default ''
        check (pg_catalog.char_length(bio) <= 1000),
    website_url text not null default ''
        check (website_url = '' or (pg_catalog.char_length(website_url) <= 240 and website_url ~* '^https?://')),
    location_text text not null default ''
        check (pg_catalog.char_length(location_text) <= 120),
    status text not null default 'active'
        check (status in ('active', 'archived')),
    created_at timestamptz not null default pg_catalog.now(),
    updated_at timestamptz not null default pg_catalog.now()
);

create unique index if not exists pages_handle_lower_uidx
    on public.pages (pg_catalog.lower(handle));
create index if not exists pages_owner_user_id_idx
    on public.pages (owner_user_id);

create table if not exists public.page_followers (
    page_id uuid not null references public.pages(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default pg_catalog.now(),
    primary key (page_id, user_id)
);

create index if not exists page_followers_user_id_idx
    on public.page_followers (user_id);

create table if not exists public.page_posts (
    id uuid primary key default gen_random_uuid(),
    page_id uuid not null references public.pages(id) on delete cascade,
    author_user_id uuid not null references auth.users(id) on delete cascade,
    content text not null
        check (pg_catalog.char_length(pg_catalog.btrim(content)) between 1 and 5000),
    created_at timestamptz not null default pg_catalog.now(),
    deleted_at timestamptz
);

create index if not exists page_posts_page_created_idx
    on public.page_posts (page_id, created_at desc);
create index if not exists page_posts_author_user_id_idx
    on public.page_posts (author_user_id);

create table if not exists public.page_post_likes (
    post_id uuid not null references public.page_posts(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default pg_catalog.now(),
    primary key (post_id, user_id)
);

create index if not exists page_post_likes_user_id_idx
    on public.page_post_likes (user_id);

alter table public.pages enable row level security;
alter table public.page_followers enable row level security;
alter table public.page_posts enable row level security;
alter table public.page_post_likes enable row level security;

revoke all on table public.pages from public, anon, authenticated;
revoke all on table public.page_followers from public, anon, authenticated;
revoke all on table public.page_posts from public, anon, authenticated;
revoke all on table public.page_post_likes from public, anon, authenticated;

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
    if v_handle !~ '^[a-z0-9_.-]{3,40}$' then
        raise exception 'Page handle must be 3-40 lowercase letters, numbers, dots, underscores, or hyphens' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_category) < 2 or pg_catalog.char_length(v_category) > 60 then
        raise exception 'Choose a category between 2 and 60 characters' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_bio) > 1000 then
        raise exception 'Page bio must be 1,000 characters or fewer' using errcode = '22023';
    end if;
    if v_website <> '' and (pg_catalog.char_length(v_website) > 240 or v_website !~* '^https?://') then
        raise exception 'Website URL must start with http:// or https://' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_location) > 120 then
        raise exception 'Location must be 120 characters or fewer' using errcode = '22023';
    end if;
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
    v_clean_search text := nullif(pg_catalog.btrim(coalesce(p_search, '')), '');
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
        (select pg_catalog.count(*) from public.page_followers pf where pf.page_id = pg.id) as follower_count,
        (select pg_catalog.count(*) from public.page_posts pp where pp.page_id = pg.id and pp.deleted_at is null) as post_count,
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

    if exists (
        select 1 from public.page_followers pf
        where pf.page_id = p_page_id and pf.user_id = v_user_id
    ) then
        delete from public.page_followers
         where page_id = p_page_id and user_id = v_user_id;
        v_now_following := false;
    else
        insert into public.page_followers (page_id, user_id)
        values (p_page_id, v_user_id);
        v_now_following := true;
    end if;

    return query
    select
        v_now_following,
        (select pg_catalog.count(*) from public.page_followers pf where pf.page_id = p_page_id);
end;
$function$;

create or replace function public.nexo_pages_create_post(
    p_page_id uuid,
    p_content text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_clean text := pg_catalog.btrim(coalesce(p_content, ''));
    v_post_id uuid;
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
    if pg_catalog.char_length(v_clean) < 1 or pg_catalog.char_length(v_clean) > 5000 then
        raise exception 'Page post must be between 1 and 5,000 characters' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.pages pg
        where pg.id = p_page_id and pg.owner_user_id = v_user_id and pg.status = 'active'
    ) then
        raise exception 'Only the page owner can publish posts' using errcode = '42501';
    end if;

    insert into public.page_posts (page_id, author_user_id, content)
    values (p_page_id, v_user_id, v_clean)
    returning id into v_post_id;

    return v_post_id;
end;
$function$;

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
        (select pg_catalog.count(*) from public.page_post_likes l where l.post_id = pp.id) as like_count,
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

    if exists (
        select 1 from public.page_post_likes l
        where l.post_id = p_post_id and l.user_id = v_user_id
    ) then
        delete from public.page_post_likes
         where post_id = p_post_id and user_id = v_user_id;
        v_liked := false;
    else
        insert into public.page_post_likes (post_id, user_id)
        values (p_post_id, v_user_id);
        v_liked := true;
    end if;

    return query
    select
        v_liked,
        (select pg_catalog.count(*) from public.page_post_likes l where l.post_id = p_post_id);
end;
$function$;

create or replace function public.nexo_pages_delete_post(p_post_id uuid)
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

    update public.page_posts pp
       set deleted_at = pg_catalog.now()
      from public.pages pg
     where pp.id = p_post_id
       and pg.id = pp.page_id
       and pg.owner_user_id = v_user_id
       and pp.deleted_at is null;

    return found;
end;
$function$;

-- Explicit RPC ACLs
revoke all on function public.nexo_group_feed_get_settings(uuid) from public, anon;
revoke all on function public.nexo_group_feed_update_settings(uuid,boolean,text) from public, anon;
revoke all on function public.nexo_group_feed_create_post(uuid,text,boolean) from public, anon;
revoke all on function public.nexo_group_feed_list_posts(uuid,text,integer,integer) from public, anon;
revoke all on function public.nexo_group_feed_moderate_post(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_toggle_reaction(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_add_comment(uuid,text) from public, anon;
revoke all on function public.nexo_group_feed_list_comments(uuid,integer,integer) from public, anon;
revoke all on function public.nexo_events_can_view(uuid) from public, anon;
revoke all on function public.nexo_events_create(text,text,text,boolean,timestamptz,timestamptz,text,uuid) from public, anon;
revoke all on function public.nexo_events_list(text,integer,integer) from public, anon;
revoke all on function public.nexo_events_set_rsvp(uuid,text) from public, anon;
revoke all on function public.nexo_events_cancel(uuid) from public, anon;
revoke all on function public.nexo_pages_create(text,text,text,text,text,text) from public, anon;
revoke all on function public.nexo_pages_list(text,text,integer,integer) from public, anon;
revoke all on function public.nexo_pages_toggle_follow(uuid) from public, anon;
revoke all on function public.nexo_pages_create_post(uuid,text) from public, anon;
revoke all on function public.nexo_pages_list_posts(uuid,integer,integer) from public, anon;
revoke all on function public.nexo_pages_toggle_post_like(uuid) from public, anon;
revoke all on function public.nexo_pages_delete_post(uuid) from public, anon;

grant execute on function public.nexo_group_feed_get_settings(uuid) to authenticated;
grant execute on function public.nexo_group_feed_update_settings(uuid,boolean,text) to authenticated;
grant execute on function public.nexo_group_feed_create_post(uuid,text,boolean) to authenticated;
grant execute on function public.nexo_group_feed_list_posts(uuid,text,integer,integer) to authenticated;
grant execute on function public.nexo_group_feed_moderate_post(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_toggle_reaction(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_add_comment(uuid,text) to authenticated;
grant execute on function public.nexo_group_feed_list_comments(uuid,integer,integer) to authenticated;
grant execute on function public.nexo_events_can_view(uuid) to authenticated;
grant execute on function public.nexo_events_create(text,text,text,boolean,timestamptz,timestamptz,text,uuid) to authenticated;
grant execute on function public.nexo_events_list(text,integer,integer) to authenticated;
grant execute on function public.nexo_events_set_rsvp(uuid,text) to authenticated;
grant execute on function public.nexo_events_cancel(uuid) to authenticated;
grant execute on function public.nexo_pages_create(text,text,text,text,text,text) to authenticated;
grant execute on function public.nexo_pages_list(text,text,integer,integer) to authenticated;
grant execute on function public.nexo_pages_toggle_follow(uuid) to authenticated;
grant execute on function public.nexo_pages_create_post(uuid,text) to authenticated;
grant execute on function public.nexo_pages_list_posts(uuid,integer,integer) to authenticated;
grant execute on function public.nexo_pages_toggle_post_like(uuid) to authenticated;
grant execute on function public.nexo_pages_delete_post(uuid) to authenticated;

commit;
