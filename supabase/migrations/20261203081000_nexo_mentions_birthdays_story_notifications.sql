-- Extend social notifications to username mentions, friend birthdays and story views.
alter table public.notification_preferences
 add column if not exists mentions_enabled boolean not null default true,
 add column if not exists birthdays_enabled boolean not null default true,
 add column if not exists story_views_enabled boolean not null default true;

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
  'messages_enabled','group_notifications_enabled','calls_enabled','friend_requests_enabled',
  'reactions_enabled','comments_enabled','follows_enabled','mentions_enabled','birthdays_enabled',
  'story_views_enabled','system_notifications_enabled','quiet_hours_enabled',
  'quiet_hours_start','quiet_hours_end','timezone'
 ];
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if not exists(select 1 from public.profiles p where p.id=v_user_id and lower(coalesce(p.account_status,''))='active') then
  raise exception 'Active account required';
 end if;
 if p_preferences is null or jsonb_typeof(p_preferences)<>'object' or p_preferences='{}'::jsonb then
  raise exception 'A non-empty preferences object is required';
 end if;
 for v_key in select jsonb_object_keys(p_preferences) loop
  if not (v_key=any(v_allowed)) then raise exception 'Unsupported preference: %',v_key; end if;
 end loop;
 foreach v_key in array array[
  'messages_enabled','group_notifications_enabled','calls_enabled','friend_requests_enabled',
  'reactions_enabled','comments_enabled','follows_enabled','mentions_enabled','birthdays_enabled',
  'story_views_enabled','system_notifications_enabled','quiet_hours_enabled'
 ] loop
  if p_preferences ? v_key and jsonb_typeof(p_preferences->v_key)<>'boolean' then
   raise exception 'Invalid boolean preference: %',v_key;
  end if;
 end loop;
 if p_preferences ? 'timezone' then
  if jsonb_typeof(p_preferences->'timezone')<>'string' or not exists(
   select 1 from pg_catalog.pg_timezone_names tz where tz.name=p_preferences->>'timezone'
  ) then raise exception 'Invalid timezone'; end if;
 end if;
 if p_preferences ? 'quiet_hours_start' and p_preferences->'quiet_hours_start'<>'null'::jsonb and (
  jsonb_typeof(p_preferences->'quiet_hours_start')<>'string'
  or (p_preferences->>'quiet_hours_start') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
 ) then raise exception 'Invalid quiet_hours_start'; end if;
 if p_preferences ? 'quiet_hours_end' and p_preferences->'quiet_hours_end'<>'null'::jsonb and (
  jsonb_typeof(p_preferences->'quiet_hours_end')<>'string'
  or (p_preferences->>'quiet_hours_end') !~ '^([01]?[0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?$'
 ) then raise exception 'Invalid quiet_hours_end'; end if;
 insert into public.notification_preferences(user_id) values(v_user_id) on conflict(user_id) do nothing;
 update public.notification_preferences set
  messages_enabled=case when p_preferences?'messages_enabled' then (p_preferences->>'messages_enabled')::boolean else messages_enabled end,
  group_notifications_enabled=case when p_preferences?'group_notifications_enabled' then (p_preferences->>'group_notifications_enabled')::boolean else group_notifications_enabled end,
  calls_enabled=case when p_preferences?'calls_enabled' then (p_preferences->>'calls_enabled')::boolean else calls_enabled end,
  friend_requests_enabled=case when p_preferences?'friend_requests_enabled' then (p_preferences->>'friend_requests_enabled')::boolean else friend_requests_enabled end,
  reactions_enabled=case when p_preferences?'reactions_enabled' then (p_preferences->>'reactions_enabled')::boolean else reactions_enabled end,
  comments_enabled=case when p_preferences?'comments_enabled' then (p_preferences->>'comments_enabled')::boolean else comments_enabled end,
  follows_enabled=case when p_preferences?'follows_enabled' then (p_preferences->>'follows_enabled')::boolean else follows_enabled end,
  mentions_enabled=case when p_preferences?'mentions_enabled' then (p_preferences->>'mentions_enabled')::boolean else mentions_enabled end,
  birthdays_enabled=case when p_preferences?'birthdays_enabled' then (p_preferences->>'birthdays_enabled')::boolean else birthdays_enabled end,
  story_views_enabled=case when p_preferences?'story_views_enabled' then (p_preferences->>'story_views_enabled')::boolean else story_views_enabled end,
  system_notifications_enabled=case when p_preferences?'system_notifications_enabled' then (p_preferences->>'system_notifications_enabled')::boolean else system_notifications_enabled end,
  quiet_hours_enabled=case when p_preferences?'quiet_hours_enabled' then (p_preferences->>'quiet_hours_enabled')::boolean else quiet_hours_enabled end,
  quiet_hours_start=case when p_preferences?'quiet_hours_start' then (p_preferences->>'quiet_hours_start')::time else quiet_hours_start end,
  quiet_hours_end=case when p_preferences?'quiet_hours_end' then (p_preferences->>'quiet_hours_end')::time else quiet_hours_end end,
  timezone=case when p_preferences?'timezone' then p_preferences->>'timezone' else timezone end,
  updated_at=now()
 where user_id=v_user_id returning * into v_row;
 return to_jsonb(v_row);
end;
$function$;

create or replace function public.nexo_notifications_on_mention()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
 v_post_id uuid;
 v_actor_id uuid;
 v_text text;
 v_visibility text;
 v_status text := 'active';
 v_username text;
 v_recipient_id uuid;
 v_group_key text;
 v_notification_id uuid;
 v_title text;
 v_body text;
 v_post_author uuid;
 v_match text[];
begin
 if tg_table_name='posts' then
  v_post_id:=new.id; v_actor_id:=new.author_id; v_text:=new.content;
  v_visibility:=new.visibility; v_post_author:=new.author_id; v_status:=new.status;
  if tg_op='UPDATE' and old.content is not distinct from new.content then return new; end if;
 else
  v_post_id:=new.post_id; v_actor_id:=new.author_id; v_text:=new.body;
  select p.author_id,p.visibility,p.status into v_post_author,v_visibility,v_status
  from public.posts p where p.id=v_post_id and p.deleted_at is null;
 end if;
 if v_status<>'active' or v_post_author is null or v_actor_id is null or v_text is null then return new; end if;
 for v_match in
  select regexp_matches(v_text,'(^|[^A-Za-z0-9_])@([A-Za-z0-9_.]{3,30})','g')
 loop
  v_username:=lower(v_match[2]);
  select p.id into v_recipient_id
  from public.profiles p
  where lower(p.username)=v_username and p.account_status='active'
  limit 1;
  if v_recipient_id is null or v_recipient_id=v_actor_id then continue; end if;
  if not (
   v_visibility='public'
   or (v_visibility='friends' and exists(
    select 1 from public.friendships f
    where (f.user_one_id=v_post_author and f.user_two_id=v_recipient_id)
       or (f.user_one_id=v_recipient_id and f.user_two_id=v_post_author)
   ))
   or (v_visibility='followers' and exists(
    select 1 from public.user_follows uf
    where uf.follower_id=v_recipient_id and uf.following_id=v_post_author
   ))
  ) then continue; end if;
  if not coalesce((select np.mentions_enabled from public.notification_preferences np where np.user_id=v_recipient_id),true) then continue; end if;
  if exists(select 1 from public.user_blocks b where
    (b.blocker_id=v_recipient_id and b.blocked_id=v_actor_id)
    or (b.blocker_id=v_actor_id and b.blocked_id=v_recipient_id)) then continue; end if;
  v_group_key:=case when tg_table_name='posts'
    then 'post_mention:'||v_post_id::text||':'||v_recipient_id::text
    else 'comment_mention:'||new.id::text||':'||v_recipient_id::text end;
  if exists(select 1 from public.member_notifications n where n.recipient_id=v_recipient_id
    and n.group_key=v_group_key and n.read_at is null and n.deleted_at is null) then continue; end if;
  if tg_table_name='posts' then
   v_title:='You were mentioned'; v_body:='mentioned you in a post.';
  else
   v_title:='You were mentioned'; v_body:='mentioned you in a comment.';
  end if;
  v_notification_id:=public.nexo_notifications_record(
   v_recipient_id,v_actor_id,'mention','social',1::smallint,v_title,v_body,'post',v_post_id,v_group_key
  );
  if v_notification_id is not null then
   perform public.nexo_push_enqueue_to_active_devices(
    v_recipient_id,'mention',v_title,'Someone mentioned you in NEXO.',
    jsonb_build_object('event_type','mention','target_type','post','target_id',v_post_id::text)
   );
  end if;
 end loop;
 return new;
end;
$function$;
revoke all on function public.nexo_notifications_on_mention() from public,anon,authenticated;

drop trigger if exists nexo_notifications_post_mention on public.posts;
create trigger nexo_notifications_post_mention
 after insert or update of content on public.posts
 for each row execute function public.nexo_notifications_on_mention();

drop trigger if exists nexo_notifications_comment_mention on public.post_comments;
create trigger nexo_notifications_comment_mention
 after insert or update of body on public.post_comments
 for each row execute function public.nexo_notifications_on_mention();

create or replace function public.nexo_notifications_on_story_view()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
 v_owner_id uuid;
 v_story_expires timestamptz;
 v_notification_id uuid;
begin
 select s.user_id,s.expires_at into v_owner_id,v_story_expires
 from public.stories s
 where s.id=new.story_id and s.deleted_at is null;
 if v_owner_id is null or v_owner_id=new.viewer_id or v_story_expires<=now() then return new; end if;
 if not coalesce((select np.story_views_enabled from public.notification_preferences np where np.user_id=v_owner_id),true) then return new; end if;
 if exists(select 1 from public.user_blocks b where
  (b.blocker_id=v_owner_id and b.blocked_id=new.viewer_id)
  or (b.blocker_id=new.viewer_id and b.blocked_id=v_owner_id)) then return new; end if;
 v_notification_id:=public.nexo_notifications_record(
  v_owner_id,new.viewer_id,'story_view','social',0::smallint,
  'Story views','viewed your story.','profile',v_owner_id,'story_view:'||new.story_id::text
 );
 return new;
end;
$function$;
revoke all on function public.nexo_notifications_on_story_view() from public,anon,authenticated;
drop trigger if exists nexo_notifications_story_view on public.story_views;
create trigger nexo_notifications_story_view
 after insert on public.story_views
 for each row execute function public.nexo_notifications_on_story_view();

create or replace function public.nexo_notifications_daily_birthdays()
returns integer
language plpgsql
security definer
set search_path = ''
as $function$
declare
 v_today date := (now() at time zone 'Asia/Dhaka')::date;
 v_birthday record;
 v_friend record;
 v_group_key text;
 v_notification_id uuid;
 v_count integer := 0;
begin
 for v_birthday in
  select p.id,p.first_name,p.last_name
  from public.profiles p
  join public.member_private mp on mp.user_id=p.id
  join public.profile_privacy pp on pp.user_id=p.id
  where p.account_status='active'
   and mp.date_of_birth is not null
   and pp.dob_visibility in ('public','friends')
   and extract(month from mp.date_of_birth)=extract(month from v_today)
   and extract(day from mp.date_of_birth)=extract(day from v_today)
 loop
  for v_friend in
   select distinct f.friend_id
   from (
    select case when user_one_id=v_birthday.id then user_two_id else user_one_id end as friend_id
    from public.friendships where user_one_id=v_birthday.id or user_two_id=v_birthday.id
   ) f
   join public.profiles fp on fp.id=f.friend_id and fp.account_status='active'
   left join public.notification_preferences np on np.user_id=f.friend_id
   where coalesce(np.birthdays_enabled,true)
  loop
   v_group_key:='birthday:'||v_birthday.id::text||':'||to_char(v_today,'YYYYMMDD')||':'||v_friend.friend_id::text;
   if exists(select 1 from public.member_notifications n where n.recipient_id=v_friend.friend_id
    and n.group_key=v_group_key and n.deleted_at is null) then continue; end if;
   v_notification_id:=public.nexo_notifications_record(
    v_friend.friend_id,null,'friend_birthday','social',1::smallint,
    'Birthday today',
    coalesce(nullif(btrim(concat_ws(' ',v_birthday.first_name,v_birthday.last_name)),''),'A friend')||' has a birthday today.',
    'profile',v_birthday.id,v_group_key
   );
   if v_notification_id is not null then
    perform public.nexo_push_enqueue_to_active_devices(
     v_friend.friend_id,'friend_birthday','Birthday today',
     coalesce(nullif(btrim(concat_ws(' ',v_birthday.first_name,v_birthday.last_name)),''),'A friend')||' has a birthday today.',
     jsonb_build_object('event_type','friend_birthday','target_type','profile','target_id',v_birthday.id::text)
    );
    v_count:=v_count+1;
   end if;
  end loop;
 end loop;
 return v_count;
end;
$function$;
revoke all on function public.nexo_notifications_daily_birthdays() from public,anon,authenticated;
grant execute on function public.nexo_notifications_daily_birthdays() to service_role;

select cron.unschedule(jobid) from cron.job where jobname='nexo-daily-birthday-notifications';
select cron.schedule('nexo-daily-birthday-notifications','5 18 * * *','select public.nexo_notifications_daily_birthdays();');
