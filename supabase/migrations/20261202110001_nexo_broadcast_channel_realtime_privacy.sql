-- Disable transient typing broadcasts in broadcast channels.
-- Channels are one-way publisher announcements, not group-chat sessions.

begin;

create or replace function public.nexo_messaging_can_use_typing_channel(
    p_conversation_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select
        auth.uid() is not null
        and p_conversation_id is not null
        and exists (
            select 1
            from public.conversation_members cm
            join public.profiles p
              on p.id = cm.user_id
            join public.conversations c
              on c.id = cm.conversation_id
            where cm.conversation_id = p_conversation_id
              and cm.user_id = auth.uid()
              and cm.left_at is null
              and p.account_status = 'active'
              and c.conversation_type in ('direct', 'group')
        );
$function$;

revoke all on function public.nexo_messaging_can_use_typing_channel(uuid)
    from public, anon, authenticated;
grant execute on function public.nexo_messaging_can_use_typing_channel(uuid)
    to authenticated;

commit;
