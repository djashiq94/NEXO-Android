# Facebook-inspired Home and Profile — Acceptance Checklist

Updated: 9 December 2026 — profile, gallery and Reels pagination hardening (source; fresh build pending)  
Repository: `djashiq94/NEXO-Android`  
Branch: `main`

This checklist separates source implementation, CI compilation, backend authorization review and physical-device acceptance. A green Android build is not evidence that a user workflow or a two-account privacy boundary has passed on a device.

## Status key

- **Implemented** — source/UI or backend work exists in `main`.
- **CI verified** — included in a successful Android workflow build.
- **Backend reviewed** — relevant live RPC grants, RLS, audience checks or Storage authorization were inspected or queried.
- **Device pending** — must still be exercised on physical devices; not inferred from CI.

## Feature acceptance matrix

| Area | Source implementation | CI baseline | Backend review | Device acceptance |
|---|---|---|---|---|
| Own profile header, cover/avatar, introduction and counts | Implemented | #693 baseline | Profile-count and profile visibility RPCs reviewed earlier | Pending |
| Other-member profile, relationship actions and privacy-filtered sections | Implemented | #693 baseline | Member-profile RPC and block/audience checks reviewed earlier | Pending |
| Profile Posts timeline, pagination and shared post card | Implemented; server-row offset and overlapping-page de-duplication added with JVM/Compose regression sources | #693 baseline (new pagination change not yet built) | Existing post audience and block checks in profile RPC; unchanged | Pending |
| Profile Photos gallery | Implemented; thumbnail loading/error fallback plus server-row offset and attachment-ID de-duplication added | #693 baseline (new pagination change not yet built) | Member-media RPC authorizes before signing URLs; unchanged | Pending |
| Standalone profile Albums | Implemented | #667+ CI history | Private bucket, RLS and audience RPCs reviewed | Pending |
| Curated Featured profile items | Implemented | #654+ CI history | Source-item audience and block checks reviewed | Pending |
| Home For You / Latest / Friends / Following / Favorites | Implemented | #699 CI verified | Live feed RPCs checked; filtered pagination scans additional source batches; page 1/2 query returned no overlap in current small dataset | Pending |
| Feed Favorites / Show more / Show less / Hide / 30-day Snooze / Reset | Implemented | #699 CI verified | RLS on preference tables; no direct API table grants; authenticated-only RPCs | Pending |
| Recommendation explanations and chronological alternatives | Implemented | #670+ CI history | Authenticated-only RPC, active-profile and post-visibility checks | Pending |
| Text/photo/video posts, audiences and edit/delete | Implemented | #667+ CI history | Existing post authorization helpers and media URL checks | Pending |
| Seven reactions and comments | Implemented | #667+ CI history | Authenticated RPCs and post audience checks | Pending |
| Share to conversation and attributed repost | Implemented | #627+ CI history | Original audience remains authoritative; repost interactions use recursive authorization | Pending |
| Unified image/video viewer | Implemented; retry, image loading state, bounded pan and zoom refinements in latest source | #698 pending | Signed URLs supplied only after post/media authorization | Pending |
| Multi-image feed grid and image placeholders | Implemented | #698 pending | Reuses existing post-media authorization | Pending |
| Stories and notification-to-post navigation | Implemented | #596+ CI history | Existing audience and notification checks | Pending |
| Short-video vertical feed and reporting | Implemented; server-row offset and video-attachment-ID de-duplication added | #667+ CI history (new pagination change not yet built) | Scoped feed and authenticated report submission/review; unchanged | Pending |

## Two-account device test plan

Use two ordinary test accounts on separate devices. Do not use platform-admin privileges for ordinary-user checks.

### Profiles and relationships

- [ ] Open own profile; edit profile details and cover/avatar; confirm changes persist after app restart.
- [ ] Open the other account's profile; test friend request send, accept, reject, cancel, unfriend, follow/unfollow and message navigation.
- [ ] Load multiple pages on own and other-member timelines; verify pinned-post ordering, overlapping-page de-duplication, retry at the same offset, and no gaps/duplicates across more than 20 posts.
- [ ] Load overlapping pages in profile Photos/Videos and Reels; confirm server offsets advance by rows returned, media/attachment IDs are unique, and a failed page retries at the same offset.
- [ ] Test Public, Friends and Only me profile visibility.
- [ ] Test friend-list and follower/following-list visibility settings.
- [ ] Test discovery/name/username visibility settings.
- [ ] Block in both directions; confirm profile, post and media access follows the block rules. Unblock and confirm the allowed content returns.
- [ ] Test restricted-member behavior separately from blocking.

### Home feed and post privacy

- [ ] Publish text-only, one-photo, multi-photo and MP4 posts using each supported audience: Public, Friends, Followers and Only me.
- [ ] Confirm the second account sees only posts it is authorized to see.
- [ ] Confirm Latest is chronological; Friends and Following contain only the intended relationship scope; Favorites contains only favorited authors' visible posts.
- [ ] Add/remove a member from Favorites and confirm the feed updates immediately and persists after restart.
- [ ] Hide a post; confirm it disappears from all feed scopes.
- [ ] Select Show more and Show less; confirm the preference persists and is reflected in the explanation/ranking.
- [ ] Snooze a member; confirm their posts disappear from all feed scopes and return after expiry or reset.
- [ ] Reset feed preferences; confirm only Favorites, feedback and snoozes are cleared, without changing posts, friendships or follows.
- [ ] Test pagination with more than 50 eligible posts and with hidden/snoozed posts mixed into the source timeline; confirm no duplicates or missing eligible posts between pages.
- [ ] Test all seven reactions, comment add/edit/delete permissions, post edit/delete ownership and refresh.

### Media, sharing and short videos

- [ ] Open images from Home and profile Photos; test loading, retry, pinch zoom, pan, reset-to-fit and close/reopen.
- [ ] Open videos; test playback controls, pause/resume, retry, close/reopen and lifecycle interruption.
- [ ] Test slow/interrupted networks and expired signed media URLs.
- [ ] Share a post to a direct chat and group chat; open the original post from the preview.
- [ ] Repost with and without commentary; confirm attribution and duplicate prevention.
- [ ] Change the original post audience or block the source author; confirm repost previews and media stop exposing inaccessible content.
- [ ] Test Albums create/edit/audience/cover/upload/reorder/remove and Featured add/remove/reorder with two accounts.
- [ ] Test the vertical Reels feed: active-page playback, mute, scroll cleanup, reactions, comments, share, repost and report.

### Visual, navigation and accessibility

- [ ] Test small and large phone screens, portrait/landscape and system font scaling.
- [ ] Test light and dark themes.
- [ ] Check tap targets, screen-reader labels, focus order, loading/error/empty states and overflow menus.
- [ ] Open a post from a notification; verify correct deep link, scroll target and return navigation.
- [ ] Verify app state after background/foreground, process recreation and sign-out/sign-in.

## Backend and security review notes

- Feed preference tables `feed_member_favorites`, `feed_post_feedback` and `feed_member_snoozes` have RLS enabled and no direct anon/authenticated table privileges. Client actions use authenticated RPCs.
- Feed RPCs and their internal base RPCs use SECURITY DEFINER with an empty search path. Internal base functions are not executable by anon/authenticated roles; exposed feed RPCs are authenticated-only.
- The diagnostic audit trigger function `nexo_capture_diagnostic_audit()` is no longer executable by PUBLIC, anon or authenticated roles. Its existing row triggers remain enabled; a rollback-only transaction verified that a profile update still writes the metadata audit row.
- The Supabase Security Advisor no longer reports the anon-executable diagnostic trigger function. It still reports leaked-password protection disabled and many authenticated SECURITY DEFINER functions; those are mostly intentional API RPCs but require per-function authorization review rather than blanket revocation.
- Forty RLS-enabled tables have no policies. A live privilege query returned no anon/authenticated SELECT/INSERT/UPDATE/DELETE grants on those no-policy tables, so they remain inaccessible through direct table API access.
- Performance Advisor still reports RLS init-plan opportunities, one duplicate index and unindexed foreign keys. Avoid adding indexes or changing policies without checking actual query plans and table usage.

## Known external/configuration follow-up

Supabase Auth's leaked-password protection is disabled in the project-level Auth configuration. The available project tools do not expose that setting; it must be enabled in the Supabase Dashboard's Auth password/security settings. This is separate from the Android password-strength validation.

## Verification boundary

No physical-device or two-account runtime test has been performed by this implementation pass. The user plans to test after the planned source/backend work is finished. Keep every device-pending item unchecked until actually exercised and recorded.
