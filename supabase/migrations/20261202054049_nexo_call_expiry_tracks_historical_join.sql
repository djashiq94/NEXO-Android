create or replace function public.nexo_calls_expire_stale_invitations()
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_expired_count integer := 0;
begin
    with expired_calls as (
        update public.call_sessions s
        set status = 'missed',
            ended_at = coalesce(s.ended_at, now())
        where s.status in ('ringing', 'active')
          and s.created_at <= now() - interval '90 seconds'
          and not exists (
              select 1
              from public.call_participants cp
              where cp.call_id = s.id
                and cp.user_id <> s.initiated_by
                and cp.joined_at is not null
          )
        returning s.id
    )
    update public.call_participants cp
    set status = 'missed',
        left_at = coalesce(cp.left_at, now())
    where cp.call_id in (select id from expired_calls)
      and cp.status = 'invited';

    get diagnostics v_expired_count = row_count;
    return v_expired_count;
end;
$function$;

revoke all on function public.nexo_calls_expire_stale_invitations() from public, anon, authenticated;
grant execute on function public.nexo_calls_expire_stale_invitations() to service_role;
