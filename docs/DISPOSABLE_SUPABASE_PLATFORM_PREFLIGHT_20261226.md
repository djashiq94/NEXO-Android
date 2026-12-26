# Disposable Supabase Platform Preflight — 26 December 2026

## Environment

- Project: `NEXO-Isolated-DB-Validation`
- Project ref: `bltdihxanlahiqbzquvc`
- Region: `ap-south-1` (Mumbai)
- PostgreSQL: `17.12.0.012`
- Status at verification: `ACTIVE_HEALTHY`
- Monthly project quote before creation: `$0`
- Scope: read-only PostgreSQL catalog inspection only.

This is a newly provisioned disposable project, separate from production NEXO. No production database connection/query/write/export was made. Disposable-only changes include extension installation, the exact MFA DDL compatibility probe, and the forward-only MFA internal-function hardening migration. No synthetic Auth user/factor records or secrets were inserted.

## Expanded catalog preflight

The initial expanded SELECT completed successfully and returned **29 probes: 20 available, 9 unavailable**. The two missing extensions were then installed in the disposable project, and a follow-up catalog query confirmed **27 available, 2 unavailable**.

| Probe | Available | Evidence |
|---|---:|---|
| role: anon | Yes | `pg_roles.rolname` |
| role: authenticated | Yes | `pg_roles.rolname` |
| role: service_role | Yes | `pg_roles.rolname` |
| role: authenticator | Yes | `pg_roles.rolname` |
| schema: auth | Yes | `pg_namespace.nspname` |
| relation: auth.users | Yes | `to_regclass` |
| function: auth.uid() | Yes | `to_regprocedure` |
| function: auth.jwt() | Yes | `to_regprocedure` |
| function: auth.role() | Yes | `to_regprocedure` |
| relation: auth.mfa_factors | Yes | `to_regclass` |
| relation: auth.sessions | Yes | `to_regclass` |
| schema: storage | Yes | `pg_namespace.nspname` |
| relation: storage.objects | Yes | `to_regclass` |
| relation: storage.buckets | Yes | `to_regclass` |
| function: storage.foldername(text) | Yes | `to_regprocedure` |
| schema: realtime | Yes | `pg_namespace.nspname` |
| schema: cron | Yes after isolated extension install (initially absent) | `pg_namespace.nspname` |
| relation: cron.job | Yes after isolated extension install (initially absent) | `to_regclass` |
| function: cron.schedule | Yes after isolated extension install (initially absent) | `pg_proc.proname` |
| schema: net | Yes after isolated extension install (initially absent) | `pg_namespace.nspname` |
| function: net.http_post | Yes after isolated extension install (initially absent) | `pg_proc.proname` |
| publication: supabase_realtime | Yes | `pg_publication.pubname` |
| schema: vault | Yes | `pg_namespace.nspname` |
| relation: vault.decrypted_secrets | Yes | `to_regclass` |
| extension: pg_net | Yes after isolated extension install (initially absent) | `pg_extension.extname` |
| extension: pg_cron | Yes after isolated extension install (initially absent) | `pg_extension.extname` |
| extension: supabase_vault | Yes | `pg_extension.extname` |
| PostgREST pre-request setting | No | `current_setting(..., true)` |
| authenticator role pgrst.db_pre_request config | No | `pg_db_role_setting.setconfig` |

Additional catalog observations:

- The `authenticator` role has `statement_timeout`, `lock_timeout`, and preload-library settings, but no `pgrst.db_pre_request` entry.
- `pg_available_extensions` confirmed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available. Both were installed successfully in the disposable project using a dedicated migration named `enable_isolated_pg_cron_and_pg_net`. Follow-up catalog checks confirmed the `cron` and `net` schemas, `cron.job`, `cron.schedule` / `cron.unschedule`, `net.http_request_queue`, and `net.http_post` now exist.
- No cron job was scheduled and no `net.http_post` request was submitted by this work. Installing the extensions is not evidence of scheduler execution or HTTP delivery.
- The Supabase issue scan initially flagged `pg_net` in `public`. After the schema-placement correction, a fresh issue scan returned zero findings and complete security/performance/health check statuses.
- The `supabase_realtime` publication exists with `puballtables=false`; migration-specific table membership and actual Realtime delivery remain to be tested.
- Auth and Storage relations are owned by the Supabase platform. They must not be replaced with locally fabricated relations in this Supabase-compatible environment.
- The Vault schema/relation and extension exist. No Vault secret values were read or inserted by this work.
- `pg_net` is registered in the `extensions` schema (version 0.20.4); its API objects remain in `net`. The first install briefly registered it in `public`, but after verifying both request and response queues were empty, it was dropped and recreated in `extensions` per current Supabase guidance.

## Migration dependency implications

1. **Auth:** keep real platform roles, Auth relations and helper functions. Add synthetic test identities/factors/sessions only through a disposable Auth path. Validate signed JWT claims, role mapping, MFA and session revocation via actual Auth/PostgREST requests. A hand-written `auth.uid()` function or request-claim GUC is only a narrow SQL fixture.
2. **Storage:** retain real `storage.objects`, `storage.buckets` and helper functions. Use synthetic buckets and objects through the Storage service. Validate policies, ownership, uploads, deletes and cleanup with service requests. Empty fake tables are not an acceptable replacement.
3. **Realtime:** retain the real publication/schema; assert the required NEXO tables are members after migrations, then validate authorization and delivery through the Realtime service. Publication existence alone is not proof.
4. **Vault:** retain the platform Vault relation but keep it empty. Tests that need worker configuration should use an isolated no-secret stub or inert synthetic values. Never copy production secrets.
5. **Cron and pg_net:** initially absent but available and now installed in this disposable project (`pg_cron` 1.6.4 and `pg_net` 0.20.4). Use the real extensions for catalog/DDL compatibility. Keep worker URLs and Vault secrets unset; test scheduling with inert commands and HTTP through a local-only capture path. Actual scheduled execution and outbound delivery remain untested. Do not permit external network calls.
6. **PostgREST pre-request:** absent from both current setting and authenticator role configuration. Test actual PostgREST role configuration and hook execution in an isolated environment. Direct invocation of the NEXO hook does not prove the request hook is wired.

Source migration groupings:

- Auth identity: 83 direct `auth.uid()` hits; Auth user relation: 14 files.
- MFA/AAL: `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql`.
- Session lifecycle/revocation: `20261204065511_nexo_per_session_management_and_revocation.sql`.
- Cron scheduling: `20261201170824`, `20261202052806`, `20261202064310`, `20261202094527`, `20261203080308`.
- Realtime publication/authorization: call and notification migration paths documented in the per-file matrix.
- Storage: posts/media, messaging, stories, conversation albums, broadcast, profile albums, app-update and comment-media paths.
- Vault/HTTP: message-expiry, story expiry, call-provider cleanup and push-dispatch paths.

## Verification boundary and next actions

- The expanded catalog SELECT was executed successfully against the disposable project's PostgreSQL database before and after extension installation (20/29, then 27/29 probes available). The extension installation itself completed successfully through Supabase's migration operation.
- The SELECT body was run through Supabase's SQL execution interface; psql-only `\\pset` client directives were omitted.
- The Python source guard, psql runner, focused friend/group and legacy-feed PostgreSQL suites, migration replay, rollback, teardown/recovery, Auth API/PostgREST request flow, Storage API, Realtime delivery, cron execution and pg_net delivery remain unexecuted.
- The full ordered migration replay remains blocked by the missing authoritative pre-history schema baseline and the unresolved provenance of the tracked-only posts foundation. Do not fabricate bootstrap DDL or migration-ledger rows.
- Keep **Isolated Database Validation and Migration Readiness OPEN**.



## 26 December 2026 — Disposable extension enablement follow-up

- Read-only `pg_available_extensions` inspection showed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available to the disposable project but not installed.
- Installed both extensions only in `NEXO-Isolated-DB-Validation` using the disposable migration `enable_isolated_pg_cron_and_pg_net`. Supabase reported success.
- Follow-up catalog verification confirmed `cron` and `net` schemas, `cron.job`, `cron.schedule(text,text,text)`, `cron.unschedule`, `net.http_request_queue`, and `net.http_post`. The expanded preflight now reports **27/29 probes available**; the only missing probes are the current-session PostgREST setting and the authenticator role-level `pgrst.db_pre_request` configuration.
- No cron job was scheduled and no HTTP request was dispatched. No NEXO application migration was replayed. No production resource was touched.


## 26 December 2026 — pg_net schema placement and advisor recheck

- The first isolated `pg_net` installation registered the non-relocatable extension in `public`, and the Supabase issue scan surfaced one `extension_in_public` warning.
- Before correction, read-only checks confirmed both `net.http_request_queue` and `net._http_response` were empty. No project migration depended on pg_net yet and no worker requests had been submitted.
- Following current Supabase guidance, dropped and recreated `pg_net` with `SCHEMA extensions`. Verification confirmed `pg_net` 0.20.4 is registered in `extensions`, while its API remains in the `net` schema. `pg_cron` 1.6.4 and `supabase_vault` 0.3.2 remain installed.
- Re-ran the targeted catalog check: pg_cron, pg_net, `cron.job`, `cron.schedule`, and `net.http_post` are present; the authenticator `pgrst.db_pre_request` role setting remains absent.
- Re-ran Supabase project issues after the correction: **zero findings**; security, performance and health checks each report complete.
- No cron jobs or HTTP requests were started. The operation changed only the disposable project's extension registration. Production NEXO remains untouched.


## 26 December 2026 — MFA/PostgREST migration-specific platform probe

- Applied the exact tracked migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to the disposable project under the isolated test migration name `isolated_mfa_pre_request_platform_probe`. Supabase reported success.
- Read-only catalog verification confirmed `authenticator` now has `pgrst.db_pre_request=public.nexo_mfa_pre_request`; the restrictive `storage.objects` policy `nexo_require_aal2_for_enrolled_users` exists for `authenticated`; both NEXO MFA functions exist as SECURITY DEFINER functions with empty search_path.
- The platform pre-request role-setting probe is now present. The current-session `current_setting('pgrst.db_pre_request')` probe remains absent because the catalog query runs as the administrative database session, not as the PostgREST authenticator role. Overall: **28/29 probes available**, with that session-scoped probe not applicable to the administrative connection.
- A post-migration Supabase issue scan returned three warning findings: direct RPC execution of `public.nexo_mfa_pre_request()` by anon/authenticated and `public.nexo_mfa_access_allowed()` by authenticated. These are produced by the tracked migration's grants. They require a security/API exposure review; this validation did not modify the source migration or revoke grants because the hook and RLS policy depend on the intended execution context.
- **Boundary:** successful DDL/catalog compatibility only. No signed Auth JWT was sent through PostgREST, no MFA factor was enrolled, no request-hook execution or session enforcement was tested end-to-end, and no Storage upload or Realtime delivery was attempted. This isolated migration probe is not full ordered replay.


## 26 December 2026 — MFA internal-function exposure hardening

### Root cause

The tracked MFA migration placed two `SECURITY DEFINER` functions in the exposed `public` schema:

- `nexo_mfa_pre_request()` must be executable by `anon`, `authenticated`, and `service_role` so PostgREST can run the hook under request roles.
- `nexo_mfa_access_allowed()` must be executable by `authenticated` and `service_role` because the restrictive RLS policies invoke it.

Their direct grants were intentional for those execution contexts, but keeping them in `public` also exposed them as direct RPC endpoints. Supabase's security advisor correctly flagged one anonymous and two authenticated SECURITY DEFINER RPC surfaces.

### Forward-only correction

Added `supabase/migrations/20261226100000_nexo_mfa_internal_function_hardening.sql`. It:

- Creates/restricts the `private` schema and grants only the schema usage required by request/RLS roles.
- Moves both existing functions from `public` to `private` without changing their function bodies or SECURITY DEFINER/search_path properties.
- Restricts `nexo_mfa_access_allowed()` execution to authenticated/service_role.
- Keeps `nexo_mfa_pre_request()` executable by anon/authenticated/service_role for internal PostgREST pre-request invocation.
- Repoints the existing NEXO restrictive MFA policies (including Storage objects) to the private helper.
- Changes the authenticator setting to `private.nexo_mfa_pre_request` and reloads PostgREST configuration.

The historical migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` was not modified.

### Disposable-project execution evidence

Applied the exact new migration to `NEXO-Isolated-DB-Validation`; Supabase returned success. Follow-up PostgreSQL catalog and role checks verified:

- Both functions now reside in `private`, remain SECURITY DEFINER with owner `postgres`, and retain empty search_path.
- `anon` no longer has EXECUTE on the policy helper; authenticated/service_role retain it.
- The pre-request function remains executable by anon/authenticated/service_role.
- `authenticator` now points to `private.nexo_mfa_pre_request`.
- The Storage restrictive MFA policy now calls `private.nexo_mfa_access_allowed()`.
- Direct SQL role-context smoke calls to the pre-request function as anon and authenticated both returned normally; the policy helper returned `true` for a session without a user identity, as designed.

The Supabase security issue scan now returns **zero security findings** with the security check complete.

### Remaining verification limits

This is DDL, ACL, policy-catalog and SQL role-context evidence, not an end-to-end API proof. No signed JWT was sent through PostgREST; no actual API request verified that the private-schema pre-request hook runs after configuration reload. No synthetic Auth user/factor was enrolled, so the AAL2 rejection path remains untested. Storage upload and Realtime behavior remain untested. No production project was accessed or changed.


## 26 December 2026 — CI runner allocation recheck after MFA hardening

- Push-triggered runs for the new migration both failed before runner allocation:
  - Isolated DB validation: `51896178889`
  - Friend/group PostgreSQL integration: `51896178902`
- Both job records show `runner_id=0`, an empty runner name and `steps=[]`. No Python tests, psql runner, fixture, or PostgreSQL service ran.
- The successful disposable Supabase migration/catalog/ACL checks are independent database evidence; they do not substitute for the blocked focused CI suites or signed-JWT PostgREST verification.


## 26 December 2026 — PostgREST request probe blocked by project service restriction

### Request path and evidence

- Confirmed the disposable project remained `ACTIVE_HEALTHY` for database access and PostgreSQL 17.12.0.012. The `authenticator` role retained `pgrst.db_pre_request=private.nexo_mfa_pre_request`.
- Confirmed `pg_net` 0.20.4 is installed in `extensions` and its `net` HTTP worker is available. Submitted a read-only GET to the project's Data API through `net.http_get` using the disposable project's legacy anon JWT. This was a real outbound request from the disposable database, not a direct SQL invocation of the hook.
- A first GET to the PostgREST root returned HTTP 401 with `Invalid API key` and a hint that only a service-role key is accepted for that root endpoint. This response is endpoint-specific and does not establish hook behavior.
- A second GET targeted `/rest/v1/profiles?select=id&limit=0` with the anon JWT. The gateway returned HTTP **402**: `Service for this project is restricted ... exceed_storage_size_quota`. The response was stored as pg_net request ID 2. This means the Data API request was rejected by the platform restriction before a usable PostgREST response could be observed; the hook's execution is therefore **not verified**.
- A read-only aggregate query of `storage.objects` returned 0 objects and 0 bytes from object metadata. This does not explain the platform quota flag or prove that all storage accounting is empty; no deletion, quota reset, plan change, or spend-cap change was attempted.
- PostgREST logs in the inspected 15-minute window contained configuration reload/schema-cache messages but no request record attributable to the two pg_net probes. No signed user JWT or MFA-enrolled identity was used.

### Interpretation and next action

The database connection and SQL execution path remain available, but the project's Data API is currently blocked by the reported storage quota restriction. Do not attempt to bypass the platform restriction with Appwrite, an alternate endpoint, or service-role credentials. Do not upgrade the plan, remove spend caps, delete objects, or otherwise alter quota settings autonomously.

The next prerequisite is owner/platform resolution of the disposable project's `exceed_storage_size_quota` restriction through Supabase project usage/support controls. After the Data API is restored without changing production, repeat the GET using the anon JWT and inspect PostgREST request evidence; then create synthetic Auth user/factor state and verify AAL1 rejection and AAL2 acceptance. Keep all tests in the disposable project.

**Status:** MFA catalog/ACL hardening remains verified; actual PostgREST hook execution and signed-JWT/AAL2 behavior remain blocked and unverified. Milestone remains OPEN. Production was not accessed or modified. No APK build/release occurred.
