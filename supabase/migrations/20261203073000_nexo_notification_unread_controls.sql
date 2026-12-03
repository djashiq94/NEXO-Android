-- Recipient-scoped unread controls and server-side unread-only pagination.
drop function if exists public.nexo_notifications_get_feed(integer, integer, text);
create function public.nexo_notifications_get_feed(
 p_limit integer default 30, p_offset integer default 0,
 p_category text default null, p_unread_only boolean default false
)
returns table (
 notification_id uuid, notification_type text, category text, priority smallint,
 title text, body text, actor_id uuid, actor_name text, actor_photo_path text,
 target_type text, target_id uuid, event_count integer,
 created_at timestamptz, last_event_at timestamptz, read_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $function$
declare v_user_id uuid := auth.uid();
begin
 if v_user_id is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if not exists(select 1 from public.profiles p where p.id=v_user_id and p.account_status='active') then
  raise exception 'Active account required' using errcode='42501';
 end if;
 if p_limit is null or p_limit not between 1 and 100 or p_offset is null or p_offset not between 0 and 10000 then
  raise exception 'Invalid notification page';
 end if;
 if p_category is not null and p_category not in ('social','messages','groups','calls','system') then
  raise exception 'Invalid notification category';
 end if;
 return query
 select n.id,n.notification_type,n.category,n.priority,n.title,n.body,n.actor_id,
  case when n.actor_id is null then null else coalesce(nullif(pg_catalog.btrim(concat_ws(' ',a.first_name,a.last_name)),''),'NEXO member') end,
  case when a.profile_photo_url=a.id::text||'/profile/profile.jpg'
    and (pp.profile_visibility='public' or (pp.profile_visibility='friends' and exists(
      select 1 from public.friendships f where (f.user_one_id=v_user_id and f.user_two_id=a.id) or (f.user_one_id=a.id and f.user_two_id=v_user_id)
    ))) then a.profile_photo_url else null end,
  n.target_type,n.target_id,n.event_count,n.created_at,n.last_event_at,n.read_at
 from public.member_notifications n
 left join public.profiles a on a.id=n.actor_id and a.account_status='active'
 left join public.profile_privacy pp on pp.user_id=a.id
 where n.recipient_id=v_user_id and n.deleted_at is null
  and (p_category is null or n.category=p_category)
  and (not coalesce(p_unread_only,false) or n.read_at is null)
 order by n.last_event_at desc,n.id desc limit p_limit offset p_offset;
end;
$function$;
revoke all on function public.nexo_notifications_get_feed(integer,integer,text,boolean) from public,anon;
grant execute on function public.nexo_notifications_get_feed(integer,integer,text,boolean) to authenticated;

create or replace function public.nexo_notifications_mark_unread(p_notification_id uuid)
returns boolean language plpgsql security definer set search_path=''
as $function$
declare v_user_id uuid:=auth.uid();
begin
 if v_user_id is null then raise exception 'Authentication required' using errcode='42501'; end if;
 if not exists(select 1 from public.profiles p where p.id=v_user_id and p.account_status='active') then
  raise exception 'Active account required' using errcode='42501';
 end if;
 if p_notification_id is null then raise exception 'Notification ID is required'; end if;
 update public.member_notifications set read_at=null,updated_at=now()
 where id=p_notification_id and recipient_id=v_user_id and deleted_at is null;
 return found;
end;
$function$;
revoke all on function public.nexo_notifications_mark_unread(uuid) from public,anon;
grant execute on function public.nexo_notifications_mark_unread(uuid) to authenticated;
