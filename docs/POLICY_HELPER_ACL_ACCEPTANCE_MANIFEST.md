# Policy-helper ACL and isolated acceptance manifest

**Status:** source-audited; runtime-unverified; remediation gated  
**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Last reviewed:** 26 December 2026  
**Branch:** `main`

## Purpose and guardrails

This manifest converts the source-level SECURITY DEFINER findings into a deterministic acceptance plan. It is not an applied migration, a production ACL report, or evidence of successful runtime validation.

- Use only a disposable, isolated PostgreSQL/Supabase-compatible environment with synthetic identities and records.
- Do not connect these tests to production, import production data, or use live user tokens.
- Do not change migration history, apply corrective ACL changes, or relocate functions until the baseline/provenance review and clean replay gate are satisfied.
- Never revoke a helper's execution privilege while an RLS/Storage policy still references it. Policy rewrites and required schema/function privileges must be validated together.
- Record the exact migration commit/order, PostgreSQL version, role, schema exposure configuration, command, exit status and cleanup outcome for every run.

## Source inventory and required disposition

| Family | Source migration(s) | Helper(s) | Current source-level ACL/call shape | Required disposition |
|---|---|---|---|---|
| Profile lock | `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | `nexo_profile_lock_blocks_view(uuid,uuid)` | SECURITY DEFINER, empty search_path; authenticated and service_role grants; eight internal SECURITY DEFINER callers | Deny direct authenticated/anon EXECUTE; preserve service_role and all eight owner-context callers. Existing SQL invariant already describes this contract. |
| Story audience | `20261202094527_nexo_stories_foundation.sql`; `20261202094941_nexo_stories_internal_visibility_helper.sql`; later `20261205122651_20261205161000_nexo_story_visibility_grants.sql` | `nexo_stories_can_view(uuid,uuid)` | Arbitrary viewer UUID is not bound to auth.uid(); internal revoke is later reversed by authenticated grant; feed/RPC helpers call it internally | Remove direct authenticated/anon EXECUTE in a forward migration after replay; retain owner-context calls. Do not confuse this with the separate Storage path predicate. |
| Story Storage | Same story foundation and later grant migration | `nexo_stories_can_view_storage_path(text)` | SECURITY DEFINER path predicate; used by Storage SELECT policy; authenticated grant | Preserve policy evaluation. Prefer private-schema relocation plus policy rewrite if PostgREST exposure is confirmed; otherwise document exact exposed-schema decision and test it. |
| Comment-media Storage | `20261205120435_20261205152000_nexo_post_comment_media.sql` | `nexo_comments_can_upload_media(text)`, `nexo_comments_can_view_media(text)`, `nexo_comments_can_delete_media(text)` | SECURITY DEFINER, empty search_path; authenticated grants; each is referenced by its matching Storage INSERT/SELECT/DELETE policy and no other source caller was found | Treat as policy-only candidates. Move to private and rewrite policies together if supported by role privileges/schema usage; do not simply revoke authenticated EXECUTE. |
| Profile albums | `20261203170106_nexo_profile_photo_albums.sql` and replacement `20261203172856_nexo_profile_featured_order_by_fix.sql` | `nexo_profile_albums_can_view_album(uuid)`, `nexo_profile_albums_can_upload(text)`, `nexo_profile_albums_can_view_media(text)`, `nexo_profile_albums_can_delete_media(text)` | SECURITY DEFINER, empty search_path; authenticated grants. Album visibility is used by SECURITY DEFINER album/featured functions; upload/view/delete predicates are used by Storage policies. | Deny direct client RPC access to internal album visibility helper where caller chain permits. For Storage predicates, use coordinated private-schema + policy rewrites or justify public exposure explicitly; preserve Storage role execution. |

## Migration-order checkpoints

1. Establish the authoritative pre-migration schema and resolve the untracked `posts_foundation` provenance blocker.
2. Reconcile the tracked SQL set against the applied migration ledger. Do not treat filename ordering or lexical source scans as proof of replay.
3. Replay the approved baseline into a newly disposable database and capture a clean catalog snapshot.
4. Apply migrations in authoritative ledger order, including the story internal-helper revoke followed by the later story grant. Capture effective ACLs after each replacement boundary.
5. Apply any approved corrective forward migration only after the source/replay mismatch is understood. Keep the migration additive and forward-only; never rewrite historical migration SQL.
6. Capture final `pg_proc`, `pg_namespace`, `pg_roles`, `pg_class`, `pg_policy`, ownership, ACL and PostgREST exposed-schema evidence.
7. Run the acceptance cases below, then repeat cleanup on both success and deliberate failure.

## Ordered isolated acceptance cases

### A. Catalog and ACL assertions

- For each helper, assert exact schema, argument signature, SECURITY DEFINER flag, owner, volatility and empty `search_path`.
- Assert the final direct EXECUTE ACL for PUBLIC, anon, authenticated and service_role independently using `has_function_privilege`.
- Assert all intended SECURITY DEFINER callers remain owner-controlled and their function definitions still reference the helper.
- Assert policy-only helpers are not exposed as client-callable RPCs if moved to `private`; verify schema USAGE and function EXECUTE for the role that actually evaluates Storage policies.
- Assert final policy expressions reference the final helper schema/signature and preserve the intended command, bucket and role scope.
- Assert no overload with a different signature accidentally remains exposed.

### B. Profile-lock two-account cases

Use synthetic users A and B with active profiles, then vary privacy, friendship and reciprocal block state.

- A's own profile remains readable according to the product's self-access contract.
- B cannot read A's locked profile-only fields when not an accepted friend.
- Accepted friendship enables only the fields allowed by the privacy contract.
- Either-direction block suppresses access.
- Exercise member profile, DOB/private fields, friend list, profile media, post/feed/Reels, albums and pinned-post paths.
- Authenticated and anon direct helper EXECUTE are denied; service_role remains allowed; all eight recorded callers continue working.

### C. Story audience cases

Create synthetic stories for public, friends and followers audiences with owner/viewer profile states and relationship variations.

- Owner access, eligible public access, accepted-friend access and follower-direction access match the visibility contract.
- Reverse follower direction does not grant access.
- Either-direction block, expired story, inactive owner or inactive viewer denies access.
- Story feed, reaction, reply and viewer-list RPCs still work for authorized callers.
- Authenticated direct invocation of the arbitrary-viewer helper is denied; internal SECURITY DEFINER callers continue to work.
- Storage media SELECT follows the same audience decision; unrelated users cannot infer private story paths through a client RPC.

### D. Comment-media Storage cases

- Upload accepts only the caller's own path and an active eligible comment on a visible active post.
- Read accepts only registered, active attachments whose post is visible to the current caller.
- Delete accepts the comment author or post author for registered attachments, and only the uploading owner for eligible unregistered cleanup objects.
- Blocked, unrelated, inactive, malformed-path and cross-owner requests fail.
- Verify INSERT/SELECT/DELETE policy roles and helper execution after any private-schema relocation.
- Confirm direct RPC exposure matches the chosen schema-exposure design.

### E. Profile-album Storage and RPC cases

- Owner can create/manage own albums and upload/remove eligible items.
- Public/friends/followers album visibility combines with owner profile visibility as implemented.
- Reciprocal block and ineligible relationship deny reads.
- Unregistered orphan cleanup remains restricted to the album owner and expected path.
- Featured-item listing and candidate RPCs continue to honor album visibility and profile-lock rules.
- Verify all three Storage policy commands after helper relocation and policy rewrite.

### F. Lifecycle and cleanup

- Run the suite from a clean disposable database.
- Force a deliberate assertion failure after setup and prove cleanup still runs.
- Prove success and failure leave no temporary database, role, schema, fixture identity or synthetic object behind.
- Preserve complete logs and machine-readable pass/fail summaries.

## Current evidence and blockers

- Source migrations, existing SQL invariants and exact-name caller searches were inspected.
- A static regression check is being added for the known story grant reversal and policy/helper linkage.
- No disposable PostgreSQL migration replay, PostgREST request, Storage API request or two-account runtime suite has been executed for these helper families.
- GitHub-hosted PostgreSQL jobs previously failed before runner allocation; the disposable Supabase Data API is restricted by `exceed_storage_size_quota`.
- Full replay remains blocked by authoritative base-schema and posts-foundation provenance gaps.

**Gate status:** no runtime acceptance case above is complete. The milestone remains OPEN.


### Conversation-member policy helper

| Family | Migration | Helper | Finding | Safe direction |
|---|---|---|---|---|
| Conversation membership RLS | `20261202104816_nexo_broadcast_channels.sql` | `nexo_messaging_can_view_conversation_member(uuid,uuid)` | SECURITY DEFINER, empty search_path, authenticated EXECUTE; referenced by the conversation_members SELECT policy. It checks caller membership and then a supplied target user's membership. Exact-name source search found no caller beyond that policy. | Treat as policy-only. Relocate to an unexposed schema and rewrite the policy together after replay; preserve the RLS evaluator's schema/function privileges. Verify direct PostgREST RPC is unavailable. Do not blindly revoke authenticated EXECUTE while the policy references it. |

Add this helper to catalog/ACL assertions and the policy-helper acceptance suite. Synthetic cases must cover direct conversations, groups, channels, active/left memberships, admin visibility and unrelated target IDs. Validate both policy behavior and the absence of a public RPC endpoint.


### Member follow-list profile-lock enforcement

| RPC | Definition | Profile-lock enforcement | Finding |
|---|---|---|---|
| `nexo_get_member_friends(uuid,integer,integer)` | `20261202084009_nexo_member_friend_list_view.sql` | Explicitly patched by `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | Expected lock gate present in replacement source. |
| `nexo_get_member_follow_list(uuid,text,integer,integer)` | `20261202085012_nexo_member_follow_list_view.sql` | No equivalent patch found in the inspected enforcement migration or exact-name repository search. | Potential profile-lock bypass for follower/following lists; runtime behavior not yet tested. |

**Required isolated cases:** locked target with public/friends/custom list visibility; both followers and following; eligible/ineligible friendship; either-direction block; inactive target; field redaction for listed users; verify both RPCs have consistent lock behavior. Keep this gap visible until a forward-only fix passes full replay and two-account PostgreSQL/PostgREST acceptance.


### Follow-list profile-lock runtime reproduction (26 December 2026)

- Disposable PostgreSQL 17.12 test used a transaction-scoped synthetic schema, two accounts (non-friend viewer A and locked target B), and a third listed member C. The source-derived lock helper returned `true` for A/B while the source-derived current follow-list RPC returned one row for both `followers` and `following` under public list visibility.
- The eligible-friend case retained access; a reciprocal block caused the follow-list RPC to reject access.
- The transaction ended in ROLLBACK. A post-run catalog query confirmed no temporary schema remained and the public schema remained untouched (zero application tables in this isolated project).
- This reproduces the function-logic gap in a synthetic PostgreSQL fixture; it is not a full migration replay or PostgREST integration test, and does not prove the production deployed function body.
- **Required next acceptance:** add a reusable fixture and assertions covering public/friends/custom list visibility, both directions, friend eligibility, reciprocal blocks, inactive target, listed-member field redaction and cleanup. Then validate the friends-list/follow-list parity after a forward-only candidate replacement in a disposable full replay. Keep production remediation gated.


### Reusable follow-list fixture draft (26 December 2026)

- Added `ci/postgres/follow_list_profile_lock_fixture.sql` and `ci/postgres/follow_list_profile_lock_assertions.sql`. The draft builds a synthetic Supabase-shaped schema, installs the source follow-list migration, and covers the known locked-target reproduction, both list directions, friendship, friends/custom audience gates, reciprocal blocks, inactive target, listed-member redaction and cleanup by disposable-database teardown.
- The draft is **not accepted or wired into CI yet**. Initial direct execution attempts against the isolated PostgreSQL project exposed an unresolved assertion/runtime mismatch. The earlier focused manual reproduction remains valid evidence for the narrow locked non-friend/public-list case, but the broader reusable suite has not passed.
- Workflow wiring was deliberately withheld until the fixture can pass end-to-end. Do not treat these draft SQL files as a completed regression suite or use them against production.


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
