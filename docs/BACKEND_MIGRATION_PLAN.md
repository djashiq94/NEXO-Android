# NEXO backend migration plan: Supabase to Appwrite

**Status:** Source inventory, isolated Appwrite account-device operations, Android-Keystore-backed cookie persistence, and an initial three-table profile schema are committed/configured for evaluation. Appwrite Cloud project `NEXO-Migration-Test` (`6b2763a8000a2cf88760`, `sgp`) has Android platform `com.nexo.community`, serverless TablesDB database `nexo_main`, three empty profile tables with no direct client permissions and row security enabled, and deployed Function `nexo_profile_api` (`6b277c82052156bf3146`) for verified-user profile operations. Supabase remains the active production backend; no production data has been copied or changed.

**Baseline:** `2b13623ebc53eb9f30e1626b3ff4387dd33632df` on `main` (20 December 2026).

## 1. Target recommendation

Evaluate **Appwrite Cloud Free** as NEXO's replacement backend.

Why this target:
- It provides managed authentication, relational TablesDB, file storage, Realtime, and Functions in one platform.
- It publishes fixed free-tier limits. When a Free-plan resource limit is reached, Appwrite denies the affected API access until the next billing period or an upgrade; Free users cannot buy extra resources under that plan. This is preferable when avoiding surprise usage charges is a priority.
- Appwrite provides an official Supabase migration wizard that can import users, database data, and files.

Current Free-plan limits to validate against NEXO's real usage:
- 75,000 monthly active users.
- 500,000 database reads and 250,000 database writes per month.
- 2 GB file storage and 5 GB API bandwidth per month.
- 250 concurrent Realtime connections and 2 million Realtime messages per month.
- 1 TablesDB database, 1 storage bucket, and 2 Functions per project.
- Projects pause after one week of inactivity.

The 2 GB storage allowance is a strict planning constraint. Do not migrate historical APK/update archives wholesale; retain only the currently supported release artifacts and separately measure user-uploaded media before choosing the final storage layout.

These quotas are not an unlimited production guarantee. NEXO's photo/video usage, chat traffic, push events, and function count must be measured before cutover. Keep usage dashboards under review and do not upgrade or enable paid usage as part of this migration without an explicit decision.

## 2. What the repository currently depends on

Source inventory from the `main` tree:
- One central `NexoSupabase` client configures Supabase Auth, PostgREST, Storage, Realtime, and Functions.
- 21 repository classes in the Android app directly coordinate backend data.
- 114 tracked SQL migration files define the database evolution.
- 8 Supabase Edge Function entrypoints implement app-update publishing, call cleanup/session handling, message expiry, push delivery, RealtimeKit webhook handling, registration checks, and story expiry.
- The Android client stores encrypted account sessions and supports multiple saved account slots.
- Firebase Cloud Messaging and Cloudflare RealtimeKit are external integrations and do not need to be replaced just because the database provider changes.

This is a provider migration, not a URL swap. Appwrite's free TablesDB is relational, but it is accessed through the Appwrite API rather than arbitrary SQL. The Supabase SQL functions, triggers, scheduled jobs, and RLS policies therefore need explicit equivalents.

## 3. Migration compatibility and known gaps

The Appwrite Supabase migration tool documents these results:
- Users: automatic import, with OAuth users required to authenticate again with their OAuth provider.
- Database resources: automatic import.
- Rows: partial migration; the imported result must be checked.
- Files: automatic import.
- Edge Functions: manual rewrite.

Important limitations:
- Advanced PostgreSQL indexes, PostgreSQL functions, and scheduling are not migrated one-to-one.
- Supabase RLS policies must be redesigned as Appwrite table/row permissions and, where the rule is too complex, server-side Function checks.
- Friend-only, friends-of-friends, custom-audience, group-membership, blocked-user, and private-content rules need explicit security tests. Never replace them with permissive client-side filtering.
- Auth user-ID preservation and all foreign-key references to `auth.users` must be checked in a migration dry run before importing production users.
- Existing Supabase sessions are provider-specific. Users may need to sign in again; the encrypted Supabase session store must not be reused as an Appwrite session.
- The Free tier allows two Appwrite Functions per project, so the eight existing Edge Function entrypoints would need consolidation into at most two routed Functions. Confirm trigger, schedule, and timeout requirements before adopting this design.

## 4. Staged procedure

### Phase 0 — Source assessment (complete)

- [x] Confirm current `main` baseline.
- [x] Inventory Android backend modules, SQL migration count, and Edge Function entrypoints.
- [x] Identify provider-specific features that require redesign.
- [x] Keep the live Supabase project as the untouched source of truth.

### Phase 1 — Create a clean Appwrite evaluation project (complete)

1. [x] Create the isolated Appwrite Cloud project `NEXO-Migration-Test`.
2. [x] Select Singapore (`sgp`) for the evaluation region and use `https://sgp.cloud.appwrite.io/v1`.
3. [x] Register the Android platform using package ID `com.nexo.community`.
4. [x] Record the non-secret project ID and endpoint in this migration documentation/configuration; never commit API keys or passwords.
5. [x] Do not run the Supabase migration wizard; production import remains blocked pending schema/permission validation.

### Phase 2 — Design and test the target data model (in progress)

1. [x] Map the initial `profiles`, `member_private`, and `profile_privacy` slice from Android contracts into Appwrite TablesDB; see `appwrite/schema/profile-tables.json`.
2. [x] Create the three empty tables with identity/username indexes, nullable unique legacy-ID mapping, no table-level grants, and row security enabled.
3. [ ] Recover and compare the complete source DDL/live catalog (columns, checks, defaults, triggers, and indexes); the tracked repo lacks the original base DDL.
4. [x] Keep direct client/table and row permissions empty; add the verified-user-only Function with identity verification, strict field allowlists and owner-only operations.
5. [ ] Migrate friendship, block, custom-audience and profile-lock checks, then implement and verify cross-member reads with two test accounts.
6. Map SQL RPCs and triggers to Appwrite Functions or explicit transactional operations.
7. Build synthetic test fixtures for profiles, friendships, friend requests, groups, posts, comments, messages, attachments, notifications, presence, and privacy settings.
8. Verify that unauthorized users cannot read private rows or call privileged operations.

### Phase 3 — Implement the Android provider layer

1. [x] Add an optional Appwrite SDK client/configuration scaffold while retaining Supabase as the active backend; upgrade to Android SDK 32.0.0 for account-device APIs.
2. [x] Add an isolated adapter for Appwrite device-based multi-account listing, switching, account removal, and sign-out, with offline mapping tests. Keep exactly one SDK Client instance.
3. [x] Implement an Android-Keystore AES-GCM SharedPreferences facade for Appwrite's cookie/device/session store, binding each encrypted value to its preference key with AES-GCM AAD.
4. [ ] Execute the five Android instrumented cookie-storage tests, including a recreated Appwrite SDK cookie store, and verify cookie persistence across an app restart before authentication/UI integration.
5. [ ] Migrate authentication and account switching in the isolated evaluation project after the session-storage security gate passes.
6. [x] Deploy the verified-user-only `nexo_profile_api` Function with `rows.read`/`rows.write` scopes, JWT-to-account identity verification, allowlisted self-profile operations, and no direct row permissions. Local tests pass 16/16, including a mocked two-account isolation simulation; live unauthenticated probe returns HTTP 401. The simulation is not a substitute for live Appwrite session testing.
7. [ ] Perform live two-account Appwrite provisioning/read/update and direct-access denial tests before any NEXO UI integration.
8. [ ] Migrate friendship/block/custom-audience/profile-lock checks before enabling cross-member profile reads.
9. [ ] Migrate profile/friend/group reads and writes, then feed and messaging.
10. [ ] Migrate file upload/download and signed/permission-checked previews.
11. [ ] Replace Supabase Realtime subscriptions with Appwrite Realtime subscriptions.
12. [ ] Replace Edge Function calls with Appwrite Function endpoints.
13. [ ] Keep FCM delivery and Cloudflare RealtimeKit integrations, changing only their backend registration/webhook plumbing as needed.
14. [ ] Keep the old Supabase implementation available until Appwrite parity is verified. Do not introduce unverified dual-writes.

### Phase 4 — Dry-run data migration

1. Export and preserve a recoverable Supabase database backup and a list of Storage objects.
2. Use a non-production test dataset first; confirm how the importer maps user IDs, timestamps, rows, and relationships.
3. Run the Appwrite Supabase migration wizard only after the target schema and permission model are ready.
4. Compare source and target row counts, IDs, foreign keys, file counts, file sizes, and representative file checksums.
5. Manually recreate and test functions, database logic, permissions, and scheduled jobs that the wizard does not migrate.
6. Repeat the test migration until validation is clean.

Migration credentials must be entered only into the official provider migration interface. Do not paste the Supabase database password, service-role key, Appwrite API key, or any access token into ChatGPT, source files, GitHub issues, or logs.

### Phase 5 — Acceptance and cutover (not started)

Required acceptance gates:
- Sign-up, email verification, sign-in, recovery, sign-out, and account switching.
- Profile privacy, friend permissions, blocking, custom audiences, and group membership.
- Feed, posts, comments, stories, videos, and media access.
- Conversation membership, messages, attachments, receipts, typing/presence, and disappearing messages.
- Notifications, FCM token registration, push delivery, and scheduled cleanup.
- Call-session creation, RealtimeKit webhook validation, and app-update delivery.
- Realtime reconnect, pagination, data integrity, and rate/usage limits.

Only after all gates pass:
1. Freeze writes briefly for final export/import and final reconciliation.
2. Release an Android version configured for Appwrite and enforce a safe minimum-version strategy.
3. Keep Supabase available during the rollback window. Do not delete or modify its data during the migration.
4. Do not shut down the old backend until older installed app versions can no longer write to it and rollback has been addressed.

## 5. Explicit safety boundaries

- No Supabase production schema, data, policies, storage, functions, or secrets are changed in Phase 0 or Phase 1.
- No production export/import is started until a test migration has passed.
- No APK is built or released until the Appwrite backend passes acceptance tests and the user explicitly requests the release.
- No paid Appwrite plan or additional resource purchase is enabled without explicit approval.
- If the free-tier quotas cannot safely support NEXO, stop before cutover and reassess rather than silently accepting charges or weakening security.

## 6. Official references

- Appwrite Free plan: https://appwrite.io/pricing
- Free-plan quota enforcement: https://appwrite.io/docs/advanced/billing/free
- Supabase-to-Appwrite migration guide: https://appwrite.io/docs/advanced/migrations/supabase
- Migration resource/limitation matrix: https://appwrite.io/docs/advanced/migrations
- TablesDB concepts and permissions: https://appwrite.io/docs/products/databases/tablesdb
- Appwrite Android setup guide: https://appwrite.io/docs/tutorials/android/step-3
- NEXO Android adapter notes: [APPWRITE_ANDROID_ADAPTER.md](APPWRITE_ANDROID_ADAPTER.md)
