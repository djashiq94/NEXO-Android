create or replace function public.nexo_call_transition(
    p_call_id uuid,
    p_user_id uuid,
    p_action text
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
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;

    if p_action not in ('join', 'decline', 'cancel', 'end') then
        return jsonb_build_object('success', false, 'error', 'unsupported_action');
    end if;

    select *
      into v_call
      from public.call_sessions
     where id = p_call_id
     for update;

    if not found then
        return jsonb_build_object('success', false, 'error', 'call_not_found');
    end if;

    select *
      into v_participant
      from public.call_participants
     where call_id = p_call_id
       and user_id = p_user_id
     for update;

    if not found then
        return jsonb_build_object('success', false, 'error', 'not_participant');
    end if;

    if v_call.status not in ('ringing', 'active') then
        return jsonb_build_object(
            'success', p_action in ('cancel', 'end'),
            'error', case when p_action in ('cancel', 'end') then null else 'call_ended' end,
            'call_status', v_call.status,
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
            update public.call_participants
               set status = 'missed', left_at = v_now
             where call_id = p_call_id and user_id = p_user_id and status = 'invited';

            select count(*)::integer into v_active_count
              from public.call_participants
             where call_id = p_call_id and status = 'joined';

            if v_active_count = 0 then
                update public.call_participants
                   set status = 'missed', left_at = coalesce(left_at, v_now)
                 where call_id = p_call_id and status = 'invited';
                update public.call_sessions
                   set status = 'missed', ended_at = coalesce(ended_at, v_now)
                 where id = p_call_id and status in ('ringing', 'active');
                v_call.status := 'missed';
            end if;
            return jsonb_build_object('success', false, 'error', 'invitation_expired', 'call_status', v_call.status);
        end if;

        update public.call_participants
           set status = 'joined', joined_at = coalesce(joined_at, v_now), left_at = null
         where call_id = p_call_id and user_id = p_user_id;

        update public.call_sessions
           set status = 'active', started_at = coalesce(started_at, v_now)
         where id = p_call_id;

        return jsonb_build_object('success', true, 'call_status', 'active', 'already_joined', false);
    end if;

    if p_action = 'decline' then
        if v_participant.status <> 'invited' then
            return jsonb_build_object('success', false, 'error', 'invitation_not_pending');
        end if;

        update public.call_participants
           set status = 'declined', left_at = v_now
         where call_id = p_call_id and user_id = p_user_id;

        select count(*)::integer into v_remaining_invites
          from public.call_participants
         where call_id = p_call_id and status = 'invited';

        select count(*)::integer into v_other_joined
          from public.call_participants
         where call_id = p_call_id
           and user_id <> v_call.initiated_by
           and status = 'joined';

        if v_remaining_invites = 0 and v_other_joined = 0 then
            update public.call_participants
               set status = 'left', left_at = v_now
             where call_id = p_call_id
               and user_id = v_call.initiated_by
               and status = 'joined';
            update public.call_sessions
               set status = 'declined', ended_at = v_now, ended_by = p_user_id
             where id = p_call_id;
            v_call.status := 'declined';
        end if;

        return jsonb_build_object(
            'success', true,
            'call_status', v_call.status,
            'provider_cleanup', v_call.status = 'declined'
        );
    end if;

    if p_action = 'cancel' then
        if v_call.initiated_by <> p_user_id then
            return jsonb_build_object('success', false, 'error', 'caller_only');
        end if;

        select count(*)::integer into v_other_joined
          from public.call_participants
         where call_id = p_call_id
           and user_id <> p_user_id
           and status = 'joined';

        if v_other_joined > 0 then
            return jsonb_build_object('success', false, 'error', 'participant_already_joined');
        end if;

        update public.call_sessions
           set status = 'cancelled', ended_at = v_now, ended_by = p_user_id
         where id = p_call_id;

        update public.call_participants
           set status = case when status = 'invited' then 'missed' else 'left' end,
               left_at = v_now
         where call_id = p_call_id and status in ('invited', 'joined');

        return jsonb_build_object('success', true, 'call_status', 'cancelled', 'provider_cleanup', true);
    end if;

    if v_call.initiated_by = p_user_id then
        select count(*)::integer into v_other_joined
          from public.call_participants
         where call_id = p_call_id
           and user_id <> p_user_id
           and status = 'joined';

        v_terminal_status := case when v_other_joined = 0 then 'cancelled' else 'ended' end;

        update public.call_sessions
           set status = v_terminal_status, ended_at = v_now, ended_by = p_user_id
         where id = p_call_id;

        update public.call_participants
           set status = case when status = 'invited' then 'missed' else 'left' end,
               left_at = v_now
         where call_id = p_call_id and status in ('invited', 'joined');

        return jsonb_build_object('success', true, 'call_status', v_terminal_status, 'provider_cleanup', true);
    end if;

    if v_participant.status <> 'joined' then
        return jsonb_build_object('success', false, 'error', 'participant_not_joined');
    end if;

    update public.call_participants
       set status = 'left', left_at = v_now
     where call_id = p_call_id and user_id = p_user_id and status = 'joined';

    select count(*)::integer into v_active_count
      from public.call_participants
     where call_id = p_call_id and status = 'joined';

    if v_active_count = 0 then
        update public.call_participants
           set status = 'missed', left_at = coalesce(left_at, v_now)
         where call_id = p_call_id and status = 'invited';

        update public.call_sessions
           set status = 'ended', ended_at = coalesce(ended_at, v_now), ended_by = p_user_id
         where id = p_call_id;
        v_call.status := 'ended';
    else
        v_call.status := 'active';
    end if;

    return jsonb_build_object(
        'success', true,
        'call_status', v_call.status,
        'active_participants', v_active_count,
        'provider_cleanup', v_call.status = 'ended'
    );
end;
$function$;

revoke all on function public.nexo_call_transition(uuid, uuid, text) from public, anon, authenticated;
grant execute on function public.nexo_call_transition(uuid, uuid, text) to service_role;
