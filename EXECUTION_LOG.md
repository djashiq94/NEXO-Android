## 26 December 2026 — Semantic platform dependency review and MFA invariant alignment

- Added docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with source-traced dependency chains for MFA/session policy helpers, Realtime authorization, private MFA hook configuration, Storage media deletion, Stories expiry, event-driven push dispatch, call expiry scheduling and provider-cleanup queues. This is a partial semantic review, not a complete 113-source call graph.
- Identified that supabase/tests/security_invariants.sql still referenced public.nexo_mfa_access_allowed() and public.nexo_mfa_pre_request(), although the forward-only hardening migration moves both functions to private. The invariant source also expected the old public-schema hook grant model.
- Updated the invariant to resolve private helper signatures, assert the old public RPC signatures are absent, verify the intended private hook/helper grants, verify authenticator.pgrst.db_pre_request points to the private hook, and run the existing synthetic revoked-session checks against the private functions.
- Static review of the edited file confirms no old public helper invocation remains; the two public signature strings are intentional absence checks. No SQL test execution occurred because no usable disposable PostgreSQL runtime/runner is currently available.
- README and matrix now link the semantic review and preserve the distinction between source analysis and runtime proof. No production DB, live data, production secret, quota/billing setting, APK or release was touched. Milestone remains OPEN.

## 26 December 2026 — Direct Auth / Storage / platform migration inventory completed

- Reconciled the tracked migration directory: 116 SQL files comprise 112 identities mapped to the live migration ledger, three held tracked-only candidates, and one forward-only MFA hardening migration that is not part of the production ledger.
- Completed direct source-token inspection of 86 previously unclassified files. Together with the earlier 27 rows, the matrix now records 113 sources: all 112 live-ledger-mapped migration sources plus the forward-only MFA hardening migration.
- The completed direct-source table is in `docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md`. This is lexical token evidence only. Indirect dependencies through called functions, triggers, policies, dynamic SQL, and extension behavior still require semantic review; no negative token result is proof of independence.
- Corrected README milestone wording to distinguish the complete direct-token inventory from the still-open indirect dependency and runtime validation work.
- Verification performed: GitHub source fetches for all 86 previously unclassified SQL files and programmatic token matching for Auth users/uid/JWT-MFA-sessions, Storage objects/buckets/helpers, Realtime, Vault, Cron, pg_net and PostgREST hook markers. No database tests, migration replay, PostgreSQL fixtures, Auth/API, Storage or Realtime runtime tests were executed.
- The disposable Data API remains blocked by HTTP 402 `exceed_storage_size_quota`; Tier B PostgreSQL fixtures remain blocked by unavailable hosted runner allocation. The full replay baseline remains blocked by unresolved posts-foundation provenance and missing authoritative base schema.
- No production DB, live data, billing/quota settings, APK, release, or additional branch was touched. Isolated Database Validation and Migration Readiness remains OPEN.

## 26 December 2026 — Auth, Storage and platform dependency matrix checkpoint

- Rechecked the latest repository history; the work remains on main. The separate disposable Supabase project reports ACTIVE_HEALTHY and the latest issue scan returned no findings with security/performance/health checks complete.
- Added docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md. Direct source-token inspection now records 27 unique ledger-mapped migration sources across posts/media, stories, albums, broadcast, notifications, push, calls, MFA/session and cleanup paths.
- The matrix separates Auth identity, MFA/AAL, Storage, Realtime, Vault, pg_cron, pg_net and PostgREST requirements, and states what focused PostgreSQL fixtures can and cannot prove.
- This is explicitly partial: 85 of 112 mapped migration sources remain to be individually scanned; token presence is not a complete semantic dependency graph, and a negative token result does not rule out indirect dependencies.
- Read-only Supabase issue scan returned no issues and all three check families complete. This does not establish Data API availability. PostgREST logs show service configuration/schema-cache reloads but no successful request; the previous /rest/v1/profiles probe remains blocked by HTTP 402 exceed_storage_size_quota.
- No production DB access, synthetic Auth/Storage data, billing/quota change, APK build or release occurred. No PostgreSQL acceptance suite or platform API test was executed.
- Isolated Database Validation and Migration Readiness remains OPEN. Next work: complete the remaining migration source inventory while the owner resolves the disposable Data API quota restriction; then perform genuine Auth/PostgREST, Storage and Realtime tests when the API is available.

## 26 December 2026 — PostgreSQL runtime recovery remains blocked

- Retried the latest isolated PostgreSQL Actions job once. It again completed with `steps=null` and `logs_url=null`; the connector exposed no runner allocation or step diagnostics. The retry does not establish a runtime execution.
- Local host recheck: no PostgreSQL server/client binaries, container runtime, or Python PostgreSQL driver; no apt package candidate; DNS for GitHub and container registries unavailable. Installation or container download is not possible in this host.
- Read-only Supabase account inventory: one organization (`NEXO`), one active project (`NEXO`, PostgreSQL 17.12, ref `ruerfdxpbywfyqtgzopi`), and zero development branches. This is the existing production project; no production SQL/catalog query was issued and no mutation was made.
- No disposable Supabase project is available. Project creation was not attempted: the user must select the organization, then the cost quote must be checked; any nonzero cost requires explicit user approval. No project or branch was created and no charge incurred.
- The read-only platform preflight has no runtime output. Therefore the presence/absence of Auth, Storage, Realtime, Vault, pg_net and PostgREST prerequisites on the native stack remains unverified, and no synthetic replacement set can yet be responsibly selected.
- **Next gate:** user authorization to check/provision a separate disposable project in the NEXO organization only at a $0 quote, or restoration of GitHub Actions runner availability / provision of a user-controlled disposable PostgreSQL runtime. Production remains prohibited as a fallback.
- No production database, live user data, APK build or release was touched. Isolated Database Validation and Migration Readiness remains OPEN.

## 26 December 2026 — Supabase platform catalog preflight added

- Added `ci/postgres/native_supabase_platform_preflight.sql` as a strictly read-only catalog report. It checks required Supabase Auth roles and objects (`auth.users`, `auth.uid()`, `auth.jwt()`, MFA factors and sessions), Storage schema/relations/helper, Realtime schema/publication, Vault schema/relation, pg_net and Vault extensions, and the PostgREST pre-request setting.
- The query only reads PostgreSQL catalogs and a setting. It does not create synthetic roles or platform objects, mutate migration history, or contact any remote service. Missing objects are reported as unavailable; the output is diagnostic and is not a platform compatibility pass.
- Wired the probe into the native disposable runner after its loopback URL is validated and before the allowlisted test databases are created. Added the same diagnostic and source-contract test to the isolated Actions workflow; its ordinary PostgreSQL service is expected to report Supabase-only objects as missing.
- Added `ci/test_native_supabase_platform_preflight.py` to protect the required probes, read-only SQL boundary, and runner/workflow wiring order.
- **Verification:** GitHub source edits committed. No repository checkout-based Python test, SQL execution, GitHub Actions job, native Supabase stack, Auth/Storage/Realtime integration, migration replay, or teardown test was executed here. The Actions runner-allocation blocker remains unresolved; no fresh successful run evidence is available. Do not interpret this source addition as Tier C execution evidence.
- No production database, live data, secrets, APK build, or release was touched. The migration-readiness milestone remains OPEN.

## 21 December 2026 — Fresh replay bootstrap dependency audit

- Inspected the current 112-migration order around the first posts migrations and traced function references into later posts migrations.
- Confirmed a concrete clean-replay dependency gap: `20261201102602_nexo_posts_comments_read.sql` references `public.posts` and `public.post_comments` before the held `20261201120000_posts_foundation.sql` timestamp; `20261205100949_nexo_post_background_styles.sql` invokes `public.nexo_posts_create(text,text)`, which is defined only by the held foundation source. A schema-only bootstrap would therefore be insufficient.
- Designed (not implemented) a separately named local-only pre-history bootstrap prerequisite containing the base posts schema and foundation RPCs required by later migrations, followed by the exact 112 mapped migration order. It must never add a synthetic posts-foundation row to `supabase_migrations.schema_migrations` or be mistaken for production deployment provenance.
- Identified a runner prerequisite to verify: the combined native stack excludes the Auth service, so the database image's availability of `auth.users` / Auth-compatible objects must be explicitly checked; missing prerequisites may only be synthesized inside disposable local test databases.
- Kept the legacy-feed privacy and friend/group migrations as separate post-history acceptance phases. The legacy feed must be hardened before feed acceptance.
- **Verification boundary:** GitHub source inspection only. No bootstrap SQL, PostgreSQL parser, migration replay, cleanup/recovery test, Python guard suite or CI job was executed. No production database operation, APK build or release occurred.
- Next safe task: enumerate all foundation schema/function dependencies consumed by the 112 migrations and verify the native-stack Auth prerequisite contract before implementing the local bootstrap fixture.

---

## 21 December 2026 — Migration-history and replay-readiness audit

- Re-fetched current `main` and reviewed README, execution log, isolated-validation plan, migration reconciliation CSV, tracked-only provenance report, migration source/order audits, the original `posts_foundation` source and its introduction commit.
- Current inventory: **115 tracked SQL files / 115 CSV rows / 112 live-mapped identities / 3 held tracked-only candidates**. All 115 filename prefixes are unique; the 112 mapped sources preserve the reconciled applied order. Earlier 114/2 figures in the source/order audit documents were stale snapshots, so explicit current-inventory addenda were added.
- Confirmed `posts_foundation` was introduced by `a5b0127273f1788e76589a774f78f5454b913650`. Its 12:00 prefix lies between the 10:26 comment-reader migration and 16:06 media ALTER, but no repository deployment workflow/artifact proves it ran. The live ledger scan still has no base posts DDL or foundation RPC definition. The source uses `CREATE TABLE IF NOT EXISTS` and replaces early RPC bodies, including the legacy offset feed; blind replay against the extended schema is unsafe.
- Kept all three tracked-only candidates out of applied-history arithmetic. No migration was replayed, renamed, repaired, or marked applied. No production database or APK was touched.
- **Verification boundary:** GitHub source/history review only. No Python guard suite, PostgreSQL parser, migration replay, cleanup/recovery test, or full CI job executed in this checkpoint. Codespaces quota remains unavailable and prior hosted jobs failed before runner allocation.
- Next gate: recover authoritative posts-foundation deployment provenance or design a separately documented disposable bootstrap; then obtain a usable runner for the focused PostgreSQL suites before attempting full replay.

---

## 21 December 2026 — Native endpoint regression verification

- Executed a temporary isolated Python harness reproducing the committed endpoint validator and all six regression scenarios: **6/6 passed**. This was not a checkout-based execution of the repository test file, so it is limited evidence rather than a full repository test run.
- GitHub Actions run `50738100464` was triggered by the workflow change, but its job failed before runner allocation (`steps=null`). The new CI step therefore did not execute in hosted CI.
- The workflow and test wiring are present on `main`; actual native PostgreSQL acceptance, migration replay, and teardown/recovery remain unverified. No production database was accessed and no APK was built or published.

## 21 December 2026 — Native endpoint regression test wiring

- Follow-up review found that the endpoint URL validator regression test was present in the combined Codespaces runner and in the workflow path filter, but absent from the workflow's actual test steps. This meant a push could trigger CI without executing those six cases.
- Added a dedicated Actions step to run `python3 ci/test_validate_native_stack_database_url.py` and strengthened `ci/test_isolated_database_native_runner.py` to assert the test command remains present in the combined runner.
- The workflow uses a PostgreSQL service on port 5432 for the two focused suites; their separate URL guards explicitly allow 5432. The new native-stack-only validator is not used against that service and keeps its stricter native-port contract.
- Verification status: changes committed; local exact test execution and workflow run are pending. Do not claim CI pass until the workflow actually runs. No production DB operation or APK build.

## 21 December 2026 — Native endpoint guard verification boundary

- The six new endpoint-validator regression cases were executed in a temporary isolated Python harness and passed (6/6), covering accepted native ports, URL normalization, malformed authorities/ports, remote and alternate hosts, invalid scheme/user/database/port, and query/fragment/production-reference rejection.
- A shell syntax check (`bash -n`) passed for the updated combined-runner command structure.
- **Important limitation:** these checks used a temporary harness reproducing the committed validator/test logic; the repository's full test suite and actual Codespaces runner were not executed in this environment. The latest GitHub Actions run (`50737435623`) again failed before runner allocation (`runner_id=0`, empty steps). No PostgreSQL migration or cleanup/recovery runtime result is claimed.
- No production database was accessed, and no APK was built or published.

## 21 December 2026 — Combined native PostgreSQL endpoint guard

- Source review found that the combined disposable runner's inline URL parser did not guard hostname access against malformed bracketed IPv6 authorities. It also normalized the URL after checking host and port without independently requiring the exact admin database path, username, and absence of query/fragment options.
- Extracted validation into `ci/validate_native_stack_database_url.py`. It catches malformed authority/port parsing and accepts only PostgreSQL URLs for the exact `127.0.0.1` host, approved native-stack port range, `postgres` user, and `/postgres` admin database path. Query strings and fragments are rejected.
- Added direct unit regressions for malformed IPv6/ports, remote and alternate loopback hosts, wrong scheme/user/path/port, query/fragment, production reference, and valid default/dynamic native ports. Wired the tests into the combined runner and extended its static ordering guard.
- **Verification boundary:** not executed in this session. The changes are committed source only; do not infer a passing test result. PostgreSQL runtime, migration replay, cleanup/recovery, and Codespaces execution remain pending.
- **Safety:** validation runs before either disposable test database is created. No production database was accessed or modified; no APK was built or published.

## 21 December 2026 — Legacy-feed malformed URL guard hardening

- Follow-up review found the same malformed-IPv6 edge case in the legacy-feed PostgreSQL runner: accessing `urlsplit(...).hostname` can raise `ValueError`, and hostname extraction was outside its parser guard.
- Moved hostname and database-path extraction inside the guarded URL parsing block. The runner now fails closed with its explicit malformed-URL safety message before connecting.
- Added regression cases for malformed bracketed IPv6 authorities and non-numeric ports.
- **Verification boundary:** committed source and regression coverage only. Neither test suite nor PostgreSQL runtime was executed in this environment; hosted runner allocation remains blocked. No production database was accessed, and no APK was built.

## 21 December 2026 — Malformed database URL guard hardening

- Source review found that the friend/group PostgreSQL runner parsed the URL authority before entering its ValueError guard. A malformed bracketed IPv6 authority could therefore escape the intended fail-closed SystemExit path as an uncaught traceback.
- Moved URL parsing, hostname/database extraction, and port parsing into one guarded block. Malformed URLs now stop with a concise safety error before any PostgreSQL connection attempt.
- Added source-level regression cases for malformed bracketed IPv6 and non-numeric ports.
- **Verification boundary:** source changes are committed; the new guard suite and PostgreSQL runtime remain unexecuted because hosted jobs are failing before runner allocation. No test pass is claimed.
- **Safety:** only the exact loopback disposable test database remains accepted; production Supabase is not accessed. No APK build or release was performed.

## 21 December 2026 — Post-fix workflow result

The guard-import fix at `9355c83445bfab2bd15e4a89e8e7dcec60a53778` triggered isolated database workflow run `50733888499`. Its job again failed before runner allocation with `steps=null`; no checkout or test step ran. The fix is source-reviewed and syntax-compiled, but the test suite remains unexecuted.

## 21 December 2026 — Legacy-feed guard import defect fixed

- Source review found that `ci/test_legacy_feed_privacy_postgres_runner.py` referenced `ASSERTIONS` in multiple test methods without importing it from `test_legacy_feed_privacy_postgres.py`. Those methods would raise `NameError` when executed.
- Imported the shared assertion-file path and added an explicit fixture-existence test. The corrected Python source passed a syntax compilation check in the available assistant runtime.
- **Verification boundary:** syntax compilation is not execution of the full guard suite. The actual test methods remain unexecuted because GitHub Actions jobs have failed before runner allocation and no PostgreSQL/Codespaces runtime is attached here.

## 21 December 2026 — Catalog guard CI allocation remains blocked

- The catalog-assertion SQL change (`0a3e33068a89c2d360d301a97db52e68ea8892a1`) triggered both database workflows; the source-guard change (`263bc5efc9b5ef0ff099c8402ed99b3b58c644ac`) triggered isolated validation. Runs `50731364922`, `50731364970`, and `50731381217` all completed as failures with job `steps=null`.
- Confirmed that the workflow path filters include `ci/postgres/**` and both legacy-feed test files. The jobs were created but failed before any step, so this does not indicate an SQL assertion or Python test failure.
- The catalog checks remain unexecuted. Do not retry identical runs until runner allocation is healthy or execute the command in the owner's non-root Codespace.

## 21 December 2026 — Legacy-feed PostgreSQL catalog contract guard

- Added runtime catalog assertions for the pending legacy-feed privacy candidate. The disposable PostgreSQL suite now checks the installed RPC's catalog metadata: STABLE volatility, SECURITY DEFINER, empty search path, two default arguments, and the exact eleven output column names/types.
- Added a source-level guard so removal of these catalog assertions is detected by the legacy-feed runner guard suite.
- **Verification:** not executed. The change is source-prepared only; GitHub Actions database jobs still fail before runner allocation (`steps=null`), and this session has no attached local PostgreSQL runtime. No SQL execution or test pass is claimed.
- **Safety:** no production database was accessed or modified; no APK build or release was performed.

# NEXO — Engineering Execution Log

**Date opened:** 5 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Branch:** `main`  
**Operating rule:** Separate source implementation from build, CI, backend and device verification. Never mark a workstream complete based only on code presence.

## Current verified baseline

- Last CI-verified APK: Build **#771**, version **0.2.3+771**, Actions run [47285720034](https://github.com/djashiq94/NEXO-Android/actions/runs/47285720034), source commit `b9baeaca8482800b5a2a871ebbf671c07fc45833`.
- Current source already includes TOTP MFA/AAL2 enforcement, active-session revocation, registered-device management, security alerts and AES-GCM encrypted local account sessions.
- Latest shared design-system migration and the custom toolbar `statusBarsPadding()` fix are committed but have not been compiled or accepted on a device in this execution.
- Main tree inventory at the start of this execution: 185 tracked files (223 tree entries including directories), 90 SQL migrations, 2 Compose instrumentation test files and 1 JVM unit-test file.
- The existing tests contain 18 test methods: 10 shared design-system tests, 4 profile pin/Reels tests and 4 MFA assurance-gate unit tests. These are not a substitute for live two-account backend acceptance.

## 21 December 2026 — Isolated Database Validation milestone started

- Reconfirmed `main` HEAD at milestone start: `d17cd6a445dd290c9e8e7cd6a2fd65256c811559`. No branch created.
- Began the approved **Isolated Database Validation and Migration Readiness** milestone. Added a dedicated plan and a disposable PostgreSQL acceptance harness for the legacy offset-feed privacy migration. The harness derives the shared audience/block helper and profile-lock helper from tracked migration sources, then applies the candidate migration against synthetic identities in a loopback-only database.
- Added runtime assertions for profile lock, friendship, mutual blocking, public/friends/followers/only-me audiences, recursive shared-original visibility, discovery redaction, aggregates, inactive/deleted posts, pagination compatibility, and authenticated-only grants.
- Added a combined local native PostgreSQL runner and a GitHub Actions workflow for the existing friend/group push integration plus the new legacy-feed integration. These are source additions only until a runner executes them.
- **Verification status:** no PostgreSQL runtime result is claimed for the new legacy-feed harness. Existing friend/group runtime evidence remains the owner-reported 13 December 12-group result; the later repeated-accepted-status case requires rerun. GitHub Actions has previously failed before runner allocation, so a workflow definition is not a test result.
- **Safety:** no production Supabase connection, production credential, migration, schema, trigger, function, ACL, storage object, or live user data was accessed or changed. No APK was rebuilt, signed, installed, or published. No feature work was performed.
- Next: execute `bash ci/run_isolated_database_validation_native_postgres.sh` in the owner's non-root Codespace with Supabase CLI native-stack support, or run the isolated workflow when hosted runners are available. Then resolve `posts_foundation` provenance before attempting any full-history replay.

## 5 December 2026 — Documentation reconciliation and Phase 1 investigation

### Completed

- Reconciled `README.md` with the current product parity report and the eight-priority roadmap.
- Removed the stale claim that Auth MFA, active-session/device management and encrypted local session handling were absent.
- Added an explicit security boundary: account security does not prove E2EE, and no E2EE claim is permitted before implementation and independent assessment of client cryptography and key lifecycle.
- Updated the last verified build snapshot to #771 and refreshed the repository inventory to 185 files / 90 migrations.
- Added [the two-account device acceptance checklist](TWO_ACCOUNT_ACCEPTANCE.md) covering account signup/email verification, TOTP MFA, session revocation, friend requests, follow/unfollow, profile lock, block/restrict, direct/group messaging, message actions, disappearing messages and push notifications.

### Actions/CI investigation

Checked the latest four runs after Build #771:

| Workflow run | Job ID | Job start to finish (UTC) | Runner ID | Steps | Result |
|---|---:|---|---:|---:|---|
| [#942 / 47486883799](https://github.com/djashiq94/NEXO-Android/actions/runs/47486883799) | 145570469352 | 06:02:52–06:02:54 | 0 | 0 | Failure before runner allocation |
| [#943 / 47487008632](https://github.com/djashiq94/NEXO-Android/actions/runs/47487008632) | 145570870294 | 06:04:17–06:04:19 | 0 | 0 | Failure before runner allocation |
| [#944 / 47487011969](https://github.com/djashiq94/NEXO-Android/actions/runs/47487011969) | 145570881289 | 06:04:20–06:04:21 | 0 | 0 | Failure before runner allocation |
| [#945 / 47488390624](https://github.com/djashiq94/NEXO-Android/actions/runs/47488390624) | 145575254190 | 06:20:15–06:20:17 | 0 | 0 | Failure before runner allocation |

- The direct job records report `runner_id=0`, an empty runner name and an empty steps array for all four runs.
- The wrapper has no log URL; downloading #945's job log returns GitHub's `BlobNotFound` response.
- These runs did not check out the repository, restore dependencies, invoke Gradle, compile Kotlin or run tests. They do **not** prove a source-code failure.
- The current workflow requests `ubuntu-latest`. The connected GitHub tools do not expose the account's Actions billing/quota settings, so the exact external cause (for example runner allocation/service or account usage restriction) cannot be identified from the available job metadata. No speculative source edit or runner-label change was made.
- This execution has GitHub repository/Actions metadata access, but no interactive Codespaces terminal or Android emulator-control tool. The Codespaces build and physical-device verification therefore remain unrun.

### Phase 1 status

- [x] Reconcile product parity/security status and update README.
- [x] Inspect current post-#771 workflow job records and distinguish pre-runner failures from build/test failures.
- [x] Prepare manual two-account acceptance cases.
- [ ] Restore a usable hosted runner or run the build in the owner's active Codespace.
- [ ] Run `bash ci/build-apk-codespaces.sh` in the original signing-key Codespace; retain the current installed APK and require the four-ABI publisher verification before any install.
- [ ] Run `testDebugUnitTest` and `connectedDebugAndroidTest` successfully for the latest source.
- [ ] Execute the two-account device checklist and record evidence.

## Next work order

1. Resolve the Actions runner-startup/account-usage blocker or use the original Codespace to perform the JVM build and four-ABI publication.
2. Run the emulator Compose suite, especially shared controls and profile pin/Reels UI.
3. Execute the two-account auth/privacy/messaging/push checklist.
4. Only after Phase 1 has a clean testable baseline, proceed to call reliability, voice-message polish and the E2EE architecture audit. Do not deploy new schema or cryptographic code without a threat model, current Supabase documentation review, SQL/RLS/grant review and verification plan.

## Commit record

- README parity/security reconciliation: `2df1ff4ea9bd2dd7e5be6ab6cb0df8d8b587ea96`.
- README repository inventory/runner diagnosis update: `688daa42da410a27c91eab3f74ea0b84c9f7c9de`.
- The commit creating this execution log is recorded in the GitHub commit history after creation.

### Controlled Actions retry — 5 December 2026

- Retried the failed job for workflow run #945 once through GitHub Actions. GitHub accepted the retry, but run attempt 2 again failed before runner allocation: job ID `145580225679`, `runner_id=0`, empty runner name, zero steps, start `06:38:27Z`, finish `06:38:28Z`.
- No checkout, setup, dependency resolution, Gradle invocation, Kotlin compilation or test ran. Repeated retries are not useful until the hosted-runner/account-usage issue is cleared. No workflow YAML or application source changes were made to mask this external blocker.
- Latest documentation-link commit on `main`: `bd00acd710a6110090c3d83b43c1d22b0f88aa66`.

### Runner-trigger cleanup and diagnostic handoff — 5 December 2026

- Added `docs/ACTIONS_RUNNER_DIAGNOSTICS.md` with the exact failed job/run IDs, runner labels, timestamps, evidence boundaries, and non-spending checks for owner billing/usage and repository Actions policy.
- The public GitHub Status page currently shows Actions operational and no incident reported for 5 December; its 4 December Actions incident is marked resolved. The NEXO jobs failed on 5 December after the reported resolution. This does not exclude a private account/repository-specific restriction.
- Confirmed the two additional documentation commits (#946 and #947) also failed before runner allocation: #946 job `145580153420` and #947 job `145580306941`, both `ubuntu-latest`, `runner_id=0`, empty runner name, zero steps and 1–2 second duration.
- Fixed the repository workflow's push `paths-ignore` list to include `EXECUTION_LOG.md`. README, `docs/**`, CI helpers, devcontainer setup and workflow files are already ignored. `workflow_dispatch` remains enabled. The workflow-only fix is ignored by its own push trigger.
- Updated README's repository inventory to 188 tracked files, 90 migrations and the currently present three JVM/Compose test source files. This count includes the new diagnostics guide and all documentation files.
- No Gradle, Kotlin compile, JVM test, Android emulator test, Codespaces build or device acceptance could be run from this connected session. Latest verified APK remains Build #771 (`0.2.3+771`).

**New commits:** workflow path-ignore fix `2fd6cf9ffc3a3a9c927642c73233b6b0b3d8a133`; runner diagnostics guide `555f2bedb365ffefa23a0a49918d1695f3cc40e4`; README link/inventory refresh `4f01eaf36035adab4598f9cc238870a885dfcb6d`.

**Phase 1 remains blocked** on a usable build environment and owner-controlled device/test accounts. The first outstanding manual diagnostic is to inspect the failed run summary annotation and private-repository Actions usage/policy; do not enable paid usage as a workaround.

## 5 December 2026 — Phase 1 two-account integration coverage (source only)

### Implemented

- Added `supabase/tests/social_messaging_integration_test.ts`, an opt-in Deno integration test using two separate Supabase Auth users and publishable-key clients. The test exercises friend request/acceptance and relationship visibility from both accounts, follow/follower state, direct-message creation/delivery, a persisted message reaction, reply-to-message linkage, sender edit synchronization, delete-for-everyone visibility, disappearing-message expiry scheduling after recipient read, block enforcement and restriction enforcement.
- The suite uses a unique run tag for test message bodies and performs best-effort cleanup in `finally`: it clears the disappearing timer, deletes created messages for everyone, resets friendship/follow/block/restriction relationships between the two accounts, and signs out both test clients. This is intentionally destructive to the pair's relationship state; configure only two dedicated disposable, non-production test users.
- The suite uses authenticated clients with the existing Supabase publishable key. It does not use a service-role or secret key. The deleted-message assertion was aligned with the existing `nexo_messaging_can_view_message()` RLS/privacy helper: delete-for-everyone rows are hidden from message readers, so the recipient must no longer be able to select the row.
- Wired the suite into `.github/workflows/android-debug.yml` after Deno setup. It is skipped automatically unless all six project/account variables are present. The existing `NEXO_SECURITY_TEST_SUPABASE_URL` and `NEXO_SECURITY_TEST_PUBLISHABLE_KEY` repository secrets are reused for the social suite's project/key; add four separate test-account secrets: `NEXO_SOCIAL_TEST_ACCOUNT_A_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_A_PASSWORD`, `NEXO_SOCIAL_TEST_ACCOUNT_B_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_B_PASSWORD`.
- Updated `docs/TWO_ACCOUNT_ACCEPTANCE.md` to document the automation boundary, required secrets and the exact relationship-state reset behavior. The manual test plan remains necessary for push notifications, group chat and real Android UI/device behavior.
- Updated README Phase 1 plan and repository inventory to record the new source test and the owner-only secret setup still outstanding.

### Commits

- Integration test source and RLS-compatible delete assertion: `e36ad1ec19430600f67a50bd4c452db00315052f`, then `f5722ca9e5eb5e6454971d0c0169f0235c0f4abc`.
- CI workflow integration: `d7db9c9b4a9dd6066585fbc55a91f8f8eb4383dd`.
- Manual acceptance instructions: `c3e7251b2b92f42aee4162fc16866d9a835b8ca5`.
- README integration plan, inventory and links: `56e4aae697d377dcb4020561e7e4b1880e6069f6`.

### Verification / remaining Phase 1 gates

- Source is committed. The Deno test has **not** run locally or in Actions; no dedicated Account A/B credentials have been supplied/configured. The Actions runner allocation blocker remains unresolved, and no Gradle or Android emulator run has occurred.
- Do not mark the two-account suite as passed until the four dedicated Account A/B secrets are configured and the live Supabase test is observed passing in a real CI run. Use email-confirmed, active, distinct non-production accounts without enrolled TOTP factors for this suite; the existing separate TOTP test remains responsible for MFA/AAL2 verification.
- Preserve the original installed debug signing certificate. No new APK was built or published; the last verified APK remains Build #771 (`0.2.3+771`).

### CI confirmation after adding the two-account suite — 5 December 2026

- The source push for the test suite triggered run #948 (head `e36ad1ec...`) and the follow-up source push triggered #949 (head `f5722ca9...`). Both jobs used the intended `ubuntu-latest` label but again ended in 1–2 seconds with `runner_id=0`, empty runner name and zero steps. They did not load or execute the new Deno test.
- The final test-source revision uses a recipient-side RLS absence assertion for delete-for-everyone, because the existing `nexo_messaging_can_view_message()` helper intentionally hides globally deleted messages. It also resets a reused direct conversation's disappearing timer to 0 before the timer-specific test.
- Acceptance instructions now require email-confirmed, active, distinct non-production Accounts A/B with no verified TOTP factors enrolled for this suite. The TOTP security integration test remains separate. These new test accounts are intentionally disposable because suite cleanup resets their pairwise relationship state.
- Latest documentation update for this prerequisite clarification: `21203fb3d1d5a9d0a0c9eda17ed8a72fbae47a77`.
- The Deno test is source-committed and wired into CI, but it has not been syntax/type-checked or executed by a runner. Do not mark it passed until the Actions runner is available and the required secrets are provisioned.

## 5 December 2026 — E2EE architecture audit and Supabase security review

### Completed (documentation/audit only)

- Added `docs/E2EE_ARCHITECTURE.md` and linked it from README. It records the threat model, current Android/backend baseline, protocol/library selection gates, account/device identity, key verification, direct/group protocol lifecycle, message/attachment encryption, recovery, server authorization, implementation stages and security test matrix.
- Android source audit confirms `NexoKeystoreCrypto` uses AES-GCM only to protect Supabase Auth sessions at rest via Android Keystore. The current `MessagingRepository`/Chat UI do not call E2EE/key RPCs or encrypt message bodies/attachments; the app Gradle dependencies contain no dedicated E2EE protocol library.
- Read-only inspection of live Supabase project `ruerfdxpbywfyqtgzopi`:
  - `user_encryption_keys`, `conversation_encryption_settings` and `conversation_key_envelopes` each contain 0 rows.
  - All three have RLS enabled, no policies and no direct `anon`/`authenticated` SELECT/INSERT/UPDATE table privileges. Direct client table access is therefore currently default-denied; no grants/policies were added.
  - `messages.body` remains a plaintext-capable text column; `message_attachments` holds ordinary Storage paths and media metadata. The read-only aggregate count at audit time found 23 messages with a non-null body and 5 attachment rows; no message content was selected or logged.
  - Six live `SECURITY DEFINER` key-management functions exist. All six were confirmed `anon_execute=false`, `authenticated_execute=true`; definitions use an empty search path and apply auth/device/membership checks as appropriate. They provide groundwork only; they do not generate/verify client keys or encrypt message payloads. The key-registration RPC checks only key/algorithm string lengths and does not perform identity-key signature/proof-of-possession or algorithm allow-list validation; the revocation RPC does not itself rotate conversation epochs.
  - These live tables/functions were not found in the tracked `supabase/migrations` tree, so treat the database/source migration history as drift to reconcile before changing them.
- A Supabase Security Advisor snapshot reported 40 RLS-enabled/no-policy tables (INFO), 195 authenticated-callable `SECURITY DEFINER` functions (WARN), and Auth leaked-password protection disabled (WARN). These are project-wide linter signals, not proof that every function is vulnerable. The three E2EE tables were independently verified to have no direct client table privileges. The leaked-password protection finding is a separate unchecked auth-hardening item; it was not changed during this audit.
- Documented protocol candidates for evaluation: Signal's asynchronous initial key agreement/Double Ratchet family for direct messages and IETF MLS (RFC 9420/RFC 9750) for groups; no library or protocol has been selected or installed. The libsignal repository itself states external use is unsupported, so any candidate needs licensing, maintenance, Java/Android, ABI and API-stability qualification before production use.
- No production Supabase DDL, grants, policies, encryption flags, key rows, app message code or UI labels were changed.

### Commits

- E2EE architecture/audit scaffold: `3f007e50598446907601cab80fe539413d5520c6`.
- Added project-wide Security Advisor findings: README `0d60b16462666d94396025ee2592d6a2d3b35018`, architecture doc `02c28bea64f68315fb213678384704609f98247b`.
- Clarified key-registration validation limitation: `c16d9c9dcdf2befc7168f43c0f96d77f6f518b6e`.

### Verification boundaries

- This was a read-only database audit plus documentation. No E2EE implementation, migration, key creation, table grant or policy change was deployed.
- The E2EE implementation task remains unchecked. Next required work is a library/protocol qualification spike and migration-history reconciliation after Phase 1 build/device verification is restored.
- The latest Android UI source remains unbuilt; live two-account social/messaging suite remains unexecuted because runs #948/#949 again failed before runner allocation. The latest verified APK remains Build #771 (`0.2.3+771`).

## Final handoff — 5 December 2026

- Current main head before this log append: `98dc26e02b13244c8cf7536e078206b6533d0ee1`.
- Current repository inventory: **190 tracked files**, 228 tree entries, 90 ordered SQL migration files.
- Latest README commit contains the product parity roadmap, two-account test plan, E2EE architecture link, Supabase advisory findings and current CI/build verification boundaries.
- Latest E2EE architecture document commit: `c16d9c9dcdf2befc7168f43c0f96d77f6f518b6e`.
- Latest execution-log update will follow this commit; documentation/log changes remain excluded from Android CI push triggers.
- Latest Actions run remains #949 / `47491333676` (head `f5722ca9...`). Run #948 / `47491236538` and #949 both had `runner_id=0`, empty runner name and zero steps. No Deno, Gradle, Kotlin or emulator check ran.
- Latest verified APK remains Build #771 / `0.2.3+771`. No new APK was built, signed or published in this session.

### Outstanding owner/environment gates

1. Restore GitHub-hosted runner allocation by checking failed-run annotations, private repository Actions usage/budget and repository/organization Actions policy. The connected GitHub tools cannot access private billing/policy details. Do not increase paid spend to work around it.
2. In the original signing-key Codespace, run `git pull origin main` and `bash ci/build-apk-codespaces.sh`; require verified four-ABI publication and matching signing fingerprint. Then run the Android emulator Compose UI suite in an environment with a working emulator.
3. Provision the dedicated non-production Supabase TOTP test account secrets and separate Account A/B social-test email/password secrets. The social test deliberately resets relationships between the two dedicated test accounts; do not use production/personal accounts.
4. Execute `docs/TWO_ACCOUNT_ACCEPTANCE.md` on devices after installing a freshly verified APK.
5. Keep E2EE implementation unstarted until the architecture/library qualification, migration reconciliation, protocol tests and independent review are completed.

**First unfinished implementation priority:** Phase 1 build + two-account acceptance. The source-side live social/messaging test and E2EE architecture audit are prepared, but neither has a passing test result. Mobile OTP and mobile-number recovery remain deferred by the owner.

## Owner-reported Codespaces installation — 5 December 2026

- The owner confirms that the newly built NEXO APK is installed with version name `0.2.3+cs865f505d` and version code `20261205503`.
- The version suffix corresponds to source commit `865f505df4259cc8368784d83b39fe76d23d7f2f`, the main-branch head recorded at the prior execution handoff. Subsequent commits in the current work batch are documentation/test updates and were not part of that installed artifact.
- Update the baseline accordingly: the Codespaces artifact is now owner-reported built and installed. Keep GitHub Actions Build #771 as the last independently CI-verified release/publication workflow. Do not state that the newer APK passed Android emulator, UI suite, live Supabase integration or two-device acceptance without evidence.
- The owner explicitly asked to continue planned implementation without requiring an intermediate APK; the next install is reserved for the consolidated task-completion build.


## 5 December 2026 — Reel publishing lifecycle and short-video dialog resilience

- Extracted a testable `publishNexoReelDraft` coordinator. It uses dependency-injected draft create, private media upload, publish and discard operations.
- A failed upload, false publish response or coroutine cancellation attempts to discard the draft. Cancellation cleanup runs under `NonCancellable`. If cleanup also fails, that exception is attached as suppressed so it does not replace the original failure/cancellation.
- Added `NexoReelPublishLifecycleTest.kt` with six JVM tests: success/no discard, upload failure/discard, publish false/discard, draft create failure/no discard, cancellation/discard/rethrow and cleanup failure does not mask original error.
- Replaced short-video share, repost and report Toasts with persistent in-dialog status text. Successful submissions disable duplicate submission.
- Hardened short-video comment load/send, share conversation discovery, share/repost send and report send: thrown errors are converted into user-visible errors, coroutine cancellation is rethrown, and loading/sending flags always reset in `finally`.
- Removed stale Material action/Toast/LocalContext imports from `NexoShortVideoDialogs.kt`.
- Current Android source tests now contain 58 methods across 9 files (20 design-system Compose, 6 profile Compose, 2 story Compose, 4 MFA JVM, 3 contrast JVM, 6 feed state JVM, 5 Reel validation JVM, 6 sticker catalog JVM and 6 Reel lifecycle JVM). They have not run because GitHub's runner cannot be allocated.
- Repository tree: 200 tracked files and 90 SQL migrations.

**Commits:** `4b16ded07e5fb2473cdebe6c1e5803338d7f599d`, `7f7cee9840bad5158ea7d4f47093d088c29147cd`, `90fb9dd56244bef8598b2fc3d75ef1ede061e7a4`, `abb9539066937591449acf5ca4160bdb91bb56c7`, `17f89c141df1843c81ccc9cf7530bbf05dbee6f4`.

**Verification:** Source only. No Gradle/Android/Deno tests ran; latest GitHub runner failure remains #1024 / `47495443710`, job `145597391426` with `runner_id=0` and zero steps. Installed APK remains owner-reported `0.2.3+cs865f505d` (code `20261205503`); last GitHub Actions-verified APK remains Build #771.


## 5 December 2026 — Expected-event diagnostics race and message notification RPC contract

- Fixed `NexoDiagnostics.expect()`: its delayed callback previously logged `expected_event_missing` unconditionally after it ran, even if the expected event had already been received and removed before the callback acquired the registry lock. The callback now records timeout only when the exact registered Runnable is still the pending value.
- Unified expected-event registry synchronization for expect/received/cancelExpected/clear operations to use the pending map lock. This also prevents an older timeout callback from removing a replacement expectation for the same action/event key.
- Added `NexoExpectedEventTimeoutTest.kt` with four JVM tests covering pending timeout, receive-before-timeout, replacement expectation and idempotence. This resolves the false-positive diagnostic that could show `typing_channel_subscribed` received and still later report it missing. Realtime subscription behavior itself was not modified.
- Investigated the prior `nexo_notifications_record(... integer ...)` function-resolution failure. The tracked migration `20261203055617_nexo_notification_integer_priority_compatibility.sql` is applied in the live migration ledger. Live SQL read-only verification confirms integer and smallint overloads exist, neither is executable by `anon` or `authenticated`, and the message-insert notification trigger calls the helper. No production DDL change was necessary.
- Added rollback-only checks to `supabase/tests/security_invariants.sql` to prevent removal of either notification helper overload, prevent direct client-role execution and ensure the message trigger continues to call the helper.
- Verified short-video dialogs no longer contain Toast calls or LocalContext references; share/repost/report feedback is displayed within the dialog. Comment load/send, conversation discovery, share/repost and report operations now reset pending flags in finally and rethrow cancellation.
- Android test source now contains 62 methods across 10 classes; none of the new tests has a CI pass result due the existing GitHub-hosted runner allocation failure.

**Commits:** `cbe1574380bd77f6215ad8bb492674f040efb9a8`, `1c1687ecb93473b7b189630d257613a8927a5b4b`, `6af8afc0b0d56d856a8f7d164db0cdc98eb538fb`, `e1b969381dacf6457258b3d37fa27ba435f751a2`.

**Verification:** Source and live read-only database contract checks only. No new APK build, Deno/Gradle/Compose test run or device acceptance. Owner-reported installed APK remains `0.2.3+cs865f505d` (version code `20261205503`); last GitHub Actions-verified APK remains Build #771.


### 5 December 2026 — First consolidated Codespaces compile and member-profile correction

- Owner ran `bash ci/build-apk-codespaces.sh` against local source commit `dd54c992f38ba29be642ded436f8e4b7420bd1b7`. Launcher icon resources were restored successfully and `testDebugUnitTest` began, but `compileDebugKotlin` failed before unit tests ran.
- The compiler errors in `OtherUserProfileScreen.kt` showed unresolved helper references (`downloadMemberPhoto`, `formatNexoLastSeen`, `ProfileMessageCard`, `ProfileCount`, `ProfileDetailRow`) plus “private is not applicable to local function” and a missing closing brace. These are consistent with the adaptive two-pane refactor leaving the outer member-profile composable scope open.
- Restored the missing closing scope before the top-level profile helper declarations in `OtherUserProfileScreen.kt`. Fix commit: `73163a5d1b9823dae9850db19dc4e803db8a2aa2`.
- This correction is source-only and has not yet been recompiled. The owner must pull the fix and rerun the build to confirm no further compiler errors. Do not install the failed artifact.
- Added a pure sticker-catalogue/filter module and six JVM search/filter tests. The source test inventory contains 65 methods across 11 classes (28 Compose UI and 37 JVM tests); none of this latest batch is claimed as passed.
- No production Supabase schema or data was changed in this UI batch.



## 5 December 2026 — CI Gradle wrapper alignment

- Updated `.github/workflows/android-debug.yml` so all seven Gradle invocations (dependency diagnostics, JVM tests, emulator UI tests and APK build) use the committed `./gradlew` wrapper. The wrapper pins Gradle 9.5.0, matching the successful Codespaces build path and avoiding dependence on a separately installed global Gradle executable.
- Kept the standard `ubuntu-latest` runner, existing Java/Android SDK setup, signing-key restoration, security tests, emulator suite and APK publication flow unchanged.
- Workflow-only change: the configured `paths-ignore` excludes `.github/workflows/**`, so this commit does not start an unnecessary Android build.
- Latest observed Actions run #1042 (`47503904198`) still failed before runner assignment (runner ID 0, no steps). This source change improves Gradle reproducibility but does not resolve or explain the GitHub-hosted runner allocation restriction.
- Owner reports the Codespaces APK built successfully and is installed. No new CI build, emulator suite, or two-account acceptance is claimed here.


## 5 December 2026 — Feed and Stories typography normalization

- Added explicit NEXO `titleSmall`, `bodySmall` and `labelSmall` typography tokens to the shared theme, with a consistent compact type scale and line heights.
- Migrated feed headings, post/comment body text, metadata, status/error labels and friend-list text from scattered hard-coded font sizes to shared Material typography styles. The feed screen now has no remaining hard-coded `sp` values.
- Migrated Stories headings, loading/metadata/help/error labels and compact story text to the shared type scale. Retained the two intentional 38sp and 25sp text-story display sizes because they are user-authored story presentation rather than ordinary interface typography.
- Static source re-read found no duplicate `style` arguments; the only remaining hard-coded Stories sizes are those two display styles. No backend behavior or data model changed.
- This is source implementation only. Actions runs #1043–#1045 failed before runner allocation; no Gradle compilation, JVM test or Compose UI test ran. Keep the broader design-system migration acceptance unchecked until a real build/test result is available.


### 5 December 2026 — Contextual verification typography pass

- Normalized the email-verification success and failure surfaces in `MainActivity.kt` to the shared headline/body type scale. This removes the last direct font-size overrides in the app shell while preserving emphasis and semantic colors.
- Static source audit of the previously inspected core screens now finds no hard-coded `sp` values in Home/feed, app shell, legal screens, authentication, profiles, messaging, groups, discovery, settings, friends, channels or notifications. Stories retains only its two intentional user-authored text-story display sizes (38sp/25sp); the shared design-system definition owns the remaining type-scale sizes.
- This is source-level verification only. No Gradle/Compose tests have run for this batch because Actions jobs #1043–#1045 failed before runner allocation. Do not mark the overall typography/design-system phase complete until compilation and UI tests pass.


### 5 December 2026 — Feed and Stories spacing-token pass

- Replaced standard 4/8/12/16/24dp feed/story layout gaps and padding with the shared `NexoSpacing` scale where those values represented layout spacing. Kept custom media sizes, story overlay insets and non-standard 6/9dp values unchanged.
- No business logic, navigation, repository calls, authorization or backend schema changed.
- Source changes are committed on `main`; compile and Compose regression checks remain pending because GitHub Actions runner allocation is still unavailable. The phase remains unchecked pending those checks.


### 5 December 2026 — Authentication and legal spacing-token pass

- Migrated standard 4/8/12/16/20/24/32dp padding, spacer gaps and arrangement spacing in `AuthScreen.kt` to the shared `NexoSpacing` tokens. This covers the multi-step registration/login/recovery and MFA-adjacent authentication surfaces without changing form validation, auth calls, legal acceptance rules or navigation.
- Migrated standard spacing in `LegalScreens.kt` to the same shared scale. Custom dimensions and non-spacing component sizes were intentionally left unchanged.
- These changes are source-only; no auth, legal, Supabase or backend behavior changed. Compilation and Compose tests remain pending a working runner/build verification.


### 5 December 2026 — Core navigation screens spacing-token pass

- Applied the shared `NexoSpacing` scale to standard padding, spacer gaps and arrangement spacing in Friends, Discover, Groups, Channels, Messages, Notifications, Settings and Privacy Settings.
- The migration only replaces common layout-spacing values (4/8/12/16/20/24/32dp) in padding, Spacer height and Arrangement spacing. It leaves component dimensions, avatar/icon sizes, media aspect/layout constraints and custom non-standard values intact.
- No data access, auth, privacy rules, navigation destinations or backend behavior changed. Build/Compose verification remains pending due the Actions runner allocation failure; these items are not marked complete until tests run.


### 5 December 2026 — Profile and Messenger spacing-token pass

- Applied `NexoSpacing` to standard padding, spacer-height and arrangement gaps in own/member profiles, profile editing, profile albums, media gallery, featured items, profile timeline and Chat.
- This is a layout-token-only refactor. It preserves profile privacy checks, pin/Reels ordering, message state, realtime subscriptions, media sizing and repository/backend behavior.
- No Gradle or Compose test has run for this batch. The profile/Messenger UI migration remains pending compilation and UI acceptance; no test pass is implied.


### 5 December 2026 — Remaining social, media and security screen spacing pass

- Continued the shared spacing-token migration through Contact QR, messaging read-receipt privacy, image viewer, short-video viewer/dialogs and MFA screens. Standard padding, Spacer gaps and arrangement spacing now use `NexoSpacing` instead of repeated raw dp values.
- Together with the preceding batches, the migration now covers the principal Home, Friends, Discover, Groups, Channels, Inbox, Notifications, Settings, Privacy, Profiles, Chat, Stories, Authentication, Legal, QR, MFA, media-viewer and short-video UI modules.
- Only layout-spacing expressions were changed; media sizing, controls, touch-target dimensions, auth/privacy logic, realtime flows and backend behavior were preserved.
- This remains uncompiled source work. Keep the shared design-system migration and its Compose acceptance unchecked until the complete JVM/Android UI suites can run successfully.


### 5 December 2026 — Toast migration in QR and account-management flows

- Replaced Contact QR copy/disable Toasts with inline success status that shares the existing visible error area and semantic NEXO colors.
- Replaced the three Activity-level saved-account add/switch/remove failure Toasts with the app shell's existing `SnackbarHostState`/`NexoSnackbarHost`, preserving the same failure messages and account operations.
- The remaining Toast calls found in `CallRepository.kt` are tied to RealtimeKit initialization/join failure callbacks and are still a separate call-lifecycle feedback path; they were not mechanically moved because the repository currently receives an Activity and has no Snackbar state contract. Call lifecycle/cleanup behavior was left untouched.
- Source-level change only; build/Compose tests remain pending.


### 5 December 2026 — Shared feedback migration continuation

- The shared Snackbar host now handles saved-account operation failures in the app shell, and Contact QR success feedback is rendered inline rather than as a transient Toast.
- A repository scan still finds three call-provider Toasts in the RealtimeKit SDK initialization/join failure callbacks. These are intentionally left for a call-specific UI event contract so that moving them does not alter the existing call cleanup/timeout lifecycle.
- The feedback-pattern migration is therefore partial; no completion checkbox was changed.


### 5 December 2026 — RealtimeKit call feedback moved into Chat UI

- Added a call-error callback to `launchNexoRealtimeKitMeeting` and routed the three SDK initialization timeout/failure and room-join failure messages to the calling screen's existing `errorMessage` state.
- Chat now displays those failures through its existing in-screen error treatment instead of repository-level Android Toasts. The existing `finishCall()` cleanup calls, call end callback, session cleanup and diagnostic events remain unchanged.
- Removed the remaining Toast dependency from `CallRepository.kt`; the app shell and Contact QR Toasts were already migrated to Snackbar/inline feedback. No Toast calls remain in the inspected UI/call paths.
- Source-level only. The call lifecycle must be recompiled and its failure/cleanup paths re-tested before acceptance; no CI run reached any build step.


### 5 December 2026 — Final inspected Toast path replaced

- Replaced the last Chat image-attachment open failure Toast with an inline error message beneath the preview. The preview remains available and the message is reset when the user retries opening it.
- Follow-up source scan confirms zero `Toast.makeText` calls in `MainActivity.kt`, `ContactQrScreen.kt`, `CallRepository.kt` and `ChatScreen.kt`. Call provider failures now flow through the Chat screen's existing error state; attachment-open failures stay local to the attachment preview.
- This closes the Toast migration for the inspected account, QR and calling paths. It is still source-only and must be compiled/tested with the rest of the batch.


### 5 December 2026 — Codespaces release builder aligned to Gradle wrapper

- Updated `ci/build-apk-codespaces.sh` to use the repository's committed `gradlew` wrapper for JVM tests, clean APK assembly and Gradle daemon shutdown. Removed reliance on `$HOME/.local/gradle/gradle-9.5.0/bin/gradle` from the release script; Android SDK setup remains unchanged.
- The Android Actions workflow and Codespaces release script now both use the same repository-pinned Gradle 9.5.0 wrapper. This reduces environment drift between local/online builds.
- This change does not alter signing, ABI packaging, manifest versioning or Supabase APK publication. The script has not yet been executed against the latest source; compilation and publication remain unverified.


### CI status after consolidated UI/feedback source batch — 5 December 2026

- Latest code-triggered Android Actions run inspected: #1079 (`47505924423`), head `286926c910eeedf2f9f52c6943e6499f9689078b`. The build job completed as failure with no steps, so it did not run checkout, Gradle, Kotlin compilation, JVM tests, emulator tests or APK publication.
- The following Codespaces builder and documentation changes are excluded by the workflow's existing `paths-ignore`; no unnecessary Android build was triggered for those changes.
- Current `main` head: `bf08c6ee6de5b9895b559de1eabbb15b42e1614a`. Both Android Actions and `ci/build-apk-codespaces.sh` now reference the committed Gradle wrapper; source/UI changes remain pending a fresh Codespaces compile and tests.


### 5 December 2026 — Profile-lock timeline authorization gap fixed

- Live read-only inspection found that `nexo_posts_get_member_profile` did not call `nexo_profile_lock_blocks_view` at its own authorization boundary. A deeper inspection confirmed its final per-post predicate, `nexo_posts_can_view_post`, already called the profile-lock helper, so no exploitable timeline bypass was confirmed. The explicit RPC-level guard was added as defense in depth and to make the endpoint's profile-level authorization obvious.
- Added the missing helper guard before profile-visibility evaluation. Owners retain access to their own timeline; a locked profile remains viewable by accepted friends according to the helper's policy, while blocked users and non-friends are denied.
- Applied Supabase migration `20261205095850_nexo_profile_timeline_lock_enforcement`; confirmed the migration is present in the project's migration history and the deployed function definition contains the guard.
- Extended the dedicated two-account Deno social integration suite to snapshot and restore Account A's profile privacy, temporarily enable a public locked profile, create a unique public test post, assert the owner can read it and a non-friend cannot, and delete the fixture immediately. A final cleanup fallback restores the original privacy values and removes any remaining fixture. This is acceptance coverage for the end-to-end rule, not evidence that the pre-migration per-post helper was bypassable.
- Live two-account execution remains pending dedicated non-production CI credentials. No personal/production accounts were used and no profile privacy values or post data were changed during this audit.
- Supabase critical security checks currently report no findings. Warning-level Auth/RLS performance and SECURITY DEFINER execute notices remain under review; the latter require per-function authorization review rather than blanket revocation of intentionally exposed authenticated RPCs.


### 5 December 2026 — Foldable posture foundation and profile book layout

- Added the stable Jetpack WindowManager 1.5.1 dependency and a lifecycle-aware Compose provider that observes separating folding features through `WindowInfoTracker`. It classifies book, tabletop and flat postures, converts hinge bounds from pixels to dp using the current display density, and exposes the compact posture model through `LocalNexoFoldLayoutInfo`.
- Wrapped the app root in the provider without changing auth/session or navigation state.
- Updated the shared profile two-pane component: in book posture it uses a 600dp minimum breakpoint instead of 840dp and reserves at least the hinge width between the primary and secondary panes. Existing phone and non-foldable tablet breakpoints are unchanged.
- Added four JVM tests for non-separating folds, vertical/book posture, horizontal/tabletop posture and flat dual-screen behavior.
- Source changes are committed on `main`. Build/JVM/Compose execution remains pending because recent Actions jobs failed before runner allocation; this foldable work is not marked verified. Tabletop-specific video/control placement, hinge-coordinate layout assertions and two-pane evaluation on feed/community screens remain open.
- API reference: Android Developers, [Make your app fold aware](https://developer.android.com/develop/adaptive-apps/guides/foldables/make-your-app-fold-aware) and [Jetpack WindowManager releases](https://developer.android.com/jetpack/androidx/releases/window).


### 5 December 2026 — Shared screen-state migration continuation

- Migrated Channels screen loading, empty results, retryable errors and publisher-list loading to the shared NEXO state components.
- Migrated Group publisher/member detail loading to the shared loading state while preserving the existing list/empty content.
- Migrated Discover incoming-request loading/empty and member-search loading/empty/initial guidance to shared states. Per-action failures remain visible in the existing inline error region so request/follow/unfriend flows are not coupled to a generic retry action.
- Migrated Settings notification-preference loading and failure/retry to shared states.
- Migrated Contact QR generation and failure/retry in the QR dialog to shared loading/error components; the retry action reuses the existing guarded QR-load function.
- No repository, auth, privacy, navigation or backend logic changed. These source-only UI changes remain pending Compose/JVM verification.


### 5 December 2026 — Foldable layout sizing tests

- Extracted the profile two-pane breakpoint and hinge-gutter decisions into pure helpers so they can be tested independently of Compose rendering.
- Expanded `NexoFoldableSupportTest` to eight JVM tests: posture classification for flat/book/tabletop, a reduced 600dp profile two-pane breakpoint in book posture, preservation of the 840dp default on flat devices, and hinge gap sizing with both wide and narrow hinge bounds.
- These are source-level tests only; they have not executed because the current Actions run fails before runner allocation.


### 5 December 2026 — Profile-lock pinned-post acceptance coverage

- Extended the dedicated two-account Deno integration suite: Account A snapshots its current pinned post, temporarily enables a public locked profile, creates a unique public post and pins it. The test verifies Account A can read its own pinned post while Account B (a non-friend after pair reset) cannot retrieve it through `nexo_profile_pinned_post_get`.
- The test restores the original pinned post (or clears the temporary pin if none existed), restores the original profile visibility/lock values, and deletes the temporary post. Cleanup fallback handles assertion or RPC failures after the snapshot.
- The suite still requires the dedicated non-production account secrets in GitHub Actions; it has not been executed live. Reels authorization and friend/blocked-user acceptance remain outstanding.


### 5 December 2026 — Two-account profile-lock relationship matrix

- Expanded the live social integration suite to cover four viewer states against Account A's profile: owner access, non-friend denial under profile lock, blocked-user denial with profile lock disabled, and accepted-friend access while profile lock is enabled.
- The friend case now verifies profile details, timeline post and pinned-post visibility; the blocked case verifies profile details and timeline denial even for a public profile/post.
- Each temporary public post is tagged with the unique test run ID and deleted immediately; the owner's prior privacy values and pinned post are restored. The final cleanup fallback restores privacy/pin state, removes remaining test posts, and resets the account pair.
- This extends the test source only. It still requires the dedicated non-production credentials and a functioning Actions runner for live execution. Reels/media authorization acceptance remains outstanding.


### 5 December 2026 — Accessibility touch-target regression coverage

- Extended the shared design-system Compose UI test for `NexoIconActionButton`: it now asserts the action's spoken label is exposed and its semantics bounds are at least 48dp wide and 48dp high.
- Static source audit across 20 high-traffic app screens found no `contentDescription = null` within the inspected `IconButton`, clickable, combined-clickable or shared icon-action contexts. Decorative icons remain allowed to omit descriptions.
- The source audit and test additions do not replace device TalkBack, keyboard/focus-order or large-font acceptance. Those remain open, and the new UI assertion has not executed because CI runner allocation is failing.


### 5 December 2026 — Facebook-style text background posts

- Added six text-only post backgrounds (Sunset, Ocean, Violet, Mint, Rose and Midnight) with a live preview in the Home composer. Background mode is available only when no media is attached and the draft is at most 280 characters; switching to media or exceeding the limit clears the style selection. Existing 5,000-character text posts and media posts are unchanged.
- Added a separate `post_background_styles` metadata table rather than embedding style markers into user-authored content. The table has RLS enabled and no direct anon/authenticated table grants.
- Added `nexo_posts_create_with_background` to validate the short-text limit, audience and preset allowlist, then create the post and metadata in one transaction. Added `nexo_posts_get_background_styles` to return styles only for posts the authenticated viewer is already allowed to see.
- Android post models now carry optional `backgroundStyle`; feed, member timeline and notification-post loads hydrate styles in one batch. Metadata lookup failure falls back to plain text rather than breaking feed loading. Home feed and profile timeline cards render the selected background.
- Added three JVM tests for unique/allowed preset IDs and unknown-style handling.
- Applied migration `20261205100949_nexo_post_background_styles` to the connected Supabase project and confirmed it is recorded. Verified both RPCs are executable by authenticated users only, not `anon`, and use an empty search path. Supabase critical security checks report no findings.
- Android compilation, JVM tests and Compose UI tests remain pending; GitHub Actions runner allocation has continued failing before any build steps. This feature is committed source and backend work, not yet present in a verified APK.


### 5 December 2026 — Tabletop short-video layout

- Added a tabletop posture layout to the short-video screen. The snap-scrolling video viewport stays in the upper pane; the lower pane presents the selected creator and caption, while existing mute/like/comment/share controls remain in the video pane.
- The separator uses at least the physical horizontal hinge height (or a 24dp minimum on crease-style folds), keeping media and text away from the hinge band. Flat/book layouts remain unchanged.
- This is an initial posture-aware split using balanced panes. Exact window-coordinate alignment against off-center hinge bounds and device/emulator acceptance remain open; no build or UI test has run for this change.


### 5 December 2026 — Background metadata privacy integration coverage

- Extended the two-account social integration suite to create a temporary public background post through `nexo_posts_create_with_background`, confirm the owner can retrieve its style metadata, and confirm a non-friend who can view the public post can retrieve the style.
- The test then blocks that viewer and verifies the metadata RPC no longer returns the background style for the blocked account, even though the underlying post is public. The test post is included in the suite's existing cleanup fallback and is deleted after the block assertions.
- This validates that background metadata cannot bypass the post visibility/block policy. The live suite remains pending dedicated non-production credentials and a functioning Actions runner.


### 5 December 2026 — Security integration suite source audit

- Re-audited `supabase/tests/security_integration_test.ts` against the README checklist. The existing live suite covers TOTP factor enrollment, challenge and verification; AAL1-to-AAL2 assurance transitions; rejection by Realtime presence, PostgREST, Storage and the calling Edge Function at AAL1; successful AAL2 use; per-session revocation; rejection of the revoked token by Realtime, Storage, PostgREST and calling; and confirmation that the active primary session remains valid.
- Updated the README to distinguish source implementation (complete) from live CI execution (still pending). The suite requires a dedicated non-production MFA test account and cannot safely use a personal or production account.
- No live credentials were used or changed during this source audit.


### 5 December 2026 — One-level threaded post replies

- Added nullable `post_comments.parent_comment_id` with a self-referential cascade FK and a thread-order index.
- Added `nexo_posts_add_comment_reply`, which first verifies the viewer can access the post, accepts only active top-level parent comments belonging to that post, delegates body validation and comment creation to the existing comment RPC, then links the new reply to its parent. Added `nexo_posts_get_comments_threaded` to return parent IDs and order each reply after its parent while rechecking post visibility.
- Android now decodes `parent_comment_id`, loads comments through the threaded RPC, supports Reply/Cancel reply in the existing comment dialog, indents replies, and routes submissions through the reply RPC. Closing the dialog clears the reply target.
- Extended the two-account social integration suite to create a parent comment as Account A, reply as accepted friend Account B, and assert the threaded read returns the correct parent-child relationship. The test fixture is attached to a temporary post that the suite deletes during cleanup.
- Applied migrations `20261205101554_nexo_nested_post_comment_replies` and `20261205101657_nexo_comment_reply_visibility_guard`. Verified both new RPCs are executable by authenticated users, not `anon`, and use an empty search path.
- Android/ Deno integration execution remains pending a working runner and dedicated non-production credentials. Comment reactions, media attachments, full pagination and moderation remain open.


### 5 December 2026 — Codespaces Kotlin compile fixes

- Fixed the missing Compose `Modifier.height` import in `ChannelsScreen.kt`, used by the shared publisher-loading state.
- Added the Compose `sp` unit import to `MainActivity.kt` and changed the fractional NEXO wordmark letter-spacing literal from `Double` to `Float` (`-0.6f`), matching the supported `TextUnit` extension receiver.
- These are compile-only corrections; UI dimensions and visual intent are unchanged. The exact Codespaces build command must be rerun to verify compilation, JVM tests and APK assembly. No successful build is claimed by this source commit.



### 5 December 2026 — Comment reactions and reply-count consistency

- Added the private `post_comment_reactions` table with a unique `(comment_id, user_id)` key, a seven-reaction allowlist, RLS enabled and no direct `anon` or `authenticated` table privileges.
- Added `nexo_posts_toggle_comment_reaction` and `nexo_posts_get_comment_reaction_summaries`. Both are `SECURITY DEFINER` with an empty search path, callable by authenticated users only, and use `nexo_posts_can_view_post` plus active-comment/parent checks. Summary reads expose aggregate counts and only the current viewer's own reaction, not other members' reaction identities.
- Added a follow-up lifecycle migration that serializes per-member/per-comment toggles with a transaction advisory lock, locks the active comment row during the write, and removes reaction rows when a comment or its parent post is soft-deleted.
- Live database verification confirmed RLS is enabled, direct table read/write grants are absent, and both RPCs have `anon_execute=false`, `authenticated_execute=true`, with an empty search path. The migrations are applied to Supabase project `ruerfdxpbywfyqtgzopi`.
- Added seven reaction options to the Android comment UI, repository toggle handling, viewer reaction/count hydration in threaded comment reads and per-comment in-flight protection. Fixed the existing reply submission path so both Home and profile timelines route through the same optimistic comment-count flow; profile timeline counts now increment for root comments and replies.
- Added three JVM tests for the reaction catalogue and extended the two-account social integration test to cover reaction add/change/remove, allowlist rejection, aggregate identity privacy, direct-table access denial and rejection of reactions on a soft-deleted reply.
- Updated `README.md` and `docs/FEATURE_SCHEMA_GAPS.md` to distinguish completed reaction implementation from pending media attachments, cursor pagination, moderation and live acceptance.
- **Verification status:** Supabase migrations and read-only privilege checks passed. Android JVM/Compose tests and APK assembly have **not** been rerun for these new source commits. The Deno two-account test has source assertions only and remains unexecuted because dedicated non-production account secrets are not configured. The latest owner-reported Codespaces build at commit `43d5afadbdd020b03c72b9b046647d9a35920880` predates this feature.
- **Security Advisor note:** the project still reports the general authenticated-callable SECURITY DEFINER linter warning (affected functions include the new authenticated-only RPCs) and the pre-existing leaked-password protection warning. No blanket privilege revocation or Auth configuration change was made; the new RPC grants and RLS boundary were individually inspected.


### 5 December 2026 — Private photo/video/GIF comment attachments

- Created a dedicated non-public `nexo-comment-media` bucket (25 MiB maximum; JPG, PNG, WebP, GIF and MP4 only), separate from the post-media bucket whose Storage policies are bound to post ownership.
- Added `post_comment_attachments` with RLS enabled and no direct client table grants. Added authenticated-only `nexo_posts_register_comment_attachment` and `nexo_posts_get_comment_attachments` RPCs, plus Storage RLS helpers for uploading only to an active comment authored by the caller, reading only while the original post/comment remains visible, and deleting owned/moderated media. Every exposed RPC/helper uses an empty search path; the service-role orphan lookup is not executable by anon/authenticated.
- Added cleanup queue triggers for comment soft deletion (including its direct replies) and parent-post soft deletion. Added `nexo_comments_get_orphan_media_paths`, callable only by `service_role`, to find unregistered uploads older than one hour.
- Extended the existing `nexo-message-expiry-worker` to remove queued comment-media objects through the Storage API, delete their metadata and queue records only after successful file removal, and sweep abandoned uploads. Deployed Edge Function version 9 with JWT verification enabled. Verified the existing `nexo-message-expiry-cleanup-every-five-minutes` cron job is active at `*/5 * * * *`.
- Added Android media selection and validation for one attachment per comment, an image/GIF preview and remove action, repository upload/registration with best-effort rollback, signed-URL hydration, inline image/GIF rendering and external MP4 playback handoff. The server schema accepts up to four media records per comment; the first Android composer pass intentionally exposes one picker item.
- Added three JVM tests for media MIME/size rules and extended the two-account Deno suite to cover accepted-friend upload/read, signed URL issuance, direct metadata-table denial, blocked-viewer denial and inaccessible media after comment soft deletion. The test tracks its uploaded object for cleanup.
- Live SQL verification confirmed the bucket is private with the configured 25 MiB and MIME limits; both metadata/cleanup tables have RLS enabled and no anon/authenticated direct SELECT/INSERT grants; registration/read RPCs are anon-denied and authenticated-executable with empty search paths; orphan lookup is service-role-only; upload/read/delete Storage policies and both soft-delete triggers are present and enabled.
- **Verification status:** both migrations applied successfully; Edge Function v9 is ACTIVE; the five-minute cron is active. The Deno two-account suite and Android JVM/Compose tests/build have not been executed for these new changes. Dedicated non-production test-account secrets remain unavailable; do not substitute personal/production accounts. The last owner-reported Android build at commit `43d5afadbdd020b03c72b9b046647d9a35920880` predates the reaction and media changes.


### 5 December 2026 — Stable comment pagination and comment moderation reports

- Added `nexo_posts_get_comments_threaded_cursor(p_post_id,p_after_created_at,p_after_comment_id,p_limit)`. It validates paired cursor values and page size, requires current post visibility, pages only active root comments in deterministic `(created_at,id)` order, and returns each selected root with its active direct replies. The continuation cursor always points to the last selected root, so pages do not split parent/reply groups. Added partial indexes for active root and reply ordering.
- Added `nexo_content_submit_comment_report` and `nexo_content_withdraw_own_comment_report`. Submission requires an active account, supported report reason, details <= 1,000 characters, active visible post/comment/parent, and a reporter who is not the comment author. A partial unique index prevents duplicate reports per reporter/comment. Withdrawal can delete only the caller's own pending comment report; reviewed/dismissed reports are not withdrawable.
- Added `nexo_moderation_get_comment_reports`, callable only after a platform-admin check inside the RPC, to return comment-specific rows from the existing `content_reports` review lifecycle. `content_reports` has RLS enabled and no direct `anon`/`authenticated` SELECT or INSERT grants; the app only uses authenticated RPCs.
- Wired cursor paging and a Load older comments control into the Home/profile feed comment dialog and the Reels comment dialog. Both retain the existing offset-based read function for compatibility. Reels comment UI now supports one-level replies, reaction selection and report entry; Home/profile comment UI supports the same report action and existing media composer.
- Added the comment report dialog and repository submit/withdraw APIs. The report queue is available via the platform-admin-only RPC; a full in-app admin moderation dashboard remains open.
- Extended `supabase/tests/social_messaging_integration_test.ts` source to verify a page limit of one root returns both that root and its reply, the next page returns the next root, incomplete cursors are rejected, Account B can report Account A's comment, duplicate and self-reports fail, direct report-table reads are denied, and the pending report can be withdrawn. The test registers a cleanup retry so failed test runs do not intentionally leave pending reports.
- Live SQL verification confirms the cursor/report/withdraw functions have `anon_execute=false`, `authenticated_execute=true`, and empty search paths; `content_reports` RLS is enabled with no direct authenticated/anon read or insert privileges. The comment report listing RPC is authenticated-executable at the grant layer and still enforces platform-admin authorization in its function body. The two new cursor indexes and two report indexes exist.
- Updated `README.md` and `docs/FEATURE_SCHEMA_GAPS.md` to reflect cursor paging and comment reporting as implemented, while leaving admin dashboard UI, live acceptance and current-branch build verification open.
- **Verification status:** SQL migrations applied successfully and privilege/index checks passed. Deno integration assertions and Android source changes have not been executed. GitHub Actions run #1165 for source commit `7419ddf4beed037991e9791ce567e3f7cbdbee1e` failed before any job steps (`steps: null`, no job log URL), matching the earlier runner-startup failure; this is not a Kotlin compile diagnostic. Latest owner-reported Codespaces build remains commit `43d5afadbdd020b03c72b9b046647d9a35920880` and predates comment reaction/media/pagination/reporting changes.


### 5 December 2026 — In-app comment moderation panel

- Added the `NexoCommentModerationReport` model and repository methods for the server-side platform-admin check, filtered comment-report loading and review transitions.
- Added `NexoCommentModerationDialog` with status filters (all, pending, reviewing, resolved, dismissed), paging in batches of 50, report snapshots/details, moderator notes and Review/Resolve/Dismiss actions. Review operations call the existing `nexo_moderation_review_content_report` RPC, preserving the audit path rather than writing report rows directly.
- Added a Settings > Administration > Comment moderation entry only when `nexo_moderation_is_platform_admin()` returns true. The capability check is keyed to the current auth user ID and resets the dialog on account switches. Server-side list/review functions independently enforce platform-admin access; the hidden Settings item is not treated as the security boundary.
- Confirmed `nexo_moderation_is_platform_admin`, `nexo_moderation_get_comment_reports` and `nexo_moderation_review_content_report` are executable by authenticated users only and have empty search paths; list/review functions check admin status internally.
- Updated README and feature schema gap documentation. The complete comment system remains pending live two-account acceptance and current-branch JVM/Compose/APK verification; no compile success is claimed for the new Settings panel.
- GitHub Actions run #1169 for source commit `8210d7acceefa967fe21c8f88dbef9d631d1c994` ended before any job steps (`steps: null`, no job log URL), so no compiler diagnostics were produced.


### 5 December 2026 — Privacy-checked original-post story sharing

- Added `stories.shared_post_id` referencing `posts(id)` with `ON DELETE CASCADE`, the `post_share` story type and a check constraint requiring reference-only storage (no copied media path or MIME type). Existing text/image/video story shape and audience checks remain intact.
- Added authenticated-only `nexo_stories_create_post_share(p_post_id,p_caption,p_visibility)`. It requires an active account, valid story audience/caption and current permission to view the original post before inserting a story reference.
- Replaced `nexo_stories_can_view` so a story-share row is visible only when the caller is the authenticated viewer, the story audience permits them, and `nexo_posts_can_view_post(shared_post_id)` still permits access. This intersects the story audience with the original post's current privacy, profile-lock, block and deletion rules. Story feed preview fields are returned only after this combined authorization passes. A hard-deleted source post removes its story references.
- Expanded `nexo_stories_feed` with the referenced post ID, original author, text, creation time and audience. Re-granted authenticated execution to the visibility and storage-path helpers (anonymous execution remains denied). The `stories` table retains RLS and no direct anon/authenticated read/insert grants.
- Added `StoriesRepository.createPostShareStory` and optional source-post metadata on `NexoStoryRow`. Added “Share to your story” on own/other post menus, an optional caption, public/friends/followers audience choice and explicit UI explanation that original post access always applies. The Stories strip uses a distinct shared-post tile; its viewer renders an attributed original-post preview and an “Open original post” action that returns to Home's regular highlighted feed path.
- Added a two-account integration-test source: Account B shares Account A's public post, both authorized members receive the reference preview, then Account A changes the source to `only_me`; Account B's story feed must stop returning the story while Account A (the original author) can still see it. A further assertion verifies B cannot create a new story share after source access is revoked. Temporary story cleanup is included.
- Added a Compose UI test for the shared-post story preview and original-post navigation callback.
- Live database verification confirmed `stories` RLS is enabled with no direct anon/authenticated SELECT/INSERT grants; `nexo_stories_can_view`, `nexo_stories_can_view_storage_path`, `nexo_stories_create_post_share` and the expanded `nexo_stories_feed` are executable by authenticated users, denied to anon, and use an empty search path. `stories_media_shape` and `stories_story_type_check` now explicitly admit reference-only `post_share` rows. The story share migrations and explicit helper-grant migration applied successfully.
- **Verification status:** SQL migrations and privilege checks passed. The Deno two-account story test and new Compose UI test have not been executed; the Android JVM/Compose test suite and APK build remain unverified for current `main`. The last owner-reported Codespaces build at commit `43d5afadbdd020b03c72b9b046647d9a35920880` predates recent comment and story implementations.


### 5 December 2026 — Home feed cursor pagination

- Added authenticated-only `nexo_posts_get_feed_cursor` for `all` (Recommended), `latest`, `friends`, `following` and `favorites`. Chronological scopes use a deterministic `(created_at, post_id)` keyset. Recommended uses favorite-author priority, show-more/show-less feedback priority, the existing relevance score formula and deterministic timestamp/ID tie-breakers.
- Added a `ranking_as_of` snapshot to the Recommended continuation token, freezing the recency component across pages. The cursor must include all ranking fields and the snapshot together; non-recommended scopes accept only timestamp and post ID. Page reads fetch one extra record and return `page_has_more` plus the last selected row's cursor.
- Added a composite partial index on active, non-deleted posts `(created_at DESC, id DESC)` for chronological seek pagination. Existing favorites/feedback primary keys preserve one priority record per viewer/member or viewer/post.
- Added Kotlin `NexoFeedCursor`, `NexoFeedCursorRow` and `NexoFeedCursorPage` models, scope-specific cursor validation and `PostsRepository.loadFeedCursor`. It preserves coroutine cancellation, hydrates the existing text-background metadata and ignores ranking tuple fields for chronological feeds.
- Replaced Home `LiveFeedScreen` offset-based paging with the cursor page API and server `has_more` flag. Refresh clears old cursors; a failed refresh leaves older rows visible but disables stale continuation rather than accidentally paging another scope. The old offset method remains for compatibility with other callers.
- Added `NexoFeedCursorTest` for Recommended/chronological cursor shape, invalid tokens and post mapping. Extended the two-account integration-test source to advance Friends and Recommended pages, confirm distinct results, verify the Recommended ranking snapshot is returned/carried, and reject incomplete ranking tuples. These tests are source-only and have not been executed.
- Supabase migrations `20261205123009_20261205170000_nexo_feed_cursor_pagination`, `20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot` and `20261205123349_20261205172000_nexo_feed_cursor_index` were applied. The final function signature adds `p_ranking_as_of`; the older pre-snapshot overload is dropped. The function is `SECURITY DEFINER`, empty `search_path`, and authenticated-only.
- Updated README and `docs/FEATURE_SCHEMA_GAPS.md`. **Verification:** migrations accepted by Supabase; no Android JVM/Compose test or APK build has been run for the changes after commit `43d5afadbdd020b03c72b9b046647d9a35920880`. GitHub Actions previously failed before steps due runner allocation, so it does not provide compiler diagnostics. Two-account test secrets are still not configured.


### 5 December 2026 — Story reactions, private replies and response notifications

- Added `story_reactions` with one current reaction per member/story and an allowlist: like, love, haha, wow, sad and angry. Added `story_replies` with a 1,000-character text limit. Both tables have RLS enabled and no direct grants to anon/authenticated; interaction is only through authenticated SECURITY DEFINER RPCs with empty search paths.
- Added `nexo_stories_set_reaction` and `nexo_stories_get_reactions`. They require `nexo_stories_can_view` at call time, return per-reaction totals and the viewer's own selection, and remove a reaction when null is supplied. New/replaced reactions notify the story owner using the existing `nexo_notifications_record` function; self-reactions do not notify and the stable per-story/per-reactor group key prevents unbounded notification rows.
- Added `nexo_stories_reply` and `nexo_stories_get_replies`. Replies are private: the owner can retrieve the story's replies and a sender can retrieve only their own. Other viewers cannot read the thread. The reply RPC sends a social notification to the owner; self-replies do not notify.
- Added Kotlin serializable reaction/reply models and repository methods. The Story viewer now loads the reaction summary, renders six reaction controls/counts, provides a private reply composer, and shows the latest three replies to the owner. The content column is scrollable to keep the interaction controls reachable.
- Added two-account integration-test source for empty summaries, sender reaction, owner aggregate reaction view, and reply retrieval by both owner and sender. Test source has not been executed.
- Applied migrations `20261205124926_20261205180000_nexo_story_reactions_replies`, `20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix` and `20261205125123_20261205181500_nexo_story_reply_execute_privileges`. The second migration corrected the profile photo return column and empty reaction summary shape; the final migration explicitly removed default PUBLIC/anon execute after changing the reply RPC return signature.
- Verified all four Story interaction RPCs are authenticated-executable, anon-inexecutable, SECURITY DEFINER with empty search_path. The two tables have RLS enabled and no anon/authenticated table grants. No production story/reply rows were read or created during this schema check.
- Updated README and `docs/FEATURE_SCHEMA_GAPS.md`. **Verification pending:** live two-account tests and notification delivery; current-main Android JVM/Compose tests and APK build. No build success is claimed for these source changes. Story viewer-list RPC remains open.


### 5 December 2026 — Owner-only Story viewer list

- Added authenticated SECURITY DEFINER RPC `nexo_stories_get_viewers(uuid,integer,integer)`, returning viewer ID/name/photo URL/view timestamp in pages of up to 100. It first requires the caller to pass the live story visibility/expiry helper, then independently verifies that the caller owns the requested story. Non-owners are denied even if they are authorized to view the story.
- Added the Kotlin `NexoStoryViewer` model and `StoriesRepository.loadViewers` pagination method. The Story viewer's owner-only view count is now clickable and opens a scrollable dialog with a Load more action.
- Extended the two-account integration-test source: Account A marks Account B's story viewed; B can retrieve A's identity, while A's attempt to retrieve the viewer list must fail.
- Applied migration `20261205125339_20261205182000_nexo_story_owner_viewer_list`. Verified the RPC has an empty search path, is executable by authenticated and not anon, and returns only the intended identity fields.
- Updated README and `docs/FEATURE_SCHEMA_GAPS.md`. **Verification pending:** live two-account viewer-list acceptance, notification delivery, current-main JVM/Compose tests and APK build. Sticker/overlay/media editing remain open.

- Follow-up UI correction: a member who previously replied can reopen the same story and retrieve only their own private replies; the story owner continues to see the complete private reply list. This uses the existing owner-or-sender RPC authorization and does not broaden visibility to other viewers.


## 5 December 2026 — Story Highlights planning and migration-history reconciliation

### Completed investigation

- Confirmed current Stories use the private nexo-story-media bucket, a 24-hour expires_at lifecycle, deleted_at soft deletion and a scheduled expiry worker that removes media before hard-deleting Story rows. The existing worker selects only expired/deleted Stories; permanent Highlight media must therefore use independent object paths and a separate cleanup queue.
- Confirmed the current Story viewer supports text/image/video and post_share references. The first Highlight release should accept text/image/video only; post_share references are excluded because their source-post privacy can change independently.
- Added docs/STORY_HIGHLIGHTS_DESIGN.md with the proposed collections/items schema, authenticated RPC surface, audience-intersection model, copied-media lifecycle, owner controls, profile UI, cleanup retry semantics and acceptance matrix.
- Compared the connected Supabase migration inventory with the main-branch migration directory: 109 tracked SQL files versus 110 live migration records. 106 basenames match after timestamp normalization; three tracked filenames and four live records do not have exact basename counterparts. At least nexo_messaging_inbox_summaries and nexo_call_lifecycle_reliability have no exact tracked SQL source file. Several other mismatches are timestamp/name aliases and need explicit reconciliation.

### Safety decision / pending

- Did not apply remote DDL or add client UI against an uninstalled RPC contract. The repository README requires migration-history reconciliation before extending the social schema; the installed Supabase tooling in this session cannot run the local CLI workflow (supabase migration new / db pull / local replay) needed to recover and verify the chain.
- Story Highlights remain unchecked. Next engineering action is to reconcile the missing/aliased migration sources in a linked CLI environment, generate and review the new migration with the Supabase CLI, replay migrations locally, run security advisors, then implement the RPC/Storage contract, cleanup worker and profile UI end-to-end.
- No Android build, Deno integration run, or two-account acceptance is claimed for this planning batch.


## 5 December 2026 — Migration source recovery follow-up

- Re-inspected the live Supabase function catalog and recovered the exact current definition, argument/return contract, volatility, search_path setting and execute ACL for `public.nexo_messaging_get_my_inbox_summaries(boolean,integer,integer)`. The function is SECURITY INVOKER, STABLE, uses an empty search_path, is executable by authenticated and not anon/PUBLIC, and reads only the caller's active conversation memberships plus non-deleted, non-expired latest message metadata.
- Added the recovered, idempotent historical source as `supabase/migrations/20261201175904_nexo_messaging_inbox_summaries.sql` on main. This restores the source for one live migration record; it was not applied remotely because that migration is already recorded as applied.
- Recounted the inventories: 110 tracked migration files and 110 live migration records; 107 names match after timestamp normalization. Remaining mismatches: tracked `20261201120000_posts_foundation.sql`, `20261203034316_20261203060000_nexo_notification_remaining_features.sql`, `20261203114150_nexo_social_feed_and_profile_media_20261203123000.sql`; live unmatched names are `nexo_call_lifecycle_reliability`, `20261203060000_nexo_notification_remaining_features`, and `nexo_social_feed_and_profile_media_20261203123000`. The latter two appear to be filename/timestamp aliases; the call-lifecycle source still requires recovery.
- Confirmed the project is ACTIVE_HEALTHY and no Story Highlights tables exist. No schema was applied, no production content was read, and no Android build/test was run.


## 5 December 2026 — Exact migration version reconciliation

- Corrected the earlier basename-only comparison: Supabase CLI alignment depends on the 14-digit migration version as well as the migration name. The live project reports 110 records and the repository has 110 files. Normalizing embedded leading/trailing timestamp fragments maps 109 live records to tracked source files, but only 35 have exact version-and-name alignment. Thus 74 source files are identifiable by feature name but carry a different local timestamp than the applied remote version.
- One tracked source, `20261201120000_posts_foundation.sql`, has no matching live migration name. One live record, `20261202052806_nexo_call_lifecycle_reliability`, has no tracked source. The previously recovered inbox-summary migration now exactly matches its live version/name.
- Added `docs/MIGRATION_RECONCILIATION.csv` containing the complete 110-row source-to-live map, exact-version status and required next action. This is an audit artifact only; no migration filenames were mass-renamed because local CLI replay and dependency/order validation are not available in this session.
- Highlights implementation remains gated. The next safe engineering step is to run the Supabase CLI in a linked workspace, reconcile the 74 timestamp mismatches using `supabase migration repair` only after reviewing the CSV and local replay order, recover/baseline the one missing call-lifecycle migration, and determine whether posts_foundation is an unapplied historical source or already bundled elsewhere. Do not reset the live database or rewrite migration history blindly.



## 5 December 2026 — Feed cursor verification and resumable social-media uploads

- Re-verified the live Home feed cursor RPC in PostgreSQL. The deployed signature accepts the full recommended ranking tuple plus `p_ranking_as_of`; it is SECURITY DEFINER with an empty search_path, authenticated EXECUTE is enabled, and anon/PUBLIC EXECUTE is denied. The three feed cursor migrations are present in the live migration history.
- Confirmed the Android repository exposes `NexoFeedCursor`, validates scope-specific cursor shapes, and the Home feed calls `nexo_posts_get_feed_cursor`; the JVM `NexoFeedCursorTest` and two-account Friends/Recommended pagination assertions are present in source. Marked the implementation subtask complete in README while keeping execution/acceptance separate.
- Added a shared resumable Storage upload helper for post attachments and comment media, matching the existing Story upload approach. It writes transfer temp files into the app-private cache directory, waits for the resumable upload to finish, and removes temp files in a `finally` block. Updated the Home composer/comment caller to supply its Context.
- Preserved comment upload rollback and made post attachment upload propagate `CancellationException` instead of converting cancellation into an ordinary failed Result. Existing unregistered-object cleanup remains in place.
- Source commits: `3e0f30c4757c2487bc0109353df22ff193e61724`, `733ce9e32fe862f48a9773fa0c9458fdb1af504e`, `044e2e73561c242fe09d5c5d876e185ee850260e`, `a4fa0e79afbab1db7189644afa3161d3e53ea1df`; README update: `5feaa066a89fcd248391c1e5520ae6def01e0c2f`.
- **Verification status:** GitHub Actions Build #1215 / run `47525228364` failed before runner allocation (`runner_id: 0`, no steps/logs). It did not compile or test the new upload code. No current-main Gradle/JVM/Compose/APK or two-account run is claimed. Keep those acceptance tasks unchecked.
- Remaining media work includes stronger automated MIME/content validation, thumbnail generation, persistent retry across app restarts and cleanup acceptance. Story Highlights remain blocked by the migration-history reconciliation gate.


### 5 December 2026 — Client-side media signature validation

- Added a shared `NexoMediaFileRules` contract for JPEG, PNG, WebP, GIF and MP4 headers, supported MIME types and the 25 MiB bound. It rejects truncated headers and obvious MIME/content mismatches.
- Integrated signature checks before post attachment, comment attachment and Story media uploads. The existing backend registration RPCs, private buckets, audience checks and Storage RLS remain authoritative; the client check is defense in depth and does not claim full server-side malware/content inspection.
- Added `NexoMediaFileRulesTest` coverage for all supported file headers, unsupported types, MIME mismatches, truncated headers and size boundaries.
- Updated README and `docs/FEATURE_SCHEMA_GAPS.md` to record the implemented client validation and resumable upload path, while leaving server-side inspection, thumbnails, persistent retry and acceptance open.
- Source commits: `c20a34021da0c36b462eb58ba6e36a1310097955`, `e034698f4a333f5fedf903ad47d28a3ce17a3922`, `e69f6c13fbca983a39bc59829ee036bf21e98e93`, `bc4b2ebf3c54c1ea65dbd1fb84fa68b645c8ce25`, `3c776bc0c5f1c3a851f8236d6fd9eafa8d43ddfe`.
- **Verification status:** Actions Build #1220 / run `47525440098` again failed before runner allocation (`runner_id: 0`, no steps/logs). The new JVM tests and Android source have not compiled or executed in CI. No build or device acceptance is claimed.


### 5 December 2026 — Shared profile and moderation states

- Extended the shared NEXO loading and retryable error primitives to profile timeline posts, profile Photos/Videos gallery, photo-album listing and Featured profile content.
- Replaced the admin comment-moderation queue's bespoke spinner/error/empty rendering with shared loading, retry and empty states. Errors remain distinct from an empty queue; retry reloads the currently selected status filter.
- Preserved the existing in-flight retry guards for timeline, gallery and Featured content.
- Updated README's shared-state workstream to record these screen migrations. The broader all-screen audit remains open; inline action spinners and dark full-screen video loading treatments were intentionally left contextual.
- Source commits: `13b4e7147e5e49ddf9c56e112c1999c98c31e348`, `abd18e2e61c52375af5dc1d671a49bda91a5aac5`, `a08c5740d6530c71b4e8ff34cd16ea8a4d135662`, `ec67624c0522dedba97971716157dea53acbccbd`, `33d1a7efe819ce7d544f3a3fcd55927ca840425c`, `1fda47d39846b62fa3c4dfcbc82720dcf0c7cbdd`.
- README update: `6a42b553afd3a5675aab538e635aa1c5e51a8d44`.
- **Verification status:** no current-main Gradle build, JVM test, Compose UI test or device acceptance was run. Keep the shared-control verification checkboxes open until a real Codespaces/CI result is available.


### 5 December 2026 — Adaptive hinge-boundary regression coverage

- Extracted `shouldUseNexoTwoPane` as the single inclusive width-boundary decision used by the adaptive Compose layout, so the exact breakpoint can be unit tested rather than duplicated in test-only logic.
- Added JVM regression cases for book posture at 559/560/561dp, flat posture at 839/840/841dp, exact hinge-gap equality, minimum-gap preservation, and unchanged gap behavior for tabletop/non-separating layouts.
- Updated README to mark exact hinge-boundary tests complete. Evaluating additional two-pane feed/community surfaces remains open until suitable real secondary content and layout behavior are identified.
- Source commits: `4288963a5a9f1fb6063dfcc4427cae4d7371d727`, `1b97f686d55fa2b9d7db0178f8096968b182348d`, `7b0908ec384d7ac5d2e6c08474b0ae74d19e1799`.
- README update: `f8b32c1d1540c59a633e9d7d928f0b86d63f2fda`.
- **Verification status:** JVM tests have been added but not executed. No Gradle build, Compose suite or foldable-device acceptance is claimed.


### 5 December 2026 — Privacy Settings loading recovery

- Replaced the initial Privacy Settings spinner/error text with shared NEXO loading and retry states.
- Extracted the initial privacy fetch into a reusable suspend loader so a failed first load can be retried without navigating away.
- Added explicit coroutine-cancellation propagation; a screen leaving composition no longer risks treating cancellation as an ordinary load error.
- README records this as another completed shared-state screen migration.
- Source commit: `01a2150f93952b3dc23bb6de2159402e495a51ef`; README update: `1cb3503d362978c47dceb6b2e76831e5a087986c`.
- **Verification status:** no Gradle or Compose test execution is available for this source change yet.


### 5 December 2026 — Album detail loading recovery

- Extended shared loading, retryable error and empty states to the selected profile album's photo grid, not just the album list.
- Retry reloads the currently selected album's authorized photo items; when no album is selected it reloads the album list. Existing repository visibility checks and signed-URL handling remain unchanged.
- README now includes album-photo detail in the shared-state implementation record.
- Source commits: `86f66a13e2f9f09313d708163e1381a2376bc5aa`, `2bdf13d70821fd3ceeeed9fb4ee53f1554e45872`; README update: `ba676837670e9a85deb6ad0ddb786c7217edb8ce`.
- **Verification status:** build and UI test execution remain pending.


### Actions runner status — 5 December 2026

- Checked Build #1229 (run `47541038409`) for source commit `7b0908ec384d7ac5d2e6c08474b0ae74d19e1799` and Build #1232 (run `47541280765`) for source commit `2bdf13d70821fd3ceeeed9fb4ee53f1554e45872`.
- Both jobs failed before runner allocation: `runner_id=0`, empty runner name, and zero steps. Neither run checked out source or invoked Gradle; these are not source compilation failures.
- Latest source pointer in README refreshed to `2bdf13d70821fd3ceeeed9fb4ee53f1554e45872`. The README/log-only commits that followed do not trigger the Android build because of workflow path filters.


### 5 December 2026 — Dynamic font scaling accessibility regression

- Added a Compose UI regression test to the shared design-system suite. It renders the same NEXO body text at 100% and 200% system font scale and asserts the measured text height increases.
- Updated README's design-system suite count from 20 to 21 UI test methods and recorded the new accessibility test source.
- Source commits: `d7e09853e20a2618dfcbb61fedffc4bab935e684`, `17997a16ab55b783691a95dccfebad2bb21a56bf`; README update: `12a85bd888ab0ff6470b18f71844b1ea2c2d713c`.
- **Verification status:** the Compose UI test has not been run. TalkBack/focus-order and device font/window-scale acceptance remain open.


### 5 December 2026 — TalkBack labels for story and album tiles

- Added explicit click labels and Button roles to the Create Story tile and each member Story tile, so TalkBack announces the action rather than relying only on decorative artwork or nested preview content.
- Added a descriptive click label and Button role to profile-album photo tiles while preserving the separate labeled photo-options IconButton for owners.
- Updated README accessibility coverage; this is a focused source-level improvement, not a claim that full TalkBack/focus traversal has been tested on a device.
- Source commits: `ba62481cdb6b52f99d0d3363df3839c8bc6a1438`, `aa1d3618abc9947e41abe28a994cd76ba6019f88`; README update: `be3968c32e24614527f7d96d7ff2159b4ad95e29`.
- **Verification status:** no Compose accessibility scanner or physical TalkBack session was run.


### 5 December 2026 — Reels comment and video-share dialog recovery

- Migrated Reels comment loading/empty/error states to the shared NEXO primitives. A failed initial page or later comment operation now exposes an in-dialog retry that refreshes the thread; refresh is guarded against concurrent requests and cancellation continues to propagate.
- Split video-share conversation-list loading errors from send errors, added retryable shared loading/error states and an explicit empty state, and extracted the conversation/friend loader for reuse.
- The video-share dialog now lets the user retry failed conversation loading without dismissing the composer. Existing send status/error handling and audience privacy copy remain intact.
- Source commit: `ec9214516704fc88389f296695e45e567d0ce33c`; README update: `3466866ef38b2b977844f5e2d9be7a8b1d271556`.
- **Verification status:** no Gradle, JVM or Compose UI test was executed for this source change.


### 5 December 2026 — Story strip accessibility UI coverage

- Added a Compose UI test for the Story strip that asserts both the Create Story tile and another member's Story tile expose click actions and invoke their respective callbacks.
- This supplements the explicit click labels and Button roles added to those tiles, giving the Story strip a focused accessibility regression check without relying on live Supabase data.
- Source commit: `2af865cbe556388bd75b025f9925d24abb388989`; README update: `875184198fc2cd0b7ea717146834aa3904fd1b39`.
- **Verification status:** test source added but not executed; TalkBack focus traversal and physical-device acceptance remain open.


### 5 December 2026 — Retry concurrency guard follow-up

- Preserved the prior disabled-while-loading behavior after migrating to shared retry components: gallery refresh, album-list refresh, album-photo refresh, moderation-report refresh and Privacy Settings retry now check their relevant in-flight flags before launching.
- This prevents rapid repeated TalkBack/touch activation from starting overlapping refreshes. The Reels comment and share loaders already reject duplicate refreshes internally.
- Source commits: `abf222a7ca0bbe0c7df2e6dcb24a8652e09d73b8`, `75d0ccde000ef0491abf9144cc38dbf766c31bee`, `3dd0acb9d8e6a359edef6e02ea0f3ba76538333b`, `a6ac122eabf5af10e4669e178a79a374cc77672e`, `091ddf956bd3ee12e3a69d16d04a040dfee657e6`.
- README pointer update: `c2ec84095fc21765cdfe6ec2a06dbf50a3f62a0c`.
- **Verification status:** source-level review only; build and Compose tests remain pending.


### Actions runner status — Build #1245

- Checked workflow run `47541998230` for source commit `091ddf956bd3ee12e3a69d16d04a040dfee657e6`.
- The job failed before runner allocation (`runner_id=0`, no runner name, zero steps). No checkout, Deno, Gradle, Kotlin or Android emulator work ran.
- The source changes therefore remain uncompiled and all new JVM/Compose test cases remain unexecuted. The Actions runner/account-usage blocker is still external to the source and unresolved.


### 5 December 2026 — Complete Story media header reads

- Hardened the pre-upload Story media signature check to read up to the full 12-byte header even when an input stream returns short reads. This avoids incorrectly rejecting a valid WebP/MP4 file if the first read supplies fewer than 12 bytes.
- The read remains bounded to 12 bytes and the existing temporary media file is still deleted in the surrounding `finally` block.
- Source commit: `7e46dfe0be41a0e5e289b5125b1d8d75c0230115`; README pointer update: `71de58a33a8b2178120336ad4da04424f6191118`.
- **Verification status:** source review only; build and media upload acceptance remain pending.


### Actions runner status — Build #1246

- Checked workflow run `47542135167` for source commit `7e46dfe0be41a0e5e289b5125b1d8d75c0230115`.
- The job again failed before runner allocation: `runner_id=0`, no runner name and zero steps. This run did not compile or test the Story media header-read change.


- README pointer correction: refreshed the top-level source/test commit reference to `7e46dfe0be41a0e5e289b5125b1d8d75c0230115` after the Story media header-read hardening. README correction commit: `2eefc4256decddb0bc3f7981542b7f98458f70ea`.


### 5 December 2026 — Adaptive two-pane Compose placement test

- Added an Android Compose UI test that measures the actual pane bounds at 560dp: a separating book-posture hinge selects the side-by-side layout, while a flat window of the same width remains stacked.
- This complements the JVM boundary tests for 559/560/561dp and 839/840/841dp and verifies the Compose component consumes the tested posture/breakpoint helper.
- Source commits: `466592d32a8441bfb0ae470ff39a22a4b8d811fe`, `30c67e8a4362d86f132d5905ffb97fed720bb381`; README update: `1029303cdd34a76add2ba87749f035424cf5a7e1`.
- Updated the design-system instrumentation test count to 22. **Verification status:** test source only; Android emulator execution remains pending.


### 5 December 2026 — Profile card TalkBack actions

- Added explicit Button roles and click labels to profile album cards and Featured profile cards. The labels announce the destination/action rather than relying on decorative image content.
- Preserved the existing owner-only actions and privacy-filtered data loading; this changes accessibility semantics only.
- Source commits: `d9e72f679aa295c600aa3d1c733c6ae40770a289`, `30f5e21ef05baad7f9035c39a8ca20039d0bb187`; README update: `b106b98079a83b91e5bbb2704efc62fc0d54d5cb`.
- **Verification status:** source-only; TalkBack traversal and Compose UI execution remain pending.


### Actions runner status — Builds #1248 and #1250

- Build #1248 / run `47542355831` for source commit `30c67e8a4362d86f132d5905ffb97fed720bb381` and Build #1250 / run `47542443679` for source commit `30f5e21ef05baad7f9035c39a8ca20039d0bb187` both failed before runner allocation.
- Both job records report `runner_id=0`, no runner name and zero steps. No Gradle build or Compose instrumentation test ran; neither failure provides a source compilation result.


### 5 December 2026 — Reels loading-state accessibility

- Replaced the profile Reels section's raw spinner with the shared NEXO loading state.
- Added a visible high-contrast "Loading videos…" label alongside the spinner on the full-screen Videos surface, preserving its dark immersive background while making the loading state understandable without relying on animation alone.
- Source commit: `d786f8cfd9499e75f9c493757494a2e123a5c0da`; README update: `083ac758a19ab3cda328d5f14bd3eaea3fb9439a`.
- **Verification status:** source only; emulator, TalkBack and full-screen video playback tests remain pending.


### Actions runner status — Build #1251

- Checked workflow run `47542535705` for source commit `d786f8cfd9499e75f9c493757494a2e123a5c0da`.
- The job failed before runner allocation (`runner_id=0`, empty runner name, zero steps). The latest Reels loading/accessibility change was not compiled or tested.


### 6 December 2026 — Immersive media loading accessibility

- Added explicit TalkBack descriptions and indeterminate progress semantics to the full-screen image and video loading indicators in `NexoMediaViewer.kt`.
- Preserved the black immersive viewer surface, loading visuals, retry behavior, signed-URL authorization and video lifecycle; no repository, database or media-access behavior changed.
- Source commit: `0cd7d0807a0c53aefbc403740412a25576c0a134`.
- **Verification:** source-only. Current-main JVM/Compose tests and APK compilation have not run; keep accessibility/build acceptance open.


### Actions runner status — Build #1252

- Build #1252 / run `47552694213` was triggered by the immersive media accessibility source commit `0cd7d0807a0c53aefbc403740412a25576c0a134`.
- The build job ended with `runner_id=0`, an empty runner name and zero steps. It did not check out source or run Gradle, Kotlin compilation, JVM tests, Compose UI tests or APK assembly.
- The source change therefore remains uncompiled and untested. This is the same runner-allocation blocker, not evidence of a Kotlin/build failure.


### 6 December 2026 — Edit Profile retryable loading state

- Replaced the Edit Profile screen's raw initial spinner and one-way load failure with the shared NEXO loading and retryable error components.
- Added a dedicated load-attempt state so retry re-runs the existing profile, profile-photo and cover-photo loading sequence. Kept upload, crop, save, navigation and privacy behavior unchanged.
- Source commit: `488523184f986373eeb1377330043ff954ec511a`.
- **Verification:** source-level review only. Current-main Gradle/JVM/Compose/APK verification remains pending due to the Actions runner-allocation failures recorded below.


### 6 December 2026 — Chat media loading and retry consistency

- Replaced the voice-message attachment's raw loading spinner with the shared accessible NEXO media-loading placeholder.
- Added a retry action for failed message-gallery signed-URL resolution. Retry resets the transient preview state and re-runs the existing authorization-filtered signed-URL request; the Open action remains disabled until a URL is available.
- Preserved attachment access checks, media metadata, player lifecycle and existing message-image retry behavior.
- Source commit: `194d73520c495a8b3eb18d213ec5d41104e7b93f`.
- **Verification:** source-level review only; current-main Gradle/JVM/Compose/APK verification remains pending.


### Actions runner status — Builds #1253 and #1254

- Build #1253 / run `47553552376` was triggered by Edit Profile retry-state source commit `488523184f986373eeb1377330043ff954ec511a`.
- Build #1254 / run `47553604274` was triggered by chat media loading/retry source commit `194d73520c495a8b3eb18d213ec5d41104e7b93f`.
- Both build jobs failed before runner allocation. Their job records report `runner_id=0`, an empty runner name and zero steps.
- Neither change reached checkout, Gradle, Kotlin compilation, JVM/Compose tests or APK assembly. These results indicate the continuing hosted-runner allocation blocker, not a source-code compilation result.


### 6 December 2026 — Chat album and shared-media recovery

- Added dialog-scoped loading errors and retry actions for conversation albums, album items and the shared-media gallery. Each retry repeats the existing repository query, prevents overlapping loads, preserves cancellation propagation and no longer relies on the global chat error banner for these fetch failures.
- Kept any successfully loaded shared media visible when a later page or attachment batch fails, and exposed a retry above the partial results. Initial failures now show a distinct retryable error rather than appearing as an empty gallery.
- Replaced the message-image signed-URL loading spinner with the shared accessible media placeholder. Existing attachment authorization, signed-URL retrieval, file-opening behavior and upload flows remain unchanged.
- Source commit: `fb822089027519fb84c7ebe9a273241c67b0f209`.
- **Verification:** source-level review only. Build #1255 did not reach checkout or Gradle; JVM, Compose, APK and device verification remain pending.

### Actions runner status — Build #1255

- Build #1255 / run `47600089177` was triggered by Chat album/shared-media recovery commit `fb822089027519fb84c7ebe9a273241c67b0f209`.
- Job `145926065464` started at `2026-12-06T02:48:30Z` and failed at `2026-12-06T02:48:31Z`. GitHub reports `runner_id=0`, empty runner name, label `ubuntu-latest` and zero steps.
- No checkout, dependency installation, Gradle, Kotlin compilation, JVM tests, Compose UI tests or APK assembly ran. This remains the hosted-runner allocation blocker, not a source compilation result.


### 6 December 2026 — Chat forwarding and initial-load recovery

- Extracted the forward-destination query into one cancellation-safe loader that can be called by the initial Forward action and the dialog's retry control. Contact/conversation query failures now appear inside the forwarding dialog instead of being misrepresented as an empty destination list.
- Migrated forwarding-destination loading and the initial empty-message-list load to shared NEXO loading/error components. Kept action-specific send, upload, search and older-message progress indicators contextual to their respective controls.
- Preserved direct-conversation filtering, exclusion of the current conversation, message-forward authorization and existing send/error behavior.
- Source commit: `d1bd1f729f30ec662a2fd799ae437114a8e56918`.
- **Verification:** source review only. A push workflow run was not yet returned for this commit at the time of this entry; no build/test result is claimed. The earlier Build #1255 runner-allocation failure remains the latest observed CI attempt.


### 6 December 2026 — Privacy Settings audience and member-list recovery

- Added a retryable loader for the custom friend-list audience. A failed fetch now has its own visible error state and retry action; it no longer appears as an empty friend list, and the selected IDs are only replaced after a successful fetch.
- Added separate cancellation-safe load/retry functions and shared loading/error states for restricted and blocked member lists. Failed requests are not represented as "no restricted members" or "no blocked members".
- Kept privacy settings, custom audience selection limits, block/restriction actions, repository calls and save behavior unchanged. These changes only improve read-state recovery and cancellation handling.
- Source commit: `e99ec9cd29ba2c3c85d96905e9b5aa8eda193e90`.
- **Verification:** source review only. Build #1257 / run `47600231929` failed before runner allocation (`runner_id=0`, no runner name, zero steps). No Gradle/JVM/Compose/APK result is claimed.


### Actions runner status — Builds #1256 and #1257

- Build #1256 / run `47600160515` was triggered by Chat forwarding recovery commit `d1bd1f729f30ec662a2fd799ae437114a8e56918`. Job `145926291169` ran from `2026-12-06T02:49:22Z` to `02:49:24Z`.
- Build #1257 / run `47600231929` was triggered by Privacy Settings recovery commit `e99ec9cd29ba2c3c85d96905e9b5aa8eda193e90`. Job `145926515033` ran from `2026-12-06T02:50:14Z` to `02:50:15Z`.
- Both jobs used the `ubuntu-latest` label and reported `runner_id=0`, empty runner name and zero steps. Neither checked out code nor invoked Deno, Gradle, Kotlin, JVM tests, Compose UI tests or APK packaging. These remain external runner-allocation failures, not source build results.


### 6 December 2026 — Other-member profile and relationship list recovery

- Replaced the member-profile initial spinner and dead-end error UI with the shared NEXO loading and retryable error states.
- Migrated the member Friends/Followers/Following dialog's initial list loading to the shared components. Failed initial reads offer an in-dialog retry; failed pagination retains already loaded rows and exposes a retry for the same next page.
- Propagated coroutine cancellation through the profile's nested relationship/request/photo fetches and relationship-list loader instead of absorbing cancellation as a normal fetch error. Profile visibility, blocked/restricted checks, signed-media URL authorization and repository behavior remain unchanged.
- Cleared the previous pagination error as soon as a retry starts, so stale error content does not remain visible while the next page is loading.
- Source commits: `c09dd5fbbf4ef487b01f3ef7443ed7ba8c5ed5f2`, `d5f172d84f58ca36be61582ca059cebbb910367d`.
- **Verification:** source-level review only. Builds #1258 and #1259 both failed before runner allocation; no Gradle, Kotlin compile, JVM, Compose, APK or device result is claimed.

### Actions runner status — Builds #1258 and #1259

- Build #1258 / run `47600336059` was triggered by member profile and relationship-list recovery commit `c09dd5fbbf4ef487b01f3ef7443ed7ba8c5ed5f2`. Job `145926837754` started at `2026-12-06T02:51:28Z` and completed at `02:51:29Z`.
- Build #1259 / run `47600388796` was triggered by pagination retry consistency commit `d5f172d84f58ca36be61582ca059cebbb910367d`. Job `145927004238` started at `2026-12-06T02:52:08Z` and completed at `02:52:10Z`.
- Both jobs used the `ubuntu-latest` label and reported `runner_id=0`, an empty runner name and zero steps. Neither job checked out source or invoked Deno, Gradle, Kotlin compilation, JVM/Compose tests or APK assembly. The repeated failure remains external to source validation.


### 6 December 2026 — Featured profile picker recovery

- Replaced the candidate list's unlabeled modal spinner with the shared NEXO loading state and a visible loading label.
- Added a dedicated candidate-fetch error state inside the Manage Featured dialog. Users can now retry the candidate query without dismissing the dialog; fetch failures no longer share the same message slot as add/remove/reorder actions.
- Preserved the existing eligible-candidate repository query, featured item ordering, six-item cap and mutation flows. The candidate loader blocks overlapping refresh requests and continues to propagate coroutine cancellation.
- Source commits: `27c445fb9f1210586b0a3183ffed37a35ac7f45e`, `351b1bdb121e49194c016fe73714cc69c248b2dc` (conditional-branch correction after source review).
- **Verification:** source-level review only; no Gradle or tests were run.

### Actions runner status — Builds #1260 and #1261

- Build #1260 / run `47600447097` was triggered by initial Featured candidate loading/retry commit `27c445fb9f1210586b0a3183ffed37a35ac7f45e`. Job `145927189929` started at `2026-12-06T02:52:52Z` and completed at `02:52:55Z`.
- Build #1261 / run `47600460122` was triggered by the follow-up conditional correction `351b1bdb121e49194c016fe73714cc69c248b2dc`. Job `145927232432` started at `2026-12-06T02:53:03Z` and completed at `02:53:05Z`.
- Both jobs used `ubuntu-latest` and reported `runner_id=0`, empty runner name and zero steps. Neither job performed checkout, Deno, Gradle, Kotlin compilation, JVM/Compose tests or APK assembly. The source remains uncompiled in this session.


### 6 December 2026 — Privacy Settings action cancellation safety

- Updated unblock, unrestrict and save coroutines to rethrow `CancellationException` before handling ordinary exceptions. The existing `finally` cleanup still clears per-member in-flight IDs and the saving indicator.
- This aligns mutation flows with the cancellation-safe blocked/restricted/custom-audience loaders already added to the screen. No repository calls, authorization rules, privacy payloads or success semantics were changed.
- Source commit: `ddcfa6cd7859a5300a4382f01bae324f4f9e4755`.
- **Verification:** source-level review only. Build #1262 / run `47600509859` failed before runner allocation; no checkout, Gradle or test step ran.

### Actions runner status — Build #1262

- Job `145927395243` started at `2026-12-06T02:53:41Z` and completed at `02:53:43Z` with failure. GitHub reports `ubuntu-latest`, `runner_id=0`, an empty runner name and zero steps.
- No source checkout, dependency setup, Deno/Gradle, Kotlin compilation, JVM/Compose tests or APK packaging occurred.


### 6 December 2026 — Featured profile picker regression test

- Added optional injectable read functions to `NexoProfileFeaturedSection`, with production defaults wired to the existing `ProfileFeaturedRepository.loadFeatured` and `loadCandidates` methods. No production caller needs to change.
- Added a Compose UI regression test that supplies an empty featured list, fails the first candidate read, verifies the error is shown inside Manage Featured, retries, and verifies the eligible-content empty state appears after the second successful read.
- This tests the user-facing retry state without a live Supabase account and leaves all production repository defaults intact.
- Source/testability commit: `28f286577516e909f97e609a98622e4ef2592f1d`; UI test commit: `7f5b345514415b722be2f04784d845e86a10e787`.
- **Verification:** test source reviewed only; no Android emulator test executed.

### Actions runner status — Builds #1263 and #1264

- Build #1263 / run `47600575331` was triggered by the Featured read-injection seam; job `145927602063` ran from `2026-12-06T02:54:31Z` to `02:54:32Z`.
- Build #1264 / run `47600593496` was triggered by the Compose retry test; job `145927659674` ran from `2026-12-06T02:54:45Z` to `02:54:46Z`.
- Both jobs failed before runner allocation with `runner_id=0`, no runner name and zero steps. Neither performed checkout, Gradle, Kotlin compilation or Compose test execution; the new test remains unexecuted.


### 6 December 2026 — Discover request/search recovery and Compose coverage

- Split incoming friend-request read errors from member-search errors. A failed friend-request refresh now stays visible beside the request list and can be retried; a failed first read no longer appears as an empty request list.
- Member search now has a dedicated retryable error state. Initial failure is not presented as "No members found"; a failed next-page fetch keeps already loaded members and offers a retry for that page. The Load more button is hidden while its error retry is available.
- Added in-flight guards and cancellation propagation for incoming requests, search, privacy-authorized photo URL resolution and relationship actions. The Discover repository now rethrows `CancellationException` instead of converting it into an ordinary search result.
- Added production-default injectable reads for incoming requests and paginated discovery search, plus a stable search-field test tag. These are test seams only; default calls still use `ProfileRepository` and `DiscoverRepository`.
- Added two Compose UI tests: one verifies a failed member search retries to the real empty state; the other verifies a failed incoming-request load retries without showing a false empty state.
- Source commits: `715367b3a52c06799935d37fa5d03115ad938c42`, `169c8e52b51059bd5d47e63ff76266a3a205c603`, `b8c6bfcdbc2891b40e8ed557014800ce8d2e77c4`, `fea6b241e8011eadbcbc052e37c0940c791d41bc`; UI test commit: `98f3042126f2594bb88f3ee71b5147f5def94d44`.
- **Verification:** source review only; the new Compose tests have not executed.

### Actions runner status — Builds #1265 through #1269

- Build #1265 / run `47600700586` (source `715367b3a52c06799935d37fa5d03115ad938c42`), job `145928002021`, ran `2026-12-06T02:56:08Z`–`02:56:09Z`.
- Build #1266 / run `47600728996` (source `169c8e52b51059bd5d47e63ff76266a3a205c603`), job `145928092199`, ran `02:56:30Z`–`02:56:31Z`.
- Build #1267 / run `47600763200` (source `b8c6bfcdbc2891b40e8ed557014800ce8d2e77c4`), job `145928203822`, ran `02:56:57Z`–`02:56:59Z`.
- Build #1268 / run `47600776725` (source `fea6b241e8011eadbcbc052e37c0940c791d41bc`), job `145928249627`, ran `02:57:08Z`–`02:57:09Z`.
- Build #1269 / run `47600795642` (UI tests `98f3042126f2594bb88f3ee71b5147f5def94d44`), job `145928310159`, ran `02:57:23Z`–`02:57:24Z`.
- Every job used `ubuntu-latest` and reported `runner_id=0`, empty runner name and zero steps. None checked out source, ran Gradle/Kotlin compilation, executed JVM/Compose tests or assembled an APK. No test pass is implied.


### Discover source review confirmation — 6 December 2026

- Re-read the committed `DiscoverScreen.kt`, `DiscoverRepository.kt` and `NexoDiscoverUiTest.kt` after the multi-file implementation. Confirmed that duplicate cancellation catches were removed, first-search failures suppress the false "No members found" state, pagination failures retain existing rows, and the Load more button does not compete with the retry action.
- Confirmed both Compose tests and the test-tagged search field are present in `main`. Their execution is still pending because Build #1269 did not allocate a runner.
- No source change in this confirmation entry.


### 6 December 2026 — Story viewer list retry and UI test coverage

- Audited the Story viewer-list implementation against the README and Supabase schema register. The owner-only SECURITY DEFINER RPC and two-account privacy assertions already existed; the old README statement that viewer identities were unavailable was stale.
- Added an injectable viewer-page read with the production default wired to `StoriesRepository.loadViewers`. The owner-only viewer dialog now has a cancellation-safe, in-flight-guarded initial/pagination loader, a distinct no-views state, shared loading and retryable error states, and retains already loaded identities if a later page fails.
- Added a Compose regression test that makes the initial viewer fetch fail, verifies the error appears instead of a false no-views state, retries, and verifies the genuine empty state after success.
- Updated README roadmap/limitation text and `docs/FEATURE_SCHEMA_GAPS.md` to reflect the existing owner-only backend contract and new client recovery coverage. Live two-account execution, CI build and emulator test execution remain pending.
- Source commit: `3f24a23e12495fa957689cbee7192dcdf7da58ae`; Compose test commit: `cc11b420b244943b8a5823b7123910eab5ab586f`; README documentation commit: `e14c25d19d29e5c759ac73f80bad459e18fe93d9`; schema register commit: `b32cc78881ed08d31fc1f47774301bee34f78a23`.
- **Verification:** source-level review only. The new Story viewer retry test has not executed, and the two-account Deno assertions have not run in CI during this session.

### Actions runner status — Builds #1270 and #1271

- Build #1270 / run `47600923018` was triggered by Story viewer-list UI recovery commit `3f24a23e12495fa957689cbee7192dcdf7da58ae`. Job `145928721535` started at `2026-12-06T02:59:07Z` and completed at `02:59:09Z`.
- Build #1271 / run `47600941961` was triggered by Story viewer-list Compose test commit `cc11b420b244943b8a5823b7123910eab5ab586f`. Job `145928781734` started at `2026-12-06T02:59:22Z` and completed at `02:59:24Z`.
- Both jobs used `ubuntu-latest` and reported `runner_id=0`, empty runner name and zero steps. Neither checked out source, invoked Gradle/Kotlin compilation or ran JVM/Compose tests or APK assembly. These are runner-allocation failures, not source build results.


### 6 December 2026 — Story viewer pagination and owner-only UI regression coverage

- Added a Compose test proving a non-owner does not see the Story view-count action that opens viewer identities.
- Added a pagination-failure test with a full first page of 30 viewers: the second request fails, the first page remains present, the retry reuses the next-page offset, and the final successful page is appended.
- The Story UI test file now contains seven test methods covering media retry, shared-post attribution, view-tracking failure, Story strip accessibility, initial owner viewer-list retry, non-owner viewer-action suppression and pagination retry. This is source inventory only; none of these tests have run in the current session.
- Test commit: `999da2874ecac45c3a18646cf45a4e503a314b65`; README test/acceptance count update: `440978f896f89d904ed6f98fa5e9e50590ed6fb7`.
- **Verification:** source-level review only. Build #1272 failed before runner allocation.

### Actions runner status — Build #1272

- Build #1272 / run `47601063112` was triggered by the Story viewer owner-only/pagination test commit. Job `145929146591` started at `2026-12-06T03:00:47Z` and completed at `03:00:49Z`.
- GitHub reports label `ubuntu-latest`, `runner_id=0`, empty runner name and zero steps. No checkout, Gradle/Kotlin compilation, Compose test execution or APK assembly occurred.


### 6 December 2026 — Two-account Story viewer pagination assertions

- Extended the existing isolated two-account social/messaging integration test after Account A marks Account B's temporary story viewed. The owner-side viewer RPC is now called once with `p_limit=1,p_offset=0` and again with `p_limit=1,p_offset=1`; the test requires the first page to contain Account A and the second to be empty.
- Kept the existing assertion that Account B can retrieve the viewer identity and Account A, as a non-owner viewer, cannot retrieve the identity list. The story remains part of the suite's existing temporary fixture and cleanup path; no extra persistent users or production data were introduced.
- Updated README and `docs/FEATURE_SCHEMA_GAPS.md` to record the page-boundary assertion and outstanding live execution.
- Integration test commit: `f7d8cb2968a3170e50b31abfda8bfe4a34bfdbaf`; README commit: `2f777f6c0fe894d9899fe6de1fae1bb626206987`; gap-register commit: `e2a0fe1a203fbc37a484b4f721bec4f5b17bb062`.
- **Verification:** test source reviewed; the live two-account Deno suite has not run in this session.

### Actions runner status — Build #1273

- Build #1273 / run `47601136574` was triggered by the integration-test source commit. Job `145929367851` started at `2026-12-06T03:01:36Z` and completed at `03:01:38Z`.
- GitHub reports `ubuntu-latest`, `runner_id=0`, empty runner name and zero steps. No checkout, Gradle, Deno test, Kotlin compilation, JVM/Compose test or APK assembly ran.


### 6 December 2026 — Messenger repository cancellation safety

- Audited `MessagingRepository.kt` and found 37 ordinary `catch (e: Exception)` boundaries that converted coroutine cancellation into normal `NexoMessagingResult(success=false)` values. Added a preceding `CancellationException` catch to all 37 boundaries so message and inbox reads/writes, send/reply/forward, search, reactions, receipts, attachments, signed URLs, album operations, chat themes, disappearing timers, mute/settings and reports propagate cancellation to their caller.
- In `sendTextMessage`, cancellation now also closes the `message_send_result` expected event and records action state `cancelled`, rather than recording a normal send failure and leaving a false missing-event diagnostic.
- Reviewed the previously reported `nexo_notifications_record` overload mismatch during this pass. The compatibility migration `20261203055617_nexo_notification_integer_priority_compatibility.sql` and rollback-only security invariants are already present; the repository log records the live migration as applied and both private overloads verified. No duplicate/unsafe DDL was added.
- Source commit: `2fbd3972e40f8226480889d94c07765a98fcfeb6`; README update: `b68dab02f4b2f94ba2c925151816270835f1ab3a`.
- **Verification:** source-level review only. Cancellation behavior has not been executed in the current Android/JVM test suite.

### Actions runner status — Build #1274

- Build #1274 / run `47601238262` was triggered by the Messenger cancellation-safety commit. Job `145929695206` started at `2026-12-06T03:02:51Z` and completed at `03:02:53Z`.
- GitHub reports `ubuntu-latest`, `runner_id=0`, empty runner name and zero steps. No checkout, Gradle/Kotlin compilation, JVM/Compose tests or APK assembly occurred.


### 6 December 2026 — Chat lifecycle and typing-broadcast cancellation handling

- Added explicit `CancellationException` propagation to the Chat screen's foreground-resume session refresh/incoming-call check and its typing start, heartbeat, delayed stop and explicit stop broadcasts.
- Kept ordinary realtime failures best-effort: typing failure still records the existing diagnostics and does not interrupt text messaging. Cancellation is no longer mislabeled as a normal transport failure when a composable scope or typing job is disposed.
- Reviewed remaining Chat catches: timestamp parsing, synchronous MediaPlayer/Activity operations and temporary-file cleanup remain synchronous fallback/cleanup paths; main conversation, older-message, attachment upload, album upload, mute, receipt and realtime subscription paths already rethrow cancellation.
- Source commit: `75b46d34439541dd1f6841fc5bb6583ba35ff218`; README update: `4277f5e43f4fac9876f497adf71befa957eda4f6`.
- **Verification:** source-level review only; no Android test was run.

### Actions runner status — Build #1275

- Build #1275 / run `47601338607` was triggered by Chat lifecycle/typing cancellation commit. Job `145930015108` started at `2026-12-06T03:04:03Z` and completed at `03:04:05Z`.
- GitHub reports `ubuntu-latest`, `runner_id=0`, empty runner name and zero steps. No checkout, Gradle/Kotlin compilation, JVM/Compose tests or APK assembly occurred.


### 6 December 2026 — Inbox and notification cancellation/retry recovery

- Added `CancellationException` propagation to the four error boundaries in `NotificationsRepository` (feed, unread count, mark-all-read and shared boolean RPC helper) and all three caught read boundaries in `FriendsRepository` (member friends, member follow lists and current-user friends).
- Updated the Notifications screen's privacy-filtered actor-photo signing effect to propagate cancellation while preserving initials/icon fallback on ordinary signed-URL errors.
- Updated the Messages screen inbox loader to propagate cancellation. A failed required `loadMyFriends` call now stops the page before `loadMyConversations` is called, preventing an empty/failed friend list from being passed into a query that could look like a genuinely empty inbox.
- Added production-default injectable inbox readers and a Compose test that verifies: initial friends read fails -> error is displayed and no conversation query runs -> retry succeeds -> only then is the conversation query run and the genuine empty-inbox state shown.
- Source commits: `86b3e3e0d0bc66497ee3764fb914f55460dd7e43`, `786929be6ee62e7cba0769946bd1bccc9a17da58`, `88796584b29cc80f1ad9b04028e6ea845f7c854e`, `8e24e57060bc1659b952365748bcb4c6bf7649e0`, `4872677f6543c317a4a6105b504444df3c4a5dad`, `99f3b41a2fa777026a42c7e7dc4f3f5f7dbdc503`; test commit: `a880a1265759f7b025fdd454d39b457e0451b65b`; README update: `979530a6c1acf8d7d066ee4e74852e1cf11013f5`.
- **Verification:** source-level review only; Compose test has not executed. No successful current-main Gradle or APK build is available.

### Actions runner status — Builds #1276 through #1282

- Build #1276 / run `47601426799`, job `145930292479`, started `2026-12-06T03:05:05Z`; #1277 / run `47601432157`, job `145930307546`, started `03:05:08Z`; #1278 / run `47601438305`, job `145930324228`, started `03:05:12Z`.
- Build #1279 / run `47601483032`, job `145930457674`, started `03:05:41Z`; #1280 / run `47601487408`, job `145930471170`, started `03:05:43Z`.
- Build #1281 / run `47601521430`, job `145930581341`, started `03:06:08Z`; #1282 / run `47601531851`, job `145930616322`, started `03:06:15Z`.
- All seven jobs used `ubuntu-latest` and reported `runner_id=0`, empty runner name and zero steps (completed 1–2 seconds after start). None performed checkout, Gradle/Kotlin compilation, JVM/Compose tests or APK assembly. All remain runner-allocation failures, not source-build results.


### 6 December 2026 — RealtimeKit preset audit and media-track diagnostics

- Used the connected Cloudflare account's read-only RealtimeKit API to inspect the NEXO Community Calls app and its `group_call_host`, `group_call_guest` and `group_call_participant` presets. All three are `GROUP_CALL`; host and guest both have `media.audio.can_produce=ALLOWED` and `media.video.can_produce=ALLOWED`, with mobile and desktop `max_video_streams=9`. Both guest/participant presets cannot disable other participants' audio/video; the host preset can, which is a moderation capability and is not a default-mute value. No Cloudflare preset, account, meeting, token or production resource was modified.
- This rules out a missing preset or explicit audio/video production denial as the immediate configuration cause, but does not prove a media stream is actually transmitted, subscribed or played on-device.
- Added local RealtimeKit snapshots for room-joined/room-state, audio/video enabled flags, microphone/camera permission and presence of local audio/video tracks. Added remote participant snapshots on join and audio/video updates with the actual preset name, enabled flags and audio/video track presence; IDs and display names are never written to diagnostics.
- Added read-only Android audio-route diagnostics at call preparation, SDK initialization, room join, socket reconnection and remote-audio updates: audio mode, system mic-mute state, speakerphone state, current communication-device type (API 31+), voice-call volume and music volume. The app does not force a route, alter volume, toggle media or enable a microphone/camera.
- Official RealtimeKit Android 3.2.0 release notes list connection/media reliability improvements; the remote/local participant API documents the media flags and track properties used here. The client remains pinned to the already configured SDK; no dependency upgrade was made.
- Source commits: `264c0ec66a14c90f40b3fb1008247ad928a17c47`, `072d7060f4d9e6e1ce650a0850a7e4de310a99b0`, `17459cdee3e6df05a2f9ef0bd80c2b17973ceb58`; README update: `c2041348b7d24b1ae290d04c6dbf30b1edfe068b`.
- **Verification:** source/API review only. Android compilation, live two-device call, remote audio playback and camera rendering remain unverified pending a usable build runner and the owner's consolidated device test.

### Actions runner status — Builds #1283 through #1285

- Build #1283 / run `47601945348`, job `145931920112`, was triggered by local/remote track diagnostics; started `2026-12-06T03:11:08Z`, completed `03:11:09Z`.
- Build #1284 / run `47601993782`, job `145932074193`, was triggered by Android audio-route diagnostics; started `03:11:41Z`, completed `03:11:42Z`.
- Build #1285 / run `47602020789`, job `145932165118`, was triggered by remote audio update route sampling; started `03:12:01Z`, completed `03:12:02Z`.
- All three jobs used `ubuntu-latest` and failed before runner allocation with `runner_id=0`, empty runner name and zero steps. No checkout, Gradle, Kotlin compile, JVM/Compose test or APK assembly occurred.


### 6 December 2026 — Participant-scoped Call History and Missed Calls

- Added `CallRepository.loadCallHistory(limit, offset)`. The first query reads only rows for the authenticated user from `call_participants`, orders by `invited_at` and fetches one extra row to determine pagination. The second query retrieves the corresponding `call_sessions` rows under the existing participant-only RLS policy. It never broadens access, adds writes or changes RLS. If any referenced session cannot be read, the loader returns a retryable error instead of silently dropping it.
- Extended the call row models with the existing initiator and lifecycle timestamps, and introduced typed call-history item/page results. Both repository and UI layers propagate coroutine cancellation.
- Added a Call History action to Messages with All/Missed filters, incoming/outgoing/missed/declined/cancelled status, audio/video type, localised timestamp, in-place refresh/retry and paginated loading. A failed refresh preserves old entries and retries the refresh; a failed next-page load retains existing entries and retries the same offset. Empty missed filters can continue scanning later pages.
- Call/chat navigation routes the conversation ID through Messages' existing membership-filtered, paginated inbox resolver rather than constructing a conversation or assuming its type. If a session cannot be read through RLS, the history query fails visibly.
- Missed-call FCM intents open Messages → Call History with Missed selected, and the in-app missed-call notification action uses the same path. A missed-call intent clears any conversation deep link so it cannot race and open the chat instead. Ordinary notification and conversation routes remain unchanged.
- Added three Compose tests in `NexoMessagesInboxUiTest`: inbox friend-lookup failure → retry → genuine empty inbox; call-history fetch failure → retry → missed audio call/filter; and a missed-call open request → call-history dialog with Missed selected. These tests are committed as source only and have not executed.
- Source/test commits include `b8d2633248176a9cb593e1ab087459836f880ae1`, `e7ececf395eea988956d935ae8df0562003754d9`, `470e738e40632544e7c78d191bc2027d0721773e`, `96651849d66620900870230ad43adaabcdae3ab9`, `b53ad89a93e85c18652db48bd1f4248b2f70d611`, `8ae5616d1f8cbb9aa13ddbbce0cb8d0c078843ac`, `3626346a873655436ed065492ea495666dc92938`, `43467f7841a70d250b5ddb98acc40c7a1d4be0b4`, `929c5ed0541e28a027ba46f73422c2a856298b13`, `56b3fa85eec673807e24c2a8c2222fcf2061e294`, `84d35bd6d26e22aabb94d863eb35d79d3dcf07bd`, `1b35a0fcdbe2bbaf31e2138f7e6e873f16a48ebe`, `ff19865ea985ba8bd45b40568e2362397f47af62`, `3416af7d1e9c4935ad2404b5a00b0a6bbf96744a`, `b471820a9456a7f147f7f472e4bc04b7e8aba90e`, and `67cba1edf231508d0fb5221937f5a5ef5cd2d248`. Documentation commit: `d67c360b9dc8be62fd005617c6aa359471ce0cf8`.
- **Verification:** source-level review only. The call-history Compose tests, current-main Gradle build, device behavior and two-account call acceptance remain pending. No successful current-main APK build is claimed.

### Actions runner status — Builds #1287–#1302

- Builds #1287 through #1302 were triggered by the call-history implementation and its incremental review fixes. Each GitHub Actions job completed within approximately 1–2 seconds with `runner_id=0`, an empty runner name and an empty step list.
- Latest Build #1302 / run `47602925959` / job `145935010764` was triggered by commit `67cba1edf231508d0fb5221937f5a5ef5cd2d248`; it started at `2026-12-06T03:22:34Z` and completed at `03:22:36Z` without runner allocation.
- No checkout, dependency installation, Gradle/Kotlin compilation, JVM/Compose tests, Deno tests or APK packaging ran for these jobs. The repeated result is a GitHub-hosted runner allocation failure, not evidence of source compilation failure or success.


### 6 December 2026 — Native RealtimeKit screen-share state diagnostics

- Verified against the current RealtimeKit Android reference that the default More-options bottom sheet includes Screen Share, and that Android UI Kit's local participant exposes `screenShareEnabled`, `onScreenShareUpdate(isEnabled)` and `onScreenShareStartFailed(reason)`. NEXO starts the meeting through `RealtimeKitUIBuilder.build(uiKitInfo)` and `uiKit.startMeeting()`, so the native SDK UI remains the single source of the user's screen-share consent/start/stop flow.
- Added local screen-share enabled state to the existing local media snapshot and wired the SDK's local screen-share update/start-failure callbacks into the redacted diagnostics. A failure records only whether an error reason was present, not the raw string; no screen contents, participant identifiers, tokens or names are collected.
- Confirmed the app-owned Android manifest already includes `FOREGROUND_SERVICE_MEDIA_PROJECTION`. It does **not** declare an app-owned service with `android:foregroundServiceType="mediaProjection"`. Android's current media-projection requirements say a target-34+ app must have both the permission and a foreground service declared with the `mediaProjection` type, and must obtain user consent for each capture session. The SDK may merge the required service from its own manifest, but this cannot be confirmed until `processDebugManifest`/a merged manifest can be inspected. No fake app service was added and screen-share acceptance remains open.
- Official references reviewed: RealtimeKit Android Local Participant API (https://developers.cloudflare.com/realtime/realtimekit/humans/core/local-participant/), RealtimeKit Android `RtkMeetingOptionBottomSheet` (https://developers.cloudflare.com/realtime/realtimekit/humans/ui-kit/api-reference/android/meeting-option-bottomsheet/), Android Media Projection (https://developer.android.com/media/grow/media-projection), and Android `ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` (https://developer.android.com/reference/android/content/pm/ServiceInfo#FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION).
- Source commit: `81b887cbbf606eb10be0009700849c9d6bf366a5`; README acceptance update: `a1c71c24b81156adb32355e101d22408e81789fc`.
- **Verification:** source/API review only. Build #1303 failed before runner allocation; merged manifest, Android 14+ consent prompt, share stop, background lifecycle and remote rendering still require build/device acceptance.

### Actions runner status — Build #1303

- Build #1303 / run `47603449672` was triggered by local RealtimeKit screen-share state/failure diagnostics, commit `81b887cbbf606eb10be0009700849c9d6bf366a5`.
- Job `145936670213` used `ubuntu-latest`, started at `2026-12-06T03:28:45Z` and completed at `03:28:46Z` with `runner_id=0`, empty runner name and zero steps.
- No checkout, Gradle manifest merge, Kotlin compilation, JVM/Compose tests or APK assembly occurred.

### 6 December 2026 — Adaptive Groups community two-pane layout

- Added a wide-screen/book-fold two-pane layout to Groups using the two real content areas already present in the screen: **My groups** and **Invitations**. The wider primary pane shows the member's groups; the secondary pane shows pending invitations with Accept/Decline actions.
- Reused the shared fold-posture breakpoint helper and physical hinge-gap calculation. The normal wide-screen breakpoint is 840dp; a separating book posture uses the shared 560dp adaptive breakpoint and reserves the reported hinge width.
- Compact windows keep the existing My groups / Invitations filter chips and display one list at a time. Notification-driven openInvitationsInitially state remains intact.
- Extracted the group and invitation lists into shared composables so compact and expanded layouts use the same card content and callbacks. Create, manage, leave, open-chat, accept and decline operations still call the existing GroupRepository methods. Private group-avatar signed-URL resolution is unchanged.
- No database, RLS, storage policy, repository contract, navigation destination or call/messaging behavior changed.
- Source commit: `32089f5b9351fc14d5487a1133c1bb45e620276f`.
- **Verification:** a post-commit source re-read confirmed the shared two-pane breakpoint/gutter helpers, both pane contents, compact filter chips, invitation accept/decline calls, group management/leave/open actions and notification-driven invitation state remain present. No Gradle/JVM/Compose test or APK build has run for this change; current-main build/device acceptance remains pending.

### 6 December 2026 — Channel Publishers dialog retry and error separation

- Added one reload function for publisher/member reads and reused it for initial loading and manual retry. A failed member query now renders the shared NEXO error/retry state rather than leaving an error label above a misleading empty list.
- Separated read errors from promote/remove action errors so a failed member mutation remains visible without incorrectly presenting it as a list-fetch failure.
- Propagated coroutine cancellation from both the reload and publisher mutation paths. The action's working state is still reset in finally; the Done action is disabled while loading or while a mutation is in progress.
- Bounded the publisher LazyColumn inside the dialog so longer member lists remain scrollable without forcing an unbounded AlertDialog content measurement.
- Source commits: `b9e2073a8ab97381f7108af30599a34a8cf6223b` and `0232fae5daea1aa2baa92a70f899041a4bef9e7e` (the latter adds the required Compose `heightIn` import for the bounded list).
- **Verification:** post-commit source review confirms the retry action calls the same member loader, fetch errors are distinct from mutation errors, cancellation is rethrown, and the dialog list is height-bounded. No Gradle/JVM/Compose test or APK build has run for this change.

### 6 December 2026 — Group Management dialog data retry and cancellation

- Consolidated the dialog's member, pending-invitation and friend-candidate reads into a single retryable reload state. The dialog no longer labels failed member/friend reads as genuine empty results; it shows the shared NEXO error state and retries the same loader.
- Corrected the friend-candidate result handling: FriendsRepository failures now surface their returned error instead of being silently converted into an empty friend list.
- Kept group-detail editing available as a separate form area, but disabled edit/policy actions while initial or retry loading is active. Member role changes, member removal, inviting friends and revoking invitations remain intact.
- Separated read errors from upload/save/policy/member/invitation action errors. Propagated CancellationException through reload and each group-management action; working flags still reset in finally.
- Source commits: `519152338714aa8a25b00e432ef6c7631345da34`, `1e114044b45fb731bf507641d3e8a3909078c84`, and `7508343f4658827b9e74f65614d2c9b332977c53`.
- **Verification:** post-commit static source checks confirmed the retry path, separate error states, friend-fetch error propagation, cancellation handlers and existing create/edit/manage actions. No Gradle/JVM/Compose test or APK build has run for this change.

### 6 December 2026 — Group Management dialog data retry and cancellation

- Consolidated the dialog's member, pending-invitation and friend-candidate reads into a single retryable reload state. The dialog no longer labels failed member/friend reads as genuine empty results; it shows the shared NEXO error state and retries the same loader.
- Corrected the friend-candidate result handling: FriendsRepository failures now surface their returned error instead of being silently converted into an empty friend list.
- Kept group-detail editing available as a separate form area, but disabled edit/policy actions while initial or retry loading is active. Member role changes, member removal, inviting friends and revoking invitations remain intact.
- Separated read errors from upload/save/policy/member/invitation action errors. Propagated CancellationException through reload and each group-management action; working flags still reset in finally.
- Source commits: `519152338714aa8a25b00e432ef6c7631345da34`, `1e114044b45fb731bf507641d3e8a3909078c84`, and `7508343f4658827b9e74f65614d2c9b332977c53`.
- **Verification:** post-commit static source checks confirmed the retry path, separate error states, friend-fetch error propagation, cancellation handlers and existing create/edit/manage actions. No Gradle/JVM/Compose test or APK build has run for this change.

### 6 December 2026 — Incoming message-request user reporting

- Added a Report action on incoming pending message requests. The dialog uses the same eight server-allowlisted reasons as message reporting, supports optional details up to 2,000 characters, and identifies the request sender as the reported user.
- Reused the existing `MessagingRepository.submitMessageReport` / `nexo_messaging_submit_report` path. The report is deliberately user-only (`p_message_id = NULL`, `p_reported_user_id = request.requesterId`); it does not fabricate or attach a message ID.
- Read-only inspection of the live function definition confirmed that it requires an authenticated active reporter, validates the reason allowlist and details length, rejects self-reporting, checks the reported profile exists, inserts only into `message_reports`, uses an empty `search_path`, and grants function execution to `authenticated` (plus database owner/service role). A separate live catalog check confirmed RLS is enabled on `message_reports`; the app continues to submit through the RPC rather than direct table writes.
- Added a separate in-dialog report error state so a failed submission can be retried without closing the dialog or losing the selected reason. Coroutine cancellation is rethrown, and submit controls remain disabled during the request.
- Added two Compose UI test methods: user-only report fields are asserted (`message_id` null, reported user equal to the incoming requester), and a simulated first-attempt failure remains visible in the dialog before the second attempt succeeds.
- Source commits: `f404a5d4d0c122529045fa4187f744404b1663a2`, `24460986538edc1076b73c75e0ee1bef844b03dc`, `dadbce7e37e6f4cab09f1e29ac42290fa901f94e` and `51dbb124a4e0efffca15f2e990888fe76d9b575e`.
- **Verification:** post-commit source inspection confirmed the user-only RPC parameters, reason allowlist, details cap, cancellation handling and success/error UI. The two Compose tests are committed but not executed. No Gradle/JVM/Compose suite or APK build is claimed.

### 6 December 2026 — Confirmed Block & decline for incoming message requests

- Added a separate destructive confirmation before blocking the sender and declining an incoming message request. The confirmation explains that blocking also removes an existing friend/follow connection, matching the existing `nexo_block_user` behavior.
- Reused the existing request-response and member-block APIs; no schema changes or new RPCs. The operation declines first, then blocks. This order ensures a failed decline prevents any block call. If decline succeeds but the block fails, the request remains declined and the UI explicitly reports the partial result and directs the member to block from the profile.
- The live database catalog check confirmed both `nexo_messaging_respond_to_message_request(uuid, boolean)` and `nexo_block_user(uuid)` are SECURITY DEFINER functions with an empty search_path and EXECUTE granted to `authenticated` (plus the database owner and service role), not `anon`.
- Added injectable request-response/block actions and two additional Compose tests for successful decline-then-block ordering and explicit partial-failure messaging. Combined with the two incoming-request report tests, the Messages inbox UI test class now contains seven test methods.
- Source commits: `f47e61c260b9e3a393d54703be42169a0ad2a572`, `9ba51e2d7275be94a074b8cfb57b684ab93b2a47`, `7cf5b37f556cc13639390a685e8f9882c73ebc8f` and `e513dc5212302a0ae6d3dff904b37f79815d3d44`.
- **Verification:** post-commit source audit confirms decline is called before block, a declined request prevents the block call when declining fails, and partial completion is surfaced. Live function privileges were inspected read-only. Compose tests are committed but not executed; no Gradle/APK verification is claimed.

### 6 December 2026 — Per-user message audience privacy controls

- Extended `MessagingReadReceiptPrivacySection` in Settings with the missing `Everyone`, `Friends only` and `Nobody` choices. The descriptions mirror the existing server-side behavior: non-friends send requests under Friends only; Nobody blocks new direct conversations and message requests. The existing read-receipts switch remains available.
- Added `MessagingRepository.loadMessagingPrivacy()`. It reads only the signed-in user's `message_privacy_settings` row through the existing PostgREST SELECT policy and defaults to `friends_only` when that user has no row, matching the server-side conversation-start default. Values are checked against the three supported settings, and cancellation propagates.
- Live read-only catalog inspection confirmed `message_privacy_settings` has RLS enabled, an authenticated SELECT policy constrained to `user_id = auth.uid()`, and no general authenticated INSERT/UPDATE path used by the app. The existing `nexo_messaging_update_privacy(text)` SECURITY DEFINER RPC has an empty search_path, validates the three values, writes only the `auth.uid()` row, and is executable by `authenticated` (not `anon`).
- Save failures roll the selected value back and remain visible; initial read failures show the shared retry state. The read-receipts loader and saver also now have cancellation-safe error handling and retryable initial-load failures.
- Added three Compose tests for loading/saving a choice, failed-save rollback/retry, and failed-load retry.
- Source commits: `f598338a77c82d3dbe579f5ab0273444eb490151`, `368757ae347aab590be1fcd243af633a1f41f27d`, `9cab69e3e85050842b6923b31ce22c7a29265b15`; Compose test file commit: `b95ec2553c6a6f558342383cc8386d2223aec42e`.
- **Verification:** post-commit source inspection confirmed the three choices, RLS-scoped owner read, RPC update, default behavior, rollback, retry states and test source. The three Compose tests are not yet executed; no Gradle/APK verification is claimed.

### 6 December 2026 — Message request filtering and history

- Added Pending, Incoming, Sent and History filters with live counts. Pending keeps the previous all-pending behavior as the default; Incoming and Sent narrow the respective direction, and History shows accepted/declined requests.
- Historical entries use the direction and status from the existing request RPC; no schema or RPC changes. Accept, Decline, Report and Block & decline actions remain available only on incoming pending requests.
- Arranged filter chips in two rows so all four choices fit compact phone widths without horizontal scrolling.
- Added a Compose UI test with incoming/outgoing pending plus incoming/outgoing accepted/declined fixtures and assertions for filter-specific results. `NexoMessagesInboxUiTest` now contains eight test methods.
- Source commits: `6c6b225e12024aad0929f90a19a9088baf871ce4`, `b13c743313586014280beab5e4baa58ff4e8b53b`, `e0bcb89df307cf9e20be209ba4beb6d75591622b`; Compose test commit: `3b88054318707a5af2fc17a109950c85bfee638f`.
- **Verification:** post-commit source inspection confirmed all four filters, counts, direction/status display, and that destructive/report actions remain restricted to incoming pending requests. The Compose test source is committed but not executed; no Gradle/APK verification is claimed.

### 6 December 2026 — Notification preference cancellation and cleanup

- Made notification-preference loading propagate `CancellationException` and clear the loading indicator in `finally`. Unexpected thrown failures now become a retryable user-facing load error instead of leaving the section stuck.
- Wrapped each boolean preference save and quiet-hours update in cancellation-safe error handling with `isSaving` cleanup in `finally`. A thrown or returned error no longer leaves the entire preference section permanently disabled.
- Consolidated quiet-hours enable/disable and schedule save onto the same `updateQuietHours` operation; existing notification fields, validation and repository contracts are unchanged.
- **Verification:** post-commit source inspection confirmed the shared quiet-hours path, cancellation propagation and loading/saving cleanup. No new test file was added for this screen; no Gradle/JVM/Compose test or APK build has run for this change.
- Source commit: `9172882d17139f416ee96b919195d26e8d178b97`.

### 6 December 2026 — Profile album and Story creation cancellation safety

- Replaced the eight `runCatching` suspend-operation wrappers in `ProfileAlbumsRepository` with a repository result helper that rethrows `CancellationException` and wraps only ordinary exceptions. This covers album create/update/delete, album and item reads, upload, item removal and ordering.
- Replaced best-effort signed-URL `runCatching` wrappers with a nullable helper that still propagates cancellation, so a cancelled album screen load is not silently converted into a successful result with missing media URLs.
- In the upload rollback path, cancellation during item registration now propagates without being swallowed by the ordinary cleanup catch; cleanup errors cannot hide the original registration error. A cancellation during cleanup is also propagated.
- Made the multi-photo upload flow rethrow cancellation while retaining per-file cache cleanup, an outer error state and an outer `finally` that always resets `isUploading`. The 200-photo limit early return also runs through that `finally`.
- Made album create/update propagate cancellation, surface unexpected thrown errors and always reset `savingAlbum` in `finally`.
- Updated Story creation submission to rethrow cancellation rather than displaying it as an ordinary share failure; the `saving` flag still resets in `finally`. Added `NexoStoryCreateUiTest.cancelledStorySubmitClearsSavingAndAllowsRetry`.
- Source commits: `c228f5106839b12d94d6ec2f9c815d6fa51a7c4f`, `104dd77dd48003402d924f0cbaec0d0a9f7bf042`, `88c00e09cc00ad6096a5a3d347942b2d7b15d839`; Compose test commit: `d08da4b39f11f55b4d907f5edf7e05e02d76331b`.
- **Verification:** post-commit static source checks confirmed all eight suspend repository operations use the cancellation-aware helper, both signed-URL paths preserve cancellation, cached upload files are cleaned in `finally`, upload/save flags reset in `finally`, and the Story cancellation test is committed. No Gradle/JVM/Compose test or APK build has run for this change.

### 6 December 2026 — Cross-screen and repository cancellation audit

- Replaced all 29 `runCatching` wrappers in `PostsRepository` with a suspend Result helper that rethrows `CancellationException` and wraps ordinary exceptions. Covered feed preference reads/writes, post create/update/delete/repost, reactions, comments/replies, threaded comment pages, reports/moderation, post drafts and attachment operations. The cursor-page `return@runCatching` was updated to its new helper label without changing its empty-page result.
- Converted all three `ShortVideoRepository` Result methods and both best-effort signed video URL calls to cancellation-aware helpers.
- Converted all three `ProfilePinRepository` and all five `ProfileFeaturedRepository` Result methods to cancellation-aware helpers. Featured signed-media lookup remains optional but no longer swallows cancellation.
- Added cancellation-first handling to Story media registration and outer upload cleanup. Cancellation is rethrown; storage cleanup errors cannot mask a normal registration failure; temporary media is still removed in `finally`.
- Preserved cancellation in system-announcement permission checks and publication while keeping the ordinary permission-failure fallback (`false`) and `Result.failure` contract.
- Added cancellation handling to the six generic exception boundaries in Channels and six in Friends. The covered paths include channel feed refresh/create/follow/leave, friend-list loading, follow/unfollow/unfriend, start-conversation and private friend-photo signing.
- Added cancellation handling to Contact QR load/resolve/rotate/revoke actions. The synchronous Google Play scanner startup handler remains a normal synchronous error handler.
- Hardened PresenceRepository: last-active reads/writes and subscription setup propagate cancellation; channel removal during start-failure, stop and observer teardown is run in `NonCancellable` cleanup so interrupted lifecycle jobs do not leak Realtime channels.
- Source commits: `31eafcf8ae0871d345adadafde0538441c33a080` (PostsRepository), `29a8697c5f018aeb3f7d9b9e28e3bfd08b617cb6` (ShortVideoRepository), `c1f40da18938438e3ba7d6da16fd346635df3b4a` (ProfilePinRepository), `df725184ade81810c6f3eff5f63946c8b41413df` (ProfileFeaturedRepository), `0b56416dced7758c9ce54a1fe5092f941a180f66` (StoriesRepository), `14987cd6807101ccaf3a5073d743a6156ff1546b` and `6f3348b453624c87e181b3c7b5a80b72a5aa9170` (SystemAnnouncementsRepository), `320de965141c61a51e8f622f65ff3826682e73aa` (ChannelsScreen), `7ca669baab894aef2a392c0faabea4ae3309e783` (FriendsScreen), `ba61c55b214f68b6c1c9b617a106099912b65093` (ContactQrScreen), and `e830f946c39004c8baaaffd836ecc75ea725d58b` (PresenceRepository).
- **Verification:** post-commit static checks confirmed all targeted wrappers/catches, helper counts, cancellation rethrows and presence cleanup paths. The Story submit cancellation Compose test is committed at `d08da4b39f11f55b4d907f5edf7e05e02d76331b` but has not been executed. No Gradle/JVM/Compose suite or APK build is claimed.

### 6 December 2026 — Feed, session migration, client shutdown and APK updater cancellation

- Replaced the feed author's optional signed-photo `runCatching` with cancellation-aware fallback handling. A failed/private/expired photo remains an initials fallback, while a cancelled feed lifecycle job now propagates.
- Updated the legacy default-session migration: suspend `SettingsSessionManager.loadSession()` and `deleteSession()` now rethrow cancellation, while ordinary legacy-load failure still falls back to no migrated session and ordinary cleanup failure keeps the already-written encrypted copy.
- Changed old Supabase client shutdown during account-slot activation to run in `withContext(NonCancellable)`. The new active client is installed first; best-effort old-client cleanup then runs even if the account-switch caller is cancelled. Normal cleanup failures do not revert the activated slot.
- Reworked APK update manifest checks and download to return `Result` for ordinary failures while propagating `CancellationException`. Download loops now check coroutine activity before and after each 64 KiB read; temporary `.part` files are deleted on both cancellation and ordinary error, and HTTP connections always disconnect. The verified APK is renamed only after package name, installed signing certificate, version code, size and SHA-256 checks pass.
- Source commits: `4c5bd23d0b5b86518f34964033be7fd6a39856f4` (LiveFeedScreen), `ad0f240f7118816336c5d49aee96bbaf5bf74966` (NexoEncryptedSessionManager), `94d68185e9072a68f00d7a7f9fb9a38996ebded2` (SupabaseClient), `04c99f639ebdc18e0aff65bdbe8ccc22cfb9a9b6` (AppUpdateRepository).
- **Verification:** post-commit source audit passed for feed signed-photo cancellation, legacy-session load/delete cancellation, NonCancellable active-client shutdown, both updater methods' explicit cancellation handling, per-chunk checks, temporary-file deletion, and both HTTP disconnect paths. No Gradle/JVM/Compose test or APK build has run for this batch.

### 6 December 2026 — Notifications screen loading, pagination and action failures

- Split notification initial-load failures, load-more failures and mutation/action failures into separate states. Initial refresh clears only page state; load-more errors remain visible in the list footer and retry the same offset without discarding already displayed rows.
- Added `finally` cleanup for first-page and pagination loading flags and cancellation-first exception handling for mark-all-read, per-item read/unread, open-to-mark-read and delete actions. Action failures are displayed in a visible banner while existing notification cards remain.
- Realtime teardown now removes the notification channel inside `NonCancellable` cleanup after cancelling its collector.
- Added injectable user identity, realtime enable/disable, page/count loaders, read/unread/delete actions and actor-photo URL loader to `NotificationsScreen`, preserving the original repository-backed defaults. Tests can disable live Realtime subscriptions without configuring a Supabase session.
- Added three Compose test methods in `NexoNotificationsUiTest`: initial-load failure then retry, older-page failure with an in-list retry while preserving the first page, and mark-all-read failure while retaining the notification row.
- Source commits: `a902686bd9c7aef1147d0d6d690cd3fa8e24dfd1` and `45e619e13aba74b2180714fdfa5db81de35ba8c0`; test commits: `33ddae91b2443b5149b87d496c71cfbaeb9e00ab` and `8e0e50b39af7857f7e40a03bff9077dc990c9bf8`.
- **Verification:** static source review passed for injection defaults, all loader/action call sites, `finally` state cleanup, separate page/action error UI, cancellation handling, non-cancellable Realtime cleanup, and all three test cases. Compose tests are not executed; no Gradle/APK verification is claimed.

### 6 December 2026 — Auth, profile, MFA and group-member cancellation boundaries

- Added cancellation-first exception handling to the seven asynchronous error boundaries in AuthScreen, preserving registration/login/recovery errors and the existing loading cleanup. Synchronous country/locale hints and date validation keep their existing best-effort behavior.
- Added cancellation-first handling to eight Edit Profile error boundaries covering media selection/cropping, camera preparation, avatar/cover upload and profile save. Existing error copy and in-progress cleanup in `finally` are unchanged.
- Added cancellation-first handling to twelve MFA and device-security boundaries covering authenticator setup/verification/removal, security-event reads/actions, session revocation and push-device removal. Existing state cleanup and messages remain in their original `finally`/error paths.
- Added cancellation-first handling to the other-member profile's async data and relationship actions, including friend request, follow/unfollow, unfriend, block/restrict and realtime last-active observation. The best-effort timestamp parsing/photo fallbacks remain optional for ordinary exceptions.
- Updated `GroupRepository.loadGroupMembers`: a normal profile-enrichment error still falls back to a generic member row, but cancellation now propagates rather than being mistaken for an unavailable profile.
- Source commits: `3d6cf0d2b9b689ffb7eb404de16ec9d214c58695` (AuthScreen), `2cadae72d0690d25b86da7b970a474de9eee3f56` (EditProfileScreen), `51fb8516014f63076221f7e96800eeecc187e097` (NexoMfaScreens), `d23266a243d0535a46dcaf49a692e6b9d474d8e3` (OtherUserProfileScreen), and `16e9d40dc3b67fe24fc22a618f8bd12cda9dfd7a` (GroupRepository).
- **Verification:** post-commit static source review confirmed that generic asynchronous catches are preceded by explicit cancellation rethrows and the original `finally` blocks remain. No new UI tests were added for this batch; no Gradle/JVM/Compose suite or APK build has run.

### 6 December 2026 — Member profile route and privacy/action UI test scaffolding

- Extracted `NexoOtherMemberProfileActions` from the other-member profile screen and reused it in production. Friend, incoming/outgoing request, non-friend, message/follow and block/restrict states retain their existing enabled-state rules, callbacks and labels.
- Extracted `NexoMemberProfilePrivacyGate` and used it around profile details, friend counts and adaptive profile content. Unapproved viewers continue to receive the existing locked/private explanation; approved viewers see the previously gated content.
- Added `NexoMemberProfileRoute` as a small injectable route boundary. `MainActivity` now uses it for the selected-member profile branch, retains the existing back behavior and conversation transition, and removes the previous `!!` dereference of the selected member ID.
- Expanded `NexoProfileUiTest` to thirteen tests: existing owner/non-owner pin tests, friend and non-friend action fixtures, blocked-member disabled-action/unblock assertions, private versus approved profile visibility, open/back route transition, and the existing Reels/timeline/Featured loading/retry tests.
- Source commits: `aa4a427dfb36f3fd704233f52f970ab64971d9f3` (action and privacy components), `9510650ac1c70c74fae07f8e39183a9e1f3b9deb` (injectable route boundary), and `224adba70259ea4d54b9c449460ee930c66d3111` (MainActivity route integration). Test commits: `feff5cefe4d36245303c624d8616ee3377c46773`, `c223cafd93797309caac8d20b67c103d3f14d0cc`, and `ef790ab01b2ffa74bfec877c3519a2fcbb4284ab`.
- **Verification:** static post-commit review confirmed the production screen reuses the extracted action/privacy composables, MainActivity calls the new route component, the route defaults to `OtherUserProfileScreen`, previous pin tests remain, and all thirteen profile test methods are present. Compose tests have not been executed. The separate live two-account owner/friend/non-friend/blocked-profile authorization acceptance remains open; no real RLS authorization result is claimed.

### 6 December 2026 — Profile UI test scaffold completion

- Completed the route/profile subtask and all remaining child items under the auth-state/routing/shared-component/profile-privacy test-scaffolding checklist. The parent item is now checked as source/test scaffolding work; this does not imply that Android Compose tests have run.
- The latest profile suite contains thirteen methods, including owner and non-owner post-pinning controls, friend/non-friend/blocked relationship states, private and approved profile content, member-profile open/back route changes, and existing Reels/timeline/Featured retry coverage.
- The new `NexoMemberProfileRoute` is integrated in MainActivity and defaults to the real `OtherUserProfileScreen`; test-only injected content allows route transitions to be exercised without a Supabase session.
- Relevant source commits: `aa4a427dfb36f3fd704233f52f970ab64971d9f3`, `9510650ac1c70c74fae07f8e39183a9e1f3b9deb`, `224adba70259ea4d54b9c449460ee930c66d3111`. Relevant test commits: `feff5cefe4d36245303c624d8616ee3377c46773`, `c223cafd93797309caac8d20b67c103d3f14d0cc`, `ef790ab01b2ffa74bfec877c3519a2fcbb4284ab`.
- **Verification:** post-commit static source review passed; 13 profile test methods are present. Android/JVM/Compose execution and live two-account privacy/RLS acceptance remain pending.

### 6 December 2026 — Reels pagination retry and empty/error separation

- Added `loadMoreError` to the profile Reels screen. A failed older-page fetch no longer overwrites the first-page error, clears already-loaded video rows, or hides behind a spinner. It renders a retry action in the LazyColumn footer.
- The automatic near-end loader now stops while a page error is visible. Pressing Retry clears the page error and calls `loadPage(reset = false)`, which uses the same offset and preserves the existing videos. A successful page clears the error and updates `hasMore` normally.
- Split the empty feed rendering: first-page failures use the shared `NexoErrorState`; a real empty result uses `NexoEmptyState`. Load-more progress now uses shared `NexoLoadingState` in the list footer.
- Added two Compose UI tests for the pagination retry callback and shared loading message in `NexoShortVideoPaginationUiTest`.
- Source commit: `b900c583dc8475641f4a8e0b3444b2a7f950ba3d`; test commit: `aab075b11ffed3069f2c9d6077404673501c69d2`.
- **Verification:** static source review confirmed the dedicated page-error state, same-page retry, preservation of existing video rows, automatic retry-loop guard, shared initial error/empty/loading UI, and both test methods. Tests are committed but not executed; no Gradle/APK verification is claimed.

### 6 December 2026 — Reels pagination correction and dual-feed completion

- Follow-up source review identified that `NexoShortVideoScreen.kt` contains both the general Reels feed and a separate profile-scoped Reels section. Completed the dedicated pagination-error state in both scopes rather than assuming a single feed composable.
- The general feed now renders an independent bottom retry overlay and keeps its initial-load/true-empty states distinct. Its empty-state copy is community-feed copy and does not reference profile-only variables.
- The profile-scoped Reels section now declares its own `loadMoreError`, clears it on profile reset, retains its loaded videos after a failed older-page request, guards automatic near-end loading while an error is present, and exposes the shared footer retry for the same page.
- Source correction/dual-feed completion commit: `dd7ae423cb3f350157c258a5ec119cc7058125c8`. Existing two Compose tests continue to exercise the shared pagination status component.
- **Verification:** fresh source re-read checked each composable separately: the general feed has its own page error state and no profile-only identifiers; the profile feed has its own state, retry callback and auto-retry guard; both use the shared pagination status component; the profile feed uses shared error and true-empty states. Tests remain unexecuted and no build is claimed.

### 6 December 2026 — Expanded member relationship-state fixtures

- Extended `NexoProfileUiTest` with three more isolated cases: incoming friend requests expose Accept/Reject callbacks; outgoing pending requests expose Cancel Request; restricted friends retain messaging and follow/friend status while exposing Remove restriction.
- The profile UI suite now contains sixteen Compose test methods. These tests exercise the extracted production `NexoOtherMemberProfileActions`, not a separate mock rendering of relationship logic.
- **Verification:** static source inspection counted sixteen `@Test` methods and confirmed the new incoming, outgoing and restricted fixtures assert their callbacks and visible state. The Android Compose suite remains unexecuted.

### 6 December 2026 — Comment Moderation cancellation handling

- Added explicit `CancellationException` rethrows before generic exception handling in the asynchronous Comment Moderation boundaries. Cancelled screen jobs are no longer transformed into ordinary moderation/load failures; existing user-facing failure messages and cleanup blocks remain intact.
- Source audit: 2 cancellation handlers remain in the screen and 2 generic ordinary-exception handlers remain for the normal failure branch. Source commit: `94b3337f4fd9ee1c9b3557eb3bc8a31af57e0ada`.
- **Verification:** current `main` file was re-fetched after the update; the cancellation import and handlers are present. No Compose tests or Gradle/APK build were run for this screen.

### 6 December 2026 — Multiple comment attachments on Android

- Changed the Home/profile comment composer from a single-media picker to `PickMultipleVisualMedia`, supporting up to four JPG/PNG/WebP/GIF/MP4 items per comment. Users can add to the existing selection, remove individual items, see attachment count and preview each selected image/video.
- Enforced the existing server maximum of four media rows and each file's existing 25 MiB limit. Because Android keeps prepared byte arrays while a comment is submitted, the composer also enforces a 25 MiB aggregate client-selection budget and checks the running total as files are read to avoid first loading an oversized multi-file batch into memory.
- Changed `NexoCommentMediaUpload` use and the `LivePostCard` callback contract to pass a list. Home feed and profile timeline now route an empty list to the original text/reply RPC and a non-empty list to `addCommentWithMedia`.
- Updated `PostsRepository.addCommentWithMedia` to validate every item/signature, upload each item resumably to the existing private bucket, register ordered `p_sort_order` values 0–3, and track every object path. On failure or cancellation it deletes all attempted object paths and soft-deletes the newly created comment in `NonCancellable` cleanup; the existing worker remains responsible for queued registered-media cleanup.
- Extended `NexoCommentMediaRulesTest` with selection count and aggregate-size cases. Extended `social_messaging_integration_test.ts` source to upload/register/read four ordered attachments and verify that an additional fifth registration is rejected; all test objects are tracked in the suite cleanup list.
- Source commits: `6297f018fe417708f4960292828ed68cb2a92ad2` (rules), `b0ed90bdc146c8d06f6eabfc579b322bc1e53346` (repository list upload and rollback), `9e111cb39309902df520d61b81e1226c1b7aa335` (multi-select UI), `d1fa14f3ed2ec4a4d65dada1eb1de51b373de187` (incremental memory bound), `3a093d2e06d5cf7c9da41f5a2eafd1da9dc585d6` (stable comment ID use), `bbfcf4e3d082c4f77555f7d50e93e2de075c7fb0` (Home callback), and `283bc56841c06d1f0a1bad58ff6885f46d014574` (profile callback). Test commits: `4a7646a5077a24cbefb285971bdb7212b48b68fa` (JVM rule cases) and `1ad2e5f535e3d12b77ec7f6a60cbdc967c5c05e2` (Deno integration-test source).
- **Verification:** post-commit source re-read confirmed multi-select contract, additive selection, per-item removal, live count, total-size checks while reading, list callback wiring in Home/profile, per-file signature validation, ordered registration, NonCancellable cleanup of all paths/comment, and the new JVM/Deno test source. The test suites and Android build have not been executed; live two-account acceptance remains pending.

### 6 December 2026 — Restore Profile Albums UI and correct retry routing

- Restored the full Profile Albums UI from the repository's last complete screen version after a prior broad source replacement had removed the photo grid and create/edit dialog. Restored set-cover, reorder, remove-photo, delete-empty-album, visibility selection and editor copy.
- Kept the prior cancellation-safety improvements but reapplied them with exact operation boundaries: photo-cache preparation rethrows cancellation after deleting its temporary file; multi-photo upload rethrows cancellation, deletes each cache file in `finally`, and resets `isUploading` in an outer `finally`; album create/update rethrows cancellation and resets `savingAlbum` in `finally`.
- Preserved distinct album-list and album-photo loading/error/empty states. The list Retry invokes `refreshAlbums()`, while the selected album Retry invokes `refreshItems(albumId)`; neither retries a save action.
- Source commit: `77b9a787ef0354dca60bdeb5060d1b2432aaa76f`.
- **Verification:** re-fetched `main` and statically checked that the album grid, set-cover/reorder/remove/delete actions, editor dialog and audience options are present; album and item retries call the correct loaders; both loading/empty states remain; upload/save cancellation handlers and `finally` cleanup remain; the cache helper deletes its temporary file on cancellation. No Gradle/Compose suite or APK build has run.

### 6 December 2026 — Profile Albums mutation-state and error separation

- Added a shared `performAlbumAction` path for cover updates, photo reordering, photo removal and empty-album deletion. It prevents overlapping mutations, clears old action errors, handles returned and thrown failures, rethrows cancellation and always clears the working flag in `finally`.
- Disabled photo-options menus and conflicting actions while an album mutation/upload is in progress. The empty-album delete action also exposes its loading state.
- Split `loadErrorMessage` from `actionErrorMessage`. Album-list and album-item failures continue to use their own shared retry loaders; mutation/upload/save failures are rendered as action errors and no longer offer a misleading data-reload Retry that repeats a write.
- Source commits: `c460c256f1e9399d9dd2b06cce7faa7adab88795` (shared guarded mutations), `37cb9b81fa50b5eeab4d8e0d86f37d36c7ac8396` (correct combined enabled guards), and `6615ebc69b0cdb0c7667bef98241f2b38068cfbb` (separate load/action error states).
- **Verification:** post-commit source review confirmed all four mutation paths use the shared helper, every path has cancellation handling and `finally` cleanup, controls are disabled while working, no duplicate `enabled` arguments remain, and load errors retain distinct album/item retry targets. No Gradle/Compose test or APK build has run.

### 6 December 2026 — Fail-closed call-session acceptance

- Reviewed the current `nexo-call-session` Edge Function start/join response contract: successful start and join responses include `success: true` along with `auth_token`. The client comment claiming the flag was omitted was stale.
- Added a pure `isNexoCallActionAccepted` response rule. Explicit `success=false` always rejects, even when a provider token exists. For backward compatibility only, start/join may accept a response with omitted success when a non-empty token is present. Start/join also reject explicit success without a token. Non-token actions (decline/cancel/end) require explicit `success=true`; unknown action names fail closed.
- Updated `CallRepository.invoke` to use the rule, report a rejected result with no token when the response is not accepted, and log the actual server success flag/token presence separately. Existing server error messages continue to be returned unchanged.
- Added a defensive `result.success` check at `ChatScreen.openCallUi` so a future caller cannot launch RealtimeKit from a rejected call result, even if it contains call identifiers or a token.
- Added six JVM test methods for explicit rejection overriding token presence, omitted-success compatibility for start/join, missing token rejection, explicit success for decline/end/cancel, omitted success rejection for non-token actions, and unknown-action fail-closed behavior.
- Source commits: `6ebf0f4f8d8ce5bd5ffdb0af3412d8a541c4acec` and `2c29a41687de5468d705582cee8906d90c09dfd6` (response rules), `00e4583811cb918eb5c799da419124fab439ac24` (CallRepository), `adbcb19a521925d3e9e4012c0294190458a729bc` (ChatScreen). Test commits: `fd63588d639cfc2b66182037a533438d668bb8a4` and `9641b48cf78000b923c1fd8fc9bbb8f5fe41e7e3`.
- **Verification:** post-commit source re-read confirmed Edge Function start/join success envelopes, fail-closed helper rules, repository integration, call UI launch guard and six committed JVM tests. Tests have not been executed and no Gradle/APK or device call acceptance is claimed.

### 6 December 2026 — Profile media gallery, Featured and timeline retry reliability

- Profile media gallery: separated first-page read errors, older-page errors and media-open/signing errors. First-page Retry always refreshes the first page; older-page Retry uses the same `media.size` offset and preserves already loaded items; media-open Retry refreshes signed media metadata. The ordinary Load more button is hidden while a page error has its dedicated retry, avoiding duplicate actions.
- Added injectable page loading and page size to `NexoProfileMediaGallery` with production defaults unchanged. Added a Compose fixture that uses a small two-item page, simulates an older-page failure, verifies the existing video tiles remain, and asserts the retry offsets are exactly 0, 2, 2.
- Featured profile: split featured-list errors, candidate-list errors and add/remove/reorder action errors. A failed first featured read no longer displays the empty-profile message. The featured list retry, candidate retry and mutation retry paths remain specific to their operation; all three mutations share a guarded, cancellation-safe helper and competing controls are disabled while an action runs.
- Added injectable Featured add/remove/reorder actions while retaining repository-backed production defaults. Added Compose tests for failed initial Featured load → retry → genuine empty result and failed Add action → action error (not a misleading Retry) → successful manual retry.
- Profile timeline: split first-page, older-page and action errors. Failed older pages preserve loaded posts, render a footer Retry for the same offset, and hide the duplicate Load more action until retry succeeds. Reactions, deletes and pin actions now surface action errors separately from page-read errors.
- Added a Compose regression fixture for a 20-post first page, a failed page at offset 20, and a successful retry at the same offset. The profile UI suite now contains twenty test methods.
- Source commits: `ebaefd50b291794648f7f82e03215b3613bf4e19` (gallery error separation), `e5e65ffbaadb2245e26d863cdb84dd43c5e4c536` (inject gallery page loader/page size), `d6bdf67acc89002d1f612425b73184a999f25f5d` (Featured read/action separation and guarded mutation), `5fedf4df2bce1d321af91ecf26dfca6b76c353b2` (inject Featured mutations), and `ee07d92b9afd16c346b1abe0867ede2389bd3893` (profile timeline pagination/action separation). Test commits: `c5ebf8ace18d3d0d678ad798d3e3cf0111640193` (Featured read/action cases), `83f02c5e49ff785e54d6eb9c85ae52a9726637b0` (timeline pagination), and `6b5f3644c4c3d45cb21b4728bd1ba44b352141ec` (media gallery pagination).
- **Verification:** post-commit static source review confirmed the separate state variables, correct loader/retry targets, no duplicate Load more actions, cancellation-aware Featured mutation cleanup, and all four new Compose regression fixtures. The profile UI test source now has twenty `@Test` methods. The Android Compose suite has not been executed and no Gradle/APK build is claimed.

### 6 December 2026 — Cooperative cancellation during Story media preparation

- Confirmed the existing Story media path already enforces the JPEG/PNG/WebP/MP4 allowlist, checks media signatures, enforces a 25 MiB maximum, uses the private `nexo-story-media` bucket, uploads with Supabase resumable transfer, and rolls back the uploaded object when story registration fails.
- Added `currentCoroutineContext().ensureActive()` before and after each blocking source-stream read (8 KiB chunks), before opening the bucket upload and after resumable upload completion. This makes cancellation observable during local preparation instead of waiting until the whole source file has been copied.
- The upload method still rethrows `CancellationException`, attempts object rollback where applicable, and always removes its cache temp file in `finally`. No Story table, RPC, visibility, signed-URL, or retention behavior changed.
- Source commit: `81014094ce8e120a1c26ff45513c60bf7e7cd1f5`.
- **Verification:** post-commit source read confirmed checks on both sides of every source read, checks around the resumable transfer, preserved signature/size validation, cancellation rollback and temp-file cleanup. No build/test execution is claimed. Thumbnail generation remains gated by the absence of a Story media-processing pipeline/thumbnail schema.

### 6 December 2026 — Idempotent text-message retries

- Added `draftClientMessageBody` alongside the draft's `client_message_id`. A first send assigns a key to the trimmed body; a failed retry of the unchanged body keeps the same key; changing the draft causes the next send to rotate to a fresh key before calling the RPC.
- Added `textSendErrorMessage` and a visible Retry control for failed direct text sends. Retry calls the same `sendDraftMessage()` path as the send icon, preserving the body and key. A changed draft clears the prior retry error. Successful sends clear the body/key association and generate the next draft key.
- Kept edit and reply operations on their existing endpoints and their existing general error presentation; the new idempotency behavior applies only to direct text sends through `nexo_messaging_send_text`.
- Extracted pure `resolveNexoDraftMessageSendKey` rules and added four JVM tests for unchanged-body reuse, changed-body key rotation, first-send assignment and retry after rotation.
- Source commits: `db00bf5cb51fb12c6b4b857a792b835117614b2a` (key helper) and `ae1a68147bf28482a695060df9abf3a9c85d7736` (ChatScreen composer integration). Test commit: `3ef06e1ab58bfe3325d263c98214c695a0c3587b`.
- **Verification:** post-commit source review confirmed a single shared send helper, the same captured key used by the RPC and Retry button, key rotation only when the body changes, state reset on success, and four committed JVM tests. Tests have not been executed; no Android build or device message-delivery acceptance is claimed.

### 6 December 2026 — Sticker idempotency and older-chat-page retry

- Extended the body-aware `client_message_id` rule to sticker sends. Each selected emoji is associated with its own pending body and client key; a failed send retains the key for the Retry sticker action, while selecting a different sticker allocates a fresh key. The picker prevents sending another sticker while a failed sticker is awaiting retry.
- Kept sticker errors separate from the general chat error banner and added a dedicated `Retry sticker` control using the same send helper and RPC parameters.
- Added two JVM tests to `NexoDraftMessageSendKeyTest`: retrying the same emoji reuses the same ID, while a different emoji gets a new ID. The helper suite now contains six test methods.
- Split older-message history pagination failures from the general conversation error state. The message list remains displayed, the regular Load older action is replaced by a Retry footer, and Retry calls `loadOlderMessages()` again, preserving the existing cursor logic. The loading flag continues to reset in `finally`.
- Extracted `NexoChatHistoryPaginationStatus` and added two Compose tests for an older-page failure invoking Retry and the loading-state action being disabled.
- Source commits: `1ad235ab3f3dec5a64714f818c21e1f750cdc759` (sticker idempotent send/retry), `a306bcc974e84848ff0d68547e99ccfc60c5a1e6` (dedicated older-page retry state), `9c70842457ee7e276c3f57bd182883f1334727e3` (pagination component), `253f640ecc75e437417809c231af444513a83d9e` (ChatScreen integration), and `e4e5f322d25011d6d7059b6bafc2ab9cb7fb2f6c` (loading indicator sizing). Test commits: `29749e8a30bf9d47ef94d70d607c4613768c8188` (sticker key cases) and `af94c0eda1bac86fc7cfd457e2f10812c124cec8` / `2eb5d3c7de8fe611ab47a5dc9600b5175fddf5d0` (history pagination UI tests).
- **Verification:** post-commit static source review passed for the shared normal-text/sticker key helper use, captured id passed to the RPC, retry UI actions, key reset after successful send, independent older-page error state, same cursor loader used by Retry, hiding the duplicate Load older action, and both history test methods. Six JVM key tests and two Compose tests are committed but not executed. No Gradle/APK or device-delivery verification is claimed.

### 6 December 2026 — Chat attachment preparation cancellation and cleanup

- Added cooperative cancellation checks before and after each blocking 8 KiB document-stream read for both chat attachments and shared-conversation album media. The existing MIME allowlists, 50 MiB maximum file-size checks, empty-file checks and resumable transfer APIs remain unchanged.
- Added an explicit cancellation check after the local file copy and immediately before starting the resumable message-attachment or album-item upload.
- Changed both temp-file deletion operations in `finally` to `withContext(NonCancellable + Dispatchers.IO)`, ensuring the cache copy is deleted even when the upload coroutine has already been cancelled.
- Source commits: `9da9b30a8e884fbaa3d2f24e3c77671335553091` (cooperative read/preflight checks) and `f3edb6dffe0c87bb26681b32b51a657117588489` (non-cancellable cache cleanup).
- **Verification:** post-commit source review confirmed two independent read loops each check coroutine activity around every 8 KiB read, both upload calls have a final cancellation preflight, and both temp files are deleted in a non-cancellable `finally` block. No Gradle/JVM/Compose tests or APK build have run for this change.

### 6 December 2026 — Chat media cancellation and Reels creator accessibility

- Chat attachment and shared-album document preparation now polls coroutine cancellation before and after every 8 KiB stream read, checks cancellation again before starting each resumable transfer, and removes temporary cache copies in `withContext(NonCancellable + Dispatchers.IO)` so cancellation cannot prevent cleanup.
- Extracted the Reels creator-name action into `NexoShortVideoAuthorAction` and added an explicit `Open [creator] profile` click label plus `Role.Button` semantics. The original `onOpenMemberProfile(item.authorId)` navigation callback and white/bold overlay styling are preserved; blank names expose the accessible fallback `NEXO member`.
- Added two Compose tests in `NexoShortVideoAccessibilityUiTest` that assert the Button role, click action and callback for a named creator, and repeat the semantics check for the blank-name fallback.
- Source commits: `9da9b30a8e884fbaa3d2f24e3c77671335553091` and `f3edb6dffe0c87bb26681b32b51a657117588489` (Chat media cancellation), `69a3b5c8dab4907469bc1962f38ed7faa4d57288` (Reels author action semantics). Compose test commits: `241d177d9caa7376e1fb9f92bc65d117a5dfd9e9` and `8af7305bd5a0ce9806968e65ea53bda1cc486ea4`.
- **Verification:** post-commit static checks passed for both media-copy cancellation loops, both non-cancellable temp-file cleanups, both upload prechecks, the Reels creator action label/role/navigation callback, and the two Compose test methods. Tests have not been run; no Gradle/APK or TalkBack device verification is claimed.

### 6 December 2026 — Accessible labels and selectable semantics across social surfaces

- Home feed: added explicit spoken Button labels to author profile navigation, photo open actions, video playback and suggested-friend profile tiles. Existing target IDs and callbacks are unchanged.
- Discover/Friends: labeled incoming-request sender and Discover member profile rows as `Open [display name] profile` buttons without changing request/follow/unfriend actions.
- Notifications: notification cards now expose `Open notification: [title]` as a Button action while retaining the existing click destination.
- Chat: attachment preview and shared-attachment rows now expose open labels and Button roles; shared-post cards and conversation-album entries have explicit open labels and roles. Shared-post cards are disabled when their preview/ID is unavailable rather than exposing an action that cannot work.
- Chat controls: message long-press/double-tap now have explicit `Open message actions` and `React to message` labels. Report reason, disappearing-timer and chat-theme rows now use one parent `selectable` with `Role.RadioButton`; nested RadioButtons are display-only, avoiding two competing click actions for one option.
- Reels creator profile navigation: extracted the author link with an `Open [creator] profile` click label and `Role.Button`; blank author names expose the `NEXO member` fallback. Two Compose tests assert button role, click action and callback.
- Source commits: `b61bcc2407ce6af2188cec01301916c7e2d81b01` (Home), `731bae7dcce4409ad652a7e2be3bac05b49462df` (Discover), `3e5500d1b4aab9f11cd74d79b9812c0b0e185778` (Friends), `e292d7f1055b0607782907d3a3b2054fe5eee1dc` (Notifications), `a96ce7d873e824cb6683cbbcc45053a7a4c892ca`, `812e16cc8fef5a0b97e6016c76b6a0a2236289cd` and `616d31ed28bee0ee9526bbb8ee2a4b1e2e511b2f` (Chat), and `69a3b5c8dab4907469bc1962f38ed7faa4d57288` (Reels author action). Compose test commits: `241d177d9caa7376e1fb9f92bc65d117a5dfd9e9` and `8af7305bd5a0ce9806968e65ea53bda1cc486ea4`.
- **Verification:** post-commit source audit checked every edited click target for its explicit action label/role or radio selectable role, preserved original callbacks and unique imports. Two Reels accessibility Compose test methods are committed but not run. Full TalkBack, focus-order, font/window scaling and contrast acceptance remains device/emulator-dependent and open.

### 6 December 2026 — Comment Moderation pagination and review retry

- Added injectable page-read and review-action functions to `NexoCommentModerationDialog`, preserving repository-backed production defaults and current server authorization/RPC behavior.
- Split `loadErrorMessage`, `loadMoreErrorMessage` and `actionErrorMessage`. A first-page failure uses the first-page Retry; an older-page failure keeps existing report rows and replaces the Load more button with a Retry action using the same `reports.size` offset; review failures remain action errors and never invoke the read retry.
- Kept the queue refresh after a review transition only when the moderation RPC reports success. The existing `processingReportId` guard and `finally` cleanup continue to prevent overlapping review actions and release the busy state.
- Added two Compose tests: a 50-row first page followed by a failed page at offset 50 and successful retry at offset 50, asserting the earlier row remains visible; and a failed review action that remains an action error, can be retried, and only refreshes the queue after the successful transition.
- Source commit: `a6571817c154f6463f2b5a197ac44bdad143a12b`. Test commits: `df063199223141e8fd6199c4b72178984983bf01` and `07d3315adedc164b07a3cda306943a53e4f30519`.
- **Verification:** post-commit source review confirmed separate error variables, first-page and same-offset page retry targets, suppression of the duplicate Load more button while an error is displayed, review-action isolation, cancellation propagation and `finally` cleanup. Both Compose test methods are committed but unexecuted; no Gradle/APK or live moderation acceptance is claimed.

### 6 December 2026 — Reels Comments read, pagination and action retry

- Made `NexoShortVideoCommentsDialog` page loading, comment-reaction mutation and comment/reply submission injectable while retaining the existing `PostsRepository` defaults and RPC contracts.
- Split `commentsLoadError`, `olderCommentsLoadError` and `commentActionError`. First-page Retry calls `refreshComments`; older-page Retry calls `loadMoreComments` using the retained `nextCursorCreatedAt` / `nextCursorCommentId`; reaction/send errors remain action errors and do not show a misleading list-refresh Retry.
- Failed older-page reads preserve previously rendered comment rows and replace the ordinary Load older button with the dedicated Retry action. A successful cursor page appends and de-duplicates rows, then advances the cursor as before.
- Added two Compose tests in `NexoShortVideoCommentsUiTest`: fail older page after a first page and verify same-cursor retry plus retention of the first comment; fail comment send and verify the error remains an action error, no Try again read retry appears, and Send can be submitted again.
- Source commit: `ad7ac97e6bc6d09392e81af44537e35b8ed43c3e`. Test commit: `8a93badfc9448ef8621234da3a43507217669749`.
- **Verification:** post-commit source review confirmed injected defaults, distinct first/page/action errors, same-cursor retry, suppression of duplicate Load older action during page error, preserved initial-load empty-state guard, and two committed test methods. Compose tests remain unexecuted; no Gradle/APK or device verification is claimed.

### 6 December 2026 — Accessible Reels Share destination selection

- Extracted `NexoShortVideoShareConversationOption` and reused it in the Share video dialog. Each conversation option is now one parent `selectable` with `Role.RadioButton`, selection state, enabled state and a single selection callback; the nested visual `RadioButton` is non-clickable.
- The selected conversation ID and Share/Send behavior are unchanged. The option is disabled while the share is sending or after a successful send has completed.
- Added two Compose tests in `NexoShortVideoShareAccessibilityUiTest` for radio-button role/selection/callback and for selected-but-disabled semantics.
- Source commit: `2547b725b9bd8e62a15f2d978c51846aca170e85`. Test commit: `a5c5ae1bb0ca1725a74c7b551c2da85a47e9e730`.
- **Verification:** static source review confirmed the production Share video dialog uses the extracted single-selectable option, preserves selected conversation state, and exposes the correct role/selected/disabled semantics; two tests are committed but not executed. No TalkBack or Android build verification is claimed.

### 6 December 2026 — Threaded comment cursor validation

- Added pure `NexoCommentCursorRules` with a typed `(createdAt, commentId)` cursor. Request cursors require both tuple members or neither, and non-null members cannot be blank.
- Added response-page validation: if the SQL page reports `has_more=true`, it must also return both next-cursor values. A final page may return no cursor or the last-row cursor; an incomplete optional tuple is still rejected.
- Wired `PostsRepository.loadCommentPage` through these helpers for both request parameters and returned page cursor fields. The RPC name, authenticated authorization, pagination size clamp, model contract and server-owned result order are unchanged.
- Re-read the checked-in SQL migration: roots are filtered by the lexicographic tuple `(created_at, id) > (after_created_at, after_comment_id)`, ordered `created_at ASC, id ASC`, selected with `limit + 1`, and the next cursor is the last root on the returned page. No client-side sorting was added.
- Added nine JVM tests for first-page null cursor, exact tuple preservation, either partial request pair, blank tuple values, missing next cursor when `has_more=true`, exact next-cursor return, final-page optional cursor and incomplete final-page tuple.
- Source commits: `41e6ef6d7296a591fabd9d22fc540aafce47637e` (pure cursor rules) and `0e0ec7b45dd2f71ec3b29d04e43fff292b405b22` (repository integration). Test commit: `e5153f28cee9f79854a080dc3b654910233d491b`.
- **Verification:** post-commit static source checks confirmed both request and response validation helpers are used, server ordering remains authoritative, the SQL cursor is the last root tuple, and all nine JVM test methods are present. The JVM tests and live two-account cursor integration test have not been run; no Gradle/APK verification is claimed.

### 6 December 2026 — Messaging Privacy radio accessibility

- Changed the `Everyone`, `Friends only` and `Nobody` audience rows from a clickable parent plus clickable child RadioButton to one parent `selectable` using `Role.RadioButton`; the visual child uses `onClick = null`. This gives the option one accessibility action and a selected-state semantic.
- Preserved the existing enablement guard (`audienceLoaded && !audienceSaving && !audienceLoading`), repository update action, optimistic selection rollback and save-error display.
- Source commit: `0f16f9cf81600afc5c35a82f25915ba4aba5d2d3`. Compose test update: `0b69a973c6671a81e5339456bf4c78e3e27b4c08`, adding an assertion for the RadioButton role/click action to the existing message privacy test.
- **Verification:** post-commit source review confirmed the parent selectable role, non-clickable child RadioButton, unchanged save callback and loading guard. The existing Compose test file now asserts the semantics but has not been executed. No TalkBack device acceptance or APK build is claimed.

## 6 December 2026 — Shared media loading and Reels playback accessibility

- Extended `NexoMediaLoadingPlaceholder` with configurable container/indicator colors and an optional visible status message while retaining its accessible indeterminate-progress semantics.
- Replaced the immersive post-media viewer's image/video loading spinners with the shared placeholder; black/white styling remains appropriate for the full-screen viewer and retry behavior is unchanged.
- Reused the shared media placeholder for the Reels feed's initial loading state and each video player's readiness state. The initial feed still displays the visible “Loading videos…” message.
- Replaced the Stories strip's private loading row with `NexoLoadingState`. MFA now uses the shared loading state for authenticator-factor loading and shared row skeletons for active-session and registered-device reads.
- Extracted the Reels playback tap surface into `NexoShortVideoPlaybackSurface`; TalkBack now receives a Button role, the current Playing/Paused state and the correct Pause video/Play video action label. Added a Compose test for the role, state transition and click action.
- **Verification:** committed source was re-read after the shared loading changes. The new Reels accessibility test and the media-loading UI test are committed but have not executed. GitHub Actions Build #1451 (run `47622678803`) failed within two seconds with no step list or downloadable job log; no build or test result is claimed. The shared design-system migration, accessibility device audit and consolidated acceptance remain open.
- Commits: `58dba6168500a1b7f06f82c20e9b730c1cd4f570`, `979bc8e9b5a6f3645514fdae546711ee2a9d2237`, `bc3e3e99f7aa423d991fe48351902c05b9b88bb1`, `e3b9a9783bbe52283bf61b16edef3a179d404240`, `0d5a70d33015c95a3e349e8690d6708c7ca9f5fb`.

### 6 December 2026 — Story reaction accessibility and submission guard

- Extracted `NexoStoryReactionButton` and gave each Story reaction a spoken name, aggregate count and Selected/Not selected state description while preserving its visible emoji/count presentation.
- Serialized a viewer's Story reaction toggles while a selection is being saved; buttons are disabled during the request, coroutine cancellation continues to propagate, and the in-flight state always resets in `finally`.
- Added Compose regression tests for the accessible reaction name/count/role, selection-state transition, callback and disabled saving state.
- **Verification:** source/test changes are committed; the Compose tests have not executed. Current-main Gradle/APK verification remains unavailable because Actions Build #1452 (run `47622759410`) failed within three seconds without a step list or downloadable job log. No build/test success is claimed.

### 6 December 2026 — Database-audit cancellation safety

- Changed `DiagnosticsRepository.loadRecentDatabaseAudit` so `CancellationException` is rethrown rather than converted into a normal audit-load error.
- Extracted an injectable internal loader boundary to test cancellation behavior without a live Supabase connection; page limits remain clamped to 1–500 and ordinary backend failures still return a safe user-facing error.
- Added three JVM regression tests covering original cancellation propagation, page-limit clamping and ordinary-failure behavior.
- **Verification:** implementation and tests are committed but have not executed because current Actions runs are failing within seconds without step output or job logs. The latest observed run before this commit was Build #1453 (run `47622918416`, source `68a959e1cca1129fb9e6993349809f40618d87cd`); this new commit will need the normal build/test verification when a runner is available.

### 6 December 2026 — Notification-preference cancellation safety

- Refactored the notification-preference RPC result boundary into a reusable internal request wrapper. Load, quiet-hours update and Boolean preference update now share the same cancellation-safe behavior: `CancellationException` propagates; ordinary exceptions still return sanitized fallback messages.
- Kept existing signed-in checks, preference allowlist, timezone/time validation, RPC names and request JSON unchanged.
- Added three JVM tests for cancellation propagation, normal failure fallback and successful result preservation.
- **Verification:** the new tests are committed but have not executed. Actions Build #1454 (run `47622998378`) was still in progress at the time of the code update; previous latest runs had no useful step/log evidence. Do not infer a passing build/test.

### 6 December 2026 — Feed/profile post read cancellation safety

- Found and fixed two legacy result-wrapper paths (`loadMemberPosts` and `loadFeed`) that translated coroutine cancellation into ordinary failed-feed results. Both now use the shared `runNexoPostsLoad` boundary that rethrows cancellation and preserves the prior successful/error result contract.
- Updated optional comment-media signed-URL hydration to propagate cancellation instead of presenting a cancelled load as an attachment with no URL.
- Added three JVM regression tests covering cancellation identity, success and normal load failure behavior.
- **Verification:** source and test changes are committed; tests have not executed. Latest previous Actions run #1455 (`47623132712`, source `dca7a0da4b13bc795c5922cdf5d2e81fa9888092`) failed within seconds without usable build logs. Current-main build and test verification is still pending.

### 6 December 2026 — Group-management and main-session cancellation safety

- Added cancellation-first handling to Group list/invitation reads, private group-avatar URL hydration, invitation accept/decline, group creation and leave actions. Optional avatar URL failures still fall back to initials for ordinary transport/storage errors.
- Preserved cancellation through the main authenticated-session MFA gate, background presence shutdown, logout presence cleanup, logout request handling and recovery-password update.
- Moved notification-badge Realtime channel removal into `NonCancellable` cleanup so an effect cancellation does not skip best-effort channel removal or get replaced by a cleanup cancellation.
- **Verification:** these source edits are committed but current-main build/tests remain unverified. Build #1456 (run `47623224447`, source `f5334fd184585eeaa8bfcf1bc0351f69f7c6b75d`) failed within seconds without usable build logs. No device acceptance is claimed.

### 6 December 2026 — Feed/push cancellation and post-draft rollback safety

- Preserved coroutine cancellation in the push-device deactivation, current-device unregister and FCM device-registration RPC boundaries; ordinary cleanup failures retain their existing safe/logged behavior.
- Made Home's story and friends initial loads, private friend-photo URL hydration, story refresh after sharing and post-share destination discovery cancellation-first. Friends loading now resets in `finally` even when a request throws.
- Added `discardNexoPostDraftAfterFailure`, which runs post-draft cleanup in `NonCancellable` and attaches any cleanup failure as suppressed to the original error/cancellation. The attachment upload/publish flow uses it before rethrowing.
- Added JVM coverage for rollback after parent coroutine cancellation and for preserving the original cancellation when cleanup itself fails.
- **Verification:** source and regression tests are committed, not executed. Latest observed prior Actions run #1457 (run `47623396277`, source `70fd0a570fe09201d0ff7c22e8e183598607f790`) failed within seconds without usable step/log evidence.

### 6 December 2026 — Current-main status reconciliation

- Updated the single-source-of-truth README to point at the latest source commit `9417e3fcf817bb451f4b504923299a5ff87ef246` and the actual latest Android Actions Build #1458 (run `47623570050`).
- Build #1458 completed as failure; its `build` job returned `steps=null`. This provides no compiler/test output. The cause remains unresolved and no test/build success is inferred.

### 6 December 2026 — Story photo text overlays and emoji stickers

- Added a still-photo-only Story overlay editor with optional text (up to 160 characters), six allowlisted emoji stickers, a live preview and a None/reset choice. Video stories retain their existing upload/player behavior and do not expose photo-only editing controls.
- Added an Android bitmap renderer that wraps text, draws a high-contrast rounded background and produces a JPEG derivative for upload. It samples very large source photos down to a 2048px maximum side, enforces the existing 25 MiB media limit, and never modifies the original picker file.
- The media upload pipeline validates the generated JPEG header, uploads it as `image/jpeg`, stores the matching MIME type and uses a `.jpg` object name. Existing Story creation RPC, bucket, audience enforcement, object cleanup and expiry lifecycle remain unchanged.
- Added JVM tests for overlay composition/allowlist/length and Compose + Android bitmap tests for editor interaction, JPEG output integrity and source-file immutability.
- **Verification:** source and tests are committed but have not executed. Current Android Actions is still failing without usable build steps; no APK or device acceptance is claimed.

### 6 December 2026 — Story photo overlay build-status reconciliation

- Recorded Story photo overlay/sticker implementation commit `c5ccc1d540a081521a094ae45aaf26089d8042fe` in the README as source-complete, with four JVM and two Android UI/bitmap regression tests added across the overlay work.
- Android Actions Build #1459 (run `47623894797`) completed with failure within three seconds. No compiler/test output was returned; the exact failure cause remains unresolved.
- The Story two-account privacy/notification integration suite, current-main JVM/Compose execution, APK build and device acceptance remain pending.

### 6 December 2026 — Story photo crop and rotation

- Extended the photo editor with four crop presets (Original, Square, Portrait 9:16, Landscape 16:9) and rotate-by-90° controls. The preview reflects rotation and crop selection remains available alongside overlay/sticker controls.
- The upload derivative applies rotation, center-crop and optional text/sticker overlay in one bitmap pass, then validates and uploads the resulting JPEG. The original source remains unchanged; videos reject photo-only edit parameters.
- Added JVM tests for crop preset ratios/allowlisting, edit-request validation and an Android bitmap geometry test for rotation plus square crop.
- **Verification:** implementation and tests are committed as source only; they have not executed. Current-main GitHub Actions has not produced usable compiler/test logs.

### 6 December 2026 — Normalize camera EXIF orientation during Story editing

- Added the stable AndroidX ExifInterface dependency and now applies source EXIF rotation before the user's 90° rotation, crop and overlay. The derivative is written with the visual orientation baked into pixels rather than depending on viewer-side EXIF handling.
- Extended the editor Compose test to exercise rotation/crop controls and the Android bitmap suite to prove a rotated EXIF source produces correctly oriented output dimensions. Updated float assertions to use explicit tolerances.
- **Verification:** source/tests committed; GitHub Actions Build #1460 (run `47624217266`) failed within seconds with no step records. Test execution remains pending.

### 6 December 2026 — Story editor crop preview and CI reconciliation

- Changed the editor preview from a fixed landscape frame to a crop-aware frame. Square, Portrait 9:16 and Landscape 16:9 now render inside matching aspect-ratio preview windows; Original retains the full-width preview. Rotation and the selected crop mode are included in the preview's accessibility description.
- Extended the Compose editor regression test to assert the updated accessible preview state after selecting Square and rotating the photo.
- Reconciled README's latest source commit to `72173c60f63969a7d3b96bf0804b0a04b8e8ebe9` and current Actions Build #1461 (`47624328897`). Its only job completed with failure and `steps=null`; no compiler/test logs were provided. Current source/test execution remains unverified.

### 6 December 2026 — Shared in-place progress indicator

- Added `NexoInlineProgressIndicator` for compact per-action progress. It exposes a descriptive accessibility label and indeterminate progress semantics while preserving a compact 18dp default footprint.
- Migrated the Discover incoming-request and member follow/unfollow/request busy states from raw Material spinners to the shared component. Existing action disabling, callback and rollback behavior remain unchanged.
- Added a Compose regression test for the shared indicator's visible and spoken progress state.
- **Verification:** source/test files committed; test execution remains pending. The latest Android Actions build at this update is #1462 (run `47624463929`), which failed without compiler/test evidence.

### 6 December 2026 — Shared progress rollout across Chat, Messages and Settings

- Migrated Chat's message search, post-availability check, voice-message send, attachment upload, message send, report submission, disappearing-message timer save and chat-theme update to `NexoInlineProgressIndicator` with task-specific spoken descriptions.
- Migrated Messages conversation-report submission and call-history pagination, plus Settings logout and APK update-check/download progress, to the shared indicator.
- Existing request disabling, dialog state, callbacks and upload flows remain unchanged. Full list/feed loading states are intentionally kept as list-level patterns rather than compact action indicators.
- **Verification:** source committed; existing shared-indicator Compose test is present but neither it nor the current-main build has run. Actions #1462 (run `47624463929`) still failed without usable step output.

### 6 December 2026 — Shared progress rollout across Feed, Privacy, Moderation and media dialogs

- Migrated Home feed story sharing, reposting, conversation sharing, post edit, comment edit/submit/delete, attachment preparation and friend loading to shared progress/loading states.
- Migrated Privacy restriction removal/unblock, comment-report review, profile album create/save and all short-video send/share/repost/report actions to `NexoInlineProgressIndicator` with task-specific spoken labels.
- Share-destination and comment-list reads use `NexoLoadingState` rather than local raw spinners. Existing callbacks, busy guards and permission checks remain unchanged.
- **Verification:** source committed; current-main UI tests and APK build remain unexecuted because Actions jobs are failing before providing steps/logs.

### 6 December 2026 — Pagination and member-profile progress consistency

- Migrated older-message pagination and notification pagination to the shared accessible in-place progress indicator.
- Migrated other-member profile relationship actions and friend-list pagination to the same shared component. Removed the unused raw spinner import from AuthScreen after confirming it had no call sites.
- **CI status:** Android Actions Build #1465 (run `47624780958`, source `2a4c9992008f7c86e6cca18fb880c80438d3ef42`) failed with `steps=null`; no compiler or test output is available. Current-main validation remains pending.

### 6 December 2026 — Shared action-button loading semantics

- Added a `Loading` state description to NEXO primary, outlined-action and text-action buttons whenever their existing loading flag is active. Their click-disable behavior, visual spinner and callbacks remain unchanged.
- Added Compose coverage asserting that all three shared button variants are disabled and expose the `Loading` state to accessibility services.
- **CI status:** latest observed Build #1466 (run `47624900461`) failed with `steps=null`; no compiler/test output was available. The new semantics test has not executed.

### 6 December 2026 — Final Story action progress migration

- Migrated Story publish, private reply send and Story delete buttons to the shared accessible in-place progress indicator with action-specific labels. Removed the final raw `CircularProgressIndicator` use from the audited screen/dialog/component files.
- **CI status:** Build #1467 (run `47625093093`, source `c0dc9175cb1626414f89acbedd56e954f20890a2`) failed with `steps=null`; tests remain unexecuted.

### 6 December 2026 — Large-font shared action regression coverage

- Added Compose coverage with `LocalDensity.fontScale = 2f` for the shared primary action button. The test checks visibility, click semantics and callback execution at 200% font scaling.
- This supplements the existing loading-state semantics coverage for primary, outlined and text action button variants. The large-font test is committed but has not executed because current GitHub Actions jobs still fail without step records.
- **CI status:** latest observed Build #1468 (run `47625218586`, source `75dc801bd24e0e163ce0e64a5e2e9858b7280dbd`) returned `steps=null`; no compiler/test evidence is available.

### 6 December 2026 — Shared startup/session loading state

- Replaced the app's initial `SessionLoadingScreen` private Material spinner/label column with the shared `NexoLoadingState`, keeping the same “Restoring your NEXO session...” text and full-screen background.
- Removed the unused `CircularProgressIndicator` import from `NexoMfaScreens.kt`; MFA loading already uses the shared loading/skeleton components.
- Added a Compose regression test asserting the startup session-restoration message remains visible through the shared loading component.
- **Verification:** source and test are committed but not run. The latest prior Actions run was #1469 (run `47625351093`) and failed with no step records; build/test execution remains pending.

### 6 December 2026 — Shared linear progress component

- Added `NexoLinearProgressIndicator` for full-width background work within an already-visible surface. It exposes a descriptive accessibility name and indeterminate progress semantics.
- Migrated Settings quiet-hours saving, Home post-media loading and the messaging privacy/read-receipt section's save/refresh progress bars to the shared component. Existing save guards and media-load behavior are unchanged.
- Added a Compose regression test for the progress bar's visible state and accessible task description.
- **Verification:** source and test committed but not run; current Actions workflow has continued failing before returning steps/logs.

### 6 December 2026 — Shared Group leave confirmation

- Replaced the Group screen's bespoke `AlertDialog` for leaving a group with `NexoConfirmationDialog`. The warning text, destructive action color, confirmation label, sole-admin notice, in-flight request lock, cancellation propagation and refresh behavior are preserved.
- Added a Compose regression test asserting the confirm and cancel actions are both disabled while a destructive confirmation is loading.
- **Verification:** source/test committed but not executed. The latest prior Actions run was #1471 (run `47626214964`) and failed with no step records; current-main build/test remains pending.

### 6 December 2026 — Shared MFA and session security confirmations

- Migrated all four destructive confirmations in the MFA/security settings flow to `NexoConfirmationDialog`: remove verified authenticator, revoke a selected login session, remove a push-notification device, and sign out of other sessions.
- Retained each action's original warning copy, confirmation wording, cancellation handling, RPC/service call, success message, refresh behavior and error messaging. The shared loading state now consistently disables both confirm and dismiss while an operation is active.
- Removed the now-unused `AlertDialog` import from `NexoMfaScreens.kt`.
- **Verification:** source changes are committed; the shared dialog loading-lock Compose test already exists in the design-system suite but has not executed. Current-main Android Actions continues to fail without job steps/log output.

### 6 December 2026 — Shared feed destructive confirmations

- Migrated Feed's reset-preferences prompt and delete-comment prompt to `NexoConfirmationDialog` with destructive styling. The reset warning remains unchanged; comment deletion uses the shared in-flight lock for both confirm and dismiss.
- Hardened comment deletion against thrown exceptions: cancellation propagates, ordinary failures become a safe inline comment error, and `deletingComment` always resets in `finally`. Successful deletion still removes the selected comment and its direct replies from the current list.
- **Verification:** source and tests remain pending execution; the latest prior Actions run #1473 (run `47626444401`) failed with `steps=null` and no compiler/test logs.

### 6 December 2026 — Confirmation loading accessibility assertion

- Extended the shared confirmation loading regression test to assert that the disabled destructive confirm action exposes the explicit `Loading` state description, while the Cancel action remains disabled and neither callback can run.
- Updated the README status to the latest committed source (`7474626ffbf5c74dfba05153dd187d232e220874`) and Actions Build #1474 (`47626532791`). The run failed with `steps=null`; no compiler or test results are available.

### 6 December 2026 — Confirmation accessibility roles

- Extended the shared confirmation loading test to assert that both the destructive confirm and cancel actions expose the Button role in the accessibility tree, and that the confirm action announces its Loading state while the dialog is busy.
- **Verification:** the test is committed but not executed. The most recent prior Android Actions Build #1475 (run `47626623494`) failed with `steps=null` and no compiler/test log.

### 6 December 2026 — Shared loading progress description

- Added the caller-provided loading message as the shared `NexoLoadingState` progress indicator's accessible description and indeterminate progress semantics. The visible message remains unchanged.
- Extended the Compose regression test to assert both the visible session-restoration message and the accessible progress description.
- **Verification:** source/test committed but not executed. The latest prior Actions Build #1476 (`47626690593`) failed with `steps=null`; no compiler/test log is available.

### 6 December 2026 — App-shell snackbar live-region semantics

- Set the shared `NexoSnackbarHost` snackbar surface to `LiveRegionMode.Polite`, so status/error messages are announced by accessibility services when they appear without interrupting the current speech immediately.
- Extended the app-shell Snackbar Compose test to assert the message remains visible and the Snackbar exposes the polite live-region semantic.
- **Verification:** source/test committed but unexecuted. Actions Build #1477 (run `47626761717`) returned failure with `steps=null`, so no build/test output is available.

### 6 December 2026 — Repair Story action branches and standardize delete confirmation

- Fixed the Story creator primary-action branch: the loading condition now correctly selects the shared `Publishing story` progress indicator or the normal `Share story` label.
- Replaced the owner Story-delete `AlertDialog` with `NexoConfirmationDialog`, preserving the cleanup-worker warning, delete callback, cancellation propagation, failure text and in-flight lock.
- Added a Compose regression test that suspends Story submission and verifies the publish action becomes disabled while the accessible publishing progress indicator is displayed.
- **Verification:** source/test committed but not executed; prior Actions Build #1478 returned `steps=null` without compiler/test logs.

### 6 December 2026 — Private Story reply progress control

- Repaired the private Story reply action's missing `if (replySending)` condition by extracting `NexoStoryReplySendButton`. The shared inline progress is now displayed only while sending; otherwise the Send label is shown.
- The button is disabled while sending or when the reply draft is blank. The existing send/readback callback, cancellation propagation and `finally` reset remain unchanged.
- Added Compose regression coverage for disabled accessible progress while sending and for the normal enabled Send callback.
- **Verification:** source/test committed but not executed. The prior Actions Build #1479 (run `47627163276`) failed with `steps=null`; no compiler/test log is available.

### 6 December 2026 — Reconcile Story reply implementation and current CI

- Recorded current source commit `116724851401a13fc3cd7bd22dabd5b95a4e348f` for the extracted private Story-reply send control and its Compose busy/normal-state tests.
- Latest Actions Build #1480 (run `47627363606`) completed as failure with `steps=null`; there is no compiler/test output, so no build or test result is inferred.

### 6 December 2026 — Other-member profile destructive confirmations

- Migrated the Other Member Profile Unfriend and Block prompts to the shared destructive confirmation component, preserving their warning text and service calls.
- Changed those actions so the confirmation remains visible while the request runs and closes on completion or ordinary failure. Cancellation still propagates and the shared busy state resets in `finally`.
- Kept Unblock as the existing direct action without introducing an extra confirmation.
- **Verification:** source changes are committed; shared confirmation role/loading Compose tests remain pending execution because Actions has no usable compiler/test output.

### 6 December 2026 — Settings saved-account and logout confirmations

- Replaced the saved local account removal prompt with `NexoConfirmationDialog`, preserving the warning that only the encrypted session on this device is removed.
- Replaced the logout prompt with the shared destructive confirmation. It now stays visible and locked while `isLoggingOut` is true; it dismisses when logout completes (the authenticated screen unmounts) or when the parent supplies a logout error, which remains displayed in its existing separate error dialog.
- **Verification:** source is committed but not run. Current Actions has no executable compiler/test output.

### 6 December 2026 — Settings confirmation and CI reconciliation

- Recorded source commit `87b7f4627ab261007c21d0d724ab066d51dae92e` for migrating saved local account removal and logout to the shared destructive confirmation.
- Latest Android Actions Build #1482 (run `47627736938`) failed with `steps=null`; there is no compiler/test output, so no build/test result is claimed.

### 6 December 2026 — Confirm channel publisher removal

- Changed the Channels publisher manager so removing an existing publisher first opens `NexoConfirmationDialog`; the warning identifies the member and channel. Promote remains a direct action.
- Extracted publisher-role updates into a single guarded request path. The manager and confirmation actions lock while the RPC runs; after success the parent channel list and publisher list refresh. Cancellation propagates and ordinary failures are shown in the manager without leaving a stale confirmation open.
- **Verification:** source is committed; there is no channel-specific Compose suite in the current tree, and current-main Actions continues to fail without steps/log output.

### 6 December 2026 — Test channel publisher action routing

- Extracted `NexoChannelPublisherActionButton` so channel-role actions have a single, testable route: existing publishers request removal confirmation; subscribers are promoted directly.
- Added three Compose tests covering confirmation-request callback routing, direct promotion, and both actions disabled during an in-flight role update.
- **Verification:** source and test committed but not run. The prior Actions Build #1483 (run `47627942243`) failed with `steps=null`; no compiler/test output is available.

### 6 December 2026 — Group member removal confirmation

- Replaced immediate group-member removal with a request to open `NexoConfirmationDialog`. The dialog names the member and group and warns that access to group messages/media will end.
- Extracted `NexoGroupMemberRemoveActionButton`; promotion/demotion remain separate. The request path locks the management dialog, propagates cancellation, refreshes members and parent state after success, and returns ordinary errors to the management surface.
- Added Compose tests for confirmation-request routing and disabled state while another group action is active.
- **Verification:** source/test committed but not executed. The prior Actions Build #1484 (run `47628085656`) failed with `steps=null` and no compiler/test logs.

### 6 December 2026 — Confirm pending group invitation revocation

- Migrated the pending-invitation Revoke action to a confirmation request. The shared destructive dialog names the invitee/group and asks whether to cancel the pending invitation; the RPC now runs only after confirmation.
- Added a guarded `revokeGroupInvitation` request path with cancellation propagation, `finally` busy reset, member/invitation-list refresh and a safe visible failure message.
- Extracted and tested the Revoke action routing; Compose coverage verifies confirmation request and disabled state during another group-management operation.
- **Verification:** source/test committed but not executed. The previous Actions Build #1485 (run `47628253666`) failed with `steps=null` and no compiler/test logs.

### 6 December 2026 — Group invitation revocation and current CI

- Recorded the latest source commit `f401c2dede04f06703863c07993c6a43b5c41979`, which now confirmation-gates revocation of pending group invitations and adds Compose action-routing/busy-state tests.
- Android Actions Build #1486 (run `47628384419`) completed as failure with `steps=null`. No compiler/test output was returned; current-main build and test verification remain pending.

### 6 December 2026 — Profile Albums destructive confirmations

- Added a shared destructive confirmation before removing a photo from an album. The wording accurately warns that the private album photo file is permanently deleted; the existing storage-delete/metadata-removal sequence and post-success refresh are preserved.
- Added a separate confirmation before deleting an empty album. The dialog states that it contains no photos; the empty-album-only RPC and refresh behavior remain unchanged.
- **Verification:** source committed but not executed. Latest prior Actions Build #1486 (run `47628384419`) failed with `steps=null`; no compiler/test logs are available.

### 6 December 2026 — Reel MP4 byte-signature validation

- Closed a gap in the dedicated Reel creator: it previously trusted the picker MIME type and file size but did not inspect the actual video container bytes before creating/uploading a draft.
- Added `validateNexoReelMediaContent`, which preserves the existing MIME/25 MiB checks and verifies the first 12 bytes contain the ISO Base Media File Format `ftyp` marker using the shared `NexoMediaFileRules`.
- The creator now rejects MIME/header mismatches and truncated headers before draft creation and resumable upload; no database, Storage policy or publishing RPC changes were needed.
- Added JVM tests for a valid MP4 header, GIF content mislabelled as MP4, a truncated MP4 header and over-limit content.
- **Verification:** source and tests are committed but have not executed. Latest observed Android Actions Build #1487 (run `47628772009`, source `7ccde9f9ee4d09a0bf5cc33be4033b38f54449d1`) failed with no usable build/test step logs. New validation remains uncompiled pending a runnable workflow.

### 6 December 2026 — Reel validation and CI status reconciliation

- Recorded the new source commit `ff9d333affc8cc42a340a6b5ae9197aa55bc8636` and extended the media-signature checklist to include the dedicated Reel upload path.
- Android Actions Build #1488 (run `47632956683`) completed with failure; its `build` job returned `steps=null`. This is a runner/job-start failure without compiler/test evidence, not proof of a Kotlin compilation error.

### 6 December 2026 — Reel signature validator call-site correction

- Corrected the MP4 validator's internal call to use the existing MIME/size guard (the first pass accidentally created self-recursion).
- Wired the completed byte-signature validator into the final `readSelectedReel` path so the actual byte array is checked after the bounded read and before draft creation/upload.
- The earlier commit was not verified by CI because Build #1488 failed before returning steps; this correction is committed separately and still requires JVM/build execution.

### 6 December 2026 — Cancellation-safe Reel source reads

- Extracted `readNexoReelBytes` and moved the dedicated Reel picker stream copy into a cancellable suspending helper. It checks the current coroutine before and after every blocking 8 KiB read, and before returning the final byte array.
- Enforced the existing 25 MiB bound during streaming rather than only after the complete file had been copied into memory. InputStream ownership remains with the caller's `use` block, so it closes on success, size rejection and cancellation.
- Added JVM tests for ordered byte preservation, early limit rejection and cancellation during a read without attempting another chunk.
- **Verification:** source and tests are committed but have not executed; current Actions runs still fail before returning compiler/test steps.

### 6 December 2026 — Current source and CI reconciliation

- Updated the README source baseline to `be7b1542af4092cbfc2855d8ed26c1ce18839a5e`, which includes the corrected Reel MP4 signature validation and cancellation-safe Reel file reader.
- Latest Android Actions Build #1490 (run `47633194132`) completed as failure; the single `build` job returned `steps=null`. No checkout/build/test step ran, and no Kotlin compiler evidence is available.
- Current-main JVM/Compose and APK verification remain pending a functioning runner or Codespaces execution.

### 6 December 2026 — Typing indicator startup and reconnect reliability

- Fixed the missed-first-event race in Chat: typing intent is now recorded even before the private typing channel is available, then replayed once the authenticated channel is ready.
- Preserved a still-nonblank draft's typing intent across channel teardown/reconnect. Emptying the composer clears the intent even while disconnected, so reconnect never announces stale typing.
- Added `NexoTypingBroadcastState` as a small transport-independent state model and four JVM tests for type-before-subscribe, clear-before-connect, reconnect replay and empty-draft suppression.
- Kept the existing private topic, member authorization policy, heartbeat cadence, six-second receiver expiry, message send flow and best-effort transport error handling unchanged.
- **Verification:** source and JVM test committed but not executed. Latest observed Actions Build #1490 (run `47633194132`) failed with `steps=null`; no compiler/test result is available.

### 6 December 2026 — Chat channel reconnect reconciliation

- Added a status collector to the conversation message/receipt channel using the pinned Supabase Realtime 3.0.1 `RealtimeChannel.status` StateFlow. It detects the first subsequent SUBSCRIBED state after an established subscription was interrupted, then refreshes messages and receipts once to recover changes missed while offline.
- Added a separate status collector to the private typing channel. When it leaves SUBSCRIBED, the app pauses its typing heartbeat and clears transport-active state. When the channel rejoins, the existing `NexoTypingBroadcastState` replays `typing=true` only if the composer still contains text.
- Added `NexoRealtimeReconnectState` and four JVM tests covering initial join, rejoin reconciliation, repeated disconnected states and failed initial joins.
- Kept channel names, authorization policies, message RPCs, receipt privacy and the SDK's built-in reconnect behavior unchanged.
- **Verification:** source and tests are committed but not executed. Android Actions Build #1491 (run `47633466478`, prior source `21e0d1ac0d2d9a9b173a722910fba95a6eb3ec1f`) failed with `steps=null`; current-main compilation and test execution remain pending.

### 6 December 2026 — Current source and runner status

- Reconciled the README's latest implementation pointer to `c9a6c09236626e9c4cff389c78b8bbfd0a6ea5e2`, including conversation/receipt reconciliation and typing heartbeat pause/replay on Realtime channel rejoin.
- Android Actions Build #1492 (run `47634047645`) failed within four seconds; its single `build` job returned `steps=null`. No checkout, Gradle, compiler or test output was supplied. Current-main build/test remains unverified.

### 6 December 2026 — Owner-only Reel edit and delete

- Added author-only management controls to the Reels feed. Eligibility requires the signed-in user to match the Reel author, the video attachment's parent post ID to match the feed post ID, and the Reel not to be a shared/reposted post. This prevents edit/delete controls from targeting another member's source video.
- Added caption and audience editing through the existing authenticated `nexo_posts_update` RPC, preserving the current video attachment. On success, the in-memory Reels feed is updated; ordinary failures remain in the dialog for retry.
- Added a destructive confirmation before calling the existing authenticated `nexo_posts_delete` RPC. On success, all rows for that post are removed from the local Reels feed and the active index is clamped. Failure remains retryable.
- Added five JVM owner-policy cases and three Compose dialog tests for edit values/audience, busy/failed-save state and explicit delete confirmation/busy state.
- **Scope:** trim/crop/transcode, generated or user-selected custom thumbnails, licensed audio catalog, creator moderation and persistent draft management remain open because the existing schema/RPC contract does not expose those capabilities. No placeholder storage fields or client-only Reel records were added.
- **Verification:** source/test files are committed but have not executed; Actions remains unavailable for Gradle/test output.

### 6 December 2026 — Reel management regression assertion correction and CI status

- Updated the edit-dialog busy-state Compose test to assert the actual loading label `Saving…` and that the caption field, audience selector and Cancel action are disabled while saving.
- Reconciled README's latest source commit to `e3d87cafecd6dedef2295212ce240e4f098a5518` and latest Actions Build #1493 (`47634443995`).
- Build #1493 failed within two seconds and returned `steps=null`; no Gradle, compiler or test output was produced. Current-main verification remains pending.

### 6 December 2026 — Owner profile Reels management

- Extended the same owner-only Reel edit/delete actions to the Reels tab on the owner's own profile. The profile component only resolves the current user ID for an own-profile view, then applies the same original-post/attachment match and non-shared-post policy.
- Caption/audience edits use the existing post-update RPC; deletes require the same explicit confirmation and use the existing post-delete RPC. Other-member profile Reels remain read-only, and shared/reposted rows do not expose management actions.
- **Verification:** source committed; JVM/Compose suites remain unexecuted while GitHub Actions jobs fail before returning steps.

### 6 December 2026 — Profile Reels management and runner status

- Recorded the profile Reels management extension at `69479b601be7f664438d85bf001d0cee1dae489a`: the owner can now edit caption/audience and delete the original Reel from their own profile Reels tab, using the same ownership predicate and existing authenticated post RPCs as the main Reels feed.
- Android Actions Build #1495 (run `47634602603`) failed within three seconds; its `build` job returned `steps=null`. No Gradle or test steps ran, so the newest Reel management code remains uncompiled and untested.

### 6 December 2026 — Platform-admin content and Reel report moderation

- Added a serializable model and repository wrappers for the live `nexo_moderation_get_content_reports` and `nexo_moderation_review_content_report` RPCs, including status-filtered paging and the server's 2,000-character moderator-note limit.
- Added a dedicated Settings > Administration > Content moderation dialog for reviewing reported content, attached media and MP4 video reports. It supports status filters, pagination, load retry, moderator notes, Review/Resolve/Dismiss actions and retryable action errors.
- Reused the existing platform-admin check for visibility in Settings. The live content-report read and review functions independently call `nexo_moderation_is_platform_admin()`, so the UI gate is not the security boundary.
- The queue presents the report snapshot plus attachment filename/MIME metadata; it does not stream or sign reported media. The existing comment-specific queue remains available. The live RPC currently returns the general `content_reports` rows and does not expose `comment_id` in this response shape, so this dialog labels items generically as content/video attachment reports rather than claiming a precise post-versus-comment classification.
- No schema, Storage-policy or new moderation RPC changes were added.
- **Verification:** source and Compose tests are committed but not yet executed; current-main CI still fails before returning Gradle steps.

### 6 December 2026 — Current source and CI reconciliation

- Updated README's latest source pointer to `ae23af2aaf57996ca0a4ab5540d0d901edc0037b`, the platform-admin reported-content moderation implementation.
- Android Actions Build #1496 (run `47634984904`) completed as failure; its only job, `build`, returned `steps=null`. No checkout, Gradle, compiler or test step ran. The new moderation Compose tests remain unexecuted.
- The exact CI runner failure cause remains unresolved; do not treat these runs as evidence of a source compile failure.

### 6 December 2026 — Reels video trim editor and Media3 export

- Added Media3 Transformer `1.11.1` (current stable release) to the app module. The Reels creator reads duration metadata, validates the original MP4 MIME/container header and presents a two-handle trim range with start/end timestamps.
- Selecting a partial range builds a Media3 `MediaItem.ClippingConfiguration` and exports a new MP4 into app-private cache. The creator then checks the output file size, reads it through the existing cancellation-aware 8 KiB reader, revalidates the MP4 byte signature and sends only the exported segment through the existing authenticated draft/attachment/publish flow.
- Full-duration selection bypasses transformation and retains the original upload path. Transformer work is cancellable; temporary output files are removed in a non-cancellable cleanup block. No edit-list-only trim flag is enabled, so the source segment is exported rather than merely relying on viewer-side playback bounds.
- Added seven JVM tests for trim range bounds, minimum length, no-op/full-range behavior and timestamp formatting, plus two Compose tests for visible trim state and disabled controls during export.
- **Scope still open:** custom thumbnail selection/generation and a licensed audio catalog/track-mixing workflow; no existing backend fields or storage contract were identified for these, so no client-only placeholders were added.
- **Verification:** source/tests are committed but not executed. The latest Android Actions job at the beginning of this batch was failing before returning steps; current-main Gradle/APK/device validation remains pending.

## 6 December 2026 — Codespaces Kotlin compilation repair

### Reproduced diagnostics

The owner supplied a full `bash ci/build-apk-codespaces.sh` log for source `10158fc339f0234cd0beaf566c544dad05e6219d`. Resource restoration and Android resource/manifest processing completed, then `:app:compileDebugKotlin` failed with:

- `ChatScreen.kt`: incompatible `combinedClickable` overload (`interactionSource`/`indication` required and `onDoubleClickLabel` unsupported by the resolved Compose API), plus a sticker-picker call to a local helper outside its composer scope.
- `LiveFeedScreen.kt`: two attempts to assign `null` to a non-null `List<SelectedCommentMediaFile>`.
- `NexoReelCreator.kt` / `NexoReelTrimEditor.kt`: duplicate trim utility declarations; the `kotlin.coroutines.resumeWith` import was unresolved (the method is available on `Continuation` itself).
- `PostsRepository.kt`: duplicate `@Serializable` and a call to a nonexistent `NexoCommentMediaRules.hasValidFileSignature` instead of the shared `NexoMediaFileRules.hasValidSignature`.
- `NexoStoryImageOverlay.kt`: `NexoStoryPhotoEdits` was internal while exposed through public Story component/repository APIs.

### Source changes committed

Commit `253d8ac60c9b223dad1c44d9527142a47702a68d` on the existing `main` branch:

1. Updated message-bubble `combinedClickable` arguments to the resolved API and removed the unsupported double-click label.
2. Kept the composer-local sticker retry function for the retry row, and made the picker perform the same idempotent send from its own scope; success/error/cancellation and client-message-ID behavior are retained.
3. Cleared selected comment media with `emptyList()` on successful submission and dialog close.
4. Removed duplicate Reel trim utilities from `NexoReelCreator.kt`, retaining the shared implementation in `NexoReelTrimEditor.kt`; removed the invalid import.
5. Removed the duplicate serializer annotation and routed comment-file header validation to the shared media-signature validator.
6. Made `NexoStoryPhotoEdits` public to match the public API surfaces that consume it.

### Verification status

- Static source assertions for all six repair points passed before the commit was written.
- Actions Build #1498 (run `47639445529`) failed before returning steps (`steps=null`); it provides no compiler evidence for the repaired commit.
- **Not yet verified:** the JVM unit-test suite, Compose UI suite, debug APK assembly, release/signing flow and device acceptance. The next authoritative check is `bash ci/build-apk-codespaces.sh` on current `main`; inspect any newly reported compiler diagnostics before further feature work.

### 6 December 2026 — Story/Reels roadmap reconciliation

- Updated the README and `docs/FEATURE_SCHEMA_GAPS.md` to reflect the implemented photo Story editor: text/sticker overlays, four crop presets, 90° rotation, EXIF normalization and a validated JPEG derivative that preserves the original picker image.
- Updated Reels status to record the already-implemented Media3 trim/export pipeline and leave custom thumbnails, licensed audio, richer drafts and creator moderation as remaining work.
- No backend schema or remote Supabase state was changed for this documentation reconciliation.


### 6 December 2026 — Codespaces build verification after diagnostics fix

- Owner-reported `bash ci/build-apk-codespaces.sh` completed successfully after pulling the diagnostics logging guard. The script's JVM unit-test phase and debug APK assembly therefore passed on the consolidated source available in Codespaces at that run.
- The prior failing diagnostics audit-read test and both sticker idempotency tests are now included in the successful run. No Android emulator/Compose UI execution, live two-account integration acceptance, or physical-device acceptance is implied.
- Source baseline for the tested run: `6ec633b6bf648ec47a9d113a82830ca40f46c963` (including `CallDiagnostics.kt` guard commit `4944f04c29011479fb5f3ea24031793027e548ea`). README-only history updates do not alter Android source.


### 6 December 2026 — Story video trim and export

- Reused the validated Reel source-inspection and Media3 Transformer clipping/export implementation for Story videos. The Story composer now inspects MP4 duration, exposes a two-handle trim range with spoken Story-specific semantics, and treats full-duration selection as a no-op.
- Story publication passes the trim selection into the existing media repository. The repository validates the original MP4 signature, exports the selected segment into app-private cache, checks the exported file is within the existing 25 MiB limit and has a valid MP4 signature, then uploads that segment through the existing private resumable Storage flow and authenticated Story creation RPC.
- Temporary source/export files are removed in `finally`; cancellation still propagates and the existing uploaded-object rollback behavior is retained. No schema, audience, expiry, notification or Storage policy changes were made.
- Added five JVM tests for full-duration no-op, exact trim preservation, sub-second rejection, end-overrun rejection and negative start rejection; updated Story creator Compose test callback fixtures.
- Source commits: `c33a626710a3d0446420a5f31105f2e30e9797bd` (shared Reel trim export/inspection visibility), `04535e311075bb11823d92a631032edd84ba8ef6` (reusable trim semantics), `8dbf9ab1d8f4c3a771bffe893b187c2386eb19e8`, `a8bed44c6f62f4b72232a74ec51c75f64b3d43d7`, `d56c470a63ed9454ef1362aa436fb1f5d53f9aef`, `794c44065ceaaf02e00f075d6c0b034545dba683` (Story UI/repository integration). Compose fixture update: `739dc63525b907950296146b90c520704a2240dc`. JVM test commit: `6a183362be1c7d33b380986e88ec535538d27e36`.
- **Verification pending:** static source checks confirmed the UI callback, trim range, export helper, repository upload selection, signature/size checks and cleanup are connected. The five JVM tests and Android Compose tests have not been run; the last successful Codespaces build predates this batch. Story video crop and richer effects remain open.


- Follow-up race hardening: asynchronous video metadata inspection now checks that the picker URI is still the selected Story media before publishing success/error/loading state. The submit payload only includes video edits when the currently selected URI is actually an MP4, preventing a slow inspection from an earlier selection from leaking stale trim state into a later image/text Story. Commit: `f88bba5d1b7cefc210336abe4c342f346ffa624e`.


## 6 December 2026 — Story video crop presets

- Added Media3's media3-effect module and extended the shared Transformer export helper with an optional crop effect. Existing Reel trim callers retain the default no-crop behavior.
- Story source inspection now records video width, height and rotation metadata. The Story composer exposes Original, Square, Portrait 9:16 and Landscape 16:9 crop presets alongside the existing trim range.
- Crop bounds are centered and normalized from the source display aspect ratio, including 90°/270° orientation swaps. A crop-only edit is valid without requiring a shorter trim range; combined trim + crop uses one export. The original picker file remains unchanged.
- The repository still checks the source MP4 signature, selected range, dimensions/orientation and exported file size/signature before uploading the edited derivative through the existing private resumable Storage flow. Temporary exports are cleaned up by the existing finally path; no backend schema, RPC, audience, expiry or Storage policy changed.
- Added seven JVM cases for square/portrait/landscape crop geometry, rotated source dimensions, original/no-op mode, unsupported presets and invalid dimensions. Together with the five trim tests, the Story video-edit test class now contains 12 cases.
- Source commits: 270db95487f4ed1f97b782519802c48a723cc5ea (Media3 crop export and video metadata), f2994a0bcc74abd1e25fc114a64882da856928c6 (crop geometry helper), b5452feced10fe409cd3eca9309915ec769fc195 (Story crop controls and edit model), 74260a4ed1985ed4b2948a517a9a7ff7e241b93a (repository validation/export), f9e1fd9a2d62f4d0812aef1df0cb79e838ad186a (JVM tests), and a4e6ca5d1be49fdfc23cdc1e5e0e1b6863548a4c (rotated-crop test expectation correction).
- Documentation commits: README roadmap/status 8bc363794b01856d2c1fc8ad1020a241fac9d936; feature schema gap register 75a53bf88694fba0dac1fcdafef7b07146dd8761.
- Verification pending: source-level reads confirmed the dependency, Media3 Crop/Effects wiring, video metadata extraction, composer controls, repository validation/export and 12 JVM test methods. No Gradle compilation, JVM execution, APK assembly, Compose test or device test has run against this batch. Actions run #1518 (47644975761) failed with job build returning steps=null; this supplies no compiler/test diagnostics and does not establish a source failure. The next build check remains bash ci/build-apk-codespaces.sh in the owner's Codespace.


## 6 December 2026 — Story photo and video color effects

- Added Story photo Monochrome and Invert filters. Photo edits are applied after rotation/cropping and before the existing text/sticker overlay, then rendered into the validated JPEG derivative; filter-only edits are supported and the source picker file remains unchanged.
- Added Story video Monochrome and Invert effects using Media3 RgbFilter in the shared Transformer export. Video filters can be combined with trim and crop or exported alone; the existing Reel path keeps its original behavior through default parameters.
- Both photo and video effect names are allowlisted in the model/repository before processing. Existing media signature, 25 MiB size, private resumable upload, rollback and temporary-file cleanup paths remain in place. No backend schema or policy changes were made.
- Added two JVM photo-effect model tests and two video-effect model tests (filter-only edit and unsupported filter rejection). The Story photo editor test class now has 10 test methods; the Story video edit test class has 14.
- Source commits: 27b8da0070c2421cc4149e479f7e24165a62e57b (Media3 video color effect export), 07eee1260fefa31279292849a01d0ba78b3859a5 (Story video filter state/UI), d28bc7cd2ad74a50fdc63e898901327e7bb32616 (repository validation and export), 0526674ebd02c9901c892300a22941e81aff9d34 (video effect tests), aae520ca454cca7ee8cfe0acc5e915cfc81f39f0 (photo ColorMatrix rendering), daa50a19dd028b7109f8d0e9decca089122f1f26 (photo editor UI/model), c72eafc58e369117c42f3f066783849c1a5430d2 (repository integration), and 771a4f1b802dc4e304e4071f6b33e8c421a6db2c (photo effect tests).
- Documentation commits: README source/roadmap update b86ecf2aa273fd57ca2bbdf723bda9a653ed9527; feature gap register update df08c80ca5347c75ac89d68fc649ac28fe974fb2.
- Verification pending: source reads confirmed photo ColorMatrix rendering, video RgbFilter/Effects wiring, UI selection state, repository propagation, allowlist validation and test method presence. No Gradle compile, JVM test execution, APK build, Compose test or device test has run against this batch. The most recent Actions failure inspected was run #1518 (47644975761), whose build job returned steps=null; it supplied no compiler/test diagnostics. Rerun bash ci/build-apk-codespaces.sh in the owner's Codespace before treating this source as build-verified.


### Actions retry follow-up — run #1526

- Retried the failed build job for run 47645186326 once. The retry also completed with failure and returned steps=null; no job log URL or compiler/test output was available. No speculative Kotlin or Gradle changes were made from this metadata-only failure.
- The current-main Codespaces JVM build and APK assembly remain pending; the owner has not supplied a new Codespaces log for the Story crop/photo/video-effects source.


## 6 December 2026 — Shared error-state accessibility

- Updated the shared NexoErrorState message to use a polite live region. Retryable failures that appear after a request now announce the error to screen readers instead of relying on visual color/text changes alone.
- Added a Compose UI semantics regression test asserting that the shared error message exposes LiveRegionMode.Polite. Existing retry action behavior and visual layout are unchanged.
- Source commit: 3c7ca1b2b77c9a75c0fc638cacb551e3ac47b938; test commit: 5ec9b895b73f0266a347e549f9792c853c20ee28.
- Static source review confirms the live-region modifier is on the changing error message and the test checks the exact semantics value. Compose execution remains pending a runnable emulator/CI environment.


## 6 December 2026 — Chat attachment preview progress semantics

- Replaced the attachment preview's plain Loading… label with the shared NexoInlineProgressIndicator and a descriptive task announcement. The preview's existing retry/open behavior and signed-URL lifecycle are unchanged.
- Source commit: ad2f02b651dcbf50f546c0e67fc3df6f26900cde. Static source review confirms the indicator appears only while a preview URL is pending and is replaced by the existing error/retry or Open state once resolved.
- Actions run #1528 (47645369972), associated with the preceding source baseline, failed with steps=null. Its single failed-job retry is currently queued; no compiler/test output is available yet. The Chat loading change is newer than that run and remains unverified.


## 6 December 2026 — Story video brightness and contrast

- Added adjustable brightness and contrast controls to the Story video editor. The composer exposes bounded -50% to +50% sliders, resets both values when a new media item is selected, and passes the values with the existing trim/crop/color-filter selection.
- Media3 Transformer applies Brightness and Contrast effects during the same export pass as crop and Monochrome/Invert. Filter-only, crop-only, brightness-only and contrast-only edits can all create an edited MP4; the original file remains untouched.
- The builder, repository and export helper validate finite values within Media3's supported -1..1 range before processing. The UI uses the narrower -0.5..0.5 range. Four JVM cases cover brightness-only, contrast-only, out-of-range brightness and non-finite contrast; Story video edit test class now has 18 cases.
- Source commits: 938ecd5f89094347dd328d89f88280adcb7f11aa (Media3 effect pipeline), be02396934ac2a6d2254c1acb53066c64daa785c (composer sliders/model), 4acc4c762ab7efa2e080d67a3cd84b21fc98b82e (repository validation/export) and e0e3db80a9342b62f3803a97e7414a56eff017a3 (JVM tests).
- Static source inspection confirms the new Media3 effect imports, slider state and values, repository pass-through and 18 test methods. No Gradle/JVM/Compose test or APK build has run against this batch. The Media3 Brightness/Contrast APIs accept values in -1..1 and expose effects for Transformer processing; see the official API references.


### Actions retry follow-up — run #1533

- Run 47645553586 for source  e0e3db80a9342b62f3803a97e7414a56eff017a3 failed with job build returning steps=null and no log URL. Retried the failed job once; the retry is currently queued. There is still no compiler/test output, so no source-level failure is established.


## 6 December 2026 — Reels crop and color editing parity

- Extended the Create Reel composer beyond trimming with Original/Square/Portrait 9:16/Landscape 16:9 crop presets, Monochrome/Invert filters and brightness/contrast sliders. All edits use the same Media3 Transformer export pipeline and are baked into a temporary MP4 before the existing MP4 signature/25 MiB validation and post-draft attachment upload.
- Filter/crop/brightness/contrast-only edits are supported without forcing a shorter trim range. The original picker file is unchanged; temporary exports are removed in NonCancellable cleanup. Reels retain their existing authenticated draft creation, attachment upload, publish and rollback behavior.
- Hardened metadata inspection so a video with unreadable dimension metadata can still be trimmed or published unedited; a non-original crop requires valid dimensions and fails clearly if unavailable. Added stale-picker inspection protection and renamed progress feedback to reflect editing rather than trimming only.
- Source commits: 82922cec5cbde66e5d790918c1cdd567e8f47004 (Reel crop/effects controls and export wiring), 3cc729b95f6e09e1dd07424945635517b912c2e4 (metadata fallback and editing progress), and 1d7f13b0ae52610c5a8f26c78d03d320fb4feb22 (Story crop dimension validation only when crop is selected).
- **Verification pending:** static source review confirms the crop/effect controls connect to the existing Transformer export, and the draft/upload/publish path remains unchanged. No new Reel Compose test, Gradle/JVM test, APK build or device test has run against this batch. The current Actions retry for run #1533 relates to the previous Story-effects source and does not verify these newer Reel commits.


## 6 December 2026 — Feed reaction/comment push audit

- Read-only live inspection confirms the post_reactions and post_comments AFTER INSERT triggers are enabled. Their SECURITY DEFINER functions use an empty search_path, call nexo_notifications_record, and call nexo_push_enqueue_to_active_devices when the notification writer returns an ID. Notification preferences for the three project profiles have reactions/comments enabled.
- The live inbox contains grouped post_comment and post_reaction notifications, but the push_notification_queue contains no rows of either type; other message/call push types have delivered queue records. There is one currently active device with a non-empty token and one notification recipient currently has an active device, but device-state history is unavailable, so the device may not have been active for that recipient at the time of those feed events. This does not establish the exact root cause.
- No live database changes were made. Added rollback-only invariants to supabase/tests/security_invariants.sql requiring both enabled triggers and requiring each trigger function to retain the internal writer + push enqueue call contract. Source/test commit: 88e71ed56a0a2eaae15c72b041adfcbbf417f890.
- Follow-up remains open: reproduce with two non-production accounts while recording device registration/active state and inspect the resulting queue row/status. Do not force-send pushes or weaken the block/preference/active-device checks to mask the issue.
- Actions run #1536 (47645702211) and its one retry both failed with steps=null and no logs; this is not compiler evidence. Current-main Codespaces build remains pending.


### Actions follow-up — run #1537

- Run 47645989670 for source 88e71ed56a0a2eaae15c72b041adfcbbf417f890 completed with job build failed, steps=null and no job log URL. Earlier no-step failures were each retried once without producing diagnostics; further blind retries are paused rather than repeating an uninformative action.
- The latest Codespaces build success still predates the Story/Reel editing and accessibility batches. Current-main Gradle/JVM/Compose/APK verification remains pending a new Codespaces result.


## 6 December 2026 — Resumable media upload retry

- Added a shared bounded retry wrapper for Supabase resumable media uploads. It retries only I/O failures and retryable HTTP statuses (408, 429 and 5xx), uses capped exponential backoff, rejects invalid retry configuration and immediately propagates coroutine cancellation and permanent errors.
- Integrated the wrapper into post-attachment and Story-media upload flows. Each attempt recreates the resumable upload handle using the same private object path and same temporary file, allowing the Storage SDK to continue its resumable session rather than creating a new object. Existing signature/size validation, authenticated Storage policies, metadata registration, rollback and temporary-file cleanup remain unchanged.
- Added five JVM tests for retry-after-I/O-success, fail-fast permanent errors, attempt exhaustion, cancellation propagation and configuration bounds.
- Source commits: 03b2666394f0b64d5595b53b6e19b21696f95f6e (retry helper), ce4cbe92522dd8ed04642e285c0eea202526b31b (post attachments), 293788bfcd067cfc2b4136b1e6129b5be57367ff (Stories), baee4bbf5482154427f656ab661d5357818fc9e3 (remove obsolete upload handle) and 47ca0b0a0d20a136c1e696f029c5613154eee345 (JVM tests).
- Static source inspection confirms both upload paths use the retry wrapper with unchanged path/file across attempts and tests cover retry/cancellation contracts. No Gradle compile, JVM execution, APK build or live Storage upload has run against this batch. The current-main Codespaces build remains pending.


### Messenger media retry extension and Actions result

- Applied the same bounded retry wrapper to direct-message attachment uploads and conversation-album media uploads. Both retry paths reuse the same private object path and local file; their existing authenticated send/register RPCs and rollback cleanup are unchanged. Together with the PostsRepository helper, this also covers comment-media attachments.
- Source commit: 4c2aa4a00ed33601925a48047bc1dcb667ca1541.
- Actions Build #1543 (run 47650546365) completed with job `build` failed, `steps=null` and no job log URL. This provides no compiler or test diagnostics; no speculative source fix or blind retry was made. Current-main Codespaces verification remains pending.


### Upload retry test cleanup

- Simplified the five upload retry JVM tests to use direct suspend execution and explicit exception identity assertions rather than nested `runBlocking` calls inside JUnit exception assertions. Behavior under test is unchanged.
- Source/test commit: 315d2b702ebd2cebffa1f2f2bbb01aa541c69a26. A push workflow lookup returned no workflow run for this test-only commit; no compilation/test result is available.

## 7 December 2026 — Retryable FCM device registration

- Generalized the existing bounded transient retry helper so safe, idempotent backend operations can use the same retry rules as media uploads. It retries only `IOException` and HTTP 408/429/5xx responses, uses capped exponential backoff, validates attempt/delay bounds, and rethrows coroutine cancellation and permanent failures immediately. Kept the existing resumable-upload helper as a compatibility wrapper so post/comment, Story, Messenger and conversation-album call sites remain unchanged.
- Applied the generic policy to `nexo_push_register_device`. Inspection of the checked-in migration `20261204065511_nexo_per_session_management_and_revocation.sql` confirmed that the function upserts on the unique `device_token`, updates the same row and returns its stable device ID; retrying the same token is therefore idempotent. The client records sanitized retry-attempt diagnostics without recording the token or exception message.
- Added a JVM regression test proving that an idempotent non-upload operation recovers after a transient I/O error and reports the next attempt number. Existing retry tests continue to cover permanent failures, configured attempt exhaustion, cancellation and invalid bounds.
- Source commits: shared retry-policy extraction `d5df59ead8328631f0287257ca0aaa68962571ab`; push-device registration retry `927806cc942430362957ce816c4e31852fae218e`; JVM regression test `736b36cf09b9d12871324c688d1540766f0aeaea`.
- Android Actions Build #1547 / run `47738983888` for the test commit ended with job `build` failed before any steps were returned (`steps=null`, no job log URL). No Kotlin compilation or JVM test ran. This is not evidence of a source failure or a pass; current-main Codespaces build remains required.

## 7 December 2026 — Warm/Cool Story and Reel video color looks

- Added two additional video color looks to the shared Story/Reel editor: Warm and Cool. The shared allowlist exposes Original, Monochrome, Invert, Warm and Cool in both creation dialogs. Warm/Cool use Media3 `RgbAdjustment` channel scaling; the existing Media3 Transformer export combines them with the selected trim, crop, brightness and contrast settings and writes the same validated temporary MP4 derivative.
- Story edit-model validation and the Story repository independently check the shared filter allowlist before export. The original picker video remains unchanged, filter-only edits remain supported, and the existing MP4 signature/25 MiB validation, temporary-file cleanup, resumable private upload and rollback paths are retained. No database schema or storage policy was changed.
- Added three JVM tests for Warm scales, Cool scales and filter-only Warm Story selection. Source methods now total 74 across 12 test classes (46 JVM and 28 Compose); this is a source inventory only, not a test pass.
- Source commits: Reel export and shared filter definitions `94d802c5755872a8af1ced6d49c79a3ca38b1413`; Story UI/model allowlist `6c559f12c01bbe4d1548bf18f5d31935e4ee4c80`; Story repository validation `8f114fba8aa1ea0ef0845c013fb8ab6a51eb6188`; effect tests `6463974a71367f50fdb3da10b388793568a3e311`.
- Updated `docs/FEATURE_SCHEMA_GAPS.md` in `74a99ca561376f18afe9636e7a45a966f8be94c6` and README roadmap/test/build status in `caa1eaf0711789c6e0ff00e7715d63bb33ed3c95`.
- Android Actions Build #1551 / run `47739383078` for the effect-test commit failed before any steps were returned (`steps=null`, no job log URL). No Gradle compile or JVM test executed. Current-main Codespaces build and media export/device acceptance remain pending; the last owner-reported successful Codespaces baseline predates these source changes.

## 7 December 2026 — Push target routing and verified notification grouping

- Forwarded the existing push worker allowlist (`event_id`, `event_type`, `conversation_id`, `target_id`, `target_type`) from `NexoFirebaseMessagingService` into the Android launch intent. `MainActivity` now resolves known targets and routes to the existing profile, highlighted-post, Messages, group-invitations and call-history destinations after sign-in; unknown targets fall back to Alerts rather than being guessed. The worker payload contract was not widened and no client authorization substitute was added.
- Added `NexoPushRouting.kt` and JVM coverage for post/profile/conversation/group-invitation/missed-call routing, unknown-target fallback and incoming-call behavior. The routing test class now contains 14 methods.
- Audited the actual worker/migration contract before enabling notification replacement. The worker's `notification_id` is its push-queue job ID (also used for queue delivery-state RPCs), not the `member_notifications` row ID. Therefore it is not safe to use as a universal grouped-notification key. The post-reaction and post-comment trigger functions, however, use exact unread group keys `post_reaction:<post_id>` and `post_comment:<post_id>` and place the matching `event_type`, `target_type=post` and `target_id` in the queued payload. Android now derives stable `(tag, id=0)` notification identity and PendingIntent action from those two verified keys only; other event types retain a tag derived from their unique queue-job ID until their grouping contracts are audited. `setOnlyAlertOnce(true)` avoids repeat interruption when a grouped card is updated.
- Extended JVM tests to prove that distinct queue jobs for the same post-reaction/comment group map to one tag, different posts/event types remain separate, and unverified grouping types keep unique queue identity. There are now 88 source test methods across 13 classes (28 Compose UI and 60 JVM); this is an inventory, not evidence that the tests ran.
- Source commits: route resolver `c3c231808440a90b77a90659d6c1136e9738095c`; initial route tests `ade9ce14f8823923d20cf131ec093e2f2a5dc291`; FCM target forwarding `e0739d5cc1a703d7312c2b585d843fcc78b4c8f2`; MainActivity routing `c3aab64f90ba801845b4cbcfa56fcb9e7c7fba03`; null-safe event comparisons `03db7629d1531c4767537fab93307b22813aa64f`; verified grouping tag helper `115bce1c3a985e49aa78aea66903c9a0a519919e`; grouping tests `cb9dab03e9adb37ddd5711d13ed88bedd7dc291`; Android replacement/PendingIntent integration `d1e822b8e3b66bbb178e5398d087ef5b5a6fe30f`; nullable-safe correction `d3d84394af1aad84dc30a374157df14bf3785b60`.
- No SQL migration, live database function, Storage policy, queue schema or production data was changed. The group keys and payload fields were verified by read-only source inspection of the checked-in migrations and edge function.
- Android Actions Build #1565 / run `47740593690`, for source `d3d84394af1aad84dc30a374157df14bf3785b60`, failed before any steps were returned (`steps=null`, no job log URL). No Gradle compile or JVM test ran. The prior no-step Actions runs remain runner-side failures. Current-main Codespaces build and notification-device acceptance are pending; the last owner-reported successful Codespaces baseline predates this batch.
- Updated README handoff and acceptance wording in `8e997be66600d618a7d4d292797bd9e29cc6cda1`; it now records the queue-job/inbox-group distinction and keeps all device/build acceptance unchecked.

### Push grouping contract audit correction and SQL invariant

- Confirmed from `nexo-push-worker/index.ts` that FCM `notification_id` is the queue-job row ID, since the same `notification.id` is passed to queue status RPCs. It is not the grouped `member_notifications.id`. The Android tag logic was therefore narrowed to the exact two known inbox grouping keys rather than assuming queue and inbox IDs are interchangeable.
- The final implementation maps `post_reaction` + `target_type=post` + `target_id` to `nexo:group:post_reaction:<post_id>` and the equivalent `post_comment` key. Other event types continue to use the unique queue-job ID, avoiding accidental grouping of distinct notifications.
- Added rollback-only SQL source invariants requiring the reaction/comment trigger definitions to keep their exact grouping prefixes, event types, post target type/ID fields, inbox writer and push enqueue calls. Test source update: `78b63b6259aa5eab8566a38f6b253900ad7656cd`. This does not apply a migration or execute SQL against production.
- Final Android source commits for this batch: grouping-key resolver `115bce1c3a985e49aa78aea66903c9a0a519919e`, grouping test update `cb9dab03e9adb37ddd5711d13ed88bedd7dc291`, notification/intent integration `d1e822b8e3b66bbb178e5398d087ef5b5a6fe30f`, nullable comparison fix `d3d84394af1aad84dc30a374157df14bf3785b60`. `NexoPushRoutingTest` now has 14 tests; total tracked test methods remain 88 (28 Compose and 60 JVM).
- README handoff was corrected in `8e997be66600d618a7d4d292797bd9e29cc6cda1`; it records the queue-job/inbox-group distinction, only marks verified grouping contracts as deduplicated, and leaves current-main build/device acceptance pending.
- SQL invariant follow-up: the first read-back exposed a truncated edit; repaired the complete reaction/comment assertion block using `chr(39)` string construction in commit `363e878fc34f7cbbb4db24b47e9ada8097936ab1`. Re-fetched the full file and verified both checks, subsequent security assertions, the final `end; $$;` and `rollback;` are present. The SQL test itself has not been executed.

## 7 December 2026 — Data-only FCM for consistent Android notification handling

- Changed the legacy FCM HTTP v1 request from a combined `notification` + `data` payload to a data-only payload. Firebase documents that combined messages received while Android is backgrounded are displayed by the system tray and do not invoke `FirebaseMessagingService.onMessageReceived`; this bypassed NEXO's custom tap routing and notification-tag logic. The data-only request now carries title/body as approved string data fields, so `NexoFirebaseMessagingService` constructs the visible notification in foreground and background using the same channel, destination metadata and grouping identity.
- Extracted `buildNexoFcmRequest`, `buildNexoPushData` and encrypted-message display-text handling into `supabase/functions/_shared/nexo_push_payload.ts`. The helper preserves high-priority delivery and the 90-second incoming-call TTL; it never spreads arbitrary queue payload properties and continues to replace encrypted message previews with generic title/body text. No notification payload or server-side auto-display channel is included in the FCM request.
- Added four Deno tests covering data-only request shape, strict allowlisting, encrypted-message privacy and incoming-call TTL. Deno is not installed in this environment, so the Deno test runner was not executed. A strict TypeScript check and Node assertion harness against a local copy of the helper logic passed for the four behavioral groups; this is not a deployed Edge Function or FCM delivery test.
- Source commits: initial data-only request `8dbbf7aaaa6b978627b9c7e0ee3d7607717bb193`; reusable payload helper `b73d49ce519bb1a261f5b25a8b4044a13fb103cc`; Deno tests `06f0b55d8db93224e1cbf3f8cc02996070b3d854`; encrypted display-text extraction `16be35699dd3577c35702046a79fd1a6441c8301`; privacy test update `4ffef029135562c35095b9c7a73e24695f3ea7a8`; final worker wiring `c335be53838823f077599e1f0286154b358ef7da`.
- Android Actions Build #1574 / run `47741201043` for the final worker-wiring commit failed before returning any steps (`steps=null`, no job log URL); no APK build or Android unit tests ran. No Edge Function deploy or live FCM send was performed. Current-main Codespaces, Deno test-runner and foreground/background device acceptance remain pending.
- Updated README source/Actions handoff and added separate data-only FCM acceptance tracking in `e61747d541bb0a13d3c36a6a31376e4435412eb4`.

### FCM message-preview hardening and CI coverage update

- Strengthened `getNexoPushDisplayText`: `message` and `group_message` notification types always use the generic `New message` / `You have a new message.` text, even when the queue row is unencrypted and contains a title/body that could resemble message content. This is defense-in-depth on top of the existing encrypted-payload redaction and the database trigger's current generic text.
- Added a direct/group message test that deliberately supplies private-looking title/body text and requires the generic output. The shared Edge Function test file now contains five Deno tests covering data-only request shape, strict allowlist, direct/group privacy, encrypted message privacy and incoming-call TTL.
- Updated `.github/workflows/android-debug.yml` to run `deno test supabase/functions/_shared/nexo_push_payload_test.ts` after Deno setup. Workflow commit: `575e5b9536e4b37b9ce97d6720f0eb05991b1431`. GitHub returned no workflow run for this workflow-only commit.
- Re-ran strict TypeScript type-checking (`tsc --noEmit --strict` with the ES2022/bundler settings used for the helper) and a Node assertion harness against the latest helper implementation. The harness passed data-only shape, exact allowlist, encrypted/direct/group message text redaction, and incoming-call-only TTL. The Deno executable is not installed, so the committed Deno tests have not run. No Edge Function deploy or live FCM request was performed.
- Android Actions run #1575 / `47741596513` for source `5832aeebb5bebf9389bedfa1824f5bdb7db48486` and #1576 / `47741611541` for test commit `563d08d97514f769d884b7f880108221f1ef722b` both ended with `steps=null` and no job log URL. No compile or Deno test ran. A job-log fetch for #1574 returned 404 BlobNotFound; no compiler-level failure is established.
- README updated with five Deno tests, latest helper/test/workflow commits, local verification and unexecuted Deno/FCM/device acceptance in `052bcb13da083059c661c9eb96a303beba882b5e`.

## 7 December 2026 — Complete missing friend-request and group-invitation push events

- Audited the checked-in notification trigger definitions and found that pending friend requests and group invitations wrote inbox rows but did not enqueue FCM jobs. Accepted friend requests did enqueue, but used `sender_id` in the payload; the worker's strict allowlist only forwards `target_id` and `target_type`, so that notification could not route to the accepting member's profile.
- Added forward migration `supabase/migrations/20261207090000_nexo_friend_request_group_invitation_push.sql`. It replaces the accepted-friend-request trigger with the allowlisted `target_id`/`target_type=profile` fields, adds conditional FCM enqueueing to the pending friend-request trigger with requester profile target, and adds conditional FCM enqueueing to group invitations with `target_type=conversation`. All three operations enqueue only after `nexo_notifications_record` returns a notification ID, retaining central active-account, self-event and bidirectional block protections. Existing friend-request and group notification preferences are still honored. The migration creates no tables/columns, does not alter RLS, and was not applied to the live project.
- A read-only schema query confirmed `public.group_invitations` has the fields used by the trigger (`id`, `conversation_id`, `invited_user_id`, `invited_by`, `status`). No group-invitation data was read. The Android resolver already routes `friend_request` and `friend_request_accepted` profile targets and special-cases `group_invitation` conversation targets to the invitation list.
- Added/extended rollback-only SQL source invariants for accepted friend request, pending friend request and group invitation trigger definitions, ensuring each retains the central inbox writer, conditional push enqueue and exact allowlisted target metadata. SQL guard commits: `3eace09f77dff903ffffb0186078719c5ce03014` and `288461644dff80a53a82af6b148533aa31dbc07`. The existing test file was read back intact through its `rollback;` terminator; it has not been executed.
- Added friend-request and accepted-friend-request resolver tests and aligned the group invitation test with the real `target_type=conversation` payload. `NexoPushRoutingTest` now has 16 tests. Android test source inventory is 90 methods across 13 classes (28 Compose, 62 JVM); source-present does not mean passed.
- Source commits: first forward migration `6d4d25c83eed8ca4fed23de712ebde988b02dbda`; accepted-friend target correction `a7dbd757c2d86f782b95f43357e6ea647a55f7d3`; SQL target invariants `3eace09f77dff903ffffb0186078719c5ce03014` / `288461644dff80a53a82af6b148533aa31dbc07`; Android destination tests `4ba6f59f305c2a566ca6f5ea7d85ddec56fe05bd` / `f9618a6c64efc9c9798b2561ed19abde0a937812`.
- Android Actions Build #1583 / run `47742210819` for the latest routing-test commit failed with `steps=null` and no job log URL. The earlier #1574–#1576 runs showed the same runner-side failure. No APK compile, Android JVM test or SQL test was executed. Migration application and two-account friend-request/group-invitation delivery acceptance remain pending.
- README push roadmap, Android test counts, migration acceptance and Actions status updated in `c9dfae0c08ade5ee41455c9f04d087e41b82e112`.

### Two-account acceptance plan expanded for the new push contracts

- Updated `docs/TWO_ACCOUNT_ACCEPTANCE.md` to record the latest known-good Codespaces baseline separately from current unverified source, then added dedicated end-to-end steps for generic direct/group message previews, friend-request and accepted-request routing, group invitations, missed calls, reaction/comment grouping keys, category preferences, block behavior, background/foreground FCM and Android notification permission/channel handling.
- Documented that the new forward migration must be applied to a dedicated test project before verifying the new friend-request/group-invitation pushes; it has not been applied to the live project. The five Deno payload tests and Android JVM suite must run before recording an overall pass.
- Acceptance plan commit: `291d2bef730ffd9ecad5d5308fdb1b27c4805239`. No device test was performed or marked passed.

### Two-account notification inbox assertions

- Extended `supabase/tests/social_messaging_integration_test.ts` to snapshot each dedicated test account's social notification IDs before the friend-request lifecycle, assert that B receives the new `friend_request` row with A as actor/profile target, and assert that A receives the new `friend_request_accepted` row with B as actor/profile target. The test captures only the new notification IDs and calls the recipient-scoped soft-delete RPC for those two test rows during cleanup. No message body or token is read.
- Renamed the live Deno test to include notification coverage. It now verifies inbox trigger records/targets, not FCM enqueue, device delivery or Android tap routing. Those remain separate SQL invariant and two-device acceptance responsibilities.
- Source commit: `289a0ba9576425279d3855ae7f085d0401e07325`; test name commit `0618c6ceb42091e9448aa6a1fa65404a8fc37bbe`; README handoff `690694cafb5a2cfd1b7965840729be227797024a`.
- Android Actions Build #1585 / run `47742732222` for the live integration test update ended with job `build` failed before any steps were returned (`steps=null`, no job log URL). No Deno test or Android build ran. The test requires the dedicated `NEXO_SOCIAL_TEST_*` credentials and the migration to be present in the dedicated test project; it has not been executed.

### Remaining push-target audit: mentions, birthdays and incoming calls

- Checked the actual trigger/edge payload sources for the remaining active push categories. Mentions send `event_type=mention`, `target_type=post`, `target_id=<post id>`; friend birthdays send `event_type=friend_birthday`, `target_type=profile`, `target_id=<birthday member id>`; incoming calls send `event_type=incoming_call` plus `conversation_id`. Those fields are all in the strict FCM allowlist and are already resolved by the Android destination function.
- Added three JVM tests for mention → post, birthday → profile and incoming-call → conversation routing; the incoming-call case explicitly confirms the resolver only opens the conversation and does not auto-answer. The push routing test file now has 19 methods.
- Added rollback-only SQL source invariants requiring mention and birthday trigger functions to retain the exact allowlisted event/target fields, conditional notification writer and push enqueue. SQL source guard commit `150b09b4726025f22fa41d0b3531ff67af63af36`; Android route tests `5a9fcd711f19dc5c41b243e02b2785fe2c6d5af4`.
- Extended `docs/TWO_ACCOUNT_ACCEPTANCE.md` with mention/post, birthday/profile and incoming-call/conversation tap cases; it continues to require missed-call → Call History and explicitly says incoming-call taps must not auto-answer. Acceptance-plan update: `970c02f75c76c00fa00b28eb94e16b4ed083e1ff`.
- Tracked Android test inventory is 93 source methods across 13 classes (28 Compose, 65 JVM). The latest Actions run #1587 / `47742936107` for the SQL guard failed before any steps were returned (`steps=null`, no job log URL); #1586 likewise produced no steps. No Android or SQL test execution is established.
- README routing coverage and test counts updated in `ab4877e0c46eb6f6dd5aa943d7b7cff7182ef70a`.

### Android-side push message-preview privacy guard

- Added a pure-Kotlin `resolveNexoPushDisplayText` helper and wired `NexoFirebaseMessagingService` through it before constructing any local notification. Both `message` and `group_message` types are forced to the generic `New message` / `You have a new message.` text even if incoming FCM data supplies a custom title/body. Non-message notification text and generic defaults are preserved.
- Added three JVM tests for direct-message redaction, group-message redaction and ordinary friend-request title/body preservation. `NexoPushRoutingTest` now has 22 methods; Android source inventory is 96 tests across 13 classes (28 Compose, 68 JVM). These remain unexecuted by Gradle.
- Locally compiled an isolated copy of the pure-Kotlin push helper with `kotlinc` and ran an assertion harness covering message text redaction, non-message title/body, grouping tags, friend-request acceptance, group invitations, mention/post, birthday/profile, incoming-call conversation and missed-call routing. The harness passed. This is a helper-only check, not an Android app build or Gradle test run.
- Source commits: Kotlin helper `79847e9a6ec1560c275c0a704e434cc51b749b08`; FCM service integration `004727888009697f73171a030cd07ca45f39b351`; JVM regression tests `86db23cc396af5127d2f4093a41292b1d125cb39`; README handoff `0bc686edf17a9a3d278f261d235f9a1b1236da62`.
- Android Actions Build #1590 / run `47743163965` for the tests commit failed before returning any steps (`steps=null`, no job log URL). No Gradle compile or JVM test ran. Data-only FCM/Deno tests, migration application and real-device notification acceptance remain pending.

## 7 December 2026 — Shared accessibility heading semantics

- Added Compose `heading()` semantics to the visible title text in `NexoEmptyState` and `NexoSectionHeader`. This allows assistive technologies that support heading navigation to identify empty-state titles and repeated section titles without changing the visible layout, text, focus order or callback behavior.
- Added two Compose UI regressions that assert `SemanticsProperties.Heading` on both shared title nodes and preserve visibility of the section subtitle. UI test source updated in `d66f61e519db22b78c4258a46f6712bb7d35395d`; component change in `d0fdcff182d1f24f20f38e2c54a1adc4f2e9143c`.
- The change follows the Android Developers Compose semantics guidance for marking section titles with `Modifier.semantics { heading() }`: https://developer.android.com/develop/ui/compose/accessibility/semantics.
- README checklist/status updated in `2f45cf7ad65d9a99f1017000f875a5ccb4d306fc`. The previous documented 96-method test inventory now has at least two additional Compose methods; a full per-file recount is not claimed.
- No workflow run was returned for commits `d0fdcff` or `d66f61e`. The most recent Actions run available remains #1590 / `47743163965` (source `86db23c`), which failed before steps/logs were created. No current-main Gradle build, Compose test execution or device/TalkBack acceptance is claimed.

### Shared destructive confirmation migration — Reel deletion

- Extended `NexoConfirmationDialog` with an optional `errorMessage` slot. The error is styled with the theme error color and marked as a polite live region, while the original confirmation message remains intact. Existing call sites are source-compatible because the new parameter is optional and appended to the signature.
- Replaced the bespoke `AlertDialog` in `NexoReelDeleteDialog` with `NexoConfirmationDialog`. Preserved the title, irreversible-delete warning, destructive action colors, Delete/Deleting labels, loading/dismissal lock, cancel behavior and existing retry error text.
- Updated the existing Reel management Compose test to assert that the delete failure message is exposed as `LiveRegionMode.Polite` while the existing explicit-confirm and in-flight-disabled checks remain.
- Commits: shared dialog extension `0e8704dbe854a226888fc01537ba3de116d6c088`; Reel migration `c0b96d2e7dd2f0cd267227f26208a1e1117e0c60`; Compose assertion `6c720e9a8334d7c9a083390457ef6336703adde5`; README checklist `72ac12183411372f335ff7e4a9f915a2047eb33b`.
- Actions Build #1595 / `47743940314` for the latest source/test commit failed before any workflow steps were returned (`steps=null`, no job log URL). No Gradle or Compose UI test execution is claimed. Current-main Codespaces and device acceptance remain pending.

## 7 December 2026 — Shared inline error announcement and dialog consistency

- Added `NexoInlineError(message, modifier)` to the shared design system. It uses the theme error color and body-small typography and sets `LiveRegionMode.Polite` so asynchronous action failures are announced when they appear. Blank messages render nothing.
- Replaced plain error `Text` nodes with `NexoInlineError` in Reel edit, short-video comment actions, video share, video report and comment report, comment moderation, content moderation and Featured-management action feedback. Success/status text and existing loading/retry controls remain unchanged.
- Added a Compose regression proving that the shared inline error exposes `SemanticsProperties.LiveRegion=Polite`. Extended Reel management UI assertions so both edit and delete failures are checked as polite live-region announcements. The source inventory is at least 99 methods based on the previously documented 96 plus the three added accessibility methods; this is a minimum, not a full repository recount.
- Source commits: shared helper `b8f4c746ea72d48d64b22687ac4ec3ccc5420e67`; Reel edit migration `1c9a144f69a06257a314b8e2fbe68a3a8a3999bc`; short-video dialogs `3c5f65efc3b5675fc518579daa05749bcccc630e`; comment moderation `96ba9319e27699091ed2b6e14c1698918ada64e9`; content moderation `c8c48b286899fdf4ad1717ffd3b9e6bd0299d5b0`; Featured section `41484af6c97712ee06258b5551f68ca3341f9341`; Compose component test `93398a0745e27ec520cd81af9d808c81325fe157`; Reel UI assertion `ad13a779eae510da952989626f730a9446ca8e0c`.
- Build #1603 / `47744428754` for the final UI test commit failed before any steps were returned (`steps=null`, no job log URL). No Gradle build or Compose test was executed. Manual source read-back confirmed the targeted plain error labels were replaced; live TalkBack/device verification remains pending.

## 7 December 2026 — Unified video preview and Media3 playback

- Root-cause audit found legacy `VideoView` embedded through Compose `AndroidView` in the immersive post-media viewer and vertical Reels player. Story video opened an external player, while feed cards, selected-media strips, profile galleries, Messenger attachments/shared media and comment attachments often rendered only a generic icon or external Open action. Those paths provided no consistent in-app first-frame readiness/error handling and could leave a black surface.
- Added `NexoVideoPlayer.kt`: a shared Media3 ExoPlayer + Compose `ContentFrame` using `SURFACE_TYPE_TEXTURE_VIEW`, with listener registration before `prepare()`, first-rendered-frame readiness, playback error callbacks, retry/close, play/pause, seek/time controls, repeat/mute options and Android lifecycle handling. Manual pause is preserved across app background/foreground, and playback can restart after reaching the end. Added `media3-exoplayer` and `media3-ui-compose` 1.11.1 dependencies.
- Added best-effort transient poster extraction through `MediaMetadataRetriever` for Photo Picker content URIs and existing short-lived signed URLs. It runs on `Dispatchers.IO`, checks coroutine cancellation, scales frames to a maximum 720 px longest edge, releases the retriever and keeps the poster only in memory. A missing/failed poster falls back to the existing preview affordance; it does not block player startup. This is not persistent server-side thumbnail generation.
- Integrated the shared player/poster into the immersive Home/profile post-media viewer, vertical Reels viewer, Story viewer/strip/creator, Reel creator, Home post cards and multi-attachment feed rows, selected post media strip, profile media gallery, Home and Reels comment video attachments, Messenger video messages/shared media and conversation-album video items. Non-video document attachments retain their previous Open behavior. Existing signed URL authorization, private Storage policies, video upload/signature/size validation, Story/Reel Transformer exports and original picker source handling remain unchanged.
- Removed the legacy `VideoView`, `MediaController` and `AndroidView` video player code from the affected viewer/Reels modules. Source read-back confirms no `VideoView`, `MediaController` or `AndroidView` references remain in `NexoImageViewer.kt`, `NexoShortVideoScreen.kt`, `StoriesComponents.kt`, `LiveFeedScreen.kt`, `ChatScreen.kt`, `NexoProfileMediaGallery.kt` or the shared player.
- Added `NexoVideoPlayerTest.kt` with seven JVM tests for video time formatting, landscape/portrait aspect-preserving thumbnail sizing, small-thumbnail no-op and invalid dimension/limit rejection. The tracked source inventory is now 103 methods across 14 classes (28 Compose UI methods, 75 JVM methods). These tests have not run on current `main`.
- Key implementation commits: Media3 dependencies `07ef95fc8835cc0e1d965ecb12ab14a631bc27c1`; initial shared player `4e6682b3f51d46e63d5fed11fadb50480d50540d`; unified poster/player and player initialization `20847399786c687f3299f3f92a22711cd98c3406`; immersive viewer `ce068319d7b38087e29bc2f25337a0f76ac0b1fe`; Reels player `7544fe4cb82d702ffadc0c00edeac7c34d48f062`; Story player `3e9df3726b54852bd37108c5c77f3ffa00b1d5ef`; Home feed/comment previews `49f54b48fa14c660558263f50ce9979ddd715aab`; Story-strip/creator preview `9b29749f3301652eb60b716446b1db0a5528ee3c`; Reel creator preview `a61d143fa7fff0972d651435b036c3b2ea011e2a`; Messenger message preview `4e98a655c944e2ad0c18922a2efe899b75366135`; profile gallery poster `653bc9a2b16ed4d6f285c987d6691e21ef3c4214`; Messenger shared albums `8df3604f03730d787ff2ef928d7e237195281489`; Reels comment previews `46818425c31f5b8f5fb7c98598d06a633293baf2`; video tests `bb6e7f7377e11edebc6cdacc0c55ae6e76a2e55c`; lifecycle/play-pause refinement `1e732c8310b635bc151f000a68db6ddeb0ca018d`.
- No database migration, Storage bucket/policy change, public media URL, media upload contract or remote data modification was made. Updated `docs/FEATURE_SCHEMA_GAPS.md` in `440f944530da736b45f9ed4e7544831a86feba49`, added `docs/VIDEO_PLAYBACK_ACCEPTANCE.md` in `36f5331f4c47158cdc53d97a8f89457d5950f545`, and updated README in `b2182c3c5353ec68e85360dfb51f7eb2e38f94b6`.
- Android Actions Build #1629 / run `47748680884` for source `1e732c8310b635bc151f000a68db6ddeb0ca018d` failed before any workflow steps were returned (`steps=null`, no job log URL). Previous Build #1628 / run `47748500046` also failed before steps. No Gradle compile, JVM test or Compose test was run. The last owner-reported successful Codespaces build remains source baseline `6ec633b6bf648ec47a9d113a82830ca40f46c963` and does not verify this batch. Current-main build, real video first-frame rendering and physical-device/lifecycle acceptance remain pending.

## 7 December 2026 — compile bug sweep and local verification

- Fixed `NexoReelCreator` to import the Media3 `Effects` type from `androidx.media3.transformer` instead of the nonexistent `androidx.media3.common` package. The same import now allows the Reel export effect list to compile.
- Fixed `NexoStoryCreateDialog` by snapshotting `selectedMedia` to a local `Uri` before the enabled-state check, avoiding delegated-state smart-cast failure in Kotlin.
- Verification: `ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk ./gradlew testDebugUnitTest --stacktrace --console=plain` passed. `ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk ./gradlew assembleDebug --stacktrace --console=plain` passed.


## 7 December 2026 — Debug-only Crashlytics delivery verification

- Audited the Firebase Crashlytics path end to end: the app module applies Google Services and Crashlytics Gradle plugins, includes the Crashlytics SDK, uses `NexoApplication` from the manifest, and has a matching `com.nexo.community` Android client entry in `app/google-services.json` for Firebase project `nexo-community-e94ab`. No manifest/source opt-out for Crashlytics collection was found. Firebase auto-initialization is supplied by the Google Services/Firebase integration; no duplicate manual initialization was added.
- Added an explicit verification action to Settings → RealtimeKit diagnostics, visible only in debuggable builds. The action queues one fixed-message non-fatal exception; it does not deliberately crash, restart the app, turn on collection, or attach account/message content. The underlying method independently rejects non-debuggable builds.
- Added temporary Crashlytics custom keys for report type, build type and app version, then clears those process-wide keys immediately after recording the test event so later real crashes are not tagged as verification reports. If the SDK call fails, the code writes a local safe marker without recursively reporting the SDK failure to Crashlytics.
- The UI wording distinguishes “queued” from “uploaded”: Crashlytics sends recorded non-fatal exceptions on a subsequent app launch. A local success result is not treated as proof of server receipt.
- Added `NexoCrashlyticsVerificationTest.kt` to cover the debug-build allow/deny predicate, and `docs/CRASHLYTICS_VERIFICATION.md` with the in-app verification and dashboard confirmation procedure.
- Source commits: diagnostics method and debug-only guard `0222c8ae75008d05d0f2e920b85b44c14db8a9e2`; Settings diagnostics control `0622b8ffacaac75d8fc54bc65067dbf6280f4d40`; JVM test `a6716c3eaed78f5a7732e212f11a5d5c4c1749a6`; temporary custom-key cleanup and non-recursive failure marker `144b89bcb748bf373e4347f07081af773c76393b`; verification guide `914c1f975d164284667d325440649c20e8ae7c97`.
- Firebase Analytics was not added. The current task was to validate Crashlytics delivery without silently broadening analytics/data collection; Analytics enablement remains a separate product/privacy decision.
- GitHub Actions Build #1637 / run `47763416157` for source `144b89bcb748bf373e4347f07081af773c76393b` was marked failed, but its only job returned `steps=null`, no log URL, and the log download returned `BlobNotFound`. The run began and ended within three seconds; no Gradle task or Kotlin compiler output exists, so this is not evidence of an application compile failure.
- The owner-reported Codespaces command `./gradlew :app:testDebugUnitTest :app:assembleDebug` passed on 7 December for the prior video-thumbnail source state (before this Crashlytics verification batch). **The Crashlytics changes and new JVM test remain unverified by Gradle** until that command is rerun on current `main`. No physical-device or Firebase Console receipt has been confirmed yet.

### 7 December 2026 — Privacy-safe Crashlytics context for video failures

- Added a strict screen-label extractor that accepts only static screen_visible labels and updates the Crashlytics custom key nexo_current_screen. It rejects other event types, dynamic route values, IDs, paths and URL-like strings.
- Added safe video diagnostic metadata containing only a normalized operation phase, URI scheme and exception type. Thumbnail extraction failures emit a deduplicated Crashlytics breadcrumb (up to 32 unique keys per process); they do not create a non-fatal issue for each failed media tile.
- Added Crashlytics non-fatal reporting for Media3 player initialization, preparation, release and playback failures. Playback issue details are limited to Media3 error code/name and cause class; the source URL, query string, signed token, media path, user/account data and message content are not recorded.
- Converted ExoPlayer construction failure into a visible retry state. Preparation failures now show an in-player error/retry action, and release is guarded so a cleanup exception is recorded instead of escaping disposal.
- Added four JVM tests: two for static Crashlytics screen-key extraction/rejection and two asserting video diagnostics never include a private URL/token and normalize untrusted tags. Expanded docs/CRASHLYTICS_VERIFICATION.md and docs/VIDEO_PLAYBACK_ACCEPTANCE.md.
- Source commits: diagnostic/player/tests/docs 1a817a0a7d4c920b00196590c50087d3ca07763c; screen matcher correction 7d7ced386553d4be2264786618ea2a2fc573db30.
- Verification pending: static source read-back confirms the matcher now accepts whitespace/separator-delimited static labels. GitHub Actions Build #1639 / run 47766019303 failed in three seconds with steps=null and an unavailable log archive (BlobNotFound), so no build step ran. The latest owner-reported successful Codespaces build predates this Crashlytics/video diagnostics batch. Rerun ./gradlew :app:testDebugUnitTest :app:assembleDebug on current main; no physical-device or Firebase Console receipt is claimed.

## 7 December 2026 — live Supabase schema and migration reconciliation refresh

- Read-only inspection of `post_attachments`, `stories` and `posts` confirms no persistent video-thumbnail metadata field or relation is present. A public thumbnail-named table was not found. The existing `nexo-post-media` and `nexo-story-media` buckets are private, and no separate media-thumbnail bucket was found in the bucket audit.
- Compared the live Supabase migration ledger with the recursive Git migration tree: 112 live rows versus 113 checked-in SQL files. By canonical source name, 111 live rows map to tracked files; 35 match exact version/name and 76 have version drift. One live-only `nexo_call_lifecycle_reliability` record has no source file. Tracked `20261201120000_posts_foundation.sql` has no ledger row. `20261207090000_nexo_friend_request_group_invitation_push.sql` is not yet applied.
- No DDL, migration repair, Storage bucket, policy, row or object was changed. Schema-dependent persistent thumbnail generation and other new schema features remain gated until the missing source/history is reconciled and the pending forward migration is tested in a non-production project.
- Rebuilt `docs/MIGRATION_RECONCILIATION.csv` from the current live ledger and Git tree. The matrix preserves live versions/names and labels name-mapped timestamp differences as version drift; it does not claim the SQL content hashes are identical.
- No Android build/device test was performed as part of this database audit.

## 7 December 2026 — Profile album selection stale-media fix

- Identified a stale-content path in `NexoProfileAlbumsScreen`: changing `selectedAlbumId` started the next items request without clearing `albumItems`, so the previously selected album's private photos could remain rendered beneath the new album title while the next signed-media list was loading or after it failed.
- Added default-preserving injectable album/item loaders for deterministic Compose coverage. On an album selection change, clear prior items and the previous album's read error immediately in the click handler and again at the start of the selected-album load. The selected album's own retry retains the same selection and only replaces the items after a successful result. Back navigation clears the old album data.
- Added `switchingAlbumsClearsPreviousPrivatePhotosBeforeLoadingNewAlbum`: load Album one, open Album two with its item fetch suspended, verify zero items/loading and absence of the prior photo, return an error and verify no stale media or false empty state, then retry and verify Album two's photo appears.
- Source/test commit: `de7b5efa73d633cd9010b5696a76c272b3ebebfd`.
- **Verification pending:** Android Actions Build #1644 / run `47774563362` for this commit failed before any build step was created (`steps=null`). No Gradle/compiler/Compose output is available. The owner-reported Codespaces success predates this change; rerun `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No device or private-media acceptance is claimed.

## 7 December 2026 — Independent Groups and Invitations loading/retry

- Replaced the all-or-nothing Groups screen refresh with independent `loadGroupsNow` and `loadInvitationsNow` reads. Each section now owns its loading flag, read error, retry callback and empty-state eligibility in compact and two-pane layouts.
- A failed groups read leaves successful invitations usable; a failed invitations read leaves the groups list usable. Existing rows remain visible with an inline retryable error if a refresh fails after data has already loaded. A failed empty first load never renders a misleading `No groups` or `No pending invitations` state.
- Moved create/leave/accept/decline failures to a separate inline action-error state so mutation failures no longer replace both read sections. Cancellation is still rethrown from the two independent read coroutines and all existing mutation handlers.
- Added injectable default-preserving load functions and two Compose regressions covering groups-success/invitations-failure and invitations-success/groups-failure, including each section's retry recovery.
- Source/test commit: `ce09229fbe2ec36a8c64682a2cc9b98cb80f9233`; test selector correction `cb67a15a8d3fd4588d760e1970eae8d0a6c4230e`; action-error reset wiring `b96746d01adad3bea3a1d0262f6fc6035ca90a2a`.
- **Verification pending:** Build #1647 / run `47775093617` for the current source failed before any workflow step was created (`steps=null`). No Gradle or Compose output is available. The last owner-reported successful Codespaces build predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No device acceptance is claimed.

## 7 December 2026 — Group creation dialog error recovery

- Added an injectable default-preserving group-create action so the form's request-failure path can be tested without a live backend.
- Group creation failures now appear inside the still-open Create a group dialog as shared polite live-region inline errors instead of being stored only in the parent screen behind the modal. The user's title and description remain in the fields; editing either clears the external request error, and the Create group action stays available for a deliberate retry.
- Renamed the dialog's primary action from Create to Create group to give it a specific, unambiguous accessible label.
- Added `groupCreationFailureIsShownInsideDialogAndCanBeRetried`: the first create request fails, the error remains visible with the dialog open, and the second submission succeeds and closes the dialog.
- Source/test commit: `684e8e81e728b5f37e4f6cc83d890e5dab634c71`.
- **Verification pending:** Build #1648 / run `47775423126` failed before any workflow step was created (`steps=null`). No Gradle/compiler/Compose output is available. The latest owner-reported Codespaces success predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No live group creation or device acceptance is claimed.

## 7 December 2026 — Channel creation dialog error recovery

- Added default-preserving injectable channel discovery and creation actions to `ChannelsScreen` for deterministic UI tests. Production defaults remain `ChannelRepository.discover` and `ChannelRepository.create`.
- Routed channel creation failures into `createError` inside the open Create a public channel dialog, rendered through `NexoInlineError` so assistive technologies receive the polite live-region announcement. The parent discovery/leave/follow error state is not used for the modal request failure.
- Preserved the channel name and description after a failed create. Editing either field clears the stale request error, and Create channel remains available for retry. Successful retry closes the dialog, refreshes discovery and opens the created channel with its trimmed title.
- Added `channelCreationFailureIsShownInsideDialogAndCanBeRetried`, which verifies the first request error appears inside the still-open dialog and the second submission routes to the new channel.
- Source/test commit: `e41a75d76b027d1c54d3851dd8c7a4d565f2eb99`.
- **Verification pending:** Build #1649 / run `47775639464` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. The latest owner-reported successful Codespaces build predates this work; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No live channel creation or device acceptance is claimed.

## 7 December 2026 — Media and album error announcement consistency

- Replaced plain error Text in the Home feed's Share to your story dialog with `NexoInlineError`, keeping the story caption/audience and retry behavior unchanged.
- Replaced plain error Text in `NexoStoryCreateDialog` and the Reel creator dialog with `NexoInlineError`; a failed publish remains in the open dialog, and the selected source media/edit state remains available for retry.
- Replaced profile-album mutation/upload/action error labels on the gallery and inside the create/edit album dialog with `NexoInlineError`; existing load retries and the separate mutation/data states are unchanged.
- Added `storyPublishFailureIsAnnouncedAndCanBeRetriedWithoutLosingDraft`: first Story submit fails, the message is visible and exposes `LiveRegionMode.Polite`, the caption remains present, and the second submit succeeds and dismisses the dialog.
- Source/test/docs commits: error-label consistency `c93740293b6dafbea436480711885fa4afe1d88c`; duplicate import cleanup `4c1394446672229c49a6bf91ec336e4801d5afe2`.
- **Verification pending:** Build #1651 / run `47776061144` failed before any workflow step was created (`steps=null`). No Gradle/compiler/Compose output is available. The latest owner-reported successful Codespaces build predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No live media publish or device TalkBack acceptance is claimed.

## 7 December 2026 — Home feed dialog error announcement consistency

- Updated the Home feed's Share to your feed (repost), Share post to conversation, Edit post and Comments dialogs to use `NexoInlineError` for their existing request/read errors. Comment initial-load, older-page, edit, add/refresh and delete errors continue to use the existing `commentsError` recovery behavior, but now receive the common polite live-region announcement.
- Existing repost/share/edit/comment callbacks, retry/same-cursor behavior, dialog visibility, audience settings and mutation guards were left unchanged. No repository or backend contract changed.
- Source commit: `d4008c055c09bdb03614653f7270eea0e85019aa`.
- **Verification pending:** Build #1652 / run `47776229953` failed before the build job created any steps (`steps=null`). No Gradle/compiler/test output is available. The latest owner-reported successful Codespaces build predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No device TalkBack acceptance is claimed.

## 7 December 2026 — Settings, security and shared action-error announcements

- Updated Settings logout failure, quiet-hours save, app-update check and announcement publication errors to `NexoInlineError`; success messages remain unchanged. The logout error stays in its existing dismissible dialog.
- Updated Messaging Privacy audience and read-receipt load/save errors to polite live-region announcements without changing RPC calls, selection rollback, loading state or privacy defaults.
- Updated MFA factor enrollment, challenge and registered-device/security refresh errors to the shared error component. Authentication, AAL2 gates, factor removal and session management behavior are unchanged.
- Source commit: `e02990b3b4d3d64d3d5be04a84133b8a23253d63`.

## 7 December 2026 — Home feed, QR and profile action-error announcements

- Updated Home feed/story refresh and post/feed action errors, Contact QR mutation errors, profile timeline mutations and Featured actions outside the manager dialog to `NexoInlineError`.
- These changes affect announcement semantics only; existing retry targets, authorization, privacy filters, mutation callbacks and success states remain unchanged.
- Source commit: `d86244bd8d0776ed9678ba826c6df3ed188eccdd`.
- **Verification pending:** Build #1654 / run `47776651717` failed before any workflow step was created (`steps=null`). No Gradle/compiler/test output is available. No new test method was added in this source-only accessibility batch. The last owner-reported successful Codespaces build predates this work; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No physical-device TalkBack acceptance is claimed.

## 7 December 2026 — Remaining shared action-error announcement pass

- Updated Group Management action errors and Channel Publisher promote/remove errors to `NexoInlineError` inside their existing dialogs.
- Updated Edit Profile save/upload errors and Notifications mark/read/delete action failures to `NexoInlineError`; notification errors remain inside the existing surface card.
- Earlier same-session commits converted Settings logout/quiet-hours/update/announcement failures; Messaging Privacy audience/read-receipt errors; MFA factor/challenge/device errors; Discover member-action errors; Home feed/story/media errors; Contact QR action errors; and profile timeline/Featured errors. These edits only standardize announcement semantics; the underlying callbacks, authorization, retries and success states remain unchanged.
- Source commits: Settings/Messaging Privacy/MFA `e02990b3b4d3d64d3d5be04a84133b8a23253d63`; feed/story/profile/QR `d86244bd8d0776ed9678ba826c6df3ed188eccdd`; Discover `a6b014724b41144dcd6ec3a8f8b8b175db656de7`; Group/Channel/Profile/Notifications `aaf182ae87f506a03708d69114ac42e4e65093c`.
- **Verification pending:** Build #1656 / run `47776956089` failed before any workflow step was created (`steps=null`). No Gradle/compiler/test output is available. No tests were added in this source-only pass; existing test inventory remains at least 119 methods (delta-based). The last owner-reported successful Codespaces build predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No physical-device TalkBack acceptance is claimed.

## 7 December 2026 — Shared inline-error presentation and profile/chat announcements

- Extended `NexoInlineError` with optional `color` and `textAlign` parameters (defaults preserve existing call sites), while retaining `LiveRegionMode.Polite` and the existing body-small type scale.
- Updated the signed-in owner's initial profile-load error card to use the shared error semantics while preserving its `onErrorContainer` colour, centered alignment, error-container surface and existing Try again button.
- Updated Chat's "No app is available to open this image" state to use the shared live-region error.
- Added a Compose regression proving a custom-surface colour/alignment NexoInlineError remains visible and exposes the polite live-region semantic.
- Source/test commit: `49b1d16e50ea37b30715f99a1cff9d704a507664`.

### Test source maintenance
- Removed three duplicate imports from `NexoDesignSystemUiTest.kt` in `a1c8a06dedcb985aaebb392f56d238676e91311c`. No test logic changed.
- Test-source inventory is at least 120 methods across 15 classes (39 Compose, 81 JVM) by known delta from the previous 103-method baseline; this is not a fresh per-file recount.
- **Verification pending:** Build #1658 / run `47777327810` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. The last owner-reported successful Codespaces build predates these changes; run `./gradlew :app:testDebugUnitTest :app:assembleDebug` on current `main`. No device, TalkBack or Firebase Console receipt is claimed.

## 7 December 2026 — Settings navigation and shared keyboard focus order

- Renamed the reusable Settings navigation row to `NexoSettingsItem` and made it internal for shared UI testing. All Settings entries now expose one `Role.Button` action with `onClickLabel = "Open [title]"`; the trailing chevron is decorative so it does not create a duplicate spoken action.
- Added `sharedActionControlsFollowForwardAndReverseKeyboardFocusOrder` to `NexoDesignSystemUiTest`: it starts from a shared text action, presses Tab to the Settings row, then Tab to the primary action, and Shift+Tab back to the Settings row. The same test asserts the Settings row role and click action label.
- The work follows the Android Compose focus-navigation testing guidance: Tab/Shift+Tab can be injected with Compose UI tests and focus state verified with `assertIsFocused()`. Reference: https://developer.android.com/develop/ui/compose/touch-input/focus/testing-focus.
- Source/test commit: `1bac2f777a6f7908eaf1013a60dd4fa8f4e18bcd`.
- **Verification pending:** Build #1659 / run `47777820232` failed before any build step was created (`steps=null`). No Gradle/compiler/Compose output is available. Test source is committed but has not executed. Physical keyboard, D-pad, TalkBack and real-device traversal remain unchecked; run the current-main JVM/Compose suite when Codespaces build execution is available.

## 7 December 2026 — AuthScreen selection and legal-link accessibility

- Added shared `NexoTextLink`, an underlined text link with a single `Role.Button` action and an explicit spoken action label. Signup Terms & Conditions and Privacy Policy links now use it.
- Added shared `NexoRadioOption`, with a single selectable `Role.RadioButton` parent and a non-clickable visual RadioButton child. AuthScreen email and mobile verification method rows now use it, preserving the selected `verificationMethod` state and the existing mobile-provider availability warning.
- Extracted `NexoCountryOption` for the country/calling-code list, exposing one `Role.Button` action with a `Select [country]` click label while preserving the same selected region and dialog-close behavior.
- Added three Compose regressions for TextLink button role/action label/callback, radio option role/selection callback, and country option button role/action label/callback. Source readback confirms no duplicate imports and no raw RadioButton child or direct `.clickable` remains in the main AuthScreen form after extraction (the country helper owns the single labelled clickable).
- Source/test commit: `7d737574fa3da9d3943e8168123a1fb23002f500`.
- **Verification pending:** Build #1660 / run `47778328119` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. The three tests are source-present but unexecuted. Physical-device screen-reader acceptance remains open.

## 7 December 2026 — Messenger inbox and call-history accessibility

- Added a named `Role.Button` action to each inbox conversation row: `Open conversation with [member]`. The existing open-conversation callback and unread/preview rendering remain unchanged.
- Converted message-request report reasons to one `selectable` parent with `Role.RadioButton`; the visual `RadioButton` child is non-clickable, preventing duplicate TalkBack actions. The report error now uses `NexoInlineError` so async submission failures are announced politely.
- Added a labelled `Role.Button` action to call-history rows: `Open conversation with [name]`; the callback continues opening the conversation and closing the history dialog.
- Added a Compose test for conversation row role/action label/callback and strengthened existing report/call-history tests to assert radio/button roles and click labels.
- Source/test commit: `56135c7c94486bd343c964cfe31eaee13a1b87b3`.
- **Verification pending:** Build #1661 / run `47778693987` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. The new test source has not executed, and no device TalkBack acceptance is claimed.

## 7 December 2026 — Profile accessibility regression recovery

- Restored the profile Photos/Videos gallery tile action semantics to the existing UI contract: image tiles announce `Open photo`, video tiles announce `Play video`, both expose `Role.Button`, and fallback poster descriptions distinguish unavailable photos from videos. This also restores alignment with `profileMediaTilesExposeLabeledButtonActionsForPhotosAndVideos`.
- Restored the member profile statistic helper as `internal fun NexoProfileCount`, used by the existing count-action Compose test. Interactive counts expose `Role.Button` and `Open [label] list`; non-interactive counts remain disabled and do not advertise an action.
- No new test methods were added; this fixes production source drift against existing tests. Both changed files were checked for duplicate imports.
- Source commits: profile gallery `deda4feb1f4e9bcf65aaa9ffb72580201dc50029`; member-profile counts `9245630d37b2b0fc2bacf0216d3e8ba8dd0f123d`.
- **Verification pending:** Build #1663 / run `47779075040` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. Existing tests are source-present but unexecuted; no device TalkBack acceptance is claimed.

## 7 December 2026 — Profile Privacy Settings accessibility

- Extracted `NexoPrivacyChoice` as an internal reusable/testable component and updated its seven production call sites without changing the underlying privacy values, RPCs or save behavior.
- Each privacy choice card exposes one `Role.Button` action with the label `Choose [setting title]`. Inside the dialog, every audience option is a single `selectable` parent with `Role.RadioButton`; its Material RadioButton child is non-clickable to avoid duplicate actions.
- Added `privacyChoiceCardAndOptionsExposeSingleAccessibleActions`, which verifies the card action label/role, the radio option role and selected-value callback.
- Source/test commit: `251e18d5431617fc5fad1c74e77cb7ca29a79e38`. Current profile UI test file contains 24 methods; current design-system UI test file contains 38 methods. The new regression increments the delta-based minimum inventory to at least 126 methods (45 Compose, 81 JVM).
- **Verification pending:** Build #1664 / run `47779526838` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. No live privacy settings or device TalkBack acceptance is claimed.

## 7 December 2026 — MFA challenge factor selection accessibility

- Replaced the MFA challenge screen's standalone clickable Material RadioButtons with the shared `NexoRadioOption` component. Each authenticator factor is now one selectable `Role.RadioButton` action with a non-clickable visual RadioButton child, eliminating duplicate actions and providing a consistent selection target.
- Factor selection is disabled while the verification request is busy. Selected factor state and the existing challenge/verify calls remain unchanged.
- Source commit: `d773f73c2b58a791ae588f186b8516c7d3818a74`. No new test method was added; the shared component's role/selection/callback is covered by the Compose design-system test.
- **Verification pending:** Build #1665 / run `47779904274` failed before the build job created any steps (`steps=null`). No Gradle/compiler/Compose output is available. The current shared-radio component tests are source-present but unexecuted; no device MFA/TalkBack acceptance is claimed.

## 7 December 2026 — Video thumbnail diagnostic privacy fix

- Owner-reported `bash ci/build-apk-codespaces.sh` ran against source `87f50712f92e1e662f92d90323085945957f380b`. `:app:compileDebugKotlin` and `:app:compileDebugUnitTestKotlin` succeeded. `:app:testDebugUnitTest` executed 199 JVM tests; 198 passed and `NexoVideoPlayerTest.videoFailureDiagnosticNormalizesDynamicMetadata` failed at line 118. The failing test expected `phase=frameextractsecret` and then asserted the output did not contain `secret`, so its two assertions were contradictory.
- Root cause was more important than the test contradiction: the diagnostic helper filtered punctuation from arbitrary phase/error strings but still copied their contents into diagnostics. A caller-controlled phase could therefore contain sensitive text even though the media URL itself was excluded.
- Fixed `buildNexoVideoDiagnosticDetail` with fixed allowlists: phases `retriever_create`/`frame_extract`; schemes `https`/`http`/`content`/`file`/`android.resource`; error categories `IOException`/`IllegalStateException`/`IllegalArgumentException`/`SecurityException`/`RuntimeException`. Unknown phases/schemes become `unknown`; unrecognized exception names become `OtherException`. The raw URI, path, query and arbitrary metadata are never copied.
- Updated the dynamic-metadata regression to expect safe fallback values and added `unrecognizedVideoDiagnosticExceptionTypeIsNotCopiedIntoDetail` to cover hostile/custom exception names.
- Source/test commit: `a2a756dd7ae88ff774de12a23a74f7c7ccf08e78`.
- **Verification pending:** GitHub Actions Build #1667 / run `47783402436` failed before the build job created any steps (`steps=null`). The Codespaces run above predates the fix; rerun `bash ci/build-apk-codespaces.sh` on current `main`. No APK has been produced by the reported run and no test is yet claimed to pass after the fix.

## 7 December 2026 — Deterministic keyboard focus test setup

- Updated `sharedActionControlsFollowForwardAndReverseKeyboardFocusOrder` to use `FocusRequester` and `LaunchedEffect` to establish the first control's input focus explicitly. Removed the preliminary pointer click, which should not be relied on to create keyboard focus on Android.
- The test continues to assert forward Tab traversal, reverse Shift+Tab traversal, the Settings row's Button role and its spoken action label. No additional test method was added.
- Source/test commit: `36af70bd6350aa25ad7772dd430555817f00e5dd`.
- **Verification pending:** Build #1668 / run `47783643765` failed before any build step was created (`steps=null`). The keyboard focus test remains source-present but unexecuted; the prior Codespaces run is for source `87f50712…` and stopped at one video-diagnostic privacy-test failure before APK assembly.

## 7 December 2026 — Chat sticker action and Story viewer error semantics

- Replaced the Chat composer smiley-only IconButton with internal `NexoStickerPickerAction`. Its merged semantics node is a Button labelled `Open sticker picker`; the existing smiley visual, enabled conditions and `showStickerPicker` callback remain unchanged.
- Converted Story viewer media-load failure text to `NexoInlineError`, preserving the existing retry button and media retry token while announcing the failure as a polite live-region update.
- Added `chatStickerPickerButtonExposesActionLabelAndCallback` to the shared Compose design-system UI tests. It verifies the button is visible, exposes `Role.Button`, and invokes the original callback.
- Static source audit of the remaining social/media/legal/editor screens found the inspected clickable and selectable controls carry action labels/roles; IconButton children inspected in Chat, Stories, image/video viewer, Friends, Messages, MainActivity, Groups, Notifications and Profile albums have descriptive content descriptions. The Chat sticker action was the identified exception and is now fixed.
- Source/test commit: `1d78a13b719b3d9f0380781a5fb4f348bd81bf65`.
- **Verification pending:** Build #1669 / run `47784112153` failed before any workflow step was created (`steps=null`). The prior Codespaces result is for pre-fix source `87f50712…`, where 198 of 199 JVM tests passed and the video diagnostic privacy test failed. The fix and new Compose test require a fresh Codespaces run; no APK or device TalkBack acceptance is claimed.


## 7 December 2026 — Phase 5 approval and Milestone 0 platform stabilization audit

**Owner gate:** Phase 4 was explicitly approved and Phase 5 was authorized on 7 December 2026. Work is restricted to Milestone 0 until its acceptance gate is met. No Milestone 1 feature implementation has started.

### Repository and build baseline

- Verified repository default branch `main` at documentation commit `3dd28103b0560f8fa61f33553092686452fcc18e`; its only changed file was `README.md`. The latest Android source implementation remains `1d78a13b719b3d9f0380781a5fb4f348bd81bf65`.
- Inspected GitHub Actions Build #1669 / run `47784112153` for source `1d78a13b719b3d9f0380781a5fb4f348bd81bf65`. The sole `build` job started at 08:50:35Z and completed at 08:50:36Z with failure, blank runner name, and an empty `steps` array. It did not reach checkout, Gradle, Deno, compilation or tests. Runs #1641–#1669 share this pre-step failure pattern. The connected GitHub integration does not expose Actions billing/quota administration, so the exact runner-allocation cause is unknown.
- The existing Codespaces report is not a current-main pass: it ran on pre-fix commit `87f50712f92e1e662f92d90323085945957f380b`, with 198/199 JVM tests passing and the video-diagnostic privacy test failing. The fix and regression are present in `a2a756dd7ae88ff774de12a23a74f7c7ccf08e78`; no rerun after that fix is evidenced.
- The execution container has Java 21 but no `ANDROID_HOME`, `ANDROID_SDK_ROOT`, Android SDK or Gradle installation. No local Gradle test/build was run. No interactive Codespaces terminal is available through the connected tools.

### Supabase live read-only audit

- Live migration ledger contains 112 rows. Repository contains 113 tracked migration SQL files. `docs/MIGRATION_RECONCILIATION.csv` records 35 exact version/name matches, 76 migrations mapped by canonical name with version drift, two tracked source files without live ledger rows, and one live-only ledger entry.
- The two source-only entries are `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`. The live-only entry is `nexo_call_lifecycle_reliability`; its source still needs restoration/explanation and definition comparison. A recursive `main` tree check and GitHub commit-history query for `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql` found no tracked file or prior path commit. Historical commits `5c40041010619cd968f72ef229360ead96980ae0` and `15ff89e9e27c4de7cee1e1d6280497bae4d689cd` document call-lifecycle behavior and atomic transitions, but contain README changes rather than the missing SQL migration. The migration remains unrecovered; do not reconstruct it from prose alone.
- The `posts`, `post_reactions` and `post_comments` tables and the base `nexo_posts_*` RPC family exist in the live catalog. Live tables also include later fields such as `post_comments.parent_comment_id` and `posts.shared_post_id`. This proves schema presence, not migration-ledger provenance or full definition equality. The base migration must not be replayed blindly.
- The friend-request-accepted, friend-request-created and group-invitation trigger functions and their triggers exist. The catalog contains both integer- and smallint-priority `nexo_notifications_record` overloads and `nexo_push_enqueue_to_active_devices`. Their exact bodies have not yet been compared against the pending source migration; do not assume the pending migration is fully deployed or apply it blindly.
- The public schema has 65 tables, all with RLS enabled. Forty-six have no RLS policies; none of those 46 has direct `anon` or `authenticated` table privileges. No direct `anon` table privileges were found across all 65 tables; 19 tables have direct `authenticated` privileges. The no-policy tables therefore remain default-deny for direct role access in this catalog check.
- Security advisors: 46 INFO findings for RLS-enabled tables without policies; 219 WARN findings for public `SECURITY DEFINER` functions executable by `authenticated`; and one WARN that leaked-password protection is disabled. The 219 function warnings are not individually adjudicated vulnerabilities: each RPC requires review of its grants, auth checks and search path before any revocation or conversion.
- Performance advisors: 44 unindexed foreign keys, 19 auth/RLS initialization-plan findings, 32 unused-index findings, and one duplicate-index finding (`message_reports.idx_message_reports_status` / `idx_nexo_message_reports_review`). No index was dropped or added; low-volume usage can make an index appear unused.
- Eight Supabase Edge Functions are currently listed as ACTIVE. No function was deployed or changed.

### Test foundation and safety

- `docs/TWO_ACCOUNT_ACCEPTANCE.md` is prepared but not executed. Its automated suite deliberately resets the two test accounts' friendship/follow/block/restriction state and removes the test messages it creates. No live two-account test was run because this connection exposes only the active project and does not establish a separate non-production project or dedicated disposable credentials.
- The optional social/messaging Deno suite is wired into the workflow through repository secrets, but secret presence/configuration cannot be inspected through the connected GitHub tools. The failed Actions jobs ran zero steps, so there is no CI evidence that these tests executed.
- No production DDL, migration application, migration-ledger edit, Storage policy, Auth configuration, Edge Function, Android source or workflow change was made. Documentation changes only.

### Milestone 0 status

- [x] Capture current repository head, latest Android source commit and Actions runner-start failure evidence.
- [x] Run Supabase database advisors and initial read-only RLS/table-grant/function-contract checks.
- [x] Update unmatched migration CSV notes with observed live catalog evidence.
- [ ] Fresh current-main JVM tests, Compose tests, Deno tests and debug/ABI APK assembly.
- [ ] Full tracked/live migration reconciliation, live-only call migration source recovery and reproducible replay proof.
- [ ] Definition-level comparison of the unmatched posts and friend/group notification migrations.
- [ ] Dedicated non-production project and disposable test accounts/secrets; execute and validate test cleanup.

**Milestone 0 remains IN PROGRESS.** No later milestone is started and no acceptance tests are marked complete without execution evidence.


## 7 December 2026 — Milestone 0 test safety and migration-definition follow-up

### Non-production test safety

- Reviewed both live Deno integration suites. The security suite enrolls/removes a TOTP factor and revokes a session; the two-account social suite resets friendship/follow/block/restriction state, changes/restores profile privacy and pinned posts, creates/deletes posts/stories/comments/messages, changes disappearing-message timers and withdraws test reports. A credentials-only enable check was insufficient to guarantee that these mutations could not target production.
- Added `supabase/tests/_shared/integration_test_safety.ts` and `supabase/tests/integration_test_safety_test.ts`. The shared guard requires the exact `NEXO_TEST_ALLOW_MUTATIONS=true` opt-in, a valid 20-character `NEXO_TEST_SUPABASE_PROJECT_REF`, HTTPS, a matching `<ref>.supabase.co` hostname, and no custom path, query, fragment or embedded URL credentials. It hard-rejects the connected live project ref `ruerfdxpbywfyqtgzopi`.
- Updated `security_integration_test.ts` and `social_messaging_integration_test.ts` to use the guard. The security suite no longer falls back to generic `SUPABASE_URL` / `SUPABASE_PUBLISHABLE_KEY` variables. Both suites now ignore themselves when the isolated target and explicit mutation opt-in are absent, and print a sanitized warning when partial configuration is present.
- Updated `.github/workflows/android-debug.yml` to pass the two safety secrets to both live suites and run the six pure guard tests before live integration tests. Updated `docs/TWO_ACCOUNT_ACCEPTANCE.md` with the safe secret configuration requirements.
- **Execution status:** Deno is not installed in the connected container, GitHub Actions has been failing before the first workflow step, and no Codespaces terminal is exposed here. These source tests and the new Deno step are not yet executed. The guard is source-present and workflow-wired, not test-verified.

### Notification push migration definition comparison

- Compared the pending source `20261207090000_nexo_friend_request_group_invitation_push.sql` with live `pg_get_functiondef`, trigger definitions and function ACLs.
- The live `nexo_notifications_on_friend_request()` only calls `nexo_notifications_record`; it does not call `nexo_push_enqueue_to_active_devices`, unlike the pending source migration.
- The live `nexo_notifications_on_group_invitation()` similarly records only the in-app notification and does not enqueue a device push.
- The live `nexo_notifications_on_friend_request_accepted()` enqueues a push but its JSON payload uses `sender_id`; the pending source migration expects `target_id` and `target_type` alongside the event fields.
- Therefore the pending migration is not fully represented by the live function definitions, even though all three trigger functions/triggers and the writer/enqueue helpers exist. Updated `docs/MIGRATION_RECONCILIATION.csv` and README to mark it as genuinely unapplied/incomplete. It remains pending; no remote SQL was applied.

### Call lifecycle migration evidence

- The active cron inventory includes `nexo-call-expiry-every-minute`, scheduled every minute with command `select public.nexo_calls_expire_stale_invitations();`.
- The current `nexo_calls_expire_stale_invitations()` definition matches the later tracked source `20261202054049_nexo_call_expiry_tracks_historical_join.sql`; that tracked file does not define the cron job. The cron schedule therefore remains an unexplained live object pending recovery of the live-only `nexo_call_lifecycle_reliability` source. No SQL file was fabricated from prose or current state.
- Later tracked call migrations define the participant-leave RPC, atomic `nexo_call_transition` RPC and provider-cleanup queue. The current Edge Function calls the atomic transition RPC. Existing trigger and cron objects are recorded as evidence only, not proof that the migration chain can be replayed.

### Expanded security-definer invariant review

- Catalog query counted 269 public `SECURITY DEFINER` functions: 219 executable by `authenticated`, zero executable by `anon`, zero with PUBLIC execute, and zero without an explicit `search_path` setting.
- Thirteen authenticated-executable functions do not reference `auth.uid()` directly. Their definitions delegate to membership, post-visibility, presence-visibility, profile-album-visibility or platform-admin helpers; the inspected helper bodies apply authenticated-user or active-admin checks. This is a review classification, not a blanket security sign-off for every RPC body.
- The Supabase advisor's 219 warning count is therefore an inventory for per-function authorization review, not evidence that all 219 are exploitable. No grants, functions or policies were changed.

### Updated Milestone 0 checklist

- [x] Add a fail-closed non-production project-ref and explicit mutation-approval gate to both live integration suites.
- [x] Add six pure Deno tests for the target-safety guard and wire them into CI.
- [x] Compare pending friend/group push migration definitions against the live trigger bodies and record the incomplete implementation.
- [ ] Execute the new Deno guard tests and all live suites on a working CI/Codespaces runner.
- [ ] Provision/verify the separate non-production test project and disposable test accounts/secrets.
- [ ] Reconcile full migration history, recover/baseline the call-lifecycle cron migration, and verify fresh local replay.
- [ ] Fresh current-main JVM/Compose tests and debug/ABI APK assembly.

**Milestone 0 remains IN PROGRESS.** No production DDL, Auth setting, Storage policy, Edge Function or APK publication was changed.


## 7 December 2026 — Explicit integration test account identity allowlists

- Extended the security integration test configuration with `NEXO_SECURITY_TEST_USER_ID`. The test verifies the first and second signed-in session both resolve to this exact user ID before enrolling a TOTP factor or revoking a session.
- Extended the two-account suite with `NEXO_SOCIAL_TEST_ACCOUNT_A_USER_ID` and `NEXO_SOCIAL_TEST_ACCOUNT_B_USER_ID`. Both signed-in account IDs are compared with the configured allowlist before `resetPair()` or any test mutations run.
- Updated `.github/workflows/android-debug.yml` to pass these three ID secrets. Missing IDs keep the live suites ignored; mismatches fail before mutation. Updated `docs/TWO_ACCOUNT_ACCEPTANCE.md` with the required account-ID secrets.
- The test target is now guarded by three independent conditions: dedicated non-production project URL/ref, explicit mutation opt-in, and exact signed-in user-ID allowlist. The connected live project ref is unconditionally refused.
- Latest CI attempt remains Build #1675 / run `47795997734` for the social-test allowlist source commit `7fae06907e9d41a48dfd5bbcdb84d0f17208ca49`. The build job returned an empty step list; a direct job-step query returned `[]`, and the #1673 job-log download returned `BlobNotFound`. No Deno/Gradle command ran. Builds #1670–#1675 all failed in the same pre-step phase.
- [x] Add exact expected user ID checks before test mutations.
- [x] Pass the expected user ID secrets through CI.
- [ ] Configure actual dedicated test project, exact user IDs and credentials; execute both live suites.
- [ ] Execute the pure guard tests on a functioning Deno runner.

**M0 remains IN PROGRESS.** No live Supabase data, account configuration, production schema, Auth settings or Storage policies were changed.


## 7 December 2026 — Exposed database views and Storage policy audit

- Queried `pg_class` for public views/materialized views; none were found, so there are no current public-schema view definitions bypassing table RLS to review.
- Queried Storage bucket configuration: seven media buckets are private (`nexo-comment-media`, `nexo-group-media`, `nexo-message-media`, `nexo-post-media`, `nexo-profile-album-media`, `nexo-profile-media`, `nexo-story-media`). `nexo-app-updates` is the only public bucket; it is limited to Android APK and JSON MIME types and is the existing in-app updater distribution path.
- `storage.objects` has RLS enabled. The catalog shows 27 Storage object policies, all scoped to `authenticated` and none to `anon`. A global `nexo_require_aal2_for_enrolled_users` policy applies across Storage operations for MFA-enrolled accounts. The `anon` database role has table-level privileges on `storage.objects`, but with RLS enabled and no `anon` policies, direct anonymous object-table access has no matching policy; public bucket retrieval remains intentionally available for the updater bucket.
- No Storage bucket, policy, grant, object, or public/private setting was changed. This is a catalog inventory, not a full object-by-object authorization test; signed-URL and two-account Storage acceptance remains pending.
- [x] Check public-schema views/materialized views.
- [x] Inventory Storage bucket visibility, object-table RLS and policy role targeting.
- [ ] Execute Storage policy boundary tests with dedicated non-production accounts.

**M0 remains IN PROGRESS.** Production schema, Storage and Auth configuration remain unchanged.


## 7 December 2026 — Edge Function source reconciliation and registration IP hardening

### Active deployment/source matrix

- Queried the live Supabase Edge Function registry and retrieved each active function's deployed source (eight active functions).
- Six functions currently match tracked `main` byte-for-byte: `nexo-call-session` (both files), `nexo-call-cleanup-worker`, `nexo-message-expiry-worker`, `nexo-stories-expiry-worker`, `nexo-realtimekit-webhook`, and `nexo-app-update-publisher`.
- `nexo-registration-check` v4 originally had no tracked source. Recovered the deployed file with `get_edge_function` and added it to `supabase/functions/nexo-registration-check/index.ts` (source restoration commit `66e49c49161cb6398bac0b8a886bf7c8e350d2b2`). The deployed original was byte-identical to that restored source.
- `nexo-push-worker` v9 differs from `main`. The live worker still constructs an FCM `notification` block with the older title/body fallback; `main` imports the shared `nexo_push_payload.ts` helper to send an allowlisted data-only message and generic direct/group-message text. The tracked implementation has five Deno tests and aligns with the Android `NexoFirebaseMessagingService` data-map reader. This is intentional source progress, not a reason to overwrite the safer tracked implementation with the old deployed source.
- No Edge Function was deployed or reconfigured. The deployed push worker remains stale until tests and isolated push/device acceptance pass.

### Registration availability endpoint and database contract

- The live `nexo-registration-check` endpoint has `verify_jwt=false`, as expected for pre-auth availability checks. It compares the public app API key (not user identity), validates email/mobile shape, hashes a request IP, then calls the service-role-only `nexo_check_registration_availability` RPC.
- The live RPC is `SECURITY DEFINER`, has `search_path TO ''`, and has EXECUTE only for `service_role`; `anon` and `authenticated` cannot invoke it directly. It enforces up to 12 checks per IP hash in a rolling one-minute window.
- The live `nexo_registration_check_limits` table has RLS enabled, no policies, no direct `anon`/ `authenticated` grants, and a primary key on `ip_hash`. No registration-specific cleanup cron job was found. The table held two rows at audit time, both more than seven days old. New IP hashes add rows and the function only resets a row when that same hash makes another request; stale rows otherwise accumulate.
- The live RPC/table have no matching registration-named migration in the live migration ledger and no matching SQL source was found by repository path/code search. The registration migration source must be recovered or baselined through the linked Supabase CLI workflow. Do not invent its historic version or apply a guessed DDL migration.
- The deployed v4 source chose the first `X-Forwarded-For` value before `CF-Connecting-IP`. That is an unsafe trust order when the initial XFF value can be supplied by the caller. Cloudflare's current HTTP header reference identifies `CF-Connecting-IP` as the origin-facing visitor address and documents that XFF may contain a chain of proxy values; Supabase's Edge Function logging documentation shows the CF header in hosted function request metadata. References: [Cloudflare HTTP headers](https://developers.cloudflare.com/fundamentals/reference/http-headers/) and [Supabase Edge Function logging](https://supabase.com/docs/guides/functions/logging).
- Added `supabase/functions/_shared/nexo_registration_client_ip.ts`, which uses only the single `cf-connecting-ip` value and returns null when it is missing, blank, comma-separated or contains whitespace. No fallback to XFF or X-Real-IP is accepted.
- Updated tracked `nexo-registration-check/index.ts` to use that helper and fail closed with HTTP 503 if the trusted header is unavailable. Added four Deno tests in `nexo_registration_client_ip_test.ts` for spoofed XFF precedence, missing CF header, malformed/multi-value header and IPv6 input.
- Added the Deno test step to `.github/workflows/android-debug.yml`. **Tests are not yet executed**, and the deployed v4 endpoint still has the old IP parsing until a reviewed deployment occurs.

### CI evidence

- Latest relevant Android workflow attempt: Build #1681 / run `47799325975`, triggered by source commit `8c39bee4830922c05e475ced562fa3d556ff5b3e`, concluded failure. The job-step API returned `steps=null` / an empty step list; no checkout, Deno or Gradle command ran. Subsequent Deno step wiring is present on `main`, but there is still no runner evidence.
- Connected container has no `deno`, `gradle` or `adb` executable and no `ANDROID_HOME` / `ANDROID_SDK_ROOT`. Current-main JVM/Compose tests and APK assembly remain unexecuted.
- New Deno test coverage in source: 6 integration-target guard cases, 5 push-payload cases and 4 registration-IP cases; the existing call-session security unit tests remain wired as well. No CI result is claimed.

### Milestone 0 checklist updates

- [x] Inventory all eight deployed Edge Functions and compare source against `main`.
- [x] Restore the deployed registration-check source to the repository.
- [x] Replace tracked registration rate-limit IP parsing with a CF-Connecting-IP-only helper and add four tests.
- [x] Wire registration IP tests into CI.
- [x] Identify and document stale deployed push-worker v9 versus the tracked data-only implementation.
- [ ] Run Deno tests on a functioning runner.
- [ ] Recover/reconcile registration RPC/table DDL through a linked Supabase CLI workspace.
- [ ] Add and test bounded cleanup for stale registration IP hashes through an ordered migration.
- [ ] Deploy and verify registration IP hardening.
- [ ] Deploy and verify the push data-only implementation after isolated push/device acceptance.

**Milestone 0 remains IN PROGRESS.** No Edge Function deployment, production DDL, migration-ledger edit, Storage change, Auth change or APK publication was performed.


## 7 December 2026 — Legacy post-feed RPC authorization review

### Live finding

- Retrieved the live definitions and execute ACLs for `nexo_posts_get_feed`, `nexo_posts_get_feed_cursor`, `nexo_posts_get_feed_recommended`, `nexo_posts_get_feed_favorites`, `nexo_posts_get_feed_scoped`, and their internal base functions.
- `nexo_posts_get_feed(integer,integer)` remains `SECURITY DEFINER` with `search_path TO ''`; EXECUTE is granted to `authenticated` (and service_role), not anon/PUBLIC.
- The legacy function's filter enforces only the individual post visibility field and owner identity. It does **not** call `nexo_posts_can_view_post`, check `user_blocks`, enforce the author's profile lock, or recursively validate a shared post's visibility. It returns post text and author identity fields.
- Direct table SELECT is denied to authenticated users for `posts`, `post_reactions` and `post_comments`, so the issue is specifically the exposed SECURITY DEFINER RPC.
- The current Home UI in `LiveFeedScreen` calls `PostsRepository.loadFeedCursor` → `nexo_posts_get_feed_cursor`. The cursor function calls `nexo_posts_can_view_post` and filters blocks. The recommended/favorites/scoped wrappers delegate to service-role-only base functions which also use the shared visibility helper and block checks. No current Android call site for the exact legacy `nexo_posts_get_feed` RPC was found by source search; the old RPC remains directly callable outside the shipped app code.
- The current legacy offset method in `PostsRepository.loadFeed` calls the recommended/favorites/scoped wrappers, not the exact `nexo_posts_get_feed` function. No source call site of `PostsRepository.loadFeed` was found by search.

### Regression test changes

- Added two guarded assertions to `supabase/tests/social_messaging_integration_test.ts`: while Account A's public profile is locked, Account B must not receive A's temporary public post through the legacy RPC; after A blocks B, the same post must not be returned by that legacy RPC.
- The assertions accept either a permission-denied response (if the RPC is eventually retired) or a successful response without the protected post.
- Updated `docs/TWO_ACCOUNT_ACCEPTANCE.md`, `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md`, `docs/MIGRATION_RECONCILIATION.csv` and README to record the issue and fix gate.
- **Execution status:** the assertions are source-only and unexecuted. Build #1682 / run `47800043146`, triggered by test commit `c70e8f276af7b2d68df54fbbab912f5cfc7add2a`, failed before any workflow step. The queried job (ID `146563438846`) returned `steps=null`; no Deno integration code ran.

### Required remediation after migration reconciliation

- Keep the old RPC signature/return columns for compatibility, but add `and public.nexo_posts_can_view_post(p.id)` to its candidate filter. The shared helper checks the active author, audience rules, bidirectional block, profile lock and shared-source visibility. Retain the current function's owner, volatility, empty search_path and exact execute ACL unless a separate compatibility review supports retiring the RPC.
- Add the fix as a forward CLI-generated migration after the tracked/live migration history has been reconciled and locally replayed. Do not rewrite the historical `posts_foundation` migration or execute a direct production SQL patch in the meantime.

### Milestone 0 status

- [x] Confirm legacy RPC SECURITY DEFINER mode and authenticated EXECUTE grant.
- [x] Confirm missing block/profile-lock/shared-post checks in the legacy RPC definition.
- [x] Confirm the current Home cursor and wrapped offset feed functions use the shared visibility helper.
- [x] Add two-account regression assertions for profile lock and block behavior.
- [ ] Execute the guarded integration tests on a dedicated non-production project.
- [ ] Add and replay an ordered forward migration that adds the shared visibility check while preserving the old RPC contract.
- [ ] Verify with Account A/Account B that locked-profile, blocked, shared-post and ordinary-public visibility all behave correctly.

**M0 remains IN PROGRESS.** No function grant, live RPC definition, production table, Storage policy or Auth setting was changed.


## 7 December 2026 — Scheduled worker and queue operational snapshot

**Window:** Rolling 24 hours ending at the live read-only query time on 7 December 2026. No queues were claimed or modified.

### Cron scheduler

All seven active cron jobs had successful run records during the inspected window:

| Job | Expected interval | Runs | Succeeded | Failed |
|---|---:|---:|---:|---:|
| `nexo-push-worker-every-minute` | 1 minute | 1,440 | 1,440 | 0 |
| `nexo-push-stale-recovery-every-five-minutes` | 5 minutes | 288 | 288 | 0 |
| `nexo-message-expiry-cleanup-every-five-minutes` | 5 minutes | 288 | 288 | 0 |
| `nexo-call-expiry-every-minute` | 1 minute | 1,440 | 1,440 | 0 |
| `nexo-call-provider-cleanup-every-minute` | 1 minute | 1,440 | 1,440 | 0 |
| `nexo-stories-expiry-every-five-minutes` | 5 minutes | 288 | 288 | 0 |
| `nexo-daily-birthday-notifications` | Daily | 1 | 1 | 0 |

### Queue state

- `push_notification_queue`: 35 rows are marked `delivered`; 27 are `cancelled`; no rows were returned in pending/processing/failed status groups. A server-side `delivered` marker means the worker recorded successful FCM API delivery acceptance, not that an Android device displayed or received the notification.
- `call_provider_cleanup_jobs`: 61 jobs are `completed`, each with at most one attempt; zero are pending/processing, zero are failed, and none reached the attempt limit.
- No queue row was read beyond aggregate state and no queue data was modified.

### Edge Function response summary

In the available Edge request log window, the worker endpoints responded HTTP 200: `nexo-push-worker` 1,434 requests, `nexo-call-cleanup-worker` 1,434, `nexo-message-expiry-worker` 282 and `nexo-stories-expiry-worker` 285. `nexo-call-session` had two HTTP 200 requests. The app-update publisher had eight HTTP 200 responses and one HTTP 400 response. These are endpoint response codes and timing data only; they do not replace queue-level or device-level acceptance tests.
- No `nexo-registration-check` or `nexo-realtimekit-webhook` requests appeared in the inspected 24-hour Edge log window. This means no request was observed in that time slice, not that the endpoints are unreachable or disabled.

### M0 conclusion

- The scheduled workers are currently running without recorded cron-job failures in the inspected 24-hour window.
- Push and provider-cleanup queues have no outstanding failures in the current aggregate snapshot.
- Live push delivery remains device-unverified. The deployed push worker is still v9 with the older FCM notification-block source, while tracked `main` contains the newer data-only implementation. Do not treat a clean cron record as proof that this source drift or notification-display acceptance is resolved.
- [x] Inspect active cron schedules and rolling 24-hour run results.
- [x] Inspect push and call-provider-cleanup aggregate queue state without touching queue rows.
- [x] Summarize recent Edge Function HTTP response counts.
- [ ] Verify push notification receipt/display on dedicated test Android devices after the live worker source is aligned.
- [ ] Run two-account call and missed-call device acceptance.

No production data, database objects, cron jobs, Edge Functions or user-device registrations were modified.


## 7 December 2026 — Local pure TypeScript contract harness

- The connected container has Node.js `v22.16.0` and TypeScript `5.8.3`, but no Deno, Gradle, Android SDK or adb.
- Built a temporary local harness for the pure helper cases mirrored from the checked-in tests. TypeScript strict compilation succeeded for the local modules, and Node executed 21 test cases through a minimal `Deno.test` registration shim:
  - 6 integration-test target safety cases.
  - 4 registration CF-Connecting-IP parsing/spoofed-forwarding-header cases.
  - 5 data-only FCM payload allowlist/privacy/TTL cases.
  - 6 call-session MFA and active-session gate cases.
- Result: **21/21 local pure contract cases passed**. These checks exercise the helper logic but are not the actual `deno test` runner. The local copies were assembled as an auxiliary harness; do not treat them as a substitute for compiling/running the exact repository modules in Deno CI.
- No Supabase client, credentials, live data, network calls, Android source, Gradle or device behavior were involved.
- [x] Strict local TypeScript compilation of the pure helper/test modules.
- [x] Execute 21 mirrored pure helper cases in the Node harness.
- [ ] Run the exact checked-in Deno tests with `deno test` on a functioning Actions/Codespaces runner.
- [ ] Run live non-production Supabase integration tests and verify cleanup.
- [ ] Run current-main JVM/Compose tests and debug/four-ABI APK build.

**Milestone 0 remains IN PROGRESS.** This is auxiliary local evidence only; no official Deno, Android build, live integration or device acceptance is claimed.


## 7 December 2026 — Public function grants and invoker-wrapper authorization review

### Current function-grant inventory

A fresh catalog query across all 277 public functions returned:

- 277 public functions total.
- 226 executable by `authenticated`: 219 SECURITY DEFINER functions and 7 SECURITY INVOKER functions.
- One public/anon-executable function: `nexo_set_updated_at()`, SECURITY INVOKER, returns `trigger`. Its four call sites are BEFORE UPDATE triggers on `account_settings`, `member_private`, `profile_privacy` and `profiles`; it only assigns `NEW.updated_at := now()`. No callable anonymous data API was found through this grant.
- Zero anon-executable SECURITY DEFINER functions.
- Zero public-executable SECURITY DEFINER functions.
- The only function available to anon is the same simple timestamp trigger function; PostgreSQL does not expose trigger-returning routines as ordinary PostgREST RPC endpoints.

### Authenticated SECURITY INVOKER functions

Reviewed the seven authenticated-executable invoker routines:

1. `nexo_messaging_get_my_conversation_memberships`: requires `auth.uid()`, active profile and bounded pagination; filters to the caller's own active membership rows.
2. `nexo_messaging_get_my_inbox_summaries`: requires `auth.uid()`, active profile and bounded pagination; filters to the caller's own active conversation memberships, and returns the most recent non-deleted/non-expired message metadata only for those conversations.
3. `nexo_messaging_mark_conversation_unread`: updates only the caller's active membership row and fails if no such membership exists.
4. `nexo_messaging_set_conversation_archived`: updates only the caller's active membership row and fails if no such membership exists.
5. `nexo_notifications_publish_system(integer)`: an invoker overload that delegates to the smallint SECURITY DEFINER overload. The target function requires `auth.uid()` and `nexo_notifications_can_publish_system()`, which performs the active platform-admin authorization check before publishing.
6. `nexo_posts_get_comments`: an invoker wrapper into `nexo_internal.nexo_posts_get_comments`. The internal SECURITY DEFINER function requires `auth.uid()` and calls `nexo_posts_can_view_post(p_post_id)` before selecting comment text.
7. `nexo_set_updated_at()`: trigger-only timestamp helper described above.

The `nexo_internal` schema has USAGE granted to `authenticated` and not `anon`; authenticated callers can therefore reach the internal comment helper directly, but that helper repeats the authentication and post-visibility checks. The function itself is not granted to anon. This was reviewed as a defense-in-depth path, not a general approval for every routine in that schema.

### Supabase advisor references

- Leaked-password protection disabled: [Supabase password strength and leaked-password protection](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection).
- 219 authenticated-executable SECURITY DEFINER warnings: [Database linter 0029](https://supabase.com/docs/guides/database/database-linter?lint=0029_authenticated_security_definer_function_executable). This lint warns about callable SECURITY DEFINER routines in exposed API schemas; it does not by itself prove the routines are vulnerable. The live function set needs per-function owner/auth/authorization review before changes.
- 19 auth/RLS initplan warnings: [Database linter 0003](https://supabase.com/docs/guides/database/database-linter?lint=0003_auth_rls_initplan), which recommends wrapping stable auth helper calls in a SELECT to avoid per-row repeated evaluation.
- One duplicate index warning: [Database linter 0009](https://supabase.com/docs/guides/database/database-linter?lint=0009_duplicate_index). The live index pair on `message_reports` was previously identified as `idx_message_reports_status` and `idx_nexo_message_reports_review`.

No permissions, schemas, functions, RLS policies or Auth settings were modified.


## 7 December 2026 — Crashlytics source wiring and privacy review

### Static configuration confirmed

- Root `build.gradle.kts` declares Google Services plugin `4.4.2` and Firebase Crashlytics Gradle plugin `3.0.8`; `app/build.gradle.kts` applies both.
- Firebase BoM `34.0.0`, Firebase Messaging and `firebase-crashlytics` dependencies are present.
- `app/google-services.json` declares Firebase project `nexo-community-e94ab`, project number `822099385043`, the Android package `com.nexo.community` and Firebase app ID `1:822099385043:android:ea8d34d4fa306aaae4d226`.
- The manifest does not set `firebase_crashlytics_collection_enabled=false`; `NexoApplication` and repository source search contain no call to `setCrashlyticsCollectionEnabled(false)`.
- `app/build.gradle.kts` has no custom buildTypes/R8 minification configuration. The current release configuration therefore does not establish an obfuscation mapping-file upload path; revisit if minification is turned on.
- The project already has a debug-only verification action, guarded by application debuggable flags and an independent method check. The report uses a fixed non-fatal `IllegalStateException`, no forced app crash and no user/account/message content.

### Raw exception privacy issue fixed

- Found a direct path in `ChatScreen.openCallUi` that passed the raw provider launch exception to `Log.e(..., error)` and `FirebaseCrashlytics.recordException(error)`, bypassing `NexoDiagnostics` sanitization.
- Replaced it with `CallDiagnostics.record("call_ui_launch_failed", "call_type=$type", error)`, which records sanitized metadata and wraps the throwable with a fixed exception-class label while preserving its stack trace. The logcat line now contains only call type and exception class, not the raw exception object/message.
- Source commit: `73ad5a61038ecc835f76e73f7699fbe534eb97c6`.
- Updated `docs/CRASHLYTICS_VERIFICATION.md` with the static wiring evidence and the new source fix.
- Direct Firebase dashboard delivery was not tested. The guide's debug verification control must queue the non-fatal event, the app must relaunch online, and the matching issue must be visible in Firebase project `nexo-community-e94ab`.
- Current-main unit/Compose tests and APK build remain unexecuted because Build #1683 / run `47801717899` failed before any workflow step (job ID `146569182126`, `steps=null`).

### M0 status

- [x] Verify Gradle plugin/dependency declarations and Google Services project/package match.
- [x] Verify no source/manifest setting disables Crashlytics collection.
- [x] Route the previously raw call-launch exception through the common privacy sanitizer.
- [ ] Run current-main JVM/Compose tests and build a new debug APK.
- [ ] Send the debug-only verification non-fatal, relaunch online and verify the matching Firebase dashboard issue.
- [ ] Revisit mapping-file upload if/when R8/minification is enabled.

**Status:** Firebase Crashlytics is configured at source level; end-to-end Firebase delivery remains unverified. No Firebase setting or service configuration was changed.


## 7 December 2026 — Crashlytics call-launch exception privacy regression test

- Extracted `buildNexoCallLaunchFailureDetail(callType, error)` into `CallDiagnostics.kt`. It permits only `audio`/`video` call-type labels (otherwise `unknown`) and a conservative exception class identifier; it never reads the exception message.
- Updated the `ChatScreen.openCallUi` catch block to pass the safe detail and original Throwable through `CallDiagnostics.record`, which sanitizes exception messages/causes before Crashlytics reporting while preserving stack context. Logcat receives only the safe detail, not the raw Throwable.
- Added `NexoCrashlyticsVerificationTest.callLaunchFailureDetailOmitsExceptionMessagesAndRequestData`. The test supplies a URL containing access-token/message-like text and asserts neither value appears in the resulting diagnostic detail; an unexpected call-type input must become `unknown`.
- Commits: helper `16604608f44831485835267f416c9bc3e1f14a81`; JVM test `37232279f567b15902e5cecc9ec431e11e642c99`; ChatScreen integration `89b5394e44fdaaba746ec628ef261f38b87dd607`.
- Updated `docs/CRASHLYTICS_VERIFICATION.md`. The static Firebase wiring is confirmed; actual report ingestion in the Firebase dashboard remains unverified.

**Verification:** The new Kotlin code and test are source-present only. The current Actions runner issue prevents Gradle compilation/test execution. The local Node/TypeScript helper harness does not compile or exercise Kotlin. No test pass is claimed.
- [x] Remove the raw provider call-launch Throwable from direct logcat/Crashlytics reporting.
- [x] Add a unit-testable allowlisted failure-detail formatter and a message-redaction regression test.
- [ ] Run the new JVM test and current-main Gradle suite.
- [ ] Confirm debug non-fatal report appears in the Firebase Crashlytics dashboard after app relaunch.

No Firebase project settings, Crashlytics collection settings, Edge Functions or production services were changed.


## 7 December 2026 — Milestone 0 current checkpoint after Crashlytics source fix

- Latest application-source commit is `89b5394e44fdaaba746ec628ef261f38b87dd607` (call-launch safe detail formatter integration). Associated helper and JVM test commits are `16604608f44831485835267f416c9bc3e1f14a81` and `37232279f567b15902e5cecc9ec431e11e642c99`.
- Latest repository HEAD after documentation-only updates: `b1ea0d320421516417a9d876a7b52c918ffdc0d5`.
- Latest Actions run: Build #1686 / `47802044825`, for source commit `89b5394e44fdaaba746ec628ef261f38b87dd607`. Its job ID `146570306460` was directly queried; `steps=[]`. The prior three runs #1683–#1685 were also directly queried and each had an empty step list. No test or build command ran.
- The call-launch exception is now sent only through `CallDiagnostics.record` and the tested-in-source `buildNexoCallLaunchFailureDetail` allowlist. A raw message containing URL/access-token/message-like text is used by the new JVM test to assert that the diagnostic output includes only call type and exception class. The JVM test has not executed.
- Crashlytics source configuration is present and the project/package match `nexo-community-e94ab` / `com.nexo.community`; the call-launch privacy bypass was fixed in source. Firebase Dashboard ingestion is still unverified and must remain unchecked until a current debug APK queues the report and a subsequent online launch produces the matching non-fatal issue.
- No source edits have been made after the above Crashlytics integration commit; subsequent current-main changes were documentation-only.

**M0 remains IN PROGRESS.** The next external execution dependencies remain: a working current-main Android build runner, a linked Supabase CLI workspace for migration reconciliation, and a separate disposable Supabase project/accounts for live Deno integration. No paid project/branch was created; no live Edge Function was deployed; no production DDL/Auth/Storage/grant change was applied.


## 7 December 2026 — Standalone Kotlin verification of call failure formatter

- Found standalone Kotlin compiler `kotlinc` in the connected container even though Gradle/Android SDK are unavailable.
- Compiled an isolated file containing the exact committed `buildNexoCallLaunchFailureDetail` function body with Kotlin/JVM.
- Ran four assertions: expected audio detail, secret/URL/message text absent, untrusted call-type rejected to `unknown`, and video + ordinary exception class behavior.
- Result: **Kotlin compile succeeded; 4/4 helper assertions passed.**
- This is a standalone pure-helper check from a temporary file, not `NexoCrashlyticsVerificationTest` under JUnit and not the app module/Compose/Gradle build. The exact source commits remain awaiting full runner verification.

No repository file or Android build configuration was modified by this local compiler check.


## 7 December 2026 — Local Kotlin execution of Crashlytics verification tests

- Kotlin/JVM compiler is available in the connected container. Used a temporary local harness containing the exact pure helper function bodies from current `CallDiagnostics.kt` and the current `NexoCrashlyticsVerificationTest.kt` test methods, with a minimal local JUnit assertion shim because JUnit/Gradle dependencies are not present.
- The first harness attempt had a transcription error in the copied screen-label regex and failed one assertion. Corrected the harness to match the committed source regex and reran; this was a harness-only correction, not an app-source change.
- Result: **Kotlin compilation succeeded and 5/5 methods passed**:
  - non-null Throwable is required for a non-fatal report,
  - call-launch diagnostic omits URL/access-token/message text and rejects untrusted call-type strings,
  - debug-only verification gate,
  - static screen-label extraction,
  - rejection of dynamic screen values and unrelated event types.
- This is a local Kotlin/JVM helper/test-harness run, not the Gradle/JUnit task in the app build. It does not compile Android/Compose code or prove Firebase SDK delivery. Keep current-main Gradle/Compose build and Firebase dashboard acceptance unchecked.


## 7 December 2026 — Manual APK workflow publication safety

- Reviewed `.github/workflows/android-debug.yml` after confirming that recent Actions jobs still fail before their first step. The existing `workflow_dispatch` trigger previously shared the push-to-`main` path and could publish a manually dispatched APK to the live in-app update manifest.
- Added a boolean `publish_update` input to manual runs, defaulting to `false`. Manual runs now execute the normal validation/build/APK preparation path but skip the Supabase update-publisher step unless the owner explicitly enables the input. Push-to-`main` publication behavior remains unchanged.
- Corrected the final result-reporting condition so a deliberately skipped manual publication is reported as a successful build-only run, while a failed publication on push runs (or explicitly publish-enabled manual runs) still fails the workflow.
- Workflow commits: `c3783a54587ad8db5c9cbba0bdfb21effc5644bc`, followed by the report-condition correction `615dcb9edd9146fcdd7a67929c4b532b4e0c03c4`. README documentation commit: `e669e42d3f635d6f43d14ee120dc9d9abd80fa74`.
- **Verification pending:** workflow-only changes are excluded by the workflow's own `paths-ignore`, so they did not trigger a new Actions run. No manual dispatch was started because the available session cannot confirm a runner is available and a successful run is required to prove the change. The workflow YAML and resulting conditions were read back from `main`; no APK was built or published by this work.


## 7 December 2026 — Video player diagnostic phase allowlist correction

- Reviewed the shared Media3 player source while preparing the video playback acceptance checklist. The player already recorded safe diagnostic events for construction, media preparation and release, but `buildNexoVideoDiagnosticDetail` only allowed thumbnail extraction phases. Consequently, all three player lifecycle events were incorrectly normalized to `phase=unknown`.
- Expanded the fixed phase allowlist to include `player_create`, `player_prepare` and `player_release`. Unknown/dynamic phase strings remain normalized to `unknown`; source URLs are still reduced to an allowlisted URI scheme; exception types remain fixed to a short allowlist. No URL host/path/query/token is included.
- Added `preservesAllowlistedPlayerLifecycleDiagnosticPhases` to `NexoVideoPlayerTest.kt`, checking all three phases and ensuring unknown source/exception metadata remains normalized.
- Source commit: `acfd93a2eb8ad3e23cf922af57693ef1f7f1dd29`. Regression test commit: `ef2b8a20d9713852ea47f2f5c0ae1dc2e3f438b9`. README update: `e99577cd07f7d17d688ca9f07f517c50eb4a74ae`.
- **Local verification:** compiled a temporary Kotlin/JVM harness containing the exact formatter implementation and ran five assertions covering all new phases, existing thumbnail phase, unknown phase rejection and metadata normalization. Result: **5/5 passed**.
- This is an isolated pure-helper check only. The app's actual Gradle/JUnit test task, Compose compilation, Media3 playback and physical-device first-frame rendering remain unverified pending the owner's Codespaces build and device acceptance.

No database, Storage, Auth, Edge Function, update manifest or APK was modified.


## 7 December 2026 — Gradle distribution and wrapper integrity checks

- Reviewed the current Codespaces setup path before the owner's planned next APK build. The repository already pinned Gradle 9.5.0, but the wrapper did not pin the distribution SHA-256; the standalone Gradle ZIP installed by `.devcontainer/setup-android.sh` was also extracted without verifying its checksum, and the Codespaces build script did not validate the checked-in Wrapper JAR before executing it.
- Added the official Gradle 9.5.0 binary ZIP SHA-256 `553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746` as `distributionSha256Sum` in `gradle/wrapper/gradle-wrapper.properties`.
- Added the same pinned checksum verification to the standalone Gradle installer in `.devcontainer/setup-android.sh`, and ensured `coreutils` (which provides `sha256sum`) is installed as a prerequisite.
- Added a pre-execution SHA-256 check for the official Gradle 9.5.0 Wrapper JAR in `ci/build-apk-codespaces.sh`; the builder now refuses to execute a missing or checksum-mismatched wrapper. Added `sha256sum` to its required command checks.
- Official checksum sources: [Gradle release checksums](https://gradle.org/release-checksums/) and [Gradle build-tool security guidance](https://docs.gradle.org/current/userguide/securing_build_tool.html). Relevant commits: `e5eb2fbcb70ffa992c8b64cd99fe39cd263840f7` (wrapper distribution pin), `099c623004a6deea0eea56baa1bf0e2e075c6f4b` (installer checksum), `fb27ca13d8e5e2e93b5b50bd8245812dd90aefa8` (Codespaces wrapper JAR verification), `d04b9bfdb6b3c1bcdea6ed8408537f2ae10c489a` (checksum utility prerequisite), and `0e62986fd7b075b6172ebdc9ba988667e1f9f2c1` (README).
- **Verification pending:** source files were read back from `main`, but this session has no Codespaces terminal. The next Codespaces run must prove that the repository's Wrapper JAR matches the pinned official checksum, the Gradle distribution passes checksum validation, JVM tests pass, and debug APK assembly succeeds. No APK or update manifest was published by this change.


## 7 December 2026 — Codespaces Gradle checksum-format correction and latest runner refresh

- Reviewed the recent Gradle supply-chain hardening commits already on `main`: official Gradle 9.5.0 distribution checksum pinning, Wrapper JAR checksum verification, and early dependency setup checks.
- Found a formatting typo in `.devcontainer/setup-android.sh`: the checksum `printf` format contained two backslashes before `n`, producing the literal characters `\\n` instead of a line terminator. That would make `sha256sum --check` reject an otherwise valid archive checksum.
- Corrected the format to one escaped newline and read the committed source back to verify the character sequence is backslash + `n`. Ran a local shell check with a temporary sample archive and the same `printf | sha256sum --check --status` pattern; exit status was 0.
- Fix commit: `52e5e5469b919dde66b934ba80a9817a3bb4251d`. README runner/checksum refresh: `952f9a4a5f44cb611fc5095ce50fa9afd418225c`.
- Refreshed Actions evidence: builds #1687 (run `47804667092`), #1688 (`47804692518`) and #1689 (`47804937749`) were directly queried. Their job step fields are all null/empty; #1689 has job ID `146580303394`. They still fail before checkout or any build step. No Gradle or Kotlin output is available from those runs.
- No Gradle distribution was downloaded, no APK was built, and no update manifest was published in this session. The local checksum test validates only the shell formatting, not the official archive checksum or Android build.


## 7 December 2026 — Bounded fallback for video poster extraction

- Reviewed the shared poster extraction path in `NexoVideoPlayer.kt` while preparing the owner's next Codespaces build and device acceptance. On API 27+, the loader previously relied exclusively on `getScaledFrameAtTime`; some vendor retrievers can return no frame or throw even when ordinary frame extraction is supported. API 26 already used full-frame extraction directly, without a source-dimension guard.
- Added a fallback to ordinary frame extraction when scaled extraction returns null or throws. To avoid unbounded allocations on high-resolution media, the fallback is attempted only when both metadata dimensions are known, positive and no greater than 1,920 px on the longest edge. Unknown or larger sources skip the memory-heavier fallback; video playback is unaffected.
- Added two JVM tests covering eligible landscape/portrait/small dimensions and rejection of 4K/8K, unknown, invalid and disabled limits. Updated `docs/VIDEO_PLAYBACK_ACCEPTANCE.md` to describe the fallback and retain all physical-device checks as pending.
- Source commit: `0985d0524b470fd852df31ec44e4b5a786505e6d`; test commit: `2416eeb524bccec82d01ac788e82b28d7da76494`; acceptance doc: `75bf61904df890b814fedeec69541f45e2cadd51`; README: `b82dbc43bb60355144a4181cff58c8e83147d2da`.
- **CI evidence:** Android Builds #1690 / run `47805299191` and #1691 / run `47805320340` both failed before any workflow step; direct job queries returned `steps=null`. Therefore the new JVM tests, Gradle compilation, Compose tests and APK assembly have not run. No APK or in-app update manifest was produced.
- **Device verification pending:** first-frame rendering, real vendor codec behavior, remote signed URLs, local Photo Picker URIs, decoder memory and playback lifecycle must still be checked on the owner's Codespaces-built APK and test devices. The fallback is source-level hardening, not a claim that the reported black-screen issue is fully resolved.


## 7 December 2026 — Bounded video poster fallback review

- Reviewed the newly added fallback for vendor/device implementations where getScaledFrameAtTime returns null or throws. The fallback first reads source dimensions and attempts full-frame extraction only when both dimensions are known, positive and no larger than 1,920 px; 4K/8K and unknown-dimension media skip this memory-heavier path. Playback remains independent of poster extraction.
- Added two JVM test methods for allowed 1080p/portrait/small sources and rejection of 4K/8K, missing/zero dimensions and invalid bounds. Test commit: 2416eeb524bccec82d01ac788e82b28d7da76494; source fallback commit: 0985d0524b470fd852df31ec44e4b5a786505e6d.
- Further review found the scaled-frame fallback used runCatching, which catches Throwable and could swallow coroutine cancellation or fatal VM errors. Replaced it with explicit exception handling that rethrows CancellationException, permits ordinary vendor Exception fallback, and does not catch fatal Error types. Fix commit: c6f803eb74d36cbd71c2663cf5ae552c8c126fc6.
- Local Kotlin/JVM harness compiled the exact pure eligibility helper and passed 9/9 checks. Together with the earlier video diagnostic formatter harness (5/5 checks), 14 isolated helper assertions pass. These are not Gradle/JUnit results; no Android source/Compose build or hardware decoder test ran.
- Updated README and docs/VIDEO_PLAYBACK_ACCEPTANCE.md to reflect 14 JVM test methods and the bounded fallback contract. README commit: fdecfa21fb0a16c0704d06bac13c8aa3750920ea; acceptance-doc commit: 836a33765d25c8571fb992d2b6611ea68dc1b2eb.

No schema, Storage, Auth, Edge Function, paid infrastructure or update-manifest change was made.


## 7 December 2026 — Preserve cancellation during scaled poster fallback

- Follow-up review identified that scaled-frame fallback must preserve coroutine cancellation. The final implementation explicitly rethrows `CancellationException`, catches ordinary `Exception` from vendor scaled-frame decoding to allow the bounded fallback, and does not swallow fatal VM errors through broad `runCatching`/Throwable handling.
- Source commit: `c6f803eb74d36cbd71c2663cf5ae552c8c126fc6`. README source/test status refresh: `fdecfa21fb0a16c0704d06bac13c8aa3750920ea`.
- Android Build #1692 / run `47805500775` was triggered by the source update. Its job (`146582278944`) completed as failure with `steps=null`; no runner was allocated and no Gradle/JVM/APK step executed. No APK or update manifest was produced.
- Current video poster test source contains 14 JVM test methods, including the two new bounded-fallback eligibility cases. Actual Gradle/JUnit execution and physical-device video verification remain pending the owner's Codespaces build.


## 7 December 2026 — Propagate synchronous video player failures to hosting screens

- Reviewed the shared `NexoVideoPlayer` and immersive `NexoMediaViewer` error lifecycle after the recent poster fallback work.
- Found a real stuck-loading path: if `ExoPlayer.Builder` returned no player, or `setMediaItem`/`prepare` threw synchronously, the player rendered its own local retry/error state but did not notify the parent viewer. The parent therefore continued drawing its full-screen loading placeholder over the player indefinitely.
- Changed the player error callback to a no-argument notification and invoke it for player-construction failure (through a keyed `LaunchedEffect`, avoiding state mutation during composition), synchronous preparation failure, and normal Media3 playback errors. Existing inline preview, immersive viewer and Reels hosts can now switch to their existing error/retry UI for all three failure paths.
- Source commit: `385fa0e8d9018216f707817fb654f8a150d63762`.
- **Verification pending:** source read-back, current-main Gradle/JUnit/Compose compilation, and physical-device tests are still required. No build or APK success is claimed. No database, Storage, Auth, Edge Function, update manifest, or production service was changed.


## 7 December 2026 — Migration inventory refresh and milestone sequencing instruction

- Re-read the current `main` README, execution log, video acceptance checklist and current live Supabase migration ledger before selecting the next Milestone 0 task.
- Recomputed the inventory directly from the current tracked `supabase/migrations` directory and live ledger: **113 tracked SQL files / 112 live ledger rows**. Normalized identity mapping remains **35 exact version/name matches, 76 mapped version/name drifts, two tracked files without a matching live ledger identity** (`20261201120000_posts_foundation` and `20261207090000_nexo_friend_request_group_invitation_push`), and **one live-only record** (`20261202052806_nexo_call_lifecycle_reliability`). The existing `docs/MIGRATION_RECONCILIATION.csv` already contains the detailed row-level mapping and issue notes; it was preserved rather than overwritten.
- The 76 identity mappings are not proof of SQL content equivalence or safe replay. No migration was applied, repaired, deleted, reordered or replayed; no production DDL, data, grants, Storage policies, Auth settings or Edge Function deployment changed.
- Recorded the owner's explicit conditional instruction: after Milestone 0 acceptance gates are genuinely complete, proceed directly into Milestone 1 without requesting another approval. Milestone 1 remains gated until Milestone 0 is accepted.
- Verification remains blocked: current-main Gradle/JVM/Compose/Deno tasks have not run because recent GitHub Actions jobs fail before runner steps and this session has no interactive Codespaces terminal. The last owner-reported Codespaces test is for an earlier source SHA, not current main. Dedicated non-production test-account setup and live two-account acceptance remain outstanding.
- The separate Master Development Report and original “Community Website Prompt Writing” conversation were not located as repository files in this pass; the current README, execution log and accessible recent project context were used. No missing historical details were inferred.


## 7 December 2026 — Live-only call-lifecycle migration forensic follow-up (read-only)

- Searched the repository's current code index and GitHub commit history for the live-only migration identity `20261202052806_nexo_call_lifecycle_reliability`; no matching tracked file or recoverable path history was returned.
- Queried the live public call-related function catalog and compared the normalized SQL function bodies against the later tracked migrations. The live definitions of `nexo_call_transition`, `nexo_call_participant_leave`, `nexo_call_queue_provider_cleanup` and `nexo_calls_expire_stale_invitations` are byte-for-byte identical after whitespace normalization to the current tracked sources in the atomic-transition, participant-leave-finalization, provider-cleanup-queue and stale-invitation migrations respectively.
- Read-only object inventory found the expected three public call tables (`call_sessions`, `call_participants`, `call_provider_cleanup_jobs`), the expected participant/session select policies plus the later MFA AAL2 policies, the provider-cleanup and missed-call triggers plus diagnostic audit triggers, and `call_participants` in `supabase_realtime`. The current tracked migrations account for the inspected later function/trigger/policy behavior.
- This is evidence that several important effects of the live-only migration were subsequently replaced or covered by tracked migrations, **not proof that every statement in the missing migration is superseded**. Do not mark the live-only record reconciled or repair/delete its ledger entry based only on this object sample. Full schema diff, local replay and CLI migration-list/repair review remain required.
- No SQL migration, function, table, trigger, policy, grant, Realtime publication or production data was changed. All queries were read-only.


## 7 December 2026 — RealtimeKit call-diagnostic privacy hardening

- Re-audited the call SDK error paths against the Crashlytics privacy contract. Found that the SDK initialization and meeting-join callbacks embedded raw `MeetingError.message` and `MeetingError.toString()` in both logcat and diagnostic/Crashlytics details. Generic call API, RealtimeKit UI construction and meeting-launch catches also wrote raw Throwable objects directly to logcat even though their NEXO diagnostic path separately used the sanitizer.
- Added `buildNexoCallSdkFailureDetail`, which emits only a fixed allowlisted stage (`initialization` or `room_join`) and the static marker `provider_error_details=omitted`; unexpected stage input maps to `unknown`. Updated SDK callbacks to use fixed log labels and fixed-message synthetic exceptions. Removed Throwable arguments from the affected direct call-path logcat writes; existing `CallDiagnostics.record` continues to retain safe exception type and stack information using the shared sanitizer.
- Added a JVM regression test covering both allowed stages and rejecting injected URL/token-like stage values. Updated `docs/CRASHLYTICS_VERIFICATION.md` and this README.
- Commits: helper `b52623296872bbc1e5b81a9a44f45d5ea17f5467`; call path `760b66035dace99643e74405e2fb7c265a8b3028`; test `82b876cfeed5f3a2559ea8735b49a7325bb23005`; verification doc `48c028cf62497fe56151999def511df8b9e197cd`; README `1fbb61b783a6c83cb741bba217c7509a7216a464`.
- **Verification pending:** source read-back confirms the direct RealtimeKit callback messages and call-path Throwable log arguments are gone, and the regression test is checked in. The real Gradle/JUnit suite, app build, Crashlytics dashboard delivery and device tests have not run; no successful build or delivery is claimed.
- No production database, Edge Function, Storage, Auth, Firebase configuration, Crashlytics collection setting, APK or update manifest was changed.


## 7 December 2026 — Redact RealtimeKit/network SDK log exports

- Extended the call diagnostics export sanitizer. Filtered SDK/network logcat lines previously redacted JWT-like values and selected credential assignments, but could still preserve complete HTTP/WebSocket URLs (including private room paths and query strings) and identity fields.
- Added `sanitizeNexoSdkLogLine` and applied it to every selected SDK/network log line before export. It removes complete HTTP/HTTPS/WS/WSS URLs; redacts JWT and bearer values, authorization/auth/access tokens, API keys, passwords/secrets, email/phone values, and user/member/conversation/call identifiers; normalizes line breaks and caps the output length at 500 characters.
- Added a regression case using a private room URL, token-bearing Authorization header, user ID and email. A local standalone Kotlin/JVM harness compiled the exact sanitizer logic and passed **7/7 assertions**. Combined with the call-stage allowlist harness, **13/13 isolated helper assertions** have passed. These are not the Gradle/JUnit suite.
- Commits: sanitizer `de9a39f503b9fd79284fa7e7da5c6bbddc0d647b`, regex correction `aac6ad78c24a0094312f0ea2a0111eff7fde6713`, regression test `1c22bf64fba2cac47ce14c9a1406dca0287b1e54`, Crashlytics documentation `3a9d152cf77d0af38aa684655e7e2922d0c1f7dc`, README `4b85563566f4385144ab21f75db030271ddd7ea4`.
- **Verification pending:** current-main Gradle/JUnit, Android compilation, dashboard delivery and device acceptance remain unverified. No CI build success or Crashlytics upload is claimed.
- No Firebase configuration/collection setting, production database, Edge Function, Storage, Auth, APK or update manifest was changed.


## 7 December 2026 — Shared diagnostics URL and private-identifier redaction

- Continued the Milestone 0 diagnostics privacy audit. The existing shared `NexoDiagnostics.record` sanitizer removed several credential and personal-value patterns, but did not reliably remove complete HTTP/HTTPS/WebSocket URLs or common private resource identifiers from arbitrary detail strings before local persistence and Crashlytics breadcrumbs.
- Added `sanitizeNexoDiagnosticDetail` as the single shared detail-sanitization path. It removes complete HTTP/HTTPS/WS/WSS URLs, redacts URL/URI/host/path values, Storage object paths, and room/participant/profile/post/group/device/conversation/call/user/member identifiers, while retaining the existing credential, personal-value and JWT redaction. `NexoDiagnostics.record` now delegates to this helper.
- Added a JVM regression test containing a signed-media URL and representative private resource identifiers. Source commits: initial helper `4ab11c5e7236494dfe22fdea7a3d5197795f5b3a`, raw-regex correction `20e0ca8992c07cde8592b4350cf6106e770f37e4`; test commit `81d7d56dccb12a92d7d26a9f341647ca494a9cd2`; Crashlytics verification doc `f97c5726f2f81d103f9b676da979237a84f6a47b`; README `5318ed6317795599198206aa10fb55452e9d4684`.
- A standalone Kotlin/JVM harness compiled the exact pure sanitizer logic and passed **10/10 assertions**. This is isolated helper verification only, not the actual Gradle/JUnit task, Android compilation, APK assembly or Firebase dashboard delivery.
- No production database, Storage, Auth, Edge Function, Firebase configuration, paid infrastructure, APK or in-app update manifest was changed. Current-main full build and device acceptance remain pending.


## 7 December 2026 — Android Actions runner-allocation check

- Queried the Build #1702 workflow run (`47870765428`) triggered by the shared diagnostics sanitizer regression test commit `81d7d56dccb12a92d7d26a9f341647ca494a9cd2`.
- The workflow concluded failure before a runner step was created: job `146809271087` returned `steps=null`. No Gradle task, JVM/JUnit test, Android compilation, APK assembly, artifact upload or update-manifest publication ran. This is an infrastructure/runner allocation failure, not a source test failure.
- Updated README and Crashlytics verification documentation. The Crashlytics verification test source now contains eight test methods; only the new pure sanitizer helper has been independently exercised in the local Kotlin harness (10/10 assertions). The full suite remains unexecuted.


## 7 December 2026 — Friend-request/group-invitation push migration trigger reconciliation (read-only live audit)

- Rechecked the pending `20261207090000_nexo_friend_request_group_invitation_push.sql` against the active NEXO database catalog. The earlier reconciliation note was inaccurate: live friend-request creation and group-invitation inbox triggers do not enqueue push themselves, but each table also has a separate enabled legacy push-only trigger (`nexo_push_friend_request_insert` and `nexo_push_group_invitation_insert`) that calls `nexo_push_enqueue_to_active_devices`.
- The live `push_notification_queue` has a unique partial index on `(recipient_id, device_id, notification_type, payload.event_id)`. PostgreSQL fires same-event triggers alphabetically; the `nexo_notifications_*` trigger names sort before `nexo_push_*`, so once the tracked source replaces the inbox trigger functions, the normalized payload enqueue occurs first and the legacy enqueue conflicts rather than creating a second row. This is useful evidence, but relying on ordering plus a uniqueness constraint leaves a redundant trigger path.
- Updated the tracked migration source to explicitly drop the two legacy push-only triggers after defining the unified inbox-trigger enqueue functions. This leaves one enqueue path for friend-request creation and group invitations, and the migration's existing acceptance trigger function adds the accepted-event enqueue. Source commit `0f97a1bd5bbafcecf359750a4f8d669d025a8f1d`.
- Corrected the migration reconciliation CSV and README: the live events are not missing push enqueue entirely; the issue is legacy payload/routing metadata plus an un-reconciled migration history. CSV commit `0bb06c5046f34fcb71c9ce088f0db13178ec14b3`; README commit `c9e19394a8dc4384bf9823438f666060777bbf02`.
- All Supabase queries in this audit were catalog/definition/index reads only. No row data was read or changed. No migration, trigger, function, queue, production data, Edge Function or service configuration was changed in the live project. The migration remains unrecorded in the live ledger and must not be applied until the full migration-history reconciliation, local replay and isolated push tests are complete.


- Additional read-only compatibility check: the live catalog contains both `nexo_notifications_record(..., integer, ...)` and `nexo_notifications_record(..., smallint, ...)` overloads; the integer wrapper delegates to the smallint implementation. The integer-priority signature used by the pending friend/group migration therefore exists in the current live schema. This catalog result does not prove all migration content is applied or reconcile its missing ledger row.


## 7 December 2026 — Follow-up CI runner check for social push migration source

- Build #1703 / run `47871270544`, triggered by migration source commit `0f97a1bd5bbafcecf359750a4f8d669d025a8f1d`, completed as failure before a workflow step was created. Job `146811083156` returned `steps=null`; no SQL, Deno, Gradle, JVM/JUnit, Android compilation or APK step ran.
- README now records Build #1703 as the latest observed runner-allocation failure. This provides no evidence of a SQL syntax or source regression; migration replay remains blocked on ledger reconciliation.


## 7 December 2026 — Posts foundation migration provenance and live-object reconciliation

- Queried Supabase's migration listing directly: the live ledger contains 112 rows and has no entry for `20261201120000_posts_foundation`; the tracked source remains unmatched. The later post-related migrations are present under drifted ledger versions, so the missing base row must not be treated as proof that the schema is absent or safe to replay.
- Read-only catalog comparison confirms `posts`, `post_reactions` and `post_comments` exist. All three have RLS enabled and no direct `anon` or `authenticated` SELECT/INSERT/UPDATE/DELETE privileges. The live schema has later extensions absent from the foundation file: `posts.shared_post_id`, `posts.status='draft'`, nested comment `parent_comment_id`, additional constraints and cursor/share indexes. The five foundation RPC signatures exist, with later helper-guarded changes to interaction/comment paths.
- Confirmed the shared `nexo_posts_can_view_post(uuid)` helper enforces active-author status, profile lock, bidirectional blocks, post audience and recursive shared-source visibility. The current `nexo_posts_get_feed_cursor` uses this helper. However, legacy `nexo_posts_get_feed(integer,integer)` remains `SECURITY DEFINER` and executable by `authenticated`; its live body still has only the original audience checks and does not invoke the helper. It can therefore bypass profile-lock, block, inactive-author and recursive shared-post checks when called directly. This is an existing confirmed RPC exposure, not a direct table-grant issue. The current Android Home uses the protected cursor RPC, but older clients may still call the legacy method.
- Expanded the `posts_foundation` row in `docs/MIGRATION_RECONCILIATION.csv` with these catalog facts. Commit `686344c728ca830c987a2b8a352705eefc98eb96`. Existing remediation plan remains: preserve the old RPC signature/return contract, add the shared helper predicate in a forward migration only after full migration-history reconciliation, then verify with the guarded two-account non-production suite. No live schema, grant, function, migration ledger or user data was changed.
- Read-only queries only; no non-production project is yet linked/approved for destructive integration-suite execution. Current-main Gradle/JUnit and device verification remain pending.


## 7 December 2026 — Live-only call lifecycle migration footprint review

- Queried the live migration ledger and call-related catalogs read-only. The unmatched ledger row is `20261202052806 / nexo_call_lifecycle_reliability`; it sits between the tracked incoming-call push migration and the tracked historical-join expiry migration in live order.
- Confirmed the live `call_sessions` and `call_participants` columns/constraints/indexes align with the tracked call foundation plus later lifecycle evolution. The separate `call_provider_cleanup_jobs` table, due index, queue trigger and service-role worker RPCs align with the tracked provider-cleanup migration.
- Compared the live lifecycle routines against the current tracked migration sources: `nexo_calls_expire_stale_invitations` matches `20261202054049_nexo_call_expiry_tracks_historical_join.sql`; `nexo_call_participant_leave` matches `20261202055708_nexo_call_participant_leave_finalize.sql`; `nexo_call_transition` matches the later `20261202062732_nexo_call_transition_preserve_historical_join.sql`; and `nexo_call_queue_provider_cleanup` matches `20261202064310_nexo_call_provider_cleanup_queue.sql`. This supports that later tracked migrations replace or extend key behaviors introduced around the unmatched ledger entry.
- This does **not** establish the complete historical footprint of `nexo_call_lifecycle_reliability`: its original SQL source, exact prior definitions, any additional DDL and any data/backfill effects remain unknown. Updated the CSV row to preserve that uncertainty rather than fabricate a no-op migration or mark the row reconciled. Commit `9abf70775cf8b9a665ae898790d052d795f49d2e`.
- No live migration, function, trigger, table, cron job, data or grants were changed. Migration-history reconciliation remains open.


- Additional read-only privilege check for the friend/group push migration: both legacy push-only trigger functions (`nexo_push_on_friend_request` and `nexo_push_on_group_invitation`) are SECURITY DEFINER, but EXECUTE is revoked from `authenticated`, `anon` and `PUBLIC`. Dropping their triggers in the forward migration therefore does not leave those helper functions directly callable through PostgREST by ordinary users. The unified notification trigger functions also have EXECUTE revoked from all three roles. Updated the migration reconciliation CSV; no grants or functions were changed in the live project. CSV commit `3138ac00c24005eeea7ae723641d6e1db543be55`.


## 7 December 2026 — Migration source-history provenance check

- Queried GitHub commit history for the exact tracked `20261201120000_posts_foundation.sql` path. It has one introducing commit, `a5b0127273f1788e76589a774f78f5454b913650` (2026-12-01); this confirms repository provenance but does not explain why the live ledger lacks the migration row.
- Queried GitHub commit history for the expected `20261202052806_nexo_call_lifecycle_reliability.sql` path. No commits exist for that path, confirming the original live-only migration source cannot be recovered from the current repository's path history. The prior catalog comparison remains partial evidence only; trusted deployment backups/CLI artifacts or a complete object-and-side-effect inventory are needed before baselining it.
- Reconfirmed current Android `PostsRepository.loadFeedCursor` calls `nexo_posts_get_feed_cursor`; the legacy `loadFeed` method remains but no current UI caller was found. This does not eliminate compatibility risk from older installed APKs or direct authenticated RPC callers.
- Updated `docs/MIGRATION_RECONCILIATION.csv` with exact Git history evidence. No production DB or repository migration SQL was applied or rewritten. No tests or builds were run in this read-only provenance check.

- Follow-up: expanded `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md` with the exact source-history commit and explicit distinction between no current repository caller, the still-present legacy method, direct RPC exposure and older-APK compatibility. Documentation commit `ceabbd52d9f3695bc5039eca8e7abcd0aa92bb14`; fetched the updated file afterward and confirmed the section is present.


## 7 December 2026 — Social push migration security-invariant coverage

- Extended `supabase/tests/security_invariants.sql` for the pending friend-request/group-invitation push migration. The post-migration invariant now requires both normalized inbox triggers to remain enabled, rejects any remaining legacy push-only triggers, requires the per-device event idempotency index, and verifies the legacy SECURITY DEFINER trigger helper functions are not executable by `anon` or `authenticated`.
- Strengthened the group-invitation function contract assertion to require the group-notification preference gate and normalized event ID/type/target payload fields. Commits: `7eccdc2940ff859d35b24aedfd77bfbedf117f11` and `f51d4a24267a48327b68540a4ff6437a9e99bd3f`.
- Fetched the resulting SQL test file and confirmed the new assertions are present. This is source inspection only: no SQL was executed against the production or non-production database, the migration remains unapplied, and no Deno/Gradle test is claimed as passed.


## 7 December 2026 — Live social push trigger baseline recheck

- Requeried the active database trigger catalog for `friend_requests` and `group_invitations`. Both normalized inbox triggers are enabled; both legacy push-only triggers are also still enabled in production, confirming the pending migration's exact drop targets and that the new post-migration SQL invariants will intentionally fail until that migration is applied in a reconciled test environment.
- Rechecked the live push queue indexes: `uq_nexo_push_event_device` enforces recipient/device/notification-type/event-ID idempotency; the pending migration's group-invitation payload uses the invitation row ID as `event_id`, with `event_type=group_invitation` and a conversation target. The integer-priority `nexo_notifications_record` wrapper is present and delegates to the smallint implementation.
- No trigger, function, index, queue row, migration ledger or production setting was changed. This is a read-only catalog recheck; SQL invariant execution remains pending in a disposable project after migration reconciliation.


## 7 December 2026 — CI runner recheck for social push SQL invariants

- Builds #1704 (`47873997188`, commit `7eccdc2940ff859d35b24aedfd77bfbedf117f11`) and #1705 (`47874041560`, commit `f51d4a24267a48327b68540a4ff6437a9e99bd3f`) both completed as failures before workflow steps. Job IDs `146820701053` and `146820851650` were queried; both returned empty step arrays.
- Neither run executed checkout, Deno, SQL, Gradle, JVM/JUnit, Android compilation, emulator tests or APK assembly. The new security-invariant source remains unexecuted; the failure provides no evidence about SQL correctness.
- Updated `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`. No CI rerun, paid runner change or production operation was initiated.

## 7 December 2026 — Registration rate-limit client-IP validation hardening

- Revisited the pending registration-check Edge Function hardening. The first helper version trusted the Cloudflare header but only rejected empty, whitespace and multi-value values; it could still hash malformed single-value strings and different textual IPv6 forms could create separate rate-limit buckets.
- Replaced that permissive handling with strict dotted-decimal IPv4 validation and IPv6 parsing/canonicalization, including IPv4-mapped IPv6. Hostnames, shorthand/octal-looking/out-of-range IPv4, zone identifiers, malformed IPv6, whitespace and comma-separated values are rejected. No fallback to X-Forwarded-For or X-Real-IP is permitted.
- Expanded the Deno test file to five test groups for trusted-header precedence, no fallback, missing/empty/multi-value rejection, malformed IPv4/hostnames and IPv6 canonicalization/rejection.
- Source commits: helper 9468f175dbaf48d5c07df7f16ffedb2bf178decd; final test file 59b9fcd02712b633e3614e8a8f58440de18e4f9f. Intermediate corrections were superseded on main; current helper blob 5f99a61ec7526b85f039c28bf285b32b00b358b4, test blob e5cb223a5cdfed6c845b26c3045cae6838169fea.
- A Node harness exercising the same pure validation algorithm passed 16/16 representative assertions. This is not the Deno test runner and does not establish Edge Function runtime behavior. The GitHub Actions workflow has not produced a run for the latest commits; Deno execution remains pending.
- Re-fetched deployed Edge Function source: registration-check is still active version 4 with verify_jwt=false and still contains the pre-hardening implementation; push-worker remains active version 9 with verify_jwt=true and still contains the legacy FCM notification block. The tracked data-only push payload implementation is not live. No Edge Function was deployed, no database migration was applied, and no production setting or queue data was changed.
- Next gate: run the actual Deno suite on a working runner, reconcile the missing registration database migration source, and use an isolated test project before any deployment or two-device push acceptance.

## 7 December 2026 — Build #1712 runner allocation recheck

- Build #1712 / run 47882300807 for the registration IP test source failed before workflow steps. Job 146849995089 returned steps=null.
- No Deno, Gradle/JUnit, Android compile, emulator or APK step executed. The Node helper-equivalent 16/16 assertions do not replace the pending Deno suite.
- Updated docs/ACTIONS_RUNNER_DIAGNOSTICS.md. No retry, runner purchase/configuration, deployment, migration or APK publication was initiated.

## 7 December 2026 — Registration IP helper commit reference correction

- Corrected the source provenance in docs/EDGE_FUNCTION_SOURCE_AUDIT.md: final helper commit is c52618e547ed8bb53efe6d62de07f5195bd502f8, final test commit is 59b9fcd02712b633e3614e8a8f58440de18e4f9f, current helper blob is b28f4f2b12d36ae472c365d81cea0854a65b022c and test blob is e5cb223a5cdfed6c845b26c3045cae6838169fea. Earlier helper commits are explicitly identified as superseded.


## 7 December 2026 — Milestone 0 continuation and live deployment recheck

- Re-read the current main README and revalidated the first open Milestone 0 gates. Current-main Codespaces JVM/Android build and Compose emulator verification remain pending; GitHub Actions Build #1712 / run 47882300807 (job 146849995089) failed before workflow steps were created, so no Deno, SQL, Gradle/JVM, Android compile, emulator or APK task ran.
- Re-read the tracked nexo-registration-check source and fetched the active deployed function. The live function remains version 4 and still trusts the first X-Forwarded-For value before CF-Connecting-IP; current main uses the shared strict IPv4/IPv6 validator and trusts only CF-Connecting-IP. The source has five Deno test groups; the 16/16 Node-equivalent harness is supplemental and does not replace Deno execution.
- Rechecked the live Supabase migration listing and active Edge Function inventory. The live-only 20261202052806 / nexo_call_lifecycle_reliability record remains present; the tracked posts foundation and friend/group push migration still require reconciliation. Active nexo-push-worker remains version 9, while its tracked data-only payload update is not deployed. No database migration, Edge Function deployment, Auth/Storage configuration or production data was changed.
- Updated the README's top-level Actions status to Build #1712 and corrected older roadmap/policy text so it consistently reflects the owner's 7 December authorization to proceed automatically from Milestone 0 to Milestone 1 after genuine M0 acceptance, while retaining approval gates for later milestones. README commit: 603b194842489a114c8f22835c60040d69635e67.
- Remaining M0 blockers: current-main Codespaces JVM/Compose/APK verification; working-runner Deno and SQL test execution; trusted recovery or complete footprint proof for the live-only call migration; reconciliation of posts_foundation and the 76 drifted versions; isolated test-account provisioning; registration RPC/table migration recovery; and deployment/device acceptance. No milestone completion is claimed.


## 8 December 2026 — Registration rate-limit retention audit

- Rechecked the live `nexo_check_registration_availability(text,text,text)` definition using read-only catalog SQL. It remains `SECURITY DEFINER` with an empty `search_path`; EXECUTE is denied to `anon` and `authenticated` and granted to `service_role`. It increments a per-IP-hash one-minute counter and enforces a limit of 12 checks per window.
- Rechecked `public.nexo_registration_check_limits`: columns are `ip_hash` (primary key), `window_started_at` (default `now()`), and `request_count` (default 0); RLS is enabled with no policies and no direct `anon`/`authenticated` table privileges. The only index is the primary key on `ip_hash`.
- Current row count is 2; both rows are older than seven days and both windows expired more than one minute ago. Oldest window: `2026-11-28 09:18:15.003261+00`; newest: `2026-11-28 10:40:36.876669+00`. No registration cleanup job was found in `cron.job`. The RPC does not remove expired hashes, so the table can grow with unique IPs.
- Updated `docs/EDGE_FUNCTION_SOURCE_AUDIT.md` with this exact live evidence (commit `f0496c59e259c3fe2dde846559394440aa944ae0`). No production rows were deleted, no cron job or migration was added, and no function was deployed. A bounded cleanup remains gated on trusted migration-history reconciliation and isolated testing.


## 8 December 2026 — Migration reconciliation inventory revalidation

- Re-read the current tracked `docs/MIGRATION_RECONCILIATION.csv` and independently compared its canonical migration names against the live Supabase migration listing.
- The CSV contains 113 tracked SQL-file rows plus one explicit live-only ledger row; the live ledger currently contains 112 records. Of the tracked files, 35 have exact version-and-name matches, 76 map by canonical migration name but have a version mismatch, and two tracked files have no live ledger row: `20261201120000_posts_foundation.sql` and the pending `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- The sole live-only ledger entry remains `20261202052806 / nexo_call_lifecycle_reliability`. This reconciles the inventory arithmetic (35 + 76 + 2 = 113 tracked files; 111 name-mapped files + one live-only record = 112 live records) without treating filename timestamps as authoritative migration history.
- The CSV already represents these categories correctly; no speculative version repair, migration insertion/deletion, baseline change or production mutation was made. Trusted CLI/backup provenance and a reproducible local replay remain required before any DDL.


## 8 December 2026 — Legacy feed forward-fix contract recheck

- Re-read the live catalog definitions for `nexo_posts_get_feed(integer,integer)` and `nexo_posts_can_view_post(uuid)`. Both are STABLE SECURITY DEFINER functions with an empty `search_path`; both remain executable by authenticated and service_role, but not anon or PUBLIC.
- The shared visibility helper returns a boolean and enforces active/non-deleted post and active author, profile-lock visibility, bidirectional blocks, public/friends/followers audience rules, and recursive visibility of a shared source post. Its authenticated EXECUTE grant is present, so the existing legacy feed can call it without changing its signature or return columns.
- The live legacy feed still filters by audience visibility but omits this helper. This confirms the previously documented compatibility-preserving forward-fix shape; it does not authorize applying it before migration-history reconciliation and non-production two-account verification.
- Read-only inspection only. No function definition, grant, production row or migration history was changed.


## 8 December 2026 — Migration filename/order drift audit

- Re-fetched the tracked migration reconciliation CSV and the live Supabase migration ledger, then compared the 111 tracked SQL files that map to live records by canonical migration name.
- Confirmed the inventory: 113 tracked SQL files; 112 live ledger records; 111 tracked migrations mapped by name; 35 exact version/name matches and 76 version mismatches; two tracked files without live ledger rows (`20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`); one live-only ledger record (`20261202052806 / nexo_call_lifecycle_reliability`).
- Found four duplicate local 14-digit version-prefix groups across the 113 files: `20261202100000` (two files), `20261202120000` (two), `20261202130000` (three) and `20261202140000` (two). There are 108 distinct prefixes for 113 files.
- Compared the tracked filename sequence (prefix, then filename as a deterministic tie-break) with the live ledger order for the 111 mapped files. Found 11 adjacent sequence descents and 203 pairwise relative-order disagreements. Examples include message-request foundation being tracked after the GIF-storage migration but having an earlier live version, call historical-join expiry being tracked after provider-cleanup queue but having an earlier live version, and the notification push-block guard being tracked after the public update bucket but having an earlier live version.
- This demonstrates that the mismatch cannot be treated as a single timestamp offset. The pairwise count is an order comparison metric, not a count of failed migrations or proof of a specific schema defect. Duplicate-prefix tie-breaking is analytical only and does not establish historical deployment order.
- Added `docs/MIGRATION_ORDER_RECONCILIATION.md` (commit `efcd545257180646a6b723584822da2ba8644dc5`) with the counts, exact duplicate groups, representative reversals and safe recovery requirements. README summary updated in the follow-up documentation commit.
- No migration file was renamed or rewritten; no migration ledger row, production object, user data, Edge Function or project setting was changed; no migration was applied. Recovery still requires trusted original CLI/deployment artifacts or backups, followed by ordered replay and security/integration testing in a disposable non-production project.


## 8 December 2026 — Migration ordering guidance and test-environment inventory

- Cross-checked the filename collisions and sequence reversals against current official Supabase guidance. Supabase states that migrations apply sequentially, migration files should have unique timestamps, timestamp conflicts are a migration-order problem, and later dependent migrations need later timestamps. Added the official reference to `docs/MIGRATION_ORDER_RECONCILIATION.md`. This corroborates the replay blocker but does not justify blindly renaming historical files or resetting production.
- Queried the connected Supabase account's project inventory and development-branch list. Only the `NEXO` project (`ruerfdxpbywfyqtgzopi`) is exposed, and it has zero development branches. This confirms that the connected tools currently expose no isolated non-production project/branch for destructive two-account or migration integration tests; it does not establish whether an unrelated external project exists.
- No project or branch was created, no paid capacity was enabled, and no production or migration state was changed.


## 8 December 2026 — Registration IP parser regression coverage expansion

- Expanded `supabase/functions/_shared/nexo_registration_client_ip_test.ts` from five to seven Deno test groups. Added cases for the all-zero IPv6 address, leading zero-run compression, deterministic leftmost tie-breaking between equal zero runs, embedded IPv4 tails, malformed IPv6 group counts, repeated compression markers, invalid embedded IPv4 octets and invalid hextets.
- A local Node 22 harness using a source-equivalent copy of the helper logic passed 19/19 vectors (7 valid and 12 invalid). This is supplemental algorithm-level evidence only; the actual Deno test suite and deployed Edge Function behavior remain unverified.
- Updated `docs/EDGE_FUNCTION_SOURCE_AUDIT.md` and README to reflect seven test groups and the latest harness result. Source commit: `0f433f89c760e135edb4f5b852534f4bf4a2a960`.
- No runtime function was deployed, no production setting or data changed, and no migration was applied.


## 8 December 2026 — Build #1713 runner allocation recheck

- Current registration IP regression-test commit `0f433f89c760e135edb4f5b852534f4bf4a2a960` triggered Build #1713 / run `47980094664`.
- The build job `147187022475` returned `steps=[]`. No checkout, Deno, SQL, Gradle/JVM, Android compilation, emulator or APK task ran.
- Updated `docs/ACTIONS_RUNNER_DIAGNOSTICS.md` and README with the precise failure evidence. This is another pre-step runner failure, not a test result or source-build diagnosis.
- No retry, paid runner configuration, production migration, function deployment or APK publication was initiated.


## 8 December 2026 — Supabase advisor and duplicate-index evidence refresh

- Refreshed the live Supabase security, performance and health advisors. Counts remain 46 RLS-enabled/no-policy tables, 219 authenticated-callable SECURITY DEFINER functions, one leaked-password-protection warning, 44 unindexed foreign keys, 19 RLS initplan findings, 32 unused indexes and one duplicate-index pair; health returned no findings. No critical-level advisor finding appeared in these responses.
- Read-only catalog comparison confirmed `message_reports.idx_message_reports_status` and `idx_nexo_message_reports_review` are identical non-unique B-tree indexes on `(status, created_at DESC)`. Neither is constraint-backed; each is 8 KB and both have zero recorded scans/reads/fetches in the current statistics snapshot.
- Zero scans are not sufficient evidence to drop an index under future workload. Documented a forward-only cleanup candidate to retain one index after migration-history reconciliation and query/workload review. No production index was dropped and no SQL migration was applied.
- Updated `docs/DATABASE_ACCESS_REVIEW.md`; commit: `aaa9cd462fe8d636e0a07197b951b1cef5105b11`.


## 8 December 2026 — Migration filename uniqueness guard

- Added `ci/check-migration-filenames.sh` to enforce the 14-digit timestamp/lowercase-snake-case filename format and reject all new duplicate migration prefixes. It preserves the four existing historical collision groups by exact filename membership; it fails if a member is removed/renamed or an extra file is added to any group.
- Added `ci/test-migration-filenames.sh` fixture cases for valid baseline acceptance, a new duplicate timestamp, malformed filename rejection and mutation of a historical collision group.
- Wired both scripts into `.github/workflows/android-debug.yml` after checkout and into `ci/build-apk-codespaces.sh` before Gradle/build setup.
- Validation: `bash -n` passed for both scripts; the fixture harness passed all four outcomes; a separate comparison of the tracked reconciliation CSV validated all 113 existing SQL filenames, found zero malformed names, 108 unique prefixes and only the four explicitly allowlisted collision groups. This does not yet constitute a run of the scripts against a checked-out full repository tree; that check will execute in the next successful workflow or Codespaces build.
- Source commits: checker `b1346b6a42225aab396df7ba85e5b2b6dd72d3f9`, fixture tests `096da61d667f1da3b36acef88a68a322a2691334`, workflow wiring `ed295768158260a86c5f4367ddb0c74a9e897c47`, Codespaces wiring `2e60f44a089fa759524bb82ca3de1abf9e65c6e6`. Follow-up documentation is recorded in this commit.
- The CI workflow's path filters intentionally ignore documentation and `ci/**`-only pushes, so this wiring change does not itself launch the Android build. It will run on manual dispatch or the next source-triggered workflow. The Codespaces builder will run the guard on the owner's next APK assembly.
- No historical migration was renamed, no database DDL/ledger row was changed, and no production migration was applied.


## 8 December 2026 — Migration filename guard allowlist mutation test

- Extended `ci/test-migration-filenames.sh` to verify that adding an extra file to one of the documented legacy duplicate-prefix groups is rejected, in addition to rejecting new duplicate timestamps, malformed filenames and removal of a historical group member.
- Re-ran `bash -n` for both guard scripts and the fixture harness; all checks passed, including the new extra-member case.
- Updated the migration-order report. Test commit: `30b4897ebbf9ada1d8e8a111052ab2d4b8d9a105`; report update: `e43018df0a8f7706d30770289145ec1ee7dfddc6`.
- The CI and Codespaces invocation points are unchanged; the full checked-out repository check still awaits the next working runner/Codespaces execution.


## 8 December 2026 — Current-main Codespaces JVM tests and APK publication succeeded

- Owner ran `bash ci/build-apk-codespaces.sh` in GitHub Codespaces against source commit `15c60783f433851d477ef91d5629368d34be89f8`, which is the current single-branch `main` HEAD.
- Migration filename fixture tests passed, including rejection of a new duplicate timestamp, malformed filename and legacy-collision allowlist changes. The full repository guard then passed across all 113 SQL migration files, retaining only the four exact documented legacy collision groups.
- Gradle reported `:app:testDebugUnitTest` as `BUILD SUCCESSFUL` (27 actionable tasks in the test invocation). The output did not print a test-count summary; no number of executed JVM tests is asserted here.
- Gradle reported `:app:assembleDebug` as `BUILD SUCCESSFUL` (41 actionable tasks in the packaging invocation). Universal APK was produced at `artifacts/nexo-universal-debug.apk` (61 MB).
- Built app version: `0.2.3+cs.15c60783`; version code `2026120800`.
- The script uploaded four ABI-specific APKs through the existing authenticated publisher: arm64-v8a 44,910,538 bytes; armeabi-v7a 43,097,536 bytes; x86 44,829,336 bytes; x86_64 46,252,719 bytes. It also published `nexo-app-updates/latest.json`, read the manifest back and confirmed: `Published and verified NEXO update 0.2.3+cs.15c60783 with 4 ABI APKs`.
- Non-fatal warnings remain for deprecated Android speakerphone API, AutoMirrored icon replacements, Compose transform-state API, and an ineffective Media3 `@OptIn` annotation. No compile/build errors occurred.
- This closes the current-main Codespaces JVM unit-test and APK build/publication gate. It does **not** run Android emulator/Compose instrumentation, actual Deno runtime tests, SQL integration/security tests or physical two-device acceptance. GitHub-hosted Actions Build #1713 still failed before any steps; this does not negate the separate successful Codespaces run.
- Updated `docs/CODESPACES_BUILD.md` (commit `5a9394dc7ae17e5e61279f69c6aedb5c652145c8`) and README (commit `13b5051154f4edc3ee660f6d2141d1dae503698c`) with the exact build evidence and remaining gates.


## 8 December 2026 — Partial recovery of registration rate-limit RPC source

- Searched prior project Library and conversation artifacts for the missing registration database source. Found `Pasted text(3).txt`, a prior-session catalog export containing the complete 2,777-character `pg_get_functiondef` output for `public.nexo_check_registration_availability(text,text,text)`.
- Queried the live definition again and compared the saved/live function bodies after newline normalization: exact match. This recovers the live RPC body, not the original historical SQL migration file.
- Queried the live table/function catalog read-only. Confirmed the exact three-column table shape, primary key, sole index, RLS enabled/no policies, no direct anon/authenticated table privileges, RPC SECURITY DEFINER with empty search_path and EXECUTE limited to postgres/service_role. Also found a later generic `nexo_diagnostic_audit_trigger` on the rate-limit table; its trigger function does not create a user-attributed audit entry when `auth.uid()` is null, including service-role/background writes.
- Updated `docs/EDGE_FUNCTION_SOURCE_AUDIT.md` (commit `f5f9c5719201d419b4152deda4f8054d1b74c613`) and `docs/MIGRATION_ORDER_RECONCILIATION.md` (commit `5cb521629c81be65f78f9d64878847105079834b`) with the exact evidence and the remaining unknowns. README updated in commit `4bdcf669ffb0df7aded1d86ca523526a3cd59c49`.
- The original table/function migration source, historical version/name/order, complete original DDL/grant sequence and any additional data side effects remain unknown. Do not manufacture a migration or apply catalog-reconstructed DDL before the full migration-history/local replay gate is resolved.
- Read-only inspection only: no production function, table, grant, trigger, row, cron job, Edge Function or migration ledger record was changed.


## 8 December 2026 — Live-only call lifecycle migration residual scheduler evidence

- Compared the live call tables and routine catalog against the complete tracked call migrations. Live `call_sessions` and `call_participants` columns, baseline constraints and indexes match `20261202033109_nexo_audio_video_calls.sql`. The live `call_provider_cleanup_jobs` table, constraints/index, cleanup functions, terminal-status queue trigger, backfill contract and provider-cleanup cron are explained by `20261202064310_nexo_call_provider_cleanup_queue.sql`.
- Compared surviving live function bodies with tracked later SQL. The bodies of `nexo_calls_expire_stale_invitations`, `nexo_call_participant_leave`, `nexo_call_transition` and `nexo_call_queue_provider_cleanup` match the corresponding tracked definitions after whitespace normalization.
- Found a concrete unmatched live side effect: active `cron.job` ID 4, owner postgres, name `nexo-call-expiry-every-minute`, schedule every minute, command `select public.nexo_calls_expire_stale_invitations();`. GitHub repository search for that exact job name returned no tracked source. Search for `cron.schedule` found tracked Stories expiry, call-provider cleanup, message expiry and daily-birthday schedules, but no call-expiry scheduler. The tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` only defines/revokes/grants the expiry function and does not schedule it.
- Additional current overlays are explained by separate tracked migrations: `nexo_diagnostic_audit_trigger` by app-wide diagnostics, `nexo_notifications_on_missed_call` by notification migrations, and the restrictive AAL2 policy by the MFA enforcement migration. These are not treated as artifacts of the missing call migration.
- This establishes that the live-only migration is **not proven fully superseded**: at least one active live cron side effect lacks a tracked migration declaration. Original migration SQL, exact source version/order and any further DDL/backfill effects remain unknown. Do not create a guessed migration, remove the cron job, edit ledger history or baseline the row.
- Updated `docs/MIGRATION_RECONCILIATION.csv` (commit `b6a1b81d8d560fa8b15cb812829d7dd4c457856e`), `docs/MIGRATION_ORDER_RECONCILIATION.md` (commit `91bc4da344f0c962369679191feec2257f053b15`) and README (commit `b284717fe1a819c72c3b83d987e27a3bf3be985f`).
- Read-only catalog/source review only; no production cron/job, DDL, function, grant, table, migration ledger or user data was changed.


## 8 December 2026 — Call expiry scheduler execution-history confirmation

- Read-only query of cron.job_run_details for active job ID 4, nexo-call-expiry-every-minute, returned 1,440 runs in the preceding 24 hours: 1,440 succeeded, zero non-successful. First inspected run: 2026-12-07 04:17:00.046525+00; latest: 2026-12-08 04:16:00.153515+00; average duration approximately 0.0129 seconds, maximum approximately 0.371 seconds.
- This confirms that the unmatched live expiry scheduler is actively executing. It does not prove that call rows were expired: pg_cron's return_message='1 row' denotes the single scalar function-result row, not the integer value returned by nexo_calls_expire_stale_invitations(). No call/session row contents were queried.
- The scheduler's creator remains unproven. Its position in the ledger near the live-only call migration makes that migration a plausible historical source, but a manual SQL/dashboard action cannot be excluded with present evidence.
- Updated the migration-order report (commit 8a0a566752f33514147dfa59d85a6df8796db944) and CSV (commit ee56bd6e05bd619f082306d804c09f6329eff657). No cron job, table, function, migration ledger row or production data was changed.


## 8 December 2026 — Milestone 0 Codespaces acceptance gate update

- Updated Sprint 0.1 checkboxes to reflect the owner-reported current-main Codespaces run on source `15c60783f433851d477ef91d5629368d34be89f8`: Codespaces APK build, `:app:testDebugUnitTest`, and `:app:assembleDebug` are now marked complete because the script reported each as successful.
- The four ABI uploads and update-manifest readback are also recorded in `docs/CODESPACES_BUILD.md`.
- Left emulator/Compose execution, Deno/SQL security tests, exact JVM test-count capture and all migration/test-account/device acceptance items unchecked. The pasted Gradle output did not include the JVM test count; no count is inferred.
- README commit: `845ce45abf5a9a431dd619b4ff34bb9a4e057c57`. Milestone 0 remains open; no automatic transition to Milestone 1 is made until all acceptance gates are genuinely complete.


## 8 December 2026 — Android API warning cleanup

- Replaced deprecated directional Material icons in Chat send actions, Stories navigation and Reels mute controls with their AutoMirrored equivalents.
- Switched NexoImageViewer to Compose's four-argument centroid-aware rememberTransformableState overload while intentionally retaining its current zoom/pan reduction behavior; no gesture behavior change is claimed.
- Removed the ineffective @OptIn(UnstableApi::class) wrapper from NexoVideoPlayer (the current Media3 UnstableApi annotation is not a Kotlin RequiresOptIn marker in this project version).
- Updated Android call-route diagnostics to derive speakerphone selection from AudioManager.communicationDevice on Android 12+ and retain AudioManager.isSpeakerphoneOn only as a suppressed compatibility fallback on Android 8–11.
- Static read-back checks passed for imports, replacements, absence of stale directional icon references, current transform callback signature, ineffective annotation removal, and audio diagnostic string composition. This is not a Gradle/compiler test.
- Source commits: CallRepository 43303293138b5a61f870ed854541c5ae5e0a3d56 plus formatting correction 37d4e03f63a9b08488f7c00905c8d0938ba1340e; ChatScreen cc02cccfce83f5b423ce2fcbd9bcc7582a705de6 and final icon replacement c69f8589b6e327fb7fc229b37765b2cbf5890845; NexoShortVideoScreen e5511e0e7346ad075a10f666675b675a58b83fd6; StoriesComponents 8640423e9ec7922035845e0ae7c23700df92d987; NexoVideoPlayer 2aaac66f737b3b3da33014825a5c22631233f4c2; NexoImageViewer 286073adfe879ced0b528fb7d09b681edd7e807e.
- README updated in commit f52e2d52cec0665dae39d30e5e86e40516408754. The 8 December successful Codespaces APK predates these source commits; run the full Codespaces builder on the current main head before installing or publishing this newer snapshot.


## 8 December 2026 — Reopened current-main build gate after post-build source cleanup

- The previously successful Codespaces build validated the source snapshot documented in `docs/CODESPACES_BUILD.md`. Subsequent Android/Kotlin source edits—AutoMirrored icons, the Compose transform callback, call-route diagnostics, Media3 annotation cleanup—and the Reel lifecycle test-lambda cleanup were committed after that build.
- Because this newer source has not yet been compiled by Codespaces, reverted the README's three Sprint 0.1 current-main checkboxes (Codespaces build, JVM tests, APK assembly) to unchecked with explicit evidence notes. The earlier success remains valid for its exact snapshot; it is not validation of the newer source.
- The next successful `bash ci/build-apk-codespaces.sh` on the latest `main` head can close those gates again if it completes all tasks.
- README change: `aff4a5c92082648ce99088474ee35eea98590081`. No production changes were made during this bookkeeping update.


## 8 December 2026 — Pinned Deno security test runner for Codespaces

- Added `ci/test-deno-codespaces.sh`. It installs official Deno v2.9.8 for x86_64 or AArch64 from the immutable GitHub release, verifies the archive against the SHA-256 release digest, stores an installed-binary checksum and verifies that checksum when reusing the binary.
- The Codespaces APK builder invokes the script after tool prerequisites and before Gradle tasks; it runs `bash -n` on the helper before execution. GitHub Actions `.github/workflows/android-debug.yml` is pinned to the same `v2.9.8` release via the existing `denoland/setup-deno@v2` action.
- Four pure/local-only Deno test files are run, currently 24 cases total: six call-session MFA/session-gate tests, five push-payload privacy/shape tests, seven registration-IP parsing tests, and six destructive-integration target-safety tests. The tests require no environment secrets, network permission or database access.
- Live security/social integration suites remain excluded from Codespaces and stay gated on dedicated non-production credentials and explicit mutation approval.
- Verified source wiring: helper exists, builder calls it before the first Gradle task, workflow uses pinned Deno 2.9.8, test file inventory/count is 6+5+7+6. The current assistant execution environment does not have Deno; no Deno tests were executed in this turn. The next owner-run Codespaces command will execute and report them before Gradle.
- Deno v2.9.8 official Linux release archive SHA-256 values were read from GitHub's immutable release API: x86_64 `e890975bc2549807bbcc0b584ffafda72cc7c93349dd99c80483dd784f6c4609`; AArch64 `d49596c20b9788cf8f5d8ddf644103d4bde56ed239753f0bdb92ba9361d51905`. Official references: https://github.com/denoland/deno/releases/tag/v2.9.8 and https://docs.deno.com/runtime/getting_started/installation/.
- Updated README in commit `981eb3bb1a7c45854d139bf2dc8c638087b23595` and `docs/CODESPACES_BUILD.md` in commit `dbfd9b118d02090daa9fd054216fcdf6b9600ef7`. No Supabase secrets, production DB or live integration accounts were accessed or mutated.


## 8 December 2026 — Deno runner shell syntax validation

- Checked the checked-in Deno runner source with `bash -n` using a temporary mirror of its full current contents; Bash syntax validation passed.
- The Codespaces builder now also runs `bash -n ci/test-deno-codespaces.sh` before invoking the helper. The current assistant execution container has no Deno binary installed, so the actual 24 Deno test cases were not run here and remain pending the next Codespaces build.
- Updated README (commit `87afdb83424770ad1fa425cb73d20c0e848785dd`) and `docs/CODESPACES_BUILD.md` (commit `9cd160b2dc6828e482e8032e0d89c0745c6d10f4`). No Deno runtime was installed in the assistant environment and no production/DB actions occurred.


## 8 December 2026 — Split pure Deno and SQL acceptance gates

- Split the Milestone 0 checklist entry for “Deno Edge Function and SQL security tests” into two independent gates: current-main pure Deno unit/security guard execution (24 tests), and SQL/live security/social integration execution against an isolated non-production project with dedicated accounts.
- This avoids treating a passing local Deno parser/payload/security-guard suite as proof of database authorization, migration replay or two-account integration acceptance.
- README update: `a069b71092651b3ec7a9fc6dd1c34ef4db6a96d1`. Both new gates remain unchecked until their respective execution evidence exists.


## 8 December 2026 — Expanded Android API warning cleanup

- Extended the AutoMirrored vector migration to the Home feed comment/share Send icons and the Legal, Profile Albums and Other User Profile back-navigation controls.
- Removed the ineffective Media3 `@OptIn(UnstableApi::class)` annotation/import from the Reel export helper as well as the shared video player.
- Removed three redundant `Unit` expressions in `NexoReelPublishLifecycleTest` no-op upload callbacks, addressing the unused-expression warnings from the 8 December build output.
- Read back 12 changed Android source/test files. Confirmed zero remaining old `Icons.Default.Send`, `Icons.Default.ArrowBack`, `Icons.Default.ArrowForward`, `Icons.Default.VolumeOff`, or `Icons.Default.VolumeUp` references; zero Media3 `UnstableApi` opt-in wrappers/imports in the reviewed modules; zero redundant `uploadAttachment = { _, _ -> Unit }` lambdas. The remaining `AudioManager.isSpeakerphoneOn` occurrence is deliberately guarded and suppressed as the pre-Android-12 diagnostic fallback.
- Commits: Home feed `7e69055738aa2c06f3420508c4429405acab1af0` / remaining Send replacement `e1f7c8e6d8b0daa6d59613563e4579caea6a4019`; Legal `09093cf4b20ef9090735291f558bd5f0e2aa9b9e`; Profile Albums `741bb5c373b5ee16fd1648b1dc0d685aa909c591`; Other User Profile `6dfccd97f3de9011385cb837d0df7e97fce4caf6`; Reel export `8cfe3385250485dc996fcef25ec32d7620eca095`; Reel tests `37b81c9a329a66de091d384dbd97d25ad51b48a8`.
- README update: `e40255870d5eeeadddf567d126821eec894b744c`. No Gradle/Compose build was run; all these source edits postdate the previously successful Codespaces build. The current-main Codespaces/JVM/APK gates remain unchecked until a fresh build succeeds.


## 8 December 2026 — Codespaces JVM test-count reporting

- Added a post-`:app:testDebugUnitTest` JUnit XML summary step to `ci/build-apk-codespaces.sh`. It aggregates tests, failures, errors and skips from every `TEST-*.xml` report, prints suite/report counts, and fails if reports are absent, malformed, empty, or contain failures/errors.
- Exercised the aggregation logic against two synthetic JUnit XML reports. It returned 5 tests, 1 skipped, 0 failures, 0 errors, 2 suites and 2 report files. This tests the summary logic only; it is not an actual Android/JVM test run.
- Updated README (`04cff61a659ddf77cd2b4e7767cee0a2c3e8ca64`) and `docs/CODESPACES_BUILD.md` (`7e3e32e52df005b8bbb352e06a0911a403eb19f5`). The actual latest-main JVM test count and successful build are still pending a fresh Codespaces run.


## 8 December 2026 — Acceptance-document baseline refresh and current-main handoff

- Refreshed `docs/TWO_ACCOUNT_ACCEPTANCE.md` to identify the 8 December successful Codespaces APK baseline (source `15c60783f433851d477ef91d5629368d34be89f8`); it explicitly says the newer Android API cleanup/Deno/JUnit runner changes are not included and must be rebuilt before device acceptance. The exact commit SHA is taken from `docs/CODESPACES_BUILD.md`, not inferred from the short version.
- Refreshed `docs/VIDEO_PLAYBACK_ACCEPTANCE.md` and `docs/CRASHLYTICS_VERIFICATION.md` to distinguish the earlier successful JVM/APK tasks from the outstanding physical-device playback, emulator/Compose and Firebase dashboard-delivery checks.
- Final source wiring inspection confirms the Codespaces builder order is migration filename fixture/full-tree guard, pinned Deno 2.9.8 pure tests, Gradle `:app:testDebugUnitTest`, JUnit XML result summary, then `:app:assembleDebug` and the existing four-ABI update publication. GitHub Actions uses the same pinned Deno version.
- The 24 Deno cases and current-main JVM/APK are still unexecuted after the latest source edits. The assistant execution environment lacks Deno/Android SDK/Gradle; the next Codespaces run is the valid execution point. No Deno or Gradle pass is inferred from source wiring.
- Current M0 gates remain open: latest-main Codespaces/JVM/APK; Compose emulator tests; 24 Deno tests; SQL/integration tests on a dedicated non-production project; migration-history replay/provenance; and physical two-device acceptance.
- No production Supabase schema, ledger, cron job, user data, Edge Function deployment or Auth/Storage settings were changed.

## 8 December 2026 — Supplemental pure security checks and latest Actions runner evidence

- Retrieved the four pure security/contract test files and their local helper modules from current `main`: call-session MFA/session guards (6 cases), data-only FCM privacy (5), registration IP validation/canonicalization (7), and destructive-integration target safety (6).
- Ran a separate Node.js 22.16.0 harness using local source-equivalent copies of those four helpers and their test cases. **24/24 cases passed.** Coverage included MFA/session fail-closed decisions, FCM allowlisted data-only payloads and generic message previews, trusted Cloudflare client-IP parsing including IPv4/IPv6 normalization, and rejection of the connected live Supabase project or any non-explicit/mismatched integration target.
- **Evidence boundary:** this was not the pinned Deno 2.9.8 runtime and the local harness used source-equivalent copies rather than invoking `deno test` against the repository checkout. It does not replace the Codespaces Deno test run. No Supabase network calls, destructive integration actions, or production mutations were performed.
- Queried GitHub Actions jobs for builds #1724–#1728 (runs `47986884116`, `47986892632`, `47986901540`, `47986910570`, `47986997079`). All five jobs returned `runner_id=0`, empty runner names and zero workflow steps. They did not reach checkout, Deno, Gradle/JVM, Android compilation, emulator tests or APK assembly. This is runner-startup evidence, not a source or test failure. Recorded details in `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`.
- Updated README with the supplemental-test evidence, current CI limitation and the latest verified successful Codespaces source SHA. Updated runner diagnostics with the five current zero-step runs.
- **M0 remains open:** execute the pinned Deno suite on Codespaces; rebuild/test the latest `main` (later than successful source `15c60783f433851d477ef91d5629368d34be89f8)); run Compose tests on an emulator; provision and use dedicated non-production test accounts/project for SQL and social/security integration; reconcile the migration order and provenance before any DDL; complete two-device and video/Crashlytics device acceptance.
- No source Kotlin, SQL migration, deployed Edge Function, production database object, Auth/Storage setting, user data or APK update channel was changed in this verification pass.

## 8 December 2026 — Owner-reported current-main Codespaces build, tests and APK publication

**Accepted source:** `6229b47164a87c972698f0f35039a75f82158e6f`  
**Published app:** `0.2.3+cs.6229b471`, version code `2026120801`

- Migration filename baseline and fixture guards passed: 113 tracked migrations; only the four documented legacy collision groups remain. The fixture suite accepted the baseline and rejected new duplicates, malformed names and changes to the documented collision groups.
- Official Gradle 9.5.0 Wrapper JAR checksum verified.
- Pinned Deno 2.9.8 installed from the checksum-verified release. All four pure NEXO Edge Function/security suites executed on the actual Deno runtime: call-session guards 6/6, FCM payload privacy 5/5, trusted registration IP validation 7/7, and destructive-integration safety 6/6. **Total: 24 passed, 0 failed.**
- Android JVM task `:app:testDebugUnitTest` completed successfully. JUnit XML summary: **207 executed, 0 failures, 0 errors, 0 skipped; 32 suites across 32 XML reports.**
- `:app:assembleDebug` completed successfully and produced the universal debug APK. The build emitted Kotlin deprecation/redundant-nullability warnings in LiveFeedScreen, NexoProfileAlbumsScreen and OtherUserProfileScreen; these did not fail compilation. Native libraries that could not be stripped were packaged unchanged.
- The builder produced, uploaded and verified four ABI APKs (arm64-v8a, armeabi-v7a, x86, x86_64), then published and read back `latest.json`. Publication reported `Published and verified NEXO update 0.2.3+cs.6229b471 with 4 ABI APKs`. The build output also listed the local universal APK at `artifacts/nexo-universal-debug.apk` (61 MB).
- README acceptance records were updated to mark the current-main pinned Deno, JVM, APK assembly/publication, and exact evidence gates complete.
- **Still open:** Compose instrumentation on an emulator; isolated non-production SQL/security/social integration and dedicated two-account execution; migration source/ledger/order reconciliation (113 tracked files versus 112 ledger rows, including the unresolved live-only call-lifecycle side effect and version drift); production registration-check/push-worker deployment; physical-device video/call/push acceptance; and actual Crashlytics dashboard receipt. A successful debug APK build does not prove these runtime/backend gates.
- No production database schema, migration ledger, Auth/Storage configuration or Edge Function deployment was changed by this build. No production integration suite was run.

This is owner-provided terminal evidence; the connected assistant session did not independently operate the Codespaces shell or Android emulator.


## 8 December 2026 — Compose instrumentation test compilation repair

- Reviewed the owner-provided output from `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`. Gradle reached `:app:compileDebugAndroidTestKotlin` and failed compiling Android-test Kotlin source. The run did not execute any Compose test methods and is not an emulator acceptance pass.
- The compile diagnostics identified invalid imports for node-interaction member assertions, missing Compose test extensions, an incorrect `testTag` package, missing Compose state delegate operators, a text-action chain whose first action returns `Unit`, and the Story overlay test calling a newer composable signature without the required photo-filter arguments.
- Fixed those test-only issues in 16 files under `app/src/androidTest/java/com/nexo/community`. The update removes invalid `assertDoesNotExist` / `assertExists` imports while retaining method calls; adds required assertion, click, keyboard and state-delegate imports; imports `testTag` from `androidx.compose.ui.platform`; makes Reel text clearing/input separate actions; and updates the Story photo-overlay test to exercise the current photo-filter callback and selected state.
- Sequential commits were made on the existing `main` branch, with latest repair commit `6662318ad4e6845dc0cfd4b746aaf48e07cc7d65`. No production source, SQL migration, live Supabase object, Edge Function deployment, Auth/Storage configuration or user data was changed.
- **Verification boundary:** the assistant session has no interactive access to the owner's Codespace/emulator, so corrected sources have not yet been compiled or run. The previous successful Deno/JVM/APK result remains valid only for its recorded source SHA `6229b47164a87c972698f0f35039a75f82158e6f`; rebuild current `main` and rerun `connectedDebugAndroidTest` before closing these gates. Compose and overall M0 remain open; M1 remains gated.


## 8 December 2026 — Compose test dependency resolution and API lookup repair

- The owner supplied a second `./gradlew connectedDebugAndroidTest --stacktrace --console=plain` run. Gradle reached `:app:mergeDebugAndroidTestAssets` and `:app:compileDebugAndroidTestKotlin`, then reported that `androidx.compose.ui:ui-test-junit4` had no resolved version in `debugAndroidTestRuntimeClasspath` and that `NexoReelManagementUiTest.kt` could not resolve an imported top-level `onNode` symbol.
- Root cause of the missing artifact version: the Compose BOM was declared under `implementation`, but the Android-test dependency configuration did not declare its own BOM constraint. Added `androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))` alongside the versionless `ui-test-junit4` dependency, keeping the test artifact on the same Compose release line.
- The Compose test API reference documents `onNode` as a function inherited by `ComposeTestRule` through `SemanticsNodeInteractionsProvider`; it is not a top-level import. Removed the incorrect import and retained `composeRule.onNode(isEditable())` for locating the Reel caption editor.
- Source commits: `93523e7f6f501ae92c0f9334656e62a1c79b55df` (BOM) and `773cb2a183370465fd78f06a49533e133f3e80bb` (rule member API). Official API reference: https://developer.android.com/reference/kotlin/androidx/compose/ui/test/junit4/ComposeTestRule and https://developer.android.com/reference/kotlin/androidx/compose/ui/test/SemanticsNodeInteractionsProvider.
- Push-triggered GitHub Actions run `47994090249` failed before workflow steps (`steps=null`), so it supplied no source compilation or emulator result.
- **Verification remains pending:** no successful Codespaces execution of the updated dependency graph has been provided yet. Pull latest `main` and rerun `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`. Compose UI and Milestone 0 acceptance remain open; Milestone 1 remains gated. No production source, database, migrations, deployed Edge Functions or user data were changed.


## 8 December 2026 — Compose test source compiles; Codespaces has no connected device

- Reviewed the latest owner-provided output from `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`.
- `:app:mergeDebugAndroidTestAssets`, `:app:compileDebugAndroidTestKotlin`, Android-test Java/resource processing, Dex packaging and `:app:packageDebugAndroidTest` all completed successfully. This confirms that the Compose Android-test sources now compile and the instrumentation APK can be packaged with the Compose BOM alignment and test import fixes.
- The Kotlin compiler emitted only non-fatal deprecation warnings for the legacy `androidx.compose.ui.test.junit4.createComposeRule` API, suggesting the v2 rule. Those warnings did not stop test compilation and have not been migrated here because v2 changes coroutine test scheduling and may require deliberate synchronization changes.
- The run then failed at `:app:connectedDebugAndroidTest` with `DeviceException: No connected devices!`. No instrumentation test method executed. The failing `connectedDebugAndroidTest` task is therefore an environment/device availability issue, not a remaining Kotlin compile or dependency resolution failure.
- Inspected `.devcontainer/setup-android.sh`: the standard Codespaces setup installs `platform-tools`, Android compile platform 37 and build-tools 37.0.0, but does not install the Android Emulator package or an AVD system image.
- Added opt-in `ci/run-compose-ui-tests-codespaces.sh` (commit `2833293763c75fca8a75b7a722b144a33286061b`). It installs emulator + API 35 Google APIs system image when no ADB device is already online, creates a disposable Pixel 6 AVD, boots it headlessly using `-accel off`/TCG software emulation, waits for `sys.boot_completed`, runs the instrumentation suite, and shuts down the emulator via an EXIT trap. The normal APK builder and post-create Codespaces setup are unchanged; the extra emulator download occurs only when the owner explicitly runs this helper.
- The script passed `bash -n` in the assistant execution environment and was fetched back from current `main`. The assistant environment cannot run the owner's Codespaces emulator or test device, so no Compose test pass is claimed.
- **Next action:** after pulling latest `main`, run `bash ci/run-compose-ui-tests-codespaces.sh`. The Compose source-compilation gate is complete for the reported run; the emulator execution gate remains open pending actual test results. Overall M0 remains open and M1 remains gated. No production data, migrations, functions or backend settings were changed.


## 8 December 2026 — Codespaces emulator helper portability follow-up

- Refined `ci/run-compose-ui-tests-codespaces.sh` to target the supported packaged Linux x86_64 Android Emulator host. It now fails explicitly on Linux ARM64 rather than requesting an ARM64 guest image from an unavailable Linux ARM64 host SDK package.
- Switched to the current documented `-gpu software` mode and increased the default software-emulator boot deadline to 900 seconds. The helper sets `ANDROID_I_WANT_MY_TCG=yes` and launches with `-accel off`, as required for TCG emulation without a hypervisor.
- Commit: `559edc24d2c3b7456608eec2a78f5d544b26eb28`. The adjusted script passed a local `bash -n` check. No emulator was booted in the assistant environment; actual Codespaces performance and test results remain to be confirmed.
- References: https://developer.android.com/studio/run/emulator-commandline and https://developer.android.com/studio/run/emulator-acceleration. No production app or backend behavior was changed.


## 8 December 2026 — Codespaces emulator shared-library startup failure and repair

- Owner supplied the next helper log. Android Emulator and API 35 Google APIs system-image installation completed, but the emulator exited immediately before boot with: `error while loading shared libraries: libX11.so.6: cannot open shared object file`.
- The SDK XML version 4 versus version 3 warnings were non-fatal: sdkmanager completed installation. The actual process-start blocker was the missing host X11 runtime library.
- The previous helper selected the standard `emulator` executable before checking whether the SDK package provided a dedicated headless executable and before `sdkmanager` had necessarily installed that package. Refactored the flow so the emulator package is installed first, then it prefers `$ANDROID_HOME/emulator/emulator-headless` when available. Android's emulator release notes say the Linux headless build no longer depends on libX11 or PulseAudio.
- For older SDK emulator packages that do not ship `emulator-headless`, the helper uses `ldd` to inspect the standard executable. It installs Debian's `libx11-6` only if `libX11.so.6` is missing, then rechecks the full dependency list and fails with explicit names if unresolved libraries remain. This avoids a broad X11 desktop install.
- Fixed the fallback diagnostic's `printf` format so unresolved library names print as normal separate lines.
- Source commits: headless-selection/runtime fallback `cd34f56073ede49015dc776de0d2dc077493620f`; diagnostic formatting correction is the following helper commit (latest commit recorded on `main`). The regular APK build path, application source and production backend were not changed.
- **Verification pending:** this is a source fix only. The owner must rerun `bash ci/run-compose-ui-tests-codespaces.sh`; no emulator boot and no Compose test methods are yet confirmed. No database, migration, Edge Function or user data was changed.
- References: https://developer.android.com/studio/releases/emulator and https://chromium.googlesource.com/chromium/src/+/HEAD/docs/android_emulator.md.


## 8 December 2026 — Headless emulator launch flag compatibility

- Made the launch arguments conditional: the dedicated `emulator-headless` executable is invoked without `-no-window`; the standard `emulator` fallback receives `-no-window`. This avoids passing a UI-mode option to a binary whose purpose is to be headless.
- Commit: `3396523ac944231001b0dd50923815ea8e63acef`. No emulator boot or instrumentation run is claimed for this last source adjustment.


## 8 December 2026 — Headless emulator graphics backend

- The next Codespaces run passed the initial `libX11.so.6` startup dependency after installing the fallback runtime package, but Android Emulator 37.3.10 then crashed during graphics initialization. Its log showed `-gpu software` selecting Lavapipe for Vulkan and ANGLE/`swangle` for GLES; the ANGLE GLES library attempted to load the absent `libXext.so.6` and the emulator process segfaulted.
- Changed the opt-in Compose emulator helper to pin `-gpu swiftshader` and `ANDROID_EMU_VK_ICD=swiftshader`. This uses the emulator's CPU-only SwiftShader renderer rather than the ANGLE path that triggered the missing X11 extension. The existing standard-emulator `libX11.so.6` fallback remains for its launcher dependency.
- Official Android documentation describes SwiftShader as software rendering for GLES/Vulkan and suitable for headless servers without a GPU/OpenGL host libraries; the command-line graphics modes list `swiftshader` as a supported mode.
- Commit: 58710e0ffd296ca50f8782697b226a5f28f9ed8a. This is a source/configuration fix only. The emulator has not yet completed boot and no Compose instrumentation test execution is claimed. Milestone 0 remains open.


## 8 December 2026 — SwiftShader runtime dependency follow-up

- The owner reran the opt-in emulator helper after the SwiftShader change. The emulator log confirms `vulkan_mode_selected:swiftshader` and `gles_mode_selected:swiftshader`, so the previous ANGLE/`libXext.so.6` graphics path is no longer selected. Startup then failed when the emulator dynamically requested `libX11-xcb.so.1`, which was not present in the Codespaces host.
- Added a targeted host-runtime check using `ldconfig -p` and installation of Debian `libx11-xcb1` when that dynamically loaded library is absent. The existing `ldd` check and `libx11-6` install remain for direct launcher dependencies. This specifically covers a library that cannot be discovered by running `ldd` only against the emulator launcher.
- Debian Bookworm's `libx11-xcb1` package provides `/usr/lib/x86_64-linux-gnu/libX11-xcb.so.1` on amd64. No production app/backend/DB changes.
- Helper commit: a16e4ad5f1678da149c2f74843260ffcb661b48c. A successful emulator boot is not yet established; keep the Compose test gate open until boot and `connectedDebugAndroidTest` both complete.


- Helper follow-up commit: `aa6cb7574cd061010eb5cd1167b103d0585cca45` changes the dynamic-library probe to consume the complete `ldconfig -p` output, avoiding an early-exit grep pipeline under the script's `pipefail` setting. No emulator execution is claimed for this refinement.


## 8 December 2026 — Codespaces Android port forwarding

- The owner shared a browser screenshot for `https://…-5554.app.github.dev` returning HTTP 502. Android Emulator uses TCP 5554 for its console and 5555 for the ADB transport; the ADB server uses 5037. These are control/protocol ports, not web servers, so opening 5554 as an HTTP browser page is not an emulator health check and does not establish whether the AVD booted.
- Updated `.devcontainer/devcontainer.json` with `portsAttributes` rules that set `onAutoForward: ignore` for port 5037 and the emulator port range 5554–5585. This prevents Codespaces from automatically forwarding the internal ADB/emulator ports as browser links in newly applied dev-container configuration.
- For an already-forwarded 5554 entry, the owner can open the **Ports** panel in the Codespaces VS Code window and choose **Stop Forwarding Port** for 5554. Close the 502 browser tab. This does not stop the emulator.
- To verify emulator state from the Codespaces terminal (not Edge), use:
  ```bash
  adb devices -l
  adb -s emulator-5554 shell getprop sys.boot_completed
  ```
  A listed `emulator-5554 device` plus output `1` from the boot property confirms Android finished booting. If no device is listed, inspect `tail -n 100 build/nexo-codespaces-emulator.log`.
- The port configuration applies when Codespaces reloads/rebuilds its dev-container configuration; stop any existing forwarded-port entry manually for the current session. This does not change Android app code or backend/database state.


## 8 December 2026 — Android Emulator 37.3 TCG compatibility diagnosis and pin

- Reviewed the owner-provided latest helper output. Android Emulator 37.3.10 initialized SwiftShader, emitted TCG CPU-feature warnings, entered full startup, and shut down before `sys.boot_completed`. The owner separately confirmed 4.1 GiB available host memory and no cgroup OOM events or kills. The crash database could not be opened as SQLite, and kernel logs were unavailable, so the output did not establish an OOM or a SwiftShader crash.
- Compatibility risk identified: Emulator 37.3.x changed the x86_64 acceleration behavior and has reports of refusing to run without hardware acceleration unless the TCG opt-in is applied. Version 37.2.13 is documented as retaining TCG fallback on a no-KVM Linux host. The previous helper did set `ANDROID_I_WANT_MY_TCG=yes`, so the user's logs do not prove that the version change alone caused the shutdown; they also lacked the emulator process exit status. The update therefore makes a controlled compatibility change and adds exit-status capture rather than claiming a confirmed crash cause. See Mozilla Bugzilla #2095683: https://bugzilla.mozilla.org/show_bug.cgi?id=2095683.
- Updated `ci/run-compose-ui-tests-codespaces.sh` to install platform-tools and the API 35 Google APIs image without installing latest Emulator, then download Linux x86_64 Emulator 37.2.13 directly from Google's redirector. The archive SHA-256 is pinned and checked before extraction. This version is only for the disposable UI-test AVD; it does not affect NEXO APK build dependencies or production app runtime.
- Added explicit launcher exit-status reporting when the emulator process exits before boot. SwiftShader graphics, the X11 library fallback, no-snapshot cold boot, and separation from the regular APK builder are preserved.
- Emulator archive metadata/checksum source: https://www.androiddevtools.cn/android-emulator (the listing identifies the download as a redirect to Google's `redirector.gvt1.com` host). Android VM acceleration reference: https://developer.android.com/studio/run/emulator-acceleration.
- Helper commit: `c1d98699f3cd59e20a2e03c865a278a644674089`. **Verification pending:** pull latest `main` and rerun `bash ci/run-compose-ui-tests-codespaces.sh`. No emulator boot or Compose test execution is claimed yet. M0 remains open and M1 remains gated. No app feature, Supabase schema, migration or production data was changed.

## 8 December 2026 — Pinned emulator installation verification

- Follow-up commit `d1151d868d4612c5157ea93f0be18fe2c224cd26` corrects the helper's status messages to reflect that sdkmanager installs only platform-tools and the API 35 image, while the emulator is fetched separately from the pinned archive.
- Added a post-extraction `Pkg.Revision` check so the helper confirms the installed emulator reports exactly `37.2.13` before launch. No emulator execution is claimed by this code change.

## 8 December 2026 — Automatic KVM selection for the pinned emulator

- Refined the pinned test helper to run `emulator -accel-check`, report whether KVM is usable, and launch with `-accel auto`. This prefers hardware acceleration when exposed by Codespaces while preserving the TCG fallback supported by pinned Emulator 37.2.13 when KVM is unavailable.
- This avoids forcing software CPU emulation on a host that might expose KVM. It remains a tooling-only update; no emulator boot or Compose test execution is claimed.

## 8 December 2026 — Correct no-KVM emulator acceleration mode

- Owner-provided run on Emulator 37.2.13 showed `-accel-check` reporting `/dev/kvm is not found`, followed by `-accel auto` exiting with `x86_64 emulation currently requires hardware acceleration`. This is expected for `auto` when no KVM hypervisor exists; it did not test the documented software CPU mode.
- Updated the helper to select `-accel auto` only when `-accel-check` succeeds. When KVM is unavailable, it now selects `-accel off` and retains `ANDROID_I_WANT_MY_TCG=yes`, as required by the Android Emulator command-line documentation. This is the specific no-KVM Codespaces configuration that the next run will test.
- Source reference: https://developer.android.com/studio/run/emulator-commandline (the `-accel off` mode requires `ANDROID_I_WANT_MY_TCG=yes`). No emulator boot or Compose instrumentation pass is claimed yet.

## 8 December 2026 — Codespaces TCG emulator crash and KVM-required CI route

- Owner reran the pinned Emulator 37.2.13 with explicit `-accel off` and `ANDROID_I_WANT_MY_TCG=yes`. The emulator initialized SwiftShader and successfully loaded `libX11.so.6` and `libX11-xcb.so.1`, reached `Emulator is performing a full startup`, and then the host process segfaulted with exit status **139**. `sys.boot_completed` was never reached and no instrumentation method ran. The `stop: Not implemented` message appeared in the final log but is not, by itself, proof of the crash cause.
- The Codespaces host has no `/dev/kvm`. Both acceleration modes have now been exercised: `-accel auto` exited with `x86_64 emulation currently requires hardware acceleration`; explicit TCG on Emulator 37.2.13 crashed with SIGSEGV. Do not classify this as an app defect, Compose test failure, memory OOM, or missing X11 dependency.
- Updated `ci/run-compose-ui-tests-codespaces.sh` to check for a usable `/dev/kvm` before downloading/starting an AVD. When no connected ADB device and no KVM are available, the helper now exits with status 2 and directs the owner to the KVM-enabled GitHub Actions workflow instead of attempting a TCG mode already shown to crash. Existing already-connected ADB devices remain usable.
- Added `.github/workflows/compose-ui-tests.yml`, a focused, non-publishing instrumentation workflow on `ubuntu-24.04`. It enables the GitHub-hosted runner's KVM udev permissions, requires a readable/writable `/dev/kvm`, provisions API 35 Google APIs x86_64 Pixel 6, and runs `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`. Test reports are uploaded as a short-retention artifact. This workflow makes no Supabase or release-publication calls.
- GitHub documents hardware-accelerated Android virtualization on standard 2-vCPU hosted Linux runners after enabling KVM permissions: https://blog.github.com/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/. The emulator-runner action also documents the same KVM setup for Linux: https://github.com/ReactiveCircus/android-emulator-runner. The user's earlier GitHub Actions jobs failed before any runner steps (`runner_id=0`, `steps=[]`); the new workflow's runner provisioning must still be observed.
- Helper commit: `d0da57acea6eeade0b4708682606bb431de525e6`. **Verification pending:** the new Actions workflow has not yet supplied a completed run; do not mark Compose/M0 acceptance complete until its `connectedDebugAndroidTest` task finishes. M1 remains gated. No app feature, Supabase schema, migration, deployed function or production data was changed.

## 8 December 2026 — Dedicated Compose workflow runner allocation failure

- Queried the new workflow run `48012158880` for its attempt-1 job and then retried that job once. Attempt 1: job `147292436674`; attempt 2: job `147292846058`. Both are `ubuntu-24.04` jobs completed as failure within about two seconds with `runner_id=0`, empty `runner_name`, `runner_group_id=0`, `steps=[]`, and no log URL.
- The workflow did not reach checkout, KVM setup, emulator boot, Gradle or the Compose tests. The failed run is therefore a GitHub hosted-runner assignment issue, not a code/test assertion or emulator failure. No more blind retries were made.
- For this private repository, the likely owner-side checks are the run summary annotation, Actions usage/budget/spending limit, and repository Actions policy. See GitHub docs: https://docs.github.com/en/actions/concepts/billing-and-usage and https://docs.github.com/en/actions/how-tos/troubleshoot-workflows.
- Dedicated workflow: `.github/workflows/compose-ui-tests.yml`. Its first attempt/retry have not produced any test result. Compose instrumentation and M0 remain open; M1 remains gated.

## 8 December 2026 — Messages navigation unread badge

- Implemented the first Sprint 1.1 navigation item after the owner directed continued app development despite the blocked emulator/Actions environment. The M0 acceptance gate remains open; this is an implementation subtask, not milestone acceptance.
- `MainActivity` now loads the signed-in user's global message unread count through the existing `MessagingRepository.loadUnreadCounts()` call, which invokes the authenticated `nexo_messaging_get_unread_counts` RPC. The tracked SQL defines that function as `SECURITY DEFINER` with an empty search path and scopes rows to `auth.uid()`, active memberships and active profile status. No new endpoint or SQL change was added.
- A dedicated Supabase Realtime channel refreshes the badge on `messages` INSERT events and current-user `conversation_members` UPDATE events (including last-read/marked-unread changes). A 45-second refresh recovers from missed events and subscription errors. Signed-out or unavailable-user state clears the badge; transient RPC failure preserves the last known count rather than falsely showing zero.
- Per-conversation unread counts are aggregated into one global total. The visible badge is omitted for zero/negative counts and capped at `99+`; the icon's accessibility label retains the exact total.
- Extended the shared `NexoIconActionButton` with an optional badge label, retaining its 48dp minimum touch target and merged button semantics. Added unit tests for zero/negative, 1/42/99, 100 and `Long.MAX_VALUE`, plus a Compose assertion for visual badge and accessible count.
- Source/test commits: `a72ca13b54c471d19023c3c6271fe4e9f6eb11a0`, `53f68d1542f38605f71b16a94dfc6156d95eb09b`, `ec0b3cdc8ac4fa907cb6f6703542c94b2fc15895`, `4ef78c09a5a4ddba86c07e2f1544688f1c29727f`, `c7cabed3471ff2dbc8c29ff404c9f3e62d67a75a`, `202d0a910100688337bd60d9dca784e028b4a98f`.
- **Verification boundary:** source read-back confirms the RPC/realtime wiring, shared button extension and test cases exist. Gradle JVM and Compose tests have not been executed for these new commits because the local Codespaces emulator cannot boot without KVM and GitHub Actions jobs fail before runner assignment. Keep the new test methods source-present but unverified until a working runner/device executes them.
- No Supabase migration, live database object, Edge Function, Auth/Storage setting, release publication or production user data was changed.

## 8 December 2026 — Reels navigation naming

- Reviewed the approved UX direction: the short-video destination is intended to be labeled Reels, while the phone bottom bar and wide-layout navigation rail used the generic label Videos.
- Changed only the visible label on `Tab.Videos` to `Reels`. The internal enum route remains `Tab.Videos`, the destination screen is unchanged, and generic video-media terminology elsewhere is preserved.
- Updated the README feature comparison/roadmap and the two-account and Home/Profile acceptance checklists to use the user-facing Reels label.
- Source commit: `e3145ce8038da7f2623e797827e34ee8dee045ae`. This is a navigation-copy consistency change; runtime navigation acceptance remains pending a working Compose test runner/device.

## 8 December 2026 — Adaptive two-pane Messages source implementation

- Added `NexoAdaptiveMessagesLayout.kt` with a wide split layout (42% inbox / 58% conversation) and a compact single-surface path. The center gutter uses the hinge-aware gap supplied by existing foldable support.
- Integrated it into `MainActivity`. The split activates only on the Messages tab at the tested 840dp default breakpoint, or 560dp for a separating book fold. The same `MessagesScreen` content lambda stays mounted in the left pane as a chat opens, preserving inbox state and its existing Realtime subscription; the right pane shows `ChatScreen` or an empty selection prompt.
- Extracted the existing Messages inbox and selected Chat callbacks without changing their RPCs or destination resolution. Notification and call-history conversation IDs still flow through `MessagesScreen`'s privacy-filtered, paginated inbox resolver. Chat opened from other tabs (Friends, Groups, Channels or member profile) remains on the existing full-screen path. Compact phone navigation remains full-screen.
- Added `NexoAdaptiveMessagesLayoutUiTest` with four Compose cases: wide selected conversation, wide empty selection, compact selected conversation and compact inbox. Removed an invalid top-level assertion import from the test source; member assertion calls remain.
- Source commits: layout helper `4d60d4534aed4ca40dee3d7a6f0a88dfec574511`; layout import cleanup `89b756bc3c68acb8e8c34f02a6bac18562e6d64f`; MainActivity integration `393d7371963c47a08da5ac2c56387df67ce8faef`; UI test `18b5615c74f9c097f60fd660bc734c1426357c3d`; test import correction `3709875fe0a403f8f747ad0539b3c0bc445079c7`.
- Updated the manual two-account acceptance checklist to include wide tablet/foldable split and phone Back behavior. No Supabase schema, migration, RPC, Edge Function, or production data changed.
- **Verification boundary:** these changes have not been compiled or executed by Gradle since the Actions runner allocation failure. Four Compose tests are source-present only; no runtime pass is claimed. Keep device visual/accessibility acceptance unchecked.

## 8 December 2026 — Root navigation selected-tab saved-state restoration

- Moved the root destination enum from private `Tab` in `MainActivity.kt` to `internal NexoTab` in `NexoTab.kt`. The enum remains a UI route model and contains no user/session data.
- Changed the selected root destination state from `remember` to `rememberSaveable`. The active primary/secondary root tab now survives Compose saved-state recreation; the account/session handler still explicitly resets the selection to Home when the session becomes unauthenticated. Transient selected conversation/member IDs remain ordinary non-saveable state to avoid restoring a potentially stale or unauthorized target after process/account changes.
- Added `NexoNavigationStateUiTest` using `StateRestorationTester` to verify that selecting Messages is retained after saved-state restoration, plus explicit stable-label assertions for primary destinations. API reference: https://developer.android.com/reference/kotlin/androidx/compose/ui/test/junit4/StateRestorationTester.
- Commits: MainActivity `95871886907c0608259a2bf8a8ba8a7ac2557c39`; enum `c2f4dad2c1df3fea3dbf14fe261d6bd3b3321d57`; test `e496289f50b860886616c8ae885869eebdb99038`; explicit assertion cleanup `b78d439b1ad583da56b1504654a6fcf3475dcb04`; final test-name cleanup `e7318925aada82c3337139500dd1a8127b534cd4`.
- **Verification boundary:** Compose source is present, but Gradle/Android test execution is blocked by the no-KVM Codespaces emulator and GitHub Actions runner allocation failure. `StateRestorationTester` only simulates local Compose saved-state restoration; real Activity/process recreation, rotation and fold posture checks still require a working device/runner. No milestone acceptance is claimed.

## 8 December 2026 — Messages drawer unread badge

- Added the same `formatNexoUnreadBadgeCount(messageUnreadCount)` badge to the navigation drawer's Messages item. It shares the top-bar total, shows no badge when there are no unread messages, and caps the visible label at `99+`.
- MainActivity commit: `0caf474f4715d74753e9ad6959a8c36e5c102b2a`. Reuses the existing authenticated RPC/realtime state; no additional backend request or schema change. Runtime UI verification remains pending.

## 8 December 2026 — Primary and drawer navigation route contract

- Added `NexoPhonePrimaryDestinations` (Home, Friends, Reels, Groups, Profile), `NexoDrawerSecondaryDestinations` (Discover, Channels, Messages, Notifications, Settings) and the complete drawer route set (including the intentionally shared Profile entry) alongside `NexoTab`.
- Replaced duplicated bottom-bar/navigation-rail route literals in MainActivity with the primary route list. Each drawer NavigationDrawerItem is now conditionally driven by the relevant drawer route set. This makes the five phone slots and drawer-only secondary routes explicit in one source file.
- Added JVM tests asserting exactly five unique primary destinations, the exact secondary drawer set, the full drawer set, and no overlap between primary destinations and drawer-only secondary routes.
- Source commits: navigation model `c2b91441c603f3120b9e68e8ba01f2872db58e85`; MainActivity wiring `3772b36acbd8054abe52e7a40ec72db51503e9a4`; formatting cleanup `31b8b6f675f7abd78cb6531d54297e31882894d4`; unit tests `14a7d68ca92314048873364aea56d3d67ecb879a`.
- **Verification boundary:** route model and wiring were read back from current `main`; JVM test source is present but has not been executed for these commits. The M1 source items are implemented; runtime bottom-bar/drawer, deep-link and Back acceptance is still pending device/test execution.

## 8 December 2026 — Final raw Material TextButton migration in Messages and Stories

- Source review found three remaining exact raw Material `TextButton` call sites in `MessagesScreen.kt` (call-history Refresh, per-call Chat navigation, and Close) and two in `StoriesComponents.kt` (Story reaction and owner-only view-count). Other search results were already `NexoTextButton` calls.
- Replaced those five call sites with the shared `NexoTextButton`; kept call callbacks, enabled states, custom content padding (Story reactions 3dp / view count 6dp), reaction accessibility content/state descriptions, and labels unchanged.
- Commits: `fc48b66c1a9209e458e6e11e5d1c387352354fc8` (MessagesScreen) and `ae41a6b887f5879338b35e9be0c1cb598787ad3a` (StoriesComponents).
- No new test method was required for this wrapper migration: `NexoTextButton` already has design-system UI coverage; the screen-specific flows remain subject to the existing device/Compose acceptance suite. Current Gradle build and runtime verification remain pending.

## 8 December 2026 — Moderation report cards moved to NexoSurfaceCard

- Repository source scan found two remaining exact raw Material `Card` usages outside the shared design system: the comment moderation report item and the content moderation report item.
- Replaced both with `NexoSurfaceCard`, preserving `Modifier.fillMaxWidth()`, `MaterialTheme.shapes.medium`, `MaterialTheme.colorScheme.surfaceVariant`, and `NexoElevation.card` (1dp). Removed the now-unused direct `Card` and `CardDefaults` imports.
- Commits: comment moderation `d09ab12514ff264e461a5374056727e1b4ca154a`; content moderation `7d13722c14c5505814669c83c0f2b53b288c8c4b`.
- Together with the raw TextButton conversion in Messages/Stories, current source-search results put raw Material Card/Button/OutlinedButton/TextButton/HorizontalDivider implementations in `NexoDesignSystem.kt`; active screens use shared wrappers. No app logic, data access, Supabase RPC or backend behavior changed.
- **Verification pending:** source changes have not been compiled or tested for this commit range because the Codespaces emulator/Actions runner remains unavailable.

## 8 December 2026 — Shared icon-action audit and loading-state support

- Extended `NexoIconActionButton` with `loading` and `loadingDescription`. While loading, it disables duplicate taps, replaces the icon with `NexoInlineProgressIndicator`, and exposes the original action label plus an accessible loading `stateDescription`. Existing badge and 48dp touch-target behavior remains supported.
- Added Compose test `iconActionButtonExposesLoadingStateAndDisablesDuplicateAction`, checking the exact action label, disabled state, accessible loading state and progress semantics. Test source present; not executed.
- Migrated standard icon-only actions to the shared component across MainActivity (Alerts badge), Friends, Messages, Notifications, Groups, Settings saved-account removal, member-profile back, legal-screen back, media viewer close, profile-album back/options, Story delete/close/previous/next, video-preview close, and LiveFeed post/comment/media actions.
- Migrated Chat header back, audio/video call, search toggle, conversation options and refresh, plus message-search run/close, voice-record discard/send, attachment picker, record/stop voice, and text-message send. Loading states for search/upload/send use the new shared loading API; microphone permission and audio recording behavior are unchanged.
- Remaining direct `IconButton` source in ChatScreen is limited to its custom sticker-picker glyph and embedded audio-player play/pause control; NexoVideoPlayer retains its custom play/pause control. These stateful controls were inspected and left specialized rather than flattening their interaction into a generic icon-only action.
- Source commits: `0f652c0f394fe96da0b242b5710a0ed5d92505cf` (shared loading-capable icon action); `ea4539ae074e7366b11f037229a32e2be202da51` (loading accessibility UI test); `65c0b704a89697d4d70b5cbf093ec3210a8eedda` (Friends); `06afd30defb6af3b56fd195115d69b5e297d530d` (Messages); `fb59878d7c86b0c070f69ad4253c2d33641cfe9b` (Notifications); `ae7143ebb66e427f84729cd5d18e754491b4e5f5` (Groups); `f8595d8ac5131ffc0270ba0ac4189c24106baad6` (Settings); `246a0505b712c7ba01641b4a11ae26a8ab36f2ed` (member profile); `b638fde106acadea4df574b4af309faf58121fab` (Legal); `d7b5b8ecfc52a170bb479eab3036a280f3b560e6` (MainActivity); `d861ad97637329efedc3cc3ecc8c35e84236d5fb` (ImageViewer); `63fe43d6d6bcf7aff79ae061720e11dcd27c579a` (ProfileAlbums); `945f1c57f0e2f5f30ffca3aa726b44508e846304` (Stories); `0e985b0e5a535fb1f27afe1ee12730c06739e993` (VideoPlayer); `cc0b14c34c19cb8b45353f58c86ad2a9fc27c6f5` (Chat header); `33ab798ee2aa7b965f6bbb7f08e873d8f51a43e4` (LiveFeed post options); `856821df4d99b93d4b37e6b56de6b3f3a8af2c38` (LiveFeed compact media/comment actions); `2400f3da4ad78257abafa5de1abcf972dfed9c9d` (Chat search/upload/send).
- **Verification boundary:** source read-back confirms the migrated call sites and new loading test source. Gradle/JVM/Compose execution remains pending because the Codespaces emulator cannot boot without KVM and GitHub Actions fails before runner assignment. No runtime pass is claimed.

## 8 December 2026 — Top-bar Search focus handoff

- MainActivity's Search action previously navigated to Discover without focusing any input. Added a one-shot `focusDiscoverSearch` flag; the Discover route receives `focusSearchInitially` and clears the request after focus has been requested.
- `DiscoverScreen` now attaches a remembered `FocusRequester` to its privacy-filtered member search TextField and requests focus for the top-bar entry path. Navigation from the drawer remains unchanged and does not force the keyboard open.
- Added `NexoDiscoverUiTest.topBarSearchRequestMovesFocusToDiscoverMemberSearch` using injected local load/search callbacks; no Supabase requests or mutations are introduced by this test.
- Commits: Discover screen `f3658fbea21bdfdcad157b1cf38bc092ad4c6d6b`; MainActivity `fcbe3d71e52e1b3cb8f012d1a021ea8253e1d782`; Compose test `b772c2807a532f100653838a0fc2dcfb48565045`.
- This is an entry-point usability improvement to existing member search, not completion of the planned global search index across posts/groups/Pages/Marketplace/hashtags. No schema or backend contract changed. Compose execution remains pending.

## 8 December 2026 — Membership-scoped group search

- Added a live local filter to the My groups list using only the `GroupRepository.loadMyGroups()` results already visible to the authenticated member. Match is case-insensitive across group title and description; no new network query, search index, table, RPC or membership broadening is introduced.
- Added the same search field to the wide split My groups pane and the compact My groups view. The Invitations pane remains separate and is not filtered by the group query. Wide layout reports matching/total counts; an empty filtered result shows `No matching groups` rather than the no-groups onboarding state.
- Added Compose test source for title/description matching and no-match state. Commits: GroupsScreen `6eb5f46e089618ac2c2a5877c41b8d60b37f8902`; UI tests `5f1c1c03795537c684b8f943341b9b17fad32eec`; removed the invalid top-level `assertDoesNotExist` import in `ea85880a1ba7fb55a6cad4af7e690dcac900f728`.
- No backend or database change. The unified global search across people, posts, groups, Pages, Marketplace and hashtags remains incomplete; this feature searches only groups the current member already belongs to.
- **Verification boundary:** source and test source were read back from current `main`; Gradle/Compose execution remains pending the current runner/device blocker. No runtime test pass is claimed.

## 8 December 2026 — Local friend search in group management invitations

- Added a search field to the admin/member-authorized `Invite friends` section in `GroupManagementDialog`. It filters only the already-loaded `FriendsRepository.loadMyFriends(limit = 100)` result and matches first name, last name, combined full name and username case-insensitively.
- The invite candidate helper first excludes existing group members and pending invitees, then applies the text query. The source is still the authenticated member's own friend list; the search does not expose non-friends or issue another network request. Existing `GroupRepository.inviteMember` RPC and all current confirmation/action flows are unchanged.
- Shows `No friends match that search.` separately when friends exist but the local query has no result. Search control disables while a group operation/reload is in progress.
- Added `NexoGroupInviteSearchTest` with three JVM tests for eligibility exclusions, full-name/username matching and no-match results. Commits: GroupsScreen `3eee59bbd6e8cec342372ac4967dbe85894f0c0a`; helper `4c26b031ca488352d38e2711ea5c0c348f166b82`; tests `7d264935ddd1244d697d23d565bab57ceb3b1edc`.
- **Verification boundary:** source and test sources have been read back from current `main`, but the JVM suite has not been run for these commits. No backend schema/RPC or production data changed.

## 8 December 2026 — Discover keyboard Search submission

- Configured the Discover member-search `OutlinedTextField` with `KeyboardOptions(imeAction = ImeAction.Search)` and a `KeyboardActions.onSearch` callback. It invokes the same existing `searchMembers(loadMore = false)` path as the visible Search Members button, respecting empty/loading/loading-more guards, then hides the software keyboard.
- Added `NexoDiscoverUiTest.memberSearchImeActionRunsSameSearchAndShowsResults`, with an injected local search callback that verifies the exact entered query and resulting empty state. No Supabase call or mutation is added by the test.
- Commits: DiscoverScreen `255388313cdc9aae3d944cc1185256ae17446b35`; test `d860dad22ee911a6d239a1e9c1ea8564bdc49570`.
- This improves the existing privacy-filtered member search only; it does not complete global search across posts, groups, Pages, Marketplace and hashtags. Compose execution remains pending the runner/device blocker.

## 8 December 2026 — Notification and conversation read-state accessibility

- Added `stateDescription` to the clickable notification-card semantics: `Unread notification` or `Read notification`, derived from the current `readAt` state. Existing visual styling, notification-open action, nested mark-read/unread and delete buttons remain in place.
- Added `stateDescription` to clickable Messages inbox rows: exact count such as `4 unread messages`, or `No unread messages` when read. The existing open-conversation click label/role and nested conversation-options button are retained.
- Added Compose assertions to `NexoNotificationsUiTest.notificationRowAnnouncesReadStateToAccessibility` and `NexoMessagesInboxUiTest.conversationRowAnnouncesUnreadCountAndReadState`.
- Source commits: NotificationsScreen `5f0cbb860eb01258e67c942aeac9f26f13617087`; MessagesScreen `acf47d5838151d1a9cdbd9462a382aa6e6515482`; notification UI test `14b63691ed65fce79be4febd1b8f481f730a5219`; inbox UI test `b20d24b5feec6dfa08d4d67e3e2fd5bb3d0d8282`.
- **Verification boundary:** semantics and test sources were read back from `main`; Compose instrumentation has not executed because the Codespaces emulator/Actions runner blockers remain. No runtime pass is claimed.

## 8 December 2026 — Owner-reported Codespaces build and phone update checkpoint

- The owner confirmed that the Codespaces build completed successfully and the app was updated on the phone.
- The message did not include the exact source SHA, APK version/version code, build command output or APK artifact details. This is recorded as an owner-reported successful build/install checkpoint; the exact-version `Latest verified build` table is not advanced and no SHA/version is inferred.
- This confirmation predates the subsequent My Friends local-search commits in this execution log. Those newer commits still require a fresh Codespaces build and test run before being considered compiled/installed.


## 8 December 2026 — Privacy-scoped local search in My Friends

- Added a search field to `FriendsScreen` with an injectable page loader for UI tests. Filtering is local and operates only on rows returned by the existing authenticated `FriendsRepository.loadMyFriends(limit, offset)` pagination.
- Added `filterNexoFriends` to match first name, last name, combined full name, username, city and hometown case-insensitively, while preserving the server-provided row order. The screen shows the match count against loaded rows, distinguishes no loaded matches from the no-friends state, and keeps Load more available so users can extend the searchable set page by page.
- The search does not issue a new search RPC, expose non-friends, change RLS/privacy filtering, or change any relationship/message actions. The search field's supporting text explicitly states whether more pages remain to search.
- Added four JVM cases for blank-query ordering, first/last/full-name matching, username/city/hometown matching and no matches. Added three Compose cases for loaded-row filtering, hometown/city filtering and extending the search through the existing paginated loader.
- Source/test commits: FriendsScreen `ac0e7bebd51704fc0bb7edd688bef19d15735957`; helper `68833b3939e253c01faf960421172572d3fd8eef`; JVM tests `77a0d4c595d73009af14c81138a094c2012c7531`; Compose tests `3e94601dc323b467658f07343018b9df27e0627f`; dynamic scope text `5016b4b8377ee9d507be49eba2811a91bfcce2a9`; Compose assertion/import cleanup `6bbc412f409b64ec5f99cc5139af039ff07661ce`; missing `testTag` import fix `a09774c9f56e76a113927f016dc09e9d390cd9fa`.
- **Verification boundary:** current-main source read-back confirms the search helper, screen integration, loader injection and seven test methods. They have not been executed by Gradle/Compose. Your successful build confirmation occurred before these commits, so do not treat this batch as built or installed. No Supabase schema, migration, RPC, Edge Function, production configuration or data changed.

## 8 December 2026 — Local search for member-profile Friends/Followers/Following

- Reused `filterNexoFriends` in the other-member profile relationship-list dialog. The Friends, Followers and Following lists are still loaded through the existing target-user RPCs and pagination; search applies only to returned rows, so it does not widen the viewer's access or issue extra requests.
- Added a list-specific search label and page-aware supporting text, a distinct `No loaded ... match` state that retains the Load more action, and relationship-type-specific empty-state text (`No followers`, `No following`, or `No friends`). The query resets whenever the viewer opens or switches relationship list type.
- OtherUserProfileScreen commit: `a16f2188c916ce83dc66f0f6f06100eeff817c9c`. The shared filter logic is covered by the four `NexoFriendsSearchTest` JVM cases and the My Friends screen has three Compose cases; a dedicated Compose test of the member-profile dialog itself has not yet been added.
- No backend/RPC, migration, privacy rule or data change. This commit was made after the owner's earlier successful Codespaces build/phone update; it still needs a fresh current-main build and test run.

## 8 December 2026 — Inbox search pagination remains available during filtering

- The existing `MessagesScreen` search filtered only the currently loaded conversations and hid the Load more control whenever the query was non-blank. This meant users could not search later pages without clearing the query.
- Extracted `filterNexoConversations` to match the loaded participant/conversation label, recent message preview and conversation type case-insensitively. Search helper preserves source ordering and never queries beyond the authenticated inbox summaries already returned by `MessagingRepository`.
- Clarified the search field as `Search loaded conversations or recent messages` and added page-aware supporting text. Load more is now available under matching rows while a search is active; when the current page has no match but more server pages exist, the empty state retains a dedicated Load more conversations action. A query remains active while subsequent pages are appended.
- Added three JVM tests for blank-query order, name/message matching, conversation-type and no-match behavior. Added two Compose tests for local participant/message filtering and finding a matching conversation on the second page without clearing the query.
- Commits: MessagesScreen `db08af14e030175ba22a3fb38d70c26f7aabcaf4`; helper `b50094a133fdd668490d5ed1b186144d78e17be3`; JVM tests `18542cbca20f0e37500f71e6b08158f474f8c710`; Compose tests `cb3f5e50c550900d3b9fa1e816e43191f3bf78d7`.
- **Verification boundary:** current-main read-back confirms the helper is wired into the inbox, search field/test tag, load-more actions in both matching and no-match states, and the five new methods in this batch (three JVM and two Compose). Gradle and Compose have not run for these commits. The owner's successful Codespaces build/phone update was reported before the My Friends, member-profile relationship and inbox-search commits; current main must be rebuilt. No Supabase schema, RPC, migration or production data changed.

## 8 December 2026 — Member relationship dialog extraction and Compose search coverage

- Extracted the member-profile Friends/Followers/Following dialog surface to `NexoMemberRelationshipListDialog.kt`, leaving the owning `OtherUserProfileScreen` responsible for the existing authenticated list loaders, query state, list-type reset, pagination and retry callbacks.
- The dialog component owns the local search field, type-aware empty-state text, page-aware no-match state and Load more button. The filter only sees the list rows already returned by the target-member visibility-filtered RPC; no additional network call or access broadening was introduced.
- Added two Compose tests to `NexoProfileUiTest`: (1) filter a loaded member list by location/hometown and retain the matched row; (2) display `No loaded followers match` and keep the Load more callback active while more pages are available.
- Read-back caught two source wiring issues and fixed them before handoff: added a stable `member-relationship-search` test tag and the missing `foundation.layout.padding` import in the extracted component.
- Commits: OtherUserProfileScreen extraction `a8510c82f192551eae51fd2586e534da57351d33`; new dialog component `55e3eb0c99d56648b69c358a2648766bb1a8f8a6`; profile Compose tests `a3a88fbf7d8d702297f14c374f47795dd1f542d0`; test-tag fix `4dce13bd71bbbcda27cce246a34b824faed7fe97`; missing `padding` import `cd241b4181958c1e906cb668749a423e67128057`.
- **Verification boundary:** current-main source read-back confirms the extracted dialog, parent-state callbacks and two Compose tests are present. Gradle/Compose have not been run for these commits. The owner-reported successful Codespaces build/phone update occurred before this batch. No Supabase schema, migration, RPC, production configuration or data changed.

## 8 December 2026 — Story viewer position and final action accessibility

- Extracted `NexoStoryViewerNavigation` so the viewer's previous/next controls and position label share one semantics contract.
- Added an explicit `contentDescription` of `Story X of Y` to the position text. The forward icon now announces `Next story` while another story exists, and `Close story viewer` on the final story because that action dismisses the viewer. Existing callbacks remain previous/index increment/final dismiss; first-story Previous remains disabled.
- Added `NexoStoriesUiTest.storyViewerNavigationAnnouncesPositionAndLabelsFinalCloseAction`, verifying the position, intermediate Next callback, final Close label and dismiss callback.
- Commits: StoriesComponents `efc1dafe5b9856c7f5f45f390a2a0130297e7d8b`; Compose test `d828f84e722c85b997791492353f165c543a085b`.
- **Verification boundary:** source and test source were read back from current `main`. Compose test execution and physical TalkBack review have not run. No story loading/view tracking or backend behavior changed.

## 8 December 2026 — Story interaction failure live-region and retry coverage

- Replaced the Story viewer's ordinary red `Text` for reaction/private-reply interaction failures with the shared `NexoInlineError`, ensuring the failure is announced through its polite live-region semantics.
- Added optional dependency-injection callbacks to `NexoStoryViewerDialog` for reaction-summary load, reaction toggle, reply load and reply send. Defaults call the same existing `StoriesRepository` methods with the same arguments/return contracts; production behavior is unchanged. The callbacks allow the viewer's action state and failure recovery to be tested without Supabase credentials.
- Added `NexoStoriesUiTest.storyReactionFailureIsAnnouncedAndCanBeRetried`: the injected action fails once, the rendered error is asserted as a polite live region, a second reaction succeeds, the error clears and the aggregate reaction semantics update.
- Commits: initial shared-error/injection `19fb7c6c3f5fb14eb7911ed1e0155c84043e80ed`; corrected reaction/reply call-site wiring `82ed3660d35ae31f10198e7ba8a083b68f443d51`; Compose test `1084bf7581d2e55f9f48374e0743a24bf2ff231c`.
- **Verification boundary:** source read-back confirms the default repository bindings, injected call sites and live-region test source. No Gradle/Compose run has occurred for this change. No RPC signature, SQL migration, security policy, production data or story payload changed.

## 8 December 2026 — Remaining Friends, message-request and Story transient error announcements

- `FriendsScreen` now renders its transient list/relationship error card message with `NexoInlineError`, preserving the existing `errorContainer` card and `onErrorContainer` text contrast plus Dismiss action.
- `MessagesScreen` now renders only failed message-request actions through `NexoInlineError`; successful request feedback remains the original primary-colored body-small text. This covers failed block-after-decline outcomes and other request action failures.
- `StoriesComponents` now renders the non-blocking `This story view could not be recorded.` status through `NexoInlineError`, retaining its previous `onSurfaceVariant` tone while announcing the failure. Story reaction and private-reply failures were already migrated in the immediately preceding entry.
- Added Compose assertions: `NexoFriendsSearchUiTest.friendLoadFailureIsAnnouncedAsPoliteError`, `NexoMessagesInboxUiTest.failedBlockAfterDeclineShowsPartialCompletionClearly` now asserts `LiveRegionMode.Polite`, and `NexoStoriesUiTest.storyStillOpensWhenViewTrackingFails` now asserts the view-tracking notice is a polite live region.
- Commits: FriendsScreen `d9701a3da5dac9778897f83ed3fa3fce42be4312`; MessagesScreen `e3dd65b56f06eb12507e2b1ecefd5c511c1641f8`; StoriesComponents `097900f9961993c01371be768ecdfe9c8f4a82c8`; Friends UI test `d8d4a43ccc9a74412e16ae3ed0ca2c7fdc41eab5`; Messages UI test `0932913feb2242e29e3386039913c9d62d2f8bff`; Stories UI test `0f2157924e706ee2cb076a0ff60a50119fb04eb1`.
- **Verification boundary:** source read-back confirms the three screen paths and three assertions exist. Gradle/Compose tests were not run for these commits; the previous owner-reported successful Codespaces build/phone installation predates them. No backend/schema/privacy behavior changed.

## 8 December 2026 — Discover pagination query consistency and duplicate-row protection

- Fixed a query/result mismatch in DiscoverScreen: page requests now use the normalized query associated with the active result set rather than the editable TextField value. Editing the field displays which query the current results represent and hides the stale Load more control until the user starts a new search.
- Retry of a failed later page remains bound to the active query, even if the field has since been edited or cleared. A new search resets the server offset to zero.
- Pagination advances by the number of rows returned by the server, not the number of unique rows displayed. This avoids an offset stall when server pages overlap.
- Added appendUniqueNexoDiscoverMembers so overlapping pages and duplicate IDs within one page are filtered before they reach the LazyColumn, preserving unique stable item keys and the server's first-seen order.
- Added three JVM tests for within-page duplicates, overlap with already-loaded members and empty pages. Added Compose tests for keeping next-page requests on the original query/offset and for hiding stale pagination/resetting offset after the query changes.
- Commits: Discover query pinning `00333b77bc08aa136edbd007a1ad30664bee7ccc`; pagination helper `aa9affb25a6f4f5e51df56dcd01b6a0c1187d2b3`; JVM tests `aa26e682ffee2a295a81822cab47f75ea26b8c04`; results-list test tag `c1fa670aebcd38f99ed595fadc514c407894535f`; active-query retry fix `a6188b3e6f0e25713debd9dc41cbf21c2edf28dc`; Compose tests `0506600391f9e05d07faf33d1dcfb2867f32c637` and `a1c1e95e30363a20c131d85a090e7f524a29e06a`.
- **Verification boundary:** source and test files were read back from `main`. No Gradle/JVM/Compose suite, Codespaces APK build, emulator run or phone install has been performed for this batch. No Supabase schema, RPC, migration, privacy policy, production configuration or data changed.


## 8 December 2026 — Discover change Actions runner recheck

- APK Build #1845 / run `48034525095` failed in job `147367767246`; Compose UI run #100 / `48034525176` failed in job `147367768300`.
- Both workflow jobs returned `steps=null`, and the separate step endpoint returned empty arrays. Job log download returned `BlobNotFound`; there is no runner annotation to identify the precise cause.
- Neither workflow reached source checkout or any Gradle, JVM, Android compile, emulator or Compose test command. These runs do not test or reject the Discover changes.
- Diagnostics added to `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`. Codespaces build/phone verification is still pending for the new source snapshot.


## 8 December 2026 — Accessible avatar fallback names

- Updated NexoAvatar so a member's supplied display name is exposed to accessibility services when the avatar displays initials rather than a photo. The same label is applied to the fallback icon and to initials shown while a remote image is loading or after it fails; the visible circular initials/photo treatment is unchanged.
- Extended the existing shared design-system Compose test to assert that a photo-less avatar exposes the full display name while retaining the visible initials and stable test tag.
- Commits: implementation `3d6b19fa3c84b36bdaa27c913144eb302e32b6dd`; Compose assertion `66373b933e0a12f617a102b16b03b45260fbd606`; formatting follow-up `ca64ab2e065fcdfe07356127bee7b8e90662a7cd`.
- **Verification boundary:** source/test read-back only. The Android compiler, Compose test suite and physical TalkBack behavior have not been run for this change. No profile-photo URL, Storage authorization, backend query or privacy behavior changed.


## 8 December 2026 — Avatar accessibility Actions runner recheck

- Avatar fallback source/test commits triggered APK Build #1848 / run `48034938462` and Compose UI run #103 / `48034938423`.
- Jobs `147369198480` and `147369198370` both completed as failure with `steps=null`; separate step lookups returned `[]`. No job logs were supplied.
- Neither workflow reached checkout, Gradle, Android compilation, emulator startup or Compose tests. This is another pre-step workflow failure and does not test/reject the avatar change.
- Recorded the run IDs and evidence boundary in `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`.


## 8 December 2026 — Avatar accessibility-label fallback hardening

- Hardened the shared NexoAvatar accessibility label: an explicit `contentDescription` is used only when nonblank; otherwise the trimmed display name is used; if both are blank, the component announces `NEXO member`.
- Applied the same resolved label to the remote image semantics, initials fallback, loading/error placeholders and fallback icon. This prevents empty screen-reader labels while retaining the visible `N` fallback for an empty display name.
- Added Compose cases for fallback-icon labels and blank display-name fallback in addition to the existing initials label case.
- Commits: implementation `8aaac08c87cad1969a90d4772a3ce9950985132b`; Compose tests `837bbb704e02339f20eb213a746badd6a080d187`.
- **Verification boundary:** current-main source/test read-back only. Gradle, Compose test execution, and physical TalkBack acceptance have not run for this change. No backend, Storage, profile privacy or data behavior changed.


## 8 December 2026 — Avatar accessibility-label runner recheck

- The NexoAvatar non-empty accessibility-label hardening and its new Compose cases triggered APK Build #1850 / run `48035583631` and Compose instrumentation run #105 / `48035583411`.
- Jobs `147371385567` and `147371384501` completed as failures with `steps=null`; independent step lookups returned empty arrays. No job log URL was provided.
- Neither workflow reached checkout, Gradle, compilation, emulator boot or Compose test execution. The run state does not test or reject the avatar changes.
- Detailed evidence was added to `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`. Build/JVM/Compose and device verification remain outstanding for the current `main` snapshot.


## 8 December 2026 — Avatar custom-label normalization

- Explicit non-empty `contentDescription` values passed to NexoAvatar are now trimmed before being exposed. The normalized custom label still takes precedence over displayName; blank custom labels fall through to the display-name/generic-label chain.
- Added a Compose regression asserting whitespace around an explicit avatar label is removed and that the explicit label is available to accessibility services.
- Commits: implementation `6adcfff94cc2108e97df8fd023deffd24c422a6f`; test `c531aeea1058068be667d60f401ec3dd3b1829a1`.
- Verification remains source/test read-back only; Android compile, Compose execution and TalkBack/device checks are pending.


## 8 December 2026 — Normalized avatar label Actions recheck

- Avatar label normalization triggered APK Build #1852 / run `48035776334` and Compose UI run #107 / `48035776171`.
- Jobs `147372041769` and `147372042033` returned `steps=null`; separate step queries returned empty arrays. Neither run reached checkout, Gradle, compilation, emulator startup or Compose test execution.
- The failures are pre-step workflow failures and do not test/reject the code. Evidence was added to `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`; Codespaces build and device verification remain outstanding.


## 8 December 2026 — Home Feed failure reporting to Crashlytics

- Instrumented both failure outcomes in `LiveFeedScreen.loadFeedPage`: repository `Result.failure` and thrown exceptions now call the shared diagnostic bridge with the actual Throwable. The detail is built by `buildNexoFeedFailureDetail`, which allowlists the five supported feed scopes and a refresh boolean.
- Instrumented Home Feed post creation/draft upload/publish failures with `post_publish_failed`. Detail is built by `buildNexoPostPublishFailureDetail` and contains only media count (clamped to 0–10) and a background-selected boolean. No post body, filenames, URIs, signed URLs, storage paths, account identifiers or raw exception messages are added to diagnostic details.
- The existing bridge sanitizes exception messages/causes while retaining stack traces, records a local event and Crashlytics breadcrumb, and issues a separate non-fatal only when an actual Throwable is supplied.
- Added two JVM tests for feed-scope allowlisting and bounded post metadata. Commits: feed/post call-site changes `d10523647c62bc5ac5f5eb234102da340c96f1f8`, string interpolation repair `a60cbe7f109fffc91e343d5b6aa73465781eb9a9`; helper `f78bd8051d106bbf80a4c6d8370eff4ed2202c7f`; helper call-site wiring `9c02b628526c99087d6d384a9f125d803cb6fa9c`; JVM cases `12e87813fc3dad33967a3fb89966f8769ea4336c`; formatting `227fc6983cbf766dce39f1342cc212ace1f3d87d`.
- Updated `docs/CRASHLYTICS_VERIFICATION.md` to distinguish breadcrumbs from non-fatal issue reporting. The Firebase project/app wiring remains source-configured; dashboard receipt is still owner-device verification and is not claimed here.
- **Verification boundary:** GitHub source/test read-back only. The latest APK and Compose workflows failed before the first step (see runner diagnostics); Gradle/JVM/Compose tests and the in-app Crashlytics dashboard delivery check have not run for these commits. No Firebase project configuration, collection setting, backend schema, notification or production data changed.


## 8 December 2026 — Discover public broadcast-channel search

- Extended `DiscoverScreen` with People and Public Channels categories. The existing member path remains on `nexo_discover_members`; the new channel path reuses `ChannelRepository.discover` and the existing `nexo_channels_discover(text, limit, offset)` SECURITY DEFINER RPC.
- Added `ChannelRepository.discover` offset support and clamps limit/offset to the existing RPC contract. The screen uses 20-row pages, pins pages/retries to the active query, hides Load more if the query field is edited, advances by the returned server page size, respects the RPC's 5,000 offset ceiling and de-duplicates overlapping conversation IDs.
- Added public channel cards with description/follower count, Follow through the existing `nexo_channels_join` RPC, and Open channel action. MainActivity routes the selected channel into the existing Messages/channel conversation path; no channel tables are queried directly from Discover.
- Security boundary reviewed against `20261202104816_nexo_broadcast_channels.sql`: the existing discovery RPC requires an authenticated active account, selects only public channel settings, and excludes channels whose active publishers are blocked by the viewer. No subscriber identity or private group is returned by this screen. No new RPC, migration, table, Storage rule or grant was added.
- Added `appendUniqueNexoBroadcastChannels` and three JVM cases for within-page duplicates, overlapping pages and empty pages. Added two Compose cases for public channel search/follow/open and page/query consistency. Existing People search test labels and empty state were kept compatible.
- Commits: repository paging `318b4349721daec5488c7ecc7aab1cf865590671`; dedup helper `a86fb7eeda14cb358157622db222be8cc67c43dd`; JVM tests `eb25716712560d0ea1d900495ecf41178dfe19cd`, `e81c021820acb0bf37990534da11ae0cb0baea69`; Discover screen `56102fdc0b8b73f41feb92b742cabcd6f8ce8efd`; MainActivity route `eddde395d432d7a8dd710ec0cf76372a5de92297`; initial Compose coverage `af9641e840e99743c4b9950d5f8824f53c18febc`; Long literal test correction `32157efb833942d89eb85d6b762c5fe4505d437d`; offset cap `d82a1e8f18e74fd96d26b8dac41bb9c1c986b441`; scroll-to-sentinel correction `23734f197db00f74ba18d3534060ec9b70e09574`; compatibility labels `6531c6a6f19973df140d5be2789fa11fbb4c2060`, People test labels `04f539ab25642fd6ca0228dfddb23cf2939af10c`.
- Documentation: `README.md` adds Discover People + Public Channels progress and retains the remaining entity types as open work; `docs/FEATURE_SCHEMA_GAPS.md` records the existing RPC's authorization boundary and the missing cross-entity contracts.
- **Verification boundary:** source and test files were read back from `main`; no Gradle/JVM/Compose execution, APK build, emulator, physical device or two-account blocked-publisher acceptance was performed in this batch. All test cases remain source-only until the owner runs the Codespaces build and the instrumentation suite. No live Supabase data was queried or changed.


## 8 December 2026 — Discover channel-search Actions runner recheck

- Discover People + Public Channels commits triggered APK Build #1870 / run `48042181780` and Compose UI run #125 / `48042181824`.
- Jobs `147394054187` and `147394054124` completed as failures with `steps=null`; independent step lookups returned empty arrays. No workflow command executed.
- This is a pre-step hosted-runner failure; it does not provide a Kotlin compile or Compose test result. Run IDs and evidence boundary were added to `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`.
- The user plans to run the Codespaces build later; do not wait on that gate to continue safe source work, but keep all new features marked unverified until then.


## 8 December 2026 — Discover category-specific presentation follow-up

- Moved the People/Public Channels category selector directly below the Discover introduction so a long friend-request list does not hide the category control.
- Contact QR actions and incoming friend requests now render only while the People category is selected. The Public Channels category shows channel discovery without unrelated friend-management sections; the search title and introductory copy update with the selected category.
- Added a Compose regression verifying the People request section is initially visible and disappears after switching to Public Channels. The fixture's missing list closure was caught during source read-back and fixed before handoff.
- Commits: People-only section guard `9b0a7a05296d7ef417ddf0c9c32098db6e5c1dd0`; category UI test `5e90d628625a378589c24b4f8b1ebb8feb32d4a2`; fixture correction `2b6675cf97ad09b675b4095c375479b42b3632cb`; category-specific intro `87d423de49e269a731b5c321c1f6441f301b054e`; selector reposition `e7bc968117a39d2de69f1a4b1b3e07eb113b9f49`.
- **Verification boundary:** source and test syntax/structural read-back only; Gradle/JVM/Compose execution, APK build and device behavior are still pending. No database or production state changed.


## 8 December 2026 — Discover category UX Actions recheck

- Category selector and People-only section changes triggered APK Build #1875 / run `48042723734` and Compose UI run #130 / `48042723636`.
- Jobs `147395920501` and `147395920472` completed with `steps=null`; independent step lookups returned empty arrays. No workflow command ran.
- These are pre-step hosted-runner failures, not source or Compose test results. The latest run pair and verification boundary are recorded in `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`.


## 9 December 2026 — Profile timeline overlapping-page pagination hardening

- Fixed the profile timeline's offset calculation: subsequent requests now use a dedicated server-row offset, advanced by the raw row count returned by `nexo_posts_get_member_profile`, rather than the number of unique cards displayed after client de-duplication.
- Added `appendUniqueNexoProfilePosts` to preserve first-seen order and suppress duplicate post IDs within or across pages. Added overflow-safe offset advancement; a failed page does not advance the stored offset, so Retry asks for the same page.
- The existing privacy-filtered `nexo_posts_get_member_profile` RPC, pinning, audience visibility, post actions and page size remain unchanged. No SQL migration, grant, RLS policy, Storage object or production data was changed.
- Added four JVM tests for overlapping/within-page duplicates, offset advancement by server row count, empty-page behavior and integer overflow. Added one Compose regression that returns posts 11–30 after posts 1–20 and checks that the new tail item renders without breaking the server offset.
- Commits: timeline integration `cd1e351590838495615345726ff7125ae8340002`; helper `2f14037ee8b21d0e8f38ed1a94662f2629b9424e`; JVM tests `82cad9fdad8831112118c161414a232f293a7f28`; Compose tests `aafcb3600ccb8be07e9c09245b3ad8ee5d378996` and offset assertion `ae5e404477e3ce7f9f8164128ec2e61706a0fc45`; state declaration repair `b6931ce97309b8da203ffee67fbc8f1b60771796`.
- **Verification boundary:** source and tests were committed on `main`; they have not yet been built or executed after this batch. The successful Codespaces build reported immediately before this work predates these commits. Re-run `bash ci/build-apk-codespaces.sh` and `bash ci/run-compose-ui-tests-codespaces.sh` against the current head. Physical-device/two-account profile-privacy acceptance remains pending.


## 9 December 2026 — Profile media and Reels overlapping-page pagination hardening

- Extended the profile timeline's server-row offset rule to the Photos/Videos profile gallery and the vertical Reels feed. Both previously advanced from the number of unique displayed attachments/videos after de-duplication, so overlapping server pages could request the wrong next offset.
- Added shared appendUniqueNexoItemsByKey and advanceNexoPageOffset helpers. Profile gallery pages de-duplicate by attachmentId; Reels pages de-duplicate by videoAttachmentId; profile timeline de-duplicates by postId. All three preserve first-seen order and advance by the raw page size returned by the existing RPC/repository. Failed pages retain the prior offset; successful refreshes consume from offset zero.
- Added three JVM cases for media/reel key overlap and common server-row offset progression, bringing the profile paging helper suite to seven cases. The profile timeline Compose regression also checks that a 20-row overlapping page advances the next server request to offset 40. Existing profile-media retry coverage still expects the failed offset to be retried unchanged.
- Commits: shared helper 3a858edd3d83109c1b76daf7bff3a7e423b48094; Profile gallery 57232b3346552506aa0694c8c797dc73f2d3214d; Reels 817b112ebac6080f6d2bc488cda7c7ad3ac1b1fc; JVM coverage 6ed16a4dc0d14da318a06fc7342ce455ea8c2dc1.
- Scope boundary: no SQL migration, RPC, RLS grant/policy, Storage bucket, profile privacy setting or production row changed. Existing member-media and Reels listing contracts remain in use.
- Verification boundary: current source/test changes have not yet been compiled or executed. The successful Codespaces build supplied immediately before this development batch predates these commits; rerun the JVM/APK builder and Compose emulator script against current main. Device/two-account acceptance remains pending.

### Profile Photos/Videos pagination UI regression — 9 December 2026

- Added an Android Compose regression for an overlapping profile-media page: page one returns attachments 1–2, page two returns 2–3, and the gallery must keep Load more available and request the following page at offset 4 before ending on an empty page.
- This complements the existing failure/retry test, which verifies a failed older-media page is retried at its original offset. The profile UI test source now contains 28 test methods; no Gradle/Compose execution is claimed for the new method.
- Commit: `048e784e2c281a0460c74fea21883845f5f3bf19`. README was updated to record this additional coverage.


## 9 December 2026 — Chat typing Realtime post-subscription reconnect

- Fixed a lifecycle gap in ChatScreen's private typing broadcast subscription. Previously, the reconnect loop retried a failed initial subscribe, but after an initial successful `SUBSCRIBED` state the parent coroutine waited indefinitely; a later `CLOSED`, `TIMED_OUT` or `CHANNEL_ERROR` status only updated UI state and never restarted the subscription.
- The status collector now marks when the channel has ever subscribed and completes a disconnect signal only for a subsequent non-subscribed state. The parent subscription coroutine then runs its existing cleanup (stop/heartbeat jobs, typing collector, channel removal and remote typing-state cleanup) and re-enters the existing bounded exponential retry loop. Initial JOINING/CONNECTING statuses do not trigger false retries. A cancelled Chat effect still propagates cancellation and does not reconnect after leaving the conversation.
- Added a pure `shouldReconnectNexoTypingChannel` transition helper and three JVM tests for initial connecting state, healthy subscribed state and a post-subscription drop. Existing local-draft/connection state behavior remains unchanged; no message content, user identity or conversation ID is added to diagnostic details.
- Commits: ChatScreen reconnect `7179bbc9978f6fe4fd8e9338a619905864cfd7f5`; transition helper `d4ebfa15c2f992c42d0055cd92dac251fb09e0fc`; JVM regression tests `ea631e2698df1f6a83b9f6c93dc9054e6d6ce5e1`.
- No Supabase schema, migration, grant, Realtime publication, Storage policy, call-provider setting or production data was changed.
- **Verification boundary:** this is source and JVM-test code committed to `main`, not yet compiled or executed after the user's prior successful build. Re-run the Codespaces JVM/APK pipeline for the current `main` head. Two-device network interruption/recovery and indicator visibility remain manual acceptance items.

## 9 December 2026 — Chat conversation message/receipt Realtime reconnect

- Fixed the post-subscription failure path in the direct/group Chat message-and-receipt channel. Previously, after a successful `SUBSCRIBED` event the coroutine waited indefinitely; the status collector reconciled only if the same channel later rejoined, and a channel that remained closed/timed out could leave live message and receipt updates disconnected.
- Added `shouldRestartNexoRealtimeChannel`, which suppresses retries before the first successful subscription and requests a restart only after a previously established channel leaves `SUBSCRIBED`. The channel-status collector completes a disconnect signal; the parent coroutine then runs its existing cancellation-safe cleanup for the status/message/receipt collectors and removes the old channel before entering the existing bounded 1/2/4/8/16-second retry loop.
- Tracks whether this conversation has ever subscribed. When a replacement channel successfully joins, the client reloads the server-backed conversation and refreshes receipts, recovering message/receipt changes that occurred during the outage. The existing same-channel rejoin reconciliation remains as a defensive path. Diagnostic details contain only resource names and boolean state; no message body, user identity, conversation ID or provider metadata is added.
- Added a pure JVM regression for the restart predicate (no restart before first JOIN, restart after a previously successful subscription is lost, and no restart while healthy). Existing reconnect-state tests remain in place.
- Source commits: ChatScreen reconnect `8cefe5b377d367e2a02066ac20a6a18aa350eb49`, race-safe predicate wiring `7f7d6008dc6c9a5f448ebdf755311a35b82a42f3`; helper `f085d2855376f1bbf4f852390b8a56d65bc9036d`; JVM tests `0ddd14dac30decb550f624804dddcaab2a96f4880`.
- No Supabase schema, RPC, grant, RLS, Storage policy, Realtime publication, Edge Function, call-provider setting or production data changed.
- **Verification boundary:** GitHub Build #1895 / run `48229938007` and Compose run `48229938062` both failed before runner steps were created (`steps=null`, no logs). This is an Actions runner-allocation failure, not a Gradle/compiler/test result. Re-run `bash ci/build-apk-codespaces.sh` and `bash ci/run-compose-ui-tests-codespaces.sh` on the latest `main`, then complete the two-device network interruption/recovery check. No source compilation, automated execution or device acceptance is claimed.

## 9 December 2026 — Messages inbox Realtime post-subscription recovery

- Fixed the Messages inbox lifecycle: its previous `LaunchedEffect(Unit)` subscribed to message inserts and the current member's conversation-membership updates, then waited indefinitely. A post-subscription WebSocket/channel loss could leave the inbox stale until a manual refresh or a full screen recreation.
- The inbox effect is now keyed to its authenticated remembered account ID and uses the shared `shouldRestartNexoRealtimeChannel` predicate. It starts the channel collectors before subscribing, detects only a disconnect after a successful join, completes a disconnect signal, cancels message/membership/status collectors, removes the old channel and retries using a bounded 1/2/4/8/16-second backoff.
- When a replacement subscription succeeds, it reloads the current inbox page via the existing friends/unread/conversation/message-request loaders. The existing pending-message-request exclusion, local search, archive selection, pagination and privacy-filtered repository contracts are unchanged.
- The current inbox refreshes and manual retry behavior remain available; no new polling loop or server authorization path was added. No Supabase schema, RPC, grants, RLS, Storage, Edge Function or production data changed.
- Source commit: `94f7d8d34a263da161856ce9cdcef2b64960b206`. The shared restart-predicate JVM test was committed in the prior Chat recovery slice (`0ddd14dac30decb550f624804dddcaab2a96f4880`); no new backend test or migration was required.
- **Verification boundary:** source read-back only. Android compilation, JVM/Compose execution and two-account inbox network interruption/recovery acceptance remain pending. GitHub Build #1895 and Compose run #150 failed before steps were created (`steps=null`); no Gradle/test output is available.

## 9 December 2026 — Presence observer and publisher Realtime recovery

- Fixed presence observers used by Chat, Other User Profile and the Home friend strip. The previous single private-channel subscription waited indefinitely after JOIN. Each observer now detects a disconnect after an established subscription, emits `false` so the UI does not retain a stale online indicator, removes the old channel/collector and retries with bounded 1/2/4/8/16-second backoff. A replacement private presence subscription receives the current presence state through the existing `presenceDataFlow`.
- Fixed the signed-in device's own presence publisher. Extracted the existing private-channel subscribe/track operation into `createTrackedPresenceChannel`; after its initial successful setup, a monitor watches channel status. If an established channel is lost, it is removed and recreated with the same `nexo:presence:<userId>` private topic and the same `userId`/`onlineAt` presence payload. Reconnection retries use bounded backoff and refresh last-active time after successful re-tracking.
- Presence state is guarded across the background monitor with volatile active-channel/account references. `stopTracking` clears the active account first, cancels reconnection and heartbeat jobs, then removes the channel; the existing MainActivity rule remains signed-in + foreground = publish, background/signed-out = stop. Existing privacy controls and the backend visibility rules are unchanged.
- Source commits: presence observer recovery `060f5876786ad8e1df6778407e4f5a0f91a008cb`; publisher recovery `8d982851f965ba5a02f8b1e883774fe2f0ce1316`; stop/last-active preservation `e09328bbbb8e44d2a4669e87e0507d3773dce247`. The shared pure restart predicate is covered by `NexoRealtimeReconnectStateTest.channelRestartRequiresAnEarlierSuccessfulSubscription` in commit `0ddd14dac30decb550f624804dddcaab2a96f4880`.
- No Supabase schema, RPC, RLS/grant, Storage, Realtime publication, Edge Function or production data changed.
- **Verification boundary:** current-main Android compilation, JVM/Compose execution and two-account network interruption/recovery acceptance remain pending. The latest Actions Build #1895 / Compose run #150 failed before workflow steps (`steps=null`); no Gradle or test output exists. No physical-device presence acceptance is claimed.

## 9 December 2026 — RealtimeKit network callback cleanup on UI build failure

- The call launch registers Android's default-network callback before constructing the RealtimeKit UI, so diagnostics can observe Wi-Fi/cellular transport changes during a call. The previous `RealtimeKitUIBuilder.build` exception path propagated the failure but did not unregister the already-registered callback. Repeated setup failures could therefore retain callback registrations.
- Added an atomic one-shot cleanup gate. UI/configuration construction is now inside the guarded try block and unregisters the callback if it fails; the existing `NexoCallFinishGate` normal finish path uses the same cleanup function. The atomic compare-and-set makes cleanup idempotent across duplicate/late finish signals.
- No participant token, call/session RPC, permission, microphone/camera startup configuration, RealtimeKit domain, signaling/media settings or backend state changed. Existing failure behavior still reports the sanitized UI-build failure to ChatScreen.
- Source commit: `79b1b476a40f3b30eceec1e2eb5be58b0cebb8ae`. Existing `NexoCallFinishGateTest` covers exactly-once cleanup for duplicate and racing finish signals; the new setup-failure path itself remains a source-only change pending Android/JVM execution.
- **Verification boundary:** GitHub Android Build #1900 (run `48230699046`) failed before the build job created any workflow steps (`steps=null`, no logs). This is not a Kotlin/Gradle result. The latest Codespaces APK build, JVM suite and call failure/finish device acceptance still need to run.

## 9 December 2026 — Read-only migration-ledger reconciliation recheck

- Queried the connected NEXO Supabase project metadata and migration ledger through the Supabase integration. The project reports `ACTIVE_HEALTHY`, PostgreSQL `17.12.0.002`; no SQL write/query, migration apply, schema update, grant change or production mutation was performed.
- Current live ledger: **112 rows**, latest `20261206035038 / nexo_messaging_idempotent_text_send_contract_fix`.
- Current GitHub `supabase/migrations` directory: **113 SQL source files**. The audit CSV contains 113 local source rows and 112 ledger pairs; all 112 live version/name pairs are present in the CSV, with no stale CSV ledger pair. The inventory maps 111 tracked files to live rows: **35 exact version/name matches** and **76 version/name-drift mappings**.
- Two tracked migrations still have no live ledger row: `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`. One live ledger row has no tracked source: `20261202052806 / nexo_call_lifecycle_reliability`.
- The live-only call-lifecycle history is not safe to mark reconciled: the earlier read-only catalog audit found a surviving `nexo-call-expiry-every-minute` cron job whose tracked source declaration is absent, and the original migration's full DDL/data/backfill footprint remains unrecovered. Obtain the original deployed SQL from a trusted backup/artifact or account for every side effect before any baseline/history repair.
- The posts-foundation source must not be replayed blindly: the live legacy `nexo_posts_get_feed(integer,integer)` still has a profile-lock/block visibility finding; preserve the function contract with a reviewed forward fix only after migration history is safe. The friend-request/group-invitation push migration remains pending pending isolated non-production acceptance and migration reconciliation.
- **Result:** the existing `docs/MIGRATION_RECONCILIATION.csv` inventory remains current and internally aligned with the live ledger as of 9 December. The provenance/replay gate is still open. No production database object or data was changed.

## 9 December 2026 — Incoming-call invitation Realtime recovery

- Fixed a ChatScreen lifecycle gap in the per-conversation incoming-call invitation channel. Its 5-second authenticated server refresh was a fallback only while the initial Realtime `subscribe` call succeeded: an initial subscribe exception exited the effect and cancelled the refresh job, so subsequent incoming invitations could remain undiscovered until the conversation screen was recreated.
- The 5-second reconciliation now lives outside the channel retry loop and remains active until ChatScreen leaves the conversation. The private `nexo:call-invites:<userId>:<conversationId>` channel starts fresh insert/update collectors for the authenticated participant, uses the shared `shouldRestartNexoRealtimeChannel` predicate to detect only post-JOIN loss, removes failed/disconnected channel collectors, and retries with the existing bounded 1/2/4/8/16-second backoff.
- On every successful (re)subscription the client immediately refreshes the incoming-call state, catching invitations created during a Realtime gap. Cancellation still exits and cleans up the refresh job and all collectors; broadcast-channel screens remain excluded. Diagnostic fields are static status and fallback interval only.
- No call-session RPC, call participant row, push payload, notification preference, token, SDK, permission or backend setting changed.
- Source commit: `722c00f2528b42eb8c1cb0500562dd495652281a`. The shared pure restart predicate has JVM coverage in `NexoRealtimeReconnectStateTest` (commit `0ddd14dac30decb550f624804dddcaab2a96f4880`); this wiring still requires current-main compilation/test execution.
- **Verification boundary:** GitHub Android Build #1901 (run `48231153738`) failed before its build job created any workflow steps (`steps=null`, no logs). This is not a compiler/test result. Codespaces build/JVM/Compose and two-device incoming-call interruption/recovery acceptance remain pending.

## 9 December 2026 — Initial foreground-presence publisher connection retry

- Read the current README, source tree and live/current execution record before changing code. PresenceRepository.startTracking(userId) previously attempted createTrackedPresenceChannel(userId) once. If the first private Realtime subscription failed, the method cleared its publisher state and threw; the MainActivity foreground/session effect logs the failure but has no retry loop until that effect is recreated.
- Added connectNexoPresenceWithRetry, which retries initial connection failures with a capped 1/2/4/8/16-second delay sequence. The retry index saturates at the final delay; transient failures do not stop the app's foreground lifecycle effect. CancellationException is always rethrown immediately, allowing sign-out/background/account-change lifecycle cancellation to terminate retries.
- Wired the helper only around the initial publisher-channel creation. A successful connect still uses the same private nexo:presence:<userId> topic and existing userId/onlineAt track payload. Existing established-channel reconnect monitoring, heartbeat, last-active update, and stop-on-background behavior are unchanged.
- Added JVM tests asserting repeated failures move through the configured delays and cap at the final delay, and cancellation causes no retry callback or delay.
- Source/helper/test commits: b854e5500f4fe11bb25023df201bd7a81aa70aa8, 352c644893971532549f6320c0db99ca6b4c6baa, df9f60b4f64a79e502c99b141ab7a4491980fbc5, ba319d293a22f14098da72cec047c8b4c8b8eb27, e639ef44ade82f7d0e0d1e0b1a8079e0346c995d. README and execution-log updates followed the source commits.
- No Supabase schema, RPC, grant, RLS, Storage, Realtime publication, Edge Function, dependency, or production data changed.
- GitHub verification created Android Build #1904 (run `48240316035`) and Compose UI run #159 (run `48240315747`) for the first production wiring commit; both failed before their first step with `steps=null`. One failed-job rerun of each was attempted, and both retry jobs also failed before creating any steps (`logs_url=null`). The follow-up callback-cancellation commits triggered Build #1905 (run `48240481094`) / Compose #160 (run `48240481050`) and Build #1906 (run `48240486517`) / Compose #161 (run `48240486508`). Build #1905, Build #1906 and Compose #161 also failed before steps (`logs_url=null`, `steps=null`); Compose #160 was cancelled before steps. No Gradle compilation, JVM test, APK assembly, or Compose instrumentation command ran in GitHub Actions.
- Verification boundary: source is committed on main; current-main Gradle/JVM/Compose execution and two-account foreground/offline/recovery acceptance remain pending. No Android build, emulator run, or device behavior is claimed.

## 9 December 2026 — Presence retry JVM test-discovery failure and correction

- Owner-provided Codespaces output for source `e9fd8a84e81f99fe4ed331e34c82eaba57e232a2` showed all 24 pure Deno tests passing and Android production/test Kotlin compilation succeeding, then `:app:testDebugUnitTest` failing with `NexoPresenceConnectionRetryTestKt > initializationError` (244 tests completed, one failed).
- Read back `NexoPresenceConnectionRetryTest.kt` from the matching current source. The third `@Test` method (`cancellationFromRetryCallbackAlsoStopsTheRetryLoop`) was top-level because the class had been closed before that method. JUnit discovered the Kotlin file-facade class `NexoPresenceConnectionRetryTestKt` and rejected it as an invalid test class.
- Moved the third test method inside `NexoPresenceConnectionRetryTest`. Read-back confirms all three `@Test` declarations now belong to that class and the file ends with the class closing brace. No production source change was needed for this failure.
- Fix commit: `44e718ee8d93da30a2472c0e12e32c7a0b6dfd73`. GitHub Build #1907 / run `48242608797` and Compose run #162 / run `48242608858` both failed before their first job step (`steps=null`, no logs), so they provide no compile/test result. The targeted JVM test and full Codespaces build should be rerun on this commit.
- No Supabase schema, RPC, grant, RLS, Storage, Edge Function, provider, dependency, or production data changed.
- **Verification boundary:** this source correction is read back from GitHub but has not yet been executed by Gradle. Do not mark the JVM or APK build gate passed until the targeted test and full build complete.


## 9 December 2026 — Owner-reported Codespaces build success and presence retry test hardening

- The owner confirmed that the Codespaces APK build completed successfully after pulling the presence retry test-discovery correction (`44e718ee8d93da30a2472c0e12e32c7a0b6dfd73`). This is recorded as an owner-reported result. The confirmation did not include the exact source SHA, generated app version, Deno/JVM test totals, APK artifact inventory or signature/publication summary; no missing values are inferred.
- The successful build report supersedes the earlier pending instruction to rerun the corrected test-discovery fix, but it does not establish Compose emulator execution, dedicated non-production SQL/social integration, migration-history provenance, two-device/video/push acceptance or Crashlytics dashboard delivery.
- After that reported build, added two JVM cases to `NexoPresenceConnectionRetryTest`: successful initial connection must not invoke retry diagnostics or wait, and an ordinary exception in best-effort diagnostics must not interrupt a later successful connection. Source/test commit: `a21525cd896516ed8805cde145d8631f3e98b8bd`.
- **Verification boundary:** the two new tests are committed on `main` but were added after the owner-reported successful build. Re-run `./gradlew :app:testDebugUnitTest --tests "com.nexo.community.NexoPresenceConnectionRetryTest" --console=plain` and `bash ci/build-apk-codespaces.sh` against the new main head. No Compose, backend, migration, production-data or device acceptance is claimed.


## 9 December 2026 — Shared outlined input component and form migration

- Added `NexoOutlinedTextField` to `NexoDesignSystem.kt`. It delegates to the existing Material 3 field while applying the NEXO theme's medium shape by default and preserving the normal Material color/typography scheme. The shared surface accepts value/change/modifier, enabled/error state, labels/placeholders, leading icon, keyboard options and actions, password/visual transformation, supporting text and single/multiline bounds. A caller can still provide a specific shape where the screen already had one.
- Migrated 31 existing field call sites in 12 screens: `AuthScreen` (13), `NexoMfaScreens` (2), `ChannelsScreen` (3), `ContactQrScreen` (1), `NexoReelManagement` (1), `NexoContentModerationScreen` (1), `NexoCommentModerationScreen` (1), `NexoMemberRelationshipListDialog` (1), `NexoReelCreator` (1), `DiscoverScreen` (1), `NexoShortVideoDialogs` (4), and `NexoProfileAlbumsScreen` (2). Existing validators, typed character filtering, max-length limits, keyboard actions, helper text, enabled/busy state and submission callbacks are retained.
- Added `sharedOutlinedTextFieldUsesThemeAndAcceptsInput` in `NexoDesignSystemUiTest` to render the component and exercise text entry. This is test source only; it has not run in an emulator.
- Source and screen commits: wrapper `65c3d46b7f84163b9c7b64a578c151d35e9dc36a`, wrapper keyboard/helper extension `0bfd0405f3432568df58b08b656ae41aa2adceb9`, Compose test `67486813d334b41e4124294039b44846f0e014e5`, Auth/MFA/Channels/Contact QR `e187342b96b40fd84b327ebaceec7565cf5b05fe`, `f625063e49923be4036898891c25fe82e1478550`, `e22967814bcc73981f3418bede781594bd0b16bd`, `6bc9efa7319641e591164db2c7cdd21e2329176a`; further form migration `3c3bbc065cf7717153b740d4d4ad23ee9ddae310`, `0dbe3f30597e6a9ccdfd1ef76b3e5772d8d4ed12`, `2bddae16a6da47e529f3e1367fae82b2771c533e`, `fa79831b288cf9dd07f01d8cd05345f310c0bb32`, `f9f091b7854a828b4c5e2525652b777998d775a0`, `e26bd37ebeafc4f77ecfa7bb9088d7d3ca359656`, `e2ec07e6fd661e7ecbf222c3b97034d4875144e7`, `d288333078b0b18fd655f2c09ca2526c0ea80151`.
- No dependency, database schema, migration, RPC, RLS, Storage policy, production data or external provider changed.
- GitHub Android Build #1923 / run `48244702247` and Compose UI run #178 / run `48244702393` were triggered by the latest form migration. The job endpoint returned `steps=null` for both. They failed before workflow execution, so they provide no compiler, JVM or Compose result.
- **Verification boundary:** the owner-reported Codespaces APK build earlier in this session predates this entire design-system batch, as well as the added presence retry tests. Pull current `main`, run the targeted presence test and the full Codespaces APK builder, and run Compose instrumentation on a KVM-enabled runner when available. Do not mark Sprint 1.2 or Milestone 0 accepted from source presence alone.


## 9 December 2026 — Shared alert-dialog component and screen migration

- Added `NexoAlertDialog` to `NexoDesignSystem.kt`. It centralizes the dialog surface shape on `MaterialTheme.shapes.large` and retains the standard Material 3 composable slots for icon, title, body, confirm and dismiss actions. The existing `NexoConfirmationDialog` remains unchanged for simple confirm/cancel flows.
- Migrated seven custom alert dialogs: three in `ContactQrScreen` (display/rotate/revoke contact QR), two in `ChannelsScreen` (create channel/manage publishers), one in `PrivacySettingsScreen` (privacy choice), and one in `AuthScreen` (saved accounts). Custom content, loading/error states, click callbacks and state transitions remain screen-owned and are passed through the component.
- Added `sharedAlertDialogRendersContentAndKeepsConfirmAction` in `NexoDesignSystemUiTest`. It checks title/body rendering and invokes the confirm action. This is source coverage only until the Compose suite executes.
- Component commit `66f499733d82ad3a98f449bba7b268c1bfdef43f`; UI test `592c6babb833ca34572a16e19110d41bab253947`; migrations `3c83c1bced996bbce4e2495b07f4e1a82509f2a7`, `7224c6a7e68b82448319378e06f9fdbd11a52403`, `5c1ce21f96341c873362761d6c54a77798f3d368`, `d79935dd20b1faeae144a3eff76251d668a6c92e`.
- Read back each migrated source: no direct Material 3 `AlertDialog` import or call remains in the four migrated screens. The central design-system file retains the one intended Material 3 delegation and the existing specialized confirmation dialog.
- No backend, database schema, dependency, production data, or service/provider configuration changed.
- GitHub Android Build #1929 / run `48244925480` and Compose run #184 / run `48244925602` both completed as failures before the first step (`steps=null`). No checkout, Gradle, compilation, JVM tests, emulator or Compose test was executed.
- **Verification boundary:** the previous owner-reported Codespaces build predates both the shared field and dialog batches. A fresh build of current `main` is required; do not treat the unavailable hosted runner as code verification or mark Sprint 1.2 complete.


## 9 December 2026 — Shared action-control 48dp touch-target hardening

- Updated the central NEXO controls so `NexoPrimaryButton`, `NexoOutlinedActionButton`, `NexoOutlinedButton`, `NexoTextButton` and `NexoTextActionButton` all add a 48dp minimum height. `NexoIconActionButton` already enforced 48dp width and height, and `NexoTextLink` already enforced both dimensions; those guarantees remain intact.
- Added `sharedActionButtonsMeetFortyEightDpMinimumTouchTargets` to `NexoDesignSystemUiTest`. It checks all six action control variants for a 48dp height and the icon action for a 48dp width.
- Source commit: `4f7ed4350eab6639d89da5a2c5349f160d881842`; Compose test commit: `8e8688d7c641dcd21d6ebc43ec466b7aec0c597e`.
- No API, business action, loading behavior, navigation, backend or dependency changed; only the minimum interactive layout constraint was added to the shared wrappers.
- GitHub Android Build #1931 / run `48245080538` and Compose run #186 / run `48245080568` were inspected. Both jobs returned `steps=null`, so neither executed checkout, Gradle, compilation or Compose tests.
- **Verification boundary:** this touch-target test is source-only pending actual emulator execution. The owner-reported Codespaces build predates all new design-system changes; current `main` still needs a fresh Codespaces build.


## 9 December 2026 — Confirmation dialog centralization

- Changed `NexoConfirmationDialog` to call `NexoAlertDialog` rather than Material 3 `AlertDialog` directly. Both custom and simple confirmation dialogs now share the `NexoAlertDialog` large NEXO shape by default.
- Read back `NexoDesignSystem.kt`: there is now exactly one direct Material 3 `AlertDialog(` invocation, within the reusable wrapper.
- Source commit: `4bcb8b7c85e7c560f95edec9666744967fe83a1d`.
- No confirmation labels, loading/disabled behavior, error presentation or dismissal callback changed.
- GitHub Build #1932 / run `48245182770` and Compose run #187 / run `48245182751` both failed before their first workflow step (`steps=null`); there is no Gradle or Compose output for this commit.


## 9 December 2026 — Shared dialog migration coverage expanded after source audit

- A source-by-source check of current `main` found additional direct Material 3 alert-dialog use not surfaced by the stale code-search index. Migrated 12 more call sites: Reel Management (1), Content Moderation (1), Comment Moderation (1), Member Relationship List (1), Reel Creator (1), Featured Profile (2), Short Video Dialogs (4) and Profile Albums (1).
- Combined with the first migration batch (Contact QR 3, Channels 2, Privacy Settings 1 and Auth/Saved Accounts 1), the current NEXO screens now use the shared component for **19 dialogs across 12 screens**. The specialized `NexoConfirmationDialog` also delegates through `NexoAlertDialog`; Discover's unused Material AlertDialog import was removed.
- Read-back of all 12 migrated screen files confirms no direct `androidx.compose.material3.AlertDialog` import or `AlertDialog(` call remains in those screens. The only direct Material 3 dialog invocation is the delegation inside the central `NexoAlertDialog` in `NexoDesignSystem.kt`.
- Additional migration commits: `016f71d5a4c1a2256ff0a27df8508675ce43abb7`, `2369f3c8920bcc81058d2b257e34d7737f7f263a`, `29ebfee6c4d68aeded30341473d317abadb9ca61`, `34555be62c6953ea326a78032372fafba0e9be95`, `eab51f4f112365ba45f26ab5a48190b7b380c69f`, `c20a0b3d5703b11f9b35229209517c0e88b36036`, `00f507c4595f22f537ebb0983a5929d2dd1ab474`, `c991f3cc481460204ecc724b31c9a97468175f12`, and `4fc98a89c04383ac1ea903f2ea1496cd60804a72`.
- Dialog bodies, loading and error states, confirm/dismiss actions, audience/security checks and screen-owned state transitions are passed through unchanged. No backend, dependencies, or production data changed.
- **Verification boundary:** all migrations are source read-back verified but remain uncompiled/unexecuted after the last owner-reported Codespaces build. The latest GitHub runs continue to terminate before steps; no Android/Compose result is claimed.


## 9 December 2026 — TalkBack heading semantics for shared dialogs

- Updated `NexoAlertDialog` so a supplied title is wrapped in a layout node with merged descendants and `heading()` semantics. This gives the dialog title a navigable heading while retaining its original composable text and all caller-owned actions.
- Extended `sharedAlertDialogRendersContentAndKeepsConfirmAction` to assert that the title node exposes `SemanticsProperties.Heading`.
- Source commit: `74974550e5afb5cb3928251dba8814fa0a82e444`; Compose test commit: `e1729ae8c20eaab896065bad11672a58a116601e`.
- GitHub Android Build #1943 / run `48245640977` and Compose UI #198 / run `48245640950` both report `steps=null`; no source compilation or emulator test ran.
- The shared dialog title change is limited to accessibility semantics; no dialog layout slots, API actions, state transitions or backend calls changed.


## 9 December 2026 — Large-font accessibility regression for shared text input

- Added `sharedOutlinedTextFieldRemainsUsableAtTwoHundredPercentFontScale` to `NexoDesignSystemUiTest`. The test renders the shared field at 200% font scale with a label and supporting text, checks the field remains displayed and at least 48dp high, enters an email-shaped value and verifies the controlled state receives it.
- Test source commit: `891f89f6d4153eb3664888623f0984f239ae1ea8`.
- Workflow check: Compose #199 / run `48245758860` failed before steps (`steps=null`). Android Build #1944 / run `48245758907` was still queued at inspection with `runner_id=null` and no steps, so no build/JVM result exists yet.
- Existing app font scale, input filters and keyboard settings are unchanged. This is only additional regression coverage; the test has not run.


## 9 December 2026 — Codespaces build error: Compose keyboard import package

- Owner ran `git pull --ff-only origin main` and pulled from `7f457d40` to `dcf90f9852753aa49cc26c2ec883a6022ff9522e`, then ran the targeted presence retry JVM test, `:app:compileDebugAndroidTestKotlin`, and `bash ci/build-apk-codespaces.sh`.
- The migration filename guard passed. The pinned Deno 2.9.8 pure test suites passed **24/24** (call-session 6, push payload 5, registration client IP 7, integration safety 6).
- Android production compilation failed at `NexoDesignSystem.kt` lines 57–58 and 919–920 with unresolved `KeyboardOptions` / `KeyboardActions`. Both had been imported from `androidx.compose.ui.text.input`, but project usage in `AuthScreen.kt`, `NexoMfaScreens.kt` and `DiscoverScreen.kt` proves the correct package is `androidx.compose.foundation.text`.
- Corrected only the two imports. Source fix commit: `f97af7323631461a88fc2c9725216fa2d82c51db`. Read-back confirms the incorrect imports are absent and both foundation.text imports are present. Public wrapper signatures, defaults, text-field arguments and screen callbacks remain unchanged.
- Because `:app:compileDebugKotlin` failed, the targeted JVM tests were not discovered/run, `:app:compileDebugAndroidTestKotlin` did not compile the androidTest source, and APK assembly/publication did not run. Do not record this attempt as a JVM, Compose or APK result.
- GitHub Build #1945 / run `48246898902` and Compose #200 / run `48246898852` on the fix commit both failed before any job step (`steps=null`). They provide no additional source verification.
- **Next owner-side verification on current main:**
  ```bash
  git pull --ff-only origin main
  ./gradlew :app:testDebugUnitTest --tests "com.nexo.community.NexoPresenceConnectionRetryTest" --console=plain
  ./gradlew :app:compileDebugAndroidTestKotlin --console=plain
  bash ci/build-apk-codespaces.sh
  ```
- No backend, database, dependency, migration, production-data or provider change was made.


## 9 December 2026 — Owner-reported APK build success after the shared-field compile correction

- The owner confirmed that the Codespaces APK build completed successfully after the `KeyboardOptions` and `KeyboardActions` imports were corrected in `NexoDesignSystem.kt` (source fix `f97af7323631461a88fc2c9725216fa2d82c51db`).
- This supersedes the earlier owner log entry that showed the attempt stopping at the incorrect import. The owner did not include the exact commit SHA used by the successful run, generated app version, test counts, artifact inventory, signing-certificate result or publisher read-back; those details are not inferred.
- At the start of this continuation, the latest inspected `main` head was `cbe9b5289a5e54e7d0e59f642afadb329ed2f0db`. The two source commits recorded in the next section were created after this build confirmation and are not covered by it.
- Compose emulator execution, non-production live SQL/social integration, migration-history provenance, two-device/video/push acceptance and Crashlytics dashboard delivery remain open. No backend or production change was part of the owner-reported build.

## 9 December 2026 — Centralize remaining Story display typography

- Added `NexoTypographyTokens` to `NexoDesignSystem.kt` with named `storyAvatarInitials` and `storyTextCaption` styles. The tokens retain the previous 38sp Bold and 25sp SemiBold treatments.
- Migrated the two corresponding `StoriesComponents.kt` Text call sites to the shared tokens and removed the now-unused `androidx.compose.ui.unit.sp` import from that screen. A current-source read-back confirms there are no remaining `fontSize =` assignments in `StoriesComponents.kt`; the raw size declarations now live in the shared design-system token file.
- Commits: shared token `14cc5f2294122287e100ed9cc032b8f42c62a5c2`; Story usage migration `6ffb1b19ec7335e3a979320366229e552f10a6cd`.
- This is a presentation-only centralization: displayed sizes, weights, color, alignment and story content are unchanged. No dependencies, app state, navigation, backend, schema, RLS, Storage or production data changed.
- **Verification boundary:** the owner-reported APK build predates these two commits. The current source has been read back from `main`, but no Gradle build, JVM test or Compose execution is claimed for this typography change. Rebuild/test current `main` before treating it as verified.



## 9 December 2026 — Shared Friends empty-state migration

- Extended `NexoEmptyState` with optional `iconSize` and `titleStyle` overrides. Existing callers retain the original defaults; the new options allow high-contrast or larger empty-state treatments without duplicating the shared layout.
- Replaced the bespoke no-friends Box/Column in `FriendsScreen.kt` with `NexoEmptyState`. The existing "No friends yet" heading, explanatory message, People icon, 64dp icon size and titleLarge heading are retained.
- Commits: shared component `f2a202f16afb17ba74f4523d1b30f2316e0ef213`; Friends screen migration `d99731e1b963ace03e68c51e002d64660bf93e33`.
- Current-source read-back confirms the Friends empty branch uses the shared component. No query, loading/error state, relationship operation, navigation, backend, database, dependency or production data changed.
- **Verification boundary:** source read-back only; the owner-reported APK build predates this migration. A fresh current-main Codespaces build and Compose execution remain required.



## 9 December 2026 — Complete remaining outlined-field migration to the shared component

- Extended `NexoOutlinedTextField` with optional `trailingIcon` passthrough. Its Material 3 delegation now forwards both leading and trailing icons, preserving the Messages search clear action without leaving screen-level Material text fields exposed.
- Migrated the remaining direct Material `OutlinedTextField` call sites:
  - Friends search (1).
  - Edit Profile fields (6).
  - Groups search, group details, member invite search and creation dialog (6).
  - Settings quiet-hours fields (5).
  - Chat search/composer/album and dialog fields (5).
  - Home feed composer, story share, repost, post edit, comment edit and reply fields (6).
  - Password recovery fields in MainActivity (2).
  - Messages search and request-report details (2).
  - Story overlay, creator caption and private reply fields (3).
- This follow-up accounts for 36 more fields. Combined with the earlier 31-field migration, the current inventory is **67 shared fields across 21 screens**. A fetch/read-back of the nine touched production files confirms no bare Material `OutlinedTextField(` call remains in those screens; the only direct call in the audit set is the intentional delegation inside `NexoDesignSystem.kt`.
- Added Compose coverage for trailing-action passthrough: the shared field test types text, renders the Clear action in the trailing slot and verifies that clicking it invokes the callback. Test commit: `114b74d0f76f3d8d8ef3b2070163e06d12c763e8`.
- Commits: wrapper API `c623a1e1a53ce45b39dc6daecb700ef78a0b1b9d`; Friends `3b70604139ca0101a9cbdd091d0a44f342f0e994`; Edit Profile `9a0e3013db3c882191f24ec23f7f457df2becdd6`; Groups `6d1dda7e8c4df1546b98cdb5c487e86a4068a9fc`; Settings `80f7d5f63cb79e8614d1bae45ed8490c8a59a2dd`; Chat `c13a0785cd00c1010290a46c7f50e8436427bbc0`; Home/feed `944d713d1885a324d7d947e369c54d3e92501a84`; password recovery `a720a0a7348eba846adf9bfb0494c52b0b85541f`; Messages `245ec1c0003441b2af3a58246f432f2fb64f73a7`; Stories `f1e107bb283ca596530558205f3ca2f296f84cd1`.
- The wrappers retain the existing values, on-change filters/limits, modifiers/test tags, enablement, shapes, keyboard options/actions, password transformation, labels, placeholders, supporting text, line bounds and submission callbacks. No app behavior, dependencies, backend contract, schema, RLS, Storage policy or production data changed.
- **Verification boundary:** this complete migration and trailing-icon regression were committed after the owner's reported APK build. Source read-back has been performed; no fresh Gradle/JVM/APK build or Compose emulator execution is claimed. Rebuild and execute current `main` before marking this migration runtime-verified.



## 9 December 2026 — Shared surface audit and Home feed empty-state migration

- Audited app source imports/call sites for Material 3 Card/Button/OutlinedButton/TextButton/Divider primitives. The Notifications, media-viewer and Reels files had unused Material imports remaining after their earlier migrations; removed those stale imports. Auth also retained unused Material Button/OutlinedButton/TextButton/Divider imports, which were removed. Current source read-back of the checked files shows no raw call sites in those screens; the generic Material Card/Button/OutlinedButton/TextButton/HorizontalDivider implementations remain centralized in `NexoDesignSystem.kt`.
- Shared surface cleanups: Notifications `fab9119f24c26ea9af2a03f4170d17e59f697528`; media viewer `fb546907205049ed35820eb8ce77446c7b104efb`; Reels `296618c1e603c1f2631244b94f403544c4dcdd8c`; Auth `26ee888d083bedd9b1b1d9b47abff4775f6ed469`.
- Migrated the Home feed's scope-specific no-results UI to the shared `NexoEmptyState`, preserving each feed-scope title and explanation and retaining the existing `NexoSurfaceCard` container. Added optional `expandToFill` behavior to the shared component: full-screen call sites keep the original fill behavior, while the feed list item uses natural width/height. Commits: shared API `3b9a4571ee45ef21e34df4fffc6af42a73739553`, feed migration `35061dda80fed43e815979e221781c8b056e015b`, parameter naming safety correction `5a82f8311d3ab24ddaad5acfe9e5c5cd9bb3c36c`, feed call-site correction `4f4329bd8b9e3a0e0eda669e2c156f9dc8c71d78`.
- The Friends empty-state migration is separately recorded above. Both Friends and Home now use the shared empty-state layout; no feed scope, fetch, pagination, privacy, post action, navigation or relationship behavior changed.
- **Verification boundary:** these source changes postdate the owner-reported APK build. They have been read back from current `main`, but the current source has not been recompiled or exercised in Compose. No backend, dependency, schema, RLS, Storage or production data changed.



### Shared outlined-field signature compatibility follow-up

- Appended the new optional `trailingIcon` parameter after all existing `NexoOutlinedTextField` parameters, preserving the previous positional argument order. The wrapper still forwards the trailing slot to Material 3, and the Messages search Clear-action Compose test uses it by name.
- Source commit: `62e17ae7463981ddb7054675b7780e78ebdf7920`.
- This is an API compatibility correction only; no field values, validation, callbacks, visuals or screen behavior changed. The full current-main build and Compose test remain pending.



### Home feed empty-state typography preservation

- Added an optional `titleWeight` to `NexoEmptyState`, appended after the existing optional arguments to preserve call compatibility. The Friends empty-state keeps the shared bold default; the Home feed explicitly uses `FontWeight.SemiBold` and the former `bodyMedium` style to preserve its prior weight and size.
- Commits: shared component `73b01cb0ae0125cc4cb806a1c004415bdd0fea74`; Home feed call site `ec6f087a869d8f3058751a51a9ddcdb357b4f852`.
- Source read-back confirms the feed title uses its previous size/weight while the body copy, scope selection, container and fetch behavior remain unchanged. Current-main build/Compose execution still pending.



### Compact empty-state Compose coverage and hosted-runner result

- Added `compactEmptyStateSupportsListItemLayoutAndOverrides` to `NexoDesignSystemUiTest`. It renders `NexoEmptyState(expandToFill=false)` with the feed title-style/weight overrides and asserts the title, heading semantics and explanation remain visible. Test source commit: `852d64490db4a144940ef78e5a0ac0702de0af0a`.
- GitHub Android Build #1971 / run `48252233855` and Compose UI #226 / run `48252233884`, triggered by the Home empty-state change, both completed as failures before any job steps. Independent job inspection returned `steps=null` for each, confirming they did not reach checkout, Gradle or Compose. This is runner/job-start failure evidence, not a code-level test failure.
- **Verification boundary:** the compact empty-state test is source-only until executed on an emulator; current-main APK/JVM and Compose checks remain required.



## 9 December 2026 — Complete shared headline and label typography roles

- The visual-system specification calls for a shared 30/26/20/16/14/12/11sp scale. Several high-traffic screens use `MaterialTheme.typography.headlineSmall`, but that role was previously inherited from Material defaults at 24sp rather than the NEXO scale.
- Defined `headlineSmall` centrally at 20sp with 26sp line height and bold weight. Defined `labelMedium` explicitly at 12sp with 16sp line height and medium weight, rather than relying on Material's default role values.
- Added `headlineAndLabelRolesUseApprovedNexoTypeScale` to `NexoDesignSystemUiTest`, asserting the effective NEXO role values are 20sp and 12sp. Source commits: typography `988c6e16040767114ed083c0c5872a22d37ac24a`; Compose test `668a3ebf6bcc4a56fa84ff9d2ac3d0b1478a27a4`.
- GitHub Compose workflow #229 / run `48252721307` was queued at first inspection but then completed as a failure before steps; its job returned `steps=null`. It provides no Gradle or instrumentation result.
- **Verification boundary:** this is source-only until the Compose workflow/device suite runs and a current-main APK build passes. Existing screen call sites continue using Material typography role names, so no individual screen layout/content logic changed.



## 9 December 2026 — Shared card/button/divider and surface-hierarchy source audit

- Repository code search and current-file read-back were used to distinguish active standard container/action primitives from substring matches on NEXO wrapper names.
- The active generic Material `Card`, `Button`, `OutlinedButton`, `TextButton` and `HorizontalDivider` calls are centralized in `NexoDesignSystem.kt` under `NexoSurfaceCard`, the NEXO action-button wrappers and `NexoDivider`. The Notifications, Auth, media-viewer and Reels screens had stale Material imports after prior migrations; these were removed in commits `fab9119f24c26ea9af2a03f4170d17e59f697528`, `fb546907205049ed35820eb8ce77446c7b104efb`, `296618c1e603c1f2631244b94f403544c4dcdd8c`, and `26ee888d083bedd9b1b1d9b47abff4775f6ed469`.
- Direct `Surface` usages were reviewed in Auth, Edit Profile, Settings, Stories, Chat and Messages. They serve screen roots, selection/dialog surfaces, attachment/avatar elements, message/search results, channel composer notices and media/share overlays; these are not generic section cards and were not blanket-replaced with Card wrappers.
- **Verification boundary:** this completes the static source audit only. Visual hierarchy, elevation and contrast still require high-traffic light/dark emulator/device review; no runtime screenshot/visual test is claimed. No backend/schema/dependency changes.



### Shared surface light/dark Compose source coverage

- Replaced the single dark-only `NexoSurfaceCard` rendering test with a test that composes and asserts card content in both `NexoTheme(darkMode=false)` and `NexoTheme(darkMode=true)`.
- Test commit: `78b47a5a8eb019620bbcae5ca8a69a47a75f5cc2`.
- Build #1975 / run `48253172329` and Compose #230 / run `48253172388` both failed before their first steps; independent job inspection returned `steps=null`. Neither workflow executed Gradle or Android instrumentation.
- **Verification boundary:** test source only; runtime theme/surface visual review remains open until the Compose suite and emulator/device checks can run.



## 9 December 2026 — Standard corner-radius token migration

- Replaced **35 exact standard radius literals** with existing `NexoRadii` tokens, without changing their numeric values:
  - Chat `89c603eaa01b85dfb978912522e2ecd9725f1411`: 10 (8dp × 3, 12dp × 7).
  - Video player `88985d1411983fa8f993e7224506d221d30eec3f`: 4 (12dp).
  - Contact QR `d1892d210d33da784bf770f98de62e9e38dad8c1`: 2 (12dp, 16dp).
  - Stories `7a2a3141da9ac1acc124916fe74272a6b7f97315`: 4 (12dp × 3, 16dp).
  - Edit Profile `75e82fc6dea1ca1a2c981d8ba077281a3a41293e`: 4 (12dp × 3, 20dp).
  - Featured Profile `20270e2f30249ddbe065f494f55e95465868ca54`: 3 (8dp × 2, 12dp).
  - Profile `2f55f4695190e94d4d4a551fc92f36f1e1ef41b9`: 1 (12dp).
  - Home feed `3480c98bfce5cc77e0b0bdbb5e8108cfec06af68`: 4 (8dp × 3, 12dp).
  - Discover `9ca2ee0bdc78b7623075a28aeaf2365ca94085bd`: 1 (12dp).
  - Profile Albums `bf845c5330d40aca7a5163fe76c2127c20b0ce40`: 2 (12dp, 16dp).
- Read-back of all ten current source files confirms 35 token uses and zero remaining exact `RoundedCornerShape(8.dp|12.dp|16.dp|20.dp)` literals. The values are unchanged; bespoke 10/14/15/18dp radii, media zero-radius shapes and asymmetric chat bubble corners were deliberately retained.
- No layout size, color, elevation, clipping order, click behavior, app state, dependency or backend behavior changed.
- **Verification boundary:** source read-back only; current-main Gradle/JVM/APK and Compose tests still need to run.



## 9 December 2026 — Page-level TalkBack heading semantics

- Added `NexoHeadingText`, which preserves the caller's text/style/weight/color and exposes the text as a semantic heading for TalkBack navigation. Existing `NexoSectionHeader` already exposes heading semantics for Groups.
- Migrated page-level titles in Friends, Messages, Notifications, Channels, Privacy Settings, own Profile, other-member Profile, MFA verification and password recovery. Both own-profile display name and other-member display name are marked as headings; the MFA recovery and password-recovery page titles are covered as well.
- Added `pageHeadingTextExposesHeadingSemantics` Compose regression. Source commits: component `f6f09c4a38b92ea879e34c14330a9272b16b9bb2`; test `b074ec190fde425b8741fe2032eab907c2e45fd7`; Friends `496d4a228c1eed39132fabd239d86566f53820f9`; Messages `b088ab92c9680b3043e338a319cd24da43f01b46`; Notifications `7db033fbb01b38f22ba2ce441768e462d8c38ae1`; Channels `9da0c85c68f9664b58750dabccddf61536df4bad`; Privacy `af40f6ec0dacdf13d48dc44fbcdf1fa7147f2b1e`; Profile `9065dd39124463c76f092786b49b80ba3cd9568c` and `488aba758d8d5a7095b0c45c6261d30541aba5a0`; Other Profile `d5895fcc03d2f53a750ed897f6aa25fa2c851189`; MFA `8423b4ef8ed2e4e00061c8be9d42ab7dfecc1f4f`; MainActivity `b1e17bf621c752ee7d5e1c54aee1d2b0039e83a6` and `1ea516235f55c730da053007d2cec27de476bad2`.
- No text content, route, interaction, color, size or weight was changed. The heading role is an accessibility semantic addition.
- **Verification boundary:** test source and source read-back only. KVM/Compose runtime, TalkBack traversal order and actual screen-reader announcement checks remain open.



### Hosted workflow retry after page-heading migrations

- Build #1998 / run `48254210605` and Compose #253 / run `48254210631`, triggered by the final MainActivity heading migration commit, both completed as failures before any workflow steps. Job read-back returned `steps=null` for both.
- Compose #242 / run `48253930011`, triggered by the page-heading test commit, likewise failed before steps. These results do not indicate a compilation or test assertion failure.
- No source rollback was made; the commits remain on `main`. A Codespaces build and emulator Compose execution are still required.



## 9 December 2026 — Shared input keyboard-focus regression

- Added `sharedOutlinedTextFieldAcceptsProgrammaticFocusAndKeyboardInput` to `NexoDesignSystemUiTest`. It requests focus through `FocusRequester` in `LaunchedEffect`, asserts the shared field receives focus, enters text through the Compose text-input action, and verifies the updated field value.
- The existing shared-action test continues to cover forward Tab and reverse Shift+Tab focus traversal. Test commit: `f7f7ed94115eb75689664839e0f2ff53f875398a`.
- Build #1999 / run `48254706309` and Compose #254 / run `48254706156` both failed before the first job step; independent job read-back returned `steps=null`. The new test was not compiled or executed.
- **Verification boundary:** source regression only. Actual Android keyboard/IME behavior, Activity/orientation focus restoration and TalkBack device traversal remain open.



### Shared text-field IME action regression

- Added `sharedOutlinedTextFieldForwardsDoneImeAction` to the design-system Compose suite. The test supplies `KeyboardOptions(imeAction = ImeAction.Done)` and `KeyboardActions(onDone = ...)` through `NexoOutlinedTextField`, invokes the Compose IME action on the field and asserts the callback ran.
- Test commit: `494cd0b58028ae85a6b0be54f7bff0a4834301b6`.
- Build #2000 / run `48255110579` failed before the first job step; job read-back returned `steps=null`. No source checkout or Gradle compilation was executed, and no Compose workflow was returned for this test-only commit.
- **Verification boundary:** source test only; keyboard/IME runtime behavior remains pending a working build/emulator run.



## 9 December 2026 — CLI v3-safe read-only migration ledger recheck

- Re-read the connected Supabase project: `ACTIVE_HEALTHY`, PostgreSQL `17.12.0.002`.
- Read-only migration listing returned 112 live ledger rows through `20261206035038_nexo_messaging_idempotent_text_send_contract_fix`.
- Reconciled the current `docs/MIGRATION_RECONCILIATION.csv` against the live ledger by exact version/name pair: 113 tracked SQL files; 111 mapped; 35 exact version/name pairs; 76 version drifts; two tracked files without a live ledger row; one live-only row, `20261202052806 / nexo_call_lifecycle_reliability`. No stale CSV mappings were found. The existing 113/112 reconciliation arithmetic remains accurate.
- Supabase CLI v3's 4 November 2026 breaking-change notice says `migration list` defaults to local; future remote inspection must explicitly use `supabase migration list --remote` after checking the installed version and linked project. This session did not run the CLI; the remote snapshot came from the connected read-only migration-list API.
- No migration repair, pull, push, reset, DDL, ledger update, data change, cron change or repository migration SQL change was performed. The active call-expiry cron remains an unexplained production side effect, so the live-only migration is still unresolved.
- References: [Supabase CLI v3 breaking-change notice](https://supabase.com/changelog?types=breaking-change); [Supabase migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list).


## 9 December 2026 — Current-main Android/Compose workflow result

- Source commit `70829460745f8fb303795556bc3f2b7f045668ad` triggered Android Build #2004 / run `48255442292` (job `148135891474`) and Compose #259 / run `48255442218` (job `148135890216`).
- Both jobs completed as failures before their first workflow step: the job summaries returned `steps=null`, and a separate job-step read returned an empty list for both. No checkout, SDK setup, Gradle, Kotlin compilation, JVM test, emulator or APK task ran.
- This confirms the hosted runner-startup blocker persists for this commit; it does not indicate a source compile or test assertion failure. The Compose workflow's KVM preflight did not execute because the job never reached its first step.
- No source rollback, runner-label workaround, production change or paid-infrastructure change was made. The Codespaces build reported successful by the owner after the earlier keyboard-import correction is not assumed to cover this later source SHA.
- Continue with the original Codespaces checkout: pull latest `main`, run `bash ci/build-apk-codespaces.sh`, then run `bash ci/run-compose-ui-tests-codespaces.sh` on a KVM-capable host. Keep Milestone 0 open until the current source is built and relevant Compose tests actually execute.


## 9 December 2026 — Owner-reported build success and shared color-contrast hardening

### Owner build report

- The owner confirmed that the Codespaces APK build completed successfully before this source batch. No exact source SHA, APK version, JVM/Deno totals, ABI/signature summary or publication output was supplied; none is inferred.
- That successful build is acknowledged for the pre-change source snapshot only. It does **not** verify the contrast changes listed below.

### Source correction

- A numeric WCAG normal-text contrast audit of the shared color tokens found the bright brand teal `#16A6A1` at only **3.00:1** when used behind white “Message” button labels in Friends and Other Member Profile.
- The read receipt used the same teal directly on outgoing chat bubbles. Its foreground/background contrast ranged from approximately **1.39:1 to 4.30:1** across the six existing message themes.
- The Sunset outgoing bubble `#C65D3A` also fell below the 4.5:1 white-body-text target at approximately **4.18:1**.
- Added `NexoColors.TealAction` (`#0D7773`) for white-label action buttons while retaining the original bright `NexoColors.Teal` for gradients/decorative use. Updated Friends and Other Member Profile Message actions only.
- Added named outgoing chat-bubble tokens for all six themes. Sunset now uses `#AD4B2E`; the other existing colors are numerically unchanged. The read receipt now uses the light mint `#DAFFFA`.
- Extended `NexoAccessibilityContrastTest` with JVM checks for the action teal/white label, white message text on all six outgoing bubble backgrounds, and the read-receipt color on all six backgrounds.
- Local numeric read-back after the source updates: action teal **5.38:1**; white body text on outgoing bubbles **4.82:1 to 12.88:1**; mint receipt on outgoing bubbles **4.51:1 to 12.06:1**. This validates the chosen color pairs mathematically; it is not a Gradle/JUnit execution or visual device acceptance.
- Source commits: shared tokens `e2a1d7b944ea1d6f1fad3aa4f5b2b6bbd242a8ea`; Friends action `61004ce320d845863da8848b9aea15f689566672`; other-member profile action `e1c0738eb5b10b9cd49929abc8ad2a8a9e8c229b`; Chat palette/receipt `60ad7bb6a552c863538bca7e77de2b7ff0df809e`; JVM contrast regressions `1a42aa65aac3b00391c2d5ede4e9cc97736b3faf`.
- No dependency, database, migration, RPC, RLS, Storage, Edge Function, account or production configuration changed.

### Latest hosted verification attempt

- Android Build #2009 / run `48261789253`, job `148157223862`, and Compose #264 / run `48261788868`, job `148157222463`, were triggered by the regression-test commit `1a42aa65aac3b00391c2d5ede4e9cc97736b3faf`.
- Both jobs failed before the first workflow step: the job API returned `steps=null`, and the independent step lookup returned an empty array for both jobs. No checkout, Kotlin compilation, JVM/JUnit execution, emulator startup or APK task ran.
- **Next verification:** pull latest `main` in the owner's Codespace, run `bash ci/build-apk-codespaces.sh`, then run the Compose suite when a KVM-capable emulator/runner is available. Keep M0 open; these latest Actions failures do not indicate a code compile/test failure.


## 9 December 2026 — Outgoing Chat metadata contrast follow-up

- A second audit of every `Color.White.copy(alpha = ...)` use in `ChatScreen.kt` distinguished text from decorative surfaces. Voice duration, delivered/pending receipt symbols, reply context, deleted-message text, shared-post authors/details, the edited marker and message timestamps were all using partially transparent white on saturated outgoing message backgrounds.
- Replaced those text foregrounds with the semantic `NexoColors.ChatOutgoingText` token (opaque white), while retaining alpha only for the decorative outgoing voice/reply/share-card surface fills. Font sizes and weights remain unchanged, so the existing visual hierarchy does not depend on low-contrast opacity.
- The contrast regression now measures the semantic outgoing-text token against all six outgoing bubble tokens.
- Source commits: `NexoColors.ChatOutgoingText` token `9b8bc9e1181cc6c13a6cd127109cc4aa2143b9b9`; Chat call-site changes `82892b91013aa48a57c4a163b05abbf9cae86183`; contrast assertion `9b59879dd1263c500559cc40f739d74ef5b49f4e`.
- Current source read-back confirms no translucent white foreground remains in ChatScreen; the remaining `Color.White.copy(alpha)` occurrences are background container fills at 0.14 and 0.12.
- Build #2012 / run `48262030726`, job `148158038610`, and Compose #267 / run `48262030674`, job `148158039001`, failed before the first workflow step (`steps=null`; independent lookups returned empty step arrays). Neither job compiled or ran tests.
- **Verification pending:** run `bash ci/build-apk-codespaces.sh` on current `main`; this executes the JVM contrast tests. Continue to keep emulator Compose acceptance separate and open.

## 9 December 2026 — Owner build confirmation and migration-report inventory guard

### Owner-reported build

- The owner confirmed that a Codespaces build completed successfully after the shared Chat contrast hardening source commits (9b59879dd1263c500559cc40f739d74ef5b49f4e and its preceding token/call-site commits).
- The confirmation did not include the exact built HEAD SHA, app version, JVM/Deno test totals, ABI APK hashes/signing summary or latest.json readback. This is recorded as an owner-reported build success only; no missing metadata is inferred.
- Compose/emulator, live non-production Supabase security/social tests, migration replay and two-device acceptance remain open. The new static inventory guard below was added after this report and is not covered by that build.

### Static migration CSV/inventory guard

- Read-only repository comparison confirmed 113 tracked SQL migration files and 113 corresponding local_file rows in docs/MIGRATION_RECONCILIATION.csv; all tracked filenames are represented once, with no missing or extra local-file entries.
- The current CSV contains 111 tracked-to-live mappings (35 exact version/name pairs, 76 non-exact pairs), two tracked files without a live ledger mapping, and one separately recorded live-only ledger row. The 112 live version values are unique, and the version_and_name_exact flags match the corresponding local filename/live version/name tuples.
- Added ci/migration_reconciliation_guard.py and 12 Python-standard-library unit tests in ci/test_migration_reconciliation_guard.py. The guard checks CSV headers/row shape, tracked-file coverage, duplicate local-file rows, duplicate live versions, version/name syntax, exact-match flags, unmapped tracked rows and identified live-only rows.
- Wired the regression suite and report guard into ci/build-apk-codespaces.sh and the Android Actions workflow. No third-party package is required.
- Scratch fixture execution completed 11 test cases successfully; the twelfth repository-backed test was skipped because the scratch directory was not a full Git checkout. A separate read-only repository-tree/CSV comparison confirmed the current 113/113 inventory and mapping counts. The new guard has not yet been executed inside the actual Codespaces repository.
- This is a static documentation/inventory integrity guard only. It does not query Supabase, validate migration SQL behavior, reconcile original deployment order, resolve missing migration sources or explain the active live-only call-expiry cron job.
- Next verification: pull latest main and run bash ci/build-apk-codespaces.sh. This executes the new repository-backed Python tests and static guard before the Android build. Keep all Milestone 0 migration/live-backend gates open until their own evidence is available.

No production data, Supabase project, migration file, migration ledger row, RPC, trigger, cron job, RLS policy, Edge Function deployment, provider configuration or paid service was changed.

## 9 December 2026 — Owner-confirmed build and integration target-origin hardening

### Migration inventory guard verification

- The owner confirmed a successful `bash ci/build-apk-codespaces.sh` run after pulling latest `main` at `7eeb37ddd577bc4c657d61c17b0fc3da23652412`.
- The release script executes the new 12-test Python migration reconciliation guard and its repository-backed CSV/file inventory check before the Android build. The owner-reported successful script exit is therefore recorded as passing those checks on this commit.
- The confirmation did not include APK version, artifact hashes, JVM/Deno totals, signature output or update-manifest readback. Do not infer those missing values. The latest fully traceable build details remain the older record in `docs/CODESPACES_BUILD.md`.

### Non-production integration target origin

- Hardened `isSafeNexoIntegrationTestTarget` to reject non-standard URL ports, even when the HTTPS hostname matches the explicitly supplied 20-character project ref. Default HTTPS origin remains accepted; query/hash/path and credential rejection remain unchanged.
- Added a Deno regression asserting `https://<matching-project-ref>.supabase.co:8443` is not authorized for destructive integration tests, and corrected a duplicated word in the existing live-project rejection test name.
- No third-party dependency, Supabase credential, project setting or production object changed. The new Deno regression is source-present but has not yet been executed; run the full Codespaces build script on the resulting commit.

Compose/emulator, isolated live Supabase integration, migration-history reconciliation and physical-device acceptance remain open.

## 9 December 2026 — Build #2013 runner result for integration target hardening

- Source commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50` triggered Android Build #2013 / run `48275041937`, job `148202480311`.
- The workflow job failed before the first step (`steps=null`); the separate job-step API returned `[]`. Therefore no checkout, Deno, Gradle, Kotlin, JVM test, APK build or publication command ran.
- The result is the recurring hosted-runner allocation/startup blocker and gives no pass/fail verdict on the new non-standard-port regression. The Codespaces build after `7eeb37d` covers the previous commit only.
- Next verification: after syncing latest main, run `bash ci/build-apk-codespaces.sh` so the updated Deno safety test is executed. Keep live integration tests and the migration-history gate separate.

## 9 December 2026 — Owner-confirmed current-main Codespaces build

- The owner confirmed the full Codespaces build completed successfully after pulling current `main` commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`.
- The requested `bash ci/build-apk-codespaces.sh` path runs the migration inventory Python regression and static CSV/file guard, the four pure Deno test files (25 test cases after the non-standard-port regression), and the JVM/Gradle/APK packaging and update-publication pipeline. Successful full-script completion therefore confirms those gates for this commit, as an owner report.
- The user message did not include the built APK version, exact output SHA/hash list, JVM test count, APK signature report or latest.json readback. These details are not inferred.
- The build does not execute the separate Compose instrumentation workflow or the live Supabase integration suites. No live database migration or production mutation was performed.

### Compose workflow retry

- Retried latest Android-source Compose workflow run #267, run `48262030674`, attempt 2; job `148208915765` again failed before the first workflow step (`steps=null`). Independent step lookup returned an empty array.
- No checkout, emulator boot, instrumentation compilation or Compose test ran. The hosted runner allocation/startup issue remains separate from the successful Codespaces APK build.

## 9 December 2026 — Read-only Supabase advisor refresh and helper-grant review

- `mcp__Supabase__get_issues` warning-level refresh on production project `ruerfdxpbywfyqtgzopi` returned: leaked-password protection disabled (1), auth RLS initplan warnings (19), authenticated-callable SECURITY DEFINER functions (219), and one duplicate-index pair. Security, performance and health checks reported complete; no critical finding was returned at warning severity.
- A direct catalog aggregate confirmed all 219 authenticated-callable SECURITY DEFINER functions have explicit empty `search_path` settings; none is executable by anon. This does not replace per-function authorization review.
- Confirmed duplicate `message_reports` indexes are identical ordinary B-tree indexes on `(status, created_at DESC)`. No index was dropped.
- Identified a narrow potential privacy-information exposure: `nexo_profile_lock_blocks_view(uuid,uuid)` is authenticated-executable while its body permits caller-supplied `p_viewer_user_id` values other than `auth.uid()`. It evaluates block/friendship/profile-lock relationships and returns a boolean. No Android/Edge direct caller was found.
- The helper is referenced by eight other public SECURITY DEFINER functions, all owned by postgres; they pass the authenticated viewer identity. A narrow forward revoke of direct `authenticated` EXECUTE should preserve those definer-owner calls, but must be validated in the SQL security suite and two-account test project before deployment.
- The sole accessible Supabase project is production NEXO; it has zero development branches. No dedicated non-production target/test accounts exist, and no project/branch was created. Live destructive integration suites remain gated.
- No Auth setting, grant, RLS policy, index, table, schema, migration or production data was changed. Findings and the proposed scoped remediation are recorded in `docs/DATABASE_ACCESS_REVIEW.md`.

## 9 December 2026 — Restore malformed SQL security-invariant test file

- Source-history inspection found that `supabase/tests/security_invariants.sql` first became malformed in commit `78b63b6259aa5eab8566a38f6b253900ad7656cd` (7 December). That patch repeated trailing test code after multiple `ROLLBACK` statements and left unmatched `$needle$` fragments. Later notification-test commits extended the malformed file but did not repair its transaction structure.
- Rebuilt the file from the last structurally valid revision `88e71ed56a0a2eaae15c72b041adfcbbf417f890`, then restored the intended notification/push contracts from subsequent commits: post reaction/comment, friend request/acceptance, group invitation, mention, birthday, normalized push-trigger state, idempotency index and legacy trigger-function grants.
- Added a narrow grant regression for `nexo_profile_lock_blocks_view(uuid,uuid)`: authenticated and anon must not execute it directly, service_role retains execution, and the eight owner-context SECURITY DEFINER callers must remain present. This asserts the future safe grant state; it does not apply that grant change to production.
- Added `ci/test_security_invariants_structure.py`, a Python-standard-library structure check that rejects duplicated transaction endings, unmatched replacement tokens, trailing SQL after rollback, and missing key security/push assertions. Wired it into the Codespaces build script and Android Actions.
- Static reconstruction checks confirm exactly one top-level transaction begin, one DO block, one DO terminator, one final rollback, no `$needle$` tokens and no content after rollback. The new Python test source will execute in the next Codespaces full build.
- The SQL invariant itself has not been executed against any database. The only available Supabase project is production NEXO; no non-production project/branch exists. Keep live SQL tests gated until an isolated target is available.
- No live Supabase grant, DDL, index, Auth setting, migration ledger, row or object was changed.

## 9 December 2026 — Build #2014 runner result for SQL invariant repair

- Source commit `554a7717c9b6be0cd3a385eeef298239de94a7d2` triggered Android Build #2014 / run `48278773519`, job `148215446719`.
- The hosted workflow failed before the first step (`steps=null`); the separate step lookup returned an empty array. It did not execute the new Python SQL-structure test, Deno, Gradle, Kotlin, JVM tests, APK preparation or publication.
- The result is the recurring hosted runner startup/allocation problem, not a SQL/test failure. Static source read-back confirms the malformed SQL test was restored and the structural test is wired into Codespaces and Actions.
- Next verification: after syncing latest `main`, run `bash ci/build-apk-codespaces.sh`. The Python structural test will run locally in Codespaces before the rest of the pipeline. Do not claim PostgreSQL SQL execution; no non-production project or branch exists.

## 9 December 2026 — Follow-up SECURITY DEFINER viewer/actor parameter sweep

- A read-only catalog query over authenticated-callable public SECURITY DEFINER functions with viewer/actor/sender-named parameters returned four relevant routines.
- `nexo_friend_list_custom_audience_save` binds ownership to `auth.uid()` and validates target IDs as active, unblocked friends; `nexo_messaging_can_send_private_message` checks `p_sender_id = auth.uid()`; `nexo_stories_can_view` requires `p_viewer_id = auth.uid()`.
- `nexo_profile_lock_blocks_view` remains the outlier: it accepts caller-supplied `p_viewer_user_id` without the same binding. Its narrow helper grant remediation remains documented and un-deployed.
- This sweep is a focused catalog review only; the remaining authenticated-callable SECURITY DEFINER routines still need function-by-function review. No live grant or schema change occurred.

## 9 December 2026 — Codespaces confirmation and profile-lock helper invariant hardening

### Owner-reported build evidence

- The owner confirmed that the full `bash ci/build-apk-codespaces.sh` run completed successfully after the preceding instruction to sync the latest `main`.
- The repository head inspected immediately before the follow-up source work was `cb6e40364aa2c271d492cafc0a5b5d20a000c7ed`. The exact SHA checked out in Codespaces, APK version/hash, JVM/Deno totals and update-manifest readback were not supplied; none are inferred.
- The script's current pipeline runs migration filename checks, pure Deno security tests, migration reconciliation checks, `ci/test_security_invariants_structure.py`, Android JVM tests, Gradle APK assembly, signing verification and update publication. The owner-reported success therefore confirms the then-current full script, but it is not PostgreSQL execution or emulator/device acceptance.

### Follow-up source hardening

- Tightened `supabase/tests/security_invariants.sql` so the eight expected internal callers of `nexo_profile_lock_blocks_view(uuid,uuid)` must each remain `SECURITY DEFINER`, owned by the Supabase `postgres` role, and contain the helper call.
- Expanded `ci/test_security_invariants_structure.py` to verify the exact ordered inventory of all eight caller signatures and the three intended helper grant checks (no direct `authenticated`/ `anon` execution, while `service_role` retains execution). This closes a gap where the previous static test checked only the aggregate count.
- Source commits: SQL owner assertion `d94dee2cbab026339f4ce98029b468326c621990`; Python caller-inventory regression `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c`.
- **Verification pending:** the owner-reported build predates these two source commits. A fresh Codespaces run must execute the updated Python regression and compile/package the current tree. The SQL file is still only source-reviewed; it has not been parsed or executed by PostgreSQL.
- No production grant, function, table, migration ledger, Auth setting, Edge Function, data or storage object was changed. The migration-history and isolated-test-environment gates remain open.

## 9 December 2026 — Build #2015 runner startup check

- Source commit `d94dee2cbab026339f4ce98029b468326c621990` (profile-lock helper caller-owner SQL invariant) triggered Android Build **#2015** / run `48280677554`, job `148222097732`.
- The workflow job completed as failure with `steps=null`; a separate job-step query returned an empty array. No checkout, Python static test, Deno, Gradle, Kotlin, JVM, emulator, APK or publication step ran.
- This is a hosted runner startup/allocation failure, not a code or test failure. It does not execute or reject either the SQL invariant or Python structure guard.
- The Python exact-caller inventory follow-up commit `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c` was committed after this run and is also unverified by hosted CI.
- No retry, paid runner setting, workflow-label change or production resource change was made. Current-main Codespaces execution remains the next verification gate.

## 9 December 2026 — Read-only profile-lock helper live-catalog verification

- Queried the eight audited helper callers directly from the connected NEXO production catalog using SELECT-only SQL.
- All eight signatures are present, owned by `postgres`, marked `SECURITY DEFINER`, and their owner retains EXECUTE on `nexo_profile_lock_blocks_view(uuid,uuid)`.
- The helper itself remains executable by `authenticated` and `service_role`; the production grant is therefore still pending narrow remediation. No evidence of exploitation was assessed by this catalog query.
- This validates the owner-context predicate added to the source SQL regression and records the current grant state. No DDL, grant, migration, project setting or user data was changed.

## 9 December 2026 — Exact helper ACL source-guard semantics

- Tightened the Python SQL-source regression to match the entire profile-lock helper grant condition, not only the presence of three role names and a negated privilege check.
- The expected expression now explicitly maps authenticated = denied, anon = denied, service_role = allowed; a swapped role or negation no longer satisfies the source assertion.
- Commit: `a57d956f250d9100215a494caa5e5f01d2153f68`.
- This is source-level guard hardening only. A fresh Codespaces run is required, PostgreSQL runtime execution remains pending an isolated project, and no production ACL changed.

## 9 December 2026 — Exact profile-lock helper ACL snapshot

- A read-only catalog query returned owner `postgres`, `SECURITY DEFINER`, empty `search_path`, ACL `{postgres=X/postgres,authenticated=X/postgres,service_role=X/postgres}`, and effective grants `anon=false`, `authenticated=true`, `service_role=true` for `nexo_profile_lock_blocks_view(uuid,uuid)`.
- This confirms that the direct client RPC exposure applies to authenticated users, not anon/PUBLIC. The narrow authenticated revoke is not yet deployed.
- No production ACL/schema/data changed; migration reconciliation and isolated test environment gates remain in force.


## 9 December 2026 — Discover TalkBack heading coverage

- Migrated the Discover page title (`Discover NEXO`), incoming-request heading (`Incoming Friend Requests`) and dynamic search section title (`Find People` / `Discover Public Channels`) to the existing `NexoHeadingText` component. Existing headline/title typography and visual weight are unchanged.
- Added two Android Compose UI regressions: the People view asserts all three visible headings expose `SemanticsProperties.Heading`; the Public Channels view selects that filter and verifies the channel heading exposes the same semantic property. The friend-request loader is stubbed to an empty list, so these tests do not call the Supabase backend.
- Source commits on the existing `main` branch: Discover implementation `4a092fd7404a487d91218e67bf37620957e76211`; Compose tests `5e33665de577a4039d68138379efc002186a7b9f`.
- Read-back confirms the shared component is used at all three Discover heading sites and both regression methods are in the existing UI test class. This verifies source contents only; no Compose instrumentation test was run from this session.
- Owner-reported Codespaces build success was received during this work session. The exact checked-out SHA, APK version/hash, Deno/JVM totals and publication readback were not supplied; do not claim that the run included either commit above until the owner checks the actual SHA in Codespaces. Compose test compilation/execution and TalkBack device acceptance remain open.
- No Supabase RPC, database migration, Storage policy, production configuration or user data changed.



## 9 December 2026 — High-traffic screen heading semantics

- Extended the shared heading treatment to four additional high-traffic surfaces: Settings page title, Home feed title, Home Stories strip title and the profile Reels section title. Their previous typography, weights and layout modifiers were retained.
- Added an Android Compose regression for `NexoStoriesStrip` proving that the "Stories" title exposes `SemanticsProperties.Heading`. The three Discover screen/title regressions from the preceding entry remain in the same test class.
- Source commits: Settings `79b9c7e957e05bd9310a335d49353cd32cf59caa`; Stories `8422db91db8b1a67f2d21bd0806cdd24fefba8f4`; Home feed `825266634db34071c16d3d1190463186289576fe`; profile Reels `ee98ad0a8a38696ee89796651d01f50624dc49dd`; Stories Compose test `1a0a3992cd94264ba6170fb17a996e382f3052a7`; README roadmap `a8122d4463c332fccf0c7d379db984a68c9e0bb7`.
- Source review confirms each targeted title now uses `NexoHeadingText`. The Compose source tests have not been compiled or executed by this session; use the current-main Codespaces Android-test compile and available emulator workflow before marking runtime acceptance complete.
- The owner reported a successful Codespaces build during this session, but did not provide the checked-out SHA or test totals. The current code/doc updates were committed afterward; therefore the reported build cannot be assumed to cover these commits.
- No schema, Supabase function, RLS/grant, Storage policy, production configuration or user data was modified.



## 9 December 2026 — Profile and privacy heading semantics audit

- Continued the high-traffic TalkBack audit and migrated the Home Friends quick-connections section, own-profile Friends/About sections, member-profile toolbar/Friends/About sections, and the six major Privacy Settings groups (Discovery, Profile Privacy, Activity Privacy, Friend & Follow Permissions, Restricted Members and Blocked Members) to `NexoHeadingText`.
- The earlier Discover, Settings, Home feed, Stories and profile Reels heading migrations remain intact. Existing text styles, font weights, spacing and layout modifiers were preserved.
- Source commits: Home Friends strip `3717cc461c09dcc024a952f906926b79f9c04278`; own-profile sections `1dba454132230b29c3fefde2a6c417afb216ef0c`; member-profile sections `9a0696eb69800c88dc3b44579390d8c088bc672d`; Privacy Settings sections `851c3b10486e73b41ca98251ab1c666aed5a4acd`; README `edd49ed48f2f0f861b1db752fd84ca7e1921808a`.
- These are UI semantics/source changes only. Three focused Compose regressions were added earlier in this work batch (Discover People, Discover Public Channels and Stories); no instrumentation run is claimed. The Home/profile/privacy changes still require compilation, screen-level Compose validation, TalkBack traversal and physical-device checks.
- The owner reported a successful Codespaces build during this session without identifying the exact checked-out SHA or test totals. The current source changes were made after that report, so they must be verified by a fresh current-main run.
- No database, migration, Supabase function, RLS/grant, Storage, production configuration or user data was changed.



## 9 December 2026 — Hosted runner result for heading migration

- Android Build #2026 / run `48283833508` and Compose #278 / run `48283833506` were triggered by the heading-migration source updates.
- Queried both workflow job records and their independent job-step endpoints: Android job `148233120443` and Compose job `148233120210` each returned an empty step list. No checkout, Gradle/JVM task, Android-test Kotlin compilation, emulator boot or Compose test body ran.
- This is a runner-before-step failure and is not evidence of a source build or test failure. The owner-reported successful Codespaces build was received earlier in the work session without an exact checked-out SHA; these later screen commits therefore still require a fresh current-main Codespaces build and Android-test compilation.
- No workflow configuration, runner label, paid Actions setting or application behavior was changed to work around the external runner condition.



## 10 December 2026 — Owner-provided full Codespaces build, APK publication and KVM handoff

- The owner supplied complete output for `bash ci/build-apk-codespaces.sh` on exact source SHA `c00928f68c1ad53414b6c5e8b2472e12df01ca4d`.
- Versioned release: `0.2.3+cs.c00928f6`, version code `2026121000`.
- Passed repository migration filename baseline and fixture tests; Python migration reconciliation guard `12/12`; pure Deno 2.9.8 Edge Function/security tests `25/25`; Python SQL-source structure regression `6/6`; Android Kotlin/Gradle debug compilation; and JVM unit tests `249/249` (0 failures, 0 errors, 0 skipped; 41 suites/XML reports).
- Universal APK assembly succeeded. Four ABI APK uploads succeeded: arm64-v8a 44,992,438 bytes; armeabi-v7a 43,179,440 bytes; x86 44,911,240 bytes; x86_64 46,334,623 bytes. The update publisher then published and read back `latest.json` for `0.2.3+cs.c00928f6` with four ABI records. The terminal output reported the local universal APK as `artifacts/nexo-universal-debug.apk` (61 MB).
- The local Compose helper did not try the emulator again: this Codespaces host has no usable `/dev/kvm`, and the earlier software-only TCG run had crashed with SIGSEGV/exit 139 before Android boot. The script correctly handed Compose execution to the dedicated KVM-enabled GitHub Actions workflow instead of repeating the unstable fallback.
- Checked `.github/workflows/compose-ui-tests.yml`: it validates/enables KVM, launches an API 35 Google APIs x86_64 emulator and runs `connectedDebugAndroidTest`, then uploads connected-test reports. The previous Compose #278 run `48283833506` targeted the final screen-source commit `851c3b10486e73b41ca98251ab1c666aed5a4acd` and failed before its first workflow step. One controlled job retry was accepted; new job `148865351106` is queued as of this log entry. No Compose pass is claimed yet.
- Acceptance interpretation: the full source/JVM/APK pipeline is verified on the exact reported SHA. SQL structure tests are not PostgreSQL execution; migration inventory is not live migration replay; no non-production live integration, TalkBack/device, video, call, push or physical-device acceptance is implied.
- Documentation commits: README `712d33e9090665bf89046278110af88d93d7e1bf`; build record `9aacc52f65c437657f8ad039dc7013bfd6f49cfe`. Continue using the existing `main` branch.



## 10 December 2026 — Auth, profile editor and MFA heading semantics

- Continued Milestone 1's shared TalkBack heading audit. Replaced the primary Login and Registration titles, the four registration-step section headings, the custom country-picker dialog title, and the Password Recovery title with `NexoHeadingText`. Existing typography/layout remain unchanged.
- Replaced the Edit Profile page title and Profile Picture, Cover Photo and Personal Information section titles with `NexoHeadingText`.
- Replaced the MFA security-check failure title with `NexoHeadingText` and added a Compose regression asserting that it exposes `SemanticsProperties.Heading`.
- Source/test commits: Auth `69e9c724e53824ad9a3777acc9e5f1d44c113448`; Edit Profile `f5b9746ca81c2a940d183810958ab8919552f48d`; MFA `ef3ab3634681a4077ae59f47192369e928cbe3e4`; test `4fc455479a572fea5fcd07f0372c410738832193`.
- These are UI semantics only; no registration validation, authentication method, profile update, RPC or Storage behavior changed.
- The exact successful Codespaces run on `c00928f68c1ad53414b6c5e8b2472e12df01ca4d` occurred before these commits. They still require a fresh build and Android-test compilation. Android Build #2030 / run `48462524066` for the latest test commit failed before steps (job `148866201398`, empty step list).
- The dedicated Compose workflow retry was accepted for run `48283833506` (head `851c3b10486e73b41ca98251ab1c666aed5a4acd`), but attempt 2 completed before any workflow step. Job `148865351106` returned an empty step list; log download returned `BlobNotFound`. No KVM setup, emulator, Android-test compile or test method ran. This is runner startup evidence only, not a Compose/source failure.
- Documentation commits: README `6d24ba11236d7b273ed9b7243476da17cade506d`; build guide `8f207b874025b7fef5ab2b29cdf736a208b1bf24`.



## 10 December 2026 — Account-scoped root-tab state preservation

### Owner build confirmation

- The owner confirmed that the Codespaces APK build succeeded after the previous Auth, Edit Profile and MFA heading-semantics batch.
- The exact source SHA, APK version, JVM/Deno totals and artifact-publication readback were not included with that confirmation. It is recorded as owner-reported success only; no missing values are inferred.

### Implemented on main

- Added `NexoAccountTabContent` in `NexoTab.kt`, backed by `rememberSaveableStateHolder()` and keyed by the authenticated account ID (`themeOwnerId`). Each destination uses its stable `NexoTab.name` as the saveable-state key.
- Integrated the host around the adaptive Messages route and the normal root-tab route in `MainActivity`. Switching tabs now disposes the inactive screen while retaining its `rememberSaveable` state for the next visit. This does not keep background screens or Realtime subscriptions running.
- Account-keying creates a separate state-holder boundary for each active account, avoiding reuse of tab-local saved state across account switches.
- Added `tabLocalSaveableStateReturnsAfterSwitchingDestinationsWithoutCrossingAccounts()` in `NexoNavigationStateUiTest.kt`. It checks Home and Friends state restoration after round trips and verifies the state resets when the account key changes.
- Source commits: `ba4e74ae9bd04da5ff3237c2a905b4fcdc0b648f`; `bc5b90cd906552835bf2c5320d101fd11e442ce9`; Compose test `457c00994d4b5fedc1b8ad748f59d439009ebb05`.
- Read-back confirmed the helper, both app-shell call sites and the Compose regression are present on `main`. The test has not been executed in this session.

### Hosted workflow result

- Android Build #2033 / run `48464191791`, job `148871873221`, failed before its first job step. A separate step query returned an empty array.
- Compose #285 / run `48464191736`, job `148871873168`, likewise failed before its first job step; the step query returned an empty array.
- These runs performed no checkout, Gradle, Kotlin compilation, JVM test or emulator work. They are runner-startup failures, not evidence of a source regression or a passing build.

### Next verification

- Pull the latest single-branch `main` in Codespaces and run `bash ci/build-apk-codespaces.sh` to compile and exercise the JVM suite for these new commits.
- Keep Compose instrumentation, Android activity/configuration recreation and physical-device navigation acceptance open until a working KVM runner executes the suite and its reports are inspected.
- No backend, migration, Supabase production object, account setting or messaging contract was modified.


## 10 December 2026 — Shared dialog migration and source architecture guard

### Completed

- Migrated 30 remaining direct Material 3 AlertDialog call sites to the shared NexoAlertDialog: Settings (5), Chat (11), Groups (2), Home feed (6), Messages (2), MainActivity (1), Stories (2) and Edit Profile (1).
- The migration preserves each existing title, content slot, confirm/dismiss callback, enabled/loading condition and dismissal guard. The wrapper adds the shared NEXO dialog shape and merged TalkBack heading semantics.
- Fresh GitHub file read-back confirms that the only bare AlertDialog() call in app/src/main/java is the intended Material delegation inside NexoDesignSystem.kt; the other migrated screens have no direct call remaining.
- Added ci/test_shared_design_system_dialogs.py. It scans app Kotlin production sources and fails if any screen calls bare Material AlertDialog; a companion assertion ensures the shared wrapper remains the single delegate and keeps its heading semantics.
- Wired the source guard into both ci/build-apk-codespaces.sh and .github/workflows/android-debug.yml, before the Gradle/Android build work.
- Source commits: Settings 186918c1f40731fd6c9f1785a0148f68f5773423; Chat 5a9dcf5b1513938c7c6e70fdcb8cbd0dce81da80; Groups f98ac92ec3860dce6673b8ea02abb83f319e90e3; Home feed d307d51caad0572f5853d984f167f564954d7d05; Messages 7bcf2d9f00085889d8e1b34ca50aae92d81852bf; MainActivity ae2b1bc6f0e3a9e8d46e638e3747f0baabbd350e; Stories 7ca54e2f05946050226259f708a240feab7cc1ed; Edit Profile 4e8a4e3f2a25b8486c899c1e48eb126c931672e1; guard 6a5e63850152d3f887f2562674a97e7079b8b88a; Codespaces script 1b39d9a9e83522e14c82b5e3a0fb13b2b9868f0b; Android workflow 01454d2f1c4a26da78585be9eb5b997228d726cf.
- The guard source and call-site read-back are verified; the Python guard itself has not been executed in Codespaces or a working hosted runner. This complete UI/CI batch needs a fresh current-main build. Compose/dialog TalkBack runtime acceptance remains open.
- No app authentication, messaging actions, RPC, database schema, RLS, Storage or production project behavior changed.

### Root tab state host follow-up

- Unified NexoAccountTabContent around the complete root route switch instead of maintaining a separate host at the adaptive Messages branch and normal tab branch. This ensures Messages and the other destinations share the same account-scoped SaveableStateHolder.
- Expanded the navigation regression to simulate the Messages-specific content branch, tab switching and account-switch reset. Corrected the test to return to Friends after the synthetic account switch before asserting its initial counter.
- Follow-up commits: unified route host 42aef0d0a64abb9ccdb6c70c8f2c9adeebf7113b; helper contract dfd98312d363345f543720bf468e5c9810f34c82; expanded Messages/account test 3dba750ff07b16e7e88af45b41e4a6570e26013e; account-switch assertion correction 4ddc3c32af3420f11fd33ea715cea8d966ae1b18.

## 10 December 2026 — Home feed and comment retry-state corrections

### Home feed initial-load state

- The feed's no-posts branch previously displayed its successful empty-feed explanation after an initial network load failed. It now selects one of four explicit states: initial loading, load error, successful empty, or content.
- Initial load failure uses NexoErrorState with Refresh retry. Existing posts remain visible while a refresh is in progress or when a refresh fails; only a successful no-post result shows the scope-specific empty state.
- Added NexoFeedContentState and five JVM cases covering initial loading, initial error, successful empty, cached content through refresh/failure, and blank error normalization.
- Commits: feed resolver f6b7c098bbb14c110d086b1e70223d22a4871f80; unit tests 278ec5d6be42f1ddd1c23e38ccb419063b8cce01; LiveFeedScreen integration 6dc2f800dfdf00206b9f8bbe00e42e7d9a86232e; tested-state wiring bcee9a3f20593a2f33519d0e9e0004b7ec4e2bc1.

### Post comments initial-load retry

- The post Comments dialog's empty initial-load error now uses NexoErrorState with Retry, rather than a passive inline message that required closing/reopening the dialog.
- Extracted loadInitialComments() so first load and retry share the same cursor reset, loading guard, cancellation propagation and finally-based loading reset. A thrown repository exception is converted to a visible retryable error.
- Older-comment paging now catches and surfaces thrown exceptions as well as returned failures; the current cursor remains in place so Load older comments can be attempted again.
- Commits: initial comments retry ded9169a63825f361ef4b503a6f521660797df16; older comment exception handling 11227f46c698b28ac70008f211a8b56976dd5894.

### Verification boundary

- Source read-back confirms the four feed-state branches are wired to the new resolver and the comment dialog uses the retryable error component. The five JVM test methods are committed but have not been executed in this session.
- These are Android UI/state-handling changes only. No RPC, pagination cursor contract, DB schema, RLS, Storage or production backend behavior changed. Fresh Codespaces build/JVM and Compose verification is pending.

## 10 December 2026 — Home Stories and Friends retry states

- Extracted `loadHomeStories()` and `loadHomeFriends()` from the initial `LaunchedEffect`, preserving the same repositories, limits, result mapping, cancellation handling and loading indicators.
- Home Stories initial-load errors now use `NexoErrorState` with Retry; the same loader is used for initial load and retry.
- `HomeConnectionsStrip` now receives an `onRetry` callback. If the Friends request failed and no friend data is available, the strip renders `NexoErrorState` with Retry. The previous “Your accepted friends will appear here” empty message is shown only after a successful empty response.
- Added no backend calls, tables, permissions or notification behavior; this is a client-side retry-state improvement.
- Source commit: `188b2a67fbaab2b038973553487be811da1e53b3`.
- Read-back confirmed the one `HomeConnectionsStrip` call site supplies the new callback. Codespaces compilation, JVM tests, Compose execution and physical-device behavior remain pending.


## 10 December 2026 — Hosted runner result for Home retry-state batch

- Android Build #2052 / run `48466068481`, job `148878307823`, completed failure before any job step. A separate jobs query reported `steps=null`.
- Compose #304 / run `48466068464`, job `148878308443`, likewise completed failure with `steps=null`.
- These jobs did not check out source, execute the new dialog-source guard, invoke Gradle/JVM tests or start an emulator. They provide no compile or instrumentation result and are recorded as runner-startup failures.
- The Home feed/comments/Stories/Friends retry-state source and new `NexoFeedContentStateTest` still await a Codespaces build and a working Compose runner.

## 10 December 2026 — Additional conversation and media heading semantics

- Replaced the Chat toolbar's conversation participant/group name with `NexoHeadingText`, retaining the exact `titleMedium` text style and bold weight while exposing it as a TalkBack heading.
- Replaced the foldable Reels information pane's “NEXO Videos” title with `NexoHeadingText`, preserving its white `titleLarge` style.
- Replaced the Profile Albums section and selected album title with `NexoHeadingText`, keeping their existing `titleLarge` bold presentation.
- Commits: Chat `3a841fc8c76c01c5ba5c60c9299cb25cea60305e`; Reels tabletop `f6e2805664841d33039a1c37a9d4eafa1ff68a4c`; Profile Albums `302e3302c6ec3a0f7b1d0e60e7696952b2ab85a8`.
- These are semantic-only UI changes. Android compilation, Compose regression execution and TalkBack traversal are pending; no backend or navigation contracts changed.
## 10 December 2026 — Non-empty Home load-error fallbacks

- Normalized returned-failure messages from Home feed loading, Friends strip loading, initial comment loading and older-comment pagination. A null, empty or whitespace-only message now uses the appropriate “Please try again” fallback instead of showing blank copy or being interpreted as a successful empty result.
- Commit: `47013384f02f451202616748f6f03a0b28bb18ed`.
- No repository contract, cursor, RPC, backend or permission behavior changed. Current-main Codespaces/JVM/Compose verification remains pending.
## 10 December 2026 — Navigation state continuity and saved-state hardening

### Account-scoped tab-state restoration

- The root tab-state holder originally used `themeOwnerId`, which is loaded asynchronously after the Supabase session event. During Activity recreation, that value could temporarily be null, causing the holder to initialize under a different key and miss its saved account state.
- Added `saveableUiOwnerId` using `rememberSaveable`. The authenticated user ID is copied into it as soon as the session event is processed; the key is cleared on `SessionStatus.NotAuthenticated`. `NexoAccountTabContent` uses this stable identity key while theme preference loading continues to use its separate `themeOwnerId`.
- Added `accountScopedTabStateRestoresWhenOwnerKeyIsSavedAcrossProcessRecreation()` to the navigation Compose test file.
- Commits: owner key `73bb6275d182de56ed2c2d6e8a19d6dd681ff31a`; test `b507cbbc1ab8c4282b349269ddcf11684dfdd44f`.

### Search and filter drafts across root tabs

- Changed simple search/filter UI state to `rememberSaveable` in Friends (`searchQuery`), Discover (`searchText`, `searchCategory`), Groups (`groupSearchText`), Messages (`requestFilter`, `searchQuery`, `showArchived`) and Channels (`search`, `showSubscribed`). The lists/results continue to reload through their existing repository flows; no search RPC, paging or privacy query was changed.
- Commits: Friends `c1f6d83148bb68298adc37cec91496543d7c61dc`; Discover `c5299469734bc5196b97f53c11a989ab3a8e5aac`; Groups `f50978c73d7f7e2d0667d355b894506818b98823`; Messages `8927620675b732fda6114f90dc8a813ba3881926`; Channels `41f0b26178aaa3fc9920b257ba078f81e2ad96b6`.

### Nested adaptive Messages state

- `NexoAdaptiveMessagesLayout` now owns a nested `SaveableStateHolder`, separate from the root tab holder. The inbox uses a stable `inbox` key; each Chat uses `conversation:<conversationId>`. Compact inbox/chat switching therefore preserves the inbox search/filter draft and per-conversation saveable state; wide layout continues to keep the inbox mounted alongside Chat.
- Passed `selectedConversationId` as the conversation state key from MainActivity.
- Added Compose regressions for compact inbox/Chat round-trip, separate state for two conversation IDs and restoration across saved-state recreation.
- Commits: layout helper `c97552ab515f532841ee08eca06c24a250451a82`; MainActivity key `5bb05e197a3ce6e242841df222ac24bcb4c818cd`; state-isolation test `1c272bb5b7155025f5ae0c994108ff0f00123367`; saved-state test `a522642baf16bd746566199d2ccb20c5b45e6b2e`.

### Hosted runner result

- Android Build #2067 / run `48467184844`, job `148882078401`, failed before the first workflow step (empty step list).
- Compose #319 / run `48467184876`, job `148882077941`, likewise failed before any step (empty step list).
- No checkout, Python architecture guard, Gradle compile, JVM test or emulator instrumentation ran. The new navigation state source/tests remain pending the next Codespaces build and a working KVM runner.
## 10 December 2026 — Remaining root-screen browsing preferences

- Changed the Home feed scope selector and Reels feed scope selector to `rememberSaveable`, preserving the user's selected content scope when returning to those root tabs.
- Groups now preserves whether the user is viewing My groups or Invitations. Alerts preserves the selected category and unread-only filter. Messages preserves the missed-call filter in Call History.
- Own Profile preserves its selected Posts/Photos/Videos/Reels section. Other-member Profile preserves its selected section, relationship-list type and relationship search query, all keyed by the viewed user ID.
- Profile Albums preserves the selected album ID per member. Read-back confirms `LaunchedEffect(selectedAlbumId)` calls the existing `refreshItems(id, clearBeforeLoad = true)` so album items are re-fetched under the existing privacy-filtered repository path after restoration; album item objects themselves are not serialized.
- Volatile loading/paging flags, reaction state, active video playback state, selected media objects and unsent content drafts remain transient rather than being written to saved instance state.
- Commits: Home feed `a1f435b75690f076410067711a038d957ece2520`; Reels `5367df682e9376c425a63200776ddfc2de8451ec`; Groups `fc4b04bfd03e3aeed26ce44d61618fbf3f1c2e67`; Alerts `e2df9905ea869c9a7a8feab6722ab87dde99d480`; Messages `62759265f9d7eb4f5f062ffd1f42fb1e299f320c`; own Profile `5262103c89c7a46e480679d94b119735f71689d1`; member Profile `d3dab3f80def1492beb5e447ecd96b00ae2cd7f5`; Profile Albums `2da7ee19a317ceb18faef48afeae0b7fc2b69e7d`.
- This completes the current source-only root browse-state coverage pass. Compose/Activity recreation and physical device acceptance remain open until a working runner/device executes them.
## 10 December 2026 — Home and Reels deep-scroll restoration

### Problem found

- Root tabs and their simple filter values were retained, but Home and Reels each ran a feed-scope `LaunchedEffect` on re-entry that explicitly scrolled to item 0. This overrode the `LazyListState` saved position.
- Home also reloads paginated content rather than serializing post objects. Reels reloads its first page and auto-pages based on the visible index. A saved index can be beyond the initially re-fetched page.

### Implementation

- Added `lastRequestedFeedScope`, saved first-visible item index and saved pixel offset to both Home and the main Reels screen using `rememberSaveable`.
- Switching to a different feed scope still resets scroll to the top; returning to the same scope re-fetches from the start without that reset, then restores the saved index/offset once enough list data is available.
- Home catch-up uses its existing cursor-based repository paging. Reels catch-up uses the existing offset-based `ShortVideoRepository.loadVideos` paging. Each path is capped at `NEXO_FEED_SCROLL_RESTORE_MAX_PAGES` (8), stops on an error or a page that makes no progress, and then restores the closest available position.
- The Reels pagination observer is paused during the bounded restoration pass to avoid competing auto-load requests; it resumes after restoration and retains the prior near-end auto-page behavior.
- Profile Reels retains its existing separate loading path and has not been modified.

### Tests and commits

- Added `shouldResetNexoFeedScroll(previousScope, requestedScope)` and three JVM cases for first entry, changed scope and return to the same scope.
- Home `5655dcf6ed71536f6c81245d87a364b5ebe98ccd`; Reels `91c6370b055fff1901e7427fc12a126048f9d12b`; helper/restore cap `916fafa81113c6ab14cd776d350c5db6ee4b58f3`; tests `65e2d25457959f781a0ea4bde9f60654224b9af5`.

### Verification boundary

- Read-back confirms both feed screens now save their scope/index/offset and restore from the existing paginated repository contracts. The new JVM methods are source-only until the next Codespaces run.
- Android Build #2079 / run `48468159020`, job `148885355312`, and Compose #331 / run `48468158941`, job `148885354668`, both ended before their first job step; independent job queries returned empty `steps`. No Python guard, Gradle, JVM or emulator task executed.
## 10 December 2026 — Kotlin compilation failure and fixes from owner-provided Codespaces log

### Build evidence

- The supplied log is from `/workspaces/NEXO-Android` at source SHA `f014323f917fe41021628a851f800a0e01e9f908`. It verified the Gradle 9.5.0 wrapper checksum and passed the migration filename guard (10 baseline tests; 113 tracked SQL file inventory), 25/25 Deno security tests, 12/12 migration reconciliation tests, 6/6 SQL structure tests and 2/2 shared dialog architecture tests.
- Kotlin compilation then failed in `:app:compileDebugKotlin`. `NexoShortVideoScreen.kt` had two unresolved `mutableIntStateOf` references at the saved Reels scroll index/offset declarations; related type-inference and comparison diagnostics followed. `NotificationsScreen.kt` had four unresolved calls to the local `reloadNotifications()` helper from effects declared above the helper.
- No JVM unit-test task completed, no universal or ABI APKs were assembled, and no APK or `latest.json` update was published. The version string `0.2.3+cs.f014323f` and code `2026121002` were printed before test execution and are not evidence of a releasable build.

### Corrections committed to main

- Reels: added the missing `androidx.compose.runtime.mutableIntStateOf` import. The existing `rememberSaveable` Int index and scroll-offset state are unchanged. Commit `c41fadfe24870015e027b9490316ccceb6abbf74`.
- Notifications: moved the initial filter reload effect and the realtime/reconciliation polling effect below the local `reloadNotifications(preservePosition)` declaration. The `restoreNotificationPosition` and `appendNotificationPage` helpers remain ahead of it; the 45-second polling, realtime subscription and scroll-preservation behavior are unchanged. Commit `0650e1f090e52ddf7d593339fadd624d31d394f5`.
- GitHub read-back confirms that the integer-state import exists and the notification reload helper now appears before both effects that call it; there are no remaining `reloadNotifications` references above the declaration.

### Verification status

- Source changes are committed and read back on `main`. They have not yet been compiled in a fresh Codespaces run. The current-main build must be rerun to verify Kotlin compilation, JVM tests and APK assembly. No success is inferred from the prior failed log.
## 10 December 2026 — Hosted verification attempt after Kotlin fixes

- Android Build #2087 / run `48472733774`, job `148900720819`, completed failure with `steps=null`.
- Compose #339 / run `48472733376`, job `148900719654`, completed failure with `steps=null`.
- No runner steps executed: neither job checked out source, ran the shared-dialog guard, compiled Kotlin, executed JVM tests or started the emulator. This is a pre-step hosted runner failure; it provides no result for the corrected source.
- The next verification is the owner-run current-main Codespaces build. Compose runtime acceptance stays open.

## 10 December 2026 — Exact call-lifecycle migration source recovered from live history

### Recovery evidence
- Queried `information_schema.columns` read-only and confirmed the live `supabase_migrations.schema_migrations` table stores both `statements text[]` and `rollback text[]`, in addition to version/name metadata.
- Queried only version `20261202052806`. The record is `nexo_call_lifecycle_reliability`, contains exactly one SQL statement, and its rollback array is null. The full `statements[1]` text was read directly and byte-for-byte compared with the restored source; the strings match exactly. No DDL, migration, repair or cron command was executed.
- Restored that exact statement as `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql`. The statement creates the original 90-second call-expiry routine, its original execute ACL and the `nexo-call-expiry-every-minute` cron schedule. The DO block first unschedules a same-named job if present, then schedules it once per minute.
- A separate live read-only catalog check confirms job ID 4 is active, with the exact same name, schedule and command. The current function body is not byte-identical to the recovered initial body because tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` later changes the no-joined-participant predicate to `joined_at is not null` and narrows its execute grant to service_role. That tracked overlay does not alter the cron job. The original statement therefore accounts for the previously unexplained scheduler.
- No sensitive metadata (including `created_by`) was copied into Git. This recovery is source restoration, not replay.

### Updated migration inventory and order
- The tracked migration inventory is now 114 files against 112 live ledger records: 112 mapped, 36 exact version/name matches, 76 version drifts, two tracked files without live ledger rows (`posts_foundation` and `nexo_friend_request_group_invitation_push`), and zero live-only ledger rows.
- The restored file uses the exact live version `20261202052806`. Its position relative to the tracked incoming-call-push file exposes one further order inversion: local prefix order puts the recovered file before `20261202051440_nexo_incoming_call_push_notifications.sql`, while the live ledger orders `20261202051440 / nexo_incoming_call_push_notifications` first. With the restored file included, the comparison is 12 adjacent descents and 204 pairwise order disagreements. Four historical duplicate-prefix groups remain unchanged.
- `posts_foundation` is already present in the current repository and its historical branch blob was independently confirmed identical to the main-branch blob. Its absence from the live ledger remains unexplained; do not replay it blindly. The friend/group push file remains a tracked unapplied migration and still needs isolated push tests.

### Verification boundary and next action
- The CSV and documentation were updated to reflect the source recovery. The static inventory/counts were recomputed from the 112 live version/name records and current CSV; the actual Codespaces migration guards/build still need to run against the new commit.
- The connected Supabase account currently exposes only the production NEXO project and no development branches. No disposable non-production project/accounts are available, so live SQL/security/social tests remain disabled. Do not create paid infrastructure or use production for destructive tests.
- No production object, grant, cron job, migration history row, Edge Function, Storage policy or user data was changed. The remaining migration-order and isolated-test gates stay open; no Milestone 0 or Milestone 1 completion is claimed.

## 10 December 2026 — Applied migration SQL source recovery

### Live history inspection
- Confirmed the migration ledger stores one SQL statement per row: 112 rows, each with statement cardinality 1; zero empty statements and zero non-empty rollback arrays.
- All retrieved statements were treated as historical data. No SQL was executed from the ledger.

### Fourteen exact source recoveries
- The live-only call-lifecycle source was restored in commit 2e550809e1d84c78f4e65d8bbfd31fd062152d8a.
- Ten mapped SQL sources were restored from exact ledger statements in commit 1cfb84b4a501f260f974104922d1c91adeaaf67d.
- Three further mapped sources were restored in commit 3babbcb2d5e646326e8fc02fe0d831b2103f64b1.
- GitHub readback compared all 14 source files byte-for-byte with their corresponding live statements[1] values; all 14 matched exactly.

Material historical content recovered includes both accepted-message-request-preservation branches, the missing nexo_albums_delete(uuid) RPC and ACL, and the original 10,000-character idempotent-send migration followed by the later 4,000-character contract-fix migration. The full list is in docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.

### Inventory and remaining gates
- Current inventory: 114 tracked SQL files / 112 live records; 112 mapped; 36 exact timestamp/name matches; 76 version drifts; two tracked-only files; zero live-only rows.
- Fourteen source files now exactly match their applied statements. The 76 timestamp drifts, four duplicate prefix groups, 12 adjacent order descents and 204 pairwise order disagreements remain open.
- The two tracked-only migrations are posts_foundation and nexo_friend_request_group_invitation_push; neither was replayed or marked applied.
- The connected account still exposes only production NEXO and no development branches; no isolated replay target is available.
- No production DDL, schema object, ACL, cron schedule, ledger row, Edge Function, Storage policy or user data was changed.
- Android Build #2090 / run 48484960328 (job 148941444152) failed before the first runner step (steps=[]); no source checks or build tasks ran. Fresh current-main validation and Supabase CLI migration-fetch reconciliation remain pending.
- Next: inspect supabase migration fetch --help in Codespaces; use the current CLI's documented fetch command and verify the full source/order comparison before any replay. Do not use migration repair, db push, bulk renaming or direct production DDL to force alignment.

- Hosted verification attempt after the migration-source recovery commits (10 December 2026): Android Build #2090 / run 48484960328, job 148941444152, completed failure with steps=[]. The job did not check out source or run any filename guard, Python test, Gradle compile, JVM suite or APK task. This is a pre-step runner failure, not a source/build failure. Fresh Codespaces validation of current main remains pending.

## 10 December 2026 — posts_foundation history gap and live RPC audit

- Git path history confirms `20261201120000_posts_foundation.sql` was added to the repository in commit `a5b0127273f1788e76589a774f78f5454b913650` on 1 December 2026.
- Searched all 112 live `statements[1]` values using exact patterns. No stored statement defines `CREATE TABLE public.posts`, `public.post_reactions` or `public.post_comments`; no statement defines base `public.nexo_posts_create(...)` or legacy `public.nexo_posts_get_feed(...)`. A broad substring search is insufficient because later migrations reference these names and define related helpers.
- Current production tables exist with base columns and later extensions. RLS is enabled, no policies exist and no direct anon/authenticated table grants exist. Aggregate row counts (only): 7 posts, 11 reactions, 6 comments. This does not identify how the original objects were deployed.
- Current legacy `nexo_posts_get_feed(integer,integer)` is still SECURITY DEFINER and authenticated-executable; the body does not call `nexo_posts_can_view_post`, `nexo_profile_lock_blocks_view`, or `user_blocks`. The current Android Home uses the protected cursor RPC; no current Android caller of the legacy function was found. Existing two-account regression assertions for locked-profile/blocked-post behavior are still unrun.
- Marked the README investigation task complete as an audit, not as a deployment reconciliation. The source stays tracked-only; do not replay it or insert a guessed history row. After migration order is reconciled, add a forward compatibility-preserving visibility fix and run the guarded two-account suite in an isolated non-production project. See `docs/MIGRATION_SOURCE_DRIFT_AUDIT.md` and `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md`.
- No production table, function, ACL, migration row or data was changed.

## 10 December 2026 — Friend-request/group-invitation push migration live audit

- Read the live trigger catalog for friend_requests, group_invitations and member_notifications.
- Confirmed enabled inbox triggers plus enabled legacy push-only insert triggers on friend_requests and group_invitations. Current inbox writer functions do not enqueue FCM; the legacy push-only functions enqueue old sender_id/invited_by route keys. The friend-request-accepted trigger also uses the legacy sender_id route key. member_notifications has no generic push-dispatch trigger.
- Confirmed unique queue deduplication index uq_nexo_push_event_device on (recipient_id, device_id, notification_type, payload.event_id).
- Confirmed the integer-priority overload of nexo_notifications_record and the service-role-only nexo_push_enqueue_to_active_devices RPC exist. The RPCs deny direct authenticated/anon execution; the new trigger functions call them within SECURITY DEFINER context.
- Reviewed the tracked migration 20261207090000: it normalizes route metadata, enqueues only after the central notification writer accepts the event, and drops the two legacy push-only triggers. This avoids retaining two competing enqueue paths.
- Decision: mark live catalog review complete, but keep the migration un-applied. The project has no disposable non-production branch/project, so two-account push delivery, preference-disable, blocked-user, event deduplication and route-navigation tests cannot yet run. Do not apply to production or mark the migration applied.
- No live schema, trigger, function, ACL, queue or user data was changed.

## 10 December 2026 — Registration rate-limit source recheck

- Located the prior Library artifact `Pasted text(3).txt` (file ID `file_00000000ab9c8211aecd814a91c197a6`) and read its complete 2,777-character definition for `nexo_check_registration_availability(text,text,text)`.
- Compared it with fresh live `pg_get_functiondef`; exact equality holds after newline normalization.
- Rechecked the live table: exactly three columns (`ip_hash` primary key, `window_started_at timestamptz default now()`, `request_count integer default 0`); RLS enabled, no policies, no direct anon/authenticated grants and only the PK index.
- Exact-pattern scan of all 112 stored migration statements found zero CREATE TABLE definitions for `nexo_registration_check_limits` and zero CREATE OR REPLACE FUNCTION definitions for the RPC. The function source is recovered, but the table's original migration/source and deployment order are not.
- No registration cleanup cron exists. The table has two rows, both older than one day and past their rate-limit window. The query returned aggregates only; no hashes or row content was read. No data was deleted.
- Kept README task open: do not invent a migration timestamp, add reconstructed historical DDL, or apply a cleanup migration until CLI history/order reconciliation and isolated replay. Future cleanup should be bounded and tested for active-window preservation, maximum batch size and idempotent repeat execution.
- No production schema, function, grant, cron, migration history or user data was changed.

## 10 December 2026 — Read-only CLI migration fetch workflow added

- Added `ci/audit-live-migration-history-codespaces.sh`. It requires a Supabase CLI whose migration fetch/list help exposes `--remote`, then targets the known NEXO project ref explicitly.
- The script creates a fresh `/tmp/nexo-migration-audit.*` workspace and copies only `supabase/config.toml`; fetched history SQL, CLI logs, a SHA-256 comparison CSV and summary JSON remain in that temporary directory. It does not write to the repository's `supabase/migrations` directory.
- It compares all 112 live version/name rows in `docs/MIGRATION_RECONCILIATION.csv` with fetched SQL and tracked sources, reporting byte-exact matches, source differences and missing files. It is evidence generation only.
- Added a `bash -n` syntax check for the helper to `ci/build-apk-codespaces.sh`; this does not contact Supabase or require a token during the Android build.
- Local shell syntax verification passed for this exact helper source. The live fetch has **not** been run here because no Codespaces shell is attached to this conversation; the next owner Codespaces run will execute it. No production migration, schema object, ACL, cron job, data or ledger row was changed.


## 10 December 2026 — Codespaces Supabase CLI prerequisite handled

- The first owner run completed git pull --ff-only origin main, then the audit exited at its initial prerequisite check with: Supabase CLI is not installed. It did not reach migration fetch, migration list, or any remote database operation.
- Updated ci/audit-live-migration-history-codespaces.sh to prefer a globally available supabase executable and otherwise run npx --yes --package supabase@latest supabase using Node.js 20+. The fallback is cached by npm and does not edit package.json, lockfiles, or repository node_modules.
- Both history commands continue to pass the explicit --remote project target. The helper remains fetch/list-only: no migration repair, push, replay, DDL, or data write was added.
- Updated the migration source audit guide and README to document the Node.js requirement and fallback. The exact updated helper still needs a shell syntax check and a fresh owner Codespaces run; remote history has not yet been fetched or compared.
- Production schema, migration ledger, ACLs, cron jobs, and user data were not changed by the failed prerequisite attempt or this code/documentation update.


## 10 December 2026 — Node-free Supabase CLI bootstrap added

- Owner reran the audit after the prior npx fallback commit. `git pull --ff-only origin main` and `bash -n ci/audit-live-migration-history-codespaces.sh` completed; the helper then reported that neither a global Supabase CLI nor the `npx`/Node.js pair was available.
- Updated the helper with a third path: download Supabase's official installer from `raw.githubusercontent.com/supabase/cli/main/install`, syntax-check that installer, and run it with `--install-dir` and `--no-modify-path` into an isolated `/tmp/nexo-supabase-cli.*` directory. The upstream installer downloads the latest stable release and checks its published archive checksum when available. The downloaded CLI is invoked from that temporary directory and removed when the audit exits.
- The audit still explicitly gates on `migration fetch` and `migration list` both exposing `--remote`, and runs only those two read operations against the configured project ref. No database write, migration repair, replay, push, production DDL or data mutation was added.
- README and migration audit documentation now describe the Node-free bootstrap. This new helper revision needs a fresh shell syntax check and owner run; the live migration history is still not fetched or compared.


## 10 December 2026 — Supabase migration audit config isolation fix

- Owner's latest Codespaces run successfully bootstrapped the official Supabase CLI 3.5.0, but stopped before any remote command because the audit required `supabase/config.toml`, which is not present in this Android repository.
- Corrected `ci/audit-live-migration-history-codespaces.sh`: it now checks for the tracked migrations directory and reconciliation CSV, then creates a minimal CLI `config.jsonc` only inside its isolated `/tmp/nexo-migration-audit.*` workspace. It no longer assumes or copies a repository-local Supabase config. The CLI's remote target remains the explicit `--remote=ruerfdxpbywfyqtgzopi`; the temporary local project ID does not select the hosted target.
- This is a read-only workflow correction. The script still runs only `migration fetch` and `migration list`, compares fetched SQL with tracked sources, and does not run migration repair, push, replay, DDL or data writes.
- Shell syntax and the fresh remote fetch/list run must be verified by the owner in Codespaces. No production database command ran in the failed attempt; no production state was changed.


## 10 December 2026 — IPv4-compatible Supabase migration audit connection

- The owner's latest Codespaces run passed the CLI bootstrap and temporary config.jsonc setup, then Supabase reported that the Codespaces network does not support IPv6. The read-only fetch could not connect using the project reference's direct database endpoint; no migration SQL was fetched and no database change occurred.
- Updated ci/audit-live-migration-history-codespaces.sh to accept an optional NEXO_SUPABASE_DB_URL environment variable. When set, the helper requires a PostgreSQL URL on a Supabase pooler host and passes it as the explicit --remote=<url> target for both migration fetch and migration list. Without it, the existing explicit project-ref behavior remains. The connection string is not intentionally printed or committed.
- For an IPv4-only Codespace, configure NEXO_SUPABASE_DB_URL as a Codespaces secret using the project's Session pooler connection string (not a direct database host). Keep the password private; URL-encode special characters in it. Do not paste the URL into chat or commit it.
- Next owner verification: pull the commit, run bash -n ci/audit-live-migration-history-codespaces.sh, then run the audit with the secret available in the terminal environment. The workflow remains limited to remote migration fetch/list and local comparison; no repair, push, replay, DDL or data writes.


## 10 December 2026 — Live migration SQL byte-integrity comparison

- Bypassed the Codespaces IPv6 limitation without changing the audit script or production: used the connected Supabase integration for a read-only SELECT against `supabase_migrations.schema_migrations` and GitHub's read-only contents API for tracked migration blob metadata.
- The live ledger returned 112 rows, each with exactly one stored SQL statement. All 112 rows map to a tracked migration source through `docs/MIGRATION_RECONCILIATION.csv`; the two tracked-only migrations remain outside the live ledger and there are no live-only rows.
- Computed each live statement's Git blob SHA-1 using the canonical `blob <UTF-8-byte-length>\0<statement-bytes>` encoding and compared it with the GitHub blob SHA for its mapped tracked SQL file. Result: **69 exact byte matches; 43 byte mismatches**.
- Breakdown: of 36 migrations whose tracked filename version/name exactly matches the live ledger, 17 are byte-exact and 19 differ. Of 76 filename version/name drifts, 52 are byte-exact and 24 differ. Every live row has one statement; no tracked source was missing.
- The 43 byte mismatches are not automatically semantic SQL changes. Initial spot-checks include comment-only and final-newline differences as well as substantive source-length/content differences. Review each source diff before restoring or editing any migration. Do not overwrite sources blindly, rename migrations, repair the ledger or replay SQL as part of this audit.
- Per-migration hashes, byte lengths, filename status and exact-match flags are recorded in `docs/MIGRATION_SQL_BLOB_AUDIT.csv` (commit `a6d59a2c1999632a432b29f0780629e542c578e3`). This operation executed SELECT only; no schema, data, ACL, cron or migration-ledger changes were made.


## 10 December 2026 — SQL lexical-token equivalence review completed

- Reviewed all 43 byte-mismatched live/tracked source pairs in batches against their live `statements[1]` payloads. A second lexical comparison strips SQL line/block comments, ignores insignificant whitespace, preserves quoted string values and quoted identifiers, tokenizes operators/punctuation, and applies PostgreSQL's case-folding behavior for unquoted identifiers.
- Result: **43/43 byte-mismatched pairs have identical SQL token streams**. Together with the 69 byte-exact pairs, all **112/112 applied migrations have token-equivalent tracked SQL sources**. No executable SQL-token discrepancy was detected in the mapped sources.
- This is a source-integrity check, not a PostgreSQL parser/type-check or a runtime test. It does not authorize replaying any migration. Keep the 43 tracked files unchanged; their raw-byte differences are comments/formatting/whitespace and should not be “recovered” by replacing source text.
- Content provenance is therefore reconciled at token level. Remaining migration work is filename/version alignment and the four duplicate-prefix groups, while retaining the two tracked-only migrations as pending and preserving the unresolved deployment provenance of `posts_foundation`.


## 10 December 2026 — Reproducible 112-row filename-order recheck

- Re-read the current live migration list and reconciliation CSV. All 112 live ledger rows map one-to-one to tracked migration files. The two tracked-only files have no live-ledger sequence position and are excluded from pairwise order calculations.
- Compared live ledger order to tracked filename order using the 14-digit prefix and then the full filename as a deterministic tie-break for the four shared-prefix groups. Result: **9 adjacent descents and 204 pairwise order disagreements**. The 36 exact filename/version/name matches and 76 filename drifts remain unchanged.
- The earlier historical note's 12-adjacent-descent figure is not reproduced by this explicit 112-row method; the reason for that three-descent difference is not yet established. The 204 pairwise count is reproduced. Use 9/204 as the current method-defined result and retain the earlier 12 figure only as a historical snapshot until its calculation is traced.
- The per-row sequence, filename rank, displacement and inversion count are recorded in `docs/MIGRATION_ORDER_AUDIT.csv` (commit `814d5b8ec8cb0a5fc3c2984e0b5152963121916a`). Four duplicate-prefix groups and both tracked-only migrations remain unresolved. No migration file was renamed, replayed or edited; no live ledger or production database state was changed.


## 10 December 2026 — Tracked-only migration provenance and filename-alignment plan

- Completed a fresh read-only production catalog/history review. The connected Supabase account exposes one project (NEXO, ACTIVE_HEALTHY) and zero development branches. No non-production replay target is currently available; no new branch/project was created.
- `20261201120000_posts_foundation.sql`: Git path history shows its only introduction commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. A precise regex scan of all 112 live migration statements found zero base CREATE TABLE statements for `public.posts`, `public.post_reactions`, or `public.post_comments`, and zero definitions for `nexo_posts_create` or `nexo_posts_get_feed`. Those tables and RPCs exist in production, but their original migration/deployment provenance is not in the current ledger. The first ledger migration, `20261201102602_nexo_posts_comments_read.sql`, references posts and comments before the tracked foundation's 12:00 filename prefix. Live tables contain later extensions and aggregate counts are 7 posts, 11 reactions and 6 comments; all three tables have RLS enabled, zero policies and no direct anon/authenticated table privileges. Do not replay, renumber or mark the foundation applied. The live legacy feed RPC remains authenticated-executable SECURITY DEFINER without shared profile-lock/block visibility checks; record as a separate forward-fix item after provenance/replay gates.
- `20261207090000_nexo_friend_request_group_invitation_push.sql`: Git history shows initial addition on 7 December 03:23:09 UTC, accepted-friend route update at 03:23:42 UTC and legacy trigger cleanup at 16:49:50 UTC. It is absent from the 112-row ledger. The live inbox triggers for new friend requests and group invitations do not enqueue FCM; the old push-only triggers remain enabled on both tables. The acceptance trigger already enqueues but retains legacy route metadata. The integer-priority notification writer overload, active-device enqueue function and event-id deduplication index exist. Legacy push-only trigger functions have no direct anon/authenticated EXECUTE. Keep this migration pending for isolated two-account preference/block/deduplication/navigation tests; when ready, generate a new timestamp after the live ledger maximum rather than treating the 7 December prefix as applied history.
- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.

## 10 December 2026 — Posts-foundation dependency-window clarification

The 10:26 live migration creates the PL/pgSQL comment-reader that refers to posts/comments, but does not alter those base tables. A read-only scan shows the first live migration that actually alters a base post table is 16:06 (`20261201160600 / nexo_posts_media_attachments`). The tracked foundation file's 12:00 prefix lies between them, so it is a plausible location in the historical sequence. This does not prove the foundation was executed or registered outside the migration ledger. Its deployment event remains unresolved; do not replay or mark it applied based on timestamp fit alone.


## 10 December 2026 — Historical evidence review and applied-ledger filename alignment

- Historical review result for `20261201120000_posts_foundation.sql`: source introduced in Git commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. GitHub reports no push workflow run associated with that commit; the repository workflows are Android/build workflows and contain no Supabase migration deploy command. No relevant pull request/deployment artifact was recovered. The live ledger has no row or stored SQL statement defining the base posts tables or foundation RPCs. The tables and RPCs nevertheless exist in production. The 12:00 filename timestamp is a plausible sequence slot after the 10:26 comment-reader function migration and before the 16:06 media ALTER migration, but this is not proof of execution. Whether the schema predated the ledger snapshot or was applied outside tracked migrations remains unknown.
- Historical review result for `20261207090000_nexo_friend_request_group_invitation_push.sql`: the Git source was introduced and later amended on 7 December; no live migration row exists. Live friend-request and group-invitation tables still have legacy push-only insert triggers enabled. Keep the source pending for isolated two-account tests.
- Repository-only alignment has now been prepared for the 112 migrations that are actually recorded in the live ledger. **76 filenames were renamed** to `<live_version>_<live_name>.sql`; 36 were already exact. The two tracked-only files above remain unchanged. Every mapped migration name now matches its ledger version and name.
- Every rename reuses the original Git blob SHA; migration SQL bytes are unchanged. The 112-row order audit now reports **0 adjacent descents / 0 pairwise order disagreements**; all 114 tracked filenames have unique 14-digit prefixes.
- **Important operational boundary:** this is a repository filename alignment only. It does not prove a clean replay or authorize `supabase db push`. A read-only `supabase migration list --remote` is expected to show 112 matching applied migrations plus the two tracked-only local files. Do not run `db push`, `migration repair`, `db reset --linked`, production DDL or replay until the posts-foundation provenance is resolved and an isolated non-production replay passes.
- This alignment is one atomic Git commit on the existing `main` branch. No branch was created and no production database object, migration-ledger row, data, trigger or function was changed.

## 10 December 2026 — Applied-migration identity verification passed

- Owner-provided Codespaces output confirms **13/13 migration reconciliation tests passed** (Ran 13 tests in 0.096s; OK). The static reconciliation inventory guard passed: 114 tracked SQL files, 114 CSV rows, 112 mapped/exact, zero version/name mismatches, two unmapped tracked sources and zero live-only rows. The filename guard passed with 114 unique 14-digit prefixes.
- Independently checked the connected NEXO project (ruerfdxpbywfyqtgzopi, status ACTIVE_HEALTHY) via the Supabase integration's read-only migration listing. The remote result has 112 rows and no duplicate versions. Its complete (version, name) set matches the 112 mapped CSV identities exactly: zero remote identities missing from the CSV and zero CSV identities absent remotely. All 112 mapped local_file values are exactly <live_version>_<live_name>.sql.
- The remote list's latest recorded version is 20261206035038 / nexo_messaging_idempotent_text_send_contract_fix. The two local-only sources remain intentionally outside remote history: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql.
- This independently closes the filename/version/name identity comparison. It does not prove fresh replayability or resolve historical execution of the posts foundation. No production schema/data/function/trigger/ACL/storage/ledger mutation occurred; only a read-only project migration listing was used.
- **Next gate:** continue source-only provenance and isolated replay planning for the two pending migrations. No db push, repair, linked reset, production DDL or replay until a disposable non-production target is available.
## 10 December 2026 — Tracked-only migration source review

- Read-only production trigger catalog confirms `friend_requests` has the existing `nexo_notifications_friend_request_insert` AFTER INSERT trigger and `nexo_notifications_friend_request_accepted` AFTER UPDATE OF status trigger; `group_invitations` has the existing `nexo_notifications_group_invitation_insert` AFTER INSERT trigger. The original `20261203025712_nexo_in_app_notification_center.sql` source creates these bindings. Therefore the pending friend/group push source correctly replaces existing handler functions rather than adding duplicate inbox triggers.
- The two legacy push-only insert triggers (`nexo_push_friend_request_insert` and `nexo_push_group_invitation_insert`) are still active in production. Current friend-request and group-invitation notification handlers do not directly enqueue push; the accepted-friend handler already does. The pending source adds enqueue calls after the central writer returns a notification ID and drops the two legacy triggers, avoiding two independent push paths.
- Catalog review verified the required `nexo_notifications_record` integer and smallint overloads and `nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb)`. All are SECURITY DEFINER with empty search_path and no direct anon/authenticated EXECUTE. The pending replacement trigger handlers use the same hardened pattern.
- `20261201120000_posts_foundation.sql` is unsafe to replay against the extended live schema: its `CREATE TABLE IF NOT EXISTS` statements do not reconcile later columns/constraints, while its `CREATE OR REPLACE` definitions restore early RPC implementations, including the feed function without the later profile-lock/block helper. Its historical deployment provenance remains unresolved.
- Required isolated acceptance before deploying the friend/group push migration: preferences enabled/disabled, inactive/self/blocked actors, accepted-request routing, invitation routing, multiple active devices, deduplication, exactly one push queue path, and verification that legacy push triggers are removed. The catalog inspection used SELECT only; no production object or data changed. Do not deploy either tracked-only migration on this evidence alone.

## 10 December 2026 — Friend/group push acceptance gate prepared

- Added source regression suite `ci/test_friend_group_push_migration.py` for the held `20261207090000_nexo_friend_request_group_invitation_push.sql`. It verifies all three trigger-handler definitions, notification preference gates, central-writer result gating before enqueue, recipient/event/route metadata, internal SECURITY DEFINER hardening, direct-execution revokes, and exactly the two legacy push-only trigger drops.
- Integrated the new check into `.github/workflows/android-debug.yml` and `ci/build-apk-codespaces.sh`. No Android source, APK version or database migration was changed.
- Expanded `docs/TWO_ACCOUNT_ACCEPTANCE.md` with the required enabled/disabled preferences, friend acceptance, group-invitation navigation, self/inactive/block rejection, per-device deduplication, legacy trigger removal and actual Android delivery scenarios.
- The connected Supabase account has no development branches. The branch cost quote is USD $0.01344 per compute hour, before other usage. Branch creation requires explicit cost approval. It also may not be a viable replay target yet: the current applied ledger has no posts-foundation DDL, while later applied migrations depend on the posts tables. No branch was created, no migration was applied and no production state was changed.
- **Verification status:** test code and CI/Codespaces wiring are committed for owner-side execution; the new Python suite has not yet been run in Codespaces. Do not mark source-guard execution or two-account push acceptance complete until the corresponding results are supplied.


## 12 December 2026 — IPv4 pooler requirement added to migration audit helper

- Owner supplied the next Codespaces run: the official Supabase CLI **3.6.0** installed successfully in a temporary `/tmp/nexo-supabase-cli.*` directory. The remote `migration fetch` then stopped with `IPv6 is not supported on your current network`. The explicit project-ref direct endpoint was selected because `NEXO_SUPABASE_DB_URL` was unset.
- The fetch did not retrieve migration SQL. Because the fetch command exited nonzero under `set -euo pipefail`, the subsequent `migration list` and local source comparison did not run. No SQL replay, repair, push, DDL, data write or production mutation occurred.
- Updated `ci/audit-live-migration-history-codespaces.sh` to require the Codespaces secret before attempting CLI discovery/bootstrap. It validates a PostgreSQL URL using the Supabase shared Session Pooler hostname and port `5432`, then always uses that URL as the explicit remote target. The fallback to the IPv6-only project-ref endpoint was removed for this IPv4-only Codespaces workflow. The secret value is never printed or committed.
- Owner next step: in GitHub Settings → Codespaces, create/update `NEXO_SUPABASE_DB_URL` and grant access only to `djashiq94/NEXO-Android`; use the exact Session pooler URL copied from Supabase Dashboard → Connect → Session pooler. Stop and restart the existing Codespace after saving the secret. Confirm only presence with `[[ -n "${NEXO_SUPABASE_DB_URL:-}" ]] && echo "NEXO_SUPABASE_DB_URL is configured"` and run `bash -n ci/audit-live-migration-history-codespaces.sh` before rerunning the audit.
- Current official Supabase connection guidance identifies the shared Session Pooler as IPv4-compatible on every plan, using port `5432`; transaction mode uses port `6543`. The helper intentionally requires Session mode. No IPv4 add-on or paid infrastructure change is required for this route.

## 12 December 2026 — Codespaces live migration audit helper prerequisite check

- Owner supplied output after pulling `main`: the fast-forward completed successfully; `bash -n ci/audit-live-migration-history-codespaces.sh` returned with no syntax error.
- The guarded invocation printed `NEXO_SUPABASE_DB_URL is not configured.` Therefore the live audit helper was **not invoked**; this is a missing-secret prerequisite, not a failed database connection or migration comparison.
- Next owner action: add the Codespaces secret `NEXO_SUPABASE_DB_URL` restricted to `djashiq94/NEXO-Android`, using the NEXO project's Session Pooler connection string from Supabase Dashboard → Connect → Session pooler. Reload/restart the existing Codespace to receive the newly added secret. Confirm presence with `[[ -n "${NEXO_SUPABASE_DB_URL:-}" ]] && echo "NEXO_SUPABASE_DB_URL is configured"` (never echo or print its value), then rerun the read-only audit helper.
- No remote database command, migration fetch/list, schema change, migration replay, repair, push, DDL or data write occurred in this attempt.

## 12 December 2026 — Live migration identity and order recheck passed

- Queried the connected NEXO project's migration list through the Supabase integration using its read-only listing operation; the result contained **112 applied migration rows**.
- Compared the complete live (version, name) set with `docs/MIGRATION_RECONCILIATION.csv`: **114 CSV rows**, 112 mapped rows, and two tracked-only files. There were zero duplicate live versions/mappings, zero mapped CSV identities absent from the live list, zero live identities absent from the CSV, zero local filename/version/name mismatches, and zero malformed mapped filename prefixes.
- Independently sorted the 112 mapped canonical filenames and compared them row-for-row with the live migration list. Filename order reproduced the live ledger order exactly (**112/112**, zero order mismatches).
- The two tracked-only sources remain `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`. Their omission is intentional pending provenance/non-production acceptance; they were not marked applied, replayed or deployed.
- Updated the Milestone 0.2 roadmap reconciliation checkbox. This read-only listing and CSV/order comparison does not constitute a fresh migration replay or a deployment. Do not use `db push`, migration repair, linked reset, production DDL or replay to force alignment.

## 12 December 2026 — Friend/group push source and notification-intent guards passed

- Owner supplied Codespaces output after fast-forwarding the repository from `fe8af400` to `85e435a5`. The command `python3 -m unittest discover -s ci -p 'test_friend_group_push_migration.py' -v` executed **20 tests in 0.151s; all passed**.
- The 20-test source-contract suite covers friend-request and group-invitation notification preferences, central-writer result gating, normalized event/route metadata, SECURITY DEFINER and privilege hardening, legacy push-trigger removal, FCM payload forwarding, group-invitation destination selection, inbox grouping versus invitation-row push event IDs, and notification delivery to the existing `singleTop` MainActivity through `onNewIntent`.
- This result verifies the Python regression suite against repository source only. It does not execute PostgreSQL triggers, inspect real push-queue rows, create two test accounts, or prove FCM delivery on Android devices.
- Recorded the same 20/20 result in `README.md` and `docs/TWO_ACCOUNT_ACCEPTANCE.md`. The 19/19 and earlier 18-test entries remain as chronological checkpoints, not current totals.
- The pending `20261207090000_nexo_friend_request_group_invitation_push.sql` remains unapplied to production. Continue with the read-only live migration-history fetch/source comparison and pursue database-level acceptance only on a disposable non-production target. Do not run `db push`, migration repair, linked reset, replay or production DDL.
 
## 10 December 2026 — Friend/group push source-contract tests passed

- Owner supplied the current-main Codespaces result after fast-forward to `d9a338bd3f646b9cc5dea86afd52ef09332d8f32`: `python3 -m unittest discover -s ci -p 'test_friend_group_push_migration.py' -v` executed all **11 tests; all passed** (`Ran 11 tests in 0.005s; OK`). This is runtime evidence for the Python source-contract guard only, not a PostgreSQL or two-account integration result.
- The checked contract covers the three replacement trigger functions, friend-request and group-invitation preferences, central notification-writer success before push enqueue, normalized route/event payloads, function hardening and privilege revokes, and exact removal of the two legacy push-only triggers.
- Rechecked current Supabase branching docs (updated 4 December 2026). Dashboard branches rebuild the schema from base-project migration history; GitHub-connected branches build from repository migration files. Production migration history omits `posts_foundation`, so the dashboard branch path cannot recreate the baseline that later post-table ALTER migrations need. The GitHub-connected path would require a separate PR branch, conflicting with the repository's single-main preference.
- Connected Supabase account currently has zero development branches. Its branch quote is USD $0.01344 per compute hour for default Micro compute, plus applicable egress/disk/storage usage. No branch or new project was created; no production database writes were performed.
- **Next gate:** check Codespaces Docker/Compose availability, then use an isolated local Supabase stack if possible to replay and test the complete migration set without remote charges or production mutation. Do not treat 11 static tests as live push acceptance. No APK rebuild is required.

## 10 December 2026 — Friend/group push cross-layer routing guard added

- Expanded `ci/test_friend_group_push_migration.py` beyond SQL source checks. The same suite now checks that the Edge Function's explicit FCM allowlist preserves `event_id`, `event_type`, `target_id` and `target_type`; the Android Firebase service maps those fields into launch-intent extras; group-invitation routing is evaluated before generic conversation routing; the Android JVM fixtures cover group-invitation and both friend-request profile destinations; and `MainActivity` plus `GroupsScreen` carry the invitation tap through to the Groups > Invitations view.
- The existing Codespaces and Android Actions entry points already invoke this Python suite, so no new workflow or APK build step was added. These are source-contract checks only: they do not execute PostgreSQL triggers, inspect queue rows or prove FCM delivery.
- The owner-reported Codespaces environment has neither Docker nor the Supabase CLI (`docker: command not found`, `supabase: command not found`). A local Supabase stack/replay is therefore unavailable in the current environment. Do not substitute the production project or create a billable branch without explicit approval.
- **Verification pending:** pull the new commit and rerun `python3 -m unittest discover -s ci -p 'test_friend_group_push_migration.py' -v`. Record the new test count only after the owner supplies the actual result. Continue to hold the friend/group migration out of production until isolated database-level acceptance is possible.

## 13 December 2026 — Isolated friend/group push PostgreSQL runtime passed

Owner-run Codespaces execution of `bash ci/run_friend_group_push_native_postgres.sh` succeeded after fast-forward to `c95815f2e4f8698daf21620d7408a8701586758f`. The corrected native-stack feature flag was accepted by its regression test. Results: runner safety/source extraction 14/14; friend/group migration source contracts 20/20; PostgreSQL trigger/runtime assertions 12/12. The pending candidate migration applied only to a fresh local disposable PostgreSQL database. All runtime assertions passed for friend request/acceptance/group invitation notification behavior, preferences, block and account-status suppression, active-device fan-out/deduplication, trigger bindings, function privileges/search paths, and no external HTTP dispatch. The local stack was destroyed after the run.

Scope limits: synthetic database identities only; no Supabase Auth accounts, full historical migration replay, production database, Vault credential, FCM send, Android notification receipt, or APK build. Do not deploy the migration to production from this result alone. Remaining gates are dedicated non-production accounts/devices, real push/tap acceptance, migration-history source-fetch comparison, Compose emulator execution, and full M0 acceptance.

## 13 December 2026 — Duplicate friend-request acceptance regression added

After the first isolated PostgreSQL pass, extended `ci/postgres/friend_group_push_assertions.sql` to issue a second `UPDATE ... SET status = 'accepted'` against the same already-accepted friend-request row. The new runtime assertion requires the accepted-request inbox `event_count` to remain one and the push queue to retain exactly one row for that event. Added `test_repeated_accepted_status_update_is_covered` to `ci/test_friend_group_push_postgres_runner.py`, so removal of the SQL regression is caught by the database-free source suite.

Commits: SQL runtime case `44d1b270a730e657136ceaf9e2f38b719a3b84d4`; source guard `7457c9f70457d8d745c8db5265733e39d03cd483`.

**Verification pending:** the owner-run 14/14 runner suite and 12 runtime assertion groups predate this follow-up. Rerun `bash ci/run_friend_group_push_native_postgres.sh` on current `main`; expect the runner/source-extraction guard suite to include the new test, and confirm the repeated-update runtime assertion passes before recording it as verified. No production migration or APK build is involved.

## 13 December 2026 — Hosted Actions runner provisioning remains unavailable

The push-triggered friend/group PostgreSQL workflow on the regression follow-up (run `49101882293`, job `151041655057`) completed as a failure before any steps were assigned: GitHub returned `steps=null`, and the job-log download returned no log blob. This is a runner-provisioning/startup result, not a failed SQL assertion; no job step executed. The owner-run Codespaces native runner remains the executable verification path. No production database or migration was accessed.

## 13 December 2026 — Reusable migration SQL token comparator added

Added `ci/compare_migration_sql_tokens.py` and its 17-case standard-library test suite `ci/test_migration_sql_token_compare.py`. The comparator uses a conservative lexer: whitespace/ordinary comments are ignored, unquoted identifiers are case-normalized, string/quoted-identifier/dollar-body contents and operators are preserved, planner hints remain significant, and `pg-delta: transaction` directives are extracted only from real SQL comments and compared separately. Exactly one duplicate final semicolon is removed from the fetched CLI representation; extra duplicates remain a mismatch. Inventory checks require the expected mapped/fetched row count, unique live versions, and tracked local filenames that exactly match the live version/name.

Integrated the pure unit suite into:
- `ci/audit-live-migration-history-codespaces.sh`, which now also writes normalized token comparison CSV/JSON evidence after its read-only CLI fetch;
- `ci/build-apk-codespaces.sh`;
- `.github/workflows/android-debug.yml`;
- `ci/run_friend_group_push_native_postgres.sh`.

Commits: comparator `6035a6c84810f49eb7f29c62714402b4fad74f09`; unit tests `96731495ad48ddfbe70da56d68d20c99fe3572c6`; CLI integration `c6ec89bd56f304d678000c6e43c512bc221b7903`; build/workflow/native-runner wiring `737165c0fb6a61606cb8ae4bba67a2e5ebf6d849`, `4aba15d010cdc08e7b224809158905eb862884fa`, `ce2ca09fbedd91c1598fffa18dcfa7b7fcfa3d59`; lexer edge-case and inventory identity hardening follow-ups `3eb1ab1e1949f3a7c802317416e263018d6aa110`, `dc369d4002ccb1e543d9a70e767d4ce8026b64cd`, `e5b10fdc78956730c55e5153a5b6d1795521b64c`, `9e15772caaeb84729401b420397689b9f5df1f68`.

**Verification pending:** the container could not resolve github.com, so I could not clone the repository to execute the suite here. The Codespaces/native-runner and next read-only migration-audit invocation will exercise the checked-in implementation. The prior manual 112/112 token comparison remains historical evidence only; do not describe the new comparator as run/passed until the owner supplies its output. No production command, migration or APK build was executed for this change.

## 13 December 2026 — Read-only production Supabase advisor review

Performed a fresh read-only issue/advisor check and catalog inspection of the connected NEXO project (PostgreSQL 17.12, ACTIVE_HEALTHY).

- **RLS initplan:** the current advisor still reports 19 warnings across 11 public tables. Read `pg_catalog.pg_policies` for all 19 affected policies. Every predicate uses `auth.uid()` only as a row-independent owner comparison; the `conversation_members` rule also preserves `left_at IS NULL`, and the notifications rule preserves `deleted_at IS NULL`. Every policy is `PERMISSIVE TO authenticated`. The source-level candidate is to replace each `auth.uid()` call with `(select auth.uid())`, in both USING and WITH CHECK where present, without changing any other logic, role or permissive mode. Supabase's current RLS guide explains that this produces an initPlan cached per statement when the function result is independent of row data.
- **Leaked-password protection:** the current security advisor reports the feature disabled. Supabase's current password-security documentation says this feature is available on Pro and above; the connected organization is Free. This is therefore plan-gated, not a code or SQL migration fix. Existing minimum password length/character requirements could not be read through available tools and are not assumed to be configured in any particular way.
- **SECURITY DEFINER warnings:** advisor reports 219 public routines executable by `authenticated`. A read-only catalog aggregate found 269 public SECURITY DEFINER functions, 0 callable by `anon`, 219 callable by `authenticated`, and 269 callable by `service_role`. All 269 have a function `search_path` config entry, but the aggregate did not validate whether each value is safe. These need a function-by-function authorization/body/config review; no blanket revoke is proposed.
- **Duplicate index:** advisor reports one duplicate-index warning on `public.message_reports`. `idx_message_reports_status` and `idx_nexo_message_reports_review` have identical definitions `btree(status, created_at DESC)`; both showed `idx_scan=0` at this snapshot. No index was dropped; confirm workload, statistics reset history and migration ownership before proposing a drop.

Full policy names, exact expressions, evidence limits and follow-up gates are in `docs/PRODUCTION_ADVISOR_REVIEW_20261213.md` (commit `149c3992650fef48b088bef06376fa3a4d9c9f91`). The checklist was reconciled in README commit `88b52a264b23077daab53f1b8dc6ee9028292c6a`.

**Scope:** all queries were catalog/advisor reads only. No policy, function grant/body, index, Auth setting, user row, Storage object, migration or other production object changed. The RLS review is complete, but the proposed policy optimization still requires a disposable non-production replay and regression tests. Milestone 0 remains open.

## 13 December 2026 — Profile-lock helper grant path reviewed read-only

Inspected `public.nexo_profile_lock_blocks_view(uuid,uuid)` and its current ACL via read-only catalog queries. The helper is owned by `postgres`, SQL/STABLE/SECURITY DEFINER, and has `search_path=""`. Current execution privileges: `postgres=true`, `anon=false`, `authenticated=true`, `service_role=true`.

A read-only `pg_proc.prosrc` scan found exactly eight callers: `nexo_can_view_member_profile_media(text)`, `nexo_get_member_friends(uuid,integer,integer)`, `nexo_get_member_profile(uuid)`, `nexo_posts_can_view_post(uuid)`, `nexo_posts_get_member_profile(uuid,integer,integer)`, `nexo_posts_get_member_reels(uuid,integer,integer)`, `nexo_profile_albums_can_view_album(uuid)`, and `nexo_profile_pinned_post_get(uuid)`. Each caller is SECURITY DEFINER, owned by postgres, with `search_path=""`; each retains authenticated and service_role EXECUTE and denies anon.

Prepared the narrow proposed ACL delta in `docs/PROFILE_LOCK_HELPER_GRANT_REVIEW_20261213.md`: revoke EXECUTE from authenticated for the helper only, explicitly retain service_role, and preserve owner execution for nested calls. Required isolated regression cases are documented, including denying direct authenticated helper calls while retaining authorized caller behavior.

**No production grant, function, policy or migration changed.** Implementation remains gated on the full disposable migration baseline/replay and SQL grant regression. Documentation commits: helper review `4242fefdf68de038755e382c00a22442261e9916`; README plan update recorded in the next commit.

### SECURITY DEFINER follow-up — function search_path values and duplicate-index usage

A further read-only catalog pass split the 269 public SECURITY DEFINER routines by their configured search_path:

- 267 use `search_path=""`; all 219 functions executable by `authenticated` are in this group, with 0 anon-executable.
- `nexo_capture_diagnostic_audit()` uses `search_path=pg_catalog, public, auth`; it is owner `postgres` and callable only by `service_role` (plus owner).
- `rls_auto_enable()` uses `search_path=pg_catalog`; it is owner `postgres` and callable only by `service_role` (plus owner).

The two service-role-only function bodies were read. `nexo_capture_diagnostic_audit()` uses `auth.uid()`, fully qualifies its audit table, and intentionally omits service/background events without an authenticated actor. `rls_auto_enable()` uses catalog-qualified operations and formats the target schema/table identifiers with `%I`. No function body or grant was changed. Empty search_path is positive hardening evidence but does not replace review of the 219 individual RPC authorization bodies.

The two identical `message_reports` indexes each reported 0 scans, 0 tuples read/fetched and 8 KiB. Database stats last reset 19 Nov 2026 16:32 UTC; the current Postgres process started 13 Dec 2026 05:53 UTC. This provides a longer observation window but is not sufficient proof that the index is unused or safe to drop. No index was dropped.

Updated `docs/PRODUCTION_ADVISOR_REVIEW_20261213.md` (index snapshot follow-up commit `3aa40076dd138ec4db77f1f0c55ff25dbd8b3e05`) and README. Production remains read-only.

### Critical advisor recheck

A separate read-only `get_issues(type=all, severity=critical)` query returned **zero critical findings**, with security, performance and health checks all marked complete. The warning-level findings above remain open and are documented individually; no production object or setting changed.

## 15 December 2026 — Codespaces rerun: native PostgreSQL passed; token audit needs mismatch inspection

Owner synced `main` through `aa81264c74b8eab7130a04333b416c9ce4106494`. Both shell syntax checks passed, then:

- `ci/test_migration_sql_token_compare.py`: **17/17 passed**.
- Native friend/group runner guard/source suite: **15/15 passed**.
- Friend/group migration source-contract tests: **20/20 passed**.
- The pending friend/group push migration applied only to a fresh local native PostgreSQL database. All **12 runtime assertion groups passed**, including the repeated already-accepted request update: inbox `event_count` remained one and the push queue retained one event row.
- The native database stack was destroyed. The runner explicitly reports that no remote Supabase URL, Vault credential, external HTTP service, FCM dispatch, production project or APK build was used.

The read-only live-history audit then fetched and listed **112/112** production migration SQL records with Supabase CLI 3.6.0. The original byte-comparison report showed 0 exact matches (expected CLI reconstruction formatting/terminal semicolon differences), 112 source rows, and no missing files. The new normalized comparator returned **98 token matches, 14 token mismatches, 0 transaction-directive mismatches, 0 missing local sources and 0 missing fetched sources**. The command correctly failed closed and preserved diagnostic artifacts at `/tmp/nexo-migration-audit.VPXsqV/normalized-token-comparison.csv` and `normalized-token-comparison.json`.

**Interpretation:** the 14 mismatches are unresolved. This is a failure of the current source-comparison gate, not evidence that production migration history or database objects changed. Do not waive the result or mark the 112-source comparison passed. Inspect each mismatch's first token difference in the preserved CSV before modifying any normalization rule; only adjust the lexer when the evidence demonstrates a formatting-only difference that is semantically ignorable. Keep all production migrations read-only.

No `migration repair`, `db push`, replay, production DDL, data write, grant change, Auth-setting change, index change, Storage operation or APK build was performed.


## 21 December 2026 — Current-main continuation and CI runner diagnosis

### Repository and workflow inspection
- Inspected `main` at `8732af99108536a3bb7cffcdd9054470a4b53c9f`. The latest code change is in `codemagic.yaml`: source/publisher checks and `testDebugUnitTest` are moved before restoration of the original signing key. APK assembly remains a later step and is not part of this source-only inspection.
- GitHub Actions publisher-check run #23 (`50721426109`) for that commit concluded failure. Its only job (`156514356605`) reports `runner_id=0`, empty runner name and zero steps; the job-log endpoint returns `BlobNotFound`. No checkout, setup-python, Python compilation, publisher regression test, shell syntax check or YAML validation ran. Classify this as a runner-allocation/environment blocker, not an application or test failure.
- The workflow definition uses `ubuntu-latest` and has no source-level diagnostic because no step started. Do not change the runner label, repeatedly retry, enable paid usage or otherwise mask the infrastructure issue without evidence.
- The latest Codemagic YAML is source-reviewed only. No Codemagic run, APK build, signing verification, artifact upload or Appwrite publication was observed. No APK was built or published.

### Friend/group push integration status
- The 15 Dec owner-reported local native PostgreSQL run remains the latest runtime evidence: all 12 runtime assertion groups passed on a fresh disposable database; the runner's cleanup destroyed the stack. The runner uses synthetic identities, empty Vault and a local HTTP capture shim, and does not dispatch FCM or touch production.
- Static source checks and this local PostgreSQL runtime test do not replace real two-account/device FCM delivery acceptance.

### Migration source comparison gate
- The 15 Dec audit history contains an earlier 98-match/14-mismatch result, but the later same-day comparator correction and rerun superseded it: **112/112 token matches**, 112 duplicate terminal semicolons normalized, zero directive mismatches. The authoritative correction is recorded in `docs/MIGRATION_SOURCE_DRIFT_AUDIT.md`.
- Separately, the 10 Dec read-only migration-list audit confirmed 112/112 live version/name mappings and exact filename order. The unresolved migration work is not token drift or order: it is the tracked-only `posts_foundation` provenance and the pending friend/group push deployment gate. No migration was replayed or applied.
- No production migration, schema, function, trigger, ACL, queue, user data, Storage object or Auth setting was changed.

### Next work order
1. Restore a usable GitHub Actions runner or use the owner's existing Codespace to run the offline publisher checks and current-main JVM suite. Keep the original signing identity unchanged; do not build an APK unless requested.
2. Inspect and classify all 14 migration token mismatches from the preserved comparison CSV/JSON; only adjust normalization when a concrete formatting-only cause is proven.
3. Preserve the unresolved `posts_foundation` provenance and pending friend/group migration deployment gates. Keep production read-only.
4. Continue Milestone 0 verification: current-main JVM/Compose, disposable non-production social/two-account tests, real-device FCM/video/call checks and Crashlytics dashboard confirmation. Do not mark Milestone 0 accepted until its required gates pass.

**Status:** source review and documentation reconciliation only. No tests were executed in this connected session; no production write, APK build, signing operation or release publication occurred.


## 21 December 2026 — Migration status correction and legacy feed privacy remediation target

- Reconciled the execution log against the full later entries in `docs/MIGRATION_SOURCE_DRIFT_AUDIT.md`. The 15 Dec 98/14 comparator output was superseded by a later same-day corrected comparator run: **112/112 token matches**, 112 CLI duplicate terminal semicolons normalized, zero directive mismatches. The earlier failure remains historical evidence only.
- The separate 10 Dec read-only live migration-list reconciliation confirms 112/112 version/name mappings, exact canonical filenames and exact filename order. Do not continue treating the 14-token result as an open gate.
- Confirmed the next security source target: the authenticated legacy `public.nexo_posts_get_feed(integer,integer)` RPC is retained from the tracked-only `posts_foundation` source. Its original query does not call `nexo_posts_can_view_post`, so it bypasses the later shared post-audience, mutual-block, profile-lock and recursive-share checks. Existing `supabase/tests/social_messaging_integration_test.ts` already contains profile-lock and block assertions against this deprecated offset RPC.
- The current feed UI uses the cursor feed; the legacy RPC remains callable by authenticated clients. Prepare a forward-only replacement preserving its exact 11-column return contract and pagination behavior, using the shared visibility helper and existing profile-discovery privacy fields. Keep the candidate migration unapplied until a disposable non-production replay and two-account test pass; the posts-foundation provenance blocker remains.
- The source audit also confirmed the live ledger maximum version is `20261206035038`; new candidate migrations must use timestamps after that version, not reuse or rename earlier tracked-only sources.
- Production remains read-only. No test was executed in this connected session, no migration was applied, and no APK was built.

## 21 December 2026 — Legacy feed privacy hardening source and guard added

- Added `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`. It replaces the still-callable deprecated offset feed using `nexo_posts_can_view_post(p.id)`, thereby inheriting the current audience, mutual-block, profile-lock, active-author and recursive-share checks. It also applies profile name/username/photo discovery settings.
- Preserved the exact legacy RPC signature, defaults, 11-column result contract, clamped pagination behavior, STABLE SECURITY DEFINER execution and empty search_path. Reasserted authenticated-only execution and documented the RPC as deprecated compatibility surface.
- Added `ci/test_legacy_feed_privacy_migration.py` with eleven source-contract tests, including checks for the shared audience/block/share helper, profile-lock hardening and existing two-account assertions. Executed those eleven tests in a temporary local fixture: **11/11 passed**. This does not replace PostgreSQL parse/replay or the existing two-account Deno integration test.
- Updated the migration reconciliation CSV and filename-alignment plan to include this as a third tracked-only candidate. Live ledger remains 112 applied rows; the new candidate has no live version/name mapping and remains unapplied.
- Wired the source test into the Codespaces build checks and the offline Appwrite publisher-check workflow. Added the migration/test paths to that workflow. Updated the Android workflow's push path exclusions so SQL migration and test-only changes do not automatically trigger an APK build.
- The initial migration commit triggered the existing Android and friend/group PostgreSQL workflows; both failed before any step was created. The Android job had `steps=null`, so no Gradle, JVM, APK assembly, signing or publication step ran. No APK was produced.
- **Gate:** source-level only. No production database change, migration replay, two-account integration run, APK build or publication occurred. Keep the candidate unapplied until a disposable baseline and the existing two-account legacy-feed assertions pass.

## 21 December 2026 — Final roadmap reconciliation

- Reconciled README Sprint 0.2/0.3 status with the authoritative migration audit: the earlier 98/14 token-comparison output is historical and superseded by the corrected 112/112 result; the 112 live filename/version mappings and order are complete.
- Current tracked migration inventory is 115 SQL files and 115 reconciliation rows: 112 live-mapped sources and three deliberately held candidates. All 115 timestamp prefixes are unique.
- Marked the legacy-feed forward source preparation complete while keeping its migration unapplied and its PostgreSQL/two-account acceptance gates open. Updated the two-account checklist and tracked-only provenance report.
- Latest README roadmap reconciliation commit: `ccf72b4a020af5b79938af2f6e65f5bf4f3ee628`; subsequent checkpoint correction: `0a03faf7b081389937da0bdb6ee72ad2433d62d9`. No production changes or APK operations occurred.


## 21 December 2026 — Isolated database workflow startup result

- The new isolated PostgreSQL workflow was triggered by commit `d931c102e528d89f267fce3377d6e7806da8fd6b` (run `50730159459`). GitHub marked the job failed before runner allocation; the job record has `steps=null`. No checkout, PostgreSQL service setup, Python test, SQL migration execution, or runtime assertion ran. This is an infrastructure startup blocker, not evidence of a source/test failure.
- Corrected the combined Codespaces runner's root-user guard so `set -u` does not fail on an unset `SUPABASE_NATIVE_POSTGRES_USER` variable. Added a static lifecycle-safety guard for temporary-stack creation, loopback endpoint verification, test database allowlisting, and EXIT cleanup. These checks still require execution in a working Python/Codespaces environment.

## 21 December 2026 — Repeated isolated workflow allocation blocker

- After adding the lifecycle guard and correcting the shell's unset-variable behavior, GitHub Actions again failed before runner allocation. Runs `50730159459`, `50730296884`, and `50730331833` each show a completed failed job with `steps=null`; no job step executed. No checkout, service-container startup, Python test, PostgreSQL SQL, migration replay, or runtime assertion occurred.
- The assistant execution container was checked: `psql`, `postgres`, `initdb`, `docker`, `podman`, and `supabase` are unavailable. This environment is not attached to the owner's Codespace. The isolated native runner therefore cannot be executed from this session.
- This is an infrastructure access/startup blocker, not evidence that the new test suite passed or failed. The next required execution is from the owner's non-root Codespace with Supabase CLI native-stack support: `bash ci/run_isolated_database_validation_native_postgres.sh`. Capture the complete output and exit status; do not paste any generated database URL or credentials.
- Production Supabase remains untouched. No APK build or publishing occurred.

- Follow-up source integration: `ci/run_isolated_database_validation_native_postgres.sh` now executes the seven-case `ci/test_isolated_database_native_runner.py` lifecycle guard before starting PostgreSQL. The committed runner content was syntax-checked with `bash -n` and its seven lifecycle assertions passed in a temporary local mirror; this does not replace execution of the repository test suite or PostgreSQL runtime.

## 21 December 2026 — Expanded legacy-feed privacy assertions

- Strengthened the disposable legacy-feed PostgreSQL assertions to check blocking in both directions, public-post visibility after profile unlock, friends-only profile-photo redaction, and owner visibility of an only-me post.
- Added source-level guards that require these regression assertions to remain present. Updated the isolated workflow path filter so changes to the combined native runner trigger the workflow.
- These are test-coverage additions only. The PostgreSQL suite remains unexecuted because the most recent GitHub Actions retry (`50730331833`, attempt 2) again failed before runner allocation (`steps=null`). No SQL was executed. No production resources or live data were accessed.

- The expanded-coverage commit `027e46bb371e298842103f981722ae51c12b0dfa` triggered both the isolated validation workflow (`50731046112`) and the friend/group PostgreSQL workflow (`50731046086`). Both failed before runner allocation; each job reports `steps=null`. A retry of earlier run `50730331833` (attempt 2) failed at the same pre-step stage. Thus the path filters now trigger correctly, but no test command has run. This remains a hosted-runner availability blocker, not a test assertion failure.


## 21 December 2026 — Legacy-feed profile-photo visibility coverage

- Added PostgreSQL fixture assertions for the positive cases alongside the existing redaction case: a friend can see a friends-only profile photo, a non-friend can see a public-profile photo, and an owner can see their own photo.
- Extended `ci/test_legacy_feed_privacy_postgres_runner.py` to require all four positive/negative assertions and the expected synthetic photo URL, preventing accidental removal of the cases.
- Source commits: `2e2e283dcd71fa56ce03812c21f915ec64f5488b` (SQL assertions), `2b2ec00af19db2815ea6eda168e7b600dfe73336` (source guard).
- **Verification boundary:** no PostgreSQL or Python suite was executed in this continuation. These are committed source assertions only; current hosted runner failures occur before steps, and Codespaces is unavailable under the monthly free-usage limit. No production database was accessed or modified.


## 21 December 2026 — Profile-photo assertion source verification boundary

- Read back the latest SQL fixture and Python guard from `main`; verified that the four intended SQL assertion labels and matching source-guard requirements are present. This was a content-level source review, not execution of the Python suite or SQL.
- Attempted a shallow clone of the repository in the available execution container to run the guard; GitHub DNS resolution failed (`Could not resolve host: github.com`). No clone completed and no test command ran. Codespaces remains unavailable due the monthly free-usage limit; hosted Actions jobs have failed before runner allocation.
- Current `main` head at this checkpoint: `1bf062dfc8a435163448e5e08a7ad7613825a07e`. PostgreSQL acceptance remains unverified; no production database access or APK build occurred.

## 21 December 2026 — Posts foundation dependency inventory

Source-inspected and documented the base posts schema, five RPC signatures and direct dependencies, role/ACL/RLS/index/constraint contract, first mapped consumer, and later media/share/repost/comment/background overlays in `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`. The first consumer also relies on profile and social-graph tables plus Supabase Auth/roles; the media migration adds Storage prerequisites. The native-stack Auth contract is still unverified because the runner excludes the Auth service. No bootstrap SQL, PostgreSQL replay, runtime test, production DB operation, APK build or release was performed. Next: verify pre-consumer profile/friendship/follow migration order and actual disposable native-stack Auth/Storage/role/extension objects, then implement static bootstrap-order and no-ledger-write guards before creating the fixture.

Follow-up source-search refinement: the base `profiles`, `friendships`, and `user_follows` relations are also required by the foundation/feed and first comments-reader consumer. The code-search pass found fixture definitions and later references but no authoritative mapped base-table CREATE statement; because the search is not a complete 112-file scan, record this as unresolved rather than proven absent. The local pre-history baseline may therefore need a synthetic social/profile schema in addition to posts tables and RPCs. No bootstrap/replay/runtime test was performed.

## 21 December 2026 — Baseline provenance gate

Reviewed the Supabase directory tree, backend migration plan, native-stack runner, first posts-dependent migration and focused SQL fixtures. The tracked `supabase/` root has only `functions/`, `migrations/`, and `tests/`; no seed/config/schema-baseline artifact was found. The backend migration plan explicitly says the original base DDL is missing. The legacy-feed fixture's minimal profile/social-graph tables are synthetic acceptance scaffolding, not recovered production schema. Therefore full 112-migration replay cannot be made reliable by inventing a posts-only or fixture-derived bootstrap. Full replay remains blocked pending authoritative baseline provenance; no production catalog/data access, migration replay, PostgreSQL test, APK build or release occurred. See `POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.


## 21 December 2026 — Baseline artifact cross-check

- Reviewed the friend/group fixture, legacy-feed privacy fixture, Appwrite profile schema snapshot, and database-access review as possible sources for the missing pre-history baseline.
- Confirmed both SQL fixtures are deliberately narrow synthetic test schemas. The friend/group fixture's profile table has only four columns; the legacy-feed fixture has simplified profile/social/posts tables and does not reproduce the posts foundation's Auth foreign-key contract.
- Confirmed the Appwrite profile snapshot explicitly derives from Android models, the minimal push fixture, and audit notes; it contains only profiles/member_private/profile_privacy and is not a Supabase schema export. The database-access review is a catalog/security summary, not full DDL.
- Decision: none of these artifacts is suitable as an authoritative full-replay bootstrap. No bootstrap SQL was created and no production export/access was initiated.
- **Verification boundary:** GitHub source/document inspection only. No Python suite, PostgreSQL parser, native stack, migration replay, or CI job was executed. No production DB changes, APK build, or release.
- Next safe target: identify an approved schema-only source artifact (without starting a production export) or formally define a deliberately limited synthetic baseline and corresponding limited acceptance claims.


## 21 December 2026 — Backup/snapshot availability check

- Inspected the complete GitHub `main` tree recursively: 481 entries, not truncated. No PostgreSQL schema dump, backup archive, seed baseline or schema-only SQL was present.
- Checked current GitHub Actions artifacts (zero) and GitHub Releases (empty); source search found no `pg_dump` workflow.
- Scope limitation: this does not rule out external/managed backups. No external backup provider was queried, no production database was accessed, and no production export was initiated.
- **Verification:** read-only GitHub repository inventory and metadata inspection only. No test suite, PostgreSQL runtime, migration replay, APK build or release was executed.
- Next safe target: continue only with the existing focused isolated acceptance suites, or obtain an already-existing approved schema-only artifact. Do not autonomously create a production export.


## 21 December 2026 — Disposable database allowlist hardening

- Added a helper-level allowlist to `ci/run_isolated_database_validation_native_postgres.sh`; only `nexo_friend_group_test` and `nexo_legacy_feed_test` can reach the database-existence query and CREATE DATABASE statement. Unexpected names fail closed.
- Expanded `ci/test_isolated_database_native_runner.py` to require exactly the two approved creation call sites, enforce the helper allowlist, reject DROP DATABASE usage, and check that cleanup is armed before stack startup and that an unconfirmed destroy preserves the temporary work directory for manual recovery.
- Verification boundary: GitHub source edit only. No repository checkout or Python test execution, shell syntax check, PostgreSQL stack startup, database acceptance, or teardown/recovery run was available. Treat all new checks as unexecuted. No production database access/change, APK build, or release occurred.


## 21 December 2026 — Acceptance database handoff regression guard

- Extended `ci/test_isolated_database_native_runner.py` to enforce the handoff order: create each allowlisted database, export its matching dedicated test URL, then invoke its matching acceptance script. It also verifies both test scripts consume the expected environment variable names.
- This closes a static coverage gap where the runner's creation allowlist could be correct while a future edit accidentally invoked a suite before setting its dedicated database URL.
- Verification boundary: source inspection and GitHub file update only. No Python test execution, shell syntax check, PostgreSQL runtime, or teardown/recovery was performed. No production DB operation, APK build, or release occurred.


## 26 December 2026 — Supabase Auth/Storage dependency audit

- Re-fetched `main` and confirmed the branch still points to `ffe4f829e62b075dc975ec17065330a7e58c1e04` before this documentation update. The latest isolated PostgreSQL Actions job (`50782927048`) and unrelated scheduled cleanup job (`50783283214`) both have `runner_id=0`, empty runner name, and `steps=[]`; neither executed a step. This confirms the previously observed runner-allocation blocker persists. No identical workflow retry was triggered.
- Performed read-only GitHub code searches and inspected the MFA, posts foundation, first posts consumer, post-media, feed-favorites and security migrations. Search-hit counts: `auth.users` 14 files; `auth.uid()` 83; `auth.jwt()` 2; `auth.mfa_factors` 2; `auth.sessions` 1; `service_role` 17; `storage.objects` 11; `storage.buckets` 7; `storage.foldername(text)` 7. Counts are indicative source-search hits, not a parsed exhaustive dependency graph.
- Confirmed the MFA/AAL migration reads Auth JWT claims and `auth.mfa_factors`, changes the `authenticator` role's `pgrst.db_pre_request` setting, and creates a restrictive Storage-object policy. The per-session migration additionally depends on `auth.sessions`. Therefore a simple `auth.uid()` stub cannot support faithful full-history replay.
- The migration set also depends on Supabase Storage schema objects, object metadata/ownership, bucket configuration and path helper functions. The combined native runner excludes Auth and Storage services; static configuration does not establish whether its Postgres image pre-creates any of those objects. This remains an explicit runtime catalog check.
- Updated `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md` and README with the expanded platform dependency matrix and verification boundary. Kept all findings source-only and explicitly distinguished narrow synthetic fixtures from full Supabase compatibility.
- **Verification:** GitHub repository/source inspection only. No PostgreSQL runtime, catalog query, SQL parser, Python test suite, migration replay, cleanup/recovery execution or CI step ran. The two inspected Actions jobs failed before runner allocation; they are not test failures.
- **Safety:** no production database access/export/write, no live-data changes, no APK build/release, no branch creation. Milestone remains OPEN.
- Next engineering gate: finish the migration-by-migration Auth/Storage/platform dependency matrix and identify which checks can be truthfully exercised by the existing focused fixtures versus a full Supabase-compatible disposable stack. Do not implement a synthetic full-replay bootstrap until the missing base-schema provenance and platform contract are bounded.


## 26 December 2026 — Migration-by-migration Auth/Storage/platform matrix

- Enumerated the complete current `supabase/migrations/` tree from GitHub: **115 tracked SQL files**, including the 112 ledger-mapped files and three held tracked-only candidates. Added `docs/MIGRATION_AUTH_STORAGE_PLATFORM_MATRIX.md` with a per-file dependency row and explicit evidence limits.
- Matrix source-search findings include `auth.uid()` in 83 files, `auth.users` in 14, Auth JWT/MFA/session catalog usage in the MFA/session migrations, Storage schema usage in media and object lifecycle migrations, and direct Realtime/Vault/`net.http_post`/PostgREST/service-role references. Search results are source markers, not a parsed transitive dependency graph; untagged rows are not proof of independence.
- Inspected both focused SQL fixtures and Python integration runners, the isolated native runner and its workflow, plus the MFA/AAL and per-session migrations. Friend/group acceptance is a deliberately narrow synthetic schema with inert Vault and a local HTTP capture function; legacy-feed acceptance uses a synthetic claim-backed `auth.uid()` and simplified profile/social/posts tables. Neither fixture includes real Auth, Storage, Realtime or PostgREST services.
- Separated validation into four tiers: (A) static/source contracts; (B) current focused PostgreSQL acceptance; (C) Supabase-compatible Auth/Storage/Realtime/PostgREST platform integration; (D) full ordered migration replay with authoritative pre-history baseline. Tiers C and D remain blocked; tier D also has the previously documented missing-base-DDL provenance blocker.
- **Verification:** repository tree/search and file-content inspection only. No SQL parse, Python test, PostgreSQL runtime, Auth/Storage/Realtime service, migration replay, rollback, cleanup runtime, or production operation was executed. Existing Actions runner-allocation blocker remains; no retry was triggered.
- **Safety:** production database untouched, no data export, no APK build/release, no branch creation. Isolated Database Validation and Migration Readiness remains OPEN.


## 26 December 2026 — Disposable Supabase project and runtime platform preflight

- User approved creating a separate disposable project after the Supabase project quote was checked at **$0 monthly**. Created `NEXO-Isolated-DB-Validation` in the existing NEXO organization, region `ap-south-1`, ref `bltdihxanlahiqbzquvc`. Supabase reported `ACTIVE_HEALTHY`; database version PostgreSQL 17.12.0.012. No production project operation occurred.
- Executed the expanded catalog SELECT against the new disposable database. **29 probes returned: 20 present / 9 absent.** Present: four Supabase roles; Auth schema/users/MFA factors/sessions and `auth.uid()`, `auth.jwt()`, `auth.role()`; Storage schema/objects/buckets/`storage.foldername(text)`; Realtime schema and `supabase_realtime` publication; Vault schema/relation and `supabase_vault` extension. Absent: `pg_cron`, `cron` schema/job/schedule function; `pg_net`, `net` schema/http_post function; current `pgrst.db_pre_request` setting and authenticator role-level setting.
- Follow-up role catalog inspection confirmed `authenticator` has statement/lock timeout and preload-library settings, but no `pgrst.db_pre_request` entry. The Realtime publication exists with `puballtables=false`. Storage and Auth objects are platform-owned and should not be shadowed with fake tables in this environment.
- Updated `ci/postgres/native_supabase_platform_preflight.sql` to probe `auth.role()`, cron schema/job/schedule, net schema/http_post, pg_cron, and the authenticator role-level PostgREST pre-request setting. Updated `ci/test_native_supabase_platform_preflight.py` source guard to require these probes. Commits: `2308ca6d574524767d9758cfce3c9bb05e7ed47a` (SQL probe), `4eb49396b4006d9bcd4818ce130103d94cb8cdbf` (source guard).
- Added the runtime prerequisite classification to `docs/MIGRATION_AUTH_STORAGE_PLATFORM_MATRIX.md` and a dedicated report `docs/DISPOSABLE_SUPABASE_PLATFORM_PREFLIGHT_20261226.md`. README and this log record the same result and boundary.
- **Verification:** the expanded read-only SELECT equivalent ran successfully against the disposable Supabase database and returned all 29 probe rows. The repository psql wrapper itself, Python source guard, focused PostgreSQL fixtures, Auth API/PostgREST request flow, Storage API, Realtime delivery, pg_cron, pg_net, migration replay, rollback, and cleanup were not run. No claim is made that these tests passed.
- **Safety:** no production database connection/query/write/export, no live user data, no production secrets, no APK build/release, no branch creation. The disposable project is retained for the next validation step. Milestone remains OPEN.
- **Next target:** determine whether the disposable project's supported extension controls can enable `pg_cron` and `pg_net` without nonzero cost; then implement a disposable-only PostgREST pre-request integration test and isolated Auth/Storage/Realtime acceptance probes. Keep full replay blocked until an authoritative pre-history schema baseline is recovered.


## 26 December 2026 — Disposable pg_cron and pg_net enablement

- Read-only `pg_available_extensions` inspection showed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available but not installed in the new disposable Supabase project.
- Enabled both extensions only in `NEXO-Isolated-DB-Validation` using Supabase migration operation `enable_isolated_pg_cron_and_pg_net`; operation returned success.
- Follow-up PostgreSQL catalog query confirmed the `cron`/`net` schemas, `cron.job`, `cron.schedule`, `cron.unschedule`, `net.http_request_queue`, and `net.http_post`. Expanded catalog preflight now reports **27/29 available**. The two remaining absences are `pgrst.db_pre_request` in the current session and the authenticator role-level configuration.
- No cron job was scheduled and no HTTP request was dispatched. No NEXO feature migration, full replay, Auth API, PostgREST request, Storage API, or Realtime delivery test was run.
- This is a disposable-only platform prerequisite step. Production NEXO remains untouched; no APK build/release or branch creation occurred. Milestone remains OPEN.


## 26 December 2026 — pg_net schema placement correction and advisor recheck

- Supabase's post-DDL issue scan initially reported one warning: `pg_net` extension registration in `public`. Catalog inspection showed `pg_net` is non-relocatable and both `net.http_request_queue` and `net._http_response` contained zero rows.
- Consulted current Supabase pg_net guidance and used the documented safe sequence only in the disposable project: create `extensions` schema, drop the empty `pg_net` extension, remove its now-empty `net` schema, and recreate `pg_net` with `SCHEMA extensions`. This avoids unsupported `ALTER EXTENSION SET SCHEMA` on a non-relocatable extension.
- Verified `pg_net` 0.20.4 is registered in `extensions` and its API is available in `net`; `pg_cron` 1.6.4 and `supabase_vault` 0.3.2 remain installed.
- Re-ran the Supabase issue scan: zero findings; security, performance and health checks are complete. Re-ran the targeted catalog check: the only remaining missing prerequisite is the authenticator role-level `pgrst.db_pre_request` setting.
- No cron jobs were scheduled and no outbound HTTP requests were sent. No NEXO application migration or production resource was touched.


## 26 December 2026 — MFA/PostgREST platform migration probe

- Applied the exact source migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to the disposable Supabase project as `isolated_mfa_pre_request_platform_probe`. Operation returned success.
- Verified `authenticator` role config now includes `pgrst.db_pre_request=public.nexo_mfa_pre_request`; verified the restrictive authenticated policy on `storage.objects`; verified both NEXO MFA functions exist as SECURITY DEFINER with empty search_path.
- The expanded catalog probe now reports 28/29 available. The remaining false value is `current_setting('pgrst.db_pre_request')` from the administrative SQL session; the role-level authenticator setting is present.
- Post-migration Supabase issue scan returned three warning findings for the source migration's direct EXECUTE grants: anon/authenticated can call `public.nexo_mfa_pre_request()`; authenticated can call `public.nexo_mfa_access_allowed()`. Recorded as an API/security exposure review item. No source grants were changed in this validation pass.
- **Verification limit:** DDL/catalog compatibility passed. No signed JWT or REST request was sent, so PostgREST hook invocation, MFA AAL enforcement and session behavior remain unverified. No Storage upload, Realtime delivery, full migration replay, or Tier B focused PostgreSQL suite ran.
- Production project untouched; no live user data, no APK build/release, no branch creation. Milestone remains OPEN.


## 26 December 2026 — Focused PostgreSQL workflow recheck

- The two isolated database workflow runs triggered by the preflight source changes, `51895387132` and `51895390787`, both failed before runner allocation. Both job records report `runner_id=0`, empty runner name and `steps=[]`.
- No Python source guard, shell runner, PostgreSQL service, fixture, or acceptance assertion executed in either run. These results confirm the GitHub-hosted runner allocation blocker persists; they are not test failures.
- The Supabase disposable project is not a safe substitute for Tier B focused fixtures: the fixtures intentionally create synthetic `auth.uid()` and HTTP capture objects, while a genuine Supabase project owns the Auth, Vault and net schemas. The Python runners also explicitly reject non-loopback database URLs. Do not bypass those safety boundaries.
- Tier B friend/group and legacy-feed PostgreSQL acceptance remain unexecuted. Tier C catalog and the isolated MFA DDL probe have actual PostgreSQL evidence, but no Auth/PostgREST request or Storage/Realtime service flow was tested.


## 26 December 2026 — MFA SECURITY DEFINER API exposure hardening

- Investigated the three Supabase security warnings against the exact tracked migration and disposable database ACLs. Confirmed both MFA SECURITY DEFINER functions were in exposed `public`: the pre-request hook was granted to anon/authenticated/service_role, and the RLS helper was granted to authenticated/service_role. The grants were needed for execution contexts, but the exposed schema also made the functions direct RPC endpoints.
- Added forward-only migration `supabase/migrations/20261226100000_nexo_mfa_internal_function_hardening.sql`. It creates/restricts `private`, moves the two functions there, keeps pre-request execution available to request roles, limits policy-helper execution to authenticated/service_role, updates all matching public restrictive policies plus the Storage policy, and repoints the authenticator setting. The original 4 December migration remains unchanged.
- Applied the exact migration to disposable project `bltdihxanlahiqbzquvc`; Supabase returned success.
- Verified function schema/owner/security-definer/search_path/ACLs, private schema usage, authenticator setting, and Storage policy expression. Verified role privileges: anon can execute the pre-request hook but cannot execute the policy helper; authenticated can execute both. SQL role-context smoke calls as anon and authenticated completed; the helper returned true for a no-identity session.
- Supabase security issue scan now returns zero security findings (security check complete).
- **Unverified:** no signed JWT through PostgREST, no end-to-end confirmation that the private-schema pre-request hook runs after reload, no enrolled MFA factor/AAL2 rejection test, no Storage upload, no Realtime delivery. No full migration replay or Tier B fixture execution.
- Only disposable project changed; production NEXO untouched. No APK build/release, no branch creation. Milestone remains OPEN.


## 26 December 2026 — CI runner allocation recheck after MFA hardening

- Push-triggered runs for the new migration both failed before runner allocation:
  - Isolated DB validation: `51896178889`
  - Friend/group PostgreSQL integration: `51896178902`
- Both job records show `runner_id=0`, an empty runner name and `steps=[]`. No Python tests, psql runner, fixture, or PostgreSQL service ran.
- The successful disposable Supabase migration/catalog/ACL checks are independent database evidence; they do not substitute for the blocked focused CI suites or signed-JWT PostgREST verification.


## 26 December 2026 — Actual Data API probe and quota restriction

- Rechecked the disposable project `bltdihxanlahiqbzquvc`: database status `ACTIVE_HEALTHY`, PostgreSQL 17.12.0.012. Read-only catalog query reconfirmed the authenticator role setting `pgrst.db_pre_request=private.nexo_mfa_pre_request` and the expected private function grants.
- Used installed `pg_net` 0.20.4 to submit real outbound GET requests from the disposable database. The PostgREST root endpoint returned 401 (`Invalid API key`, endpoint hint says service-role key only); this was not used as hook evidence.
- A GET to `/rest/v1/profiles?select=id&limit=0` with the disposable anon JWT returned HTTP 402 from the platform gateway: service restricted due to `exceed_storage_size_quota`. The request therefore did not produce a usable PostgREST response, and the private-schema pre-request hook remains unverified.
- Read-only aggregate of `storage.objects` showed 0 objects and 0 bytes represented by object metadata. This does not establish why the platform quota flag is set. No object deletion, quota adjustment, spend-cap change, plan upgrade, or production operation was attempted.
- Read-only PostgREST log inspection showed config reload/schema-cache events but no attributable request log for the probe. No signed user JWT, synthetic Auth user, or MFA factor was used.
- **Next blocker/action:** owner/platform resolution of the disposable project's quota restriction is required before repeating the anon Data API request and testing synthetic AAL1/AAL2 behavior. Do not bypass the platform restriction with service-role credentials or another provider. No Appwrite resources were created.
- Production NEXO untouched. No APK build/release. Isolated Database Validation and Migration Readiness remains OPEN.
