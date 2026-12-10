# Legacy post-feed RPC privacy finding

**Audit date:** 7 December 2026  
**Status:** Confirmed by live function definition and grants; regression tests added; remediation pending migration-history reconciliation.

## Finding

The connected database still exposes `public.nexo_posts_get_feed(integer, integer)` as an authenticated-executable `SECURITY DEFINER` RPC.

Live catalog contract:
- `SECURITY DEFINER`, `search_path TO ''`.
- EXECUTE granted to `authenticated` and `service_role`; denied to `anon` and `PUBLIC`.
- The `posts`, `post_reactions` and `post_comments` tables themselves have no direct SELECT/INSERT/UPDATE/DELETE grants for `authenticated`.
- The RPC returns post text, author name, username and profile-photo URL.
- Its current `WHERE` clause enforces the post's `visibility` field but does not call `nexo_posts_can_view_post`, does not exclude rows related to a block, and does not enforce profile lock. It also does not re-check recursive shared-post visibility.

Consequently, a caller with any authenticated account can invoke this old RPC directly and request public posts that the app's current profile/timeline policy would hide because the author blocked them or locked their profile. This is a server-side RPC exposure even though direct table access is denied.

## Source and call-site provenance

- Git history shows the tracked posts foundation SQL was introduced by `a5b0127273f1788e76589a774f78f5454b913650` on 1 December 2026. Its absence from the live migration ledger is therefore a ledger/provenance mismatch, not an untracked-file mystery.
- Repository code search found no current caller of `PostsRepository.loadFeed` or the legacy RPC. `LiveFeedScreen` uses `loadFeedCursor`; the legacy method remains in `PostsRepository`, and direct authenticated RPC calls plus older installed APKs remain compatibility/security concerns.
- The source-history and call-site checks do not authorize replaying the foundation migration or revoking the old RPC.

## Current app usage

- Current `LiveFeedScreen` loads Home pages through `PostsRepository.loadFeedCursor`, which calls `nexo_posts_get_feed_cursor`.
- The current cursor function calls `nexo_posts_can_view_post` and applies block checks.
- The recommended/favorites/scoped offset wrappers delegate to service-role-only base functions. Those bases call `nexo_posts_can_view_post` and apply block checks; the favorites wrapper also applies the helper directly.
- The legacy `PostsRepository.loadFeed` method remains in source, but no current app call site for it was found in repository search. No direct Android caller of `nexo_posts_get_feed` was found. The RPC nevertheless remains remotely callable by authenticated users.

## Regression coverage added

The guarded two-account Deno integration suite now checks the old RPC in two states:
1. Account A has a public post and profile lock enabled; Account B must not receive that post from the legacy feed RPC.
2. Account A has a public post and blocks Account B; Account B must not receive that post from the legacy feed RPC.

The assertions accept either a permission-denied response (if the old RPC is later retired) or a successful response that omits the protected post. They run only after the non-production project/ref, mutation opt-in and exact test-account ID safeguards pass.

**These tests are source-only and have not run.** Current GitHub Actions attempts fail before the first workflow step, and no connected Codespaces terminal is available.

## Remediation plan

Preferred compatibility-preserving fix after migration reconciliation:
- Preserve the existing function signature and return columns for older client compatibility.
- Add `and public.nexo_posts_can_view_post(p.id)` to the candidate filter. This helper enforces active author status, profile lock, bidirectional blocks, audience visibility and visibility of a shared source post.
- Preserve existing function owner, volatility, empty search_path and EXECUTE grants, then verify using the two-account test.
- Inspect actual old APK telemetry/compatibility before choosing to revoke or remove the legacy RPC; do not assume an unreferenced source method proves no installed older APK calls it.

The function's source is part of the unmatched `20261201120000_posts_foundation.sql` file, whose ledger provenance is unresolved. Do not replay or mass-repair that migration before linked Supabase CLI reconciliation and fresh local replay. A forward fix should be authored as an ordered CLI migration after that gate, verified locally and in a disposable non-production project, then deployed.

## M0 status

- [x] Confirm legacy RPC signature, security mode, and grants in the live catalog.
- [x] Compare legacy RPC behavior against the protected cursor, favorites and scoped feed implementations.
- [x] Confirm current Home uses the protected cursor feed; no direct caller of the old RPC is present in current source search.
- [x] Add profile-lock and block regression assertions to the guarded two-account integration test.
- [ ] Run the regression suite on a dedicated non-production project.
- [ ] Apply an ordered, reviewed forward migration preserving the old RPC contract and adding the shared visibility helper.
- [ ] Verify the fixed RPC against two accounts, including public posts, locked profiles, blocks, shared posts and ordinary visible posts.

No live function grant or database object was changed during this audit.

## 10 December 2026 — Refreshed production read-only verification

A current read-only catalog query reconfirmed the live legacy RPC contract:
- SECURITY DEFINER with an empty search_path;
- EXECUTE for authenticated, no EXECUTE for anon;
- the body has no call to `nexo_posts_can_view_post`, no `nexo_profile_lock_blocks_view`, and no `user_blocks` check;
- it filters by the post's own audience value but does not enforce the shared post/profile visibility helper.

A full live migration-statement pattern scan also found zero exact stored DDL definitions for the three foundation tables (`posts`, `post_reactions`, `post_comments`) and zero exact base definitions for `nexo_posts_create` and `nexo_posts_get_feed`. The tracked `posts_foundation` migration remains source-only with unknown original deployment provenance. Current live table row counts are 7 posts, 11 reactions and 6 comments; these are aggregate counts only.

Current Android Home calls the protected `nexo_posts_get_feed_cursor` through `PostsRepository.loadFeedCursor`; no current production Android caller of the legacy offset RPC was found. The legacy endpoint remains authenticated-callable, so it is still a server-side compatibility/privacy risk. The guarded Deno two-account regression assertions exist but have not run.

No direct production change was performed. Keep the forward migration behind the migration-order and non-production test gates.

