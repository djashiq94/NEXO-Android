# Production Supabase Advisor Review — 13 December 2026

**Project:** NEXO (`ruerfdxpbywfyqtgzopi`)  
**Database:** PostgreSQL 17.12  
**Review mode:** Read-only advisor and catalog inspection  
**Status:** Findings reviewed; no production settings, policies, indexes, functions, data or migration history changed.

## 1. Current warning summary

A fresh Supabase project issue check returned:

| Advisor issue | Current affected count | Review result |
|---|---:|---|
| Auth RLS Initialization Plan | 19 | All 19 policies were inspected in `pg_catalog.pg_policies`; each uses a row-independent `auth.uid()` call and is a candidate for the scalar-subquery optimization below. |
| Duplicate Index | 1 | Two identical `message_reports` indexes were confirmed; no index was dropped. |
| Leaked Password Protection Disabled | 1 | Supabase documents this Auth feature as Pro-plan-and-above; the connected organization is on the Free plan. This is a plan limitation, not an Android source-code defect. |
| Signed-In Users Can Execute SECURITY DEFINER Function | 219 | This is an aggregate warning requiring per-function review. No blanket EXECUTE revokes were made. |

The performance issue check was complete. The security issue check was complete. A separate current `get_issues(type=all, severity=critical)` check returned **zero critical issues**, with security, performance and health checks marked complete. These results are a point-in-time assessment and can change as the project changes.

## 2. RLS initplan findings — 19 policies across 11 tables

All policies below are permissive policies whose role array is `{authenticated}`. The current expressions were read from `pg_catalog.pg_policies`; the table, command, and predicates are reproduced here to preserve the reviewed scope.

| Table | Policy | Command | Current predicate(s) |
|---|---|---|---|
| `account_settings` | Members can update own account settings | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `account_settings` | Members can view own account settings | SELECT | USING: `auth.uid() = user_id` |
| `conversation_members` | Members can update own inbox controls | UPDATE | USING and WITH CHECK: `user_id = auth.uid() AND left_at IS NULL` |
| `member_consents` | Members can record own consent | INSERT | WITH CHECK: `auth.uid() = user_id` |
| `member_consents` | Members can view own consents | SELECT | USING: `auth.uid() = user_id` |
| `member_notifications` | Members can read their own notifications | SELECT | USING: `recipient_id = auth.uid() AND deleted_at IS NULL` |
| `member_private` | Members can update own private information | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `member_private` | Members can view own private information | SELECT | USING: `auth.uid() = user_id` |
| `nexo_diagnostic_audit` | Users can read their own diagnostic audit events | SELECT | USING: `actor_id = auth.uid()` |
| `nexo_security_events` | nexo_security_events_mark_own_read | UPDATE | USING and WITH CHECK: `user_id = auth.uid()` |
| `nexo_security_events` | nexo_security_events_select_own | SELECT | USING: `user_id = auth.uid()` |
| `profile_pinned_posts` | profile_pinned_posts_select_own | SELECT | USING: `user_id = auth.uid()` |
| `profile_privacy` | Members can update own privacy settings | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `profile_privacy` | Members can view own privacy settings | SELECT | USING: `auth.uid() = user_id` |
| `profiles` | Members can update own profile | UPDATE | USING and WITH CHECK: `auth.uid() = id` |
| `profiles` | Members can view own profile | SELECT | USING: `auth.uid() = id` |
| `user_devices` | Users can register own devices | INSERT | WITH CHECK: `auth.uid() = user_id` |
| `user_devices` | Users can update own devices | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `user_devices` | Users can view own devices | SELECT | USING: `auth.uid() = user_id` |

### Recommended source-level transformation

Supabase's current RLS guidance explains that wrapping a row-independent helper call in a scalar subquery lets PostgreSQL plan it as an initPlan and cache its result per statement. It explicitly demonstrates `(select auth.uid())` and says this is appropriate only when the result does not depend on row data.

For these 19 policies, the reviewed expression-only transformation is:

- `auth.uid()` → `(select auth.uid())` in each existing USING expression.
- The same replacement in each existing WITH CHECK expression for UPDATE policies.
- Preserve the current comparison column, `left_at IS NULL`, `deleted_at IS NULL`, policy name, command, permissive mode and `authenticated` role unchanged.

Examples:

```sql
-- Before
auth.uid() = user_id

-- Candidate expression
(select auth.uid()) = user_id

-- Before
user_id = auth.uid() AND left_at IS NULL

-- Candidate expression
user_id = (select auth.uid()) AND left_at IS NULL
```

This is a candidate optimization, not an applied change. The next implementation must be a forward-only SQL migration, retain every policy's complete existing semantics and role scope, and be validated on a disposable non-production database before any production deployment. Do not bulk-edit live policies or directly execute DDL in production.

## 3. Leaked-password protection — plan-gated

The current security advisor reports `auth_leaked_password_protection` as disabled. Supabase's password-security documentation says leaked-password protection uses the HaveIBeenPwned Pwned Passwords service and is available on the Pro plan and above. The connected NEXO organization is on the Free plan, so this warning cannot be remediated by an Android code change or an SQL migration.

The same Supabase documentation says password minimum length (at least 8 recommended) and required character classes are configurable separately. The current configured values were not exposed by the connected read-only Supabase tools during this review, so this record does not claim they are weak or strong. The owner can review those settings in the Supabase Auth dashboard; no Auth configuration was changed.

## 4. Additional security warning — SECURITY DEFINER RPC inventory

The current advisor reports **219** public SECURITY DEFINER functions executable by `authenticated`. A read-only catalog aggregate independently found:

| Catalog check | Count |
|---|---:|
| Public SECURITY DEFINER functions | 269 |
| Executable by `anon` | 0 |
| Executable by `authenticated` | 219 |
| Executable by `service_role` | 269 |
| Functions with a `search_path` function configuration | 269 |

The function-configuration breakdown was then read directly from `pg_proc.proconfig`:

| Function search_path | Count | Authenticated-executable | Anon-executable |
|---|---:|---:|---:|
| `search_path=""` | 267 | 219 | 0 |
| `search_path=pg_catalog` | 1 | 0 | 0 |
| `search_path=pg_catalog, public, auth` | 1 | 0 | 0 |

The two non-empty-path routines are `rls_auto_enable()` (pg_catalog only) and `nexo_capture_diagnostic_audit()` (pg_catalog, public, auth); both are service-role-only by their ACL, with no anon or authenticated EXECUTE. The latter resolves `auth.uid()` through the auth schema in its configured path and fully qualifies its public audit table. These two service-role-only functions still merit a separate owner/trigger-context review, but they are not part of the 219 authenticated-executable warning.

The existence of an authenticated-executable SECURITY DEFINER RPC is not, by itself, proof of a vulnerability: NEXO deliberately exposes some user-facing RPCs that enforce authorization inside the function. The catalog confirms all 219 authenticated-executable functions use an empty search_path, which is a positive hardening result, but it does not establish that each function's authorization logic is correct. Each function still needs an individual review of its body, grants, caller authorization and exposed purpose. Do not blanket-revoke EXECUTE from all 219 functions; doing so could break intended application flows. The separate internal-helper grant issue already listed in the M0 plan must be addressed only after the migration baseline/dependency review.

## 5. Additional performance warning — duplicate indexes

The advisor reports one duplicate-index finding on `public.message_reports`. Catalog inspection confirmed these exact definitions:

```sql
CREATE INDEX idx_message_reports_status
  ON public.message_reports USING btree (status, created_at DESC);

CREATE INDEX idx_nexo_message_reports_review
  ON public.message_reports USING btree (status, created_at DESC);
```

Both indexes reported `idx_scan = 0`, `idx_tup_read = 0`, and `idx_tup_fetch = 0`; each is 8 KiB. The database statistics reset timestamp was 19 November 2026 16:32 UTC, and the current database process started 13 December 2026 05:53 UTC. This means the zero counters cover the available statistics window since 19 November, but the window may not include every periodic/admin workload. No index was dropped. A future cleanup requires reviewing index definitions, all application query patterns, migration ownership and an observation period before proposing a drop in a separate migration.

## 6. Changelog and documentation review

- Supabase's current RLS guide was updated 7 December 2026 and documents the `(select auth.uid())` initPlan technique.
- Supabase's current password-security guide says leaked-password protection is Pro-plan-and-above.
- The 2026 Supabase changelog includes the CLI v3 breaking change that hosted-project operations now require explicit targeting/confirmation; the NEXO read-only migration helper uses an explicit `--remote` target and does not run database mutations.

## 7. Scope and next gates

- This review used Supabase issue reports and catalog-only SELECT queries. No application row data was read.
- No production policy, function grant, index, Auth setting, migration, or storage object changed.
- The 19-policy RLS review is complete; optimization implementation remains blocked on a disposable non-production replay/test environment and the full migration-baseline issue.
- The leaked-password-protection warning is blocked by the current Free plan; minimum-length/character configuration remains unverified.
- The 219 SECURITY DEFINER warnings need a separate per-function security review; the duplicate index needs a separate workload/ownership review.
- Keep Milestone 0 open until the outstanding emulator, complete baseline, non-production and device acceptance gates are genuinely passed.
