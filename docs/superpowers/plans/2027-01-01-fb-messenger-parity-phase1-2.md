# NEXO Facebook & Messenger Parity (Phase 0–2) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (inline execution) or superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eliminate live infrastructure/schema drift (Phase 0) and ship the foundational Facebook + Messenger UI/UX shell, unified Global Search, Saved/Bookmarks collections, Facebook Feed components (7-reaction dock, multi-photo collage grid, share sheet, feeling/location metadata), and Messenger chat polish (grouped bubble radii, swipe-to-reply, double-tap react, animated typing bubble, seen-head avatar, appearance switcher) under the NEXO brand.

**Architecture:** Additive, forward-only Supabase Postgres migrations (strict RLS + `SECURITY DEFINER` RPCs with `set search_path = ''`) paired with focused, testable Kotlin/Jetpack Compose feature modules under `com.nexo.community` that avoid expanding existing giant files (`ChatScreen.kt`, `LiveFeedScreen.kt`, `MainActivity.kt`) while strictly preserving every existing CI contract (`NexoAlertDialog` rule, migration ledger reconciliation, 5 primary phone tabs / 11 reachable tabs, single universal APK < 49 MB).

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Supabase Kotlin SDK 3.0.1, PostgreSQL 17.12 + RLS + `pg_cron`, Cloudflare RealtimeKit, Firebase FCM/Crashlytics, Gradle 9.5.0, JUnit 4, Python CI contract tests.

**Spec:** [nexo_full_audit_and_parity_report.md](file:///home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/6870d95f-e0aa-49f4-85a4-e90d729285fe/nexo_full_audit_and_parity_report.md)

## Global Constraints

- **Brand & Parity:** Build 100% functional, workflow, layout, and interaction-pattern parity with Facebook & Messenger using original code, original assets, and NEXO branding—no Meta trademarks, logos, or proprietary code.
- **Single Universal APK Contract:** Release artifact is `app/build/outputs/apk/universal/debug/app-universal-debug.apk` (< 49 MB), bundling all four ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`).
- **Dialog Contract:** Screen code MUST use `NexoAlertDialog(...)`; raw Material `AlertDialog(...)` is forbidden outside `NexoDesignSystem.kt` (`ci/test_shared_design_system_dialogs.py`).
- **Navigation Contract:** Every `NexoTab` must remain reachable via `NexoPhonePrimaryDestinations` or `NexoDrawerDestinations` (`NexoNavigationDestinationsTest.kt`).
- **Database Security Contract:** Every new public table must have RLS enabled, direct table privileges revoked from `public, anon, authenticated`, `SECURITY DEFINER` RPCs with `set search_path = ''`, active-account + reciprocal-block + visibility checks, and covering indexes on every foreign key.
- **Migration Ledger Contract:** Every new SQL file under `supabase/migrations/` must have a unique 14-digit timestamp prefix and matching entry in `docs/MIGRATION_RECONCILIATION.csv` and `docs/DESTINATION_MIGRATION_LEDGER.csv` (`ci/migration_reconciliation_guard.py`).

## Review Focus

- **Unauthorized cross-account access in new RPCs:** `nexo_saved_toggle_item`, `nexo_saved_list_items`, `nexo_global_search`, and `nexo_posts_set_meta` must reject unauthenticated, suspended, or blocked viewers and never leak private posts/profiles/listings.
- **Null/empty/extreme user inputs:** Blank search queries, 500-char feeling/location strings, 0 or 10+ attachments in `NexoPostPhotoCollage`, empty message lists in `NexoMessageBubbleGrouping`, and invalid stored theme mode values must degrade safely without crashes.
- **Existing CI & Privacy contract regression:** Updating `NexoProfilePrivacyUpdate` to persist all 8 newly-deployed columns must keep `ci/test_content_audience_privacy.py`, `ci/test_settings_privacy_structure.py`, and `NexoProfileFieldPrivacySerializationTest.kt` green.
- **Compose layout & accessibility:** All new icon buttons/chips must have `contentDescription` and accessible touch targets, and dark/light theme switching must preserve readable contrast across all new components.
- **APK size & compilation:** No unnecessary heavy dependencies added; `assembleUniversalDebug` must stay well below 49 MB and bundle all 4 ABIs.

---

### Task 1: Reconcile Migration Ledger & Ship Phase 1–2 Supabase Schema (FK Indexes, Saved Collections, Global Search, Post Metadata)

**Files:**
- Create: `supabase/migrations/20270101042802_nexo_phase0_fk_indexes_and_worker_cron_schedules.sql`
- Create: `supabase/migrations/20270101050000_nexo_fb_parity_saved_items_and_global_search.sql`
- Create: `ci/test_fb_parity_phase1_migration.py`
- Modify: `docs/MIGRATION_RECONCILIATION.csv`
- Modify: `docs/DESTINATION_MIGRATION_LEDGER.csv`

**Interfaces:**
- Produces SQL RPCs:
  - `public.nexo_saved_create_collection(p_name text) returns uuid`
  - `public.nexo_saved_list_collections() returns table(id uuid, name text, item_count bigint, created_at timestamptz)`
  - `public.nexo_saved_delete_collection(p_collection_id uuid) returns boolean`
  - `public.nexo_saved_toggle_item(p_item_type text, p_item_id uuid, p_collection_id uuid default null) returns boolean`
  - `public.nexo_saved_list_items(p_item_type text default null, p_collection_id uuid default null, p_limit integer default 30, p_offset integer default 0) returns table(saved_id uuid, item_type text, item_id uuid, collection_id uuid, collection_name text, title text, subtitle text, preview_text text, created_at timestamptz)`
  - `public.nexo_global_search(p_query text, p_scope text default 'all', p_limit integer default 20) returns table(result_type text, result_id uuid, title text, subtitle text, avatar_url text, created_at timestamptz)`
  - `public.nexo_posts_set_meta(p_post_id uuid, p_feeling_activity text default null, p_location_name text default null) returns boolean`
  - `public.nexo_posts_get_meta(p_post_ids uuid[]) returns table(post_id uuid, feeling_activity text, location_name text)`

- [ ] **Step 1:** Write failing CI contract test `ci/test_fb_parity_phase1_migration.py` verifying RLS lock, covering FK indexes, `search_path = ''`, active-profile/block checks, and RPC ACL revokes/grants on the new migration.
- [ ] **Step 2:** Run `python3 ci/test_fb_parity_phase1_migration.py` — Expected: FAIL (`FileNotFoundError`).
- [ ] **Step 3:** Create both SQL migration files, apply `nexo_fb_parity_saved_items_and_global_search` to live Supabase (`jkulhszqwgfuyqnqhnes`), and update `docs/MIGRATION_RECONCILIATION.csv` + `docs/DESTINATION_MIGRATION_LEDGER.csv` with the exact live migration timestamps.
- [ ] **Step 4:** Verify `python3 ci/test_fb_parity_phase1_migration.py`, `python3 ci/migration_reconciliation_guard.py`, and Supabase `get_advisors(type="performance")` reports `0` `unindexed_foreign_keys`.
- [ ] **Step 5:** Commit migration files, ledger updates, and test.

---

### Task 2: Unlock Full `profile_privacy` Persistence in Android Client

**Files:**
- Modify: `app/src/test/java/com/nexo/community/NexoProfileFieldPrivacySerializationTest.kt`
- Modify: `ci/test_content_audience_privacy.py`
- Modify: `app/src/main/java/com/nexo/community/ProfileModels.kt`
- Modify: `app/src/main/java/com/nexo/community/PrivacySettingsScreen.kt`

**Interfaces:**
- Consumes: Deployed `public.profile_privacy` columns (`default_post_visibility`, `default_story_visibility`, `workplace_visibility`, `education_visibility`, `who_can_post_on_profile`, `who_can_tag_me`, `review_profile_posts_before_appearing`, `review_tags_before_appearing`).
- Produces: Full `NexoProfilePrivacyUpdate` DTO persisting all 18 user-editable privacy settings cleanly.

- [ ] **Step 1:** Update `NexoProfileFieldPrivacySerializationTest.kt` and `ci/test_content_audience_privacy.py` to assert all 8 newly-deployed columns are serialized in `NexoProfilePrivacyUpdate`.
- [ ] **Step 2:** Run `python3 ci/test_content_audience_privacy.py` — Expected: FAIL until DTO is updated.
- [ ] **Step 3:** Update `NexoProfilePrivacyUpdate` in `ProfileModels.kt` and `PrivacySettingsScreen.kt` save call (removing stale "not persisted yet" warning text).
- [ ] **Step 4:** Run `python3 ci/test_content_audience_privacy.py`, `python3 ci/test_settings_privacy_structure.py`, and `./gradlew testArm64V8aDebugUnitTest --tests com.nexo.community.NexoProfileFieldPrivacySerializationTest` — Expected: PASS.
- [ ] **Step 5:** Commit.

---

### Task 3: Theme Mode Preference, Global Search, Saved Items Repository & Facebook Shell (Quick Create `+` + Menu Hub)

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoThemePreferences.kt`
- Create: `app/src/main/java/com/nexo/community/GlobalSearchRepository.kt`
- Create: `app/src/main/java/com/nexo/community/NexoGlobalSearchScreen.kt`
- Create: `app/src/main/java/com/nexo/community/SavedItemsRepository.kt`
- Create: `app/src/main/java/com/nexo/community/NexoSavedItemsScreen.kt`
- Create: `app/src/main/java/com/nexo/community/NexoFacebookShellComponents.kt` (Facebook Top Bar with `+` Quick Create sheet + Facebook-style Menu Hub grid with 2-column shortcuts & Appearance selector)
- Create: `app/src/test/java/com/nexo/community/NexoFacebookParityShellTest.kt`
- Modify: `app/src/main/java/com/nexo/community/MainActivity.kt`

**Interfaces:**
- Produces:
  - `enum class NexoThemeMode { SYSTEM, LIGHT, DARK }` and `NexoThemePreferences`
  - `GlobalSearchRepository.search(query: String, scope: String, limit: Int): Result<List<NexoGlobalSearchResult>>`
  - `SavedItemsRepository.toggleSaved(itemType: String, itemId: String, collectionId: String?): Result<Boolean>`
  - `SavedItemsRepository.loadSavedItems(...)` / `loadCollections()` / `createCollection(name)`
  - `NexoQuickCreateSheet(...)`, `NexoGlobalSearchScreen(...)`, `NexoSavedItemsScreen(...)`, `NexoMenuShortcutGrid(...)`

- [ ] **Step 1:** Write failing unit tests in `NexoFacebookParityShellTest.kt` covering `NexoThemeMode` parsing/resolution (`SYSTEM`/`LIGHT`/`DARK`), global search scope normalization & query validation, and quick-create action taxonomy.
- [ ] **Step 2:** Run `./gradlew testArm64V8aDebugUnitTest --tests com.nexo.community.NexoFacebookParityShellTest` — Expected: FAIL (missing symbols).
- [ ] **Step 3:** Implement `NexoThemePreferences.kt`, `GlobalSearchRepository.kt`, `SavedItemsRepository.kt`, `NexoGlobalSearchScreen.kt`, `NexoSavedItemsScreen.kt`, `NexoFacebookShellComponents.kt`, and wire into `MainActivity.kt` (preserving `NexoAlertDialog` & `NexoNavigationDestinationsTest`).
- [ ] **Step 4:** Run JVM unit tests + `python3 ci/test_shared_design_system_dialogs.py` — Expected: PASS.
- [ ] **Step 5:** Commit.

---

### Task 4: Facebook Feed Components (7-Reaction Dock, Multi-Photo Collage Grid, Share Sheet, Feeling/Location Composer)

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoFeedFacebookComponents.kt`
- Create: `app/src/test/java/com/nexo/community/NexoFeedFacebookComponentsTest.kt`
- Modify: `app/src/main/java/com/nexo/community/PostsRepository.kt` (add `setPostMeta` / `loadPostsMeta`)
- Modify: `app/src/main/java/com/nexo/community/LiveFeedScreen.kt` (wire 7-reaction dock, photo collage layout, unified share/save sheet, feeling/location picker & badge)

**Interfaces:**
- Produces:
  - `enum class NexoReactionKind(val key: String, val label: String, val emoji: String)` (7 Facebook reactions: `like`, `love`, `care`, `haha`, `wow`, `sad`, `angry`)
  - `NexoPhotoCollageLayout.compute(count: Int)` pure layout model + `NexoPostPhotoCollage(...)` composable
  - `NexoReactionDock(...)` floating reaction picker composable
  - `NexoPostShareBottomSheet(...)` unified Repost / Send in Messenger / Share to Story / Save / Copy sheet
  - `NexoPostFeelingCatalog` + `formatPostFeelingLocationLine(feeling, location)`

- [ ] **Step 1:** Write failing unit tests in `NexoFeedFacebookComponentsTest.kt` testing all 7 reaction keys/labels/colors, collage layout math for `0, 1, 2, 3, 4, 5, 9` photos (`+N` overflow count), and feeling/location formatting & length clamping.
- [ ] **Step 2:** Run `./gradlew testArm64V8aDebugUnitTest --tests com.nexo.community.NexoFeedFacebookComponentsTest` — Expected: FAIL.
- [ ] **Step 3:** Implement `NexoFeedFacebookComponents.kt`, add `setPostMeta`/`loadPostsMeta` in `PostsRepository.kt`, and wire cleanly into `LiveFeedScreen.kt`.
- [ ] **Step 4:** Run JVM unit tests + `ci/test_content_audience_privacy.py` + `ci/test_shared_design_system_dialogs.py` — Expected: PASS.
- [ ] **Step 5:** Commit.

---

### Task 5: Messenger Chat & Inbox Parity Components (Bubble Grouping, Typing Bubble, Swipe-to-Reply, Double-Tap React, Seen-Head Avatar, Inbox Filter Chips)

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoMessengerUiComponents.kt`
- Create: `app/src/test/java/com/nexo/community/NexoMessengerUiComponentsTest.kt`
- Modify: `app/src/main/java/com/nexo/community/ChatScreen.kt` (wire grouped bubble shapes, animated 3-dot typing bubble, swipe-to-reply, double-tap quick react, mini-avatar seen head)
- Modify: `app/src/main/java/com/nexo/community/MessagesScreen.kt` (wire Messenger inbox filter chips `All`/`Unread`/`Groups`/`Requests`/`Archived` and Active-Now badge polish)

**Interfaces:**
- Produces:
  - `enum class NexoBubblePosition { SINGLE, TOP, MIDDLE, BOTTOM }`
  - `computeNexoMessageBubblePositions(messages: List<NexoBubbleGroupingInput>, clusterWindowSeconds: Long = 180L): List<NexoBubblePosition>`
  - `nexoMessageBubbleShape(isMine: Boolean, position: NexoBubblePosition): RoundedCornerShape`
  - `NexoMessengerTypingBubble(label: String)`
  - `NexoSwipeToReplyContainer(...)`
  - `NexoSeenAvatarIndicator(...)`
  - `enum class NexoInboxFilter(val key: String, val label: String)` + `filterNexoInboxConversations(...)`

- [ ] **Step 1:** Write failing unit tests in `NexoMessengerUiComponentsTest.kt` verifying single/top/middle/bottom grouping across sender switches, >3-minute gaps, system messages, and inbox filter logic (`All`, `Unread`, `Groups`, `Requests`, `Archived`).
- [ ] **Step 2:** Run `./gradlew testArm64V8aDebugUnitTest --tests com.nexo.community.NexoMessengerUiComponentsTest` — Expected: FAIL.
- [ ] **Step 3:** Implement `NexoMessengerUiComponents.kt` and integrate cleanly into `ChatScreen.kt` and `MessagesScreen.kt`.
- [ ] **Step 4:** Run JVM unit tests + `ci/test_shared_design_system_dialogs.py` — Expected: PASS.
- [ ] **Step 5:** Commit.

---

### Task 6: Full Suite Verification, Universal APK Gate Check & Fresh Whole-Branch Review

- [ ] **Step 1:** Run every Python CI test from `.github/workflows/android-debug.yml`.
- [ ] **Step 2:** Run full `./gradlew testArm64V8aDebugUnitTest --stacktrace --console=plain` and `./gradlew :app:compileArm64V8aDebugAndroidTestKotlin --stacktrace --console=plain`.
- [ ] **Step 3:** Run `./gradlew assembleUniversalDebug --stacktrace --console=plain` and verify exact single universal APK `< 49 MB` with all 4 native ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`).
- [ ] **Step 4:** Re-verify Supabase advisors (`security` + `performance`) and Cloudflare RealtimeKit webhook status.
- [ ] **Step 5:** Run a fresh-context whole-branch code review on `git diff main..HEAD` and resolve any Critical/Important findings via RED→GREEN TDD.
