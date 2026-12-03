-- Dispatch queued push notifications immediately after the transaction commits.
-- The one-minute cron remains enabled as a safety net for retries/recovery.
-- A transaction-local flag coalesces multiple recipient/device enqueues in one
-- transaction into a single worker request (for example, a group message fan-out).

create or replace function public.nexo_push_enqueue_to_active_devices(
    p_recipient_id uuid,
    p_notification_type text,
    p_title text,
    p_body text,
    p_payload jsonb
)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_inserted integer := 0;
    v_supabase_url text;
    v_worker_key text;
    v_request_id bigint;
begin
    insert into public.push_notification_queue (
        recipient_id,
        device_id,
        notification_type,
        title,
        body,
        payload
    )
    select
        p_recipient_id,
        d.id,
        p_notification_type,
        p_title,
        p_body,
        coalesce(p_payload, '{}'::jsonb)
    from public.user_devices d
    where d.user_id = p_recipient_id
      and d.is_active = true
      and exists (
          select 1
          from public.profiles p
          where p.id = p_recipient_id
            and p.account_status = 'active'
      )
    on conflict do nothing;

    get diagnostics v_inserted = row_count;

    -- Only one immediate worker dispatch per originating transaction.
    -- This avoids a burst of redundant HTTP requests when a group event fans
    -- out to many active devices or recipients.
    if v_inserted > 0
       and pg_catalog.current_setting('nexo.push_dispatch_queued', true) is distinct from 'true' then
        select s.decrypted_secret
          into v_supabase_url
        from vault.decrypted_secrets s
        where s.name = 'nexo_supabase_url';

        select s.decrypted_secret
          into v_worker_key
        from vault.decrypted_secrets s
        where s.name = 'nexo_push_worker_service_role_key';

        -- If Vault configuration is temporarily unavailable, leave the queue
        -- untouched; the existing scheduled worker will process it.
        if nullif(v_supabase_url, '') is not null
           and nullif(v_worker_key, '') is not null then
            begin
                v_request_id := net.http_post(
                    url := pg_catalog.rtrim(v_supabase_url, '/') || '/functions/v1/nexo-push-worker',
                    headers := jsonb_build_object(
                        'Content-Type', 'application/json',
                        'Authorization', 'Bearer ' || v_worker_key,
                        'apikey', v_worker_key
                    ),
                    body := jsonb_build_object('batch_size', 25),
                    timeout_milliseconds := 5000
                );

                if v_request_id is not null then
                    perform pg_catalog.set_config('nexo.push_dispatch_queued', 'true', true);
                end if;
            exception when others then
                -- Push dispatch must never roll back the message/social event.
                -- The scheduled worker is retained as a fallback.
                raise warning 'NEXO immediate push dispatch could not be queued; scheduled fallback remains active.';
            end;
        end if;
    end if;
end;
$function$;
