-- Phase 4-5 Facebook & Messenger Parity Backend:
-- 1. Facebook Memories ("On This Day" & Throwbacks)
-- 2. Facebook Live Video Streaming (Cloudflare RealtimeKit livestream_host / livestream_viewer)
-- 3. Messenger End-to-End Encrypted Secret Chats (P-256 ECDH public key directory + per-chat E2EE state)
begin;

-- ============================================================================
-- 1. FACEBOOK MEMORIES (ON THIS DAY)
-- ============================================================================
create table if not exists public.memory_hidden_items (
    user_id uuid not null references auth.users(id) on delete cascade,
    post_id uuid not null references public.posts(id) on delete cascade,
    created_at timestamptz not null default pg_catalog.now(),
    primary key (user_id, post_id)
);

create index if not exists memory_hidden_items_post_id_idx
    on public.memory_hidden_items (post_id);

alter table public.memory_hidden_items enable row level security;
revoke all on table public.memory_hidden_items from public, anon, authenticated;

create or replace function public.nexo_memories_list(
    p_month integer default null,
    p_day integer default null,
    p_include_throwbacks boolean default true,
    p_limit integer default 30
)
returns table (
    post_id uuid,
    content text,
    visibility text,
    feeling_activity text,
    location_name text,
    created_at timestamptz,
    years_ago integer,
    memory_kind text
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_now_utc timestamp := pg_catalog.now() at time zone 'UTC';
    v_target_month integer := coalesce(p_month, extract(month from v_now_utc)::integer);
    v_target_day integer := coalesce(p_day, extract(day from v_now_utc)::integer);
    v_current_year integer := extract(year from v_now_utc)::integer;
    v_limit integer := greatest(1, least(coalesce(p_limit, 30), 50));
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
    if v_target_month < 1 or v_target_month > 12 or v_target_day < 1 or v_target_day > 31 then
        raise exception 'Invalid calendar date for memories' using errcode = '22023';
    end if;

    return query
    with candidate_posts as (
        select
            p.id as post_id,
            p.content,
            p.visibility,
            p.feeling_activity,
            p.location_name,
            p.created_at,
            greatest(0, v_current_year - extract(year from p.created_at at time zone 'UTC')::integer) as years_ago,
            (
                extract(year from p.created_at at time zone 'UTC')::integer < v_current_year
                and extract(month from p.created_at at time zone 'UTC')::integer = v_target_month
                and extract(day from p.created_at at time zone 'UTC')::integer = v_target_day
            ) as is_on_this_day
        from public.posts p
        where p.author_id = v_user_id
          and p.deleted_at is null
          and p.status = 'active'
          and not exists (
              select 1 from public.memory_hidden_items h
              where h.user_id = v_user_id and h.post_id = p.id
          )
    )
    select
        cp.post_id,
        cp.content,
        cp.visibility,
        cp.feeling_activity,
        cp.location_name,
        cp.created_at,
        cp.years_ago,
        case when cp.is_on_this_day then 'on_this_day' else 'throwback' end as memory_kind
    from candidate_posts cp
    where cp.is_on_this_day
       or (coalesce(p_include_throwbacks, true) and cp.created_at <= pg_catalog.now() - interval '1 day')
    order by
        cp.is_on_this_day desc,
        cp.created_at desc,
        cp.post_id desc
    limit v_limit;
end;
$function$;

create or replace function public.nexo_memories_hide_item(p_post_id uuid)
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
    if not exists (
        select 1 from public.posts p
        where p.id = p_post_id and p.author_id = v_user_id and p.deleted_at is null
    ) then
        raise exception 'Memory post unavailable' using errcode = '42501';
    end if;

    insert into public.memory_hidden_items (user_id, post_id)
    values (v_user_id, p_post_id)
    on conflict (user_id, post_id) do nothing;

    return true;
end;
$function$;

create or replace function public.nexo_memories_unhide_item(p_post_id uuid)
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

    delete from public.memory_hidden_items
     where user_id = v_user_id and post_id = p_post_id;

    return found;
end;
$function$;

create or replace function public.nexo_memories_share_to_feed(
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
    v_caption text := pg_catalog.btrim(coalesce(p_caption, ''));
    v_visibility text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_visibility), ''), 'friends'));
    v_new_post_id uuid;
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
    if v_visibility not in ('public', 'friends', 'only_me') then
        raise exception 'Invalid post visibility' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_caption) > 5000 then
        raise exception 'Caption must be 5,000 characters or fewer' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.posts p
        where p.id = p_post_id
          and p.author_id = v_user_id
          and p.deleted_at is null
          and p.status = 'active'
    ) then
        raise exception 'Memory post unavailable' using errcode = '42501';
    end if;

    insert into public.posts (
        author_id,
        content,
        visibility,
        status,
        shared_post_id
    )
    values (
        v_user_id,
        case when v_caption = '' then 'Sharing a NEXO memory' else v_caption end,
        v_visibility,
        'active',
        p_post_id
    )
    returning id into v_new_post_id;

    return v_new_post_id;
end;
$function$;

-- ============================================================================
-- 2. FACEBOOK LIVE VIDEO STREAMING (CLOUDFLARE REALTIMEKIT)
-- ============================================================================
create table if not exists public.live_streams (
    id uuid primary key default gen_random_uuid(),
    host_user_id uuid not null references auth.users(id) on delete cascade,
    title text not null
        check (pg_catalog.char_length(pg_catalog.btrim(title)) between 2 and 120),
    description text not null default ''
        check (pg_catalog.char_length(description) <= 500),
    visibility text not null default 'friends'
        check (visibility in ('public', 'friends')),
    status text not null default 'live'
        check (status in ('live', 'ended')),
    provider_meeting_id text not null,
    viewer_count integer not null default 0
        check (viewer_count >= 0),
    peak_viewer_count integer not null default 0
        check (peak_viewer_count >= 0),
    reaction_count bigint not null default 0
        check (reaction_count >= 0),
    started_at timestamptz not null default pg_catalog.now(),
    ended_at timestamptz,
    created_at timestamptz not null default pg_catalog.now()
);

create index if not exists live_streams_host_user_id_idx
    on public.live_streams (host_user_id);
create index if not exists live_streams_status_started_idx
    on public.live_streams (status, started_at desc, id desc);

create table if not exists public.live_stream_comments (
    id uuid primary key default gen_random_uuid(),
    stream_id uuid not null references public.live_streams(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete cascade,
    body text not null
        check (pg_catalog.char_length(pg_catalog.btrim(body)) between 1 and 500),
    created_at timestamptz not null default pg_catalog.now()
);

create index if not exists live_stream_comments_stream_created_idx
    on public.live_stream_comments (stream_id, created_at desc, id desc);
create index if not exists live_stream_comments_author_id_idx
    on public.live_stream_comments (author_id);

alter table public.live_streams enable row level security;
alter table public.live_stream_comments enable row level security;
revoke all on table public.live_streams from public, anon, authenticated;
revoke all on table public.live_stream_comments from public, anon, authenticated;

create or replace function public.nexo_live_list_streams(
    p_filter text default 'live',
    p_limit integer default 25,
    p_offset integer default 0
)
returns table (
    stream_id uuid,
    host_user_id uuid,
    host_name text,
    title text,
    description text,
    visibility text,
    status text,
    viewer_count integer,
    peak_viewer_count integer,
    reaction_count bigint,
    started_at timestamptz,
    ended_at timestamptz,
    is_host boolean
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_filter text := pg_catalog.lower(coalesce(nullif(pg_catalog.btrim(p_filter), ''), 'live'));
    v_limit integer := greatest(1, least(coalesce(p_limit, 25), 50));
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
    if v_filter not in ('live', 'recent', 'mine') then
        raise exception 'Invalid live streams filter' using errcode = '22023';
    end if;

    return query
    select
        ls.id as stream_id,
        ls.host_user_id,
        case
            when ls.host_user_id = v_user_id or coalesce(hp.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(h.first_name, '') || ' ' || coalesce(h.last_name, '')), ''),
                    'NEXO creator'
                )
            else 'NEXO creator'
        end as host_name,
        ls.title,
        ls.description,
        ls.visibility,
        ls.status,
        ls.viewer_count,
        ls.peak_viewer_count,
        ls.reaction_count,
        ls.started_at,
        ls.ended_at,
        (ls.host_user_id = v_user_id) as is_host
    from public.live_streams ls
    join public.profiles h on h.id = ls.host_user_id
    left join public.profile_privacy hp on hp.user_id = h.id
    where h.account_status = 'active'
      and (
          ls.host_user_id = v_user_id
          or (
              not exists (
                  select 1 from public.user_blocks b
                  where (b.blocker_id = v_user_id and b.blocked_id = ls.host_user_id)
                     or (b.blocker_id = ls.host_user_id and b.blocked_id = v_user_id)
              )
              and (
                  ls.visibility = 'public'
                  or (
                      ls.visibility = 'friends'
                      and exists (
                          select 1 from public.friendships f
                          where (f.user_one_id = v_user_id and f.user_two_id = ls.host_user_id)
                             or (f.user_two_id = v_user_id and f.user_one_id = ls.host_user_id)
                      )
                  )
              )
          )
      )
      and (
          (v_filter = 'live' and ls.status = 'live')
          or (v_filter = 'recent' and ls.status = 'ended')
          or (v_filter = 'mine' and ls.host_user_id = v_user_id)
      )
    order by
        (ls.status = 'live') desc,
        ls.started_at desc,
        ls.id desc
    limit v_limit offset v_offset;
end;
$function$;

create or replace function public.nexo_live_list_comments(
    p_stream_id uuid,
    p_limit integer default 50
)
returns table (
    comment_id uuid,
    stream_id uuid,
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
    v_host_id uuid;
    v_visibility text;
    v_limit integer := greatest(1, least(coalesce(p_limit, 50), 100));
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

    select ls.host_user_id, ls.visibility
      into v_host_id, v_visibility
      from public.live_streams ls
      join public.profiles h on h.id = ls.host_user_id
     where ls.id = p_stream_id
       and h.account_status = 'active';

    if v_host_id is null then
        raise exception 'Live stream unavailable' using errcode = '42501';
    end if;

    if v_host_id <> v_user_id then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_user_id and b.blocked_id = v_host_id)
               or (b.blocker_id = v_host_id and b.blocked_id = v_user_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
        if v_visibility = 'friends' and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_user_id and f.user_two_id = v_host_id)
               or (f.user_two_id = v_user_id and f.user_one_id = v_host_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
    end if;

    return query
    select
        c.id as comment_id,
        c.stream_id,
        c.author_id,
        case
            when c.author_id = v_user_id or coalesce(ap.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(a.first_name, '') || ' ' || coalesce(a.last_name, '')), ''),
                    'NEXO viewer'
                )
            else 'NEXO viewer'
        end as author_name,
        c.body,
        c.created_at
    from public.live_stream_comments c
    join public.profiles a on a.id = c.author_id
    left join public.profile_privacy ap on ap.user_id = a.id
    where c.stream_id = p_stream_id
      and a.account_status = 'active'
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = v_user_id and b.blocked_id = c.author_id)
             or (b.blocker_id = c.author_id and b.blocked_id = v_user_id)
      )
    order by c.created_at desc, c.id desc
    limit v_limit;
end;
$function$;

create or replace function public.nexo_live_add_comment(
    p_stream_id uuid,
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
    v_host_id uuid;
    v_visibility text;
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
    if pg_catalog.char_length(v_clean) < 1 or pg_catalog.char_length(v_clean) > 500 then
        raise exception 'Live comment must be between 1 and 500 characters' using errcode = '22023';
    end if;

    select ls.host_user_id, ls.visibility
      into v_host_id, v_visibility
      from public.live_streams ls
      join public.profiles h on h.id = ls.host_user_id
     where ls.id = p_stream_id
       and ls.status = 'live'
       and h.account_status = 'active';

    if v_host_id is null then
        raise exception 'Live stream is not active' using errcode = '42501';
    end if;

    if v_host_id <> v_user_id then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_user_id and b.blocked_id = v_host_id)
               or (b.blocker_id = v_host_id and b.blocked_id = v_user_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
        if v_visibility = 'friends' and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_user_id and f.user_two_id = v_host_id)
               or (f.user_two_id = v_user_id and f.user_one_id = v_host_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
    end if;

    insert into public.live_stream_comments (stream_id, author_id, body)
    values (p_stream_id, v_user_id, v_clean)
    returning id into v_comment_id;

    return v_comment_id;
end;
$function$;

create or replace function public.nexo_live_send_reaction(
    p_stream_id uuid,
    p_reaction text default 'love'
)
returns bigint
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_reaction text := pg_catalog.lower(pg_catalog.btrim(coalesce(p_reaction, 'love')));
    v_host_id uuid;
    v_visibility text;
    v_total bigint;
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
    if v_reaction not in ('like', 'love', 'care', 'haha', 'wow') then
        raise exception 'Unsupported live reaction' using errcode = '22023';
    end if;

    select ls.host_user_id, ls.visibility
      into v_host_id, v_visibility
      from public.live_streams ls
      join public.profiles h on h.id = ls.host_user_id
     where ls.id = p_stream_id
       and ls.status = 'live'
       and h.account_status = 'active';

    if v_host_id is null then
        raise exception 'Live stream is not active' using errcode = '42501';
    end if;

    if v_host_id <> v_user_id then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_user_id and b.blocked_id = v_host_id)
               or (b.blocker_id = v_host_id and b.blocked_id = v_user_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
        if v_visibility = 'friends' and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_user_id and f.user_two_id = v_host_id)
               or (f.user_two_id = v_user_id and f.user_one_id = v_host_id)
        ) then
            raise exception 'Live stream unavailable' using errcode = '42501';
        end if;
    end if;

    update public.live_streams
       set reaction_count = reaction_count + 1
     where id = p_stream_id and status = 'live'
    returning reaction_count into v_total;

    return coalesce(v_total, 0);
end;
$function$;

-- ============================================================================
-- 3. MESSENGER E2EE SECRET CHATS (PUBLIC KEY DIRECTORY & CONVERSATION MODE)
-- ============================================================================
create table if not exists public.e2ee_identity_keys (
    user_id uuid primary key references auth.users(id) on delete cascade,
    public_key_spki_b64 text not null
        check (pg_catalog.char_length(public_key_spki_b64) between 60 and 300),
    key_fingerprint text not null
        check (pg_catalog.char_length(key_fingerprint) between 16 and 128),
    key_version integer not null default 1
        check (key_version >= 1),
    updated_at timestamptz not null default pg_catalog.now()
);

create table if not exists public.e2ee_conversation_settings (
    conversation_id uuid primary key references public.conversations(id) on delete cascade,
    enabled boolean not null default false,
    enabled_by uuid references auth.users(id) on delete set null,
    enabled_at timestamptz,
    updated_at timestamptz not null default pg_catalog.now()
);

create index if not exists e2ee_conversation_settings_enabled_by_idx
    on public.e2ee_conversation_settings (enabled_by);

alter table public.e2ee_identity_keys enable row level security;
alter table public.e2ee_conversation_settings enable row level security;
revoke all on table public.e2ee_identity_keys from public, anon, authenticated;
revoke all on table public.e2ee_conversation_settings from public, anon, authenticated;

create or replace function public.nexo_e2ee_publish_identity_key(
    p_public_key_spki_b64 text,
    p_key_fingerprint text
)
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_key text := pg_catalog.btrim(coalesce(p_public_key_spki_b64, ''));
    v_fp text := pg_catalog.btrim(coalesce(p_key_fingerprint, ''));
    v_version integer;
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
    if pg_catalog.char_length(v_key) < 60 or pg_catalog.char_length(v_key) > 300
       or v_key !~ '^[A-Za-z0-9+/=_-]+$' then
        raise exception 'Invalid public identity key' using errcode = '22023';
    end if;
    if pg_catalog.char_length(v_fp) < 16 or pg_catalog.char_length(v_fp) > 128 then
        raise exception 'Invalid key fingerprint' using errcode = '22023';
    end if;

    insert into public.e2ee_identity_keys (user_id, public_key_spki_b64, key_fingerprint, key_version, updated_at)
    values (v_user_id, v_key, v_fp, 1, pg_catalog.now())
    on conflict (user_id) do update
        set key_version = case
                when public.e2ee_identity_keys.public_key_spki_b64 = excluded.public_key_spki_b64
                    then public.e2ee_identity_keys.key_version
                else public.e2ee_identity_keys.key_version + 1
            end,
            public_key_spki_b64 = excluded.public_key_spki_b64,
            key_fingerprint = excluded.key_fingerprint,
            updated_at = pg_catalog.now()
    returning key_version into v_version;

    return v_version;
end;
$function$;

create or replace function public.nexo_e2ee_get_conversation_state(
    p_conversation_id uuid
)
returns table (
    conversation_id uuid,
    enabled boolean,
    peer_user_id uuid,
    peer_public_key_spki_b64 text,
    peer_key_fingerprint text,
    my_public_key_spki_b64 text,
    my_key_fingerprint text
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_peer_id uuid;
    v_peer_blocked boolean := false;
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

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = p_conversation_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'direct'
    ) then
        raise exception 'Direct conversation membership required' using errcode = '42501';
    end if;

    select cm.user_id
      into v_peer_id
      from public.conversation_members cm
     where cm.conversation_id = p_conversation_id
       and cm.user_id <> v_user_id
       and cm.left_at is null
     limit 1;

    if v_peer_id is not null then
        select exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_user_id and b.blocked_id = v_peer_id)
               or (b.blocker_id = v_peer_id and b.blocked_id = v_user_id)
        ) or not exists (
            select 1 from public.profiles pp
            where pp.id = v_peer_id and pp.account_status = 'active'
        )
        into v_peer_blocked;
    end if;

    return query
    select
        p_conversation_id,
        coalesce(s.enabled, false),
        v_peer_id,
        case when v_peer_blocked then null else pk.public_key_spki_b64 end,
        case when v_peer_blocked then null else pk.key_fingerprint end,
        mk.public_key_spki_b64,
        mk.key_fingerprint
    from (select 1) dummy
    left join public.e2ee_conversation_settings s on s.conversation_id = p_conversation_id
    left join public.e2ee_identity_keys pk on pk.user_id = v_peer_id
    left join public.e2ee_identity_keys mk on mk.user_id = v_user_id;
end;
$function$;

create or replace function public.nexo_e2ee_set_conversation_enabled(
    p_conversation_id uuid,
    p_enabled boolean
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_peer_id uuid;
    v_enabled boolean := coalesce(p_enabled, false);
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

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = p_conversation_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'direct'
    ) then
        raise exception 'Direct conversation membership required' using errcode = '42501';
    end if;

    select cm.user_id
      into v_peer_id
      from public.conversation_members cm
      join public.profiles pp on pp.id = cm.user_id and pp.account_status = 'active'
     where cm.conversation_id = p_conversation_id
       and cm.user_id <> v_user_id
       and cm.left_at is null
     limit 1;

    if v_peer_id is null or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_peer_id)
           or (b.blocker_id = v_peer_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Secret chat settings are unavailable for this conversation' using errcode = '42501';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_e2ee_conv:' || p_conversation_id::text, 0)
    );

    insert into public.e2ee_conversation_settings (
        conversation_id, enabled, enabled_by, enabled_at, updated_at
    )
    values (
        p_conversation_id,
        v_enabled,
        case when v_enabled then v_user_id else null end,
        case when v_enabled then pg_catalog.now() else null end,
        pg_catalog.now()
    )
    on conflict (conversation_id) do update
        set enabled = excluded.enabled,
            enabled_by = excluded.enabled_by,
            enabled_at = excluded.enabled_at,
            updated_at = excluded.updated_at;

    return v_enabled;
end;
$function$;

-- Explicit RPC ACLs
revoke all on function public.nexo_memories_list(integer,integer,boolean,integer) from public, anon;
revoke all on function public.nexo_memories_hide_item(uuid) from public, anon;
revoke all on function public.nexo_memories_unhide_item(uuid) from public, anon;
revoke all on function public.nexo_memories_share_to_feed(uuid,text,text) from public, anon;
revoke all on function public.nexo_live_list_streams(text,integer,integer) from public, anon;
revoke all on function public.nexo_live_list_comments(uuid,integer) from public, anon;
revoke all on function public.nexo_live_add_comment(uuid,text) from public, anon;
revoke all on function public.nexo_live_send_reaction(uuid,text) from public, anon;
revoke all on function public.nexo_e2ee_publish_identity_key(text,text) from public, anon;
revoke all on function public.nexo_e2ee_get_conversation_state(uuid) from public, anon;
revoke all on function public.nexo_e2ee_set_conversation_enabled(uuid,boolean) from public, anon;

grant execute on function public.nexo_memories_list(integer,integer,boolean,integer) to authenticated;
grant execute on function public.nexo_memories_hide_item(uuid) to authenticated;
grant execute on function public.nexo_memories_unhide_item(uuid) to authenticated;
grant execute on function public.nexo_memories_share_to_feed(uuid,text,text) to authenticated;
grant execute on function public.nexo_live_list_streams(text,integer,integer) to authenticated;
grant execute on function public.nexo_live_list_comments(uuid,integer) to authenticated;
grant execute on function public.nexo_live_add_comment(uuid,text) to authenticated;
grant execute on function public.nexo_live_send_reaction(uuid,text) to authenticated;
grant execute on function public.nexo_e2ee_publish_identity_key(text,text) to authenticated;
grant execute on function public.nexo_e2ee_get_conversation_state(uuid) to authenticated;
grant execute on function public.nexo_e2ee_set_conversation_enabled(uuid,boolean) to authenticated;

commit;
