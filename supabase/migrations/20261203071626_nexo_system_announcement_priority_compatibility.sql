-- Accept the Android client integer priority payload while preserving the
-- original smallint RPC and its platform-admin authorization checks.
create or replace function public.nexo_notifications_publish_system(
    p_title text,
    p_body text,
    p_priority integer
)
returns uuid
language sql
security invoker
set search_path = ''
as $function$
    select public.nexo_notifications_publish_system(
        p_title,
        p_body,
        p_priority::smallint
    );
$function$;

revoke all on function public.nexo_notifications_publish_system(text,text,integer)
    from public, anon;
grant execute on function public.nexo_notifications_publish_system(text,text,integer)
    to authenticated;
