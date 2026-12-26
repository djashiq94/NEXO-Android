# Disposable PostgreSQL execution evidence — 26 December 2026

**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Environment:** Existing non-production Supabase project `NEXO-Isolated-DB-Validation`  
**PostgreSQL:** 17.12  
**Execution channel:** Direct SQL execution against the isolated project's PostgreSQL database  
**Production:** Not accessed or modified

## Why this execution route was used

GitHub-hosted Actions jobs repeatedly failed before runner allocation (`runner_id=0`, no steps). The local environment did not provide a PostgreSQL server/client. The isolated Supabase project's PostgreSQL SQL execution endpoint was available even though its Data API remained quota-restricted.

The existing focused test runners intentionally reject remote database URLs. Those protections were not weakened. Instead, the existing fixture SQL, migration/function source and assertion SQL were executed in temporary, dedicated schemas within the isolated project's PostgreSQL database.

## Friend/group push integration

Executed, in one transaction with explicit rollback:

1. `ci/postgres/friend_group_push_fixture.sql`, namespace-isolated.
2. The source-derived smallint and integer overloads of `nexo_notifications_record`.
3. The source-derived `nexo_push_enqueue_to_active_devices` implementation, with the fixture's Vault and HTTP shims kept inside the isolated test schema.
4. `supabase/migrations/20261207090000_nexo_friend_request_group_invitation_push.sql`.
5. `ci/postgres/friend_group_push_assertions.sql`.

All 12 assertion groups completed without a PostgreSQL exception. Coverage includes inbox/push fan-out, per-device idempotency, preferences, reciprocal blocks, inactive/self-event suppression, acceptance routing and deduplication, group-invitation grouping, trigger preservation/removal, helper ACL/security context, and no external HTTP dispatch.

## Legacy-feed privacy integration

Executed, in one transaction with explicit rollback:

1. `ci/postgres/legacy_feed_privacy_fixture.sql`, including a schema-local `uid()` shim driven by the same request-claim setting.
2. The source-derived `nexo_profile_lock_blocks_view` helper.
3. The source-derived `nexo_posts_can_view_post` helper with the same profile-lock guard insertion used by the checked-in loopback runner.
4. `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
5. `ci/postgres/legacy_feed_privacy_assertions.sql`.

All 8 assertion groups completed without a PostgreSQL exception. Coverage includes catalog signature/return contract, profile lock, reciprocal blocks, audience rules, recursive shared-source visibility, discovery redaction, profile-photo visibility, aggregates, owner visibility, inactive/deleted content and authenticated-only RPC grants.

## Isolation and cleanup evidence

- Each suite used a dedicated temporary schema; all `public`, Vault, network shim and Auth references were redirected into that schema.
- Each suite was wrapped in an explicit transaction ending in `ROLLBACK`; no test rows, functions, triggers or schemas were retained.
- One initial friend/group attempt correctly stopped on an assertion caused by a schema-name string not yet being redirected. The corrected rerun succeeded; the same schema could be recreated, proving the failed transaction left no schema behind.
- A post-run catalog query on PostgreSQL 17.12 reported zero residual test schemas, 46 user tables (unchanged from the pre-run count), and zero tables in the production-style `public` schema.
- The test fixture's Vault contained no credentials and the HTTP shim recorded no outbound dispatch call.

## Evidence boundary and remaining work

This is genuine PostgreSQL execution evidence for the focused SQL fixtures and assertions on the isolated Supabase PostgreSQL engine. It is **not** an execution of the original Python/psql loopback runners, a complete Supabase Auth/JWT/PostgREST/Storage/Realtime test, or a full historical migration replay. The schema qualification and isolated Auth shim are test harness adaptations; results must not be represented as proof of production equivalence.

The GitHub Actions runner-allocation issue remains. The database-free Python source regression suite remains unexecuted. The full migration baseline and posts-foundation provenance remain unresolved. The Data API quota restriction still blocks end-to-end PostgREST/API validation.

## Gate status

- [x] Friend/group trigger, inbox and push-queue SQL acceptance executed against disposable PostgreSQL.
- [x] Legacy-feed privacy SQL acceptance executed against disposable PostgreSQL.
- [x] Successful transaction rollback and failed friend/group attempt cleanup checked.
- [ ] Database-free Python source regression suite successfully executed.
- [ ] Full ordered migration replay against an authoritative baseline.
- [ ] Auth/JWT/PostgREST/Storage/Realtime platform integration acceptance.
- [ ] Migration provenance and baseline blockers reconciled.

**Milestone remains OPEN.** No production database changes, live data changes, billing/quota changes, APK build or release occurred.
