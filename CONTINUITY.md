# Nexo — Continuity Log

> Single source of truth for AI coding sessions. Update this file at the end of every meaningful PR or session. Do not invent features or tables not confirmed in the repo.

## Current Snapshot
- **Last updated:** 2026-12-27 (autonomous P0/P1 execution checkpoint)
- **Active branch / commit:** `main` @ `8d13a1e85e4667d89d1c43f74f6bb40af52540c4`
- **Current phase:** Phase 1 (P0 Stability & Security)

## Architecture Boundaries (Do Not Violate)
- **Supabase:** Auth (single source of truth), Postgres + RLS, Storage, Realtime.
- **Call boundary:** Android → `nexo-call-session` Supabase Edge Function → Cloudflare RealtimeKit REST API. No separate Cloudflare Worker source exists in the repository. Never expose Cloudflare API keys in clients.
- **Firebase (FCM HTTP v1):** Lightweight wake-up pushes & incoming-call alerts only. Key device tokens to Supabase `user_id`.
- **GitHub:** Every schema change ships as a SQL migration with RLS enabled.

## Feature Verification Status

> **Important:** The following statuses are intentionally conservative. Code presence/deployment is not treated as end-user runtime verification.

- **Auth / Login / Session restore — CODE REVIEWED ONLY / NEEDS LIVE DEVICE**
- **Feed (create, paginate, react, comment) — CODE REVIEWED ONLY / NEEDS LIVE DEVICE**
- **Chat (1:1, group, attachments, read receipts) — CODE REVIEWED ONLY / NEEDS LIVE DEVICE**
- **Calling (1:1 voice/video) — CODE REVIEWED ONLY / NEEDS LIVE DEVICE**
- **Push notifications — CODE REVIEWED + AUTOMATED CONTRACT TESTED / NEEDS LIVE DEVICE**

## Automated / Deployment Evidence
- [ ] Auth / Login / Session restore
  - The registration-trigger login regression is fixed in tracked source `20261227094200_nexo_auth_registration_trigger_login_fix.sql`.
  - Destination ledger identity is `20261227094157 / nexo_auth_registration_trigger_login_fix`.
  - Byte-level comparison is **not equal**: live ledger statement length/MD5 differs from the tracked file (`2579` bytes / `a095567014d9b0098bf885f84bcda63e` vs tracked source `3311` bytes / `f78415ad7190914324fbdec40027268e`).
  - Provenance mapping is resolved as the same logical change: the live migration was deployed seven seconds after Git commit `8e47074143f1bff747d17226a0875ad19271649c`, which introduced the tracked SQL. No applied migration or ledger row was edited/deleted.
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
- [P0] **Two-device call/FCM acceptance** — background incoming-call delivery, RealtimeKit join/media, termination/reconnect, stale-token cleanup and provider-failure recovery still require two real Android devices. **NEEDS LIVE DEVICE.**
- [P1] **Remaining SECURITY DEFINER review** — live destination still contains many intentionally public authenticated SECURITY DEFINER RPCs. The policy-only helper family was hardened, but remaining public RPCs require classification and targeted review rather than blanket revocation.
- [P1] **Live Supabase integration suite** — GitHub Actions run `52093441634` failed at the migration reconciliation inventory guard before Android tests; live Supabase security/social integration tests were skipped because dedicated test credentials are not configured.
- [P1] **Full destination clean-room replay** — ordered replay remains unproven because authoritative pre-history social DDL and posts-foundation deployment provenance are incomplete.
- [P1] **Push deployment/source drift must remain watched** — destination `nexo-push-worker` is version 2 with JWT verification enabled; actual FCM delivery remains **NEEDS LIVE DEVICE**.
- [P2] **Facebook/Messenger parity gaps** — no full post tagging/mentions/hashtags/check-ins, scheduled posts, group-chat polls, location sharing, richer message edit/forward/unsend, Memories, Pages/business/creator identity, Events/Live/Marketplace parity, or unified cross-domain search is established as complete.

## Completed This Session

### Task 1 — Migration Ledger Reconciliation
- Read the repository migration/reconciliation artifacts and current destination ledger.
- Current destination ledger now contains the forward hardening sequence through `20261227101157 / nexo_normalize_friend_request_accepted_push_route`.
- Recorded the complete destination ledger snapshot in `docs/DESTINATION_MIGRATION_LEDGER.csv`.
- Recorded reconciliation procedure and verification status in `docs/DESTINATION_MIGRATION_LEDGER_RECONCILIATION.md`.
- Added the current tracked-only login-fix source and new hardening migration to `docs/MIGRATION_RECONCILIATION.csv`.
- No applied migration or live migration-ledger row was edited or deleted.

### Task 2 — SECURITY DEFINER Hardening
- Added `supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql`.
- Applied it to the destination through the normal Supabase migration mechanism; the destination ledger now records `20261227100841 / nexo_security_definer_policy_helper_hardening`.
- Post-apply targeted destination assertions passed: private MFA helpers exist, public MFA helpers are absent, 24 policy-only helpers exist in `private`, all 24 have locked `search_path`, registration/realtime/profile-lock client EXECUTE is removed.
- The full `supabase/tests/security_invariants.sql` initially exposed several destination/source drift issues. Forward-only fixes were added and applied: Realtime policy-name assertion alignment, internal notification-writer ACL hardening, unified friend/group push delivery, and accepted-friend-request route normalization.
- After those fixes, the complete `supabase/tests/security_invariants.sql` executed successfully against the destination and returned no rows/exceptions. This is the authoritative destination SQL test evidence for the current security-invariant suite.
- The isolated PostgreSQL hardening fixture remains passed and rolled back.

### Task 3 — Call & Push Boundary
- Patched `supabase/functions/nexo-call-session/index.ts` to deactivate the Cloudflare meeting when call-session or participant persistence fails after provider meeting creation.
- Deployed `nexo-call-session` to destination version 2 with `verify_jwt=true`.
- Confirmed repository call-session security tests exist and current CI executes them.
- Deployed the repository's privacy-hardened `nexo-push-worker` and shared payload contract to destination version 2 with `verify_jwt=true`.
- Current GitHub Actions Edge Function/push test gates passed.
- Added `docs/CALL_PUSH_BOUNDARY_CHECK.md` with exact architecture boundary and two-device acceptance checklist.

## Verification Evidence

- GitHub Actions run `#2287` (run `52091619297`) passed the migration, security-structure, Edge Function, push-payload, registration-IP and destructive-test safety gates listed in the Verification Gate below.
- The same run skipped live Supabase security integration and live two-account tests because dedicated test credentials were not configured.
- Isolated PostgreSQL hardening fixture: **PASS**; transaction rolled back.
- Destination migration ledger now includes `20261227100841 / nexo_security_definer_policy_helper_hardening`.
- Destination targeted hardening SQL assertions: **PASS**; transaction rolled back.
- Full `supabase/tests/security_invariants.sql` destination run: **PASS** after the forward-only fixes; the transaction rolled back and returned no assertion rows/errors.
- Destination Edge Functions: `nexo-call-session` version 2 and `nexo-push-worker` version 2, both `verify_jwt=true`.
- Previous Android validation run `52093441634` on `a6cc7bd` failed at the migration reconciliation inventory guard.
- Current Android validation run `52096157198` / Actions run `#2315` on the post-fix mainline **PASSED**. Migration reconciliation, normalized migration SQL comparison, security-invariant structure, push migration contract, shared dialog guard, live Supabase security integration, live two-account social/messaging integration, Android JVM unit tests, instrumentation-test compilation, XML validation, APK build, and APK publication all completed successfully.
- The reconciliation guard now explicitly accepts version/name drift when the CSV marks `version_and_name_exact=no`; run `#2315` reports **183 tracked SQL files / 183 CSV rows / 173 mapped / 170 exact / 3 version-name mismatches / 10 unmapped tracked / 0 live-only rows**. This remains static inventory evidence, not proof of production migration replay.

## Verification Gate — 2026-12-27

### Status

- [x] **No unverified claims:** feature sections below distinguish **CODE REVIEWED ONLY / NEEDS LIVE DEVICE** from verified automated checks. No end-user feature is marked runtime-verified without evidence.
- [x] **Source-only changes marked honestly:** Auth, Feed, Chat, Calling and Push remain runtime-unverified where physical/device acceptance is required.
- [x] **Database / RLS safety:** the SECURITY DEFINER change is a new forward-only migration: `supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql`. No applied migration was edited or deleted. The hardening migration and security assertions passed in the isolated PostgreSQL fixture and were rolled back.
- [x] **Secrets & boundaries:** repository search found server-only secret *references* only in server/Edge Function code via environment variables; no literal Supabase service-role key, Cloudflare API token, or Firebase service-account private-key value was found in the searched source. FCM source uses the explicit data-only allowlist. This is source/repository evidence, not proof of Git history or deployed-secret configuration.

### Evidence Attached

- **CI / test run:** [GitHub Actions run #2287 / 52091619297](https://github.com/djashiq94/NEXO-Android/actions/runs/52091619297)
  - migration filename guard — **PASS**
  - migration reconciliation inventory guard — **PASS**
  - normalized migration SQL token comparison — **PASS**
  - database security-invariant SQL structure guard — **PASS**
  - friend/group push migration source contract — **PASS**
  - Edge Function security gates — **PASS (6/6)**
  - push payload privacy/delivery contract — **PASS (5/5)**
  - registration client-IP trust — **PASS (7/7)**
  - destructive integration-target safety — **PASS (7/7)**
  - live Supabase security integration — **SKIPPED: dedicated test credentials not configured**
  - live two-account social/messaging — **SKIPPED: dedicated test credentials not configured**

- **Isolated PostgreSQL fixture:** hardening migration + assertions — **PASS**, transaction rolled back.

- **Deployed Edge Functions:** destination `nexo-call-session` version 2 and `nexo-push-worker` version 2, both with `verify_jwt=true`.

- **Current Android validation run:** [GitHub Actions run 52091957705](https://github.com/djashiq94/NEXO-Android/actions/runs/52091957705) — **IN PROGRESS** at this checkpoint. It is not treated as evidence of completion.

### Still Pending Live / Runtime Verification
- Two physical Android devices for background incoming-call FCM.
- Real call authorization/token issuance and RealtimeKit audio/video join.
- Real call termination/reconnect and provider-failure cleanup.
- Stale FCM-token cleanup against Firebase.
- Two-account Auth/session acceptance.
- Full live Supabase security integration suite.
- Full destination clean-room replay.
- Current Android build/test validation after fixing the migration-reconciliation CI guard.
### Evidence rule

A repository implementation, deployment record, or source inspection alone does **not** mark an end-user feature as working. Until runtime/device evidence is attached, those capabilities remain **CODE REVIEWED ONLY** or **NEEDS LIVE DEVICE**.

## Next 3 Concrete Tasks
1. **Phase 1 SECURITY DEFINER live-application gate** — the 26-function internal/trigger/worker ACL migration is drafted but **NOT APPLIED**. Validate it in an isolated disposable database when available; then rerun `supabase/tests/security_invariants.sql` and targeted ACL assertions before any production application.
2. **Phase 1 two-device call/FCM acceptance** — execute `docs/CALL_PUSH_BOUNDARY_CHECK.md` on two real Android devices for background FCM, call token issuance, RealtimeKit join, termination/reconnect, stale-token cleanup and provider-failure cleanup. **NEEDS LIVE DEVICE.**
3. **Phase 2 media thumbnail contract** — the additive nullable `post_attachments` thumbnail metadata migration and static CI guard are drafted and CI-validated; keep it unapplied until migration reconciliation/isolated replay gates pass, then wire server-generated derivatives and authorized read paths.

## Do Not Touch / Frozen Decisions
- Auth provider: Supabase Auth only (do not add Firebase Auth).
- Existing migrations: never edit applied migrations—always add a new timestamped migration.
- Do not expose Supabase service-role keys, Cloudflare API keys, or Firebase service-account credentials in the Android client.
- Do not delete old APK/update artifacts from Storage as part of backend migration work unless explicitly requested.
- Do not delete Appwrite, Codemagic, AppCircle, or legacy CI/release files until external usage is proven dead.
- Do not delete migration files or alter the live migration ledger to make histories appear aligned.
- Do not claim runtime feature verification based solely on source-code presence.
- Do not claim Messenger-level E2EE until the complete implementation and validation are finished.


### 27 December 2026 — Continuation verification checkpoint

- Re-read `CONTINUITY.md` and `README.md` before resuming.
- Verified destination migration ledger now contains `20261227100000` hardening and the subsequent forward-only notification/push fixes through `20261227101157`.
- Executed the complete tracked `supabase/tests/security_invariants.sql` directly against destination project `jkulhszqwgfuyqnqhnes`; **PASS** — SQL execution returned `[]` with no assertion exception. This is database-level evidence only, not Android/runtime acceptance.
- Re-checked registration-trigger provenance: tracked source and live ledger statement are not byte-identical, but the live migration maps to Git commit `8e47074143f1bff747d17226a0875ad19271649c`, created at `09:41:50Z`, seven seconds before the destination ledger version `20261227094157`. The reconciliation is therefore documented as provenance mapping, not byte-for-byte identity.
- The next unblocked work is now the two-physical-device call/push acceptance. This environment cannot operate two physical Android devices, so no runtime success is claimed. The task remains **NEEDS LIVE DEVICE**.

## 27 December 2026 — Fresh Facebook + Messenger gap audit

- Re-audited the current repository tree, current Supabase destination migration ledger, deployed Edge Function inventory, current call/push sources, feature-gap documentation, and latest GitHub Actions state.
- Current destination migration ledger reaches `20261227101157 / nexo_normalize_friend_request_accepted_push_route`; `20261227100000` hardening is applied. The registration provenance note is resolved as logical/deployment provenance, not byte equality.
- Destination `nexo-call-session` and `nexo-push-worker` are both ACTIVE version 2 with `verify_jwt=true`. The call boundary remains exactly Android → `nexo-call-session` Supabase Edge Function → Cloudflare RealtimeKit REST API; no separate Cloudflare Worker source is present.
- Full destination `supabase/tests/security_invariants.sql` previously passed with no assertion rows/errors. This remains database-level evidence only.
- Latest Android Actions run `52093441634` failed at the migration reconciliation inventory guard; all Android build/test stages after that guard were skipped. Therefore no current-main Android build or device runtime success is claimed.
- Current product gap findings: Auth/profile/privacy/friend/follow, feed/post/reaction/comment foundations, messaging core, calling boundary and push contracts are substantially implemented in source; runtime parity remains unverified. Major Facebook/Messenger gaps include richer Messenger edit/forward/unsend, group polls, location sharing, full post tagging/mentions/hashtags/check-ins, scheduled posts, persistent/server-generated media thumbnails, E2EE completion, unified search, and several Facebook surfaces such as Memories, Pages/business/creator identity, Events/Live/Marketplace parity.
- No feature was promoted from CODE ONLY/NEEDS LIVE DEVICE to runtime-verified based on source inspection.
## 27 December 2026 — Autonomous execution checkpoint

### Milestone 1 — Migration reconciliation / Android CI
- Root cause of run `52093441634`: the reconciliation guard treated an explicitly recorded version/name drift as an error even when `version_and_name_exact=no`. This conflicted with the repository's existing reconciliation model.
- Fixed `ci/migration_reconciliation_guard.py` to permit explicit non-exact mappings and updated `ci/test_migration_reconciliation_guard.py` with a positive drift case.
- Added the three already-applied hardening mappings to `docs/MIGRATION_RECONCILIATION.csv`, preserving the live `20261227094157` ↔ repo `20261227094200` provenance and all existing applied history.
- Added draft-only migration inventory rows for `20261227110000` and `20261227112000`.
- CI run `52096157198` / `#2315`: **PASS**. The reconciliation suite ran 13 tests and passed; static inventory reported 183 tracked SQL files and 183 CSV rows. Android JVM tests, instrumentation compilation, XML validation, APK build and publication also passed.

### Milestone 2 — SECURITY DEFINER classification/hardening
- Live read-only catalog enumerated **221** authenticated-executable public SECURITY DEFINER functions.
- Classification is recorded in `docs/SECURITY_DEFINER_RPC_CLASSIFICATION_20261227.md`: intentional client APIs are retained; 26 trigger/worker/internal routines are marked for ACL hardening; legacy `nexo_posts_get_feed(integer,integer)` remains the separate unsafe compatibility candidate.
- Drafted `supabase/migrations/20261227110000_nexo_revoke_internal_security_definer_client_execute.sql`. It is **CODE ONLY / NOT APPLIED**.
- Transaction-local validation of the exact 26-function revoke/retain contract passed and rolled back; legitimate client APIs `nexo_notifications_publish_system` and `nexo_push_deactivate_other_devices` remained executable in the validation transaction.
- Full `supabase/tests/security_invariants.sql` was rerun against the destination and returned `[]` with no assertion failures. This is database-level evidence; it does not substitute for isolated replay of the new migration.

### Milestone 3 — Phase 2 foundation draft
- Drafted additive `supabase/migrations/20261227112000_nexo_post_attachment_thumbnail_metadata.sql` with nullable thumbnail bucket/path/MIME/size/width/height fields and a consistency constraint. It does not create Storage objects, alter existing media paths, or change Storage/RLS policy.
- Added `ci/test_post_attachment_thumbnail_migration.py` and wired it into `.github/workflows/android-debug.yml`.
- CI `#2315` passed the thumbnail migration contract guard. A transaction-local SQL preflight also created the six columns and rolled them back successfully.
- This is a **PR-READY DRAFT / NOT APPLIED** foundation; persistent server-side thumbnail generation and authorized read/write RPC integration remain future work.

### Runtime boundary / blockers
- Two-physical-device calling + FCM acceptance remains **NEEDS LIVE DEVICE**. No device-runtime success is claimed.
- The automated live Supabase security integration and two-account social/messaging suites now **PASSED in CI #2315**; physical-device runtime behavior remains a separate evidence class.
- Full destination clean-room replay remains OPEN.
- The exact call boundary remains **Android → `nexo-call-session` Supabase Edge Function → Cloudflare RealtimeKit REST API**. No separate Cloudflare Worker source exists.
