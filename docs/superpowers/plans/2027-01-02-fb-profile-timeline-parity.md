# Facebook Profile & Timeline Full Parity Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Transform My Profile / Timeline (`ProfileScreen`) and its backend models/RPCs into a full Facebook-style profile matching all 9 reference screenshots (`All`, `Reels`, `Photos`, `Memories`, `Events`, hero cover overlay with floating Note bubble, Pro Dashboard, Intro Details/Links/Work/Education, Friends strip, Highlights strip, Inline Composer/Manage Posts, Memories Settings, and the 14-item Profile Settings screen with copyable link).

**Architecture:** Add a forward-only, RLS-locked Supabase migration for `profile_notes`, `profile_links`, `profile_experience_items`, `profile_preferences`, plus authenticated RPCs for filtered Reels (`saved`/`liked`/`shared`), Tagged Photos, Archived posts/stories, and privacy-respecting extended profile reads. Modularize Compose UI into focused files (`NexoProfileFacebookHelpers.kt`, `NexoProfileFacebookComponents.kt`, `NexoProfileSubScreens.kt`, updated `ProfileScreen.kt` and `NexoProfileTimeline.kt`), hide the redundant portrait `NexoTopBar` on `NexoTab.Profile` so the full-bleed cover overlay header takes over cleanly while keeping tablet `NavigationRail`, and wire every shortcut in `MainActivity.kt`.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Supabase PostgREST/RPC + Storage + RLS (PostgreSQL 17), JUnit 4, Compose UI Test.

---

## Global Constraints

- Never call raw Material `AlertDialog(` outside `NexoDesignSystem.kt` (`ci/test_shared_design_system_dialogs.py` fails otherwise); always use `NexoAlertDialog` or `NexoConfirmationDialog`.
- Never use `Search` as a user-facing destination name in Profile Settings (name the Profile Settings item `Discover` and open unified `DiscoverScreen`).
- Preserve all existing public function signatures on `NexoProfileTimeline`, `ProfileRepository`, `nexo_get_member_profile_v2`, and `nexo_posts_get_member_reels` so existing tests (`NexoProfileUiTest`, `NexoOtherUserProfileStateUiTest`, `NexoProfileTimelinePagingTest`, `ci/test_security_invariants_structure.py`) stay green.
- Every new Supabase table MUST enable RLS and use `SECURITY DEFINER SET search_path = ''` RPCs with `REVOKE ALL ... FROM public, anon` and `GRANT EXECUTE ... TO authenticated`.
- Add every new migration filename to `docs/MIGRATION_RECONCILIATION.csv` (`ci/migration_reconciliation_guard.py`).

## Review Focus

- Privacy & block leakage: extended details RPC (`nexo_profile_get_extended_details`) must check `user_blocks`, `nexo_profile_lock_blocks_view`, active account status, and field visibility (`public` / `friends` / `only_me`) before returning notes, links, or work/education items.
- URL safety: `profile_links` and `action_button_url` must enforce `https://` or `http://` schemes both in Postgres `CHECK` constraints and Kotlin validation so `javascript:` / `intent:` URLs cannot execute.
- Expired Profile Notes: `profile_notes` must filter `expires_at > now()` in queries and formatting helpers.
- Saved account switching: all async profile actions and repository calls check `NexoSupabase.isCurrentAccount(...)` where multi-step, and clear overlay state on account switch.
- Existing `NexoProfileUiTest` & `NexoNavigationDestinationsTest`: do not alter `NexoPhonePrimaryDestinations` or `OtherUserProfileScreen` test tags/labels.

---

### Task 1: Forward Supabase Migration & CI Contract Test

**Files:**
- Create: `supabase/migrations/20270102073000_nexo_fb_profile_timeline_parity.sql`
- Create: `ci/test_fb_profile_timeline_migration.py`
- Modify: `docs/MIGRATION_RECONCILIATION.csv`

**Interfaces:**
- Produces SQL tables: `public.profile_notes`, `public.profile_links`, `public.profile_experience_items`, `public.profile_preferences`.
- Produces RPCs: `nexo_profile_get_extended_details(uuid)`, `nexo_profile_upsert_note(text, text)`, `nexo_profile_clear_note()`, `nexo_profile_upsert_link(uuid, text, text, text, text)`, `nexo_profile_delete_link(uuid)`, `nexo_profile_upsert_experience(uuid, text, text, text, text, boolean, text)`, `nexo_profile_delete_experience(uuid)`, `nexo_profile_update_preferences(boolean, boolean, text, text, boolean)`, `nexo_profile_archive_post(uuid, boolean)`, `nexo_profile_get_archive(integer, integer)`, `nexo_posts_get_my_reels_filtered(text, integer, integer)`, `nexo_posts_get_tagged_photos(uuid, integer, integer)`, `nexo_stories_my_archive(integer, integer)`.

- [ ] **Step 1:** Write `supabase/migrations/20270102073000_nexo_fb_profile_timeline_parity.sql` with RLS-locked tables, covering FK indexes, input length/scheme constraints, and `SECURITY DEFINER SET search_path = ''` RPCs.
- [ ] **Step 2:** Apply migration live on Supabase (`jkulhszqwgfuyqnqhnes`) and record the exact `live_version` & `live_name` from `list_migrations` into `docs/MIGRATION_RECONCILIATION.csv`.
- [ ] **Step 3:** Add `ci/test_fb_profile_timeline_migration.py` validating SQL invariants, RLS enablement, auth.uid() checks, block/lock filtering, URL checks, and `public, anon` revokes.
- [ ] **Step 4:** Run `bash ci/check-migration-filenames.sh && python3 ci/test_fb_profile_timeline_migration.py && python3 ci/migration_reconciliation_guard.py` and verify exit code `0`.

---

### Task 2: Profile Models, Extended Repository Methods & Pure UI Helpers

**Files:**
- Modify: `app/src/main/java/com/nexo/community/ProfileModels.kt`
- Modify: `app/src/main/java/com/nexo/community/ProfileRepository.kt`
- Create: `app/src/main/java/com/nexo/community/NexoProfileFacebookHelpers.kt`
- Create: `app/src/test/java/com/nexo/community/NexoProfileFacebookHelpersTest.kt`

**Interfaces:**
- Produces in `ProfileModels.kt`: `NexoProfileNote`, `NexoProfileLink`, `NexoProfileExperienceItem`, `NexoProfilePreferences`, `NexoProfileExtendedDetails`, `NexoProfileArchivedPost`, `NexoProfileArchiveBundle`, `NexoTaggedPhotoItem`.
- Produces in `ProfileRepository.kt`: `loadExtendedProfileDetails`, `upsertProfileNote`, `clearProfileNote`, `upsertProfileLink`, `deleteProfileLink`, `upsertProfileExperience`, `deleteProfileExperience`, `updateProfilePreferences`, `setPostArchived`, `loadProfileArchive`, `loadMyReelsFiltered`, `loadTaggedPhotos`, `loadMyStoriesArchive`.
- Produces in `NexoProfileFacebookHelpers.kt`: `NexoProfileSectionTab`, `NexoProfileReelsFilter`, `NexoProfilePhotosFilter`, `formatCompactProfileCount`, `buildNexoProfileShareUrl`, `validateHttpProfileUrl`, `formatProfileIntroInlineSummary`, `formatBirthdayMonthDay`, `resolvePrimaryProfileActionMode`, `isProfileNoteActive`.

- [ ] **Step 1:** Add Kotlin `@Serializable` models in `ProfileModels.kt`.
- [ ] **Step 2:** Add failing unit tests in `NexoProfileFacebookHelpersTest.kt` covering compact counts (`950`, `3.1K`, `1.2M`), URL validation (`https://` accepted, `javascript:` rejected), expired vs active note check, Pro vs Standard action mode, and birthday formatting.
- [ ] **Step 3:** Implement `NexoProfileFacebookHelpers.kt` and `ProfileRepository.kt` methods with active-account checks and cancellation propagation.
- [ ] **Step 4:** Verify compilation & run `NexoProfileFacebookHelpersTest`.

---

### Task 3: Facebook Profile Hero, Intro Sections, Friends & Highlights Components

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoProfileFacebookComponents.kt`
- Modify: `app/src/main/java/com/nexo/community/NexoProfileTimeline.kt`

**Interfaces:**
- Produces in `NexoProfileFacebookComponents.kt`:
  - `NexoFacebookProfileCoverHero` (cover photo with overlaid `≡`, `For you`, `Discover`, `•••` settings, `[📷]`, overlapping `116dp` avatar + `[📷]`, floating Note bubble, Name + Verified badge + `[⌄]` Account switcher)
  - `NexoFacebookProfileIdentitySection` (`3.1K followers • 537 following`, Bio, inline Work/School summary icons, overlapping Friend avatars `"Friends with X mutual connections"`)
  - `NexoFacebookProfileActionButtons` (`Dashboard` / `+ Add to story` / `Edit` or `+ Add to story` / `Edit profile` / `•••`)
  - `NexoFacebookProfileTabsRow` (`All`, `Reels`, `Photos`, `Memories`, `Events`)
  - `NexoFacebookProfileDetailsSection` (`Personal details` w/ city, hometown lock, birthday + `"See more details"`; `Links`; `Work`; `Education`; `••• See more`)
  - `NexoFacebookProfileFriendsStrip` (4-card strip w/ online dot + mutuals + `See all`)
  - `NexoFacebookProfileHighlightsStrip` (`Create highlight` light-blue tile + tall `3:5` photo cards + Edit)
  - `NexoFacebookProfileTimelineComposerBlock` (`All posts` + `Filters`, `"What's on your mind?"` + Gallery, `Reel` & `Live` pills, full-width `Manage posts` button)
- Updates `NexoProfileTimeline.kt` with optional `hideDefaultHeader: Boolean = false`, `postFilterMode: String = "all"`, and `onOpenManagePosts: (() -> Unit)? = null` keeping all existing defaults untouched.

- [ ] **Step 1:** Create `NexoProfileFacebookComponents.kt` matching light and dark theme tokens cleanly with exact spacing, pills, icons, and accessibility roles.
- [ ] **Step 2:** Extend `NexoProfileTimeline.kt` cleanly without breaking any existing callers/tests.

---

### Task 4: Profile Sub-Tabs (Reels, Photos, Memories, Events) & Settings/Management Sub-Screens

**Files:**
- Create: `app/src/main/java/com/nexo/community/NexoProfileSubScreens.kt`
- Modify: `app/src/main/java/com/nexo/community/ProfileScreen.kt`

**Interfaces:**
- Produces in `NexoProfileSubScreens.kt`:
  - `NexoFacebookProfileReelsTab` (`Saved`, `Liked`, `Shared`, `Needs review` pill filters, 3-col vertical grid with gradient `Create reel` card & view counters, Needs Review inline Approve/Reject queue, fullscreen Reels player modal)
  - `NexoFacebookProfilePhotosTab` (`Tagged photos`, `Profile pictures`, `Cover photos`, `Albums` pill filters + Facebook-style collage/3-col photo grid + `NexoMediaViewer` preview + `NexoProfileAlbumsScreen` integration)
  - `NexoFacebookProfileMemoriesTab` (`Only you can see your memories` + `Settings`, story/post throwback cards w/ dismiss & share) & `NexoMemoriesSettingsSubScreen` (`Camera roll sharing suggestions` toggle + `Memories settings` launch)
  - `NexoFacebookProfileEventsTab` (`Have something coming up?` + `#1877F2` `Create an event`, Upcoming/Past event cards + `See all`)
  - `NexoFacebookProfileSettingsScreen` (`← Profile Settings`, avatar badge, all 14 rows including `Discover`, `Turn off/on pro mode`, `View as`, `Archive`, `Activity log`, `Review posts and tags`, `Privacy Center`, `Share profile`, `Invite people to connect`, `Fan engagement`, `Add action button`, `Profile status`, `Show your profile is verified`, `Edit highlights`, and `Your profile link` + `Copy link`)
  - `NexoProfileAlertDialog` workflows (`Edit Note`, `Add/Edit Link`, `Add/Edit Work or Education`, `Add Action Button`, `Dashboard Analytics`, `View As Public/Friend Preview`, `Archive Manager`, `Manage Posts`, `Activity Log`, `Post Filters`, `Account Switcher`, `Fan Engagement`, `Profile Status`).
- Rewrites `ProfileScreen.kt` to connect all tabs, hero interactions, photo pickers (directly from camera icons as well as `EditProfileScreen`), and callbacks cleanly.

- [ ] **Step 1:** Implement `NexoProfileSubScreens.kt` using `NexoAlertDialog` (never raw `AlertDialog`) for all modals.
- [ ] **Step 2:** Wire everything inside `ProfileScreen.kt` preserving existing constructor parameters (`onEditProfile`, `onOpenFriends`, `onCreatePost`) at the front and adding new optional defaulted navigation callbacks at the end.

---

### Task 5: MainActivity Full-Bleed Chrome, Navigation Callbacks & UI Tests

**Files:**
- Modify: `app/src/main/java/com/nexo/community/MainActivity.kt`
- Modify: `app/src/androidTest/java/com/nexo/community/NexoProfileUiTest.kt`

- [ ] **Step 1:** Update `MainActivity.kt` to hide `NexoTopBar` on phone (`!useNavigationRail`) when `selected == NexoTab.Profile` and no modal overlay is active, and wire `ProfileScreen` callbacks (`onOpenDrawer`, `onOpenFeed`, `onOpenDiscover`, `onCreateStory`, `onCreateReel`, `onGoLive`, `onOpenEventsHub`, `onOpenMemoriesHub`, `onOpenPrivacySettings`, `onOpenAccountSwitcher`, `onOpenMessagesForMember`, etc.).
- [ ] **Step 2:** Add Compose UI tests in `NexoProfileUiTest.kt` covering:
  - Profile 5-tab strip switching (`All`, `Reels`, `Photos`, `Memories`, `Events`)
  - Profile Settings screen rendering `Your profile link`, `Copy link`, `Turn off pro mode` / `Turn on pro mode`, and `Discover` (not `Search`).
- [ ] **Step 3:** Run all CI Python checks (`migration_reconciliation_guard.py`, `test_shared_design_system_dialogs.py`, `test_fb_profile_timeline_migration.py`, `test_security_invariants_structure.py`, XML validation), Gradle unit tests (`testArm64V8aDebugUnitTest`), Instrumentation test compilation (`:app:compileArm64V8aDebugAndroidTestKotlin`), and `assembleUniversalDebug` (< 49 MB, 4 ABIs).
- [ ] **Step 4:** Commit to `feat/fb-profile-timeline-parity`, push, open PR, bookmark URL artifact, and verify GitHub Actions CI passes green.
