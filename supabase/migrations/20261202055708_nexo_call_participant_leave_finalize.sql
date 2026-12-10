-- Serialize participant departures and end a group call when its final
-- joined participant leaves. Only the trusted Edge Function may invoke this RPC.
create or replace function public.nexo_call_participant_leave(
    p_call_id uuid,
    p_user_id uuid
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_call_status text;
    v_participant_status text;
    v_active_count integer;
begin
    if coalesce(auth.role(), '') <> 'service_role' then
        raise exception 'not authorized';
    end if;

    select cs.status
      into v_call_status
      from public.call_sessions cs
     where cs.id = p_call_id
     for update;

    if not found then
        return jsonb_build_object('success', false, 'call_status', null);
    end if;

    if v_call_status not in ('ringing', 'active') then
        return jsonb_build_object('success', false, 'call_status', v_call_status);
    end if;

    select cp.status
      into v_participant_status
      from public.call_participants cp
     where cp.call_id = p_call_id
       and cp.user_id = p_user_id
     for update;

    if not found or v_participant_status not in ('invited', 'joined') then
        return jsonb_build_object('success', false, 'call_status', v_call_status);
    end if;

    update public.call_participants
       set status = 'left',
           left_at = now()
     where call_id = p_call_id
       and user_id = p_user_id
       and status in ('invited', 'joined');

    select count(*)::integer
      into v_active_count
      from public.call_participants cp
     where cp.call_id = p_call_id
       and cp.status = 'joined';

    if v_active_count = 0 then
        update public.call_participants
           set status = 'missed',
               left_at = coalesce(left_at, now())
         where call_id = p_call_id
           and status = 'invited';

        update public.call_sessions
           set status = 'ended',
               ended_at = coalesce(ended_at, now()),
               ended_by = p_user_id
         where id = p_call_id
           and status in ('ringing', 'active');

        v_call_status := 'ended';
    else
        v_call_status := 'active';
    end if;

    return jsonb_build_object(
        'success', true,
        'call_status', v_call_status,
        'active_participants', v_active_count
    );
end;
$$;

revoke all on function public.nexo_call_participant_leave(uuid, uuid) from public, anon, authenticated;
grant execute on function public.nexo_call_participant_leave(uuid, uuid) to service_role;
