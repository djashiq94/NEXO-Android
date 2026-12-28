# NEXO Messenger Cloudflare media and translation

## Current deployment boundary

The connected Cloudflare account currently has no R2 bucket or Worker script, and the R2 API reports that R2 is not enabled. Android therefore continues to use the existing private Supabase Storage bucket until a Worker URL is configured. Do not switch the app to R2 before the Worker is deployed and its health endpoint returns status ok.

## R2 media Worker

1. Enable R2 in the Cloudflare Dashboard for the NEXO account.
2. Create the private R2 bucket named nexo-message-media.
3. From the repository root, deploy:

   ~~~bash
   npx wrangler deploy --config workers/nexo-messenger-media/wrangler.jsonc
   ~~~

4. Create two independent random secrets (at least 32 characters) and set them on the Worker:

   ~~~bash
   npx wrangler secret put MEDIA_URL_SIGNING_SECRET --config workers/nexo-messenger-media/wrangler.jsonc
   npx wrangler secret put MEDIA_INTERNAL_SECRET --config workers/nexo-messenger-media/wrangler.jsonc
   ~~~

5. Set the same MEDIA_INTERNAL_SECRET value in Supabase Edge Function secrets:

   ~~~bash
   supabase secrets set --project-ref jkulhszqwgfuyqnqhnes NEXO_MESSENGER_MEDIA_WORKER_URL=https://<deployed-worker-host> NEXO_MESSENGER_MEDIA_INTERNAL_SECRET=<same-worker-internal-secret>
   ~~~

6. Add the GitHub Actions repository secret NEXO_MESSENGER_MEDIA_WORKER_URL with the deployed Worker URL. New APK builds will then use R2 for Messenger attachments. If the secret is absent, the app keeps using private Supabase Storage.
7. Verify GET https://<deployed-worker-host>/health returns status ok.

The Worker validates the Supabase JWT and active conversation membership, validates MIME types against file magic bytes, limits uploads to 50 MB, stores objects under user/conversation-scoped paths, and issues short-lived signed download URLs. The expiry Edge Function uses the internal delete endpoint for R2 objects.

## Required secrets

| Secret | Location | Purpose |
|---|---|---|
| MEDIA_URL_SIGNING_SECRET | Cloudflare Worker | HMAC-signs short-lived download URLs |
| MEDIA_INTERNAL_SECRET | Cloudflare Worker and Supabase Edge Functions | Authenticates expiry cleanup requests |
| NEXO_MESSENGER_MEDIA_WORKER_URL | Supabase Edge Functions and GitHub Actions | Deployed Worker base URL |
| CLOUDFLARE_API_TOKEN | Supabase Edge Functions | Workers AI translation and existing RealtimeKit calling integration |
| nexo_service_role_key | Supabase Vault | Authorizes scheduled push and expiry Edge Function calls |

The Supabase project URL and publishable key are non-secret Worker variables in wrangler.jsonc. Never put a service-role key in Android, GitHub source, Worker public variables, or the APK.

## Translation

The nexo-message-translate Edge Function is deployed with JWT verification enabled. It reads messages under the caller's RLS context and uses Cloudflare Workers AI. English-to-Bengali uses @cf/ai4bharat/indictrans2-en-indic-1B; other supported language pairs use @cf/meta/m2m100-1.2b.

The required provider secret is CLOUDFLARE_API_TOKEN in Supabase Edge Function secrets. If it is missing or lacks Workers AI permissions, the app shows a translation configuration error without affecting message send/receive.

## Push and expiry scheduling

The database migration enables pg_cron and pg_net and installs the service-role-only helper public.nexo_messenger_schedule_workers(). It does not schedule jobs until the service-role secret is safely present in Vault.

In Supabase SQL Editor, store the existing service-role JWT in Vault, then schedule:

~~~sql
select vault.create_secret('<SUPABASE_SERVICE_ROLE_JWT>', 'nexo_service_role_key');
select public.nexo_messenger_schedule_workers();
~~~

The helper schedules push delivery every minute and message expiry cleanup every five minutes. Confirm the jobs in Database -> Cron and verify their latest run status.
