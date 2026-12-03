-- Recover previously eligible social activity that did not produce an inbox row.
-- This backfill intentionally writes only member_notifications. It does not
-- enqueue FCM jobs, so users will not receive stale push alerts for old activity.
do $backfill$
declare
    v_event record;
begin
    for v_event in
        select c.post_id, c.author_id as actor_id, p.author_id as recipient_id
        from public.post_comments c
        join public.posts p on p.id = c.post_id
        join public.profiles actor on actor.id = c.author_id and actor.account_status = 'active'
        join public.profiles recipient on recipient.id = p.author_id and recipient.account_status = 'active'
        left join public.notification_preferences np on np.user_id = p.author_id
        where c.status = 'active'
          and p.status = 'active'
          and p.deleted_at is null
          and c.author_id <> p.author_id
          and coalesce(np.comments_enabled, true)
          and not exists (
              select 1
              from public.user_blocks b
              where (b.blocker_id = p.author_id and b.blocked_id = c.author_id)
                 or (b.blocker_id = c.author_id and b.blocked_id = p.author_id)
          )
          and not exists (
              select 1
              from public.member_notifications n
              where n.recipient_id = p.author_id
                and n.group_key = 'post_comment:' || p.id::text
                and n.deleted_at is null
                and n.read_at is null
          )
        order by c.created_at, c.id
    loop
        perform public.nexo_notifications_record(
            v_event.recipient_id,
            v_event.actor_id,
            'post_comment',
            'social',
            1::smallint,
            'New comment',
            'commented on your post.',
            'post',
            v_event.post_id,
            'post_comment:' || v_event.post_id::text
        );
    end loop;

    for v_event in
        select r.post_id, r.user_id as actor_id, p.author_id as recipient_id
        from public.post_reactions r
        join public.posts p on p.id = r.post_id
        join public.profiles actor on actor.id = r.user_id and actor.account_status = 'active'
        join public.profiles recipient on recipient.id = p.author_id and recipient.account_status = 'active'
        left join public.notification_preferences np on np.user_id = p.author_id
        where p.status = 'active'
          and p.deleted_at is null
          and r.user_id <> p.author_id
          and coalesce(np.reactions_enabled, true)
          and not exists (
              select 1
              from public.user_blocks b
              where (b.blocker_id = p.author_id and b.blocked_id = r.user_id)
                 or (b.blocker_id = r.user_id and b.blocked_id = p.author_id)
          )
          and not exists (
              select 1
              from public.member_notifications n
              where n.recipient_id = p.author_id
                and n.group_key = 'post_reaction:' || p.id::text
                and n.deleted_at is null
                and n.read_at is null
          )
        order by r.created_at, r.id
    loop
        perform public.nexo_notifications_record(
            v_event.recipient_id,
            v_event.actor_id,
            'post_reaction',
            'social',
            1::smallint,
            'New reaction',
            'reacted to your post.',
            'post',
            v_event.post_id,
            'post_reaction:' || v_event.post_id::text
        );
    end loop;
end
$backfill$;
