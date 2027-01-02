# Facebook Marketplace, Notifications & Merged Discover Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign NEXO's Marketplace and Notifications to match the provided Facebook Android screenshots, expand Marketplace categories & discount pricing in Supabase + Android, and merge Discover and Global Search into one unified experience named **Discover**.

**Architecture:** Widen `public.marketplace_listings` category constraints and add `compare_at_price` via an additive Supabase migration; split Marketplace sub-screens (`Selling`, `Search & Categories`, `You` profile, `Distance` filter) into `NexoMarketplaceFacebookComponents.kt` consumed by `MarketplaceScreen.kt`; upgrade `NotificationsScreen.kt` to edge-to-edge Facebook rows with compact relative time and row `•••` menus; and merge `NexoGlobalSearchScreen` capabilities directly into `DiscoverScreen.kt` with **Discover** naming across the app shell.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Coil, Supabase Postgrest/Storage/Realtime, PostgreSQL migrations, JUnit4, Compose UI Test.

## Global Constraints

- Never call raw Material `AlertDialog(` outside `NexoDesignSystem.kt`; always use `NexoAlertDialog` or `NexoConfirmationDialog`.
- Preserve all Supabase RLS, `allow_name_discovery`, and block/privacy checks.
- Preserve existing unit and `androidTest` contracts (`NexoNotificationsUiTest`, `NexoMarketplaceFiltersTest`, `NexoFacebookParityShellTest`, `NexoNavigationDestinationsTest`), updating `NexoDiscoverUiTest` strictly for explicit `"Discover"` rename labels.
- Keep Universal debug APK below `49,000,000` bytes with all 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
- Migration filename must satisfy `ci/check-migration-filenames.sh` (`YYYYMMDDHHMMSS_lower_snake_case.sql`).

## Review Focus

- Listing creation/editing when `compare_at_price` is blank, invalid, or lower than `price` must serialize `null` cleanly or surface a clear message without crashing Postgres `CHECK` constraints.
- Switching between Marketplace sub-views (`Explore`, `Local`, `Selling`, `Search/Categories`, `You`) must preserve state on rotation (`rememberSaveable`) and never issue stale updates after account switches.
- Notifications row `•••` menu and inline `Confirm`/`Delete` buttons must retain screen-reader `StateDescription` (`Unread notification` / `Read notification`) and never leave `friendRequestBusyId` stuck on error.
- Merged Discover (`DiscoverScreen`) must work seamlessly both when opened from the Drawer tab (`NexoTab.Discover`, defaulting to People/QR/Requests) and when opened from the TopBar / Notification / Drawer Discover icon (defaulting to `All` scope with back navigation and keyboard focus), with zero visible `"Search NEXO"` / `"Search across NEXO"` strings.
- Local distance filter and `"Nearby"` badge matching must normalize whitespace/case safely so listings without location text never falsely claim to be nearby or crash when location is unset.

---

### Task 1: Expand Marketplace Supabase Schema & Repository/Filter Models

**Files:**
- Create: `supabase/migrations/20270102070000_nexo_marketplace_fb_categories_and_pricing.sql`
- Create: `ci/test_marketplace_fb_categories_migration.py`
- Modify: `app/src/main/java/com/nexo/community/NexoMarketplaceFilters.kt`
- Modify: `app/src/main/java/com/nexo/community/MarketplaceRepository.kt`
- Test: `app/src/test/java/com/nexo/community/NexoMarketplaceFiltersTest.kt`

- [ ] **Step 1:** Write SQL migration widening `marketplace_listings_category_check` and adding `compare_at_price numeric` (`>= 0`).
- [ ] **Step 2:** Apply migration on Supabase project `jkulhszqwgfuyqnqhnes` via `apply_migration` and run `bash ci/check-migration-filenames.sh`.
- [ ] **Step 3:** Add Facebook Marketplace categories catalog (`NEXO_MARKETPLACE_TOP_CATEGORIES`, `NEXO_MARKETPLACE_ALL_CATEGORIES`), discount/compare-at formatting helpers, distance/nearby location helpers, `NexoMarketplaceLocationPrefsStore`, and `NexoMarketplaceRecentsStore` in `NexoMarketplaceFilters.kt`.
- [ ] **Step 4:** Add `compareAtPrice` to `NexoMarketplaceListing`, `createListing`, `updateListing`, and add `loadListingsByIds` to `MarketplaceRepository.kt`.
- [ ] **Step 5:** Add unit tests in `NexoMarketplaceFiltersTest.kt` and migration check in `ci/test_marketplace_fb_categories_migration.py`.

### Task 2: Build Facebook Marketplace Screens (`Explore`, `Local`, `Selling`, `Search & Categories`, `•••` Menu, `You`)

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoMarketplaceFacebookComponents.kt`
- Modify: `app/src/main/java/com/nexo/community/MarketplaceScreen.kt`
- Modify: `app/src/main/java/com/nexo/community/MainActivity.kt` (wire Marketplace callbacks for Groups, Events, Messages, Notifications, Settings, and QuickCreate Listing trigger)

- [ ] **Step 1:** Build Facebook-style Browse UI (`Explore` / `Local` / `More ▾` / `Sell` + Location pin, `"New for you"`, dismissible `"Local listings live here"` card with `Got it` + `Distance` sheet, edge-to-edge 2-column square product grid with `Nearby` badge, Save heart, and strikethrough discount price).
- [ ] **Step 2:** Build `Selling` hub view (`Inbox`, `Your listings`, `Announcements`, `Insights`, `Notifications` pills, blue `+ Create listing` CTA + helper tooltip, `Overview` & `Performance` cards with real DB metrics).
- [ ] **Step 3:** Build Marketplace Search & Categories overlay (`What do you want to buy?` + `Buy & sell groups`, `Sale events`, `Saved items`, `Top categories`, `All categories`).
- [ ] **Step 4:** Build Top-Right `•••` Menu (`Inbox`, `Saved`, `Recents`, `Marketplace profile`, `More options`) and `You` Profile hub (`Your listings`, `Marketplace status`, `Location`, `Notifications`, `Settings`).
- [ ] **Step 5:** Preserve and upgrade Create/Edit listing sheets with `compareAtPrice` & full Facebook category picker.

### Task 3: Redesign Notifications Screen to Match Facebook Screenshot

**Files:**
- Modify: `app/src/main/java/com/nexo/community/NexoSocialParityHelpers.kt`
- Modify: `app/src/main/java/com/nexo/community/NotificationsScreen.kt`
- Test: `app/src/test/java/com/nexo/community/NexoSocialParityHelpersTest.kt`

- [ ] **Step 1:** Add `formatCompactNotificationTime(lastEventAt, nowEpochMs)` (`Just now`, `13h`, `2d`, `14d`) and `buildNotificationAnnotatedText(item, actorName)` to `NexoSocialParityHelpers.kt`.
- [ ] **Step 2:** Update `NotificationsScreen.kt` top bar with bold `Notifications`, Discover action (`onOpenDiscover`), compact filter chips, and `Mark all read`.
- [ ] **Step 3:** Replace card-boxed rows with edge-to-edge Facebook rows (blue tint for unread, white/surface for read), 56dp avatar + white-ringed circular badge, inline bold actor+body text, compact time, full-width `Confirm` / `Delete` friend-request pills, and clean `•••` menu (`Mark as read`/`Mark as unread`, `Remove this notification`) preserving accessibility `StateDescription`.
- [ ] **Step 4:** Add unit tests in `NexoSocialParityHelpersTest.kt` for `formatCompactNotificationTime` and `buildNotificationAnnotatedText`.

### Task 4: Merge Discover & Global Search into Unified "Discover" Experience

**Files:**
- Modify: `app/src/main/java/com/nexo/community/DiscoverScreen.kt`
- Modify: `app/src/main/java/com/nexo/community/NexoFacebookShellComponents.kt`
- Modify: `app/src/main/java/com/nexo/community/MainActivity.kt`
- Modify: `app/src/main/java/com/nexo/community/NexoGlobalSearchScreen.kt` (remove unused duplicate or delegate cleanly to unified Discover UI)
- Modify: `app/src/androidTest/java/com/nexo/community/NexoDiscoverUiTest.kt`
- Test: `app/src/test/java/com/nexo/community/NexoFacebookParityShellTest.kt`

- [ ] **Step 1:** Expand `DiscoverScreen` to support unified scopes (`All`, `People`, `Public Channels`, `Posts`, `Marketplace`), debounced cross-NEXO discovery via `GlobalSearchRepository`, `Recent` discovery history, overlay back button + top pill bar (`Discover people, posts, Marketplace...`), while preserving QR Connect & Incoming Friend Requests when idle.
- [ ] **Step 2:** Rename `"Search"` copy in TopBar, Drawer, and Discover UI to `"Discover"` (`Discover NEXO`, `Discover People`, `Discover Channels`, `Discover across NEXO`, `Discover again`), updating `MainActivity.kt` so TopBar icon, Notifications Discover icon, and Drawer shortcut open unified Discover seamlessly.
- [ ] **Step 3:** Update `NexoDiscoverUiTest.kt` expectations (`Discover People`, `Discover Channels`, `Discover again`) and add unit tests covering merged scope resolution.

### Task 5: Final Verification & Pull Request

- [ ] **Step 1:** Run `python3 ci/test_*.py` checks & `bash ci/check-migration-filenames.sh`.
- [ ] **Step 2:** Run `./gradlew testArm64V8aDebugUnitTest :app:compileArm64V8aDebugAndroidTestKotlin assembleUniversalDebug --no-daemon`, verify APK size `< 49 MB` and 4 ABIs.
- [ ] **Step 3:** Commit, push branch `feat/fb-marketplace-notifications-discover`, open PR against `main`, bookmark URL artifact, and verify GitHub Actions CI green.
