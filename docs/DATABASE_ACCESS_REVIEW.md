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
