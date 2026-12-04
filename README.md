# NEXO — Your World. Your People.

Android-first community platform built with Kotlin, Jetpack Compose and Supabase.

| Item | Current value |
|---|---|
| Android package | `com.nexo.community` |
| Android SDK | compile 37 / target 35; minimum 26 |
| App version | `0.2.3+705` (versionCode 705; Facebook-style Stories cards; CI and all four ABI updater publications passed) |
| Language / UI | Kotlin 2.x project, Jetpack Compose, Material 3 |
| Backend | Supabase (Postgres, Auth, Storage, Realtime, Edge Functions) |
| Firebase | Firebase Cloud Messaging integration with queued server delivery, multi-device registration, and device unregistration before sign-out |
| Development branch | `main` (only active development branch) |
| Build validation | GitHub Actions — Android debug APK |

## Development rules

1. `main` is the only active development branch. Commit all future code, migrations, workflow and README changes directly to `main`; do not create feature branches or PRs unless the user explicitly changes this policy.
2. Work in **large, coordinated implementation batches**. Combine related screens, repositories, models, navigation and tests into a coherent feature/module batch; do not split obvious related work into tiny sequential commits or stop after each isolated visual tweak. Run CI at meaningful integration milestones and before declaring a batch complete.
3. Do not call a task complete until the relevant build is green and its database/API behavior has been verified where possible.
4. Inspect the current source, live Supabase schema, RLS, grants, functions and storage policies before changing a feature.
5. Preserve existing functionality. Prefer focused patches over replacing whole files or modules.
6. Reuse existing tables, RPCs, buckets and Edge Functions when they satisfy the requirement. Do not create duplicate infrastructure.
7. Keep database migrations in source control and reconcile migration history with the live database before further schema changes.
8. Never put Supabase service-role/secret keys or other credentials in Android code, Git, logs or documentation.
9. Do not weaken RLS or broaden table grants just to make a client request work. Audit authorization at the database boundary.
10. **After every successful GitHub Actions workflow build, update this README before moving to the next implementation step.** Record the workflow run number and result, commit/branch, app version, every change/addition included in that build, migrations/backend changes and verification evidence, known limitations, runtime tests still pending, and the complete remaining/future plan. Never label planned or unverified work as completed. If a build fails, record the failure and fix; do not publish a success entry.

## Autonomous continuation policy — mandatory for every new chat

**The README is the persistent handoff and source of truth.** The owner has explicitly instructed that NEXO implementation must continue autonomously across chat restarts. Do not ask the owner what to do next, ask for permission to begin the next planned task, or wait for approval between implementation batches.

At the start of every new NEXO work session:

1. Read this README from the beginning, including the latest build/CI entries, the full-app redesign roadmap, progress matrix, current implementation notes and remaining work. Do not rely on a short conversation summary or assume the last chat's plan is still current.
2. Read the latest Master Development Report and relevant prior NEXO development conversations when those records are retrievable. Search the available conversation/file history for the latest report and relevant original decisions, source changes, migrations, errors, fixes and test evidence. If an expected report or conversation is unavailable, state that limitation in the handoff and proceed using this README, the live repository and verified backend state; do not fabricate history or make the owner repeat known decisions.
3. Inspect the current main branch, recent commits, workflow status and the actual files relevant to the next unfinished work. Reconcile this evidence with the README before editing. The repository and live backend state take precedence over stale notes.
4. Find the **first unfinished or incomplete item** in the roadmap/progress matrix and continue implementation automatically. If that item is blocked by a real dependency, document the blocker and advance other independent planned work rather than stopping to ask what comes next.
5. Continue through the remaining roadmap until all planned implementation work is complete. The owner intends to perform one consolidated device/runtime test round after the implementation pass; do not interrupt the work to request intermediate testing or approval. Maintain a clear final list of tests that only the owner/device can perform.
6. Do not ask “Next?”, “Should I continue?”, or “May I implement this?”. The standing instruction is to proceed without additional permission. Ask a question only if a genuinely indispensable product decision cannot be safely inferred from the existing requirements, README, source or backend—and first complete all independent work that does not depend on that answer.

### Batch implementation strategy

- Implement **complete, coordinated feature batches**, not one tiny screen adjustment or one file at a time. A batch should cover the connected UI, navigation, state, repository/API integration, models and backend/migration work needed for a coherent user-facing capability.
- For the Facebook-inspired redesign, finish each module to a cohesive, usable standard across its related screens and entry points. Keep the global design system and navigation consistent across Home/feed, Profiles/Friends, Search/Discovery, Stories/Videos, Messaging, Groups, Notifications, Events, Saved/Memories/Media, Settings/Privacy, Creator/Admin and onboarding.
- Before a batch, inspect all affected source files and the current database/API contracts. Reuse existing functionality and preserve data, routes, auth, persistent sessions, privacy, RLS, grants, storage policies, RPCs and Edge Functions. Do not replace or simplify working modules merely to make the redesign easier.
- If a capability needs backend support, inspect the live schema, migration ledger, RLS, grants, functions and storage policies first. Add a source-controlled migration and verify its authorization only when necessary. Never weaken security or expose private content to create visual parity.
- Keep changes grouped into a small number of meaningful commits per batch. Avoid rapid chains of trivial commits and redundant CI runs. Run the relevant Android GitHub Actions workflow at meaningful integration milestones and after the batch is ready; fix failures before proceeding to dependent work.
- It is acceptable to continue into the next independent batch while a previous CI run is in progress only when doing so does not make the source state ambiguous or invalidate the verification. Reconcile the exact commit and workflow result before marking work complete.
- Do not claim a feature is finished because its screen compiles. Track implementation, backend/security verification, CI, and physical-device/two-account acceptance separately. No fabricated data, dead controls, simulated success or unverified functionality.
- The owner will test the consolidated app after the planned implementation pass. Until then, continue source/backend/CI work autonomously and keep device-only checks explicitly pending.

### End-of-session handoff

Before ending a work session, update this README with: latest commit(s), exact workflow run and status, published app version if verified, complete scope of the batch, migrations/backend/security evidence, failures and fixes, current blockers, first unfinished roadmap item, all remaining implementation work, and the consolidated device/two-account test checklist. If a workflow is still running, label it **in progress** and resume checking it in the next session; never report it as successful prematurely. A new chat must be able to continue directly from this document without asking the owner for the next stage.


### Facebook-style Stories cards — Build #705 — 4 December 2026

- Reworked the Home Stories strip into familiar vertical social-story cards: a dedicated Create Story tile, member story previews, story owner identity, viewed/unviewed ring treatment, and compact horizontal scrolling.
- Story image previews use the existing privacy-checked, short-lived signed media URL helper. Text and video stories retain their supported fallback presentation; tapping a card still opens the existing story viewer.
- Source commit: `707bdda10faf930020bc74a5e71a717607bcc929`.
- GitHub Actions [Build #705](https://github.com/djashiq94/NEXO-Android/actions/runs/47258034030) completed successfully. Kotlin diagnostics, Android XML validation, clean debug APK build, four ABI APK packages, Supabase in-app updater publication and latest.json manifest readback passed.
- App version: `0.2.3+705`, versionCode 705.
- APK sizes: arm64-v8a 39,955,850 bytes; armeabi-v7a 38,142,852 bytes; x86 39,874,652 bytes; x86_64 41,298,035 bytes.
- No backend schema or authorization changes. Device story creation, privacy, media preview, progression and viewer behavior remain pending the owner's consolidated runtime test.
- Next: complete the Home feed layout and post-card hierarchy, then redesign own and other-member profiles using the same familiar social-network conventions.

### Secondary navigation drawer — Build #704 — 4 December 2026

- Replaced the top-bar overflow dropdown with a Material 3 modal navigation drawer. It groups current destinations under Explore, Your Activity and Preferences; offers Discover, Broadcast channels, Notifications and Settings & privacy; and includes the light/dark appearance toggle.
- Drawer header uses the approved NEXO emblem and tagline. The five primary bottom destinations remain Home, Friends, Videos, Groups and Profile; Search, Messages and Notifications remain direct top-bar shortcuts.
- Corrected the Build #703 Scaffold trailing-content boundary issue in source commit `d3533b60a952f6324d0befae7805923a1d18db2a`.
- GitHub Actions [Build #704](https://github.com/djashiq94/NEXO-Android/actions/runs/47257470654) completed successfully. Kotlin diagnostics, clean Android debug APK build, four ABI packaging, Supabase in-app updater publication and manifest readback passed.
- App version: `0.2.3+704`, versionCode 704.
- APK sizes: arm64-v8a 39,953,546 bytes; armeabi-v7a 38,140,544 bytes; x86 39,872,344 bytes; x86_64 41,295,727 bytes.
- No backend or database changes. The drawer contains only existing functional destinations; Saved, Memories, Events, Creator Dashboard and Help & Support will be added as their screens are implemented.
- Device drawer gestures, dismissal, navigation, small-screen and theme runtime acceptance remain pending.

### Navigation drawer — Build #703 failure and correction — 4 December 2026

- Added a grouped modal secondary navigation drawer and replaced the top-bar overflow dropdown with a menu button. Existing destinations are Discover, Broadcast channels, Notifications and Settings & privacy; appearance switching is also available from the drawer. Primary five-tab navigation and direct top-bar Search/Messages/Notifications remain.
- Build #703 [did not pass](https://github.com/djashiq94/NEXO-Android/actions/runs/47257056043): Kotlin reported that the Scaffold content parameter was missing because the new drawer wrapper's closing brace was placed before Scaffold's trailing content lambda. The Kotlin source had no reported API/type mismatch; this was a Compose call-structure error.
- Corrected the wrapper boundary in source commit `d3533b60a952f6324d0befae7805923a1d18db2a`. Build #704 is the required re-verification; no success is claimed for #703.
- App version remains `0.2.3+702` until a complete build and updater publication succeeds.
- Runtime drawer gestures, back dismissal, destination selection, screen-size and theme behavior remain part of the owner’s consolidated device test.

### Home composer and post-card visual refinement — Build #702 — 4 December 2026

- Compact social-feed composer: "Create post" heading, reduced-height prompt, compact media selection, audience selector and publish action row.
- Existing media picker, 10-attachment selection limit, supported file validation, private upload/draft/publish sequence, audience choices, error handling and feed refresh logic were preserved.
- Home post cards now use tighter 12 dp corners and padding to reduce oversized rounded-card styling.
- Source commit: `74cbce994ac1eaf479f2fd8001d6658eca75618e`.
- GitHub Actions [Build #702](https://github.com/djashiq94/NEXO-Android/actions/runs/47256377119) completed successfully. Kotlin diagnostics, XML validation, clean Android debug build, four ABI APK packages and Supabase in-app updater publication/readback passed.
- App version: `0.2.3+702`, versionCode 702.
- Published APK sizes: arm64-v8a 39,950,714 bytes; armeabi-v7a 38,137,716 bytes; x86 39,869,516 bytes; x86_64 41,292,899 bytes.
- No backend schema or authorization changes were made. Physical-device visual, touch, media and multi-account acceptance remains pending.
- Next: implement the full secondary navigation drawer for existing destinations, then continue Home/Stories/friends/feed polish and profile consistency.

### UI redesign — first app-shell increment — Build #701 — 4 December 2026

- Owner-approved direction: the **entire NEXO app** is to follow Facebook-like information architecture, navigation, screen hierarchy and interaction patterns while retaining NEXO branding and original assets. The full multi-phase roadmap is documented above.
- MainActivity app shell: compact NEXO header; direct Search, Messages and Notifications shortcuts; five primary destinations Home, Friends, Videos, Groups and Profile; a more restrained light/dark social-surface color system.
- The five-item navigation is the primary route set; secondary destinations remain accessible through the header menu pending the full secondary navigation drawer implementation.
- Commit: `3be22197cdce4e763fd3b14dd3a369c2c29176aa`.
- GitHub Actions [Build #701](https://github.com/djashiq94/NEXO-Android/actions/runs/47255496576) completed successfully. Kotlin diagnostics, Android XML validation, debug APK build, four ABI APK packaging, and in-app updater publication/readback passed.
- App version: `0.2.3+701`, versionCode 701.
- This is the first shell increment only. Home composer/feed refinement, the complete secondary drawer and full-app screen redesign remain in progress/planned.
- Device-level navigation, responsive layout, light/dark and multi-account runtime acceptance remain pending.

## NEXO full-app redesign — Facebook-like experience (owner-approved, 4 December 2026)

**Product direction:** The entire NEXO app—not only Home and Profile—must feel as familiar, clear and easy to use as Facebook. Use Facebook as the product-wide usability reference for information architecture, navigation, screen hierarchy, interaction patterns and visual density. Preserve NEXO's own brand name, approved logo/emblem, original assets, community identity and blue/purple/teal palette. Do not use Facebook logos, trademarks, proprietary artwork or copy its source code.

This is a full-app redesign layered over the existing NEXO product. It is not a backend rewrite. Keep all existing accounts, data, tables, RPCs, storage buckets, Edge Functions, privacy decisions and authorization rules. Where a screen is already functional, redesign its presentation and interaction without removing its capability. A control must not be displayed as functional unless its action is implemented.

### Product-wide experience principles

- **Familiar social-network structure:** compact top app bar, direct access to search, messages and notifications, a clear five-item primary navigation, and a full secondary-destination drawer/menu.
- **Consistent visual language:** restrained surfaces, readable type hierarchy, predictable spacing, familiar icon placement, clear dividers, consistent card and sheet styles, and appropriately sized touch targets.
- **Fast and scannable:** compact headers and composers, clear content grouping, feed-first layouts, concise labels, progressive disclosure for secondary actions, and no unnecessary oversized cards.
- **Identity and continuity:** the same navigation model, back behavior, loading/error/empty states, menus, dialogs, profile identity and interaction conventions across all modules.
- **Inclusive and responsive:** Android small-screen support, accessibility labels, readable contrast, scalable text, keyboard-safe forms, and light/dark themes that respect device settings and the existing user override.
- **Privacy by default:** every redesigned screen continues to use the existing audience checks, signed media URLs, block/restrict rules, group membership rules, message permissions and backend authorization. Never reveal private content merely to make a screen look populated.
- **No fake parity:** identify unsupported capabilities honestly. Do not add dead buttons, pretend online indicators, sample user content in production, or claim runtime verification from a successful compile.

### Target app structure and navigation

**Primary navigation (five destinations):**
1. **Home** — personalized feed, Stories, composer, friends/online shortcuts and feed filters.
2. **Friends** — friend requests, suggestions/discovery, friend list and relationship management.
3. **Videos** — vertical short-video experience with For You/Friends/Following, creator links and content actions.
4. **Groups** — joined groups, discovery, invitations and group creation.
5. **Profile** — signed-in member profile, timeline, photos/albums, featured content and profile settings entry.

**Compact top app bar:** NEXO identity, Search, Messages and Notifications, with clear unread badges where supported. Search, messages and notifications remain one-tap destinations.

**Secondary navigation drawer/menu:** profile/account shortcuts; Creator Dashboard; Saved; Memories; Events; Pages/channels where already supported; Albums/media; Settings & Privacy; Help & Support; and administrative tools only for authorized platform administrators. Organize longer lists into labeled/expandable groups. Keep secondary destinations out of the five-item primary navigation.

### Full redesign work plan

| Phase | Screens / scope | Target experience and implementation work | Exit criteria |
|---|---|---|---|
| 0. Foundation and design system | Theme, typography, colors, shapes, spacing, shared controls, app shell | Establish reusable NEXO social design tokens and shared components; compact header; primary navigation; secondary drawer; consistent badges, cards, tabs, dialogs, sheets, buttons, empty/loading/error states. | Navigation destinations are correct; device theme/user override works; existing routes and state restoration remain intact; build green. |
| 1. Home and feed | Home, composer, Stories, friends/online strip, feed filters, post cards, comments, reactions, share/repost | Familiar feed hierarchy; compact "Create post" composer; horizontal Stories; quick friend entry; clear For You/Latest/Friends/Following/Favorites filters; readable post author/header/content/media/actions; accessible overflow menus and comment entry. | All existing post, media, audience, reaction, comment, share, repost, report and feed-preference behavior is preserved; build and backend checks pass. |
| 2. Profiles and relationships | Own profile, other-member profile, edit profile, friends/followers/following, requests, discovery | Familiar cover-photo/avatar identity block, name/bio, relationship/action buttons, profile tabs, timeline, photos/albums, featured content, mutual/social context only when authorized; consistent friend and follow flows. | Own/other profile privacy, audiences, relationship actions, media access and navigation remain enforced for two accounts. |
| 3. Search and discovery | Global search, people, posts, groups, content discovery | One consistent search entry point, categorized results, filters, recent searches only where supported, profile/post/group result cards, safe empty/error states. | Search routes to exact authorized result; no private profile/post/group data leakage. |
| 4. Stories and short videos | Story creation/viewer/archive if supported; Videos/Reels feed and creator pages | Familiar full-screen story progression and controls; clear story creation entry; vertical video paging, creator identity, reactions/comments/share/report and lifecycle-safe playback. | Media playback, expiration, audience rules, navigation and lifecycle verified; no autoplay outside intended active page. |
| 5. Messaging and calls | Inbox, message requests, direct/group conversations, attachments, shared albums, call entry/in-call screens | Messenger-inspired inbox and conversation hierarchy; clear composer, reply context, receipts, attachments, typing and conversation options; hide message actions until 500 ms long-press; contextual actions only when permitted. Preserve the existing call provider UI and security boundaries. | Existing message, request, block/restrict, disappearing-message, attachment and call behavior preserved; long-press/action permissions verified. E2EE remains unclaimed until independently implemented and audited. |
| 6. Groups and communities | Group discovery, group home, discussions, members, invites, admin/moderator tools | Familiar group cover/header, joined/member context, group feed, pinned/featured information where supported, member list, invitations and role-specific actions. | Membership, privacy, invite and role matrix remains enforced; unauthorized actions denied. |
| 7. Notifications and activity | Notification list, filters, unread state, preferences, deep links | Clear activity center with actor/context, grouping, unread styling, actionable deep links, preferences and quiet hours. | Every displayed notification opens the correct authorized target; badge/list/realtime/push behavior tested. |
| 8. Events and participation | Event discovery, event details, create/edit, invitees, RSVP, calendar/map | Familiar event cards and details with date/time/location, privacy, invitation and RSVP states. Reuse existing schema only if it meets requirements; review data model and authorization before any new migration. | Event lifecycle, audience and RSVP permissions pass end-to-end tests. |
| 9. Saved, memories and media | Saved content, Memories, Albums, photos/videos library | Dedicated saved-content list and memory surfaces; clear album/photo/video organization, ownership, audience and sharing. Do not imply a feature is active until its backend workflow exists. | All media remains owner/audience protected; deletion and storage cleanup are safe and tested. |
| 10. Settings, privacy and account | Settings hub, privacy shortcuts, account/security, notification preferences, blocked/restricted lists, sessions | Group settings by understandable categories; familiar switches and explanations; consistent forms and confirmation patterns; account/session controls and privacy shortcuts. | Every visible setting persists and is enforced by backend rules; no security weakening. |
| 11. Creator and platform administration | Creator Dashboard, content management, moderation/report review, admin dashboard | Role-aware dashboards and clear moderation queues, report details, review actions, audit history and platform configuration. Hide admin routes from ordinary members and enforce admin checks server-side. | Admin-only access verified; ordinary members denied; actions auditable. |
| 12. Onboarding and account flows | Welcome, sign-up, email verification, login, password reset, permissions | Consistent NEXO-branded, Facebook-familiar but original account flow; clear progress, validation, keyboard behavior, confirmation and recovery states. Preserve mandatory registration fields, email verification and persistent login. | Registration/auth/session rules unchanged; accessibility and error handling pass. |
| 13. Final consistency and release QA | Every screen and shared interaction | Apply common components and navigation; remove inconsistent layouts and duplicate entry points; check touch targets, accessibility, contrast, localization readiness, performance, crash handling and small-screen layouts. | Full screen-by-screen checklist, multi-account/device acceptance, green build and no unresolved critical/high security issue. |

### Implementation and verification rules

1. Follow the autonomous continuation policy above: resume from this README on every new chat and continue the first unfinished roadmap item without asking for the next stage or permission.
2. Work in large, coordinated batches that complete connected user-facing modules and their required integrations. Do not fragment related work into tiny commits or wait for the owner between batches.
3. Inspect all affected screens and their current repository/backend contracts before editing. Patch existing code; do not replace modules wholesale or remove working functionality without necessity.
4. Do not invent missing requirements or backend capabilities. If an existing destination is only partially implemented, record the gap and implement it against the existing security model.
5. Keep the app coherent and buildable. Run Android GitHub Actions at meaningful integration milestones and after each complete batch; avoid redundant builds for trivial intermediate edits.
6. After a successful workflow, update this README with the exact run number, commit, version, changes, verification evidence and remaining limitations before marking the batch complete or relying on it as verified.
7. Verify backend/RLS/RPC/storage behavior for any affected capability. Never weaken access controls to simplify UI.
8. Separate source implementation, CI compilation, backend authorization review and physical-device/two-account runtime acceptance. A green build is not a substitute for runtime testing.
9. The owner will perform one consolidated device test after the implementation pass; continue all independent implementation without requesting intermediate permission or testing. Record all unverified runtime checks for that final test round.

### Redesign progress

| Area | Status | Evidence / next action |
|---|---|---|
| Global visual direction and Facebook-like information architecture | **Approved** | Owner instruction 4 December 2026; NEXO branding must remain original. |
| Compact header and five-item primary navigation | **Implemented; CI passed** | Build #701, commit `3be22197cdce4e763fd3b14dd3a369c2c29176aa`; source change is an initial app-shell step, not the complete shell/drawer redesign. |
| Full secondary navigation drawer | **Implemented; CI passed** | Grouped modal drawer for existing Discover, Channels, Notifications and Settings routes; appearance toggle; Scaffold content boundary fixed and verified in Build #704. Device gesture/back behavior remains pending. |
| Home composer and feed card first visual refinement | **Implemented; CI passed** | Build #702; compact composer, one-to-four-line prompt, photo/video and audience controls, reduced card radius/spacing. Existing publishing and upload logic retained. Stories/friends strip and feed controls remain in the next Home pass. |
| Stories strip — vertical cards | **Implemented; CI passed** | Build #705, commit `707bdda10faf930020bc74a5e71a717607bcc929`; vertical preview cards, authorized signed image previews, text/video fallbacks, viewed-state ring and Create Story card. Device runtime acceptance remains pending. |
| Profile and relationship screen visual redesign | Planned | Preserve privacy-filtered profile APIs and all existing actions. |
| Search, messaging, groups, notifications, videos, events, saved/memories, settings, admin, onboarding | Planned | Redesign each complete module and its navigation, not just its landing screen. |
| Consolidated device/two-account acceptance | Pending owner test | Complete after the implementation pass; do not claim CI as device acceptance. |

## Current implementation
- Messaging inbox controls added in source: server-paged inbox/archive membership retrieval, per-member archive/unarchive and mark-unread RPCs, unread-marker persistence, and conversation/recent-message search. Build verification passed in #245; two-account runtime verification remains pending.

This is a live, incrementally developed application—not the original starter project. The list below reflects the source tree and live database inspection performed on 2 December 2026. A green compile is not proof that every flow has passed end-to-end runtime testing.

### Implemented in the current source

- Supabase authentication/session handling, email verification flow and password recovery UI.
- Persistent signed-in session handling; explicit logout returns the app to the signed-out flow.
- Profile and private-profile information repositories, profile/cover image upload paths, signed media URL helpers.
- Privacy settings UI and repository for profile visibility, date-of-birth visibility, friend-list visibility, online/last-active visibility, discovery toggles, friend-request permission and following permission.
- Discover/member lookup and friend/follow relationship operations (send, accept/reject, cancel, unfriend, follow/unfollow).
- Other-member profile view using a privacy-filtered backend RPC.
- Groups repository and UI: group creation/listing, invitations, accept/decline/revoke, member listing, role changes, member removal, leave group, invite policy and group avatar/profile operations.
- **Audio/video calling integration in progress:** Cloudflare RealtimeKit app `NEXO Community Calls` is connected (app ID `29abb298-410e-4765-b9f9-04d9dc7ca92a`). Migration `20261202040000_nexo_audio_video_calls.sql` creates `call_sessions` and `call_participants` with RLS; call writes remain server-side. Android uses `com.cloudflare.realtimekit:ui-android:3.2.0`; the chat screen includes audio/video call controls and incoming-call accept/decline UI, with participant tokens issued server-side. Incoming-call state is reconciled through Supabase Realtime and a five-second foreground refresh, so expired invitations and missed realtime updates do not leave stale prompts open. The Android RealtimeKit UI Kit supplies its built-in in-call microphone toggle, camera toggle, More menu and leave controls; its settings interface supports audio-device selection, while the Android Core SDK exposes local camera switching and device-selection APIs. NEXO retains the vendor UI rather than introducing a second custom media-control layer. Runtime permission handling now requests microphone access for audio calls and microphone plus camera access for video calls before creating or joining a call; already-granted permissions are respected, partial grants are checked against final OS permission state, and incoming-call prompts remain visible if permission is denied so the user can retry. The authenticated `nexo-call-session` Edge Function v9 is active with JWT verification. Atomic transition RPC `nexo_call_transition` serializes join, decline, cancel and end; the participant-leave RPC finalizes a group call when its last joined participant leaves. Both RPCs are service-role-only with hardened search paths. Incoming call push uses the existing FCM queue: `calls_enabled` defaults to true, the call Edge Function queues alerts for invitees, and push worker v7 applies preferences, invitation age, mute and quiet-hour rules with a 90-second FCM TTL. Cloudflare host preset and meeting creation disable recording, livestreaming, transcription and summaries. Durable provider cleanup is now added: migration `20261202064100_nexo_call_provider_cleanup_queue.sql` creates a private, service-role-only retry queue and a database trigger that transactionally enqueues every transition to ended/cancelled/declined/missed, including a backfill of existing terminal calls. Edge Function `nexo-call-cleanup-worker` v1 claims jobs with `FOR UPDATE SKIP LOCKED`, retries transient Cloudflare errors with backoff, treats already-missing meetings as cleaned, and records permanent failures after 12 attempts. Cron job `nexo-call-provider-cleanup-every-minute` is active and invokes the worker using the existing Vault-held project URL and service-role credential. Live inspection currently shows zero cleanup jobs at the time of verification, so no actual Cloudflare deactivation has yet been exercised by the worker. The Cloudflare credentials are stored as Supabase Edge Function secrets; their values are not readable for verification. GitHub Actions builds #367–#378 passed; permission-handling builds #379–#382 and the follow-up RealtimeKit/incoming-call builds #383–#385 completed successfully. RealtimeKit leave/end callbacks use an at-most-once guard. Two-account/device call flows, FCM background delivery, camera/microphone permission prompts, audio-device routing, camera switching, call quality and provider cleanup under real calls remain pending consolidated runtime testing. Direct calls are restricted to established friends; group calls are restricted to active conversation members.
- Messaging repository and UI with text/attachment support and message actions such as reactions, edit/delete, reply/forward, pin/star, search, reports and privacy controls. Read-receipt privacy is now configurable in Settings: members can hide their receipt rows from other conversation participants while internal read tracking remains active for unread counts and disappearing-message timers. The database enforces this at the `message_receipts` RLS boundary; default behavior remains enabled for existing and new members. Private Supabase Realtime typing broadcasts are implemented for direct and group conversations; group indicators track members independently and expire stale states. The inbox now loads each paginated page through one membership-scoped summary RPC that returns direct-peer IDs, group labels and the latest non-deleted/non-expired message preview, replacing per-conversation conversation/member/latest-message fetches. Peer names/photos still come from the existing friends result. Device-level two-account verification remains pending.
- Disappearing-message timers are implemented for direct and group conversations: Off, 24 hours, 7 days or 90 days. Either direct participant may change the setting; only group admins may change it. The timer starts on the first recipient read (for groups, the first recipient to read starts the shared message expiry). The existing `messages.expires_at` field is reused; no duplicate expiry column/table was added. Existing message-access and search checks hide messages after expiry. Expiry currently makes messages unavailable in the app; physical database/media cleanup is a separate retention task. Two-account device verification remains pending.
- Block/unblock foundation is implemented: members can block or unblock from another member's profile and manage their blocked list in Privacy Settings. The database enforces blocks across direct messaging, friend requests and follows; pending requests, existing friendships and follows between the pair are removed when a block is applied. Existing direct conversations and their messages are hidden for both users while blocked; shared group conversations remain unaffected. Two-account runtime verification remains pending.
- Restrict mode foundation is implemented: members can restrict/unrestrict from another member's profile and manage the restricted list in Privacy Settings. Restrict is directional and does not remove friendships or follows. Existing direct chats are moved into the restrictor's incoming Message Requests; future direct-chat attempts from the restricted member are routed to requests. Message sending and attachment upload remain gated while a request is pending/declined; accepting a request explicitly restores messaging. Block rules still take precedence. Two-account runtime verification remains pending.
- Notification preference repository and settings UI, including message/group/friend-request/reaction/comment preferences and quiet-hours schedule controls.
- Home connected to a Supabase-backed post feed: text/caption creation, visibility, load/refresh, reaction and delete. The app shell now uses a compact NEXO header with direct Search/Messages/Notifications shortcuts and five primary destinations (Home/Friends/Videos/Groups/Profile); this is the first shell increment, not completion of the full drawer redesign.
- Post comments support submission, paged retrieval, author-only editing, and soft deletion by either the comment author or parent-post author. Android exposes Edit/Delete from each eligible comment's overflow menu; comment deletion updates the feed count. Backend writes use authenticated RPCs and retain the comment row with status='deleted'.
- Post-media upload registration now performs best-effort deletion of a newly uploaded object if metadata registration fails. Storage RLS permits deletion only when the object belongs to the signed-in user and is not registered to any post; registered media remains protected by the existing author/post rule. The live helper and policy were deployed; runtime upload-failure testing remains pending.
- Post photo/video attachments implemented in source: a dedicated private `nexo-post-media` bucket, up to 10 JPEG/PNG/WebP images or MP4 videos per post (enforced by a database unique index), 25 MB per file, draft-to-publish flow, metadata registration RPCs and audience-checked signed media URLs. Two-account upload/view authorization testing remains pending; physical storage cleanup on post deletion and abandoned-upload cleanup are separate follow-up work.
- **Post editing implemented:** authors can edit an active post's text and audience (Public / Friends / Followers / Only me). The update RPC checks `auth.uid()` against the post author, rejects deleted/non-active posts and invalid audiences, allows media-only posts to retain an empty caption, and updates `updated_at`. Existing attachment rows and Storage objects are untouched by editing. Migration `20261202002000_nexo_posts_update_rpc.sql` is tracked and applied; Android repository/UI commits: `a753bf33f2763ff7aef8041b4c2955fa34c19060` and `6577f3ef6bee5d650cf1e329bd69213b4fcae400`. Build verification pending; two-account authorization testing remains part of consolidated acceptance.
- Presence lifecycle integration and Firebase Cloud Messaging device-token integration.

### Live Supabase inventory observed

- 36 tables in the `public` schema; all 34 have RLS enabled after the block/unblock foundation migration.
- The database contains profile/privacy, consent, friend/follow, messaging, call sessions/participants, groups/invitations, notification preferences, device/push queue, encryption, moderation/admin and post/comment/reaction tables.
- `posts`, `post_comments` and `post_reactions` existed and had zero rows at the time of inspection.
- Private buckets previously established for profile, group and message media: `nexo-profile-media`, `nexo-group-media`, `nexo-message-media`.
- Edge Functions currently identified: `nexo-registration-check`, `nexo-push-worker`, `nexo-message-expiry-worker`, and `nexo-call-session`. The call function is deployed with JWT verification. The owner reports the required Cloudflare credentials are saved as Edge Function secrets; secret values are intentionally not exposed in repository documentation.

### Messaging completion work — 2 December 2026

- **Read-receipt privacy:** migration `nexo_read_receipt_privacy` adds `message_privacy_settings.show_read_receipts` (default true), replaces the receipt SELECT policy so members who opt out have their receipt rows hidden from other participants, and adds an authenticated, active-profile-checked preference RPC. Android Settings now exposes a Read receipts switch. Internal receipt writes remain enabled so unread state and disappearing-message timing continue to work. Database migration applied; Android build #391/#392 and final README build #393 are being checked. Two-account behavior remains in the consolidated acceptance round.
- **Sticker support (initial built-in pack):** Chat composer now includes a 24-item Unicode emoji sticker picker. Selecting a sticker sends it through the existing authenticated text-message RPC; sticker messages render larger than ordinary text. This adds no database table, Storage bucket, or permission surface. Android source commit `9fbb33b9`; GitHub Actions build #415 passed (Kotlin compilation and APK packaging). This is the built-in emoji pack only; custom image/GIF sticker packs and sticker management are not claimed as implemented. The safe upload pipeline is now file-backed and resumable for chat attachments and shared-album media: Android copies picked content to a bounded temporary file using an 8 KiB buffer, then uploads from `File` through the Supabase Kotlin SDK resumable Storage API instead of loading the complete media payload into a `ByteArray`. Temporary files are deleted after the upload attempt, and a failed metadata-registration RPC triggers best-effort removal of the newly uploaded object. At the time of this historical implementation entry, the private message-media bucket and album limits were **10 MiB**. The file-backed resumable upload path was completed first; the later `20261202094050_nexo_messaging_upload_limit_50mb.sql` follow-up raises the aligned chat/album ceiling to 50 MiB after updating the bucket, server RPCs and table constraint. Android source commits from the original streaming work: `58ec2b8b`, `0bcac015`, `e0b3a614`, and `4a6e366b`. Build #413 passed, including Kotlin compilation and APK upload. Upload interruption/retry and two-account media access remain part of consolidated runtime acceptance. In-chat shared albums are implemented alongside the shared-media gallery. Chat themes are now implemented as per-member preferences: Default, Ocean, Forest, Sunset, Lavender and Midnight. The preference is stored on the signed-in member's conversation membership, so changing a theme does not change the other participant's appearance. The authenticated get/set RPCs verify active membership, validate the allowlist, use an empty `search_path`, and are not executable by `anon` or `PUBLIC`. Android exposes the picker in the conversation options menu and applies the selected palette to the chat canvas and message bubbles. Migration: `20261202130000_nexo_chat_theme_preferences.sql`; Android repository and UI commits: `ece23b3d` and `bd3a20f7`.

- **In-chat shared albums — backend and first Android UI implementation:** migration `20261202140000_nexo_conversation_shared_albums.sql` adds conversation-scoped albums and album items in private RPC-only tables. Authenticated RPCs enforce active conversation membership; uploads are restricted to the signed-in member's album path, media reads require active membership plus registered album-item metadata, and deletion is limited to the uploader while the album remains accessible. Supported media: JPEG, PNG, WebP, GIF and MP4. The initial 10 MiB cap was later raised to 50 MiB by migration `20261202094050_nexo_messaging_upload_limit_50mb.sql`, in step with the private bucket and registration RPC. Android now exposes Shared albums in conversation options, create/list album screens, album item listing, signed-URL opening, and media upload. Backend migration applied and catalog/policy privilege checks passed. Android build #407 and follow-up hardening build #408 both passed. Runtime/two-account acceptance testing remains deferred until the implementation phase is complete. Album deletion and bulk cleanup are intentionally not exposed until object cleanup can be guaranteed.

- **Not included in these four UI/features:** end-to-end encryption and multi-device key recovery remain a separate security architecture project; no E2EE claim is permitted until a reviewed protocol is integrated and verified.

### Important gaps / audit findings

- The README was still describing the original starter app and was materially stale; this document replaces that description.
- The recoverable historical Master Development Report is v1.1, but it is a summary rather than a verbatim archive of all 97 requested history items. The complete 200-question specification and 89-requirement list were not recovered in the available history search. Do not invent missing requirements; continue preserving every requirement that is available and reconcile the complete source documents if they are later supplied or found.
- The posts foundation migration file (`20261201120000_posts_foundation.sql`) is still absent from Supabase's migration ledger, although the live `posts`, `post_comments` and `post_reactions` columns, constraints, indexes and RLS state match the foundation file's intended objects. Treat those objects as an existing live baseline; do not reapply the foundation DDL or fabricate a history entry. This is documented historical migration drift. The comments-read migration is recorded as `20261201102602_nexo_posts_comments_read`.
- Supabase Security Advisor previously reported 84 authenticated-executable `SECURITY DEFINER` functions; the current live catalog contains 124 `SECURITY DEFINER` functions, of which 104 are executable by `authenticated`. A live privilege audit found **zero** `SECURITY DEFINER` functions executable by `anon` or `PUBLIC`. All 104 authenticated-executable functions have an explicit hardened `search_path` of either empty or `pg_catalog`; no other configured search path was found. The current live schema has 24 RLS-enabled tables with no policies. A fresh grant audit confirmed all 24 have no direct `anon` or `authenticated` SELECT/INSERT/UPDATE/DELETE privileges, so they are not directly exposed through table grants and are intended to be accessed only through explicitly granted RPCs or server-side workflows. Sampled friend-request, group-role, message-send/edit/delete, notification-preference and device-registration RPCs enforce caller identity plus sender/recipient ownership or active membership/admin checks. This is a catalog/grant audit plus sampled function review, not a blanket certification of every function body or authorization path. Do not blanket-revoke or add broad policies.
- Performance Advisor also reported RLS init-plan opportunities, unindexed foreign keys, a duplicate index and unused indexes. Do not drop indexes without workload evidence.
- Privacy settings currently expose a `custom` friend-list visibility value, but the app explicitly says custom audience management is not implemented.
- **Presence visibility fix applied and wired:** privacy settings store `public` / `friends` / `nobody`; the previous `nexo_presence_can_view` function checked `everyone`. The tracked migration `20261201104220_fix_presence_visibility_public.sql` now compares against `public`, retains the friend-only check, denies missing/unknown visibility, and grants execution only to `authenticated` (plus owner/service roles). Live `realtime.messages` policy inspection confirms that private `nexo:presence:<user-id>` presence subscriptions call `nexo_presence_can_view(..., 'online')`, and the publish policy calls `nexo_presence_can_publish(...)`. `PresenceRepository.observeOnlineStatus` subscribes to that private topic; `getLastActive` uses `nexo_presence_get_last_active`, which calls the same visibility check for `last_active`. The admin authorization helper was also inspected: it requires an active `nexo_platform_admins` row with role `admin` or `moderator` and an active profile. These are source/SQL authorization checks, not a substitute for two-account runtime verification; that test remains pending.
- **Encryption readiness audit (2 December 2026): E2EE is not implemented and must not be advertised or enabled.** Live Supabase has `user_encryption_keys`, `conversation_encryption_settings`, and `conversation_key_envelopes`, plus six `nexo_encryption_*` RPCs. All six RPCs are executable by `authenticated` only (not `anon` or `PUBLIC`) and use an empty `search_path`; their inspected bodies enforce authenticated identity and active conversation/device membership. However, the Android app has no encryption dependency, `MessagingRepository.kt` contains no encryption/key-envelope calls, and `messages.body` remains the ordinary text field with no dedicated ciphertext/payload field. The current schema therefore provides key-management groundwork only; it does not prove message content is encrypted end-to-end. The initial library feasibility review found two candidates with material caveats: [OpenMLS](https://github.com/openmls/openmls) implements the standardized MLS protocol and is MIT-licensed, but its own README classifies Android targets as built in CI but unsupported/not tested; integrating it would require a maintained Kotlin/JNI bridge and NEXO-specific delivery/state design. [Signal libsignal](https://github.com/signalapp/libsignal) provides the Signal protocol and Android artifacts, but its maintainers explicitly say use outside Signal is unsupported; its documented Android toolchain uses JDK 21 and the project is AGPLv3. Do not add either dependency yet. Complete a focused API, license, maintenance, Android ABI, and protocol-fit review before selecting one. Before implementation, select and review a maintained, audited protocol/library and define device identity, key verification, rotation/revocation, multi-device and group key distribution, recovery, attachment encryption, and compatibility with search/edit/forward/notifications. Do not roll a custom cryptographic protocol or switch the UI to “encrypted” until client-side encryption/decryption and these lifecycle paths are implemented and tested.
- The post feature currently supports text; post photo/video attachments, edit, share, reporting/moderation and a complete comment-management experience remain to be implemented or verified.
- Existing database rows are test data. Do not delete or modify user data during audits.

## Approved UI/UX direction — preserve this requirement

Approved by the owner on 1 December 2026, based on the two supplied screenshots. This is part of the existing NEXO scope; do not restart the app or replace its backend.

### Messenger-inspired conversation screen
- Follow familiar Messenger interaction patterns while retaining NEXO branding and accessibility.
- Keep message action controls hidden during normal viewing.
- A **500 ms press-and-hold** on an individual message reveals its contextual action menu.
- Show only permitted actions applicable to the selected message: Reply, React, Forward, Report, Delete and Pin, plus other existing supported actions.
- Keep reactions, reply context, delivery/read status, timestamps, attachments and composer clear.
- Preserve existing messaging, privacy, block/restrict/request rules, disappearing messages and backend authorization.
- Do not permanently display the Reply/Report/Forward/Delete/Pin action row beneath every message.

### Facebook-inspired main/home experience
- Use a familiar social-network home/feed layout with profile/account header, horizontally scrolling Stories/shortcuts, friends/online entry and a readable feed with post creation and photo/video content.
- Organize secondary destinations in a navigation drawer/menu, including Creator Dashboard, Saved, Memories, Help and Support, Settings and Privacy, and other already-approved sections.
- Use expandable menu groups where appropriate and keep core navigation easy to find.
- Support responsive layouts and existing device-following light/dark theme behavior.
- Facebook is a usability reference only. Keep NEXO's own logo, name, visual identity, colors and original assets; do not copy Facebook trademarks or proprietary assets.

### Implementation order and acceptance
1. Finish the already-approved messaging backend/features and required compile fixes.
2. Implement the 500 ms message long-press/context-menu interaction and Messenger-inspired conversation layout.
3. Redesign the Home/feed and navigation using the requirements above.
4. Apply shared visual components consistently without breaking existing functionality.
5. Verify long-press behavior, action permissions, navigation, feed rendering, light/dark mode and small-screen layouts; then complete consolidated multi-account runtime testing.

These are approved requirements, not optional suggestions. Update this section and roadmap status as work progresses. A green compile alone does not mean the redesign is complete.

## Master development roadmap

Work through one step at a time. At the end of each step: build, inspect the relevant database/API behavior, record test evidence, update this checklist, then proceed.

| Step | Scope | Exit criteria | Status |
|---|---|---|---|
| 1 | **Foundation verification and privacy/security audit** — reconcile source/history, verify auth/session, profile/privacy and relationship authorization; inspect grants/RLS and SECURITY DEFINER RPCs; verify current Groups/Messaging/Notifications/Posts wiring. | Baseline matrix, confirmed critical flows, prioritized security findings, no regressions; any fix gets a green build and verified SQL/API behavior. | **In progress** |
| 2 | **Finish core profile and social privacy** — custom friend-list audience if supported by the approved requirements/schema; profile/private-info edit and media behavior; relationship edge cases. | Every visible setting persists and is enforced for a second user, including denied cases. | Planned |
| 3 | **Complete Posts and Home Feed** — photo/video attachments with secure post-media storage, edit, share, full comment actions, reaction consistency, pagination/refresh and moderation/report hooks. | Two-account visibility tests; upload/view/delete authorization; feed/comment/reaction tests; approved Facebook-inspired Home/feed/navigation verified in light/dark mode; green build. | **In progress** |
| 4 | **Complete Groups** — verify create/invite/accept/decline/leave, roles, removal, avatar, privacy and group conversations against live backend. | Member/role matrix and two-account end-to-end tests; unauthorized actions denied. | Planned |
| 5 | **Complete Messaging** — validate delivery/read receipts, attachments, reactions, edit/delete, reply/forward, pins/stars, search, reports, mute/privacy and encryption state. | Two-account and multi-device tests; no cross-conversation data exposure; documented encryption limitations; approved Messenger-inspired chat layout and 500 ms long-press contextual menu verified. | **In progress** |
| 6 | **Notifications and presence** — verify FCM token lifecycle, push-worker delivery, preference filtering, quiet hours/timezones, mute settings and online/last-active privacy. | Device-token and delivery tests; every preference demonstrably affects delivery; presence respects visibility. | **In progress** |
| 7 | **Events and RSVP** — schema only after requirements and data model review; create/edit/delete, invitations, RSVP, calendar/map details and privacy. | End-to-end event lifecycle and access-control tests. | Planned |
| 8 | **Albums, memories and media library** — private storage, ownership, sharing/audience, upload lifecycle, metadata and deletion. | Two-account access tests and safe storage cleanup. | Planned |
| 9 | **Administration and moderation** — platform-admin authorization, reports, review actions, audit history, suspension/appeals and abuse controls. | Admin-only access proven; immutable/auditable actions; ordinary users denied. | Planned |
| 10 | **Hardening, QA and release readiness** — resolve security findings, performance/index review, accessibility, crash/error handling, backup/recovery, privacy/legal review, signing and release pipeline. | Release checklist passed; no unresolved critical/high security issues; signed release build verified. | Planned |

## Step 1 — active work checklist

- [x] Review the recoverable Master Development Report v1.1 summary and NEXO project decisions.
- [x] Inspect the current `main` tree, recent commits, Android build workflow and latest build result.
- [x] Inspect live public tables, RLS status, migration history and Security/Performance Advisor findings.
- [x] Inspect current privacy UI/repository and core profile policies/grants.
- [x] Reconcile the posts foundation migration against live columns, constraints, indexes and RLS; document the unrecorded historical baseline and do not reapply it.
- [x] Apply and track `20261201104220_fix_presence_visibility_public.sql`; verify the deployed function definition and migration ledger. Two-account online/last-active behavior test remains open.
- [x] Inspect platform-admin authorization helper and presence RPC/realtime-policy wiring; confirm private presence subscriptions enforce the online visibility check and last-active RPC enforces its own check.
- [x] Verify table grants and intentional no-policy tables: 24 RLS-enabled no-policy tables have no direct `anon` or `authenticated` table privileges; keep them RPC/server-only and do not add broad policies. Live function audit: 124 `SECURITY DEFINER` functions, 104 authenticated-executable, zero `anon`/`PUBLIC` executable, and all authenticated-executable functions use an explicit empty or `pg_catalog` search path. Function-body authorization review remains sampled, not exhaustive.
- [ ] Run a focused two-account acceptance test matrix for auth, profile/privacy, friend/follow, groups, messaging, notifications and posts (including `public` / `friends` / `nobody` online and last-active visibility).
- [ ] Fix only confirmed defects, one at a time, with a green Android build after each code increment.

## Build and test

Local debug build (Android SDK 35, JDK 17):

```bash
./gradlew assembleDebug
```

Debug APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions is the current build gate. Builds [#241](https://github.com/djashiq94/NEXO-Android/actions/runs/46681541631) and [#242](https://github.com/djashiq94/NEXO-Android/actions/runs/46681777575) completed successfully before the post-media work. Post-media Android source passed Build [#243](https://github.com/djashiq94/NEXO-Android/actions/runs/46687895479) on commit `8e5f53dd14fc58a192a4ec97d102ad8ca2358355`; the database-side 10-file limit migration is included in the next build.

Build #303 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46780355091) on commit `0a7e64e6f08990fd592111821cfb4f5e19b8878f` (contextual React action refinement).

Build #305 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46780955300) on commit `fe562eb57fb893698cb990cd4d5049644e00336a` (dismiss contextual actions after selection).

A successful Android build validates compilation and packaging; it does not replace device-level, multi-account, backend authorization, push-delivery or release-signing tests.

## Product decisions to preserve

- Product name: **NEXO**; tagline: **Your World. Your People.**
- Android-first delivery; current project is Kotlin + Jetpack Compose.
- Visual identity: blue `#356AE6`, purple `#7652D6`, teal `#16A6A1`; light/dark appearance follows device setting with user override.
- Official launcher emblem is the approved text-free blue/green/orange interconnected-people mark on a deep navy/blue background.
- Keep users signed in across app restarts until they explicitly log out.
- Registration requires first name, last name, international mobile number, date of birth, email and password; email confirmation is mandatory. Mobile OTP remains deferred.
- Duplicate email/mobile checks must be backed by server-side uniqueness safeguards; do not leak account-existence information unnecessarily.
- Use a single development branch, `main`, unless the owner explicitly changes this instruction.
- Preserve existing RLS, least-privilege grants and private media access; never expose service-role credentials in the Android app.

## Documentation status

This README is the current working roadmap and implementation ledger. Restrict foundation and messaging enforcement migrations are tracked in source control; Builds #239 and #240 were green. End-to-end two-account verification remains open. It is not a substitute for the missing verbatim 200-question specification, 89-requirement list or complete 97-item conversation archive. When those source artifacts are recovered, merge them into a traceable requirement-to-feature-to-test matrix without removing or silently changing existing decisions.

### Discreet Restrict behavior (approved 1 December 2026)
- Existing friends can message while restricted; messages remain in the normal conversation and contribute to the normal inbox unread count.
- Suppress message push notifications for the person who restricted the sender (no push sound or OS notification badge from that message). Do not suppress the message or inbox unread count.
- Sender receives no notice or Message Request status revealing Restrict.
- Unrestrict restores ordinary messaging immediately without a Message Request acceptance step.
- Restrict does not create/repurpose Message Requests. Genuine non-friend requests remain governed by existing privacy rules. Block still prevents messaging.
- Supabase migration: `20261201164809_nexo_discreet_restrict_friend_messaging.sql`. Two-account runtime verification remains required.


### Chat history pagination (1 December 2026)
- Chat history supports loading older messages in 100-message pages while preserving the current scroll position. Attachment, reaction, and receipt metadata is fetched for each older page.
- Older-page requests use a stable composite cursor (created_at, then message UUID) rather than a moving row offset. New messages arriving while the user pages backward therefore do not shift the historical page boundary, and messages with identical timestamps remain ordered deterministically.

### Animated GIF messages (1 December 2026)
- Chat image attachments now use Coil's GIF decoder module, so uploaded `image/gif` attachments render as animated images inside the conversation rather than as static first-frame previews.
- API 28+ uses Android's `ImageDecoderDecoder`; API 26–27 uses `GifDecoder` to preserve support for the app's minimum Android version.
- GIFs continue to use the existing private message-media bucket, signed-URL access, 50 MB attachment limit (since migration `20261202094050_nexo_messaging_upload_limit_50mb.sql`) and conversation membership policies.

- The attachment picker, Android repository MIME allowlist, `nexo_messaging_send_attachment` RPC and private `nexo-message-media` bucket all accept `image/gif`; GIFs are registered as image messages and remain subject to the 50 MB limit (since migration `20261202094050_nexo_messaging_upload_limit_50mb.sql`) and member-only Storage policies. The server-side MIME and bucket allowlists were aligned in migrations `20261201181112_nexo_message_gif_mime_support.sql` and `20261201181149_nexo_message_gif_storage_mime_support.sql`. The per-conversation Coil image loader is shut down when the chat screen leaves composition.

### Disappearing-message retention cleanup (1 December 2026)
- Added the scheduled `nexo-message-expiry-worker` Edge Function. It selects at most 100 messages whose `expires_at` has passed, removes their private Storage objects in batches, then deletes the expired message rows (dependent receipts, reactions, attachment metadata and message actions cascade through foreign keys). The worker also purges messages marked `deleted_at` by **Delete for everyone**, removing their private attachments first. **Delete for me** remains a per-user `message_deletions` record and does not remove shared media.
- The worker requires a Gateway-verified JWT and separately checks the `service_role` claim. It uses only server-side Supabase credentials; no service key is shipped in Android.
- The same five-minute worker also processes up to 100 soft-deleted posts per run. It removes objects only from the private `nexo-post-media` bucket, then deletes their attachment metadata only after Storage removal succeeds. The deleted post row is retained; active-post media is untouched. Failed removals retain metadata for retry. This reuses the existing worker and cron schedule; no additional secrets or schedule are required.
- Scheduled every five minutes through pg_cron using the existing Vault-held Supabase URL and service-role secret.
- Function source: `supabase/functions/nexo-message-expiry-worker/index.ts`.
- Migration: `20261201224000_nexo_message_expiry_cleanup_worker.sql`.
- This is backend automation; user-requested consolidated device testing remains deferred until the messaging implementation work is complete.


### Messaging error safety (2 December 2026)
- Messaging repository and notification-preference repository exceptions are now mapped to safe, user-facing messages before they reach Compose screens.
- Network failures receive a connection hint; expired/invalid authentication receives a sign-in prompt; message-privacy and block restrictions receive neutral explanations. Unknown backend, PostgREST, Storage and RLS errors use feature-specific fallback text instead of exposing raw server details.
- This is UI error sanitization, not a substitute for the consolidated multi-account runtime acceptance tests.

### Messaging completion audit update (2 December 2026)
- **Delivery/read receipts:** The owner confirms these are working. Android chat source loads receipt rows and displays single/double check indicators, with a distinct read state. Do not list receipt UI as unfinished.
- **Automatic message push wiring:** Live database inspection confirms nexo_push_message_insert runs after inserts into public.messages and calls nexo_push_on_new_message. The trigger queues notifications for active conversation members while respecting direct/group notification preferences, per-conversation and member mute settings, and discreet Restrict suppression for the restrictor. Live pg_cron inspection confirms nexo-push-worker-every-minute calls the active nexo-push-worker Edge Function; the five-minute stale-job recovery is also scheduled. The worker checks quiet hours, preferences, mute state, active device tokens and FCM delivery. This verifies automation wiring and authorization configuration, not a fresh device-to-device delivery test.
- **Messaging authorization review:** Live RLS is enabled on the inspected messaging tables. Messages, receipts, reactions and attachment metadata expose only their intended authenticated SELECT policies; write operations are routed through RPCs. Request, pin, star, deletion, report, restriction and notification-queue tables have no direct authenticated table grants and are RPC/server-only. nexo_messaging_send_text and nexo_messaging_send_attachment are executable by authenticated users only, use an empty search_path, and enforce conversation membership/privacy in their function bodies. Push queue claim/delivery/retry functions are not executable by anon, authenticated or PUBLIC; the service-role Edge Function performs worker operations. Keep this least-privilege design; do not add broad table policies to silence Advisor notices.
- **Remaining messaging exit criteria:** Actual client-side end-to-end encryption is not implemented; two-account/multi-device runtime acceptance testing remains intentionally deferred until the owner completes the implementation phase. Keep messaging marked **In progress** until the agreed encryption scope is decided/implemented and the consolidated runtime acceptance tests are completed. The built-in 24-item emoji sticker picker is now source/build verified by Build #415; custom image/GIF sticker packs are not implemented.

### Call lifecycle reliability (2 December 2026)
- Added an authenticated caller-only `cancel` action. A caller can cancel while no invited participant has joined; the call becomes `cancelled`, pending invitations are closed, and provider meeting deactivation is attempted. Once another participant has joined, cancellation is rejected and the normal end-call path is required.
- Ending before anyone else joins now records `cancelled`; ending after another participant joins records `ended`. A non-caller can leave independently without terminating a group call.
- Declines are recorded per participant. The session becomes `declined` only after all invitations are declined and no non-caller participant joined. Terminal transitions are guarded so repeated requests do not overwrite an already completed call.
- Unanswered invitations expire after 90 seconds whether the session is still `ringing` or has been marked `active` by the caller joining RealtimeKit. A minute cron job runs the restricted `nexo_calls_expire_stale_invitations()` function to mark the session and pending invitations `missed`; the join endpoint also enforces the expiry boundary.
- Android CallRepository now exposes the caller-cancel action. Actual SDK hang-up callbacks, FCM delivery and multi-device lifecycle behavior remain scheduled for the consolidated runtime acceptance phase; source/build verification alone does not prove those device behaviors.

### Incoming call notifications (2 December 2026)
- Added the `calls_enabled` preference with a default of true, exposed it in Settings, and extended `nexo_notifications_update_preferences` to validate and persist it.
- The authenticated `nexo-call-session` function queues `incoming_call` notifications for invited conversation members after the caller joins the RealtimeKit meeting. It does not put call credentials or provider tokens in the push payload.
- `nexo-push-worker` maps call alerts to `calls_enabled`, checks that the referenced call is still active/ringing and no older than 90 seconds, and uses a 90-second FCM TTL. Muted conversations and active quiet hours cancel the alert rather than deferring it until after the call invitation expires.
- Notification taps reuse the existing `conversation_id` routing into Messages; the chat screen then resolves the current invitation and presents its Accept/Decline prompt. This is source/deployment verified; actual background delivery and two-device call acceptance remain part of consolidated device testing.

### Contextual message actions (2 December 2026)
- Message actions remain hidden during normal chat browsing and are revealed by the message's long-press interaction (combinedClickable).
- The React action is now grouped with the contextual actions instead of appearing as a permanent React control under every message. Choosing React opens the existing reaction picker; choosing Reply exits the action state and opens the reply composer.
- Existing reaction chips and the reaction picker are preserved. Build #303 passed on commit 0a7e64e6f08990fd592111821cfb4f5e19b8878f.
- This is a source/build-verified interaction refinement. The remaining Messenger-inspired contextual menu presentation and consolidated runtime acceptance tests are still open; messaging remains In progress.

- Choosing Report, Forward, Edit, Delete, Pin/Unpin or Star/Unstar now closes the contextual action row before opening or completing that action. Android Back dismisses an open contextual action row first; it leaves the conversation only when no contextual row is open. Build #307 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46781722919) on commit `1ffe642f7fa8e26ce2f2c42414561ccf95d5f254`.
- Build #306 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46781701176) for the preceding README update.


- Contextual message action tray now has a surface background, rounded corners and horizontal scrolling so the full action set remains reachable on narrow screens without changing action permissions. Build #309 exposed a missing `horizontalScroll` import (`Unresolved reference`); the import was added in commit `c6c3adb`, and Build #310 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46791333290). Build #309 [failed on that missing import](https://github.com/djashiq94/NEXO-Android/actions/runs/46791318282); it is superseded by the green #310 build.


- Contextual action tray visual refinement: switched to a distinct surface-variant background, added compact inner padding and consistent spacing between actions while preserving horizontal scrolling and all existing permission/action logic. Source change commit `82aff5c842594e1bcb23046ca5bd74a197aa0203`; Build #312 [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46792406640). README update Build #313 [also completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/46792424633).

### Phase A — Messenger-style chat UX (2 December 2026)
- Confirmed that the inbox already exposes **Mark as unread** through each conversation's overflow menu and calls `MessagingRepository.markConversationUnread`; this is implemented and should not be recreated.
- Added double-tap on a message to open the existing reaction picker. Long-press continues to reveal contextual actions; ordinary tap dismisses them. This reuses the existing reaction flow and does not change backend behavior or permissions. Code CI run #315 and README CI run #316 both passed.
- Replaced the inline action strip with an elevated Material 3 floating dropdown palette, retaining the existing action callbacks, permission checks, and horizontal scrolling on narrow screens. Source commit: `dfb32eec9febc51fe94cf36c0c09910b30074e96`; code Build #317 and README Build #318 both passed.
- Added right-swipe-to-reply on a message with a 72dp horizontal threshold. It selects the existing reply target without sending automatically, clears conflicting edit/action/reaction selections, and retains tap, double-tap reaction, and long-press behavior. Source commits: `6bdbfc591d0286d46611a442656f69b72d24006e` and `9633b4912a1b74429aa716eb7207f21e0001cbda`; Builds #319 and #320 passed.
- Improved voice-message playback with a seek slider, elapsed/total time, and a cycling 1x → 1.5x → 2x speed control. Existing asynchronous preparation, play/pause, completion reset, and player release behavior are retained. Source commit: `49bb706018726f023e793a327b41127919422e7a`; Build #322 passed.
- Added a conversation-level **Shared media** gallery from the chat toolbar with All / Photos / Videos / Files filters. It walks the conversation's message history using the stable timestamp+UUID cursor, loads attachment metadata in bounded 100-message-ID batches, sorts newest first, displays image thumbnails/file details, and opens selected items through short-lived private Storage signed URLs. Existing conversation membership/RLS and private-bucket access remain the authorization boundary; no public media URLs or schema changes were introduced. Android source commit: `237154ad271ff58cda9a5dc7bd159fee9b180048`; Build #324 passed.
- Runtime/device acceptance testing remains deferred until the implementation phase is complete.


### Atomic calling lifecycle transitions (2 December 2026)
- Added `public.nexo_call_transition(call_id, user_id, action)` as the serialized state-transition boundary for `join`, `decline`, `cancel`, and `end`. It locks the call-session row first, then the participant row, and performs each state change and related participant/session cleanup in one database transaction.
- The RPC is `SECURITY DEFINER` with an empty `search_path`; execution is revoked from `public`, `anon`, and `authenticated`, and granted only to `service_role`. The Edge Function continues to authenticate the end user and verify call participation before invoking it.
- Accept/decline and accept/cancel races are serialized. If acceptance wins, cancellation sees the joined participant and refuses to cancel; if decline/cancel wins, a later accept receives a conflict and no meeting token is returned to the app.
- Historical `joined_at` is deliberately retained when deciding whether a call was ever joined, so a previously connected call is not misclassified as an unanswered/cancelled call after a participant leaves.
- Deployed `nexo-call-session` Edge Function v9 and updated its tracked source to use the atomic RPC. The join path now claims the invitation through the database transition before requesting a Cloudflare participant token; if token creation fails, a newly claimed join is rolled back through the same transition RPC. Repeated joins do not roll back an already-joined participant. Cloudflare provider meeting deactivation remains a best-effort external API action after the database transaction; it is not part of the PostgreSQL transaction.
- Source and database migration are committed. CI build and consolidated device/runtime acceptance checks are pending; no real-device calling behavior is claimed as tested.

- Follow-up hardening: removed the old Edge Function join-side expiry mutation so invitation expiry is decided only under the call-row lock. Edge Function v9 is deployed and tracked; its CI run is pending. Runtime/device tests remain deferred.

### Post comment management (2 December 2026)
- Added `nexo_posts_update_comment` and `nexo_posts_delete_comment` RPCs. Only the comment author can edit; either the comment author or parent-post author can delete. Both operations require the caller to be able to view the parent post and require the post/comment to remain active.
- Deletion is a soft delete (`status='deleted'`) with `updated_at` updated; the existing comment-retention model and foreign keys are preserved. Comment text is trimmed and limited to 2,000 characters.
- RPCs use `SECURITY DEFINER` with an empty `search_path`; execute permission is granted to `authenticated` only. Live privilege verification confirms authenticated execution and denies `anon` and `PUBLIC`.
- Android comment rows now show an overflow menu only to the comment author or post author. Authors can edit; either authorized party can delete after confirmation. Successful deletion updates the visible comment list and feed comment count.
- Migration: `20261202130000_nexo_posts_comment_management.sql`. Android source commits: `a74148da` (repository) and `3311dbec` (UI). GitHub Actions build verification is pending; device-level two-account authorization testing remains deferred to the consolidated acceptance phase.

### Custom friend-list audience privacy — 2 December 2026
- Added a private whitelist model for `friend_list_visibility='custom'`: a member can select up to 500 current friends who are allowed to view the friend-list information exposed by the existing profile RPC. Selection is limited to active friendships; blocked or non-friend accounts cannot be added.
- New table `public.friend_list_custom_audience` has RLS enabled and no direct `PUBLIC`, `anon` or `authenticated` table privileges. Authenticated users manage it only through `nexo_friend_list_custom_audience_list` and `nexo_friend_list_custom_audience_save` RPCs. The profile RPC `nexo_get_member_profile` now evaluates custom visibility against the whitelist and current friendship.
- An `AFTER DELETE` trigger on `public.friendships` removes audience entries in both directions when a friendship ends. Live catalog inspection confirms the trigger is installed and enabled.
- Android Privacy Settings now loads the current-friend candidate list, displays selected checkboxes, enforces the 500-member limit, and saves the audience before saving the visibility preference. Repository pagination uses 100-member pages.
- Migration source: `supabase/migrations/20261202100000_nexo_custom_friend_list_audience.sql`. Android source commits: `f44c0c3e` (repository) and `441dadb8` (privacy UI); migration source commit `879673f1`. GitHub Actions builds #418, #419 and #420 all completed successfully, including Kotlin compilation and APK packaging.
- Database schema, grants, RPC signatures and unfriend-cleanup trigger are verified. Real authenticated-user RPC behavior and two-account privacy visibility remain deferred to consolidated runtime acceptance; build success is not presented as end-to-end verification.

### Privacy enforcement audit — date of birth and activity presence (2 December 2026)
- Re-audited the live privacy boundary after custom friend-list visibility was completed. No new database objects or policy broadening were needed for date-of-birth, online-status or last-active visibility.
- Date of birth is stored in `member_private`; authenticated direct SELECT is restricted by RLS to the owner. Other-member profile access is through `nexo_get_member_profile(uuid)`, which returns the DOB only when `dob_visibility` is `public` or the viewer is an active friend under the configured `friends` rule. The profile RPC is executable by authenticated users only; `anon` and `PUBLIC` are denied.
- Online presence is protected at the Supabase Realtime `messages` RLS boundary: the presence SELECT policy calls `nexo_presence_can_view(target,'online')`; publishing calls `nexo_presence_can_publish(target)`, which only allows an active authenticated user to publish their own presence. The viewer helper applies the target's `online_status_visibility` setting and current friendship for the `friends` option.
- Last-active timestamps are returned only through `nexo_presence_get_last_active(uuid)`, which calls the same visibility helper with `last_active`. Android uses this RPC rather than directly selecting `profiles.last_active_at`. The profile table itself is directly selectable only by its owner under RLS.
- Android profile UI omits the DOB row when the privacy-filtered RPC returns null; it displays live online/last-seen information from the protected Realtime channel and last-active RPC. Privacy Settings already exposes DOB, online-status and last-active audience controls.
- Live inspection confirmed the relevant RLS policies, direct table grants, helper/RPC execute grants and security-definer empty search paths. No schema change was made because the enforcement is already present. This is catalog/source audit evidence, not a substitute for multi-account runtime testing; consolidated acceptance remains deferred.

### Privacy-gated member friends list — 2 December 2026
- Added `public.nexo_get_member_friends(p_target_user_id, p_limit, p_offset)` to return a paginated friend list only when the viewer is allowed by the target member's `friend_list_visibility`: public, current friends, or selected custom audience. `only_me`, non-selected custom viewers, unauthenticated callers and blocked pairs cannot retrieve the list.
- The RPC uses `SECURITY DEFINER` with an empty `search_path`; execute is granted only to `authenticated`, revoked from `anon` and `PUBLIC`. The result includes limited identity fields, mutual follow state and friend-since time. It omits a listed member's profile photo unless that member's own profile-photo visibility permits this viewer; name and username discovery settings are also respected.
- Android `FriendsRepository.loadMemberFriends` calls the RPC in 30-member pages. A member profile's Friends count is now interactive and opens a paginated list dialog. The UI shows a neutral unavailable message if the backend denies access; it does not bypass privacy by reading friendships directly.
- Migration: `supabase/migrations/20261202110000_nexo_member_friend_list_view.sql`; migration applied and catalog-verified. Android repository commit `f94209aa`; profile UI commit `0e02aa36`. The previous privacy audit documentation commit is `fb574678`.
- GitHub Actions builds #422–#425 all completed successfully, covering audit documentation, migration, repository and profile UI.
- Catalog and source checks confirm the RPC's signature, grants, search-path hardening and client integration. Authenticated multi-account checks across Public / Friends / Custom / Only me, block states and discovery preferences remain for consolidated runtime acceptance.

### Privacy-gated member followers and following lists — 2 December 2026
- Added `public.nexo_get_member_follow_list(p_target_user_id, p_list_type, p_limit, p_offset)` for paginated Followers and Following lists. It reuses the exact audience rule that already controls whether the profile exposes Friends / Followers / Following counts: Public, active Friends, or selected Custom audience. `only_me`, non-selected custom viewers, unauthenticated calls and target/viewer blocked pairs cannot retrieve a list.
- The RPC accepts only `followers` or `following`, limits pages to 1–100, returns active profiles only, excludes listed accounts blocked with the viewer, and filters listed-member name/username discovery and profile-photo visibility. No raw direct-table access or new visibility preference was added.
- Android repository method `loadMemberFollowList` calls the authenticated RPC. Profile Followers and Following counts now open their own paginated list views alongside the previously added Friends list.
- Migration: `supabase/migrations/20261202120000_nexo_member_follow_list_view.sql`; source migration commit `4e92a8ad`. Android repository commit `54875427`; profile UI commit `7374afd6`. Live catalog verification confirms a `SECURITY DEFINER` function, empty `search_path`, authenticated-only execution and no `anon`/`PUBLIC` execution.
- GitHub Actions builds #427 (RPC migration), #428 (repository) and #429 (profile UI) all completed successfully. The preceding friends-list documentation build #426 also passed.
- This establishes schema/source/build verification. Two-account runtime acceptance for Public / Friends / Custom / Only me, block exclusions and discovery/photo privacy remains deferred to the consolidated acceptance phase.


### Messenger parity and latest implementation batch — 2 December 2026
- Home primary navigation is now Home / Friends / Messages / Groups / Profile; the top-bar menu exposes Discover, Notifications and Settings & Privacy. Home Friends quick links use privacy-filtered profile-photo paths and short-lived signed Storage URLs, with initials as a safe fallback.
- Chat attachments and shared-album media now support up to **50 MiB per file**. The migration updates `nexo-message-media`, `nexo_messaging_send_attachment`, `nexo_albums_add_item` and the `conversation_album_items` size constraint together. Android upload checks now use the same ceiling and remain file-backed/resumable. Voice notes now upload the recording File directly rather than allocating a second in-memory byte array. Post media retains its independent 25 MiB cap.
- This 50 MiB ceiling matches the current Supabase Free-plan maximum per-file upload limit, but remains below Messenger's published 100 MB file-sharing limit. Do not raise the app to 100 MB unless the Supabase project plan/global Storage limit is changed and the owner approves the additional cost. References: [Supabase file-size limits](https://supabase.com/docs/guides/storage/uploads/file-limits), [Messenger on Google Play](https://play.google.com/store/apps/details?id=com.facebook.orca&hl=en).
- **Already present in NEXO:** direct/group chat, message requests, text and media/file messages, GIFs, voice recording/playback, reactions, reply/forward/edit/delete, contextual actions, search, pin/star, delivery/read receipts, read-receipt privacy, disappearing messages, mute, typing indicators, per-member themes, shared-media gallery/albums, incoming call prompts, audio/video calls and FCM call notifications.
- **Remaining Messenger-inspired gaps:** end-to-end encryption remains a separate security architecture milestone. QR-based contact discovery, 24-hour Stories and public broadcast channels are implemented in source; device-level acceptance is tracked below. Richer native call controls remain limited by the supported Android calling SDK.
- **End-to-end encryption is a security architecture milestone, not a UI task.** Key-management database groundwork exists, but message bodies are not encrypted by clients. A vetted protocol/library, device identity and verification, key rotation/revocation, multi-device/group distribution, recovery, attachment encryption and tests must be designed before enabling any encryption claim. No custom cryptography has been added.
- Green Android builds verify compilation and APK packaging, not two-account or multi-device runtime behavior. The updated 50 MiB upload path still needs a real-device upload/download/retry acceptance test.

### 24-hour Stories — 2 December 2026
- Added private `stories` and `story_views` tables with RLS enabled and no direct client table grants. Members can create text, image or MP4 video Stories. The default audience is Friends; Followers and Public are selectable. Stories expire after 24 hours, visibility checks honor active-account status and blocks, and a viewer's feed includes only Stories they are allowed to see.
- Added a private `nexo-story-media` bucket (25 MiB per image/video). Android uses a file-backed resumable upload, registers media through the authenticated `nexo_stories_create` RPC, obtains short-lived signed URLs for viewing, records views, and allows the author to remove a Story. Story deletion hides it immediately and keeps metadata until Storage cleanup succeeds.
- A service-role-only `nexo-stories-expiry-worker` Edge Function is deployed with JWT verification. `nexo-stories-expiry-every-five-minutes` runs every five minutes, deletes expired/deleted private media first, and only then purges story/view metadata. Failed Storage cleanup leaves metadata for retry.
- RPCs use SECURITY DEFINER with an empty `search_path`; execute is granted only to authenticated users (not `anon` or `PUBLIC`). The helper that accepts an arbitrary viewer ID is not executable by client roles. The Storage SELECT policy checks the current authenticated viewer against the Story's live audience and block state.
- Android source/build verification does not replace two-account, 24-hour expiry, upload retry or Storage authorization runtime testing. Those remain in the consolidated acceptance matrix.

### Revocable QR contact discovery — 2 December 2026
- Migration: `20261202102802_nexo_contact_qr_discovery.sql` (version recorded by the live Supabase migration ledger).
- Added the private `member_contact_qr_codes` table, with one random UUID code per member, RLS enabled and no direct table grants. The QR encodes only a versioned NEXO contact code, not the member's account UUID, phone number, email or profile fields.
- Added authenticated owner-scoped RPCs to create/retrieve, rotate and revoke a member's code. Resolving a code returns only the target user ID; it rejects invalid, replaced or disabled codes, self-lookups, inactive accounts, members whose name and username discovery are both disabled, and either direction of a block.
- Android Discover now offers My QR, Scan QR, copy/share code, paste-code lookup, regenerate and disable actions. The Google Play services code scanner handles camera access outside the app; NEXO does not request CAMERA permission for this feature. Existing privacy-filtered member-profile RPCs supply the profile after the code resolves.
- Supabase function grants and RLS boundaries are intentionally RPC-only. Real two-account scan, paste, rotate/revoke and discoverability/block tests remain part of device acceptance; source compilation alone is not end-to-end verification.


### Public broadcast channels — 2 December 2026
- Migration: `20261202104816_nexo_broadcast_channels.sql` (version recorded by the live Supabase migration ledger).
- Added the `channel` conversation type and private `broadcast_channel_settings` table. RLS is enabled with no direct anon/authenticated table grants; create, discover, follow/unfollow and publisher management use authenticated SECURITY DEFINER RPCs with an empty search path.
- The Channels screen is available from the More menu. Members can create public channels, search and follow them, open the channel timeline, and leave. The creator starts as a publisher and can promote or remove additional publishers.
- Subscribers can read and react to channel posts. Only publishers can post text/stickers, reply, forward into a channel, pin channel messages, and upload media or voice notes. The server enforces these rules independently of Android UI.
- Subscribers cannot enumerate other subscriber identities through the conversation-members table policy. The publisher roster uses privacy-filtered names; channel calls, typing, disappearing-message timers and shared conversation albums are not exposed. A second migration also blocks channel Realtime typing authorization server-side (`20261202105228_nexo_broadcast_channel_realtime_privacy.sql`).
- This release includes public, discoverable channels only; private or invite-link channels are not included. Multi-account device acceptance is still required for create/follow/publish/leave and publisher promotion or removal.


### RealtimeKit media-control diagnostics — 3 December 2026
- Android app version `0.2.2` (versionCode 4) adds read-only local participant diagnostics to the existing call flow. It records RealtimeKit audio/video enabled states and the SDK-reported microphone/camera permission states after listener registration, SDK initialization, and room join.
- `RtkSelfEventListener` records `onAudioUpdate` and `onVideoUpdate` callbacks, followed by a fresh state snapshot. This is diagnostic instrumentation only: it does not replace the vendor UI, invoke media toggles, change participant permissions, or modify call-session backend behavior.
- The purpose is to distinguish an SDK media-state transition from a UI control that receives a tap but produces no SDK state update. No cause or fix is claimed until both phones are tested with the diagnostic build.


### App-wide diagnostics and call investigation — 3 December 2026
- Android app version `0.2.3` (versionCode 5) adds a persistent, metadata-only diagnostic event recorder with action IDs, operation timing, expected-event timeouts, screen/app lifecycle events, call backend/permission events, message-send RPC results, and typing-channel subscription/broadcast events.
- The Settings diagnostics report includes recent database audit metadata from `public.nexo_diagnostic_audit`. Supabase RLS restricts reads to the authenticated actor. The audit records table name, operation, changed column names, transaction ID and timestamp only; it does not store row values or message contents.
- The audit trigger is attached to the 141 existing public tables. Writes without an authenticated `auth.uid()` (such as service-role/background writes) are not included. Future tables need the audit trigger added in their migration.
- Initial UI instrumentation does not yet cover every interactive control. Missing-event alerts are generated only for expected events registered by instrumented flows.
- Call diagnostics now observe both local media state and remote participant audio/video state. The call UI is not being replaced or force-toggled until device traces identify whether taps fail before SDK state changes or media publication.


## Mandatory build-by-build development record

This README is the authoritative, continuously updated implementation ledger and roadmap. It must be updated **after every successful Android GitHub Actions build**, not only at the end of a large feature. Each successful-build entry must include:
- GitHub Actions run number, run URL when available, result, commit SHA, branch, app version/versionCode, and APK artifact status.
- Every code, UI, repository, database, migration, Edge Function, configuration, and documentation change included in that build.
- What was actually validated (compile, APK packaging, migration/catalog checks, smoke tests, device tests) and what was not.
- Known bugs, incomplete coverage, limitations, and any regression found.
- Remaining work and the next implementation steps, including future plans. Keep future plans explicitly marked **planned**, never **implemented**.
- Any changes to previously recorded requirements or decisions, with the reason and verification.

A build is not considered a completed milestone until its README entry is committed. A failed build must also be recorded with its run number, relevant errors, fix and retry status before continuing.

## Main-branch development checkpoint — 3 December 2026

- **Development branch policy:** `main` is the only active development and integration branch. Make all future source, SQL migration, workflow and README commits directly on `main`. Do not create or continue feature branches or PR-based implementation unless the user explicitly changes this policy.
- **PR #2:** [Merged](https://github.com/djashiq94/NEXO-Android/pull/2) into `main` after two successful APK builds of its exact head commit.
- **Merge commit:** `746ad0be8e36a83e9883f478cf5616a2c07f8891`.
- **Merged source commit:** `576cf9e3bbdb40020f7b395c23b9f9c97edfdc80`.
- **Android app version:** 0.2.3, versionCode 5.
- **Supabase:** diagnostic audit migrations were previously applied and smoke-tested; the audit table is RLS-protected and stores metadata only.
- The old feature branch may remain visible in GitHub, but it is no longer the development target. All new work must go to `main`.

### Successful build ledger — 3 December 2026

| Workflow | Branch / commit | Result | APK artifact |
|---|---|---|---|
| [#524](https://github.com/djashiq94/NEXO-Android/actions/runs/47018503487) | feature branch / `576cf9e3` | Success | `NEXO-debug-APK`, artifact ID `15678640560` |
| [#525](https://github.com/djashiq94/NEXO-Android/actions/runs/47018513579) | feature branch / `576cf9e3` | Success | `NEXO-debug-APK`, artifact ID `15678343772` |

Both green runs built the same exact source commit. Their APK artifacts were confirmed present and unexpired at the time of this README update. The merged commit on `main` was subsequently verified by workflow #526.

### Changes included in the green candidate

1. Removed six duplicate copies of Settings notification/helper composables, retaining one complete helper set.
2. Added persistent app-wide diagnostic event recording with action IDs, timing, expected-event tracking, credential redaction and export.
3. Added app lifecycle, navigation, call-start, permission, session-creation, incoming-call, message-send and typing-channel instrumentation.
4. Added metadata-only database audit repository and Settings report integration.
5. Added Supabase diagnostic audit migrations and actor/time index migration; audit table uses RLS and records changed-column metadata, not row values or message content.
6. Added best-effort filtered SDK/network logcat capture to diagnostics export.
7. Added local and remote call media diagnostic instrumentation; remote RealtimeKit event listener API was aligned sufficiently for the two green builds to compile.
8. Updated the build version to 0.2.3 / versionCode 5.

### Known limitations and next steps

- A green Android build proves compilation and APK packaging, not that microphone/camera controls, mixed Wi-Fi/cellular calls, live typing, homepage like/comment notifications or real-time push notifications work at runtime.
- The next test gate is to install the APK built from the merged `main` commit, then validate the media, network, typing and notification issues separately using the diagnostics report.
- Expand diagnostic coverage systematically across remaining clickable controls and repository/database write paths. Keep report content free of message bodies and secrets.
- Verify own-user audit visibility and cross-user RLS isolation; add audit triggers for future public tables in their migrations.
- Maintain the user's requested single-branch workflow: work directly on `main`, run Actions, inspect logs and artifacts, and update this README after every successful build before starting another implementation batch.
- Record every failed build with its run number, exact compiler/Gradle error, corrective commit and retry outcome. Never report a build or runtime fix as successful without evidence.


### Main-branch build verification — workflows #526–#529 — 3 December 2026

All four GitHub Actions runs completed with conclusion **success** on branch `main`. Each run's single build job completed successfully, and each produced an unexpired `NEXO-debug-APK` artifact (55,019,061 bytes). The source app version remained **0.2.3 / versionCode 5**.

| Workflow | Commit | Included change | Result | APK artifact |
|---|---|---|---|---|
| [#526](https://github.com/djashiq94/NEXO-Android/actions/runs/47019684860) | `746ad0be8e36a83e9883f478cf5616a2c07f8891` | PR #2 merge commit; verifies merged diagnostics/call investigation source on main | Success | ID `15678463691`, present and unexpired |
| [#527](https://github.com/djashiq94/NEXO-Android/actions/runs/47019752886) | `19da43e7a51efddabf4cde288028657f0efca11e` | README main-branch merge/build checkpoint and roadmap documentation | Success | ID `15678108272`, present and unexpired |
| [#528](https://github.com/djashiq94/NEXO-Android/actions/runs/47019775454) | `1b6d4da2ec778c4752a60462dcb1f23e9ea4579d` | README cleanup: removed stale duplicate pending-validation checkpoint and obsolete feature-branch plan | Success | ID `15679405164`, present and unexpired |
| [#529](https://github.com/djashiq94/NEXO-Android/actions/runs/47019780941) | `be174c42354bc3eeec84a7eff2d60dc57eb1f9ff` | Workflow changed to run on pushes to `main` only, with manual `workflow_dispatch`; removed feature-branch push and PR triggers | Success | ID `15679725356`, present and unexpired |

The same run checks also confirmed each run's `build` job status was `completed` with conclusion `success`. Build #526 validates the merge commit; #529 validates the main-only workflow configuration. The final main workflow configuration is now at commit `be174c42354bc3eeec84a7eff2d60dc57eb1f9ff`.

**What this proves:** the merged Android source compiles and the debug APK packages on main; the main-only workflow configuration itself also completes successfully and produces the APK. The APK artifact is available from each linked Actions run.

**What this does not prove:** microphone/camera control behavior, cross-network calling, typing indicators, homepage like/comment notifications, and real-time push delivery still require device/backend runtime acceptance. These remain open defects, not completed fixes. No new runtime result was produced by these CI builds.

**Current known limitations / future plan (planned, not implemented):**
1. Install and exercise the #529 main-branch APK on both devices; export diagnostics after reproducing call-control failures.
2. Isolate call-control taps, local media state, local publication, remote subscription and remote participant state; fix the first failing layer without force-enabling user media.
3. Investigate mixed Wi-Fi/cellular socket failures separately from media-control behavior, including WebSocket transport, signaling and reconnect/error paths.
4. Trace typing from UI input through broadcast send, channel authorization/subscription, receive callback and Compose state rendering.
5. Trace like/comment notifications from database event/queue through preference and token checks, FCM send, Android notification channel/permission and foreground/background display.
6. Expand diagnostics coverage for remaining user-facing controls and repository writes while keeping reports free of message bodies, tokens and secrets.
7. Verify audit RLS isolation and future-table trigger coverage; document every subsequent green or failed workflow in this README before moving to the next implementation batch.

**Branch policy:** all future implementation and documentation commits go directly to `main`. The old feature branch may remain visible but is not an active development target.


### README-ledger verification build — #530 — 3 December 2026

- Workflow: [#530](https://github.com/djashiq94/NEXO-Android/actions/runs/47022591429)
- Branch: `main`
- Commit: `c9e5305efc4f5ee3f366f80a2ee9ab50809be6ad`
- App version: 0.2.3 / versionCode 5.
- Result: **success**; the `build` job completed with conclusion `success`.
- Artifacts: `NEXO-debug-APK` ID `15679463163` (55,019,061 bytes, present and unexpired); dependency report ID `15679841887`; build log ID `15678868759`.
- Scope: validates the source state after adding the successful main-branch build ledger for #526–#529. No Android source, schema, or runtime behavior was changed in this documentation-only commit.
- Verification boundary: compilation and APK packaging passed. Call media controls, mixed-network calling, typing indicators and like/comment push notifications remain open runtime issues.
- Next planned work: begin targeted runtime-failure investigation and implementation directly on `main`, keeping the four defect areas separate and documenting every subsequent build outcome here before starting the next implementation batch.


### Smart notification center — implementation batch 1 — 3 December 2026

**Approved scope carried forward:** the previously approved Option 4 Smart Notification Center: real-time in-app activity, categories, priority, grouped updates, history, unread counters, mark-read/delete and notification preferences.

**Database migration applied:** `20261203030000_nexo_in_app_notification_center.sql`.
- Added `public.member_notifications` as the persistent recipient-scoped inbox. It has RLS enabled, owner-only SELECT, no client INSERT/UPDATE/DELETE grants, and RPC-only mutations.
- Added authenticated RPCs for paginated feed retrieval, unread-event count, mark one read, mark all read, and soft delete.
- Added an internal trigger-only writer with grouping of repeated unread events by recipient and target. It suppresses self-notifications, inactive actors/recipients and blocked pairs.
- Added notification event triggers for friend requests and acceptances, group invitations, direct/group messages, post reactions and post comments. Existing push queue triggers remain in place; comment/reaction events also enqueue FCM work.
- Added the inbox table to the `supabase_realtime` publication. Live checks verified the table, RLS, publication membership, six trigger registrations, hardened empty search paths, and function execution grants (authenticated only for user-facing RPCs; internal writer/trigger functions not executable by client roles).
- Notification text is generic and does not copy private message bodies or comment contents into the inbox.

**Android source changes committed on main:**
- `NotificationsRepository.kt`: typed feed model and RPC client for pagination, unread count, mark-read, mark-all-read and soft-delete.
- `NotificationsScreen.kt`: replaces the Alerts placeholder with category filters, unread count, priority labels, grouped activity cards, relative timestamps, pagination, refresh, mark-read, mark-all-read and delete. It subscribes to Realtime changes and reconciles periodically.
- `MainActivity.kt`: routes Alerts to the new screen, handles selected notification targets for profiles/conversations/posts, opens Alerts for supported social push events, and subscribes to inbox changes for the global unread badge.
- The unread badge is displayed on the top-bar More control because Alerts is in the More menu, not the five-item bottom navigation.

**Build records for this batch:**
| Workflow | Commit | Result | APK artifact |
|---|---|---|---|
| [#531](https://github.com/djashiq94/NEXO-Android/actions/runs/47023127516) | `671ac53885a8f78e67095c6b26dcc0801a6f1338` | Success | `15680157135`, present and unexpired |
| [#532](https://github.com/djashiq94/NEXO-Android/actions/runs/47023813099) | `c3162528c72add0dfcbed9399f6cc3b641a882d2` | Success | `15679073839`, present and unexpired |
| [#533](https://github.com/djashiq94/NEXO-Android/actions/runs/47023890561) | `626b1ce7e29bd43528b3371787c0a21245b373b3` | Success | `15680955492`, present and unexpired |
| [#534](https://github.com/djashiq94/NEXO-Android/actions/runs/47023975328) | `2aadb1119a5bd2514a5b1e69e402020b9ea2e9a4` | Success | `15680472292`, present and unexpired |
| [#535](https://github.com/djashiq94/NEXO-Android/actions/runs/47024019877) | `4baa05d60930d1ab3f1438cc7416f80d5944b179` | Success | `15680689226`, present and unexpired |
| [#536](https://github.com/djashiq94/NEXO-Android/actions/runs/47024139955) | `ac677fcb061fb43cb2f4f9b686a8b3121e0ca1cb` | **Failed** | No APK; build log artifact `15681520174` |

**Failure and corrective action:** #536 failed Kotlin compilation because the global notification-badge `LaunchedEffect` referenced `authUiState` before that state variable was declared in `NexoApp` (`MainActivity.kt:277–278`). The dependency-resolution tasks passed. The fix is to move that effect below the `authUiState` declaration; the retry is pending. Do not mark the global badge integration as verified until the corrected main-branch build is green.

**Runtime verification still pending:** two-account/device tests for friend requests/acceptances, group invitations, messages, post reactions/comments, event grouping, unread count accuracy, mark-read/delete persistence, Realtime updates and FCM delivery/tap routing. Build success only establishes compilation and APK packaging.

**Known scope gaps / planned follow-up (not implemented):**
1. Route group-invitation notification taps directly to the Groups > Invitations view.
2. Add post-specific feed navigation/scroll-to-target rather than only opening Home.
3. Add missed-call history and any additional event categories only after reviewing call lifecycle semantics.
4. Reconcile the complete historical Master Development Report and original specification if they become available; the full report/archive was not found in the available Library retrieval.
5. Test RLS isolation using two authenticated accounts and confirm a user cannot read, mutate or infer another member's notification rows.
6. Verify the FCM worker schedule and end-to-end push delivery separately; the notification center's Realtime channel is not proof that Android push delivery is fixed.


**Additional failure record — workflow #537:** [#537](https://github.com/djashiq94/NEXO-Android/actions/runs/47024348030) also failed Kotlin compilation on commit `2a66f22b7d88ad481d3f66038a8ed2e264a1975b`. It reproduced the `authUiState` declaration-order error from #536 and additionally found that `Icons.Default.PersonAdd` is unavailable in the project's current Material icon set (`NotificationsScreen.kt:381`). Corrective changes now move the badge effect below the `authUiState` declaration and replace that unavailable icon with the already-used `Icons.Default.Person`. Retry is pending on the corrected commit.


**Further workflow outcomes and fixes:**
- [#538](https://github.com/djashiq94/NEXO-Android/actions/runs/47024646450) failed on README commit `99c135c96b944432c9180fd7b969b87a7f95e09d`; it rebuilt the still-unfixed source and repeated the #536/#537 `authUiState` declaration-order and `PersonAdd` icon errors.
- [#539](https://github.com/djashiq94/NEXO-Android/actions/runs/47024660940) failed on `a09048c52635c8634b127ae24273061622462fef`; the `authUiState` error was corrected, but `Icons.Default.PersonAdd` remained unresolved.
- [#540](https://github.com/djashiq94/NEXO-Android/actions/runs/47024751419) failed on `bcd0cca2264dcccf66e106ede835959570e6d7af`; the badge state-order fix compiled, but `Icons.Default.Person` was also unavailable in this module's current generated icon set. The social notification card now uses `Icons.Default.FavoriteBorder`, an icon already used successfully in this same screen. The next main build is the retry.
- Workflow #541 is the notification audit-trigger migration build and is still being checked; do not label it successful until GitHub reports a successful conclusion and the APK artifact is verified.


### Notification build correction and backend hardening — 3 December 2026

- [Workflow #541](https://github.com/djashiq94/NEXO-Android/actions/runs/47024822293) failed Kotlin compilation because the then-current `NotificationsScreen.kt` referenced unavailable `Icons.Default.Person`. The source was subsequently changed to the already-used `Icons.Default.FavoriteBorder`.
- [Workflow #542](https://github.com/djashiq94/NEXO-Android/actions/runs/47025165546) passed on commit `199c789188389a22af4918874d1d391a0b36b442`. The build job completed successfully and produced `NEXO-debug-APK` artifact ID `15681326196` (55,073,997 bytes, present and unexpired), plus build log `15681840792` and dependency report `15681271021`. This is the first green APK build containing the corrected Notifications screen, MainActivity navigation, live unread badge, and the recorded retry/failure ledger.
- Added migration source `20261203040000_nexo_notification_audit_trigger.sql`; it applied successfully and attaches the existing metadata-only `nexo_capture_diagnostic_audit` trigger to `member_notifications`. Live catalog verification confirms the audit trigger exists.
- Added migration source `20261203050000_nexo_notification_push_block_guard.sql`; it applied successfully. The friend-request-accepted, post-reaction and post-comment trigger functions now enqueue FCM only if the secure inbox writer actually created/updated an allowed notification. This prevents a push from being queued when the actor/recipient is inactive or blocked. Live function inspection confirms the guard and hardened empty search paths.
- [Workflow #543](https://github.com/djashiq94/NEXO-Android/actions/runs/47025297229) passed on commit `f0e2588f69750064b0fbf04689c2eaeb1bf8d73e`; the build job completed successfully and produced `NEXO-debug-APK` artifact ID `15681667049` (55,073,997 bytes, present and unexpired), build log `15681686986`, and dependency report `15681671542`. This verifies the current Android source and the push-guard migration commit compile/package successfully.

**Current verification boundary:** #542 proves the Android source compiles and packages. Supabase migrations for the inbox, audit trigger and push guard applied; RLS/grants/publication/triggers were inspected. No two-account device test has yet verified actual event creation, event grouping, unread counter behavior, profile/group/post navigation, realtime refresh or FCM receipt. The push worker's existing one-minute cron schedule is active, but end-to-end push delivery remains unverified.

**Next planned work:** route group-invitation taps directly to Groups > Invitations; improve post notifications to scroll to the exact post; add missed-call history only after confirming call lifecycle status semantics; then perform two-account acceptance tests for every supported category. The complete Master Development Report and verbatim historical archive were not available in the Library search; this work follows the recovered Option 4 decision and the current source/live database inspection.

### Notification implementation checkpoint — builds #544–#546 — 3 December 2026

The previously omitted main-branch workflow outcomes are now recorded here. All three build jobs completed successfully and their APK artifacts are present and unexpired.

| Workflow | Commit | Scope recorded | Result | APK artifact |
|---|---|---|---|---|
| [#544](https://github.com/djashiq94/NEXO-Android/actions/runs/47025799949) | `a9f75a381cdfa95ba396e7f66da56c3cbf1b94a7` | README checkpoint for the notification inbox/backend hardening already applied in the #542/#543 source state; no new Android feature beyond that state | Success | `15682145504` (55,073,997 bytes) |
| [#545](https://github.com/djashiq94/NEXO-Android/actions/runs/47025850535) | `e5362d63fcf2e7af6ab75a24eff33e805949364f` | README checkpoint recording successful notification hardening build #543 and its guarded push enqueue behavior | Success | `15681217046` (55,073,997 bytes) |
| [#546](https://github.com/djashiq94/NEXO-Android/actions/runs/47025950424) | `8a7c008165f567d48064234fff6f24e6c534fba5` | Routes group-invitation notification taps directly to the Groups pending-invitations view | Success | `15681713021` (55,078,153 bytes) |

The #544, #545 and #546 build jobs each completed with conclusion success. APKs are available in the linked workflow runs. App version remains 0.2.3 / versionCode 5. The #546 source change is the latest verified Android implementation state.

**Verification boundary:** these builds prove Kotlin compilation and APK packaging. They do not prove delivery to a second signed-in account, Realtime event propagation on devices, FCM receipt/display, or correctness of notification preference and quiet-hours behavior.

**Remaining notification completion plan (not yet verified):**
1. Install the latest APK and perform controlled two-account notification tests for each event type.
2. Verify Realtime inbox updates and unread counters on the recipient device.
3. Verify FCM delivery in foreground, background and terminated states, including token refresh, notification permission/channel behavior, and tap routing.
4. Add exact post-target navigation and visual highlighting.
5. Add missed-call history using the authoritative call-session/participant lifecycle.
6. Add follow events and system/admin announcements with explicit authorization and preference semantics.
7. Complete preference/quiet-hours tests across all event categories and push delivery.
8. Render actor profile images safely using the existing profile-media access path.
9. Record every subsequent successful or failed workflow here before starting the next implementation batch.

Two-account and physical-device tests cannot be truthfully reported as passed until a second test account and device session are exercised. The owner-operated install step is therefore still part of acceptance testing.

### README notification checkpoint verification — build #547 — 3 December 2026

- Workflow: [#547](https://github.com/djashiq94/NEXO-Android/actions/runs/47027622366)
- Branch: `main`; commit: `d89cd1fa83c827de5a856d5aafab0963dcc32b1a`.
- App version: 0.2.3 / versionCode 5.
- Result: **success**; GitHub reports the `build` job completed with conclusion `success`.
- APK artifact: `NEXO-debug-APK`, ID `15680954307` (55,078,153 bytes), present and unexpired. Build log artifact ID `15682467643`; dependency report ID `15682985346`.
- Scope: validates the README notification checkpoint for #544–#546. No Android source or database behavior changed in #547.
- Verification boundary: Android compilation and APK packaging only. Device installation, two-account notification behavior, Realtime and FCM delivery remain acceptance tests.
- Next step: implement the remaining notification types, secure post retrieval/navigation, actor avatar rendering, preference controls and database-side tests as one coordinated source/migration batch.

### README checkpoint verification — build #548 — 3 December 2026

- Workflow: [#548](https://github.com/djashiq94/NEXO-Android/actions/runs/47028076764)
- Branch: `main`; commit: `9518749fce0427a2ff483630b6072589fa6b1a44`.
- App version: 0.2.3 / versionCode 5.
- Result: **success**; the `build` job completed with conclusion `success`.
- APK artifact: `NEXO-debug-APK`, ID `15682598296` (55,078,153 bytes), present and unexpired. Build log artifact ID `15681419250`; dependency report ID `15683035768`.
- Scope: validates the README checkpoint for #547; no Android source or database behavior changed in #548.
- Verification boundary: compile and APK packaging only; physical install, two-account notification behavior and on-device FCM display remain unverified.
- Next implementation batch: add follow/missed-call/system announcement events, secure single-post retrieval for exact notification navigation, privacy-filtered actor avatars, and follow/system/timezone preference controls; update and deploy the push worker for the new preference keys.

### README checkpoint verification — build #549 — 3 December 2026

- Workflow: [#549](https://github.com/djashiq94/NEXO-Android/actions/runs/47028632900)
- Branch: `main`; commit: `80af57a9249ad0596f47610c19472e3d5621814e`.
- App version: 0.2.3 / versionCode 5.
- Result: **success**; GitHub reports the Android `build` job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15681559716` (55,078,153 bytes), present and unexpired. Build log ID `15683190431`; dependency report ID `15682099647`.
- Scope: README checkpoint only; no Android source or database behavior changed in #549.
- Verification boundary: compile/package evidence only. No new runtime notification tests were performed by this workflow.
- Next step: commit the coordinated remaining-notification implementation (follow, missed call, system announcement, exact post navigation, actor photo, and preference updates), then verify migration, Edge Function deployment, and Android build.

### README notification checkpoint verification — build #550 — 3 December 2026

- Workflow: [#550](https://github.com/djashiq94/NEXO-Android/actions/runs/47029373894)
- Branch: `main`; commit: `02a477f0309f496b4b6d9223b1c78c1406f77889`.
- App version: 0.2.3 / versionCode 5.
- Result: **success**; Android `build` job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15682652470` (55,078,153 bytes), present and unexpired. Build log ID `15682817210`; dependency report ID `15682958224`.
- Scope: README-only checkpoint for #549; no feature source changed in this run.
- Verification boundary: compile/package evidence only; no APK installation or device-level test occurred.
- Following implementation commit: `b4a01ae5001f267c5a5fbcbdb51ec1d0a65a0db2` adds follow/missed-call/system notification event support, preference keys/timezone editor, privacy-filtered actor photos, exact post deep links/highlighting, admin-gated system announcements, and the corresponding database migration/push-worker updates. Migration dry-run passed; live migration applied and push-worker deployment version 8 verified. Awaiting Android build #551.

### Remaining notification features — implementation build #551 — 3 December 2026

- Workflow: [#551](https://github.com/djashiq94/NEXO-Android/actions/runs/47029786429)
- Source commit: `b4a01ae5001f267c5a5fbcbdb51ec1d0a65a0db2`; branch: `main`.
- App version: 0.2.3 / versionCode 5.
- Result: **success**; Android build job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15682268518` (55,096,942 bytes), present and unexpired. Build log ID `15682473055`; dependency report ID `15683741233`.
- Android changes: notification cards now show privacy-approved actor profile photos (with fallback icon); follow and missed-call event types route into Alerts; follow/system preference switches and an editable IANA time zone were added; notification taps for posts now load the exact post through a visibility-checked RPC, scroll to it and highlight it briefly; admin-only system-announcement publisher UI and repository were added.
- Database changes: migration file `20261203034316_20261203060000_nexo_notification_remaining_features.sql` applied successfully to project `ruerfdxpbywfyqtgzopi` (Supabase migration history version `20261203034316`). This adds follow and missed-call triggers, preferences, system-announcement storage/RPCs and role gate, exact-post RPC, and privacy-filtered actor photo data in the notification feed.
- Edge Function: `nexo-push-worker` deployed as version 8; `verify_jwt=true` preserved. Its category preference mapping now includes `follows_enabled` and `system_notifications_enabled`, and the FCM data allowlist carries safe target IDs/types.
- Database verification: both preference columns exist; follow and missed-call triggers are registered; notification feed and post-target RPC grants are limited to authenticated users; internal trigger functions are not client-executable; new functions use an empty `search_path`; announcements table has RLS enabled with direct table grants revoked; `member_notifications` remains in `supabase_realtime`.
- SQL validation: the migration passed a `BEGIN … ROLLBACK` dry run before application. Live schema and function ACL checks succeeded after application.
- Limitations: build success proves compilation and APK packaging, not on-device notification display or complete runtime behavior. No active platform-admin row exists yet, so the system-announcement publish control remains hidden until an authorized admin is provisioned. Physical APK installation, two-device in-app acceptance, and event-specific live follow/missed-call/system push tests remain pending.
- Next: verify #552; align the checked-in migration filename with the version recorded by Supabase; then complete owner-operated APK install and two-account/device acceptance tests without manufacturing notifications for real members.

### Feature checkpoint confirmation — build #552 — 3 December 2026

- Workflow: [#552](https://github.com/djashiq94/NEXO-Android/actions/runs/47029888640)
- Commit: `d9402f66cf5d9b77d07136a2e9539f2b0c24e1d1`; branch: `main`; app version 0.2.3 / versionCode 5.
- Result: **success**; the Android build job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15683711021` (55,096,942 bytes), present and unexpired. Build log ID `15683501360`; dependency report ID `15683576014`.
- Scope: verifies the #551 notification implementation with the preceding #550 README checkpoint. No additional Android/database code was changed in #552.
- Verification boundary: APK compile/package only; no on-device test or FCM display confirmation.
- Next: finish verification of README checkpoint build #553; reconcile the migration filename prefix with Supabase's recorded migration version `20261203034316`; continue owner-operated app/device acceptance tests.

### README checkpoint verification — build #554 — 3 December 2026

- Workflow: [#554](https://github.com/djashiq94/NEXO-Android/actions/runs/47030420801)
- Commit: `596e9a1c1f12a17b698b281d330f025f267d4cb5`; branch: `main`; app version 0.2.3 / versionCode 5.
- Result: **success**; Android build job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15681859858` (55,096,942 bytes), present and unexpired. Build log ID `15681849984`; dependency report ID `15682979947`.
- Scope: builds the #551 notification source and README record for #552. No additional app/database behavior changed in #554.
- Verification boundary: compile/package only; still no owner-operated physical install or device-level acceptance test.
- Next: verify #553 and #555, then record those results along with the migration-filename alignment in the README.

### Notification checkpoint and migration alignment — builds #553 and #555 — 3 December 2026

| Workflow | Commit | Result | APK artifact |
|---|---|---|---|
| [#553](https://github.com/djashiq94/NEXO-Android/actions/runs/47030306550) | `87c93f8082104a6fc30d97d44cc1569ea96ddbcc` | Success; README checkpoint for #551 | `15682518925` (55,096,942 bytes) |
| [#555](https://github.com/djashiq94/NEXO-Android/actions/runs/47030551503) | `58fd3c82a8fc5b0aa4fe5a756c399b6737472f32` | Success; migration filename aligned with the applied Supabase version | `15683922321` (55,096,942 bytes) |

Both build jobs completed successfully. #553 build log ID `15682473643` and dependency report ID `15683089408`; #555 build log ID `15683887503` and dependency report ID `15683636673`. Both APK artifacts are present and unexpired. App version remains 0.2.3 / versionCode 5.

**Migration-history alignment:** the SQL remains unchanged and is applied in Supabase under version `20261203034316`, name `20261203060000_nexo_notification_remaining_features`. The checked-in file now uses the matching version prefix: `supabase/migrations/20261203034316_20261203060000_nexo_notification_remaining_features.sql`. This prevents a future migration push from treating the already-applied change as a second migration.

**Push-worker verification:** `nexo-push-worker` is active at version 8 with JWT verification enabled. Seven invocations after deployment were recorded with HTTP 200 responses. Existing 24-hour queue history contained 13 FCM jobs marked delivered across 2 recipient accounts and 2 devices (9 incoming-call, 2 group-message, 2 message); these are backend delivery records, not proof that either phone displayed or opened notifications.

**Remaining acceptance tests:** install the latest debug APK on two test phones; exercise follow, missed-call, system announcement, post deep-link, avatar, unread counter and category preference flows; verify realtime inbox refresh and FCM display in foreground/background/terminated states; verify quiet-hours defer/release in the selected timezone. The app source and backend build/metadata checks are complete, but those device-level tests have not been performed here. No active platform-admin row currently exists, so system announcement publishing remains disabled until an authorized admin is provisioned.

### README checkpoint verification — build #556 — 3 December 2026

- Workflow: [#556](https://github.com/djashiq94/NEXO-Android/actions/runs/47030877478)
- Commit: `061242196c65e3b841f13505ef0692ea1cae6fd3`; branch: `main`; app version 0.2.3 / versionCode 5.
- Result: **success**; Android build job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15683597389` (55,096,942 bytes), present and unexpired. Build log ID `15684280721`; dependency report ID `15683387324`.
- Scope: previous README checkpoint only; no change to notification code or database behavior in #556.
- Verification boundary: compile/package only; device installation and two-account acceptance remain open.

### Additional notification build checkpoints — #557 and #558 — 3 December 2026

| Workflow | Commit | Result | APK artifact |
|---|---|---|---|
| [#557](https://github.com/djashiq94/NEXO-Android/actions/runs/47030951540) | `4f2b44d8e16e3f3c83f5d81ece5bad0bb3a4c55a` | Success; README checkpoint after #555 | `15683997757` (55,096,942 bytes) |
| [#558](https://github.com/djashiq94/NEXO-Android/actions/runs/47031331258) | `53d25224e5d0d6fc819103f60b4e1e955ef0887b` | Success; README checkpoint after #556 | `15683943576` (55,096,942 bytes) |

Both build jobs completed successfully. #557 build log ID `15683307732`; dependency report ID `15683302564`. #558 build log ID `15683587865`; dependency report ID `15684012487`. Both APK artifacts are present and unexpired. App version remains 0.2.3 / versionCode 5.

### Follow and missed-call trigger smoke test and correction — 3 December 2026

A rollback-only two-member backend smoke test exposed a type mismatch: the existing notification writer expects `smallint` priority, while the new follow/missed-call triggers initially passed integer literals. The original smoke-test transaction aborted before commit; inspection confirmed no test follow, call, inbox row or push queue record persisted.

Added and applied migration `20261203035754_nexo_notification_trigger_priority_casts.sql` (history version `20261203035754`) with explicit `1::smallint` and `2::smallint` casts in those trigger functions. The corrected transaction then verified all four expected backend results: follow inbox row, follow push queue row, missed-call inbox row and missed-call push queue row. The entire verification transaction was rolled back, and a post-check confirmed zero test rows persisted. This is a backend transactional smoke test, not an on-device two-account acceptance test.

The exact-post scroll offset was also corrected from 4 to 5 fixed feed items (plus the optional stories-error row), so the target position accounts for the composer, stories, connections strip and feed header. Build #559 is pending verification for that source/workflow change.

### Exact-post navigation and workflow trigger correction — build #559 — 3 December 2026

- Workflow: [#559](https://github.com/djashiq94/NEXO-Android/actions/runs/47031405635)
- Commit: `5ec5e80268aeb3aeacd9a988ab75e5af3e9a694d`; branch: `main`; app version 0.2.3 / versionCode 5.
- Result: **success**; all 22 Android workflow steps completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15683509977` (55,096,846 bytes), present and unexpired. Build log ID `15684525094`; dependency report ID `15684101847`.
- Source fix: exact-post list scroll offset corrected to account for all five fixed feed items plus the optional stories-error item.
- Workflow fix: `.github/workflows/android-debug.yml` now ignores README-only pushes. Workflow dispatch remains available, and Kotlin/source, migration, Edge Function, and workflow-file changes on `main` continue to trigger builds.
- Verification boundary: compile/package only. The scroll behavior still requires a real installed-app tap test.

### Notification trigger correction and final implementation build — #560 — 3 December 2026

- Workflow: [#560](https://github.com/djashiq94/NEXO-Android/actions/runs/47031775833)
- Source commit: `57bb8a759abd1c1ce7811850f3b605d795a366eb`; branch: `main`; app version 0.2.3 / versionCode 5.
- Result: **success**; Android build job completed successfully.
- APK artifact: `NEXO-debug-APK`, ID `15684455403` (55,096,846 bytes), present and unexpired. Build log ID `15684260790`; dependency report ID `15682859182`.
- Database migration `20261203035754_nexo_notification_trigger_priority_casts.sql` applied and version-aligned with Supabase history. The follow and missed-call writer calls now pass explicit `smallint` priorities.
- Transactional backend test: follow insert created the expected in-app notification and push queue row; missed-call session transition created the expected in-app notification and push queue row. All four assertions passed. The transaction was rolled back, then a post-check verified no test follow, call session, notification or push record persisted.
- Authenticated RPC test: notification feed RPC executed under an authenticated role; the exact-post RPC returned no row for a non-existent/inaccessible target; non-admin system-publisher check returned false; follow/system preferences and `Asia/Kolkata` timezone validation were tested and rolled back.
- README-only pushes are excluded from Android build triggers by `.github/workflows/android-debug.yml`; explicit workflow dispatch remains available. Source/workflow/migration/Edge Function changes on `main` still trigger Android builds.
- Verification boundary: no physical APK installation or on-device receipt/display/quiet-hours acceptance has been performed. The system publisher remains hidden until an authorized active platform-admin row is provisioned.

### In-app updater publication failure and authentication correction — build #561 — 3 December 2026

- Workflow: [#561](https://github.com/djashiq94/NEXO-Android/actions/runs/47037007029)
- Commit: `c030894d685509d0b0a1a65c174fac4e39858546`; branch: `main`.
- Android compile: **success** (`BUILD SUCCESSFUL` in Gradle, 41 tasks). The updater UI, versioned APK configuration and Android installer integration compiled.
- Workflow result: **failure** at `Publish APK for in-app updates`; upload and manifest publication did not complete, and the manual APK artifact was skipped by the previous-step condition. No object or `latest.json` was created in the update bucket.
- Root cause from Supabase function-edge logs: the GitHub Actions token was sent as Supabase `Authorization: Bearer`, where the gateway attempted to parse it as a Supabase JWT and recorded `request.sb.jwt.authorization.invalid = Not a JWT`. The publisher returned HTTP 400 before producing an APK upload URL.
- Corrective change: keep the public Supabase project key in the `apikey` header and the Supabase anon JWT in `Authorization`; send the GitHub workflow token separately in `x-github-actions-token`, which the Edge Function validates directly against GitHub Actions. CORS now allows that header. The manual APK artifact will upload whenever compilation succeeds, even if publication fails.
- No update package was published by #561. The next workflow will retry the corrected authenticated publishing path.

### In-app updater build #562 — APK compiled, publication still blocked — 3 December 2026

- Workflow: [#562](https://github.com/djashiq94/NEXO-Android/actions/runs/47037643594)
- Commit: `359c48a335e7d4a125c0384e240c0eb7bee8037f`; branch: `main`; app version for this run: `0.2.3+562` / versionCode `562`.
- Android build: **success**; `BUILD SUCCESSFUL` with 41 Gradle tasks. The APK artifact `NEXO-debug-APK`, ID `15687425760` (55,122,586 bytes), is present and unexpired. Build log ID `15687425745`; dependency report ID `15686865720`.
- Publication: **failure**. The dedicated GitHub token header fix worked: the gateway accepted the Supabase anon JWT and public API key, and no longer logged `Not a JWT`. The Edge Function then failed while checking `latest.json` because the public object does not exist yet in the empty update bucket; the public object endpoint returned a non-404 error.
- Corrective change: the publisher now uses service-role-authenticated Storage `list()` to distinguish a genuinely empty bucket (version code 0) from an actual Storage error, then downloads/parses `latest.json` only when the object exists. This preserves fail-closed behavior for real storage errors.
- No update package or `latest.json` was published by #562. APK is available as a manual artifact while the publisher fix is tested in the next run.


### In-app updater size-limit diagnosis and ABI-specific publishing correction — build #563 — 3 December 2026

- Workflow: [#563](https://github.com/djashiq94/NEXO-Android/actions/runs/47038250337)
- Commit: `7f926467354c232d07e0b87a0c7ee7688529e358`; branch: `main`; version `0.2.3+563` / versionCode `563`.
- Android build: **success** (`BUILD SUCCESSFUL`, 41 tasks). Manual universal APK artifact `NEXO-debug-APK`, ID `15686679114`, is present (55,122,591 bytes as a compressed artifact); extracted APK size was 83,834,358 bytes. Build log artifact ID `15686922185`; dependency report ID `15686746432`.
- Publication: **failure** at the first signed APK upload. Supabase Storage log recorded `EntityTooLarge` / HTTP 413 for `releases/nexo-563-47038250337.apk`; request content length was 83,834,358 bytes. The publisher authenticated successfully and listed the empty bucket, so the earlier JWT and empty-manifest defects are resolved.
- Root cause: the project-wide Supabase Storage upload ceiling is 50 MB on the Free plan; the existing bucket-level 100 MB setting cannot override it. The update bucket remains empty and no `latest.json` was published.
- Corrective implementation prepared for the next build: Android Gradle now emits separate `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` APKs plus a universal APK. The publisher will accept only ABI variants below a 49,000,000-byte ceiling; the app selects the matching variant using the device's supported ABI list. The universal APK remains the GitHub artifact and is not uploaded to Supabase.
- Verification boundary: the above correction is pending workflow #564 and public-bucket verification. No in-app release is available yet.
- Next: verify #564 build, per-ABI APK sizes, four signed uploads, public `latest.json`, and each manifest checksum/URL before calling automatic updates operational.


### ABI packaging size check and correction — build #564 — 3 December 2026

- Workflow: [#564](https://github.com/djashiq94/NEXO-Android/actions/runs/47041692458)
- Commit: `ecdde9bec1a1a0e23962d20e0c64b083b67535bf`; branch: `main`; attempted version `0.2.3+564` / versionCode `564`.
- Android compile: **success** (`BUILD SUCCESSFUL`, 41 tasks). The new ABI split configuration built successfully.
- Preparation: **failure** at the 49,000,000-byte per-APK safety check. The `x86_64` split measured 50,229,531 bytes; the prior `arm64-v8a`, `armeabi-v7a`, and `x86` splits passed the check. Publisher was skipped; no files were uploaded and the public update bucket remains empty.
- Artifact handling: the preparation script copied the universal APK only after validating all four split files. Because the `x86_64` size check failed first, `app-debug.apk` was never created and the manual APK artifact was not uploaded. Build log artifact ID `15687344648`; dependency report ID `15688620755`. No `NEXO-debug-APK` artifact was produced in #564.
- Corrective changes for #565: enable Gradle's `jniLibs.useLegacyPackaging` so native `.so` files are compressed inside the APK (the official Android documentation notes that this moves extraction to install time and can increase on-device storage); preserve the universal APK before validating split sizes so the GitHub artifact remains available even when publication fails. The actual post-change sizes and install behavior remain pending verification.
- Supabase publisher: Edge Function `nexo-app-update-publisher` is deployed as version 4, enforcing four ABI variants and a 49,000,000-byte per-file limit.
- Verification boundary: no automatic update release is published yet. Next run must pass all four size checks, upload four APKs and `latest.json`, and pass public manifest verification.


### In-app updater publication succeeded — build #565 — 3 December 2026

- Workflow: [#565](https://github.com/djashiq94/NEXO-Android/actions/runs/47042453408)
- Source commit: `ba6a42c5ec6b74dac54beff87a212643d636a408`; branch: `main`; release version: `0.2.3+565`; versionCode: `565`.
- Workflow result: **success**. Gradle build, ABI APK preparation, update publication, build-log upload, universal APK artifact upload and final result check all completed successfully.
- Build output: `BUILD SUCCESSFUL in 2m 24s`. Native `.so` files are compressed inside APKs using Gradle's `jniLibs.useLegacyPackaging`. Android extracts those libraries when installing; this can increase installed app storage compared with keeping the libraries directly uncompressed in the APK ([Android documentation](https://developer.android.com/build/releases/agp-4-2-0-release-notes)).
- Device-specific update APKs successfully uploaded to the public `nexo-app-updates` bucket:
  | ABI | Object size (bytes) | Result |
  |---|---:|---|
  | `arm64-v8a` | 39,545,350 | Uploaded |
  | `armeabi-v7a` | 37,732,352 | Uploaded |
  | `x86` | 39,464,152 | Uploaded |
  | `x86_64` | 40,887,535 | Uploaded |
- Largest file: `x86_64` at 40,887,535 bytes, below the 49,000,000-byte publication ceiling.
- Manifest: public `latest.json` uploaded (1,572 bytes). The workflow fetched it back and verified `version_code=565` and exactly four `apk_variants`; log output: `Published update manifest version 565 with 4 ABI APKs`.
- Publisher: Supabase Edge Function `nexo-app-update-publisher`, version 4. Its authenticated GitHub-run checks and manifest metadata validation passed.
- GitHub artifacts: `NEXO-debug-APK` ID `15688861279` (55,911,386-byte artifact ZIP; universal APK); `NEXO-build-log` ID `15690070152` (38,183 bytes); `NEXO-dependency-report` ID `15690225309` (11,865 bytes). All were present and unexpired at verification.
- Verification boundary: automated build, all four Storage uploads and public manifest read-back are confirmed. A real-device installation and an actual in-app update have **not** yet been tested. The first install of this updater-enabled version must still be done manually because the currently installed older version has no updater code. After installing #565, the app can fetch subsequent releases and ask for approval before opening Android's installer; Android will still show its own installation confirmation.
- Next acceptance test: install the #565 universal APK over the existing NEXO installation without uninstalling, confirm the app retains its signed-in session, then verify Settings > App updates reports version 0.2.3+565 and a later test release prompts for approval and installs over the existing app.


- APK install-compatibility verification: extracted the APK Signing Block v2 certificate from universal APK artifacts #560, #563 and #565. All three produced the same certificate SHA-256 fingerprint: `2dcd45f8fecbce0268dbb72aa50a2277e1fe39827a3acac84ad3604f93edce71`. This confirms the signing certificate is unchanged across the previous stable build and updater-enabled build #565. It supports in-place update compatibility; an actual Android installation test is still required.


### Notification RPC compatibility and updater release — build #566 — 3 December 2026

- Workflow: [#566](https://github.com/djashiq94/NEXO-Android/actions/runs/47046323196)
- Commit: `9d2e9592ebb548dbcbc94d6c20f0fa684ebf3ff1`; branch: `main`; release version: `0.2.3+566`; versionCode: `566`.
- Workflow result: **success**. Android compilation, ABI APK preparation, update publication, build-log upload and universal APK artifact upload all completed successfully.
- Android build output: `BUILD SUCCESSFUL in 3m 8s`.
- In-app update publication: all four ABI APKs uploaded successfully: `arm64-v8a` 39,545,354 bytes; `armeabi-v7a` 37,732,352 bytes; `x86` 39,464,152 bytes; `x86_64` 40,887,535 bytes. Public `latest.json` was read back and verified as versionCode 566 with four ABI variants.
- GitHub artifacts: `NEXO-debug-APK` ID `15690552166` (55,911,398-byte artifact ZIP); `NEXO-build-log` ID `15690807868` (38,177 bytes); `NEXO-dependency-report` ID `15690960796` (11,871 bytes). All were present and unexpired at verification.
- Database compatibility correction included in this release: migration `20261203055617_nexo_notification_integer_priority_compatibility.sql` adds a private integer-priority overload that normalizes existing trigger callers to the canonical smallint notification writer. It does not grant client execution.
- Runtime evidence supplied after installing `0.2.3+566`: an authenticated `nexo_messaging_send_text` request succeeded and inserted one message (423 ms). The same diagnostic session had earlier shown the missing notification-writer signature in the previous `+565` installation. This is evidence that the message-send path now succeeds for the tested send; it is not proof that every notification trigger or FCM delivery path works.
- Remaining runtime verification: test likes/comments and their inbox/FCM notifications across two accounts; verify real-time delivery and tap routing in foreground/background; verify typing indicators in both directions and eliminate duplicate subscription timeouts; test RealtimeKit microphone/camera controls and remote media on two devices; test mixed Wi-Fi/cellular calling; inspect why the diagnostics report did not load database-audit rows.
- Diagnostic correction queued for the next Android source change: successful call-session start/join responses return a participant token but intentionally omit a `success` property. The current Android logger prints `success=false` from the absent nullable field while correctly accepting the token. Update the diagnostic wording to distinguish an omitted server flag from an accepted token response, and propagate coroutine cancellation instead of logging a Compose-scope cancellation as a failed incoming-call query.
- Historical source note: the separate full Master Development Report and the original full-length requirements transcripts were not available in the Library search during this checkpoint. This README and retrievable prior-conversation summaries remain the accessible project record; no missing requirements are inferred here.


### Call diagnostics correction — build #567 — 3 December 2026

- Workflow: [#567](https://github.com/djashiq94/NEXO-Android/actions/runs/47047858283)
- Source commit: `e2efe3c254549b7493b22fa64e762d60c832cfdc`; branch: `main`; app version `0.2.3+567`; versionCode `567`.
- Workflow result: **success**. Android/Kotlin build, ABI APK preparation, in-app updater publication, build-log upload and universal APK upload all completed.
- Build output: `BUILD SUCCESSFUL in 2m 7s`.
- In-app updater: all four ABI APKs uploaded and the public manifest was read back successfully as versionCode 567 with four variants:
  | ABI | APK size (bytes) | Result |
  |---|---:|---|
  | `arm64-v8a` | 39,546,142 | Uploaded |
  | `armeabi-v7a` | 37,733,140 | Uploaded |
  | `x86` | 39,464,940 | Uploaded |
  | `x86_64` | 40,888,323 | Uploaded |
- GitHub artifacts: `NEXO-debug-APK` ID `15690558808` (55,913,190-byte artifact ZIP); `NEXO-build-log` ID `15692261174`; `NEXO-dependency-report` ID `15690668479`. All were present and unexpired at verification.
- Android source correction: the call-session response model now distinguishes an omitted server `success` field from an explicit false value, while continuing to accept a non-empty participant auth token. Coroutine cancellation in the incoming-call query is rethrown/recorded as cancellation rather than being misreported as an ordinary backend query failure.
- Verification boundary: CI compilation, ABI uploads and manifest publication passed. No new call runtime test was supplied for this build. This build contains no notification feature implementation changes and does not close notification acceptance testing.
- Next: complete the notification system audit, move Alerts from the More dropdown to a dedicated top-app-bar bell with unread badge, and verify event creation, realtime in-app updates, FCM delivery and notification tap routing across two accounts/devices.


### Notifications bell in the top app bar — build #568 — 3 December 2026

- Workflow: [#568](https://github.com/djashiq94/NEXO-Android/actions/runs/47050715715)
- Source commit: `3be1aaf60f1bcf07b6afa92629fd04505d1ba1c5`; branch: `main`; app version `0.2.3+568`; versionCode `568`.
- Workflow result: **success**. Android/Kotlin compilation, XML validation, ABI APK preparation, in-app update publication, universal APK upload and result checks all passed.
- Build output: `BUILD SUCCESSFUL in 1m 50s`.
- UI change: Notifications now has a dedicated bell action in the top app bar. The unread count badge is attached to the bell rather than the More button; the Notifications destination was removed from the More dropdown. This is the navigation/UI change only; it does not claim full Facebook-equivalent notification coverage.
- In-app updater: all four ABI APKs uploaded and the public manifest read back as versionCode 568 with four variants:
  | ABI | APK size (bytes) | Result |
  |---|---:|---|
  | `arm64-v8a` | 39,547,022 | Uploaded |
  | `armeabi-v7a` | 37,734,024 | Uploaded |
  | `x86` | 39,465,824 | Uploaded |
  | `x86_64` | 40,889,207 | Uploaded |
- GitHub artifacts: `NEXO-debug-APK` ID `15693175835` (55,913,870-byte artifact ZIP); `NEXO-build-log` ID `15692957934`; `NEXO-dependency-report` ID `15691938420`. All were present and unexpired at verification.
- Verification boundary: CI build, four ABI uploads and manifest read-back passed. The new bell has not yet been confirmed on a physical device; push display, real-time badge update and deep-link routing still need two-account/device acceptance tests.
- Notification completion backlog: add unread-only filtering; add per-item Mark as unread; correct all event-to-target deep links; audit event coverage for mentions/tags, birthdays and stories; validate reaction/comment/friend/follow/group/message/call/system events; verify real-time badge/list behavior and FCM delivery in foreground/background with two devices. Current DB event triggers and preference controls are a foundation, not a Facebook-equivalent finished feature.
- Play Protect / distribution investigation queued before the next notification implementation: current CI artifacts are debug APKs installed through a self-hosted update mechanism. Inspect the configured signing certificate, installer source and exact Play Protect warning text. Do not turn off, bypass or suppress Play Protect. A certificate change can break in-place updates, so do not replace the signing key without an explicit migration/install plan. Preferred long-term distribution is a Google Play testing/release track with Play App Signing; availability depends on the user's Play Console setup and Google review.


### Play Protect warning and distribution-signing audit — 3 December 2026

- User-reported symptom: Play Protect labels each NEXO update as dangerous and asks for confirmation. The exact on-device warning title/body and action buttons have not yet been supplied, so this must not be assumed to be either an unknown-app scan prompt or a confirmed harmful-app classification.
- Confirmed current build path: `.github/workflows/android-debug.yml` runs `assembleDebug`, restores/caches `~/.android/debug.keystore` as the stable debug signing identity, and publishes ABI-specific debug APKs to the public-read `nexo-app-updates` Supabase Storage bucket for the app's self-hosted updater.
- Confirmed Android install path: `AndroidManifest.xml` requests `android.permission.REQUEST_INSTALL_PACKAGES`; `AppUpdateRepository.kt` downloads the published APK, checks HTTPS-origin allowlisting, package name, version code, byte count and SHA-256, then the app launches Android's package installer. The OS remains responsible for signature continuity and Play Protect scanning.
- Root-cause assessment: direct APK distribution outside Google Play is a likely explanation for recurring unknown-app / scan prompts. It is not by itself proof of malware or a harmful-app verdict. Google distinguishes "App scan recommended"/"unknown to Play Protect" from "Harmful app blocked"/"Potentially harmful application"; these require different handling. See [Google Play Protect developer warning guidance](https://developers.google.com/android/play-protect/warning-dev-guidance) and [Play Protect user guidance](https://support.google.com/googleplay/answer/2812853/).
- Safety rule: do not disable Play Protect, hide the installer prompt, bypass scanning, or misrepresent the APK. If the prompt asks Google to scan an unknown app, allow the scan and record the result. If it explicitly says harmful/blocked, pause distribution, review sensitive permissions and SDKs, verify the downloaded artifact and signer, and use Google's official review/appeal process only after confirming the app complies.
- Preferred long-term path to avoid repeated internet-sideload prompts: publish an appropriately signed AAB through an eligible Google Play testing track and use Play App Signing. This requires an authorized Play Console account holder, Play Console app setup and signing-key decisions; those credentials/access are not connected to this GitHub workflow. A Play signing identity change will not update over APKs signed with the current debug key. Plan the transition as a controlled first Play install (likely uninstall/reinstall if the signer differs), test account sign-in/session recovery, and only then retire the self-hosted APK updater. Do not switch signing keys or change package distribution until the migration is approved and verified.
- Build status for app source before this audit: #568 succeeded; this README-only entry does not trigger another Android build.
- Blocking input for final diagnosis: obtain the exact Play Protect warning wording (or a screenshot with personal information obscured). Until that is known, no claim that a Play Protect harmful-app flag has been fixed is permitted.
- Notification work resumed at the user's direction on 3 December 2026. Distribution/security work remains separate; it does not block notification fixes. Remaining notification backlog is updated by the #569 checkpoint below.


### Call diagnostics correction — build #567 — 3 December 2026

- Workflow: [#567](https://github.com/djashiq94/NEXO-Android/actions/runs/47047858283)
- Branch: `main`; commit: `e2efe3c254549b7493b22fa64e762d60c832cfdc`; build job: **success**.
- APK artifact: `NEXO-debug-APK` ID `15690558808`, 55,913,190 bytes, unexpired at verification. Build log artifact ID `15692261174`; dependency report ID `15690668479`; both unexpired.
- `CallRepository` diagnostics now report `server_success_flag=omitted` separately from `accepted=true` when a valid participant token is returned. This removes the misleading `success=false` diagnostic for the observed successful token response.
- Coroutine cancellation is now rethrown after recording a `cancelled` diagnostic in call-session requests and incoming-call metadata loading, rather than being treated as an ordinary failure.
- Build verification confirms compilation and APK packaging only. Runtime call controls, incoming-call cancellation behavior, mixed-network calling, typing delivery, and push notifications remain to be tested on devices.
- README-only commits are excluded from the Android workflow by `paths-ignore: README.md`; this documentation update does not require a redundant APK build.
- Installation note from user screenshots: Android Google Play Protect displayed “App scan recommended” / “Play Protect hasn’t verified this app” while installing the GitHub-distributed APK. This is the OS's unverified-sideload warning, not an app diagnostic or proof of malware. The updater cannot confer Play Store verification; recommend scanning the APK and retain the normal Android install confirmation. Do not suppress or bypass Play Protect.


### Notification navigation checkpoint — build #568 — 3 December 2026

- Workflow: [#568](https://github.com/djashiq94/NEXO-Android/actions/runs/47050715715)
- Branch: `main`; commit: `3be1aaf60f1bcf07b6afa92629fd04505d1ba1c5`; result: **success**.
- Scope: moved the notification entry point into the top app bar while preserving the existing inbox and unread badge behavior.
- GitHub artifacts: `NEXO-debug-APK` ID `15693175835` (55,913,870 bytes); build log ID `15692957934`; dependency report ID `15691938420`. All were present and unexpired at verification.
- Verification boundary: compile/package only; notification navigation and live badge behavior still require device testing.

### Event-driven push dispatch and Android receipt diagnostics — build #569 — 3 December 2026

- Workflow: [#569](https://github.com/djashiq94/NEXO-Android/actions/runs/47052743598)
- Branch: `main`; source commit: `c90a70ca82790af6775478f220019bc35b806985`; version `0.2.3+569`; versionCode `569`; result: **success**.
- Android build: all workflow build steps completed successfully, including Kotlin/Compose compilation, ABI packaging, update publication and APK upload.
- GitHub artifacts: `NEXO-debug-APK` ID `15694175530` (55,914,538-byte artifact ZIP); build log ID `15694225370` (38,246 bytes); dependency report ID `15693088336` (11,863 bytes). All were present and unexpired at verification.
- Database: applied migration `nexo_push_event_driven_dispatch`. It extends the existing queue writer to request the push worker immediately after a notification is enqueued, coalesced to at most one dispatch request per originating transaction. The existing one-minute cron remains as a recovery fallback. Queue rows are still inserted only for active registered devices; worker claims remain service-role-only. Database inspection confirmed `anon` and `authenticated` cannot execute the internal queue-writer function; `service_role` can. A rollback-only enqueue probe left no durable queue row or push.
- Migration ledger reconciliation: Supabase recorded the applied migration as version `20261203064624`, while the first GitHub source filename currently uses `20261203070000`. Rename the tracked file to the actual applied version before the next migration batch; do not reapply the already-live DDL.
- Android FCM diagnostics added: token refresh/sync and device registration outcome (without token values), FCM receipt metadata (without message contents), notification permission/app-channel skip reasons, and local notification-display request. The default Firebase notification channel metadata is now declared in the manifest and the channel is created at app startup. Inbox Realtime subscription and change events are now recorded, retaining the 45-second fallback refresh.
- Live push evidence before this change: the minute cron was running successfully but could wait up to one minute to dispatch a newly queued notification. The queue contained delivered jobs and cancelled jobs; a subset of old cancellations explicitly reported `No active registered device found`. Device inventory at inspection had two active Android registrations and 20 inactive historical registrations (including old app versions). This makes token/device lifecycle and recipient device eligibility a separate remaining test.
- Social inbox investigation: live database contained 5 active comments and 6 active reactions. After checking post visibility, recipient preferences, active accounts and block relationships, 2 comments and 3 reactions met the current notification eligibility rules but no corresponding inbox rows existed. Both notification writer calls passed rollback-only tests, and both insert triggers are enabled. Actual rollback-only inserts into `post_comments` and `post_reactions` also passed: each trigger created/incremented its grouped inbox record inside the test transaction, and the transaction rolled back so no test row or push was retained. Therefore, the current insert-trigger path works in the live database; the older eligible events remain to be backfilled into the inbox without sending stale push alerts.
- Notification runtime boundary: a successful APK build and successful trigger probes do not establish delivery to an Android device. Install `+569` on the active test devices and inspect `push_token_sync_succeeded`, `push_device_registration_succeeded`, `push_message_received`, `push_display_requested`, `notification_realtime_subscribed` and `notification_realtime_change_received` during two-account tests.

**Notification implementation status after #571:**

- Source and migration ledger reconciliation: complete. Live Supabase versions `20261203064624`, `20261203065305`, and `20261203071626` now have matching files in this repository.
- Historical social inbox recovery: complete. The eligible historical comment/reaction groups were added to the inbox; no stale push alerts were enqueued.
- Event-driven dispatch: complete and database-probe verified. New queue jobs request the push worker through `pg_net` immediately after enqueue; the one-minute cron and five-minute stale-job recovery remain active as fallbacks.
- Notification trigger coverage: rollback-only smoke tests passed for follow, friend request, group invitation, direct message, post comment, and post reaction. Each test confirmed an inbox record and, where an active recipient device was selected, a push queue job. Test transactions were rolled back.
- Missed-call notifications: existing trigger/function is active and a real missed-call inbox/push history record is present.
- System announcements: admin-only publishing RPC is present. An integer-priority overload now adapts the Android client to the existing smallint RPC while preserving the original active-platform-admin check. The system announcements table remains unavailable for direct anon/authenticated table access.
- Exact post navigation, group-invitation navigation, notification preferences, quiet-hours UI, recipient-scoped inbox reads, unread badge, Realtime subscription and 45-second reconciliation are already implemented in source.
- Live queue inventory at this checkpoint: 17 delivered and 27 cancelled historical push jobs. Some cancellations are due to no active registered device or expired call invitations. This is historical queue state, not a failure of the new event-driven smoke test.
- Live device inventory at this checkpoint: two active Android registrations (one `0.2.3+568`, one `0.2.1`) and 20 inactive historical registrations (two `0.2.1`, eighteen `0.2.0`). Do not reactivate stale tokens. Active tokens are refreshed by the app on authenticated session and by FCM token-rotation callback.
- Android now records safe diagnostics for token sync/registration, FCM receipt, notification permission/channel skip reasons, display requests, and inbox Realtime subscription/change events. These logs do not include token values, message content or credentials.

**Only remaining acceptance work requires the owner-operated phones:** install `0.2.3+571` on both devices, sign in to the two test accounts, and perform a real event test in foreground, background and with the app closed. Confirm FCM display and tap routing, live inbox refresh/unread badge, and each category/preference/quiet-hours behavior on the recipient phone. A server-side FCM submission or a successful Android build does not prove that Android actually displayed the alert. The two-device checks must be recorded as pending until diagnostics from the phones verify them.



### Notification completion implementation checkpoint — builds #570–#571 — 3 December 2026

**Build #570 — superseded/cancelled**
- Workflow: [#570](https://github.com/djashiq94/NEXO-Android/actions/runs/47056426094)
- Branch: `main`; commit: `640ff9eede1ea394c06da91ea1272fa43fd276a7`.
- GitHub Actions cancelled the run when the follow-up commit triggered #571 under the workflow concurrency policy. The final reporting step marked the cancelled run unsuccessful because the workflow did not reach a success conclusion. This was a workflow cancellation, not a recorded Kotlin compilation error. Dependency report ID `15695466245` and build log ID `15694982999` were uploaded; no APK artifact was produced.
- Scope: reconciled the two previously applied Supabase migrations with their exact live migration versions in source control, and removed the misnamed duplicate dispatch migration path.

**Build #571 — verified success**
- Workflow: [#571](https://github.com/djashiq94/NEXO-Android/actions/runs/47056612100)
- Branch: `main`; commit: `adcaf742633997ed910041c418e7c665393456fa`; app version: `0.2.3+571`; versionCode: `571`.
- Result: **success**. All workflow steps passed, including Kotlin/Compose compilation, ABI APK creation, update publication, and artifact upload. Build output: `BUILD SUCCESSFUL in 2m 50s`.
- In-app update publisher successfully published version 571 with four device-specific ABI APK variants.
- Artifacts: `NEXO-debug-APK` ID `15695452970` (55,914,540-byte ZIP); `NEXO-build-log` ID `15695666819` (38,253 bytes); `NEXO-dependency-report` ID `15694408329` (11,864 bytes). All were present and unexpired at verification.

**Applied backend migrations now tracked at their live versions**
- `20261203064624_nexo_push_event_driven_dispatch.sql`
- `20261203065305_nexo_social_notification_inbox_backfill.sql`
- `20261203071626_nexo_system_announcement_priority_compatibility.sql`

**Database/security verification**
- Reconciled Supabase migration ledger with the three source migration files above.
- Confirmed the notification queue writer remains callable by `service_role` only; anon and authenticated roles cannot execute it.
- Confirmed the system-announcement integer overload is SECURITY INVOKER with empty search path; anon cannot execute it; authenticated callers still pass through the existing admin-gated smallint publisher.
- Confirmed the minute push worker cron and five-minute stale-job recovery cron remain active.
- A strict rollback-only follow probe confirmed the event transaction created a queue row and a `pg_net` POST request to the push worker. The transaction was rolled back; no test push was sent.
- Additional rollback-only event insert probes confirmed inbox + push-queue generation for friend requests, group invitations, direct messages, comments, and reactions. These probes did not leave test data or send test pushes.
- Historical comment/reaction backfill created two comment notification groups and three reaction notification groups, with no late push jobs.
- The in-app inbox currently contains one missed-call record, two message groups, two comment groups and three reaction groups. Unread totals are maintained by the existing unread-count RPC.

**Runtime acceptance boundary**
- The Android build and server-side event/queue tests are complete. Actual notification display and tap routing on both Android devices, in foreground/background/terminated states, have not been exercised in this session.
- The live inventory includes two currently active registrations; the inactive historical registrations remain inactive by design and must not be reactivated without a valid refreshed FCM token.
- Final acceptance requires install `0.2.3+571` on both phones and confirm `push_token_sync_succeeded`, `push_device_registration_succeeded`, `push_message_received`, `push_display_requested`, `notification_realtime_subscribed`, and `notification_realtime_change_received` where the applicable app state allows the app to observe those events. For OS-rendered background notification messages, confirm the visible notification and tap result directly on the device.
- Do not report the notification feature as fully acceptance-tested until both devices pass the actual delivery/display/routing checks. Keep Play Protect enabled during installation.


### Notification inbox controls — build #572 — 3 December 2026

- Workflow: [#572](https://github.com/djashiq94/NEXO-Android/actions/runs/47061330080)
- Branch: `main`; commit: `985a5d7d966a8315342defd9bf3f6dba183799f3`; app version: `0.2.3+572`; versionCode: `572`.
- Result: **success**. Kotlin/Compose compilation, ABI APK preparation, in-app update publication and artifact uploads all passed.
- Changes: Notifications now has an Unread filter backed by server-side paginated filtering; each notification card has an individual Mark as read / Mark as unread control. Existing Mark all read, delete, category filters, realtime subscription, unread count and deep-link handling are preserved.
- Android files: `NotificationsScreen.kt`, `NotificationsRepository.kt`.
- Backend migration: `20261203073000_nexo_notification_unread_controls.sql`, applied to the live Supabase project and tracked in source.
- Database checks: `nexo_notifications_get_feed(integer,integer,text,boolean)` and `nexo_notifications_mark_unread(uuid)` are SECURITY DEFINER with empty search_path; anon execution denied and authenticated execution granted. The mark-unread RPC scopes updates to the current authenticated recipient and active account.
- Artifacts: `NEXO-debug-APK` ID `15696009305` (55,918,227-byte ZIP); `NEXO-build-log` ID `15695984536` (38,249 bytes); `NEXO-dependency-report` ID `15697363731` (11,863 bytes). All were unexpired at verification.
- Verification boundary: build and database privilege checks passed; per-user UI behavior, unread count synchronization across two phones and Realtime updates remain part of owner-operated device acceptance.

**Remaining plan after #572**
1. Owner-operated two-device notification acceptance: foreground/background/terminated push display, tap routing, inbox realtime refresh, unread badge, category preferences and quiet hours. Do not claim this passed before device evidence.
2. Continue call diagnosis separately: validate RealtimeKit local/remote media control behavior and mixed Wi-Fi/cellular socket reliability; do not force-enable microphone/camera or treat a green build as a call test.
3. Continue typing indicator acceptance and harden reconnect behavior if diagnostics show channel loss or missing remote events.
4. Verify message send and notification trigger behavior with two accounts, including the previously observed notification RPC signature mismatch; the later successful message send is evidence of recovery for that one attempt, not proof of all cases.
5. Complete post/media, groups, stories, albums, privacy, and account workflows through focused two-account authorization and runtime checks; keep every untested item explicitly pending.
6. Preserve RLS, private media access, recipient scoping, migration/source reconciliation, diagnostic redaction and the direct-to-main workflow policy.


### RealtimeKit diagnostics initialization cleanup — build #573 — 3 December 2026

- Workflow: [#573](https://github.com/djashiq94/NEXO-Android/actions/runs/47062165524)
- Branch: `main`; commit: `c1caa34166dd63598f563d56421446a2fa7ce88f`; app version: `0.2.3+573`; versionCode: `573`.
- Result: **success**. Kotlin/Compose compilation, ABI APK preparation, in-app update publication and artifact uploads passed.
- Change: removed the premature local-media snapshot read performed immediately after registering the RealtimeKit self listener. The SDK's internal `_selfController` is not initialized at that point, so the diagnostic produced a misleading `UninitializedPropertyAccessException`. Local audio/video state is now sampled after SDK initialization and after room join, when the SDK exposes the local state.
- Added a safe `local_media_listener_registered` diagnostic event to show listener registration without reading uninitialized SDK state.
- No call controls, microphone/camera state, permissions, or SDK lifecycle behavior were force-changed. This is a diagnostics correctness fix, not proof that call controls or cross-network calls now work.
- Artifacts: `NEXO-debug-APK` ID `15696509789` (55,918,136-byte ZIP); `NEXO-build-log` ID `15698190404` (38,242 bytes); `NEXO-dependency-report` ID `15697064382` (11,866 bytes). All were unexpired at verification.
- Remaining: two-device tests of local/remote mic and camera controls, mixed Wi-Fi/cellular connectivity, socket reconnection and call termination remain pending. Existing typing broadcast and notification delivery also still require two-account/device acceptance.


### Social event notifications — builds #574–#575 — 3 December 2026

**Build #574 — superseded/cancelled**
- Workflow: [#574](https://github.com/djashiq94/NEXO-Android/actions/runs/47063029713)
- Commit: `d3debad8497ea44a918521d1d440f857af384b0b`.
- Cancelled by the workflow concurrency policy when the follow-up push-worker change triggered #575. This was supersession, not a reported Kotlin compilation failure; #575 built the combined final source.

**Build #575 — verified success**
- Workflow: [#575](https://github.com/djashiq94/NEXO-Android/actions/runs/47063149846)
- Branch: `main`; commit: `a186435f38962afe6d28771d1ecb279b055ecc4b`; app version: `0.2.3+575`; versionCode: `575`.
- Result: **success**. Kotlin/Compose compilation, ABI APK preparation, in-app update publication and artifact uploads passed.
- Artifacts: `NEXO-debug-APK` ID `15698267832` (55,920,435-byte ZIP); `NEXO-build-log` ID `15698407589` (38,246 bytes); `NEXO-dependency-report` ID `15698071349` (11,866 bytes). All were unexpired at verification.

**New notification coverage**
- Username mentions: `@username` in new/edited posts and comments creates a social inbox notification and queues a push alert when the mentioned member can view the post. Audience checks cover Public, Friends and Followers posts; self-mentions, inactive accounts and blocked pairs are skipped. Notifications group by post/comment and recipient to avoid duplicate unread rows.
- Friend birthdays: daily database job checks birthdays at 00:05 Bangladesh time. It notifies active friends only when the birthday member's DOB visibility is Public or Friends and the recipient has birthdays enabled. The job uses the existing private DOB field and does not expose DOB to the client.
- Story views: a viewer of an active story creates a grouped in-app notification for the story owner. The notification opens the owner's profile; story-view events do not enqueue push alerts.
- Settings now has separate Mentions and tags, Birthdays and Story views switches. All three preferences default to enabled and can be turned off.
- The push worker now maps mention and birthday event types to their matching recipient preferences instead of falling through to the generic category path.
- Migration: `20261203081000_nexo_mentions_birthdays_story_notifications.sql`; applied to the live Supabase project and tracked in source.
- Scheduled job: `nexo-daily-birthday-notifications`, active at `5 18 * * *` UTC (00:05 Asia/Dhaka).
- Edge Function: `nexo-push-worker` deployed as version 9 with JWT verification still enabled.

**Verification and boundaries**
- Rollback-only SQL smoke tests passed for post mentions, story views and daily birthday generation using an existing active friendship pair. The test transaction was rolled back; no test notification, queue row or user-data change was retained.
- The new preference columns and RPC were applied. Android build #575 confirms the settings UI and preference model compile.
- Device delivery/display, tap routing, realtime inbox updates and user-facing story navigation still require two-account phone acceptance. Story-view notification opens the profile rather than automatically launching the story viewer. Mention entry currently uses typed `@username`; an autocomplete picker is not included.
- Keep phone acceptance pending until real device diagnostics verify foreground/background/terminated delivery, notification routing and preference behavior.


### Calling reliability diagnostics — build #576 — 3 December 2026

- Workflow: [#576](https://github.com/djashiq94/NEXO-Android/actions/runs/47065142074)
- Branch: `main`; commit: `50f1ab9b6db1156eb9fef0f1f4fca062584cf414`; app version: `0.2.3+576`; versionCode: `576`.
- Result: **success**. All workflow steps completed successfully, including Kotlin/Compose compilation, ABI APK creation, public in-app update publication and artifact upload.
- Build output: `BUILD SUCCESSFUL in 2m 48s`.
- In-app updater published version 576 with four ABI-specific APK variants and verified the public `latest.json` manifest.
- Artifacts: `NEXO-debug-APK` ID `15699845587` (55,921,098-byte ZIP); `NEXO-build-log` ID `15697844433` (38,243 bytes); `NEXO-dependency-report` ID `15699577090` (11,866 bytes). All were present and unexpired at verification.
- Android change: `CallRepository.kt` now samples both RealtimeKit socket state and media-connection state after SDK initialization, after room join, and when socket state changes. This makes it possible to distinguish signaling/socket interruption from the WebRTC media connection state.
- Android network diagnostics: a call-scoped `ConnectivityManager.NetworkCallback` records default network availability, transport changes, internet validation, metered state and network loss during the call. It deliberately does not read or log SSIDs, IP addresses, phone numbers or cellular identifiers. The callback is unregistered when the call ends.
- Compatibility: the app remains pinned to RealtimeKit UI Kit 3.2.0 and its aligned Core SDK 3.2.0. The newer Core 3.3.0 release does not have a matching 3.3 UI Kit release in the current documentation; do not force a Core-only upgrade independently.
- Evidence: the new Kotlin code compiled and the APK was published. No live two-phone call was performed as part of this CI run, so this is a diagnostics/observability improvement—not proof that microphone/camera controls or mixed-network calls are fixed.

**Next implementation plan after #576:**

1. Fix typing subscription lifecycle: remove the unnecessary `currentUserId` effect key that can restart the private typing channel when conversation loading populates the ID; ensure the authenticated user is resolved once for that channel and keep RLS unchanged.
2. Add explicit expected-event cancellation/cleanup for typing subscription attempts so a cancelled effect does not later report a false `expected_event_missing` timeout.
3. Add bounded retry/reconnect handling for a genuinely failed typing subscription, without creating parallel channels or leaking stale typing state.
4. Use #576 diagnostics on both phones to compare `socket_state`, `realtime_connection_snapshot`, `android_network_*`, local audio/video state and remote audio/video updates during one controlled audio and one video call.
5. If the call report shows media-producing/consuming failure while socket is connected, isolate ICE/TURN/media transport; if only socket is lost, isolate signaling transport. Do not change call media defaults or force-enable user microphones/cameras.
6. Continue message delivery/read-receipt and notification two-account acceptance tests; then run focused post/media, group, story/album and privacy checks, followed by security/performance review.
7. Final acceptance remains device-dependent: both phones must exercise mixed Wi-Fi/cellular calling, both directions of audio/video controls, typing indicators, messaging, foreground/background notifications, and call termination. A green build alone is not runtime acceptance.


### Typing realtime lifecycle stabilization — build #577 — 3 December 2026

- Workflow: [#577](https://github.com/djashiq94/NEXO-Android/actions/runs/47066106762)
- Branch: `main`; commit: `87e447bf504aa8af2e599e4cd6599f72f4c1434e`; app version: `0.2.3+577`; versionCode: `577`.
- Result: **success**. Every workflow step completed successfully, including Kotlin/Compose compilation, ABI APK preparation, in-app update publication and artifact upload.
- Build output: `BUILD SUCCESSFUL in 2m 49s`. Updater published `0.2.3+577` with four ABI APK variants; the public `latest.json` manifest was read back and verified at versionCode 577.
- Artifacts: `NEXO-debug-APK` ID `15698544089` (55,923,136-byte ZIP); `NEXO-build-log` ID `15698239409` (38,240 bytes); `NEXO-dependency-report` ID `15699182951` (11,870 bytes). All were present and unexpired at verification.
- Android change: `ChatScreen.kt` no longer keys the private typing subscription to `currentUserId`, which is loaded after ChatScreen composition. It resolves the authenticated user directly when the conversation effect starts, avoiding a second channel subscription when the Compose state copy changes.
- Failure recovery: genuine subscribe/join failures now retry sequentially with bounded exponential backoff (1–16 seconds, capped at 16 seconds). The previous channel and collector are cleaned up before the next attempt; no parallel typing channels are created.
- Diagnostic correctness: `NexoDiagnostics.cancelExpected()` removes the timer for a cancelled/failed expected event. Cancelled subscription attempts no longer later produce a misleading `expected_event_missing` timeout.
- Privacy: the existing private `nexo:typing:<conversation UUID>` channel and active-conversation-member Realtime RLS policies are unchanged. No message content is added to diagnostics.
- Verification boundary: this build proves compilation and packaging only. The typing indicator still needs two-account phone testing in both directions, including disconnect/reconnect, before it can be marked runtime-fixed.

**Call-control investigation after #577:**
- The current app builds the Cloudflare RealtimeKit UI Kit 3.2.0 (aligned with Core 3.2.0) and launches the vendor-managed `RtkMeetingActivity` via `RealtimeKitUI.startMeeting()`.
- Cloudflare's Android UI Kit documentation describes the default full meeting activity and separately documents custom controlbar components (`RtkMeetingControlBarView`, `RtkMicToggleButton`, `RtkCameraToggleButton`) that must be activated with the `RealtimeKitClient` after room join.
- The current app's default UI Kit activity should manage its own components. Do not assume missing activation in the default activity without device evidence or source/API verification. Next, inspect the pinned UI Kit 3.2.0 integration and implement a controlled, app-owned controlbar test only if it can be integrated without replacing the working meeting lifecycle, participant grid, audio routing, dialogs, or leave behavior.
- Continue to compare socket state, media connection state (producing/consuming), Android network changes, local audio/video callbacks and remote participant media callbacks from build #576 diagnostics.
- Do not force-enable microphone or camera. Preserve explicit user action and Android permission prompts.

**Remaining roadmap after #577:**
1. Complete call-control behavior and mixed-network signaling/media reliability using the new diagnostics; if necessary, add a safe app-owned controlbar experiment built on supported RealtimeKit views.
2. Verify typing indicators in both directions, including retry/reconnect and stale-indicator cleanup, on two devices.
3. Verify messages, receipts, group conversations, requests, attachments, and chat privacy across two accounts.
4. Run focused social workflow and authorization tests for posts/media, comments, reactions, follows, friendships, groups, stories and albums.
5. Review RLS/grants, private Storage access, authentication/session handling, diagnostics redaction, and network/performance behavior.
6. Complete end-to-end two-phone acceptance for calls, messaging, notifications and the main social workflows. Keep all device-only checks explicitly pending until tested.


### Remote participant lifecycle diagnostics — build #578 — 3 December 2026

- Workflow: [#578](https://github.com/djashiq94/NEXO-Android/actions/runs/47067359686)
- Branch: `main`; source commit: `8396872c8724856949ed14076184c8e785b02752`; app version: `0.2.3+578`; versionCode: `578`.
- Result: **success**. All Actions steps completed successfully, including Kotlin/Compose compilation, ABI APK packaging, in-app updater publication and artifact upload.
- Build output: `BUILD SUCCESSFUL in 2m 12s`. The public update manifest was read back and verified at versionCode 578 with four ABI APK variants.
- Artifacts: `NEXO-debug-APK` ID `15700500580` (55,922,980-byte ZIP); `NEXO-build-log` ID `15701500509` (38,240 bytes); `NEXO-dependency-report` ID `15700340469` (11,866 bytes). All were present and unexpired at verification.
- Android change: the existing `RtkParticipantsEventListener` now records remote participant join/leave events and the current remote participant count. Participant IDs are held only in a transient in-memory set for deduplication/counting; they are not written to diagnostics.
- Existing remote audio/video/screen-share state callbacks remain unchanged. Combined with #576's socket/media state and Android network snapshots, the next device report can distinguish: no remote participant joined, remote participant joined without publishing media, remote track state changed, or network/media connection interrupted.
- No changes to microphone/camera defaults, permissions, call UI layout, room lifecycle, or media publication behavior were made.
- Verification boundary: build and artifact publication passed. No two-device call was run in this workflow, so the remote-participant diagnostic path still requires a real call test.

**Next roadmap after #578:**

1. Install `0.2.3+578` on both test phones and run one audio call and one video call. Compare remote participant join/leave count, local audio/video updates, remote audio/video updates, socket state, media connection snapshots and Android network changes.
2. Diagnose microphone/camera controls using that evidence. The default `RtkMeetingActivity` owns the complete vendor UI lifecycle; do not replace it with a custom screen until the default controlbar is shown to be faulty. A custom controlbar must activate documented RealtimeKit controls only after a successful room join and must preserve the participant grid, dialogs, audio routing, and leave behavior.
3. Test mixed Wi-Fi/cellular calling separately from same-network calling; distinguish signaling/socket failure from media transport failure before changing network configuration.
4. Verify typing indicator behavior in both directions after #577, including genuine subscription retry, stale-indicator cleanup and message sending unaffected by Realtime subscription failures.
5. Continue message acceptance for direct/group conversations, message requests, delivery/read receipts, attachments and privacy.
6. Complete social workflow authorization and runtime checks for post/media, groups, follows/friendships, stories and albums.
7. Review database RLS/grants, private Storage access, session handling, diagnostic redaction and performance; retain the direct-to-main and README-after-build policy.
8. Final acceptance remains device-dependent. Do not label calls, messaging or social flows fully verified until both test accounts exercise them on real devices.


### CI storage-quota failure — build #579 — 3 December 2026

- Workflow: [#579](https://github.com/djashiq94/NEXO-Android/actions/runs/47068407116)
- Branch: `main`; source commit: `c9a9a4200d690a88898df7bc5432448af3881c22`; workflow result: **failure before Android compilation**.
- Exact failure: GitHub Actions rejected the `NEXO-dependency-report` upload with `Failed to CreateArtifact: Artifact storage quota has been hit. Unable to upload any new artifacts.`
- Because that step failed before project verification, dependent Kotlin compilation, ABI packaging and in-app update publication were skipped. #579 gives **no compile verdict** for its source changes; those changes remain on `main` and need a later successful build.
- Source changes in #579: conversation Realtime subscription retry/recovery and bulk conversation read-receipt handling in `ChatScreen.kt`. They have not been reverted.
- No build artifacts were produced by #579. The last verified APK remains build #578 (`0.2.3+578`).

**CI recovery after #579**
- The dependency-report, build-log and APK uploads are now best-effort. An exhausted GitHub Actions artifact quota can no longer stop Kotlin compilation, ABI packaging or Supabase in-app update publication.
- The Supabase in-app updater remains the primary APK distribution route. GitHub APK/log artifacts may be unavailable until GitHub storage quota is freed; this will be reported rather than presented as an artifact upload success.
- The next workflow run will compile all source currently on `main`, including #579's chat realtime/read-receipt changes and the prior #576–#578 changes.


### CI verification — build #580 — 3 December 2026

- Workflow: [#580](https://github.com/djashiq94/NEXO-Android/actions/runs/47069463412)
- Branch: `main`; source commit: `66947c0eb47ea20b5b6dd8bb3d6e9881a7467a8b`; result: **success**.
- **Compilation:** `clean assembleDebug` completed successfully in 5m 31s with `BUILD_STATUS=0`. The workflow's Kotlin diagnostic scan returned no compiler-error matches. This is the first compile verdict covering #579's Realtime subscription recovery and bulk read-receipt changes.
- **ABI packaging:** all four device-specific APKs were prepared:
  - `arm64-v8a`: 39,557,690 bytes
  - `armeabi-v7a`: 37,744,692 bytes
  - `x86`: 39,476,492 bytes
  - `x86_64`: 40,899,875 bytes
- **In-app update publication:** version `0.2.3+580` (versionCode `580`) was published to the NEXO update Storage bucket. The workflow fetched `latest.json` after publication and verified the matching versionCode and exactly four ABI variants.
- **GitHub artifact quota remains exhausted:** uploads of the dependency report, complete build log and debug APK were rejected with `Failed to CreateArtifact: Artifact storage quota has been hit`. These upload steps are best-effort and no longer fail the build; the GitHub Actions run has no downloadable artifacts. The Supabase in-app update publication succeeded independently.
- **Source coverage:** #580 itself changes CI/README handling only. Its successful build compiled the #579 chat realtime reconnect/read-receipt changes together with the existing #576–#578 call diagnostics and participant-state changes. No runtime or two-device test is implied by a green build.

**Next roadmap after #580:**

1. Install/update to `0.2.3+580` on both test phones using the in-app update flow. Confirm that the update prompt is shown before installation and that the installed version changes to 580.
2. Test direct and group chat on both accounts. Verify message delivery, bulk read-receipt consistency in both directions, realtime reconnect/recovery after temporary network loss, and that sending messages remains usable while the realtime subscription recovers.
3. Test typing indicators in both directions, including stale-indicator cleanup and recovery after a connection interruption.
4. Repeat audio and video call tests with the phones on different mobile-data networks. Capture NEXO diagnostics from both devices and compare socket/signaling state, participant join/leave events, media connection state and Android network changes before changing call-engine settings.
5. Continue end-to-end acceptance for message requests, attachments, privacy, posts/media, groups, follows/friendships, stories and albums; separately review database RLS/grants, private Storage authorization, session handling, diagnostics redaction and performance.
6. Keep this README current after every successful workflow: record the source commit, compile result, APK/update publication state, artifact availability, known limitations and the next concrete test plan. Do not mark runtime features verified until tested with both accounts on real devices.


### CI verification and Actions retention cleanup — build #581 — 3 December 2026

- Build workflow: [#581](https://github.com/djashiq94/NEXO-Android/actions/runs/47085748714)
- Branch: `main`; source commit: `16facdeb22f08d21569240c783dde543506f0cd2`; result: **success**.
- Compilation, XML validation, APK packaging and Supabase in-app update publication all completed successfully. The published version is `0.2.3+581` (versionCode `581`) with four ABI variants; the manifest was read back and verified.
- GitHub artifact storage was still exhausted when #581 ran. The dependency-report, build-log and debug-APK upload attempts were best-effort and did not block the successful build or Supabase publication. The #581 artifact inventory was empty at verification time; do not treat its green conclusion as proof those GitHub downloads exist.
- A new retention workflow was added at `.github/workflows/cleanup-old-runs.yml`. Its first execution [completed successfully](https://github.com/djashiq94/NEXO-Android/actions/runs/47085748576): it found the old Android build history, deleted **402** completed obsolete run records and their associated artifacts, reported **0** deletion failures, and retained the latest six Android build run records. The cleanup does not delete workflow definitions or source commits.
- The repository's Actions run list reduced to seven total records at verification: six retained Android builds plus the cleanup workflow's own run.
- The first post-cleanup build is #582. Its dependency-report/APK/log upload outcomes will determine whether GitHub artifact storage is available again; do not infer that solely from the cleanup job's success.

**Next roadmap after #581:**

1. Verify build #582 compiles the typing-indicator heartbeat change and whether GitHub artifact uploads now succeed after the 402-run cleanup.
2. Install the latest published version on both test phones. Confirm the in-app update check displays the available version and asks for approval before installation.
3. Test typing indicators in both directions with a continuous typing session longer than six seconds, then pause, clear the draft, switch conversations and disconnect/reconnect one device. Confirm active indicators stay visible and stale indicators clear.
4. Test direct/group chat delivery, batched read receipts and realtime recovery on two accounts. Confirm messages remain sendable while live subscriptions recover.
5. Repeat audio/video calls across different mobile-data networks and compare socket/signaling, participant join/leave, media-state and Android network diagnostics. Runtime acceptance remains pending until both phones are actually tested.


### Facebook-inspired profile pages — 3 December 2026

- Reworked the signed-in member profile into a social-network profile layout: cover image with overlapping profile avatar, member identity, bio/location, Edit Profile and Create Post actions, relationship totals, and Posts/About sections. The existing edit flow remains responsible for profile/cover photo selection, cropping and upload.
- Reworked the other-member profile body into Posts/About sections while retaining its existing friend-request, accept/reject/cancel, unfriend, follow/unfollow, messaging, presence, block/restrict and paginated relationship-list actions.
- Both profile timelines use the existing full-featured `LivePostCard`, including post text/media, Like, comments, and owner-only edit/delete controls. Pagination and refresh are handled independently of the Home feed.
- Added `NexoProfileTimeline.kt` and made `LivePostCard` reusable by the profile screen. The initial profile-timeline load state was corrected so the first load is not short-circuited.
- Added migration `20261203110000_nexo_profile_timeline_and_my_counts.sql`; applied successfully to Supabase project `ruerfdxpbywfyqtgzopi`.
  - `nexo_posts_get_member_profile` enforces the member's profile audience, mutual block exclusion and the existing per-post audience helper before returning timeline rows.
  - `nexo_get_my_profile_counts` returns the signed-in user's Friends / Followers / Following totals.
  - Both functions use a SECURITY DEFINER body with an empty search_path; catalog verification confirmed execution for `authenticated` and no execution for `anon` or `PUBLIC`.
- Profile UI and repository commits: `cc764eef`, `34e90fe8`, `69d1a65e`, `de9f1042`, `3b89baee`, `cb14127a`, `b1dd32d3`, `686cb6eb`, `362f8c9d`, `61c71ed6`. Supabase migration source/application commits: `edf05f51`, `f44b9451`.
- CI verification: workflow [#594](https://github.com/djashiq94/NEXO-Android/actions/runs/47094699097) completed successfully for the initial profile implementation. The expanded profile galleries, feed scopes, pagination and reactions were subsequently compiled and published in build #596 (see the latest section below).
- Runtime acceptance remains pending: test both profile types with two accounts and verify public / friends / restricted profile access, public/friends/followers/only-me post audiences, blocked-pair behavior, post media, reactions/comments, and relationship controls. Also verify photo/cover visibility and small-screen/light/dark layouts. A successful compile does not replace these tests.

**Next roadmap after profile UI implementation:**

1. Finish CI #594 and record the APK/update publication result.
2. Test own and other-member profile navigation on both phones; confirm the Friends count opens the existing Friends destination and Create Post opens the Home composer.
3. Verify profile and post privacy with two accounts, including a blocked pair and each post audience.
4. Verify profile post media, Like, comments, editing/deletion, pagination and refresh. Confirm only the owner sees post edit/delete controls.
5. Continue the broader profile/social privacy audit, then move to the remaining Posts, Groups and Albums acceptance items in the Master Development Roadmap.


### CI verification — Facebook-inspired profiles — build #594 — 3 December 2026

- Workflow: [#594](https://github.com/djashiq94/NEXO-Android/actions/runs/47094699097)
- Branch: `main`; source commit compiled: `61c71ed6e9db47cc9f7651df704d61db6cdbadd6`; workflow result: **success**.
- Android compilation: `clean assembleDebug` completed with `BUILD_STATUS=0`; the workflow log reports `BUILD SUCCESSFUL in 3m 11s`. The Kotlin diagnostic scan produced no compiler errors.
- Android XML/project validation, resource installation, ABI-specific packaging and all remaining non-upload steps completed successfully.
- In-app update: `0.2.3+594` (versionCode `594`) was published to Supabase Storage. The workflow fetched the public update manifest after publication and verified versionCode `594` plus exactly four ABI variants.
- GitHub Actions artifact quota is **still exhausted**. The dependency-report, build-log and APK artifact uploads were rejected with `Failed to CreateArtifact: Artifact storage quota has been hit`; GitHub's artifact inventory for #594 is empty. These uploads are best-effort and did not fail the build. Use the in-app updater as the current APK distribution route.
- Profile implementation coverage: self-profile header, edit/create-post navigation, relationship counts, Posts/About tabs, privacy-filtered other-member profile tabs and profile timelines using the shared post card are now included in a successful Android build.
- Supabase migration `20261203110000_nexo_profile_timeline_and_my_counts.sql` is applied. Both new RPCs were catalog-checked: authenticated execution is enabled; anon/PUBLIC execution is disabled; both have an empty `search_path`.
- Verification boundary: build and update publication passed, but no two-account device test was run by this workflow. Public / Friends / restricted profile access, per-post audiences, block behavior, profile media, social actions and small-screen/light-dark layout acceptance remain pending.

**Next roadmap after #594:**

1. Install/update to `0.2.3+594` on both test phones through the in-app update flow. Verify that the app asks for approval before installation and that the installed version becomes 594.
2. On both accounts, test own profile and other-member profile navigation, Edit Profile, Create Post, Friends count, Posts/About tabs and relationship actions.
3. Test profile visibility (Public / Friends / Only me), post audience (Public / Friends / Followers / Only me), block behavior and profile-photo/cover visibility using separate accounts.
4. Test profile timelines with text, photo and video posts; Like, comments, edit/delete permissions, refresh and pagination. Confirm edit/delete are visible only to the post owner.
5. Keep runtime acceptance marked pending until these two-account checks have been performed; continue the wider Posts, Groups and Albums work in the Master Development Roadmap.



### Facebook-inspired profiles, timelines and Home feed — 3 December 2026

**Profile pages**

- The signed-in member profile now has the social-network profile structure: cover image and overlapping avatar, introduction and location, relationship totals, Edit Profile and Create Post actions, and **Posts / Photos / Friends / About** sections.
- Other-member profiles have **Posts / Photos / Friends / About** sections too. The Friends section is only offered when the member's friend-list privacy setting permits it. Existing friend requests, follow/unfollow, messaging, presence, block/restrict, and relationship-list behavior are retained.
- The Photos section is a three-column gallery of images/videos shared in posts. It uses a dedicated authenticated RPC and private signed media URLs. It is not yet a standalone album creator or a Featured Photos editor.
- Profile timelines reuse the full post card for media, reactions, comments and owner-only edit/delete. They keep independent pagination and refresh rather than depending on the Home feed's current page.

**Home / News Feed**

- Added separate **For you / Friends / Following** feed scopes. Each scope uses the server-side relationship filter and post-audience check; blocked pairs are excluded. The feed remains newest-first, not an algorithmically ranked recommendation feed.
- Added paginated loading after the initial 30 posts, with stale-request protection when changing feed scopes.
- Replaced the single Like action with the seven supported reactions: Like, Love, Care, Haha, Wow, Sad and Angry. Post author identity in a feed card opens that member's profile.
- Existing Stories create/view, photo/video post composer, audience selection, quick-friends/presence strip, comments, and post edit/delete were preserved.

**Database and privacy**

- Added and applied `supabase/migrations/20261203123000_nexo_social_feed_and_profile_media.sql` to Supabase project `ruerfdxpbywfyqtgzopi`.
- `nexo_posts_get_feed_scoped` applies the For you / Friends / Following filters, per-post audience rules, mutual block exclusion, and name/username discovery controls.
- `nexo_posts_get_member_media` checks profile visibility, blocks, and each post's audience before media is signed and displayed.
- `nexo_posts_get_member_profile` now respects name and username discovery preferences in its timeline rows.
- Catalog checks confirmed all three RPCs are SECURITY DEFINER with an empty `search_path`, executable by `authenticated`, and not executable by `anon` or `PUBLIC`.
- The broader Supabase Advisor still reports project-wide findings that were not changed by this work: one anon-executable diagnostic audit function (`nexo_capture_diagnostic_audit()`), leaked-password protection disabled, and existing SECURITY DEFINER / RLS performance warnings. These require a separate database-security cleanup; this release does not claim the full project is warning-free.

**CI and release verification — build #596**

- Workflow: [#596](https://github.com/djashiq94/NEXO-Android/actions/runs/47098719687)
- Source commit: `16e78e1fec19cf0f1e9bf6272f248c6b22cd5911`; branch: `main`; result: **success**.
- Android `clean assembleDebug` completed with `BUILD_STATUS=0`; the workflow log reports `BUILD SUCCESSFUL in 1m 33s`. Kotlin/Compose diagnostics and Android XML checks completed without errors.
- In-app updater release: **`0.2.3+596`** (versionCode `596`). The workflow uploaded and read back the `latest.json` manifest, confirming four ABI variants.
- Uploaded Supabase APK sizes: arm64-v8a **39,640,802 bytes**; armeabi-v7a **37,827,800 bytes**; x86 **39,559,600 bytes**; x86_64 **40,982,983 bytes**.
- GitHub Actions artifact storage is still exhausted. Its dependency-report, build-log and APK artifact uploads failed with `Failed to CreateArtifact: Artifact storage quota has been hit`; no GitHub Actions artifact is available for #596. Supabase in-app update publication succeeded independently.

**Remaining Facebook-style differences / scope boundary**

- NEXO does not yet have a ranked recommendation algorithm or a dedicated Reels-style browsing surface. Unified media viewing, post sharing/reposting, profile photo albums and owner-curated Featured profile content are implemented in source and CI-verified; device acceptance remains pending. The Photos gallery aggregates post attachments, while Albums and Featured are separate profile sections.
- These are separate product features, not build failures. The completed scope is the core profile structure and interactive social feed described above, not a claim of complete Facebook feature parity.

**Next stage — two-account device acceptance (not run by CI)**

1. Install/update to `0.2.3+596` on the test phones through NEXO's in-app updater. Confirm the update prompt asks for approval and the installed version becomes 596.
2. Check own and other-member profile navigation, cover/avatar display, Posts / Photos / Friends / About sections, Edit Profile, Create Post, friend/follow/message actions and friend-list visibility.
3. With two accounts, test Public / Friends / Only me profile visibility, public/friends/followers/only-me post audiences, name/username discovery toggles, both directions of blocking, and confirm hidden posts/media never appear in timelines or Photos.
4. Test all seven reactions, comments, post editing/deletion permissions, refresh and page loading in both Home and member timelines. Confirm For you, Friends and Following each show the correct authors and only their visible posts.
5. Check text/image/video posts, Stories create/view, notification-to-post navigation, slow/interrupted networks, small screens and light/dark appearance. Do not mark runtime acceptance complete until both accounts have passed these checks.



### Unified profile/feed media viewer — CI verification, build #611 — 3 December 2026

- Workflow: [#611](https://github.com/djashiq94/NEXO-Android/actions/runs/47150591348)
- Branch: `main`; source commit: `41f6fdff6efdd1724e7fcee7e54dd787fa80a954`; result: **success**.
- Android build: `clean assembleDebug` completed successfully in 2m 3s with `BUILD_STATUS=0`. The Kotlin compilation diagnostic scan reported no compiler-error matches. Android project/XML validation also passed.
- Version published: **`0.2.3+611`** (versionCode `611`). The workflow uploaded and read back `latest.json`, verifying versionCode 611 and all four ABI variants.
- Published APK sizes: arm64-v8a **39,653,418 bytes**; armeabi-v7a **37,840,420 bytes**; x86 **39,572,220 bytes**; x86_64 **40,995,603 bytes**.
- GitHub Actions artifact inventory for #611 was empty; the verified distribution route is the Supabase in-app updater. No GitHub downloadable APK artifact is claimed.
- Source changes in this release:
  - `LiveFeedScreen.kt`: feed attachments now open in the unified NEXO media viewer instead of opening videos in an external app.
  - `NexoProfileMediaGallery.kt`: profile media gallery images and videos use the same in-app viewer.
  - `NexoImageViewer.kt`: replaced the image-only viewer entry point with `NexoMediaViewer`, which displays images and provides in-app Android video playback with media controls and playback cleanup on dismissal.
- No Supabase migration, new bucket, new permission, or new dependency was required for this stage.
- Verification boundary: compile, ABI packaging and updater publication are green. Actual image/video playback, orientation changes, slow-network buffering, media errors and device-specific behavior still require device testing. The next implementation work should improve viewer error/retry behavior and playback resilience if source review or later testing reveals gaps; do not call device playback verified from CI alone.

### Facebook-inspired Home and profile enhancement — implementation roadmap (updated 3 December 2026)

This roadmap is the active implementation plan for the remaining Facebook-inspired Home/profile differences. It supersedes the earlier snapshot that listed the full-screen viewer as missing. Work proceeds in the order below, with focused source/backend changes, a green Android workflow after each meaningful stage, README updates after each successful build, and no device-test completion claims until the user performs the consolidated test round. Preserve existing profile, privacy, feed, Stories, relationships, messaging, notifications, groups and call functionality. Calling-service work remains paused and outside this roadmap.

**Already present in NEXO and to preserve**
- Own and other-member profile pages with cover/avatar, profile introduction, Posts / Photos / Friends / About sections, profile timeline, relationship counts and existing edit/navigation actions.
- Existing profile privacy, friend-list privacy, discovery settings, friend/follow/message/block/restrict actions and online/last-seen privacy.
- Home feed scopes For you / Friends / Following, chronological pagination, post audiences, photo/video post attachments, Stories, presence strip, seven reactions, comments and owner-only post editing/deletion.
- The Photos profile tab is a media gallery of post attachments. It is not yet a user-managed album system or Featured Photos editor.
- The unified image/video viewer now exists in source and passed build #611; it still needs device acceptance.

**Stage 1 — unified media experience — source/CI complete; device acceptance pending**
1. The feed and profile Photos gallery use the same in-app `NexoMediaViewer` for images and videos.
2. The viewer now has loading and error states, retry controls, native video controls and playback cleanup on retry/dismiss.
3. Build #611 verified the first unified viewer implementation; build #612 verified the viewer hardening.
4. Acceptance still pending on a device: images/videos from Home and profile Photos, playback controls, close/reopen, rotation/configuration changes, weak network, expired signed URLs and media error recovery. CI compilation is not a substitute for this runtime test.

**Stage 2 — post sharing and reposting — source/backend/CI complete; device acceptance pending**
1. **Share to conversation:** choose an existing direct or group conversation. The message stores a typed `post_share` reference, not a copied caption or media object. Chat renders a privacy-checked preview and opens the original post in Home.
2. **Share to feed / repost:** publish an attributed reference to the original post with optional commentary and a separate audience. The original caption/media are not duplicated. The feed and profile timelines render the original author/content/media inside the repost.
3. Reposts are one level deep: a repost cannot be reposted again; users can share the original post instead. Duplicate reposts by the same member are prevented.
4. Original audience remains authoritative. Recursive authorization checks the source post on every read and media request; block relationships, source deletion and later audience changes invalidate access. Reactions and comments on reposts use the same authorization helper.
5. Supabase migrations applied and recorded: `nexo_post_shares`, `nexo_feed_reposts`, and `nexo_repost_interaction_authorization`. RPCs are authenticated-only, SECURITY DEFINER with an empty search path; direct authenticated table writes remain disabled.
6. Android build #627 passed Kotlin compilation, APK packaging for all four ABIs and in-app update publication as `0.2.3+627`. Source build commit: `4e6d239cf6e8933c7ac0fc389feaf50d2a16f0ab`; database migration files are also committed on `main`.
7. Acceptance still pending on two accounts/devices: share-to-chat, tap-through, public/friends/followers/only-me audiences, repost attribution/commentary, duplicate prevention, blocked pairs, deleted/hidden/private source posts, and attachment access. Do not call the feature runtime-tested until this matrix is completed.

**Stage 3 — standalone profile photo albums — source/backend/CI complete; device acceptance pending**
1. Added dedicated `profile_photo_albums` and `profile_photo_album_items` tables, separate from conversation albums, with RLS enabled and direct authenticated table access revoked.
2. Added a private `nexo-profile-album-media` Storage bucket with a 25 MB per-photo limit and JPEG, PNG, WebP and GIF MIME allowlist. Uploads use file-backed resumable Storage handling; failed metadata registration triggers best-effort object cleanup.
3. Added album create/edit/list/detail, descriptions, audience selection (Public/Friends/Followers/Only me), cover selection, photo upload/removal, ordering and empty-album deletion. The UI is available in both own and other-member profile Albums tabs.
4. Server-side authorization enforces account status, profile visibility, album audience, friendship/follower relationships and mutual block checks. Private media URLs are signed only after current album/item authorization.
5. Album size is capped at 200 photos; concurrent registration locks the album row to serialize uploads. A photo can be removed only by its owner; album deletion is available after its photos are removed.
6. Acceptance pending: device upload/playback, two-account visibility tests for all audiences, block/privacy changes, cover updates, reorder behavior, upload failure recovery and storage cleanup. CI success does not mean these runtime cases are tested.

**Stage 4 — Featured profile content — source/backend/CI complete; device acceptance pending**
1. Added a user-controlled Featured section above the profile tabs on own and other-member profiles.
2. Owners can select up to six of their own posts, individual post photos and profile albums. Featured entries store source references only; original captions and media are not duplicated.
3. Owners can add, remove and reorder Featured items. Source deletion cascades the reference; source privacy changes cause the item to disappear for viewers who are no longer authorized.
4. Server-side list checks enforce profile visibility, mutual block state, and the source post/album's current audience. Photo and album-cover URLs are signed only after source authorization. Featured tables have RLS enabled and no direct authenticated table grants; RPCs are authenticated-only.
5. Acceptance pending: two-account visibility checks for private/friends/public source posts and albums, block changes, removal/reordering, empty-state layout and narrow-screen behavior. CI success does not substitute for runtime tests.

**Stage 5 — short-video / Reels-style experience — source/CI complete; device acceptance pending**
1. Added a dedicated vertical, snap-to-page Videos surface using existing registered MP4 post attachments; no duplicate video-storage subsystem was introduced.
2. Added For You / Friends / Following chronological scopes, pagination, active-page autoplay, muted-by-default playback, pause/play, mute, creator profile navigation, captions, reactions, comments, share-to-chat, repost handoff and reporting.
3. Added `nexo_posts_get_video_feed_scoped` with server-side post and source-post visibility checks, active-account checks, audience enforcement and scoped relationship filters. Added private `content_reports` with authenticated submission and platform-admin review RPCs; no direct table grants.
4. Android source includes lifecycle pause/cleanup, per-item signed-URL failure isolation, retry/unavailable states and pagination fixes. Migration files `20261203210000_nexo_short_video_feed_and_content_reports.sql` and `20261203213000_nexo_content_report_audit_fk_fix.sql` are tracked. The live migration/RLS/grant state must remain subject to the normal backend audit; report workflow runtime review is pending.
5. Build #667 passed compilation, Kotlin diagnostics, ABI packaging and in-app updater publication as `0.2.3+667`. Device acceptance remains pending for video playback, scrolling, lifecycle, weak network, report submission/review and two-account visibility. This is a first short-video surface, not a claim of feature parity with a mature video platform.

**Stage 6 — transparent For You recommendations**
1. Preserve Friends and Following as chronological feeds. Keep a clearly available chronological option even if For You gains ranking.
2. Design a transparent ranking model from authorized signals such as recency, relationship strength and explicit interests; do not infer sensitive traits or expose private engagement data.
3. Separate candidate discovery from final authorization: every candidate must pass the same profile/post audience, block, deletion and moderation checks as ordinary feed reads.
4. Clearly label suggested posts and explain the broad reason they appear. Avoid opaque engagement-maximizing behavior.
5. Acceptance: tests show that hidden/private/blocked content never appears; chronological scopes remain stable; ranking is deterministic enough to debug and can be disabled or reset.

**Stage 7 — feed preferences and controls — source/backend/CI complete; device acceptance pending**
1. Added Favorites and a dedicated Favorites feed RPC with server-side pagination, post-audience checks, mutual-block filtering, profile-name/photo privacy handling and hidden/snoozed author filtering.
2. Added per-post Show more, Show less and Hide controls, plus 30-day Snooze member. Preferences are stored per viewer and applied to For You, Latest, Friends and Following scopes.
3. Added Reset to clear only the signed-in member's feed preferences (Favorites, feedback and snoozes) without changing posts, friendships or follows.
4. New preference tables have RLS enabled and direct authenticated/anonymous table grants revoked. SECURITY DEFINER RPCs use an empty search path and are authenticated-only. The internal recommendation/scoped base RPCs are not directly executable by client roles.
5. Backend read checks passed for For You, chronological scopes and Favorites. The active test profile currently has no Favorites entries, so a zero-row Favorites response is expected; actual add/remove, persistence and two-account behavior remain device-test items. Hide/show-more/show-less/snooze/reset runtime behavior also remains pending device acceptance.

**Stage 8 — social-feed polish and final regression — source/backend/CI complete in build #699; device acceptance pending**
1. Added a two-column square grid for multi-image posts while preserving the single-image and mixed image/video layouts; every tile opens the unified in-app media viewer. Existing captions, attachment ordering and video handling are preserved.
2. Added explicit image-loading progress and retry/error feedback in the unified viewer; pinch zoom is capped at 5× and panning is bounded to the viewport. Profile gallery and Home post images now show loading/error placeholders. Build #699 compiles the viewer, gallery and feed-image changes.
3. Added feed-scope-specific empty states for For You, Latest, Friends, Following and Favorites. Reviewed the composer, audience display, post action menus and comments/reaction summaries in source; device layout/accessibility checks remain pending.
4. Check Home/profile navigation, Stories, notification deep links and state restoration after returning from another screen.
5. Android CI and live database/RLS/grant checks passed for this implementation pass. Feed pagination now fills pages after applying Hide/Snooze filters, scanning additional server batches as needed. A live page-1/page-2 check returned no overlapping post IDs in the current small dataset.
6. The detailed acceptance matrix and two-account device checklist are documented in [`docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md`](docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md). Source implementation, CI compilation, backend authorization review and device runtime testing are tracked separately.

**Execution order and release discipline**
- Stages 1–8 of the Facebook-inspired Home/profile roadmap are source/backend/CI complete through build #699. Device and two-account acceptance remains deferred until the user performs the consolidated test round. The separate call-service investigation remains paused.
- Each stage is broken into small commits. Run the Android workflow after each meaningful code batch; apply and verify database migrations before Android UI depends on them.
- After every successful build, update this README with commit, build/version, APK publication evidence, source changes, backend/security changes, known limitations and the next stage.
- If a build fails, fix it before proceeding. Never report an unbuilt source patch as complete.
- Device/two-account testing is intentionally deferred until the implementation plan is finished, per the user's instruction; CI and backend verification still happen throughout.
- The call service investigation remains paused and is not part of the Facebook-inspired Home/profile plan.


### Post sharing and reposting — CI verification, build #627 — 3 December 2026

- Workflow: [#627, attempt 2](https://github.com/djashiq94/NEXO-Android/actions/runs/47154841666)
- Android source commit built: `4e6d239cf6e8933c7ac0fc389feaf50d2a16f0ab`; result: **success**.
- Android build: `clean assembleDebug` completed with `BUILD_STATUS=0`; Kotlin compilation diagnostics, project-file checks, Android XML validation and release packaging all passed.
- Published version: **`0.2.3+627`** (versionCode `627`). The workflow uploaded and read back `latest.json`, verifying all four ABI variants.
- APK sizes: arm64-v8a **39,694,070 bytes**; armeabi-v7a **37,881,072 bytes**; x86 **39,612,872 bytes**; x86_64 **41,036,255 bytes**.
- GitHub Actions artifact inventory was empty. The verified distribution route is the Supabase in-app updater; no GitHub downloadable APK artifact is claimed.
- Backend migrations applied to project `ruerfdxpbywfyqtgzopi` and present in the Supabase migration ledger:
  - `nexo_post_shares` — typed chat post references and secure send RPC.
  - `nexo_feed_reposts` — attributed repost references, recursive visibility, and extended feed/profile/detail RPC results.
  - `nexo_repost_interaction_authorization` — comment/reaction authorization through the same recursive source-post visibility check.
- Security checks confirmed the new RPCs are executable by authenticated users only (not `anon`), use SECURITY DEFINER with an empty `search_path`, and messaging direct table inserts remain disabled under RLS.
- Runtime boundary: build and backend configuration are verified; actual chat sharing, repost display, media loading, privacy-change behavior and two-account access tests remain pending until the user's consolidated device test round.


### Profile photo albums — CI verification, build #644 — 3 December 2026

- Workflow: [#644](https://github.com/djashiq94/NEXO-Android/actions/runs/47160544115)
- Source commit built: `5e04d00c20a9d4ca11df4cc8e01f6ff69db01d06`; result: **success**.
- Android build: `clean assembleDebug` completed successfully in 2m 47s with `BUILD_STATUS=0`. Kotlin compilation diagnostics, project-file checks and Android XML validation passed.
- Published version: **`0.2.3+644`** (versionCode `644`). The workflow uploaded and read back `latest.json`, verifying all four ABI variants.
- APK sizes: arm64-v8a **39,775,834 bytes**; armeabi-v7a **37,962,832 bytes**; x86 **39,694,632 bytes**; x86_64 **41,118,015 bytes**.
- GitHub Actions artifact inventory was empty. The verified distribution route is the Supabase in-app updater; no GitHub downloadable APK artifact is claimed.
- Backend migrations applied and recorded: `nexo_profile_photo_albums` (version `20261203170106`) and `nexo_profile_album_item_limit` (version `20261203170656`).
- Security verification: both album tables have RLS enabled and no direct authenticated table grants; Storage bucket is private; album RPCs are authenticated-only; media selection is checked again by Storage policies before signed URLs are issued.
- Runtime boundary: source, migrations, compilation, ABI packaging and updater publication are verified. Actual upload, image display, profile privacy, blocked-member and two-account tests remain pending until the consolidated device test round.


### Featured profile content — CI verification, build #654 — 3 December 2026

- Workflow: [#654](https://github.com/djashiq94/NEXO-Android/actions/runs/47162861392)
- Source commit built: `311cfafcf47f4df53596ce382168f08a9da1cedb`; result: **success**.
- Android build: `clean assembleDebug` completed successfully in 2m 34s with `BUILD_STATUS=0`. Kotlin compilation diagnostics, project checks and Android XML validation passed.
- Published version: **`0.2.3+654`** (versionCode `654`). The workflow uploaded and read back `latest.json`, verifying all four ABI variants.
- APK sizes: arm64-v8a **39,825,074 bytes**; armeabi-v7a **38,012,076 bytes**; x86 **39,743,876 bytes**; x86_64 **41,167,259 bytes**.
- GitHub Actions artifact inventory was empty. The verified distribution route is the Supabase in-app updater; no GitHub downloadable APK artifact is claimed.
- Backend migrations applied and recorded: `nexo_profile_featured_items`, `nexo_profile_featured_order_compaction`, and `nexo_profile_featured_order_by_fix`.
- Security verification: `profile_featured_items` has RLS enabled and no direct authenticated table grants; all Featured RPCs are authenticated-only SECURITY DEFINER functions with an empty `search_path`. Reads re-check profile and source-item privacy; media URLs are signed through the source bucket's access policy.
- Runtime boundary: source, database migrations, Android compilation, four-ABI packaging and updater publication are verified. Actual two-account profile rendering, privacy changes, add/remove/reorder behavior and media viewing remain pending until the consolidated device test round.


### Short-video feed — CI verification, build #667 — 3 December 2026

- Workflow: [#667](https://github.com/djashiq94/NEXO-Android/actions/runs/47167722243); source commit: `05a467826d59e1829a1e507ff28fc36fed3a11c3`; result: **success**.
- Android build: Kotlin compilation diagnostics, project checks, Android XML validation, `clean assembleDebug`, and ABI packaging all passed.
- Published version: **`0.2.3+667`** (versionCode `667`). Workflow logs confirm the update manifest was uploaded and read back, with four ABI-specific APKs: arm64-v8a, armeabi-v7a, x86 and x86_64. Arm64 APK size: 39,920,954 bytes. The GitHub Actions artifact inventory was empty; the verified distribution route is the Supabase in-app updater.
- Stage 5 source includes vertical short-video paging, scoped feed filters, lifecycle-aware playback, reaction/comment/share/report actions, and pagination/media error hardening. It reuses existing post attachment storage.
- Backend migrations tracked: `20261203210000_nexo_short_video_feed_and_content_reports.sql` and `20261203213000_nexo_content_report_audit_fk_fix.sql`. The video feed RPC rechecks post visibility and relationship scope. Report records are private with authenticated submission and admin review functions; device-level report workflow verification remains pending.
- Runtime boundary: CI and updater publication are verified. Real-device playback, scroll performance, app background/foreground, network recovery, report moderation and two-account authorization remain untested until the consolidated acceptance round.
- Next: Stage 6 transparent For You recommendations; preserve chronological Friends and Following feeds and ensure every recommended candidate passes the same authorization rules as ordinary feed reads.


### Transparent For You recommendations — CI verification, build #670 — 3 December 2026

- Workflow: [#670](https://github.com/djashiq94/NEXO-Android/actions/runs/47170194208); source commit: `611cd8f3fe24725b140540f5d3dfbbdc4fd4c081`; result: **success**.
- Android build passed Kotlin compilation diagnostics, project checks, Android XML validation, `clean assembleDebug`, ABI packaging and in-app updater publication. Version `0.2.3+670` was published through the Supabase in-app updater. The GitHub Actions artifact inventory was not used as a download source.
- Migration `20261204001000_nexo_transparent_for_you_recommendations.sql` adds the authenticated-only deterministic recommendation RPC. It scores recency, relationship context and aggregate visible engagement, labels broad recommendation reasons, and calls the existing post-visibility guard plus mutual-block check.
- Android exposes For You, Latest, Friends and Following. Friends/Following remain chronological; Latest is an explicit chronological alternative. Suggested posts show their broad recommendation reason.
- Backend checks: RPC is SECURITY DEFINER with an empty search path; anonymous execution is revoked; authenticated execution is granted. A test query using an active profile returned only authorized posts. Sample data currently returned the test profile's own posts, so cross-account recommendation coverage remains pending.
- Runtime boundary: CI and migration application are verified. Device ranking behavior, pagination quality, privacy changes and two-account tests remain pending.
- Next: Stage 7 persistent feed preferences, Favorites and per-post tuning controls; then Stage 8 final UI/accessibility and regression pass.


### Feed preferences, Favorites and multi-photo feed polish — CI verification, build #688 — 3 December 2026

- Workflow: [#688](https://github.com/djashiq94/NEXO-Android/actions/runs/47172897045); source commit: `feccbf7a9fa16d3773fba1a7bab795f10bedff72`; result: **success**.
- Android build: Kotlin compilation diagnostics, project checks, Android XML validation and `clean assembleDebug` passed. Build completed with `BUILD_STATUS=0` in 2m 20s.
- Published version: **`0.2.3+688`** (versionCode `688`). The workflow uploaded and read back `latest.json`, verifying all four ABI variants. APK sizes: arm64-v8a **39,941,230 bytes**; armeabi-v7a **38,128,232 bytes**; x86 **39,860,032 bytes**; x86_64 **41,283,415 bytes**. The GitHub Actions artifact inventory was empty; distribution is through the Supabase in-app updater.
- Android changes: Favorites tab and server-paginated Favorites repository call; author Favorites toggle; post-level Show more, Show less and Hide; 30-day Snooze member; confirmed Reset feed preferences dialog. Multi-image posts now use a two-column grid; tapping a tile opens the existing unified media viewer.
- Backend migrations applied and tracked: `20261203181117_nexo_feed_preferences_favorites.sql`, `20261203181300_nexo_recommended_feed_rpc_grants_hardening.sql`, `20261203181336_nexo_recommended_feed_base_rpc_private.sql`, `20261203181403_nexo_feed_preferences_reset.sql`, `20261203181528_nexo_feed_preferences_apply_all_scopes.sql`, and `20261203182102_nexo_posts_get_feed_favorites.sql`. The Stage 6 recommendation migration is tracked at `20261203180703_nexo_transparent_for_you_recommendations.sql`, matching the live ledger order.
- Security checks: all feed preference tables have RLS enabled and no direct anon/authenticated table grants. Feed preference, reset, Favorites and public feed wrapper RPCs are authenticated-only SECURITY DEFINER functions with an empty search path. Internal base feed RPCs have direct execution revoked from client roles. Read queries succeeded for recommended, chronological and Favorites feeds; sample Favorites returned zero because the test profile has no saved favorite members.
- Runtime boundary: CI compilation, ABI packaging, updater publication, migration application, RLS/grant audit and server-side read queries are verified. Real-device Favorites add/remove, preference persistence/reset, feed pagination with larger datasets, image-grid layout, accessibility and two-account privacy/block tests remain pending.
- Next: finish Stage 8 polish and regression review; then document the final acceptance checklist and hand over for the user's consolidated device testing.


### Social-feed polish — CI verification, build #692 — 3 December 2026

- Workflow: [#692](https://github.com/djashiq94/NEXO-Android/actions/runs/47174261178); built commit: `36405a961e4728ea7bddd60ee26354058bf1e27f`; result: **success**.
- App version: **`0.2.3+692`** (versionCode 692). `clean assembleDebug` completed with `BUILD_STATUS=0`; Kotlin compilation diagnostics, project checks, Android XML validation and ABI packaging passed.
- The workflow uploaded and read back `latest.json`, confirming all four APK variants. Sizes: arm64-v8a **39,944,318 bytes**; armeabi-v7a **38,131,320 bytes**; x86 **39,863,120 bytes**; x86_64 **41,286,503 bytes**. Distribution is through the Supabase in-app updater; no GitHub APK artifact is claimed.
- Included source changes from the preceding main commits: visible attachment loading/error states and photo pinch-zoom/pan in the unified viewer, in addition to the previously documented Stage 7 preferences and multi-photo grid. The photo viewer caps zoom at 5×; video uses the Android native player with retry and playback cleanup.
- Build #692's trigger commit only changes workflow handling for cancelled dependency-diagnostic runs; the built main tree includes the immediately preceding media UI commits. Those earlier workflow runs were cancelled during rapid pushes, but their source changes are included in the successful #692 build.
- Runtime boundary: CI confirms compilation, packaging and updater publication. Touch behavior, video codecs/device playback, image loading under weak networks, gallery layout, accessibility and two-account privacy remain untested on physical devices.
- Stage 8 remains open for a source/backend regression audit, responsive/accessibility fixes and consolidated acceptance documentation. The call service investigation remains paused and outside this profile/Home scope.


### Profile gallery loading states — CI verification, build #693 — 3 December 2026

- Workflow: [#693](https://github.com/djashiq94/NEXO-Android/actions/runs/47177035321); built commit: `1f3fef3c3a6d2857ed9065fbabd6e295d2057989`; result: **success**.
- App version: **`0.2.3+693`** (versionCode 693). Kotlin compilation diagnostics, project-file checks, Android XML validation, `clean assembleDebug`, four-ABI packaging and in-app updater publication all passed.
- The workflow uploaded and read back `latest.json` with all four ABI APKs: arm64-v8a **39,946,266 bytes**; armeabi-v7a **38,133,264 bytes**; x86 **39,865,064 bytes**; x86_64 **41,288,447 bytes**. Supabase in-app updater is the verified distribution path.
- Included change: profile Albums/Photos gallery thumbnails now show a centered loading indicator and a clear image-unavailable fallback instead of a blank tile when loading fails.
- Runtime boundary: CI verifies compilation/package/publication only. Gallery scroll, image failure/retry, accessibility, small-screen layout and two-account audience behavior still require physical-device acceptance.
- Next: finish the source-level feed preference/media viewer regression fixes, rerun Android CI, then complete the consolidated acceptance checklist. No device testing has been claimed.


### Home/profile final polish and backend hardening — CI verification, build #699 — 3 December 2026

- Workflow: [#699](https://github.com/djashiq94/NEXO-Android/actions/runs/47179747872); built commit: `9e9162abc6e8ef0a551d73108c6196cdcfd577a7`; result: **success**.
- App version: **`0.2.3+699`** (versionCode 699). Kotlin diagnostics, project-file checks, Android XML validation, `clean assembleDebug`, ABI packaging and in-app updater publication passed. The workflow completed successfully.
- APKs uploaded and manifest `latest.json` read back with all four ABI variants: arm64-v8a **39,950,458 bytes**; armeabi-v7a **38,137,456 bytes**; x86 **39,869,256 bytes**; x86_64 **41,292,639 bytes**. Supabase in-app updater is the verified distribution path; no GitHub APK artifact is claimed.
- Android changes included: favorite-toggle behavior now removes an unfavorited author from Favorites immediately; image viewer now shows image loading progress, retry and bounded pan/zoom; Home multi-photo and single-photo attachments show loading/error placeholders; empty feed messaging is specific to the selected feed scope.
- Backend migration source tracked and applied: `20261204001000_nexo_feed_preferences_filtered_pagination.sql`. For You and chronological wrappers now scan additional 50-row source batches and apply Hide/Snooze before returning a full page, so client offsets count visible rows rather than raw rows. Live checks confirmed authenticated-only execution, empty search paths, private base RPCs and no anon execution. Page 1/page 2 query returned no overlap for both For You and Latest with the current small dataset; multi-account hidden/snoozed pagination remains device acceptance.
- Security migration source tracked and applied: `20261204000000_nexo_diagnostic_trigger_function_not_rpc.sql`. The metadata-only audit trigger function is no longer executable by PUBLIC, anon or authenticated roles; its existing triggers remain enabled. A rollback-only profile update verified the trigger still inserted an audit row.
- Supabase Security Advisor no longer reports the anon-executable diagnostic trigger function. Remaining project-level findings: leaked-password protection is disabled in Auth settings; 183 authenticated SECURITY DEFINER functions are flagged (many are intended client RPCs and require individual authorization review); 40 RLS-enabled/no-policy tables were checked and have no anon/authenticated table privileges; performance findings include RLS init-plan opportunities, one duplicate index and unindexed foreign keys. No blanket revocations or broad schema changes were made.
- Added `docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md` with a feature-by-feature status matrix and the full two-account device test plan. All planned Home/profile implementation stages 1–8 are source/backend/CI complete. **Device runtime acceptance is still pending**: image/video behavior, privacy changes, two-account authorization, Albums/Featured, feed preference persistence, short-video lifecycle, navigation, accessibility and small-screen/light/dark layout have not been tested on physical devices.
- External configuration follow-up: leaked-password protection must be enabled in Supabase Dashboard Auth password/security settings; the connected Supabase project tools do not expose this setting.
- Next: keep the call-service investigation paused; hand over the consolidated device checklist for the user's planned test round. Do not mark device acceptance complete without actual two-account device evidence.


### Acceptance documentation verification — CI verification, build #700 — 3 December 2026

- Workflow: [#700](https://github.com/djashiq94/NEXO-Android/actions/runs/47180585860); built commit: `7d2a139d8eab114d0e86c496d3cb14d8334ad96f`; result: **success**.
- This is a documentation-only follow-up to build #699; no Android source or backend behavior changed after #699.
- App version: **`0.2.3+700`** (versionCode 700). Kotlin diagnostics, project checks, Android XML validation, `clean assembleDebug`, ABI packaging and in-app updater publication all passed.
- All four ABI APKs were uploaded and `latest.json` was read back with version 700: arm64-v8a **39,950,454 bytes**; armeabi-v7a **38,137,456 bytes**; x86 **39,869,256 bytes**; x86_64 **41,292,639 bytes**.
- The detailed Facebook-inspired Home/Profile acceptance matrix is maintained in `docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md`. Device and two-account runtime acceptance remains pending and must not be inferred from CI.
