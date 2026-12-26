

## 26 December 2026 — Transitive story and session dependency review

- Re-fetched the relevant migration sources from GitHub main and traced the story foundation's helper graph: feed and Storage-path access both delegate to the story audience helper; that helper depends on owner/viewer profile status, both block directions, normalized friendship pairs, and viewer-to-owner follow direction. Story creation additionally checks Storage bucket/path/owner and metadata size.
- Traced per-session behavior: device registration binds the device to JWT session_id; session listing reads auth.sessions; revocation locks and deletes the target user's Auth session, disables devices bound to that session, and writes a security event. The migration replaces the PostgREST pre-request hook with a live-session check; the later forward-only hardening migration moves the final hook/helper into private.
- Extended docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with these chains, runtime implications, and the explicit remaining upstream notification-trigger/call-graph work. Updated README.md to point to the new evidence.
- **Verification:** GitHub main source inspection and documentation update only. No SQL parser, Python suite, PostgreSQL fixture, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run. This is not runtime validation.
- **Blockers unchanged:** disposable Data API returns HTTP 402 exceed_storage_size_quota; GitHub Actions PostgreSQL jobs still fail before runner allocation; authoritative pre-history schema provenance remains unresolved.
- **Safety:** production database and live data untouched; no secrets, quota/billing changes, APK build/release, or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** enumerate upstream notification trigger producers and complete remaining policy/trigger-to-function edges, then map each to focused-fixture versus genuine Supabase runtime coverage.


## 26 December 2026 — Notification producer and audit dependency review

- Inspected the in-app notification center, notification audit trigger, push-block guard, remaining-notification features and mentions/birthdays/story-view migration sources.
- Traced notification producer paths for friend requests/acceptance, group invitations, direct/group messages, post reactions/comments, follows, mentions, story views, missed calls, daily birthdays and system announcements. Mapped each path to the central inbox writer and, where present, push enqueue.
- Confirmed the later push-block-guard migration replaces friend-accept/reaction/comment producer definitions so push enqueue occurs only when the central writer returns a notification ID. This migration-order dependency must be validated against the final function definition, not the earlier migration body.
- Traced the explicit member_notifications audit trigger to nexo_capture_diagnostic_audit(), which attributes authenticated actors and stores operation/changed-column metadata rather than row values. The generic trigger-installation loop applies only to public tables existing at that migration point; later tables need explicit trigger coverage.
- **Verification:** GitHub source inspection and documentation update only. No SQL/Python test, PostgreSQL runtime, migration replay, Auth/Storage/Realtime request, cron execution or pg_net dispatch ran.
- **Remaining:** verify final trigger bindings, producer suppression/idempotency, cron execution, and audit behavior in disposable PostgreSQL. The disposable Data API quota restriction and hosted runner allocation blocker remain unchanged. Production remains untouched; no APK build/release or branch creation. Milestone remains OPEN.


## 26 December 2026 — Profile-lock helper privilege dependency

- Re-inspected `20261204070906_nexo_profile_lock_privacy_enforcement.sql`, the later profile-lock caller definitions, and the existing SQL security invariant. The helper is SECURITY DEFINER with empty search_path and takes an optional caller-supplied viewer UUID defaulting to auth.uid(), but does not itself bind a supplied viewer UUID to the caller.
- The migration grants EXECUTE to authenticated and service_role. The read-only catalog review documents authenticated=true, anon=false, service_role=true. This is a narrowly scoped potential privacy-information oracle, not evidence of exploitation.
- Traced the eight internal SECURITY DEFINER callers (profile media, member friends/profile, post visibility/member timeline/Reels, albums and pinned post). Existing SQL invariants specify the desired least-privilege ACL and require all eight callers to remain postgres-owned SECURITY DEFINER functions.
- Added the finding, safe remediation boundary and runtime acceptance assertions to `docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md`; synchronized README.
- **Decision:** do not add an executable corrective migration or alter production ACLs while migration provenance/replay is unresolved. Queue the narrow revoke of authenticated direct EXECUTE for an ordered forward migration after disposable replay, preserving service_role and owner-context callers.
- **Verification:** source/catalog report inspection and documentation update only. No SQL/Python test, PostgreSQL runtime, migration replay or two-account test was executed. Production DB and live data untouched; no APK/release, quota/billing change, or branch creation. Milestone remains OPEN.
- **Next target:** perform the remaining migration-replacement and policy/trigger call-graph audit, then turn the profile-lock and other high-risk helper findings into a migration-ordered isolated acceptance suite.


## 26 December 2026 — Comment-media Storage policy helper exposure review

- Inspected the full comment-media migration and searched the repository for each of its three policy helper signatures. `nexo_comments_can_upload_media(text)`, `nexo_comments_can_view_media(text)` and `nexo_comments_can_delete_media(text)` are SECURITY DEFINER with empty search_path, have authenticated EXECUTE grants, and are referenced only by the Storage INSERT/SELECT/DELETE policies in the same migration.
- Traced the caller identity and path constraints: upload requires the current user's path prefix and an active comment authored by that user on a visible active post; view resolves the supplied path to a registered active attachment and delegates post visibility; delete allows the attachment comment author or post author, or the owner of an unregistered object under the expected path.
- Recorded a narrowly scoped potential direct-RPC/path-oracle exposure. This is a hardening candidate, not evidence of exploitation. The functions should not have authenticated EXECUTE blindly revoked because Storage policies need to invoke them. A future migration may move them to the unexposed private schema, rewrite all three policies, and preserve required schema/function privileges.
- Updated `docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md` and README with the source evidence, remediation boundary and required Storage/PostgREST runtime assertions.
- **Verification:** GitHub source inspection and exact-name repository search only. No Python/SQL test, PostgreSQL replay, PostgREST request or Storage API operation ran. No migration/ACL or production resource was changed; no APK/release, billing/quota change or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** inventory all authenticated-callable SECURITY DEFINER functions referenced only by RLS policies, separating policy-required execution from direct RPC exposure; then convert high-risk cases into migration-ordered isolated acceptance tests.


## 26 December 2026 — Story and profile-album helper grant regression review

- Traced `nexo_stories_can_view(uuid,uuid)`: it is a SECURITY DEFINER boolean helper with empty search_path; the second argument defaults to auth.uid() but is not bound to the authenticated caller. It evaluates story expiry, active owner/viewer profiles, reciprocal blocks, friendship orientation and follower direction for the supplied viewer.
- Confirmed a source-level migration replacement conflict. `20261202094941_nexo_stories_internal_visibility_helper.sql` revokes authenticated execution and explicitly describes the helper as internal; later `20261205122651_20261205161000_nexo_story_visibility_grants.sql` re-grants authenticated EXECUTE on that helper and the separate Storage path predicate. The grant reopens a potential arbitrary-viewer story-audience oracle.
- Traced the profile-album helpers: all four are SECURITY DEFINER with empty search_path and authenticated grants. The album visibility helper is used by SECURITY DEFINER album/featured-item callers; upload/view/delete path predicates are used by Storage policies. Their hardening must distinguish internal RPC helpers from policy-required execution.
- Updated the semantic dependency review, README and isolated acceptance requirements. No corrective migration, ACL mutation or production action was performed.
- **Verification:** source inspection and exact-name repository search only. No SQL/Python test, disposable PostgreSQL replay, PostgREST request or Storage API test ran. Milestone remains OPEN.
- **Next target:** expand the ACL/caller inventory to other public SECURITY DEFINER policy predicates and build a migration-ordered acceptance manifest covering the profile-lock, story-audience, comment-media and profile-album helper families.


## 26 December 2026 — Policy-helper ACL acceptance manifest and source guard

- Added `docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md` with a family-by-family inventory and ordered acceptance plan for profile-lock, story-audience, story Storage, comment-media Storage and profile-album helpers. It specifies migration-order gates, final catalog/ACL assertions, two-account authorization cases, Storage policy checks, and success/failure cleanup.
- Added `ci/test_policy_helper_acl_source.py` with six static regression checks for the story internal revoke followed by authenticated re-grant, arbitrary-viewer SECURITY DEFINER definition, profile-lock migration/invariant mismatch, comment-media helper-to-policy grants, profile-album helper grants/policy linkage and featured-item replacement linkage.
- Updated `.github/workflows/isolated-database-validation.yml` to run the source guard. The workflow still needs an actual runner allocation and execution; no test pass is claimed here.
- **Verification:** fetched and verified the new manifest, test source and workflow wiring on main. Python test execution, disposable PostgreSQL replay, PostgREST and Storage API runtime tests were not performed. Existing hosted PostgreSQL jobs have failed before runner allocation; disposable Data API quota restriction and migration baseline provenance blockers remain.
- **Safety:** no corrective migration/ACL applied, no production DB or live data touched, no APK build/release, billing/quota change or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** obtain a successful run of the new static source guard and then continue the migration-replacement audit beyond these four helper families; keep all runtime acceptance gates blocked until a real disposable PostgreSQL/Supabase-compatible environment is available.


### Workflow result for the policy-helper source guard (26 December 2026)

The push triggered `NEXO Isolated Database Validation` run **51908791738** on commit `d69d82a9a12c1a52988b8782312c80cc66d562df`. GitHub reports the job failed with `runner_id=0` and an empty steps array. The runner was never allocated, so the new Python source guard did not execute. This is an infrastructure/runner-allocation failure, not a test failure and not a passing check. The subsequent documentation commits are later than the workflow's tested SHA and have no workflow run recorded yet.


## 26 December 2026 — Legacy-feed RPC acceptance plan and source guard

- Re-read the complete tracked-only `20261201120000_posts_foundation.sql` and confirmed its legacy `nexo_posts_get_feed(integer,integer)` SECURITY DEFINER body filters by the post's own audience and basic friendship/follower relationships, but does not call the later shared `nexo_posts_can_view_post(uuid)` helper or check `user_blocks`.
- The migration grants EXECUTE to authenticated. The existing remediation report records profile-lock and block privacy gaps and confirms the current Android Home uses the cursor feed, while older installed clients remain a compatibility consideration.
- Added `docs/LEGACY_FEED_RPC_ACCEPTANCE.md` with a migration-order gate and 12 synthetic two-account acceptance cases covering profile lock, reciprocal blocks, audience direction, shared-source visibility, own posts, deleted posts, function contract and cleanup.
- Extended `ci/test_policy_helper_acl_source.py` with a static assertion that keeps the source-level gap visible and prevents treating the held foundation as ready for replay/remediation.
- **Verification:** GitHub main source inspection and repository writes only. The new Python guard has not yet been executed. The tracked foundation's migration provenance remains unresolved; no corrective migration or ACL change was made. The GitHub Actions retry is pending.
- **Safety:** production DB/live data untouched; no quota/billing changes, APK build/release or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.


### CI retry and source-guard correction (26 December 2026)

- Retried workflow run 51908791738 (attempt 2); GitHub again failed before allocating a runner (runner_id=0, no steps).
- The new run 51909023545 for the legacy-feed guard also failed before runner allocation (runner_id=0, empty steps). Neither run executed Python or PostgreSQL tests.
- During source inspection, corrected an over-escaped regular-expression in the new legacy-feed guard before accepting its result. The corrected source is now on main; workflow run 51909052821 for commit a3e602179b43aceb2d383ab43a3cb93243968d6d also failed before runner allocation (runner_id=0, empty steps); the corrected source guard therefore remains unexecuted.
- These failures remain hosted-runner allocation failures, not test failures or passes. The milestone remains OPEN.


## 26 December 2026 — First disposable PostgreSQL runtime evidence

- Bypassed repeated GitHub runner-allocation failures without weakening the loopback-only Python runner safety guards. Used direct SQL execution on the existing non-production `NEXO-Isolated-DB-Validation` project's PostgreSQL 17.12 engine.
- Executed the friend/group push fixture, source-derived notification writer overloads and push enqueue helper, pending friend/group migration, and full assertion SQL in a dedicated schema inside an explicit transaction ending in ROLLBACK. All 12 assertion groups completed without a PostgreSQL exception, including the offline Vault/HTTP checks.
- Executed the legacy-feed privacy fixture, source-derived profile-lock and shared-visibility helpers (including the checked-in runner's profile-lock guard insertion), candidate forward migration and full assertion SQL in a separate dedicated schema/transaction. All 8 assertion groups completed without a PostgreSQL exception.
- Isolation: namespace-qualified all fixture objects into temporary test schemas; used a schema-local Auth `uid()` shim for the legacy-feed suite. A post-run catalog query showed zero residual test schemas, unchanged 46 user tables and zero `public` tables. The first failed friend/group attempt left no schema behind; the corrected rerun recreated the same schema and passed.
- Added `docs/DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md` with reproducibility method, exact source inputs, test coverage and evidence limits.
- **Evidence boundary:** these are real PostgreSQL 17.12 SQL fixture/assertion executions, but not the original loopback Python/psql runners or full Supabase Auth/JWT/PostgREST/Storage/Realtime integration. The database-free Python source regression suite and full migration replay remain unexecuted. No production DB, live data, quota/billing, APK or release was touched. Milestone remains OPEN.


## 26 December 2026 — Conversation-member RLS helper exposure candidate

- Source review identified `nexo_messaging_can_view_conversation_member(uuid,uuid)` in `20261202104816_nexo_broadcast_channels.sql` as an authenticated-callable SECURITY DEFINER helper used only by the `conversation_members` SELECT policy. Its caller-selected target-user argument allows a direct public RPC caller to probe whether a target is an active member of a known conversation, subject to the caller's own active membership and channel-specific restrictions.
- Recorded the safe remediation boundary in the semantic dependency review and policy-helper acceptance manifest: move the policy-only helper to an unexposed schema and rewrite the policy together after migration replay; preserve RLS execution privileges. No blind grant revoke or migration was applied.
- **Verification:** GitHub source inspection and exact-name repository search only. The Python source guard and PostgreSQL/PostgREST/two-account acceptance remain unexecuted. No production DB/live data, quota/billing, APK or release changes; milestone remains OPEN.
- **Next target:** continue the SECURITY DEFINER policy/trigger caller inventory, prioritizing authenticated-callable helpers that accept caller-selected identity or object identifiers.


## 26 December 2026 — Follow-list profile-lock enforcement review

- Found a potential privacy inconsistency: the profile-lock migration patches `nexo_get_member_friends` but does not patch `nexo_get_member_follow_list`. The latter remains an authenticated SECURITY DEFINER RPC with its own friend-list audience and reciprocal-block checks, but no profile-lock helper call in the inspected definition.
- Documented the finding, impact hypothesis, and migration-gated remediation/acceptance plan in the semantic dependency review and policy-helper manifest.
- **Verification:** GitHub source inspection and exact-name repository search only; no SQL/Python/PostgREST/two-account runtime test. No production DB/live data, quota, APK or release changes. Milestone remains OPEN.
- **Next target:** add a static regression guard for this known source-level gap and continue checking adjacent profile, friend, follow and presence privacy paths.


## 26 December 2026 — Follow-list profile-lock gap reproduced on disposable PostgreSQL

- Re-fetched the current follow-list RPC and profile-lock enforcement migration from GitHub `main`. Confirmed the current follow-list definition checks active target, friend-list audience, friendship/custom audience, reciprocal blocks and listed-member field redaction, but does not call the profile-lock helper. The profile-lock migration patches the friends-list RPC only.
- Checked the existing non-production `NEXO-Isolated-DB-Validation` project: ACTIVE_HEALTHY, PostgreSQL 17.12. The public schema contained no NEXO application tables or follow-list RPC, so the test was run only in a new isolated schema and did not rely on or modify an application schema.
- Executed a transaction-scoped, synthetic two-account-plus-listed-member fixture using a schema-qualified source-derived copy of the current follow-list RPC and source-derived profile-lock helper. Synthetic viewer A was not friends with locked target B; third user C supplied one follower and one following relation.
- **Runtime result:** profile-lock helper denied A/B; current follow-list RPC returned C for both `followers` and `following` when B's independent list visibility was public. Eligible A-B friendship allowed access, and an A-B block caused the RPC to reject access. The SQL transaction completed without assertion exceptions and ended with ROLLBACK.
- **Cleanup result:** post-run catalog query confirmed no residual test schema, zero application tables in public, and `public.profiles` remained absent.
- Updated the semantic dependency review, policy-helper acceptance manifest and README with the runtime evidence and boundaries.
- **Evidence limits:** source-derived function logic in a synthetic PostgreSQL schema only; not the original loopback runner, full ordered migration replay, PostgREST API integration, or proof of the production deployed function. The Data API quota restriction, Python runner execution and authoritative baseline provenance blockers remain.
- **Safety:** no production database, live data, credentials, migrations, ACLs, billing/quota settings, APK, release or branches changed.
- **Milestone:** Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** turn this successful ad hoc reproduction into reusable fixture/assertion files; cover public/friends/custom visibility, both directions, inactive target, reciprocal blocks, listed-user redaction and cleanup. Then design a forward-only candidate replacement for disposable replay only; do not apply it to production.


## 26 December 2026 — Reusable follow-list acceptance fixture draft

- Added `ci/postgres/follow_list_profile_lock_fixture.sql` and `ci/postgres/follow_list_profile_lock_assertions.sql` as a disposable-database test draft. It uses synthetic accounts and source migration `20261202085012_nexo_member_follow_list_view.sql`, with planned coverage for locked-target access, both list directions, friendship, friends/custom audience gates, reciprocal blocks, inactive target, listed-user field redaction and disposable teardown.
- Attempted execution against the existing isolated PostgreSQL 17.12 project with all objects redirected into a transaction-scoped test schema and explicit ROLLBACK. The broader assertion script did **not** pass: the source RPC raised `Member follow list is unavailable` during the initial expected-public-list case. The precise mismatch remains unresolved; no passing result is claimed for this draft.
- The narrower ad hoc two-account reproduction documented above remains separate evidence and was not invalidated by this broader harness issue.
- Deliberately withheld workflow wiring until the fixture is corrected and passes. The CI workflow was left unchanged apart from reverting the temporary, unverified test step.
- **Safety:** disposable project only; failed transaction rolled back; no production DB/live data, migration ledger, production ACL, quota/billing, APK, release or branch changes.
- **Next target:** isolate why the source migration fixture denies the public list in the reusable harness (compare claim scope, inserted target/privacy row and function execution context), correct the fixture, then rerun all assertions before wiring it into CI.


### 26 December 2026 — Follow-list reusable fixture audience-denial correction

- Root cause identified: the RPC raises the generic `Member follow list is unavailable.` exception when a viewer fails the friends-only or custom-audience gate; the draft incorrectly expected an empty result set for those denied requests.
- Corrected both negative audience assertions to require that exact denial exception and to fail if access unexpectedly succeeds or a different exception is raised. Existing positive custom-audience, friendship, reciprocal-block, inactive-target, redaction and both-direction cases remain unchanged.
- **Runtime verification:** executed the complete transformed fixture, source migration and corrected assertion block against the isolated Supabase PostgreSQL 17.12 project in a transaction-scoped schema, with synthetic identities and explicit `ROLLBACK`. The full assertion block completed without PostgreSQL exception. This validates the SQL logic in the disposable namespace, not a full ordered migration replay or PostgREST/Auth/Storage/Realtime integration.
- The test was not yet wired into GitHub Actions; runner allocation remains a separate blocker. The reusable fixture is now runtime-passed at the SQL-assertion level, pending making its environment setup compatible with Supabase's pre-existing `auth` schema and wiring it into CI only after native runner execution is available.
- No production schema/data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Milestone remains OPEN.


### 26 December 2026 — Forward-only follow-list profile-lock candidate validated in isolation

- Added tracked candidate migration `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`. It patches the existing `nexo_get_member_follow_list(uuid,text,integer,integer)` definition at the active-target validation boundary to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and raise the existing generic unavailable error when the locked profile is not viewable.
- The candidate preserves the RPC signature/return shape, pagination, friend-list visibility and custom-audience rules, reciprocal-block checks, listed-user field redaction, SECURITY DEFINER/search_path attributes and existing ACLs by using `CREATE OR REPLACE` through `pg_get_functiondef`. It fails closed if the expected source anchor is absent and safely no-ops if the gate is already present.
- Updated the reusable follow-list assertions: locked non-friends must be denied for both followers and following; eligible friends retain access. The other audience, block, inactive-target and redaction assertions remain in place.
- **Disposable PostgreSQL 17.12 runtime:** executed the fixture, original function migration, candidate migration twice, catalog/ACL assertions, and complete follow-list acceptance block in one transaction-scoped schema. All completed without exception; the second migration application verified idempotent no-op behavior. Catalog checks confirmed the helper gate exists, authenticated EXECUTE remains granted, and anon EXECUTE remains denied. Explicit ROLLBACK completed.
- **Scope limits:** the test used schema-qualified adaptation because the disposable Supabase project already owns its `auth` schema; the reusable fixture still needs a native fresh-PostgreSQL runner path and CI execution. This is focused SQL runtime evidence, not authoritative full migration replay, PostgREST/Auth integration, or production deployed-state evidence. The candidate is tracked source only; it has not been applied to production or added to any migration ledger.
- **Safety:** no production DB/live data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Isolated Database Validation and Migration Readiness remains OPEN.


### 26 December 2026 — Follow-list acceptance wired into isolated CI

- Added a dedicated ephemeral `nexo_follow_list_test` PostgreSQL database to `.github/workflows/isolated-database-validation.yml` and a four-step psql sequence: fixture, original follow-list RPC migration, forward-only profile-lock candidate, and acceptance assertions. The workflow already triggers for SQL fixtures and Supabase migrations, so the candidate and test changes are covered.
- GitHub Actions run [#51](https://github.com/djashiq94/NEXO-Android/actions/runs/51914552498) failed before runner steps were allocated; the job returned `steps: null`. CI execution therefore remains blocked by runner provisioning and does not confirm or contradict the isolated PostgreSQL pass.
- The fixture is wired but has not yet run natively on GitHub-hosted PostgreSQL. Its successful runtime evidence remains the schema-adapted PostgreSQL 17.12 execution recorded above. Milestone remains OPEN.


## 26 December 2026 — Posts foundation provenance investigation

- Re-fetched `20261201120000_posts_foundation.sql` from GitHub `main` and inspected its introducing commit `a5b0127273f1788e76589a774f78f5454b913650` (1 December 2026 10:16:43 UTC). That commit adds only the foundation migration file. Repository PR/code searches did not surface a deployment record or authoritative baseline artifact; these negative searches are not proof that no external record exists.
- Confirmed a migration-order conflict: `20261201102602_nexo_posts_comments_read.sql` sorts before the foundation while referencing its tables, and `20261205100949_nexo_post_background_styles.sql` depends on both `public.posts` and `public.nexo_posts_create(text,text)`. The foundation also assumes Auth and social base objects, including `auth.users`, `auth.uid()`, `profiles`, `friendships` and `user_follows`.
- Added `docs/POSTS_FOUNDATION_PROVENANCE.md` with evidence classification, consumer dependencies, replay gates and the next base-schema provenance target. No timestamp/ledger fabrication, migration replay, production access, live-data operation, quota change, APK build or release occurred.
- **Verification:** GitHub main source/commit inspection only. No SQL runtime or full replay was executed. Focused legacy-feed PostgreSQL evidence documented elsewhere remains distinct from foundation provenance or ordered replay evidence. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** establish authoritative sanitized provenance for the pre-migration base schema (`profiles`, `friendships`, `user_follows`) and Auth prerequisites; continue the dependency matrix if no safe artifact is available.


## 26 December 2026 — Pre-history base schema provenance matrix

- Rechecked the complete tracked `supabase/migrations/` directory (117 SQL files) and inspected the earliest mapped consumers plus block/member friend/follow-list migrations. The first mapped migration (`20261201102602_nexo_posts_comments_read.sql`) already reads `profiles`, `friendships`, and `user_follows`; the next presence migration also assumes `profile_privacy`. The block foundation creates `user_blocks` but assumes profiles, friendships, friend requests and follows already exist.
- Cross-checked `docs/BACKEND_MIGRATION_PLAN.md`, the existing posts bootstrap inventory, `legacy_feed_privacy_fixture.sql`, the friend/group fixture, and `appwrite/schema/profile-tables.json`. The plan records missing original base DDL; fixtures are deliberately minimal; Appwrite schema is a target slice derived from Android models/fixtures/audit notes. None is authoritative Supabase base DDL.
- Added `docs/BASE_SCHEMA_PROVENANCE_MATRIX.md` with source-confirmed minimum field dependencies, unknown DDL/constraint/security details, Auth object/role requirements, Storage/PostgREST/Realtime/Cron/Vault/pg_net integration boundaries, and the exact approved evidence needed before full replay.
- **Verification:** GitHub main source/file inventory inspection only. No SQL parse or runtime, Auth/PostgREST/Storage/Realtime integration, migration replay, production catalog query or export was performed. Synthetic fixtures remain limited to their documented assertions. No production database/live data, migration ledger, quota/billing setting, APK or release was changed; no branch was created. Milestone remains OPEN.
- **Next target:** continue the migration-by-migration platform prerequisite map, separating SQL-only fixtureable behavior from Auth/PostgREST/Storage/Realtime/Cron/Vault/pg_net behavior that requires a genuine compatible disposable stack. Keep full replay blocked until the authoritative base artifact is supplied through an approved route.


## 26 December 2026 — Migration-by-migration platform prerequisite matrix

- Reconciled the tracked SQL inventory as 117 sources: 112 ledger-mapped migrations, four tracked-only candidates (posts foundation, friend/group push, legacy-feed privacy hardening, and follow-list profile-lock enforcement), and one forward-only MFA internal-function hardening migration.
- Extended docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md with migration-level effective prerequisites and inherited call-chain requirements. The new overlay separates direct source references from dependencies inherited through Auth-aware RPCs, Storage policies, notification enqueue helpers, Realtime authorization, Vault/Cron/pg_net workers and PostgREST pre-request hooks.
- Added source-specific classification for all four tracked-only candidates and the MFA hardening source. The friend/group candidate's lack of direct Vault/pg_net tokens is not independence: its replacement trigger functions call the shared push enqueue helper, which reads Vault and queues pg_net work.
- Added execution-layer mapping: PostgreSQL 17.12 fixtures can validate bounded SQL/trigger/helper/catalog behavior; full Supabase-compatible Auth + PostgREST, Storage API, Realtime clients, and scheduled Vault/pg_net execution each require separate runtime acceptance. The existing isolated project's catalog preflight is not service behavior evidence.
- Updated docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with final-definition/replacement rules and remaining untraced edges. The semantic graph is improved but not claimed exhaustive; dynamic SQL, all final policy/trigger bindings, schema exposure and extension configuration remain to audit.
- Verification: source files were fetched from GitHub main and classified; this documentation change did not execute SQL, PostgreSQL, Auth, PostgREST, Storage, Realtime, Cron, Vault or pg_net. Existing bounded PostgreSQL 17.12 evidence remains separately documented. No Python suite or full migration replay was run.
- Blockers: authoritative pre-history social schema DDL and matching ledger provenance remain missing; posts-foundation deployment provenance remains unresolved; isolated Data API remains HTTP 402 exceed_storage_size_quota; GitHub Actions runner allocation remains unavailable. No quota/billing adjustment or remote URL guard relaxation was made.
- Safety: production database/live data and secrets untouched; no migration ledger edits, APK build, release or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- Next target: resolve the execution-environment blocker without changing quotas, then run the next available isolated platform gate (Auth/PostgREST first); if unavailable, complete the remaining source-level trigger/policy and extension-configuration edges without overstating runtime status.


## 26 December 2026 — Separate-account Supabase destination readiness and migration inventory

- Revalidated the Opu connection against the distinct destination organization `xzxvwxnguftennvkooxv` and destination project `jkulhszqwgfuyqnqhnes`. Project is ACTIVE_HEALTHY, PostgreSQL 17.12.0.012, region `ap-northeast-1` (Tokyo). Corrected the region distinction: the separate validation project `bltdihxanlahiqbzquvc` is in Mumbai; the new destination is Tokyo.
- Ran read-only destination checks for all-schema tables, extensions, project migration ledger, Edge Functions, Storage bucket/object metadata, Auth user count, Vault metadata, Realtime publication membership, roles, event triggers, PostgREST pre-request configuration and Security/Performance/Health advisors.
- Destination is an empty NEXO application shell: no public application relations, no project migration entries, no deployed Edge Functions, no Storage buckets/objects, no Auth users, no Vault secret metadata, and no Realtime publication table membership. Supabase-managed Auth/Storage/Realtime/Vault schemas and core roles are present.
- Installed extensions: `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements`, `supabase_vault`. `pg_cron` 1.6.4 and `pg_net` 0.20.4 are available but not installed. `pgrst.db_pre_request` is absent from the database setting and authenticator role config.
- Security advisor returned two warnings for anon/authenticated EXECUTE grants on `public.rls_auto_enable()`. Catalog inspection confirms the active `ensure_rls` DDL event trigger calls this SECURITY DEFINER function. It was left untouched pending platform-safe ACL review. Performance and health advisors returned no findings; all three advisor check categories reported complete.
- Reconciled source inventory against the current repository checkpoint: 117 SQL sources, 112 mapped migration identities, four tracked-only candidates, one forward-only MFA hardening candidate, eight Edge Function entrypoints and seven source-referenced Storage bucket IDs. The historical Edge Function deployment audit is dated 7 December and is not treated as a fresh live source-project check.
- Created `docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md` with destination findings, source migration/function/bucket inventory, platform dependency map, explicit evidence boundaries and staged migration sequence.
- **Verification:** read-only catalog/source inspection only. No migration, DDL, extension install, bucket creation, function deployment, secret write, data export/import, production query/write, Android endpoint change, APK build, release or test run occurred. Original production project remained untouched.
- **Blockers:** authoritative pre-history DDL for social/profile foundation remains missing; posts-foundation deployment provenance remains unresolved; Auth provider/JWT settings, Storage service settings, Realtime service delivery, Edge Function secrets and network integrations are not exposed by the available connector and remain unverified. Destination is not ready for replay or cutover.
- **Next target:** recover the approved sanitized pre-history schema-only artifact and matching migration-history evidence; reconcile all held/forward-only sources and produce a deterministic ordered replay manifest before applying anything to the destination.


## 26 December 2026 — Destination recheck and APK transfer exclusion

- Rechecked original production project metadata and the distinct destination project. The destination remains ACTIVE_HEALTHY (PostgreSQL 17.12.0.012, Tokyo); the original project remains ACTIVE_HEALTHY.
- Destination public schema inventory returned no NEXO application tables; destination project migration ledger is empty; no Edge Functions are deployed. The destination extension inventory shows plpgsql, pgcrypto, uuid-ossp, pg_stat_statements and supabase_vault installed; pg_cron and pg_net are available but not installed. No destination configuration was changed.
- Read-only source public-schema inventory returned the existing NEXO application table names and row-count metadata. No source row contents were exported or changed.
- GitHub Actions artifact inventory returned zero artifacts; GitHub Releases returned an empty list. This does not establish source Storage bucket contents.
- Inspected ci/cleanup_old_update_apks.py and ci/cleanup_old_update_apks_s3.py. Both target the original production project, assume 316 APK objects and hard-code four exact keeper filenames. Neither script was executed. Their inventory is not accepted as current without a fresh Storage listing.
- Recorded the APK migration rule: copy no historical APK archive; allow at most the four newest release-manifest-verified eligible APK files into the destination. Verify version, ABI, checksum and signing identity; if fewer than four are eligible, copy fewer. Do not delete source APKs as part of migration.
- Updated docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md and README.md with the retention boundary.
- **Verification:** read-only Supabase metadata/catalog checks and GitHub repository/artifact/release inspection. No APK was built, copied or deleted. No production data was exported or modified; no destination writes, migration replay, secret change, quota/billing change, Android endpoint switch, release or branch creation occurred.
- **Blockers:** authoritative pre-history DDL for social/profile foundations remains missing; posts-foundation deployment provenance remains unresolved; destination Auth/Storage/Realtime service configuration and function secrets remain unverified.
- **Milestone:** Cross-account Supabase migration readiness remains OPEN; destination is not ready for replay or cutover.
- **Next target:** recover an approved sanitized schema-only baseline and matching migration-history evidence, then generate a deterministic ordered replay manifest. Keep the original production backend untouched and exclude historical APK archives.
