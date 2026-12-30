# NEXO News Feed Development Plan and Baseline Audit

**Date:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Branch audited:** `main`  
**Audit scope:** Android Home/News Feed source, tracked SQL/migrations, active NEXO Supabase database  
**Mode:** Read-only production audit plus source-only hardening and disposable PostgreSQL acceptance. No production schema, ACL, migration ledger, data, or Storage changes were performed.

## Executive summary

NEXO already has a substantial News Feed foundation. The current Android Home uses the cursor-based feed RPC and exposes For You, Friends, Following, Latest and Favorites. The backend has authenticated feed preference RPCs, private/RPC-only feed preference tables, audience-aware feed filtering, a deterministic recommendation score and a fixed ranking timestamp for cursor pagination.

The next development effort should **extend the existing feed, not rebuild it**. Before any new schema work, resolve the known migration-history/provenance gap and close the legacy offset-feed privacy issue. Then complete acceptance and performance work on existing capabilities before adding the missing post-composition and discovery features.

## 1. Priority roadmap

### P0 — Baseline integrity and privacy gates (blocking)

1. Reconcile the posts/feed schema and migration provenance between tracked migrations, transfer/baseline migrations and the live database.
2. Keep the legacy `nexo_posts_get_feed(integer,integer)` endpoint from becoming an alternate privacy path. Its live definition is SECURITY DEFINER, callable by authenticated users, and lacks the shared `nexo_posts_can_view_post`, mutual-block and active-account checks present in the current cursor feed. Implement the already documented forward-only correction only after baseline reconciliation and isolated replay.
3. Preserve the current RPC-only data boundary: do not grant direct authenticated table access to posts, reactions, comments, attachments or feed preference tables as a shortcut.
4. Repeatable synthetic PostgreSQL 17 tests now cover the legacy offset RPC, cursor pagination/ranking, two-viewer cross-RPC visibility parity, and comment/reaction privacy. Live Auth/PostgREST two-account tests remain pending dedicated non-production credentials.
5. Dedicated Android workflow [#7](https://github.com/djashiq94/NEXO-Android/actions/runs/52673573615) passed source contracts and Android JVM unit tests. Keep physical-device acceptance explicitly pending until performed.

**Exit criteria:** authoritative migration mapping, clean disposable replay for the relevant baseline and feed migrations, passing legacy/cursor privacy assertions, and reproducible Android CI.

### P1 — Finish and harden the existing News Feed

1. Synthetic PostgreSQL acceptance now verifies Latest and For You keyset pages, page boundaries, no gaps/duplicates, and all five scopes. Changing engagement/favorite state during an in-flight sequence and realistic-volume performance remain open.
2. Fixed `ranking_as_of` propagation across recommended page 1/page 2 now passes synthetic PostgreSQL acceptance. Mutating favorite/show-more/show-less state between pages remains a separate acceptance case.
3. Benchmark the candidate query at realistic post/reaction/comment volumes. Review correlated reaction/comment counts and visibility-helper costs before adding indexes or denormalized counters.
4. Verify optimistic reaction/comment updates and rollback behavior, seven reactions, comment edit/delete, one-level replies, comment reactions and media attachment authorization.
5. Empty/loading/error/retry, refresh and scroll restoration are implemented; a validated-connectivity observer now retries failed/in-flight initial feed loads after reconnection. The reconnect policy has JVM tests and Android workflow #7 passed; physical-device acceptance remains pending.
6. Confirm Hide, Show more, Show less, 30-day Snooze, Favorites and Reset behavior across every feed scope and after sign-out/sign-in.
7. Review recommendation quality. The current score is deterministic and primarily relationship-, recency- and aggregate-engagement-based; it is not a behavioral personalization model. Keep explanations honest and avoid implying signals (watch time, clicks, interests) that are not actually collected.

**Exit criteria:** automated pagination/privacy/optimistic-state tests pass, query plan is acceptable, and two-account/device acceptance is recorded.

### P2 — Complete the post composer and interaction model

Build server contracts before UI controls. Suggested order:

1. **People tagging and mentions:** post-to-member relation, mention parsing/validation, visibility-aware rendering, notifications, edit/delete cleanup, block/restrict handling and anti-spam limits.
2. **Hashtags:** normalized tags and post-tag relation, canonicalization, duplicate handling, safe search/discovery RPC and moderation controls.
3. **Feelings and activities:** controlled catalogue, optional entity reference, privacy-aware display and moderation.
4. **Post polls:** poll, options and votes; one-vote/multi-vote rules, close time, edit rules, result visibility, idempotency and Realtime refresh. Do not confuse this with the separate Messenger group-chat poll feature.
5. **Check-ins / location:** opt-in location selection, coarse-vs-precise visibility, explicit audience intersection, removal/edit behavior and no location exposure through previews/search unless authorized.
6. **Scheduled posts:** timezone-aware schedule state, create/edit/cancel RPCs, idempotent publisher, retry/dead-letter handling and full privacy/account-status revalidation at publication time.
7. **Rich link previews:** safe URL normalization, server-side metadata fetching with SSRF protections, cache/refresh policy and preview authorization.

Existing text/photo/video posting, audience selection, drafts, edit/delete, repost attribution and post background styles should be reused. Background styles are already represented in the current post schema/client; do not rebuild them.

### P3 — Discovery and feed relevance

1. Add a dedicated Explore/Discover feed for public, privacy-authorized posts.
2. Add trending topics/hashtags with spam resistance, minimum cohort thresholds and freshness windows.
3. Add interest-based discovery only with transparent, user-controllable signals and privacy-safe storage.
4. Add local discovery only with explicit location consent and coarse location by default.
5. Expand unified search to posts, people, groups, channels and hashtags through authorization-aware RPCs; do not query private content directly.
6. Add feed controls for topic/creator interests and a clear explanation of why suggested content appears.

**Exit criteria:** every discovery result reuses the same visibility/block/profile-lock rules as the main feed and has abuse/ranking tests.

### P4 — Creator and ecosystem capabilities

1. Creator insights (reach, impressions, engagement and retention) with clear metric definitions and privacy thresholds.
2. Richer Reels creator tooling, custom thumbnails and licensed audio only after provider/licensing and media-processing design.
3. Live video, Events, Pages/business profiles, Marketplace and Memories as separately scoped product initiatives, not prerequisites for completing the core News Feed.

## 2. Current implementation inventory

| Capability | Audit classification | Evidence / boundary |
|---|---|---|
| For You, Friends, Following, Latest, Favorites | Implemented in source/backend | `LiveFeedScreen` scopes and `nexo_posts_get_feed_cursor` |
| Keyset feed pagination | Implemented; acceptance pending | Cursor carries ranking/favorite/feedback/time/post ID; backend returns has-more and next cursor |
| Recommendation explanation | Implemented | `recommendation_reason`, `is_suggested`, “Why this post?” UI |
| Favorites, Hide, Show more/less, Snooze, Reset | Implemented | Authenticated preference RPCs and UI actions |
| Text/photo/video posts and multi-media | Implemented | Existing post and attachment path |
| Post background styles | Implemented | Existing background-style table/RPC/client model |
| Audience controls and edit/delete | Implemented | Existing post RPCs; live/device acceptance remains required |
| Seven post reactions | Implemented | Existing reaction RPC/client path |
| Comments and one-level replies | Implemented | `parent_comment_id` and cursor-thread RPC; not unlimited nested threads |
| Comment reactions and attachments | Backend/source foundation present | Live two-account/device acceptance remains open |
| Stories | Implemented foundation | Existing Stories feed/create/view/share paths |
| Reels | Implemented foundation | Reels use eligible published MP4 post attachments |
| People tagging / post mentions | Missing | No matching live post-mention table/RPC found |
| Hashtags / hashtag discovery | Missing | No matching live hashtag tables/RPC found |
| Feelings / activities | Missing | No post activity contract found |
| Post check-ins / location | Missing | No post-location contract found |
| Scheduled posts | Missing | No scheduled-post table/publisher contract found |
| Post polls | Missing | No post poll/options/votes tables found; Messenger polls are a separate feature |
| Rich link previews | Not established | Requires explicit source/backend audit and contract |
| Explore/trending feed | Missing/incomplete | No feed-trending topic contract found |
| Creator analytics | Missing | No feed/creator insights contract established |
| Live, Events, Marketplace, Pages, Memories | Separate ecosystem gaps | Not core-feed blockers |

## 3. Android source audit

- `app/src/main/java/com/nexo/community/LiveFeedScreen.kt` owns the Home feed UI, five feed tabs, page loading, scroll restoration, feed preference actions, post interactions, and the “Why this post?” explanation.
- `app/src/main/java/com/nexo/community/PostsRepository.kt` defines `NexoFeedCursor`, validates scope-specific cursor fields, calls `nexo_posts_get_feed_cursor`, hydrates post background styles, and exposes preference RPC calls.
- The For You cursor includes score, favorite priority, feedback priority, ranking snapshot timestamp, creation timestamp and post ID. Other scopes use timestamp + post ID.
- Existing tests include feed content-state, optimistic reaction and cursor serialization coverage. `NexoFeedReconnectPolicy` and its JVM tests were added; dedicated Android workflow #7 compiled the app and passed JVM tests. Physical-device acceptance remains pending.
- The existing acceptance checklist marks two-account and physical-device feed acceptance as pending. Preserve that status until actual testing.

## 4. Live Supabase audit (read-only)

**Project:** NEXO, ref `jkulhszqwgfuyqnqhnes`, PostgreSQL 17.12, active/healthy.

### Feed tables and access boundary

- Live tables include `posts`, `post_reactions`, `post_comments`, `post_attachments`, `post_comment_reactions`, `feed_member_favorites`, `feed_post_feedback` and `feed_member_snoozes`.
- RLS is enabled on all eight inspected tables.
- The inspected tables have no direct `anon` or `authenticated` table grants; their ACLs are limited to database owner/service role. The feed is therefore intentionally exposed through authenticated RPCs rather than direct table access.
- No explicit `pg_policies` rows were present for those eight tables in the live catalog query. With no direct client table grants, this is not a reason to add broad grants; keep the RPC-only boundary unless a future design explicitly requires a narrowly scoped policy.
- The live project is a newly migrated environment with very small current social row counts. Those counts are not representative performance evidence.
- Read-only catalog recheck on 30 December confirmed `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` are also SECURITY DEFINER/authenticated-executable and their live bodies do not call `nexo_posts_can_view_post`, check active viewer status, or check blocks.

### Current cursor RPC

- `public.nexo_posts_get_feed_cursor` exists, is SECURITY DEFINER, has an empty search path, and is executable by authenticated users.
- Its live body checks `auth.uid()`, active profile status, supported scope/page size, `nexo_posts_can_view_post`, mutual blocks, friend/following/favorites scope, hidden posts and active snoozes.
- Recommended ranking uses relationship priority, recency and aggregate reactions/comments, with favorite and show-more/show-less priorities. The cursor preserves a fixed ranking timestamp to avoid score drift between pages.
- This is a sensible baseline, but ranking quality, query cost and multi-page behavior still need representative automated and two-account acceptance.

### Confirmed legacy privacy gap

- `public.nexo_posts_get_feed(integer,integer)` still exists as SECURITY DEFINER and is executable by authenticated users.
- Its live body does **not** contain `nexo_posts_can_view_post`, a `user_blocks` check, or an active-account check.
- The current Android Home uses the cursor RPC, not this legacy offset RPC, but an authenticated caller or older client can still invoke the legacy endpoint. Treat this as a P0 server-side privacy gap.
- A tracked forward-only remediation and isolated acceptance plan already exist. Do not apply it until migration baseline/order reconciliation is complete; do not blindly revoke the old RPC without assessing older-client compatibility.

### Migration provenance

- The live migration ledger contains the 26 December transfer/baseline sequence and later hardening/messaging migrations through `20261229110235 / nexo_messaging_private_helper_repoint`.
- Historical tracked feed migrations dated 3–5 December are not individually represented by matching names/versions in this destination ledger, while their resulting feed objects/functions exist in the live database.
- The repository documents the broader posts-foundation provenance problem: the original posts foundation source is not a proven replayable baseline, and transfer migrations may have established the current schema. Reconcile the final live definitions against the transfer SQL and tracked feature SQL before generating or applying any new feed migration.
- This audit did not modify the migration ledger or attempt a replay.

### Advisor signal

- Current Supabase issues include the existing leaked-password-protection warning and a large set of authenticated SECURITY DEFINER findings. Many are intentional app RPCs; they require semantic review, not blanket revocation.
- The feed RPCs intentionally use SECURITY DEFINER with explicit authentication/visibility checks and an empty search path. Keep this distinction in the review.

## 5. Implementation gates and non-goals

1. Do not add schema or production changes until migration provenance is reconciled and relevant migrations replay cleanly in a disposable environment.
2. Do not weaken RLS or add direct table grants to make the Android UI work.
3. Do not add UI controls before their server-side data, authorization, moderation, notification and deletion contracts exist.
4. Do not replace the current cursor feed with offset pagination.
5. Do not claim behavioral personalization until NEXO actually collects and validates the relevant signals.
6. Do not mark device acceptance complete based on source inspection or CI alone.

## 6. Audit outcome

**Decision: SYNTHETIC PRIVACY/PAGINATION ACCEPTANCE PASSED; PRODUCTION MIGRATION AND P2 IMPLEMENTATION STILL GATED.**

Both forward-only privacy candidates pass the isolated PostgreSQL 17 fixture, including cursor pagination and two-viewer legacy/cursor parity. The live legacy offset, comment and reaction RPCs remain vulnerable until those candidates are deployed. Production application is still blocked by unresolved Dec 3–5 migration provenance and the absence of dedicated non-production Auth/PostgREST credentials. P2+ composition work remains gated.

## 7. References

- `app/src/main/java/com/nexo/community/LiveFeedScreen.kt`
- `app/src/main/java/com/nexo/community/PostsRepository.kt`
- `supabase/migrations/20261205123009_20261205170000_nexo_feed_cursor_pagination.sql`
- `supabase/migrations/20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql`
- `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`
- `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md`
- `docs/POSTS_FOUNDATION_PROVENANCE.md`
- `docs/FEATURE_SCHEMA_GAPS.md`
- `docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md`


## 8. 30 December 2026 implementation and acceptance update

### Completed synthetic acceptance
- GitHub Actions [News Feed PostgreSQL validation #11](https://github.com/djashiq94/NEXO-Android/actions/runs/52671667004) passed on a disposable PostgreSQL 17 service.
- Both forward-only candidates passed synthetic tests: `20261221100000_nexo_legacy_feed_privacy_hardening.sql` and `20261229120000_nexo_post_interaction_visibility_hardening.sql`.
- The suite also installs the mapped final cursor-RPC definition as a test fixture (not a replay of the historical migration), and passes timestamp/ID keyset pagination, recommended priority order, ranking snapshot propagation, Friends/Following/Favorites scope rules, hidden/snoozed/profile-lock/block/repost-source filters, cursor validation, inactive-viewer denial, and legacy/cursor visibility parity for the same post matrix under two synthetic viewers.
- This is synthetic PostgreSQL evidence, not a full authoritative Supabase migration replay or live PostgREST/Auth test. Candidate migrations remain unapplied in production.

### P1 reconnect reliability
- `LiveFeedScreen` now observes validated Android network availability through `ConnectivityManager.NetworkCallback`, unregisters on disposal, and refreshes the feed when connectivity returns if the prior load failed or the initial request was still in flight.
- The retry policy is isolated in `NexoFeedReconnectPolicy.kt` with JVM tests for offline-to-online, in-flight initial load, healthy state, and no-transition cases.
- Static source contract passes in News Feed PostgreSQL workflow #12. Independent Android workflow [#7](https://github.com/djashiq94/NEXO-Android/actions/runs/52673573615) passed Kotlin compilation and JVM unit tests. This remains code/CI acceptance only; do not mark physical-device runtime acceptance complete.

### Live production recheck — read-only
- `nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER, authenticated-executable, empty-search-path, and lacks shared visibility, active-viewer and block checks.
- `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` remain SECURITY DEFINER/authenticated-executable and also lack those shared visibility/active-viewer/block checks.
- `nexo_posts_get_feed_cursor` continues to call the shared visibility helper and check active viewer/blocks.
- The two candidate migration versions are absent from `supabase_migrations.schema_migrations`. No production migration was applied.
- The existing APK release gate now requires explicit workflow dispatch approval. The earlier main-push workflow had already published release `0.2.3+2873`; this continuation did not alter its nine inventoried Storage APK objects or publish another release.


## 9. 30 December 2026 — ACL parity, P2 gate, and live-test environment

- The live catalog confirms explicit `authenticated` and `service_role` grants on the legacy offset feed, comment creation and reaction toggle RPCs. The forward-only candidates now explicitly preserve both grants while revoking `PUBLIC` and `anon`.
- Static source checks and the complete disposable PostgreSQL 17 migration/behavior suite passed in [workflow #17](https://github.com/djashiq94/NEXO-Android/actions/runs/52675307252), including the new service-role ACL assertions. This is not a live PostgREST/Auth two-account test.
- Production migration ledger still does not contain either candidate version. No production DDL, ACL, data, or migration ledger mutation has occurred.
- The only existing Supabase development branch is `main` with status `MIGRATIONS_FAILED`; do not reset or use it. A new branch was quoted at **$0.01344/hour**. Explicit cost approval is required before creating it.
- An un-applied profile-wall/tag-review migration appeared in a single-file commit. It was removed from `main` in commit `b0f3e358e8a0b2a690a808eaf1855edf6f0021f3` to enforce the P2+ composition gate. Do not reintroduce it until P0 provenance and live legacy privacy gates close.
- Current priority remains P0 migration provenance and non-production live Auth/PostgREST validation; P1 device acceptance follows. P2+ composition remains gated.


### Android CI correction note — 30 December 2026
- Android News Feed workflow #17 failed Kotlin compilation on `MarketplaceRepository.loadListingImages` due to a missing return statement; the cursor/reconnect source-contract step passed.
- The missing return was added in commit `e5cc37c8901bb013dfa1fa565b7473d3a1967249`. Workflow [#18](https://github.com/djashiq94/NEXO-Android/actions/runs/52675489908) is still running; current Android JVM acceptance for the latest code is pending.
- A separate P2 profile-wall/tag SQL test fixture exists but is not wired into CI and was not executed. The corresponding P2 migration remains removed and unapplied.
- The current Supabase branch record is still not a usable isolated Auth/PostgREST environment. Creating a fresh branch is quoted at $0.01344/hour and requires explicit cost approval.
