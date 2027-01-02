-- NEXO Facebook Messenger Call States (In Another Call, Connecting vs Ringing ACK)
-- and Separate Notification / Message / Incoming Call Sound Preferences.

begin;

-- 1. Extend call_sessions with callee ringing acknowledgement and structured end reason.
alter table public.call_sessions
    add column if not exists callee_ringing_at timestamptz,
    add column if not exists ended_reason text;

alter table public.call_sessions
    drop constraint if exists call_sessions_ended_reason_check;

alter table public.call_sessions
    add constraint call_sessions_ended_reason_check
    check (
        ended_reason is null
        or ended_reason in (
            'declined',
            'in_another_call',
            'offline',
            'no_answer',
            'cancelled',
            'ended',
            'missed',
            'error'
        )
    );

create index if not exists call_participants_user_active_calls_idx
    on public.call_participants (user_id, status, call_id)
    where status in ('joined', 'invited');

-- Publish call_sessions updates via Supabase Realtime (participant-only RLS already applies).
do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
       and not exists (
           select 1
           from pg_publication_tables
           where pubname = 'supabase_realtime'
             and schemaname = 'public'
             and tablename = 'call_sessions'
       ) then
        alter publication supabase_realtime add table public.call_sessions;
    end if;
end
$$;

-- Fast client RPC invoked by callee once the phone actually starts ringing (foreground or FCM push).
create or replace function public.nexo_call_ack_ringing(p_call_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_call public.call_sessions%rowtype;
    v_ringing_at timestamptz;
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = v_user_id
          and lower(coalesce(p.account_status, '')) = 'active'
    ) then
        raise exception 'Active account required';
    end if;

    select *
    into v_call
    from public.call_sessions cs
    where cs.id = p_call_id
    for update;

    if not found then
        return jsonb_build_object('success', false, 'error', 'call_not_found');
    end if;

    if v_call.initiated_by = v_user_id then
        return jsonb_build_object('success', false, 'error', 'caller_cannot_ack_ringing');
    end if;

    if v_call.status not in ('ringing', 'active') or v_call.ended_at is not null then
        return jsonb_build_object('success', false, 'error', 'call_ended', 'call_status', v_call.status);
    end if;

    if v_call.created_at <= now() - interval '90 seconds' then
        return jsonb_build_object('success', false, 'error', 'invitation_expired');
    end if;

    if not exists (
        select 1
        from public.call_participants cp
        where cp.call_id = p_call_id
          and cp.user_id = v_user_id
          and cp.status in ('invited', 'joined')
    ) then
        return jsonb_build_object('success', false, 'error', 'not_participant');
    end if;

    update public.call_sessions
    set callee_ringing_at = coalesce(callee_ringing_at, now())
    where id = p_call_id
    returning callee_ringing_at into v_ringing_at;

    return jsonb_build_object(
        'success', true,
        'callee_ringing_at', v_ringing_at,
        'call_status', v_call.status
    );
end;
$function$;

revoke all on function public.nexo_call_ack_ringing(uuid) from public, anon;
grant execute on function public.nexo_call_ack_ringing(uuid) to authenticated, service_role;

-- Reason-aware transition helper used by nexo-call-session (preserving 3-arg nexo_call_transition).
create or replace function public.nexo_call_transition_v2(
    p_call_id uuid,
    p_user_id uuid,
    p_action text,
    p_reason text default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_call public.call_sessions%rowtype;
    v_participant public.call_participants%rowtype;
    v_now timestamptz := now();
    v_remaining_invites integer := 0;
    v_other_joined integer := 0;
    v_active_count integer := 0;
    v_terminal_status text;
    v_safe_reason text := case
        when nullif(trim(coalesce(p_reason, '')), '') in (
            'declined', 'in_another_call', 'offline', 'no_answer', 'cancelled', 'ended', 'missed', 'error'
        ) then trim(p_reason)
        else null
    end;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;
    if p_action not in ('join', 'decline', 'cancel', 'end') then
        return jsonb_build_object('success', false, 'error', 'unsupported_action');
    end if;

    select * into v_call from public.call_sessions where id = p_call_id for update;
    if not found then return jsonb_build_object('success', false, 'error', 'call_not_found'); end if;

    select * into v_participant
      from public.call_participants
     where call_id = p_call_id and user_id = p_user_id
     for update;
    if not found then return jsonb_build_object('success', false, 'error', 'not_participant'); end if;

    if v_call.status not in ('ringing', 'active') then
        return jsonb_build_object(
            'success', p_action in ('cancel', 'end'),
            'error', case when p_action in ('cancel', 'end') then null else 'call_ended' end,
            'call_status', v_call.status,
            'ended_reason', v_call.ended_reason,
            'provider_cleanup', false
        );
    end if;

    if p_action = 'join' then
        if v_participant.status = 'joined' then
            return jsonb_build_object('success', true, 'call_status', v_call.status, 'already_joined', true);
        end if;
        if v_participant.status <> 'invited' then
            return jsonb_build_object('success', false, 'error', 'invitation_unavailable');
        end if;
        if v_call.created_at <= v_now - interval '90 seconds' then
            update public.call_participants set status = 'missed', left_at = v_now
             where call_id = p_call_id and user_id = p_user_id and status = 'invited';
            select count(*)::integer into v_active_count from public.call_participants
             where call_id = p_call_id and status = 'joined';
            if v_active_count = 0 then
                update public.call_participants set status = 'missed', left_at = coalesce(left_at, v_now)
                 where call_id = p_call_id and status = 'invited';
                update public.call_sessions set status = 'missed', ended_at = coalesce(ended_at, v_now), ended_reason = coalesce(ended_reason, 'no_answer')
                 where id = p_call_id and status in ('ringing', 'active');
                v_call.status := 'missed';
            end if;
            return jsonb_build_object('success', false, 'error', 'invitation_expired', 'call_status', v_call.status);
        end if;
        update public.call_participants
           set status = 'joined', joined_at = coalesce(joined_at, v_now), left_at = null
         where call_id = p_call_id and user_id = p_user_id;
        update public.call_sessions
           set status = 'active',
               started_at = coalesce(started_at, v_now),
               callee_ringing_at = coalesce(callee_ringing_at, v_now)
         where id = p_call_id;
        return jsonb_build_object('success', true, 'call_status', 'active', 'already_joined', false);
    end if;

    if p_action = 'decline' then
        if v_participant.status <> 'invited' then
            return jsonb_build_object('success', false, 'error', 'invitation_not_pending');
        end if;
        update public.call_participants set status = 'declined', left_at = v_now
         where call_id = p_call_id and user_id = p_user_id;
        select count(*)::integer into v_remaining_invites from public.call_participants
         where call_id = p_call_id and status = 'invited';
        select count(*)::integer into v_other_joined from public.call_participants
         where call_id = p_call_id and user_id <> v_call.initiated_by and joined_at is not null;
        if v_remaining_invites = 0 and v_other_joined = 0 then
            update public.call_participants set status = 'left', left_at = v_now
             where call_id = p_call_id and user_id = v_call.initiated_by and status = 'joined';
            update public.call_sessions
               set status = 'declined',
                   ended_at = v_now,
                   ended_by = p_user_id,
                   ended_reason = coalesce(v_safe_reason, 'declined')
             where id = p_call_id;
            v_call.status := 'declined';
        end if;
        return jsonb_build_object(
            'success', true,
            'call_status', v_call.status,
            'ended_reason', case when v_call.status = 'declined' then coalesce(v_safe_reason, 'declined') else null end,
            'provider_cleanup', v_call.status = 'declined'
        );
    end if;

    if p_action = 'cancel' then
        if v_call.initiated_by <> p_user_id then
            return jsonb_build_object('success', false, 'error', 'caller_only');
        end if;
        select count(*)::integer into v_other_joined from public.call_participants
         where call_id = p_call_id and user_id <> p_user_id and joined_at is not null;
        if v_other_joined > 0 then
            return jsonb_build_object('success', false, 'error', 'participant_already_joined');
        end if;
        update public.call_sessions
           set status = 'cancelled',
               ended_at = v_now,
               ended_by = p_user_id,
               ended_reason = coalesce(v_safe_reason, 'cancelled')
         where id = p_call_id;
        update public.call_participants
           set status = case when status = 'invited' then 'missed' else 'left' end, left_at = v_now
         where call_id = p_call_id and status in ('invited', 'joined');
        return jsonb_build_object('success', true, 'call_status', 'cancelled', 'provider_cleanup', true);
    end if;

    if v_call.initiated_by = p_user_id then
        select count(*)::integer into v_other_joined from public.call_participants
         where call_id = p_call_id and user_id <> p_user_id and joined_at is not null;
        v_terminal_status := case when v_other_joined = 0 then 'cancelled' else 'ended' end;
        update public.call_sessions
           set status = v_terminal_status,
               ended_at = v_now,
               ended_by = p_user_id,
               ended_reason = coalesce(v_safe_reason, v_terminal_status)
         where id = p_call_id;
        update public.call_participants
           set status = case when status = 'invited' then 'missed' else 'left' end, left_at = v_now
         where call_id = p_call_id and status in ('invited', 'joined');
        return jsonb_build_object('success', true, 'call_status', v_terminal_status, 'provider_cleanup', true);
    end if;

    if v_participant.status <> 'joined' then
        return jsonb_build_object('success', false, 'error', 'participant_not_joined');
    end if;
    update public.call_participants set status = 'left', left_at = v_now
     where call_id = p_call_id and user_id = p_user_id and status = 'joined';
    select count(*)::integer into v_active_count from public.call_participants
     where call_id = p_call_id and status = 'joined';
    if v_active_count = 0 then
        update public.call_participants set status = 'missed', left_at = coalesce(left_at, v_now)
         where call_id = p_call_id and status = 'invited';
        update public.call_sessions
           set status = 'ended',
               ended_at = coalesce(ended_at, v_now),
               ended_by = p_user_id,
               ended_reason = coalesce(v_safe_reason, 'ended')
         where id = p_call_id;
        v_call.status := 'ended';
    else
        v_call.status := 'active';
    end if;
    return jsonb_build_object(
        'success', true, 'call_status', v_call.status,
        'active_participants', v_active_count, 'provider_cleanup', v_call.status = 'ended'
    );
end;
$function$;

revoke all on function public.nexo_call_transition_v2(uuid, uuid, text, text) from public, anon, authenticated;
grant execute on function public.nexo_call_transition_v2(uuid, uuid, text, text) to service_role;

create or replace function public.nexo_call_transition(
    p_call_id uuid,
    p_user_id uuid,
    p_action text
)
returns jsonb
language sql
security definer
set search_path = ''
as $function$
    select public.nexo_call_transition_v2(p_call_id, p_user_id, p_action, null);
$function$;

revoke all on function public.nexo_call_transition(uuid, uuid, text) from public, anon, authenticated;
grant execute on function public.nexo_call_transition(uuid, uuid, text) to service_role;

-- 2. Extend notification_preferences with separate customizable sound preferences.
alter table public.notification_preferences
    add column if not exists notification_sound text not null default 'nexo_notif_sparkle',
    add column if not exists message_sound text not null default 'nexo_msg_messenger',
    add column if not exists call_sound text not null default 'nexo_call_wave';

alter table public.notification_preferences
    drop constraint if exists notification_preferences_notification_sound_check,
    drop constraint if exists notification_preferences_message_sound_check,
    drop constraint if exists notification_preferences_call_sound_check;

alter table public.notification_preferences
    add constraint notification_preferences_notification_sound_check
    check (notification_sound in (
        'nexo_notif_sparkle', 'nexo_notif_crystal', 'nexo_notif_aurora',
        'nexo_notif_bloom', 'nexo_notif_bamboo', 'system_default', 'silent'
    )),
    add constraint notification_preferences_message_sound_check
    check (message_sound in (
        'nexo_msg_messenger', 'nexo_msg_bubble', 'nexo_msg_spark',
        'nexo_msg_amber', 'nexo_msg_note', 'system_default', 'silent'
    )),
    add constraint notification_preferences_call_sound_check
    check (call_sound in (
        'nexo_call_wave', 'nexo_call_sunrise', 'nexo_call_midnight',
        'nexo_call_classic', 'nexo_call_golden', 'system_default', 'silent'
    ));

create or replace function public.nexo_notifications_update_preferences(p_preferences jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_row public.notification_preferences%rowtype;
    v_key text;
    v_allowed text[] := array[
        'messages_enabled', 'group_notifications_enabled', 'calls_enabled', 'friend_requests_enabled',
        'reactions_enabled', 'comments_enabled', 'follows_enabled', 'mentions_enabled', 'birthdays_enabled',
        'story_views_enabled', 'system_notifications_enabled', 'quiet_hours_enabled',
        'quiet_hours_start', 'quiet_hours_end', 'timezone',
        'notification_sound', 'message_sound', 'call_sound'
    ];
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and lower(coalesce(p.account_status, '')) = 'active'
    ) then
        raise exception 'Active account required';
    end if;
    if p_preferences is null or jsonb_typeof(p_preferences) <> 'object' or p_preferences = '{}'::jsonb then
        raise exception 'A non-empty preferences object is required';
    end if;

    for v_key in select jsonb_object_keys(p_preferences) loop
        if not (v_key = any(v_allowed)) then
            raise exception 'Unsupported preference: %', v_key;
        end if;
    end loop;

    foreach v_key in array array[
        'messages_enabled', 'group_notifications_enabled', 'calls_enabled', 'friend_requests_enabled',
        'reactions_enabled', 'comments_enabled', 'follows_enabled', 'mentions_enabled', 'birthdays_enabled',
        'story_views_enabled', 'system_notifications_enabled', 'quiet_hours_enabled'
    ] loop
        if p_preferences ? v_key and jsonb_typeof(p_preferences->v_key) <> 'boolean' then
            raise exception 'Invalid boolean preference: %', v_key;
        end if;
    end loop;

    if p_preferences ? 'timezone' then
        if jsonb_typeof(p_preferences->'timezone') <> 'string' or not exists (
            select 1 from pg_catalog.pg_timezone_names tz where tz.name = p_preferences->>'timezone'
        ) then
            raise exception 'Invalid timezone';
        end if;
    end if;

    if p_preferences ? 'quiet_hours_start' and p_preferences->'quiet_hours_start' <> 'null'::jsonb and (
        jsonb_typeof(p_preferences->'quiet_hours_start') <> 'string'
        or (p_preferences->>'quiet_hours_start') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
    ) then
        raise exception 'Invalid quiet_hours_start';
    end if;

    if p_preferences ? 'quiet_hours_end' and p_preferences->'quiet_hours_end' <> 'null'::jsonb and (
        jsonb_typeof(p_preferences->'quiet_hours_end') <> 'string'
        or (p_preferences->>'quiet_hours_end') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
    ) then
        raise exception 'Invalid quiet_hours_end';
    end if;

    if p_preferences ? 'notification_sound' then
        if jsonb_typeof(p_preferences->'notification_sound') <> 'string'
           or not ((p_preferences->>'notification_sound') = any(array[
               'nexo_notif_sparkle', 'nexo_notif_crystal', 'nexo_notif_aurora',
               'nexo_notif_bloom', 'nexo_notif_bamboo', 'system_default', 'silent'
           ])) then
            raise exception 'Invalid notification_sound';
        end if;
    end if;

    if p_preferences ? 'message_sound' then
        if jsonb_typeof(p_preferences->'message_sound') <> 'string'
           or not ((p_preferences->>'message_sound') = any(array[
               'nexo_msg_messenger', 'nexo_msg_bubble', 'nexo_msg_spark',
               'nexo_msg_amber', 'nexo_msg_note', 'system_default', 'silent'
           ])) then
            raise exception 'Invalid message_sound';
        end if;
    end if;

    if p_preferences ? 'call_sound' then
        if jsonb_typeof(p_preferences->'call_sound') <> 'string'
           or not ((p_preferences->>'call_sound') = any(array[
               'nexo_call_wave', 'nexo_call_sunrise', 'nexo_call_midnight',
               'nexo_call_classic', 'nexo_call_golden', 'system_default', 'silent'
           ])) then
            raise exception 'Invalid call_sound';
        end if;
    end if;

    insert into public.notification_preferences(user_id) values (v_user_id) on conflict (user_id) do nothing;

    update public.notification_preferences set
        messages_enabled = case when p_preferences ? 'messages_enabled' then (p_preferences->>'messages_enabled')::boolean else messages_enabled end,
        group_notifications_enabled = case when p_preferences ? 'group_notifications_enabled' then (p_preferences->>'group_notifications_enabled')::boolean else group_notifications_enabled end,
        calls_enabled = case when p_preferences ? 'calls_enabled' then (p_preferences->>'calls_enabled')::boolean else calls_enabled end,
        friend_requests_enabled = case when p_preferences ? 'friend_requests_enabled' then (p_preferences->>'friend_requests_enabled')::boolean else friend_requests_enabled end,
        reactions_enabled = case when p_preferences ? 'reactions_enabled' then (p_preferences->>'reactions_enabled')::boolean else reactions_enabled end,
        comments_enabled = case when p_preferences ? 'comments_enabled' then (p_preferences->>'comments_enabled')::boolean else comments_enabled end,
        follows_enabled = case when p_preferences ? 'follows_enabled' then (p_preferences->>'follows_enabled')::boolean else follows_enabled end,
        mentions_enabled = case when p_preferences ? 'mentions_enabled' then (p_preferences->>'mentions_enabled')::boolean else mentions_enabled end,
        birthdays_enabled = case when p_preferences ? 'birthdays_enabled' then (p_preferences->>'birthdays_enabled')::boolean else birthdays_enabled end,
        story_views_enabled = case when p_preferences ? 'story_views_enabled' then (p_preferences->>'story_views_enabled')::boolean else story_views_enabled end,
        system_notifications_enabled = case when p_preferences ? 'system_notifications_enabled' then (p_preferences->>'system_notifications_enabled')::boolean else system_notifications_enabled end,
        quiet_hours_enabled = case when p_preferences ? 'quiet_hours_enabled' then (p_preferences->>'quiet_hours_enabled')::boolean else quiet_hours_enabled end,
        quiet_hours_start = case when p_preferences ? 'quiet_hours_start' then (p_preferences->>'quiet_hours_start')::time else quiet_hours_start end,
        quiet_hours_end = case when p_preferences ? 'quiet_hours_end' then (p_preferences->>'quiet_hours_end')::time else quiet_hours_end end,
        timezone = case when p_preferences ? 'timezone' then p_preferences->>'timezone' else timezone end,
        notification_sound = case when p_preferences ? 'notification_sound' then p_preferences->>'notification_sound' else notification_sound end,
        message_sound = case when p_preferences ? 'message_sound' then p_preferences->>'message_sound' else message_sound end,
        call_sound = case when p_preferences ? 'call_sound' then p_preferences->>'call_sound' else call_sound end,
        updated_at = now()
    where user_id = v_user_id
    returning * into v_row;

    return to_jsonb(v_row);
end;
$function$;

revoke all on function public.nexo_notifications_update_preferences(jsonb) from public, anon;
grant execute on function public.nexo_notifications_update_preferences(jsonb) to authenticated;

commit;
