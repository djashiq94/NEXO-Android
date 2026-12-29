# NEXO News Feed migration provenance reconciliation

**Reviewed:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android`, branch `main`  
**Supabase destination:** `jkulhszqwgfuyqnqhnes`  
**Scope:** posts foundation, Dec 3–5 feed/repost/preferences/cursor migrations, and Dec 26 transfer/baseline sequence  
**Safety:** read-only catalog and migration-ledger inspection; no live schema, data, Storage, ACL, or ledger changes

## Executive result

The earlier `docs/POSTS_FOUNDATION_PROVENANCE.md` statement that `20261201120000_posts_foundation` was absent from the destination ledger is stale. The current destination migration ledger contains `20261201120000 / posts_foundation`, and the internal `supabase_migrations.schema_migrations` row contains 28 statements (8,618 total statement characters). The repository provenance matrix also classifies this exact version/name as `LIVE_MAPPED`.

The Dec 3–5 feed migrations are different: their individual versions are not present in the destination migration ledger, and `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` currently marks them `PRE_TRANSFER_UNMAPPED`. The Dec 26 transfer sequence does, however, contain a consolidated object-level schema/function snapshot that can be mapped to the live News Feed catalog. This establishes the current object transfer path, but it does **not** prove that each original Dec 3–5 migration was separately applied or that its exact historical SQL bytes are represented in the transfer snapshot.

**P0-1 outcome:** object-level transfer mapping established for the core feed; original per-migration Dec 3–5 lineage and byte-for-byte historical equivalence remain unresolved. Do not replay Dec 3–5 migrations.

## 1. Migration-ledger facts

Read-only `list_migrations` and catalog checks returned these relevant ledger identities:

| Destination version | Ledger name | Source/role | Evidence |
|---|---|---|---|
| `20261201120000` | `posts_foundation` | Initial posts/reactions/comments base | Live ledger row; 28 stored statements; 8,618 statement characters |
| `20261226114737` | `nexo_transfer_schema_tables` | Consolidated table definitions | Stored transfer SQL contains CREATE TABLE definitions for posts, reactions, comments, attachments, background styles, and feed preference tables |
| `20261226114841` | `nexo_transfer_constraints_local` | Local table constraints | Present in destination ledger |
| `20261226114844` | `nexo_transfer_constraints_fk` | Foreign-key constraints | Present in destination ledger |
| `20261226114913` | `nexo_transfer_indexes_1` | Consolidated indexes | Present in destination ledger |
| `20261226115055` | `nexo_transfer_functions_v2_1` | Consolidated function definitions | Stored transfer SQL contains current feed RPC definitions |
| `20261226115113` | `nexo_transfer_triggers` | Trigger definitions | Present in destination ledger |
| `20261226115125` | `nexo_transfer_rls_enable` | RLS enablement | Present in destination ledger |
| `20261226115128` | `nexo_transfer_policies` | Policy snapshot | Present in destination ledger |
| `20261226115521` | `nexo_transfer_data_posts` | Posts data-transfer stage | Stored statement is a data-transfer statement, not the source DDL |
| `20261226115526` | `nexo_transfer_data_post_reactions` | Reaction data-transfer stage | Stored statement is a data-transfer statement |
| `20261226115532` | `nexo_transfer_data_post_comments` | Comment data-transfer stage | Stored statement is a data-transfer statement |
| `20261226115543` | `nexo_transfer_data_post_attachments` | Attachment data-transfer stage | Present in destination ledger |
| `20261226115654` | `nexo_transfer_data_post_background_styles` | Background-style data-transfer stage | Present in destination ledger |

The tracked Dec 26 transfer SQL files are intentionally no-op synchronization placeholders. They are not the SQL payloads stored in the destination migration ledger. The destination's stored migration statements—not the placeholder file bodies—were therefore used for this object mapping. No row contents, credentials, or user-generated post text were read.

## 2. Dec 3–5 source-to-transfer object map

| Original tracked source | Feed objects/features represented in the current destination | Dec 26 transfer representation | Mapping status |
|---|---|---|---|
| `20261203164215_nexo_post_shares.sql` | `nexo_posts_can_view_post(uuid)`, share-related message/post linkage | `functions_v2_1`; table definitions/constraints in transfer schema/constraint stages | Object-level mapped; original per-file ledger lineage unresolved |
| `20261203164635_nexo_feed_reposts.sql` | Shared-post visibility and repost/feed RPC foundations | `functions_v2_1`; `posts.shared_post_id` in `schema_tables`; constraints/indexes in transfer stages | Object-level mapped; exact historical migration application not proven |
| `20261203165034_nexo_repost_interaction_authorization.sql` | Expected shared-visibility authorization for `nexo_posts_add_comment`, `nexo_posts_toggle_reaction`, and the internal comments reader | The live internal comments reader uses the shared helper, but the live add-comment/reaction RPCs still contain the older direct audience predicates; the Dec 26 `functions_v2_1` snapshot preserves those older bodies | **PARTIAL / MISMATCH** — the expected mutation hardening is not represented in the current live definitions; see the P1 correction candidate below |
| `20261203180703_nexo_transparent_for_you_recommendations.sql` | Recommended feed base and recommendation metadata | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203181117_nexo_feed_preferences_favorites.sql` | `feed_member_favorites`, `feed_post_feedback`, `feed_member_snoozes`; favorite/feedback/snooze/reset RPCs | Tables in `schema_tables`; functions in `functions_v2_1`; RLS/ACL stages | Object-level mapped; exact historical migration application not proven |
| `20261203181528_nexo_feed_preferences_apply_all_scopes.sql` | Scoped/recommended feed wrappers and hidden/snoozed filtering | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203182102_nexo_posts_get_feed_favorites.sql` | Favorites feed RPC | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203185601_nexo_feed_preferences_filtered_pagination.sql` | Filtered feed pagination behavior | Consolidated function snapshot in `functions_v2_1` | Object-level mapping requires per-function historical comparison |
| `20261205100949_nexo_post_background_styles.sql` | `post_background_styles` | Table in `schema_tables`; data stage `20261226115654` | Object-level mapped |
| `20261205101554_nexo_nested_post_comment_replies.sql` | `post_comments.parent_comment_id` | Column appears in `schema_tables`; constraints stage | Object-level mapped |
| `20261205115834_20261205150000_nexo_post_comment_reactions.sql` | `post_comment_reactions` | Table/constraints/indexes transfer stages | Object-level mapped |
| `20261205123009_20261205170000_nexo_feed_cursor_pagination.sql` | `nexo_posts_get_feed_cursor` keyset pagination | `functions_v2_1` | Live function definition matches normalized whitespace form embedded in stored transfer SQL |
| `20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql` | `ranking_as_of` cursor snapshot, deterministic recommendation ordering | `functions_v2_1` | Live function definition matches normalized whitespace form embedded in stored transfer SQL |
| `20261205123349_20261205172000_nexo_feed_cursor_index.sql` | Feed cursor indexes | `indexes_1` | Object-level mapped; index-by-index historical source comparison remains open |

### Direct object-level checks

- The stored `20261226114737 / nexo_transfer_schema_tables` SQL contains `CREATE TABLE IF NOT EXISTS` definitions for `posts`, `post_reactions`, `post_comments`, `post_attachments`, `post_background_styles`, `feed_member_favorites`, `feed_post_feedback`, and `feed_member_snoozes`.
- The stored `20261226115055 / nexo_transfer_functions_v2_1` SQL contains the live definitions of `nexo_posts_can_view_post`, `nexo_posts_get_feed_cursor`, recommended/scoped feed base functions, and the favorite/feedback/snooze/reset RPCs.
- A normalized-whitespace catalog comparison found the current live definitions of those eight functions at positive offsets inside the stored `functions_v2_1` statement. This is evidence that the live function bodies are represented in the transfer snapshot, not proof of the original Dec 3–5 migration event.
- The live catalog confirms all nine inspected feed/post tables have RLS enabled and no direct `anon` or `authenticated` table grants. The current access boundary remains RPC-based.
- The live cursor RPC is SECURITY DEFINER with an empty search path, requires an active viewer profile, uses the shared post visibility helper, excludes mutual blocks, hidden posts and active snoozes, and supports the five current scopes.

## 3. Legacy feed privacy is a separate unresolved P0

The live `public.nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER and authenticated-executable, but its current body does not call `nexo_posts_can_view_post` and does not require an active viewer profile. It therefore remains a weaker alternate access path than the cursor RPC.

The existing forward-only candidate `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql` was amended to:
- preserve the legacy two-integer signature and eleven-column result;
- retain the empty search path, STABLE and SECURITY DEFINER execution context;
- return no rows for anonymous callers as before;
- reject authenticated callers whose profile is not active;
- delegate each returned post to `nexo_posts_can_view_post`, which enforces audience, reciprocal blocks, profile lock, active author and recursive shared-source visibility;
- retain authenticated EXECUTE while denying PUBLIC/anon.

The candidate remains **CODE ONLY / NOT APPLIED**. The local container available in this session has no PostgreSQL server/client or Supabase CLI, and no dedicated non-production database credentials/branch were available. Production was not used for synthetic writes or candidate application. The existing loopback-only native PostgreSQL runner remains the intended validation path.

## 4. P1 post-interaction visibility defect discovered during live audit

The live catalog definitions of `public.nexo_posts_add_comment(uuid,text)` and `public.nexo_posts_toggle_reaction(uuid,text)` still contain the original direct audience checks. Neither calls `public.nexo_posts_can_view_post(uuid)`; both omit the active-viewer profile check. This differs from the tracked `20261203165034_nexo_repost_interaction_authorization.sql` source, which delegates both mutations to the shared helper. The current live internal comments reader does use the shared helper, and the threaded comment cursor, comment reaction, comment update/delete, and background-style read paths inspected also delegate to it.

Added the forward-only candidate `supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql`. It preserves the two existing mutation signatures/results, SECURITY DEFINER + empty search_path context and authenticated ACL, while adding active-viewer enforcement and the shared visibility helper. Added synthetic profile-lock, mutual-block, hidden shared-source, active-viewer and reaction-toggle assertions to the loopback-only PostgreSQL fixture; the runner now applies both privacy candidates before assertions. The candidate is **CODE ONLY / NOT APPLIED** pending isolated PostgreSQL execution.

Added live-catalog assertions to `supabase/tests/security_invariants.sql` for the nine feed tables' RLS/no-direct-grant boundary, cursor RPC execution context and privacy filters, legacy offset RPC active-viewer/shared-visibility requirements, post mutation helper/active-viewer requirements, and shared helper block/profile-lock/repost recursion. The structure guard `ci/test_security_invariants_structure.py` now requires these assertions. The SQL invariant suite contains read-only catalog checks inside a transaction. It was executed against the live project after the new assertions were added. It failed at line 252 with `Legacy News Feed RPC does not enforce active viewer and shared post visibility`; all earlier checks in the block (including feed-table RLS/no-direct-grant and cursor RPC invariants) completed without raising. The block stopped before the post-mutation assertions. No DDL or DML was present in this test and no production schema/data change occurred. The interaction mutation invariant remains unverified by this run.

Extended `supabase/tests/social_messaging_integration_test.ts` to assert that a non-friend cannot comment or react to a public post from a profile-locked member and that a blocked account cannot comment or react to the author's public post. These are gated two-account checks and have not run.

The Android Home screen already implements guarded optimistic reaction/comment-count updates with rollback on failure or cancellation; the pure-state regression suite covers stale rollback protection and non-negative counts. The cursor row-to-next-cursor mapping was extracted into `NexoFeedCursorRow.toNextCursor(scope)` so the recommended feed's `next_cursor_ranked_at` value is explicitly preserved. Added JVM tests for the recommended ranking snapshot, chronological cursor mapping and missing cursor identity. These source/JVM tests still require a current Android CI run.

### P1 query, pagination and Android acceptance review

- The live cursor query uses a fixed `ranking_as_of` snapshot, stable relevance/favorite/feedback ordering with created-at/post-ID tie breakers, timestamp+ID keyset pagination for chronological scopes, `p_limit + 1` has-more detection, and visibility/blocks/hidden/snooze filters.
- Live index inventory includes the active-feed cursor index on `posts(created_at DESC,id DESC)`, post reaction `(post_id)`, active comment `(post_id,created_at)`, root/reply comment cursor indexes, viewer-leading preference primary keys, both friendship directions, and the reverse `user_blocks(blocked_id)` index.
- Android Home increments a request token on refresh, discards stale scope responses, de-duplicates appended pages by post ID, prevents concurrent load-more calls, and restores scroll position by loading cursor pages. It has explicit Refresh and inline error feedback; no automatic connectivity-reconnect observer was found in this screen.
- Live row counts are only 1 post, 2 reactions, 3 comments, and zero attachments/favorites/feedback/snoozes. This is insufficient for a meaningful ranking or query-plan performance benchmark; no latency or scale claim is made.
- The source review and index inventory are **CODE ONLY / READ-ONLY CATALOG EVIDENCE**. Android JVM tests, load/reconnect behavior, media authorization and two-account interaction acceptance still need CI or live-device execution.

## 5. Remaining P0 gates

1. Run `ci/run_isolated_database_validation_native_postgres.sh` on a host with the Supabase CLI native stack and PostgreSQL support. It creates only allowlisted loopback databases and runs synthetic legacy-feed acceptance.
2. Expand/execute the cursor RPC two-identity fixture for page-boundary stability, ranking snapshot stability, hidden/snoozed filtering and block/profile-lock/shared-post visibility.
3. Run the guarded Deno two-account social suite on a dedicated non-production project after credentials and mutation opt-in are configured.
4. After isolated tests pass, review the migration against the exact live catalog signature/owner/ACL and migration order; do not apply it to production until the baseline is reconciled and the owner explicitly authorizes deployment.

## 6. Final classification

- Initial posts foundation ledger identity: **LIVE_MAPPED** (version/name match; 28 stored statements). Its earlier repository provenance note has been superseded.
- Dec 3–5 feed migration objects: **OBJECT-LEVEL TRANSFER MAPPED** where listed above; original per-file applied-history lineage remains **UNRESOLVED**. The 3 Dec interaction-hardening migration is a specific mismatch for the live post-comment/reaction mutation definitions.
- Dec 26 transfer migrations: **LIVE_MAPPED** by version/name; tracked SQL files are no-op placeholders, not the production DDL/data payloads.
- Legacy offset RPC privacy correction: **CODE ONLY / NOT APPLIED**; isolated runtime validation pending.
- Production schema/data/Storage/RLS/ACL/migration ledger: **UNCHANGED** by this reconciliation.
