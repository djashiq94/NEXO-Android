# NEXO Edge Function source and deployment reconciliation

**Audit date:** 7 December 2026  
**Project:** Connected NEXO Supabase project  
**Purpose:** Compare active Edge Function deployment metadata and source with the current `main` branch. Read-only audit; no function was deployed or reconfigured.

## Deployment inventory

| Edge Function | Active version | Gateway JWT verification | Source comparison at audit |
|---|---:|---:|---|
| `nexo-call-session` | 12 | Enabled | Both deployed files match `main` byte-for-byte |
| `nexo-call-cleanup-worker` | 2 | Enabled | Matches `main` byte-for-byte |
| `nexo-message-expiry-worker` | 9 | Enabled | Matches `main` byte-for-byte |
| `nexo-stories-expiry-worker` | 1 | Enabled | Matches `main` byte-for-byte |
| `nexo-realtimekit-webhook` | 2 | Disabled | Matches `main`; validates the `rtk-signature` using the provider's published RSA public key |
| `nexo-app-update-publisher` | 7 | Disabled | **Does not match `main`**: deployed version 7 still accepts one `universal` APK and concatenates signed URLs; tracked `main` now requires four ABI variants, normalizes signed URLs and preserves all historical APK artifacts. Deployment pending CI. |
| `nexo-registration-check` | 4 | Disabled | Original deployed source was restored to `main`; tracked source now contains a pending rate-limit IP hardening change not yet deployed |
| `nexo-push-worker` | 9 | Enabled | Live deployment differs from `main`; see below |

Three functions have Gateway JWT verification disabled because they implement their own public-endpoint controls: RealtimeKit signature verification, the pre-auth registration availability key/rate-limit contract, and GitHub token/build validation. This does not make the static app publishable key a user identity credential. The remaining five functions require a valid Supabase JWT at the gateway; the push worker also checks for the `service_role` role in the verified bearer JWT.

## Registration availability recovery and follow-up

- Active deployed function: `nexo-registration-check` version 4; deployment verification setting is `verify_jwt=false`.
- Recovered deployed `index.ts` from the live Supabase function source and committed it as `supabase/functions/nexo-registration-check/index.ts`. The initial restored file was byte-identical to deployed version 4.
- The endpoint validates the app's public Supabase API key, validates email/mobile input, hashes a request IP and calls `nexo_check_registration_availability` using the service-role client. The database function has `SECURITY DEFINER`, an empty search path and EXECUTE granted only to `service_role`; `anon` and `authenticated` cannot execute it directly.
- Live table `public.nexo_registration_check_limits` has `ip_hash` as its primary key, RLS enabled, no policies and no direct `anon` or `authenticated` table privileges. The RPC permits 12 checks per IP-hash window per minute.
- The deployed function originally trusted the first `X-Forwarded-For` element before `CF-Connecting-IP`. Cloudflare documents `CF-Connecting-IP` as the consistent origin-facing visitor-IP header and warns that `X-Forwarded-For` can contain multiple proxy-provided values; the first value is not a safe trust anchor when callers can supply an initial header. See [Cloudflare HTTP headers](https://developers.cloudflare.com/fundamentals/reference/http-headers/) and [Supabase Edge Function logging](https://supabase.com/docs/guides/functions/logging).
- Updated the tracked function to use only `CF-Connecting-IP` for the IP hash and return 503 when it is absent or malformed. It does not fall back to `X-Forwarded-For` or `X-Real-IP`.
- Hardened `supabase/functions/_shared/nexo_registration_client_ip.ts` to validate dotted-decimal IPv4, reject hostnames/shorthand/octal-looking/out-of-range addresses, validate IPv6 including IPv4-mapped IPv6, and canonicalize IPv6 before hashing so equivalent textual addresses share one rate-limit bucket.
- Expanded the Deno test file to seven test groups covering trusted-header precedence, no fallback, missing/empty/multi-value rejection, malformed IPv4/hostnames, IPv6 normalization, embedded IPv4 tails, zero-run tie-breaking, malformed group counts and ambiguous compression. The CI workflow already invokes this test file.
- Final source provenance: helper commit `c52618e547ed8bb53efe6d62de07f5195bd502f8` (blob `b28f4f2b12d36ae472c365d81cea0854a65b022c`); test commit `59b9fcd02712b633e3614e8a8f58440de18e4f9f` (blob `e5cb223a5cdfed6c845b26c3045cae6838169fea`). Earlier helper revisions were superseded.
- A standalone Node 22 harness using a source-equivalent copy of the helper logic passed 19/19 IPv4/IPv6 vectors (7 valid, 12 invalid); this is not a Deno test run or an Edge Function runtime test. GitHub Actions runner allocation has repeatedly failed before steps, so the Codespaces builder is now also wired to install checksum-pinned Deno 2.9.8 and run the four pure local test suites (24 current test cases) before Gradle. This runner change is source-present and shell-syntax checked; the actual Deno run remains pending the next Codespaces build.
- **Pending deployment:** Active version 4 has not been updated. The tracked change is not live until a reviewed deployment is performed and verified. No Edge Function was deployed as part of this audit.
- **Missing database source:** No registration-named SQL migration or matching registration RPC/table source was found in the tracked migration inventory/repository code search. The live table/RPC are not yet represented by a reproducible, ordered migration source. Do not invent a migration timestamp or apply a reconstructed migration before linked CLI history/local replay reconciliation.


### Registration database function — partial historical source recovered (8 December 2026)

A prior-session Library artifact, `Pasted text(3).txt`, contains a complete catalog-exported definition for `public.nexo_check_registration_availability(text,text,text)`. The saved 2,777-character definition was compared with a fresh live `pg_get_functiondef` result; after newline normalization, the definitions match exactly.

A read-only live catalog snapshot confirms:

- Table `public.nexo_registration_check_limits` has exactly three columns: `ip_hash text NOT NULL` (primary key), `window_started_at timestamptz NOT NULL DEFAULT now()`, and `request_count integer NOT NULL DEFAULT 0`.
- RLS is enabled, RLS is not forced, and there are no policies.
- The only index/constraint is the primary key on `ip_hash`.
- Table ACLs expose privileges only to `postgres` and `service_role`; no direct `anon` or `authenticated` table privileges are present.
- The RPC is `SECURITY DEFINER`, has an empty `search_path`, and its EXECUTE ACL contains only `postgres` and `service_role`; no `anon`, `authenticated` or PUBLIC execution grant exists.
- The table currently has one generic `nexo_diagnostic_audit_trigger` AFTER INSERT/UPDATE/DELETE. Its audit function records column names/operation for authenticated actors and deliberately returns without writing a user-attributed audit row when `auth.uid()` is NULL, as is the case for service-role/background writes. This is a later diagnostics overlay, not evidence that it belonged to the original registration table creation.

The saved function body itself validates non-null/maximum-length email, mobile and IP-hash values; enforces 12 requests per IP hash per minute; checks email in `auth.users`; and checks mobile in both Auth metadata and `member_private`. The live definition matches the saved artifact exactly after newline normalization.

**What remains unrecovered:** the original SQL migration or deployment artifact that created the table/function, its exact historical version/name, the source sequence in which RLS/grants were configured, and any other DDL/data side effects from that deployment. The saved artifact is a definition export, not the original migration file. This is partial source recovery only; do not invent a migration timestamp, add it to `supabase/migrations`, or replay/apply reconstructed SQL before the complete migration-history and local replay gates are cleared.
- **Cleanup gap (read-only recheck, 8 December 2026):** No registration-specific `cron.job` entry exists. `public.nexo_registration_check_limits` currently contains 2 rows; both are older than seven days and both windows expired more than one minute ago (oldest `2026-11-28 09:18:15.003261+00`, newest `2026-11-28 10:40:36.876669+00`). The table has only its `ip_hash` primary-key index. Each new IP hash can add another row; stale rows are not globally deleted by the RPC. Add a bounded retention cleanup only through a reviewed migration after migration history is reconciled; do not manually delete production rows as part of this audit.

## Push worker deployment drift

- Active deployed function: `nexo-push-worker` version 9; Gateway JWT verification is enabled.
- The deployed v9 source still contains an FCM `notification` block and its older payload allowlist/display-text logic.
- Current `main` instead imports `supabase/functions/_shared/nexo_push_payload.ts` and sends a data-only FCM request, with an allowlist of notification/event/target fields, generic text for direct/group messages, high priority and a 90-second TTL only for incoming-call notifications.
- The current shared payload builder has five Deno tests. The Android `NexoFirebaseMessagingService` reads title/body and routing metadata from the FCM data map and constructs the local notification.
- The source change is a deliberate notification-delivery and privacy update, not a safe reason to overwrite the tracked source with the older deployment. However, current deployed behavior remains stale until a tested deployment is performed.
- Do not deploy the push worker until the pure Deno payload/privacy suite runs successfully, a dedicated non-production integration project is available, and push delivery is verified with two test accounts/devices. The pure 24-test Codespaces Deno runner is source-wired but not yet executed; it does not replace the live two-account delivery suite.

## Milestone 0 follow-up

- [x] Compare all eight active Edge Function deployments with current `main`.
- [x] Recover the original deployed registration-check source to the repository.
- [x] Add a source-tested Cloudflare client-IP extraction helper and CI step; IPv4/IPv6 canonicalization source and seven Deno test groups are present, but actual Deno execution remains pending.
- [x] Identify the deployed push-worker drift from the tracked data-only implementation.
- [ ] Execute registration IP and push-payload Deno tests on a working runner.
- [ ] Reconcile/recover the registration RPC and rate-limit table migration source through the linked Supabase CLI workflow.
- [ ] Add and verify a retention-cleanup migration for stale registration IP hashes.
- [ ] Deploy and verify the registration IP fix only after the source tests pass.
- [ ] Deploy and verify the push data-only payload update only after isolated integration and notification-device acceptance pass.

**Status: audit complete; deployment and test acceptance remain open.**

### 10 December 2026 — Registration RPC/table provenance refresh

The Library artifact `Pasted text(3).txt` remains available. Its `nexo_check_registration_availability(text,text,text)` function definition (2,777 characters) was read and compared with a fresh live `pg_get_functiondef`; exact equality holds after newline normalization.

A fresh read-only catalog query confirms:
- `public.nexo_registration_check_limits` has only three columns: `ip_hash text NOT NULL` (primary key), `window_started_at timestamptz NOT NULL DEFAULT now()`, and `request_count integer NOT NULL DEFAULT 0`.
- RLS enabled, not forced; zero policies; only the primary-key index; no direct anon/authenticated table privileges.
- `nexo_check_registration_availability(text,text,text)` is `SECURITY DEFINER`, `search_path=''`, EXECUTE granted to postgres/service_role only, denied to authenticated/anon/PUBLIC.
- Exact-pattern scan across all 112 stored migration statements finds zero CREATE TABLE definitions for `public.nexo_registration_check_limits` and zero CREATE OR REPLACE FUNCTION definitions for the RPC.
- No registration cleanup cron job exists. The table contains two rows; both windows are older than one day and expired. No IP hashes or row-level data were returned.

This is verified RPC-definition source recovery, not a recovered original migration. The table's original CREATE TABLE statement, migration identity/order and any other deployment side effects remain unknown. Do not create a guessed migration timestamp, add reconstructed SQL under `supabase/migrations`, execute DDL or manually delete the two stale rows.

**Next safe step:** after the linked CLI migration-fetch/order reconciliation and isolated replay are available, create a reviewed forward migration for a bounded retention cleanup (for example, bounded deletion of old expired IP-hash windows) with SQL tests for active-window preservation, batch limits and repeated-run idempotency. Test on a disposable non-production project before deployment.



## APK publisher reconciliation — 29 December 2026

- Live Supabase reports `nexo-app-update-publisher` version 7 with `verify_jwt=false`.
- Retrieved live source shows a one-universal-APK contract, while the tracked `main` workflow and function source use four ABI-specific APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`). This contract drift explains why release publication cannot be assumed to work even when APK compilation succeeds.
- The live and tracked code both build signed upload URLs by concatenating `SUPABASE_URL` and the SDK's `signedUrl`; this is invalid if the SDK returns an absolute URL. Tracked source now uses `absoluteSignedUrl()` to handle absolute and relative SDK responses.
- Tracked cleanup is explicitly a no-op. No previously published APK/update object is eligible for automatic deletion, in accordance with the project's preservation requirement.
- Added `ci/test_nexo_app_update_publisher.py` and wired it into `android-debug.yml` to assert four-ABI parity, URL normalization and no APK deletion.
- **Pending:** CI run #2670, followed by deployment of the reviewed `main` function source and a live prepare/publish contract check. The production function has not yet been changed.
