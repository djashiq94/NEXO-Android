# Semantic Auth, Storage and Platform Dependency Review

**Status: PARTIAL — selected high-impact dependency chains traced from migration definitions, policies, functions and jobs. Full 113-source call-graph review and runtime validation remain OPEN.**

This review supplements the lexical matrix in [MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md](MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md). A direct-token match is not a complete dependency; a negative token result is not evidence of independence.

## Confirmed source-level dependency chains

| Entry point / migration | Indirect dependency chain | Runtime implication |
|---|---|---|
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql and 20261204065511_nexo_per_session_management_and_revocation.sql | Restrictive public-table, Storage and Realtime policies call the shared nexo_mfa_access_allowed() helper. The helper evaluates auth.uid(), JWT AAL/session claims, auth.mfa_factors and auth.sessions. The later session migration replaces both the helper and pre-request hook definitions with live-session checks. | Needs genuine Auth sessions, MFA factor state, JWT claims and policy evaluation. SQL-only claim shims cannot prove Auth lifecycle or request behavior. |
| 20261204064551_nexo_mfa_realtime_enforcement.sql | Realtime messages restrictive policy calls the shared MFA/session helper; Realtime does not pass through the PostgREST pre-request hook. | Needs Realtime policy evaluation plus authenticated channel join/delivery. A successful REST request does not validate Realtime. |
| 20261226100000_nexo_mfa_internal_function_hardening.sql | Moves both MFA helpers from public to private, repoints named public MFA policies, updates the Storage restrictive policy, and configures authenticator.pgrst.db_pre_request to invoke the private hook. Existing policy references depend on the function object, not a textual schema name. | Needs schema exposure/configuration, role ACL, actual PostgREST hook invocation, and Storage policy checks. Catalog checks alone are insufficient. |
| 20261202000333_nexo_posts_unregistered_media_cleanup.sql | Storage DELETE policy calls nexo_posts_can_delete_unregistered_media(); that SECURITY DEFINER helper uses auth.uid(), storage.foldername(), storage.objects owner metadata, and public.post_attachments to prevent deletion of registered media. | Requires Storage metadata semantics and real Storage API deletion tests with synthetic objects; a PostgreSQL fixture can test only a deliberately faithful metadata/policy substitute. |
| 20261202094527_nexo_stories_foundation.sql | Story creation/view functions inspect Storage object ownership/metadata and call audience/block helpers. A pg_cron job reads vault.decrypted_secrets and uses net.http_post to invoke nexo-stories-expiry-worker. | Requires Storage API/metadata, pg_cron scheduler context, Vault secret lookup and controlled pg_net HTTP capture. Never send requests to production worker URLs or use production secrets. |
| 20261203064624_nexo_push_event_driven_dispatch.sql | Notification triggers/functions enqueue rows and call nexo_push_enqueue_to_active_devices(); that function reads two Vault secrets and calls net.http_post to the push worker. Missing Vault config or HTTP enqueue errors leave queued work for the scheduled fallback. | Requires trigger transaction tests, synthetic Vault secrets and local-only HTTP capture. Queue persistence and worker delivery are separate assertions. |
| 20261202052806_nexo_call_lifecycle_reliability.sql | pg_cron invokes nexo_calls_expire_stale_invitations() directly; the function updates call and participant terminal states. No Vault/HTTP hop appears in this job definition. | Requires pg_cron execution-context and idempotent state-transition tests; does not require a worker secret for this specific expiry job. |
| 20261202064310_nexo_call_provider_cleanup_queue.sql | Call-session terminal-state trigger creates durable cleanup jobs; service-role worker RPCs claim/process the queue. Provider integration is an external worker boundary, not proved by the SQL queue itself. | Validate trigger/queue retry semantics in PostgreSQL, then test the provider worker separately with a disposable provider stub. |

## Security invariant regression corrected

The forward-only MFA hardening migration moves the helper functions to private, but supabase/tests/security_invariants.sql still referenced the old public signatures and expected the hook's old client-role grants.

Updated the invariant source to:
- Resolve both helpers under private.
- Assert that the old public RPC signatures are absent.
- Assert the private hook execute grants for anon, authenticated and service_role (internal PostgREST request-role contract).
- Assert the private policy helper is executable by authenticated/service_role but not anon.
- Assert the authenticator role setting points to private.nexo_mfa_pre_request.
- Exercise the private helper/hook for the existing revoked-session synthetic-claim assertions.

This is a source correction only. The SQL invariant suite has **not** been executed against PostgreSQL or Supabase after the edit.

## Remaining semantic review

1. Trace every SECURITY DEFINER function called by policies, triggers, RPCs and scheduled jobs, including transitive helper calls.
2. Resolve trigger-to-function and policy-to-function edges across the full 112-entry live migration sequence.
3. Review dynamic SQL, extension functions, ownership, grants, search_path, and schema exposure; token scans alone do not cover these.
4. Verify migration-order effects where later migrations replace functions or policies, including the three held tracked-only candidates.
5. Turn each platform edge into a disposable runtime assertion once a usable Auth/PostgREST/Storage/Realtime/Cron/Vault/pg_net environment is available.

## Evidence boundary

- Source files were fetched from GitHub main and inspected; the security invariant file was edited to match the current private-helper contract.
- No PostgreSQL SQL suite, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run as part of this review.
- The disposable Data API remains blocked by the previously observed HTTP 402 exceed_storage_size_quota; hosted PostgreSQL runner allocation remains unavailable.
- No production database, live data, production secret, billing/quota setting, APK or release was touched.
- The active Isolated Database Validation and Migration Readiness milestone remains OPEN.
