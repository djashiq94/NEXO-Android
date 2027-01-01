-- NEXO Facebook & Messenger Parity Phase 4-5 Hardening Migration
-- Addresses code review findings:
--   1. Enforce single active live stream per host via partial unique index.
--   2. Track distinct active live viewers atomically (join/leave + peak count).
--   3. Prevent sharing an only_me memory with wider audience (would produce invisible post).
--   4. Require active status on nexo_memories_hide_item.
--   5. Rate-limit nexo_live_add_comment and fail closed on ended streams in nexo_live_send_reaction.
--   6. Enforce message_requests & user_restrictions in E2EE RPCs.

-- 1. Single active live stream per host
with ranked as (
    select id,
           row_number() over (partition by host_user_id order by started_at desc, id desc) as rn
    from public.live_streams
    where status = 'live'
)
update public.live_streams ls
   set status = 'ended',
       ended_at = coalesce(ls.ended_at, pg_catalog.now())
  from ranked r
 where ls.id = r.id
   and r.rn > 1;

create unique index if not exists live_streams_one_live_per_host_idx
    on public.live_streams (host_user_id)
    where status = 'live';

-- 2. Distinct active live stream viewers table (RLS locked, service-role RPC controlled)
create table if not exists public.live_stream_viewers (
    stream_id uuid not null references public.live_streams(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    joined_at timestamptz not null default pg_catalog.now(),
    primary key (stream_id, user_id)
);

create index if not exists live_stream_viewers_user_id_idx
    on public.live_stream_viewers (user_id);

alter table public.live_stream_viewers enable row level security;
revoke all on table public.live_stream_viewers from public, anon, authenticated;

create or replace function public.nexo_live_record_viewer_join(
    p_stream_id uuid,
    p_viewer_user_id uuid
)
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_count integer;
begin
    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_live_viewers:' || p_stream_id::text, 0)
    );

    if not exists (
        select 1 from public.live_streams ls
        where ls.id = p_stream_id and ls.status = 'live'
    ) then
        return 0;
    end if;

    insert into public.live_stream_viewers (stream_id, user_id, joined_at)
    values (p_stream_id, p_viewer_user_id, pg_catalog.now())
    on conflict (stream_id, user_id) do update
        set joined_at = excluded.joined_at;

    select 1 + count(*)::integer
      into v_count
      from public.live_stream_viewers v
     where v.stream_id = p_stream_id;

    update public.live_streams
       set viewer_count = v_count,
           peak_viewer_count = greatest(peak_viewer_count, v_count)
     where id = p_stream_id
       and status = 'live';

    return v_count;
end;
$function$;

create or replace function public.nexo_live_record_viewer_leave(
    p_stream_id uuid,
    p_viewer_user_id uuid
)
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_count integer;
begin
    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nexo_live_viewers:' || p_stream_id::text, 0)
    );

    delete from public.live_stream_viewers
     where stream_id = p_stream_id
       and user_id = p_viewer_user_id;

    select 1 + count(*)::integer
      into v_count
      from public.live_stream_viewers v
     where v.stream_id = p_stream_id;

    update public.live_streams
       set viewer_count = v_count
     where id = p_stream_id
       and status = 'live';

    return v_count;
end;
$function$;

revoke all on function public.nexo_live_record_viewer_join(uuid,uuid) from public, anon, authenticated;
revoke all on function public.nexo_live_record_viewer_leave(uuid,uuid) from public, anon, authenticated;
grant execute on function public.nexo_live_record_viewer_join(uuid,uuid) to service_role;
grant execute on function public.nexo_live_record_viewer_leave(uuid,uuid) to service_role;

-- 3. Harden nexo_memories_hide_item (require active post status)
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
        where p.id = p_post_id
          and p.author_id = v_user_id
          and p.deleted_at is null
          and p.status = 'active'
    ) then
        raise exception 'Memory post unavailable' using errcode = '42501';
    end if;

    insert into public.memory_hidden_items (user_id, post_id)
    values (v_user_id, p_post_id)
    on conflict (user_id, post_id) do nothing;

    return true;
end;
$function$;

-- 4. Harden nexo_memories_share_to_feed (prevent invisible only_me shares)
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
    v_orig_visibility text;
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

    select p.visibility
      into v_orig_visibility
      from public.posts p
     where p.id = p_post_id
       and p.author_id = v_user_id
       and p.deleted_at is null
       and p.status = 'active';

    if v_orig_visibility is null then
        raise exception 'Memory post unavailable' using errcode = '42501';
    end if;

    if v_orig_visibility = 'only_me' and v_visibility <> 'only_me' then
        raise exception 'Private (Only Me) memories can only be shared as Only Me unless you update the original post audience first.' using errcode = '42501';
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

-- 5. Rate-limit nexo_live_add_comment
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
    v_recent_count integer;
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

    select count(*)::integer
      into v_recent_count
      from public.live_stream_comments c
     where c.author_id = v_user_id
       and c.created_at >= pg_catalog.now() - interval '60 seconds';

    if v_recent_count >= 20 then
        raise exception 'You are commenting too quickly. Please wait a moment.' using errcode = 'P0001';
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

-- 6. Fail closed in nexo_live_send_reaction if stream ended mid-RPC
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

    if not found then
        raise exception 'Live stream is not active' using errcode = '42501';
    end if;

    return v_total;
end;
$function$;

-- 7. Enforce message_requests and user_restrictions in E2EE RPCs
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
        ) or exists (
            select 1 from public.user_restrictions ur
            where (ur.restrictor_id = v_user_id and ur.restricted_id = v_peer_id)
               or (ur.restrictor_id = v_peer_id and ur.restricted_id = v_user_id)
        ) or exists (
            select 1 from public.message_requests mr
            where mr.conversation_id = p_conversation_id
              and mr.status in ('pending', 'declined')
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

    if v_peer_id is null
       or exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_user_id and b.blocked_id = v_peer_id)
               or (b.blocker_id = v_peer_id and b.blocked_id = v_user_id)
       )
       or exists (
            select 1 from public.user_restrictions ur
            where (ur.restrictor_id = v_user_id and ur.restricted_id = v_peer_id)
               or (ur.restrictor_id = v_peer_id and ur.restricted_id = v_user_id)
       )
       or exists (
            select 1 from public.message_requests mr
            where mr.conversation_id = p_conversation_id
              and mr.status in ('pending', 'declined')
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
