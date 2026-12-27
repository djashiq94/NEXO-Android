# NEXO Social Feature Backend Gaps

**Audit date:** 7 December 2026  
**Environment:** Read-only inspection of the active NEXO Supabase project and checked-in Android repository.  
**Purpose:** Keep planned Facebook-style social features tied to real database contracts. This is an audit/design record; it does not deploy schema changes or add fake client-only controls.

## Existing capabilities confirmed

- Posts support text content, audience visibility, drafts, publish/discard, edit/delete, repost attribution and photo/video attachments.
- The feed supports For You/recommended, Latest, Friends and Following scopes; Favorites, hide/show-more/show-less, snooze and preference reset are already wired.
- Reactions are stored in `post_reactions`; post comments are stored in `post_comments` and support create, edit and delete.
- Stories support text/image/video creation, audience visibility, expiry, feed retrieval, view tracking and original-post reference sharing. `post_share` rows store the source post ID only; story feed authorization rechecks current source-post visibility and returns preview fields only to viewers who still qualify.
- Reels are currently modeled as eligible published posts with MP4 attachments in the private `nexo-post-media` bucket. The existing profile Reels query selects active, privacy-authorized video attachments. The new Create Reel dialog uses this supported path rather than inventing a separate Reel row.
- Chat messages support text/media attachments; the app already has local emoji stickers sent as ordinary text message bodies. A categorized, keyword-searchable local sticker catalogue has been added. This is not an external GIF provider or a downloadable sticker-pack service.

## Live schema findings and missing contracts

| Planned feature | Current database support observed | What is still required before a real implementation |
|---|---|---|
| Composer text backgrounds | `posts.content` is text; no background/style field | Versioned style metadata and server validation; client must preserve original text and accessibility |
| Feelings / activities | No corresponding post field/table/RPC found | Structured activity type/catalogue, optional entity reference, privacy and moderation |
| Tag people | No post-tag/mention table or RPC found | Authorized user tagging, notification rules, removal/edit behavior and privacy filtering |
| Check-ins / locations | No post location/check-in table or RPC found | Explicit location permission, safe place lookup, location visibility controls and deletion |
| Scheduled posts | No `scheduled_posts` table or schedule/publish worker RPC found | Schedule state/timezone, edit/cancel RPCs, idempotent worker and privacy validation at publish time |
| Nested comments/replies | `post_comments.parent_comment_id` supports one-level replies; `nexo_posts_get_comments_threaded_cursor` pages root threads by `(created_at,id)` and returns active replies for selected roots | Live pagination acceptance, abuse/rate controls and admin dashboard UI remain open |
| Comment reactions | `post_comment_reactions` has one row per member/comment; authenticated-only toggle/summary RPCs enforce post visibility, serialize toggles, return aggregate counts plus the viewer's own reaction, and clean up rows after soft deletion; feed and Reels expose reactions | Live two-account execution and UI/device acceptance remain pending |
| Home feed pagination | Authenticated `nexo_posts_get_feed_cursor` provides timestamp/ID keysets for chronological scopes and favorite/feedback/relevance/timestamp/ID ordering plus a fixed ranking snapshot for Recommended; explicit has-more and next cursor are returned | Live two-account execution, interaction-change paging acceptance and current Android build/tests remain pending |
| Comment moderation reports | `content_reports.comment_id` links a report to a comment; authenticated report/withdraw RPCs enforce visibility, active content, no self-report and one report per member/comment; platform-admin-only listing/review RPCs are used by a Settings moderation panel that appears only after the server admin check | Live test execution and two-account/device report review acceptance remain open |
| Comment photo/video/GIF attachments | Private `nexo-comment-media` bucket, `post_comment_attachments` metadata table, authenticated registration/read RPCs, author/post visibility checks, Storage RLS, short-lived signed URLs and deletion cleanup queue; the existing five-minute service-role worker is deployed at v9. Android uses resumable chunked upload, bounded retry for transient I/O and retryable HTTP failures across posts/comments, Stories, Messenger attachments and conversation albums, and checks JPEG/PNG/WebP/GIF/MP4 file signatures before transfer | Live two-account/device acceptance, worker execution evidence and server-side content inspection remain open; Android supports up to four ordered attachments per comment, with a 25 MiB combined client selection budget |
| Story post sharing | `stories.shared_post_id` references the original post with `ON DELETE CASCADE`; `nexo_stories_create_post_share` validates source access, and `nexo_stories_can_view`/`nexo_stories_feed` recheck original visibility, blocks and profile/privacy rules before returning a preview | Two-account live acceptance and current Android build verification remain pending |
| Story reactions/replies | `story_reactions` stores one allowlisted reaction per member/story; `story_replies` stores private text replies. Authenticated RPCs re-check live story audience/block/expiry rules; only the owner and each sender can read replies. Reactions/replies notify the owner through `nexo_notifications_record` | Live two-account/notification delivery acceptance and current Android build remain pending; reply moderation and media replies remain open. Owner-only viewer-list access is implemented and tracked separately |
| Story Highlights | No dedicated Highlight collection/item tables or RPCs exist. A design contract specifies independent media copies, audience intersection, cover/order controls and retryable cleanup; see [STORY_HIGHLIGHTS_DESIGN.md](STORY_HIGHLIGHTS_DESIGN.md) | Blocked until migration-history drift is reconciled and the CLI-generated migration can be reviewed/replayed |
| Story viewer list | `nexo_stories_get_viewers` returns paginated viewer identities only to the authenticated story owner, after rechecking story visibility/expiry; the viewer dialog is owner-only | Backend RPC and two-account test source are implemented, including a one-row page-limit/offset assertion and non-owner denial; live two-account execution and current Android build remain pending. The viewer dialog has retryable initial/pagination states, retained-row recovery and non-owner UI suppression tests; UI execution remains pending CI/emulator availability |
| Story stickers/text overlays/media editing | Photo text/sticker overlays, center-crop presets, 90° rotation, EXIF normalization and Monochrome/Invert filters are rendered into a validated private JPEG derivative before upload; original picker file is unchanged. Video trim, centered aspect-ratio crop presets, Monochrome/Invert filters, Warm/Cool RGB channel-balance looks and brightness/contrast adjustments are exported through Media3 Transformer to a validated private MP4 derivative; original picker file is unchanged. Story strips and the viewer now show transient poster frames and in-app Media3 playback using the existing signed-media authorization; no editable overlay metadata or persistent thumbnail is stored on the server. | Photo editing, the listed video editing controls, client-side poster previews and in-app playback are implemented in source. Persistent server-side thumbnail/transcode processing and further creative effects remain open; current build and live upload/expiry acceptance are pending. |
| Group-chat polls | No poll, poll-option or vote table/RPC found | Group membership/role authorization, unique votes, close/edit rules and Realtime updates |
| Location sharing in chat | No conversation location-pin table/RPC found | Time-limited location payloads, user-controlled precision/expiry and safe map previews |
| Advanced Reels creator | Existing MP4 post path supports Create Reel, captions/audience, owner edit/delete and Media3 Transformer trim/crop/effect export with validated MP4 upload. The creator shows a local picker-URI preview; Reels playback uses the shared lifecycle-aware Media3 Compose player and waits for a rendered frame. | Persistent/custom server-generated thumbnails, licensed audio catalog/tracks, richer draft management, creator-side moderation/appeals and creator insights remain open. The current draft RPC surface is create/publish/discard only; `public.posts` direct privileges are revoked and there is no owner-scoped list/get/update-draft RPC, so the client must not query drafts directly. Current build and device playback acceptance are pending |

Client-side resumable uploads now use a shared bounded retry policy for transient network I/O and retryable HTTP responses (408, 429 and 5xx). Retries retain the same private object path and local file across attempts; permanent failures and coroutine cancellation are not retried. The same policy is used for the idempotent FCM device-registration upsert, which is keyed by the unchanged device token. This is transfer/registration resilience only, not a guarantee of server-side media scanning or automatic thumbnail/transcode generation.

Client-side video preview/playback is now unified without schema changes: `MediaMetadataRetriever` extracts best-effort transient poster frames from local content URIs and authorized short-lived signed URLs on the I/O dispatcher, with thumbnail dimensions capped at a 720-pixel longest edge; Media3 ExoPlayer renders through `media3-ui-compose` `ContentFrame` using a Compose `TextureView` surface, first-frame readiness, player error callbacks, lifecycle-aware pause/resume, mute/repeat and seek controls. Home post cards, profile media grids, Story strips/viewer/creator, Reels feed/creator/comments, Messenger attachments/shared media and conversation albums use these shared preview/player paths. Private object paths, signed URL policies and media upload contracts are unchanged. These in-memory posters are not persisted server thumbnails, so server-side thumbnail generation/transcoding remains open.

The current audit confirms `post_comment_reactions`, `post_comment_attachments` and `post_comment_media_cleanup_queue` now exist, and the private `nexo-comment-media` bucket is configured. The remaining table-name audit for `poll`, `story_reaction`, `story_reply`, `scheduled_post`, `checkin`, `location`, `mention`, `hashtag` and `post_tag` returned no matching public tables in the connected project. No production data or message content was read to establish that absence.

## Implementation order after migration tooling is available

1. **Post composition:** schema for activities, mentions, check-ins and scheduled publishing; then write/read RPCs, notifications, scheduling worker and privacy tests.
2. **Comments:** one-level parent/reply relationship, seven-reaction backend/client flow, private photo/video/GIF attachment lifecycle, root-thread cursor pagination, comment reporting and a platform-admin-only Settings moderation panel are implemented. The Android composer now supports up to four attachments per comment; the client caps their combined prepared size at 25 MiB to bound memory, while the server independently enforces the per-file 25 MiB limit and four-row maximum. Remaining work is abuse/rate controls and live acceptance.
3. **Stories:** post-share reference, reactions/replies, response notifications and owner-only viewer-list RPC are implemented in source/backend. Photo editing and video trim/crop are implemented in the Android source; remaining items are Story Highlights, richer media effects and live acceptance. Highlights design is documented; do not apply schema changes until migration-history reconciliation is complete.
4. **Chat extras:** group polls and location pins with clear expiry, member permissions and Realtime lifecycle.
5. **Reels:** keep the current MP4-post compatibility path; add custom thumbnails, licensed audio/media processing, richer drafts and moderation only after their schema/provider dependencies are designed.

## Security and migration guardrails

- Do not create a client-only button that claims to persist a feature that the server cannot store.
- Do not add broad table privileges or weaken RLS to expose new rows. Define least-privilege RPCs with active-account, active-session/AAL, audience, block/restrict and membership checks.
- Do not let a scheduled worker publish content without re-checking the author's status, audience and current privacy restrictions at execution time.
- Story viewer identities and location content are sensitive: keep viewer lists owner-only and location sharing explicit, time-limited and revocable.
- Use the required Supabase migration-generation workflow before any schema change. The live Supabase project already contains objects that are not reconciled into tracked migration files; resolve that migration-history drift before extending social schema.
- Test every new contract with owner, friend, non-friend, blocked, restricted, removed group member and expired/deleted-content cases where relevant.

## Current source work that can proceed without schema changes

The following Home feed capabilities are already present in Android source and are not outstanding implementation tasks:

- Home-feed optimistic reactions and comments, with per-post in-flight guards, conditional rollback that preserves newer server state, authoritative reaction counts from the RPC, and server-confirmed comment-count retention. Pure-state regression coverage is in `NexoFeedOptimisticStateTest.kt`.
- Visible “Why this post?” explanation using the existing recommendation-reason field and feed-preference actions in `LiveFeedScreen.kt`.

Remaining no-schema implementation/acceptance work:

- Story media authorization/loading runs independently of best-effort view tracking; verify media load/retry and view-recording behavior on device.
- Searchable local sticker collections using the current text-message transport; complete device acceptance.
- Basic Create Reel flow using an MP4 post attachment, selected audience and the existing draft/publish RPCs; complete device acceptance.

Profile timeline, Photos/Videos gallery and Reels pagination were also hardened on 9 December 2026: client page offsets now advance by raw server rows while stable IDs de-duplicate overlapping cards. This reused existing authorized RPCs and did not alter backend contracts or privacy rules. JVM and Compose regression sources are present; run them against the current source before marking the implementation CI-verified.


## Story Highlights design and migration gate

The first-release design is documented in [STORY_HIGHLIGHTS_DESIGN.md](STORY_HIGHLIGHTS_DESIGN.md). It preserves 24-hour Story expiry by copying eligible media into independent private Highlight objects, retains the source Story audience as a second authorization boundary, and queues removed Highlight media for retryable cleanup. No Story Highlights schema or Android UI has been implemented yet.

On 5 December 2026, the connected project and repository each reported 110 migration entries. A normalized feature-name comparison maps 109 live records to tracked SQL sources; one tracked file (posts_foundation) has no live-name match and one live record (nexo_call_lifecycle_reliability, version 20261202052806) has no tracked source. Only 35 entries match both the exact 14-digit version and migration name; 74 mapped migrations have version/name timestamp drift. The inbox-summary source was recovered as supabase/migrations/20261201175904_nexo_messaging_inbox_summaries.sql. See [MIGRATION_RECONCILIATION.csv](MIGRATION_RECONCILIATION.csv) for the per-file mapping. Reconcile this history before extending the social schema.

## 7 December 2026 — live schema and migration-history refresh

- Read-only column inspection of `post_attachments`, `stories` and `posts` confirms there is no thumbnail path, thumbnail metadata or thumbnail relationship field. A separate public table with `thumbnail` in its name was not found.
- The existing `nexo-post-media` and `nexo-story-media` Storage buckets remain private. The bucket audit found no dedicated media-thumbnail bucket; no bucket, policy, row or object was created or changed.
- Migration ledger: 112 live rows, compared with 113 checked-in SQL files. 111 live rows map to tracked source by canonical migration name (35 exact version/name matches; 76 version-drift matches). One live-only `nexo_call_lifecycle_reliability` row has no tracked source file. The tracked `20261201120000_posts_foundation.sql` has no live ledger row. `20261207090000_nexo_friend_request_group_invitation_push.sql` is present in Git but not applied to the live ledger.
- The social-feed/profile-media migration is mapped by its canonical name even though the live ledger stores its timestamp at the end of the migration name and uses a different version. The CSV records the actual live name/version rather than treating the filename timestamp as proof of an exact match.
- **No schema migration or Storage change was deployed.** New server-side thumbnail metadata, storage policies, or server inspection work remains blocked until the call-lifecycle source and posts-foundation status are reconciled and the pending migration is tested in a non-production environment.

The current audit confirms `post_comment_reactions`, `post_comment_attachments` and `post_comment_media_cleanup_queue` now exist, and the private `nexo-comment-media` bucket is configured. The remaining table-name audit for `poll`, `story_reaction`, `story_reply`, `scheduled_post`, `checkin`, `location`, `mention`, `hashtag` and `post_tag` returned no matching public tables in the connected project. No production data or message content was read to establish that absence.

## Implementation order after migration tooling is available

1. **Post composition:** schema for activities, mentions, check-ins and scheduled publishing; then write/read RPCs, notifications, scheduling worker and privacy tests.
2. **Comments:** one-level parent/reply relationship, seven-reaction backend/client flow, private photo/video/GIF attachment lifecycle, root-thread cursor pagination, comment reporting and a platform-admin-only Settings moderation panel are implemented. The Android composer now supports up to four attachments per comment; the client caps their combined prepared size at 25 MiB to bound memory, while the server independently enforces the per-file 25 MiB limit and four-row maximum. Remaining work is abuse/rate controls and live acceptance.
3. **Stories:** post-share reference, reactions/replies, response notifications and owner-only viewer-list RPC are implemented in source/backend. Photo editing and video trim/crop are implemented in the Android source; remaining items are Story Highlights, richer media effects and live acceptance. Highlights design is documented; do not apply schema changes until migration-history reconciliation is complete.
4. **Chat extras:** group polls and location pins with clear expiry, member permissions and Realtime lifecycle.
5. **Reels:** keep the current MP4-post compatibility path; add custom thumbnails, licensed audio/media processing, richer drafts and moderation only after their schema/provider dependencies are designed.

## Security and migration guardrails

- Do not create a client-only button that claims to persist a feature that the server cannot store.
- Do not add broad table privileges or weaken RLS to expose new rows. Define least-privilege RPCs with active-account, active-session/AAL, audience, block/restrict and membership checks.
- Do not let a scheduled worker publish content without re-checking the author's status, audience and current privacy restrictions at execution time.
- Story viewer identities and location content are sensitive: keep viewer lists owner-only and location sharing explicit, time-limited and revocable.
- Use the required Supabase migration-generation workflow before any schema change. The live Supabase project already contains objects that are not reconciled into tracked migration files; resolve that migration-history drift before extending social schema.
- Test every new contract with owner, friend, non-friend, blocked, restricted, removed group member and expired/deleted-content cases where relevant.

## Current source work that can proceed without schema changes

- Home-feed optimistic reactions/comments with conditional rollback and authoritative server reconciliation.
- Visible “Why this post?” explanation using the existing recommendation-reason field and preference controls.
- Story media authorization/loading is independent of best-effort view tracking (with regression coverage in `NexoStoriesUiTest.kt`); device acceptance remains open.
- Searchable local sticker collections using the current text-message transport.
- Basic Create Reel flow using an MP4 post attachment, selected audience and the existing draft/publish RPCs.


## Story Highlights design and migration gate

The first-release design is documented in [STORY_HIGHLIGHTS_DESIGN.md](STORY_HIGHLIGHTS_DESIGN.md). It preserves 24-hour Story expiry by copying eligible media into independent private Highlight objects, retains the source Story audience as a second authorization boundary, and queues removed Highlight media for retryable cleanup. No Story Highlights schema or Android UI has been implemented yet.

On 5 December 2026, the connected project and repository each reported 110 migration entries. A normalized feature-name comparison maps 109 live records to tracked SQL sources; one tracked file (posts_foundation) has no live-name match and one live record (nexo_call_lifecycle_reliability, version 20261202052806) has no tracked source. Only 35 entries match both the exact 14-digit version and migration name; 74 mapped migrations have version/name timestamp drift. The inbox-summary source was recovered as supabase/migrations/20261201175904_nexo_messaging_inbox_summaries.sql. See [MIGRATION_RECONCILIATION.csv](MIGRATION_RECONCILIATION.csv) for the per-file mapping. Reconcile this history before extending the social schema.

## 7 December 2026 — Reel creator roadmap dependency audit

- Confirmed the supported Reel draft RPC surface in `20261201160600_nexo_posts_media_attachments.sql` and `PostsRepository.kt`: `nexo_posts_create_draft`, `nexo_posts_publish_draft` and `nexo_posts_discard_draft`. No authenticated owner-scoped draft list/get/update RPC is present in the tracked migration set.
- The same posts-foundation migration revokes direct `public.posts` table privileges from `anon` and `authenticated`. The app must not discover draft rows through a direct PostgREST table query. A richer saved-draft manager needs a reviewed SECURITY DEFINER RPC that returns only the current owner's drafts and an explicit update/resume contract, after the migration-history reconciliation gate is cleared.
- Confirmed the media gap audit still finds no persistent thumbnail path/metadata contract on `posts` or `post_attachments`. Server-generated/custom thumbnails need an owner/viewer-authorized private-media contract and retention rules before implementation.
- Licensed audio tracks require a real provider contract and cleared usage rights; no local placeholder catalog or unlicensed media was added. Creator-side moderation/appeal is distinct from the existing platform-admin content-report queue and needs an authenticated author-scoped decision contract.
- No source/schema/Storage changes were made in this audit. The README and `FEATURE_SCHEMA_GAPS.md` now record the exact dependencies.


## 8 December 2026 — Discover search support boundary

- Expanded the Android Discover screen to switch between member search and public broadcast-channel search. Member results continue to use `nexo_discover_members`; public channels use the existing `nexo_channels_discover` RPC from `20261202104816_nexo_broadcast_channels.sql`.
- The channel RPC already enforces authenticated active-account access, only returns rows where `broadcast_channel_settings.is_public=true`, and excludes channels whose active publishers are blocked by the viewer. Discover does not query channel tables directly and does not surface private groups or subscriber identities.
- Added channel pagination through the RPC's existing `p_limit`/`p_offset` parameters, stable conversation-ID de-duplication, follow through `nexo_channels_join`, and open through the existing channel conversation UI. No backend change or new privilege was required.
- Posts, groups, Pages, Reels, Events, listings and hashtags remain outside unified Discover search: no matching viewer-authorized cross-entity search RPC was found in the tracked source audit. Do not substitute direct client table queries or loosen RLS. Revisit each only after migration reconciliation and an explicit per-content authorization contract.
- Current batch is source/test only. Gradle, JVM, Compose and two-account channel visibility tests remain pending in the owner's Codespaces/device environment.


### 27 December 2026 — Persistent post-thumbnail metadata foundation (draft)
- Extended the draft-only `post_attachments` contract with nullable thumbnail bucket/path/MIME/size/dimensions. The consistency constraint requires the private `nexo-post-media` bucket, an author/post-scoped `thumb_*` path, image MIME allowlisting, a 5 MiB maximum and bounded dimensions. A partial unique index prevents duplicate thumbnail object paths.
- Added `nexo_posts_get_attachment_thumbnails(uuid)`, a SECURITY DEFINER read RPC with an empty search path. It returns only populated thumbnail metadata for attachments whose parent post currently passes `nexo_posts_can_view_post`; EXECUTE is granted only to authenticated users.
- Added CI source guards for the metadata constraints, RPC visibility predicate and ACL. A transaction-local Supabase SQL preflight created the columns/index/function and checked the ACL, then rolled back.
- **Not deployed / no thumbnail objects generated.** The next implementation milestone is a trusted thumbnail generation/upload path plus client consumption using signed URLs. Existing private media access remains unchanged. The SQL preflight does not prove Storage object authorization or two-account PostgREST behavior.


### 27 December 2026 — Android post-thumbnail consumption (source checkpoint)
- Extended `NexoPostAttachment` with transient thumbnail URL/type/dimension fields and added a typed DTO for the visibility-gated `nexo_posts_get_attachment_thumbnails` RPC.
- `PostsRepository.loadPostAttachments` now loads and signs original media first, then requests thumbnail metadata, and signs only validated derivative rows returned by that authorized RPC. Thumbnail RPC/signing failures preserve the original signed media path; coroutine cancellation is still propagated.
- Added JVM tests for valid metadata mapping, missing metadata, wrong bucket, missing signed URL, mismatched attachment IDs, oversized derivatives and invalid dimensions.
- The RPC/migration is still draft-only and unapplied. Until deployed, its lookup fails closed to original media. This is client consumption/source work only; no thumbnail generation, Storage object creation, or runtime acceptance is claimed.
- Repository inspection found no existing image-processing runtime or dependency in Supabase Edge Functions. Do not describe Android-generated files as trusted server-generated derivatives. The server-side generation mechanism remains the next design/implementation gate.


### 27 December 2026 — Trusted post-thumbnail processor (draft, not deployed)
- Added `supabase/functions/nexo-post-thumbnail/index.ts` using the Supabase-documented WebAssembly `@imagemagick/magick-wasm` runtime (pinned to 0.0.47). The endpoint requires a valid JWT, verifies the current user and active session, requires an active account, and loads only an image attachment owned by that user and its active post.
- Processing is deliberately bounded to source files at or below 5 MiB, dimensions no larger than 8192 per edge and 8 million source pixels; generated JPEG output is capped at 480 px per edge and 5 MiB. Larger source files are skipped with a non-error response so original media remains usable.
- Added service-role-only `nexo_posts_register_attachment_thumbnail` in draft migration `20261227114000`. It derives author/post identity from the attachment row, accepts only active posts and registered JPEG derivatives, verifies the private Storage object exists, and denies PUBLIC/anon/authenticated EXECUTE.
- Updated the deleted-post cleanup worker to remove derivative objects before deleting attachment metadata, and added Python/Deno CI guards for the registration ACL, processing limits, fixed author/post path, cleanup linkage and helper bounds.
- A transaction-local SQL preflight applied all three draft thumbnail migrations in one transaction and rolled back. The observed ACL was service_role EXECUTE=true, authenticated=false, anon=false, PUBLIC=false; the six metadata columns and read RPC existed inside the transaction. This is not an isolated replay, Edge Function runtime test, or production deployment.
- **Not deployed / no production migration or Storage object changed.** The Edge Function still needs a real Edge Runtime/WASM execution test, and deployment must wait until the forward migrations are isolated-replay validated. The Android client currently preserves original-media fallback; no automatic generation invocation is wired until the server function and migrations are deployed.


### 27 December 2026 — Feed thumbnail rendering
- Both Home feed photo layouts now prefer `thumbnailSignedUrl` when the visibility-gated thumbnail RPC returns a valid derivative; they fall back to the existing original signed URL otherwise.
- Opening a photo still requires and uses the original signed URL, so the full-resolution viewer path is unchanged. Video poster/playback behavior is unchanged.
- The thumbnail read RPC is still unapplied, so production currently displays original media. This source path becomes active only after the metadata/read migrations and server processor are deployed.


### 27 December 2026 — Thumbnail Storage authorization and cleanup dependency
- Read-only inspection of the live Storage policy showed `Members view permitted post media` delegates to `private.nexo_posts_can_view_media(name)`, and the helper originally matched only `post_attachments.storage_path`. The new client-side thumbnail signing flow would therefore have failed Storage SELECT authorization even though the metadata RPC returned an authorized path.
- Added draft migration `20261227115000_nexo_posts_thumbnail_storage_visibility.sql` to extend that same private SECURITY DEFINER helper to match either the original path or the registered thumbnail path, while applying the unchanged `public.nexo_posts_can_view_post(a.post_id)` visibility gate. The existing Storage policy, schema grants and helper ACL are not replaced or broadened.
- A transaction-local preflight ran all four thumbnail migrations in order and rolled back. It confirmed service_role-only registration EXECUTE, authenticated access to the private helper required by the existing Storage policy, private-schema USAGE, thumbnail path matching in the helper and the visibility-gated read RPC. This is SQL preflight evidence, not isolated replay or Storage API/two-account runtime acceptance.
- Deleted-post cleanup now removes both original and thumbnail object paths before attachment metadata deletion. All four migrations remain unapplied and no Storage policy/object or production schema was changed.


### 27 December 2026 — Thumbnail processing memory hardening
- Reduced the maximum decoded source budget from 16 to 8 megapixels while retaining the 8192-pixel per-edge ceiling and 5 MiB compressed-source cap.
- The Edge Function now calls Supabase Storage `info(path)` before downloading the original, checks the authoritative object size against both the 5 MiB processing cap and registered attachment size, then verifies the downloaded Blob size matches. Existing-thumbnail detection also uses `info` rather than downloading the derivative.
- This prevents a client-supplied attachment size from causing an oversized object download before the processing cap is enforced. A CI ImageMagick WASM runtime smoke test is now required before deployment; no deployment is claimed.


### 27 December 2026 — Compose build blocker found and fixed
- CI `#2375` passed the new Edge Function `deno check`, thumbnail bounds tests, existing Edge Function tests, destructive-test safety and live Supabase security/two-account integration steps.
- Android Kotlin compilation then failed at the pre-existing reaction-menu `AnimatedVisibility` call nested in a `Row`/ `Box` scope. Changed it to the explicit `this@Row.AnimatedVisibility` receiver, matching the compiler's DSL-scope diagnostic. The fix awaits a fresh Android compile/CI run.
