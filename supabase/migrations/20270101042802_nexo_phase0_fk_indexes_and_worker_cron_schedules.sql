-- Phase 0 operational hardening: add missing FK covering indexes and schedule
-- the three background Edge Function cleanup/expiry workers using Vault secrets.

begin;

create index if not exists message_locations_created_by_idx
    on public.message_locations(created_by);
create index if not exists message_polls_created_by_idx
    on public.message_polls(created_by);

do $cron$
declare
    v_job record;
begin
    if exists (select 1 from vault.decrypted_secrets where name = 'nexo_supabase_url')
       and exists (select 1 from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key') then
        for v_job in
            select jobid from cron.job
            where jobname in (
                'nexo-call-cleanup-worker-every-2m',
                'nexo-message-expiry-worker-every-5m',
                'nexo-stories-expiry-worker-every-15m'
            )
        loop
            perform cron.unschedule(v_job.jobid);
        end loop;

        perform cron.schedule(
            'nexo-call-cleanup-worker-every-2m',
            '*/2 * * * *',
            $job$
            select net.http_post(
                url := pg_catalog.rtrim(
                    (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_supabase_url' limit 1),
                    '/'
                ) || '/functions/v1/nexo-call-cleanup-worker',
                headers := jsonb_build_object(
                    'Content-Type', 'application/json',
                    'Authorization', 'Bearer ' || (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1),
                    'apikey', (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1)
                ),
                body := '{}'::jsonb,
                timeout_milliseconds := 10000
            );
            $job$
        );

        perform cron.schedule(
            'nexo-message-expiry-worker-every-5m',
            '*/5 * * * *',
            $job$
            select net.http_post(
                url := pg_catalog.rtrim(
                    (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_supabase_url' limit 1),
                    '/'
                ) || '/functions/v1/nexo-message-expiry-worker',
                headers := jsonb_build_object(
                    'Content-Type', 'application/json',
                    'Authorization', 'Bearer ' || (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1),
                    'apikey', (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1)
                ),
                body := '{}'::jsonb,
                timeout_milliseconds := 10000
            );
            $job$
        );

        perform cron.schedule(
            'nexo-stories-expiry-worker-every-15m',
            '*/15 * * * *',
            $job$
            select net.http_post(
                url := pg_catalog.rtrim(
                    (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_supabase_url' limit 1),
                    '/'
                ) || '/functions/v1/nexo-stories-expiry-worker',
                headers := jsonb_build_object(
                    'Content-Type', 'application/json',
                    'Authorization', 'Bearer ' || (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1),
                    'apikey', (select decrypted_secret from vault.decrypted_secrets where name = 'nexo_push_worker_service_role_key' limit 1)
                ),
                body := '{}'::jsonb,
                timeout_milliseconds := 10000
            );
            $job$
        );
    end if;
end;
$cron$;

commit;
