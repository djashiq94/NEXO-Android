# Nexo — Continuity Log

> Single source of truth for AI coding sessions. Update this file at the end of every meaningful PR or session. Do not invent features or tables not confirmed in the repo.

## Current Snapshot
- **Last updated:** 2026-12-27
- **Active branch / commit:** `main` @ `472e649`
- **Current phase:** Phase 1 (P0 Stability & Security)

## Architecture Boundaries (Do Not Violate)
- **Supabase:** Auth (single source of truth), Postgres + RLS, Storage, Realtime.
- **Cloudflare (Workers + RealtimeKit / SFU):** Server-side call-session creation & short-lived participant token issuance. Never expose Cloudflare API keys in clients.
- **Firebase (FCM HTTP v1):** Lightweight wake-up pushes & incoming-call alerts only. Key device tokens to Supabase `user_id`.
- **GitHub:** Every schema change ships as a SQL migration with RLS enabled.

## What Is Working (Verified)
- [ ] Auth / Login / Session restore
  - The registration-trigger login regression is fixed in a new migration source.
  - The destination live ledger contains the fix under version `20261227094157`; the tracked source is currently `20261227094200`, so byte-level provenance remains unresolved.
  - Full physical-device login/session acceptance remains open.
- [ ] Feed (create, paginate, react, comment)
  - Repository implementation exists.
  - Full runtime acceptance remains open.
- [ ] Chat (1:1 threads, group threads, attachments, read receipts)
  - Repository implementation exists.
  - Full two-account runtime acceptance remains open.
- [ ] Calling (1:1 voice/video, Cloudflare token Worker, FCM v1 ring)
  - `nexo-call-session` deployed to destination Edge Function version 2 with JWT verification enabled.
  - Provider-meeting cleanup was patched for call-session/participant database-insert failures.
  - Two-physical-device acceptance remains open.
- [ ] Push notifications (token registration, refresh, cleanup)
  - `nexo-push-worker` deployed to destination Edge Function version 2 with JWT verification enabled.
  - Current data-only/privacy allowlist implementation is deployed.
  - Two-physical-device background delivery remains open.

## Known Blockers / Bugs
- `[P0]` **Destination SECURITY DEFINER hardening not yet applied** — new migration `20261227100000_nexo_security_definer_policy_helper_hardening.sql` passes an isolated PostgreSQL fixture, but has not yet been applied through the normal destination migration mechanism.
- `[P0]` **Destination migration provenance mismatch** — live ledger contains `20261227094157_nexo_auth_registration_trigger_login_fix`; tracked source is `20261227094200_nexo_auth_registration_trigger_login_fix.sql`. Do not rename/edit/delete the applied history until byte-level provenance is resolved.
- `[P0]` **Physical call/push acceptance** — background incoming-call, token issuance, provider join and failure-recovery behavior still require two physical Android devices.
- `[P1]` **Live security integration suite** — current GitHub Actions run skips the live Supabase mutation/integration suite because dedicated test credentials are not configured.
- `[P1]` **Cloudflare Worker source boundary** — no separate Cloudflare Worker source is present in the repository; the current server boundary is Supabase Edge Function → Cloudflare RealtimeKit REST API. Do not invent a Worker implementation without an explicit architecture change.
- `[P1]` **Full destination clean-room replay** — repository/source migration history is not yet proven replayable from an empty Supabase project.

## Completed This Session

### Task 1 — Migration Ledger Reconciliation
- Read the repository migration/reconciliation artifacts and current destination ledger.
- Current destination ledger: **64 rows**, latest `20261227094157 / nexo_auth_registration_trigger_login_fix`.
- Recorded the complete destination ledger snapshot in `docs/DESTINATION_MIGRATION_LEDGER.csv`.
- Recorded reconciliation procedure and verification status in `docs/DESTINATION_MIGRATION_LEDGER_RECONCILIATION.md`.
- Added the current tracked-only login-fix source and new hardening migration to `docs/MIGRATION_RECONCILIATION.csv`.
- No applied migration or live migration-ledger row was edited or deleted.

### Task 2 — SECURITY DEFINER Hardening
- Added `supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql`.
- The migration moves shared MFA helpers behind `private`, copies policy-only SECURITY DEFINER helpers into the private schema, repoints policies, locks `search_path`, revokes client EXECUTE from public helper RPCs, and hardens registration/realtime trigger helpers.
- Updated `supabase/tests/security_invariants.sql` with policy-helper/private-schema/least-privilege assertions.
- Executed a transaction-scoped fixture against `NEXO-Isolated-DB-Validation`; the hardening migration and assertions completed successfully and were rolled back.
- A read-only production/destination security-invariant probe currently fails at the expected pre-hardening condition: `private.nexo_mfa_pre_request()` is not present in the destination yet.

### Task 3 — Call & Push Boundary
- Patched `supabase/functions/nexo-call-session/index.ts` to deactivate the Cloudflare meeting when call-session or participant persistence fails after provider meeting creation.
- Deployed `nexo-call-session` to destination version 2 with `verify_jwt=true`.
- Confirmed repository call-session security tests exist and current CI executes them.
- Deployed the repository's privacy-hardened `nexo-push-worker` and shared payload contract to destination version 2 with `verify_jwt=true`.
- Current GitHub Actions Edge Function/push test gates passed.
- Added `docs/CALL_PUSH_BOUNDARY_CHECK.md` with exact architecture boundary and two-device acceptance checklist.

## Verification Evidence
- GitHub Actions run `#2287` (run `52091619297`) reached and passed:
  - migration filename guard
  - migration reconciliation inventory guard
  - normalized migration SQL token comparison
  - database security-invariant SQL structure guard
  - friend/group push migration source contract
  - Edge Function security gate tests
  - push payload privacy/delivery contract tests
  - registration client-IP trust tests
  - destructive integration-test target safety guard
- The same run skipped the live Supabase security integration and live two-account tests because dedicated test credentials are not configured.
- Android JVM/build stages were still running at the last checkpoint.
- Isolated PostgreSQL hardening fixture: **passed**; transaction rolled back.
- Destination Edge Functions:
  - `nexo-call-session`: version 2, `verify_jwt=true`
  - `nexo-push-worker`: version 2, `verify_jwt=true`

## Next 3 Concrete Tasks
1. **`supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql` + destination migration deployment path** — apply the hardening migration through the normal Supabase migration mechanism without editing the existing ledger; **Done when:** destination ledger records the new migration identity, private MFA/policy helpers exist, public client EXECUTE is removed, and `supabase/tests/security_invariants.sql` passes against the destination.
2. **`docs/DESTINATION_MIGRATION_LEDGER_RECONCILIATION.md` + live ledger/source provenance** — resolve the `20261227094157` vs `20261227094200` registration-trigger identity mismatch using byte-level comparison and deployment provenance; **Done when:** the repository records an authoritative mapping without editing/deleting the applied migration or inventing a ledger row.
3. **`docs/CALL_PUSH_BOUNDARY_CHECK.md` + Android call/push stack** — execute the two-physical-device acceptance matrix; **Done when:** background incoming-call FCM, authorization/token issuance, RealtimeKit join, call termination, stale-token cleanup and provider-failure cleanup all pass on two real devices.

## Do Not Touch / Frozen Decisions
- Auth provider: Supabase Auth only (do not add Firebase Auth).
- Existing migrations: never edit applied migrations—always add a new timestamped migration.
- Do not expose Supabase service-role keys, Cloudflare API keys, or Firebase service-account credentials in the Android client.
- Do not delete old APK/update artifacts from Storage as part of backend migration work unless explicitly requested.
- Do not delete Appwrite, Codemagic, AppCircle, or legacy CI/release files until external usage is proven dead.
- Do not delete migration files or alter the live migration ledger to make histories appear aligned.
- Do not claim runtime feature verification based solely on source-code presence.
- Do not claim Messenger-level E2EE until the complete implementation and validation are finished.
