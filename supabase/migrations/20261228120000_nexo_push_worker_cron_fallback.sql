-- Restore a durable one-minute fallback for queued FCM delivery.
-- Immediate event-driven dispatch remains the primary path. This cron job
-- recovers notifications when the originating transaction cannot enqueue the
-- pg_net request or the worker is temporarily unavailable.
--
-- Credentials remain in Supabase Vault; never store them in this migration.

select cron.unschedule(jobid)
from cron.job
where jobname = 'nexo-push-worker-every-minute';

select cron.schedule(
    'nexo-push-worker-every-minute',
    '* * * * *',
    $job$
    select net.http_post(
        url := pg_catalog.rtrim(
            (
                select decrypted_secret
                from vault.decrypted_secrets
                where name = 'nexo_supabase_url'
            ),
            '/'
        ) || '/functions/v1/nexo-push-worker',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'Authorization', 'Bearer ' || (
                select decrypted_secret
                from vault.decrypted_secrets
                where name = 'nexo_push_worker_service_role_key'
            ),
            'apikey', (
                select decrypted_secret
                from vault.decrypted_secrets
                where name = 'nexo_push_worker_service_role_key'
            )
        ),
        body := jsonb_build_object('batch_size', 25),
        timeout_milliseconds := 5000
    );
    $job$
);
