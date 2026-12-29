# Post, Story and Reels Audience Privacy Audit — 2026-12-29

## Scope and evidence

Read the repository's `README.md`, `CONTINUITY.md`, `supabase/tests/security_invariants.sql`, current migration sources, Android repositories/composers/settings, and inspected the destination Supabase catalog/function definitions for the NEXO project.

This is a source + live catalog audit. The destination database was not persistently changed during this work. The new migration and its negative/positive SQL tests were replayed inside a transaction and rolled back.

## Existing model — extend these objects

| Domain | Existing source of truth | Existing authorization path |
|---|---|---|
| Profile visibility / lock / discovery | `profile_privacy` | `nexo_profile_lock_blocks_view`, member-profile RPCs, profile-media Storage helper |
| Friend relationships | `friendships` | bidirectional owner/viewer checks |
| Followers | `user_follows` | directional follower-to-owner check |
| Blocks | `user_blocks` | reciprocal block checks in shared post/story helpers |
| Restrictions | `user_restrictions` | existing member interaction controls; not a replacement for audience authorization |
| Friend-list custom audience | `friend_list_custom_audience` | `friend_list_visibility='custom'` in member profile/friends APIs; this is specifically for friend-list disclosure and is not reused for post/story content |
| Posts | `posts`, `post_attachments`, `post_comments`, reactions/background tables | authenticated RPCs + private Storage predicates |
| Stories | `stories`, `story_views`, `story_reactions`, `story_replies` | story visibility helper + story RPCs + private Storage helper |
| Reels | No separate Reels table found | Video `post_attachments` on `posts`; member Reels RPC selects MP4 attachments and calls shared post visibility |

The destination catalog confirms RLS is enabled on `posts` and `stories`, and authenticated users do not have direct SELECT on `posts`, `stories`, or `post_attachments`. These surfaces are intentionally RPC-mediated; the authorization correctness of SECURITY DEFINER RPCs is therefore critical. No direct table SELECT policy was present for these three tables in the inspected catalog.

## Post baseline

- Live `posts.visibility` supported `public`, `friends`, `followers`, and `only_me`; `only_me` was already owner-only through the owner branch of `nexo_posts_can_view_post`.
- `nexo_posts_can_view_post(uuid)` already checked active post/author, authentication, profile lock, reciprocal blocks, friendship/follower relationships, and recursively checked shared-post visibility.
- Current cursor feed (`nexo_posts_get_feed_cursor`) and profile timeline/Reels paths use the shared helper. `nexo_posts_get_member_profile`, `nexo_posts_get_member_reels`, attachment reads and post media Storage authorization inherit it.
- Confirmed legacy gaps: `nexo_posts_get_feed(integer,integer)` duplicated audience checks and bypassed the shared helper, so it did not enforce the same profile-lock/reciprocal-block/recursive-share rules. `nexo_posts_add_comment` and `nexo_posts_toggle_reaction` also used local visibility predicates rather than the shared helper.
- Android entry points: `PostsRepository.kt` creates, updates, drafts, publishes and loads posts; `LiveFeedScreen.kt` owns the composer, feed, edit/repost/story-share interactions. `PrivacySettingsScreen.kt` already manages profile visibility and friend-list custom audience, but that audience is not semantically interchangeable with per-post audiences.

## Story baseline

- Live `stories.visibility` supported only `public`, `friends`, and `followers`; it did not support `only_me` or a content-specific custom audience.
- `nexo_stories_can_view(uuid,uuid)` binds the requested viewer to `auth.uid()`, requires active owner/viewer profiles, checks expiry/deletion, profile lock, reciprocal blocks, relationship audience and original-post visibility for Story post shares.
- `nexo_stories_feed`, replies, reactions, viewer list and mark-viewed RPCs delegate to the shared story predicate. `nexo_stories_can_view_storage_path(text)` delegates to it for private Story media.
- Android entry points: `StoriesRepository.kt` registers Story content and media, and `StoriesComponents.kt` implements the Story composer/viewer. `LiveFeedScreen.kt` connects Story creation and feed refresh.

## Reels baseline

- No separate public Reels table was found in the inspected live schema or Android tree.
- Reels are video posts: `nexo_posts_get_member_reels` joins `posts` to `post_attachments` where the attachment is MP4 video and checks the shared post visibility helper for both the Reels post and the original post when shared.
- Therefore Reels audience controls must reuse Post visibility and must not introduce an independent Reels privacy table.

## P0 implementation in tracked source

Migration: `supabase/migrations/20261229160000_nexo_content_audience_privacy_enforcement.sql`

- Adds `post_custom_audience` and `story_custom_audience` as content-specific allowlists with owner/content foreign keys, RLS enabled, and no direct client table grants.
- Adds `custom` to existing Post/Story visibility constraints; adds Story `only_me`.
- Extends `nexo_posts_can_view_post` and `nexo_stories_can_view` with custom-audience membership while retaining friendship validation, profile-lock checks, reciprocal blocks, active-account checks and shared-post recursion.
- Adds owner-scoped custom audience write RPCs; the write paths accept only 1–500 unique, active, unblocked friends. Custom Story creation and post-share wrappers register the audience atomically with the visibility transition.
- Rewrites the legacy Post feed, comment and reaction RPCs to call the shared visibility helper.
- Adds `default_post_visibility` and `default_story_visibility` to the existing `profile_privacy` row. These are composer defaults, not authorization shortcuts.
- Android source adds Post/Story custom audience pickers, custom RPC calls, full friend-list loading for the audience picker, and saved default audience controls in Privacy Settings.

Regression artifacts:
- `supabase/tests/content_audience_security.sql`
- `ci/test_content_audience_privacy.py`
- `supabase/tests/security_invariants.sql` now asserts audience table RLS/ACL, default privacy fields, shared helper branches and legacy RPC helper usage.

## Verification status

- **VERIFIED BY TEST:** The full migration was replayed against the destination schema inside a transaction, followed by the positive/negative audience SQL test. It returned no SQL errors/assertion exceptions. The test checked owner access, included-friend access, excluded-member denial, legacy feed and by-ID denial, comment/reaction denial, and reciprocal-block revocation for both Post and Story.
- **VERIFIED BY TEST:** A read-only post-replay catalog check confirmed the transaction rolled back: both audience tables absent, default privacy column absent, and migration version `20261229160000` absent from the live migration ledger.
- **CODE ONLY:** Android composer, Story creator and Privacy Settings wiring. CI/JVM/instrumentation compilation is still required before considering source integration validated.
- **NEEDS LIVE DEVICE:** Real two-account Post/Story/Reels viewing, signed media retrieval, share/repost paths and audience changes after unfriend/block.
- **NOT DEPLOYED:** The migration is tracked but not applied to production. No production schema or user content was changed.

## Remaining P0 acceptance

1. Run the new Python source guard and full Android CI on a stable main commit.
2. Run the updated `security_invariants.sql` after applying the migration in a disposable test project.
3. Add/execute a two-account integration test through authenticated PostgREST clients, including direct RPC, Storage path, unfriend and reciprocal-block cases.
4. Wire custom audience selection into Post edit and Story post-share UI; the initial Post and Story creation paths are implemented in source.
5. Apply the migration only after clean CI and disposable-project replay; then verify the live migration ledger and ACLs.
