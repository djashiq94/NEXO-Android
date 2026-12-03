-- Preserve compatibility with existing trigger callers that pass integer priority literals.
-- The canonical internal writer accepts smallint; this private overload normalizes integer calls.
create or replace function public.nexo_notifications_record(
    p_recipient_id uuid,
    p_actor_id uuid,
    p_notification_type text,
    p_category text,
    p_priority integer,
    p_title text,
    p_body text,
    p_target_type text,
    p_target_id uuid,
    p_group_key text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if p_priority is not null and p_priority not between 0 and 3 then
        return null;
    end if;

    return public.nexo_notifications_record(
        p_recipient_id,
        p_actor_id,
        p_notification_type,
        p_category,
        coalesce(p_priority, 1)::smallint,
        p_title,
        p_body,
        p_target_type,
        p_target_id,
        p_group_key
    );
end;
$function$;

revoke all on function public.nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text)
    from public, anon, authenticated;
