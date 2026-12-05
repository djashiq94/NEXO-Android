-- Recovered source for the live migration record:
-- 20261201175904 / nexo_messaging_inbox_summaries.
-- The function definition and ACL were read from pg_proc on 5 December 2026.
-- Keep this as a historical, idempotent migration; do not edit its contract
-- without adding a later migration.

begin;

create or replace function public.nexo_messaging_get_my_inbox_summaries(
    p_archived boolean default false,
    p_limit integer default 30,
    p_offset integer default 0
)
returns table(
    conversation_id uuid,
    conversation_type text,
    conversation_title text,
    other_user_id uuid,
    last_message_body text,
    last_message_created_at timestamptz
)
language plpgsql
stable
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = auth.uid()
          and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    if p_limit is null or p_limit < 1 or p_limit > 100 then
        raise exception 'Limit must be between 1 and 100';
    end if;

    if p_offset is null or p_offset < 0 or p_offset > 100000 then
        raise exception 'Invalid inbox offset';
    end if;

    return query
    select
        c.id,
        c.conversation_type,
        c.title,
        other_member.user_id,
        latest_message.body,
        latest_message.created_at
    from public.conversation_members cm
    join public.conversations c
      on c.id = cm.conversation_id
    left join lateral (
        select member.user_id
        from public.conversation_members member
        where member.conversation_id = c.id
          and member.left_at is null
          and member.user_id <> auth.uid()
        order by member.joined_at asc, member.user_id asc
        limit 1
    ) other_member on c.conversation_type = 'direct'
    left join lateral (
        select m.body, m.created_at
        from public.messages m
        where m.conversation_id = c.id
          and m.deleted_at is null
          and (m.expires_at is null or m.expires_at > pg_catalog.now())
        order by m.created_at desc, m.id desc
        limit 1
    ) latest_message on true
    where cm.user_id = auth.uid()
      and cm.left_at is null
      and (
        (coalesce(p_archived, false) and cm.archived_at is not null)
        or (not coalesce(p_archived, false) and cm.archived_at is null)
      )
    order by coalesce(latest_message.created_at, cm.joined_at) desc,
             c.id desc
    limit p_limit offset p_offset;
end;
$function$;

revoke all on function public.nexo_messaging_get_my_inbox_summaries(boolean, integer, integer)
    from public, anon;
grant execute on function public.nexo_messaging_get_my_inbox_summaries(boolean, integer, integer)
    to authenticated;

commit;
