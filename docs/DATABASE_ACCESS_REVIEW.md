# NEXO database access and advisor review

**Audit date:** 7 December 2026  
**Project:** Connected NEXO Supabase project `ruerfdxpbywfyqtgzopi`  
**Mode:** Read-only catalog and Supabase advisor checks. No database objects, grants, Auth settings or indexes were changed.

## Function grants

A live catalog query over 277 functions in the public schema found:

| Scope | Count |
|---|---:|
| Public functions | 277 |
| Callable by `authenticated` | 226 |
| Authenticated-callable SECURITY DEFINER | 219 |
| Authenticated-callable SECURITY INVOKER | 7 |
| Callable by `anon` | 1 |
| Callable by PUBLIC | 1 |
| Anon-callable SECURITY DEFINER | 0 |
| PUBLIC-callable SECURITY DEFINER | 0 |

The one function callable by anon/PUBLIC is `nexo_set_updated_at()`. It returns trigger, assigns `NEW.updated_at := now()`, and is attached only to BEFORE UPDATE triggers on `account_settings`, `member_private`, `profile_privacy` and `profiles`. It is not an ordinary PostgREST data RPC.

### Authenticated SECURITY INVOKER routines reviewed

- `nexo_messaging_get_my_conversation_memberships`: requires a user session and active profile, then returns only the caller's own active memberships.
- `nexo_messaging_get_my_inbox_summaries`: requires an active signed-in profile, then filters summaries to the caller's active conversation memberships and non-deleted/non-expired latest message.
- `nexo_messaging_mark_conversation_unread` and `nexo_messaging_set_conversation_archived`: update only the caller's own active conversation-membership row.
- `nexo_notifications_publish_system(integer)`: delegates to the smallint SECURITY DEFINER overload, which requires an active platform-admin authorization check.
- `nexo_posts_get_comments`: delegates to `nexo_internal.nexo_posts_get_comments`; the internal routine requires `auth.uid()` and calls `nexo_posts_can_view_post` before returning comment data.
- `nexo_set_updated_at()`: trigger-only timestamp helper above.

The `nexo_internal` schema has USAGE for `authenticated` but not `anon`; the internal comments helper is separately authenticated and visibility-gated.

## SECURITY DEFINER inventory

The 219 authenticated-callable SECURITY DEFINER routines are a per-RPC review inventory, not 219 confirmed vulnerabilities. The catalog pass found zero SECURITY DEFINER routines executable by anon or PUBLIC, all such functions have an explicit empty `search_path`, and no blanket grant changes were made. Each function still needs an explicit authorization review of its `auth.uid()` handling, active-account checks, delegated helpers, record ownership, and mutation bounds. The legacy `nexo_posts_get_feed(integer,integer)` is a specific confirmed exception requiring a forward migration: it is authenticated-callable but misses the shared post/block/profile-lock visibility helper. See [LEGACY_POST_FEED_RPC_REMEDIATION.md](LEGACY_POST_FEED_RPC_REMEDIATION.md).

## High-impact notification and push writers

A direct function-grant check covered the notification writer and queue-worker RPCs:

- `nexo_notifications_record(integer/smallint)`: SECURITY DEFINER, EXECUTE only for `service_role`; not callable by anon or authenticated.
- `nexo_push_enqueue_to_active_devices`: SECURITY DEFINER, EXECUTE only for `service_role`.
- `nexo_push_claim_batch`, `nexo_push_mark_delivered`, and `nexo_push_mark_failed`: SECURITY DEFINER, EXECUTE only for `service_role`.
- `nexo_notifications_publish_system`: authenticated EXECUTE exists, but the SECURITY DEFINER implementation requires `nexo_notifications_can_publish_system()`, which checks an active platform-admin account and `admin_role = 'admin'`.
- `nexo_call_transition`, `nexo_call_cleanup_claim`, `nexo_call_cleanup_complete` and `nexo_call_cleanup_fail` were also found to be service-role-only in the separate call-worker audit.

This verifies grants and the key admin check, not a blanket review of every server-side event trigger. The pending friend/group push migration remains a separate issue because some live triggers still do not enqueue push jobs.

## RLS and Storage context

- 65 public tables are RLS-enabled.
- 46 public tables have no RLS policies, but none of those 46 has direct anon/authenticated table privileges. These are default-deny through table grants plus RLS.
- No direct anon table grants were found across the 65 public tables; 19 have direct authenticated table privileges.
- No public-schema views/materialized views were found.
- Seven Storage media buckets are private; the updater bucket is public and restricted to APK/JSON MIME types. `storage.objects` has RLS enabled and 27 authenticated-only policies, with no anon policies. A global MFA/AAL2 policy gates enrolled accounts.
- A separate signed-URL/two-account Storage boundary acceptance remains pending.

## Supabase advisor results

| Finding | Count | Severity | Recommended review |
|---|---:|---|---|
| Leaked-password protection disabled | 1 | Warning | Enable Auth leaked-password protection after current Auth policy and user-experience review |
| Authenticated SECURITY DEFINER callable | 219 | Warning | Review per function; revoke only where the client/API should not invoke it |
| Auth/RLS initplan warnings | 19 | Warning | Wrap stable `auth.<function>()` policy expressions in `(select auth.<function>())` where semantics remain equivalent |
| Unindexed foreign keys | 44 | Info | Add covering indexes only where query plans/workloads justify them |
| Unused indexes | 32 | Info | Review longer-term workload before dropping; low volume or recent creation can make indexes appear unused |
| Duplicate index | 1 pair | Warning | `message_reports.idx_message_reports_status` and `idx_nexo_message_reports_review` are identical; choose one only after checking dependent constraints and query use |

No critical-severity issues were returned in the latest Supabase issue check.

References:
- [Leaked password protection](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection)
- [Database linter 0029 — authenticated SECURITY DEFINER](https://supabase.com/docs/guides/database/database-linter?lint=0029_authenticated_security_definer_function_executable)
- [Database linter 0003 — auth RLS initplan](https://supabase.com/docs/guides/database/database-linter?lint=0003_auth_rls_initplan)
- [Database linter 0001 — unindexed foreign keys](https://supabase.com/docs/guides/database/database-linter?lint=0001_unindexed_foreign_keys)
- [Database linter 0005 — unused indexes](https://supabase.com/docs/guides/database/database-linter?lint=0005_unused_index)
- [Database linter 0009 — duplicate index](https://supabase.com/docs/guides/database/database-linter?lint=0009_duplicate_index)

## M0 constraints

- The Supabase account currently exposes one project only: the connected NEXO project. It has no development branches.
- No disposable non-production project/accounts are available, so destructive live integration suites remain disabled.
- Migration history remains unreconciled (112 live ledger rows versus 113 source files; 35 exact version/name matches, 76 mapped version drifts, two source-only files and one live-only record). No schema or permission patch can be safely deployed until a linked CLI migration reconciliation/replay workflow is available.
- No Auth setting, function grant, RLS policy, index, table, Storage object or Edge Function was modified during this audit.


## 8 December 2026 — refreshed Supabase advisor and duplicate-index verification

Read-only Supabase advisor refresh (observed at 2026-12-08 03:37 UTC):

| Area | Finding | Count | Level |
|---|---|---:|---|
| Security | RLS enabled, no policy | 46 | INFO |
| Security | Authenticated-callable SECURITY DEFINER functions | 219 | WARN |
| Security | Leaked-password protection disabled | 1 | WARN |
| Performance | Unindexed foreign keys | 44 | INFO |
| Performance | Auth RLS initplan | 19 | WARN |
| Performance | Unused indexes | 32 | INFO |
| Performance | Duplicate indexes | 1 pair | WARN |
| Health | Advisor findings | 0 | — |

The detailed catalog recheck for the duplicate pair on `public.message_reports` confirms both are ordinary, non-unique B-tree indexes on exactly `(status, created_at DESC)`:

- `idx_message_reports_status`
- `idx_nexo_message_reports_review`

Neither index backs a database constraint. The current `pg_stat_user_indexes` snapshot shows zero scans/reads/fetches for both and each occupies 8 KB. A zero scan count is not proof an index is unnecessary under future workload, so this audit does not drop either index. Once migration history is reconciled, a forward cleanup can retain one index and remove the redundant copy after workload/query-plan review. Do not issue direct production DDL.

These advisor counts are a refreshed snapshot, not newly introduced defects. The RLS/no-policy findings and authenticated SECURITY DEFINER warnings require per-object interpretation; do not blanket-add policies or revoke all client-callable functions. No critical-level advisor finding appeared in the refreshed security/performance/health responses.

## 9 December 2026 — Refreshed advisor and SECURITY DEFINER grant review

**Audit mode:** read-only Supabase `get_issues` warning-level snapshot plus catalog queries against the sole connected NEXO project (`ruerfdxpbywfyqtgzopi`). No Auth setting, function grant, RLS policy, index, table, migration or user data was changed.

### Current warning snapshot

| Finding | Count | Interpretation / next action |
|---|---:|---|
| Leaked-password protection disabled | 1 | Auth setting warning. Review UX/policy and enable through project Auth configuration only after an explicit product decision. |
| Auth RLS initplan | 19 | Performance warning across own-row policies on `account_settings`, `conversation_members`, `member_consents`, `member_notifications`, `member_private`, `nexo_diagnostic_audit`, `nexo_security_events`, `profile_pinned_posts`, `profile_privacy`, `profiles` and `user_devices`. The inspected expressions compare the current user ID with the owned row; a forward migration can use `(select auth.uid())` after semantic review. |
| Authenticated-callable SECURITY DEFINER | 219 | A per-function review inventory, not 219 confirmed vulnerabilities. The fresh catalog query confirms all 219 are authenticated-only, none are anon-callable, and all 219 have an explicit empty `search_path`. Authorization and exposure still require per-function review. |
| Duplicate index | 1 pair | `message_reports.idx_message_reports_status` and `idx_nexo_message_reports_review` have identical B-tree definitions on `(status, created_at DESC)`. No index was dropped; retain one only after migration-history reconciliation and workload/query review. |

The warning-level check returned completed security, performance and health checks and no critical finding in this snapshot. The exact live duplicate-index definitions were confirmed from `pg_indexes`; both are ordinary non-unique indexes.

### Narrow internal-helper grant exposure identified

- Live `public.nexo_profile_lock_blocks_view(uuid,uuid)` is a `SECURITY DEFINER` boolean helper with `search_path=''`. Its ACL is `{postgres=X/postgres,authenticated=X/postgres,service_role=X/postgres}`; `anon` and `PUBLIC` cannot execute it, but `authenticated` can call it through the public RPC surface.
- Its second parameter `p_viewer_user_id` defaults to `auth.uid()`, but the function body does not require a caller-supplied value to equal `auth.uid()`. It evaluates owner/viewer block, friendship and profile-lock state for the two UUIDs supplied. This creates a potential pairwise privacy-information oracle for authenticated callers who know user IDs; this is an exposure finding, not evidence that it has been exploited.
- Repository code search found no Android or Edge Function direct caller. The tracked source grant appears in `supabase/migrations/20261204070906_nexo_profile_lock_privacy_enforcement.sql`, where authenticated was explicitly granted execution.
- A fresh live dependency query found eight other public functions that reference this helper; all eight are `SECURITY DEFINER` routines owned by `postgres`: `nexo_can_view_member_profile_media`, `nexo_get_member_friends`, `nexo_get_member_profile`, `nexo_posts_can_view_post`, `nexo_posts_get_member_profile`, `nexo_posts_get_member_reels`, `nexo_profile_albums_can_view_album`, and `nexo_profile_pinned_post_get`. They pass the actual caller identity from `auth.uid()` or a value assigned from it.
- **Recommended narrow forward fix after migration reconciliation:** revoke direct `EXECUTE` from `authenticated` on `public.nexo_profile_lock_blocks_view(uuid,uuid)` while retaining `service_role` execution if required. The eight internal callers remain `SECURITY DEFINER` and owned by `postgres`, so they should continue invoking the helper as its owner; verify this with the SQL security invariants and two-account tests before deployment. Do not blanket-revoke the other 218 functions.

### Test-environment boundary

- `list_projects` returned only the connected `NEXO` project (`ruerfdxpbywfyqtgzopi`), which is production. `list_branches` returned zero development branches.
- The migration ledger remains at 112 live records; the unresolved live-only `nexo_call_lifecycle_reliability` record is still present. The only tracked live-independent source snapshot has 113 SQL files and the reconciliation gate remains open.
- No non-production project or development branch is currently available for destructive/live integration tests. Those suites remain disabled. No branch/project was created because no environment or cost approval was available and migration history is not yet reconciled.

### No production remediation performed

The following remain queued behind migration reconciliation and isolated acceptance: the helper grant restriction, the 19 policy performance rewrites, duplicate-index cleanup, any broader SECURITY DEFINER review, and the Auth leaked-password-protection setting. No production database or Auth configuration was changed.

## 9 December 2026 — SQL security-invariant script integrity repair

A history audit found the checked-in `supabase/tests/security_invariants.sql` first became malformed in commit `78b63b6259aa5eab8566a38f6b253900ad7656cd`. That change left multiple `ROLLBACK` statements inside one source file, duplicated the remaining PL/pgSQL body, and introduced unmatched `$needle$` fragments. Later test-assertion commits inherited the malformed tail. The test file was rebuilt from its last structurally valid revision, `88e71ed56a0a2eaae15c72b041adfcbbf417f890`, with the subsequent intended notification and push assertions reapplied in one continuous DO block.

The restored source includes assertions for post reaction/comment, friend-request creation/acceptance, group invitations, mentions, birthdays, normalized push-trigger state, idempotency index and private legacy push-trigger functions. A new expected-grant assertion specifies that `nexo_profile_lock_blocks_view(uuid,uuid)` must not be directly executable by `authenticated` or `anon`, while `service_role` retains execution; it also verifies all eight existing SECURITY DEFINER callers remain present. This is a future remediation contract; no production ACL was modified.

`ci/test_security_invariants_structure.py` is added and wired into the Codespaces builder and Android Actions. It is a source-structure test only, not a PostgreSQL syntax/runtime test. The actual SQL invariants still require execution in a disposable non-production project after migration reconciliation.

### Follow-up parameter-binding sweep

A targeted live-catalog scan of authenticated-callable SECURITY DEFINER functions with `viewer`, `actor` or `sender_id` parameters returned four routines:

- `nexo_friend_list_custom_audience_save(p_viewer_user_ids uuid[])`: binds ownership to `v_user_id := auth.uid()` and validates each selected ID against active friendship and block state before writing the caller's own audience.
- `nexo_messaging_can_send_private_message(p_sender_id, p_recipient_id)`: rejects unless `p_sender_id IS NOT DISTINCT FROM auth.uid()`.
- `nexo_stories_can_view(p_story_id, p_viewer_id)`: requires `p_viewer_id = auth.uid()` before evaluating story visibility.
- `nexo_profile_lock_blocks_view(p_owner_user_id, p_viewer_user_id)`: unlike the other three, does not require `p_viewer_user_id = auth.uid()` and remains directly executable by authenticated users in the live ACL.

This is a narrow parameter-name-based review, not proof that all 219 routines are safe. Within this small caller-supplied viewer/actor set, it confirms why the profile-lock helper grant is the focused candidate for remediation rather than a reason to remove client EXECUTE from all access-check RPCs.

## 9 December 2026 — Profile-lock helper caller-owner regression tightened

The forward-only SQL security invariant now requires each of the eight specifically audited SECURITY DEFINER callers of `nexo_profile_lock_blocks_view(uuid,uuid)` to remain owned by the Supabase `postgres` role and to retain the helper reference. This records the owner-context assumption needed before revoking direct `authenticated` execution on the internal helper. The database-free Python guard now checks the exact eight caller signatures and the intended helper privilege assertions, rather than relying only on the aggregate count of eight.

Source commits: SQL owner assertion `d94dee2cbab026339f4ce98029b468326c621990`; static caller-inventory test `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c`. The last owner-reported Codespaces success preceded these changes, so a fresh builder run is required. This is test-source hardening only; no production grant/schema change was performed, and SQL runtime execution remains gated on migration reconciliation and an isolated non-production database.

### Live catalog verification of the eight owner-context callers

A fresh read-only query against the connected production catalog returned all eight expected signatures. Every row reports `function_owner = postgres`, `security_definer = true`, and `owner_can_execute_helper = true`. The helper privilege check reports `authenticated_can_execute_helper = true` and `service_role_can_execute_helper = true` for all eight rows (these two values describe the helper ACL, repeated per caller). This directly confirms the owner-context assumption used by the forward SQL invariant while also confirming that the client-facing grant has not yet been removed. The query was SELECT-only; no grant or other production state was changed.

### Exact helper ACL semantics in the source guard

A final static-test review tightened `ci/test_security_invariants_structure.py` again: it now matches the complete SQL privilege expression, specifically requiring `authenticated` and `anon` to be denied helper EXECUTE while `service_role` retains it. Checking only that the three role names appeared somewhere in the block could allow an accidental role/negation swap to pass. Commit: `a57d956f250d9100215a494caa5e5f01d2153f68`. This is a source-only guard improvement and still requires a current-main Codespaces run; no production grant was changed.

### Exact live helper ACL snapshot

A direct `pg_proc`/ACL read of `public.nexo_profile_lock_blocks_view(uuid,uuid)` returned owner `postgres`, `prosecdef = true`, `proconfig = {search_path=""}`, and ACL `{postgres=X/postgres,authenticated=X/postgres,service_role=X/postgres}`. Effective privilege checks returned `anon=false`, `authenticated=true`, `service_role=true`. This confirms the focused RPC exposure is authenticated-only (not anon/PUBLIC); the planned authenticated revoke is still pending migration reconciliation and isolated acceptance. SELECT-only; no ACL changes.

## 10 December 2026 — Migration source recovery update

A read-only query confirmed that the live `supabase_migrations.schema_migrations` record for `20261202052806 / nexo_call_lifecycle_reliability` retained one full SQL statement in `statements text[]` (no rollback array). That exact SQL has now been restored to `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql`. It includes the initial expiry RPC, its original ACL and the one-minute call-expiry cron schedule. A current catalog read confirms the active scheduler is job ID 4. The tracked later `20261202080000` migration explains the current function-body and grant overlay; it does not replace the scheduler.

The updated repository snapshot is **114 tracked SQL files / 112 live migration rows**, with **112 mapped**, **36 exact**, **76 version-drifted**, **2 tracked files without ledger entries** (`posts_foundation` and the friend/group push migration), and **zero live-only rows**. The updated filename-order comparison reports **12 adjacent descents / 204 pairwise disagreements**. The source file/CSV/documentation restoration did not execute the recovered SQL or modify production.

The connected account still exposes no non-production project or branch. SQL security invariants and destructive/two-account integration tests remain disabled until an isolated environment is provisioned through an approved path. No production database, cron, Auth, Storage or Edge Function change was made.

## 10 December 2026 — Migration source fidelity recovery

The live migration-history table exposes one SQL statement for each of its 112 rows. Fourteen mapped tracked migration files, including the previously live-only call-lifecycle source, have been restored from exact statements[1] payloads and byte-for-byte verified. This is source recovery only: no DDL, ACL, cron, migration-ledger, Auth/Storage or user-data change was performed.

The restored sources include the missing conversation-album delete RPC, the applied accepted-message-request behavior, and the historical idempotent-send sequence (initial 10,000-character migration followed by the separate 4,000-character contract-fix migration). See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.

Migration history remains unreconciled: 114 tracked SQL files / 112 live rows, 76 timestamp/name drifts, two tracked-only migrations, four duplicate-prefix groups, 12 adjacent descents and 204 pairwise order disagreements. No non-production project or development branch is exposed by the connected Supabase account, so destructive and two-account integration tests remain disabled.

## 10 December 2026 — posts_foundation and legacy feed RPC

A read-only exact-pattern scan of all 112 live migration statements found no CREATE TABLE definition for `public.posts`, `public.post_reactions` or `public.post_comments`, and no base definitions for `nexo_posts_create` or `nexo_posts_get_feed`. The tracked posts_foundation file remains absent from the live ledger. The live tables and RPCs do exist with later extensions; their original deployment event cannot be attributed from the current ledger.

All three tables have RLS enabled, no policies, and no direct anon/authenticated table grants. Aggregate row counts only: 7 posts, 11 reactions, 6 comments.

The legacy `nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER and authenticated-executable; its body does not call the shared post visibility helper or check profile-lock/block state. Current Android Home uses the protected cursor RPC, but the legacy endpoint remains directly callable. Preserve the existing forward-migration remediation plan and test in a non-production two-account environment after migration history reconciliation. No production change was made.

## 10 December 2026 — Friend-request and group-invitation push trigger audit

Live catalog inspection confirms each relationship table currently has an inbox trigger plus a separate legacy push-only trigger. The inbox trigger functions write member_notifications but do not enqueue FCM; the legacy push-only functions enqueue old sender_id/invited_by route payloads. Friend-request acceptance also enqueues using old sender_id metadata. There is no generic FCM trigger on member_notifications.

The queue has unique event/device deduplication on recipient_id, device_id, notification_type and payload.event_id. The integer-priority notification-record overload and the push enqueue routine are present. Both writer RPCs are SECURITY DEFINER and deny direct authenticated/anon execution. Legacy push-only functions are likewise not directly executable by clients.

The tracked but unapplied migration replaces inbox trigger function bodies with normalized route payloads and a conditional central-writer gate, and removes the two legacy push-only triggers. It has been reviewed but not applied. Complete migration-order reconciliation and isolated two-account push/deduplication tests remain required. No production trigger, function, ACL, queue or data was changed.

## 10 December 2026 — Registration rate-limit provenance and cleanup audit

The saved Library catalog export function definition for `nexo_check_registration_availability(text,text,text)` matches the live `pg_get_functiondef` exactly after newline normalization. The live table `nexo_registration_check_limits` has three columns (`ip_hash` primary key, `window_started_at` default now(), `request_count` default 0), RLS enabled, no policies, no direct anon/authenticated grants and only the PK index. The RPC has empty search_path, SECURITY DEFINER and EXECUTE only for postgres/service_role.

An exact-pattern scan across the 112 migration-history statements found no CREATE TABLE source for this table and no stored CREATE OR REPLACE FUNCTION statement for this RPC. No registration-specific cron job exists. Two table rows are currently expired and older than one day; no hash or row contents were queried. Do not manually delete them as a production remediation. The original table source and deployment order remain unresolved; bounded cleanup belongs in a future forward migration after CLI/order reconciliation and disposable replay.



## 10 December 2026 — Historical evidence review and applied-ledger filename alignment

- Historical review result for `20261201120000_posts_foundation.sql`: source introduced in Git commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. GitHub reports no push workflow run associated with that commit; the repository workflows are Android/build workflows and contain no Supabase migration deploy command. No relevant pull request/deployment artifact was recovered. The live ledger has no row or stored SQL statement defining the base posts tables or foundation RPCs. The tables and RPCs nevertheless exist in production. The 12:00 filename timestamp is a plausible sequence slot after the 10:26 comment-reader function migration and before the 16:06 media ALTER migration, but this is not proof of execution. Whether the schema predated the ledger snapshot or was applied outside tracked migrations remains unknown.
- Historical review result for `20261207090000_nexo_friend_request_group_invitation_push.sql`: the Git source was introduced and later amended on 7 December; no live migration row exists. Live friend-request and group-invitation tables still have legacy push-only insert triggers enabled. Keep the source pending for isolated two-account tests.
- Repository-only alignment has now been prepared for the 112 migrations that are actually recorded in the live ledger. **76 filenames were renamed** to `<live_version>_<live_name>.sql`; 36 were already exact. The two tracked-only files above remain unchanged. Every mapped migration name now matches its ledger version and name.
- Every rename reuses the original Git blob SHA; migration SQL bytes are unchanged. The 112-row order audit now reports **0 adjacent descents / 0 pairwise order disagreements**; all 114 tracked filenames have unique 14-digit prefixes.
- **Important operational boundary:** this is a repository filename alignment only. It does not prove a clean replay or authorize `supabase db push`. A read-only `supabase migration list --remote` is expected to show 112 matching applied migrations plus the two tracked-only local files. Do not run `db push`, `migration repair`, `db reset --linked`, production DDL or replay until the posts-foundation provenance is resolved and an isolated non-production replay passes.
- This alignment is one atomic Git commit on the existing `main` branch. No branch was created and no production database object, migration-ledger row, data, trigger or function was changed.
