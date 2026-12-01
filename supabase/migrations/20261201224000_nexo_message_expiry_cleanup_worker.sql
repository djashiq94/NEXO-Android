SELECT cron.schedule(
  'nexo-message-expiry-cleanup-every-five-minutes',
  '*/5 * * * *',
  $job$
    SELECT net.http_post(
      url := rtrim(
        (SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = 'nexo_supabase_url'),
        '/'
      ) || '/functions/v1/nexo-message-expiry-worker',
      headers := jsonb_build_object(
        'Content-Type', 'application/json',
        'Authorization', 'Bearer ' || (
          SELECT decrypted_secret FROM vault.decrypted_secrets
          WHERE name = 'nexo_push_worker_service_role_key'
        ),
        'apikey', (
          SELECT decrypted_secret FROM vault.decrypted_secrets
          WHERE name = 'nexo_push_worker_service_role_key'
        )
      ),
      body := '{}'::jsonb
    );
  $job$
);
