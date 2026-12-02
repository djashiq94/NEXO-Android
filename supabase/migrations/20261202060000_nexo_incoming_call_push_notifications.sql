alter table public.notification_preferences
  add column if not exists calls_enabled boolean not null default true;

create or replace function public.nexo_notifications_update_preferences(p_preferences jsonb)
returns jsonb
language plpgsql
security definer
set search_path to ''
as $function$
declare
    v_user_id uuid;
    v_row public.notification_preferences%rowtype;
    v_key text;
    v_allowed text[] := array[
        'messages_enabled',
        'group_notifications_enabled',
        'calls_enabled',
        'friend_requests_enabled',
        'reactions_enabled',
        'comments_enabled',
        'quiet_hours_enabled',
        'quiet_hours_start',
        'quiet_hours_end',
        'timezone'
    ];
begin
    v_user_id := auth.uid();

    if v_user_id is null then
        raise exception 'Authentication required';
    end if;

    if not exists (
        select 1
        from public.profiles p
        where p.id = v_user_id
          and lower(coalesce(p.account_status, '')) = 'active'
    ) then
        raise exception 'Active account required';
    end if;

    if p_preferences is null
       or jsonb_typeof(p_preferences) <> 'object'
       or p_preferences = '{}'::jsonb then
        raise exception 'A non-empty preferences object is required';
    end if;

    for v_key in
        select jsonb_object_keys(p_preferences)
    loop
        if not (v_key = any(v_allowed)) then
            raise exception 'Unsupported preference: %', v_key;
        end if;
    end loop;

    foreach v_key in array array[
        'messages_enabled',
        'group_notifications_enabled',
        'calls_enabled',
        'friend_requests_enabled',
        'reactions_enabled',
        'comments_enabled',
        'quiet_hours_enabled'
    ]
    loop
        if p_preferences ? v_key
           and jsonb_typeof(p_preferences->v_key) <> 'boolean' then
            raise exception 'Invalid boolean preference: %', v_key;
        end if;
    end loop;

    if p_preferences ? 'timezone' then
        if jsonb_typeof(p_preferences->'timezone') <> 'string'
           or not exists (
                select 1
                from pg_catalog.pg_timezone_names tz
                where tz.name = p_preferences->>'timezone'
           ) then
            raise exception 'Invalid timezone';
        end if;
    end if;

    if p_preferences ? 'quiet_hours_start'
       and p_preferences->'quiet_hours_start' <> 'null'::jsonb
       and (
           jsonb_typeof(p_preferences->'quiet_hours_start') <> 'string'
           or (p_preferences->>'quiet_hours_start') !~ '^[0-2][0-9]:[0-5][0-9](:[0-5][0-9])?$'
       ) then
        raise exception 'Invalid quiet_hours_start';
    end if;

    if p_preferences ? 'quiet_hours_end'
       and p_preferences->'quiet_hours_end' <> 'null'::jsonb
       and (
           jsonb_typeof(p_preferences->'quiet_hours_end') <> 'string'
           or (p_preferences->>'quiet_hours_end') !~ '^[0-2][0-9]:[0-5][0-9](:[0-5][0-9])?$'
       ) then
        raise exception 'Invalid quiet_hours_end';
    end if;

    insert into public.notification_preferences (user_id)
    values (v_user_id)
    on conflict (user_id) do nothing;

    update public.notification_preferences
    set
        messages_enabled = case when p_preferences ? 'messages_enabled'
            then (p_preferences->>'messages_enabled')::boolean else messages_enabled end,
        group_notifications_enabled = case when p_preferences ? 'group_notifications_enabled'
            then (p_preferences->>'group_notifications_enabled')::boolean else group_notifications_enabled end,
        calls_enabled = case when p_preferences ? 'calls_enabled'
            then (p_preferences->>'calls_enabled')::boolean else calls_enabled end,
        friend_requests_enabled = case when p_preferences ? 'friend_requests_enabled'
            then (p_preferences->>'friend_requests_enabled')::boolean else friend_requests_enabled end,
        reactions_enabled = case when p_preferences ? 'reactions_enabled'
            then (p_preferences->>'reactions_enabled')::boolean else reactions_enabled end,
        comments_enabled = case when p_preferences ? 'comments_enabled'
            then (p_preferences->>'comments_enabled')::boolean else comments_enabled end,
        quiet_hours_enabled = case when p_preferences ? 'quiet_hours_enabled'
            then (p_preferences->>'quiet_hours_enabled')::boolean else quiet_hours_enabled end,
        quiet_hours_start = case when p_preferences ? 'quiet_hours_start'
            then (p_preferences->>'quiet_hours_start')::time else quiet_hours_start end,
        quiet_hours_end = case when p_preferences ? 'quiet_hours_end'
            then (p_preferences->>'quiet_hours_end')::time else quiet_hours_end end,
        timezone = case when p_preferences ? 'timezone'
            then p_preferences->>'timezone' else timezone end,
        updated_at = now()
    where user_id = v_user_id
    returning * into v_row;

    return to_jsonb(v_row);
end;
$function$;
