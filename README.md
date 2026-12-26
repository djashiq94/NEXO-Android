## 26 December 2026 — Auth / Storage / platform dependency inventory

- Added [Migration Auth, Storage and Platform Dependency Matrix](docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md), recording direct source-token inspection of all 112 live-ledger-mapped migration files plus one forward-only MFA hardening migration and separating Auth identity/MFA, Storage, Realtime, Vault, Cron, pg_net and PostgREST requirements.
- The direct token inventory is complete for those 113 sources. A [partial semantic dependency review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) traces key MFA/session, Realtime, Storage, Vault, Cron, pg_net and worker chains; it is not a complete call graph or runtime compatibility evidence.
- Updated the SQL security invariant suite to reference the private MFA helpers introduced by the forward-only hardening migration. The suite has not yet been executed against PostgreSQL.
- The disposable Supabase project's latest issue scan reports no issues, but its Data API remains unproven: the last profile REST request returned HTTP 402 exceed_storage_size_quota. The project owner/platform must resolve that restriction before real PostgREST/Auth API validation.
- No production DB, live data, billing/quota settings, APK or release was touched. The migration-readiness milestone remains OPEN.

## 26 December 2026 — Execution-environment recovery attempt

- Rechecked the isolated PostgreSQL GitHub Actions run after the platform preflight changes. The workflow job again completed as failure with `steps=null` and `logs_url=null`; GitHub exposes no step output or runner allocation details through the returned job record. A single retry was requested; it also completed without steps/logs. This is not evidence that the PostgreSQL service or test suites ran.
- Rechecked the assistant execution host: `psql`, `postgres`, `initdb`, `pg_ctl`, Docker/Podman/nerdctl, and Python PostgreSQL drivers are absent; apt has no PostgreSQL package candidate; DNS lookup for GitHub/container registries returns no address. No local installation or container pull is possible from this host.
- Read-only Supabase account inventory found one organization named `NEXO`, one active project (`NEXO`, ref `ruerfdxpbywfyqtgzopi`, PostgreSQL 17.12), and zero development branches. That sole project is the production project and was not queried for schema/catalog data or modified.
- No separate disposable Supabase project exists in the connected organization. Creating one requires the user to select the organization and the Supabase cost quote to be checked; no project/branch was created and no cost was incurred.
- **Current blocker:** neither GitHub Actions nor this execution host currently provides a runnable disposable PostgreSQL service. The new platform preflight therefore has no runtime output. Auth, Storage, Realtime, Vault, pg_net and PostgREST replacement requirements remain unclassified at runtime; source markers are not sufficient to choose synthetic shims.
- **Next authorized path:** obtain explicit confirmation to provision a separate disposable project in the `NEXO` organization only if the quoted cost is $0; if the quote is nonzero, stop and present it for explicit approval. Alternatively, restore GitHub Actions runner availability or provide a user-controlled disposable PostgreSQL environment. Never use the production project as a substitute.
- Milestone remains OPEN. No production SQL, migration, data, storage, auth configuration, branch, APK or release was changed.

## 26 December 2026 — Read-only Supabase platform preflight

- Added `ci/postgres/native_supabase_platform_preflight.sql`, a catalog-only diagnostic for the disposable native PostgreSQL stack. It reports the presence/absence of Auth roles, `auth.users`, `auth.uid()`, `auth.jwt()`, MFA/session relations, Storage relations/helper, Realtime schema/publication, Vault objects, pg_net/Vault extensions, and the PostgREST pre-request setting.
- The probe is read-only: it performs catalog and setting reads only, creates no roles/schemas/tables/functions/extensions, and never writes a migration-ledger row. Missing services are reported rather than silently stubbed or treated as proof of platform support.
- Wired the diagnostic into the native local runner after loopback URL validation and before disposable database creation. Wired a plain-PostgreSQL diagnostic run and source-contract checks into the isolated Actions workflow. The plain PostgreSQL service is expected to report absent Supabase-specific objects; that report is diagnostic, not a Tier C pass.
- Added `ci/test_native_supabase_platform_preflight.py` to guard the required catalog probes, read-only boundary, and runner/workflow invocation order.
- **Verification boundary:** source committed only. The static test, SQL probe, GitHub Actions job, native stack, Auth/Storage/Realtime behavior, and migration replay have not been executed in this environment. No Auth shims or bootstrap SQL were added. Milestone remains OPEN.

## 21 December 2026 — Fresh migration replay bootstrap design

- Source dependency review confirms that replaying only the 112 ledger-mapped migrations from an empty database has a missing posts prerequisite: `20261201102602_nexo_posts_comments_read.sql` references `public.posts` / `public.post_comments` before the tracked-only 12:00 foundation source, and `20261205100949_nexo_post_background_styles.sql` calls foundation RPC `nexo_posts_create(text,text)`.
- A tables-only bootstrap is insufficient. The proposed safe route is a separately named, disposable **pre-history bootstrap prerequisite** containing only the base schema and foundation RPC dependencies needed by the ordered 112-migration replay. It must never write a fabricated migration-ledger row or be represented as proof of production deployment.
- The combined native runner currently excludes the Auth service; verify whether its database image still supplies `auth.users` and required Auth objects. Any missing prerequisite must be synthetic and local to the disposable databases.
- The two forward candidates (legacy-feed privacy, friend/group push) remain separate post-history acceptance phases. The legacy-feed candidate must replace the old foundation feed RPC before feed acceptance.
- Design only: no bootstrap SQL or full replay was executed. See [Isolated Database Validation Plan](docs/ISOLATED_DATABASE_VALIDATION_PLAN.md) and [Tracked-only provenance](docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md). Production remains read-only; no APK build/release.

---

## 21 December 2026 — Migration-history audit checkpoint

- Rechecked current `main`, the migration reconciliation CSV, the original `posts_foundation` introduction commit and its SQL source. Current inventory is **115 tracked migration files / 115 CSV rows / 112 live-mapped identities / 3 deliberately held tracked-only candidates**. All 115 filename prefixes are unique; the 112 mapped files reproduce the reconciled live order.
- The three held candidates are posts foundation, friend/group push, and legacy-feed privacy hardening. None is applied by virtue of being tracked. Older 114-file / two-candidate figures elsewhere in historical audit sections are dated snapshots and are superseded by the current count.
- The posts-foundation source was introduced by commit `a5b0127273f1788e76589a774f78f5454b913650`; no repository deployment workflow/artifact proving execution was found. Its 12:00 timestamp is a plausible sequence slot, not deployment proof. Do not replay, renumber, mark applied, or fabricate a baseline. Full fresh replay remains blocked.
- No production database operation, migration replay, APK build or release was performed. Runtime validation remains blocked by unavailable Codespaces quota and hosted runner allocation failures.

---


## 21 December 2026 — Native endpoint URL regression CI

- Added a dedicated GitHub Actions step to execute `ci/test_validate_native_stack_database_url.py`, so the six native-stack endpoint parser regression cases now run in CI as well as in the combined Codespaces runner.
- Extended the combined-runner source guard to require that the endpoint regression test command remains wired into the runner.
- Existing Actions PostgreSQL service URLs on port 5432 remain covered by the separate friend/group and legacy-feed target guards; the new validator is specifically for the Supabase native-stack runner and intentionally accepts only its native port range.
- Runtime PostgreSQL acceptance is still pending until a hosted runner can allocate or the owner's Codespace executes the native runner. No production database or APK was touched.
## 21 December 2026 — Current continuation checkpoint

- Latest inspected application/configuration commit before the documentation-only checkpoint commits: `8732af99108536a3bb7cffcdd9054470a4b53c9f` (Codemagic workflow change: run Android JVM tests before restoring/verifying the original signing key). Roadmap/status reconciliation commit: `ccf72b4a020af5b79938af2f6e65f5bf4f3ee628`; this checkpoint was subsequently corrected in a documentation-only commit. The legacy-feed migration source was added at `e3a29920c0548ed4124338b541eae4935372b19a`; its source-contract test was expanded at `af99d01a67d30fcaceb6b28bdac3096cbd0b0843`.
- GitHub Actions remains blocked before runner allocation. The publisher-check run for the legacy-feed test commit (`50727885420`) had `steps=null`; the initial migration commit's Android build run (`50727463871`) also had `steps=null`. Neither executed a workflow step. This is an infrastructure/startup blocker, not a source test failure. No APK was built or published.
- The updated `codemagic.yaml` is source-reviewed only; no Codemagic execution result is available in this inspection. No APK was built, signed, installed, or published.
- The last owner-reported isolated PostgreSQL friend/group push integration (15 Dec) passed all 12 runtime assertion groups on a disposable local native PostgreSQL stack, and the stack was destroyed. This does not prove FCM delivery or two-device acceptance.
- **Migration SQL source gate:** the later 15 Dec checked-in comparator run superseded the earlier 98/14 diagnostic and passed **112/112 token matches**, with all 112 duplicate terminal semicolons normalized and zero directive mismatches. This is lexical source equivalence, not replay or runtime proof. The separate 10 Dec read-only live-list check also confirmed 112/112 version/name mappings and exact filename order. The three tracked-only migrations remain held; `posts_foundation` deployment provenance is unresolved.
- **Milestone 0 remains open.** Current-main Gradle/JVM/Compose verification, reliable hosted or Codespaces execution, posts-foundation provenance, non-production social/two-account acceptance, two-device FCM/video/call acceptance, and Crashlytics dashboard confirmation remain separate gates. The legacy offset feed privacy forward-fix is now source-prepared with 11/11 local contract tests passing; PostgreSQL and two-account acceptance remain pending.
- Continue on `main` only. Preserve the production no-write boundary and do not rebuild/publish an APK unless explicitly requested.

## Isolated Database Validation and Migration Readiness — active milestone

The active engineering milestone is isolated, non-production database validation. The execution plan is `docs/ISOLATED_DATABASE_VALIDATION_PLAN.md`. It requires disposable synthetic-data PostgreSQL environments, fail-closed loopback-only targets, repeatable migration execution, schema/permission/data-integrity checks, and verified recovery. The three tracked-only migration candidates remain unapplied; `posts_foundation` provenance is unresolved. No APK rebuild, production database operation, live-data modification, feature development, or production-affecting action is in scope or permitted.

---


### Validation execution status — 21 December 2026

Both focused PostgreSQL runners now guard hostname, port, and database-path parsing against malformed URL authorities. Friend/group and legacy-feed regression cases cover malformed bracketed IPv6 and non-numeric ports. These source-level checks remain unexecuted pending a usable runner.

The friend/group PostgreSQL runner now catches malformed URL-authority and port parsing errors and exits through its fail-closed safety guard; regression cases cover malformed bracketed IPv6 and non-numeric ports. This is source-level hardening only; the guard suite has not yet executed because hosted runners remain unavailable before job steps.

The isolated PostgreSQL workflow is committed, but hosted execution is currently blocked before runner allocation. Source review also found and fixed a missing `ASSERTIONS` import in the legacy-feed Python guard; syntax compilation passed, but the suite itself remains unexecuted. The fix-triggered workflow run `50733888499` also failed before runner allocation (`steps=null`). A source-only catalog-contract gate was added to the legacy-feed assertions: it checks deployed function volatility, SECURITY DEFINER/search_path, default arguments, and the exact eleven output names/types. It is not runtime-verified. Follow-up runs `50731364922`, `50731364970`, and `50731381217` also failed before runner allocation (`steps=null`); no test step ran. Runs `50730159459`, `50730296884`, and `50730331833` all completed as failures with `steps=null`; no checkout, PostgreSQL service, Python guard, SQL migration, or assertion executed. The assistant's available container also has no `psql`, PostgreSQL server tools, Supabase CLI, Docker, or Podman, and it is not attached to the owner's Codespace. Therefore the new PostgreSQL harness remains unexecuted pending a usable Codespaces or hosted runner. Do not interpret these failures as test failures or successful validation.

## 12 December 2026 — Friend/group guards and migration order rechecked

- Owner-provided Codespaces output: **20/20** tests passed in `ci/test_friend_group_push_migration.py` (`Ran 20 tests in 0.151s; OK`). The checks cover friend/group notification source contracts, queue/inbox identity separation, FCM route forwarding, Android Groups > Invitations navigation, and notification taps delivered to an existing `singleTop` MainActivity through `onNewIntent`.
- Rechecked the connected NEXO project's applied migration list using a read-only Supabase listing. The live list has **112** entries; the reconciliation CSV has **114** tracked rows: 112 mapped and two deliberately tracked-only sources. All 112 mappings are unique and exact by version/name, with zero missing or live-only rows. All mapped filenames match their live version/name, and sorting those filenames reproduces the live applied order exactly.
- Updated `EXECUTION_LOG.md`, `docs/TWO_ACCOUNT_ACCEPTANCE.md` and the Milestone 0.2 reconciliation checklist. Only the mapping/order audit item is closed. The separate Codespaces CLI fetch helper remains to be run; fresh replay, database-level two-account tests and real-device FCM delivery remain open.
- No production migration, schema, function, trigger, ACL, queue, or user-data change was made. Do not replay, repair, reset or push migrations to production. The three tracked-only sources remain unapplied.
- Latest Codespaces audit-helper attempt: the official Supabase CLI **3.6.0** bootstrapped successfully in `/tmp`, but `migration fetch` against the direct project-ref endpoint stopped with `IPv6 is not supported on your current network`; no migration SQL was fetched and `migration list`/comparison did not run. `NEXO_SUPABASE_DB_URL` was missing. The helper is now hardened to fail **before CLI bootstrap** unless that secret contains the Supabase shared Session Pooler URL on port `5432`; it will no longer fall back to the IPv6 direct endpoint. Add the Codespaces secret for `djashiq94/NEXO-Android`, stop and restart the existing Codespace to inject it, verify only that it is set (never print it), then rerun the read-only helper. No production database change occurred.

## 10 December 2026 — Friend/group push source tests passed

- Owner-reported Codespaces verification after the cross-layer routing update: **18 tests passed** in `ci/test_friend_group_push_migration.py`; the shell syntax check `bash -n ci/audit-live-migration-history-codespaces.sh` also returned `OK`. The 18 tests cover preference gates, inbox-writer acceptance before push enqueue, event and route metadata for request/acceptance/group invitation, SECURITY DEFINER/empty-search-path hardening, direct client EXECUTE revokes, removal of only the two legacy push-only triggers, FCM payload forwarding, and Android notification-tap routing through to Groups > Invitations. GitHub reported no push workflow run for the latest commit, so these are owner-run results.
- The test result is a static migration-source contract check. It does not execute PostgreSQL, create two test accounts, inspect queue rows, or prove FCM delivery. Actual two-account acceptance remains open.
- Follow-up owner-run Codespaces verification: **19/19 tests passed** (`Ran 19 tests in 0.110s; OK`) after pulling the new group-invitation deduplication assertion. This confirms the static source-contract checks, including conversation-level unread inbox grouping remaining distinct from invitation-row-level FCM event IDs. PostgreSQL trigger execution, queue rows and real-device FCM delivery remain unverified.
- Follow-up owner-run Codespaces verification: **20/20 tests passed** (`Ran 20 tests in 0.151s; OK`) after pulling the `singleTop` / `onNewIntent` regression guard. This verifies the static manifest and activity-dispatch contract alongside the existing friend/group push source checks. PostgreSQL trigger execution, queue rows and real-device FCM delivery remain unverified.
- Supabase branch strategy was rechecked against current docs. A dashboard-created branch rebuilds its database from the base project's migration history; that history has 112 rows and omits the posts foundation required by later posts migrations. A GitHub-connected branch builds from repository migrations, but would require a separate Git branch/PR, contrary to the project's single-main workflow preference.
- The connected Supabase account has no development branches. The quoted default Micro branch compute is USD $0.01344/hour before other usage; no branch or project was created. Prefer checking whether a disposable local Supabase stack can run in Codespaces before considering any billable remote environment.
- Next local-environment probe: check whether Docker Engine and Docker Compose are available in the Codespace. If available, prepare a local-only Supabase config, replay the tracked migration sequence locally (including the two held source files) and run the two-account queue/inbox tests there. Keep the production no-write boundary and do not rebuild the APK.
## 10 December 2026 — Friend/group push test gate preparation

- Added `ci/test_friend_group_push_migration.py`, a source-only regression suite for the held friend/group push migration. It checks the three existing inbox handler replacements, recipient preferences, central-writer-before-enqueue gating, normalized push routes/event IDs, SECURITY DEFINER/empty-search-path hardening, direct-execution revokes, and removal of only the two legacy push-only triggers.
- Wired the guard into both the Codespaces APK builder and Android Actions. The Codespaces builder can run the Python check without building an APK by invoking the test file directly.
- Expanded `docs/TWO_ACCOUNT_ACCEPTANCE.md` with enabled/disabled preference, request acceptance, group invitation route, blocked/inactive/self, queue deduplication, legacy trigger removal and actual two-device FCM delivery checks.
- The actual live suite remains gated. The connected Supabase account has one production project and no branches. A branch quote is USD $0.01344 per compute hour before other branch usage; explicit approval is required before creating it. Additionally, the applied migration history omits the posts foundation required by later schema changes, so a branch rebuild from migration history may fail. No branch was created and no production write was performed.

## 10 December 2026 — Applied-migration identity verification passed

- Owner-reported Codespaces checks: **13 reconciliation-guard tests passed** (Ran 13 tests; OK); the static inventory guard reports 114 tracked SQL files / 114 CSV rows, 112 mapped and exact, zero version/name mismatches, two tracked-only files and zero live-only rows. The filename guard reports 114 files with unique 14-digit prefixes.
- Independently queried the connected **NEXO** Supabase project using its read-only migration-list operation. The remote list contains **112 unique applied migrations**. Comparing the full (version, name) set with the 112 mapped reconciliation rows produced **112/112 exact pairs, zero missing pairs and zero extra pairs**. Every mapped local_file also equals <live_version>_<live_name>.sql (112/112).
- The two tracked-only files remain unchanged and absent from the remote list: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql. The remote identity check does not resolve the historical deployment provenance of the posts foundation or authorize replay of either file.
- This is source/reconciliation verification only. No schema, data, function, trigger, ACL, storage, or migration-ledger changes were made. Do not run supabase db push, migration repair, db reset --linked, production DDL or migration replay. The current account still has no isolated non-production replay target.
- Next: continue the two source-only migrations' provenance and isolated-test planning; preserve the production no-write boundary until a disposable non-production target and replay evidence are available.
## 10 December 2026 — Tracked-only migration source review

- `20261201120000_posts_foundation.sql` is an early baseline, not a safe repair migration. It uses `CREATE TABLE IF NOT EXISTS` for posts/reactions/comments and replaces the original create/feed/reaction/comment/delete RPCs. Production tables now contain later extensions, and the tracked baseline feed does not include the later profile-lock/block visibility enforcement. Replaying it against the existing schema could leave table shape unchanged while reverting function behavior. Keep it out of production deployment and do not use it to infer how the base schema first arrived.
- For `20261207090000_nexo_friend_request_group_invitation_push.sql`, the live catalog confirms the inbox triggers already exist: friend-request insert, friend-request accepted-status update, and group-invitation insert. The earlier tracked notification-center migration also creates those same trigger bindings. The pending source intentionally replaces their SECURITY DEFINER handlers; it does not create replacement triggers.
- The live catalog also confirms the two legacy push-only insert triggers are still enabled. Current friend-request and group-invitation inbox handlers do not directly enqueue push, while the accepted-friend handler does. The pending source adds enqueue calls after the central notification writer accepts each event, then drops the two legacy push-only triggers to prevent duplicate queueing.
- Required dependencies are present: both integer- and smallint-priority `nexo_notifications_record` overloads and `nexo_push_enqueue_to_active_devices`. These helpers are SECURITY DEFINER with an empty search path and no direct anon/authenticated EXECUTE. The replacement trigger handlers are also SECURITY DEFINER with an empty search path and revoke direct client execution.
- This is read-only catalog/source review, not an isolated runtime test. Before any deployment, two-account tests must cover notification preferences on/off, active/inactive recipients, self/block rejection through the central writer, accepted requests, group invitations, route payloads, event deduplication, exactly-once queueing, and the legacy-trigger removal. No production mutation was made.

## 10 December 2026 — Historical evidence review and applied-ledger filename alignment

- Historical review result for `20261201120000_posts_foundation.sql`: source introduced in Git commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. GitHub reports no push workflow run associated with that commit; the repository workflows are Android/build workflows and contain no Supabase migration deploy command. No relevant pull request/deployment artifact was recovered. The live ledger has no row or stored SQL statement defining the base posts tables or foundation RPCs. The tables and RPCs nevertheless exist in production. The 12:00 filename timestamp is a plausible sequence slot after the 10:26 comment-reader function migration and before the 16:06 media ALTER migration, but this is not proof of execution. Whether the schema predated the ledger snapshot or was applied outside tracked migrations remains unknown.
- Historical review result for `20261207090000_nexo_friend_request_group_invitation_push.sql`: the Git source was introduced and later amended on 7 December; no live migration row exists. Live friend-request and group-invitation tables still have legacy push-only insert triggers enabled. Keep the source pending for isolated two-account tests.
- Repository-only alignment has now been prepared for the 112 migrations that are actually recorded in the live ledger. **76 filenames were renamed** to `<live_version>_<live_name>.sql`; 36 were already exact. The two tracked-only files above remain unchanged. Every mapped migration name now matches its ledger version and name.
- Every rename reuses the original Git blob SHA; migration SQL bytes are unchanged. The 112-row order audit now reports **0 adjacent descents / 0 pairwise order disagreements**; all 114 tracked filenames have unique 14-digit prefixes.
- **Important operational boundary:** this is a repository filename alignment only. It does not prove a clean replay or authorize `supabase db push`. A read-only `supabase migration list --remote` is expected to show 112 matching applied migrations plus the two tracked-only local files. Do not run `db push`, `migration repair`, `db reset --linked`, production DDL or replay until the posts-foundation provenance is resolved and an isolated non-production replay passes.
- This alignment is one atomic Git commit on the existing `main` branch. No branch was created and no production database object, migration-ledger row, data, trigger or function was changed.


## 10 December 2026 — Posts-foundation dependency-window clarification

The 10:26 live migration creates the PL/pgSQL comment-reader that refers to posts/comments, but does not alter those base tables. A read-only scan shows the first live migration that actually alters a base post table is 16:06 (`20261201160600 / nexo_posts_media_attachments`). The tracked foundation file's 12:00 prefix lies between them, so it is a plausible location in the historical sequence. This does not prove the foundation was executed or registered outside the migration ledger. Its deployment event remains unresolved; do not replay or mark it applied based on timestamp fit alone.


## 10 December 2026 — Tracked-only migration provenance and filename-alignment plan

- Completed a fresh read-only production catalog/history review. The connected Supabase account exposes one project (NEXO, ACTIVE_HEALTHY) and zero development branches. No non-production replay target is currently available; no new branch/project was created.
- `20261201120000_posts_foundation.sql`: Git path history shows its only introduction commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. A precise regex scan of all 112 live migration statements found zero base CREATE TABLE statements for `public.posts`, `public.post_reactions`, or `public.post_comments`, and zero definitions for `nexo_posts_create` or `nexo_posts_get_feed`. Those tables and RPCs exist in production, but their original migration/deployment provenance is not in the current ledger. The first ledger migration, `20261201102602_nexo_posts_comments_read.sql`, references posts and comments before the tracked foundation's 12:00 filename prefix. Live tables contain later extensions and aggregate counts are 7 posts, 11 reactions and 6 comments; all three tables have RLS enabled, zero policies and no direct anon/authenticated table privileges. Do not replay, renumber or mark the foundation applied. The live legacy feed RPC remains authenticated-executable SECURITY DEFINER without shared profile-lock/block visibility checks; record as a separate forward-fix item after provenance/replay gates.
- `20261207090000_nexo_friend_request_group_invitation_push.sql`: Git history shows initial addition on 7 December 03:23:09 UTC, accepted-friend route update at 03:23:42 UTC and legacy trigger cleanup at 16:49:50 UTC. It is absent from the 112-row ledger. The live inbox triggers for new friend requests and group invitations do not enqueue FCM; the old push-only triggers remain enabled on both tables. The acceptance trigger already enqueues but retains legacy route metadata. The integer-priority notification writer overload, active-device enqueue function and event-id deduplication index exist. Legacy push-only trigger functions have no direct anon/authenticated EXECUTE. Keep this migration pending for isolated two-account preference/block/deduplication/navigation tests; when ready, generate a new timestamp after the live ledger maximum rather than treating the 7 December prefix as applied history.
- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.

## 10 December 2026 — Reproducible 112-row filename-order recheck

- Re-read the current live migration list and reconciliation CSV. All 112 live ledger rows map one-to-one to tracked migration files. The two tracked-only files have no live-ledger sequence position and are excluded from pairwise order calculations.
- Compared live ledger order to tracked filename order using the 14-digit prefix and then the full filename as a deterministic tie-break for the four shared-prefix groups. Result: **9 adjacent descents and 204 pairwise order disagreements**. The 36 exact filename/version/name matches and 76 filename drifts remain unchanged.
- The earlier historical note's 12-adjacent-descent figure is not reproduced by this explicit 112-row method; the reason for that three-descent difference is not yet established. The 204 pairwise count is reproduced. Use 9/204 as the current method-defined result and retain the earlier 12 figure only as a historical snapshot until its calculation is traced.
- The per-row sequence, filename rank, displacement and inversion count are recorded in `docs/MIGRATION_ORDER_AUDIT.csv` (commit `814d5b8ec8cb0a5fc3c2984e0b5152963121916a`). Four duplicate-prefix groups and both tracked-only migrations remain unresolved. No migration file was renamed, replayed or edited; no live ledger or production database state was changed.

## 10 December 2026 — SQL lexical-token equivalence review completed

- Reviewed all 43 byte-mismatched live/tracked source pairs in batches against their live `statements[1]` payloads. A second lexical comparison strips SQL line/block comments, ignores insignificant whitespace, preserves quoted string values and quoted identifiers, tokenizes operators/punctuation, and applies PostgreSQL's case-folding behavior for unquoted identifiers.
- Result: **43/43 byte-mismatched pairs have identical SQL token streams**. Together with the 69 byte-exact pairs, all **112/112 applied migrations have token-equivalent tracked SQL sources**. No executable SQL-token discrepancy was detected in the mapped sources.
- This is a source-integrity check, not a PostgreSQL parser/type-check or a runtime test. It does not authorize replaying any migration. Keep the 43 tracked files unchanged; their raw-byte differences are comments/formatting/whitespace and should not be “recovered” by replacing source text.
- Content provenance is therefore reconciled at token level. Remaining migration work is filename/version alignment and the four duplicate-prefix groups, while retaining the two tracked-only migrations as pending and preserving the unresolved deployment provenance of `posts_foundation`.

## 10 December 2026 — Live migration SQL byte-integrity comparison

- Bypassed the Codespaces IPv6 limitation without changing the audit script or production: used the connected Supabase integration for a read-only SELECT against `supabase_migrations.schema_migrations` and GitHub's read-only contents API for tracked migration blob metadata.
- The live ledger returned 112 rows, each with exactly one stored SQL statement. All 112 rows map to a tracked migration source through `docs/MIGRATION_RECONCILIATION.csv`; the two tracked-only migrations remain outside the live ledger and there are no live-only rows.
- Computed each live statement's Git blob SHA-1 using the canonical `blob <UTF-8-byte-length>\0<statement-bytes>` encoding and compared it with the GitHub blob SHA for its mapped tracked SQL file. Result: **69 exact byte matches; 43 byte mismatches**.
- Breakdown: of 36 migrations whose tracked filename version/name exactly matches the live ledger, 17 are byte-exact and 19 differ. Of 76 filename version/name drifts, 52 are byte-exact and 24 differ. Every live row has one statement; no tracked source was missing.
- The 43 byte mismatches are not automatically semantic SQL changes. Initial spot-checks include comment-only and final-newline differences as well as substantive source-length/content differences. Review each source diff before restoring or editing any migration. Do not overwrite sources blindly, rename migrations, repair the ledger or replay SQL as part of this audit.
- Per-migration hashes, byte lengths, filename status and exact-match flags are recorded in `docs/MIGRATION_SQL_BLOB_AUDIT.csv` (commit `a6d59a2c1999632a432b29f0780629e542c578e3`). This operation executed SELECT only; no schema, data, ACL, cron or migration-ledger changes were made.

## 10 December 2026 — IPv4-compatible Supabase migration audit connection

- The owner's latest Codespaces run passed the CLI bootstrap and temporary config.jsonc setup, then Supabase reported that the Codespaces network does not support IPv6. The read-only fetch could not connect using the project reference's direct database endpoint; no migration SQL was fetched and no database change occurred.
- Updated ci/audit-live-migration-history-codespaces.sh to accept an optional NEXO_SUPABASE_DB_URL environment variable. When set, the helper requires a PostgreSQL URL on a Supabase pooler host and passes it as the explicit --remote=<url> target for both migration fetch and migration list. Without it, the existing explicit project-ref behavior remains. The connection string is not intentionally printed or committed.
- For an IPv4-only Codespace, configure NEXO_SUPABASE_DB_URL as a Codespaces secret using the project's Session pooler connection string (not a direct database host). Keep the password private; URL-encode special characters in it. Do not paste the URL into chat or commit it.
- Next owner verification: pull the commit, run bash -n ci/audit-live-migration-history-codespaces.sh, then run the audit with the secret available in the terminal environment. The workflow remains limited to remote migration fetch/list and local comparison; no repair, push, replay, DDL or data writes.

## 10 December 2026 — Supabase migration audit config isolation fix

- Owner's latest Codespaces run successfully bootstrapped the official Supabase CLI 3.5.0, but stopped before any remote command because the audit required `supabase/config.toml`, which is not present in this Android repository.
- Corrected `ci/audit-live-migration-history-codespaces.sh`: it now checks for the tracked migrations directory and reconciliation CSV, then creates a minimal CLI `config.jsonc` only inside its isolated `/tmp/nexo-migration-audit.*` workspace. It no longer assumes or copies a repository-local Supabase config. The CLI's remote target remains the explicit `--remote=ruerfdxpbywfyqtgzopi`; the temporary local project ID does not select the hosted target.
- This is a read-only workflow correction. The script still runs only `migration fetch` and `migration list`, compares fetched SQL with tracked sources, and does not run migration repair, push, replay, DDL or data writes.
- Shell syntax and the fresh remote fetch/list run must be verified by the owner in Codespaces. No production database command ran in the failed attempt; no production state was changed.

# NEXO — Your World. Your People.

- 10 December 2026 — migration SQL source recovery: 14 applied migration files have been restored from the exact one-statement payloads in the live Supabase migration history and byte-for-byte verified. This includes the live-only call-lifecycle migration plus 13 previously mapped sources; it restores accepted-message-request preservation, the missing album-delete RPC, and the original 10,000-character idempotent-send migration followed by its separate 4,000-character contract-fix migration. No recovered SQL was replayed. Current inventory: 114 tracked files, 112 live rows, 112 mappings (36 exact timestamp/name, 76 version drifts), two tracked-only files, zero live-only rows. Migration order still has 12 adjacent descents and 204 pairwise disagreements. See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md; do not repair or replay history yet.

- Owner-confirmed Codespaces APK build success (10 December 2026, after the Kotlin compiler fixes): the owner reports that the APK build succeeded after the `mutableIntStateOf` import and Notifications helper-order fixes. The exact checked-out SHA, APK version/hash, test totals and publication readback were not included in the confirmation, so they are intentionally not inferred. This confirms the owner's APK build only; Compose/KVM, live non-production SQL/social tests, migration-history reconciliation and physical-device acceptance remain separate open gates.

- Hosted verification attempt after the Kotlin fixes (10 December 2026): Android Build #2087 / run `48472733774` (job `148900720819`) and Compose #339 / run `48472733376` (job `148900719654`) both completed with empty job-step lists. No checkout, Python source guard, Kotlin compilation, JVM tests or emulator task ran. This hosted-runner result does not validate or contradict the source fixes. The owner later confirmed a successful Codespaces APK build, recorded immediately above; Compose instrumentation remains unverified.

10 December 2026 Codespaces build diagnosis and source correction: the owner-provided build log for source `f014323f917fe41021628a851f800a0e01e9f908` passed migration filename checks, 25/25 Deno tests, 12/12 migration reconciliation tests, 6/6 SQL-structure tests and 2/2 shared-dialog source-guard tests, then failed in Kotlin compilation. The compiler reported missing `mutableIntStateOf` imports in `NexoShortVideoScreen.kt` (the later type-inference/compare diagnostics are consequences), plus four forward references to the local `reloadNotifications()` function in `NotificationsScreen.kt`. Fixed on main: Reels commit `c41fadfe24870015e027b9490316ccceb6abbf74` imports the existing Compose integer-state API; Notifications commit `0650e1f090e52ddf7d593339fadd624d31d394f5` moves the filter/realtime effects below the local reload helper, preserving their behavior. The build stopped before JVM unit tests and APK assembly/publication, so version `0.2.3+cs.f014323f` / code `2026121002` is only the builder's pre-test candidate identity, not a successful APK. Current-main build verification is still required.

Home and Reels scroll restoration (10 December 2026): returning to the same saved feed scope now re-fetches enough pages to reach the previous first-visible item and restores its offset. Changing the scope still resets to the top. Catch-up fetches are capped at eight pages and stop on an error/no progress. Added JVM coverage for initial scope, changed scope and same-scope restoration. Commits: Home `5655dcf6ed71536f6c81245d87a364b5ebe98ccd`; Reels `91c6370b055fff1901e7427fc12a126048f9d12b`; helper `916fafa81113c6ab14cd776d350c5db6ee4b58f3`; tests `65e2d25457959f781a0ea4bde9f60654224b9af5`.

Additional browsing-state retention (10 December 2026): saved Home feed scope and Reels feed scope; Groups' Invitations selection; Alerts category/unread filters; Messages missed-call filter; own Profile section; other-member Profile section and relationship-list type/search; and the selected Profile Album ID. Album items are re-fetched through the existing privacy-filtered loader when the saved album ID is restored. Volatile loading/reaction flags and unsent content drafts remain transient. Commits: Home `a1f435b75690f076410067711a038d957ece2520`; Reels `5367df682e9376c425a63200776ddfc2de8451ec`; Groups `fc4b04bfd03e3aeed26ce44d61618fbf3f1c2e67`; Alerts `e2df9905ea869c9a7a8feab6722ab87dde99d480`; Messages `62759265f9d7eb4f5f062ffd1f42fb1e299f320c`; own Profile `5262103c89c7a46e480679d94b119735f71689d1`; member Profile `d3dab3f80def1492beb5e447ecd96b00ae2cd7f5`; Albums `2da7ee19a317ceb18faef48afeae0b7fc2b69e7d`.

Follow-up load-error normalization (10 December 2026): returned failures with null/blank messages now use readable retry fallbacks for Home feed loads, Friends strip loads, initial comments and older comments. This prevents blank error strings from entering the feed-state resolver or producing blank error text. Commit: 47013384f02f451202616748f6f03a0b28bb18ed.

Additional TalkBack heading semantics (10 December 2026): migrated the Chat conversation title, the foldable Reels information-pane title (“NEXO Videos”), and both the Profile Albums section title and selected album title to NexoHeadingText. The existing Material type styles, font weights and colors are retained. Commits: Chat 3a841fc8c76c01c5ba5c60c9299cb25cea60305e; Reels tabletop  f6e2805664841d33039a1c37a9d4eafa1ff68a4c; Profile Albums 302e3302c6ec3a0f7b1d0e60e7696952b2ab85a8. Compose build and TalkBack runtime traversal remain pending.

- Latest hosted-runner result for Home retry-state commits (10 December 2026): Android Build #2052 / run `48466068481` (job `148878307823`) and Compose #304 / run `48466068464` (job `148878308443`) both completed with empty job-step lists. No checkout, Python guard, Gradle compilation, JVM tests or emulator task ran. These are pre-step runner failures, not build/test results. The new Home feed/comment/Stories/Friends changes still require the next Codespaces build.

Home Stories and Friends initial-load failures now use retryable NexoErrorState UI in their respective strips, with reusable load functions shared by first render and Retry. This keeps successful empty Friends messaging distinct from an unavailable Friends list and lets the user recover without leaving Home. Source commit: 188b2a67fbaab2b038973553487be811da1e53b3. This and the Home feed/comment changes above postdate the owner-confirmed APK build; Codespaces/JVM/Compose verification is still pending.

Home feed and comment retry handling (10 December 2026): the Home feed now distinguishes an initial request failure from a truly empty successful result, and presents NexoErrorState with Refresh instead of the misleading empty-feed card. Added pure JVM coverage for initial loading, load failure, successful empty, cached content during refresh/failure and blank-error normalization. Also changed the post comment dialog's first-page load error to a retryable NexoErrorState; extracted a guarded loader with cancellation propagation and finally-based loading reset, and ensured older-comment paging exceptions are surfaced instead of silently logging. Source commits: comment first-page retry ded9169a63825f361ef4b503a6f521660797df16; older-comment exception handling 11227f46c698b28ac70008f211a8b56976dd5894; feed state helper f6b7c098bbb14c110d086b1e70223d22a4871f80; JVM regression 278ec5d6be42f1ddd1c23e38ccb419063b8cce01; feed integration 6dc2f800dfdf00206b9f8bbe00e42e7d9a86232e; tested state resolution integration bcee9a3f20593a2f33519d0e9e0004b7ec4e2bc1. These changes preserve cached feed posts and existing comment cursor contracts. Fresh Codespaces build/JVM and Compose verification remains pending; no backend, migration or privacy contract changed.

- Shared dialog migration and architecture guard (10 December 2026): migrated 30 remaining direct Material dialog call sites to NexoAlertDialog across Settings (5), Chat (11), Groups (2), Home feed (6), Messages (2), MainActivity (1), Stories (2) and Edit Profile (1). Fresh source read-back confirms that the only direct Material AlertDialog() call remains inside NexoDesignSystem.kt; all screen-owned dialog titles now use the shared surface and merged heading semantics. Added ci/test_shared_design_system_dialogs.py and wired it into ci/build-apk-codespaces.sh and .github/workflows/android-debug.yml to prevent direct dialog use from returning. Commits: Settings 186918c1f40731fd6c9f1785a0148f68f5773423; Chat 5a9dcf5b1513938c7c6e70fdcb8cbd0dce81da80; Groups f98ac92ec3860dce6673b8ea02abb83f319e90e3; Home d307d51caad0572f5853d984f167f564954d7d05; Messages 7bcf2d9f00085889d8e1b34ca50aae92d81852bf; MainActivity ae2b1bc6f0e3a9e8d46e638e3747f0baabbd350e; Stories 7ca54e2f05946050226259f708a240feab7cc1ed; Edit Profile 4e8a4e3f2a25b8486c899c1e48eb126c931672e1; guard 6a5e63850152d3f887f2562674a97e7079b8b88a; Codespaces integration 1b39d9a9e83522e14c82b5e3a0fb13b2b9868f0b; Android CI integration 01454d2f1c4a26da78585be9eb5b997228d726cf. The new guard and UI batch still require a fresh current-main build; no backend or account behavior changed.

- Owner-confirmed Codespaces APK build success (10 December 2026): the owner reported a successful APK build after the Auth, Edit Profile and MFA heading updates below. The exact checked-out SHA, APK version, test totals and publication metadata were not supplied, so this is recorded as an owner report only. The tab-state commits below were added afterward and still require a fresh current-main build/test run.
- Root tab state continuity (10 December 2026): one account-scoped NexoAccountTabContent wraps the complete root-route switch, including adaptive Messages and all standard tabs. Its owner key is now a separate rememberSaveable account ID, restored before the asynchronous authentication flow finishes and cleared on sign-out; this avoids creating the state holder under a temporary null identity during Activity recreation. Nested state providers inside adaptive Messages preserve inbox state and isolate each conversation by ID when compact navigation switches between inbox and Chat. Search/filter fields on Friends, Discover, Groups, Messages and Channels now use rememberSaveable; their data lists continue to reload through existing repository calls. Source/test commits include owner-key integration 73bb6275d182de56ed2c2d6e8a19d6dd681ff31a and Compose test b507cbbc1ab8c4282b349269ddcf11684dfdd44f; search state migrations c1f6d83148bb68298adc37cec91496543d7c61dc, c5299469734bc5196b97f53c11a989ab3a8e5aac, f50978c73d7f7e2d0667d355b894506818b98823, 8927620675b732fda6114f90dc8a813ba3881926 and 41f0b26178aaa3fc9920b257ba078f81e2ad96b6; adaptive nested holder c97552ab515f532841ee08eca06c24a250451a82, MainActivity conversation key 5bb05e197a3ce6e242841df222ac24bcb4c818cd, navigation regression 1c272bb5b7155025f5ae0c994108ff0f00123367 and saved-state regression a522642baf16bd746566199d2ccb20c5b45e6b2e. Inactive screens remain disposed. No auth, messaging data, database, RPC or privacy contract changed.
- Hosted runner result for tab-state commit (10 December 2026): Android Build #2033 / run `48464191791` (job `148871873221`) and Compose #285 / run `48464191736` (job `148871873168`) both completed with empty job-step lists. No checkout, Gradle, Kotlin compilation, JVM test or emulator task ran; these are pre-step runner failures and provide no source/test result.

- Post-build accessibility source updates (10 December 2026): extended `NexoHeadingText` to Login, Registration, four registration steps, the custom country dialog, Password Recovery, Edit Profile sections and the MFA security-check failure screen. Added a Compose semantics regression for the MFA failure screen. Commits: Auth `69e9c724e53824ad9a3777acc9e5f1d44c113448`; Edit Profile `f5b9746ca81c2a940d183810958ab8919552f48d`; MFA `ef3ab3634681a4077ae59f47192369e928cbe3e4`; MFA Compose test `4fc455479a572fea5fcd07f0372c410738832193`. These source commits postdate the verified `c00928f` build and require a fresh Codespaces build/test run; no auth/profile backend behavior changed.

- Latest hosted runner result for post-build accessibility commits (10 December 2026): Android Build #2030 / run `48462524066`, triggered by `4fc455479a572fea5fcd07f0372c410738832193`, failed before the first workflow step; job `148866201398` returned an empty step list. The Compose #278 retry (run `48283833506`, attempt 2) also completed before steps; its job `148865351106` returned an empty step list and the log download returned `BlobNotFound`. No Gradle or Android-test task ran. These are runner-startup failures, not source/test outcomes.

- Owner-confirmed full Codespaces APK build (10 December 2026): `bash ci/build-apk-codespaces.sh` succeeded on exact source `c00928f68c1ad53414b6c5e8b2472e12df01ca4d`, producing version `0.2.3+cs.c00928f6` (version code `2026121000`). Verification: 25/25 pinned Deno tests, 12/12 migration CSV/inventory tests, 6/6 SQL-structure source tests, 249/249 JVM unit tests (41 suites), Gradle debug compile and universal APK assembly succeeded; all four ABI APKs were uploaded and `latest.json` was published/read back with four ABI records. Four ABI APK sizes: arm64-v8a 44,992,438 bytes; armeabi-v7a 43,179,440 bytes; x86 44,911,240 bytes; x86_64 46,334,623 bytes. This is the first exact, traceable successful full release-script result for the latest UI/accessibility source in this work batch. It does not prove Compose instrumentation, live SQL execution, or physical-device acceptance. The Codespaces script then correctly stopped the local emulator path because this host has no usable `/dev/kvm`; a previous software-only TCG attempt had crashed before boot.

- Hosted runner/Compose follow-up (10 December 2026): Android Build #2026 / run `48283833508` and Compose #278 / run `48283833506` initially failed before any job step (job step lists empty), so they provide no compile/test result. After the owner completed the exact Codespaces build above, the prior Compose job was retried once; GitHub accepted the retry and the KVM job `148865351106` is currently queued. No Compose pass is claimed until the KVM runner executes the job and test reports are inspected.

- TalkBack heading semantics follow-up (9 December 2026): migrated Discover's page/search titles, incoming friend requests, Settings, Home feed, Home Friends strip, Home Stories strip, profile Reels, own-profile Friends/About sections, member-profile title/Friends/About sections, and Privacy Settings' six major sections to the shared `NexoHeadingText`, preserving the existing typography and layout modifiers. Added three Compose regressions: Discover People headings, Discover Public Channels heading and Home Stories heading. Implementation commits: Discover `4a092fd7404a487d91218e67bf37620957e76211`; Settings `79b9c7e957e05bd9310a335d49353cd32cf59caa`; Stories `8422db91db8b1a67f2d21bd0806cdd24fefba8f4`; Home feed `825266634db34071c16d3d1190463186289576fe` and `3717cc461c09dcc024a952f906926b79f9c04278`; profile Reels `ee98ad0a8a38696ee89796651d01f50624dc49dd`; own profile `1dba454132230b29c3fefde2a6c417afb216ef0c`; member profile `9a0696eb69800c88dc3b44579390d8c088bc672d`; Privacy Settings `851c3b10486e73b41ca98251ab1c666aed5a4acd`; Compose tests `5e33665de577a4039d68138379efc002186a7b9f` and `1a0a3992cd94264ba6170fb17a996e382f3052a7`. This is UI/test source only; Compose test compilation/execution and TalkBack device acceptance remain pending. No backend, migration or production data changes.

- Exact profile-lock helper ACL confirmation (9 December 2026, read-only): `nexo_profile_lock_blocks_view(uuid,uuid)` is owned by `postgres`, SECURITY DEFINER with empty `search_path`; its ACL grants `authenticated` and `service_role`, not `anon` (`anon=false`, `authenticated=true`, `service_role=true`). This is a narrow authenticated RPC exposure; no production grant was changed. See `docs/DATABASE_ACCESS_REVIEW.md`.

- Profile-lock helper live-catalog recheck (9 December 2026, read-only): all eight expected helper callers are still `SECURITY DEFINER`, owned by `postgres`, and their owner can execute `nexo_profile_lock_blocks_view(uuid,uuid)`. The helper remains executable by `authenticated` and `service_role` in production; the planned narrow authenticated revoke is not applied because migration provenance and isolated-test gates remain open. See `docs/DATABASE_ACCESS_REVIEW.md`.

- Latest hosted runner check (9 December 2026): Android Build #2015 / run `48280677554`, triggered by SQL invariant commit `d94dee2cbab026339f4ce98029b468326c621990`, failed before its first workflow step (job `148222097732`; job record `steps=null`, independent step query returned `[]`). No checkout, test, Gradle or APK task ran. Follow-up Python guard commit `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c` postdates that run. This is a hosted runner startup failure, not a source test result.

- Owner-reported Codespaces build success (9 December 2026): after the prior instruction to sync the latest `main` and run `bash ci/build-apk-codespaces.sh`, the owner confirmed the full build succeeded. The repository head immediately before the follow-up guard-hardening work was `cb6e40364aa2c271d492cafc0a5b5d20a000c7ed`; the exact checked-out SHA, APK version/hash, JVM/Deno totals and publication readback were not supplied, so the build is recorded without inventing those values. The successful pipeline includes the migration guards, Deno suite, migration reconciliation guard, Python SQL-structure test, JVM/Gradle build, APK signature checks and update publication. The subsequent source commits `d94dee2cbab026339f4ce98029b468326c621990` and `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c` tighten the exact eight-callers/owner and role-to-privilege regression (`a57d956f250d9100215a494caa5e5f01d2153f68`) and still require a fresh Codespaces run. SQL runtime execution remains gated on an isolated non-production database.

- Migration ledger recheck (9 December 2026, read-only): the connected NEXO project is ACTIVE_HEALTHY on PostgreSQL 17.12; its live ledger still has 112 records through `20261206035038_nexo_messaging_idempotent_text_send_contract_fix`. A fresh comparison against `docs/MIGRATION_RECONCILIATION.csv` confirms 113 tracked migration files, 111 exact version/name mappings (35 exact timestamp+name matches and 76 version drifts), two tracked files with no live ledger row, and one live-only row (`20261202052806 / nexo_call_lifecycle_reliability`); no CSV mapping is stale. Supabase CLI v3 (4 November 2026) defaults `migration list` to the local stack, so the future remote read-only CLI check must use `supabase migration list --remote` after checking the installed CLI version and linked project. This snapshot does not recover migration provenance; no production object, ledger entry or migration source was changed. See `docs/MIGRATION_ORDER_RECONCILIATION.md`.

- Latest hosted build/test attempt (9 December 2026): Android Build #2004 / run `48255442292` and Compose #259 / run `48255442218`, triggered by source commit `70829460745f8fb303795556bc3f2b7f045668ad`, both failed before the first workflow step (`steps=null`; separate step lookup returned empty arrays). No Gradle, JVM, emulator or APK task ran. These are runner-startup failures, not source test failures; the owner-reported successful Codespaces APK build after the earlier keyboard-import correction does not prove this newer source tree. See `docs/ACTIONS_RUNNER_DIAGNOSTICS.md`.

- Chat outgoing-text accessibility follow-up (9 December 2026): made voice duration, delivery checks, reply context, deleted/shared-post metadata, edited state and message timestamps fully opaque white on outgoing bubbles; the smaller type/weight continues to provide hierarchy. Only decorative translucent reply/share-card surfaces retain alpha. Added the semantic `NexoColors.ChatOutgoingText` token and extended the existing contrast regression to test it against every outgoing theme. These source changes postdate the owner's reported successful Codespaces build. Latest Build #2012 / run `48262030726` and Compose #267 / run `48262030674` failed before the first workflow step (`steps=null`; independent step lookups were empty); no Gradle or emulator task ran.

- Owner-reported Codespaces APK build success (9 December 2026): the owner confirmed a successful build before the shared-color contrast correction below. No exact built SHA, APK version or test totals were supplied; the new contrast/color commits `e2a1d7b944ea1d6f1fad3aa4f5b2b6bbd242a8ea`, `61004ce320d845863da8848b9aea15f689566672`, `e1c0738eb5b10b9cd49929abc8ad2a8a9e8c229b`, `60ad7bb6a552c863538bca7e77de2b7ff0df809e` and `1a42aa65aac3b00391c2d5ede4e9cc97736b3faf` postdate that confirmation and require a fresh build/JVM run.

- Owner-reported Codespaces APK build success (9 December 2026): the owner confirmed that the APK build completed after the `KeyboardOptions`/`KeyboardActions` import correction (`f97af7323631461a88fc2c9725216fa2d82c51db`). The exact built commit, app version, JVM/Deno totals, ABI/signature summary and publication output were not supplied, so none are inferred. The latest `main` head inspected before the subsequent typography work was `cbe9b5289a5e54e7d0e59f642afadb329ed2f0db`; later shared-UI source changes (tracked in `EXECUTION_LOG.md`, including the outlined-field audit/migrations, expanded empty-state API and Home feed migration) and Compose regression commits `114b74d0f76f3d8d8ef3b2070163e06d12c763e8`, `852d64490db4a144940ef78e5a0ac0702de0af0a`, `668a3ebf6bcc4a56fa84ff9d2ac3d0b1478a27a4`, `78b47a5a8eb019620bbcae5ca8a69a47a75f5cc2`, `b074ec190fde425b8741fe2032eab907c2e45fd7` and `f7f7ed94115eb75689664839e0f2ff53f875398a` and `494cd0b58028ae85a6b0be54f7bff0a4834301b6` postdate that build and still need a fresh current-main build. Compose emulator, non-production backend integration, migration provenance, two-device/video/push and Crashlytics dashboard gates remain open.


- Codespaces compiler failure diagnosis and import correction (9 December 2026): the owner's current-main run passed the migration filename guard and all 24 pure Deno security tests, then Android compilation failed in `NexoDesignSystem.kt` because `KeyboardOptions` and `KeyboardActions` had been imported from the nonexistent `androidx.compose.ui.text.input` package. Project-local usage in Auth, MFA and Discover confirms both types belong to `androidx.compose.foundation.text`. Corrected both imports only; wrapper defaults and field behavior are unchanged. Fix commit: `f97af7323631461a88fc2c9725216fa2d82c51db`. The targeted JVM command and Android-test Kotlin compilation also stopped at the same production-source compile error; neither test suite ran. The full APK script stopped before JVM tests/APK assembly. Hosted Build #1945 / run `48246898902` and Compose #200 / run `48246898852` again failed before steps (`steps=null`), so no CI compile confirmation exists yet. Re-run the exact Codespaces commands below on the fix commit.

**Single source of truth for product scope, approved UI/UX specification, architecture, seven-milestone roadmap, implementation status and owner-gated engineering continuation.**

- Shared text-field large-font accessibility coverage (9 December 2026): added a Compose regression rendering `NexoOutlinedTextField` at 200% system font scale, with label and supporting text, and verifying that the field remains visible, retains at least a 48dp height and accepts input. Test commit `891f89f6d4153eb3664888623f0984f239ae1ea8`. Compose #199 / run `48245758860` failed before steps (`steps=null`); Android Build #1944 / run `48245758907` was still queued with no runner or test result at inspection.

- Shared dialog TalkBack heading semantics (9 December 2026): `NexoAlertDialog` now wraps supplied titles in a merged semantic heading, allowing TalkBack users to navigate the dialog title as a heading without changing the screen-owned title text or actions. Added an assertion to the shared alert-dialog Compose regression. Source commit `74974550e5afb5cb3928251dba8814fa0a82e444`, test commit `e1729ae8c20eaab896065bad11672a58a116601e`. Build #1943 / run `48245640977` and Compose #198 / run `48245640950` again failed before job steps (`steps=null`); the semantics test is source-only until a working emulator run.

- Shared dialog consistency follow-up (9 December 2026): the specialized `NexoConfirmationDialog` now delegates to `NexoAlertDialog`, so both generic/custom and confirm/cancel flows use the same large NEXO shape default. A source read-back confirms the design-system file has exactly one direct Material `AlertDialog` call: the central wrapper. Source commit `4bcb8b7c85e7c560f95edec9666744967fe83a1d`. Build #1932 / run `48245182770` and Compose #187 / run `48245182751` failed before workflow steps (`steps=null`); no test result is available.

- Shared action-control touch-target hardening (9 December 2026): all common NEXO button wrappers (primary, outlined, custom outlined, text, inline text and icon) now enforce a minimum 48dp height; icon actions also retain 48dp minimum width, and text links already retain both dimensions. Added a Compose regression for all six button types. Source commit `4f7ed4350eab6639d89da5a2c5349f160d881842`, test `8e8688d7c641dcd21d6ebc43ec466b7aec0c597e`. **Verification pending:** Build #1931 / run `48245080538` and Compose #186 / run `48245080568` both failed before workflow steps (`steps=null`); test source is not yet executed.

- Shared dialog component migration (9 December 2026): added `NexoAlertDialog` with the NEXO large-shape default and reusable Material 3 title/body/icon/confirm/dismiss slots. Migrated **19 dialog call sites across 12 screens**: Contact QR (3), Channels (2), Privacy Settings (1), Auth/Saved Accounts (1), Reel Management (1), Content Moderation (1), Comment Moderation (1), Member Relationship List (1), Reel Creator (1), Featured Profile (2), Short Video Dialogs (4), and Profile Albums (1). `NexoConfirmationDialog` also delegates through the shared wrapper. The remaining stale unused Material AlertDialog import was removed from Discover. Read-back confirmed no direct Material AlertDialog imports or calls remain in those screens; the only direct Material invocation is the central wrapper in `NexoDesignSystem.kt`. Compose regression sources cover custom dialog content/actions. **Verification pending:** Build #1932 and newer hosted runs are still failing before steps; no Gradle/Compose test result is available. Source commits for the dialog wrapper/test are `66f499733d82ad3a98f449bba7b268c1bfdef43f` and `592c6babb833ca34572a16e19110d41bab253947`; follow-up migrations include `016f71d5a4c1a2256ff0a27df8508675ce43abb7`, `2369f3c8920bcc81058d2b257e34d7737f7f263a`, `29ebfee6c4d68aeded30341473d317abadb9ca61`, `34555be62c6953ea326a78032372fafba0e9be95`, `eab51f4f112365ba45f26ab5a48190b7b380c69f`, `c20a0b3d5703b11f9b35229209517c0e88b36036`, `00f507c4595f22f537ebb0983a5929d2dd1ab474`, `c991f3cc481460204ecc724b31c9a97468175f12`, and `4fc98a89c04383ac1ea903f2ea1496cd60804a72`.

- Shared form-field design-system migration (9 December 2026): added `NexoOutlinedTextField` to centralize the NEXO theme shape and shared Material input behavior, with optional error state, password transformation, keyboard options/actions, helper text, labels/placeholders, leading icons and multiline bounds. Migrated 31 fields across 12 screens: Auth, MFA, Channels, Contact QR, Discover, member relationship search, Reels creator/management/comments, profile albums and content/comment moderation. Existing input filters, lengths, action handlers and explicit field shapes are retained. Added one Compose input regression. Source component/extension commits: `65c3d46b7f84163b9c7b64a578c151d35e9dc36a`, `0bfd0405f3432568df58b08b656ae41aa2adceb9`; UI test `67486813d334b41e4124294039b44846f0e014e5`; screen migrations `6bc9efa7319641e591164db2c7cdd21e2329176a`, `e22967814bcc73981f3418bede781594bd0b16bd`, `f625063e49923be4036898891c25fe82e1478550`, `e187342b96b40fd84b327ebaceec7565cf5b05fe`, `3c3bbc065cf7717153b740d4d4ad23ee9ddae310`, `0dbe3f30597e6a9ccdfd1ef76b3e5772d8d4ed12`, `2bddae16a6da47e529f3e1367fae82b2771c533e`, `fa79831b288cf9dd07f01d8cd05345f310c0bb32`, `f9f091b7854a828b4c5e2525652b777998d775a0`, `e26bd37ebeafc4f77ecfa7bb9088d7d3ca359656`, `e2ec07e6fd661e7ecbf222c3b97034d4875144e7`, `d288333078b0b18fd655f2c09ca2526c0ea80151`. **Verification pending:** the new component/test and migrated screens have not yet run through the Codespaces build or Compose test. Build #1923 / run `48244702247` and Compose #178 / run `48244702393` failed before their first workflow steps (`steps=null`), so they provide no code test result. No backend/schema/production changes.

- Owner-reported Codespaces build success (9 December 2026): after the presence retry JUnit-discovery correction was pulled, the owner confirmed that the APK build completed successfully. The confirmation did not include the exact source SHA, app version, Deno/JVM test totals, or artifact/signature summary, so those values are intentionally not inferred. This is separate from emulator Compose, dedicated non-production SQL/social integration, migration-provenance, two-device/video/push, and Crashlytics-dashboard acceptance, which remain open. A subsequent test-only commit `a21525cd896516ed8805cde145d8631f3e98b8bd` added two more retry-helper JVM cases after the reported build and still needs a fresh build/test run.

- Presence retry JVM test-discovery fix (9 December 2026): the Codespaces run at source `e9fd8a84e81f99fe4ed331e34c82eaba57e232a2` passed Kotlin compilation but reported `NexoPresenceConnectionRetryTestKt > initializationError` (244 tests completed, one failed). Root cause confirmed by source inspection: the third `@Test` method had been appended after the test class closing brace, creating a top-level test function on the Kotlin file facade. Moved that method into `NexoPresenceConnectionRetryTest`; all three test methods now reside inside the JUnit test class. No production source changes were needed for this test-discovery defect. Fix commit: `44e718ee8d93da30a2472c0e12e32c7a0b6dfd73`. Fresh Build #1907 (run `48242608797`) and Compose run #162 (run `48242608858`) were triggered for this commit but both again failed before the first job step (`steps=null`, no logs); they do not verify or reject the corrected test source. Re-run the targeted JVM test and full Codespaces build after pulling this commit.

- Initial foreground-presence connection retry (9 December 2026): `PresenceRepository.startTracking` previously made one initial Realtime subscribe attempt and returned an error on failure; MainActivity does not retry that initial publisher start until its lifecycle effect runs again. Added a shared cancellable retry helper using bounded 1/2/4/8/16-second delays, retained the existing private topic and `userId`/`onlineAt` payload, and recorded only attempt/delay/exception-class metadata. The existing post-JOIN reconnect monitor, foreground-only tracking rule, last-active behavior, privacy audience and backend contracts are unchanged. Added JVM coverage for capped retry progression and immediate cancellation. Source/helper/test commits: `b854e5500f4fe11bb25023df201bd7a81aa70aa8`, `352c644893971532549f6320c0db99ca6b4c6baa`, `df9f60b4f64a79e502c99b141ab7a4491980fbc5`, `ba319d293a22f14098da72cec047c8b4c8b8eb27`, `e639ef44ade82f7d0e0d1e0b1a8079e0346c995d`. **Verification pending:** current-main Gradle/JVM/Compose execution and two-account foreground/offline/recovery acceptance have not run. GitHub Android Build #1904 / run `48240316035` and Compose run #159 / run `48240315747` both failed before job steps (`steps=null`); one failed-job retry of each also failed before steps. Follow-up commits then triggered Build #1905 / Compose #160 and Build #1906 / Compose #161; Build #1905, Build #1906 and Compose #161 likewise failed before steps, while Compose #160 was cancelled before steps. No Gradle/test output was produced.

- Incoming-call invitation Realtime recovery (9 December 2026): the direct/group Chat call-invite channel now retries after an initial subscribe error or a loss after successful subscription, using the shared restart predicate and bounded backoff. The independent 5-second authenticated invitation refresh now remains alive for the entire Chat effect, including while Realtime is unavailable; the app reconciles outstanding invitations immediately after a replacement channel joins. No call session, participant, notification or provider contract changed. Source commit: `722c00f2528b42eb8c1cb0500562dd495652281a`. **Verification pending:** current-main build/JVM/Compose and two-device call-invite network recovery acceptance remain unrun; GitHub Build #1901 failed before runner steps (`steps=null`).
- Supabase migration-ledger recheck (9 December 2026, read-only): the connected NEXO project is ACTIVE_HEALTHY on PostgreSQL 17.12. Live migration listing returned 112 rows through `20261206035038_nexo_messaging_idempotent_text_send_contract_fix`. Current `supabase/migrations` contains 113 SQL files; `docs/MIGRATION_RECONCILIATION.csv` contains all 113 source rows and exactly all 112 live ledger pairs (no missing or stale CSV ledger rows). 111 tracked files map to live records; 35 have exact version/name matches and 76 are mapped with version/name drift. Two tracked migrations remain absent from the live ledger (`20261201120000_posts_foundation.sql`, `20261207090000_nexo_friend_request_group_invitation_push.sql`); one live-only row remains (`20261202052806_nexo_call_lifecycle_reliability`). The source/history provenance gate remains open; no migration, schema, grant, cron, RPC or production data was changed.
- Call UI setup cleanup hardening (9 December 2026): the Android default-network callback is now released if RealtimeKit UI/configuration construction fails, as well as on the existing normal finish path. Cleanup uses an atomic one-shot gate, so a subsequent finish callback cannot unregister the same callback twice. No call-session contract, media setting, permission or backend state changed. Source commit: `79b1b476a40f3b30eceec1e2eb5be58b0cebb8ae`. **Verification pending:** current-main Android build/JVM tests and call failure/finish acceptance have not run.
- Presence publisher and observer reconnect (9 December 2026): private presence observers now recreate their channel after a post-subscription loss, temporarily emit offline to avoid a stale online indicator, and receive the latest presence state after rejoining. The foreground publisher now watches its channel, removes a lost channel, resubscribes with the existing private topic and re-tracks only the existing `userId`/`onlineAt` payload using bounded exponential retry. The established foreground-only lifecycle remains: MainActivity stops tracking when backgrounded or signed out. No privacy audience, RPC, migration, table, grant or Storage policy changed. Source commits: observer `060f5876786ad8e1df6778407e4f5a0f91a008cb`; publisher `8d982851f965ba5a02f8b1e883774fe2f0ce1316` and stop/last-active preservation `e09328bbbb8e44d2a4669e87e0507d3773dce247`. **Verification pending:** current-main Android build/JVM/Compose execution and two-account online/offline network-recovery acceptance have not run.
- Messages inbox Realtime reconnect hardening (9 December 2026): the inbox subscription now detects post-JOIN channel loss, removes the stale channel/collectors and retries with the same bounded 1/2/4/8/16-second backoff used by Chat. When a replacement subscription succeeds, it reloads the authenticated inbox snapshot so message and membership changes missed during the outage are recovered. The effect is scoped to the remembered account ID; the existing RPCs, request filtering, pagination and archive behavior remain unchanged. It reuses the pure restart predicate and adds no new test-only backend or database contract. Source commit: `94f7d8d34a263da161856ce9cdcef2b64960b206`. **Verification pending:** Android build/JVM/Compose execution and the two-account offline/restore inbox test remain outstanding; the latest GitHub Actions jobs failed before runner steps (`steps=null`).
- Conversation message/receipt Realtime reconnect hardening (9 December 2026): ChatScreen now detects a drop after the channel has successfully subscribed, completes a disconnect signal, cleans up the old channel and collectors, and retries through the existing bounded backoff loop. After a replacement subscription succeeds, it refreshes the server-backed conversation and receipt state so changes during the gap are recovered. The existing same-channel rejoin reconciliation remains in place. Added a pure restart predicate and JVM coverage for initial connection, established-channel loss and healthy subscription. No Supabase schema, RPC, grant, RLS, Storage, push or production data changed. Source commits: ChatScreen reconnect `8cefe5b377d367e2a02066ac20a6a18aa350eb49` and restart-predicate wiring `7f7d6008dc6c9a5f448ebdf755311a35b82a42f3`; helper `f085d2855376f1bbf4f852390b8a56d65bc9036d`; JVM test `0ddd14dac30decb550f624804dddcaab2a96f4880`. **Verification pending:** the associated GitHub Build #1895 and Compose run #150 failed before any job steps were created (`steps=null`); no compiler or test result is available. Current-main Codespaces build, JVM/Compose execution and two-device network recovery acceptance remain required.
- Profile timeline, Photos/Videos gallery and Reels pagination hardening (9 December 2026): all three profile/media surfaces now advance their offset by the raw rows returned by the server, not by the number of unique cards remaining after filtering. Shared keyed de-duplication preserves first-seen order for post IDs, media attachment IDs and Reel video attachment IDs. Failed page requests do not advance the cursor; refreshes use offset zero; overflow-safe offset arithmetic is shared. Added seven JVM cases covering overlapping/duplicate posts, media attachments and Reel IDs, server-row advancement, empty pages and integer overflow; added a Compose timeline regression that verifies the overlapping second page advances the following request to offset 40, plus a profile-media gallery regression that checks overlapping attachments advance offsets 0 → 2 → 4 and retain Load more until an empty server page. Existing profile-media retry coverage continues to assert retry of the same offset. No RPC, migration, table, RLS, Storage rule or audience behavior changed. Source commits: timeline integration cd1e351590838495615345726ff7125ae8340002, b6931ce97309b8da203ffee67fbc8f1b60771796; shared paging helper 2f14037ee8b21d0e8f38ed1a94662f2629b9424e, 3a858edd3d83109c1b76daf7bff3a7e423b48094; profile gallery 57232b3346552506aa0694c8c797dc73f2d3214d; Reels 817b112ebac6080f6d2bc488cda7c7ad3ac1b1fc; JVM tests 82cad9fdad8831112118c161414a232f293a7f28, 6ed16a4dc0d14da318a06fc7342ce455ea8c2dc1; Compose tests aafcb3600ccb8be07e9c09245b3ad8ee5d378996, ae5e404477e3ce7f9f8164128ec2e61706a0fc45. Verification pending: the owner's successful build predates all commits in this entry; rebuild and execute JVM/Compose tests against the current main head.
- Discover People + Public Channels (8 December 2026): expanded Discover's category switch to search NEXO members and authenticated public broadcast channels. Channel results use the existing `nexo_channels_discover` RPC with server-side active-account, public-channel and blocked-publisher filtering; added limit/offset pagination, overlap de-duplication, follow action and direct routing into the existing channel conversation. Added three JVM pagination tests and three Compose cases for follow/open, query-bound paging and keeping contact QR/friend requests within the People category. The category selector now sits above those People-only sections. No new RPC, migration, table, Storage policy or privacy rule was introduced. Source commits: ChannelRepository pagination `318b4349721daec5488c7ecc7aab1cf865590671`; dedupe helper `a86fb7eeda14cb358157622db222be8cc67c43dd`; JVM tests `eb25716712560d0ea1d900495ecf41178dfe19cd`, `e81c021820acb0bf37990534da11ae0cb0baea69`; Discover UI `56102fdc0b8b73f41feb92b742cabcd6f8ce8efd`; Messages routing `eddde395d432d7a8dd710ec0cf76372a5de92297`; Compose tests `af9641e840e99743c4b9950d5f8824f53c18febc`, `32157efb833942d89eb85d6b762c5fe4505d437d`, `23734f197db00f74ba18d3534060ec9b70e09574`, People-only sections `9b0a7a05296d7ef417ddf0c9c32098db6e5c1dd0`, category Compose test `5e90d628625a378589c24b4f8b1ebb8feb32d4a2`, test fixture fix `2b6675cf97ad09b675b4095c375479b42b3632cb`, category copy `87d423de49e269a731b5c321c1f6441f301b054e`, selector reposition `e7bc968117a39d2de69f1a4b1b3e07eb113b9f49`, with pagination guard `d82a1e8f18e74fd96d26b8dac41bb9c1c986b441` and compatibility-label fix `6531c6a6f19973df140d5be2789fa11fbb4c2060`. **Verification pending:** no Gradle/JVM/Compose run or device acceptance has run for this current source. Unified search remains incomplete for posts, groups, Pages, Reels, Events, listings and hashtags.
- Home Feed Crashlytics coverage (8 December 2026): feed cursor-load failures and post-publish/upload failures now create privacy-safe non-fatal reports when an actual exception is available. Diagnostic detail is allowlisted to feed scope/refresh state or bounded media count/background selection; the shared bridge strips exception messages before upload. Added two JVM tests for bounded diagnostic metadata. Source commits: `d10523647c62bc5ac5f5eb234102da340c96f1f8`, `a60cbe7f109fffc91e343d5b6aa73465781eb9a9`, `f78bd8051d106bbf80a4c6d8370eff4ed2202c7f`, `9c02b628526c99087d6d384a9f125d803cb6fa9c`, `12e87813fc3dad33967a3fb89966f8769ea4336c`, `227fc6983cbf766dce39f1342cc212ace1f3d87d`. Build/JVM verification remains pending.
- Avatar label normalization (8 December 2026): explicit non-empty `contentDescription` values are now trimmed before use, while still taking precedence over the member display name. Added a Compose regression for custom-label priority and whitespace normalization. Commits: `6adcfff94cc2108e97df8fd023deffd24c422a6f`, `c531aeea1058068be667d60f401ec3dd3b1829a1`. Build/Compose verification remains pending.
- Avatar accessible-label hardening (8 December 2026): `NexoAvatar` now trims a supplied accessibility label, falls back to the trimmed display name, and uses the non-empty generic label `NEXO member` when both are blank. This applies consistently to the image, initials, loading/error placeholders and fallback icon. Added Compose coverage for fallback-icon naming and blank display names. Source/test commits: `8aaac08c87cad1969a90d4772a3ce9950985132b`, `837bbb704e02339f20eb213a746badd6a080d187`. **Verification pending:** source/test read-back only; Android compilation and device TalkBack execution remain outstanding.
- Avatar fallback accessibility (8 December 2026): NexoAvatar now announces the supplied member display name when rendering initials or a fallback icon, including image loading/error placeholders; visible initials remain unchanged. Extended the shared design-system Compose test to assert the display-name announcement when no private photo is available. Source/test commits: `3d6b19fa3c84b36bdaa27c913144eb302e32b6dd`, `66373b933e0a12f617a102b16b03b45260fbd606`, formatting-only follow-up `ca64ab2e065fcdfe07356127bee7b8e90662a7cd`. **Verification pending:** no Android compile, Compose execution or device TalkBack pass has run for this change.
- Discover pagination reliability (8 December 2026): result pages remain bound to the query that created them; editing the field now prompts a fresh search and hides the old result set's Load more action. Server offsets advance by fetched row count, while overlapping pages are de-duplicated by user ID to protect stable Compose list keys. Added three JVM de-duplication tests and two Compose pagination/query-reset tests. Source commits: `00333b77bc08aa136edbd007a1ad30664bee7ccc`, `aa9affb25a6f4f5e51df56dcd01b6a0c1187d2b3`, `aa26e682ffee2a295a81822cab47f75ea26b8c04`, `c1fa670aebcd38f99ed595fadc514c407894535f`, `a6188b3e6f0e25713debd9dc41cbf21c2edf28dc`, `0506600391f9e05d07faf33d1dcfb2867f32c637`, `a1c1e95e30363a20c131d85a090e7f524a29e06a`. **Verification pending:** source and test files were read back from current `main`; Gradle/JVM/Compose execution and APK/device acceptance have not yet run for this batch. No Supabase schema, RPC, migration, privacy policy or production data changed.

- Additional transient error accessibility (8 December 2026): Friends list errors, message-request block outcomes and Story view-tracking failures now use the shared polite live-region component. Added screen-level Compose semantics assertions while preserving each surface's previous visual contrast and success state.

- Story interaction error accessibility (8 December 2026): replaced non-announced red interaction text with `NexoInlineError` and added injectable wrappers (production-defaulted) for Story reaction/reply operations; Compose now tests reaction failure announcement followed by a successful retry.

- Story viewer navigation accessibility (8 December 2026): added a spoken `Story X of Y` position and corrected the final forward action's label to `Close story viewer`, matching its dismiss behavior. Extracted `NexoStoryViewerNavigation` and added one Compose regression for Next versus final Close. Device TalkBack verification remains pending.

- Extracted the other-member Friends/Followers/Following dialog into `NexoMemberRelationshipListDialog` and added two Compose tests for city/hometown matching and retaining Load more when the first loaded page has no match. The dialog continues to use the existing privacy-filtered RPC result/pagination callbacks; no additional backend access was added.

- Inbox search pagination (8 December 2026): kept the existing local conversation filter while fixing the page boundary. Search now identifies itself as applying to loaded conversations, retains Load more during queries and offers a Load more action from a no-match state when more server pages exist. Three JVM and two Compose test methods added; execution pending.

- Member-profile relationship list search (8 December 2026): reused `filterNexoFriends` in the privacy-filtered Friends/Followers/Following dialog. Search resets when the user switches list type, leaves existing pagination/retry intact, and distinguishes no loaded matches from a genuinely empty list.

- My Friends local search (8 December 2026): added in-memory filtering across the member's already-loaded paginated friend rows and clear empty-state messaging; no new RPC, table, search index or extra account visibility. Added four JVM and three Compose test sources. Your earlier successful build/install confirmation is recorded separately; this latest feature batch still needs its own build.

- Read-state accessibility (8 December 2026): notification rows now announce “Unread notification” or “Read notification”; Messages inbox rows announce the exact unread-message count or “No unread messages”. Added Compose semantic assertions for both screens. Visual styling and nested row actions are unchanged.

- Discover keyboard search submission (8 December 2026): configured the member-search TextField with `ImeAction.Search`; its keyboard callback invokes the same existing paginated search handler as the Search Members button and dismisses the software keyboard. Added Compose source test verifying the query reaches the loader and the result state appears. Full multi-entity global search remains incomplete.

- Groups search improvement (8 December 2026): added local, membership-scoped search over loaded joined groups by title and description. Search is available in both adaptive wide and compact group list panes, leaves invitations unchanged, shows filtered counts in the wide pane and reports a distinct no-match state. Added two Compose test cases. Global search across people/posts/groups/Pages/Marketplace/hashtags remains incomplete.

- Search entry-point UX (8 December 2026): the top-bar Search action now opens Discover and focuses the member-search field through a one-shot FocusRequester handoff. Reuses `nexo_discover_members`, preserving existing server privacy filters, result paging and retry behavior; a Compose regression test asserts focus handoff. This does not claim cross-entity post/group/Page/Marketplace/hashtag search.

- Shared icon-action migration (8 December 2026): migrated standard toolbar, refresh, notification, delete/leave, story navigation, media viewer, album, and Chat actions to `NexoIconActionButton`. The component now also supports accessible in-place loading (disabled duplicate taps, loading state description and progress indicator), used by Chat search, attachment upload and send actions. Special sticker/audio/video playback controls remain specialized. Added a Compose assertion for loading semantics.

- Shared component migration continuation (8 December 2026): converted the last two direct Material Card usages in comment/content moderation queues to `NexoSurfaceCard`, explicitly preserving medium shape, surfaceVariant color and 1dp elevation. Together with the Messages/Stories `NexoTextButton` migration, source searches now find raw Card/Button/OutlinedButton/TextButton/HorizontalDivider implementations in the shared `NexoDesignSystem.kt` only. Runtime build and tests remain pending.

- Shared action audit follow-up (8 December 2026): replaced all remaining raw Material `TextButton` usages found in `MessagesScreen.kt` and `StoriesComponents.kt` with `NexoTextButton`, preserving the existing custom content padding, enabled state, callback and semantics. The design-system source remains the only intended home of raw Material `TextButton` primitives. Runtime compile/test verification remains pending.

- Navigation route contract (8 December 2026): centralized the five phone/rail primary routes and six drawer routes (with Profile intentionally shared), then wired both navigation bars and drawer items to those lists. Added JVM tests asserting exact membership, uniqueness and separation of primary vs secondary destinations. Compose/device navigation and Back/deep-link acceptance remain pending.

- Messages drawer badge follow-up (8 December 2026): reused the same authenticated unread total and `99+` formatter on the navigation drawer's Messages item, matching the top-bar indicator. MainActivity commit: `0caf474f4715d74753e9ad6959a8c36e5c102b2a`. No backend changes; runtime UI verification remains pending.

- Navigation state restoration source update (8 December 2026): `MainActivity` now stores the selected root destination with `rememberSaveable`; the root destination enum was extracted to internal `NexoTab` so its values are serializable/saveable. Added `NexoNavigationStateUiTest` using official Compose `StateRestorationTester` to verify Messages survives a saved-state restore, plus stable label assertions. Runtime execution and Activity/device lifecycle checks remain pending.

- Messages navigation unread badge (8 December 2026): added the top-bar badge from the authenticated `MessagingRepository.loadUnreadCounts()` RPC, with realtime message/member refreshes and a 45-second recovery poll; signed-out state clears the count. The shared accessible `NexoIconActionButton` now supports an optional badge and exposes the exact unread count to accessibility services. Added JVM formatting cases and a Compose UI assertion. Source/test commits: `a72ca13b54c471d19023c3c6271fe4e9f6eb11a0`, `53f68d1542f38605f71b16a94dfc6156d95eb09b`, `ec0b3cdc8ac4fa907cb6f6703542c94b2fc15895`, `4ef78c09a5a4ddba86c07e2f1544688f1c29727f`, `c7cabed3471ff2dbc8c29ff404c9f3e62d67a75a`, `202d0a910100688337bd60d9dca784e028b4a98f`. No migration or production backend change. Build/JVM/Compose execution remains pending; do not treat source presence as test acceptance.

- Android repository: djashiq94/NEXO-Android
- Default branch: main
- Package: com.nexo.community
- Phase approval status: [x] Phase 1 product comparison approved; [x] Phase 2 UI/UX analysis approved; [x] Phase 3 development roadmap approved; [x] Phase 4 README consolidation committed; [x] Phase 5 guided development approved and started — Milestone 0 platform stabilization in progress; Milestone 1 remains gated on M0 acceptance; owner has authorized automatic continuation once M0 acceptance is complete.
- Product direction: Facebook-inspired community/social experience + Messenger-inspired communications, implemented as NEXO (not a copy of Meta branding or proprietary assets).
- Owner's execution instruction: follow the approved phases and seven milestones, preserve existing functionality and report evidence honestly. On 8 December 2026, the owner explicitly directed continued development after repeated emulator/runner delays. Continue source implementation of planned app work in parallel with environmental M0 verification blockers; do not mark M0 or any milestone accepted until its actual build, automated, backend and device gates pass. Keep migration/production changes behind the existing safety gates.
- Latest Android source/test changes: bounded video-poster fallback and cancellation-safe scaled-frame extraction are in `0985d0524b470fd852df31ec44e4b5a786505e6d` and `c6f803eb74d36cbd71c2663cf5ae552c8c126fc6`; fallback eligibility tests are in `2416eeb524bccec82d01ac788e82b28d7da76494`. Video diagnostic lifecycle phases are fixed and covered by `acfd93a2eb8ad3e23cf922af57693ef1f7f1dd29` and `ef2b8a20d9713852ea47f2f5c0ae1dc2e3f438b9`. Earlier UI/source baselines include `1d78a13b719b3d9f0380781a5fb4f348bd81bf65`, deterministic keyboard focus traversal `36af70bd6350aa25ad7772dd430555817f00e5dd`, and video diagnostic privacy allowlists `a2a756dd7ae88ff774de12a23a74f7c7ccf08e78`.
- Expanded Android warning cleanup (8 December 2026): also migrated Home feed Send actions and Legal, Profile Albums, and Other User Profile back buttons to AutoMirrored icons; removed the ineffective Media3 `@OptIn(UnstableApi::class)` annotation from the Reel export helper; and removed three redundant `Unit` expressions from Reel lifecycle JVM test lambdas. A fresh read-back across 12 Android source/test files found no remaining old Send/ArrowBack/ArrowForward/VolumeOff/VolumeUp calls, no Media3 `UnstableApi` opt-in wrappers, and no redundant `Unit` lambdas. These commits postdate the successful APK run and remain unbuilt.
- JVM test-count reporting (8 December 2026): `ci/build-apk-codespaces.sh` now parses Gradle JUnit XML immediately after `:app:testDebugUnitTest`, prints total tests/suites plus skipped/failure/error counts, and fails if reports are missing, empty, malformed or contain failures/errors. The aggregation logic passed a synthetic two-report fixture (5 tests, 1 skipped, 0 failures/errors); this does not substitute for the next real Gradle report.
- Deno test execution fallback for Codespaces (8 December 2026): added `ci/test-deno-codespaces.sh`, pinning the official Deno 2.9.8 Linux binary by the SHA-256 published with the immutable GitHub release, and running 24 pure security/contract tests across four local-only test files (call-session MFA/session guards, data-only push privacy, registration IP parser, and destructive-integration target guard). The Codespaces APK builder invokes this before Gradle; GitHub Actions is pinned to the same Deno release. These tests do not access Supabase or mutate a database. The runner and Codespaces integration are source-wired; the exact helper script passed a local `bash -n` syntax check, the exact runner script passed a local `bash -n` syntax check. A supplemental Node.js 22.16.0 harness using local source-equivalent copies of all four pure test suites passed 24/24 test cases; this is not an official Deno run. The pinned Deno 2.9.8 runtime has not yet executed the suite, so the current-main Codespaces run remains required.
- Android API warning cleanup (8 December 2026): migrated Chat send, Stories navigation and Reels mute icons to AutoMirrored vectors; updated the image-viewer transform callback to the current centroid-aware Compose overload while preserving the existing zoom/pan reducer; removed the ineffective Media3 `@OptIn` annotation; and derived speakerphone diagnostics from `communicationDevice` on Android 12+ with the deprecated API retained only as a suppressed Android 8–11 fallback. Static read-back checks passed. These source commits are newer than the successful `15c60783…` Codespaces APK, so rebuild before installing/publishing this source snapshot.
- Codespaces emulator port-forwarding clarification (8 December 2026): a browser 502 at the forwarded `5554` URL is not a device health check; 5554 is the Android Emulator console (5555 is its ADB transport; ADB server is 5037), not an HTTP service. `.devcontainer/devcontainer.json` now uses `onAutoForward: ignore` for 5037 and ports 5554–5585. Existing forwarded entries must be stopped manually in the Ports panel; verify boot from the terminal with `adb devices -l` and `adb -s emulator-5554 shell getprop sys.boot_completed`. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
- Latest helper hardening commit: `aa6cb7574cd061010eb5cd1167b103d0585cca45` makes the X11-XCB library-cache check compatible with the strict shell `pipefail` mode. This is a tooling-only refinement; it does not count as an emulator boot or instrumentation test pass.
- Earlier Compose emulator troubleshooting revisions (8 December 2026): the helper tested Emulator 37.3.10 and pinned 37.2.13 with both automatic acceleration and explicit TCG. The latest evidence is conclusive for this Codespace: no `/dev/kvm`; Emulator 37.2.13 TCG segfaulted with exit 139 before Android boot. The current local helper now requires KVM and exits early otherwise. The dedicated KVM-backed Actions workflow is the intended route, but both initial and retried jobs failed before runner assignment (`runner_id=0`, no steps). No Compose test is yet verified. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
- Latest Compose test execution update (8 December 2026): the owner confirmed Emulator 37.2.13 starts in TCG mode on this Codespace but segfaults with exit status 139 before Android boot, despite SwiftShader and X11/XCB libraries loading. A local emulator is therefore not supported on this no-KVM Codespaces host. The local helper now exits early with a diagnostic rather than repeating the crash. Added a focused KVM-required GitHub Actions workflow for Compose instrumentation; it enables and verifies `/dev/kvm` before launching the x86_64 AVD. The test gate remains open until that workflow actually executes the tests. Helper change: `d0da57acea6eeade0b4708682606bb431de525e6`. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
- Dedicated Compose Actions workflow result (8 December 2026): run `48012158880` (`.github/workflows/compose-ui-tests.yml`) was triggered on `main`. Both attempt 1 (job `147292436674`) and retry attempt 2 (job `147292846058`) failed before any step, with `runner_id=0`, empty runner name, `steps=[]`, and no logs. This is GitHub runner provisioning/account policy territory; it is not evidence of a YAML step, KVM check, Gradle, or Android emulator failure. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
- Latest Compose emulator attempt (8 December 2026): after switching to SwiftShader, the new log confirmed GLES and Vulkan both selected SwiftShader but reported missing dynamically loaded `libX11-xcb.so.1` and the emulator segfaulted. The helper now checks `ldconfig -p` and installs Debian `libx11-xcb1` when that library is absent; it retains the earlier `libx11-6` check. This host-dependency change is committed but not boot-tested. No Compose instrumentation test has run yet; keep Milestone 0 open. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
 the standard emulator launcher passed its original `libX11.so.6` dependency after installing `libx11-6`, but Android Emulator 37.3.10 then segfaulted during EGL/GLES initialization because `-gpu software` selected ANGLE/`swangle` and attempted to load missing `libXext.so.6`. The opt-in helper now selects `-gpu swiftshader` and `ANDROID_EMU_VK_ICD=swiftshader` to avoid that ANGLE path. This latest renderer change still needs a real Codespaces AVD boot and instrumentation run; no Compose test has run yet. See [Codespaces build notes](docs/CODESPACES_BUILD.md).
- Latest GitHub-hosted Actions runner check: Build #1713 / run `47980094664` still failed before workflow steps (job `147187022475`, `steps=[]`); it ran no Deno, SQL, Android or APK task. This does not block the separate Codespaces build path. On 8 December 2026, the owner successfully ran the full Codespaces builder on current `main` commit `15c60783f433851d477ef91d5629368d34be89f8`; JVM unit tests, universal/ABI APK assembly, four-ABI publication and update-manifest readback all completed successfully. Details are in [CODESPACES_BUILD.md](docs/CODESPACES_BUILD.md) and [ACTIONS_RUNNER_DIAGNOSTICS.md](docs/ACTIONS_RUNNER_DIAGNOSTICS.md).
- Latest owner-reported Codespaces verification (8 December 2026): `bash ci/build-apk-codespaces.sh` succeeded on current `main` commit `15c60783f433851d477ef91d5629368d34be89f8`. Version `0.2.3+cs.15c60783`, version code `2026120800`. The migration filename fixture and full 113-file repository checks passed; `:app:testDebugUnitTest` and `:app:assembleDebug` both reported BUILD SUCCESSFUL. Universal debug APK was produced at `artifacts/nexo-universal-debug.apk` (61 MB). arm64-v8a, armeabi-v7a, x86 and x86_64 APKs were uploaded, and `nexo-app-updates/latest.json` was published and read back successfully. The output contains no test-count summary; emulator/Compose instrumentation, Deno/SQL suites and physical-device acceptance remain separate gates. Non-fatal deprecation/Media3 annotation warnings remain.
- Latest architecture/audit documentation commit: c16d9c9dcdf2befc7168f43c0f96d77f6f518b6e
- Migration provenance follow-up: GitHub history confirms the tracked posts foundation file was introduced in `a5b0127273f1788e76589a774f78f5454b913650`, but its live ledger row remains missing; the exact expected call-lifecycle migration path has no GitHub commit history, so its original SQL cannot be recovered from the current repository path. Obtain a trusted deployment backup/CLI artifact or prove the complete historical footprint before baselining. The legacy post-feed method remains in source without a current UI caller, but the authenticated RPC exposure and older-APK compatibility risk remain open; see [legacy feed remediation](docs/LEGACY_POST_FEED_RPC_REMEDIATION.md).
- Latest feature schema audit/documentation commit: `f0c8b3ced9b72d3d0a380a7ec623fbe219f6fa1f` (read-only refresh found 112 live migration rows versus 113 tracked migration files; 35 exact version/name matches, 76 mapped version-drift entries, two tracked migrations without ledger rows (`posts_foundation` and `nexo_friend_request_group_invitation_push`) and one live-only migration (`nexo_call_lifecycle_reliability`); also confirms no persistent thumbnail metadata contract). No schema or Storage policy changes were deployed.
- Registration-source recovery update (8 December 2026): a prior-session catalog export was found for `nexo_check_registration_availability`; its full 2,777-character definition matches the live catalog exactly after newline normalization. The rate-limit table's columns, primary key, RLS/policies, ACLs and later diagnostic trigger are also captured. This recovers the RPC body, not its original migration file/version/order or all creation side effects; migration application remains blocked. See [Edge Function source audit](docs/EDGE_FUNCTION_SOURCE_AUDIT.md).
- Migration order follow-up (8 December 2026): a name-based comparison of the 111 mapped tracked migrations against the live ledger found 11 adjacent order descents and 203 pairwise relative-order disagreements; the 113 tracked SQL files also contain four duplicate 14-digit filename-prefix groups (108 distinct prefixes). This is sequencing ambiguity, not a uniform timestamp offset. Do not bulk-renumber or replay the directory; see [migration order reconciliation](docs/MIGRATION_ORDER_RECONCILIATION.md). Read-only audit; no production or migration changes.
- Live-only call migration follow-up (8 December 2026): call tables and four surviving lifecycle routine bodies match tracked foundation/later source after comparison, but production still has active cron job `nexo-call-expiry-every-minute` (every minute, calling `nexo_calls_expire_stale_invitations`). No tracked migration declares that scheduler; the tracked expiry migration only defines the function. This is a confirmed unmatched live side effect, so the live-only migration cannot be treated as fully superseded or safely baselined. See [migration order reconciliation](docs/MIGRATION_ORDER_RECONCILIATION.md).
- Call-expiry scheduler evidence (8 December 2026): the live unmatched job nexo-call-expiry-every-minute is actively executing (1,440/1,440 successful cron invocations in the previous 24 hours). Its creator cannot yet be attributed to the live-only migration versus a manual SQL/dashboard action; no tracked migration declares it. It therefore remains an unexplained live side effect, not a reconciled migration. See [migration order reconciliation](docs/MIGRATION_ORDER_RECONCILIATION.md).
- Migration filename regression guard (8 December 2026): `ci/check-migration-filenames.sh` validates the migration naming format and rejects any new timestamp collision while requiring the four existing legacy collision groups to remain unchanged. GitHub Actions and the Codespaces APK builder both invoke the checker and fixture tests before build/test steps. Local `bash -n`, fixture tests, and a 113-file CSV naming audit passed; the workflow runner has not reached the new steps yet. See [migration order reconciliation](docs/MIGRATION_ORDER_RECONCILIATION.md).
- Latest README/documentation update: Phase 4 consolidation followed by the approved Phase 5/Milestone 0 stabilization audit (7 December 2026).
- APK workflow safety update: manual `workflow_dispatch` runs now build/test and prepare APKs without publishing the in-app update manifest by default; the explicit `publish_update` input must be enabled to publish. Existing push-to-`main` publication behavior is unchanged. Workflow commits: `c3783a54587ad8db5c9cbba0bdfb21effc5644bc` and corrective follow-up `615dcb9edd9146fcdd7a67929c4b532b4e0c03c4`. This workflow-only change is excluded from push triggers by `paths-ignore`; no runner execution has yet verified it.
- Build supply-chain hardening: pinned the official Gradle 9.5.0 binary distribution SHA-256 in `gradle-wrapper.properties`, verify the same checksum when Codespaces installs its standalone Gradle distribution, and verify the official Gradle 9.5.0 Wrapper JAR checksum before the Codespaces builder executes it. Checksums were copied from Gradle's official [release checksum reference](https://gradle.org/release-checksums/); Gradle documents wrapper distribution verification in its [build security guide](https://docs.gradle.org/current/userguide/securing_build_tool.html). These checks improve download integrity but are not a substitute for the pending full build.
- Video poster fallback hardening: the shared Media3 thumbnail loader now retries ordinary frame extraction if vendor scaled-frame extraction fails, but only when metadata confirms the source is at most 1,920 px on its longest edge. Unknown/high-resolution sources skip this memory-heavier fallback; playback remains independent. Added two JVM tests for the dimension gate and documented the device acceptance. Source/test commits: `0985d0524b470fd852df31ec44e4b5a786505e6d`, `2416eeb524bccec82d01ac788e82b28d7da76494`; acceptance doc commit `75bf61904df890b814fedeec69541f45e2cadd51`. Builds #1690/#1691 failed before any workflow steps (`steps=null`); no JVM/Gradle/APK task ran.
- Latest runner check: Builds #1690 / run `47805299191`, #1691 / run `47805320340` and #1692 / run `47805500775` were queried through the job endpoint; all failed before the first workflow step (`steps=null`). Build #1692 (job `146582278944`) was triggered by the cancellation-safe video poster fallback and also received no runner/steps. No APK or update manifest was produced by these runs. A checksum-formatting typo in the Codespaces setup script was corrected (`52e5e5469b919dde66b934ba80a9817a3bb4251d`); a local dummy-file checksum check confirms the generated checksum line is accepted by `sha256sum --check`.
- Video diagnostic review: the shared player already emitted safe `player_create`, `player_prepare` and `player_release` diagnostic events, but its phase allowlist normalized all three to `unknown`. Expanded the fixed allowlist and added a regression test for all three lifecycle phases while continuing to omit media hosts, paths, tokens and unrecognized exception types. Source/test commits: `acfd93a2eb8ad3e23cf922af57693ef1f7f1dd29` and `ef2b8a20d9713852ea47f2f5c0ae1dc2e3f438b9`. A standalone Kotlin/JVM harness compiled the exact formatter logic and passed 5/5 assertions; the real Gradle/JUnit suite and physical-device video playback remain unverified.
- Product parity, UI/UX specification and seven-milestone roadmap: Sections 3–5 of this README.
- Phase 5/Milestone 0 status (8 December 2026): latest owner-reported Codespaces build on current `main` commit `6229b47164a87c972698f0f35039a75f82158e6f` passed pinned Deno 2.9.8 pure security tests (24/24), Android JVM tests (207 executed, 0 failures/errors/skips; 32 suites/reports), debug APK assembly, and verified publication of universal plus four ABI variants as `0.2.3+cs.6229b471` (version code `2026120801`). This closes the M0 pure-Deno and current-main JVM/build/APK gates. Compose emulator tests, dedicated non-production SQL/social integration, migration-history reconciliation, two-device/video/push acceptance and Crashlytics dashboard receipt remain open; M1 remains gated. GitHub Actions runner allocation remains unavailable before steps. No live SQL/Edge Function deployment was performed. The connected assistant execution environment has no interactive access to the owner's Codespace or Android emulator. The connected execution environment has Java 21 but no Android SDK or Gradle. Live Supabase read-only audit: 112 migration rows, 65/65 public tables with RLS enabled, no direct `anon` grants, and 19 tables with direct `authenticated` table privileges. The 46 RLS/no-policy tables have no direct `anon`/`authenticated` table privileges. Of 269 public `SECURITY DEFINER` functions, 219 are executable by `authenticated`, none by `anon` or `PUBLIC`, and all have an explicit `search_path`; 13 authenticated-executable functions have no direct `auth.uid()` reference but delegate to reviewed membership/profile/admin authorization helpers. Leaked-password protection is disabled. Performance findings include 44 unindexed foreign keys, 19 auth RLS initplan findings, 32 unused-index findings and one duplicate-index finding. No public-schema views were found; Storage has seven private media buckets and one intentionally public update bucket, with RLS enabled on `storage.objects`, 27 authenticated-only policies and no anon policies. Both destructive live integration suites require a matching non-production project ref, explicit mutation opt-in and exact expected test-user IDs. Six pure Deno guard tests, five push-payload tests and seven registration IP helper Deno tests plus two-account legacy-feed privacy assertions are wired/source-present but remain unexecuted because current Actions jobs fail before their first step. Eight active Edge Functions were reconciled: six match tracked source, the registration-check source has a pending CF-Connecting-IP hardening change, and the deployed push worker is stale versus the tracked data-only payload implementation. The registration rate-limit table/RPC still lack a tracked migration source and have no cleanup job. A separate live RPC review found the legacy `nexo_posts_get_feed` remains authenticated-executable but omits the shared post visibility/block/profile-lock helper; current Home uses the protected cursor RPC, and guarded regression assertions now cover both profile lock and blocking. The assertions are unexecuted, and the live RPC remains unfixed until a forward migration can be safely authored after migration-history reconciliation. See `EXECUTION_LOG.md`, `docs/EDGE_FUNCTION_SOURCE_AUDIT.md` and `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md`; no Edge Function was deployed and no production schema, Storage or Auth configuration was changed. Firebase Crashlytics is wired at source level to Firebase project `nexo-community-e94ab`; the call-launch error path now uses an allowlisted safe diagnostic formatter and a JVM regression test. A local standalone Kotlin harness passed 5/5 test methods with a JUnit assertion shim, but the real Gradle/JUnit task and Android app compilation remain unexecuted because Build #1686 failed before any workflow step. Actual dashboard delivery remains unverified until a current debug APK queues the non-fatal report and a subsequent online launch uploads it.
- Call diagnostics privacy hardening (7 December 2026): raw RealtimeKit `MeetingError` messages and Throwable objects are no longer passed directly to logcat in call-failure paths; allowlisted stage-only details are covered by a new JVM regression case. Source commits: `b52623296872bbc1e5b81a9a44f45d5ea17f5467`, `760b66035dace99643e74405e2fb7c265a8b3028`; test commit: `82b876cfeed5f3a2559ea8735b49a7325bb23005`. Gradle/JUnit execution remains pending. Filtered SDK logcat export also strips complete URLs and redacts credential and identity fields; sanitizer source/test commits: `de9a39f503b9fd79284fa7e7da5c6bbddc0d647b`, `aac6ad78c24a0094312f0ea2a0111eff7fde6713`, `1c22bf64fba2cac47ce14c9a1406dca0287b1e54`. Standalone Kotlin helper checks passed 13/13 assertions across the two new helpers; actual Gradle/JUnit remains pending.
- Shared diagnostics sanitizer follow-up (7 December 2026): `NexoDiagnostics.record` now removes complete HTTP/HTTPS/WebSocket URLs and redacts URL/URI/host/path values plus private Storage object paths and room/participant/profile/post/group/device/conversation/call/user/member identifiers before local persistence and Crashlytics breadcrumbs. Added a JVM regression test; an isolated Kotlin harness compiled the exact sanitizer logic and passed 10/10 assertions. This is not a Gradle/JUnit or Android build result. Source commit `4ab11c5e7236494dfe22fdea7a3d5197795f5b3a`, regex correction `20e0ca8992c07cde8592b4350cf6106e770f37e4`, test `81d7d56dccb12a92d7d26a9f341647ca494a9cd2`, verification doc `f97c5726f2f81d103f9b676da979237a84f6a47b`.
- Posts foundation migration follow-up (7 December 2026): direct Supabase migration listing confirms 112 ledger rows and no `posts_foundation` row. Read-only catalog review confirms its three base tables exist with later extensions, RLS enabled and no direct anon/authenticated table grants. The legacy `nexo_posts_get_feed(integer,integer)` is still authenticated-executable `SECURITY DEFINER` and bypasses the shared visibility helper; the current app Home uses the protected cursor RPC. The CSV now records the full live-object delta and the compatibility-preserving forward-fix gate; no production change was made. Audit/log commit `b38631a265d2fa47f1ce2a67c432ddaed2cc57bd`, reconciliation CSV commit `686344c728ca830c987a2b8a352705eefc98eb96`.
- Live-only call migration follow-up (7 December 2026): the untracked ledger row `20261202052806 / nexo_call_lifecycle_reliability` sits before the tracked historical-join/lifecycle migrations. Read-only review found four key live lifecycle routine bodies match later tracked sources and the cleanup queue objects match the tracked provider-cleanup migration. This is only partial supersession evidence; the original migration's full DDL/backfill footprint is still unknown, so it remains unreconciled. No live changes were made. CSV commit `9abf70775cf8b9a665ae898790d052d795f49d2e`, execution log commit `04b55bbc3c355975f5d6e4f02e530b0fcb82b254`.
- Running engineering record: [EXECUTION_LOG.md](EXECUTION_LOG.md).
- Database function-grant, RLS and advisor review: [docs/DATABASE_ACCESS_REVIEW.md](docs/DATABASE_ACCESS_REVIEW.md).
- Two-account device acceptance: [docs/TWO_ACCOUNT_ACCEPTANCE.md](docs/TWO_ACCOUNT_ACCEPTANCE.md).
- Video preview/playback acceptance: [docs/VIDEO_PLAYBACK_ACCEPTANCE.md](docs/VIDEO_PLAYBACK_ACCEPTANCE.md).
- Crashlytics verification: [docs/CRASHLYTICS_VERIFICATION.md](docs/CRASHLYTICS_VERIFICATION.md).
- Live two-account social/messaging integration test: [supabase/tests/social_messaging_integration_test.ts](supabase/tests/social_messaging_integration_test.ts).
- E2EE architecture/audit: [docs/E2EE_ARCHITECTURE.md](docs/E2EE_ARCHITECTURE.md).
- GitHub Actions runner troubleshooting: [docs/ACTIONS_RUNNER_DIAGNOSTICS.md](docs/ACTIONS_RUNNER_DIAGNOSTICS.md).
- Edge Function source/deployment reconciliation: [docs/EDGE_FUNCTION_SOURCE_AUDIT.md](docs/EDGE_FUNCTION_SOURCE_AUDIT.md).
- Legacy post-feed RPC privacy remediation: [docs/LEGACY_POST_FEED_RPC_REMEDIATION.md](docs/LEGACY_POST_FEED_RPC_REMEDIATION.md).
- Social feature backend requirements: [docs/FEATURE_SCHEMA_GAPS.md](docs/FEATURE_SCHEMA_GAPS.md).
- Latest verified Android build: GitHub Actions Build #771, run 47285720034, conclusion success, 4 December 2026, for source commit b9baeaca8482800b5a2a871ebbf671c07fc45833. APK compilation, ABI packaging and in-app update publication all passed. README-only commits are excluded from the Android workflow by paths-ignore.
- Latest owner-reported installed Codespaces APK: `0.2.3+cs865f505d` (version code `20261205503`), derived from source commit `865f505df4259cc8368784d83b39fe76d23d7f2f`. The owner confirms installation. This proves the artifact was built and installed, but no new GitHub-hosted CI, emulator suite or consolidated two-account acceptance is implied.
- App version produced by Build #771: 0.2.3+771.

---

## Sequential execution protocol

Every new NEXO work chat must begin by reading this README, checking the latest source and execution record, and locating the first unblocked task in the currently approved milestone. Complete work within that approved milestone and report evidence and blockers. Under the owner's 7 December 2026 instruction, proceed automatically into Milestone 1 once Milestone 0 acceptance gates are genuinely complete; do not wait for another approval for that transition. Keep later milestone gates unless separately authorized. Do not skip ahead or silently expand scope.

- Continue through the master phases in order and work in coordinated batches across Android UI, repositories/state, Supabase schema/RPC/RLS/Storage, Realtime and Edge Functions where required.
- Skip tasks explicitly labelled **DEFERRED BY OWNER**; keep them unchecked and continue to the next unblocked deliverable. Do not reopen mobile OTP/recovery without explicit instruction.
- Update this README immediately when deliverables are completed; check only work that has source implementation and backend integration evidence. Keep tests/owner acceptance unchecked until actually performed.
- Build and inspect GitHub Actions at meaningful integration milestones. Never claim device acceptance based on CI.
- Inspect existing code, migrations and current Supabase schema before changing them. Preserve working behavior, privacy and data. Never replace a working module with a mock or placeholder.
- Use connected GitHub and Supabase tools for repository/database work. Use other connected integrations only when they materially support the task.
- Pause before any third-party plugin, library, SDK, provider or external API integration; explain purpose, necessity, alternatives, costs/rights, privacy and maintenance, and obtain explicit owner approval before installation/configuration/use.
- Pause for destructive/irreversible changes, production schema/data migrations, production configuration changes and paid infrastructure changes. Do not treat a previously approved provider integration as permission to add new products or increase spend. Do not pause for routine implementation decisions.
- At the start of a new chat, also retrieve relevant prior NEXO implementation conversations and the latest Master Development Report when available; disclose if historical source material cannot be retrieved rather than inventing details.

## 1. Product vision

NEXO is an all-in-one social community platform for friends, families and interest-based communities. Its experience should feel familiar to people who use Facebook and Messenger: a useful Home feed, expressive profiles, friends and discovery, stories and short videos, groups, a dependable real-time inbox, audio/video communication, notifications, privacy controls and a consistent mobile-first navigation model.

Product principles:

- Familiar interaction patterns, original NEXO identity, colors, iconography and copy.
- Preserve the approved NEXO launcher emblem: text-free blue/green/orange interconnected-people mark on a deep navy/blue background; do not add the NEXO wordmark inside the app icon.
- Real data and authenticated server operations; never use mock feeds, simulated success or decorative controls that do nothing.
- Preserve the existing Firebase Messaging/Crashlytics setup; do not duplicate Firebase configuration. Keep Cloudflare RealtimeKit credentials and provider secrets exclusively in Supabase server-side secrets; never place them in Android, GitHub source or chat. Avoid changes to the established call lifecycle unless a verified issue requires them.
- Privacy and authorization are foundational. A user must never gain access to a post, story, profile detail, group, attachment, conversation or call merely because a screen can display its URL or identifier.
- Preserve existing working functionality and data. Extend existing APIs and migrations rather than replacing core modules.
- Every feature is end-to-end: UI, state, repository, database/API, realtime behavior where applicable, storage permissions, error handling and acceptance evidence.
- Mobile Android is the first delivery target. Adaptive tablet/foldable layouts and desktop-style Messenger surfaces are future responsive work, not a claim that a desktop client exists.
- Free-tier-friendly infrastructure is preferred. Do not introduce paid third-party services or change infrastructure spend without the owner's explicit approval.

## 2. Architecture and technology

### Android client

| Layer | Current implementation | Main references |
|---|---|---|
| Platform | Native Android application, Kotlin, Java 17 bytecode, min SDK 26, target SDK 35, compile SDK 37 | app/build.gradle.kts, app/src/main/AndroidManifest.xml |
| UI | Jetpack Compose, Material 3, Material icons, lifecycle-aware Compose | app/build.gradle.kts, MainActivity.kt and screen modules |
| App shell/navigation | MainActivity owns auth state, session restoration, tab/drawer navigation, deep links, theme, presence and notification badge | MainActivity.kt |
| Authentication | Supabase Auth email sign-up/sign-in, email verification callback, password recovery, password update, TOTP MFA/AAL2 challenge gate and encrypted multi-account sessions | AuthScreen.kt, NexoMfaScreens.kt, NexoEncryptedSessionManager.kt, MainActivity.kt |
| Data access | Supabase Kotlin SDK: Auth, PostgREST, Storage, Realtime and Edge Functions | SupabaseClient.kt, repository modules |
| Realtime | Supabase Realtime Postgres changes, broadcast and presence flows | ChatScreen.kt, MessagesScreen.kt, PresenceRepository.kt, NotificationsScreen.kt |
| Media | Supabase private storage buckets, signed URLs, Android media pickers, image/video playback and media viewers | PostsRepository.kt, StoriesRepository.kt, MessagingRepository.kt, NexoImageViewer.kt |
| Push | Firebase Cloud Messaging and Android notification service | NexoFirebaseMessagingService.kt, NexoPush worker functions |
| Calls | Cloudflare RealtimeKit UI/Core 3.2.0, server-mediated call session lifecycle | CallRepository.kt, ChatScreen.kt, supabase/functions/nexo-call-session/index.ts |
| Phone and QR | libphonenumber, Google Play Services Code Scanner and ZXing | AuthScreen.kt, ContactQrScreen.kt, ContactQrRepository.kt |
| Security | Android Keystore AES-GCM account sessions, TOTP MFA, active-session inventory/revocation, registered-device controls and security alerts | NexoEncryptedSessionManager.kt, NexoSecurityRepository.kt, NexoMfaScreens.kt, NexoFirebaseMessagingService.kt |\n| Diagnostics | Persistent, privacy-conscious app action/event diagnostics and database audit viewer | CallDiagnostics.kt, DiagnosticsRepository.kt, SettingsScreen.kt |
| Distribution | GitHub Actions debug APK builds, ABI-specific APKs, Supabase-backed in-app update publisher | .github/workflows/android-debug.yml, AppUpdateRepository.kt, supabase/functions/nexo-app-update-publisher/index.ts |

### Backend and database

- Supabase project currently connected to the app: project ref ruerfdxpbywfyqtgzopi.
- PostgreSQL public schema contains the core profile, privacy, friend graph, conversation, messaging, call, post, story, notification, feed-preference, channel, album and moderation tables. The audit read the live table inventory with RLS metadata; the complete source of truth for schema changes is the ordered SQL migration directory.
- SQL migrations: supabase/migrations/. The 10 December 2026 read-only recheck now finds 114 tracked SQL files and 112 live migration records. All 112 live records map to tracked sources (36 exact timestamp/name matches and 76 version drifts); two tracked files remain without live ledger rows (posts_foundation and friend-request/group-invitation push), and there are zero live-only rows. Fourteen applied SQL sources have been restored from exact live-history statements and read back byte-for-byte; details are in docs/MIGRATION_SOURCE_DRIFT_AUDIT.md. Do not replay or repair history yet: the 76 version drifts, four duplicate timestamp groups and deployment-order disagreements remain open.
- Supabase Edge Functions currently present: nexo-app-update-publisher, nexo-call-cleanup-worker, nexo-call-session, nexo-message-expiry-worker, nexo-push-worker, nexo-realtimekit-webhook and nexo-stories-expiry-worker.
- Storage uses private buckets and signed URLs for sensitive media. Existing RLS policies and SECURITY DEFINER RPC authorization must be reviewed before every backend extension.
- Do not use service-role credentials in Android. Never add secrets to source control.

### Principal source map

| Area | Android modules | Backend/schema references |
|---|---|---|
| App shell, auth, legal, settings | MainActivity.kt, AuthScreen.kt, NexoMfaScreens.kt, NexoEncryptedSessionManager.kt, NexoSecurityRepository.kt, LegalScreens.kt, SettingsScreen.kt, PrivacySettingsScreen.kt | Supabase Auth, auth.sessions, auth.mfa_factors, profiles, member_private, profile_privacy, account_settings, nexo_security_events |
| Home, posts and feed | LiveFeedScreen.kt, PostsRepository.kt, NexoImageViewer.kt | posts, post_reactions, post_comments, post_attachments, feed_member_favorites, feed_post_feedback, feed_member_snoozes; feed/post RPC migrations |
| Stories | StoriesComponents.kt, StoriesRepository.kt | stories, story_views, nexo-story-media; story foundation/retention/visibility migrations |
| Short videos | NexoShortVideoScreen.kt, NexoShortVideoDialogs.kt, ShortVideoRepository.kt | scoped video feed RPC, post_attachments, content_reports |
| Profiles and media | ProfileScreen.kt, OtherUserProfileScreen.kt, EditProfileScreen.kt, ProfileRepository.kt, NexoProfileTimeline.kt, NexoProfileMediaGallery.kt, NexoProfileAlbumsScreen.kt, NexoProfileFeaturedSection.kt, ProfileAlbumsRepository.kt, ProfileFeaturedRepository.kt | profiles, profile_privacy, profile_photo_albums, profile_photo_album_items, profile_featured_items |
| Friends and discovery | FriendsScreen.kt, FriendsRepository.kt, DiscoverScreen.kt, DiscoverRepository.kt, ContactQrScreen.kt, ContactQrRepository.kt | friend_requests, friendships, user_follows, user_blocks, user_restrictions, member_contact_qr_codes |
| Groups and channels | GroupsScreen.kt, GroupRepository.kt, ChannelsScreen.kt, ChannelRepository.kt | conversations, conversation_members, group_invitations, broadcast_channel_settings |
| Messaging and calls | MessagesScreen.kt, ChatScreen.kt, MessagingRepository.kt, PresenceRepository.kt, CallRepository.kt, MessagingReadReceiptPrivacySection.kt | conversations, conversation_members, messages, message_attachments, message_receipts, message_reactions, message_pins, message_stars, message_requests, call_sessions, call_participants, conversation_albums |
| Notifications and push | NotificationsScreen.kt, NotificationsRepository.kt, NotificationPreferencesRepository.kt, NexoFirebaseMessagingService.kt | member_notifications, notification_preferences, conversation_notification_settings, user_devices, push_notification_queue |
| Security and operations | NexoMfaScreens.kt, NexoSecurityRepository.kt, NexoFirebaseMessagingService.kt, DiagnosticsRepository.kt, CallDiagnostics.kt, AppUpdateRepository.kt | auth.sessions, auth.mfa_factors, user_devices, nexo_security_events; MFA pre-request/RLS policies and call-session enforcement |

---

## 3. Product feature comparison and current NEXO baseline

**Audit and decision date:** 7 December 2026  
**Comparison products:** Facebook, Facebook Messenger and NEXO Android  
**Repository:** djashiq94/NEXO-Android, default branch main

### 3.1 Audit method and confidence

This comparison combines the approved Phase 1 product analysis, approved Phase 2 UI/UX analysis, source inspection of the current main branch, checked-in Supabase migrations and feature-gap documents, and a read-only inspection of the connected Supabase project.

Status meanings:

- **Implemented in source:** relevant Android and/or backend implementation is present. This is not device acceptance.
- **Integrated; acceptance pending:** a real provider/backend path exists, but end-to-end reliability has not yet been demonstrated.
- **Partial:** a useful implementation exists, but important user-facing capability or lifecycle work remains.
- **Missing:** no complete end-to-end feature was established in the inspected source/schema.
- **Deferred:** intentionally not to be implemented until the owner reopens it.

Feature availability in Facebook and Messenger changes by region, account, platform and staged rollout. This is a product-pattern comparison, not a claim that every Meta account sees identical controls.

### 3.2 Social feature comparison

| Product area | Facebook benchmark | Messenger benchmark | NEXO current position | Gap / next outcome |
|---|---|---|---|---|
| Home / News Feed | Personalized ranked feed, controls and discovery | Shared-content entry points | For You, Latest, Friends, Following, favorites, feedback and snooze; cursor pagination | Improve ranking quality, explanations, measured performance and acceptance |
| Posts and composer | Text, media, tagging, feelings, check-ins, audience, scheduling | Share content into conversations | Text/photo/video, multiple attachments, audience, backgrounds, edit/delete and repost | Feelings, tags, check-ins and scheduled publishing remain open |
| Reactions | Multiple expressive reactions | Message reactions | Seven post reactions and seven comment reactions | Verify optimistic state and cross-account synchronization |
| Comments | Threaded discussions, media and moderation | Reply/quote within chat | One-level replies, reactions, media attachments, cursor pagination and reporting | Live acceptance, abuse/rate controls and moderation completion |
| Profiles | Identity, timeline, photos, videos, friends, privacy and featured content | Contact profile and shared media | Owner/member profiles, timeline, albums, featured items, Photos/Videos/Reels, profile lock and pinned posts | Verify privacy across owners, friends, non-friends and blocked users |
| Friends / following | Requests, lists, suggestions and social graph | Contacts | Requests, accept/reject, follow/unfollow, lists, block/restrict and QR discovery | Improve suggestions and finish live relationship acceptance |
| Stories | Creation, viewing, reactions, replies, editing and highlights | Story sharing and status entry points | Text/image/video Stories, audience, views, expiry, six reactions, private replies, post sharing and editing tools | Highlights, media replies/moderation and acceptance remain open |
| Reels / short video | Feed, creator workflow, music, discovery and insights | Video sharing | Vertical viewer and basic creator with caption, audience, trim, crop and effects | Persistent thumbnails, licensed audio (approval required), drafts, creator moderation/insights and acceptance |
| Groups | Community feed, rules, discovery, roles and moderation | Group conversations | Group creation, invitations, membership, roles, removal/leave and group conversations | Dedicated group publishing, rules, announcements, join questions and moderation |
| Channels / Pages | Pages and creator/business identities | Broadcast channels and communities | Broadcast channels exist; no complete Pages system | Build distinct Page identity, roles, feed and insights |
| Events | Event creation, discovery, invitations, RSVP and reminders | Event communication | No complete Events module | Build event lifecycle and RSVP/reminder functionality |
| Marketplace | Listings, discovery, seller contact and moderation | Buyer/seller conversations | No complete Marketplace module | Build listings and seller messaging; payments are out of initial scope |
| Search | People and content discovery | Conversation search | Member search and QR discovery; inbox search | Unified indexed search across people, posts, groups, Pages, Reels, Events and listings |
| Notifications | Social notifications and activity | Message/call notifications | In-app inbox, categories, unread counts, preferences, quiet hours, realtime and FCM infrastructure | Delivery, deduplication, deep-link and device acceptance pending |
| Saved / Memories | Save content and resurface memories | Saved/shared conversation content varies | No complete Saved collections or Memories | Build privacy-aware collections and memory controls |

### 3.3 Messaging and communication comparison

| Capability | Messenger benchmark | NEXO current position | Gap / acceptance |
|---|---|---|---|
| Direct chat | Mature 1:1 conversations | Implemented with Supabase-backed conversations and messages | Verify realtime delivery, ordering, retry and multi-device reconciliation |
| Group chat | Group conversations and administration | Implemented | Verify membership, role changes, block and attachment authorization |
| Inbox | Search, requests, archive/unread and conversation controls | Pagination, search, requests, archive/unread and deep links | Improve unread hierarchy and delivery acceptance |
| Typing / presence | Realtime activity and active status | Supabase broadcast/presence implementation | Reconnect and two-device acceptance pending |
| Receipts | Delivered/read states and privacy controls | Delivered/read receipts and privacy settings | Verify both directions and privacy behavior |
| Message actions | Reactions, reply, forward, edit, delete and pin | Implemented: reactions, reply/quote, forward, edit, delete-for-me/everyone, pin and star | Verify full matrix in direct and group conversations |
| Media | Images, video, files, voice and shared media | Private attachments, voice messages, galleries and shared albums | Verify media limits, previews, expiry, retry and authorization |
| Themes / retention | Themes and disappearing messages | Themes, mute/archive and expiry worker | Device and expiry acceptance pending |
| Audio/video | 1:1 and group calls | Cloudflare RealtimeKit integration and server-mediated lifecycle | Reconnection, group-call UX, history, missed calls and participant media need verification |
| Screen sharing | Supported call modes | No complete screen-share experience established | Add only after SDK/Android capability and consent lifecycle are verified |
| End-to-end encryption | E2EE available by default for most eligible personal Messenger conversations | Not implemented | Critical security gap; do not claim E2EE |
| GIFs / sticker packs | Searchable rich media ecosystem | Local searchable emoji sticker catalogue | External GIF provider/downloadable packs not configured |
| Location / polls | Communication tools vary by conversation mode | No complete poll or location-sharing contract | New secure schema/RPC and explicit location permission required |

**Critical security distinction:** NEXO's TOTP MFA, Android Keystore AES-GCM session storage, TLS, private Storage and RLS are account/access controls. They do not encrypt message content end-to-end. The current message body remains plaintext-capable in the backend, and no client protocol/key lifecycle has been enabled. See [E2EE Architecture and Audit](docs/E2EE_ARCHITECTURE.md).

### 3.4 Architecture and performance comparison

| Dimension | Facebook / Messenger benchmark | NEXO current architecture | Required engineering outcome |
|---|---|---|---|
| Android client | Native mobile experience | Kotlin, Jetpack Compose, Material 3 | Preserve native Android-first approach |
| Data layer | Distributed service infrastructure | Supabase PostgreSQL, Auth, PostgREST and RPCs | Reconcile schema history; optimize measured queries |
| Realtime | Mature event and presence infrastructure | Supabase Realtime Postgres changes, broadcast and presence | Reconnect, deduplicate and recover missed events |
| Media | Optimized media delivery and processing | Private Supabase Storage, signed URLs, Coil and Media3 | Verify first frame, retry, cache and retention; server thumbnails remain open |
| Push | Platform notification infrastructure | Firebase Cloud Messaging and Supabase push worker | Verify event coverage, delivery, token lifecycle and deep links |
| Calls | Mature calling infrastructure | Cloudflare RealtimeKit 3.2.0 | Verify call lifecycle, media, reconnect and group calls |
| Security | Device, account and content protections | MFA, session/device management, RLS, private media and local session encryption | Complete E2EE separately; audit every new authorization path |
| Observability | Large operational telemetry systems | Privacy-conscious diagnostics and Crashlytics integration | Verify Crashlytics events, build integration and actionable performance telemetry |
| Scale | Distributed infrastructure at global scale | PostgreSQL/Supabase architecture; capacity not demonstrated | Measure p50/p95, concurrency, database and Realtime behavior before claiming scale |
| Platforms | Android, iOS and web | Android-first | Adaptive tablet/foldable layouts exist; no complete web/desktop client |

### 3.5 Key NEXO gaps and priority

| Priority | Gap | Required outcome |
|---|---|---|
| **P0 — Critical** | Current-main build and regression verification | Reproducible successful test/build pipeline |
| **P0 — Critical** | Supabase migration-history drift | Reconciled local/live migration baseline before new DDL |
| **P0 — Critical** | Two-account acceptance not completed | Real authorization and synchronization evidence |
| **P0 — Critical** | E2EE unavailable | Protocol qualification, implementation and independent review or honest non-availability |
| **P0 — Critical** | Calls/realtime reliability | Verified message delivery, reconnect and participant media |
| **P1 — High** | Rich composer and scheduled posts | End-to-end metadata, worker, permissions and acceptance |
| **P1 — High** | Group publishing | Dedicated Group Space, discussion and moderation |
| **P1 — High** | Unified search | Indexed, authorized and paginated cross-feature search |
| **P1 — High** | Story Highlights and fuller Reels creator | Secure media lifecycle and owner-scoped controls |
| **P1 — High** | Notification delivery | Verified event triggers, FCM, routing and deduplication |
| **P2 — Medium** | Pages, Events and Marketplace | New product modules with complete backend authorization |
| **P2 — Medium** | Saved and Memories | Collections, hide controls and secure sharing |
| **P3 — Long-term** | Production scale and platform reach | Load tests, capacity baselines and additional clients only when justified |

### 3.6 Product principles

- Build familiar interaction patterns with original NEXO identity, colors and assets.
- Use real data and authenticated server operations; never add mock success or decorative controls.
- Preserve working modules, APIs, messages and existing user data.
- Every feature includes UI, state, repository, backend, authorization, error handling and test evidence.
- Privacy is enforced by the backend, not merely by hiding controls.
- Android is the first delivery target; adaptive tablet/foldable behavior is not a claim of desktop support.
- Prefer existing/free infrastructure. Do not create new paid services or external-provider dependencies without owner approval.

---

## 4. UI/UX comparison and approved design specification

**Design analysis approved:** 7 December 2026  
**Goal:** Facebook-level social navigation, Messenger-level communication usability and NEXO's own visual identity.

### 4.1 Navigation comparison

| Area | Facebook pattern | Messenger pattern | NEXO current design | Approved UX direction |
|---|---|---|---|---|
| Primary navigation | Frequent social destinations, commonly tabbed | Inbox-centered navigation | Home, Friends, Reels, Groups, Profile bottom bar | Retain five primary destinations and use Reels for the short-video destination |
| Search | Persistent discovery entry | Conversation search | Top-bar Search opens Discover people | Evolve to a unified search entry |
| Messages | Prominent shortcut | Primary destination | Top-bar and drawer; top-bar Messages action now shows the unread badge | Keep persistent one-tap access and add unread indication |
| Notifications | Activity entry with badge | Message/call alerts | Top-bar and drawer with unread badge | Retain persistent Alerts badge and correct deep links |
| Secondary destinations | Menu/drawer | Secondary inbox tools | Drawer contains Discover, Channels, Profile, Messages, Notifications and Settings | Keep lower-frequency tools in drawer |
| Expanded screens | Adaptive navigation | Multi-pane inbox patterns | NavigationRail at 600dp+, responsive content and adaptive layouts | Preserve Rail; add two-pane inbox/conversation on wide layouts |
| Back/deep links | Context-preserving | Conversation-preserving | Central back handler, push destination state and Chat handler | Preserve destination context and validate all notification routes |

### 4.2 Visual system

| Design area | Current NEXO baseline | Required consistency rule |
|---|---|---|
| Brand blue | #0866FF | Use for primary actions and selected states |
| Dark-mode blue | #4599FF | Maintain contrast on dark surfaces |
| Purple / teal | #7652D6 / #16A6A1 | Restrained supporting accents |
| Light canvas / surface | #F0F2F5 / #FFFFFF | Keep content cards visually distinct |
| Dark canvas / surface | #18191A / #242526 | Preserve semantic contrast |
| Typography | Centralized NexoTypography 30/26/20/16/14/12/11sp scale | Use the shared type role per component; avoid per-screen ad hoc sizing |
| Spacing | NexoSpacing 4–32dp tokens | Use shared spacing rather than local arbitrary values |
| Shape | Shared 8/12/16/20dp radii | Consistent card, input and dialog geometry |
| Elevation | Shared elevation tokens | Use subtle hierarchy; avoid excessive card shadows |
| Light/dark mode | System default plus per-account override | Test every high-traffic component in both themes |

### 4.3 Screen-level UX specification

| Screen | Current foundation | UX direction |
|---|---|---|
| Home Feed | Composer, Stories, feed filters, posts, engagement and media | Clear composer; consistent Story strip; scannable author/time/body; standardized media grids; preserve Feed position on viewer close |
| Profile | Avatar/cover, bio, counts, relationship actions, timeline, albums, featured and pinned content | Shared owner/member profile layout; consistent tabs; privacy-aware sections and empty states |
| Inbox | Search, conversation list, requests, archive/unread and call history | Strong unread/read hierarchy, online/last-active state, request entry and clear primary actions |
| Chat | Rich message actions, attachments, voice, themes and call entry | Clear header/composer, accessible send states, attachment progress, retry, voice playback and reaction hierarchy |
| Reels | Full-screen vertical player and creator entry | Clear creator identity/actions, stable first frame, predictable playback controls and complete creator lifecycle |
| Groups | Creation, invitation, members and roles | Separate membership management from dedicated Group Space/feed |
| Notifications | Categorized inbox, unread controls and preferences | Predictable grouping, correct destination and clear unread state |
| Authentication | Multi-step real registration, email verification, recovery and MFA gate | Progressive onboarding; explain verification and security; keep optional profile completion optional |

### 4.4 Micro-interaction rules

- Likes and reactions update optimistically; failure must roll back without overwriting newer server state.
- Send actions expose sending, sent and failed states; retry must be idempotent.
- Uploads expose progress, cancellation and retry without leaking private object paths.
- Destructive actions require explicit confirmation and in-flight locking.
- Refresh and pagination failures must preserve already-loaded content.
- Dialog errors remain inside the dialog that owns the action and are announced to assistive technology.
- Animations should be restrained, interruptible and performance-conscious.

### 4.5 Onboarding, accessibility and responsiveness

**Onboarding requirements**

- Preserve existing email registration, validation, email verification, login and recovery.
- Use contextual introduction to Home, Friends, Reels, Groups and Messages rather than a compulsory long tutorial.
- Request notification permission with clear explanation at an appropriate moment.
- Keep mobile OTP and mobile-number recovery explicitly deferred by owner.

**Accessibility requirements**

- Minimum 48dp interactive targets.
- Correct Button/RadioButton/heading semantics.
- Descriptive content labels and selected/loading state announcements.
- Complete TalkBack flows for Feed, Profiles, Chat, media viewers, calls, dialogs and navigation.
- Verify 200% font scaling, keyboard focus and dialog focus restoration.
- Verify contrast in light and dark themes.

**Responsive requirements**

- Phone: five primary bottom destinations.
- Expanded layout (600dp+): NavigationRail.
- Reading surfaces: centered bounded content, generally up to 1200dp.
- Foldables: respect book/tabletop posture and hinge geometry.
- Wide Messenger: conversation list and selected conversation in a two-pane layout.
- Do not fake a desktop chat-head overlay on ordinary phones.

### 4.6 UX friction register

| Priority | Friction | Recommended outcome |
|---|---|---|
| High | Messages shortcut lacks verified unread badge | Add synchronized unread count |
| High | Videos label is less specific than Reels experience | Consistent Reels naming |
| High | Search is people-focused | Unified search destination |
| High | Inbox hierarchy needs clearer unread/active state | Consistent conversation-row design |
| High | Group membership currently exceeds group publishing maturity | Dedicated Group Space |
| High | Advanced composer tools absent | Progressive rich composer |
| Medium | Social and chat destinations are split | Retain quick switch and improve messaging visibility |
| Medium | Owner/member profile layouts need visual parity | Shared profile component architecture |
| Medium | Error/loading interactions vary | Shared feedback components |
| Medium | Physical-device accessibility remains pending | Complete TalkBack, font-scale and device acceptance |

---

## 5. Master implementation roadmap — seven milestones

This roadmap is the approved sequence for Phase 5. Existing source work is not repeated: the detailed checklists below preserve task-level implementation status.

### Milestone 0 — Platform stabilization and architecture

**Objective:** Establish a reproducible build/test baseline and safe database-change process.

**Sprint 0.1 — Build and regression baseline**

- [x] Run the Codespaces APK build on current main. Owner reported the full script succeeded on `6229b47164a87c972698f0f35039a75f82158e6f`, publishing `0.2.3+cs.6229b471` (version code `2026120801`) and verifying the universal/four-ABI release manifest. See `docs/CODESPACES_BUILD.md`.
- [x] Pass app JVM unit tests on the latest `main`. `:app:testDebugUnitTest` passed on `6229b47164a87c972698f0f35039a75f82158e6f`: 207 executed, 0 failures, 0 errors, 0 skipped; 32 suites across 32 XML reports.
- [x] Pass app debug APK assembly and update publication on latest `main`. `:app:assembleDebug` succeeded; the universal APK and four ABI APKs were built, uploaded and signature-checked, and `latest.json` was published/read back with four ABI records.
- [ ] Execute relevant Compose UI suites on an available emulator.
- [x] Execute the 25 pure Deno Edge Function/security guard tests on current `main` (commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`): 25 passed by owner-confirmed successful full Codespaces builder run. The added non-standard-port regression is included. Live Supabase integration suites remain separately gated.
- [ ] Execute SQL security invariants and live security/social integration suites on a dedicated non-production project with explicitly approved test accounts. Do not use the connected production NEXO project.
- [x] Restore the malformed `supabase/tests/security_invariants.sql` transaction structure and preserve later push/privacy assertions; add a database-free structural regression to Codespaces/Actions. Actual SQL execution remains gated on a dedicated non-production project.
- [x] Re-run the full Codespaces builder after commits `d94dee2cbab026339f4ce98029b468326c621990` and `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c`. Owner-provided output for exact source `c00928f68c1ad53414b6c5e8b2472e12df01ca4d` confirms the Python SQL-structure guard (6/6), Deno suites (25/25), migration inventory guard (12/12), JVM tests (249/249), Gradle compile/APK assembly, and four-ABI update publication all passed. This does not execute the SQL against PostgreSQL.
- [x] Record exact source SHA, build output and test counts in `docs/CODESPACES_BUILD.md` and `EXECUTION_LOG.md`.
- [x] Owner-confirmed latest Codespaces release script success on `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`; the Python migration inventory guard, Deno safety suites, JVM/Gradle/APK pipeline completed as part of the requested full script. Detailed APK version/hash/JVM totals were not supplied.
- [x] Current-main Deno/JVM/Gradle compile and debug APK assembly passed on `c00928f68c1ad53414b6c5e8b2472e12df01ca4d`: Deno 25/25; Python migration inventory 12/12; Python SQL-structure 6/6; JVM 249/249; universal APK plus four ABI APKs published and `latest.json` read back (version `0.2.3+cs.c00928f6`, code `2026121000`). Remaining Compose/KVM and live backend/device checks are independent gates.

**Sprint 0.2 — Supabase migration reconciliation**

- [x] Reconcile the applied migration inventory and deployment order. The 12 Dec read-only recheck confirmed 112 unique live mappings and exact filename order. Current repository inventory: 115 tracked SQL files, 112 mapped to the live ledger and three deliberately held candidates (posts_foundation, friend/group push, and legacy-feed privacy hardening).
- [x] Run the read-only migration-history audit in Codespaces. The final corrected 15 Dec audit fetched 112/112 applied SQL records and matched 112/112 normalized SQL-token streams, with 112 duplicate terminal semicolons normalized and zero directive mismatches. This supersedes the earlier 98/14 diagnostic. Lexical comparison is not PostgreSQL parsing or replay proof; no production mutation occurred. See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.
- [x] Recover the live-only call-lifecycle SQL and restore 13 additional mapped source files from their exact live statements[1] payloads. All 14 recovered files were read back from GitHub and compared byte-for-byte with live history. Material recoveries include accepted-message-request preservation, the missing album-delete RPC, and the initial 10,000-character idempotent-send implementation followed by the separately applied 4,000-character contract fix. No SQL was replayed. See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.
- [x] Audit the tracked posts_foundation provenance without replaying it. The live ledger contains no base posts-table DDL or original foundation RPC definitions; the objects exist with later overlays, but their original deployment origin remains unresolved. The legacy offset feed privacy gap now has a forward-only candidate migration, 20261221100000_nexo_legacy_feed_privacy_hardening.sql, with 11/11 local source-contract checks passing. It remains unapplied pending disposable-baseline and two-account acceptance. Do not replay or mark posts_foundation applied.
- [x] Reconcile the 76 mapped filename/version drifts. All 112 applied migration paths now match their live version/name identities; all mapped SQL blob IDs were preserved. The final read-only CLI fetch/token comparison matched all 112 mapped sources. Three newer tracked-only candidates remain outside the live ledger; posts_foundation provenance and full clean replay remain open.
- [x] Reconcile the current migration CSV/inventory/filename set. Latest repository inspection confirms 115 tracked SQL files / 115 CSV rows / 112 live mappings / 3 held candidates, with 115 unique filename prefixes and no duplicates. The previously owner-verified 13 reconciliation-guard tests covered the 114-file baseline; the current 115-row static inventory was rechecked against GitHub main and the CSV.
- [x] Audit the tracked friend-request/group-invitation push migration against the live trigger/queue contract. The candidate normalizes routes, gates push enqueue on accepted inbox writes and removes only the two legacy push-only triggers. It remains unapplied. Owner-run isolated local PostgreSQL validation passed all 12 runtime assertion groups; the 15 Dec rerun also covered the repeated already-accepted-request update. This does not prove Supabase Auth or real FCM delivery. See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md and docs/TWO_ACCOUNT_ACCEPTANCE.md.
- [ ] Rebuild a reproducible local migration baseline and verify full ordered replay. The friend/group runtime fixture is intentionally narrow and is not a replay of the 112 applied migrations; `posts_foundation` provenance remains unresolved.
- [x] Run database advisors and initial read-only RLS/table-grant invariants; record outstanding warnings.
- [x] Update docs/MIGRATION_RECONCILIATION.csv with source-recovery notes and all tracked-only candidates. The 112 live identities and canonical filename order are reconciled; three source-only candidates remain deliberately unmapped. Full clean replay remains blocked by posts_foundation provenance.

**Sprint 0.3 — Test foundation**

- [ ] Configure two dedicated non-production security-test accounts.
- [ ] Configure two separate disposable social/messaging test accounts.
- [ ] Enable the existing live Deno tests in CI after dedicated non-production project/account secrets are provisioned.
- [x] Add a fail-closed non-production project-ref/explicit-mutation-approval guard plus exact expected test-user ID allowlists to both live integration suites; wire six pure safety tests into CI.
- [x] Restore the deployed registration-check Edge Function source; replace spoofable first-value X-Forwarded-For parsing with a CF-Connecting-IP-only helper and add four Deno tests. Deployment remains pending.
- [x] Reconcile all eight active Edge Function deployments against main and document the deployed push-worker drift; keep deployment gated on tests and device acceptance.
- [ ] Recover the complete original migration source for the registration rate-limit RPC/table and add bounded stale-hash cleanup after CLI history reconciliation. **Partial source recovery, 10 Dec:** the Library artifact `Pasted text(3).txt` contains the full `nexo_check_registration_availability(text,text,text)` definition and matches live `pg_get_functiondef` exactly after newline normalization. The three-column table definition is verified from the live catalog, but its original CREATE TABLE/migration source is absent from all 112 live ledger statements and remains unrecovered. Live table has RLS, no policies/direct anon/auth grants, two expired rows, and no registration cleanup cron. Do not invent a historical migration or apply reconstructed SQL until CLI/order reconciliation and isolated replay.
- [x] Add guarded two-account regression assertions for legacy `nexo_posts_get_feed` profile-lock and block enforcement.
- [x] Prepare the forward-only legacy nexo_posts_get_feed privacy replacement using nexo_posts_can_view_post, preserving its signature, 11-column return contract and pagination behavior. Added 11 static source/dependency/integration-contract tests; all 11 passed in a temporary local fixture. The migration remains unapplied until a disposable full baseline and two-account profile-lock/block acceptance pass.
- [ ] Verify test cleanup, isolation and sanitized evidence by executing the suites against the dedicated test project.
- [ ] Ensure no production or personal account is used by destructive test suites.
- [ ] After the full disposable baseline/replay gate, revoke direct `authenticated` EXECUTE on internal helper `nexo_profile_lock_blocks_view(uuid,uuid)`; preserve owner-level execution for its eight SECURITY DEFINER callers, retain `service_role`, and add a SQL grant/negative-direct-call regression. **13 Dec read-only review:** helper is owned by `postgres`, SECURITY DEFINER, `search_path=""`, currently executable by authenticated/service_role but not anon; eight callers were confirmed, all SECURITY DEFINER, postgres-owned and empty-search-path. Proposed ACL delta is recorded in `docs/PROFILE_LOCK_HELPER_GRANT_REVIEW_20261213.md`; no grant changed.
- [x] Review the current 19 RLS initplan warnings and leaked-password-protection Auth warning read-only. All 19 affected policies across 11 tables use `auth.uid()` only in row-independent owner checks for `authenticated`; the reviewed semantics-preserving candidate is to wrap each call as `(select auth.uid())` in both USING and WITH CHECK as applicable, preserving all other predicates/roles. No policy was changed; implementation remains gated on a disposable non-production replay/test. The leaked-password-protection toggle is documented by Supabase as Pro-plan-and-above; this organization is Free, so it is plan-gated. Existing minimum-length/character requirements were not exposed by the read-only tools and remain unverified.
- [ ] Implement and validate the 19-policy initplan optimization through a forward migration on a disposable non-production database; keep production untouched until baseline provenance/replay and tests pass.
- [ ] Review the 219 authenticated-executable SECURITY DEFINER RPC warnings function by function. Read-only catalog: 269 public SECURITY DEFINER routines; 0 callable by anon; 219 by authenticated; all 219 authenticated-executable functions use `search_path=""`. The remaining two functions are service_role-only (`nexo_capture_diagnostic_audit()` uses `pg_catalog, public, auth`; `rls_auto_enable()` uses `pg_catalog`). This is positive search_path evidence, not proof each RPC's authorization body is correct. Do not blanket-revoke; review function logic and intended public-RPC exposure. See `docs/PRODUCTION_ADVISOR_REVIEW_20261213.md`.
- [ ] Review duplicate indexes `idx_message_reports_status` and `idx_nexo_message_reports_review` on `message_reports`; definitions are identical. Both reported `idx_scan=0`, `idx_tup_read=0`, `idx_tup_fetch=0` and size 8 KiB; stats reset was 19 Nov 2026, so this snapshot alone does not prove unused status. Confirm workload/usage and migration ownership before proposing any drop.

**Frontend:** no new feature UI; only build/test defects proven by failures.  
**Backend/database:** read-only first; migration history is reconciled before any new DDL.  


### 9 December 2026 — Current-main Codespaces verification

The owner confirmed the full Codespaces build script succeeded after syncing commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`. That script includes the 12-case migration-report guard, all 25 pure Deno security tests (including the new integration-target port regression), the Android JVM/build pipeline, APK preparation and update publication. Exact APK version, hashes, JVM totals, signature report and manifest readback were not included in the confirmation and remain undocumented. This confirms the repository build pipeline only; Compose instrumentation and live non-production Supabase tests remain independently open.

Compose workflow run **#267** was retried as attempt 2 (run `48262030674`, job `148208915765`) but again completed with failure before any step: the job summary had `steps=null` and a separate step lookup returned an empty array. No emulator, Gradle instrumentation or test code ran. Keep the Compose acceptance gate open.

**Acceptance:** current-main JVM/build pass, available Compose/Deno/SQL tests pass, local/live migration mapping is explainable and repeatable, and test accounts are isolated.

### Milestone 1 — App shell, navigation and UI/UX

**Sprint 1.1 — Navigation**

- [x] Add the Messages unread count to the top-bar and navigation-drawer actions using the existing authenticated `nexo_messaging_get_unread_counts` RPC. Sum per-conversation counts, refresh on message inserts and the current user's membership/read-state updates, and retain a 45-second recovery refresh. Both badges share the same unread total and cap their visible label at `99+`; unit and Compose badge test sources are added. Runtime test execution remains pending the KVM/Actions runner blocker.
- [x] Standardize the short-video navigation label as Reels in the phone bottom bar and wide-layout navigation rail; retain `NexoTab.Videos` internally and use “video” for generic media types.
- [x] Preserve exactly five primary phone destinations (Home, Friends, Reels, Groups, Profile) from one shared route list used by both the bottom bar and wide navigation rail; added JVM route-contract tests.
- [x] Preserve the secondary drawer destinations (Discover, Channels, Messages, Alerts, Settings) separately from the primary phone destinations; Profile remains intentionally shared in the drawer. Added JVM route-contract tests and wired drawer items to the shared destination sets.
- [x] Keep existing Alerts badge, push-deep-link routing and chat Back behavior; Messages now shares its unread badge between top bar and drawer. Runtime push/Back acceptance remains pending a working device.
- [ ] Complete navigation state-restoration tests.
  - [x] Persist the main content-scope and list filters across root-tab changes: Home/ Reels scope, Groups invitations, Alerts category/unread, Messages missed-call filter, and own/member profile sections/relationship filters. The chosen profile album ID is saved per member and its contents are reloaded with the existing repository request. Commits are recorded in the 10 December navigation-state log. These are source changes; runtime verification remains pending.
  - [x] Persist a separate authenticated UI-owner key with `rememberSaveable` so the account-scoped tab holder is restored under the correct account identity before session rehydration; clear it on sign-out. Added a saved-state Compose regression. Commits: `73bb6275d182de56ed2c2d6e8a19d6dd681ff31a`, `b507cbbc1ab8c4282b349269ddcf11684dfdd44f`.
  - [x] Keep adaptive Messages inbox and each conversation in separate nested saveable providers; key conversations by conversation ID. Added compact inbox/Chat round-trip, multi-conversation isolation and saved-state-recreation Compose tests. Commits: `c97552ab515f532841ee08eca06c24a250451a82`, `5bb05e197a3ce6e242841df222ac24bcb4c818cd`, `1c272bb5b7155025f5ae0c994108ff0f00123367`, `a522642baf16bd746566199d2ccb20c5b45e6b2e`.
  - [x] Preserve search/filter drafts across root-tab switches for Friends, Discover, Groups, Messages and Channels using `rememberSaveable`; screen data continues to reload through the existing repository calls. Runtime verification remains pending.
  - [x] Preserve tab-local `rememberSaveable` state across root destination switches with an account-scoped `SaveableStateHolder`; inactive screens remain disposed. Compose regression covers Home/Friends state round-tripping and account-switch isolation. Source/test commits: `ba4e74ae9bd04da5ff3237c2a905b4fcdc0b648f`, `bc5b90cd906552835bf2c5320d101fd11e442ce9`, `457c00994d4b5fedc1b8ad748f59d439009ebb05`. Runtime test execution remains pending.
  - [x] Persist the selected root destination with `rememberSaveable`; extract saveable `NexoTab` enum and add `StateRestorationTester` coverage proving the Messages destination survives a saved-state recreation. Source test is present; this is not an Activity/device lifecycle pass.
  - [ ] Execute the state-restoration Compose test and verify Activity recreation/orientation behavior on a working emulator/device.

**Sprint 1.2 — Shared design system**

- [ ] Finish remaining shared token/component migration.
  - [x] Replace 35 exact standard `RoundedCornerShape(8/12/16/20.dp)` values across Chat, Video Player, Contact QR, Stories, Edit Profile, Featured Profile, Profile, Home feed, Discover and Profile Albums with `NexoRadii` tokens. Read-back confirms zero remaining exact raw standard radius literals in these ten files; custom radii and asymmetric bubble geometry are unchanged.
- [x] Add shared NexoAlertDialog with the NEXO large surface shape and reusable custom title/body/icon/confirm/dismiss slots; migrate 49 dialog call sites across 20 app screen files, including the original Auth/contact QR/channel/privacy/Reel/moderation/profile flows plus Settings, Chat, Groups, Home, Messages, MainActivity, Stories and Edit Profile. NexoConfirmationDialog delegates to the shared wrapper. A source guard now enforces that NexoDesignSystem.kt is the only direct Material AlertDialog delegate in app screen code. Compose test source verifies merged heading semantics, content and confirmation behavior; runtime execution remains pending.
- [x] Route the specialized `NexoConfirmationDialog` through `NexoAlertDialog`; the design-system implementation now has one direct Material `AlertDialog` delegation point.
- [x] Add shared `NexoOutlinedTextField` with NEXO theme shape, optional error/helper state, keyboard options/actions, leading/trailing icons, password transformation, custom shape and multiline support. A follow-up source audit migrated the remaining 36 direct fields (Friends 1; Edit Profile 6; Groups 6; Settings 5; Chat 5; Home/feed 6; recovery password 2; Messages 2; Stories 3), bringing the total to **67 fields across 21 screens**. Source read-back confirms direct Material `OutlinedTextField` is now used only inside the shared wrapper. Compose source tests cover text entry, 200% font scale and trailing-action passthrough; current-main build and emulator execution remain pending.
- [x] Centralize the remaining Story-specific display typography: named `NexoTypographyTokens.storyAvatarInitials` and `storyTextCaption` replace the two screen-level raw 38sp/25sp overrides while preserving size and weight. Source commits: `14cc5f2294122287e100ed9cc032b8f42c62a5c2`, `6ffb1b19ec7335e3a979320366229e552f10a6cd`.
- [x] Complete the NEXO headline/label type scale by defining `headlineSmall` at 20sp/26sp line height and `labelMedium` at 12sp/16sp, both using the shared typeface/weight; add Compose assertions for the approved 20sp/12sp role sizes. Commits: `988c6e16040767114ed083c0c5872a22d37ac24a`, `668a3ebf6bcc4a56fa84ff9d2ac3d0b1478a27a4`.
- [ ] Finish the cross-screen card and surface-hierarchy consistency audit; retain the shared card/button/dialog wrappers and verify visual parity in light/dark themes.
  - [x] Static source audit: the only direct Material `Card`, `Button`, `OutlinedButton`, `TextButton` and `HorizontalDivider` implementations are the shared NEXO wrapper delegations; Notifications/Auth/media viewer/Reels stale imports were removed. Direct `Surface` calls were reviewed and retained for screen roots, message/attachment/avatar elements, selectable previews and immersive media surfaces. Runtime light/dark visual parity remains open.
  - [x] Add a Compose regression that renders `NexoSurfaceCard` once in light theme and once in dark theme; source test only until the KVM runner executes. Test commit: `78b47a5a8eb019620bbcae5ca8a69a47a75f5cc2`.
- [ ] Standardize loading/empty/error/retry states and action feedback.
  - [x] Home Stories and Friends strips now expose Retry for initial load failures; the Friends strip shows its genuine empty message only after a successful empty response. Shared load functions serve both initial load and retry. Source commit: `188b2a67fbaab2b038973553487be811da1e53b3`. Current-main verification remains pending.
  - [x] Home feed distinguishes initial load failure from a successful empty result and offers a retry action; pure JVM coverage protects the loading/error/empty/cached-content precedence. The post Comments dialog also offers Retry for a failed first-page load and clears loading state on both returned failures and thrown exceptions. Current-main build/JVM/Compose execution is pending.
  - [x] Migrate the Friends empty state and Home feed scope empty state to `NexoEmptyState`; add an `expandToFill` option so list-item empty states use natural height while full-screen states retain fill behavior. Source commits: `3b9a4571ee45ef21e34df4fffc6af42a73739553`, `35061dda80fed43e815979e221781c8b056e015b`, `5a82f8311d3ab24ddaad5acfe9e5c5cd9bb3c36c`, `4f4329bd8b9e3a0e0eda669e2c156f9dc8c71d78`, `73b01cb0ae0125cc4cb806a1c004415bdd0fea74`, `ec6f087a869d8f3058751a51a9ddcdb357b4f852`; the feed retains its previous bodyMedium/SemiBold title treatment.
- [ ] Verify all high-traffic screens in light and dark mode.

**Sprint 1.3 — Accessibility and adaptive layouts**

- [ ] Complete TalkBack screen and dialog flows.
  - [x] Expose the Chat conversation title, foldable Reels information-pane title and Profile Albums section/detail titles through the shared heading component without changing their visual styles. Source commits: `3a841fc8c76c01c5ba5c60c9299cb25cea60305e`, `f6e2805664841d33039a1c37a9d4eafa1ff68a4c`, `302e3302c6ec3a0f7b1d0e60e7696952b2ab85a8`. Runtime TalkBack acceptance remains open.
  - [x] Add heading semantics to login/registration/password recovery, registration step titles, country selection dialog, Edit Profile sections and the MFA security-check failure screen; add a focused MFA heading Compose regression. Build/test verification of these latest commits and full TalkBack traversal remain open.
- [x] Expose the shared NEXO alert-dialog title as a merged heading semantic and add Compose coverage asserting the title's heading property; full TalkBack workflow/device audit remains open.
- [x] Add `NexoHeadingText` so page titles expose the heading semantic without screen-specific modifiers; migrate the main heading in Friends, Messages, Notifications, Channels, Privacy Settings, own/other profiles, MFA verification and password recovery. Groups continues using `NexoSectionHeader`. Add a Compose semantics assertion. Source commits: wrapper `f6f09c4a38b92ea879e34c14330a9272b16b9bb2`, test `b074ec190fde425b8741fe2032eab907c2e45fd7`, screen migrations `496d4a228c1eed39132fabd239d86566f53820f9`, `b088ab92c9680b3043e338a319cd24da43f01b46`, `7db033fbb01b38f22ba2ce441768e462d8c38ae1`, `9da0c85c68f9664b58750dabccddf61536df4bad`, `af40f6ec0dacdf13d48dc44fbcdf1fa7147f2b1e`, `9065dd39124463c76f092786b49b80ba3cd9568c`, `d5895fcc03d2f53a750ed897f6aa25fa2c851189`, `8423b4ef8ed2e4e00061c8be9d42ab7dfecc1f4f`, `b1e17bf621c752ee7d5e1c54aee1d2b0039e83a6`, `488aba758d8d5a7095b0c45c6261d30541aba5a0`, `1ea516235f55c730da053007d2cec27de476bad2`. Test execution remains pending the KVM runner.
  - [x] Extend shared heading semantics across Discover, Settings, Home feed/Friends/Stories, own and member profile sections, profile Reels and Privacy Settings. Added Compose regressions for Discover People, Discover Public Channels and the Stories strip. Test execution and TalkBack/device acceptance remain open.
- [x] Enforce 48dp minimum heights in the six shared primary/outlined/custom-outlined/text/inline-text/icon action controls; icon actions also enforce 48dp width and text links already enforce both dimensions. Added Compose coverage; emulator execution remains pending.
- [ ] Verify 200% font scaling and keyboard focus restoration.
- [x] Add a Compose regression for `NexoOutlinedTextField` at 200% system font scale; assert visibility, minimum field height and successful text entry. Device-wide large-font and keyboard focus validation remains open.
  - [x] Add a shared-field Compose regression using `FocusRequester` and `LaunchedEffect`; assert the field receives programmatic focus and accepts keyboard text input. Existing shared-action focus-order coverage remains in place. Test commit: `f7f7ed94115eb75689664839e0f2ff53f875398a`; add a Done IME-action regression that injects `KeyboardOptions(ImeAction.Done)` and `KeyboardActions(onDone)` into the shared field and verifies the callback is invoked. Test commit: `494cd0b58028ae85a6b0be54f7bff0a4834301b6`. Runtime execution and actual Android keyboard/IME restoration remain open.
  - [x] Complete the remaining direct outlined-field migration across Friends, Edit Profile, Groups, Settings, Chat, Home/feed, password recovery, Messages and Stories; extend the shared wrapper with trailing-icon passthrough and add a Compose callback regression for the Messages clear action. Source commits: `c623a1e1a53ce45b39dc6daecb700ef78a0b1b9d`, `3b70604139ca0101a9cbdd091d0a44f342f0e994`, `9a0e3013db3c882191f24ec23f7f457df2becdd6`, `6d1dda7e8c4df1546b98cdb5c487e86a4068a9fc`, `80f7d5f63cb79e8614d1bae45ed8490c8a59a2dd`, `c13a0785cd00c1010290a46c7f50e8436427bbc0`, `944d713d1885a324d7d947e369c54d3e92501a84`, `a720a0a7348eba846adf9bfb0494c52b0b85541f`, `245ec1c0003441b2af3a58246f432f2fb64f73a7`, `f1e107bb283ca596530558205f3ca2f296f84cd1`, test `114b74d0f76f3d8d8ef3b2070163e06d12c763e8`; trailingIcon was appended after the pre-existing optional parameters in follow-up commit `62e17ae7463981ddb7054675b7780e78ebdf7920` to preserve positional-call compatibility.
- [ ] Verify portrait, landscape, split-screen and foldable postures.
- [x] Implement adaptive two-pane Messages on wide layouts: keep the privacy-filtered inbox mounted on the left while the selected conversation stays on the right, using the existing fold posture/hinge-aware breakpoint. Compact phone widths keep the prior full-screen Chat flow; Back returns to the inbox, and notification/call-history opening reuses the existing paginated conversation resolver. Added four Compose tests for wide/compact selected/unselected states. Execution and tablet/foldable visual acceptance remain pending the available test runner/device.

**Database:** no schema change expected; reuse existing unread counts and notification contracts.  
**Acceptance:** all main destinations, badges, deep links and Back actions behave consistently; visual/accessibility tests pass on supported configurations.

### Milestone 2 — Social Feed, Stories and creator ecosystem

**Sprint 2.1 — Rich composer**

- [ ] Add feelings/activity metadata.
- [ ] Add person tagging and privacy-safe notifications.
- [ ] Add explicit location check-ins and visibility controls.
- [ ] Add audience presets.
- [ ] Add scheduled post create/edit/cancel.
- [ ] Add idempotent scheduled publishing worker and failure recovery.

**Proposed data contract:** versioned post metadata; post_mentions; activity catalogue/reference; post_checkins; scheduled_posts. Preserve existing post_background_styles and post draft/publish lifecycle.

**Sprint 2.2 — Feed, comments and sharing**

- [ ] Complete live cursor pagination and ranking acceptance.
- [ ] Complete comment/media/reporting acceptance on two accounts.
- [ ] Complete post/repost/story/direct/group sharing privacy tests.
- [ ] Finish abuse/rate controls and moderator review paths.
- [ ] Verify private media and soft-delete cleanup.

**Sprint 2.3 — Stories and Highlights**

- [ ] Complete Story interaction and notification acceptance.
- [ ] Implement permanent Highlights after migration gate is cleared.
- [ ] Implement independent private media copies, cover selection, ordering and audience controls.
- [ ] Add retryable cleanup worker path.
- [ ] Add Story reply moderation/media replies only after their policy is specified.

**Proposed Highlight objects:** story_highlights, story_highlight_items, story_highlight_media_cleanup_queue. Preserve original Story expiry; enforce intersection of source-Story audience and Highlight audience at read time.

**Sprint 2.4 — Reels creator**

- [ ] Add persistent/custom thumbnails after private metadata contract review.
- [ ] Add owner-scoped draft list/get/update RPCs; never directly SELECT protected posts.
- [ ] Complete creator-side moderation/appeals and insights.
- [ ] Evaluate licensed audio only after owner-approved provider and rights review.
- [ ] Complete video-preview/playback device acceptance.

**Acceptance:** owner/friend/non-friend/blocked privacy tests pass; post/story/reel lifecycle is end-to-end; media remains authorized and cleanup is retryable; current-main tests/build pass.

### Milestone 3 — Communities, Pages, Events, Marketplace and Discovery

**Sprint 3.1 — Group Spaces**

- [ ] Separate group content feed from group conversation.
- [ ] Add group posts/discussion and pinned posts.
- [ ] Add announcements and rules.
- [ ] Add join questions and approval workflow.
- [ ] Add admin/moderator dashboard and moderation queue.
- [ ] Add group polls after secure vote rules are specified.

**Data contract:** group-space identity/configuration, group posts, rules, announcements, join questions and moderation records. Reuse existing membership/roles where the authorization contract permits; do not duplicate membership state.

**Sprint 3.2 — Pages**

- [ ] Add business/creator Page identity and profile.
- [ ] Add Page members/admin roles and followers.
- [ ] Add Page feed and publishing.
- [ ] Add Page inbox integration using existing messaging.
- [ ] Add privacy-aware aggregate Page insights.

**Proposed objects:** pages, page_members, page_followers, page_posts, daily aggregate insights.

**Sprint 3.3 — Events**

- [ ] Add event create/edit/delete and public/private visibility.
- [ ] Add invitations and RSVP states: Going, Interested, Can't Go.
- [ ] Add guest-list privacy and calendar views.
- [ ] Add idempotent reminders and notification routing.

**Proposed objects:** events, event_invitations, event_rsvps, event_reminders.

**Sprint 3.4 — Marketplace**

- [ ] Add listings, categories, pricing and permitted location filters.
- [ ] Add listing media, saved listings and seller profile.
- [ ] Reuse existing NEXO conversations for buyer/seller contact.
- [ ] Add report, review and moderation.
- [ ] Verify listing and media authorization.

**Initial scope:** listings and seller communication only. Payment processing is out of scope unless separately approved.

**Proposed objects:** marketplace_listings, marketplace_media, marketplace_saves, marketplace_reports.

**Sprint 3.5 — Unified Search, Saved and Memories**

- [ ] Search people, posts, groups, Pages, Reels, Events, listings and hashtags.
  - [x] Discover now searches people and public broadcast channels using their existing authenticated RPCs, with channel pagination/deduplication and follow/open actions. Current channel search intentionally returns only public channels; private groups and non-public content are not surfaced.
  - [ ] Add posts, groups, Pages, Reels, Events, listings and hashtags only after each has a reviewed viewer-authorized search RPC and privacy test contract.
- [ ] Add secure cross-entity ranked pagination and query-specific indexes.
- [ ] Add Saved/Bookmarks and private collections.
- [ ] Add Memories/on-this-day and hide controls.

**Acceptance:** each feature has working UI, repository, RPC, RLS, Storage where needed, moderation, notification and two-account authorization tests. Search never reveals inaccessible content.

### Milestone 4 — Messenger and communication

**Sprint 4.1 — Real-time message reliability**

- [ ] Verify idempotent send/retry.
- [ ] Verify message ordering and duplicate suppression.
- [ ] Verify delivered/read privacy.
- [ ] Recover missed changes after Realtime reconnect.
- [ ] Verify typing and presence reconnect lifecycle.
  - [x] Source reconnect repair: after a typing channel has reached SUBSCRIBED, a later non-subscribed status now releases the subscription loop, cleans up the old channel and enters bounded retry. Added JVM cases for initial connection, healthy subscription and post-subscription drop.
  - [ ] Two-device acceptance: interrupt/restore network while the composer contains text; verify the typing indicator resumes and then clears when the draft is emptied.
- [ ] Verify group membership, block/restrict and attachment authorization.
- [ ] Improve inbox unread hierarchy and message virtualization.

**Existing tables to preserve:** conversations, conversation_members, messages, message_attachments, message_receipts, message_reactions and their existing privacy/expiry contracts.

**Sprint 4.2 — Advanced chat**

- [ ] Add group-chat polls, options, voting and closing.
- [ ] Add permission-aware expiring location sharing.
- [ ] Improve voice message playback and media feedback.
- [ ] Improve sticker/GIF interoperability after provider approval.
- [ ] Verify shared-media and attachment galleries.

**Proposed objects:** conversation polls/options/votes and restricted location-share records with explicit expiry.

**Sprint 4.3 — Calls**

- [ ] Complete incoming-call, missed-call and history UX.
- [ ] Verify group-call participant lifecycle and controls.
- [ ] Verify audio/video recovery and network interruption.
- [ ] Verify call-quality and reconnect feedback.
- [ ] Evaluate screen share only against existing RealtimeKit capability and Android consent/service lifecycle.
- [ ] Verify call cleanup, webhooks and notification routing.

**Provider:** preserve existing Cloudflare RealtimeKit integration. No replacement calling SDK.

**Sprint 4.4 — E2EE architecture and implementation**

- [ ] Select and document a protocol through a formal security/library qualification.
- [ ] Review direct and group designs, device identity and recovery.
- [ ] Reconcile live-only key tables/RPCs into tracked migrations.
- [ ] Validate all four configured APK ABIs and min SDK 26 in an isolated prototype.
- [ ] Implement authenticated identity/device verification and key-change alerts.
- [ ] Implement direct/group key lifecycle and attachment ciphertext transport.
- [ ] Implement membership-change rekeying and secure recovery.
- [ ] Add interoperability, adversarial and independent security review.
- [ ] Keep E2EE disabled/unclaimed until all gates pass.

**Acceptance:** two-account and multi-device tests show reliable delivery and authorization; encrypted content is unreadable server-side and decryptable only by intended trusted devices; identity changes and revocation are safe. If not completed, the UI and README must continue to state that E2EE is unavailable.

### Milestone 5 — Notifications, trust, privacy and performance

**Sprint 5.1 — Notifications**

- [ ] Verify every event trigger and preference gate.
- [ ] Verify post reaction/comment push grouping and queue creation.
- [ ] Apply/test friend request and group invitation push migration after migration gate.
- [ ] Verify data-only FCM foreground/background behavior.
- [ ] Verify notification-shade deduplication and deep-link resolution.
- [ ] Verify missed-call, Story, birthday, mention and social event routing.
- [ ] Verify token retry, rotation and cleanup.

**Sprint 5.2 — Moderation and safety**

- [ ] Complete reporting/review/appeal for every content class.
- [ ] Preserve existing block/restrict semantics.
- [ ] Add moderation audit trails and protected admin controls.
- [ ] Define rate/abuse controls for new publishing and messaging operations.

**Sprint 5.3 — Privacy/security**

- [ ] Audit RLS, table grants, RPC ownership and function execution grants.
- [ ] Audit Storage, signed URLs and object cleanup.
- [ ] Verify suspended/deactivated/deletion-pending account behavior.
- [ ] Verify block/restrict and profile-lock enforcement across all new features.
- [ ] Review notification payloads and device/session revocation.
- [ ] Evaluate leaked-password protection with a separate signup/recovery regression plan.

**Sprint 5.4 — Performance**

- [ ] Measure cold/warm startup, Feed, inbox, search and media.
- [ ] Measure p50/p95 query and interaction latency.
- [ ] Inspect query plans and add evidence-based indexes.
- [ ] Measure Realtime event/reconnect recovery under concurrency.
- [ ] Profile memory, decoding, video player release and network usage.
- [ ] Measure worker throughput and retry behavior.
- [ ] Establish realistic capacity/load-test baselines; do not claim production scale without results.

**Acceptance:** notification events route correctly; security review has no unresolved release blockers; measured performance targets are documented and regression-tested.

### Milestone 6 — Consolidated testing and release

**Sprint 6.1 — Automated verification**

- [ ] Pass JVM and Compose UI suites.
- [ ] Pass repository and Deno function suites.
- [ ] Pass SQL security/authorization invariants.
- [ ] Verify migration replay and live schema.
- [ ] Verify notification, media, calls and update-publisher tests.

**Sprint 6.2 — Two-account acceptance**

- [ ] Auth, MFA and session revocation.
- [ ] Friend/follow/block/restrict and profile lock.
- [ ] Feed, posts, comments, sharing and audience.
- [ ] Stories, Highlights and Reels.
- [ ] Groups, Pages, Events and Marketplace.
- [ ] Direct/group messaging, receipts and disappearing messages.
- [ ] Attachments, voice, calls and E2EE (only if enabled).
- [ ] Push notifications, deep links and preferences.
- [ ] Moderation, deletion and cleanup.

**Sprint 6.3 — Physical-device acceptance**

- [ ] Test current signed APK on supported Samsung Galaxy S24 and Motorola Edge 50 devices where available.
- [ ] Test app lifecycle, permissions, network interruption, media playback and call interruption.
- [ ] Test light/dark, accessibility, large fonts, landscape and foldable layouts.
- [ ] Record sanitized pass/fail evidence and exact APK/source version.

**Sprint 6.4 — APK release**

- [ ] Build universal and ABI-specific APKs.
- [ ] Verify package, signing, version, integrity and update manifest.
- [ ] Verify in-app updater confirmation, installation and rollback/error handling.
- [ ] Verify Crashlytics with controlled non-sensitive test events.
- [ ] Publish approved release.
- [ ] Record commit SHA, workflow/run, artifact version and remaining limitations.

**Acceptance:** all release-blocking automated and manual tests pass; no unsupported feature/security claims; artifact and backend state map to the exact documented source.

### 5.1 Milestone dependencies

| Milestone | Depends on | Must not bypass |
|---|---|---|
| M0 Stabilization | Current codebase and live schema audit | Build/test truth; migration reconciliation |
| M1 UX | M0 baseline | Existing working routes and privacy |
| M2 Social | M0 and shared M1 patterns | Migration and media authorization |
| M3 Community | M0, M1 and social identity/content foundations | RLS, membership and moderation |
| M4 Messaging | M0, messaging foundations and M1 UX | Existing message/call lifecycle; protocol qualification |
| M5 Platform quality | M0–M4 feature contracts | Security review and evidence-based metrics |
| M6 Release | All prior milestones | Full build, backend and device acceptance |

### 5.2 Milestone completion and confirmation gate

Work on **one milestone at a time**. At its completion, provide the changed files, implementation summary, backend/schema status, tests/build results and remaining blockers. Then stop for owner confirmation before beginning the next milestone.

A task is not marked complete merely because code was written. Mark implementation complete only when the required source and backend integration exist; keep build, live-account and device acceptance unchecked until actually performed.

---

## 6. Detailed implementation checklists and status

The following task-level checklists are retained from the previous master plan to preserve their completed work, outstanding items and historical evidence. They are subordinate to the seven-milestone roadmap above: do not repeat a completed task merely because it appears in more than one roadmap view. Update the relevant checkbox immediately when new evidence is obtained.

### Existing detailed checklist — Foundation, authentication, profiles and design system

- [x] Establish native Kotlin/Jetpack Compose Android project, Gradle configuration, app identity, launcher resources and Java 17 toolchain.
- [x] Integrate Supabase Auth, PostgREST, Storage, Realtime and Edge Functions clients.
- [x] Integrate Firebase Messaging/Crashlytics and Cloudflare RealtimeKit dependencies.
- [x] Implement email registration, email/password login, email confirmation callback, password recovery and password update.
- [x] Implement required registration fields, DOB validation, worldwide country list, phone number parsing and duplicate email/mobile checks.
- [x] Restore authenticated Supabase sessions on app launch and keep users signed in until explicit logout.
- [ ] **DEFERRED BY OWNER — DO NOT IMPLEMENT until the owner explicitly reopens phone authentication.** Implement real mobile OTP registration and verification with provider, rate limits, expiry, resend cooldown and server-side verified-phone enforcement.
- [ ] **DEFERRED BY OWNER — DO NOT IMPLEMENT until mobile OTP is reopened.** Keep mobile-number recovery unavailable while mobile OTP remains deferred; revisit both together only when the owner reopens phone authentication.
- [x] Add an Android Keystore AES-GCM SessionManager with isolated encrypted session slots, encrypted saved-account metadata and transparent migration of the existing Supabase URL-scoped session.
- [x] Add account management in Settings to add an account slot, switch saved accounts and remove saved sessions without deleting server-side account data.
- [x] Serialize FCM device registration/removal with account switching and logout; require server confirmation before switching or clearing a registered device.
- [x] Add a saved-account picker on the signed-out login screen so users can return to a previously saved account before signing into a newly added one.
- [x] Implement secure multi-account add/switch/remove with encrypted local session storage and isolated account-scoped preferences.
- [x] Implement opt-in Supabase Auth TOTP enrollment with QR provisioning, manual secret fallback, challenge verification, factor removal and backup authenticator enrollment.
- [x] Gate authenticated app entry on Supabase Auth assurance level; fail closed when the MFA status check cannot be completed.
- [x] Enforce verified-factor AAL2 at the database/API boundary using the PostgREST pre-request hook, covering direct table requests and SECURITY DEFINER RPCs; add matching Storage and Realtime restrictive RLS policies.
- [x] Enforce current-session existence for authenticated PostgREST requests, Storage and Realtime; reject revoked/expired session JWTs before protected NEXO data access.
- [x] Add active Supabase Auth session inventory, per-session revoke, current-session protection, refresh-token cascade revocation, linked push-device deactivation and security-event audit entries.
- [x] Add registered notification-device listing/removal, sign-out-of-other-sessions action, and security alerts for new-device registration and revoked sessions.
  - [x] Make the database-audit repository propagate coroutine cancellation while retaining a safe recoverable result for ordinary read failures; add JVM coverage for cancellation, limit clamping and failure messaging.
  - [x] Make notification-preference load, quiet-hours and boolean-update RPC wrappers rethrow coroutine cancellation; add JVM coverage for cancellation, success and safe ordinary-failure results.
  - [x] Make profile-post and legacy feed reads propagate coroutine cancellation, including optional comment-media signed-URL hydration, with JVM regression coverage for success, failure and cancellation.
- [x] Enforce MFA assurance and active-session checks in the privileged nexo-call-session Edge Function before issuing call credentials.
- [x] Implement `supabase/tests/security_integration_test.ts` for TOTP enrollment/challenge, AAL2 enforcement, individual session revocation and revoked-token rejection across PostgREST, Storage, Realtime and calling.
- [ ] Run the live security integration suite in CI using dedicated non-production credentials and verify the complete pass result.
  - [x] Extract and unit-test the Android AAL1/AAL2 challenge decision; CI runs the JVM test suite.
  - [x] Extract and Deno-test the calling Edge Function's fail-closed MFA gate and active-session gate.
  - [x] Deploy the updated `nexo-call-session` Edge Function with its tested security module; deployed version 12 with JWT verification enabled.
  - [x] Add a rollback-only SQL integration suite for live-session rejection, current-session revocation protection, least-privilege session RPC grants, and restrictive MFA/session policies on public, Storage and Realtime surfaces; executed successfully against the connected Supabase project.
  - [x] Add a live Supabase integration test that enrolls/verifies TOTP, checks AAL1 rejection by PostgREST/Storage/calling, challenges to AAL2, revokes a second session and verifies rejection of its still-unexpired token.
  - [x] Extend the live integration test to verify Realtime presence subscription/publish succeeds at AAL2 and fails for AAL1 and revoked sessions; also verify revoked Storage and calling access are rejected.
  - [ ] Configure a dedicated non-production Supabase test account in GitHub Actions Secrets (NEXO_SECURITY_TEST_SUPABASE_URL, NEXO_SECURITY_TEST_PUBLISHABLE_KEY, NEXO_SECURITY_TEST_EMAIL, NEXO_SECURITY_TEST_PASSWORD) and run the live integration test in CI.
- [x] Add an opt-in live two-account social/messaging Deno integration suite using separate authenticated publishable-key clients; cover friendship, follow, direct-message delivery, reactions, replies, edits, deletion, disappearing-timer scheduling and block/restrict enforcement. The suite uses uniquely tagged test messages and cleanup on exit; it does not use a service-role key.
- [ ] Configure two dedicated non-production test users in GitHub Actions Secrets (`NEXO_SOCIAL_TEST_ACCOUNT_A_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_A_PASSWORD`, `NEXO_SOCIAL_TEST_ACCOUNT_B_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_B_PASSWORD`) alongside the existing security-test project URL/publishable-key secrets, then run both live integration suites in CI. The test resets the friendship/follow/block/restriction state between these two dedicated accounts, so never configure personal or production accounts.
- [x] Implement own/member profile data, avatar/cover upload, edit profile and basic privacy settings.
- [x] Implement friend/follower/following lists, profile timeline, media gallery, photo albums and featured profile items.
  - [x] Add privacy-scoped local search to My Friends and the member-profile Friends/Followers/Following dialog. Both filter only already-loaded, privacy-authorized rows by first/last/full name, username, city and hometown; Load more expands the searchable set and switching member-list type clears its query. My Friends has four JVM and three Compose tests; the extracted member-profile dialog has two Compose search/pagination tests in source. Runtime execution remains pending.
- [ ] Add profile lock, pinned posts and complete Friends/Photos/Videos/Reels/Details profile sections with consistent authorization.
  - [x] Add the profile-lock setting and enforce it across member profile details, friend lists, profile/cover media, timeline posts, albums, stories and Reels authorization.
  - [x] Complete the existing Friends, Photos, Videos, Albums and About sections for own and other-member profiles, respecting profile and friend-list visibility.
  - [x] Add one secure pinned post per profile, owner-only pin/unpin actions, pinned-first timeline ordering and privacy-filtered pinned-post lookup.
  - [x] Add a profile-scoped Reels RPC and vertical playback section on own and other-member profiles; server filtering enforces profile lock, blocks, relationship visibility and post audience before signed media URLs are issued.
  - [x] Add Compose UI coverage for profile pin/unpin actions, Reels privacy-safe empty state, and thrown-loader retry recovery for Reels and timeline (source contains 6 profile UI tests; execution is still pending CI/device verification).
  - [x] Add an explicit defense-in-depth profile-lock gate to `nexo_posts_get_member_profile`; the RPC now calls `nexo_profile_lock_blocks_view` before returning timeline rows, including public posts. The shared `nexo_posts_can_view_post` helper already enforced profile lock on each returned post, so no exploitable timeline bypass was confirmed. Applied migration `20261205095850_nexo_profile_timeline_lock_enforcement` and added two-account acceptance coverage for owner visibility and non-friend denial with an automatically cleaned public-post fixture.
  - [x] Extend the dedicated two-account Deno suite to verify owner, accepted-friend, non-friend and blocked-user profile-lock access across profile details, timeline and pinned-post lookup. The test snapshots/restores the owner's privacy and existing pinned post and immediately cleans up its unique public posts.
  - [ ] Run live owner/friend/non-friend/blocked-user profile-lock, pinned-post and Reels authorization acceptance with dedicated non-production accounts.
- [x] Create the first shared NEXO theme foundation with semantic colors, spacing/radius tokens, Material 3 light/dark schemes, section headers, cards and loading/empty/error primitives in NexoDesignSystem.kt.
- [x] Extract a shared NEXO design system: semantic color tokens, typography, spacing, shapes, elevations, surfaces, buttons, avatars, dividers and common state components in NexoDesignSystem.kt.
- [ ] Migrate the app shell and every existing screen to shared design tokens without changing backend behavior.
  - [x] Apply the shared type scale and semantic theme to the application shell; add a persistent NEXO top bar with drawer, Search, Messages and Notifications actions.
  - [x] Migrate the Home composer to shared surface, spacing, shape and divider tokens.
  - [x] Migrate member avatars in Friends, Discover, Groups and Notifications to the shared privacy-aware avatar component.
  - [x] Migrate standard cards in Friends, Discover, Groups, Notifications, Settings and own/member profile sections to the shared NexoSurfaceCard, including semantic unread/error/success variants.
  - [x] Replace direct Material Card/Button/OutlinedButton/TextButton/Divider primitives in active screens with the shared NEXO wrappers; a repository-wide source search finds the underlying Material primitives only inside `NexoDesignSystem.kt`.
- [x] Migrate standard icon-only navigation and screen actions to `NexoIconActionButton`, including Alerts badge, Messages/Groups/Friends, notifications, profile/legal back, story navigation, album/media viewer, and Chat header/search/upload/send actions. The shared component enforces a 48dp minimum target, accessible label and optional accessible loading/progress state. Remaining direct `IconButton` controls are specialized sticker/audio/video playback controls; current Chat and video-player raw call sites were inspected and intentionally retained.
- [x] Convert comment- and content-moderation report cards to `NexoSurfaceCard`, preserving their surface-variant color, medium shape and 1dp card elevation.
- [x] Migrate the remaining raw Material TextButton actions in Messages call-history (refresh, open chat, close) and Stories (reaction and owner view-count) to `NexoTextButton`; retain their existing callbacks, enabled states, custom padding and reaction semantics.
  - [x] Migrate common screen-level spacing and remaining direct typography overrides to shared NexoSpacing/NexoTypography tokens across the app shell, feed, stories, authentication, legal, friends, discovery, groups, channels, inbox, notifications, settings, privacy, profiles, Messenger, QR, MFA, media viewer and short-video screens; source-only commits are recorded in EXECUTION_LOG.md.
  - [ ] Compile the consolidated source, run JVM and Compose UI suites, and complete the visual/accessibility re-audit of legal and contextual surfaces. Do not mark this verification complete until a real build/test result is available.
  - [x] Add full-slot `NexoTextButton` and migrate dialog/inline text actions across authentication, QR, feed, friends, groups, channels, chat, inbox, profile, settings, MFA, privacy, stories and short-video screens.
  - [x] Extend shared filled/outlined action components with compact padding, custom colors and loading-aware disabled states; migrate Friends/Discover action rows and pagination.
  - [ ] Run the Codespaces JVM build and Android emulator Compose UI suite for this shared-control migration.
- [x] Align mobile top bar, bottom navigation and drawer into one Facebook-inspired navigation system: top-bar Search/Messages/Alerts, bottom Home/Friends/Videos/Groups/Profile, and drawer Discover/Channels/Profile/Messages/Alerts/Settings. The obsolete duplicate `Tab.More` route remains removed by design.
  - [x] Render the root NEXO navigation bar once from the app-shell Scaffold; remove the duplicate centered Material toolbar and keep contextual chat/member/legal/privacy headers separate.
- [x] Add adaptive tablet/foldable/landscape navigation and layout behavior.
  - [x] Add a NavigationRail at widths of 600dp and above, hide the phone bottom bar in expanded layouts, and preserve Search/Messages/Alerts in the top bar.
  - [x] Add centered responsive max-width content to Home, Friends, Discover, Groups, Channels, Inbox, Notifications, Settings, Privacy, own Profile and member Profile; add a reusable width modifier.
  - [x] Add an adaptive two-pane profile layout at 840dp: profile tabs/timeline/media remain primary and Featured content moves to a side pane; compact layouts preserve Featured-first stacked order.
  - [x] Add lifecycle-aware Jetpack WindowManager posture observation at the app root; classify book/tabletop/flat postures and expose hinge dimensions through a shared CompositionLocal. Profile two-pane layouts now activate from 560dp in book posture and reserve the hinge width as the pane gutter. Add eight JVM tests for posture classification, book/flat breakpoints and hinge-gap sizing.
  - [x] Add tabletop-specific short-video placement: keep the snap-scrolling video viewport in the upper pane and show the selected creator/caption in the lower pane, separated by at least the reported hinge height.
  - [x] Add exact hinge-boundary positioning tests for book posture (559/560/561dp) and flat posture (839/840/841dp), plus exact hinge-gap and tabletop/non-separating behavior. The adaptive Compose layout now calls the same tested inclusive-breakpoint helper.
  - [x] Add Compose UI coverage at 560dp proving a separating book hinge uses the two-pane layout while a flat window at the same width remains stacked.
  - [x] Implement an adaptive two-pane Groups layout using the real My groups and pending-invitations content; compact screens retain the existing filter-chip navigation.
- [ ] Add shared skeleton, empty, error, retry, confirmation, modal, snackbar/toast and media-loading patterns.
  - [x] Add reusable list-row and post-card skeletons, media loading placeholder, retryable error state, confirmation dialog and Snackbar host; apply skeletons to Home, Friends, Groups, Inbox and Notifications, and shared media loading to Home/profile gallery.
  - [x] Add the shared Snackbar host to the app shell and route the two MFA sign-out error messages through it; migrate the remaining screen-specific Toasts and modal patterns.
  - [x] Apply shared loading, empty and retryable error states to Channels and publisher loading, Group member loading, Discover friend requests/member search, Settings notification preferences, and the Contact QR generation/retry dialog.
  - [x] Extend shared loading/retry states and cancellation-safe fetch handling to the other-member profile and member Friends/Followers/Following dialog; failed initial loads and later-page loads show retry actions while preserving already loaded rows.
  - [x] Give the Featured profile manager a dialog-local loading label and retryable candidate-fetch error, separated from add/remove/reorder action errors.
  - [x] Give Discover friend-request reads and member search their own loading/error/retry states, distinguish fetch failures from empty results, preserve already loaded rows on pagination errors, and propagate cancellation through repository and screen coroutines.
  - [x] Extend Privacy Settings shared loading/error/retry states to the custom friend-list audience, restricted members and blocked members; propagate cancellation and never display failed fetches as empty lists.
  - [x] Replace the profile Reels spinner with the shared loading state and add a visible, high-contrast loading label to the full-screen Videos surface.
  - [x] Extend shared loading/retry states to profile timeline, Photos/Videos gallery, album listing and album-photo detail, Featured profile content and the admin comment-moderation queue; use shared empty states for album and moderation results. Existing retry in-flight guards are preserved.
  - [x] Migrate the initial Privacy Settings load to shared loading/error/retry UI; retry reuses the same loader and propagates coroutine cancellation rather than swallowing it.
  - [x] Propagate coroutine cancellation in Privacy Settings custom-audience, blocked/restricted list, unblock/unrestrict and save operations; action cleanup still runs in `finally`.
  - [x] Apply shared loading, empty and retry states to the Reels comment dialog and the video-share conversation picker; failed conversation/comment loads now have an in-dialog retry path.
  - [x] Migrate Edit Profile's initial profile load to the shared loading and retryable error components; retry re-runs profile and photo loading without altering upload/save behavior.
  - [x] Apply the shared media-loading placeholder to voice messages and add retry to failed message-gallery signed-URL loads; preserve existing attachment authorization and playback behavior.
  - [x] Extend shared retryable loading/error states to Chat conversation albums, album items and shared-media gallery. Keep failures scoped to each dialog, propagate cancellation, preserve partial gallery results with an in-place retry, and use the accessible media placeholder for message-image loading.
  - [x] Apply shared loading/error/retry states to Chat's message-forward destination picker and initial message loading; a failed contacts/conversations query is no longer presented as an empty result and can be retried in the open dialog.
  - [x] Give the Channel Publishers dialog a cancellation-safe member reload and retry state; keep member-fetch failures separate from promote/remove action failures and prevent a failed fetch from appearing as an empty member list.
  - [x] Make the Group Management dialog's members, pending invitations and friend candidates load as one retryable state; distinguish read failures from action errors, propagate cancellation, and never present a failed friends fetch as an empty invite list.
  - [x] Split Notifications screen initial-load, pagination and action errors; load-more now has its own visible retry even when earlier pages are present, all loading flags reset in `finally`, read/delete actions surface failures, and realtime channel cleanup runs in `NonCancellable` teardown. Added three injectable Compose tests for initial-load retry, pagination retry and mark-all-read failure.
  - [x] Give both the general Reels feed and profile-scoped Reels section a separate older-page error state and same-page retry; failed pagination keeps already-loaded videos, does not trigger an automatic retry loop, and uses the shared loading/error/empty components. Two Compose tests cover the shared pagination retry action and loading state.
  - [x] Restore the complete Profile Albums photo grid, per-photo cover/reorder/remove actions and create/edit audience dialog. Keep album-list and album-item loading/error/empty states distinct, route each Retry to its own loader, and ensure upload/save cancellation always cleans temporary files and resets in-progress flags.
  - [x] Route cover, reorder, remove-photo and delete-empty-album mutations through a shared in-flight guard with cancellation-safe cleanup and visible failures; disable conflicting controls while mutations run. Keep mutation errors separate from album/list read errors so the shared Retry control only reloads the failed data.
  - [x] Add destructive confirmations before removing a photo file from an album or deleting an empty album; explicitly state that photo-file removal is permanent and preserve refresh/error behavior.
  - [x] Separate profile media gallery first-page, next-page and media-open failures; use a same-offset pagination retry and hide the duplicate Load more button while an older-page error is visible. Add an injectable page loader and Compose regression coverage for preservation of loaded items and same-page retry.
  - [x] Separate Featured profile read, candidate-read and mutation errors; suppress the empty-profile state when the initial read fails, use the correct retry for each data source, and route add/remove/reorder through one cancellation-safe in-flight guard. Add Compose tests for initial-read retry and mutation failure/retry.
  - [x] Separate profile timeline first-page, older-page and action errors; preserve visible posts after pagination failure, retry the same offset, and suppress the duplicate Load more action until retry succeeds. Add a Compose regression test for the 20→20 same-offset retry.
  - [x] Make all asynchronous Comment Moderation handlers cancellation-first so a cancelled queue load, moderation decision or report action propagates instead of being displayed as a service failure; preserve the existing recovery messages.
  - [x] Split Comment Moderation first-page, older-page and review-action errors. Preserve existing report rows on pagination failure, replace Load more with a same-offset Retry, and refresh the queue only after a successful review transition. Add injectable page/review actions and two Compose regression tests.
  - [x] Split Reels Comments dialog first-page, older-page and comment-action errors. Preserve already-loaded comments after pagination failure, replace Load older with a same-cursor Retry, and keep reaction/send failures separate from read retries. Add injectable page/reaction/send actions and two Compose tests.
  - [x] Make Auth, Edit Profile, MFA/security and other-member profile suspend action handlers cancellation-first; preserve each existing error message and `finally` cleanup rather than converting screen cancellation into a normal request failure.
  - [x] Preserve cancellation during group member profile enrichment while keeping ordinary missing/unavailable profile data optional and displaying a generic member row.
  - [x] Make Settings notification-preference loads, boolean saves and quiet-hours updates cancellation-safe; share one quiet-hours save path, surface thrown failures, and always clear loading/saving indicators in finally.
  - [x] Remove cancellation-swallowing `runCatching` wrappers from all eight ProfileAlbumsRepository suspend operations; signed-URL best-effort work also rethrows cancellation. Ensure multi-photo album upload and album create/update dialogs always clean up cached files and reset in-progress state in `finally`.
  - [x] Propagate cancellation from Story creation submission instead of showing it as a normal publish error; add a Compose regression test that cancellation clears the saving state and permits retry.
  - [x] Preserve cancellation when loading signed author-photo URLs in the feed; private-media lookup remains optional on ordinary failures.
  - [x] Make the default Supabase session migration propagate cancellation from legacy-session load and delete calls; keep synchronous encrypted JSON decoding corruption recovery unchanged.
  - [x] Close the previously active Supabase client in `NonCancellable` cleanup after account-slot activation, so a cancelled account-switch coroutine does not leak the old client's resources.
  - [x] Make automatic APK update checks and downloads cancellation-aware: check cancellation between 64 KiB download chunks, remove the temporary `.part` file on cancellation/failure, disconnect HTTP connections, and rename only after integrity/signature/package/version validation.
  - [x] Make all 29 `PostsRepository` Result operations cancellation-aware, including feed preferences, post/repost, reactions, comments/replies, reporting/moderation, drafts and attachments; preserve the existing labeled early return in cursor comment pagination.
  - [x] Make all ShortVideoRepository feed/member-video/report Result operations cancellation-aware; best-effort video signed-URL enrichment rethrows cancellation.
  - [x] Make all three ProfilePinRepository and all five ProfileFeaturedRepository Result operations cancellation-aware; Featured signed-media lookup remains best-effort without swallowing cancellation.
  - [x] Propagate cancellation through Story media upload, metadata registration and best-effort storage cleanup while retaining temp-file deletion in `finally`.
  - [x] Preserve cancellation through system-announcement permission checks and publication rather than reporting a cancelled permission lookup as `false`.
  - [x] Propagate cancellation through Channels screen loading/create/follow/leave, all Friends screen read/relationship/message/photo-signing boundaries and Contact QR code load/resolve/rotate/revoke actions; synchronous scanner launch errors remain ordinary errors.
  - [x] Make Presence channel cleanup run in `NonCancellable` cleanup sections; rethrow cancellation from subscription, last-active updates/reads and heartbeat work.
  - [x] Preserve cancellation in MFA session gating, foreground presence shutdown, logout cleanup and recovery-password updates; remove notification-badge Realtime channels in `NonCancellable` cleanup.
  - [x] Gate all group-management data-dependent lists behind the shared load state and retry failed member/friend/invitation reads; disable edit and invitation-policy actions during reload and propagate cancellation through changes.
  - [x] Preserve coroutine cancellation across the main Groups screen's group/invitation reads, private avatar URL hydration, invitation responses, group creation and leave actions.
  - [x] Make the shared media-loading placeholder accept surface/indicator colors and optional visible status text; use it for immersive post image/video loading and the Reels feed/player, with accessible progress descriptions and a UI regression assertion.
  - [x] Replace the Stories strip's custom loading row with the shared loading state; use shared loading and accessible list-row skeletons for MFA factor, active-session and registered-device reads.
  - [x] Add a compact shared `NexoInlineProgressIndicator` with a spoken progress description for in-place actions; use it for Discover friend-request and relationship updates and add a Compose accessibility regression test.
- [x] Route Group leave confirmation through `NexoConfirmationDialog` with destructive styling, loading lock and disabled dismissal; add a Compose regression test that both confirm and cancel remain disabled during an in-flight action.
   - [x] Route Reel deletion through `NexoConfirmationDialog`; add an optional error slot to the shared component with polite live-region semantics, preserve the permanent-delete warning, destructive styling, in-flight dismissal/action lock and retry callback, and assert the error semantics in Compose UI coverage.
- [x] Migrate MFA factor removal, session revocation, notification-device removal and sign-out-other-sessions prompts to the shared destructive confirmation component; preserve all warnings/RPC behavior and use its shared in-flight lock.
- [x] Migrate Settings local saved-account removal and logout prompts to the shared destructive confirmation; keep logout confirmation open/locked while sign-out runs and dismiss it on completion/error.
- [x] Extract and test the channel publisher role action: removing a publisher now requests confirmation, while promoting a subscriber remains direct; disable both actions during a role update.
- [x] Add shared destructive confirmation before removing a group member; retain promotion/demotion as separate actions, and test that the Remove button only requests confirmation and is disabled while the group manager is busy.
- [x] Require shared destructive confirmation before revoking a pending group invitation; keep invitation access unchanged until confirmation and test the action's confirmation-routing/busy-state behavior.
- [x] Require shared destructive confirmation before removing a channel publisher's posting access; retain direct Promote actions and refresh publisher membership after role changes.
- [x] Route feed-preference reset and comment deletion through `NexoConfirmationDialog`; retain original warnings/callbacks and lock comment deletion while saving, with cancellation-safe `finally` cleanup.
- [x] Migrate other-member profile Unfriend and Block prompts to `NexoConfirmationDialog`; keep prompts visible and locked during requests, then close on completion while preserving direct Unblock behavior.
- [x] Make shared primary, outlined and text action buttons announce a `Loading` state while disabled for an in-flight request; add a Compose semantics regression test for all three button variants.
 - [x] Add shared `NexoInlineError` with polite live-region semantics and use it for Reel edit, short-video comments/share/reports, comment/content moderation and Featured management action failures; add Compose assertions for the shared error and Reel edit/delete error announcements.
- [x] Add a Compose regression test that renders a shared primary action at 200% font scale and verifies it remains displayed, has a click action and invokes its callback.
- [x] Replace raw in-place spinners in Chat (search/send/attachment/report/timer/theme), Messages (report/call-history pagination) and Settings (logout/app update) with accessible shared progress indicators; retain full-screen/list loading patterns where appropriate.
- [x] Reuse the shared accessible progress component for feed story/repost/share, comment edit/submit/delete and attachment preparation; use shared full-width loading for share destinations/comments; migrate member restrict/unblock, report review, album save and short-video send/share/repost/report actions.
- [x] Migrate older-message pagination, notification pagination and other-member profile relationship/friend-list progress states to the shared accessible indicator; remove the unused auth-screen spinner import.
- [x] Migrate Story publish, private-reply send and Story deletion buttons to the shared accessible progress indicator; all audited screen/dialog files now use shared in-place progress instead of raw screen-level spinners.
- [x] Migrate the initial session-restore screen to `NexoLoadingState` and remove obsolete spinner imports from MFA screens; add a Compose regression assertion for the session-restoration message.
- [x] Add `NexoLinearProgressIndicator` with accessible task descriptions and indeterminate-progress semantics; migrate quiet-hours saves, post-media loading and messaging privacy/read-receipt refresh/save progress to it, with a Compose regression test.
- [x] Add the caller's loading message as the shared `NexoLoadingState` progress-bar accessibility description; assert both the visible message and progress semantics in Compose.
- [x] Mark shared app-shell snackbars as polite live regions and add a Compose assertion that snackbar messages expose the LiveRegion semantic.
- [ ] Extend the shared loading/empty/error/retry/confirmation/Snackbar patterns to every remaining screen and verify cancel/loading states.
  - [x] Migrate the Friends screen's bespoke "No friends yet" layout to `NexoEmptyState`; the shared component accepts optional icon-size/title-style overrides so the original 64dp People icon and titleLarge heading are retained. Commits: `f2a202f16afb17ba74f4523d1b30f2316e0ef213`, `d99731e1b963ace03e68c51e002d64660bf93e33`.
  - [x] Migrate the Home feed's scope-specific empty result from a screen-owned Column to `NexoEmptyState`, preserving its scope-specific title and explanation. The shared component's `expandToFill=false` mode keeps the content at natural list-item height; the existing surface card and feed state logic remain unchanged. The feed uses its original bodyMedium/SemiBold title treatment. Compose source coverage asserts compact rendering, title heading semantics and explanation.
- [x] Route Friends list failures, message-request block/decline failures and non-blocking Story view-tracking failures through `NexoInlineError` polite live regions; preserve Friends error-container contrast, message-request success feedback and Story's secondary-color warning. Add Compose assertions for all three announcements.
  - [x] Convert the remaining Settings logout/quiet-hours/update/announcement, Messaging Privacy, MFA factor/device, Discover member-action, and Contact QR/Profile/Feed action error labels to `NexoInlineError` while preserving existing success states and recovery callbacks.
  - [x] Standardize Group Management, Channel Publisher management, Edit Profile, and Notifications mutation errors with `NexoInlineError`; preserve their existing dialog state, data refresh, and retry behavior.
  - [x] Replace Settings logout, quiet-hours, app-update and announcement errors; Messaging Privacy audience/read-receipt errors; and MFA factor/challenge/device errors with the shared polite live-region error component.
  - [x] Replace Home feed/story/media, Contact QR, profile timeline and Featured action errors with `NexoInlineError`, preserving existing operation and retry behavior.
  - [x] Convert Home feed repost, post-to-conversation share, post-edit and comment read/page/action error labels to `NexoInlineError`, so asynchronous failures are announced as polite live-region updates without changing existing recovery callbacks.
  - [x] Use the shared polite live-region error component for Story-share, Story-create, Reel-create and profile-album mutation failures; add a Story publish failure → retry → success Compose regression that asserts the announcement and preserves the caption.
  - [x] Show channel-creation request failures inside the still-open dialog as polite inline errors, preserve the channel name/description draft, clear the request error on edit and allow a retry; add a Compose failure → retry → open-channel regression.
  - [x] Show group-creation backend failures in the still-open dialog as polite inline errors, preserve the draft, clear the error on edit and permit resubmission; add a Compose failure → retry → success regression.
  - [x] Clear previously selected private album items immediately when switching profile albums; keep the new album's load/error/retry scoped to its own ID and add a Compose loading → failure → retry regression.
  - [x] Split Groups and pending-invitation fetches into independent loading/error/retry states in compact and two-pane layouts, so one failing read cannot hide the other successful list or create a false empty state; add two Compose partial-failure/retry regressions.
- [ ] Add accessibility semantics, touch target, focus order, dynamic text scaling and contrast checks to the shared component system.
  - [x] Give shared legal text links a minimum 48dp touch target and labelled Button semantics; assert role, action label and target dimensions in Compose UI tests.
  - [x] Make the keyboard focus-order regression start from an explicit FocusRequester, then verify forward Tab and reverse Shift+Tab traversal across shared actions.
  - [x] Label Chat's sticker-picker action as `Open sticker picker` on a single merged Button node and add a Compose role/label/callback regression.
  - [x] Announce Story viewer media-load errors using the shared polite live-region error component.
- [x] Announce Story reaction and private-reply failures with the shared `NexoInlineError` polite live region; inject the existing repository operations with production defaults and add a Compose failure → announcement → retry → success regression for reactions.
- [x] Expose the Story viewer position as `Story X of Y` to TalkBack; label the final forward action `Close story viewer` because it dismisses the viewer rather than advancing. Add Compose coverage for an intermediate Next action and final Close action.
  - [x] Use the shared single-action `NexoRadioOption` for MFA challenge factor selection; keep the selection control disabled during challenge verification so one factor exposes one radio-button action.
  - [x] Make Profile Privacy Settings choice cards labelled `Role.Button` actions and each audience option one `Role.RadioButton` selectable with a non-clickable visual child; add a Compose regression for card label/role and option selection.
  - [x] Restore the Photos/Videos gallery tile Button roles and photo/video-specific labels/fallback descriptions; restore the member-profile `NexoProfileCount` helper with `Open [label] list` action labels. Both match existing Compose regression coverage.
  - [x] Give inbox conversation rows and call-history rows labelled `Role.Button` actions; convert message-request report reasons to one `Role.RadioButton` selectable and announce report failures with `NexoInlineError`. Add Compose assertions for the conversation, report-reason and call-history actions.
  - [x] Add shared `NexoTextLink` and `NexoRadioOption` controls; convert signup legal links, email/mobile verification methods and country selection rows to one labelled, role-aware action each. Add Compose tests for roles, action labels, selection and callbacks.
  - [x] Give every Settings navigation row a single labelled `Role.Button` action and make its chevron decorative; add a Compose keyboard-navigation test covering Tab/Shift+Tab focus order through a text action, Settings row and primary button.
  - [x] Extend `NexoInlineError` with optional colour/alignment while retaining polite live-region semantics; apply it to the own-profile error card without changing its contrast, and use it for Chat's unavailable image-open handler. Add a Compose regression for the custom presentation.
  - [x] Add accessible progress semantics/descriptions to list/post skeletons and media loading placeholders; add a shared icon-only action requiring a description and enforcing a 48dp minimum target.
  - [x] Announce shared retryable error messages as polite live-region updates so screen readers are notified when a failed load appears; add a Compose semantics regression test.
  - [x] Replace the Chat attachment preview's silent loading label with the shared inline progress indicator and a descriptive task announcement.
  - [x] Add JVM contrast-ratio regression tests for light/dark body and secondary text and primary brand colors (normal-text threshold 4.5:1).
  - [x] Add a Compose UI assertion that the shared icon-action control exposes its accessibility label and meets the 48dp minimum width and height.
  - [x] Add a Compose regression test that verifies shared NEXO body typography grows when system font scale increases from 100% to 200%; test execution remains pending the current-main emulator suite.
  - [x] Mark shared empty-state and section-header titles with Compose heading semantics so TalkBack users can navigate between important content sections; add UI assertions for both shared components.
  - [x] Static source audit of 20 high-traffic screens found no icon actions with a null content description in the inspected IconButton/clickable contexts.
  - [x] Add explicit TalkBack click labels and button roles to clickable Story tiles, profile-album/photo tiles and Featured profile cards; decorative nested icons remain hidden from the accessibility tree.
  - [x] Give the tappable Reels creator name an explicit `Open [creator] profile` click label and Button semantics role; add Compose coverage for role, click action, navigation callback and the generic blank-name fallback.
  - [x] Give Reels Share video conversation destinations a single `Role.RadioButton` selectable action; the visual RadioButton is non-clickable so TalkBack does not encounter duplicate actions. Add Compose tests for radio role, selected state, enabled state and selection callback.
  - [x] Give Messaging Privacy audience choices (`Everyone`, `Friends only`, `Nobody`) one parent selectable with `Role.RadioButton` semantics and a non-clickable visual RadioButton child; preserve the existing enabled/save/rollback behavior. The privacy settings Compose test now asserts the action role and click semantics.
  - [x] Add spoken action labels and Button roles to Home feed author/photo/video/friend targets, Discover and Friends profile rows, Notification cards, and Chat attachment/shared-post/conversation-album entries. Give Chat message long-press/double-tap gestures explicit action labels and convert its report/timer/theme options to single selectable RadioButton semantics. Static source review preserves all original callbacks; Reels creator role/click behavior has two Compose tests.
- [x] Expose notification read/unread status and per-conversation unread count as TalkBack state descriptions on their clickable list rows; add Compose semantics assertions for read/unread notifications and chat rows with 4 unread versus zero unread messages. The test sources are present; runtime execution remains pending.
  - [x] Add a Compose UI test proving Create Story and member Story tiles expose clickable accessibility actions and invoke the expected callbacks.
  - [x] Give the Reels playback canvas one accessible Button action with stateDescription (Playing/Paused) and action labels (Pause video/Play video); add Compose coverage for role, state transitions and click behavior.
  - [x] Give Story reactions descriptive accessible names with aggregate counts and selected-state announcements; prevent repeated reaction RPCs while a selection is saving, and add Compose tests for state/click semantics and disabled state.
  - [ ] Audit focus traversal, TalkBack workflows, large font/window scaling and the remaining screens on devices/emulators.
- [x] Remove obsolete demo-only feed, post-card, avatar and placeholder screen composables from MainActivity.kt after confirming they had no active route references.
- [x] Remove the unreachable Tab.More route that duplicated the Home feed, leaving the actual navigation destinations explicit.
- [x] Add separate Photos and Videos tabs to own and other-member profiles, filtering the existing privacy-authorized media gallery results.
- [x] Add unit/UI test scaffolding for auth state, routing, shared components and profile privacy behavior. Source coverage is in place across auth gate, design-system controls, feed rollback, stickers, notifications, Discover, Stories, Featured profile picker, member-profile route/privacy/actions and owner/non-owner pinning. Execution of the newest Android suites remains separately pending a runnable CI/emulator.
  - [x] Add JVM coverage for the AAL1/AAL2 authentication gate.
  - [x] Add Compose UI tests for avatar fallback/accessibility, disabled loading buttons, shared surfaces, empty/error states, skeleton/media/dialog/Snackbar/adaptive/icon controls; the design-system suite has 22 UI test methods and the profile suite has 7 methods in source. The newest methods have not yet run because GitHub cannot allocate a runner.
  - [x] Add JVM regression tests for light/dark text contrast, optimistic feed reaction/comment rollback and searchable sticker-catalog filtering; tracked app tests now contain 65 methods across 11 classes.
  - [x] Add route-transition and profile privacy/pinning UI tests, including owner/friend/non-friend/blocked-user fixtures. Sixteen Compose test methods now cover owner/non-owner pin visibility, friend/non-friend/blocked relationship actions, approved/private profile visibility, member-profile open/back routing, and existing profile timeline/Reels/Featured retry behavior. Live two-account authorization acceptance remains pending.
  - [x] Add a Compose regression test for the Featured profile picker: an injected candidate loader fails once, the in-dialog retry succeeds, and the empty state replaces the error. Test source exists; execution remains pending CI/emulator availability.
  - [x] Add two Compose Discover regression tests: a failed member search retries to a genuine empty result, and a failed incoming-request fetch retries without showing a false empty state. Test source exists; execution remains pending CI/emulator availability.

### Existing detailed checklist — Feed, composer, reactions, comments and Stories

- [x] Implement authenticated post creation, draft/publish lifecycle, photo/video attachments and audience selection.
- [x] Implement paginated feed scopes: For You/recommended, Latest, Friends and Following.
- [x] Implement Favorites, hide/show-more/show-less feedback, snooze and preference reset.
- [x] Implement Like/Love/Care/Haha/Wow/Sad/Angry post reactions.
- [x] Implement comment creation, editing/deletion and post editing/deletion.
- [x] Implement attributed reposts and sharing posts into conversations.
- [x] Implement text/photo/video stories with 24-hour expiry, audience visibility and viewer tracking.
  - [x] Add retryable media loading, shared accessible media placeholder and cancellation-safe story deletion; keep story visible when marking a view fails. Seven Story Compose UI test methods are now present in source; execution remains pending CI/emulator availability.
  - [x] Add initial/pagination retry and shared loading/empty/error states to the owner-only viewer list; add Compose regression coverage for initial-fetch retry, retaining loaded rows after pagination failure/retry, and hiding the viewer-count action from non-owners. Test execution remains pending CI/emulator availability. 
  - [x] Add the owner-only, paginated `nexo_stories_get_viewers` RPC and owner-only viewer dialog; the two-account Deno suite verifies owner access and rejects viewer/non-owner access. Current-main UI/build and live two-account execution remain pending.
- [ ] Build the full Facebook-style composer: background text posts, feelings/activities, tagging, check-ins, audience presets, scheduled publishing and edit/cancel scheduled posts.
  - [x] Implement six short-text background presets (Sunset, Ocean, Violet, Mint, Rose, Midnight), a live composer preview, a 280-character text-only limit and styled feed/profile cards. Store presentation metadata separately from post content; hydrate it through a visibility-filtered RPC. Add two-account integration assertions for owner access, public-viewer access and blocked-viewer denial.
  - [ ] Implement only after adding versioned post metadata, mention/check-in tables, schedule state and a verified scheduled-publish worker; see [FEATURE_SCHEMA_GAPS.md](docs/FEATURE_SCHEMA_GAPS.md).
- [ ] Add nested comment threads/replies, comment reactions, photo/video/GIF comments, pagination and moderation.
  - [x] Implement one-level threaded replies: comments have a self-referencing parent ID, reply creation accepts only active top-level comments on a post the viewer can access, and the threaded read RPC filters through the same post-visibility policy. Android renders replies indented with a reply target/cancel state.
  - [x] Add seven comment reactions (Like, Love, Care, Haha, Wow, Sad, Angry) through an authenticated-only RPC; enforce post/profile/block visibility, one reaction per member/comment, serialized toggles, viewer-only reaction identity, aggregate counts, RLS with no direct table grants and soft-delete cleanup. Add Android reaction picker, repository hydration and JVM allowlist tests.
  - [x] Extend the two-account integration suite for reaction add/change/remove, invalid-reaction rejection, aggregate identity privacy, direct-table access denial and deleted-comment behavior. Live execution remains pending dedicated non-production test-account secrets.
  - [x] Add a dedicated private `nexo-comment-media` bucket and `post_comment_attachments` table. Authenticated upload/registration and read RPCs verify comment authorship, active reply parents and original post visibility; Storage RLS controls upload, signed reads and deletion. MIME types are JPG/PNG/WebP/GIF/MP4 with a 25 MiB cap. The Android composer supports up to four photo/GIF/video attachments per comment, in server-registered order, hydrates signed URLs, renders images/GIFs inline and opens MP4 with the device video handler.
  - [x] Queue registered media for cleanup when comments or parent posts are soft-deleted. Extend the existing service-role expiry worker to remove queued files/metadata and sweep unregistered objects older than one hour. Worker v9 is active; the existing five-minute cron schedule is active.
  - [x] Add two-account integration-test source for accepted-friend media upload/read, blocked-viewer denial, direct metadata-table denial and soft-delete visibility. Add JVM MIME/size rule tests. Live execution and Android test/build verification are still pending.
  - [x] Extend Android comment composer and repository to select, preview, remove, upload and register up to four attachments per comment using ordered sort slots 0–3. Enforce each file's 25 MiB limit, a 25 MiB combined Android selection budget, resumable private-bucket transfer, cancellation-safe rollback of all uploaded paths and the comment, and JVM selection-limit tests. Extend the Deno integration-test source to verify four ordered attachments and fifth-attachment rejection.
  - [x] Add stable root-thread cursor pagination ordered by `(created_at, id)`. Each page selects up to 20 root comments and returns each selected root with its active direct replies so the page boundary never splits a thread. Feed/profile and Reels comment dialogs use the cursor API and a Load older comments action; the previous offset RPC remains available for backward compatibility.
  - [x] Extract and apply pure request/response cursor validation: `created_at` and `comment_id` must be supplied together, and `has_more=true` must include a complete next cursor. Preserve the server's `(created_at ASC, id ASC)` order and last-root cursor; add nine JVM boundary tests.
  - [x] Add private comment reporting to Home/profile feed and Reels. The authenticated report RPC checks active account, active comment/parent/post, current post visibility and non-self authorship; a unique reporter/comment index prevents duplicate reports. A member can withdraw only their own still-pending comment report.
  - [x] Add a platform-admin-only comment-report listing RPC that uses the existing content-report status/review lifecycle. The report table has RLS enabled with no direct client read/insert privileges; all report access goes through scoped RPCs.
  - [x] Extend the two-account test source for root/reply cursor grouping, next-page continuation, incomplete-cursor rejection, report duplicate/self rejection, direct report-table denial and pending-report withdrawal. Live execution still requires dedicated non-production accounts.
  - [x] Add a Settings moderation panel visible only after the authenticated platform-admin check; admins can filter reports, load more and move comment reports to Under review, Resolved or Dismissed using the existing audited review RPC.
  - [ ] Complete live pagination/reporting acceptance on two devices, and re-run JVM/Compose tests plus APK build on current `main`.
- [ ] Complete share destinations: feed repost, story share and direct/group message share with original-content privacy preserved.
  - [x] Keep attributed feed repost and direct/group conversation sharing on the existing authenticated post/message RPCs.
  - [x] Add a `post_share` Story type that stores only `shared_post_id`, not copied post content/media. A new authenticated RPC checks current source-post access when creating a story; the story visibility helper and expanded feed RPC re-check source-post permissions on every read, so original privacy changes, blocks and soft deletion hide the shared story. Hard-deleting the source cascades the story reference.
  - [x] Add the “Share to your story” action to post menus, optional story caption and audience selector, a distinct Stories-strip tile, attributed original-post preview and “Open original post” navigation back to Home. Add a two-account regression test source and a Compose viewer test.
  - [ ] Run live two-account story-share visibility acceptance and verify current-branch JVM/Compose tests plus APK build.
- [ ] Upgrade feed ranking, ranking explanations, deduplication, optimistic reactions/comments, rollback, refresh and cursor pagination.
  - [x] Surface the backend-provided recommendation reason behind a "Why this post?" action, with links to existing Show more/Show less/Hide/Snooze controls.
  - [x] Add optimistic reaction/comment count updates, per-post in-flight guards, server reconciliation and rollback that does not overwrite newer refreshed state.
  - [x] Make feed and video-feed refresh/pagination loaders cancellation-safe and retryable after thrown exceptions; keep post ID deduplication during feed refresh.
  - [x] Preserve coroutine cancellation in Home story/friends initial loads, friend avatar signing, story refresh after share and post-share destination discovery; always reset the friends-loading flag in `finally`.
  - [x] Replace Home offset pagination with authenticated server-issued keyset cursors across Recommended, Latest, Friends, Following and Favorites. The Recommended cursor carries a fixed ranking timestamp and complete ranking tuple; chronological scopes use (created_at, post_id). The live RPC is present with an empty search_path and authenticated-only EXECUTE (anon/PUBLIC denied), and the three cursor migrations are recorded as applied. JVM and two-account test sources exist; execution remains pending.
- [ ] Add remaining Story creator/viewer features: additional video effects and Story Highlights after migration-history reconciliation.
  - [x] Add an MP4 Story trim-range editor that reuses the existing validated Media3 Transformer export pipeline; upload only the exported segment, preserve the original picker source, enforce the existing 25 MiB upload limit and delete temporary exports in cleanup. Add JVM tests for full-range no-op, exact trim bounds and invalid ranges.
  - [x] Add export-time Story video crop presets (Original, Square, Portrait 9:16, Landscape 16:9), calculating centered normalized crop bounds from source dimensions and orientation. Crop-only exports work without forcing a trim; preserve the original picker file and existing MP4 signature/25 MiB/private-upload checks. Add JVM tests for crop geometry and orientation.
  - [x] Add export-time Story video color effects (Original, Monochrome, Invert) through Media3 RgbFilter effects; allow filter-only exports and validate the effect allowlist before export. Add JVM tests for filter-only edits and unsupported filter rejection.
  - [x] Add adjustable Story video brightness and contrast through Media3 effects, with bounded sliders, filter-only export support, finite/range validation and JVM coverage for each adjustment and invalid values.
  - [x] Add Warm and Cool RGB channel-balance color looks to both Story and Reel video editors through Media3 `RgbAdjustment`; share the effect allowlist, keep filter-only export support and add JVM coverage for the color scales and Story filter selection.
  - [x] Add Story photo Monochrome and Invert filters using Android ColorMatrix rendering into the existing validated JPEG derivative; filter-only photo edits are supported, and the original picker file remains unchanged. Add JVM tests for filter-only edits and unsupported filter rejection.
  - [x] Make story photo/video media loading retryable, share the accessible media placeholder, and prevent view-tracking failures from blocking story display; keep deletion cancellation-safe.
  - [x] Add one-per-member story reactions (Like/Love/Haha/Wow/Sad/Angry), aggregate counts and the viewer's current selection through audience-checked authenticated RPCs.
  - [x] Add private text replies with 1,000-character validation. Replies can be retrieved only by the story owner and each reply's sender; other story viewers cannot read the private thread.
  - [x] Send grouped social notifications to story owners for new reactions and private replies using the existing notification-record RPC; self-interactions do not notify.
  - [x] Add owner-only paginated viewer-list RPC; the RPC rechecks active story visibility and refuses all non-owner callers.
  - [x] Add a clickable view count in the Story viewer, a scrollable owner-only viewer dialog and two-account integration-test source proving a viewer cannot inspect identities.
### Story reactions, private replies and notifications — implemented 5 December 2026

- [x] Add a private `story_reactions` table with one reaction per member/story and an allowlist of Like, Love, Haha, Wow, Sad and Angry.
- [x] Add audience-aware authenticated RPCs to set/remove a reaction and return grouped counts plus the current viewer's selection. The same live story-visibility check is required for every interaction.
- [x] Add private `story_replies` with a 1,000-character limit. The owner may read all replies; each sender may read only their own replies. Replies are not exposed to other story viewers.
- [x] Send social notifications to the story owner for new/replaced reactions and replies through the existing notification-record RPC; self-interactions are suppressed and repeated reaction notifications are grouped.
- [x] Add repository models/RPC methods and Story viewer controls for reactions, private reply composition, sender-only reply history and owner reply preview. The viewer content scrolls to keep the controls usable on smaller screens.
- [x] Add two-account integration-test source for empty/reaction summaries, owner aggregate view, and reply access for sender and owner.
- [x] Add owner-only paginated viewer identities with the same live story/expiry check. Only the story owner can call the viewer-list RPC; the Story viewer opens a scrollable list from its view-count control.
- [x] Extend the two-account integration-test source to prove the owner sees a viewer while that viewer is denied access to the identity list.
- [x] Extend the same isolated two-account test to verify the owner-only viewer RPC enforces a one-row page limit and page offset; the test uses the suite's existing temporary active story and cleans it up with the rest of the fixture.
- [x] Add still-photo Story text overlays (up to 160 characters) and six allowlisted emoji stickers. Render into a JPEG derivative on upload with image-size limits and source-file immutability; add JVM composition and Android Compose/bitmap regression tests.
- [x] Add image crop presets (Original, Square, Portrait 9:16, Landscape 16:9) and 90° rotation to the same photo editor; bake edits into the validated JPEG derivative and cover output geometry with JVM/Android tests.
- [x] Fix Story creator publish-state conditional and move owner Story deletion to the shared destructive confirmation; test the active publish progress label and disabled submit action.
- [x] Extract the private Story-reply send button into a tested accessible control; show its progress description and disable it while the reply RPC/readback is running. The renderer applies source EXIF orientation before user rotation/crop using AndroidX ExifInterface 1.4.2 (stable). The editor preview now changes its frame to match each selected crop ratio and exposes crop/rotation state to accessibility services.
- [ ] Run the two-account Story interaction integration tests, verify notification delivery and privacy on live accounts, and run current-main JVM/Compose tests plus APK build. Video trim/crop and basic photo/video color effects are implemented; additional video effects remain open. Live acceptance and current-main build remain pending.

- [ ] Implement permanent profile Story Highlights with cover selection, ordering and audience controls. Design contract: [STORY_HIGHLIGHTS_DESIGN.md](docs/STORY_HIGHLIGHTS_DESIGN.md). **Blocked before schema/UI implementation:** the 10 December audit finds 114 tracked migration files and 112 live ledger rows: 36 exact version/name matches, 76 mapped version-drift rows, two tracked files without live ledger rows (`posts_foundation` and friend-request/group-invitation push), and zero live-only rows after restoring the original call-lifecycle SQL. The deployment-order reconciliation and isolated non-production replay remain incomplete. See `docs/MIGRATION_RECONCILIATION.csv` and `docs/MIGRATION_ORDER_RECONCILIATION.md`. Do not bypass this gate with direct remote DDL or client-only placeholders.
- [ ] Add automated post/story media validation, upload retry/resume, thumbnail generation and retention cleanup.
  - [x] Use Supabase resumable chunked uploads for Story media, post attachments and comment media. The dedicated Reel picker copy uses a bounded 8 KiB stream reader with cancellation checks; post/comment transfer files are written only to app cache and removed in finally cleanup.
  - [x] Add bounded retry for transient network and retryable HTTP failures to post/comment attachments, Story media, Messenger attachments and conversation-album media. Retries reuse the same private object path and local file across attempts, cap attempts/backoff, fail fast on permanent errors and propagate cancellation; add JVM tests for retry success, permanent failure, exhaustion, cancellation and configuration bounds.
  - [x] Run Home attachment-post draft rollback inside NonCancellable after upload/publish failure or coroutine cancellation; preserve the original failure if cleanup also fails and add JVM regression coverage for cancelled rollback.
  - [x] Check coroutine cancellation before and after every blocking 8 KiB Story source read, before starting resumable upload, and after upload completion. Cancellation removes the app-cache copy in finally and routes uploaded-object cleanup through the existing rollback path.
  - [x] Add client-side file-signature checks for JPEG, PNG, WebP, GIF and MP4 before post/comment/Story/Reel uploads, with JVM tests for supported headers, MIME mismatches and truncated data. These checks are defense in depth, not a replacement for server-side media inspection.
  - [ ] Generate and persist video thumbnails for Stories/Reels/posts, validate thumbnail metadata and private-media authorization, and add retention/cleanup tests. This needs a supported server-side metadata contract; the live post_attachments schema currently has no thumbnail field.
  - [ ] Add server-side media inspection/scanning and retry/retention acceptance; client signature checks do not establish that uploaded media is safe or decodable.
- [ ] Add feed/story integration tests for audience visibility, blocked users, deleted media, expired stories and pagination.
  - [x] Add focused story viewer UI tests for media retry and non-blocking view-tracking failures. Full two-account audience/expiry integration acceptance remains pending.

### Existing detailed checklist — Messenger, realtime chat, media and calls

- [x] Implement direct and group conversations, inbox pagination/search, archive/unread and message requests.
- [x] Implement realtime message and membership updates, typing indicators, online presence and last-seen display.
  - [x] Preserve local typing intent before private Realtime subscription and replay it on initial channel readiness/reconnect; stop replay after the draft is cleared. Add JVM state-transition coverage for startup race, clear-before-connect and reconnect.
- [x] Implement sent/delivered/read receipt records and read-receipt privacy settings.
- [x] Implement message reactions, reply/quote, forwarding, text edit, delete modes, pin and star.
- [x] Implement photo/video/document attachments, private signed URLs, voice recording/playback and shared conversation albums.
- [x] Implement chat themes, disappearing messages and backend expiry cleanup.
- [x] Integrate server-mediated RealtimeKit audio/video calls, participant lifecycle and incoming call push.
- [x] Implement broadcast channels and publisher role support as a separate communication surface.
- [ ] Complete searchable GIF and sticker-pack sending/receiving with safe provider integration and robust rendering.
  - [x] Add keyword-searchable local emoji sticker categories (Faces, Reactions, Celebrations, Symbols) over the existing text-message transport, with six JVM filter/catalog tests and descriptive TalkBack labels.
  - [ ] Add a safe external GIF provider and downloadable sticker-pack protocol; remote provider credentials/catalog/media rendering are not configured.
- [ ] Add group-chat polls with options, votes, closing, permissions and realtime updates.
  - [ ] Requires poll, option and vote persistence plus group-role RPCs; no matching live tables or functions were found.
- [ ] Add permission-aware location pins/sharing and safe previews.
  - [ ] Requires explicit, expiring location payload storage and member-authorized RPCs; no matching live location schema exists.
- [x] Complete message request spam controls, reporting, filtering and per-user privacy preferences.
  - [x] Add a Report action to incoming message requests using the existing authenticated user-only messaging report RPC; include the server-allowlisted reasons, optional 2,000-character details, request-sender attribution and an in-dialog retryable failure state. Two Compose regression tests cover user-only submission and retry.
  - [x] Add a confirmation-gated Block & decline action for incoming requests, using the existing recipient-only request-response and block RPCs. Decline runs first; the UI reports partial completion if the subsequent block fails. Three Compose tests cover reporting and block-flow success/partial failure.
  - [x] Add per-user direct-message audience controls in Settings (`Everyone`, `Friends only`, `Nobody`) alongside the existing read-receipts toggle. Load only the signed-in user's row through the existing RLS-protected table read; update through the authenticated privacy RPC with rollback on failure and retryable loading errors. Three Compose tests cover load, save and retry.
  - [x] Add request filters for Pending, Incoming, Sent and History; retain accepted/declined items for history and keep the filter controls usable on compact screens. A Compose test covers all four result groups.
- [ ] Audit and complete true end-to-end encryption if the product requires it; prove client cryptography/key verification/rotation/recovery before making security claims.
- [ ] Review and enable Supabase Auth leaked-password protection after a separate signup/password-update regression plan; it is currently reported disabled by Supabase Security Advisor. Do not change Auth configuration without verifying the impact and required recovery path.
  - [x] Complete read-only Android/live-Supabase encryption audit and scaffold `docs/E2EE_ARCHITECTURE.md`; identify existing schema/RPC groundwork, default-deny access, missing client protocol, key verification/rotation/recovery and encrypted attachment pipeline.
  - [ ] Reconcile live-only key tables/RPCs into checked-in migrations after protocol selection; qualify a maintained protocol/library for all four ABIs and minimum SDK before any production enablement.
  - [ ] Implement and independently review client protocol, authenticated device identities, verified key changes, direct/group ratchets/epochs, secure recovery and ciphertext-only message/attachment transport.
- [ ] Verify group-call behavior and complete call history, missed-call center, reconnection, network quality and participant controls.
  - [x] Make call-session response handling fail closed on explicit server `success=false` even when a provider token is present. Start/join accept a token-only fallback only when the optional success field is omitted; non-token actions require explicit success. Add a final `result.success` guard before RealtimeKit UI launch and six JVM response-rule tests. Current-main JVM/Compose execution and device call acceptance remain pending.
  - [x] Read-only Cloudflare RealtimeKit inspection confirms the NEXO `group_call_host` and `group_call_guest` presets both use `GROUP_CALL` and allow audio/video production; mobile/desktop stream limits are 9. No preset was changed. `disable_participant_audio/video` on the host is a moderation permission, not a default mute setting.
  - [x] Expand redacted Android call diagnostics to record local/remote audio/video track presence, participant media flags, remote preset name, room join state, Android communication-device type, system microphone mute, audio mode and voice-call/music volume. No routing or media toggle is forced. Current-main build/device acceptance remains pending.
  - [x] Add a read-only paginated Call History dialog to Messages using the signed-in user's own `call_participants` rows and the existing participant-only `call_sessions` RLS. Includes All/Missed filters, call type/status/time, refresh/next-page retry, and chat navigation through the existing inbox membership resolver.
  - [x] Route missed-call push and in-app notification taps directly to Messages → Call History with the Missed filter selected; ordinary message notification/deep-link routing remains unchanged.
  - [x] Add Compose regression tests for call-history fetch failure/retry/filtering and missed-call request entry. Test source is present; CI/emulator execution and two-account device acceptance remain pending.
- [ ] Add screen sharing only where RealtimeKit, Android OS and privacy permissions support it; expose no fake control.
  - [x] Confirm the RealtimeKit Android UI Kit More-options sheet includes Screen Share, and that NEXO launches the vendor UI through `RealtimeKitUIBuilder`. The app manifest already declares `FOREGROUND_SERVICE_MEDIA_PROJECTION`; local `onScreenShareUpdate` and `onScreenShareStartFailed` events now feed redacted call diagnostics. No custom capture flow or fake control was added.
  - [ ] Verify the merged manifest contributes a foreground service declared with `android:foregroundServiceType="mediaProjection"`, then verify the SDK's consent, start, stop and app-background lifecycle on Android 14+; the app-owned manifest currently declares the permission but no app-owned media-projection service. Current Actions cannot build/merge manifests, so do not treat screen sharing as device-accepted.
- [ ] Improve optimistic message send/retry, upload resume, virtualized history, realtime reconnect and multi-device reconciliation.
  - [x] Make text-message idempotency keys body-aware: unchanged failed sends retry with the same `client_message_id`, while editing the draft allocates a new key so the server does not reject different content under an existing key. Add a dedicated Retry action that uses the same send path and four JVM key-lifecycle tests.
  - [x] Extend body-aware idempotent sending and a dedicated retry action to local emoji sticker messages; retrying the same sticker reuses its message ID, while selecting a different sticker uses a new key. Add two JVM key-lifecycle cases.
  - [x] Give older-message history pagination its own error/retry state. On a failed page read, keep the loaded message history, replace the normal Load older action with Retry using the same cursor loader, and keep the loading flag lifecycle-safe. Add two Compose tests for pagination retry and disabled loading state.
  - [x] Confirm the conversation history uses `LazyColumn` with stable message-ID keys, keeping long histories virtualized; this verification does not mark realtime reconnect or multi-device reconciliation complete.
  - [x] Make all 37 ordinary `Exception` boundaries in `MessagingRepository` cancellation-safe. Repository reads, writes, sends, forwarding, search, attachment/album transfers and chat settings now rethrow `CancellationException`; `sendTextMessage` records a cancelled diagnostic outcome instead of a normal send failure. Current-main build/test execution remains pending.
  - [x] Propagate `CancellationException` through the Chat screen's foreground session refresh and typing start/heartbeat/stop broadcasts. Ordinary realtime errors remain best-effort and retain their existing diagnostics.
  - [x] Monitor Supabase Realtime channel status: reconcile conversation messages and receipts after an established channel rejoins; pause typing heartbeats while the private channel is not SUBSCRIBED and replay only a still-nonblank draft after it rejoins. Add JVM transition tests.
  - [x] Check cancellation before and after every 8 KiB read while preparing chat attachments and shared-album media from document URIs; check once more before the resumable transfer. Delete both temporary cache files in `NonCancellable` cleanup so cancellation cannot leave partial local uploads.
  - [x] Propagate cancellation through all four `NotificationsRepository` and all three `FriendsRepository` exception boundaries, plus the Messages inbox load and notification actor-photo signing effect.
  - [x] Stop inbox loading when the required friend lookup fails instead of querying conversations with an empty list; add production-default injectable data reads and a Compose regression test for error → retry → genuine empty state. Test source exists; CI/emulator execution pending.
- [ ] Build adaptive mini-chat dock/heads for supported large-screen/desktop surfaces without disrupting Android phone navigation.
- [ ] Add two-account messaging/call tests for delivery, receipts, privacy, block/restrict, attachment authorization and call lifecycle.

### Existing detailed checklist — Reels, Groups, Pages, Marketplace and Events

- [x] Implement paginated vertical short-video viewing with mute/pause/lifecycle behavior, reactions, comments entry, sharing and reports.
- [x] Implement group creation, invitations, member management, role changes, leave/remove and group avatars.
  - [x] Add local search inside the group-management Invite friends section across the already-loaded friend list by full name or username. Existing current-member and pending-invitation exclusions are enforced before filtering; no non-friends or extra server-side results are exposed. Add JVM coverage for exclusions, case-insensitive name/username matches and no results.
- [x] Implement broadcast channels with discovery, join/leave, members and publisher management.
- [ ] Add full Reels creator workflow: upload, edit, delete, captions, thumbnails, audio tracks, draft/publish and moderation.
  - [x] Add a platform-admin Content moderation queue for reported posts and media, including MP4/Reels attachments, using the existing `nexo_moderation_get_content_reports` and `nexo_moderation_review_content_report` RPCs. Reuse the server-backed admin gate; no new moderation tables or client-side authorization substitutes added. The queue shows report snapshots and attachment filename/MIME metadata; it does not sign or stream reported media. The existing comment-specific queue remains available.
  - [x] Add a dedicated Create Reel flow using Android Photo Picker VideoOnly, MP4 validation, 25 MB limit, caption/audience selection and existing authenticated draft/upload/publish RPCs; failed drafts are discarded.
  - [x] Add real in-app video trimming with a two-handle range control and Media3 Transformer export. The selected segment is re-encoded into a temporary MP4 before the existing signature/25 MB checks and authenticated upload; full-length selections skip transformation. No unselected section is uploaded. The server already surfaces published MP4 post attachments in the Reels feed and profile Reels section. Validate the actual MP4 `ftyp` container header before draft creation/upload, not only the picker MIME type and size; JVM tests cover valid, mismatched and truncated headers.
  - [x] Add author-only Reel caption/audience editing and confirmed deletion for an original video post using the existing authenticated `nexo_posts_update` and `nexo_posts_delete` RPCs. Hide management actions for other members, shared posts, reposts and mismatched attachment/post references; add owner-policy JVM tests and Compose tests for edit, retry, confirmation and busy states. The same owner-only controls are available in the owner's profile Reels tab; other-member profile Reels remain read-only.
  - [x] Add selectable-range video trim with Media3 Transformer export, original/full-length bypass, MP4 output validation and cancellation-safe temporary-file cleanup.
  - [x] Extend Create Reel with centered Original/Square/Portrait/Landscape crop presets, Monochrome/Invert/Warm/Cool color looks and brightness/contrast sliders using the shared Media3 Transformer pipeline; preserve original picker media, validate output and clean temporary files.
  - [ ] Add custom thumbnail generation, licensed audio catalog/tracks, creator moderation workflow and richer draft management.
  - [x] Audit the existing Reel draft contract: authenticated `nexo_posts_create_draft`, `nexo_posts_publish_draft` and `nexo_posts_discard_draft` exist, but no owner-scoped list/get/update-draft RPC exists. Direct `public.posts` privileges are revoked for authenticated and anon clients; do not implement draft discovery with direct table SELECT. A richer saved-drafts manager requires a reviewed owner-scoped RPC migration after the migration-history reconciliation gate is cleared.
  - [ ] Add persistent/custom thumbnail metadata only after a supported private-media metadata contract and owner/viewer authorization are migrated and tested.
  - [ ] Integrate an actual licensed audio provider/catalog only after provider contract, regional rights, credentials, attribution and playback/upload rules are approved; do not ship an invented or unlicensed track list.
  - [ ] Complete the creator-side moderation/appeal lifecycle after the existing admin content-report queue is extended with an authenticated, author-scoped status/decision contract.
- [ ] Add group content feed, announcements, rules, join questions, admin/moderator tools and content moderation queue.
- [ ] Add Facebook-style Pages for business/creator identities, roles, followers/likes, Page feed, publishing and inbox automation.
- [ ] Add Page insights and analytics with privacy-aware aggregate metrics.
- [ ] Add Marketplace listings, categories, pricing, location filters, saved listings, moderation and seller messaging.
- [ ] Add Events create/edit/discover, event privacy, invitations, Going/Interested/Can't Go RSVP, reminders and calendar views.
- [ ] Add secure event/group/page notification triggers and scheduled background processing.
- [ ] Add backend RLS/RPC/storage tests for all new Pages, Marketplace, Events and creator content operations.

### Existing detailed checklist — Notifications, Search, privacy, performance and polish

- [x] Implement persistent notification inbox, category filters, grouping, unread counts, mark read/unread/delete and realtime refresh.
- [x] Implement push token registration, event-driven push worker and notification preferences/quiet hours.
- [x] Implement member discovery search and privacy-aware profile/post navigation.
- [x] Implement privacy settings, custom friend audiences, block/restrict lists and read receipt privacy.
- [x] Implement diagnostics, app update checks and publication workflow.
- [ ] Build unified global search across people, posts, groups, Pages, Marketplace and hashtags with indexed, paginated results.
- [x] Improve the existing inbox-local search: match loaded conversation names, recent message previews and conversation type; keep Load more available while a query is active, and provide a page-aware no-match state so users can continue searching later pages. Three JVM tests and two new Compose UI tests are source-present; run the current-main suites before treating this as verified. This does not complete global cross-entity search.
  - [x] Add local search over the current member's already-loaded joined groups by group name or description, in both wide and compact layouts, with a distinct no-match state. This does not search groups the member has not joined and does not complete global search.
- [x] Route the top-bar Search action to Discover and focus the existing authenticated member-search field automatically; clear the one-shot focus request after use and preserve Discover's existing privacy-filtered results, paging and retry behavior. This is the first search destination only; the full people/posts/groups/Pages/Marketplace/hashtag index remains incomplete.
- [x] Support the keyboard Search IME action in the same Discover member-search field and invoke the existing paginated search handler; hide the keyboard after submission. Added a Compose test for the submitted query/result state.
- [ ] Add Saved/Bookmarks collections and Memories/on-this-day with hide controls and secure sharing.
- [ ] Complete notification routing for every new feature, grouping/deduplication, quiet hours, delivery diagnostics and token cleanup.
  - [x] Read-only audit confirms the post-reaction and post-comment database triggers are enabled and their secure trigger functions call the internal inbox writer and push enqueue helper; add rollback-only SQL invariants to keep both trigger contracts present.
  - [ ] Reproduce post-reaction/comment push delivery with two non-production accounts and verify the recipient device was active at event time; current inbox rows exist but no matching push-queue rows were found, and device-state history is unavailable.
  - [ ] Verify the new bounded retry for transient failures of the idempotent FCM device-registration upsert with the current-main JVM suite and a Codespaces APK build; source diagnostics and a regression test are committed, but execution is pending.
  - Latest read-only push-trigger baseline check: production still has both normalized inbox triggers and both legacy push-only triggers enabled; `uq_nexo_push_event_device` is present and the integer-priority notification writer delegates to the smallint overload. The pending migration's new SQL invariants correctly require the legacy triggers to be removed after the migration; they are not expected to pass against the current pre-migration production schema.
- [ ] Apply and verify `20261207090000_nexo_friend_request_group_invitation_push.sql` in the migration environment, then test pending/accepted friend requests and group invitations with two dedicated accounts. The migration conditionally enqueues pushes only after `nexo_notifications_record` returns an ID, preserves notification preference gates, and sends `target_id`/`target_type` values understood by the Android resolver; it has not been applied or runtime-tested. `supabase/tests/security_invariants.sql` now also checks that the unified triggers remain enabled, legacy push-only triggers are removed, the per-device event idempotency index remains, legacy helper functions stay private, and the group-invitation event payload includes its event ID/type; these SQL assertions have not yet been executed.
  - [ ] Verify end-to-end push routing and notification-shade deduplication on Android: post reactions/comments must reuse verified database group keys; other events retain queue-job identity until audited. Check post reactions/comments/mentions, birthday/profile targets, conversation and incoming-call targets, friend request/acceptance, group invitation and missed-call destinations. Nineteen JVM resolver/tag tests and two-account inbox assertions are committed; current-main build and device acceptance remain pending.
  - [ ] Complete current-main video playback verification using [docs/VIDEO_PLAYBACK_ACCEPTANCE.md](docs/VIDEO_PLAYBACK_ACCEPTANCE.md): run JVM/Compose tests and APK build, then verify first-frame previews, playback controls, signed URL retry and lifecycle behavior across Home, profiles, Stories, Reels, Messenger and shared albums. Media3 player/poster source and 14 JVM test methods are committed; build and physical-device acceptance remain pending.
  - [ ] Verify data-only FCM delivery and notification display/tap routing in foreground/background states. The Edge Function and Android receiver both force generic direct/group message previews; five Deno payload tests and 22 Android routing/privacy tests are present. Local strict TypeScript/Node checks and isolated Kotlin helper checks passed; Deno runtime, Gradle, deployed Edge Function and real-device acceptance remain pending.
- [ ] Complete privacy review for every feature: RLS, RPC grants, storage policies, signed URLs, block/restrict behavior and account status.
- [ ] Complete accessibility review across every screen, modal, viewer, media control and navigation path.
- [ ] Profile and optimize cold start, feed, inbox, search, media, memory use, network usage and realtime reconnects.
- [ ] Add automated unit, repository, SQL authorization, Compose UI and workflow regression tests.
- [ ] Run full CI/build, backend migration verification and security advisor review; resolve all release-blocking failures.
- [ ] Complete two-account/device acceptance for auth, profile, feed, privacy, stories, messaging, calls, groups, notifications and media.
- [ ] Publish a consolidated release build and update this README with exact commit, workflow run, APK version and remaining known limitations.

---



## 7. Engineering rules and owner-approved execution

These instructions are mandatory for every chat and every development session.

1. **README-first continuation:** At the beginning of every new NEXO session, read this complete README, especially the audit, checked/unchecked phase plan, latest work log, CI evidence and final test checklist.
2. **Approved milestone only:** Find the first unchecked, unblocked item in the current milestone. Under the owner's 7 December 2026 instruction, once Milestone 0 acceptance gates are genuinely complete, proceed directly into Milestone 1 without requesting another approval. Keep later milestone transitions owner-gated unless separately authorized.
3. **Milestone completion gate:** Within the current milestone, continue through unblocked tasks rather than stopping after one small code change. At milestone completion, provide the change summary, tests/build/backend evidence and blockers. After Milestone 0, continue into Milestone 1 automatically as authorized; retain confirmation gates for later milestones.
4. **Approval gates:** Obtain owner approval before adding a third-party library/SDK/provider/external API, changing paid infrastructure, performing destructive or irreversible production work, or moving beyond the specifically authorized Milestone 0-to-1 transition. Prefer additive, reversible migrations.
5. **Coordinated batches:** Combine related UI, navigation, state, repositories, models, migrations, RLS/RPCs, Edge Functions and tests into coherent feature batches. Avoid tiny sequential commits and redundant CI runs.
6. **Inspect before editing:** Read all affected source files and existing migrations/backend contracts first. Search retrievable prior development conversations and the latest Master Development Report for original decisions, fixes and test evidence. Do not rely only on chat summaries.
7. **History unavailable:** If the separate Master Development Report or prior conversations cannot be retrieved, say so in the work log and proceed using this README, live GitHub source and live Supabase state. Never fabricate history or ask the owner to repeat facts already present here.
8. **Security first:** Never weaken RLS, grants, storage policies, auth checks, block/restrict rules or privacy filters for convenience. Never expose service-role keys or private storage paths. Audit every new SECURITY DEFINER function and its execute grants.
9. **No placeholders:** Do not ship mock data, fake success, inert buttons, placeholder functions or TODO comments as completed functionality. If an external provider is genuinely unavailable, implement an honest unavailable state and document the exact provider dependency rather than simulating success.
10. **Preserve working features:** Patch existing modules; do not replace a large screen/repository wholesale or simplify existing messaging/call functionality. Avoid touching call lifecycle code unless the current task requires it.
11. **CI and evidence:** Run Android GitHub Actions at meaningful integration milestones. Record exact commit, run number, conclusion, version, changed files, backend migration evidence and limitations. A green compile is not proof of runtime acceptance.
12. **Database discipline:** Keep SQL migrations in supabase/migrations, inspect migration ledger before applying, use additive migrations, and verify RLS/grants/storage policies. Never directly mutate production data to make tests pass.
13. **Progress checkboxes:** Mark a work-plan item [x] only when its source/backend work is complete and relevant CI/security evidence exists. Keep device/two-account acceptance separate and unchecked until performed.
14. **End-of-session handoff:** Update the current status, commits, workflow result, app version, completed batch, migration/security evidence, blockers, first unchecked item and remaining device test list before ending a session. A new chat must continue without asking for the next stage.



### Owner approval and integration policy

- **Phase approvals:** Phases 1–4 are approved and Phase 5 is active. Milestone 0 is the current gate. The owner explicitly authorized automatic continuation into Milestone 1 when Milestone 0 acceptance is complete; later milestone transitions remain gated unless separately approved.
- **Third-party dependencies and external APIs:** Before adding a third-party plugin, library, SDK, provider, paid service or external API, stop and ask the owner. Explain what it does, why it is needed, alternatives, cost/rights, privacy impact and maintenance implications. Do not install, configure, call or deploy it before explicit approval.
- Existing integrations (Supabase, Firebase/Crashlytics, Cloudflare RealtimeKit, Android Media3 and current Android libraries) may be maintained and repaired within their current approved scope. This is not blanket permission to add products, switch providers, enable new paid features or increase infrastructure spend.
- Do not introduce Socket.io, a second push provider, another calling SDK or an external search/media provider where current architecture is sufficient.
- Do not implement custom cryptographic protocols. E2EE protocol/library selection is an explicit security/dependency approval gate.
- Preserve the single main branch workflow. Do not create development branches unless the owner explicitly changes this policy.
- Pause for destructive/irreversible operations, data migrations, production configuration changes, new paid infrastructure and the explicit dependency approval cases above.

## 8. Current audited baseline and progress

### Repository scan

- Recursive main-branch tree: 201 tracked files (239 tree entries including directories); the tree response was not truncated.
- Android Kotlin modules include AuthScreen, MainActivity, LiveFeedScreen, PostsRepository, StoriesComponents/Repository, NexoShortVideoScreen/Repository, Profile/OtherUserProfile screens and repositories, Friends/Discover, Groups, Channels, Messages, Chat, MessagingRepository, CallRepository, PresenceRepository, Notifications, Settings, Privacy and Diagnostics.
- Backend functions present: nexo-app-update-publisher, nexo-call-cleanup-worker, nexo-call-session, nexo-message-expiry-worker, nexo-push-worker, nexo-realtimekit-webhook and nexo-stories-expiry-worker.
- SQL migration files in repository: 113 (recursive Git tree audit on 7 December 2026).
- Live Supabase public table inventory includes profiles/member_private/profile_privacy, friend graph, conversations/messages/attachments/receipts/reactions, calls, posts/comments/attachments, stories/views, notifications/push devices, channels, albums, feed preferences, content reports and admin/audit infrastructure.
- A 5 December 2026 Supabase Security Advisor snapshot reported 40 RLS-enabled/no-policy tables (INFO), 195 authenticated-callable SECURITY DEFINER RPCs (WARN) and leaked-password protection disabled (WARN). The E2EE tables were separately confirmed default-denied for direct client table privileges; function/table findings require per-object review rather than blanket grants or blanket revocation.
- No dedicated Android source modules or first-class public tables for Pages, Marketplace or Events were found in this scan.
- The live post/story/chat schema still lacks dedicated contracts for scheduled posts, tags/mentions/check-ins, Story Highlights, stickers/text overlays/media editing, group polls and expiring location pins. Story Highlights are designed in docs/STORY_HIGHLIGHTS_DESIGN.md but implementation is gated on migration-history reconciliation. See [FEATURE_SCHEMA_GAPS.md](docs/FEATURE_SCHEMA_GAPS.md); do not implement these as client-only placeholders.
- Tracked Android test source contains at least 128 methods across 15 classes, derived from the earlier 103-method baseline plus 25 known additions: at least 46 Compose UI methods and 82 JVM methods. Recent additions include Crashlytics/video diagnostic privacy, profile/media/Settings/Messenger/Auth accessibility, album-switch stale-media retry, independent Groups/Invitations failure/retry, group/channel creation dialog retry, Story publish error/retry, keyboard focus traversal, profile privacy selection, and Chat sticker-picker semantics. This is a delta-based minimum, not a fresh repository-wide recount; source presence is not a passing test result.
- Added three Compose UI regression methods after the previously recorded 96-method source inventory: shared empty-state title heading, section-header title heading and shared inline-error polite live-region announcement. A full per-file recount is not claimed; total source inventory is at least 99 methods. Reel edit/delete UI tests also assert polite live-region behavior on retry errors.
- Edge Function payload test source contains five Deno tests covering data-only message shape, strict data allowlisting, generic direct/group message text, encrypted-message redaction and incoming-call TTL. A local strict TypeScript type-check and Node assertion harness passed against the latest helper source; the Deno runtime tests and actual FCM delivery were not run.
- The live two-account social/messaging Deno suite now snapshots each account's social notification IDs and asserts the new friend-request and accepted-friend-request inbox rows have the correct actor/profile target. It soft-deletes only the two test rows during cleanup. This is inbox-trigger coverage, not FCM queue/device delivery; dedicated credentials and the new migration in the test project are still required.

### Latest fully evidenced build

| Field | Value |
|---|---|
| Build method | GitHub Codespaces |
| Result | SUCCESS — owner-reported full script completion |
| Source commit | `15c60783f433851d477ef91d5629368d34be89f8` |
| App version / code | `0.2.3+cs.15c60783` / `2026120800` |
| JVM tests | `:app:testDebugUnitTest` — BUILD SUCCESSFUL; test count not shown in output |
| APK assembly | `:app:assembleDebug` — BUILD SUCCESSFUL |
| Universal APK | `artifacts/nexo-universal-debug.apk` (61 MB in Codespaces workspace) |
| ABI APKs | arm64-v8a, armeabi-v7a, x86, x86_64 — all uploaded |
| Update publication | Four ABI APKs and `latest.json` published; manifest readback verified |
| Emulator / Compose instrumentation | Pending |
| Deno / SQL integration suites | Pending |
| Physical two-device acceptance | Pending |

### Subsequent owner-reported confirmation — 9 December 2026

The owner subsequently confirmed a successful Codespaces build after the shared Chat contrast follow-up. The confirmation did not include the exact built commit, app version, JVM/Deno test totals, ABI/signature details or update-manifest readback. The table above remains the latest fully traceable build record. This confirmation does not close Compose/emulator, isolated live-backend or physical-device acceptance. The static migration-report guard added in the next source batch was not part of that earlier build and still requires execution.

### Most recent implemented batch before this audit

- Added privacy-aware group avatars to the community list in GroupsScreen.kt.
- Added GroupRepository.getMyGroupAvatarSignedUrl(conversationId, path), which verifies active group membership before creating a short-lived signed URL.
- Preserved initials/icon fallback when a private avatar cannot be resolved.
- Existing preceding UI commits aligned feed post actions and member profile relationship/cover layout.

### Important known limitations

- Mobile OTP registration and mobile password recovery are explicitly unavailable in AuthScreen.kt; email verification/recovery is the implemented path.
- TOTP MFA enrollment/challenge, an AAL2 authenticated-entry gate, server-side AAL2 and active-session enforcement, session inventory/revocation, registered-device management, security alerts and encrypted AES-GCM per-account local sessions/account switching are implemented in source. The signed-out saved-account picker is also implemented. Live two-account/device acceptance and dedicated non-production CI credentials remain pending; do not confuse these controls with E2EE.
- Stories support text/photo/video, expiry, audience visibility, view tracking, attributed post shares, one-per-member reactions, private replies, response notifications and an owner-only paginated viewer list. The viewer dialog now has retryable initial and later-page loads. Photo Stories support text/sticker overlays, crop presets, rotation and export-time Monochrome/Invert filters; video Stories support trim, crop presets and export-time Monochrome/Invert color effects. Story Highlights remain blocked on migration-history reconciliation, and additional media effects remain open. Chat's local searchable emoji stickers are separate from Story photo stickers. Story media retry remains available and the viewer stays open when view recording fails.
- Reels support viewing and a Create Reel flow using MP4 post attachments, captions and audience selection. Trim, crop, Monochrome/Invert, brightness and contrast edits are available through Media3 export; custom thumbnails, licensed audio tracks and creator moderation/insights remain outstanding.
- Pages, Marketplace and Events are absent as complete product modules.
- Search is member discovery, not unified cross-content search.
- Saved collections and Memories are not implemented as complete user-facing features.
- Group feeds/rules/announcements and polls/location-sharing in chat are not present as complete end-to-end features.
- Screen sharing and complete group-call parity have not been established.
- Database encryption-related tables are not proof of end-to-end encryption; client cryptography and key lifecycle must be audited before any claim.
- Device/runtime/two-account acceptance has not been performed by this audit.

### Latest separate Master Development Report / prior conversation history

A separate Master Development Report was not found in the retrievable Library search during this audit. The README and live repository were used as the source of truth. Future sessions must search again for the latest report and prior NEXO conversations before making changes; if unavailable, proceed from this document and verified repository/backend state.

## 9. Consolidated owner acceptance checklist

Keep these unchecked until the owner or a designated tester actually exercises them on device with at least two ordinary accounts where applicable.

- [ ] Fresh install, registration, email verification, sign-in, session restore after app restart, password recovery and logout.
- [ ] Mobile OTP and mobile recovery remain deferred; test them only if the owner later reopens phone authentication.
- [ ] Edit profile details, avatar and cover; verify persistence and privacy on a second account.
- [ ] Friend requests, follow/unfollow, unfriend, block/unblock, restrict/unrestrict and custom friend-list audience.
- [ ] Feed scopes, pagination, Favorites, hide/show-more/show-less, snooze, reset and all seven reactions.
- [ ] Create/edit/delete text, multi-photo and video posts; verify each audience from a second account.
- [ ] Comment add/edit/delete and nested replies/media after implemented.
- [ ] Share to feed/story/chat and repost attribution; verify original privacy remains enforced.
- [ ] Story creation, owner-only viewer-access boundary, 24-hour expiry, replies/reactions; Highlights remain excluded from acceptance until implemented.
- [ ] Short-video playback, upload/edit/audio tools after implemented, report flow and media cleanup.
- [ ] Group creation, invite/accept/decline/revoke, roles, removal/leave, group feed/rules/announcements after implemented.
- [ ] Direct/group/channel messaging, realtime delivery, typing, receipts, reactions, reply, forward, edit, delete, pin/star and search.
- [ ] Voice notes, image/video/document attachments, GIF/stickers, shared albums, disappearing messages and upload retry.
- [ ] Audio/video calls, missed calls, call history, group-call behavior and screen share where supported.
- [ ] Notifications, push delivery, category filters, grouping, quiet hours, deep links, mark read/unread/delete.
- [ ] Build/install a current debug APK, send the debug-only Crashlytics non-fatal test report, relaunch online and confirm the matching issue appears in Firebase project `nexo-community-e94ab`; follow [docs/CRASHLYTICS_VERIFICATION.md](docs/CRASHLYTICS_VERIFICATION.md).
- [ ] Unified search, Pages, Marketplace, Events, Saved and Memories after implemented.
- [ ] Light/dark theme, navigation, accessibility, font scaling, small/large screens, tablet/foldable and landscape.
- [ ] Offline/slow network, app background/foreground, process recreation, signed URL expiry and realtime reconnect.

---

## 10. Session log

### 5 December 2026 — Optimistic feed, story resilience, searchable stickers and basic Reels creator

- Added pure feed optimistic-state reducers in `NexoFeedOptimisticState.kt`; Home reactions/comments now update immediately, enforce per-post in-flight guards, reconcile authoritative server results and conditionally roll back without overwriting a newer refreshed state.
- Made Home feed and video-feed pagination/refresh cancellation-safe and retryable after thrown exceptions. Added recommendation explanations driven by the existing backend `recommendation_reason` field and linked users to existing preference actions.
- Added a searchable, grouped local emoji-sticker catalogue (Faces, Reactions, Celebrations, Symbols) on the existing chat message transport. Search matches keywords, emoji and pack names, and send actions expose descriptive accessibility labels. External GIF-provider/catalog integration remains outstanding.
- Made story media loading retryable and cancellation-safe. Story display continues when the view-tracking RPC fails; own-story viewer shows an honest warning. Story deletion rethrows coroutine cancellation and resets loading state.
- Added `NexoStoriesUiTest.kt` coverage for media retry and view-tracking failure behavior.
- Added a basic dedicated Create Reel flow from the Videos screen. It uses Android Photo Picker VideoOnly, validates MP4 MIME and 1–25 MB size, allows caption and audience selection, creates an existing post draft, uploads one private video attachment, publishes and reloads the Reels feed. A failed/cancelled upload/publish attempts to discard the draft. The live `nexo_posts_get_member_reels` RPC confirms that published, privacy-authorized MP4 post attachments are the current Reels representation; no new schema was added.
- Added five JVM Reel media-validation tests and six sticker catalogue/search tests. Optimistic feed state has six JVM tests. Current Android test sources contain 52 methods across 8 test classes (20 design-system Compose, 6 profile Compose, 2 story Compose, 4 MFA JVM, 3 contrast JVM, 6 feed-state JVM, 5 Reel validation JVM, 6 sticker-catalog JVM). None of the newest methods have a passing CI result yet.
- Added [docs/FEATURE_SCHEMA_GAPS.md](docs/FEATURE_SCHEMA_GAPS.md) from live Supabase metadata inspection. It records unresolved contracts such as scheduled posts, post mentions/check-ins, Story Highlights, story reply moderation/media replies, group polls and location pins. Several areas that were gaps at the time of that audit—including threaded comments, comment reactions/media, story reactions/replies and owner-only viewer lists—have since received backend contracts and Android UI. The gap register is updated as those implementations land; no fake controls or unreviewed production DDL are added.

**Key commits:** optimistic feed reducer `2561558d8ad75941f2216d797cef0dd4fb4360e4`, Home integration `06513d57849b942674e0c921841ba71049c0661f`, feed tests `88ffa52d87d2792843afe47c360cbd63c8c6fcb0`, recommendation explanation `176997986aef2bd0b1aa4ce65d172dc527c9eb9c`; local sticker catalogue `16b14b5abe5ee440a9c288589e022787733d2db8`, Chat picker `9f0f2416d58c94de748a7f9df28b75d0a5f96e10`, sticker tests `15c4bfceaef6316eba6bd448ac06c52c3895ce34`; story viewer retry `86ad41cd4501ff7945b32a7c24ef4ba1306afe93`, story UI tests `7892fe64fcab2aa3a59d79d9c1d5a066ec0d3f84`; Reel creator `9fe76517e3aa8f7a3069ba4ab8192f53f577565e`, Reels screen entry `2f060f539e6b32eb4832fbe040a812ad927f44a2`, validation `0bf8cdef87b6ab6eb4757db009405479a5922985`, validation tests `923f5216ce5c6224e1f5675b5df228a802546339`, Reels optimistic likes/pagination `84bbdb9b9acc9983f5b7bcef03b7f760d09910a2`, stable draft cleanup `f92e975bcba9344f3ac55a5ae2dd583d4166a195`; feature schema gaps `296f18f6cd038695f6f106bcb857f0e417e1978e`.


### 5 December 2026 — Reel publish lifecycle and short-video dialog reliability

- Extracted `publishNexoReelDraft` in `NexoReelCreator.kt` with injected create/upload/publish/discard operations. Failed or cancelled publication attempts to discard a created draft in a `NonCancellable` cleanup block. Cleanup errors are attached as suppressed exceptions and do not hide the original upload/publish/cancellation error.
- Added `NexoReelPublishLifecycleTest.kt` with six JVM tests covering success/no discard, upload-failure cleanup, false publish result cleanup, draft-creation failure, cancellation cleanup/rethrow and cleanup-failure suppression.
- Replaced the three short-video dialog Toast messages (chat share, feed repost, video report) with in-dialog success status messages; duplicate submission is disabled once successful.
- Hardened short-video comment loading/submission, share conversation discovery, share/repost submission and report submission against thrown exceptions and coroutine cancellation. Each flow uses a `finally` block to reset loading/sending state.
- Removed stale Android Toast/Material button imports from the short-video dialog file.

**Commits:** Reel lifecycle coordinator `4b16ded07e5fb2473cdebe6c1e5803338d7f599d`; preserve original error during failed cleanup `7f7cee9840bad5158ea7d4f47093d088c29147cd`; six lifecycle tests `90fb9dd56244bef8598b2fc3d75ef1ede061e7a4`; short-video status feedback `abb9539066937591449acf5ca4160bdb91bb56c7`; cancellation-safe comment/share/report flows `17f89c141df1843c81ccc9cf7530bbf05dbee6f4`.


### 5 December 2026 — Messaging diagnostics and notification writer regression

- Identified a race in `NexoDiagnostics.expect()`: the delayed timeout callback unconditionally recorded `expected_event_missing`, even when `received()` had already removed that exact expectation and a queued callback was concurrently running.
- Added `removeExpectedTimeoutIfCurrent`: the timeout records a missing event only when the identical Runnable is still registered. Expected-event registration, receipt, cancellation and clearing now synchronize registry mutations on the same pending-expectation map.
- Added four JVM tests for active timeout removal, event received before timeout, stale timeout after replacement expectation and idempotent timeout handling. This prevents a false-positive diagnostic in typing/presence/call flows; it does not change realtime channel behavior.
- Investigated the previously reported `nexo_notifications_record(... integer ...)` message-send error. The checked-in compatibility migration `20261203055617_nexo_notification_integer_priority_compatibility.sql` is present and the live migration ledger reports version `20261203055617` applied. Live SQL inspection confirms both integer- and smallint-priority overloads exist, neither is executable by `anon` or `authenticated`, and the message insert trigger calls the internal notification writer. No production SQL change was required.
- Added a rollback-only invariant to `supabase/tests/security_invariants.sql` to require both overloads, require them not to be client-callable and require the message trigger to keep invoking the writer.
- Short-video dialog follow-up from the previous segment is source-verified: all three Toast calls are gone; no `LocalContext` reference remains in that file. Its comment/share/report flows use cancellation-safe `finally` loading resets.

**Commits:** notification signature regression invariant `cbe1574380bd77f6215ad8bb492674f040efb9a8`; timeout registry race fix `1c1687ecb93473b7b189630d257613a8927a5b4b`; timeout JVM tests `6af8afc0b0d56d856a8f7d164db0cdc98eb538fb`; consistent pending-map lock `e1b969381dacf6457258b3d37fa27ba435f751a2`.

### Verification boundary

- Latest inspected workflow run remains #1024 / `47495443710`, head `f92e975b...`; job `145597391426` has `runner_id=0`, empty runner name and zero steps, failing one second after start. It did not compile or run Deno/Gradle/tests.
- The user-reported installed APK remains `0.2.3+cs865f505d` (version code `20261205503`), built from earlier commit `865f505...`. New source commits described above are not included in that installed build.
- Last independently Actions-verified APK remains Build #771 / `0.2.3+771`. No new APK has been built or installed in this batch.
- No production database schema, RLS policy, grant, row or storage object was modified.



### 5 December 2026 — Profile reliability, shared states and responsive profile layout

- Hardened profile Reels, timeline, media gallery, Featured and Albums loaders against thrown repository/network exceptions. All rethrow coroutine cancellation and clear loading flags in `finally`; timeline and media retry the same refresh/pagination mode that failed.
- Added profile UI tests for thrown Reels/timeline loader exceptions and successful retry; current profile suite contains 6 test methods.
- Extended `NexoDesignSystem.kt` with `NexoSkeletonBlock`, `NexoListRowSkeleton`, `NexoPostCardSkeleton`, `NexoMediaLoadingPlaceholder`, `NexoConfirmationDialog`, `NexoSnackbarHost`, `NexoResponsiveWidth` and `NexoAdaptiveTwoPane`.
- Replaced first-load spinners with shared row skeletons in Friends (5), Groups (4), Inbox (6) and Notifications (6); Home now shows three post-card skeletons. Home media and profile gallery images use the shared accessible media placeholder.
- Added a root NEXO Snackbar host and replaced the two MFA sign-out failure Toasts with Snackbar messages.
- Migrated Friends and Discover unfriend confirmation dialogs to the shared destructive confirmation component; the Friends dialog stays visible and disabled while the relationship action is running.
- Applied centered max-width content to Home, Friends, Discover, Groups, Channels, Inbox, Notifications, Settings, Privacy and own/member profile. Added 840dp adaptive two-pane own/member profile content: tabs/timeline/media remain primary and Featured shifts into a side panel; compact mode keeps Featured above profile tabs.
- Expanded design-system Compose tests to 18 methods and profile Compose tests to 6 methods, for **24 UI test methods present in source**. This count describes test source only; the Actions runner has not executed any tests.
- Removed stale direct Material control imports from profile timeline/media/Featured/albums and Discover after the shared-wrapper migration.

### Verification and blocker

- Latest GitHub Actions run at time of this entry: #996 / `47494063732`, head `91d2a173...`. Job `145593063580` again failed in 2 seconds with `runner_id=0`, empty runner name and zero steps. No checkout, Deno, Gradle, compile or tests ran.
- The user confirms the installed Codespaces APK is `0.2.3+cs865f505d` (version code `20261205503`); this is the installed artifact from source commit `865f505...`, not the new source batch above.
- Last independently GitHub Actions verified APK remains Build #771 / `0.2.3+771`. No new APK was requested or built; the user wants the next install only after the planned work batch is completed.
- No Supabase schema or production data changed in this batch. All changes are Android UI/source/tests.



### 5 December 2026 — E2EE repository and live-database audit

- Added `docs/E2EE_ARCHITECTURE.md` with a threat model, protocol/library qualification criteria, device identity, verification, key lifecycle, recovery, attachment encryption, Supabase access, and release gates. It is an architecture/audit document only; no E2EE code or production schema was enabled.
- Android audit: `NexoEncryptedSessionManager.kt` uses Android Keystore AES-GCM for Supabase Auth session data at rest only. `MessagingRepository.kt` and `ChatScreen.kt` do not implement message encryption or key protocol calls; `app/build.gradle.kts` has no dedicated messaging cryptography/protocol dependency.
- Live Supabase read-only audit: `user_encryption_keys`, `conversation_encryption_settings` and `conversation_key_envelopes` all had zero rows. RLS is enabled on all three, there are no policies and neither `anon` nor `authenticated` has direct table SELECT/INSERT/UPDATE privileges. Current `messages.body` remains plaintext-capable and `message_attachments` stores ordinary Storage paths.
- Found six live `SECURITY DEFINER` key-management RPCs: register/revoke public key, list conversation public keys, fetch own envelopes, set conversation encryption and store a key envelope. The inspected privilege state was `anon_execute=false`, `authenticated_execute=true`; the functions use an empty search path and authenticate/membership-check as applicable. These are server-side groundwork, not a client E2EE protocol.
- Noted gaps: no key identity/signature verification or transparency status, no client-generated keys/ratchets/MLS epochs, revoking a public key does not itself rotate all affected conversations, setting the encryption flag does not establish cryptographic sessions, no ciphertext message/attachment pipeline, and these live objects were not found in tracked SQL migrations.
- No schema grants, RLS policies, migrations, key records or message behavior were changed. Direct access remains default-denied. Next E2EE work requires protocol/library qualification and schema/migration reconciliation, not enabling the flag.
- Supabase Security Advisor snapshot: 40 RLS-enabled/no-policy tables (INFO), 195 authenticated-callable SECURITY DEFINER functions (WARN), and leaked-password protection disabled (WARN). The three E2EE tables were independently confirmed to have no direct client-role table privileges. The leaked-password finding is a separate unchecked authentication-hardening task; no Auth configuration was changed.


### 6 December 2026 — Follow-up Kotlin semantics import repair

- Reviewed the Codespaces build log for source `cc216868c4cc5167042389da393bed643248bcf0`. Kotlin compilation reported two unresolved references to `progressBarRangeInfo` in `NexoImageViewer.kt` (lines 127 and 178).
- Added the missing Compose semantics extension-property import `androidx.compose.ui.semantics.progressBarRangeInfo`. Existing `ProgressBarRangeInfo.Indeterminate` values and both loading indicators remain unchanged.
- Fix commit: `311d7eb5e13ab9ae97c0d60879851cee5d9ebcc3`.
- Re-run `bash ci/build-apk-codespaces.sh` against this commit. Compilation, JVM tests, and APK assembly remain unverified until a new build log confirms them.

### 6 December 2026 — Kotlin compilation repair batch

- Investigated the owner-provided Codespaces build log for source commit `4a9d313d35f1028537e69ee4feac5b7011ac7060`. The build reached `:app:compileDebugKotlin` and failed on RealtimeKit participant properties, a malformed ChatScreen draft-state declaration, missing Compose imports, and an incorrect profile comment-media call.
- Committed seven sequential fixes directly to the single `main` branch. RealtimeKit diagnostics now use the SDK-exposed participant state properties and no longer assume unavailable track/room-state properties. Chat draft state is correctly scoped to the conversation and the idempotency key is renewed after a successful send. Added missing Compose imports and passed the current Android context into the profile comment-media upload API.
- Final source commit: `6bf5470e095cde27937f84a0e763d66f7afc232a`.
- The fixes are source-committed only. No Codespaces terminal or Android emulator is available in this connected session, and no workflow run was returned for the final commit. Keep JVM/Compose tests, APK build and device acceptance unchecked until real results are available.
- Next unblocked engineering work remains the shared design-system verification/migration and the broader feed/comment/story acceptance items. Live security/profile/two-account acceptance requires dedicated non-production test credentials; never use personal or production accounts or commit credentials to source.

### 5 December 2026 — Opt-in two-account social/messaging suite

- Added `supabase/tests/social_messaging_integration_test.ts` and wired it into Deno CI. Uses two separate authenticated publishable-key clients; checks friend requests, follower state, direct messages, reactions, replies, edits, delete-for-everyone visibility, disappearing-message expiry scheduling, block and restrict enforcement.
- Cleanup deliberately resets the relationship state between the two accounts and deletes the uniquely tagged test messages. Only dedicated disposable non-production users may be configured; they must be email-confirmed, active, distinct and have no verified TOTP factor enrolled. MFA remains covered by the separate security integration test.
- Added the four owner-provisioned CI secrets for Account A/B email/password in `docs/TWO_ACCOUNT_ACCEPTANCE.md`; project URL/publishable key reuse the existing non-production security-test secrets. No service-role key is used.
- Source/CI/docs commits: test `e36ad1ec19430600f67a50bd4c452db00315052f`, RLS-compatible assertion `f5722ca9e5eb5e6454971d0c0169f0235c0f4abc`, workflow `d7db9c9b4a9dd6066585fbc55a91f8f8eb4383dd`, manual checklist `c3e7251b2b92f42aee4162fc16866d9a835b8ca5` and test-account prerequisite `21203fb3d1d5a9d0a0c9eda17ed8a72fbae47a77`.
- Runs #948 and #949 failed before runner allocation (`runner_id=0`, empty runner name, zero steps). The new Deno test has not executed or been syntax/type-checked by CI. The Codespaces Android JVM build and Compose emulator suite also remain pending.
- Current source inventory: 189 tracked files, 90 SQL migrations, two Android instrumentation test classes, one Android JVM test class and three Supabase test files.
- Latest verified APK remains Build #771 (`0.2.3+771`). Do not mark any newer source as build- or device-verified.



### 5 December 2026 — Product parity report and execution-plan reconciliation

- Added the executive Facebook + Messenger vs. NEXO feature comparison, practical parity scorecard, explicit account-security/E2EE boundary and eight-priority roadmap requested in the master execution prompt. The detailed implementation audit remains below it as the feature-level source of truth.
- Reconciled stale security statements: TOTP MFA, AAL2 checks, server-side session enforcement, active-session revocation, registered-device management, security alerts and AES-GCM encrypted local account sessions are now documented as implemented in source. Device/two-account acceptance and dedicated CI credentials remain pending.
- Updated the historical Build #717 snapshot to the latest still-verified Build #771 (`0.2.3+771`, run `47285720034`, source commit `b9baeaca8482800b5a2a871ebbf671c07fc45833`).
- Inspected Actions runs #942–#945. Each build job failed within 1–2 seconds, had `runner_id=0`, an empty runner name and zero steps; the job records also expose no log URL. The log download for #945 returned `BlobNotFound`. These runs never reached checkout or Gradle and therefore provide no Kotlin/compile/test result. The failure is at runner/job startup; the precise account/service cause is not exposed by the available API. Do not change Kotlin source to address this without a runner error.
- The shared design-system migration and custom-toolbar status-bar inset fix remain source-committed but unverified by a fresh Codespaces build/emulator run. The connected session exposes GitHub source and Actions metadata but no interactive Codespaces shell or Android emulator control.
- Next execution priority: diagnose Actions runner/job startup failure, then run the owner-controlled Codespaces build and the Compose emulator suite. This session's connected tools expose GitHub source/Actions metadata but no interactive Codespaces terminal or Android emulator control; the build cannot be truthfully reported as run from this session.


### 4 December 2026 — Full Facebook + Messenger parity audit and master plan

### 4 December 2026 — Phase 1 shared design foundation and first integration build

### 4 December 2026 — Phase 1 navigation/profile media batch — Build #729

### 4 December 2026 — Phase 1 signed-out saved-account picker integration — Build #749

- Added a saved-account picker to the signed-out login screen. It lists only account slots with a currently authenticated active session or a persisted encrypted session; it does not display stale registry entries with no usable session.
- Connected picker selection to the account-switch flow already used by Settings. The account slot is activated before the app resumes the authenticated session, and existing auth/session restoration remains in place.
- Build #749 / run 47279545708 succeeded for source commit 1b59323c09170346a48e3826e04b7e996f48baa7. Android compilation and the workflow's APK packaging/update publication steps passed.
- Phase 1 checkboxes for encrypted session storage, account management, push isolation, signed-out account picker and secure multi-account add/switch/remove are now checked. The earlier explicit deferral of phone OTP remains in force; do not implement phone authentication or recovery until reopened by the owner.

### 4 December 2026 — Phase 1 TOTP MFA, session management and security alerts — Build #771

- Added `NexoMfaScreens.kt`: TOTP enrollment with QR/manual setup key, code verification, factor removal, backup authenticator enrollment and a sign-in challenge screen.
- Updated `MainActivity.kt` to check Supabase Auth's current/next assurance levels before showing authenticated destinations. MFA verification is required when a verified factor exists; a failed security check fails closed. Push token sync and authenticated UI effects run only after the gate passes.
- Added migrations `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` and `20261204064551_nexo_mfa_realtime_enforcement.sql`. The PostgREST pre-request hook protects direct requests and SECURITY DEFINER RPCs; restrictive RLS policies protect authenticated public tables, Storage objects and Realtime messages for enrolled users.
- Added migration `20261204064855_nexo_security_devices_and_alerts.sql`: private security-event inbox, trusted notification-device registration alerts and an RPC to deactivate other devices.
- Added migration `20261204064945_nexo_security_event_access.sql`: private, owner-scoped security event retrieval and read-state updates.
- Added migration `20261204065511_nexo_per_session_management_and_revocation.sql`: link FCM registrations to Auth session IDs, enumerate current user's active Auth sessions, revoke an individual session, delete its refresh-token lineage, disable its associated push registration, record a security event, and reject revoked JWTs through PostgREST/Storage/Realtime checks.
- Updated `nexo-call-session` to require AAL2 when the user has a verified factor and to verify that the Supabase Auth session still exists before privileged call lifecycle actions.
- Added `NexoSecurityRepository.kt` and Settings UI for active login sessions, individual revocation, registered notification devices, bulk sign-out of other sessions, and security alerts.
- Supabase live verification confirmed all five migrations applied, the authenticator role has `pgrst.db_pre_request=public.nexo_mfa_pre_request`, 17 existing public-table AAL2 restrictive policies plus Storage, Realtime and the security-event policy exist, and session/security RPCs are executable by authenticated users.
- No SMS provider, paid infrastructure or new third-party service was introduced. Mobile-number OTP and recovery remain explicitly deferred by the owner.
- GitHub Actions Build #771 / run 47285720034 succeeded for source commit `b9baeaca8482800b5a2a871ebbf671c07fc45833`; Kotlin compilation, ABI APK preparation and in-app update publication passed. App version: `0.2.3+771`.
- Owner device acceptance remains pending by design. Next unblocked Phase 1 item: profile lock, pinned posts and the remaining profile sections; mobile OTP is deferred and must be skipped unless the owner reopens it.

### 4 December 2026 — Phase 1 encrypted multi-account session batch — Build #745

- Added NexoEncryptedSessionManager.kt: each account slot stores its Supabase UserSession encrypted with AES-GCM using a non-exportable Android Keystore key. The saved-account registry is encrypted separately; no password or service-role secret is stored.
- Reworked SupabaseClient.kt into an account-aware client factory with isolated session-manager keys. Existing default sessions are migrated from the exact Supabase 3.0.1 URL-scoped SettingsSessionManager key into the encrypted primary slot.
- Added NexoApplication.kt and registered it in AndroidManifest.xml so the active account client is initialized before UI, Firebase services or workers access it.
- Added SettingsScreen account management: add a new account slot, switch to a saved session and remove a saved session locally without deleting the NEXO account or its server-side content.
- Bound authentication identity registration to the client/slot pair so late session events cannot be written into a newly selected account slot.
- Hardened push privacy: FCM registration and removal are serialized with a Mutex; switching accounts unregisters the previous device first; logout unregisters and signs out atomically; switching is blocked if the server does not confirm device deactivation. Live SQL inspection confirmed nexo_push_remove_device returns a boolean and deactivates only the authenticated user's device row.
- No database migration or paid provider change was made. The remaining account-switcher gap is the signed-out saved-account picker; add it before checking the full multi-account task.
- Source batch commits include: 1e828bc2c30dba5ca7d2e97fd0518eacc04af561, cd14a6f468f8d97ba2dd819a145cd1a0ee339e7e, 4fec6f13d710cd95c2ba1dee3704b11d8328a229, 9856eb439f713aebb6aeffe55634db08e1c8a241, 456666dc48116efed20df7473c60fe59ee2740a4, 006e9bdbd4e7e1424601028660cf48ddc03944db, b4e021e93ce857b5c97a7c1103a14d93c9550a42, 9f612377e709f4dbef5ef43227596cc4c9031d37, 8a7663f43ff2f52e21297592afb8c8f3c1dd7915, b3e7511f0907c9ce18d1fa8cec30403a5157b669, 801b7c346ed47a6907bd2edf5ab1561a37ac1ae8, b8997e5242224dae923f860fea69daab6de584bf, 1f0b206ba618cf81862d2c5f2c27f0d1833e94f0.
- GitHub Actions Build #745 / run 47278623585 succeeded. APK compilation, ABI packaging and in-app update publication succeeded. Version convention: 0.2.3+745.
- Owner device/two-account tests remain pending. Next Phase 1 tasks: signed-out saved-account picker, TOTP MFA/security flow, profile lock/pinned content, complete design-system migration and automated test scaffolding.

- Removed the unreachable Tab.More enum/navigation route that rendered a duplicate Home feed; preserved the real Home, Friends, Videos, Groups, Profile, Messages, Discover, Channels, Notifications and Settings destinations.
- Added dedicated Photos and Videos tabs to own and other-member profile pages. Both filter the existing media gallery results returned by the privacy-aware member media RPC; no new data exposure or database migration was introduced.
- Improved the shared group loading state to center in the remaining screen space.
- Source batch commits: 93bb274a7c4440ebdc85744347fe21d2876c21eb, 0ce43853a8658306d2587818ce6d5d5011021e09, 78ce973805417bc4c2b80353d2d9c7320a2cff10, ce84fa23bb04e51140ab56a82b4e5f976aad590f, 8933c8c4ddfa7100302b0b8d98ab8658b13e8c0d.
- GitHub Actions Build #729 / run 47275895689 succeeded. APK compilation, ABI packaging and in-app update publication all succeeded. Version convention: 0.2.3+729.
- Read-only Supabase review confirmed account_settings.two_factor_enabled exists, but no corresponding public security/MFA RPC or user-facing MFA flow was found. Do not treat the flag alone as active two-factor authentication.
- Next Phase 1 work: finish app-wide design-system migration and navigation polish, assess secure multi-account session architecture, profile lock/pinned content, security settings and automated test scaffolding. Mobile OTP remains deferred by the owner's earlier instruction.

Prior-history constraints reconfirmed: Firebase is already implemented and must not be duplicated; calling credentials stay server-side in Supabase Secrets; the owner deferred device/two-account testing until the implementation pass is complete; mobile OTP was previously paused and remains deferred.

- Added app/src/main/java/com/nexo/community/NexoDesignSystem.kt with shared semantic NEXO colors, spacing/radius tokens, light/dark Material 3 theme, reusable section header/card and loading/empty/retryable-error components.
- MainActivity.kt now uses NexoTheme(darkMode = dark) so the app shell and all screens inherit one central theme.
- GroupsScreen.kt now uses shared section-header, loading, empty and retryable-error components while preserving its existing group repository and actions.
- Removed unused demo-only DemoPost/FeedScreen/PostCard/Avatar/SimpleScreen code from MainActivity.kt after confirming there were no active references; the active Home route remains LiveFeedScreen.
- Source batch commit: 64abf9c189450e13deb4931bc5bc0eebe944c878.
- GitHub Actions Build #724 / run 47275044272 succeeded. APK compilation, ABI packaging and in-app update publication steps all succeeded. Version convention: 0.2.3+724.
- The shared design-system foundation is complete; full migration of every screen, typography/component tokens, adaptive navigation, account switching and the remaining Phase 1 items are still open.

- Re-scanned the live main branch recursively: 153 tracked files; reviewed the core app shell, auth, feed, posts, stories, short videos, profiles, friend/discovery, groups, channels, messaging, calls, notifications, settings, privacy, build workflow, migrations and live public-table inventory.
- Identified the explicit mobile OTP and mobile recovery limitations in AuthScreen.kt.
- Confirmed the current app build #717 succeeded for commit 06f5325710039bd507d5d929ce5a799eae4de288.
- Replaced this README with the complete feature parity audit, architecture map and five-phase chronological work plan.
- First unfinished implementation priorities are Phase 1: complete shared design system/app shell/navigation, secure account switching, profile parity and security settings. Mobile OTP remains deferred by the owner's earlier instruction.
- Device/runtime tests remain pending for the consolidated test round.



### 4 December 2026 — Autonomous continuation resumed

- Re-read the live README and continued from the first unchecked non-deferred Phase 1 item. The two phone-authentication tasks remain explicitly deferred and were skipped.
- The remaining security-integration CI task requires a dedicated non-production Supabase account and four GitHub Actions secrets. The live test and workflow step already exist, but the connected GitHub interface does not expose Actions secret management. No dedicated non-production credentials were available in the retrieved project context. A test user was not created in the production Supabase project, and no paid Supabase branch was provisioned because that would introduce infrastructure cost. Keep this item unchecked and continue with other unblocked work.
- Searched the retrievable Library for the separate Master Development Report; no NEXO report was found. Relevant prior conversation retrieval returned the continuation constraints but not the missing report. The live README and repository remain the source of truth; no historical implementation details were invented.
- Inspected GitHub Actions Build #839 / run 47295501674. It failed during Kotlin compilation because MainActivity.kt contained one extra closing brace at line 1415. Removed the unmatched brace in commit 838dcebd05eba7120a84ceb429396e4161d18671; a new integration run was started.
- Extracted the owner-only profile pin menu item into NexoProfilePinAction.kt and integrated it into the existing post menu. Added an injectable member-Reels page loader so the profile Reels empty/error states can be tested without live network data. Added Compose UI coverage for owner pin/unpin, non-owner pin-action absence, own-profile Reels empty state and other-member Reels empty state.
- Profile UI test batch commit: 0191b906987d690ba4a7960549e13fe6423bf46a. GitHub Actions Build #843 / run 47298277394 is still running; do not mark the UI test subtask complete until emulator tests and the full build pass.
- Live owner/friend/non-friend/blocked-user acceptance remains a separate owner/device test and must stay unchecked until exercised with dedicated test accounts.


### 4 December 2026 — CI failure investigation and remediation

- Reviewed recent failed Actions runs #843, #839 and #832, plus cancelled intermediate runs. Cancelled runs were superseded by newer pushes; they are not independent code failures.
- Build #839 failed on an extra closing brace in MainActivity.kt. Corrected in commit 838dcebd05eba7120a84ceb429396e4161d18671.
- Build #843 passed setup, Deno Edge Function security tests (6/6), project/icon checks, dependency diagnostics and Android JVM unit tests. The Compose emulator step failed before running tests: emulator startup explicitly reported `Software CPU emulation (-accel off) is not supported` because the GitHub-hosted runner has no KVM/hardware acceleration.
- Fixed the emulator configuration in commit 6952988a26384cddcb8afb4d51050be1e288667b by setting `ANDROID_I_WANT_MY_TCG=yes` for the emulator action. Applied it at the whole-job level and added a 45-minute job timeout in commit bd73510e6c0eab284795a61e7d7625a6c7148a71.
- Re-ran the updated workflow. GitHub Actions runs #844 (attempts 1–3) and #845 (attempts 1–2) failed before runner allocation: the job objects report `runner_id: 0`, empty `runner_name`, and no steps/logs. This is a GitHub-hosted runner provisioning failure; the updated emulator setting has not yet been exercised. Do not mark emulator UI tests as passed.
- The older Build #832 security integration type-check failure was fixed in the later source by explicitly typing the test client as `SupabaseClient<any, "public", any, any, any>`. The Deno security unit gate passed 6/6 in Build #843. The live Supabase integration test is currently skipped because all four dedicated test secrets are empty; it is not a live integration pass.
- Current CI state: Android JVM unit tests passed in Build #843; Compose UI tests and subsequent XML/APK/package/publish steps remain unverified until a GitHub-hosted runner is allocated. No production Supabase user was created and no production credentials were used.

### 4 December 2026 — Full Actions history audit and emulator CI remediation

- Audited all 137 Actions runs currently returned by GitHub (100 on page 1 and 37 on page 2): 11 succeeded, 119 were cancelled/superseded by newer pushes, and 7 concluded as failures. The cancellation-heavy history is consistent with the workflow's intentional `cancel-in-progress: true` concurrency policy; cancellations are not counted as independent source failures.
- Reviewed job steps/logs for the seven failed runs and identified these distinct causes:
  - #712 / run 47267774529: `SettingsScreen.kt` referenced an unresolved generated `BuildConfig` symbol. The current source no longer contains those references; the later Build #717 passed the full APK build/package/publish path.
  - #786 / run 47291140197: NEXO launcher resource symbols (including `ic_launcher`) were unavailable during Kotlin compilation, causing downstream notification-builder symbols to be unresolved. The workflow now extracts and validates the committed icon-resource archive before unit tests and APK compilation.
  - #832 / run 47294213858: Deno Supabase integration test type mismatch (`TS2345`) for the typed Supabase client. Fixed by explicitly defining the test client type in the security integration test. Later security gate execution passed; live integration remains skipped unless dedicated non-production test secrets are configured.
  - #839 / run 47295501674: extra closing brace in `MainActivity.kt`; corrected in commit `838dcebd05eba7120a84ceb429396e4161d18671`.
  - #843 / run 47298277394: JVM unit tests passed and Deno security unit tests passed 6/6, but emulator startup failed because the runner did not expose usable hardware acceleration and recent emulator builds reject unsupported software CPU mode. Instrumented tests did not execute.
  - #844 / run 47300892010 and #845 / run 47301193652: GitHub marked the job failed before runner allocation (`runner_id: 0`, no runner name, no steps/logs). These are hosted-runner provisioning failures, not application compile/test diagnostics.
- Existing emulator job-level `ANDROID_I_WANT_MY_TCG=yes` remains as the documented fallback for recent emulator builds when KVM is unavailable.
- Added an explicit pre-emulator KVM-permission step using the Android emulator runner's documented Linux udev rule, checks whether `/dev/kvm` is accessible, and retains TCG fallback if it is not. Workflow change commit: `e3c31bea7f0718310c3b28371dd5b538011762e8`.
- Build #846 / run 47301885334 was triggered by that workflow change but again failed before runner allocation (`runner_id: 0`, no steps/logs). Therefore the KVM setup is committed but has not yet been exercised; do not claim emulator tests are fixed or passed until a runner starts and completes them.
- Current verified status remains: Deno Edge Function security tests passed 6/6 and Android JVM unit tests passed in #843; Compose instrumentation, XML/APK build and update publication are pending a successful runner allocation. The four live-security-test secrets are still unavailable through the connected GitHub interface; no production account or paid infrastructure was created.
- Re-ran Build #846 / run 47301885334 after adding the KVM-permission step. Attempt 2 also failed before runner allocation (`runner_id: 0`, no runner name or steps), so the workflow changes remain untested by the hosted runner. Public GitHub status currently reports Actions operational; the run-level metadata does not expose a cause for this individual pre-allocation failure. Do not attribute it to a confirmed active platform incident.

### 4 December 2026 — Follow-up emulator workflow diagnosis

- Inspected the full #843 emulator log, not just the job conclusion. The action reported `disable Linux hardware acceleration: true`, then the emulator rejected `-accel off` because the required `ANDROID_I_WANT_MY_TCG=yes` opt-in was not present in the emulator process environment. The Compose tests never started.
- Corrected the workflow in commit `ccbf8efcda789fa7fd84669a0c76e5f0be061c04`:
  - Pin `runs-on` to `ubuntu-24.04` instead of floating `ubuntu-latest` (the failed #843 runner had resolved to Ubuntu 26.04).
  - Apply the Android emulator runner's documented KVM udev permission rule before starting the emulator.
  - Export `ANDROID_I_WANT_MY_TCG=yes` through `GITHUB_ENV` and also set it explicitly on the emulator action step, so the emulator process receives the opt-in.
  - Explicitly set `disable-linux-hw-accel: auto` so the action uses KVM when accessible and disables acceleration only when it is not.
- Build #847 / run 47312222108, attempt 1 and retry attempt 2, both failed before runner allocation (`runner_id: 0`, no runner name, no steps or logs). Therefore the updated workflow has not yet run on a hosted runner and emulator success is not verified.
- The repository is private. The connected GitHub interface cannot read the account's Actions billing/quota or repository Actions policy settings. If further runs continue to fail before runner allocation, the owner must check repository Settings → Actions → General and account Settings → Billing & licensing → Usage, then contact GitHub Support with run IDs `47312222108` and `47301885334` if those settings are normal. Do not treat these pre-allocation failures as application-code failures.
- GitHub Status reported a brief Actions degradation earlier on Dec 4, resolved by 02:30 UTC; the latest #847 attempts occurred later, so the public status incident does not establish the cause of these individual failures.

## Temporary alternative CI — Appcircle free Starter

A private-repository alternative build path has been prepared while GitHub Actions hosted-runner compute is exhausted:

- Build helper: `ci/appcircle-build.sh`.
- Setup and limitations: `docs/APPCIRCLE_BUILD_SETUP.md`.
- Provider's published Starter allowance: 20 builds/month, one concurrent build, 30 minutes maximum per build (verify the live plan before use).
- Appcircle supports connecting a private GitHub repository through its GitHub App. Keep NEXO private and grant access only to this repository.
- The prepared script runs Android JVM unit tests, Deno call-session security unit tests, builds the four ABI debug APKs, and copies the APKs into Appcircle's artifact output directory.
- Emulator/Compose instrumentation, live Supabase security integration and automatic Supabase update publication are deliberately not claimed as migrated. They require separate setup/verification.
- **Account eligibility:** Appcircle's terms require the customer to be legally able to enter a binding contract. If the repository owner is not legally eligible, a parent/guardian must own and manage the Appcircle account and authorize access. Do not misstate age or share credentials.
- The existing GitHub Actions workflow is unchanged. Do not trigger extra GitHub-hosted builds until the included allowance resets.

This alternative is prepared in source but is **not yet connected or tested**. First setup requires an eligible account owner to authorize the Appcircle GitHub App and create the build profile; then run one manual build and verify its artifacts.

- Follow-up CI cost guard: the Android workflow push trigger now ignores `docs/**`, `ci/**`, and `.github/workflows/**` in addition to `README.md`. Manual `workflow_dispatch` remains available. This prevents documentation, helper-script and workflow-only edits from needlessly attempting hosted builds.

## Build NEXO in GitHub Codespaces

Use the private GitHub Codespaces cloud build environment when GitHub Actions included compute is exhausted. The Linux build runs on GitHub infrastructure; no personal phone or computer is used as a runner. A browser is only the remote interface. Setup and manual APK build instructions: [docs/CODESPACES_BUILD.md](docs/CODESPACES_BUILD.md).

Codespaces has a separate, limited monthly free allowance; it is not unlimited. Stop the codespace when idle and do not enable paid usage for this workflow.


### 4 December 2026 — Codespaces cloud-build preparation follow-up

- Rechecked the live `main` branch and confirmed the Codespaces dev container, Android SDK/Gradle setup script, manual APK build script and setup guide are present. The current branch head before this update was `498edd4328498de1839303d7241febba0c32132b`.
- Corrected the Codespaces guide wording: the build executes on GitHub's cloud Linux VM; a personal device is not a build runner. The browser is only a remote interface.
- Added `.devcontainer/**` to the Android workflow's `paths-ignore`. The Codespaces configuration commits had unnecessarily triggered GitHub Actions runs #851 and #852. Runs #848–#852 have no job steps recorded, consistent with failure before runner allocation; no Android build or test ran in those jobs. This change prevents future cloud-environment-only edits from consuming Actions attempts.
- Rechecked Build #843: Deno security unit tests and Android JVM unit tests passed, but the Compose emulator never booted (ADB could not find `emulator-5554`; the action timed out). Instrumented UI tests and subsequent APK compilation/package/publication were not reached. The profile pin/Reels UI test coverage exists in `NexoProfileUiTest.kt`, but remains unverified until an emulator run completes.
- The Codespaces build script intentionally runs JVM unit tests and creates a debug APK; it does not run emulator instrumentation or publish the in-app update manifest. No build is claimed until the cloud command is executed and its output is verified.
- The latest verified Android APK remains Build #771. No source-code build result is inferred from the later runner-allocation failures.


### 4 December 2026 — Codespaces build self-repair

- Updated `ci/build-apk-codespaces.sh` so it automatically runs `.devcontainer/setup-android.sh` whenever Gradle or Android `sdkmanager` is missing, instead of stopping with the generic “Gradle is not installed” message. It now verifies both executables after setup and prints the exact missing path if setup still fails.
- Change commit: `b725a4abd82addd36a4c53119d5b92239dc9b59d`.
- The change is committed but has not been executed inside the owner's Codespace. APK generation and tests remain unverified.


### 5 December 2026 — In-app update and build-signing recovery

- Root cause of the uninstall requirement: Codespaces and GitHub Actions were signing debug APKs with different debug keystores. The previous Actions workflow cached a runner-generated key; Codespaces used its own `~/.android/debug.keystore`.
- Added `ci/sync-debug-signing-key.sh`. In the original Codespace, it verifies that the persistent keystore's SHA-256 certificate fingerprint matches the existing universal APK, then pipes the key directly into the GitHub repository Actions secret `NEXO_DEBUG_KEYSTORE_BASE64` through `gh secret set`. It does not print or commit key material. The owner must run this once from the same Codespace that created the currently installed APK; the connected GitHub tools do not expose secret-management or the Codespaces filesystem.
- Removed the GitHub Actions keystore cache and added restoration of `NEXO_DEBUG_KEYSTORE_BASE64` before APK packaging. Actions will fail closed if this secret has not been configured; no different-signature APK should be published.
- Changed Actions version codes from the GitHub run number to a UTC date-based sequence plus the increasing run number. This places the next code above the timestamp-based version code used by the Codespaces APK already installed and keeps subsequent Codespaces/Actions versions in a common increasing sequence.
- Hardened `AppUpdateRepository`: after download and checksum/package/version validation, it compares the installed app signing certificate with the downloaded APK certificate before offering Android's installer. A different signer is rejected before installation.
- Extended `nexo-app-update-publisher` with authenticated Codespaces prepare/publish actions. The server validates the GitHub CLI token, private repository identity, repository write permission and exact current `main` commit before issuing signed upload URLs. The existing GitHub Actions run-validation path remains intact. Deployed active Edge Function version 6 with JWT verification disabled as before; the function enforces its own GitHub token and source validation.
- Reworked `ci/build-apk-codespaces.sh` to run JVM tests, build the universal and all four ABI APKs, verify every APK certificate against the persistent Codespaces key, upload variants via short-lived signed URLs, publish `latest.json`, and fetch it back to verify the published version and four ABI records. It does not require or expose the Supabase service-role key.
- Added the one-time signing setup and release instructions to `docs/CODESPACES_BUILD.md`.
- Follow-up hardening: the Codespaces builder now verifies an injected repository-scoped Codespaces secret against any existing local keystore, refuses publication on a fingerprint mismatch, and checks the GitHub CLI secret inventory for both the Actions and Codespaces entries. The helper now requests the GitHub CLI scopes needed to store both secrets. Latest hardening commits: `c5e215a6663c15a4c7e30cb2ceec6546557931de`, `ed038c15ccf879e41610393cbf0522cd6f5eb389`, `f052e3e77ce6e04498bdef78ed32d2c7661d5f05`.
- Continued the shared NEXO design-system migration without changing backend behavior: own-profile loading/error/actions, member-profile relationship actions and message banners, feed empty/post/share cards, group invitation/photo actions and separators, message-request cards/actions/conversation separators, Settings saved-account cards and updater actions, and Discover relationship actions now use shared components. Commits include `ce8732d5a3ef1d7aef03df2494fcd1b2bba4eb0f`, `1b1b179c1907ff8912743e1d7ffd01c579e6b35c`, `99a9f90c79dc65b59eb96362ce0265e304a4be7f`, `e5f17e62007bf1ca405f11c30c34d987f81dbb74`, `e548fa469e2ded3f1784437b94b1a6d7406c2d5a`, `af3e12a42098755f4a0a326f702bf888d6c2d76f`, `c1c6e4a17c3aa6dcd29a5d5de7341c358918a978`, `c599dedb4be34a32b39d452a090c24ecc7db2427`, `ca148de7689cef8f3feecdbcdcd8b656aa45216b`, `fa01ad21d03116693c727867b6e142ba6a2e3163`.
- Recent Actions runs #861, #863, #866 and #867 each ended before any steps were recorded (job step arrays empty; log archive unavailable). They therefore do not verify or refute the latest Kotlin changes. No new JVM/Compose build result is claimed; use the Codespaces build script for the next actual validation.
- Source commits: `5d0d465c55a08aaf060c78ec74b8b38255477838`, `ad44c902fb2ffd29d770391e25fb701a45544cf1`, `5d8e2dae5558699da6aeeecf0305518b9bf70063`, `3d26e6a7e805a2863f9e7da36b97c02ab80adbb5`, `e638f08d4039a3a638b83ac1a5c764d961416d63`, `0861424eb60f439dbc320f792def960251fdbaba`, `54fef25d9ba44ae9cee25191f49ffb15b925c847`, `bc40358b29352062e56edca2371de7606393f6bc`, `b081afd33ffdf690e96d0f2d7df892c07ccffbc1`, `88161cb6bed405d1439491fbe62dcaf95d63d099`.
- **Verification status:** Edge Function deployment returned ACTIVE version 6. Repository code/configuration is committed. The signing-secret sync, Codespaces build, live publisher call, manifest verification and in-app update installation have **not** yet been run in the owner's Codespace/device. Do not mark distribution complete or ask the owner to install an APK until the build script prints its successful publication verification.
- Required one-time action from the original Codespace (keep this Codespace until it completes): `git pull origin main`, then `bash ci/sync-debug-signing-key.sh`. The helper verifies the installed APK's certificate against the original Codespaces keystore and stores that same key as both the repository Actions secret and a NEXO-repo-restricted Codespaces user secret. It may ask the owner to complete GitHub CLI browser/device-code authorization with `repo,codespace` scopes; it intentionally unsets the default Codespaces token because that token cannot manage secrets.
- After the helper confirms both secrets were saved, run `bash ci/build-apk-codespaces.sh`. The script checks that the local keystore matches the canonical Codespaces secret, builds/test packages all four ABIs, verifies signatures, and publishes via the authenticated Supabase Edge Function. The build/publish must print `Published and verified NEXO update ... with 4 ABI APKs` before the user is asked to install anything.
- **Install instruction:** do not uninstall or manually sideload another APK. Only after the verified publication message, open **NEXO → Settings → App updates → Check now**, then follow Android's update installer. The identical signature and higher versionCode should allow an in-place update preserving app data.
- Resume the master app plan without checking tasks that are still awaiting dedicated non-production security test accounts or emulator/device acceptance. The next UI implementation stream remains the profile pin/Reels acceptance coverage and the remaining app-wide design-system migration.

- Follow-up UI migration on 5 December: Notifications now use shared loading/error/empty primitives and Legal screens use the shared divider. Commits: `a8374ffbd356b75922b734d1f0897f1e0a96e17f`, `87956a1bda34e502699683dc0790d6702a0af646`.
- The Codespaces builder now verifies any injected `NEXO_DEBUG_KEYSTORE_BASE64` against the local keystore fingerprint, requires both GitHub Actions and repo-restricted Codespaces secrets, and refuses publication on any mismatch. Commit: `f052e3e77ce6e04498bdef78ed32d2c7661d5f05`.
- Documentation now gives the safe sequence: `git pull origin main`, `bash ci/sync-debug-signing-key.sh` once in the original Codespace, then `bash ci/build-apk-codespaces.sh`. Never uninstall the current app. Only install after the script verifies the published four-ABI manifest.


- Further shared-component work after the previous log entry: added accessible leading-icon and semantic color slots to the shared NEXO primary/outlined buttons; migrated own-profile Edit/Create actions, member-profile Message action (preserving the teal style and loading state), and the Home composer Post action. Inbox error/loading/empty states now use the shared retry/loading/empty components. Added Compose tests for the new leading-icon button APIs. Source commits: `86da6119a580a976ce8133193140ed6190e988de`, `e3633703a2d2a57ae956df3b8edaa0ea326d441e`, `480d54d3798f851105d6ed8b84f93b0511a6f963`, `eb0fec38636d621a12f8b774bf19f7b85b07b72b`, `684be220b99b3a3345b91cc42324b3a43ac4882d`, `d334e3fa5af306fa9436c566ef5914fa01e3a9b0`.
- Tightened the release gate again: a Codespace must either possess the verified local sync marker from the original key handoff or prove that its local keystore fingerprint matches the injected repo-scoped Codespaces secret. Otherwise it fails before build/publication. Commit: `004ca7bd1fd47ead695fd2d579427b2560203e90`.
- GitHub Actions Build #877 / run `47481118447` was queued for the shared-button Compose tests. It has not provided a test result yet. Earlier #861, #863, #866, #867, #869 and #876 had failures before any build job steps were recorded. Do not mark compile, JVM or emulator UI tests as passed until a real runner completes them.


- Codespaces prerequisite fix (5 December): added `ci/ensure-gh.sh`, which installs GitHub CLI when missing (OS package manager first, then official release archive with SHA-256 verification). Both signing-key synchronization and the Codespaces release builder now invoke this shared bootstrap instead of stopping with `Required command not found: gh`. Commits: `a3cc12d6928e674db393045d17675895f5c02d2b`, `5004cc2787e63a83fb67b38faea4d25203ef7440`, `9e3583f4440eccfec4dc867dbf4a31faed925277`.


### 5 December 2026 — Root toolbar correction and shared action migration

- Fixed the duplicate top-bar issue reported during owner review. The root app shell now renders the custom NEXO bar in the `Scaffold` topBar slot and no longer renders a second centered Material top app bar. Search, Messages, Notifications and drawer actions are retained; the global bar is hidden on conversation, member-profile, legal and privacy-settings routes so those surfaces can use their contextual navigation. Source commit: `ed37fe573d8c77fa81cef0e68031a0f62c8c1f39`.
- Extended `NexoPrimaryButton` and `NexoOutlinedActionButton` with compact content padding, custom content colors and loading states. Added `NexoTextActionButton` and a full-content-slot `NexoTextButton` for inline/dialog controls.
- Migrated text actions to the shared component across Auth, Contact QR, Discover, Edit Profile, MainActivity, Messages, MFA, profile albums/featured items, short-video dialogs, privacy settings, Friends, Groups, Channels, Chat, Feed, Profiles, Settings, Reels and Stories. Existing action callbacks and custom inner content are retained.
- Migrated Friends action controls and pagination, Discover pagination, Notifications text actions and the NEXO section-header action to shared controls. Added Compose UI coverage for compact/loading outlined actions, full-slot text actions and text-action loading semantics.
- Source commits in this pass include `5ceab311f3c9a8a1d55f64cd32d94da5ebfd5c92`, `360a860d6e6034c80d2a77e13864946ae1474295`, `d8cd11c1d78ebb55dddf90832a776eaf72f6bc56`, `4d35781f5525ae21fb21fe7f2c107db91a5300ac` and the per-screen migration commits on `main`.
- **Verification:** source changes are committed. The new/updated Compose UI tests have not yet been run against an emulator, and the latest source has not yet been rebuilt in Codespaces. Do not describe these new UI changes as build-verified until the Codespaces build passes.


### 5 December 2026 — Continued shared UI migration

- Converted channel discovery cards, create/search/follow/leave/publisher controls to shared NEXO surfaces and actions; pagination and loading controls preserve existing operation state.
- Converted profile timeline refresh, loading, empty/error surfaces and pagination controls to shared NEXO components.
- Converted story composer media-picker and audience controls, feed pagination and audience selectors, Chat shared-post previews and album/call actions, and Privacy Settings cards/save action to shared components.
- Converted Chat's visual separators to the shared divider. Fixed one intermediate component-name replacement artifact in the profile timeline before finalizing the source.
- Compose UI coverage now includes the shared filled, outlined, text-action and full-slot text-button loading/disabled semantics and content rendering.
- Source commits in this continuation include `4773e524ca62ee732f3b94e15e449d0902490f92`, `912a81df7073d863be1743299646fbb5c3d464a4`, `c583aaa71dd3f476693ec2e4b44b1a701cfb3f93`, `ad4ed446b450d9bf897512e94fac0dbbf74f9445`, `2156a50674dcbc4672b5cea98d09846fb2c0004a`, `c0188a16fb7894ccd6f5c4fe19fb31291e1f7c3a`, `cafe907e2c7227d1c34df54520861eae33a32990` and `844699ccca659ff9a59d5d5b237f3ac9881cd223`.
- **Verification:** source-level audit found no remaining raw Card/Button/OutlinedButton/TextButton/HorizontalDivider controls in the migrated Chat, Friends, Discover, Groups, Channels, Feed, Notifications, Settings, member-profile, story-composer and privacy-settings modules (the component implementation itself still uses Material 3 primitives by design). Profile timeline uses shared surfaces and actions after the final correction. The Codespaces build and emulator Compose suite have **not** yet been run against these new commits.
- Owner confirmed that the previous Codespaces release completed its in-app update successfully. That confirms the earlier release pipeline end-to-end, not these newly committed UI changes.
- Expanded the shared migration into Auth (login, registration steps, recovery, saved-account selector and country chooser), Edit Profile (photo/crop/save actions), Contact QR, MFA and device security, profile albums/media/featured sections, and inbox/short-video dialogs. A full-slot `NexoOutlinedButton` keeps the saved-account name/email layout intact.
- Added UI coverage for the full-slot outlined wrapper and custom two-line content. The existing shared-action test suite now covers primary/outlined/text actions, loading/disabled semantics, icons, and full-slot content.
- Source commits in this last batch include `89a3c75426507e358e76727fea0e897603363b94`, `5c42369dd378b9ba1d6163d5181cdf776d3ed1f7`, `9c0ca902eeec4584a9f2574031cc8a4fcbc1594e`, `8165b0951ab5d9ceb66b8a2410fa9884f6499835`, `246b185816c8a9368f3acfc7bf66df777bc302e5`, `32a54251ac2c08cf9ff90f8f41237209ebd55516`, `933fa50188995175bee0dc9b245fca3b7e2029e4`, `655a390a3ab94ec558835be3441e0f50e3768575`, `ebb30312efb1d22ef35833abd20ddab47a86724d`, `2db47483c76470c8161d1b309105cd1be8e9b82c`, `4359bc5f75f31aa8fc356fc5817dd4ab884b80d8`, `fcccdcfabfd0f0bd6bb52b44c3c188bf295031cd`, `0f8097ffab337fcf38378edae9f49cff62c3f2f9`, `78b5ffa69b35937f846a86482ae6ad0c315436af`, `90554808df6530c0c3b5fa667be84d9e58df022f`, `16a0bf8bfd8abf0433125f5597032b5c5f18c830`, `f01fab13ad29f3b3c6a15855652c847fb4959586` and `5dbc56768704af2fc648f45bd6bef56c23817d54`.
- **Verification update:** a source audit across the migrated screens reports no remaining direct Material `Card`, `Button`, `OutlinedButton`, `TextButton`, or divider calls in those screens; no doubled component names or stale `return@Button`/`return@TextButton` labels were found. The shared component implementation intentionally owns the underlying Material primitives. The Codespaces JVM build and emulator Compose test suite remain **pending**.
- Added full-slot `NexoOutlinedButton` so two-line saved-account choices can retain their name/email presentation while using the common outlined shape and spacing. Added a Compose UI test for this custom-content/disabled state.
- Migrated Auth login, registration, recovery, country selection and saved-account actions; Edit Profile crop/photo/save controls; MFA enrollment/challenge and device/session actions; Contact QR, image viewer, inbox pagination, profile albums/gallery/featured items, short-video share/report dialogs and message-read-receipt privacy.
- Source commits in this pass include `89a3c75426507e358e76727fea0e897603363b94`, `5c42369dd378b9ba1d6163d5181cdf776d3ed1f7`, `5dbc56768704af2fc648f45bd6bef56c23817d54`, `dd7cd134831d5d5c7153172222883afb62be71c9`, `e4a302b51e81cb55cdb112bc4ef351b0a68bd778`, `8165b0951ab5d9ceb66b8a2410fa9884f6499835`, `246b185816c8a9368f3acfc7bf66df777bc302e5`, `32a54251ac2c08cf9ff90f8f41237209ebd55516` and `933fa50188995175bee0dc9b245fca3b7e2029e4`.
- Final source audit covers the current Compose screens, including auth, main shell, feeds, groups, channels, chat, inbox, notifications, profiles, profile privacy, albums/gallery/featured, short videos, stories, MFA/device security, QR, legal, image viewer and messaging-read-receipt settings. Direct Material primitives remain only where the shared NEXO wrapper implementations own them.
- **Build checkpoint:** GitHub Actions run #942 (`47486883799`) ended before any job steps were reported (`steps: null`), so it did not compile or test this source. The dedicated Codespaces JVM build and Android emulator Compose suite remain pending; do not publish/install this UI batch until those checks pass.


### 5 December 2026 — Android status-bar inset correction

- Fixed the custom NEXO top bar overlapping the Android status bar. `NexoTopBar` now applies Compose `statusBarsPadding()` after its surface background, so the toolbar reserves the actual system status-bar and display-cutout inset while keeping the surface color behind it.
- The content row remains 58dp high; only the system-provided inset is added above it. No fixed pixel/dp spacer or backend behavior change.
- Source commit: `8745fe24ddcbf0a663a1f1a5523c0ba89ebd4a3d`.
- **Verification:** committed to `main`; compile/device verification is still pending.


### CI Gradle wrapper alignment — 5 December 2026

All seven Gradle invocations in the Android Actions workflow now use the committed `./gradlew` wrapper (Gradle 9.5.0), including dependency diagnostics, JVM tests, emulator UI tests and APK assembly. The runner remains `ubuntu-latest`; the Java/SDK, signing, security-test, emulator and update-publication stages are unchanged. This improves build-tool reproducibility but does not fix the separate Actions runner-allocation failure. The latest observed run (#1042) had runner ID 0 and no steps. The owner has since reported a successful Codespaces build and installation; CI/emulator/two-account acceptance remain unverified.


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


### 5 December 2026 — Codespaces Kotlin compile fixes

- Fixed the missing Compose `Modifier.height` import in `ChannelsScreen.kt`, used by the shared publisher-loading state.
- Added the Compose `sp` unit import to `MainActivity.kt` and changed the fractional NEXO wordmark letter-spacing literal from `Double` to `Float` (`-0.6f`), matching the supported `TextUnit` extension receiver.
- These are compile-only corrections; UI dimensions and visual intent are unchanged. The exact Codespaces build command must be rerun to verify compilation, JVM tests and APK assembly. No successful build is claimed by this source commit.



### Home feed cursor pagination — implemented 5 December 2026

- [x] Add authenticated-only `nexo_posts_get_feed_cursor` for Recommended, Latest, Friends, Following and Favorites. Chronological scopes use a stable `(created_at, post_id)` keyset; Recommended uses favorite priority, feedback priority, relevance score, timestamp and post ID.
- [x] Freeze the Recommended feed's recency calculation with a server-issued `ranking_as_of` value carried between cursor pages. A page reads one extra row to return an explicit `has_more` flag and next cursor.
- [x] Switch the Home feed repository and UI from growing client offsets to server-issued continuation tokens, retaining the old offset API for compatibility. Add a composite active-post timestamp/ID index.
- [x] Add JVM cursor validation/model tests and two-account integration-test source for Friends and Recommended page advancement, complete ranking cursors and incomplete-cursor rejection.
- [ ] Run the cursor integration test with dedicated non-production accounts, and run `:app:testDebugUnitTest`, Compose UI tests and `:app:assembleDebug` on current `main`. Also verify page behavior after new engagement/favorite/feedback changes while scrolling.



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


### 6 December 2026 — Reel creator compile correction

- The owner-reported Codespaces build at source commit `639f527a3434074bbc2f70267dcdf60bc4dfe5de` passed the earlier image-viewer semantics compilation point and then failed at `NexoReelCreator.kt:274`: `PostsRepository.uploadPostAttachment` requires an Android `Context` argument.
- Passed the composable's existing `LocalContext.current` value into the upload call. The selected video reading, media validation, upload flow, draft cleanup, publish behavior and UI state are unchanged.
- Source commit: `6b71657f37c06c244e893a566abe3f420c5865bb`.
- **Verification:** this is a source-level correction only. Re-run `bash ci/build-apk-codespaces.sh` on current `main`; JVM tests, Compose tests and APK assembly remain unverified until a fresh successful log is available.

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
- Expanded `NexoProfileUiTest` to sixteen tests: existing owner/non-owner pin tests, friend and non-friend action fixtures, blocked-member disabled-action/unblock assertions, private versus approved profile visibility, open/back route transition, and the existing Reels/timeline/Featured loading/retry tests.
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


### 6 December 2026 — Realtime reconnect JVM test compile fix

- Fixed `failedInitialJoinNeverSchedulesReconnectReconciliation` by extracting `.state` from the second `onChannelSubscriptionChanged(false)` transition before asserting state fields. The production reconnect state machine is unchanged.
- Root cause: the test chained a second transition but retained the returned `Transition` wrapper, so Kotlin correctly rejected direct access to `hasSubscribed` and `reconnectPending`.
- Source/test commit: `5fcb5d55a5500289d0b8c708ad8f3ab8b4cd9dc9`.
- **Verification:** source-level type flow now matches the `Transition(state, shouldReconcile)` API. The Codespaces JVM test and APK build must be rerun; this change is not yet build-verified.


### 6 December 2026 — JVM test failures after reconnect test fix

- Fixed JVM-only initialization failure in `DiagnosticsRepositoryCancellationTest`: `NexoDiagnostics` no longer constructs an Android `Handler` eagerly during object initialization. The main-thread handler is now lazy and is created only when timeout scheduling/cancellation is actually used. Runtime app behavior retains the main looper handler.
- Corrected two sticker idempotency test expectations. A first send with no previous body must rotate from the draft placeholder key to the supplied generated key; an unchanged retry reuses that generated key; choosing a different sticker/body rotates to the next generated key. Production idempotency logic was not weakened or changed.
- Commits: diagnostics `34347af515af682b78b2879d5142616c48355df6`; sticker tests `c3f94c8880dbc0c9a5fc9b592da25fbaa7e417e6`.
- **Verification pending:** rerun `bash ci/build-apk-codespaces.sh` to execute the 134+ JVM tests and APK build. Do not mark the build successful until that run completes.


### 6 December 2026 — Diagnostics JVM test runtime guard

- Follow-up Codespaces run confirmed the two sticker idempotency tests now pass, but the recoverable diagnostics audit-read test still failed while recording its expected backend exception.
- Identified the remaining JVM-only failure: `NexoDiagnostics.record()` called Android `Log.i()` outside a best-effort guard. Android logging stubs can throw in local JVM tests, which could replace the recoverable repository result with a test-runtime exception.
- Wrapped the diagnostic logcat write in `runCatching`. Diagnostic persistence and Crashlytics were already best-effort; this makes the Android log write follow the same rule. The repository's error result and user-facing error text are unchanged.
- Source commit: `4944f04c29011479fb5f3ea24031793027e548ea`.
- **Verification pending:** rerun `bash ci/build-apk-codespaces.sh`. The new source fix is not yet test- or APK-build-verified.


- **CI note:** GitHub Actions Build #1502 (run `47641831025`) was triggered for source commit `4944f04c29011479fb5f3ea24031793027e548ea` and ended with failure. The GitHub job response contained no step details (`steps=null`), and its log archive was unavailable, so this result does not identify a source/test failure. Codespaces JVM tests and APK assembly remain the authoritative pending verification for this change.

### 7 December 2026 — Privacy-safe Crashlytics context for video failures

- Added a strict screen-label extractor that accepts only static screen_visible labels and updates the Crashlytics custom key nexo_current_screen. It rejects other event types, dynamic route values, IDs, paths and URL-like strings.
- Added safe video diagnostic metadata containing only a normalized operation phase, URI scheme and exception type. Thumbnail extraction failures emit a deduplicated Crashlytics breadcrumb (up to 32 unique keys per process); they do not create a non-fatal issue for each failed media tile.
- Added Crashlytics non-fatal reporting for Media3 player initialization, preparation, release and playback failures. Playback issue details are limited to Media3 error code/name and cause class; the source URL, query string, signed token, media path, user/account data and message content are not recorded.
- Converted ExoPlayer construction failure into a visible retry state. Preparation failures now show an in-player error/retry action, and release is guarded so a cleanup exception is recorded instead of escaping disposal.
- Added four JVM tests: two for static Crashlytics screen-key extraction/rejection and two asserting video diagnostics never include a private URL/token and normalize untrusted tags. Expanded docs/CRASHLYTICS_VERIFICATION.md and docs/VIDEO_PLAYBACK_ACCEPTANCE.md.
- Source commits: diagnostic/player/tests/docs 1a817a0a7d4c920b00196590c50087d3ca07763c; screen matcher correction 7d7ced386553d4be2264786618ea2a2fc573db30.
- Verification pending: static source read-back confirms the matcher now accepts whitespace/separator-delimited static labels. GitHub Actions Build #1639 / run 47766019303 failed in three seconds with steps=null and an unavailable log archive (BlobNotFound), so no build step ran. The latest owner-reported successful Codespaces build predates this Crashlytics/video diagnostics batch. Rerun ./gradlew :app:testDebugUnitTest :app:assembleDebug on current main; no physical-device or Firebase Console receipt is claimed.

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

- Latest video-player reliability fix: player-construction and synchronous media-preparation failures now notify the hosting viewer, so the immersive media screen can leave its loading overlay and expose its retry state instead of remaining indefinitely on a spinner. Source commit: `385fa0e8d9018216f707817fb654f8a150d63762`; full Gradle/Compose and device verification remain pending.

### 8 December 2026 — Registration IP rate-limit hardening follow-up
- [x] Validate and canonicalize trusted Cloudflare IPv4/IPv6 values before hashing; reject malformed values and do not trust X-Forwarded-For/X-Real-IP.
- [x] Expand the Deno regression source to seven test groups and retain the CI test step.
- [ ] Execute the Deno tests on a working runner; the supplemental 19/19 Node 22 IPv4/IPv6 vectors are not a substitute for Deno execution.
- [ ] Deploy registration-check only after Deno verification and migration-source reconciliation.
- [ ] Keep push-worker v9 unchanged until the tracked data-only implementation passes isolated integration and two-device delivery acceptance.

### 8 December 2026 — Latest CI runner result
- Builds #1724–#1728 (runs 47986884116, 47986892632, 47986901540, 47986910570 and 47986997079) were checked through the Actions job endpoint. All five jobs failed before the first workflow step with `runner_id=0`, an empty runner name and `steps=[]`; no checkout, Deno, Gradle/JVM, Android compile, emulator or APK task ran. Details: [Actions runner diagnostics](docs/ACTIONS_RUNNER_DIAGNOSTICS.md).
- A supplemental Node.js 22.16.0 harness of local source-equivalent copies of the four pure Deno suites passed 24/24. This gives additional contract evidence only; the pinned Deno 2.9.8 execution remains open.
- [x] Run the pinned Deno 2.9.8 suites and the Gradle/JVM/APK pipeline on source `6229b47164a87c972698f0f35039a75f82158e6f`. Owner-reported evidence: Deno 24/24, JVM 207/207 (32 suites/reports), APK assembly successful and four ABI update manifest published/verified as `0.2.3+cs.6229b471`. This pass remains valid for that exact source snapshot.
- [ ] Re-run `bash ci/build-apk-codespaces.sh` on the newer `main` head after the instrumentation-test-only repair commits (latest repair commit `6662318ad4e6845dc0cfd4b746aaf48e07cc7d65`); the earlier successful pipeline does not certify this newer Git tree.
- [ ] Verify Compose UI suites on an available emulator; this Codespaces builder does not run instrumentation.
- [ ] Execute SQL security invariants and live security/social integration suites only on a dedicated non-production project with explicit mutation approval and dedicated test accounts.
- [ ] Reconcile the 114 tracked SQL migrations against 112 live ledger records, resolve the 76 mapped version drifts and verify the complete deployment order before any migration replay or forward DDL. The original call-lifecycle SQL and cron side effect are now recovered in source; the posts_foundation and friend/group push ledger gaps remain.
- [ ] Complete two-device, video playback, push delivery and Crashlytics dashboard receipt acceptance; APK publication alone is not device/runtime proof.


### 8 December 2026 — Compose instrumentation compile failure and test-source repair
- Owner-provided output for `./gradlew connectedDebugAndroidTest --stacktrace --console=plain` showed Gradle reaching `:app:compileDebugAndroidTestKotlin` and then failing during Android-test Kotlin compilation. No Compose instrumentation test body ran.
- Corrected the reported test-only issues: removed invalid top-level imports for `assertDoesNotExist`/`assertExists` (retaining supported node-interaction assertion calls); added missing `assertIsDisplayed`, semantics `assert`, click-action, keyboard-injection and state-delegate imports; moved `testTag` to `androidx.compose.ui.platform`; split Reel text-clearance and text-input actions into independent calls using an editable-node matcher; and supplied the current Story overlay photo-filter parameters with selection assertions.
- Repairs were committed only under `app/src/androidTest`, across 16 test files. No production Kotlin, SQL, Edge Function, Auth/Storage configuration or database object was changed. Changes were applied sequentially on the existing `main` branch; latest repair commit: `6662318ad4e6845dc0cfd4b746aaf48e07cc7d65`.
- **Verification pending:** the corrected instrumentation source has not yet been compiled or executed by the owner's Codespaces emulator. Pull current `main` and rerun the instrumentation command; keep the Compose gate unchecked until Android-test compilation and the instrumentation suite both succeed.
- **Milestone 0 remains open; Milestone 1 remains gated.**


### 8 December 2026 — Compose Android-test dependency alignment follow-up
- The next owner-supplied `connectedDebugAndroidTest` log reached Android-test resource merge and Kotlin compilation, but showed two concrete failures: `debugAndroidTestRuntimeClasspath` could not resolve `androidx.compose.ui:ui-test-junit4` because its version was empty, and `NexoReelManagementUiTest.kt` imported `onNode` as a top-level symbol even though it is a member of the Compose test rule.
- Added `androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))`, matching the app implementation BOM so Compose test artifacts receive a managed version. Removed the invalid `androidx.compose.ui.test.onNode` import; the test still invokes `composeRule.onNode(isEditable())` through the rule API.
- Commits: Gradle dependency alignment `93523e7f6f501ae92c0f9334656e62a1c79b55df`; invalid import removal `773cb2a183370465fd78f06a49533e133f3e80bb`.
- A push-triggered GitHub Actions run `47994090249` failed before any workflow steps (`steps=null`); no source compilation ran in GitHub Actions.
- **Verification pending:** rerun `./gradlew connectedDebugAndroidTest --stacktrace --console=plain` on Codespaces after pulling current `main`. The new BOM/import repair is not yet proven by Gradle compilation or emulator execution. Keep Compose and M0 open; M1 remains gated.


### 8 December 2026 — Compose test compilation succeeds; emulator provisioning added
- Owner-provided Codespaces output for `./gradlew connectedDebugAndroidTest --stacktrace --console=plain` now shows `:app:compileDebugAndroidTestKotlin` successful, Android-test resource/Dex tasks successful, and `:app:packageDebugAndroidTest` completed. The earlier unresolved `ui-test-junit4` version and `onNode` import errors are resolved in this run. The compiler emitted only the deprecated `createComposeRule` API warnings; no Kotlin test compilation errors remained.
- The task then stopped at `:app:connectedDebugAndroidTest` with `DeviceException: No connected devices!`. This means the Compose test APK was built but no test methods executed; do not mark emulator acceptance complete.
- The standard Codespaces setup installs platform-tools, compile platform and build-tools, but no Android Emulator package or AVD. Added opt-in `ci/run-compose-ui-tests-codespaces.sh` (commit `2833293763c75fca8a75b7a722b144a33286061b`): it installs the Android Emulator plus API 35 Google APIs x86_64 system image when needed on an x86_64 Codespace, creates a disposable Pixel 6 AVD, boots it headlessly with TCG software CPU emulation and software graphics, waits for `sys.boot_completed`, runs `connectedDebugAndroidTest`, and shuts down the AVD on exit. It fails clearly on Linux ARM64 hosts rather than requesting an unsupported Android SDK host emulator. It uses an already connected ADB device instead of creating a second one. The regular APK builder is unchanged.
- The exact script source was checked with `bash -n` in the assistant execution environment and read back from GitHub. The assistant cannot boot or exercise the owner's Codespace emulator; the actual emulator run and test results remain pending.
- Run `bash ci/run-compose-ui-tests-codespaces.sh` from the repository root after pulling current `main`. The script may download the emulator and system image on first use; it does not publish an APK or modify production/backend data.
- **Compose execution and Milestone 0 remain open; Milestone 1 remains gated.**


### 8 December 2026 — Emulator helper portability and timeout follow-up
- Tightened `ci/run-compose-ui-tests-codespaces.sh` to require an x86_64 Linux host for the SDK emulator, use the API 35 Google APIs x86_64 guest image, and fail with a clear message on Linux ARM64 rather than attempting an unavailable host binary. Google's emulator issue tracker currently identifies macOS on Apple Silicon as the only supported ARM64 host; the Linux ARM64 emulator notes describe source cross-compilation rather than a packaged SDK host tool.
- Changed GPU rendering to the current `-gpu software` mode and increased the first-boot timeout default to 900 seconds for the slow TCG path. The script retains `ANDROID_I_WANT_MY_TCG=yes` plus `-accel off`, as required for software CPU emulation on hosts without KVM.
- Follow-up commit: `559edc24d2c3b7456608eec2a78f5d544b26eb28`. A local shell syntax check passed after these edits; the actual Codespaces emulator boot and UI test run remain unverified.
- Official references: https://developer.android.com/studio/run/emulator-commandline and https://developer.android.com/studio/run/emulator-acceleration.


### 8 December 2026 — Codespaces emulator host-library startup failure and repair
- Owner-reported run of `bash ci/run-compose-ui-tests-codespaces.sh` installed the Android Emulator and API 35 Google APIs system image successfully, but the emulator process exited before boot. The loader reported `libX11.so.6: cannot open shared object file`. The earlier SDK XML version-4 warnings were non-fatal; package installation reached 100% and completed.
- Root cause: the helper selected the regular `emulator` executable, which requires a Linux X11 shared library absent from the minimal Java Codespaces container.
- Updated `ci/run-compose-ui-tests-codespaces.sh` to select `emulator-headless` **after** `sdkmanager` installs the emulator package. Android Emulator release notes document that the Linux headless build removes X11 and PulseAudio dependencies. When an older emulator package has no separate headless executable, the helper checks `ldd`; if `libX11.so.6` is missing it installs Debian package `libx11-6`, then rechecks all unresolved shared libraries and stops with their names if any remain.
- The helper is opt-in and still uses the disposable API 35 AVD, x86_64 host guard, TCG/software CPU mode, software graphics and 900-second boot timeout. Normal APK builds and production/backend configuration are unchanged.
- Repair commits: headless/runtime selection `cd34f56073ede49015dc776de0d2dc077493620f`; diagnostic output correction is recorded in the latest helper commit following it. **No emulator boot or Compose test execution pass is yet claimed.**
- Official reference: https://developer.android.com/studio/releases/emulator (Linux headless runtime dependency notes); headless invocation example: https://chromium.googlesource.com/chromium/src/+/HEAD/docs/android_emulator.md.
- **Next action:** pull latest `main` and run `bash ci/run-compose-ui-tests-codespaces.sh` again. Compose execution and Milestone 0 remain open; Milestone 1 remains gated.


### 8 December 2026 — Dedicated headless emulator launch arguments
- Updated `ci/run-compose-ui-tests-codespaces.sh` so the dedicated `emulator-headless` executable is launched without the regular binary's `-no-window` switch. The standard `emulator` fallback still receives `-no-window`. Both paths retain the same port, cold-start, software graphics and TCG CPU settings.
- Commit: `3396523ac944231001b0dd50923815ea8e63acef`. This source adjustment has not yet been executed in the owner's Codespaces; emulator boot and Compose test execution remain pending.


### 8 December 2026 — Reels navigation naming

- The approved UX direction called for the short-video destination to be labeled Reels, but the primary phone bottom bar and wide-layout navigation rail displayed Videos. Changed the visible `Tab.Videos` label to Reels while preserving the internal route and generic video-media terminology. Updated the feature-comparison and navigation checklists. Source commit: `e3145ce8038da7f2623e797827e34ee8dee045ae`. Runtime navigation acceptance remains pending a working Compose test runner/device.


### 8 December 2026 — Adaptive two-pane Messages source implementation

- Added `NexoAdaptiveMessagesLayout` and integrated it into `MainActivity`: wide Messages layouts retain the `MessagesScreen` inbox in the left pane while showing the selected `ChatScreen` in the right pane; the right pane presents a selection prompt before a conversation is selected.
- Uses `shouldUseNexoTwoPane` with an 840dp default threshold and the existing book-fold 560dp override; `resolveNexoTwoPaneGap` reserves the reported hinge width. The split remains selected only while the Messages tab is active and no profile/legal/privacy overlay is open.
- Compact layouts preserve the previous full-screen chat behavior. Existing notification and call-history targets continue to resolve via `MessagesScreen`'s privacy-filtered inbox pagination; the split keeps the inbox composable mounted during conversation selection so its list state and realtime subscription are retained.
- Four new Compose test methods cover wide selected/unselected states and compact selected/unselected behavior. The test sources are present; actual Gradle/Compose execution remains pending the KVM/Actions runner issue.

### 9 December 2026 — Integration target-origin hardening

- Reject non-standard HTTPS ports in the fail-closed non-production Supabase integration-test target guard; added a Deno regression for a matching project host on port 8443.
- Source commit: `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`. Android Build #2013 / run `48275041937` failed before any step (`steps=null`, independently confirmed empty steps); it did not execute Deno or Gradle. The new test remains pending a Codespaces run.
- The preceding successful Codespaces build on `7eeb37d` verifies the static migration-report inventory guard only; it predates this URL-origin hardening.

### 9 December 2026 — SQL invariant repair and hosted runner result

Commit `554a7717c9b6be0cd3a385eeef298239de94a7d2` restores `supabase/tests/security_invariants.sql` from its last valid source and reapplies the later notification/push assertions in one transaction. A static source audit confirms one transaction, one DO block, one final rollback and no leftover replacement tokens. A five-case standard-library Python structure regression is wired into Codespaces and Android Actions. This source guard has not yet run in Codespaces, and the SQL itself has not been executed against PostgreSQL.

Android Build #2014 / run `48278773519` for this commit failed before its first step (`steps=null`; independent lookup returned no steps). No checkout, Python regression, Deno, Gradle or APK build occurred in hosted Actions. The next owner Codespaces run must verify the new structural regression and the complete release builder. SQL execution and the future profile-lock grant assertion remain gated on a dedicated non-production project.

### 13 December 2026 — Friend/group push migration passes isolated PostgreSQL runtime integration

- Owner-reported run of `bash ci/run_friend_group_push_native_postgres.sh` completed successfully on the disposable Supabase native PostgreSQL runtime. The runner's 14 safety/source-extraction tests and the 20 friend/group migration source-contract tests both passed.
- The actual pending migration `20261207090000_nexo_friend_request_group_invitation_push.sql` was applied to the fresh local test database. All 12 runtime assertion groups passed: friend-request inbox and multi-device push fan-out; per-device deduplication; recipient preference suppression; bidirectional block suppression; inactive actor/recipient and self-event suppression; accepted-request recipient and normalized route; accepted-request preference suppression; group invitation inbox grouping and invitation-specific event IDs; group preference and pending-state suppression; preservation of the three existing inbox trigger bindings while removing only two legacy push-only triggers; internal execute grants, SECURITY DEFINER and empty search_path; and confirmation that no Vault credential or outbound worker HTTP request was used.
- The runner destroyed the local native PostgreSQL stack after completion. No hosted Supabase database, production secret, production migration, external FCM dispatch, or APK build was used.
- Commits on the single `main` branch: feature-flag correction `982e77cf0607f4488758f437e65ca6fd7c398e53`; regression guard `c95815f2e4f8698daf21620d7408a8701586758f`.
- **Gate update:** isolated PostgreSQL runtime validation is complete for this candidate migration. This does not authorize applying it to production; deployment ordering and the wider live migration reconciliation remain open. Compose UI emulator execution also remains unverified, so **Milestone 0 remains open and Milestone 1 remains gated**.
- **Next action:** run `bash ci/run-compose-ui-tests-codespaces.sh` on current `main` and resolve any actual emulator or test failures before changing the milestone status. No APK rebuild is required for this step.


## 21 December 2026 — Native PostgreSQL endpoint guard hardening

- Extracted the combined disposable runner's CLI-returned database URL validation into `ci/validate_native_stack_database_url.py`. It now validates the parsed hostname, port, username, exact `/postgres` admin database path, query and fragment before any test database creation; malformed URL authorities and ports fail closed.
- Added direct regression coverage in `ci/test_validate_native_stack_database_url.py` and wired it into the combined native runner. The static lifecycle guard now checks that strict validation precedes database creation.
- **Verification boundary:** source changes only in this session; these tests and the PostgreSQL integration have not yet been executed. Continue to use the non-root Codespaces command sequence in the execution plan. No production database access or APK build occurred.


## 21 December 2026 — Legacy-feed profile-photo visibility regression coverage

- Expanded the disposable legacy-feed SQL assertions to cover both sides of profile-photo privacy: friends-only photos remain hidden from non-friends, while an accepted friend, a non-friend viewing a public profile, and the profile owner each receive the photo.
- Extended the Python source guard so all positive and negative profile-photo assertions must remain in the runtime fixture.
- This is test-source coverage only. No PostgreSQL execution is claimed; the disposable database suite remains pending because hosted runners have failed before job steps and Codespaces monthly usage is unavailable. No production database or APK was touched.


## 21 December 2026 — Profile-photo regression source review checkpoint

- Reviewed the new SQL assertions, Python source guard, and documentation on current `main`. All four intended SQL cases (friends-only redaction, friend access, public-profile access, and owner access) and their static guard checks are present.
- A repository clone attempt in the available execution container could not resolve `github.com`; no repository test or PostgreSQL command ran. Codespaces is also unavailable under the current monthly free-usage limit, and recent hosted jobs failed before runner allocation.
- Latest source commit: `1bf062dfc8a435163448e5e08a7ad7613825a07e`. Source review is not test execution; the isolated PostgreSQL gate remains open.

## 21 December 2026 — Posts foundation dependency inventory

- Added `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md` with the base posts table contract, all five foundation RPC signatures, exact direct table/column dependencies, RLS/ACL/index/constraint behavior, and the known ordered migration consumers/overlays.
- Confirmed the first mapped consumer (`20261201102602_nexo_posts_comments_read.sql`) also depends on `profiles`, `friendships`, `user_follows`, `auth.uid()` and Supabase roles. The foundation feed RPC additionally needs profile display columns at creation time. The media migration adds separate Storage platform prerequisites.
- Auth runtime contract remains explicitly unverified: the combined runner excludes the Auth service, and source inspection cannot establish whether the native database image supplies `auth.users` / `auth.uid()`. Do not invent that contract or bootstrap it outside disposable databases.
- No bootstrap SQL or static guard implementation yet; this inventory is the prerequisite for that work. No PostgreSQL replay or runtime test was executed; no production DB operation, APK build or release occurred.

- Follow-up baseline refinement: `profiles`, `friendships`, and `user_follows` are additional pre-history prerequisites to verify. Repository code search surfaced fixture definitions and migration references but no authoritative mapped base-table DDL; this is not yet proof of absence. See the inventory's baseline caveat. Do not implement the bootstrap until their origin and required columns are traced.

## 21 December 2026 — Full migration replay blocked by missing baseline provenance

The repository does not contain the original base schema artifact: `supabase/` currently has only functions, migrations and tests, and `docs/BACKEND_MIGRATION_PLAN.md` records that original base DDL is missing. The focused legacy-feed fixture's profiles/friendships/follows schema is synthetic and deliberately narrow; it is not a valid full-replay baseline. Do not create a guessed bootstrap or claim full 112-migration replay readiness. Continue only with isolated focused acceptance and source/static checks until an authoritative baseline is available or a limited synthetic baseline is explicitly scoped. Details: `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.


## 21 December 2026 — Baseline artifact cross-check

- Rejected the existing friend/group and legacy-feed fixtures as production-baseline sources: both are narrow synthetic test schemas with materially incomplete profile/social/Auth contracts.
- Rejected `appwrite/schema/profile-tables.json` as a Supabase baseline: its source note explicitly identifies Android models, a minimal push fixture, and audit notes as inputs; it is only a three-table Appwrite target slice.
- `docs/DATABASE_ACCESS_REVIEW.md` is a catalog/security summary, not a full base-schema export.
- No bootstrap was created from these artifacts. Full replay remains blocked pending an authoritative schema-only source or a separately scoped synthetic-baseline decision.


## 21 December 2026 — Backup/snapshot availability check

- Inspected the complete current Git tree (481 entries; not truncated): no tracked PostgreSQL dump, backup archive, seed baseline, or schema-only SQL exists.
- Current GitHub Actions artifacts: zero. GitHub Releases: empty. No `pg_dump` workflow was found by source search.
- This is a repository-only negative finding; external backups or managed Supabase backups may still exist and were not queried.
- No production database access/export was performed. Full replay remains blocked until an approved existing schema-only artifact is supplied or limited synthetic validation is formally scoped.


## 21 December 2026 — Disposable database creation allowlist hardening

- Hardened the combined native PostgreSQL runner so its database-creation helper accepts only the two fixed synthetic test database names: `nexo_friend_group_test` and `nexo_legacy_feed_test`. Any other name stops before a PostgreSQL query or CREATE DATABASE command.
- Strengthened the static lifecycle guard to require exactly those two creation call sites, the helper-level allowlist, no DROP DATABASE command, cleanup arming before stack startup, and preservation of the temporary work directory when stack destruction cannot be confirmed.
- Verification boundary: source changes only. The Python guard, shell syntax check, native stack, PostgreSQL acceptance suites, and teardown/recovery were not executed in this environment. No production database, APK, or release was touched.


## 21 December 2026 — Acceptance database handoff guard

- Added a static contract check that each disposable database is created before its matching environment variable is exported, and that the corresponding PostgreSQL acceptance script is invoked only after that export.
- The guard also verifies that each acceptance script reads its exact dedicated environment variable, preventing accidental fallback to an ambient or shared database target.
- Verification boundary: committed source only. The Python suite and PostgreSQL runtime were not executed in this environment; no database, APK, or release was touched.


## 26 December 2026 — Auth/Storage platform dependency audit

- Expanded the posts-bootstrap source inventory to include Supabase platform dependencies across the migration set: search hits include `auth.users` (14 files), `auth.uid()` (83), `auth.jwt()` / `auth.mfa_factors` (2 each), `auth.sessions` (1), `storage.objects` (11), `storage.buckets` (7), and `storage.foldername(text)` (7). These are source-search hit counts, not runtime verification.
- Found that MFA/session migrations require more than a synthetic `auth.uid()`: they also reference Auth JWT claims, MFA-factor/session relations, the `authenticator` PostgREST pre-request role setting, and `service_role`.
- The native runner excludes Auth and Storage services. Its database image's provisioned platform objects remain unknown until inspected on a real disposable stack. A narrow synthetic shim must not be represented as full Supabase compatibility.
- No bootstrap SQL or PostgreSQL replay was created/executed. Full replay remains blocked pending a complete platform/baseline contract and usable disposable runtime. Production remains untouched; no APK build/release.


## 26 December 2026 — Migration Auth/Storage/platform dependency matrix

- Added [Migration Auth, Storage and Platform Dependency Matrix](docs/MIGRATION_AUTH_STORAGE_PLATFORM_MATRIX.md), covering all **115 tracked SQL migration files** with direct Auth identity/user relation, Storage, Realtime, Vault, HTTP/pg_net, PostgREST and service-role source markers.
- Source-search inventory surfaced `auth.uid()` in 83 migration files, `auth.users` in 14, JWT/MFA/session dependencies in the MFA/session migrations, and Storage schema references across media, albums, stories, broadcasts, app-update and comment-media migrations.
- Classified the two existing focused PostgreSQL fixtures precisely: friend/group push validates a narrow synthetic trigger/inbox/queue path with inert Vault and local HTTP capture; legacy-feed privacy validates a synthetic claim-backed `auth.uid()` and simplified audience/block/profile-lock rules. Neither validates Auth service lifecycle, Storage service behavior, Realtime, PostgREST MFA hooks or full migration replay.
- Established four validation tiers: source/static, focused synthetic PostgreSQL, Supabase platform integration, and full migration replay. The last two require a genuine disposable Supabase-compatible environment; full replay additionally requires an authoritative pre-history schema baseline.
- Source inventory only. No PostgreSQL or platform runtime was available; milestone remains OPEN.


## 26 December 2026 — Disposable Supabase platform preflight

- Provisioned a separate, disposable Supabase project `NEXO-Isolated-DB-Validation` in Mumbai after the project quote returned **$0/month**. It reached `ACTIVE_HEALTHY` on PostgreSQL 17.12.0.012. Production NEXO was not queried or modified.
- Executed a read-only expanded catalog preflight against the disposable database: **29 probes, 20 present, 9 absent**. Auth roles/schema/users/MFA/session relations and Auth helper functions are present; Storage schema/objects/buckets/path helper are present; Realtime schema/publication and Vault schema/relation/extension are present.
- The fresh project lacks `pg_cron`/`cron`, `pg_net`/`net`, and the authenticator `pgrst.db_pre_request` role setting. These are explicit migration replay prerequisites, not reasons to fabricate Auth or Storage tables. See [Disposable Supabase Platform Preflight](docs/DISPOSABLE_SUPABASE_PLATFORM_PREFLIGHT_20261226.md) and the updated [migration dependency matrix](docs/MIGRATION_AUTH_STORAGE_PLATFORM_MATRIX.md).
- The existing friend/group HTTP-capture fixture remains suitable only for offline queue assertions; it does not prove pg_net delivery. The Auth, Storage and Realtime catalog objects should be used as platform-owned objects, with synthetic test identities/buckets/objects and end-to-end service checks added separately.
- **Verification:** actual read-only PostgreSQL catalog query executed on the disposable project. No Python suite, migration replay, Auth/PostgREST request, Storage API, Realtime delivery, cron, pg_net, rollback or teardown suite has run. The milestone remains OPEN; the missing authoritative pre-history schema baseline still blocks full ordered replay.
- Production database untouched; no APK build/release; only `main` used.


## 26 December 2026 — Isolated worker-platform prerequisites enabled

- Confirmed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available but not installed in the disposable Supabase project; enabled both there using the isolated migration `enable_isolated_pg_cron_and_pg_net`.
- Verified the `cron` and `net` schemas, scheduler relation/functions, HTTP request queue and `net.http_post` function. Expanded preflight is now **27/29 present**; only the PostgREST pre-request setting and authenticator role-level configuration remain absent.
- No cron job or outbound HTTP request was started. No production resources were accessed. Auth/PostgREST, Storage, Realtime, cron execution and pg_net delivery acceptance remain open.


## 26 December 2026 — pg_net schema hygiene verified

- The Supabase issue scan caught the initial `pg_net` registration in `public`. Verified its request and response queues were empty, then recreated it with `SCHEMA extensions` in the disposable project.
- Confirmed `pg_net` remains callable through the `net` schema, and the latest Supabase issue scan reports zero findings with security, performance and health checks complete.
- The only remaining catalog gap is the authenticator `pgrst.db_pre_request` role setting. No cron jobs or outbound HTTP requests were run; production remains untouched.


## 26 December 2026 — MFA pre-request platform migration probe

- Applied the exact tracked MFA/AAL migration to the disposable Supabase project. It successfully created the MFA functions, installed the restrictive Storage-object policy, and configured `authenticator` with `pgrst.db_pre_request=public.nexo_mfa_pre_request`.
- Catalog availability is now 28/29; the remaining false result is the administrative SQL session's own current-setting value, while the authenticator role-level configuration is present.
- The post-migration Supabase issue scan reports three warnings about direct RPC execution grants on the two SECURITY DEFINER MFA functions. Recorded for security/API exposure review; source migration unchanged.
- This proves DDL/catalog compatibility only, not an actual signed-JWT PostgREST request, MFA enrollment, Storage API operation or full migration replay.


## 26 December 2026 — Focused PostgreSQL workflow recheck

- The two isolated database workflow runs triggered by the preflight source changes, `51895387132` and `51895390787`, both failed before runner allocation. Both job records report `runner_id=0`, empty runner name and `steps=[]`.
- No Python source guard, shell runner, PostgreSQL service, fixture, or acceptance assertion executed in either run. These results confirm the GitHub-hosted runner allocation blocker persists; they are not test failures.
- The Supabase disposable project is not a safe substitute for Tier B focused fixtures: the fixtures intentionally create synthetic `auth.uid()` and HTTP capture objects, while a genuine Supabase project owns the Auth, Vault and net schemas. The Python runners also explicitly reject non-loopback database URLs. Do not bypass those safety boundaries.
- Tier B friend/group and legacy-feed PostgreSQL acceptance remain unexecuted. Tier C catalog and the isolated MFA DDL probe have actual PostgreSQL evidence, but no Auth/PostgREST request or Storage/Realtime service flow was tested.


## 26 December 2026 — MFA security advisor warnings resolved in disposable validation

- Root cause: the MFA pre-request and policy helper were SECURITY DEFINER functions in exposed `public`, so their required role grants also exposed direct RPC endpoints.
- Added forward-only migration `20261226100000_nexo_mfa_internal_function_hardening.sql`: moves both helpers to `private`, retains only role execution required for PostgREST hook and RLS evaluation, updates the Storage and public restrictive policies, and repoints the authenticator pre-request setting.
- Applied the exact migration to the disposable project. Catalog/ACL checks and anon/authenticated SQL role-context smoke calls succeeded. Supabase security issue scan now reports zero security findings.
- Historical MFA migration unchanged. No signed-JWT PostgREST request, MFA enrollment/AAL2 denial, Storage upload, Realtime delivery, or production database operation was performed. Milestone remains OPEN.


## 26 December 2026 — CI remains blocked after MFA hardening

The new migration triggered both PostgreSQL workflows, but runs [51896178889](https://github.com/djashiq94/NEXO-Android/actions/runs/51896178889) and [51896178902](https://github.com/djashiq94/NEXO-Android/actions/runs/51896178902) failed before runner allocation (`runner_id=0`, `steps=[]`). No test steps executed.


### 26 December 2026 — Disposable PostgREST verification blocker

The disposable database's MFA catalog/ACL hardening remains verified, but an actual anon Data API GET is currently blocked by Supabase's HTTP 402 `exceed_storage_size_quota` service restriction. A read-only aggregate query found zero `storage.objects` rows/metadata bytes but does not explain the platform quota flag. No quota, billing, spend-cap, storage, or production settings were changed. Resolve the disposable project's platform restriction before repeating the PostgREST pre-request hook and synthetic AAL1/AAL2 tests. See `docs/DISPOSABLE_SUPABASE_PLATFORM_PREFLIGHT_20261226.md` and `EXECUTION_LOG.md`. Milestone remains OPEN.
