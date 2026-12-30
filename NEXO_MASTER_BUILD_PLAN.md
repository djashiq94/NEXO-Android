# NEXO — Unified Project Documentation & Build Plan

> Consolidated from the repository's Markdown documentation on 30 December 2026. This is the single maintained project plan. Historical records are retained in the appendix sections below for traceability; where older notes conflict with the current decisions, the current decisions and precedence rules in this document win.

## Current project decisions

- Repository: `djashiq94/NEXO-Android`; all implementation and documentation commits stay on `main`.
- Android release artifact: build and publish **one universal APK** (no four-ABI APK matrix).
- Update backend: publish the APK and authoritative release manifest to the destination Supabase project; verify the public object, manifest, checksum and updater compatibility before calling a release complete.
- Retention: retain the **four most recent release versions** in Supabase. Retention is by release version, not four individual files. Do not delete unrelated media or user data.
- Migration: source Supabase project `ruerfdxpbywfyqtgzopi`; destination `jkulhszqwgfuyqnqhnes`. Do not copy obsolete APK/update artifacts from the source project.
- Preserve frozen architecture boundaries, forward-only database migrations, RLS/privacy constraints, and explicit distinction between source-reviewed, isolated-tested, live-integrated and physical-device-verified behavior.
- Never commit secrets, service-role keys, signing material, or user credentials.

## Build and delivery roadmap

### Phase 0 — Repository and release baseline
1. Read this document before implementation; treat the architecture boundaries and frozen decisions in the continuity material as mandatory.
2. Keep one canonical Android workflow on `main`; remove obsolete duplicate build/release workflows only after confirming no required checks or deployment behavior are lost.
3. Keep Gradle/Android toolchain versions pinned and use dependency/build caches; avoid unnecessary clean builds and duplicate compilation.
4. Establish a reproducible version-code/name source and fail early on missing signing configuration for signed release builds.

**Exit gate:** one workflow, deterministic version metadata, no secrets in source, and a green lightweight validation pass.

### Phase 1 — Universal APK build and Supabase publication
1. Build exactly one universal APK that packages all supported Android ABIs.
2. Run static/source contract tests, JVM unit tests, instrumentation compilation, manifest/XML validation, and release APK assembly.
3. Verify APK package ID, version code/name, signing certificate, file size, SHA-256 and APK existence before upload.
4. Request a signed Supabase Storage upload URL from the publisher, upload the local artifact, and invoke publish only after verifying the remote object.
5. Publish one canonical `apk_url` and one checksum/size in the release manifest. Do not emit a mixed universal-plus-ABI manifest or require an ABI map.
6. Retain the four newest release versions; remove only older release objects after the new release is verified and the current manifest points to it.
7. Smoke-test the manifest and public APK URL from a clean HTTP client, including cache behavior and updater parsing.

**Exit gate:** successful CI build, remote object exists and matches local SHA-256/size, manifest resolves to that object, retention leaves exactly the newest four releases, and updater selects/downloads/installs the APK.

### Phase 2 — Updater and device acceptance
1. Confirm installed app version is lower than published version and the app fetches the destination Supabase manifest.
2. Validate manifest schema, HTTP status, no-cache behavior, package ID, version comparison using 64-bit version codes, checksum and APK signature.
3. Test on a physical ARM64 device and at least one additional Android architecture where available; the same universal APK is distributed to all.
4. Test offline, stale-cache, malformed-manifest, missing-object, checksum mismatch, insufficient storage, download interruption and retry behavior.
5. Confirm successful install, app launch, login/session continuity and rollback-safe failure messaging.

**Exit gate:** real device update completes without “App check could not be completed” or generic “Something went wrong” errors.

### Phase 3 — Database migration and provenance
1. Reconcile tracked migrations, source schema provenance, destination migration ledger and live schema before any further production change.
2. Use forward-only migrations; never rewrite/delete already-applied migrations.
3. Replay candidate changes in a disposable PostgreSQL/Supabase environment before production.
4. Preserve RLS, grants, SECURITY DEFINER ownership/search_path, Storage policies, Auth triggers, indexes, constraints and sequence state.
5. Keep source/destination row-count and critical invariant comparisons as auditable evidence.
6. Migrate Auth users and non-APK Storage bytes only through an approved credentialed process; do not represent these as complete until independently verified.

**Exit gate:** complete migration ledger reconciliation, disposable replay, schema/data parity, Auth acceptance, Storage byte/object acceptance and live API checks.

### Phase 4 — Security and platform acceptance
1. Run SQL security invariants and policy-helper ACL tests.
2. Validate two-account privacy boundaries for profiles, posts, stories, messaging, groups, notifications and media.
3. Validate Edge Function authentication, authorization, rate limits, secret boundaries and failure cleanup.
4. Validate Realtime subscriptions, push delivery, scheduled workers and Storage object access.
5. Keep every acceptance result labeled with its evidence type and environment.

**Exit gate:** no unresolved P0 security issue; live Supabase/Auth/Storage/Realtime/Edge Function acceptance passes.

### Phase 5 — Product feature completion
Prioritize in this order:
1. P0 privacy, data correctness, crash and migration blockers.
2. P1 core social/feed/messenger/profile flows and their Android/backend contract parity.
3. P2 composer, reactions, comments, polls, location sharing, media, discovery and reliability.
4. P3 creator/business/events/live/marketplace and broader search only after core quality gates.
5. Physical-device accessibility, performance, battery/network behavior and regression coverage.

**Exit gate:** each feature has Android/backend contract tests and explicit live/device acceptance evidence before being marked complete.

### Phase 6 — Performance, operations and maintenance
1. Track CI stage duration and cache hit rate; optimize bottlenecks based on timings, not guesswork.
2. Keep build/test jobs path-aware only where doing so cannot skip release-critical checks.
3. Monitor Supabase query/log usage and Edge Function errors without disabling necessary audit/security logs.
4. Keep operational runbooks, migration evidence and the single master plan current.
5. Review release retention and storage usage after every publish.

## Definition of done for every change
- [ ] Scope and frozen boundaries checked.
- [ ] Root cause established before retrying failed jobs.
- [ ] Change is minimal and forward-compatible.
- [ ] Relevant automated tests pass.
- [ ] Live integration/device evidence is recorded where required.
- [ ] No secret or destructive data change is introduced.
- [ ] Documentation and roadmap status updated.
- [ ] Commit is on `main`; release claims are supported by verified artifacts.

## Evidence labels
- **SOURCE REVIEWED** — repository code/docs inspected; no runtime proof.
- **ISOLATED TESTED** — disposable/local fixture passed; production not implied.
- **LIVE INTEGRATION TESTED** — actual connected backend/platform request passed.
- **DEVICE VERIFIED** — physical Android device behavior passed.
- **BLOCKED / NOT VERIFIED** — missing credentials, environment or device evidence.

## Consolidation notes
The source documents below are retained as traceable historical/reference material in this file. Exact duplicate paragraphs are removed during consolidation. Older roadmaps, ABI decisions, migration targets, release retention rules and dated checkpoints are not silently treated as current; the current decisions at the top take precedence.

# Source: CONTINUITY.md

# Nexo — Continuity Log

> Single source of truth for AI coding sessions. Update this file at the end of every meaningful PR or session. Do not invent features or tables not confirmed in the repo.

## Current Snapshot
- **Last updated:** 2026-12-30 (autonomous Settings & Privacy continuation; current CI cancellation checkpoint)
- **Active branch / commit:** `main` / `03fb7905e45df73d758d83ba512722e7a5ce4339` (latest source checkpoint before this continuity update)
- **Current phase:** NEXO Profile P0 reliability/privacy hardening; Messenger P1 and global CI/security gates remain monitored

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
- [P0] **Two-device call/FCM acceptance (deferred by user)** — background incoming-call delivery, RealtimeKit join/media, termination/reconnect, stale-token cleanup and provider-failure recovery still require two real Android devices. **NEEDS LIVE DEVICE; user will perform later.**
- [P1] **Remaining SECURITY DEFINER RPC review** — the drafted 26-function internal ACL migration is not applied; isolated replay and post-change security-invariant validation remain required.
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
1. **Trusted server-side post-thumbnail generation/upload path (OPEN)** — repository audit found no existing image-processing runtime/dependency in Supabase Edge Functions. Select and validate a supported server-side decoder/resizer before implementing generation; never label client-generated derivatives as trusted. Keep private bucket, author/post path, strict input/output byte/dimension bounds, narrow metadata registration, cleanup and isolated Storage/RLS tests. No production objects or policies yet.
2. **Android thumbnail consumption (SOURCE IMPLEMENTED / CI PENDING)** — `NexoPostAttachment` carries transient thumbnail fields; `PostsRepository.loadPostAttachments` calls the visibility-gated projection, signs only returned/validated thumbnail paths, and preserves original media when the RPC or derivative signing is unavailable. JVM tests cover mapping, invalid/missing metadata and original fallback. The read RPC migration remains unapplied, so current production behavior falls back to originals.
3. **SECURITY DEFINER ACL isolated validation** — validate `20261227110000_nexo_revoke_internal_security_definer_client_execute.sql` in a disposable PostgreSQL/Supabase environment, verify trigger/worker paths and service-role execution, and rerun `supabase/tests/security_invariants.sql`. Do not apply to production until this passes.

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


## 27 December 2026 — Phase 2 post-thumbnail foundation checkpoint
- Strengthened draft migration `20261227112000_nexo_post_attachment_thumbnail_metadata.sql`: metadata must be all-null or complete; populated rows must use private `nexo-post-media`, an author/post-scoped `thumb_*` path, JPEG/PNG/WebP, 1–5 MiB, and dimensions from 1–4096. Added a partial unique index on thumbnail object path.
- Added draft migration `20261227113000_nexo_post_attachment_thumbnail_read_rpc.sql`. `nexo_posts_get_attachment_thumbnails(uuid)` is SECURITY DEFINER with an empty search path, returns only populated metadata, and gates every result through `nexo_posts_can_view_post`. EXECUTE is revoked from PUBLIC/anon and granted to authenticated.
- Extended `ci/test_post_attachment_thumbnail_migration.py` to assert the schema constraints, no Storage policy/bucket/object mutation, and the read RPC visibility/ACL contract.
- Added `20261227113000` to `docs/MIGRATION_RECONCILIATION.csv` and documented the foundation in `docs/FEATURE_SCHEMA_GAPS.md`.
- Transaction-local Supabase SQL preflight successfully created the six columns, consistency constraint, partial unique index, read RPC and ACL, then rolled back. The returned ACL assertion was `authenticated_execute=true, anon_execute=false`. **VERIFIED BY TRANSACTIONAL SQL PREFLIGHT**, not production deployment or two-account Storage proof.
- No live migration was applied and no Storage bucket, policy, object, or existing media path was changed.
- Two-device call/FCM acceptance remains deferred until the user performs the physical-device checks. The exact boundary remains Android → `nexo-call-session` → Cloudflare RealtimeKit REST API.

### CI checkpoint for thumbnail metadata foundation
- GitHub Actions run `52105374931` / `#2323` on commit `e4af7e760883128d92e20f0adfebf420b5ad81fa`: migration filename/reconciliation guards, normalized SQL comparison, thumbnail contract guard, database security-invariant structure, push migration contract, dialog guard, live Supabase security integration, live two-account integration, Android JVM unit tests and instrumentation compilation all completed successfully. The job was later **CANCELLED during APK build**; APK publication was skipped. Do not count this run as a full build/release pass. A fresh run is required for complete CI verification.


### 27 December 2026 — Android post-thumbnail consumption checkpoint
- Updated `PostsRepository.kt` to retain the existing original-media signed URL flow, then request `nexo_posts_get_attachment_thumbnails` and sign only validated derivative metadata returned by that visibility-gated RPC. Derivative signing uses a shorter 15-minute URL; original media retains its existing 60-minute URL.
- Thumbnail RPC/signing failures fall back to originals without breaking feed media; coroutine cancellation propagates. Added `NexoPostAttachmentThumbnailTest.kt` for valid mapping, missing/invalid metadata, wrong bucket, attachment mismatch, size/dimension bounds and original fallback.
- CI run `52108255736` / `#2331` was triggered for the latest source/test commits. At this checkpoint it had passed migration inventory/reconciliation, normalized SQL comparison, thumbnail migration contract, security-invariant structure, push contract and shared-dialog guards; Android SDK setup was still progressing. Do not claim the JVM/build stages passed until the run completes.
- The repo has no existing Supabase Edge Function image-processing dependency/runtime. A client-side bitmap derivative would not satisfy the trusted-server requirement, so generation was not misrepresented or implemented. No thumbnail objects were uploaded; both thumbnail migrations remain unapplied and the original-media fallback is active.
- No production database, Storage bucket, policy, or object was changed. Two-device call/FCM acceptance remains `NEEDS LIVE DEVICE` as deferred by the user.


### 27 December 2026 — Trusted post-thumbnail processor source checkpoint
- Added `supabase/functions/_shared/nexo_post_thumbnail_rules.ts` and Deno tests for UUID/path construction, supported image MIME types, 5 MiB source/output caps, 8192 source-edge limit, 16-megapixel source budget and 480-pixel output edge.
- Added draft Edge Function `nexo-post-thumbnail` using Supabase-documented WASM ImageMagick (`@imagemagick/magick-wasm@0.0.47`). It authenticates with JWT, checks active session/account, restricts processing to the caller's own image attachment on an active post, uploads a private JPEG derivative, registers it through a service-role-only RPC and removes the uploaded object if registration fails. Deployment must use `verify_jwt=true`.
- Added draft migration `20261227114000_nexo_register_post_attachment_thumbnail.sql`; service-role EXECUTE is granted explicitly and PUBLIC/anon/authenticated are revoked. Added it to `docs/MIGRATION_RECONCILIATION.csv`; it remains unapplied.
- Updated `nexo-message-expiry-worker` source so deleted-post cleanup removes registered thumbnail paths before deleting attachment rows. Do not deploy this worker update until the thumbnail metadata migrations are applied; its query references the new columns.
- Transaction-local Supabase SQL preflight combined the exact 112000/113000/114000 migration sources, verified all six metadata columns and read RPC existed, and confirmed ACLs (service_role=true, authenticated=false, anon=false, PUBLIC=false), then rolled back. No lasting production DDL was made. This is not isolated replay or Edge Function runtime evidence.
- GitHub Actions run `52108685007` / `#2347` includes the new Python contract guard and Deno rules test. It passed migration inventory/reconciliation, normalized SQL, existing/new thumbnail contract guards, security-invariant structure, push contract and dialog checks, then was **CANCELLED during Gradle setup**. The rerun was also cancelled before Deno/JVM stages. No Android JVM/Deno/build result is claimed from this run.
- Supabase documentation confirms Edge Functions support WASM image processing via `magick-wasm`, while native `sharp` is unsupported and large inputs over 5 MiB may exceed resource limits. The connected organization is on the Free plan, so paid Storage image transformations are not assumed. Sources: Supabase Image Manipulation guide and Storage Image Transformations guide.
- **No deployment:** Edge Function, migrations and worker changes are source-only. No production thumbnail objects, Storage policies, or schema changes were made. Android thumbnail reads continue to fall back to original signed media until migrations are deployed. The processor intentionally skips original files over 5 MiB. Two-device call/FCM acceptance remains `NEEDS LIVE DEVICE`.


### Live ledger recheck — thumbnail deployment gate
- Read-only Supabase migration listing confirms the destination ledger still ends at `20261227101157 / nexo_normalize_friend_request_accepted_push_route`. None of the three thumbnail migrations (`20261227112000`, `20261227113000`, `20261227114000`) is applied.
- All thumbnail SQL and Edge Function work remains source-only. The earlier SQL preflight was transaction-scoped and explicitly rolled back; it did not change the ledger or leave schema objects behind.


### CI result — trusted thumbnail source guards
- GitHub Actions run `52108685007` / `#2347` passed the new Python trusted-processor contract guard, all existing source guards, and the new Deno post-thumbnail processing-bounds tests. The run was later **CANCELLED during the registration client-IP trust test**, before integration safety, Android JVM, instrumentation, XML, APK build or publication. This is partial test evidence only.


### 27 December 2026 — Thumbnail Storage authorization dependency closed in draft
- Read-only inspection confirmed the existing Storage SELECT policy delegates to `private.nexo_posts_can_view_media(name)`, whose current body matched only original `storage_path`. Thumbnail signed URLs would not have passed Storage SELECT authorization from the client.
- Added draft migration `20261227115000_nexo_posts_thumbnail_storage_visibility.sql`. It replaces only the existing private helper body to match original or thumbnail path and retains `public.nexo_posts_can_view_post(a.post_id)`; the existing Storage policy, helper ACL and schema grants remain untouched.
- Replayed all four draft thumbnail migrations in order inside a transaction and rolled back. Assertions passed: service_role registration EXECUTE=true; authenticated/anon registration EXECUTE=false; authenticated EXECUTE and private-schema USAGE for the RLS helper remain true; helper contains thumbnail path match; read RPC exists. No live changes persisted.
- Added the fourth migration to the reconciliation CSV and extended the CI source guard. The migration set remains unapplied pending disposable replay, Edge Function WASM runtime validation and Storage/two-account authorization tests.


### Thumbnail processor resource-bound hardening
- Reduced source decoded pixel budget to 8 MP (per-edge maximum 8192, compressed source maximum 5 MiB).
- Before downloading an original, the Edge Function now uses Supabase Storage `info(path)` to inspect authoritative object size and rejects mismatches/oversize inputs. Existing thumbnail existence checks also use `info` instead of downloading the object.
- Added source guards for the metadata-size preflight and 8 MP budget. Supabase JavaScript Storage docs confirm `info(path)` returns object size metadata. This change is source-only and still awaits `deno check` / Edge Runtime execution.


### CI #2375 result and Compose scope correction
- On commit `b500356779b96a33e505bd8652443a4b565e1f5d`, all migration/source guards passed; `deno check supabase/functions/nexo-post-thumbnail/index.ts` passed; Edge Function security, push payload, thumbnail bounds, registration IP trust and destructive-test safety suites passed; live Supabase security and two-account social/messaging integration steps passed.
- Android JVM step failed before completing because Kotlin compilation found a DSL scope violation at `LiveFeedScreen.kt:1664`: `RowScope.AnimatedVisibility` was being resolved from a nested `Box` without an explicit receiver. Updated that call to `this@Row.AnimatedVisibility` in commit `be92f65a4b7ed66e101189ba14d42b6ef4c6bcca`. A new run is required to verify the compile fix and thumbnail JVM tests.


### 27 December 2026 — Continued thumbnail runtime gate
- Re-read the current continuity/repository state before continuing. All four thumbnail migrations remain draft/unapplied; no production Storage policy, object, or schema change was made.
- The latest workflow run is #2382 / 52111339507 on commit fbaa730faec3230178c92bba29294e49c79f3766; at checkpoint time it was still in Gradle setup, so no new Android build result is claimed yet.
- The trusted thumbnail processor remains source-only. Its existing contract includes JWT authentication, active-session validation, author/post ownership, authoritative Storage size preflight, 5 MiB/8 MP input bounds, private JPEG output, service-role-only metadata registration and cleanup on registration failure.
- Next gate is runtime validation of the WASM processor and disposable replay of all four migrations before any production deployment. If either cannot be safely executed with available infrastructure, keep the migrations unapplied and continue with source/test hardening rather than weakening the trust boundary.


### 27 December 2026 — Thumbnail foundation / CI recovery checkpoint

- Re-read the current repository continuity/readme and audited the latest mainline state.
- Latest Android run #2390 / 52111578531 reached the Android Kotlin compiler and failed on syntax errors caused by two stray closing braces in LiveFeedScreen.kt and StoriesComponents.kt. The failure was unrelated to the thumbnail contract guards.
- Removed exactly one stray closing brace from each affected Compose block in forward source commits 34acc086718c62c6cf40abb4425ca76fa278b326 and f00b2dbcdee0e12e4105e4b3652dc82cd04b179c.
- New Android validation run #2392 / 52112124381 is currently IN PROGRESS. Migration reconciliation, thumbnail migration contract, trusted thumbnail processor contract, security structure, push contracts, live Supabase security integration and live two-account social/messaging gates have passed so far; Android JVM tests are currently running. No APK build/publication success is claimed yet.
- Performed an exact transaction-local replay of the four draft thumbnail migrations against the destination database. The replay passed the schema/ACL/helper assertions and was rolled back. Verified afterward that the thumbnail column, read RPC and all four thumbnail migration versions are absent from the live destination; no production schema or migration ledger change occurred.
- Transaction-local replay results: metadata constraint present, unique thumbnail-path index present, read RPC anon execute=false / authenticated execute=true, registration RPC authenticated execute=false / service_role execute=true, and private media helper includes thumbnail path authorization.
- nexo-post-thumbnail is still source-only and not deployed. Destination Edge Function inventory remains unchanged; actual image-processing runtime remains unverified until an isolated runtime smoke test is available.
- Physical two-device call/FCM acceptance remains NEEDS LIVE DEVICE as explicitly deferred by the user.


### 27 December 2026 — Thumbnail WASM runtime gate added

- Android validation run #2392 / 52112124381 completed successfully. All source/SQL guards, live Supabase security/two-account tests, Android JVM tests, instrumentation compilation, XML validation, APK build and APK publication completed successfully.
- Added `ci/test_nexo_post_thumbnail_runtime.ts`, a real Deno smoke test that initializes the pinned `@imagemagick/magick-wasm@0.0.47`, creates an in-memory image, resizes it, encodes JPEG output and decodes the result again.
- Added the smoke test to `.github/workflows/android-debug.yml` immediately after the thumbnail bounds tests. This closes the previous gap where `deno check` proved the import graph but not actual WASM initialization/execution.
- Updated `docs/FEATURE_SCHEMA_GAPS.md` to match the enforced 8-megapixel decoded-source budget.
- The new runtime gate must pass in CI before any thumbnail migrations or Edge Function deployment is considered. Production thumbnail migrations remain unapplied and the thumbnail Edge Function remains undeployed.


## 29 December 2026 — Nexo Messenger focused continuation checkpoint

### Repository / CI evidence
- Re-read `CONTINUITY.md`, `README.md`, current repository tree and the Messenger-specific Android/Supabase/Cloudflare sources before making changes.
- Latest completed Android validation run **#2515 / 52473796960** on commit `9320746abe1bb386f5a9288af990c7380de14c3a` **PASSED**. Migration filename/reconciliation guards, normalized SQL comparison, database-security structure, Edge Function security gates, push privacy/delivery contracts, Android JVM unit tests, instrumentation compilation, XML validation, APK build and APK publication all passed.
- Run #2515 published **NEXO Android 0.2.3+2515**, version code `2026125415`, APK SHA-256 `75b2f74fb6e3b16a3fd89e69c7428941ef773daa8e0d35a2e98c3a453896ba7f`, size 41,237,328 bytes.
- The newest mainline run **#2523 / 52475631738** for commit `89b229a5578fdc9cbebccef12d49150a3145bf61` is currently **QUEUED**; no test/build result from that run is claimed yet.

### Messenger status — verified vs code-only
- **1:1/group messaging, delivery/read receipts, message lifecycle, attachments, inbox/search/request controls, chat settings, translation and report flows:** implementation is present in tracked Android/Supabase source. Runtime acceptance remains **NEEDS LIVE DEVICE** unless explicitly backed by the completed CI/integration evidence above.
- **R2/Cloudflare Messenger media path:** source integration exists in `NexoCloudflareMediaClient.kt` and `workers/nexo-messenger-media/src/index.ts`; production R2 enablement/credentials remain deployment-bound and are not claimed as device-verified.
- **FCM push:** `nexo-push-worker` v2 is deployed with JWT verification and the repository contract/privacy tests pass; actual background Android delivery remains **NEEDS LIVE DEVICE**.
- **E2EE:** **NOT COMPLETE**. The repository contains architecture/schema groundwork and explicit plaintext-capable messaging; the current app does not invoke the E2EE key RPCs. No E2EE claim is permitted.
- **Group polls:** new forward-only foundation added in `supabase/migrations/20261229100000_nexo_messenger_polls_and_location.sql`; live destination ledger records it as `20261229074541 / nexo_messenger_polls_and_location`. Android repository methods are source-wired, but poll composer/message-card UI and live two-account voting acceptance are still open.
- **Location sharing:** the same migration adds expiring, membership-gated location messages and RPCs. Android UI/device permission/location capture is still open; no live location sharing claim is made.

### New P0/P1 findings
- **P0:** none newly discovered in this focused audit. The completed #2515 validation gate is green; the current #2523 run is queued after the latest Messenger source changes.
- **P1:** Messenger poll/location UI integration is incomplete after the backend foundation; implement it before calling the feature complete.
- **P1:** E2EE remains a separate protocol/library qualification and client-encryption track; do not convert plaintext messages or existing Storage objects in place.
- **P1:** Push/calling and complete two-account Messenger acceptance still require real devices/credentials; CI cannot substitute for physical background FCM or media-call verification.

### Forward-only Messenger migration applied
- Added `supabase/migrations/20261229100000_nexo_messenger_polls_and_location.sql`.
- Applied through the normal Supabase migration mechanism; destination recorded live version `20261229074541`.
- Added group-only poll creation/voting/closing RPCs, member-scoped poll RLS, expiring location-message storage/RPCs, and Realtime publication entries for poll tables.
- No existing migration, APK/update artifact, legacy CI file or production data migration was edited/deleted.


## 29 December 2026 — Messenger P1 execution checkpoint

- Latest completed Android validation evidence remains **run #2515 / 52473796960**: full validation and APK publication passed on commit `9320746abe1bb386f5a9288af990c7380de14c3a`.
- Run **#2526 / 52476044087** was cancelled after a newer commit superseded it; its completed pre-build gates were green and Android JVM tests were cancelled before execution. It is not treated as a failure.
- Current mainline validation **run #2528 / 52476403883** is **QUEUED** for commit `352b29666831bd813be5cc155dfdd64b5e2dae57`. No compile/APK result is claimed for this run yet.
- Applied live migration `nexo_messenger_polls_and_location` is recorded by Supabase as `20261229074541`. Function ACL verification passed: all five new Messenger RPCs have `anon_exec=false`, `authenticated_exec=true`, and `service_role_exec=true`. New poll/location tables have member-scoped SELECT policies and client table privileges remain revoked.
- Android source now contains poll creation/voting repository calls and an integrated group-poll composer/card, including single-answer and multi-answer selection. This is **CODE ONLY / CI PENDING / NEEDS LIVE DEVICE**.
- Location sharing backend is **CODE + LIVE DB FOUNDATION**; Android capture/UI is still not implemented. Do not mark location sharing complete.
- E2EE remains **PLAINTEXT-CAPABLE / NOT COMPLETE**; no E2EE client protocol implementation or claim was introduced.


## 29 December 2026 — Autonomous application-security audit / hardening pass

### Scope and hard constraints
- Re-read CONTINUITY.md and README.md before the audit.
- Audited the Android Kotlin app, supabase/migrations/, supabase/functions/, workers/, CI workflow contracts, Storage/RLS/Realtime catalog state and password/session handling.
- Preserved all frozen decisions: Supabase Auth only; applied migrations immutable; no old APK/update artifact deletion; no deletion of Appwrite/Codemagic/AppCircle/legacy CI files; no E2EE claim; runtime/device verification remains separate.
- The repository also advanced through concurrent session-persistence hardening commits while this audit was running. Final state was re-read from current main before this entry was written.

### Confirmed fixes shipped
- Added forward-only supabase/migrations/20261229140000_nexo_messaging_private_helper_repoint.sql; destination migration ledger records the applied change as 20261229110235 / nexo_messaging_private_helper_repoint. The migration repoints Messenger RLS/RPC authorization from the legacy public.nexo_messaging_can_view_message helper to the locked private helper without editing prior migrations.
- Hardened supabase/tests/security_invariants.sql with negative Messenger message/poll/location authorization checks using rollback-only fixtures, a no-legacy-public-helper policy/RPC assertion, and a custom-schema password-like-column invariant.
- Android auth deep-link handling now accepts only the exact NEXO callback scheme/host, requires ACTION_VIEW, rejects untrusted callbacks, and consumes handled callback data.
- Auth/password-recovery UI no longer surfaces raw backend exception messages. Password recovery now unregisters the device and clears the locally cached FCM token before completing logout.
- Messenger media upload now enforces the actual streamed byte count rather than trusting Content-Length; upload object-name length was tightened to remain inside the worker signing/deletion path contract; outbound media auth remains membership-gated.
- Added 10-second upstream timeouts to the Cloudflare call-session REST path, Firebase OAuth/FCM sends, and RealtimeKit webhook public-key fetch.
- Redacted backend exception details from call-session, push-worker, registration-check and RealtimeKit webhook logs; push-worker queue failure reasons now persist only stable error categories.
- Disabled automatic historical APK cleanup in nexo-app-update-publisher; existing update artifacts are never deleted by the publisher.
- Added the custom password-storage invariant to the database security suite.

### Database / API security results
- Current public/private SECURITY DEFINER functions have locked search_path; the only anon-executable SECURITY DEFINER exception is private.nexo_mfa_pre_request(), the PostgREST pre-request hook, which is not a public RPC surface and is required for request-time session/MFA enforcement.
- No public/storage/realtime RLS policy uses USING (true) or WITH CHECK (true) in the audited catalog.
- All public tables with direct anon/authenticated table privileges were confirmed RLS-enabled and policy-backed.
- Private Storage buckets retain ownership/membership-gated object policies; the public update bucket remains intentionally public for release distribution, with direct client upload/delete blocked.
- Realtime publications remain limited to explicitly published tables whose data access is constrained by table RLS/restrictive AAL2/session policies.
- The current generic Supabase linter still reports 200 authenticated SECURITY DEFINER warnings because NEXO intentionally exposes many authorization-checked RPCs; the audit did not find a new IDOR/oracle in the remaining exposed surface. The private pre-request hook is the sole anon-executable SECURITY DEFINER exception and is infrastructure-bound.
- Supabase Auth Leaked Password Protection remains disabled and should be enabled in the Auth dashboard as configuration hardening. This was not changed because it is a dashboard-level policy change with signup/password-update regression implications.

### Password / zero-visibility audit
- No password-like columns exist in NEXO public or private custom tables.
- No custom password hash/digest table or password field in custom user metadata was found in the audited source/schema.
- No Android SharedPreferences/session-storage writes store passwords; encrypted local auth storage contains Supabase session tokens only.
- No password or token values are written to FCM payloads, analytics/diagnostic records, or application logs. CallDiagnostics applies explicit password/token/JWT redaction.
- Supabase Auth remains the authentication source of truth; legacy Appwrite account code is present only as frozen, isolated legacy adapter code and has no current production call site in the audited source.
- Password reset/update, logout, device deregistration and FCM-token cleanup paths were reviewed. Full physical-device/session acceptance remains NEEDS LIVE DEVICE.

### Verification evidence
- supabase/tests/security_invariants.sql executed directly against the NEXO Supabase destination after the final tracked source changes: PASS — returned no rows/exceptions; transaction-local negative fixtures rolled back.
- Destination migration ledger confirms 20261229110235 / nexo_messaging_private_helper_repoint.
- Live security catalog checks: PASS for locked SECURITY DEFINER search paths, no public true RLS policies, policy-backed direct client table grants, and private Storage policy boundaries.
- GitHub Actions workflow run #2632 on the then-current mainline was repeatedly cancelled before completing because the repository concurrency group has cancel-in-progress enabled and concurrent commits landed on main. The cancellation occurred at CI orchestration / SDK setup, not from a reported source-test failure. This run is not counted as a full verification pass.
- The latest previously completed full validation evidence remains documented above (run #2515); it is not claimed as verification of this final hardening commit.
- No two-physical-device call/FCM or credential-dependent runtime acceptance was claimed.

### Final runtime status
- Auth, messaging, calling and push remain source/automated-test verified where documented, but real background FCM delivery, Cloudflare RealtimeKit media join/termination/reconnect, and physical-device session behavior remain NEEDS LIVE DEVICE.
- No destructive live database action was performed and no Storage APK/update artifact was deleted.

 
## 29 December 2026 — APK Storage retention policy

- User explicitly changed the prior APK-retention decision: retain the **latest two distinct APK release versions total** (the newly published current release plus the immediately previous release).
- Updated `ci/publish_appwrite_release.py`: after successful upload and public manifest read-back, cleanup now groups release objects by numeric version code, retains every ABI/object belonging to the two newest distinct version codes, and only selects older versioned APKs for deletion.
- The current uploaded file IDs are always protected. Unrecognized/malformed filenames and unrelated Storage objects are preserved fail-safe. Invalid retention counts are rejected.
- Updated `ci/test_publish_appwrite_release.py` with cases proving current + previous release retention, deletion selection for older versions including all ABI objects, and fail-closed handling of invalid retention configuration.
- Updated `docs/APPWRITE_STORAGE_PLAN.md` and `docs/APPWRITE_ANDROID_ADAPTER.md` to document the two-version policy.
- The Supabase `nexo-app-update-publisher` path remains non-deleting; this retention cleanup applies to the Appwrite publisher used by Codespaces/Codemagic. No live Storage objects were deleted or changed during this code update.
- Verification: retention algorithm scenario checks passed locally (current + previous retained; older-version ABI files selected; unrelated/malformed objects preserved; invalid count rejected). The complete committed Python publisher test suite has **not yet been executed** in this environment.
- No APK build or release publication was triggered. Next real publication will apply the new retention policy only after the new APK and public manifest are verified.
- Current mainline at this checkpoint: `fa01a4baecdd63764ef14211289eaf931705bb16`.


## 29 December 2026 — Four-ABI Android release and eight-APK retention policy

- Owner instruction: build exactly four APK variants for each NEXO release — `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`. The Android updater must choose the first compatible ABI in the device's `Build.SUPPORTED_ABIS` preference order.
- Storage target: retain exactly the four APKs from the newest release and the four APKs from the immediately previous release (eight APKs total). Legacy `armeabi`, `mips`, and `mips64` are not build targets.
- Updated `app/build.gradle.kts` with four ABI product flavors. All four flavors share the same package, signing configuration and release version code.
- Updated `AppUpdateRepository.kt` to select the first matching supported ABI, accept only the four supported ABI-specific release filenames (plus the old universal manifest during transition), and reject duplicate/unknown ABI entries or mixed universal + split manifests.
- Updated `.github/workflows/android-debug.yml` to build all four flavors, run the JVM/instrumentation compile gates on the arm64 flavor, upload all four artifacts through the Supabase publisher prepare/publish contract, and publish one manifest containing all four variants.
- Updated `supabase/functions/nexo-app-update-publisher/index.ts` source to require all four unique ABI variants, create four signed upload URLs, verify all four objects/metadata, and retain only the four files for each of the newest two release versions. It deletes only recognized NEXO APK filenames and leaves unrelated Storage objects untouched.
- Updated the optional Appwrite publisher and its regression tests to collect and verify all four ABI variants; updated Codespaces, Appcircle and Codemagic build scripts to assemble/package all four variants. Updated the release documentation.
- **Not yet verified:** no Gradle build, Kotlin compile, JVM test, Deno type-check, publisher test suite, Appwrite upload, or real-device update test has been run for these changes in this session. CI may validate the GitHub workflow after these commits.
- **No production action:** the Supabase Edge Function source has not been deployed; no APK was built, uploaded, or deleted in Supabase/Appwrite Storage. No live manifest or Storage object was changed.
- **Compatibility gate before first four-ABI publication:** the previously shipped updater source accepted only a single `universal` APK and rejects a multi-ABI manifest. Existing installed clients therefore cannot consume the new four-variant manifest until they receive an updater-capable bootstrap build. Do not deploy the new publisher or publish a four-ABI manifest until a transition path is chosen and tested. A one-time universal bootstrap release would temporarily conflict with the strict eight-APK total unless handled outside that retention set.


### Four-ABI implementation validation update

- Updated the APK publisher source-contract test to reflect the explicitly authorized eight-file policy (four ABIs across the newest two releases). GitHub Actions run `52512283643` checked out the earlier test expectation and failed that obsolete assertion before Android setup; the test was corrected.
- GitHub Actions run `52512452740` passed the migration, SQL-source, trusted-thumbnail, APK-publisher-contract, friend/group-push and shared-dialog gates. The run was then cancelled during Gradle setup before signing-key restore, Deno tests, Kotlin compilation, JVM tests, instrumentation compilation, or APK assembly. This is not a build pass or source failure.
- Release publication is now gated: automatic push builds cannot upload until `NEXO_ENABLE_ABI_APK_PUBLICATION=true`; manual publication additionally requires the workflow-dispatch `publish_release` input. This prevents the new multi-ABI workflow from calling the still-unmigrated deployed publisher.
- The deployed Supabase Edge Function has not been updated. No APK build, Storage upload/deletion, release-manifest write, or device update has occurred.
- Keep the compatibility gate open: the previously shipped updater only accepts a single universal APK. Obtain an explicit decision on a one-time universal bootstrap (temporary additional artifact) versus a manual one-time install before enabling four-ABI publication.

- Follow-up GitHub Actions run `52512616892` on the continuity checkpoint repeated all source/contract gates successfully, including the four-ABI publisher contract. GitHub cancelled the job during Gradle setup; no signing, Deno, Kotlin, JVM, instrumentation, APK assembly or Storage publication step ran. Treat Gradle/build verification as still pending.


## 29 December 2026 — NEXO News Feed development plan and baseline audit

- Added `docs/NEXO_NEWS_FEED_DEVELOPMENT_PLAN_AND_AUDIT_20261229.md` with P0–P4 roadmap and source/live-database audit.
- Read-only Android review confirmed `LiveFeedScreen` uses the cursor-based feed and exposes For You, Friends, Following, Latest and Favorites. `PostsRepository` validates and passes the fixed ranking snapshot cursor and exposes favorite/feedback/snooze/reset RPCs.
- Live Supabase review confirmed RLS enabled and no direct anon/authenticated table grants for posts, reactions, comments, attachments and feed preference tables; the current client boundary is RPC-only.
- Live `nexo_posts_get_feed_cursor` is SECURITY DEFINER with empty search_path and includes active-account, shared visibility, mutual-block, scope, hide/snooze and cursor checks.
- Confirmed P0 legacy privacy gap: live authenticated-callable `nexo_posts_get_feed(integer,integer)` is SECURITY DEFINER but lacks the shared post-visibility, mutual-block and active-account checks. Current Android Home does not call it; older clients/direct authenticated RPC callers still can.
- Confirmed migration provenance blocker: historical 3–5 December feed migrations are not individually matched in the current destination ledger; the feed objects/functions exist alongside the 26 December transfer/baseline sequence. Reconcile transfer SQL and final live definitions before any new feed migration.
- Live social dataset is tiny; no performance conclusion can be drawn from current row counts. Current physical-device/two-account acceptance remains pending.
- **No implementation started.** No schema, policy, RPC, data, Storage, or deployment changes were made. Next task is P0 migration-provenance reconciliation and isolated legacy-feed privacy validation before new News Feed schema/UI work.


## 29 December 2026 — News Feed P0 provenance and legacy privacy continuation

### P0.1 — Dec 3–5 feed provenance mapped to Dec 26 transfer snapshot
- Re-read `CONTINUITY.md`, `README.md`, the News Feed plan/audit, posts provenance, legacy-feed remediation, and the current security invariant SQL before continuing.
- Corrected the stale statement in `docs/POSTS_FOUNDATION_PROVENANCE.md`: the live destination ledger does contain `20261201120000 / posts_foundation` (28 stored statements; 8,618 total statement characters). `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` marks the version/name as `LIVE_MAPPED`.
- Inspected the actual destination-stored transfer SQL, not the tracked no-op placeholders. `20261226114737 / nexo_transfer_schema_tables` contains definitions for posts, reactions, comments, attachments, background styles and feed preference tables. `20261226115055 / nexo_transfer_functions_v2_1` contains current feed RPC definitions; normalized-whitespace catalog comparison located the live definitions for the shared visibility helper, cursor RPC, recommended/scoped base RPCs, and favorite/feedback/snooze/reset RPCs within that stored transfer statement.
- Mapped related constraints, indexes, triggers, RLS and policy stages to `20261226114841`, `20261226114844`, `20261226114913`, `20261226115113`, `20261226115125` and `20261226115128`. Post/reaction/comment/attachment/background-style data-transfer ledger stages are separately identified.
- Added `docs/NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md` with the source-to-object mapping and evidence boundaries.
- **Status:** core News Feed object-level transfer mapping is established. Original per-file Dec 3–5 migration lineage remains unresolved; those versions remain `PRE_TRANSFER_UNMAPPED` in the matrix. This is not authorization to replay historical migrations. P0.1 is **PARTIALLY VERIFIED**, not fully closed.

### P0.2 — Legacy offset-feed privacy candidate
- Re-read live `pg_get_functiondef` and ACLs for `nexo_posts_get_feed(integer,integer)`, `nexo_posts_get_feed_cursor`, and `nexo_posts_can_view_post`.
- Confirmed the live legacy RPC is still SECURITY DEFINER, authenticated-executable, empty search_path, anon-denied, and lacks both the shared visibility helper and active-viewer check. The cursor RPC requires an active viewer and applies shared visibility, reciprocal-block, hidden-post and snooze checks.
- Corrected the existing forward-only candidate `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql` to reject inactive viewers while preserving anonymous empty-result behavior, the two-integer signature, eleven-column return shape, STABLE/SECURITY DEFINER/empty-search-path context and intended authenticated-only EXECUTE.
- Added an inactive-viewer regression assertion to `ci/postgres/legacy_feed_privacy_assertions.sql`, and source guards in `ci/test_legacy_feed_privacy_migration.py` and `ci/test_legacy_feed_privacy_postgres_runner.py`.
- **Status:** candidate is **CODE ONLY / NOT APPLIED**. No production DDL, grants, rows or ledger entries were changed. This environment has no `psql`, PostgreSQL server, Supabase CLI, or dedicated non-production database; isolated execution is still pending.

### P0.3 — Repeatable cursor/privacy source contracts
- Added `ci/test_news_feed_cursor_contract.py` to guard the five existing scopes, active-viewer/shared visibility, mutual blocks, hidden/snoozed filtering, fixed ranking snapshot, keyset ordering, has-more semantics and Android cursor RPC wiring.
- Updated `.github/workflows/android-debug.yml` to execute the legacy migration source tests, isolated-runner safety/source guards and new cursor contract test before Android SDK/Gradle setup.
- **Status:** test source and CI wiring are **CODE ONLY** until a GitHub Actions run executes and reports the new step. The legacy runner's actual PostgreSQL suite has not run in this session.

### P1 — Existing feed quality review
- Rechecked the five-scope Home screen, repository cursor serialization, ranking snapshot handling, and the live cursor function's active-viewer, visibility, block, hide/snooze, keyset and has-more behavior.
- **Status:** **CODE ONLY**. No live pagination under changing content/preferences, reaction/comment optimistic rollback, media authorization, reconnect, query performance benchmark or two-account UI acceptance was executed. Two-account/physical-device checks remain **NEEDS LIVE DEVICE**.

### P2 gate
- Mentions/tagging, hashtags, feelings/activities, check-ins, post polls and scheduled posts remain gated. No new feature schema/UI was started because P0 isolated runtime validation and P1 acceptance are not green.

### Files changed
- Added `docs/NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md`.
- Updated `docs/POSTS_FOUNDATION_PROVENANCE.md`.
- Updated `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
- Updated `ci/postgres/legacy_feed_privacy_assertions.sql`.
- Updated `ci/test_legacy_feed_privacy_migration.py`.
- Updated `ci/test_legacy_feed_privacy_postgres_runner.py`.
- Added `ci/test_news_feed_cursor_contract.py`.
- Updated `.github/workflows/android-debug.yml`.
- No Android app runtime code, production schema, policies, RPCs, data, Storage, APK artifacts or deployed functions were changed.

### Evidence checkpoint
- Live destination migration ledger/catalog inspection: **VERIFIED BY READ-ONLY SQL** for listed identities, function definitions, RLS and direct grants.
- Transfer SQL object-level mapping: **VERIFIED BY READ-ONLY SQL**; exact original Dec 3–5 per-file migration lineage: **UNRESOLVED**.
- Legacy privacy correction and cursor contract tests: **CODE ONLY** pending current Actions output and isolated PostgreSQL execution.
- Two-account and physical-device News Feed acceptance: **NEEDS LIVE DEVICE**.
- Latest source commit at checkpoint: `f52a8351b4d5dd141697a3838cf34b0dc8d4fee5` (additional CI run may follow).


## 29 December 2026 — Messenger poll/location completion checkpoint

### P0.1 — CI #2529 failure and recovery
- Run #2529 / `52476476980` failed at `MessagingRepository.kt:1379:57`: poll option serialization passed a Kotlin `String` to a `JsonElement` API. Corrected the array construction to `JsonPrimitive(it)`; current mainline contains this fix.
- Run #2657 / `52510374635`: source/contract gates, Edge Function and push tests, Android JVM tests, instrumentation-test compilation, XML validation and APK assembly **PASSED**. APK publication failed at the Supabase upload URL/DNS step (`curl: Could not resolve host: jkulhszqwgfuyqnqhnes.supabase.cohttps`); no APK publication is claimed.
- Run #2696 / `52512937566`: source/contract gates and Android JVM unit tests **PASSED**; instrumentation compilation was **CANCELLED** by a newer push. Run #2700 was cancelled during JVM tests; run #2705 was cancelled at job setup. Cancellations are not test failures.
- The four-ABI publication path is intentionally gated pending the updater bootstrap/compatibility transition. Do not bypass that gate or publish a multi-ABI manifest to the currently deployed universal-only updater.

### P0.2 — Poll/location security invariants
- `supabase/tests/messenger_polls_location_integration_test.ts` covers positive group-member access and negative non-member read/vote, direct-chat poll creation, invalid option counts, blocked/removed members, expired location, and non-creator close.
- CI executed the Deno integration test but reported it **IGNORED** because dedicated non-production test-account credentials are not configured. Do not count that as a live integration pass.
- Executed `supabase/tests/messenger_polls_location_transactional.sql` with the broadcast migration in an explicit `BEGIN/ROLLBACK` transaction against the destination. It passed with no SQL exception. Re-ran the fixture after applying the migration; it again passed with no SQL exception.
- Post-rollback checks confirmed zero persisted fixture conversations/polls/locations. The migration's trigger/policy objects remained only after the deliberate apply; the transaction test itself left no test rows.

### P1.1 — Group poll realtime/close workflow
- `NexoMessengerPoll.kt` relies on the parent conversation's private broadcast refresh key rather than directly subscribing to `message_poll_votes` Postgres Changes. This preserves the decision to revoke direct client table privileges and avoids exposing raw vote rows.
- Added `20261229150000_nexo_messenger_poll_realtime_broadcast.sql`: triggers for vote insert/update/delete, poll close, and location insert/update/delete; private topic `conversation-poll:<conversation_id>`; sanitized payload contains only message ID and event kind; SELECT authorization requires active conversation membership and MFA.
- Applied through Supabase; destination ledger records `20261229114840 / nexo_messenger_poll_realtime_broadcast`. Updated `docs/MIGRATION_RECONCILIATION.csv` to record the live version/name drift.
- Live catalog verification: all three triggers and the private Realtime policy exist. The trigger helper has `anon EXECUTE=false` and `authenticated EXECUTE=false`.
- Transactional fixture assertions verified private/sanitized vote, poll-close, and location broadcasts; all test writes rolled back.

### P1.2 — Location sharing UI
- Android permission request (fine/coarse), provider fallback/current-location capture, bounded location acquisition, TTL selection (5m–24h), message card expiry state, and map-app `geo:` fallback are wired in `ChatScreen.kt` and `NexoMessengerLocation.kt`; manifest declares fine/coarse permissions.
- Repository send/read RPCs and server-side TTL/member/block checks exist. Transactional tests verified expired-location read denial.
- **CODE + TRANSACTIONAL DB TESTED / NEEDS LIVE DEVICE**: actual Android permission prompts, GPS/network provider behavior, and map handoff still need a physical device.

### P1.3/P1.4 source review
- Attachment forwarding is implemented by re-authorizing/downloading source attachments and re-uploading into the destination conversation. Both Cloudflare R2 and Supabase Storage upload paths clean up orphaned objects after upload/message-registration failure; cancellation cleanup is best effort/non-cancellable where required.
- Edit, reply, delete-for-me/delete-for-everyone, and message forwarding RPC/client paths remain present. Physical two-account acceptance is still outstanding.

### Current blockers / verification boundaries
- Dedicated non-production two-account Supabase credentials are missing, so CI integration tests remain ignored. No credentials were guessed or added.
- Real Android location permission/map behavior and two-device Messenger realtime/call/FCM acceptance remain **NEEDS LIVE DEVICE**.
- Latest full Android build evidence remains #2657 (APK assembly passed; publisher step failed). Latest later validation #2696 passed JVM tests but was cancelled before instrumentation compilation. No current-main complete APK build/publication is claimed.
- E2EE remains plaintext-capable and **NOT COMPLETE**.


## 29 December 2026 — NEXO Profile P0 implementation checkpoint

### Step 1 — Profile companion-row reliability

- Added forward-only migration `supabase/migrations/20261229160100_nexo_profile_companion_row_reliability.sql`.
- The migration installs an INSERT-only, idempotent `profiles` trigger that provisions missing `member_private` and `profile_privacy` companion rows for future profile inserts. The trigger function is SECURITY DEFINER with an empty search path and no client EXECUTE grant.
- Replaced `nexo_get_member_profile(uuid)` without changing its return signature. It now LEFT JOINs optional companion rows and uses conservative fallbacks when privacy is absent: profile visibility `friends`, DOB visibility `only_me`, friend-list visibility `friends`, and name/username discovery disabled. Profile details, DOB and friend/follow counts remain gated by the profile-lock helper and existing friendship/custom-audience rules.
- Android `ProfileRepository.loadPrivateInfo()` now returns an empty owner-scoped `NexoPrivateInfo` when the optional row is absent rather than throwing. `loadPrivacySettings()` similarly returns documented model defaults when its row is absent. Save paths explicitly fail if the expected row is missing instead of silently reporting success after a zero-row update.
- Added JVM test `app/src/test/java/com/nexo/community/NexoProfileCompanionRowsTest.kt` for empty private-info and privacy defaults.
- Added `ci/test_profile_companion_migration.py` and wired it into `.github/workflows/android-debug.yml`. Added profile-specific assertions to `supabase/tests/security_invariants.sql` and expanded `supabase/tests/social_messaging_integration_test.ts` for profile lock, blocks, directional follows, and friend-visible relationship counts.
- Updated `docs/MIGRATION_RECONCILIATION.csv` with the new source-only migration row.

**SQL runtime evidence:** executed the exact migration body inside a transaction against the NEXO destination, then called the replaced `nexo_get_member_profile(uuid)` using an existing active target missing its privacy companion and a non-friend viewer. The RPC returned one row and failed closed: no profile details, DOB, friend-list permission or relationship counts. The transaction was rolled back successfully.

**Post-rollback verification:** the destination still has exactly 2 active profiles missing `profile_privacy`, 2 active profiles missing `member_private`, 0 persisted companion-row triggers from the test migration, and 0 migration-ledger rows for `20261229160000`. No existing production rows were inserted, updated or deleted. The migration is **CODE ONLY / NOT APPLIED**.

### Step 2 — Complete the About section

- `ProfileScreen.kt` now loads the signed-in owner's private profile details independently of the public profile shell and displays DOB, gender, education and workplace only in the owner's own About section. Missing optional private data no longer blocks the profile shell.
- `OtherUserProfileScreen.kt` now distinguishes details hidden by privacy settings from a member who has not added any additional profile information.
- Other-member private fields remain absent from the payload until the field-level privacy migration in P1 is implemented and verified.

### Verification status at this checkpoint

- Destination transaction-scoped missing-privacy RPC test: **PASS**, rolled back; no persistent schema/data change.
- JVM fallback tests: **CODE ONLY / CI PENDING**.
- Migration Python contract test and security-invariant source checks: **CODE ONLY / CI PENDING**.
- Two-account block/profile-lock/follow integration extension: **CODE ONLY / NEEDS DEDICATED NON-PRODUCTION CREDENTIALS**.
- Companion-trigger INSERT execution: **NEEDS ISOLATED INSERT FIXTURE**; no production profile insert was attempted.
- Physical Android profile/privacy UI acceptance: **NEEDS LIVE DEVICE**.
- GitHub Actions run `52515248479` was **PENDING** at checkpoint time; earlier runs were cancelled by subsequent main-branch pushes, not reported as test failures. No build or JVM pass is claimed.

### Next profile queue items

1. Finish P0 verification from the current mainline CI result; then add a safe owner-only "View as others" preview backed by backend audience evaluation.
2. Add explicit field-level privacy controls for workplace and education before exposing those values in other-member payloads.
3. Continue the remaining P1 profile presentation work only after P0 security/verification gates are green.


## 29 December 2026 — News Feed P0/P1 follow-through (continued)

### Additional P1 backend finding and forward-only correction
- The live definitions of `public.nexo_posts_add_comment(uuid,text)` and `public.nexo_posts_toggle_reaction(uuid,text)` were compared directly with tracked `20261203165034_nexo_repost_interaction_authorization.sql`. The tracked migration delegates to `nexo_posts_can_view_post`, but the live functions still use the older direct audience predicates and omit active-viewer checks. The Dec 26 `functions_v2_1` snapshot contains the older live bodies. This is a specific migration-provenance mismatch, not a hypothetical concern.
- Confirmed the internal comments reader, threaded comment cursor, comment-reaction mutation, comment update/delete and background-style read paths inspected do use the shared post-visibility helper. The two mutation gaps above are the immediate correction scope.
- Added forward-only candidate `supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql`. It preserves the existing `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` signatures and return shapes, SECURITY DEFINER/empty-search-path execution context, authenticated grant and existing service-role grant; both now require an active viewer and call `nexo_posts_can_view_post`.
- Added `ci/test_post_interaction_visibility_migration.py`, expanded the loopback fixture and assertions for successful comment/reaction toggle semantics plus profile-lock, mutual-block, hidden shared-source and inactive-viewer denials, and extended `ci/test_legacy_feed_privacy_postgres.py` to apply both feed privacy candidates before the synthetic assertions.
- Added the pending migration to `docs/MIGRATION_RECONCILIATION.csv` and `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` as source-only / not applied. The live migration ledger was not changed.

### P1 Android cursor-snapshot mapping
- Extracted `NexoFeedCursorRow.toNextCursor(scope)` in `PostsRepository.kt` and use it from `loadFeedCursor`. This makes preservation of `next_cursor_ranked_at` explicit for the recommended-feed next page and excludes ranking fields for chronological scopes.
- Added JVM cases in `NexoFeedCursorTest.kt` for recommended snapshot preservation, chronological mapping and missing cursor identity.
- Existing Home reaction/comment UI uses optimistic updates with failure/cancellation rollback; existing pure-state tests cover reaction transitions, stale rollback protection and comment-count rollback. This was source-reviewed, not run in this session.

### Updated files in this continuation
- Added `supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql`.
- Added `ci/test_post_interaction_visibility_migration.py` and `ci/test_news_feed_cursor_contract.py`.
- Updated `ci/postgres/legacy_feed_privacy_assertions.sql`, `ci/test_legacy_feed_privacy_postgres.py`, `ci/test_legacy_feed_privacy_postgres_runner.py`, `ci/test_legacy_feed_privacy_migration.py`.
- Updated `app/src/main/java/com/nexo/community/PostsRepository.kt` and `app/src/test/java/com/nexo/community/NexoFeedCursorTest.kt`.
- Updated `.github/workflows/android-debug.yml` to run the source/contract guards before Android SDK setup.
- Updated `docs/NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md`, `docs/MIGRATION_RECONCILIATION.csv`, and `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv`.

### Verification boundary at this checkpoint
- Read-only live catalog/ledger/ACL checks: **VERIFIED BY READ-ONLY SQL**.
- Migration source, fixture and Python guards: **CODE ONLY**. No GitHub Actions run was returned for the connector-authored commits; the prior Android run `52513925170` was cancelled by subsequent pushes before the Android JVM step completed.
- Isolated native PostgreSQL fixture: **NOT RUN**. This runtime has no `psql`, PostgreSQL server or Supabase CLI, and no dedicated non-production database credentials/branch were available. No production transaction was used as a substitute.
- Android JVM cursor tests and Android compilation: **CODE ONLY / NOT RUN**.
- Two-account and physical-device News Feed checks: **NEEDS LIVE DEVICE**.
- Both `nexo_posts_get_feed(integer,integer)` and the two post-interaction mutations remain unchanged in production; the two candidate migrations are not applied.
- P2+ post-composition work remains gated. No mentions, hashtags, feelings, check-ins, post polls or scheduled-post schema/UI was started.
- Current repository head observed before this continuity update: `4868eeb8832b1d9c0b841a73f9f91c3a558bbcb8`. This includes other concurrent mainline changes; this checkpoint only claims the files and commits listed above.


## 29 December 2026 — Messenger execution follow-up

### P0.1 — Run #2529 recovery
- Run #2529 / `52476476980` failed Android Kotlin compilation at `MessagingRepository.kt:1379:57`: poll option serialization passed a `String` to a `JsonElement` API.
- The mainline fix serializes each option as `JsonPrimitive(it)`. Run #2657 / `52510374635` then passed the Android JVM unit tests, instrumentation-test compilation, XML validation and four-ABI APK assembly. Its final APK publication step failed because the returned upload URL resolved to the malformed host `jkulhszqwgfuyqnqhnes.supabase.cohttps`; no APK publication is claimed.
- Run #2696 / `52512937566` passed source/contract gates and JVM unit tests but was cancelled before instrumentation compilation. Later runs #2763 and #2778 were cancelled by newer mainline pushes; cancellations are not test failures.
- Four-ABI publication remains gated until the updater compatibility transition is approved. Do not bypass the gate.

### P0.2 — Poll/location authorization tests
- `supabase/tests/messenger_polls_location_integration_test.ts` contains positive group-member and negative non-member poll read/vote, direct-chat creation, invalid option count, blocked/removed member, expired-location and non-creator-close checks. CI reports the live Deno integration test as **IGNORED** because dedicated non-production test credentials are not configured.
- The transactional SQL fixture was previously executed inside explicit `BEGIN/ROLLBACK` transactions and passed without SQL exceptions; post-rollback checks found no fixture rows persisted.
- Follow-up regression coverage was added to `supabase/tests/messenger_polls_location_transactional.sql`: a current member must read the expected coordinates; after membership removal the same unexpired location must return zero rows; after membership restoration, TTL expiry must still return zero rows.
- **Verification boundary:** the new location non-member assertions are **CODE ONLY / NOT RE-RUN**. The connected Supabase account exposes only the NEXO project, not a dedicated isolated project. No production SQL was executed as a substitute.

### P1.1 / P1.2 — Polls and location
- Group poll cards refresh from the conversation's private, sanitized Realtime broadcast; creator/admin close controls and expiry labels are implemented. The private broadcast payload contains message/event identifiers only, not vote identity or location coordinates.
- Location UI includes fine/coarse permission handling, bounded current-location acquisition, 5-minute to 24-hour TTL choices, expiry state and `geo:` map handoff. Repository RPCs and server-side member/block/expiry checks are wired.
- **CODE + PRIOR TRANSACTIONAL DB TESTED / NEEDS LIVE DEVICE:** actual Android permission prompts, GPS/network provider behavior, map handoff and two-device realtime acceptance remain unverified.

### P1.3 / P1.4 — Remaining Messenger source work
- Attachment forwarding, destination re-upload, orphan cleanup on failed message registration, and existing edit/reply/delete/forward paths are present in source.
- Physical two-account acceptance remains **NEEDS LIVE DEVICE**; no E2EE completion claim is made.

### Files changed in this follow-up
- Updated `supabase/tests/messenger_polls_location_transactional.sql` to assert active-member coordinate access, immediate non-member denial, and independent TTL expiry denial.
- Updated `CONTINUITY.md` with the CI evidence, test boundary and remaining live-device requirements.
- No production schema/data, Storage APK artifacts, legacy CI/release files or deployment settings were changed.


## 29 December 2026 — News Feed security invariant and two-account test extension

- Added News Feed security checks to `supabase/tests/security_invariants.sql` (still one transaction/DO block/ROLLBACK): all nine feed/post tables must retain RLS and have no direct anon/authenticated SELECT/INSERT/UPDATE/DELETE grants; the cursor RPC must retain its SECURITY DEFINER/empty-search-path/authenticated-only contract and active-viewer, visibility, mutual-block, hidden/snoozed, ranking-snapshot and has-more checks; the legacy offset RPC and post comment/reaction mutations must use active-viewer and shared visibility checks; the shared helper must retain mutual-block, profile-lock and recursive shared-source checks.
- These new SQL invariants are deliberately forward-looking and will fail on the current live definitions until the two source-only candidates are applied. The file was not run against production.
- Updated `ci/test_security_invariants_structure.py` to require the News Feed invariant block. The existing Android workflow already runs this structure guard.
- Extended `supabase/tests/social_messaging_integration_test.ts` with two-account checks that profile-lock and block boundaries deny both comment creation and post reactions, in addition to the existing legacy-feed and cursor pagination assertions. Updated `ci/test_legacy_feed_privacy_migration.py` to require these cases.
- **Verification:** these are test-source additions only. No GitHub Actions run/status was returned for the latest connector-authored mainline commits; no Deno two-account credentials were available. Mark **CODE ONLY**; live two-account/device acceptance remains **NEEDS LIVE DEVICE**.
- The live legacy feed and post interaction RPCs remain unmodified. The forward-only migrations `20261221100000_nexo_legacy_feed_privacy_hardening.sql` and `20261229120000_nexo_post_interaction_visibility_hardening.sql` remain unapplied.
- P0 provenance remains partially mapped: Dec 26 stored transfer SQL maps the active feed objects, but the original Dec 3–5 per-file applied-history lineage remains unresolved; the Dec 3 interaction-hardening source is specifically missing from the current live add-comment/reaction definitions.
- P2+ post-composition work remains gated.
- Latest repository head observed before this continuity update: `c8ce6375f64651ae527a3bb16c6a3b4ef2ec3a43`.


### CI cancellation clarification — News Feed source gates
- GitHub Actions build **#2796 / run 52516399487** was associated with continuity commit `68921d7a643690fcecdaa4b0b9c104757adfbf8f`.
- The job ended **cancelled** with `steps=null`; checkout and no test/build step ran. This is neither a pass nor a source/test failure. The cancellation occurred while additional mainline commits were arriving.
- Therefore the new News Feed source guards, Android JVM tests, Android compilation and native PostgreSQL fixture remain **CODE ONLY / NOT RUN**.
- Latest mainline head observed at this follow-up: `948669f1ed87f43dc5715ffafea8fb6bc32394c9`.


### Read-only live News Feed invariant result
- Executed the updated `supabase/tests/security_invariants.sql` against Supabase project `jkulhszqwgfuyqnqhnes`. It failed at line 252 with the exact assertion: `Legacy News Feed RPC does not enforce active viewer and shared post visibility`.
- The preceding assertions in the same read-only transaction completed without raising, including all nine feed-table RLS/no-direct-client-grant checks and the cursor RPC SECURITY DEFINER/empty-search-path/authenticated-only, active-viewer, shared-visibility, mutual-block, hidden/snoozed, ranking-snapshot and has-more checks.
- Execution stopped at the legacy-feed invariant, so the later post-interaction mutation assertions were not reached. Separate read-only catalog inspection already showed that live `nexo_posts_add_comment` and `nexo_posts_toggle_reaction` still lack the shared helper and active-viewer checks.
- This test contains catalog reads only; no production DDL, DML, ACL, data, Storage or migration-ledger change was performed. The failure is **VERIFIED BY TEST** evidence of the P0 legacy RPC defect, not a pass.
- The source-only correction and loopback integration fixture remain unapplied/unexecuted. Do not apply either candidate to production before the isolated PostgreSQL suite passes and migration provenance/compatibility is reconciled.


### P1 cursor query, index and feed-state review
- Rechecked the live cursor RPC's fixed `ranking_as_of` snapshot, stable favorite/feedback/relevance tuple and timestamp/post-ID tie breakers, chronological keyset cursor, `p_limit + 1` has-more logic, shared visibility, reciprocal blocks, hidden-post and snooze filters.
- Read-only index inventory confirmed the active-feed cursor index on `posts(created_at DESC,id DESC)`, reaction post index, active comment/root/reply cursor indexes, viewer-leading feed preference primary keys, both friendship directions, and reverse `user_blocks(blocked_id)` index.
- Android Home's source uses request tokens to discard stale refresh/scope responses, de-duplicates appended pages, prevents concurrent load-more requests, restores scroll by loading cursor pages, and exposes manual Refresh plus inline error feedback. No automatic connectivity-reconnect observer was found in this screen.
- Read-only live row counts: 1 post, 2 reactions, 3 comments, 0 post attachments, 0 favorites, 0 hidden/feedback preferences, 0 snoozes. The dataset is too small for a meaningful ranking/query-plan benchmark; no performance claim is made.
- Source/catalog review only. No Android JVM, device, reconnect, media or two-account runtime test ran.


### Migration reconciliation cross-document correction
- Updated `docs/MIGRATION_RECONCILIATION.csv` to align its 1 December posts-foundation row with the live destination ledger: `20261201120000 / posts_foundation`, 28 stored statements, 8,618 statement characters, version/name match = `yes`. The older 10 December “no live ledger row” text is superseded; byte-for-byte source equivalence is not claimed.
- `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` continues to mark that foundation `LIVE_MAPPED`, and classifies the new post-interaction candidate `SOURCE_ONLY_NOT_APPLIED`. The Dec 3–5 feed migration entries remain unresolved individually.


### CI cancellation follow-up
- Android workflow **#2812 / run 52517044116**, associated with commit `8c5253603c3b0c117fa2a2368c21daf29e416364`, also completed **cancelled** with no jobs returned (`steps=null`). Subsequent mainline pushes arrived while it was queued.
- No News Feed source guard, JVM test, Gradle compile or APK build step has produced output in this run. Treat all new source/JVM tests as **CODE ONLY / NOT RUN**.
- Latest mainline head observed at this checkpoint: `1e4bf76dfd80c5f85c4dc921da5081b9ce410876`.


## 29 December 2026 — Settings & Privacy P0 content-audience implementation

### Audit baseline
- Read README.md, CONTINUITY.md, and supabase/tests/security_invariants.sql before changing this workstream.
- Added docs/CONTENT_AUDIENCE_PRIVACY_AUDIT_20261229.md with the live catalog/RPC and Android source map.
- Live catalog: posts and stories have RLS enabled; authenticated direct SELECT is false for posts, stories and post_attachments. These are RPC-mediated surfaces, so SECURITY DEFINER read/mutation RPCs must all share the same visibility predicate.
- Reels are not a separate table: they are video post_attachments on posts, returned by nexo_posts_get_member_reels. Reels must inherit Post visibility.
- Existing friend_list_custom_audience is specifically for friend-list disclosure. It is not repurposed for Post/Story audiences.
- Existing shared helpers were already strong foundations: nexo_posts_can_view_post checked active author, profile lock, reciprocal blocks, friends/followers and shared-source recursion; nexo_stories_can_view checked active owner/viewer, expiry/deletion, profile lock, reciprocal blocks, friends/followers and original-post visibility.
- Confirmed gaps: no Post/Story custom allowlist; Stories lacked only_me; legacy offset feed and comment/reaction mutations have their own forward-only prerequisites below.

### Forward-only source changes
- New migration supabase/migrations/20261229160000_nexo_content_audience_privacy_enforcement.sql:
  - Adds private post_custom_audience and story_custom_audience allowlists with foreign keys, RLS enabled and no direct anon/authenticated table grants.
  - Adds custom to existing Post/Story visibility constraints and only_me to Story.
  - Extends shared Post/Story visibility helpers with friend-only custom allowlist checks while retaining profile-lock, active-account, reciprocal-block and shared-post checks.
  - Adds owner-scoped custom-audience write/create/update RPCs; audience writes accept only 1–500 unique, active, unblocked friends.
  - Adds default_post_visibility and default_story_visibility to the existing profile_privacy row.
  - Leaves the existing legacy feed and interaction replacement migrations as prerequisites rather than duplicating their RPC definitions.
- Prerequisite forward migrations retained unchanged:
  1. 20261221100000_nexo_legacy_feed_privacy_hardening.sql — legacy offset feed uses shared Post visibility and retains profile-discovery filtering/active-viewer checks.
  2. 20261229120000_nexo_post_interaction_visibility_hardening.sql — comment/reaction mutations use shared Post visibility and active-viewer checks.
  3. 20261229160000_nexo_content_audience_privacy_enforcement.sql — custom/Only me audiences and defaults.
- Android source:
  - PostsRepository.kt adds custom create/background/draft audience RPC calls.
  - LiveFeedScreen.kt adds per-post custom friend selection and loads all friends for the picker.
  - StoriesRepository.kt adds custom audience and Only me Story RPC calls.
  - StoriesComponents.kt adds custom Story audience picker.
  - ProfileModels.kt and PrivacySettingsScreen.kt add saved default Post/Story audience preferences in the existing profile_privacy model.
- Regression artifacts:
  - supabase/tests/content_audience_security.sql
  - ci/test_content_audience_privacy.py (wired into .github/workflows/android-debug.yml)
  - Extended supabase/tests/security_invariants.sql for audience table RLS/ACL, defaults, shared helpers, feed/profile/Reels/media and Storage paths.

### Verification evidence
- VERIFIED BY TEST: Replayed all three migrations in dependency order against the destination schema inside one transaction; executed the Post/Story audience invariant block and content_audience_security.sql; result returned [] with no SQL exceptions.
- Positive cases: owner and included friend can access custom Post/Story; included friend can read custom Post through legacy feed and Story through Story feed; included friend can retrieve custom Story media through the Storage authorization helper.
- Negative cases: excluded member denied custom Post/Story and Story media; Only me Post/Story denied to non-owners; legacy feed and by-ID Post RPC do not disclose restricted Post; excluded member cannot comment/react; non-friend cannot be added to custom Post audience; reciprocal block revokes previously included Post/Story access; authenticated direct SELECT of custom audience tables is denied.
- VERIFIED BY TEST: A read-only catalog check after rollback showed the new audience tables and default_post_visibility column absent, and migration 20261229160000 absent from the live ledger. No production schema/data/Storage changes were retained.
- NOT PASSED — pre-existing invariant: Full security_invariants.sql replay stopped earlier at Member profile RPC does not safely handle missing companion rows and profile locks (DO block line 745), before reaching the new audience block. The new audience block passed independently after ordered migration replay. Full suite must be repaired before the migrations are eligible for production application.
- CODE ONLY: Android Post/Story composer and Privacy Settings wiring. The workflow has been repeatedly cancelled while mainline commits arrive; no completed Android JVM/compile/APK result for these changes yet.
- NEEDS LIVE DEVICE: Two-account Post/Story/Reels view, custom audience changes, media preview/download and unfriend/block acceptance. No device runtime claim is made.
- NOT DEPLOYED: All three prerequisite/content audience migrations remain unapplied to production. The migration replay was rolled back.

### Next unblocked actions
1. Resolve the pre-existing member-profile invariant failure; rerun the complete security_invariants.sql in a disposable project.
2. Run ci/test_content_audience_privacy.py and obtain a stable full Android CI run.
3. Add custom audience selection to Post edit and Story post-share/repost UI; verify the current creation paths compile.
4. Add authenticated two-account integration coverage for custom audiences, unfriend, block, direct RPC and Storage.
5. Only after full disposable security/CI success, apply the three forward migrations in order and verify live ledger, RPC ACLs and Storage authorization.


### Additional live News Feed RPC contract evidence
- Read-only live catalog query confirmed `nexo_posts_get_feed(integer,integer)` remains STABLE, SECURITY DEFINER, empty-search-path, authenticated-executable, with its original 11-column return table.
- The cursor RPC remains STABLE, SECURITY DEFINER, empty-search-path and authenticated-executable, with the expanded cursor return contract including ranking snapshot/next-cursor fields.
- Separate read-only live function-body query confirmed both `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` are SECURITY DEFINER/empty-search-path/authenticated-executable but have **no** active-viewer or shared-visibility-helper check. This is now **VERIFIED BY READ-ONLY SQL** evidence of the P1 interaction defect.


## 30 December 2026 — News Feed CI and release publication follow-up

### Verified GitHub Actions result
- Inspected Android workflow run [#2873 / 52577765333](https://github.com/djashiq94/NEXO-Android/actions/runs/52577765333), commit `48c3c2de4ecfa19d260a73ebb39d969ffe1d430d` (`docs: record live News Feed RPC contract evidence`). The job completed successfully.
- Passed source/contract guards: migration filename/reconciliation inventory, normalized SQL comparison, thumbnail processor contracts, security-invariant structure, Post/Story audience privacy, News Feed cursor + legacy RPC privacy, profile companion/preview/work-education, APK publisher, Messenger attachment retry, friend/group push, and shared dialog checks.
- Passed Edge Function type-check/security/push/thumbnail bounds/runtime smoke/client-IP/destructive-test safety gates.
- Passed Android JVM unit tests, instrumentation-test Kotlin compilation, Android XML validation, and APK assembly for arm64-v8a, armeabi-v7a, x86_64, x86 plus universal.
- Important test boundary: the live Supabase security integration, live two-account social/messaging integration, and Messenger poll/location integration tests each reported **0 passed / 0 failed / 1 ignored** because their dedicated test credentials were not configured. Their steps exiting successfully is not evidence those live tests ran.
- No physical-device test was performed. Feed, Auth, Messenger and other device acceptance remain **NEEDS LIVE DEVICE**.

### Release publisher side effect observed
- The same main-branch push workflow automatically published release `0.2.3+2873`, Android version code `2026125773`, build SHA `48c3c2de4ecfa19d260a73ebb39d969ffe1d430d`, to Supabase project `jkulhszqwgfuyqnqhnes`.
- Read-only Storage inventory and manifest read-back confirmed all four ABI APKs are referenced by the current manifest, with SHA-256 and byte sizes. The publisher reported `published=true` and `deleted_previous_apks=5`.
- Current Storage inventory contains four ABI APKs for version `2026125771` and four ABI APKs plus one universal APK for version `2026125773`: **9 APK objects total**, not the owner's eight-file retention target. The universal APK is retained as a legacy artifact but is not listed in the current four-ABI manifest.
- This was produced by the existing automatic main-push publication condition, not by a separate approval in this continuation. No Storage object was deleted or changed during this follow-up. Do not delete the universal APK or alter the release/bootstrap transition without resolving the existing updater-compatibility decision; the current manifest does not establish compatibility for older updater clients on every ABI.
- Run artifacts list was empty; APKs were uploaded to Supabase Storage and release metadata was written to `nexo_app_releases`.

### News Feed status after CI
- News Feed source/contract tests and Android JVM tests now have a successful CI execution on the checkpoint commit.
- This does not close the live P0/P1 database privacy findings: `nexo_posts_get_feed(integer,integer)`, `nexo_posts_add_comment(uuid,text)`, and `nexo_posts_toggle_reaction(uuid,text)` still require forward-only privacy migrations and isolated database validation before production application.
- Original Dec 3–5 per-migration provenance remains unresolved; do not replay historical migrations.
- Candidate migrations remain source-only/unapplied; no production DB schema, ACL, migration ledger, post data or Storage changes were made by this continuation.
- P2+ post-composition features remain gated.
- Next engineering gate: isolated PostgreSQL execution of both News Feed privacy candidates, then review exact live signatures/ACL/order and obtain dedicated two-account credentials. Production deployment remains gated.


### Release workflow approval-gate correction — 30 December 2026
- The run #2873 log confirmed the workflow's main-push condition published four ABI APKs plus a universal legacy artifact without requiring the manual `publish_release` approval input. This conflicted with the documented updater-transition gate.
- Updated `.github/workflows/android-debug.yml` so the publisher step now runs only for an explicit `workflow_dispatch` with `publish_release=true`. Ordinary main pushes and pull requests may still build/test, but no longer publish APKs automatically.
- Workflow change commit: `e3cc8aff15075d4dae9fdf5bce02c606f9fb52cd`. This is a narrow guard correction; no APK/Storage cleanup, release-manifest mutation, or updater transition was performed.
- The already-published `0.2.3+2873` release and its nine Storage APK objects remain as inventoried above. Resolve the bootstrap/retention decision before any manual release dispatch.


## 30 December 2026 — Account-scoped cache and background lifecycle audit

- Re-read `CONTINUITY.md` and `README.md` before continuing. Preserved the documented Supabase/Auth, call-provider, migration, secret-handling, and release boundaries.
- Audited process-lifetime coroutine scopes, global in-memory caches, and Compose state maps. No `GlobalScope` usage was found. The only process-wide decoded-media `LruCache` is the bounded video-thumbnail cache in `NexoVideoPlayer.kt`; call teardown and presence scopes remain intentionally process-owned and are already tied to their originating Supabase client/account slot.
- Found a private-media retention edge case: decoded video thumbnails could remain in the shared process cache after switching accounts. Scoped cache keys to the account slot, cleared the cache when a new account client becomes authoritative, keyed poster-local bitmap state/effects by the account slot, and prevented an in-flight decode from repopulating the cache after its owning account changes.
- Commits: `6e475432b3f6ef07f821866310c2a4e4cfd556d5` and `a309605c1ca5674bfbfb52b10dbf5b69ef63fe15`.
- Verified current tab content is already keyed by authenticated account ID through `NexoAccountTabContent`, so retained Home/feed, chat and other root-tab Compose state is isolated when switching between different users. No additional speculative UI-state changes were made.
- Android Actions run `#2878` (run `52669648426`) was observed in progress for the current mainline after these changes; no pass/fail result is claimed at this checkpoint. The immediately preceding run for the cache implementation commit was cancelled by a newer push.
- No APK publication, database mutation, migration, or production deployment was performed.


## 30 December 2026 — News Feed isolated privacy acceptance and release gate

### News Feed isolated PostgreSQL 17 validation
- Added path-filtered workflow `.github/workflows/news-feed-postgres.yml` with an ephemeral `postgres:17` service, a fresh `nexo_legacy_feed_test` database and loopback-only test target validation. It runs independently of the Android workflow's cancel-in-progress concurrency group.
- First four workflow attempts exposed test-fixture defects, not candidate migration failures: missing comment author/body fixture columns, a positional seed insert after adding those columns, failure to restore the synthetic viewer JWT before the inactive-viewer assertion, and missing generated UUID defaults on mutation fixture tables. These were corrected in tracked fixture/assertion source.
- Workflow run [#5 / 52670331534](https://github.com/djashiq94/NEXO-Android/actions/runs/52670331534), commit `cb5d3221b5d971f7baf2dc45bd882e31edbffccf`: **PASS**. Source/target safety guards passed; the disposable PostgreSQL fixture installed source-derived visibility/profile-lock helpers, applied `20261221100000_nexo_legacy_feed_privacy_hardening.sql` and `20261229120000_nexo_post_interaction_visibility_hardening.sql`, and all legacy-feed + comment/reaction assertions passed.
- Passed synthetic cases: exact legacy RPC STABLE/SECURITY DEFINER/empty-search-path/two-default/11-column contract; authenticated-only execution; active viewer; public/friends/followers/only-me audiences; profile lock; both block directions; hidden repost source; inactive/deleted author/post; discovery/photo redaction; aggregates; owner visibility; comment create; reaction create/replace/remove; and comment/reaction denial for locked, blocked, hidden-source and inactive-viewer cases.
- Updated `docs/LEGACY_FEED_RPC_ACCEPTANCE.md` with run evidence and remaining gates.
- Scope boundary: this is a focused synthetic PostgreSQL fixture, not full authoritative Supabase migration replay, not proof of live production function/ACL compatibility, and not a two-account PostgREST/Auth test. Cursor-RPC parity, page-boundary stability and ranking-snapshot tests remain open. Both candidate migrations remain **SOURCE ONLY / NOT APPLIED** in production.

### APK publication approval gate
- The main-push workflow had been publishing APKs despite the documented updater-transition approval gate. Updated `.github/workflows/android-debug.yml` so actual publication requires an explicit `workflow_dispatch` with `publish_release=true`; ordinary pushes still build/test but do not publish.
- Renamed the non-publish notice to state that publication remains gated. Added a regression assertion in `ci/test_nexo_app_update_publisher.py` requiring the explicit manual-dispatch approval condition.
- The already-published `0.2.3+2873` release remains untouched. Read-only Storage inventory still showed nine APK objects (four ABI variants from each of the newest two releases plus the current universal legacy artifact), exceeding the owner's eight-object retention target by one. No APK object was deleted and no updater/bootstrap decision was made; resolve this before the next manual release dispatch.

### Remaining gates
- Dec 3–5 per-migration applied-history provenance is still unresolved; never replay those historical migrations.
- Run the cursor RPC against the same synthetic visibility matrix and assert pagination/ranking snapshot stability.
- Deno live Supabase security and two-account tests remain **IGNORED** without dedicated non-production credentials; physical-device feed acceptance remains **NEEDS LIVE DEVICE**.
- Production application of the two News Feed privacy candidates remains blocked until full provenance/compatibility review and dedicated two-account validation pass.
- No production database schema, ACL, migration ledger, post data, or Storage object was changed in this continuation.


### Cursor pagination/privacy runtime coverage — 30 December 2026
- Extended the disposable PostgreSQL suite with `ci/postgres/news_feed_cursor_fixture.sql` and `ci/postgres/news_feed_cursor_assertions.sql`. The fixture installs the mapped final cursor-RPC definition from the ranking-snapshot source and synthetic preference tables; it does not replay the historical migration or write migration-ledger entries.
- Extended `ci/test_legacy_feed_privacy_postgres.py` to run the cursor fixture/assertions after the legacy-feed and post-interaction checks; added static guards for the new coverage and path filters in `.github/workflows/news-feed-postgres.yml`.
- Workflow run [#6 / 52671185264](https://github.com/djashiq94/NEXO-Android/actions/runs/52671185264), commit `5df6684a3badac6c4f1f8f818748d23107c2eead`: **PASS**. In addition to the legacy/interactions assertions, cursor runtime assertions passed for Latest timestamp/ID pagination, exact page membership, terminal `page_has_more`, recommended favorite-priority ordering, keyset continuation, ranking-snapshot propagation, Friends/Following/Favorites scope filters, hidden/snoozed/profile-lock/block/shared-source privacy, invalid cursor/scope/page-size rejection, and inactive-viewer denial.
- Cursor test identities are separate from the legacy-feed test identities within the same disposable database. Exact cross-RPC parity over the same identity/post matrix remains open.
- No live Supabase credentials, production data, schema, ACL, ledger or Storage objects were used or changed.


### Shared legacy/cursor visibility parity closed in synthetic PostgreSQL — 30 December 2026
- Extended `ci/postgres/news_feed_cursor_assertions.sql` to compare ordered post-ID arrays returned by `nexo_posts_get_feed(50,0)` and `nexo_posts_get_feed_cursor('latest',50,...)` for the same synthetic post matrix under two distinct viewer identities.
- The parity comparison removes cursor-only hide/snooze preference rows only after their negative filtering behavior has already been asserted, so the comparison isolates the shared audience/profile-lock/block/shared-source boundary.
- Workflow run [#11 / 52671667004](https://github.com/djashiq94/NEXO-Android/actions/runs/52671667004), commit `b81e2485e1892cef6d3107666f47276931dfa71d`: **PASS**. Log explicitly records `PASS: legacy/cursor visibility parity for the same two-viewer post matrix`.
- Updated `docs/LEGACY_FEED_RPC_ACCEPTANCE.md`; the synthetic legacy/cursor parity gate is now closed. Remaining blockers are live non-production Deno two-account/Auth validation, exact live owner/ACL/order compatibility review, and unresolved Dec 3–5 migration provenance. Production migrations remain unapplied.

## 30 December 2026 — Settings & Privacy autonomous continuation

### Milestone 1 — Post / Story / Reels visibility audit refresh
- Re-read `CONTINUITY.md` and `README.md` before work. Confirmed the hard boundaries: Supabase Auth/Postgres RLS/Storage/Realtime remain authoritative; schema changes are forward-only; Appwrite/Codemagic/AppCircle/legacy release files and APK/update Storage artifacts are frozen; code presence is not runtime verification.
- Refreshed the repository audit in `docs/CONTENT_AUDIENCE_PRIVACY_AUDIT_20261229.md` against current `main`. The existing model is `profile_privacy`, `friendships`, `user_follows`, `user_blocks`, `user_restrictions`, `posts`, `post_attachments`, `stories` and their existing RPC/Storage boundaries. `friend_list_custom_audience` remains limited to friend-list disclosure and is not reused for content audiences.
- Posts and Stories remain RPC-mediated: RLS is enabled and client roles have no direct SELECT on the content tables. The shared Post predicate enforces active author, profile lock, reciprocal blocks, friendship/follower audience and shared-post recursion. The shared Story predicate binds the viewer to `auth.uid()`, enforces active owner/viewer, expiry/deletion, profile lock, reciprocal blocks, audience and shared-post visibility. Reels remain video `post_attachments` on Posts and must inherit Post visibility; no separate Reels table/privacy system is introduced.
- Existing source-only P0 implementation is present: `20261221100000_nexo_legacy_feed_privacy_hardening.sql`, `20261229120000_nexo_post_interaction_visibility_hardening.sql`, and `20261229160000_nexo_content_audience_privacy_enforcement.sql`; custom audience allowlists and Android composer/default-setting wiring are already tracked. Do not duplicate these migrations or replace existing profile/friend/block systems.
- Confirmed tracked regression artifacts: `supabase/tests/content_audience_security.sql`, `ci/test_content_audience_privacy.py`, and the expanded `supabase/tests/security_invariants.sql`. The focused Post/Story audience block has prior disposable transaction replay evidence, including positive owner/included-friend cases and negative excluded-member, Only-me, Storage, legacy-feed, by-ID, comment/reaction, non-friend audience-write and reciprocal-block cases.
- Known P0 gate remains open: the full `security_invariants.sql` previously stopped at the unrelated member-profile companion-row/profile-lock invariant (DO block line 745), before reaching the new audience assertions. The focused audience assertions passed separately; this is not a full-suite pass. Android source was previously CODE ONLY pending a stable post-change CI run.
- Read-only inspection of the currently connected Supabase project `jkulhszqwgfuyqnqhnes` found the audience migrations are not in its migration ledger (ledger currently ends at `20261229114840 / nexo_messenger_poll_realtime_broadcast`); `post_custom_audience` and `story_custom_audience` and the default audience columns are absent. No migration was applied and no database, user data or Storage object was changed. This project snapshot must not be conflated with a successful production deployment.
- Current Android Actions run `52672027715` / run `#2913` on `28fee0e04261519c889be76158a1ad716cf45d7f` was **CANCELLED** before validation steps ran (only setup step started). The prior completed run `52077765333` / `#2873` passed the Post/Story source guard, Android JVM tests, instrumentation Kotlin compilation, XML validation and four-ABI APK assembly, but it predates the latest mainline changes. No current-main CI pass is claimed.
- Two-account authenticated PostgREST/Storage acceptance and physical-device behavior remain **NEEDS LIVE DEVICE / DEDICATED TEST CREDENTIALS**. No runtime privacy claim is promoted.

### Milestone 2 — P1 tagging / profile review gap inventory
- Read-only catalog/source review found no `post_tags` / `profile_wall_posts` tables or corresponding tag-review/timeline-review RPCs in the connected project; repository search found no existing tag-review, profile-post-review or who-can-tag controls.
- Existing `profile_privacy` currently carries profile visibility/lock, discovery, friend-list, presence, friend-request and following preferences. The Post/Story default audience columns are tracked in source but absent from the connected project until their migration is applied.
- Android `SettingsScreen.kt` still uses the current independent Appearance, Calling diagnostics, Notifications, Account, Privacy & Security, Legal & Privacy, About and Account Actions sections. `PrivacySettingsScreen.kt` already owns profile visibility, friend-list audience, blocked/restricted users and profile preview. No duplicate privacy screen or parallel profile-privacy store was added in this checkpoint.
- P1 remains **NOT IMPLEMENTED** pending a coherent forward-only contract for profile-wall posts and tag requests, authorization/RLS/RPC tests, and Android wiring. A tag must never grant access to an otherwise restricted Post; pending tags/profile-wall posts must remain hidden from unauthorized viewers. The next implementation must extend `profile_privacy` and existing friendship/block checks rather than create a competing settings system.

### Verification matrix for this checkpoint
- Post / Story / Reels source audit — **CODE REVIEWED** (existing audit doc + current source and read-only catalog checks).
- Focused Post / Story audience SQL cases — **VERIFIED BY TEST** (prior transaction-scoped disposable replay recorded above and in the audit document).
- Full `security_invariants.sql` after audience migration — **NOT PASSED** (pre-existing member-profile invariant stops execution before the audience block).
- Current-main Android CI — **NOT VERIFIED** (run `52672027715` cancelled before test steps; previous run `52077765333` passed on an earlier commit).
- Production application of the three P0 migrations — **NOT DEPLOYED**; no production write performed.
- Two-account API / Storage and physical-device behavior — **NEEDS LIVE DEVICE / DEDICATED TEST CREDENTIALS**.

### Next queue action
1. Repair and independently validate the member-profile companion-row/profile-lock invariant in a disposable database; rerun the entire `security_invariants.sql` after the three P0 migrations in dependency order.
2. Obtain a stable Android CI run for the current P0 source and complete custom audience editing / Story share integration.
3. Continue to P1 profile/tag review design only after P0 full-suite and source-CI gates are green. Do not apply audience migrations to a live project until these gates pass.

### P0 verification follow-up — profile companion migration dependency clarified
- Investigated the exact full-suite failure at `supabase/tests/security_invariants.sql` lines 741–750. The failing invariant expects the member-profile RPC to use `LEFT JOIN public.profile_privacy`, `LEFT JOIN public.member_private`, conservative `coalesce(...)` defaults, and the profile-lock helper.
- This contract is already implemented in tracked forward-only migration `20261229160100_nexo_profile_companion_row_reliability.sql`; its source also has the insert-only idempotent companion-row trigger and corresponding source guard `ci/test_profile_companion_migration.py`. The three-migration Post/Story audience replay recorded above omitted this separate companion-row migration, so the failure is a **replay dependency omission**, not evidence that the tracked member-profile implementation itself is missing.
- Read-only catalog inspection of connected project `jkulhszqwgfuyqnqhnes` confirms the live `nexo_get_member_profile(uuid)` still has an INNER JOIN to `profile_privacy` and lacks the missing-row COALESCE fallback; the project migration ledger also does not contain `20261229160100`. This matches the failed invariant and confirms the migration is not applied to that project.
- Correct full disposable replay order for the Settings & Privacy acceptance is now: `20261229160100_nexo_profile_companion_row_reliability.sql`, `20261221100000_nexo_legacy_feed_privacy_hardening.sql`, `20261229120000_nexo_post_interaction_visibility_hardening.sql`, then `20261229160000_nexo_content_audience_privacy_enforcement.sql` (with all other required base prerequisites already installed). Re-run the entire `security_invariants.sql` and `content_audience_security.sql` in that same disposable database after the ordered replay.
- No migration was applied to the connected project; no persistent schema/data/Storage changes occurred. The connected project's identity as an isolated test target is not established by current available credentials, so it was not used for write/replay testing.



## 30 December 2026 — Account-bound media operation audit

- Continued the account-isolation review across Messenger attachments/album media, Cloudflare R2 media, post attachments, comment media, Story media, profile album media, group avatars, Marketplace listing images, and profile/cover photos.
- Added `NexoSupabase.isCurrentAccount(client, slotId, userId)` as a common ownership fence. It requires the same active client instance, account slot, and authenticated user.
- Messenger media uploads, album uploads, signed-URL creation, attachment downloads, and both attachment-forwarding paths now capture and reuse their originating Supabase client. Cloudflare media upload/sign/delete accepts that captured client instead of reading the global active client. Forwarded media is rejected if the source account changes before the destination upload starts.
- Post and comment media resumable uploads now use a supplied owning client; registration and rollback use that same client. Story uploads and cleanup use the captured client. Profile album uploads/signing, post attachment signing, Story signed URLs, group avatar uploads, Marketplace image uploads, and profile/cover photo updates are also fenced against account changes.
- Source commits include `1bee753d`, `4b3e21e8`, `623668b2`, `ef015314`, `7a053509`, `765b7769`, `28fee0e0`, `6b060250`, `9608d507`, `88af7bac`, `5bc46dd3`, `57d40f4e`, `d5db6153`, `9634b2e0`, `53a1e32f`, `902139dd`, and `37e3e785`. Follow-up compile fixes are in `e226df23` / `c4103732` (originating client passed to comment rollback) and `0283b5d3` (profile timeline custom-audience callback arity).
- Android Actions run `#2934` on `37e3e785` reached Kotlin compilation and failed on two source integration issues: a missing client argument in comment rollback and the profile timeline's outdated two-argument edit callback. Both were corrected in subsequent commits. The later run `#2941` was cancelled by subsequent documentation/test pushes before reaching Android tests; no successful build is claimed for this checkpoint. A fresh run is expected on the latest mainline.
- No production database, Storage objects, Edge Functions, APK publication, or release manifest were modified. APK publication remains behind the explicit manual approval gate.

### Remaining checks
- Obtain a non-cancelled Android JVM test + instrumentation compile + ABI build on the post-fix mainline.
- Add/extend source regression tests for account-switch cancellation/cleanup where a stable test seam exists; current verification is code review plus existing attachment download contract coverage.
- Continue reviewing remaining signed-URL readers and long-lived media UI state for stale result presentation after account changes.


## 30 December 2026 — P1 reconnect retry and Android JVM acceptance

### Feed reconnect behavior
- Added `NexoFeedReconnectPolicy.kt` and `NexoFeedReconnectPolicyTest.kt`. The pure retry policy only fires on an offline-to-online transition when the feed has an error or an initial request is still in flight with no posts.
- Updated `LiveFeedScreen.kt` to observe validated Internet connectivity with `ConnectivityManager.NetworkCallback`, marshal state changes to the Compose scope, unregister the callback on disposal, and refresh only when the retry policy says the feed needs it.
- Added a guard so network discovery does not duplicate the first feed request before the normal feed-scope load has started.
- Added a static source contract to `ci/test_news_feed_cursor_contract.py` for callback registration/cleanup, validated capability checks and reconnect policy wiring.
- Dedicated Android workflow [#5 / 52673030146](https://github.com/djashiq94/NEXO-Android/actions/runs/52673030146), commit `e1dc31b6e8ec391d2f48eb70f363e7bde341b104`: **PASS**. Source contract and `testArm64V8aDebugUnitTest` both completed successfully; app Kotlin compilation succeeded. This is CI/JVM acceptance only; no physical device test was performed.

### Compile blockers found and corrected while establishing Android CI
- Android compilation exposed a missing `client` argument in the comment-media rollback error path. Updated it to pass the originating Supabase client, keeping cleanup bound to the account/client that performed the upload.
- Android compilation also exposed the profile timeline's stale two-argument post-edit callback after custom-audience support changed the callback contract. Updated it to accept `content`, `audience` and `audienceUserIds`, routing custom audiences through `updatePostCustom` and standard audiences through `updatePost`.
- Both fixes are source changes only; no production backend or Storage mutation.

### Live production recheck — read-only
- Re-queried the live function catalog in project `jkulhszqwgfuyqnqhnes`. `nexo_posts_get_feed(integer,integer)`, `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` remain SECURITY DEFINER, empty-search-path and authenticated-executable, but their current bodies still lack the shared `nexo_posts_can_view_post` boundary, active-viewer check and block check.
- `nexo_posts_get_feed_cursor` continues to call the shared helper and check active viewer/block visibility.
- Read-only migration-ledger query confirmed neither candidate version `20261221100000` nor `20261229120000` is applied. Production remains unchanged; do not deploy until Dec 3–5 migration provenance and live non-production Auth/PostgREST validation are resolved.

### Current acceptance boundary
- Synthetic PostgreSQL legacy/cursor/post-interaction privacy and pagination suite: **PASS** (workflow #11).
- Android News Feed source contract and JVM unit tests: **PASS** (workflow #5).
- Live Deno two-account/Auth tests: **IGNORED / NEEDS NON-PRODUCTION CREDENTIALS**.
- Physical-device feed acceptance: **NEEDS LIVE DEVICE**.
- P2+ composition/discovery features remain gated.
- APK publication now requires explicit workflow dispatch approval. The pre-existing release `0.2.3+2873` and its nine inventoried Storage APK objects remain untouched; no new release was published by this continuation.


### Latest Android JVM verification — 30 December 2026
- Dedicated News Feed Android workflow [#6 / 52673404427](https://github.com/djashiq94/NEXO-Android/actions/runs/52673404427), source commit `097904bec70026856d2743ad57c80ee5427172e5`: **PASS**. Both the News Feed cursor/reconnect source-contract step and `testArm64V8aDebugUnitTest` completed successfully.
- This run includes the reconnect observer/policy, cursor tests, comment-media originating-client rollback correction, profile-timeline custom-audience callback correction, and the newer Reel custom-audience source changes present on that commit.
- This is Android JVM/source compilation acceptance only; it did not assemble or publish release APKs and does not replace physical-device testing.


### Android JVM workflow latest source checkpoint — 30 December 2026
- Android workflow [#7 / 52673573615](https://github.com/djashiq94/NEXO-Android/actions/runs/52673573615), commit `3ef87c3186754de4b1856828ecbe516acf2409fd`: **PASS**. Both source-contract and `testArm64V8aDebugUnitTest` steps passed on a newer main checkpoint that also included subsequent Story/Reel custom-audience source changes.
- Added a branch-scoped concurrency group with `cancel-in-progress: false` to the dedicated Android JVM workflow so future Kotlin changes serialize instead of competing for Gradle caches or cancelling one another.
- This workflow compiles app Kotlin and runs JVM tests; it does not assemble release APKs, perform PostgREST/Auth tests, or replace device acceptance.


### Serialized Android workflow and release inventory recheck — 30 December 2026
- Android workflow [#8 / 52673921779](https://github.com/djashiq94/NEXO-Android/actions/runs/52673921779), commit `824ec961b694cf6891a00792b79ac286c43b375d`: **PASS** after adding the non-cancelling branch-scoped concurrency group. Source contracts and JVM unit tests completed successfully.
- Read-only Supabase recheck after the publication-gate change: current release remains `0.2.3+2873`, version code `2026125773`, build SHA `48c3c2de4ecfa19d260a73ebb39d969ffe1d430d`; Storage still contains exactly nine APK objects, including one universal APK. No new release was published after the gate correction, and no Storage objects were changed.


## 30 December 2026 — ACL parity and P2 gate enforcement

### Forward-only News Feed privacy candidates
- Rechecked live RPC ACLs read-only. Existing `nexo_posts_get_feed(integer,integer)`, `nexo_posts_add_comment(uuid,text)`, and `nexo_posts_toggle_reaction(uuid,text)` each have explicit EXECUTE grants to both `authenticated` and `service_role`; `anon` is not granted.
- Updated both source-only privacy candidates to explicitly preserve `service_role` alongside `authenticated`, while revoking `PUBLIC` and `anon`:
  - `20261221100000_nexo_legacy_feed_privacy_hardening.sql`
  - `20261229120000_nexo_post_interaction_visibility_hardening.sql`
- Expanded static and PostgreSQL integration assertions to require service-role EXECUTE on all three RPCs and anonymous denial.
- Final disposable PostgreSQL 17 workflow [#17 / 52675307252](https://github.com/djashiq94/NEXO-Android/actions/runs/52675307252): **PASS**. Source/safety tests and full synthetic migration replay, legacy/cursor privacy assertions, interaction assertions, pagination and ranking-snapshot assertions all passed.
- Intermediate runs #13 and #14 failed because the source contract still expected the previous authenticated-only grant syntax; this was corrected before final runs #15–#17, which passed. No failure was hidden or treated as a pass.
- Live production remains unchanged and neither candidate version is applied.

### P2 gate enforcement
- A new un-applied migration `20261230110000_nexo_profile_post_tag_review_controls.sql` appeared in `main` (commit `902c6215cf4e1e95d41ea2d089b19a263d92800a`). It introduced profile-wall posting and tag-review composition capabilities, which are P2+ and violate the explicit gate while P0 provenance and live legacy privacy remain open.
- Verified the commit changed only that one migration file and verified the live Supabase migration ledger did not contain its version.
- Removed the source-only migration from `main` in commit `b0f3e358e8a0b2a690a808eaf1855edf6f0021f3`. No production migration or data was touched. Do not reintroduce this feature until P0 gates are formally closed.

### Non-production Auth/PostgREST test environment
- Supabase project `jkulhszqwgfuyqnqhnes` is ACTIVE_HEALTHY, but the only listed development branch is named `main` and reports `MIGRATIONS_FAILED`; it is not safe to reset or use for the two-account suite.
- Queried current branch creation cost for organization `xzxvwxnguftennvkooxv`: **$0.01344/hour**. Creating a new temporary branch requires the user's explicit cost approval; no branch was created.
- Production migration ledger re-read confirms the source candidate versions `20261221100000` and `20261229120000` are absent. The Dec 3–5 lineage remains unresolved and must not be replayed.


### Follow-up CI and branch-state checkpoint — 30 December 2026
- The Android News Feed workflow [#17 / 52675361862](https://github.com/djashiq94/NEXO-Android/actions/runs/52675361862) reached Kotlin compilation and failed on an unrelated Marketplace source regression: `MarketplaceRepository.loadListingImages` had a missing return statement. The failure was reproduced from the exact compiler log; the feed source-contract step itself passed.
- A subsequent main commit `e5cc37c8901bb013dfa1fa565b7473d3a1967249` adds the missing `return signed`. Android workflow [#18 / 52675489908](https://github.com/djashiq94/NEXO-Android/actions/runs/52675489908) is running against that fix; its final JVM result is not yet known. Do not claim a current green Android build until this run completes.
- The P2 profile-wall/tag migration remains deleted. A separate SQL test file `supabase/tests/profile_post_tag_review_security.sql` has since appeared, but it is not wired into the current CI workflow and was not executed. It is test-only scaffolding for the gated feature; do not run it against production or reintroduce the migration until P0 gates close.
- The only listed Supabase branch remains `main`; latest status is `CREATING_PROJECT` with preview project status `ACTIVE_HEALTHY`. It is not a confirmed ready disposable Auth/PostgREST environment. Do not reset or use it.
- New branch cost quote remains **$0.01344/hour**. No cost approval was given and no new branch was created.


## 30 December 2026 — Autonomous Settings & Privacy continuation (current checkpoint)

### Repository re-entry and source state
- Re-read `CONTINUITY.md` and `README.md` from the current `main` branch. `README.md` is empty in the current repository snapshot; `CONTINUITY.md` remains the operative architecture/continuity source.
- Current source HEAD before this continuity-only update: `03fb7905e45df73d758d83ba512722e7a5ce4339` (`Add profile post and tag review security tests`). This is newer than the previous snapshot's recorded `974ac6aadc703ddd3de65af7f3d2157107ca6afe`.
- Reconfirmed P0 baseline from `docs/CONTENT_AUDIENCE_PRIVACY_AUDIT_20261229.md`: content audience enforcement extends `profile_privacy`, `friendships`, `user_follows`, `user_blocks`, `posts`, `post_attachments`, and `stories`; Reels remain video Post attachments and must inherit Post authorization. Existing custom audience tables are `post_custom_audience` and `story_custom_audience`; do not create another Reels or privacy subsystem.
- Current P0 migration sources remain forward-only candidates: `20261229160100_nexo_profile_companion_row_reliability.sql`, `20261221100000_nexo_legacy_feed_privacy_hardening.sql`, `20261229120000_nexo_post_interaction_visibility_hardening.sql`, and `20261229160000_nexo_content_audience_privacy_enforcement.sql`. The complete replay order for the Settings & Privacy acceptance is companion-row reliability, legacy feed, post interactions, then content audiences. This source order is not proof of application to any live database.
- Current `main` also contains `supabase/tests/profile_post_tag_review_security.sql` (added in commit `03fb7905`). The current tree does not contain a corresponding profile-post/tag-review migration or implementation contract; this SQL file is an orphaned P1 test draft and is not evidence that P1 behavior is implemented. Keep P1 gated until P0 is formally closed; do not create parallel privacy storage or expose UI ahead of backend enforcement.

### CI evidence at re-entry
- Main Android workflow run [#2977 / 52675654824](https://github.com/djashiq94/NEXO-Android/actions/runs/52675654824), commit `03fb7905e45df73d758d83ba512722e7a5ce4339`, was cancelled twice (attempts 1 and 2). On attempt 1, migration filename/reconciliation/token checks, thumbnail source contracts, security-invariant structure, Post/Story audience contract, News Feed privacy contracts, profile companion/preview/work-education contracts, APK publisher contract, Messenger download retry contract, push source contract and shared-dialog guard all passed. Cancellation occurred at Gradle setup; Android JVM tests, instrumentation compilation, XML validation, ABI build and publication were skipped. Attempt 2 was cancelled before any job steps began. Do not report this as an Android CI pass.
- Existing focused disposable PostgreSQL evidence remains as recorded above (News Feed legacy/cursor/interaction workflow #17 and prior focused Post/Story audience replay). The entire `supabase/tests/security_invariants.sql` has still not passed after the complete four-migration replay; the earlier failure was caused by omitting the companion-row migration from the replay. A full-suite pass remains outstanding.
- Live connected project `jkulhszqwgfuyqnqhnes` was previously inspected read-only and lacks the candidate P0 migrations/companion-row migration. Do not apply them to production. The only listed development branch was reported `MIGRATIONS_FAILED`; creating a new Supabase branch has a nonzero hourly cost and requires explicit user approval, so no branch or production resource was changed.
- Two-account PostgREST/Storage validation remains **NEEDS LIVE DEVICE / DEDICATED NON-PRODUCTION CREDENTIALS**. Physical Android runtime remains **NEEDS LIVE DEVICE**.

### Current verification matrix
- Post/Story/Reels authorization source audit — **CODE REVIEWED**.
- Focused Post/Story custom-audience negative/positive SQL assertions — **VERIFIED BY TEST** in prior disposable transaction replay, as documented in the audit; this does not constitute a complete migration replay/full-suite pass.
- Full `security_invariants.sql` after ordered four-migration replay — **NOT VERIFIED / OPEN**.
- Android source-contract steps on run #2977 attempt 1 — **VERIFIED BY TEST** (static guards only).
- Current-main Android JVM tests, instrumentation compile, XML validation and ABI build — **NOT VERIFIED** (workflow cancelled before these steps).
- Live deployment of audience migrations — **NOT DEPLOYED**.
- Two-account API/Storage and physical-device acceptance — **NEEDS LIVE DEVICE / DEDICATED TEST CREDENTIALS**.
- Profile/tag review controls and seven-group Settings restructuring — **NOT IMPLEMENTED / BLOCKED BY P0**.

### Next unblocked execution
1. Establish a stable current-main Android JVM/instrumentation/ABI CI run; avoid treating cancelled Gradle setup as a pass.
2. Build a disposable full-schema replay path that installs the exact four migration dependencies in order and executes the complete `supabase/tests/security_invariants.sql` plus `supabase/tests/content_audience_security.sql`. Keep all fixture data transaction-scoped and rolled back; do not use the connected production project as a replay target.
3. Once the full P0 suite passes, complete any remaining custom audience edit/Story share integration and only then resume P1 profile/tag review implementation. Until then, the newly added profile/tag review SQL test remains a draft and no P1 UI should be exposed.


## 30 December 2026 — Settings & Privacy continuation checkpoint

- Re-read `CONTINUITY.md` and `README.md` before continuing. Current repository head observed on `main`: `03fb7905e45df73d758d83ba512722e7a5ce4339`.
- Re-ran the cancelled Android validation job for run `52675654824` / workflow `#2977`. All 17 source/contract steps completed successfully, including migration inventory/reconciliation, security-invariant structure, Post/Story audience privacy, News Feed visibility contracts, profile companion-row migration, profile preview, and work/education privacy checks. The job was cancelled during Android SDK setup; Android JVM tests, instrumentation compilation, APK assembly and live integration steps did not run. No Android build pass is claimed.
- Read-only Supabase inventory confirmed the only currently connected project is `NEXO` (`jkulhszqwgfuyqnqhnes`), ACTIVE_HEALTHY. Its migration ledger currently ends at `20261229114840 / nexo_messenger_poll_realtime_broadcast`; the four Settings & Privacy P0 migrations (`20261229160100`, `20261221100000`, `20261229120000`, `20261229160000`) are absent. The connected project is not established as a disposable replay target, so no migrations, SQL tests, DDL, data or Storage writes were performed.
- The full four-migration disposable replay and complete `supabase/tests/security_invariants.sql` remain **NOT VERIFIED / BLOCKED ON A SAFE DISPOSABLE DATABASE**. Do not substitute the connected NEXO project or apply these candidates to production.
- Existing Post-edit custom-audience and Story post-share custom-audience source contracts are present and passed the source guard. This is source-level evidence only; the cancelled Android stage did not establish compilation or runtime acceptance.
- Commit `03fb7905` adds `supabase/tests/profile_post_tag_review_security.sql` as test-only coverage. It is not evidence that profile-wall/tag-review schema or RPCs are implemented or deployed. Keep the existing P2 gate: do not introduce profile-wall/tag-review implementation until P0 privacy, replay and CI gates are closed.
- No production schema, migration ledger, user data, Storage object, Edge Function, APK publication or release was changed in this continuation.

## 30 December 2026 — P0 audience integration, P1 profile/tag review and Settings continuation

### Superseding status clarification
- The earlier checkpoint recorded profile/tag review as not implemented and referenced a removed P2 draft. Current `main` now contains the P1 profile-wall/tag-review implementation described below. Treat this section as the current source-state record; older notes remain historical.
- The P1 implementation is source-only and has not been applied to the connected production Supabase project. No production schema, account, Storage object, APK/update artifact, or legacy CI resource was changed.

### P0 — Post, Story and Reels audience integration
- Current Android source now includes custom-audience editing for Posts, custom-audience selection when sharing Posts to Stories, and custom-audience selection in the Reel creator. Reels remain video `post_attachments` on Posts and use the shared Post authorization predicate; no separate Reels privacy store/table was introduced.
- The Post/Story/Reels audience source guard is now run in both the main Android workflow and the dedicated non-cancelling Android JVM workflow. The dedicated workflow passed on run `52678147747` (run #35), including the audience source guard and Android JVM unit tests.
- The focused `supabase/tests/content_audience_security.sql` has prior disposable transaction replay evidence for Post and Story allow/deny cases, including custom audiences, Only-me, reciprocal blocks, feed/profile routes and Story media Storage authorization. It also exercises video posts through `nexo_posts_get_member_reels` and the scoped video feed, confirming those paths delegate to Post authorization. These are focused test results, not a full-suite or production-runtime pass.
- Full `supabase/tests/security_invariants.sql` has not yet completed against a full replayed Supabase schema. It now includes the profile/tag-review assertions and the caller inventory was updated to recognize the private Post evaluator. A source-structure regression guard is included in the Android and disposable-Postgres workflows.
- Two-account authenticated PostgREST/Storage acceptance and physical-device behavior remain **NEEDS LIVE DEVICE / DEDICATED TEST CREDENTIALS**. Do not promote code presence or single-database tests to a live runtime claim.

### P1 — Profile posting and tag review
- Existing mainline forward-only migration `supabase/migrations/20261230110000_nexo_profile_post_tag_review_controls.sql` extends `profile_privacy` with `who_can_post_on_profile`, `who_can_tag_me`, `review_profile_posts_before_appearing` and `review_tags_before_appearing`; extends existing `posts` with profile-wall target/review state; and adds `post_tags` with RLS and no direct client table privileges.
- The migration adds owner/author-scoped RPCs for creating and reviewing profile-wall posts, retrieving the owner's pending profile-post review queue, requesting/reviewing tags, retrieving approved tags only when the caller can already view the Post, and removing one's own tag. Tagging does not grant access to an otherwise restricted Post.
- Added forward-only migration `20261230120000_nexo_profile_tag_viewer_lock_context.sql`. It asserts that the internal arbitrary-viewer Post evaluator performs author/target profile-lock, friendship and reciprocal-block checks using its trusted viewer parameter and does not call the public `auth.uid()`-bound profile-lock helper. This preserves the public helper's caller-binding boundary.
- Added `supabase/tests/profile_post_tag_review_security.sql` with positive/negative cases for profile-wall visibility and approval, Everyone/Friends/Nobody posting/tagging permissions, reciprocal blocks, pending versus immediately approved reviews, custom-audience exclusion, no tag-based access bypass, RLS and RPC ACLs.
- Added an isolated PostgreSQL 17 fixture and loopback-only runner: `ci/postgres/profile_post_tag_review_fixture.sql` and `ci/test_profile_post_tag_review_postgres.py`. The runner rejects non-loopback hosts, unexpected ports/database names and known production project refs; it applies the two source migrations to a disposable database and runs the SQL test inside its rollback transaction.
- Focused profile-post/tag-review SQL assertions passed on disposable PostgreSQL 17 in run `52678147791` (run #31). The latest security-invariant structure and profile/tag source guards passed in run `52678876366` (run #34). This does not mean the complete `security_invariants.sql` suite passed.
- Android model/repository/UI wiring is now present: `ProfileModels.kt` includes the four privacy preferences; `PrivacySettingsScreen.kt` exposes Everyone/Friends/Nobody choices, review switches, and a pending profile-post/tag review inbox with approve/reject actions; `ProfileReviewRepository.kt` calls the server RPCs and checks the active account slot after requests. The settings UI is not released to users until the corresponding backend migrations are deployed.
- The P1 source guard `ci/test_profile_post_tag_review_migration.py` verifies the migration, private authorization boundary, SQL regression cases and Android wiring. It runs in both Android and disposable-Postgres workflows.
- Supabase CLI was not installed in the execution container. The assertion migration was added using the repository's timestamped migration convention and its filename is covered by migration uniqueness/reconciliation guards; future schema migrations should be generated with `supabase migration new` in an environment where the CLI is available.

### P1 — Settings restructuring and Privacy Checkup
- `SettingsScreen.kt` now presents the requested seven groups in order: Your account; Audience & Visibility; Messages & Interactions; Notifications; Security; Your information; Privacy Checkup.
- Added `NexoPrivacyCheckupDialog.kt`, a four-step guided walkthrough covering audience/visibility, discovery/interactions, account security and information choices. It explicitly states that export and account deactivation/deletion are not available yet and that the checkup does not download or delete data.
- Added `ci/test_settings_privacy_structure.py` to guard group order, existing settings placement and the four-step checkup contract.
- Dedicated Android JVM/source workflow run `52678147747` passed with the seven-group Settings and Privacy Checkup source contracts. Full main Android workflow run `52678876304` passed migration reconciliation, source guards, JVM tests, instrumentation Kotlin compilation and XML validation, and was still in the four-ABI APK assembly step at the time of this checkpoint. No release/publish step was authorized or performed.

### Migration inventory and exact files changed in this continuation
- Updated `docs/MIGRATION_RECONCILIATION.csv` with source-only entries for `20261230110000_nexo_profile_post_tag_review_controls.sql` and `20261230120000_nexo_profile_tag_viewer_lock_context.sql`; neither is recorded as applied to production.
- Android: `app/src/main/java/com/nexo/community/SettingsScreen.kt`, `NexoPrivacyCheckupDialog.kt`, `ProfileModels.kt`, `PrivacySettingsScreen.kt`, `ProfileReviewRepository.kt`.
- Supabase migrations/tests: `supabase/migrations/20261230120000_nexo_profile_tag_viewer_lock_context.sql`, `supabase/tests/security_invariants.sql`, `supabase/tests/profile_post_tag_review_security.sql`. The existing `20261230110000_nexo_profile_post_tag_review_controls.sql` is part of the current mainline implementation and was reviewed/replayed, not modified in this checkpoint.
- CI/fixtures: `ci/test_settings_privacy_structure.py`, `ci/test_profile_post_tag_review_migration.py`, `ci/test_profile_post_tag_review_postgres.py`, `ci/postgres/profile_post_tag_review_fixture.sql`, `ci/test_security_invariants_structure.py`, `.github/workflows/android-debug.yml`, `.github/workflows/news-feed-android-tests.yml`, `.github/workflows/news-feed-postgres.yml`.
- No migration was applied to the connected project `jkulhszqwgfuyqnqhnes`; its ledger was previously observed not to contain the Post/Story audience migrations or the new profile/tag-review migrations. Do not treat the disposable PostgreSQL fixture as a production deployment.

### Verification matrix at this checkpoint
- Post/Story focused audience allow/deny SQL — **VERIFIED BY TEST** (prior disposable transaction replay).
- Reels authorization inheritance and video feed/profile route source contracts — **VERIFIED BY TEST** (source guard and focused video-path SQL assertions); independent Reels privacy table intentionally does not exist.
- Profile-wall/tag-review SQL allow/deny cases — **VERIFIED BY TEST** (disposable PostgreSQL 17 run #31).
- Seven-group Settings / Privacy Checkup source contract and Android JVM tests — **VERIFIED BY TEST** (dedicated Android run #35).
- Main Android migration/source guards, JVM tests, instrumentation Kotlin compilation and XML validation — **VERIFIED BY TEST** (run `52678876304`); four-ABI APK assembly was still in progress at checkpoint time.
- Full `security_invariants.sql` after a full ordered Supabase migration replay — **NOT VERIFIED**.
- Production application of P0/P1 migrations — **NOT DEPLOYED**.
- Authenticated two-account API/Storage acceptance and physical-device UI — **NEEDS LIVE DEVICE / DEDICATED TEST CREDENTIALS**.
- P2 Activity Log, data export and account deactivation/deletion workflows — **NOT STARTED**.

### Next unblocked actions
1. Confirm the four-ABI assembly result for run `52678876304`; do not publish APKs or update Storage.
2. Do not attempt a full ordered Supabase replay until an authoritative schema-only base artifact is recovered and approved; keep the complete `security_invariants.sql` suite **NOT VERIFIED** and continue only focused disposable fixtures.
3. Continue P2 Activity Log, export and account-lifecycle contracts only after documenting the remaining P0 full-suite gate; all destructive lifecycle actions must remain test-only until explicitly approved.
4. Keep two-account and physical-device acceptance marked **NEEDS LIVE DEVICE** until credentials/devices are available.

### Full-schema replay boundary correction — authoritative base provenance
- Re-read `docs/BASE_SCHEMA_PROVENANCE_MATRIX.md`, `docs/ISOLATED_DATABASE_VALIDATION_PLAN.md`, `docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md` and `docs/DISPOSABLE_SUPABASE_PLATFORM_PREFLIGHT_20261226.md` before attempting a full-suite replay.
- The repository does not contain an authoritative complete pre-history schema-only baseline. The tracked timestamped migration files are not a proven bootstrap for a fresh Supabase project, and the existing disposable Supabase platform project does not supply the missing baseline by itself.
- Therefore the full ordered migration replay and full `security_invariants.sql` execution are **BLOCKED BY MISSING AUTHORITATIVE BASE SCHEMA**, not merely waiting for a test command. Do not synthesize a fake full schema, run `supabase db reset` against an incomplete migration chain, or use the connected production project for replay.
- Continue using narrowly scoped, clearly labelled disposable PostgreSQL fixtures for focused contracts (the profile/tag-review fixture is one such fixture); those results must not be represented as full-schema integration verification.
- The next unblocked work is to preserve focused Post/Story/Reels and profile/tag-review tests, keep the full security suite **NOT VERIFIED**, and proceed with non-destructive P2 contract work only where the exact existing schema and authorization dependencies have been inspected. Any full-suite replay requires an authoritative schema-only artifact and approval for its provenance first.


## 30 December 2026 — Single universal APK release pipeline

- User decision: stop producing four separate ABI APKs. Build and publish exactly one universal APK containing supported Android native architectures.
- `.github/workflows/android-debug.yml` now builds `assembleUniversalDebug` only and publishes `app/build/outputs/apk/universal/debug/app-universal-debug.apk` automatically from pushes to `main` (manual dispatch remains supported).
- `supabase/functions/nexo-app-update-publisher/index.ts` now accepts one universal APK checksum/size, issues one signed Storage upload URL, publishes a legacy-compatible manifest with top-level `apk_url` and no `apk_variants`, and verifies manifest read-back before cleanup.
- Storage retention now keeps all recognized APK objects associated with the four newest distinct release version codes; this safely accommodates older ABI-specific artifacts while future releases contribute one universal APK each.
- The updater already accepts a single top-level universal APK URL and validates the `universal` filename suffix, so no updater client code change is required for this manifest shape.
- Publisher contract tests were rewritten for single-APK upload, main-push publication and four-release retention.
- Deployed publisher Edge Function to destination project `jkulhszqwgfuyqnqhnes`, ACTIVE version 14, `verify_jwt=false` (GitHub Actions token validation remains enforced in the function).
- CI verification for the final main commit is pending; no successful APK upload is claimed until that run completes and Storage publication is verified.


# Source: EXECUTION_LOG.md



## 26 December 2026 — Transitive story and session dependency review

- Re-fetched the relevant migration sources from GitHub main and traced the story foundation's helper graph: feed and Storage-path access both delegate to the story audience helper; that helper depends on owner/viewer profile status, both block directions, normalized friendship pairs, and viewer-to-owner follow direction. Story creation additionally checks Storage bucket/path/owner and metadata size.
- Traced per-session behavior: device registration binds the device to JWT session_id; session listing reads auth.sessions; revocation locks and deletes the target user's Auth session, disables devices bound to that session, and writes a security event. The migration replaces the PostgREST pre-request hook with a live-session check; the later forward-only hardening migration moves the final hook/helper into private.
- Extended docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with these chains, runtime implications, and the explicit remaining upstream notification-trigger/call-graph work. Updated README.md to point to the new evidence.
- **Verification:** GitHub main source inspection and documentation update only. No SQL parser, Python suite, PostgreSQL fixture, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run. This is not runtime validation.
- **Blockers unchanged:** disposable Data API returns HTTP 402 exceed_storage_size_quota; GitHub Actions PostgreSQL jobs still fail before runner allocation; authoritative pre-history schema provenance remains unresolved.
- **Safety:** production database and live data untouched; no secrets, quota/billing changes, APK build/release, or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** enumerate upstream notification trigger producers and complete remaining policy/trigger-to-function edges, then map each to focused-fixture versus genuine Supabase runtime coverage.


## 26 December 2026 — Notification producer and audit dependency review

- Inspected the in-app notification center, notification audit trigger, push-block guard, remaining-notification features and mentions/birthdays/story-view migration sources.
- Traced notification producer paths for friend requests/acceptance, group invitations, direct/group messages, post reactions/comments, follows, mentions, story views, missed calls, daily birthdays and system announcements. Mapped each path to the central inbox writer and, where present, push enqueue.
- Confirmed the later push-block-guard migration replaces friend-accept/reaction/comment producer definitions so push enqueue occurs only when the central writer returns a notification ID. This migration-order dependency must be validated against the final function definition, not the earlier migration body.
- Traced the explicit member_notifications audit trigger to nexo_capture_diagnostic_audit(), which attributes authenticated actors and stores operation/changed-column metadata rather than row values. The generic trigger-installation loop applies only to public tables existing at that migration point; later tables need explicit trigger coverage.
- **Verification:** GitHub source inspection and documentation update only. No SQL/Python test, PostgreSQL runtime, migration replay, Auth/Storage/Realtime request, cron execution or pg_net dispatch ran.
- **Remaining:** verify final trigger bindings, producer suppression/idempotency, cron execution, and audit behavior in disposable PostgreSQL. The disposable Data API quota restriction and hosted runner allocation blocker remain unchanged. Production remains untouched; no APK build/release or branch creation. Milestone remains OPEN.


## 26 December 2026 — Profile-lock helper privilege dependency

- Re-inspected `20261204070906_nexo_profile_lock_privacy_enforcement.sql`, the later profile-lock caller definitions, and the existing SQL security invariant. The helper is SECURITY DEFINER with empty search_path and takes an optional caller-supplied viewer UUID defaulting to auth.uid(), but does not itself bind a supplied viewer UUID to the caller.
- The migration grants EXECUTE to authenticated and service_role. The read-only catalog review documents authenticated=true, anon=false, service_role=true. This is a narrowly scoped potential privacy-information oracle, not evidence of exploitation.
- Traced the eight internal SECURITY DEFINER callers (profile media, member friends/profile, post visibility/member timeline/Reels, albums and pinned post). Existing SQL invariants specify the desired least-privilege ACL and require all eight callers to remain postgres-owned SECURITY DEFINER functions.
- Added the finding, safe remediation boundary and runtime acceptance assertions to `docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md`; synchronized README.
- **Decision:** do not add an executable corrective migration or alter production ACLs while migration provenance/replay is unresolved. Queue the narrow revoke of authenticated direct EXECUTE for an ordered forward migration after disposable replay, preserving service_role and owner-context callers.
- **Verification:** source/catalog report inspection and documentation update only. No SQL/Python test, PostgreSQL runtime, migration replay or two-account test was executed. Production DB and live data untouched; no APK/release, quota/billing change, or branch creation. Milestone remains OPEN.
- **Next target:** perform the remaining migration-replacement and policy/trigger call-graph audit, then turn the profile-lock and other high-risk helper findings into a migration-ordered isolated acceptance suite.


## 26 December 2026 — Comment-media Storage policy helper exposure review

- Inspected the full comment-media migration and searched the repository for each of its three policy helper signatures. `nexo_comments_can_upload_media(text)`, `nexo_comments_can_view_media(text)` and `nexo_comments_can_delete_media(text)` are SECURITY DEFINER with empty search_path, have authenticated EXECUTE grants, and are referenced only by the Storage INSERT/SELECT/DELETE policies in the same migration.
- Traced the caller identity and path constraints: upload requires the current user's path prefix and an active comment authored by that user on a visible active post; view resolves the supplied path to a registered active attachment and delegates post visibility; delete allows the attachment comment author or post author, or the owner of an unregistered object under the expected path.
- Recorded a narrowly scoped potential direct-RPC/path-oracle exposure. This is a hardening candidate, not evidence of exploitation. The functions should not have authenticated EXECUTE blindly revoked because Storage policies need to invoke them. A future migration may move them to the unexposed private schema, rewrite all three policies, and preserve required schema/function privileges.
- Updated `docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md` and README with the source evidence, remediation boundary and required Storage/PostgREST runtime assertions.
- **Verification:** GitHub source inspection and exact-name repository search only. No Python/SQL test, PostgreSQL replay, PostgREST request or Storage API operation ran. No migration/ACL or production resource was changed; no APK/release, billing/quota change or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** inventory all authenticated-callable SECURITY DEFINER functions referenced only by RLS policies, separating policy-required execution from direct RPC exposure; then convert high-risk cases into migration-ordered isolated acceptance tests.


## 26 December 2026 — Story and profile-album helper grant regression review

- Traced `nexo_stories_can_view(uuid,uuid)`: it is a SECURITY DEFINER boolean helper with empty search_path; the second argument defaults to auth.uid() but is not bound to the authenticated caller. It evaluates story expiry, active owner/viewer profiles, reciprocal blocks, friendship orientation and follower direction for the supplied viewer.
- Confirmed a source-level migration replacement conflict. `20261202094941_nexo_stories_internal_visibility_helper.sql` revokes authenticated execution and explicitly describes the helper as internal; later `20261205122651_20261205161000_nexo_story_visibility_grants.sql` re-grants authenticated EXECUTE on that helper and the separate Storage path predicate. The grant reopens a potential arbitrary-viewer story-audience oracle.
- Traced the profile-album helpers: all four are SECURITY DEFINER with empty search_path and authenticated grants. The album visibility helper is used by SECURITY DEFINER album/featured-item callers; upload/view/delete path predicates are used by Storage policies. Their hardening must distinguish internal RPC helpers from policy-required execution.
- Updated the semantic dependency review, README and isolated acceptance requirements. No corrective migration, ACL mutation or production action was performed.
- **Verification:** source inspection and exact-name repository search only. No SQL/Python test, disposable PostgreSQL replay, PostgREST request or Storage API test ran. Milestone remains OPEN.
- **Next target:** expand the ACL/caller inventory to other public SECURITY DEFINER policy predicates and build a migration-ordered acceptance manifest covering the profile-lock, story-audience, comment-media and profile-album helper families.


## 26 December 2026 — Policy-helper ACL acceptance manifest and source guard

- Added `docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md` with a family-by-family inventory and ordered acceptance plan for profile-lock, story-audience, story Storage, comment-media Storage and profile-album helpers. It specifies migration-order gates, final catalog/ACL assertions, two-account authorization cases, Storage policy checks, and success/failure cleanup.
- Added `ci/test_policy_helper_acl_source.py` with six static regression checks for the story internal revoke followed by authenticated re-grant, arbitrary-viewer SECURITY DEFINER definition, profile-lock migration/invariant mismatch, comment-media helper-to-policy grants, profile-album helper grants/policy linkage and featured-item replacement linkage.
- Updated `.github/workflows/isolated-database-validation.yml` to run the source guard. The workflow still needs an actual runner allocation and execution; no test pass is claimed here.
- **Verification:** fetched and verified the new manifest, test source and workflow wiring on main. Python test execution, disposable PostgreSQL replay, PostgREST and Storage API runtime tests were not performed. Existing hosted PostgreSQL jobs have failed before runner allocation; disposable Data API quota restriction and migration baseline provenance blockers remain.
- **Safety:** no corrective migration/ACL applied, no production DB or live data touched, no APK build/release, billing/quota change or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** obtain a successful run of the new static source guard and then continue the migration-replacement audit beyond these four helper families; keep all runtime acceptance gates blocked until a real disposable PostgreSQL/Supabase-compatible environment is available.


### Workflow result for the policy-helper source guard (26 December 2026)

The push triggered `NEXO Isolated Database Validation` run **51908791738** on commit `d69d82a9a12c1a52988b8782312c80cc66d562df`. GitHub reports the job failed with `runner_id=0` and an empty steps array. The runner was never allocated, so the new Python source guard did not execute. This is an infrastructure/runner-allocation failure, not a test failure and not a passing check. The subsequent documentation commits are later than the workflow's tested SHA and have no workflow run recorded yet.


## 26 December 2026 — Legacy-feed RPC acceptance plan and source guard

- Re-read the complete tracked-only `20261201120000_posts_foundation.sql` and confirmed its legacy `nexo_posts_get_feed(integer,integer)` SECURITY DEFINER body filters by the post's own audience and basic friendship/follower relationships, but does not call the later shared `nexo_posts_can_view_post(uuid)` helper or check `user_blocks`.
- The migration grants EXECUTE to authenticated. The existing remediation report records profile-lock and block privacy gaps and confirms the current Android Home uses the cursor feed, while older installed clients remain a compatibility consideration.
- Added `docs/LEGACY_FEED_RPC_ACCEPTANCE.md` with a migration-order gate and 12 synthetic two-account acceptance cases covering profile lock, reciprocal blocks, audience direction, shared-source visibility, own posts, deleted posts, function contract and cleanup.
- Extended `ci/test_policy_helper_acl_source.py` with a static assertion that keeps the source-level gap visible and prevents treating the held foundation as ready for replay/remediation.
- **Verification:** GitHub main source inspection and repository writes only. The new Python guard has not yet been executed. The tracked foundation's migration provenance remains unresolved; no corrective migration or ACL change was made. The GitHub Actions retry is pending.
- **Safety:** production DB/live data untouched; no quota/billing changes, APK build/release or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.


### CI retry and source-guard correction (26 December 2026)

- Retried workflow run 51908791738 (attempt 2); GitHub again failed before allocating a runner (runner_id=0, no steps).
- The new run 51909023545 for the legacy-feed guard also failed before runner allocation (runner_id=0, empty steps). Neither run executed Python or PostgreSQL tests.
- During source inspection, corrected an over-escaped regular-expression in the new legacy-feed guard before accepting its result. The corrected source is now on main; workflow run 51909052821 for commit a3e602179b43aceb2d383ab43a3cb93243968d6d also failed before runner allocation (runner_id=0, empty steps); the corrected source guard therefore remains unexecuted.
- These failures remain hosted-runner allocation failures, not test failures or passes. The milestone remains OPEN.


## 26 December 2026 — First disposable PostgreSQL runtime evidence

- Bypassed repeated GitHub runner-allocation failures without weakening the loopback-only Python runner safety guards. Used direct SQL execution on the existing non-production `NEXO-Isolated-DB-Validation` project's PostgreSQL 17.12 engine.
- Executed the friend/group push fixture, source-derived notification writer overloads and push enqueue helper, pending friend/group migration, and full assertion SQL in a dedicated schema inside an explicit transaction ending in ROLLBACK. All 12 assertion groups completed without a PostgreSQL exception, including the offline Vault/HTTP checks.
- Executed the legacy-feed privacy fixture, source-derived profile-lock and shared-visibility helpers (including the checked-in runner's profile-lock guard insertion), candidate forward migration and full assertion SQL in a separate dedicated schema/transaction. All 8 assertion groups completed without a PostgreSQL exception.
- Isolation: namespace-qualified all fixture objects into temporary test schemas; used a schema-local Auth `uid()` shim for the legacy-feed suite. A post-run catalog query showed zero residual test schemas, unchanged 46 user tables and zero `public` tables. The first failed friend/group attempt left no schema behind; the corrected rerun recreated the same schema and passed.
- Added `docs/DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md` with reproducibility method, exact source inputs, test coverage and evidence limits.
- **Evidence boundary:** these are real PostgreSQL 17.12 SQL fixture/assertion executions, but not the original loopback Python/psql runners or full Supabase Auth/JWT/PostgREST/Storage/Realtime integration. The database-free Python source regression suite and full migration replay remain unexecuted. No production DB, live data, quota/billing, APK or release was touched. Milestone remains OPEN.


## 26 December 2026 — Conversation-member RLS helper exposure candidate

- Source review identified `nexo_messaging_can_view_conversation_member(uuid,uuid)` in `20261202104816_nexo_broadcast_channels.sql` as an authenticated-callable SECURITY DEFINER helper used only by the `conversation_members` SELECT policy. Its caller-selected target-user argument allows a direct public RPC caller to probe whether a target is an active member of a known conversation, subject to the caller's own active membership and channel-specific restrictions.
- Recorded the safe remediation boundary in the semantic dependency review and policy-helper acceptance manifest: move the policy-only helper to an unexposed schema and rewrite the policy together after migration replay; preserve RLS execution privileges. No blind grant revoke or migration was applied.
- **Verification:** GitHub source inspection and exact-name repository search only. The Python source guard and PostgreSQL/PostgREST/two-account acceptance remain unexecuted. No production DB/live data, quota/billing, APK or release changes; milestone remains OPEN.
- **Next target:** continue the SECURITY DEFINER policy/trigger caller inventory, prioritizing authenticated-callable helpers that accept caller-selected identity or object identifiers.


## 26 December 2026 — Follow-list profile-lock enforcement review

- Found a potential privacy inconsistency: the profile-lock migration patches `nexo_get_member_friends` but does not patch `nexo_get_member_follow_list`. The latter remains an authenticated SECURITY DEFINER RPC with its own friend-list audience and reciprocal-block checks, but no profile-lock helper call in the inspected definition.
- Documented the finding, impact hypothesis, and migration-gated remediation/acceptance plan in the semantic dependency review and policy-helper manifest.
- **Verification:** GitHub source inspection and exact-name repository search only; no SQL/Python/PostgREST/two-account runtime test. No production DB/live data, quota, APK or release changes. Milestone remains OPEN.
- **Next target:** add a static regression guard for this known source-level gap and continue checking adjacent profile, friend, follow and presence privacy paths.


## 26 December 2026 — Follow-list profile-lock gap reproduced on disposable PostgreSQL

- Re-fetched the current follow-list RPC and profile-lock enforcement migration from GitHub `main`. Confirmed the current follow-list definition checks active target, friend-list audience, friendship/custom audience, reciprocal blocks and listed-member field redaction, but does not call the profile-lock helper. The profile-lock migration patches the friends-list RPC only.
- Checked the existing non-production `NEXO-Isolated-DB-Validation` project: ACTIVE_HEALTHY, PostgreSQL 17.12. The public schema contained no NEXO application tables or follow-list RPC, so the test was run only in a new isolated schema and did not rely on or modify an application schema.
- Executed a transaction-scoped, synthetic two-account-plus-listed-member fixture using a schema-qualified source-derived copy of the current follow-list RPC and source-derived profile-lock helper. Synthetic viewer A was not friends with locked target B; third user C supplied one follower and one following relation.
- **Runtime result:** profile-lock helper denied A/B; current follow-list RPC returned C for both `followers` and `following` when B's independent list visibility was public. Eligible A-B friendship allowed access, and an A-B block caused the RPC to reject access. The SQL transaction completed without assertion exceptions and ended with ROLLBACK.
- **Cleanup result:** post-run catalog query confirmed no residual test schema, zero application tables in public, and `public.profiles` remained absent.
- Updated the semantic dependency review, policy-helper acceptance manifest and README with the runtime evidence and boundaries.
- **Evidence limits:** source-derived function logic in a synthetic PostgreSQL schema only; not the original loopback runner, full ordered migration replay, PostgREST API integration, or proof of the production deployed function. The Data API quota restriction, Python runner execution and authoritative baseline provenance blockers remain.
- **Safety:** no production database, live data, credentials, migrations, ACLs, billing/quota settings, APK, release or branches changed.
- **Milestone:** Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** turn this successful ad hoc reproduction into reusable fixture/assertion files; cover public/friends/custom visibility, both directions, inactive target, reciprocal blocks, listed-user redaction and cleanup. Then design a forward-only candidate replacement for disposable replay only; do not apply it to production.


## 26 December 2026 — Reusable follow-list acceptance fixture draft

- Added `ci/postgres/follow_list_profile_lock_fixture.sql` and `ci/postgres/follow_list_profile_lock_assertions.sql` as a disposable-database test draft. It uses synthetic accounts and source migration `20261202085012_nexo_member_follow_list_view.sql`, with planned coverage for locked-target access, both list directions, friendship, friends/custom audience gates, reciprocal blocks, inactive target, listed-user field redaction and disposable teardown.
- Attempted execution against the existing isolated PostgreSQL 17.12 project with all objects redirected into a transaction-scoped test schema and explicit ROLLBACK. The broader assertion script did **not** pass: the source RPC raised `Member follow list is unavailable` during the initial expected-public-list case. The precise mismatch remains unresolved; no passing result is claimed for this draft.
- The narrower ad hoc two-account reproduction documented above remains separate evidence and was not invalidated by this broader harness issue.
- Deliberately withheld workflow wiring until the fixture is corrected and passes. The CI workflow was left unchanged apart from reverting the temporary, unverified test step.
- **Safety:** disposable project only; failed transaction rolled back; no production DB/live data, migration ledger, production ACL, quota/billing, APK, release or branch changes.
- **Next target:** isolate why the source migration fixture denies the public list in the reusable harness (compare claim scope, inserted target/privacy row and function execution context), correct the fixture, then rerun all assertions before wiring it into CI.


### 26 December 2026 — Follow-list reusable fixture audience-denial correction

- Root cause identified: the RPC raises the generic `Member follow list is unavailable.` exception when a viewer fails the friends-only or custom-audience gate; the draft incorrectly expected an empty result set for those denied requests.
- Corrected both negative audience assertions to require that exact denial exception and to fail if access unexpectedly succeeds or a different exception is raised. Existing positive custom-audience, friendship, reciprocal-block, inactive-target, redaction and both-direction cases remain unchanged.
- **Runtime verification:** executed the complete transformed fixture, source migration and corrected assertion block against the isolated Supabase PostgreSQL 17.12 project in a transaction-scoped schema, with synthetic identities and explicit `ROLLBACK`. The full assertion block completed without PostgreSQL exception. This validates the SQL logic in the disposable namespace, not a full ordered migration replay or PostgREST/Auth/Storage/Realtime integration.
- The test was not yet wired into GitHub Actions; runner allocation remains a separate blocker. The reusable fixture is now runtime-passed at the SQL-assertion level, pending making its environment setup compatible with Supabase's pre-existing `auth` schema and wiring it into CI only after native runner execution is available.
- No production schema/data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Milestone remains OPEN.


### 26 December 2026 — Forward-only follow-list profile-lock candidate validated in isolation

- Added tracked candidate migration `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`. It patches the existing `nexo_get_member_follow_list(uuid,text,integer,integer)` definition at the active-target validation boundary to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and raise the existing generic unavailable error when the locked profile is not viewable.
- The candidate preserves the RPC signature/return shape, pagination, friend-list visibility and custom-audience rules, reciprocal-block checks, listed-user field redaction, SECURITY DEFINER/search_path attributes and existing ACLs by using `CREATE OR REPLACE` through `pg_get_functiondef`. It fails closed if the expected source anchor is absent and safely no-ops if the gate is already present.
- Updated the reusable follow-list assertions: locked non-friends must be denied for both followers and following; eligible friends retain access. The other audience, block, inactive-target and redaction assertions remain in place.
- **Disposable PostgreSQL 17.12 runtime:** executed the fixture, original function migration, candidate migration twice, catalog/ACL assertions, and complete follow-list acceptance block in one transaction-scoped schema. All completed without exception; the second migration application verified idempotent no-op behavior. Catalog checks confirmed the helper gate exists, authenticated EXECUTE remains granted, and anon EXECUTE remains denied. Explicit ROLLBACK completed.
- **Scope limits:** the test used schema-qualified adaptation because the disposable Supabase project already owns its `auth` schema; the reusable fixture still needs a native fresh-PostgreSQL runner path and CI execution. This is focused SQL runtime evidence, not authoritative full migration replay, PostgREST/Auth integration, or production deployed-state evidence. The candidate is tracked source only; it has not been applied to production or added to any migration ledger.
- **Safety:** no production DB/live data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Isolated Database Validation and Migration Readiness remains OPEN.


### 26 December 2026 — Follow-list acceptance wired into isolated CI

- Added a dedicated ephemeral `nexo_follow_list_test` PostgreSQL database to `.github/workflows/isolated-database-validation.yml` and a four-step psql sequence: fixture, original follow-list RPC migration, forward-only profile-lock candidate, and acceptance assertions. The workflow already triggers for SQL fixtures and Supabase migrations, so the candidate and test changes are covered.
- GitHub Actions run [#51](https://github.com/djashiq94/NEXO-Android/actions/runs/51914552498) failed before runner steps were allocated; the job returned `steps: null`. CI execution therefore remains blocked by runner provisioning and does not confirm or contradict the isolated PostgreSQL pass.
- The fixture is wired but has not yet run natively on GitHub-hosted PostgreSQL. Its successful runtime evidence remains the schema-adapted PostgreSQL 17.12 execution recorded above. Milestone remains OPEN.


## 26 December 2026 — Posts foundation provenance investigation

- Re-fetched `20261201120000_posts_foundation.sql` from GitHub `main` and inspected its introducing commit `a5b0127273f1788e76589a774f78f5454b913650` (1 December 2026 10:16:43 UTC). That commit adds only the foundation migration file. Repository PR/code searches did not surface a deployment record or authoritative baseline artifact; these negative searches are not proof that no external record exists.
- Confirmed a migration-order conflict: `20261201102602_nexo_posts_comments_read.sql` sorts before the foundation while referencing its tables, and `20261205100949_nexo_post_background_styles.sql` depends on both `public.posts` and `public.nexo_posts_create(text,text)`. The foundation also assumes Auth and social base objects, including `auth.users`, `auth.uid()`, `profiles`, `friendships` and `user_follows`.
- Added `docs/POSTS_FOUNDATION_PROVENANCE.md` with evidence classification, consumer dependencies, replay gates and the next base-schema provenance target. No timestamp/ledger fabrication, migration replay, production access, live-data operation, quota change, APK build or release occurred.
- **Verification:** GitHub main source/commit inspection only. No SQL runtime or full replay was executed. Focused legacy-feed PostgreSQL evidence documented elsewhere remains distinct from foundation provenance or ordered replay evidence. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** establish authoritative sanitized provenance for the pre-migration base schema (`profiles`, `friendships`, `user_follows`) and Auth prerequisites; continue the dependency matrix if no safe artifact is available.


## 26 December 2026 — Pre-history base schema provenance matrix

- Rechecked the complete tracked `supabase/migrations/` directory (117 SQL files) and inspected the earliest mapped consumers plus block/member friend/follow-list migrations. The first mapped migration (`20261201102602_nexo_posts_comments_read.sql`) already reads `profiles`, `friendships`, and `user_follows`; the next presence migration also assumes `profile_privacy`. The block foundation creates `user_blocks` but assumes profiles, friendships, friend requests and follows already exist.
- Cross-checked `docs/BACKEND_MIGRATION_PLAN.md`, the existing posts bootstrap inventory, `legacy_feed_privacy_fixture.sql`, the friend/group fixture, and `appwrite/schema/profile-tables.json`. The plan records missing original base DDL; fixtures are deliberately minimal; Appwrite schema is a target slice derived from Android models/fixtures/audit notes. None is authoritative Supabase base DDL.
- Added `docs/BASE_SCHEMA_PROVENANCE_MATRIX.md` with source-confirmed minimum field dependencies, unknown DDL/constraint/security details, Auth object/role requirements, Storage/PostgREST/Realtime/Cron/Vault/pg_net integration boundaries, and the exact approved evidence needed before full replay.
- **Verification:** GitHub main source/file inventory inspection only. No SQL parse or runtime, Auth/PostgREST/Storage/Realtime integration, migration replay, production catalog query or export was performed. Synthetic fixtures remain limited to their documented assertions. No production database/live data, migration ledger, quota/billing setting, APK or release was changed; no branch was created. Milestone remains OPEN.
- **Next target:** continue the migration-by-migration platform prerequisite map, separating SQL-only fixtureable behavior from Auth/PostgREST/Storage/Realtime/Cron/Vault/pg_net behavior that requires a genuine compatible disposable stack. Keep full replay blocked until the authoritative base artifact is supplied through an approved route.


## 26 December 2026 — Migration-by-migration platform prerequisite matrix

- Reconciled the tracked SQL inventory as 117 sources: 112 ledger-mapped migrations, four tracked-only candidates (posts foundation, friend/group push, legacy-feed privacy hardening, and follow-list profile-lock enforcement), and one forward-only MFA internal-function hardening migration.
- Extended docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md with migration-level effective prerequisites and inherited call-chain requirements. The new overlay separates direct source references from dependencies inherited through Auth-aware RPCs, Storage policies, notification enqueue helpers, Realtime authorization, Vault/Cron/pg_net workers and PostgREST pre-request hooks.
- Added source-specific classification for all four tracked-only candidates and the MFA hardening source. The friend/group candidate's lack of direct Vault/pg_net tokens is not independence: its replacement trigger functions call the shared push enqueue helper, which reads Vault and queues pg_net work.
- Added execution-layer mapping: PostgreSQL 17.12 fixtures can validate bounded SQL/trigger/helper/catalog behavior; full Supabase-compatible Auth + PostgREST, Storage API, Realtime clients, and scheduled Vault/pg_net execution each require separate runtime acceptance. The existing isolated project's catalog preflight is not service behavior evidence.
- Updated docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with final-definition/replacement rules and remaining untraced edges. The semantic graph is improved but not claimed exhaustive; dynamic SQL, all final policy/trigger bindings, schema exposure and extension configuration remain to audit.
- Verification: source files were fetched from GitHub main and classified; this documentation change did not execute SQL, PostgreSQL, Auth, PostgREST, Storage, Realtime, Cron, Vault or pg_net. Existing bounded PostgreSQL 17.12 evidence remains separately documented. No Python suite or full migration replay was run.
- Blockers: authoritative pre-history social schema DDL and matching ledger provenance remain missing; posts-foundation deployment provenance remains unresolved; isolated Data API remains HTTP 402 exceed_storage_size_quota; GitHub Actions runner allocation remains unavailable. No quota/billing adjustment or remote URL guard relaxation was made.
- Safety: production database/live data and secrets untouched; no migration ledger edits, APK build, release or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- Next target: resolve the execution-environment blocker without changing quotas, then run the next available isolated platform gate (Auth/PostgREST first); if unavailable, complete the remaining source-level trigger/policy and extension-configuration edges without overstating runtime status.


## 26 December 2026 — Separate-account Supabase destination readiness and migration inventory

- Revalidated the Opu connection against the distinct destination organization `xzxvwxnguftennvkooxv` and destination project `jkulhszqwgfuyqnqhnes`. Project is ACTIVE_HEALTHY, PostgreSQL 17.12.0.012, region `ap-northeast-1` (Tokyo). Corrected the region distinction: the separate validation project `bltdihxanlahiqbzquvc` is in Mumbai; the new destination is Tokyo.
- Ran read-only destination checks for all-schema tables, extensions, project migration ledger, Edge Functions, Storage bucket/object metadata, Auth user count, Vault metadata, Realtime publication membership, roles, event triggers, PostgREST pre-request configuration and Security/Performance/Health advisors.
- Destination is an empty NEXO application shell: no public application relations, no project migration entries, no deployed Edge Functions, no Storage buckets/objects, no Auth users, no Vault secret metadata, and no Realtime publication table membership. Supabase-managed Auth/Storage/Realtime/Vault schemas and core roles are present.
- Installed extensions: `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements`, `supabase_vault`. `pg_cron` 1.6.4 and `pg_net` 0.20.4 are available but not installed. `pgrst.db_pre_request` is absent from the database setting and authenticator role config.
- Security advisor returned two warnings for anon/authenticated EXECUTE grants on `public.rls_auto_enable()`. Catalog inspection confirms the active `ensure_rls` DDL event trigger calls this SECURITY DEFINER function. It was left untouched pending platform-safe ACL review. Performance and health advisors returned no findings; all three advisor check categories reported complete.
- Reconciled source inventory against the current repository checkpoint: 117 SQL sources, 112 mapped migration identities, four tracked-only candidates, one forward-only MFA hardening candidate, eight Edge Function entrypoints and seven source-referenced Storage bucket IDs. The historical Edge Function deployment audit is dated 7 December and is not treated as a fresh live source-project check.
- Created `docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md` with destination findings, source migration/function/bucket inventory, platform dependency map, explicit evidence boundaries and staged migration sequence.
- **Verification:** read-only catalog/source inspection only. No migration, DDL, extension install, bucket creation, function deployment, secret write, data export/import, production query/write, Android endpoint change, APK build, release or test run occurred. Original production project remained untouched.
- **Blockers:** authoritative pre-history DDL for social/profile foundation remains missing; posts-foundation deployment provenance remains unresolved; Auth provider/JWT settings, Storage service settings, Realtime service delivery, Edge Function secrets and network integrations are not exposed by the available connector and remain unverified. Destination is not ready for replay or cutover.
- **Next target:** recover the approved sanitized pre-history schema-only artifact and matching migration-history evidence; reconcile all held/forward-only sources and produce a deterministic ordered replay manifest before applying anything to the destination.


## 26 December 2026 — Destination recheck and APK transfer exclusion

- Rechecked original production project metadata and the distinct destination project. The destination remains ACTIVE_HEALTHY (PostgreSQL 17.12.0.012, Tokyo); the original project remains ACTIVE_HEALTHY.
- Destination public schema inventory returned no NEXO application tables; destination project migration ledger is empty; no Edge Functions are deployed. The destination extension inventory shows plpgsql, pgcrypto, uuid-ossp, pg_stat_statements and supabase_vault installed; pg_cron and pg_net are available but not installed. No destination configuration was changed.
- Read-only source public-schema inventory returned the existing NEXO application table names and row-count metadata. No source row contents were exported or changed.
- GitHub Actions artifact inventory returned zero artifacts; GitHub Releases returned an empty list. This does not establish source Storage bucket contents.
- Inspected ci/cleanup_old_update_apks.py and ci/cleanup_old_update_apks_s3.py. Both target the original production project, assume 316 APK objects and hard-code four exact keeper filenames. Neither script was executed. Their inventory is not accepted as current without a fresh Storage listing.
- Recorded the APK migration rule: copy no historical APK archive; allow at most the four newest release-manifest-verified eligible APK files into the destination. Verify version, ABI, checksum and signing identity; if fewer than four are eligible, copy fewer. Do not delete source APKs as part of migration.
- Updated docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md and README.md with the retention boundary.
- **Verification:** read-only Supabase metadata/catalog checks and GitHub repository/artifact/release inspection. No APK was built, copied or deleted. No production data was exported or modified; no destination writes, migration replay, secret change, quota/billing change, Android endpoint switch, release or branch creation occurred.
- **Blockers:** authoritative pre-history DDL for social/profile foundations remains missing; posts-foundation deployment provenance remains unresolved; destination Auth/Storage/Realtime service configuration and function secrets remain unverified.
- **Milestone:** Cross-account Supabase migration readiness remains OPEN; destination is not ready for replay or cutover.
- **Next target:** recover an approved sanitized schema-only baseline and matching migration-history evidence, then generate a deterministic ordered replay manifest. Keep the original production backend untouched and exclude historical APK archives.


# Source: README.md



### 26 December 2026 — Semantic dependency graph extended

- Extended [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) with source-traced story audience/media authorization and session-revocation/MFA request chains.
- Story access transitively depends on owner/viewer profile status, reciprocal blocks, friendship orientation, follower direction, and Storage object owner/size metadata. Story feed and Storage path authorization share the audience helper.
- Session revocation depends on signed JWT session_id plus live auth.sessions state, and mutates device registration and security-event records. The final pre-request hook is later moved into the private schema; migration-order review must use the final function definition.
- These are source-level findings only. No PostgreSQL suite, Auth API, Storage API, Realtime, cron or worker runtime test was executed. The semantic graph remains partial and the milestone remains OPEN.


### 26 December 2026 — Notification dependency graph extended

- Traced notification producer chains from friend requests, messages, group invitations, post reactions/comments, follows, mentions, story views, missed calls, birthdays and system announcements into the shared inbox writer and push queue.
- Identified a migration-replacement dependency: the later push-block-guard migration gates push enqueue on a successful inbox-writer result, correcting the earlier friend-accept/reaction/comment definitions.
- Traced the member_notifications audit trigger to the metadata-only diagnostic audit function. The semantic review records dynamic trigger installation timing and runtime assertions still required.
- Source review only; no PostgreSQL or platform runtime test was executed. Milestone remains OPEN.


### 26 December 2026 — Profile-lock helper privilege dependency

- Added a source-traced security dependency finding for `nexo_profile_lock_blocks_view(uuid,uuid)`: its authenticated EXECUTE grant exposes a caller-selected viewer UUID parameter, while eight postgres-owned SECURITY DEFINER functions depend on it internally.
- The existing SQL invariant records the intended narrow ACL (deny direct authenticated/anon EXECUTE; retain service_role and all eight owner-context callers). No corrective migration was added because migration provenance/replay remains unresolved.
- Treat as source-confirmed, runtime-unverified, and remediation-gated. Do not change production ACLs until isolated replay and two-account validation are available.


### 26 December 2026 — Comment-media Storage policy helper review

- Traced the three comment-media SECURITY DEFINER predicates used by Storage INSERT/SELECT/DELETE policies. All are authenticated-callable in the public schema, and exact-name source search found no callers outside those policies.
- Recorded the narrow direct-RPC/path-oracle hardening candidate and a safe migration direction: move policy-only helpers to the unexposed private schema only with policy rewrites and preserved Storage-policy role privileges.
- Source review only; no SQL, PostgreSQL, PostgREST or Storage API runtime test was executed. No migration or ACL was changed; milestone remains OPEN.


### 26 December 2026 — Story and profile-album helper grant review

- Found a migration replacement conflict: the story internal-visibility migration revokes authenticated execution on the arbitrary-viewer story predicate, but a later grant migration restores it. The SECURITY DEFINER helper accepts a caller-supplied viewer UUID without binding it to the caller, creating a potential story-audience relationship oracle.
- Traced profile-album SECURITY DEFINER visibility and Storage-policy predicates; their authenticated grants also create direct public-schema RPC candidates, with policy execution requiring a coordinated private-schema/policy rewrite rather than a blind revoke.
- Added source evidence, migration ordering and isolated acceptance requirements to the semantic dependency review. No ACL/migration changes or runtime tests were performed; milestone remains OPEN.


### 26 December 2026 — Policy-helper ACL acceptance manifest

- Added [Policy-helper ACL and Isolated Acceptance Manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md), consolidating the profile-lock, story-audience, comment-media and profile-album helper families into an ordered catalog/ACL, two-account, Storage-policy and cleanup acceptance plan.
- Added `ci/test_policy_helper_acl_source.py` to detect the known story internal-revoke/later-grant regression, profile-lock source/invariant mismatch, and comment-media/profile-album helper-to-policy source linkage.
- Wired the source regression test into the isolated database validation workflow. This is a source-level guard, not a PostgreSQL runtime test or proof of deployed ACLs.
- The manifest explicitly keeps remediation gated on authoritative migration baseline reconciliation and disposable replay. No corrective migration or production change was made; milestone remains OPEN.


### 26 December 2026 — Legacy-feed RPC acceptance guard

- Added [Legacy-feed RPC isolated acceptance plan](docs/LEGACY_FEED_RPC_ACCEPTANCE.md) for the authenticated SECURITY DEFINER legacy offset-feed endpoint.
- Extended the policy-helper source regression suite to make the tracked foundation's missing shared-visibility/block checks explicit and keep remediation gated on migration-history reconciliation and disposable replay.
- This guard documents a known source-level gap; it is not a runtime test or evidence of the deployed function body. No migration, ACL, production database or live data was changed. Milestone remains OPEN.


### 26 December 2026 — Disposable PostgreSQL runtime evidence

- Executed the focused friend/group push and legacy-feed privacy SQL fixtures, source-derived helper functions, candidate migrations and assertion blocks against the existing isolated Supabase PostgreSQL 17.12 engine in separate namespace-isolated transactions with explicit rollback.
- Friend/group: all 12 assertion groups completed without exception. Legacy-feed: all 8 assertion groups completed without exception. Post-run catalog checks found no residual test schemas and confirmed the pre-existing user-table count remained 46.
- This is actual focused PostgreSQL SQL runtime evidence, not execution of the original Python/psql loopback runners or full Supabase platform integration. See [Disposable PostgreSQL execution evidence](docs/DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md). The Python source guard, full migration replay and Auth/JWT/PostgREST/Storage/Realtime gates remain open.


### 26 December 2026 — Conversation-member policy helper exposure review

- Traced `nexo_messaging_can_view_conversation_member(uuid,uuid)` from its SECURITY DEFINER definition and authenticated grant to the `conversation_members` SELECT RLS policy. The helper accepts a caller-selected target user and returns membership visibility after confirming the caller belongs to the conversation.
- Exact-name source search found no other caller. This creates a potential direct PostgREST membership-probing endpoint because the helper is in exposed `public`; the RLS policy itself still needs the predicate, so a blind revoke is unsafe.
- Recorded a migration-gated remediation direction: relocate the helper to an unexposed schema, rewrite the policy in the same forward migration, preserve the role/schema privileges needed for RLS, and verify the public RPC is unavailable.
- **Verification:** GitHub source inspection and exact-name search only. No Python/SQL test, disposable PostgreSQL replay, PostgREST request or two-account runtime test was executed. No ACL/migration/production resource changed. Milestone remains OPEN.


### 26 December 2026 — Member follow-list profile-lock gap

- Compared `nexo_get_member_friends` with `nexo_get_member_follow_list` and traced both Android RPC callers. The profile-lock enforcement migration patches the friends-list RPC to call `nexo_profile_lock_blocks_view`, but no corresponding patch was found for the follow-list RPC.
- Recorded a potential inconsistency: follower/following lists may remain readable for a locked target when the independent friend-list visibility setting permits access. This is source evidence only, not a demonstrated live disclosure.
- Recommended a forward-only replacement after baseline reconciliation, preserving RPC signature, audience logic, reciprocal blocks and field redaction; added isolated acceptance requirements for both list directions.
- **Verification:** source inspection and exact-name repository search only. No Python suite, SQL runtime, PostgREST or two-account acceptance executed. No production changes.


### 26 December 2026 — Follow-list profile-lock gap reproduced in disposable PostgreSQL

- A transaction-scoped synthetic PostgreSQL 17.12 test reproduced the suspected gap: a non-friend viewer was blocked by the profile-lock helper but received rows from both the locked target's followers and following RPC paths when list visibility was public.
- Eligible friendship preserved access and a reciprocal block denied it. The transaction rolled back; post-run catalog checks found no residual fixture schema and no application tables or data in the isolated project's public schema.
- Evidence and limitations are recorded in [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) and [Policy-helper ACL and Isolated Acceptance Manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md). This is isolated function-logic evidence, not a full migration replay, PostgREST test or proof of production deployed behavior.
- Do not apply a production fix until migration baseline reconciliation and full disposable replay are complete. Milestone remains OPEN.


### 26 December 2026 — Follow-list regression fixture draft

- Added draft disposable PostgreSQL fixture/assertion files under `ci/postgres/follow_list_profile_lock_*`. They are intended to cover locked-target access, both list directions, audience gates, blocks, inactive targets and field redaction.
- The broader draft did not yet pass its first isolated execution; its expected-public-list case unexpectedly received `Member follow list is unavailable`. It is intentionally not wired into CI until corrected and rerun successfully. See [the policy-helper acceptance manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md).
- The earlier narrow PostgreSQL reproduction remains documented independently. No production changes were made; milestone remains OPEN.


### 26 December 2026 — Follow-list reusable fixture audience-denial correction

- Root cause identified: the RPC raises the generic `Member follow list is unavailable.` exception when a viewer fails the friends-only or custom-audience gate; the draft incorrectly expected an empty result set for those denied requests.
- Corrected both negative audience assertions to require that exact denial exception and to fail if access unexpectedly succeeds or a different exception is raised. Existing positive custom-audience, friendship, reciprocal-block, inactive-target, redaction and both-direction cases remain unchanged.
- **Runtime verification:** executed the complete transformed fixture, source migration and corrected assertion block against the isolated Supabase PostgreSQL 17.12 project in a transaction-scoped schema, with synthetic identities and explicit `ROLLBACK`. The full assertion block completed without PostgreSQL exception. This validates the SQL logic in the disposable namespace, not a full ordered migration replay or PostgREST/Auth/Storage/Realtime integration.
- The test was not yet wired into GitHub Actions; runner allocation remains a separate blocker. The reusable fixture is now runtime-passed at the SQL-assertion level, pending making its environment setup compatible with Supabase's pre-existing `auth` schema and wiring it into CI only after native runner execution is available.
- No production schema/data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Milestone remains OPEN.


### 26 December 2026 — Forward-only follow-list profile-lock candidate validated in isolation

- Added tracked candidate migration `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`. It patches the existing `nexo_get_member_follow_list(uuid,text,integer,integer)` definition at the active-target validation boundary to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and raise the existing generic unavailable error when the locked profile is not viewable.
- The candidate preserves the RPC signature/return shape, pagination, friend-list visibility and custom-audience rules, reciprocal-block checks, listed-user field redaction, SECURITY DEFINER/search_path attributes and existing ACLs by using `CREATE OR REPLACE` through `pg_get_functiondef`. It fails closed if the expected source anchor is absent and safely no-ops if the gate is already present.
- Updated the reusable follow-list assertions: locked non-friends must be denied for both followers and following; eligible friends retain access. The other audience, block, inactive-target and redaction assertions remain in place.
- **Disposable PostgreSQL 17.12 runtime:** executed the fixture, original function migration, candidate migration twice, catalog/ACL assertions, and complete follow-list acceptance block in one transaction-scoped schema. All completed without exception; the second migration application verified idempotent no-op behavior. Catalog checks confirmed the helper gate exists, authenticated EXECUTE remains granted, and anon EXECUTE remains denied. Explicit ROLLBACK completed.
- **Scope limits:** the test used schema-qualified adaptation because the disposable Supabase project already owns its `auth` schema; the reusable fixture still needs a native fresh-PostgreSQL runner path and CI execution. This is focused SQL runtime evidence, not authoritative full migration replay, PostgREST/Auth integration, or production deployed-state evidence. The candidate is tracked source only; it has not been applied to production or added to any migration ledger.
- **Safety:** no production DB/live data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Isolated Database Validation and Migration Readiness remains OPEN.


### 26 December 2026 — Follow-list acceptance wired into isolated CI

- Added a dedicated ephemeral `nexo_follow_list_test` PostgreSQL database to `.github/workflows/isolated-database-validation.yml` and a four-step psql sequence: fixture, original follow-list RPC migration, forward-only profile-lock candidate, and acceptance assertions. The workflow already triggers for SQL fixtures and Supabase migrations, so the candidate and test changes are covered.
- GitHub Actions run [#51](https://github.com/djashiq94/NEXO-Android/actions/runs/51914552498) failed before runner steps were allocated; the job returned `steps: null`. CI execution therefore remains blocked by runner provisioning and does not confirm or contradict the isolated PostgreSQL pass.
- The fixture is wired but has not yet run natively on GitHub-hosted PostgreSQL. Its successful runtime evidence remains the schema-adapted PostgreSQL 17.12 execution recorded above. Milestone remains OPEN.


### 26 December 2026 — Posts foundation provenance gate

- Recorded the repository provenance of `20261201120000_posts_foundation.sql`: introduced as a one-file commit, with no authoritative deployment artifact, migration-ledger evidence or base-schema dump established in the reviewed repository evidence.
- Mapped the timestamp inversion with the posts-comments read migration and the later background-style migration's table/function prerequisites. A tracked migration is not evidence that it was applied.
- Added [Posts foundation provenance and replay gate](docs/POSTS_FOUNDATION_PROVENANCE.md). The foundation remains held from ordered replay until an authoritative sanitized baseline and deployment/ledger provenance are reconciled. No migration ledger, production DB, live data, quota, APK or release was changed; milestone remains OPEN.


### 26 December 2026 — Pre-history base schema provenance matrix

- Consolidated the source-confirmed minimum dependencies for `profiles`, `friendships`, `user_follows`, `profile_privacy`, friend requests, and the Auth/Storage/PostgREST platform contracts. The earliest tracked migrations assume these objects already exist; the native runner excludes Auth/Storage/REST.
- Explicitly distinguished production DDL (not present as an authoritative artifact) from the synthetic legacy-feed/friend-group fixtures and the Appwrite target profile slice. None can be promoted into a production-equivalent baseline.
- Added [Pre-history base schema and Supabase platform provenance matrix](docs/BASE_SCHEMA_PROVENANCE_MATRIX.md). Full replay remains blocked pending an approved sanitized schema-only artifact, matching ledger snapshot and a compatible disposable platform stack. No production access/export or changes, quota changes, APK build or release occurred; milestone remains OPEN.


### 26 December 2026 — Migration-by-migration platform prerequisite classification

- Expanded docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md from the 112 mapped migration lexical inventory to a 117-source inventory: 112 ledger-mapped files, four tracked-only candidates and the forward-only MFA hardening source.
- Added migration-specific effective prerequisites for Auth/JWT/MFA/session, Storage, PostgREST, Realtime, Vault, Cron and pg_net, including inherited dependencies through notification enqueue, story visibility and Storage policy helpers.
- Explicitly separated focused PostgreSQL assertions from genuine platform API/service acceptance. The matrix does not claim a full transitive call graph or runtime compatibility; unresolved edges remain unverified.
- The isolated PostgreSQL 17.12 focused runs remain bounded evidence only. Auth/PostgREST is still blocked by the isolated Data API HTTP 402 quota response; Storage API, Realtime delivery and scheduled Vault/pg_net worker execution remain untested. Full replay remains blocked by missing authoritative pre-history DDL and posts-foundation provenance. No production, billing/quota, APK or release action occurred; milestone remains OPEN.


### 26 December 2026 — Separate-account Supabase destination readiness inventory

- Verified the separately connected destination organization `xzxvwxnguftennvkooxv` and project `jkulhszqwgfuyqnqhnes` on `main`. The destination is ACTIVE_HEALTHY on PostgreSQL 17.12.0.012 in `ap-northeast-1` (Tokyo); Mumbai is the separate `NEXO-Isolated-DB-Validation` project, not this destination.
- Read-only destination catalog preflight found no NEXO application relations, no project migrations, no deployed Edge Functions, no Storage buckets/objects, no Auth users and no Vault secret metadata. Core platform roles/schemas and the `supabase_realtime` publication exist, but no tables are members of that publication.
- Installed extensions are `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements` and `supabase_vault`. `pg_cron` 1.6.4 and `pg_net` 0.20.4 are available but not installed. The PostgREST pre-request hook is not configured. Security Advisor reports two EXECUTE-grant warnings for the `public.rls_auto_enable()` SECURITY DEFINER event-trigger handler; the active `ensure_rls` event trigger was preserved and no ACL change was made.
- Added [Cross-Account Supabase Migration — Destination Readiness and Source Inventory](docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md), covering the 117 SQL sources (112 mapped, four tracked-only candidates, one forward-only hardening candidate), eight Edge Function entrypoints, seven source-referenced Storage buckets, external integrations, platform gaps, and safe migration/cutover sequence.
- Full replay remains blocked by missing authoritative pre-history social schema DDL and unresolved posts-foundation deployment provenance. Destination Auth/Storage/Realtime/API settings and function secrets remain unverified where not exposed by the connector. No extension, migration, bucket, function, secret, user data, or Android configuration was changed. Original production was not queried or modified; no data export, APK build, or release occurred.
- **Next target:** recover the approved sanitized pre-history schema and matching migration-history evidence, then produce the ordered replay manifest. Keep destination platform preparation and synthetic service acceptance separate from any production data transfer.


### 26 December 2026 — Cross-account APK transfer boundary

- Confirmed the separate destination project is still an empty application shell: no public NEXO tables, project migration entries, or deployed Edge Functions. No APKs or other data were copied.
- GitHub Actions currently lists zero workflow artifacts and the repository Releases endpoint lists no releases/assets. These checks do not establish the current contents of the original Supabase update bucket.
- Recorded the owner's APK retention rule in the cross-account migration inventory: do not copy historical APK archives; allow at most the four newest eligible APKs after release-manifest, ABI, checksum and signing-identity verification. If fewer than four are eligible, retain fewer.
- Inspected the existing legacy cleanup scripts. They target the original production project and contain a hard-coded 316-object inventory and four fixed keeper paths; they were not run. Source APK deletion is separate from destination migration and remains unauthorized.
- Read-only source project table metadata was inspected for inventory context; no source rows were exported or modified. No destination writes, production data transfer, APK build, release or Android endpoint change occurred.
- **Next target:** recover authoritative pre-history schema and migration-ledger provenance; prepare the ordered replay manifest. Keep historical APKs out of the migration.


### 26 December 2026 — Facebook + Messenger product/UI/UX audit and development plan

- Completed a repository + active Supabase product audit focused on bringing NEXO to Facebook-class social discovery and Messenger-class communication quality.
- Confirmed the existing NEXO foundation already includes Feed/Discover, Friends, Groups, Stories, Reels/short video, Profiles, Notifications, Channels, Messenger, calls, QR contacts, privacy/security, moderation, media/album flows and a shared responsive Compose design system.
- Confirmed the active database contains 65 public tables, 277 public functions, 47 public policies, 80 public triggers, 173 public indexes and 129 foreign keys, with dedicated social, messaging, security, notification and media schema families.
- Identified major product gaps: Marketplace, Events, Live, Pages/business/creator identity, Memories, advanced discovery/Local/Explore, full post tagging/mentions/hashtags/check-ins, scheduled publishing, conversation polls/location sharing, richer message editing/forwarding/unsend, advanced creator analytics and a unified cross-domain search experience.
- Benchmarked current Meta product direction: cleaner/immersive Feed and search, prominent Reels/Friends/Marketplace/Profile navigation, streamlined Story/post creation, improved comments, Local/Explore surfaces, Messenger Communities and default personal-message end-to-end encryption. See the detailed audit for source references.
- UX direction: adopt familiar Facebook/Messenger interaction patterns rather than copying proprietary source code, assets, trademarks or a pixel-for-pixel visual identity. NEXO will retain its own visual language and use privacy, security, accessibility, reliability and low-bandwidth behavior as differentiators.
- Development sequence: (1) navigation/feed/composer foundation, (2) Messenger-quality inbox/chat/calls, (3) unified search/notifications/comments/profile, (4) Marketplace/Events/Live/Pages/Memories, (5) NEXO privacy/security/offline/low-bandwidth differentiation, and (6) full release/security/accessibility acceptance.
- Added [NEXO Facebook + Messenger Product Audit](docs/NEXO_FACEBOOK_MESSENGER_PRODUCT_AUDIT_20261226.md) with the feature matrix, database contract plan, UX architecture and phased roadmap.
- This audit did not modify production social feature schema or live user data.


# Source: appwrite/functions/nexo-profile-api/README.md

# NEXO Appwrite Profile API

Single authenticated Appwrite Function for the first NEXO profile migration slice.

## Deployed isolated Function

- Function ID: `nexo_profile_api`
- Deployment ID: `6b277c82052156bf3146`
- Runtime: Node.js 22
- Entrypoint: `src/main.js`
- Build command: `npm install`
- TablesDB: `nexo_main`
- Execution role: `users/verified`
- Ephemeral key scopes: `rows.read`, `rows.write`
- Function build status: `ready`
- Custom domains, events and schedules: disabled

The Function is deployed only in the isolated `NEXO-Migration-Test` Appwrite project. It does not connect to production Supabase.

## Routes

- `GET /health` — authenticated runtime health check.
- `POST /profile/provision` — idempotently creates the caller's three profile rows.
- `GET /profile/me` — reads only the caller's profile, private info and privacy settings.
- `PATCH /profile/me` — updates a strict profile field allowlist.
- `PATCH /profile/me/private` — updates a strict private-information allowlist.
- `GET /profile/me/privacy` — reads only the caller's privacy row.
- `PATCH /profile/me/privacy` — updates validated privacy choices.

The caller identity comes from Appwrite's execution headers and is verified by `Account.get()` using the injected user JWT. User IDs in request bodies are never accepted. The Function's ephemeral API key is limited to row reads and writes. Every created row receives an explicit empty permissions array (`$permissions: []`). Even the owner cannot access TablesDB directly from the client. Reads and writes must pass through this Function, which verifies the user JWT and takes the target user ID only from the verified account response. Unverified accounts are rejected.

Cross-member profile reads are deliberately disabled until Appwrite friendship, block, custom-audience and profile-lock checks have been migrated and tested. In particular, public profile settings are not enough to bypass block state or locked-profile behavior.

## Source and tests

The complete local source and test tree is archived in `source-and-tests.tar.gz`. Extract it into an empty directory:

```sh
tar -xzf source-and-tests.tar.gz -C .
npm install
npm test
npm run check
```

The archive includes `package.json`, `src/`, `test/`, and this README. It matches the source used for the deployment above.

Local verification on the current repository source: **16 tests passed**, and JavaScript syntax checks passed. The committed archive above contains the original 15-test bundle; the added two-identity isolation regression lives separately at `test/profile-isolation.test.js`. Copy that file into the extracted bundle's `test/` directory to reproduce the 16-test result.

The two-identity test uses mocked Appwrite services. It does not replace live two-account Appwrite integration tests. A live unauthenticated `GET /health` probe returned HTTP 401 as expected. No live test accounts or profile rows have been created in the evaluation project.


# Source: docs/ACTIONS_RUNNER_DIAGNOSTICS.md

# GitHub Actions Runner Startup Diagnostics

**Repository:** `djashiq94/NEXO-Android`  
**Observed:** 5 December 2026  
**Purpose:** Distinguish a GitHub-hosted runner allocation failure from a Gradle/Kotlin build failure.

## Observed NEXO failure signature

The following jobs were inspected through the GitHub Actions API:

| Run | Job | Runner label | Runner ID | Runner name | Steps | Duration (UTC) |
|---|---:|---|---:|---|---:|---|
| [#942](https://github.com/djashiq94/NEXO-Android/actions/runs/47486883799) | 145570469352 | `ubuntu-latest` | 0 | empty | 0 | 2 seconds |
| [#943](https://github.com/djashiq94/NEXO-Android/actions/runs/47487008632) | 145570870294 | `ubuntu-latest` | 0 | empty | 0 | 2 seconds |
| [#944](https://github.com/djashiq94/NEXO-Android/actions/runs/47487011969) | 145570881289 | `ubuntu-latest` | 0 | empty | 0 | 1 second |
| [#945](https://github.com/djashiq94/NEXO-Android/actions/runs/47488390624) | 145575254190 | `ubuntu-latest` | 0 | empty | 0 | 2 seconds |
| [#945 retry](https://github.com/djashiq94/NEXO-Android/actions/runs/47488390624/attempts/2) | 145580225679 | `ubuntu-latest` | 0 | empty | 0 | 1 second |
| [#946](https://github.com/djashiq94/NEXO-Android/actions/runs/47489946151) | 145580153420 | `ubuntu-latest` | 0 | empty | 0 | 2 seconds |
| [#947](https://github.com/djashiq94/NEXO-Android/actions/runs/47489995935) | 145580306941 | `ubuntu-latest` | 0 | empty | 0 | 1 second |

The #945 job-log download returned `BlobNotFound`. The jobs have no runner assignment and execute no workflow steps. Therefore they did not perform checkout, dependency setup, secret restoration, Gradle execution, compilation or tests. This is **not evidence of a Kotlin or Gradle compilation defect**.

The current workflow uses `ubuntu-latest` and retains `workflow_dispatch`. Do not change Android code or select an imaginary self-hosted runner to work around a pre-runner failure.

## Diagnostic checks for the repository owner

1. Open a failed run and inspect the run/job summary annotations for the exact platform rejection reason. The job log can be empty when a runner was never assigned.
2. Check the repository owner's GitHub plan's Actions usage and budget at [GitHub Billing → Usage](https://github.com/settings/billing/usage). Private-repository hosted runner usage is measured against plan-dependent included compute; check whether the included amount or an enforced budget/spending control is blocking new jobs. Do not enable paid usage or increase a spending limit as part of this troubleshooting.
3. In **Repository Settings → Actions → General**, check that Actions are enabled and the repository/organization policy permits GitHub-hosted standard Linux runners. Confirm no organization policy or account restriction blocks the workflow.
4. Check [GitHub Status](https://www.githubstatus.com/) for Actions incidents at the exact UTC failure time. A current green status does not prove that a particular account or repository is permitted to start a job.
5. If billing/usage and Actions policy look normal and GitHub still rejects the job before runner assignment, contact [GitHub Support](https://support.github.com/contact) and include the repository name, run IDs, job IDs, UTC timestamps and the `runner_id=0` / zero-step evidence. Do not include secrets or credentials.

## Fresh runner check — 7 December 2026

The same pre-runner failure recurred after the Milestone 0 integration-test safety changes. The following consecutive push-triggered builds all completed as `failure` before any workflow steps:

| Build | Run ID | Head commit | Result |
|---|---:|---|---|
| #1670 | 47795615385 | `e9945b2917b88405494de162e68503431b2be97f` | No steps |
| #1671 | 47795622380 | `4d0373facaf6e5140b4010c30e335cdc7abb27b0` | No steps |
| #1672 | 47795644094 | `c8751c4fd33bafcbaf1446cbab17f92753acfff8` | No steps |
| #1673 | 47795670488 | `20dd899157ca462161ec287cb9ed7dae04b3c716` | No steps |
| #1674 | 47795980015 | `da0440b435d7af2972651263ba34a7c913d45a05` | No steps |
| #1675 | 47795997734 | `7fae06907e9d41a48dfd5bbcdb84d0f17208ca49` | No steps |

The latest job (#1675, job ID `146549761737`) was checked using the workflow job step endpoint and returned an empty array. The same was confirmed for #1673 (job ID `146548692547`). The job-log download for #1673 returned `BlobNotFound`. The commits in this batch changed only the Deno integration-test safety guard, its tests, and the workflow wiring; they did not modify Android Kotlin source.

The new `integration_test_safety_test.ts` step is present in the current workflow, but no evidence exists that it ran. The failure remains at runner allocation/startup, before Deno, Gradle or checkout. It is not a test failure.

## Further runner check — builds #1676–#1682 (7 December 2026)

Seven more consecutive push-triggered jobs reproduced the same pre-step failure. Build #1682 is the latest check and was triggered by the new two-account legacy-feed privacy regression assertions.

| Build | Run ID | Head commit | Result |
|---|---:|---|---|
| #1676 | 47796371866 | `1cda4f9cc23ccf257913022c19e886c2cb9371e5` | No steps |
| #1677 | 47796379835 | `95a39a3092cc076df2347cfbbd464c80c7855d3e` | No steps |
| #1678 | 47796806990 | `66e49c49161cb6398bac0b8a886bf7c8e350d2b2` | No steps |
| #1679 | 47799291252 | `7d3a1caf37061ba4f06b541605d14d080d1b42dd` | No steps |
| #1680 | 47799298066 | `366974a8b1b7c3a0ff6107975f1af048dd9d94cd` | No steps |
| #1681 | 47799325975 | `8c39bee4830922c05e475ced562fa3d556ff5b3e` | No steps |
| #1682 | 47800043146 | `c70e8f276af7b2d68df54fbbab912f5cfc7add2a` | No steps |

The #1682 job (ID `146563438846`) was queried directly and returned `steps=null`; no workflow step ran. The Deno integration suite now includes new legacy-feed profile-lock/block assertions, but they have not executed. The failure is still before checkout, Deno and Gradle. No conclusion about source correctness or test results can be drawn from these runs.

## Crashlytics source-fix runner check — builds #1683–#1686 (7 December 2026)

Four consecutive builds were triggered by the call-launch exception sanitization and its unit-test changes. Each failed before the first workflow step. The job-step endpoint was queried for all four runs and returned an empty step list.

| Build | Run ID | Head commit | Job ID | Result |
|---|---:|---|---:|---|
| #1683 | 47801717899 | `73ad5a61038ecc835f76e73f7699fbe534eb97c6` | 146569182126 | No steps |
| #1684 | 47802023055 | `16604608f44831485835267f416c9bc3e1f14a81` | 146570231318 | No steps |
| #1685 | 47802031123 | `37232279f567b15902e5cecc9ec431e11e642c99` | 146570257177 | No steps |
| #1686 | 47802044825 | `89b5394e44fdaaba746ec628ef261f38b87dd607` | 146570306460 | No steps |

The #1686 job was separately queried; `steps=[]`. No checkout, Gradle, JVM test, Compose test or APK task ran. The Crashlytics sanitization JVM test remains source-only.

## Current status interpretation

- The GitHub Status page checked on 5 December 2026 showed Actions operational and no incident reported for 5 December. It listed a resolved Actions incident on 4 December. The NEXO failed jobs above occurred on 5 December after that incident's reported resolution, so the public incident timeline alone does not establish their cause.
- GitHub's documentation confirms that private repositories use plan-dependent included compute for hosted runners: [Actions billing and usage](https://docs.github.com/en/actions/concepts/billing-and-usage).
- The connected repository tools cannot inspect the owner's private billing usage, budget enforcement, personal account restrictions or organization Actions policy. The exact reason therefore remains unconfirmed until the owner checks the account/repository settings or GitHub Support provides the annotation.
- GitHub Codespaces is a separate manual build path. The NEXO Codespaces builder runs `testDebugUnitTest`, creates universal and four ABI APKs, checks the shared signing certificate and publishes through the authenticated Supabase update publisher. It does not run the emulator UI test suite; that still needs a working emulator workflow.
- The current ChatGPT session does not provide an interactive Codespaces terminal or Android emulator controller, so it cannot run those commands in the owner's existing Codespace.

## Repository-side prevention

The Android workflow's push `paths-ignore` now includes `EXECUTION_LOG.md`. README, documentation, CI helper scripts, devcontainer setup and workflow-only edits are already ignored. This prevents execution-log-only commits from starting unnecessary Android build jobs. Manual `workflow_dispatch` remains available.


## Follow-up runner check — builds #1704–#1705 (7 December 2026)

Two more source-triggered runs followed the social push security-invariant additions. Both completed as failures before the first workflow step. The job-step API returned an empty array for both jobs.

| Build | Run ID | Head commit | Job ID | Result |
|---|---:|---|---:|---|
| #1704 | 47873997188 | `7eccdc2940ff859d35b24aedfd77bfbedf117f11` | 146820701053 | No steps |
| #1705 | 47874041560 | `f51d4a24267a48327b68540a4ff6437a9e99bd3f` | 146820851650 | No steps |

No checkout, Deno, SQL, Gradle, JVM/JUnit, Android compilation, emulator test or APK task ran. These runs do not validate or reject the new SQL assertions; the cause remains at hosted-runner allocation/startup and is not identified by the empty step list.

## 7 December 2026 — Build #1712 runner allocation recheck

- The push-triggered Build #1712 / run 47882300807 was associated with registration IP validation test commit 59b9fcd02712b633e3614e8a8f58440de18e4f9f.
- Queried job 146849995089. The job completed as failure with steps=null; no checkout or workflow command ran. Therefore the new Deno tests, Gradle/JUnit, Android compilation, emulator tests and APK assembly were not executed.
- This is another pre-step runner failure, not evidence of a source or test failure. The 16/16 Node helper-equivalent checks remain supplemental only; actual Deno execution is still pending.
- No runner configuration, paid capacity, production function, database migration or APK publication was changed.


## 8 December 2026 — Build #1713 runner allocation recheck

- The registration IP IPv6 regression-coverage commit `0f433f89c760e135edb4f5b852534f4bf4a2a960` triggered Build #1713 / run `47980094664`.
- The run's build job `147187022475` completed as failure with `steps=[]`. The job endpoint returned no workflow steps; no checkout, Deno, SQL, Gradle/JVM, Android compilation, emulator test or APK assembly ran.
- This remains a pre-step GitHub-hosted runner allocation/startup failure. It does not indicate that the new Deno tests passed or failed, and it does not establish an Android/Gradle source failure.
- No runner configuration, billing setting, paid capacity, production function, migration or APK publication was changed.

## Latest runner check — builds #1724–#1728 (8 December 2026)

Five consecutive Android workflow pushes were checked after the latest Android API-warning cleanup:

| Build | Run ID | Job ID | Head commit | Result |
|---|---:|---:|---|---|
| #1724 | 47986884116 | 147209405631 | `09093cf4` | runner_id=0; zero steps |
| #1725 | 47986892632 | 147209433694 | `741bb5c3` | runner_id=0; zero steps |
| #1726 | 47986901540 | 147209463339 | `6dfccd97` | runner_id=0; zero steps |
| #1727 | 47986910570 | 147209494765 | `8cfe3385` | runner_id=0; zero steps |
| #1728 | 47986997079 | 147209777185 | `e1f7c8e6` | runner_id=0; zero steps |

The GitHub Actions job endpoint was queried separately for all five runs. Each has one failed `build` job, an empty runner name, `runner_id=0`, and `steps=[]`; each job completed within approximately two seconds. None reached checkout, the Deno setup/test steps, Gradle, JVM tests, Android compilation, emulator tests or APK assembly.

This repeated evidence confirms that these five failures are upstream of the repository workflow. Do not interpret them as source-code, Deno or Gradle failures, and do not change application code to address this runner-startup symptom. The Codespaces path remains the available build/test path; the latest successful Codespaces build is still the earlier source snapshot documented in `docs/CODESPACES_BUILD.md`.

**No rerun was triggered:** repeating a run with the same zero-runner condition would not produce useful code-test evidence. No paid runner capacity, billing setting, repository permission, migration, production function or APK publication was changed.


## 8 December 2026 — Discover change push runs #1845 and #100

- The Discover pagination commits triggered APK workflow Build #1845 / run `48034525095` and Compose workflow run #100 / run `48034525176`.
- Their jobs were `build` (job `147367767246`) and `Compose instrumentation (KVM)` (job `147367768300`). Both jobs completed as failures with `steps=null`; a separate job-step lookup returned `steps=[]` for each.
- The job log endpoint returned `BlobNotFound`, so no runner annotation or initialization diagnostic was available. Neither run reached checkout, Gradle, JVM tests, Android compilation, emulator startup or Compose test methods.
- These runs therefore provide no build/test result for the Discover changes. Do not treat the failed job state as evidence of a Kotlin or Compose source failure. The owner Codespaces build remains required for source compilation and APK verification.


## 8 December 2026 — Avatar accessibility follow-up runs #1848 and #103

- The avatar fallback accessibility change triggered APK Build #1848 / run `48034938462` and Compose instrumentation run #103 / `48034938423`.
- Their jobs `147369198480` (`build`) and `147369198370` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; separate step lookups returned empty arrays. Job log URLs were not supplied.
- Neither workflow reached checkout, Gradle, compilation, emulator startup or Compose tests. No source-level pass/failure conclusion can be drawn from these runs; the new source remains awaiting the owner's Codespaces build and emulator execution.


## 8 December 2026 — Avatar label hardening runs #1850 and #105

- The non-empty avatar accessibility-label change triggered APK Build #1850 / run `48035583631` and Compose UI run #105 / `48035583411`.
- Their jobs `147371385567` (`build`) and `147371384501` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; separate job-step lookups returned empty arrays for both jobs. Neither job supplied a log URL.
- Neither workflow reached checkout, Gradle, Kotlin compilation, emulator boot or Compose test execution. This run pair provides no source-level pass/failure result; the owner Codespaces pipeline remains required.


## 8 December 2026 — Normalized avatar label runs #1852 and #107

- The explicit avatar accessibility-label normalization and Compose regression triggered APK Build #1852 / run `48035776334` and Compose UI run #107 / `48035776171`.
- Jobs `147372041769` (`build`) and `147372042033` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; independent step lookups returned empty arrays for both jobs.
- No checkout, Gradle, Android compilation, emulator startup or Compose test executed. These runs do not provide a test result for the changes; current-main Codespaces verification is still required.


## 8 December 2026 — Home Feed Crashlytics push runs #1857 and #112

- The Home Feed failure-reporting changes triggered APK Build #1857 / run `48036347405` and Compose UI run #112 / `48036347358`.
- Jobs `147373979222` (`build`) and `147373979513` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; independent job-step lookups returned empty arrays for both.
- Neither run reached checkout, Gradle, JVM tests, Android compilation, emulator startup or Compose instrumentation. They do not test or reject the new diagnostics code. The current source still requires the owner Codespaces build/test run.


## 8 December 2026 — Discover public-channel search runs #1870 and #125

- The Discover public-channel search source/test push triggered APK Build #1870 / run `48042181780` and Compose UI run #125 / `48042181824`.
- Jobs `147394054187` (`build`) and `147394054124` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; independent job-step lookups returned empty arrays for both.
- Neither workflow reached checkout, Gradle, JVM tests, Android compilation, emulator startup or Compose test execution. These results do not compile or reject the new channel-search code. The owner Codespaces build and current-main Compose instrumentation remain pending.


## 8 December 2026 — Discover category UX follow-up runs #1875 and #130

- The category selector/People-only section changes triggered APK Build #1875 / run `48042723734` and Compose UI run #130 / `48042723636`.
- Jobs `147395920501` (`build`) and `147395920472` (`Compose instrumentation (KVM)`) completed as failures with `steps=null`; independent step queries returned empty arrays for both.
- Neither job reached checkout, Gradle, Kotlin compilation, emulator boot or Compose tests. This is another pre-step runner failure and leaves the category refinement uncompiled/unexecuted until Codespaces verification.


## 9 December 2026 — Latest Actions allocation check (source commit `70829460745f8fb303795556bc3f2b7f045668ad`)

- The push for current Android/UI source commit `70829460745f8fb303795556bc3f2b7f045668ad` created Build **#2004** (run `48255442292`, job `148135891474`) and Compose **#259** (run `48255442218`, job `148135890216`).
- Both runs ended in failure before creating a workflow step. The GitHub job summaries returned `steps=null`; the independent job-step lookup returned an empty array for both jobs. Neither run reached checkout, SDK setup, Deno, Gradle, Kotlin compilation, unit tests, emulator boot or APK assembly.
- These are runner-startup/allocation failures, not a code compilation/test failure and not a successful verification. No source rollback or workflow-label workaround was made.
- The Compose workflow is configured for `ubuntu-24.04` with an explicit KVM device check before launching its API 35 emulator. The workflow failure happened before that check could execute.
- The owner-reported APK build after the keyboard import correction remains valid for the source snapshot that was built, but its exact SHA was not supplied; it does not certify source commit `7082946...` or the newer shared UI/test changes.
- **Next build gate:** rerun `bash ci/build-apk-codespaces.sh` and `bash ci/run-compose-ui-tests-codespaces.sh` from the original Codespaces checkout after pulling latest `main`; keep the Compose gate open until the emulator test methods execute.


## 9 December 2026 — Build #2009 and Compose #264 runner allocation check

- Triggering source commit: `1a42aa65aac3b00391c2d5ede4e9cc97736b3faf` (shared visual color contrast/JVM regression batch).
- Android Build #2009 / run `48261789253`, job `148157223862`, and Compose #264 / run `48261788868`, job `148157222463`, both completed as failures before the first workflow step.
- Each job summary returned `steps=null`; independent step lookups returned empty arrays. No checkout, SDK install, Kotlin compilation, JVM/JUnit execution, emulator boot or APK assembly occurred.
- These are hosted-runner startup failures and provide no verdict on the source changes. The owner's successful Codespaces build reported immediately before this batch predates the five source commits listed in the execution log.


## 9 December 2026 — Build #2012 / Compose #267 runner allocation check

- Triggering source commit: `9b59879dd1263c500559cc40f739d74ef5b49f4e` (outgoing Chat metadata contrast follow-up and expanded JVM assertions).
- Android Build #2012 / run `48262030726`, job `148158038610`, and Compose #267 / run `48262030674`, job `148158039001`, both failed before the first workflow step.
- Job summaries returned `steps=null`; separate step lookups returned empty arrays. No source checkout, SDK setup, Kotlin compilation, JVM/JUnit test, emulator or APK task executed.
- This remains the same hosted-runner allocation/startup blocker and provides no source pass/fail result.

## 9 December 2026 — Build #2013 runner allocation check

- Source commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50` (non-standard Supabase project URL-port rejection plus Deno safety regression) triggered Android Build **#2013** / run `48275041937`, job `148202480311`.
- The run completed as a failure before any workflow step. The job summary returned `steps=null`; an independent `fetch_workflow_job_steps` lookup returned an empty array. No checkout, Deno runtime, Kotlin/Gradle, JVM tests, APK assembly or publication ran.
- This is another hosted-runner startup/allocation failure, not a Deno test or source failure. The new regression remains unexecuted until Codespaces runs the full build script or a hosted runner starts normally.
- No rerun was triggered because the job had no runner and no step-level failure to retry. No billing, runner policy, project configuration, Supabase resource or production data was changed.

## 9 December 2026 — Compose #267 retry attempt 2

- Retried failed Compose instrumentation workflow run `48262030674` (workflow run #267) after the earlier fail-before-steps attempt.
- Attempt 2 created job `148208915765`, which completed as failure with `steps=null`; a separate `fetch_workflow_job_steps` lookup returned `[]`.
- No checkout, SDK setup, KVM check, emulator launch, Gradle instrumentation compile or Compose test method ran. This is still a hosted-runner allocation/startup failure and not an application test failure.
- The owner independently confirmed a successful full Codespaces APK builder run on source commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`; that does not close Compose emulator acceptance.

## 9 December 2026 — SQL security-invariant source integrity guard

- The SQL invariant source was restored from the last structurally valid commit and the intended later push-privacy assertions were reapplied in one transaction/DO block.
- Added `ci/test_security_invariants_structure.py` and wired it into the Codespaces and Android Actions build checks. It checks source structure only; it does not execute SQL or replace dedicated non-production database acceptance.
- The future profile-lock helper grant is asserted by the SQL test, but no production permission has been changed. Live tests remain gated by the absence of a non-production project/branch.

## 9 December 2026 — Build #2014 runner allocation check

- Source commit `554a7717c9b6be0cd3a385eeef298239de94a7d2` triggered Android Build #2014 / run `48278773519`, job `148215446719`.
- The job completed as failure with `steps=null`; independent job-step lookup returned `[]`. No checkout, Python static test, Deno, Gradle, Kotlin or APK steps ran.
- This is another hosted runner startup/allocation failure, not a code or SQL test verdict. The owner should run the current build script in Codespaces to execute the new source-structure regression.

## 9 December 2026 — Build #2015 runner startup check

- The SQL security-invariant owner-context assertion commit `d94dee2cbab026339f4ce98029b468326c621990` triggered Android Build **#2015** / run `48280677554`, job `148222097732`.
- The run completed as failure before workflow steps were created. The workflow-job record returned `steps=null`; an independent step lookup returned an empty array. No checkout, Python structure test, Deno, Gradle, Kotlin, JVM, emulator, APK or publishing step ran.
- This is another pre-step hosted-runner allocation/startup failure, not a source/test failure. The subsequent Python caller-inventory commit `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c` is later than this run and has no hosted test evidence either.
- No retry or spending/billing configuration change was initiated. The current-main Codespaces build remains the required verification path for these source changes.
## 10 December 2026 — Compose #339 runner startup confirmation

- Compose workflow run **#339** (`48472733376`) was triggered by source commit `0650e1f090e52ddf7d593339fadd624d31d394f5` and completed with failure approximately three seconds after creation.
- Its KVM job `148900719654` returned `steps=null`; no checkout, SDK setup, KVM capability check, emulator launch, Gradle instrumentation compilation or Compose test method executed.
- This is a pre-step hosted-runner startup/allocation failure, not a Compose test failure. The owner subsequently confirmed that the Codespaces APK build succeeded after the Kotlin fixes; that successful APK build does not supply Compose instrumentation evidence.
- No retry was initiated because the job had no runner or step-level failure to retry. No workflow configuration, billing, runner policy, project setting or production data was changed.


## 15 December 2026 — Compose #340 runner allocation failure

- The owner manually dispatched **NEXO Compose UI Tests** on `main`: workflow run **#340**, run ID `49464549816`, source commit `873068d77b0d33f3318b5530508ef3b61b8c13cb`. [Run details](https://github.com/djashiq94/NEXO-Android/actions/runs/49464549816).
- The only job, **Compose instrumentation (KVM)**, job ID `152269667546`, completed with failure. The job record has label `ubuntu-24.04`, `runner_id=0`, empty runner name, and an empty `steps` array. It was created at `04:37:51Z` and completed at `04:37:52Z`; the workflow run ended at `04:37:53Z`.
- GitHub's job-log download returned `BlobNotFound`; there is no step-level log to inspect. No checkout, SDK installation, KVM check, emulator boot, Gradle instrumentation compilation, or Compose test ran.
- **Diagnosis:** this is a pre-runner allocation/startup failure, consistent with the earlier Android/Compose Actions failures documented above. It is not evidence of a Kotlin, Gradle, emulator, or Compose test defect. The available job record does not identify the underlying account/policy/service reason; do not assert a specific billing/quota cause without the account's Actions usage/settings or GitHub Support confirmation.
- No retry was initiated because the job had no runner and no step-level failure to retry. Do not change runner labels, purchase runner capacity, change billing/spending controls, or weaken the KVM guard as a speculative workaround. Check repository/account Actions usage and policy restrictions, then contact GitHub Support if those are not explanatory.
- **Next verification path:** use a GitHub-hosted runner after the allocation issue is resolved. This Codespaces host is already known to lack usable `/dev/kvm`, and its TCG emulator attempt crashed; `ci/run-compose-ui-tests-codespaces.sh` intentionally refuses to rerun that unstable path. APK/JVM build success does not substitute for the pending Compose instrumentation result.


# Source: docs/APPCIRCLE_BUILD_SETUP.md

# NEXO alternative Android build — Appcircle

## Why Appcircle

Appcircle's Starter plan currently advertises 20 builds per month, one concurrent build, and a 30-minute maximum per build. Its documentation supports private GitHub repositories through the Appcircle GitHub App. This provides a private-repository build path without consuming the NEXO repository's GitHub Actions allowance.

**Account eligibility:** Appcircle's Terms of Service say a customer must be of legal age to be bound by a contract. If the repository owner is not legally eligible, a parent or guardian must own and manage the Appcircle account and authorize the repository connection. Do not misstate age or share account credentials.

## One-time setup in Appcircle

1. Have the eligible account owner create an Appcircle account and choose the free Starter plan. Do not add a paid plan or enable paid usage.
2. Create an Android build profile.
3. Connect GitHub using the Appcircle GitHub App and grant access only to `djashiq94/NEXO-Android`. Keep the GitHub repository private.
4. Select branch `main` and the repository root as the project path.
5. Select the **Appcircle Linux Pool (x86_64)**. The project targets Java 17 and Android SDK 37.
6. Create or edit a workflow with these steps, in order:
   - Git Clone (provided by the profile)
   - Select Java Version: 17
   - Custom Script: execute `ci/appcircle-build.sh` as Bash
   - Export Build Artifact: export APK files from `$AC_OUTPUT_DIR`
7. Keep automatic push triggers disabled initially. Start one manual build first to validate the integration and avoid consuming the monthly build quota unexpectedly.
8. Confirm the completed build contains the four ABI APKs and, if generated, the universal APK.

Appcircle's Custom Script step exposes `$AC_REPOSITORY_DIR` and `$AC_OUTPUT_DIR`. Its Export Build Artifact step makes the APKs downloadable from the completed build.

## What this first alternative workflow covers

- Android debug APK compilation for all four configured ABIs.
- Android JVM unit tests.
- The existing Deno call-session security unit tests.
- Downloadable APK artifacts in Appcircle.

## Intentionally not moved in this first pass

- Android emulator/Compose instrumentation tests: Appcircle documents emulator support on its Linux x86_64 pool, but this should be added only after the first build is confirmed and the 30-minute cap is measured.
- Live Supabase security integration tests: these require dedicated test credentials that must be configured as Appcircle secrets by the account owner.
- Automatic Supabase in-app update publication: the existing publisher currently depends on a GitHub Actions token and is not silently reconfigured to use a different credential. For now, download APKs from Appcircle. Keep the existing GitHub Actions workflow intact for a future full release path.

## Safety and cost controls

- Keep the GitHub repository private.
- Grant Appcircle access only to this repository.
- Do not put Supabase service-role keys, signing keys, passwords, or personal access tokens in source files or chat.
- Do not enable paid billing or paid overages.
- Use manual builds until the first successful build is verified.
- The free plan's monthly build count and 30-minute limit are provider-controlled and may change; check the live plan page before each setup.

## Official references

- Appcircle pricing: https://appcircle.io/pricing
- Connect a private GitHub repository: https://docs.appcircle.io/build/manage-the-connections/connection-guides/connecting-to-github
- Android build guide: https://docs.appcircle.io/build/platform-build-guides/building-android-applications
- Custom Script step: https://docs.appcircle.io/workflows/common-workflow-steps/custom-script
- Export Build Artifact: https://docs.appcircle.io/workflows/common-workflow-steps/export-build-artifacts
- Appcircle Terms of Service: https://appcircle.io/terms-of-service


# Source: docs/APPWRITE_ANDROID_ADAPTER.md

# NEXO Appwrite Android adapter

**Status:** Optional Appwrite client, device-based account adapter, encrypted cookie persistence, the initial profile TablesDB schema, and a verified-user-only profile Function are configured in the isolated evaluation project. The Function is deployed and ready. Supabase remains the active production backend. No Appwrite user rows or production data have been imported.

## Configuration

The Android build accepts these optional values:

- Gradle property `nexoAppwriteEndpoint` or environment variable `NEXO_APPWRITE_ENDPOINT`.
- Gradle property `nexoAppwriteProjectId` or environment variable `NEXO_APPWRITE_PROJECT_ID`.

The endpoint defaults to `https://sgp.cloud.appwrite.io/v1` for the Singapore evaluation project. The project ID defaults to empty in Android builds. An empty project ID leaves Appwrite disabled, so a normal build does not make Appwrite requests. The isolated project is `NEXO-Migration-Test` (`6b2763a8000a2cf88760`); the project ID is public client configuration, not a secret.

For local development, add values to the untracked `local.properties` file or supply environment variables to Gradle. The endpoint and project ID are public client configuration, not secrets. Never put an Appwrite API key in the Android app or commit one to Git.

## SDK and client lifecycle

- The adapter pins Appwrite Android SDK `32.0.0`, which includes the account-device methods required for native account switching.
- `NexoAppwrite` owns one shared `Client` and one `Account` service.
- Do not create one Appwrite `Client` per saved account. The Android SDK uses a shared preference file named `myCookie`; separate clients would compete for the active session and device cookies.
- Appwrite account switching uses one device per app installation. The device holds one session per user and Appwrite switches the active session by session ID.

## Encrypted cookie persistence

`NexoAppwriteCookieContext` intercepts the SDK's `myCookie` preference file and returns `NexoAppwriteEncryptedSharedPreferences` instead of ordinary preferences.

- Every stored value is AES-GCM encrypted with a non-exportable Android Keystore key.
- The preference-file name and entry key are supplied as AES-GCM authenticated additional data (AAD).
- Legacy plaintext entries are encrypted and synchronously committed before the SDK reads them.
- Decryption or KeyStore errors fail closed. There is no plaintext fallback.
- The SDK's expected `SharedPreferencesCookieStore` contract remains intact: it can enumerate cookie values, write URI-to-cookie JSON strings, remove entries, and clear the store.

Five instrumented tests cover encryption at rest, legacy migration, key-binding integrity, removal/clear behavior, and restoration through a newly constructed Appwrite SDK cookie store. The SDK restoration test uses the actual `SharedPreferencesCookieStore` and a domain-qualified cookie. They require execution on an Android emulator before the security gate can be marked verified.

## Isolated account operations

`NexoAppwriteAccounts` currently provides:

- `ensureDevice()` to create or reuse the app-installation device.
- `signIn(email, password)` to add an account to that device.
- `listAccounts()` to return safe account/session summaries.
- `switchAccount(sessionId)` to activate one of the device's sessions.
- `removeAccount(sessionId)` to remove one account while restoring the previously active one when possible.
- `signOutActive()` and `signOutAll()` for scoped sign-out.

The account summary intentionally excludes session secrets, device secrets, provider access tokens, and refresh tokens. Session IDs are identifiers, not authentication credentials. After switching accounts, the caller must clear account-scoped caches and Realtime subscriptions; this adapter does not yet change the active NEXO UI or repository layer.

## Appwrite APK update channel

The isolated project now has a public-read release manifest table at `nexo_main.nexo_releases` and a private Storage bucket named `nexo_assets`. The release manifest row is intended to use the stable row ID `latest`; no row or APK files have been published yet.

The app updater now:

1. Reads the Appwrite release row from the public TablesDB endpoint using the public project ID.
2. Parses `manifest_json`, selects the first compatible ABI in Android's device-preference order (`Build.SUPPORTED_ABIS`), and accepts APK URLs only from the configured Appwrite `nexo_assets` bucket or the temporary legacy Supabase release prefix.
3. Downloads the APK and verifies byte count, SHA-256, package ID, version code and signing certificate before handing it to Android's installer flow.
4. Uses the legacy Supabase `latest.json` manifest only as a transition fallback when the Appwrite manifest cannot be read. Keep this fallback until at least one Appwrite release has been installed and verified on a real device.

The release publisher is source-controlled at `ci/publish_appwrite_release.py`. It is shared by GitHub Actions and the Codespaces build script. It uploads exactly four ABI variants (`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`), with no universal APK, verifies each file's metadata and public-read permission, writes the release manifest, reads it back, and retains the four variants from the newest two release versions (eight APKs total) and only removes older recognized release APKs after public manifest read-back. It uses a server-side Appwrite API key from the GitHub secret `NEXO_APPWRITE_API_KEY`; no API key is embedded in the Android application.

**Verification status:** The source and offline regression tests are committed, but the first Appwrite release-check workflow run failed before any job steps started. Kotlin compilation, the Appwrite upload flow and an in-app update installation have not yet been verified. The key has not been configured in GitHub Actions or Codespaces secrets, and the Storage bucket and release table remain empty. Do not call Appwrite the active update channel until the first real release and device installation pass.

## Deliberate boundaries

- `NexoApplication` initializes optional Appwrite configuration, but all existing repositories and screens continue using Supabase.
- The isolated Appwrite evaluation project is configured, but Appwrite authentication and profile repositories are not wired into the NEXO UI. Existing repositories and screens continue using Supabase.
- No TablesDB schema, user import, Storage migration, Realtime subscription, or Functions migration is included.
- Supabase production remains untouched until the security, compatibility, data-parity, and acceptance gates pass.
- Do not add Appwrite API keys to the Android client. Privileged operations belong in trusted server-side Functions.

## Initial profile TablesDB schema

The isolated evaluation database now contains these three tables:

| Table | Purpose | Android model contract |
|---|---|---|
| `profiles` | Member identity, username, names, profile media paths and status | `NexoProfile`, `NexoProfileUpdate` |
| `member_private` | Date of birth and private member details | `NexoPrivateInfo`, `NexoPrivateInfoUpdate` |
| `profile_privacy` | Visibility, discovery and profile-lock settings | `NexoProfilePrivacy`, `NexoProfilePrivacyUpdate` |

Schema-as-code snapshot: [`appwrite/schema/profile-tables.json`](../appwrite/schema/profile-tables.json).

### Identity and migration linkage

- Each TableDB row ID will equal the corresponding Appwrite Auth user's `$id`.
- The `user_id` column mirrors that Appwrite Auth ID for compatibility with NEXO's current data contracts.
- `profiles.legacy_supabase_user_id` is nullable and unique. It is reserved for mapping a legacy Supabase Auth UUID to the Appwrite user ID; it is not a credential.
- `member_id` remains nullable and unique until a trusted provisioning Function assigns it. Do not generate it on the Android client.
- Email remains in Appwrite Auth, not duplicated in the profile table.

### Access policy

All three tables currently have empty table-level permissions (`$permissions: []`) and row security enabled. No rows exist and no per-row grants have been created. This intentionally prevents direct client/table access at this stage.

All three tables retain empty table-level permissions and `rowSecurity: true`. The deployed Function also creates rows with an explicit empty permissions array, so even the owner cannot bypass server-side validation through direct TablesDB access. Every read and write must pass through the Function. Cross-member profile views remain disabled until friendship, block, custom-audience and profile-lock data and checks have been migrated and tested. `member_private` is only returned to the verified account owner. Do not replace these checks with public table reads or client-side filtering.

The historical `profile_photo_url` and `cover_photo_url` field names are retained for Android model compatibility, but values should be Storage object paths. A Function should issue a signed URL only after checking effective access.

### Schema completeness boundary

The tracked repository does not contain the original full DDL for the base `profiles`, `member_private`, and `profile_privacy` tables. This first slice is based on the Android serialization models, the limited PostgreSQL test fixture, and documented owner-only RLS rules. It is not yet proof of full schema parity. Recover/compare the complete live source columns, constraints, defaults, triggers, and indexes before any production import. Privacy choice values also require a server-side allowlist review before exposing update operations.

## Deployed trusted profile Function

The isolated Appwrite project now has Function `nexo_profile_api`:

- Deployment: `6b277c82052156bf3146` (build status: `ready`).
- Runtime: Node.js 22; entrypoint `src/main.js`; 15-second timeout.
- Execution permission: `users/verified` only.
- Per-execution API key scopes: `rows.read`, `rows.write` only.
- No events, schedule, custom domain, or API key committed to Git.

The Function validates `x-appwrite-user-id` against `x-appwrite-user-jwt` by calling `Account.get()`, rejects unverified email accounts, and derives the target user ID only from the verified Appwrite account response. Its TablesDB API key is the ephemeral key supplied for that execution. All created rows explicitly use `permissions: []`; this keeps direct client TablesDB access disabled even for the owner and forces reads/writes through the server-side field allowlists.

Implemented routes:

| Method | Route | Behavior |
|---|---|---|
| GET | `/health` | Authenticated runtime check |
| POST | `/profile/provision` | Idempotently create the caller's profile, private-info and privacy rows |
| GET | `/profile/me` | Read only the caller's three rows |
| PATCH | `/profile/me` | Update allowed profile fields |
| PATCH | `/profile/me/private` | Update allowed private-information fields |
| GET | `/profile/me/privacy` | Read the caller's privacy row |
| PATCH | `/profile/me/privacy` | Update validated privacy choices |

Cross-member routes return `501` intentionally. The friendship, block, custom-audience and profile-lock checks are not yet available in Appwrite, so the Function does not reveal another member's profile even when a profile visibility setting says `public`.

Local Function checks: **16 tests passed** (`npm test`), including a mocked two-account isolation test that provisions two identities, updates one profile, confirms the other remains unchanged, keeps cross-member reads disabled, and verifies empty direct-row permissions for all six rows. JavaScript syntax checks passed (`npm run check`). This is a local mock, not a live Appwrite two-account integration test. A live unauthenticated `GET /health` execution returned HTTP `401`, confirming the endpoint fails closed without an Appwrite user session. No live authenticated account test has been run yet because this evaluation project has no test users or profile rows. Live provisioning, authenticated reads/updates, and direct client TablesDB denial remain acceptance gates. The Android cookie-storage instrumentation tests also remain pending on a working emulator runner.

Function source, package metadata and a source/test bundle are stored under [`appwrite/functions/nexo-profile-api/`](../appwrite/functions/nexo-profile-api/). The focused two-identity isolation simulation is in [`test/profile-isolation.test.js`](../appwrite/functions/nexo-profile-api/test/profile-isolation.test.js).

## Next implementation steps

1. Configure the Appwrite release API key as GitHub Actions and Codespaces secrets, then obtain successful offline publisher CI results.
2. Publish a controlled first release to the isolated Appwrite project and verify an in-app update on an Android device before removing the legacy Supabase updater fallback.
3. Run all five Android instrumented cookie-storage tests and verify persistence across an app restart.
4. Create two disposable, verified Appwrite test accounts and run authenticated provisioning/read/update tests for each account; verify direct TablesDB reads/writes remain denied.
5. Migrate friendship, block, custom-audience and profile-lock checks before enabling any cross-member profile route.
6. Wire the Appwrite client-side Function execution calls into a non-production profile flow only after the two-account tests pass.
7. Complete migration parity tests before moving any NEXO feature repository.


# Source: docs/APPWRITE_STORAGE_PLAN.md

# NEXO Appwrite storage and release strategy

**Status (20 December 2026):** The isolated Appwrite project has a private Storage bucket and a public-read release-manifest table. The four-ABI publisher and build integrations are source-controlled; Appwrite remains an optional release destination and has not been activated for production updates. The Codemagic workflow has not yet been run; the earlier GitHub-hosted release CI job failed before its first step, so current source tests and Kotlin compilation remain unverified. The Appwrite API key has not been configured. No APKs, media, backups, or user data have been copied or deleted; Supabase remains the production backend.

## Architecture decision

- Supabase remains the only production source of truth for authentication, profiles, friendships, groups, posts, comments, stories, messages, notifications, calls, and their relational rules.
- Appwrite Storage is the target for new APK releases first. This is the lowest-risk storage migration because APKs are immutable release artifacts and do not need user ownership or private-media access rules.
- Appwrite TablesDB `nexo_main.nexo_releases` holds one public-readable `latest` release row. The row is not created until a release pipeline publishes its first Appwrite APK set.
- Appwrite Storage bucket `nexo_assets` is private by default. Only each versioned APK file receives public read permission. The bucket itself has no public permissions.
- New profile, post, story, message, album, and group media must remain on the current Supabase paths until an authenticated Appwrite media gateway validates Supabase sessions, checks owner/conversation/group membership and block/privacy rules, and issues controlled downloads. Do not expose user media by making the bucket public.
- Database backups are a separate, encrypted, integrity-checked workflow. Do not write production records into the Appwrite profile evaluation tables as part of the storage migration.

## Provisioned Appwrite resources

Project: `NEXO-Migration-Test` (`6b2763a8000a2cf88760`), region `sgp`, endpoint `https://sgp.cloud.appwrite.io/v1`.

### Storage bucket: `nexo_assets`

- Bucket permissions: empty (private).
- Per-file security: enabled.
- Encryption and antivirus scanning: enabled.
- Image metadata stripping: enabled.
- Compression and image transformations: disabled.
- Maximum object size: 50,000,000 bytes.
- Allowed extensions: apk, json, jpg, jpeg, png, webp, gif, mp4, m4v, mov, pdf, txt, zip, gz, sql.
- Current stored bytes: 0.

### Release manifest table: `nexo_main.nexo_releases`

- Row security: enabled.
- Table permission: `read("any")`; no public write permission.
- Intended singleton row ID: `latest`.
- Columns: `manifest_json`, `version_code`, `version_name`, `build_sha`, `published_at`.
- No release row or APK has been published yet.

The schema snapshot is `appwrite/schema/storage-and-releases.json`.

## Release publication acceptance rules

The release publisher must:

1. Build exactly four APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) using the existing NEXO signing certificate.
2. Reject any APK if it exceeds the Appwrite 50 MB object limit.
3. Calculate the SHA-256 and exact byte size of every APK locally.
4. Upload all four APKs with unique version/run/ABI file IDs and only `read("any")` permission.
5. Read every uploaded file's metadata back and compare ID, name and size.
6. Publish the manifest row only after the upload passes verification.
7. Read the public manifest row back and validate its version, build SHA, all four ABI URLs, hashes and sizes.
8. Only after successful manifest read-back, retain the four APKs from the newest release and the four APKs from the immediately previous release (eight files total); delete older recognized NEXO APK objects only.
9. If any step fails, do not delete the previous release and do not publish an unverified manifest.

The Android updater selects the first compatible ABI in `Build.SUPPORTED_ABIS` order and retains package-name, version-code, SHA-256 and signing-certificate checks. A temporary read-only Supabase manifest fallback remains so already-installed builds can bridge to the first Appwrite release. Do not remove the fallback until Appwrite publication and a real in-app update have passed acceptance testing. Do not build or publish an APK merely to test the pipeline.

## Required GitHub, Codespaces and Codemagic configuration

Create a narrowly scoped Appwrite API key in the isolated NEXO Appwrite project. The release publisher requires only:

- `files.read`
- `files.write`
- `rows.read`
- `rows.write`

Store the key only in the build services you intend to use, restricted to this repository where supported:

- GitHub Actions repository secret: `NEXO_APPWRITE_API_KEY`.
- Codemagic application-level secret in the `nexo-secrets` variable group: `NEXO_APPWRITE_API_KEY` (optional; without it, Codemagic builds and retains the APK artifact but does not publish it).
- GitHub Codespaces user secret: `NEXO_APPWRITE_API_KEY` (optional legacy build path).

The GitHub Actions workflow, Codemagic workflow, and Codespaces script read their own respective secret scopes. Configure each service separately; secrets are not automatically shared between GitHub and Codemagic.

The Appwrite API key is never placed in Android BuildConfig, the APK, source, manifest, shell command arguments, logs, or checked-in files. It is read by the Python release publisher from its process environment. Never paste the key into ChatGPT or GitHub source files.

The connected GitHub integration cannot create repository or Codespaces secrets. Configure GitHub secrets in repository Settings. Configure Codemagic variables in the app's Environment variables settings, using the `nexo-secrets` group and marking both values Secret. Never paste either value into chat or commit it to source.



### Codemagic cloud build

The root-level `codemagic.yaml` defines one `main`-branch workflow. It runs the repository's offline checks and Android JVM tests, builds four ABI-specific APK flavors (`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`), verifies every APK against the shared signing certificate, and exports all four files under `release-apks/`.

In Codemagic, connect `djashiq94/NEXO-Android`, select the `main` branch, and scan for the root `codemagic.yaml`. Create an application-level environment variable group named `nexo-secrets` containing:

- `NEXO_DEBUG_KEYSTORE_BASE64` — required Secret containing the exact existing NEXO debug keystore, base64 encoded.
- `NEXO_APPWRITE_API_KEY` — optional Secret with only `files.read`, `files.write`, `rows.read`, and `rows.write` scopes. Add it only when ready to enable automatic Appwrite release publishing.

**Signing-key safety:** do not generate a replacement keystore. Android will reject an update if its signing certificate differs from the installed NEXO app. GitHub does not reveal the value of an existing Actions secret, so it cannot be copied out of GitHub's secret settings; the exact original keystore file or its securely held base64 value is needed to configure Codemagic. If that original key is unavailable, keep the current installed app and do not publish a replacement-signed APK.

The Codemagic workflow publishes only from `main`, only after all four APKs pass size and certificate checks, and only when `NEXO_APPWRITE_API_KEY` is configured. Without that optional key, the build produces an artifact and skips Appwrite changes. The workflow does not modify Supabase production data.

## Free-plan capacity and migration boundaries

Appwrite Free currently lists 2 GB total storage, 5 GB monthly bandwidth, a 50 MB per-file limit, one Storage bucket, one TablesDB database, and two Functions. The current profile API already consumes one Function slot. Free-plan storage uploads stop when the storage quota is exceeded; the project must be monitored and cleaned before it reaches the limit.

Build and publish exactly four ABI-specific APKs per release: `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`. The update manifest lists all four variants, and the Android updater chooses the first compatible ABI in `Build.SUPPORTED_ABIS` order. Retain exactly the four APKs from the newest release and the four APKs from the immediately previous release (eight APKs total).

Supabase Free currently includes 1 GB Storage. The existing over-quota state is not fixed by simply copying the historical archive to Appwrite: that archive can exceed Appwrite's entire 2 GB allowance. Keep the Supabase source intact while designing a safe inventory and cleanup. Do not delete existing Supabase objects until their ownership, references, recovery requirements, and replacement URLs have been verified.

## Current implementation and remaining acceptance work

### Source integration committed to main

- `ci/publish_appwrite_release.py` uploads all four ABI-specific APKs in Appwrite Storage chunks, validates size and SHA-256 locally, verifies uploaded file metadata and public per-file reads, writes the `latest` TablesDB row, reads it back publicly, and only then deletes older NEXO APK release objects.
- `.github/workflows/android-debug.yml` calls the publisher only after the Android build, signature checks and four-APK preparation pass. A normal push without the Appwrite secret skips publication; a manually requested publish fails clearly when the secret is missing.
- `codemagic.yaml` provides an alternate cloud build path for four ABI APKs, with the same signing-certificate check and optional Appwrite publisher. It is committed but has not yet been executed.
- `ci/build-apk-codespaces.sh` now calls the same publisher instead of the Supabase update publisher. It reads the Appwrite and legacy Supabase version codes to keep the next release monotonic.
- `AppUpdateRepository.kt` reads Appwrite first, validates the release URL, and downloads with project header, byte-count, SHA-256, package, version and signing-certificate checks. It retains a temporary legacy Supabase manifest fallback for installed versions.
- `ci/test_publish_appwrite_release.py` and `.github/workflows/appwrite-release-checks.yml` add offline publisher checks without requiring an APK build or Appwrite API key.

### Still required before Appwrite becomes the active update channel

1. Configure the existing `NEXO_DEBUG_KEYSTORE_BASE64` in Codemagic's `nexo-secrets` group. Add `NEXO_APPWRITE_API_KEY` to Codemagic and/or GitHub Actions only when ready to publish; use the four scopes above. Codespaces secrets are optional if that build path is no longer used.
2. Run the Codemagic workflow and obtain a successful result for offline checks, Android JVM tests, Kotlin compilation, all four ABI APKs, and the signing-certificate comparison. The earlier GitHub-hosted release CI job failed before its first step, so it did not provide a source-test result. The Kotlin updater changes remain uncompiled until a real builder run succeeds.
3. When explicitly ready for a first release, publish all four APKs from the existing shared signing certificate. Verify all four Appwrite objects, public manifest read-back, and safe cleanup of stale NEXO APK objects in the isolated project.
4. Install the update on a test Android device through NEXO's in-app updater. Verify the installed app data is preserved and Android accepts the package and signature. Keep the Supabase fallback until this passes.
5. Only after that acceptance test, treat Appwrite as the primary release destination. Continue to keep Supabase production authentication, database, functions and user-media references unchanged.

### Next storage migration stages

6. Inventory existing Supabase media objects and database references without deleting or rewriting them.
7. Build an authenticated Appwrite media gateway that validates Supabase JWTs and enforces ownership, conversation membership, group membership, block state and privacy before issuing upload/download access.
8. Migrate one media category at a time, first with test objects, then new uploads; update existing file references only after object checksums and access behavior match.
9. Build a separate scheduled encrypted backup flow for Supabase data and selected Storage objects, then perform a restore drill. Backup retention must never share the APK cleanup policy.

## References

- Appwrite pricing: https://appwrite.io/pricing
- Appwrite Free plan limits and quota behavior: https://appwrite.io/docs/advanced/billing/free
- Supabase pricing: https://supabase.com/pricing
- Supabase manual database backup guidance: https://supabase.com/docs/guides/platform/backups


# Source: docs/BACKEND_MIGRATION_PLAN.md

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


# Source: docs/BASE_SCHEMA_PROVENANCE_MATRIX.md

# Pre-history base schema and Supabase platform provenance matrix

**Reviewed:** 26 December 2026  
**Branch:** `main`  
**Milestone:** Isolated Database Validation and Migration Readiness (**OPEN**)  
**Scope:** Repository evidence only. No production catalog query/export or database operation was performed in this review.

## Decision

The repository does not contain an authoritative, complete pre-history DDL artifact for the social base tables or the Supabase Auth/Storage platform schemas. The 117 tracked migration files are not a complete fresh-database bootstrap: the first mapped migration already refers to `public.profiles`, `public.friendships`, and `public.user_follows`, and the native runner configuration excludes the Auth and Storage services.

Do not create a purported production-equivalent baseline from focused fixtures, Android models, the Appwrite target schema, or inferred column lists. A separately labeled synthetic contract may be used only for bounded focused tests, with explicit limits. Full ordered replay remains blocked until an approved authoritative schema-only artifact and a compatible disposable platform environment are available.

## Evidence reviewed

1. The 117-entry `supabase/migrations/` directory on `main` begins with `20261201102602_nexo_posts_comments_read.sql`; no earlier base-schema migration appears in that tracked migration directory.
2. That first migration reads `profiles(id, first_name, last_name, username, profile_photo_url)`, `friendships(user_one_id,user_two_id)`, and `user_follows(follower_id,following_id)`, in addition to `posts` and `post_comments`.
3. `20261201104220_fix_presence_visibility_public.sql` already reads `profile_privacy(user_id, online_status_visibility, last_active_visibility)` and `friendships`.
4. `20261201144350_nexo_block_unblock_foundation.sql` creates `user_blocks`, but assumes `profiles(id,account_status)`, `friendships`, `friend_requests`, and `user_follows` already exist.
5. `20261202084009_nexo_member_friend_list_view.sql` and `20261202085012_nexo_member_follow_list_view.sql` assume `profiles`, `profile_privacy`, `friendships`, `friend_list_custom_audience`, and `user_follows`.
6. `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md` records the post-specific dependencies and the native-stack Auth/Storage limitations.
7. `docs/BACKEND_MIGRATION_PLAN.md` Phase 2 explicitly says the original base DDL is absent from the tracked repository.
8. `ci/postgres/legacy_feed_privacy_fixture.sql` creates a deliberately minimal Supabase-shaped test schema. Its profile/social definitions are fixture contracts, not recovered production DDL.
9. `appwrite/schema/profile-tables.json` states its profile slice was derived from Android serialization models, the minimal push fixture and repository audit notes. It is a target-provider design, not a Supabase source schema.
10. `docs/DATABASE_ACCESS_REVIEW.md` is a catalog/security summary and aggregate report, not a schema-only dump with full column, constraint, trigger, policy and index definitions.

## Social base object dependency matrix

| Object | Source-confirmed minimum referenced contract | What remains unknown / not to infer |
|---|---|---|
| `public.profiles` | `id`; `account_status`; `first_name`; `last_name`; `username`; `profile_photo_url`. Other migrations and RPCs reference additional profile attributes. | Complete columns/types/nullability/defaults, PK/FK details, uniqueness, checks/enums, triggers, RLS policies, indexes, grants, generated values and historical evolution. |
| `public.friendships` | `user_one_id`; `user_two_id`. Consumers test both orientations; block code deletes normalized LEAST/GREATEST pairs. | Whether all historical rows are normalized, PK/unique/check constraints, FKs, timestamps, triggers, RLS/policies, indexes and grants. Do not assume the fixture's simple two-column primary key is authoritative. |
| `public.user_follows` | `follower_id`; `following_id`. Consumers use directional follower-to-following semantics. | PK/unique/FK constraints, self-follow rule, timestamps, trigger side effects, RLS/policies, indexes and grants. |
| `public.profile_privacy` | `user_id`; online/last-active visibility; friend-list visibility; later profile-lock and other privacy fields. | Full column set, allowed values, defaults, constraints, FK behavior, RLS and trigger definitions. |
| `public.friend_requests` | Sender/receiver/status fields are assumed by the block foundation and notification/messaging migrations. | Full schema, state machine constraints, unique pending-pair semantics, triggers and indexes. |
| `public.friend_list_custom_audience` | Referenced by member friend/follow list audience logic. | Exact DDL, relationship semantics, RLS, grants and lifecycle. |

The table above is a dependency checklist, not proposed DDL. The minimum field lists are not sufficient to build a full replay baseline.

## Supabase Auth and role contract

| Platform object | Source dependency | Required validation / limitation |
|---|---|---|
| `auth.users(id)` | Foreign-key target for user-owned records including posts, stories, media, and other features. | Verify actual Auth-managed relation, ownership, PK and cascade semantics on a genuine disposable Supabase-compatible stack. A hand-made users table is only a synthetic FK shim. |
| `auth.uid()` | Broad request-identity dependency across RPCs, policies and triggers. | Verify JWT claim parsing and role context through PostgREST. A request-setting SQL shim validates only fixture logic. |
| `auth.jwt()` | MFA/session enforcement reads JWT claims such as role, AAL and session identifiers. | A stub cannot prove signed-token parsing, claim trust or request lifecycle. |
| `auth.mfa_factors` | MFA policy and pre-request enforcement. | Requires Auth-compatible factor state and behavior; a plain placeholder relation is not end-to-end validation. |
| `auth.sessions` | Per-session listing/revocation and live-session checks. | Requires Auth session lifecycle and JWT invalidation behavior. |
| `anon`, `authenticated`, `service_role` | Migration GRANT/REVOKE and privileged function contracts. | Verify role existence, memberships, bypass-RLS and ownership semantics; local NOLOGIN roles are acceptable only as explicitly synthetic fixture support. |
| `authenticator` | PostgREST pre-request hook configuration through `pgrst.db_pre_request`. | Requires actual PostgREST authenticator connection role and request-hook execution, not just role creation. |

## Supabase Storage and API contract

| Platform object | Source dependency | Required validation / limitation |
|---|---|---|
| `storage.objects` | Media ownership, metadata, object-path authorization, cleanup and Storage policies. | Verify Storage-managed columns, owner semantics, RLS and policy execution with Storage API. A hand-built table is not Storage integration. |
| `storage.buckets` | Bucket creation/configuration and media policies. | Verify actual Storage schema and bucket API behavior. |
| `storage.foldername(text)` | Storage path parsing in policies/functions. | Verify the platform helper signature and behavior. |
| PostgREST `authenticator` / `pgrst.db_pre_request` | MFA/session request enforcement. | Must test an actual PostgREST request with valid and revoked sessions. Direct SQL does not execute the PostgREST request lifecycle. |
| Realtime | Realtime publication/subscription and authorization behavior are separate from table DDL. | Require a Supabase-compatible Realtime service and two authenticated clients; SQL replay alone cannot prove delivery or RLS filtering. |
| Cron / Vault / pg_net | Scheduled queue/cleanup and worker dispatch paths. | Separate PostgreSQL trigger/queue persistence tests from scheduled execution and external worker delivery. Use synthetic Vault values and local-only HTTP capture in disposable tests. |

The existing native runner starts PostgreSQL while excluding Auth, Storage, REST and other platform services. It cannot establish these platform contracts by source inspection alone. The previously observed Data API quota restriction and hosted-runner allocation failures remain independent execution blockers; do not alter billing/quota or weaken remote-URL guards to work around them.

## Fixture and target-schema evidence boundaries

- `legacy_feed_privacy_fixture.sql`: useful for the specific legacy-feed privacy assertions. It defines only simplified profile/privacy/friendship/block/follow/post relations and does not reproduce the complete base schema or Auth platform.
- `friend_group_push_fixture.sql`: purpose-built narrow notification test schema; its profile shape is intentionally smaller still.
- `appwrite/schema/profile-tables.json`: Appwrite target-provider slice, explicitly derived from Android models, a narrow fixture and audit notes. It is not source DDL and cannot establish Supabase constraints, triggers, RLS or indexes.
- `DATABASE_ACCESS_REVIEW.md`: prior read-only catalog findings and aggregate counts; not sufficient to recreate the complete base schema.

Do not merge these partial artifacts and label the result production-equivalent.

## Required authoritative evidence

Before full replay, obtain through an explicitly approved, read-only and sanitized process:

1. A schema-only dump or equivalent authoritative catalog DDL from the actual source Supabase project, excluding all user rows, secrets, Auth credentials and Storage object contents.
2. A matching migration-ledger snapshot and exact migration identities/source hashes.
3. Complete definitions for the social base tables, functions, types, triggers, policies, indexes, ownership and grants that predate the 112-row ledger history.
4. The Auth and Storage platform version/contract required by the migration set, plus a disposable environment that can reproduce those services.
5. A reconciliation report distinguishing objects created by pre-history baseline, each of the 112 ledger migrations, and the three tracked-only candidates.

This review did not access or export production. Any future production catalog recovery/export requires separate explicit authorization and must remain schema-only.

## Safe next implementation boundary

Until authoritative artifacts are available, continue only:
- source-level dependency inventory and migration replacement analysis;
- static guards for fixture boundaries, URL validation and no-ledger-write behavior;
- focused disposable PostgreSQL suites whose synthetic contracts are stated precisely;
- documentation of the exact prerequisites and evidence still missing.

Do not implement a full-history bootstrap, fabricate historical DDL, edit migration timestamps, alter migration ledger rows, run production DDL, or claim Supabase platform compatibility from SQL fixture success.

## Verification and status

- **Verified this review:** GitHub main file inventory and source inspection of the earliest migrations, block/member-list consumers, fixture, Appwrite schema note and migration plan.
- **Not executed:** SQL parsing/runtime, Auth/PostgREST/Storage/Realtime tests, full ordered replay or production catalog/export.
- **Production:** untouched.
- **Milestone:** **OPEN**.


# Source: docs/CALL_PUSH_BOUNDARY_CHECK.md

# NEXO Call & Push Boundary Check

**Audit date:** 2026-12-27  
**Destination project:** `jkulhszqwgfuyqnqhnes`

## Current boundary

### Supabase

Supabase owns:

- Auth/session/MFA checks.
- Conversation membership and friend/block/restriction authorization.
- Call-session and participant state in Postgres.
- Call lifecycle transitions and provider-cleanup queue.
- Push notification queue and device-token ownership.
- FCM HTTP v1 delivery from the `nexo-push-worker` Edge Function.

### Cloudflare

The repository contains **no separate Cloudflare Worker source directory/file**.

The current call boundary is therefore:

`Android RealtimeKit SDK → Supabase nexo-call-session Edge Function → Cloudflare RealtimeKit REST API`

The Supabase Edge Function is the server-side authorization/token broker. It uses server-only:

- `CLOUDFLARE_API_TOKEN`
- `CLOUDFLARE_ACCOUNT_ID`
- `CLOUDFLARE_REALTIMEKIT_APP_ID`
- `SUPABASE_SERVICE_ROLE_KEY`

The Android client receives only the short-lived RealtimeKit participant token returned for an authorized call.

**Architecture note:** if a dedicated Cloudflare Worker is a mandatory deployment boundary, that Worker is currently missing from the repository. No new Worker was invented during this audit.

## Call-session verification

Reviewed `supabase/functions/nexo-call-session/index.ts` and its security tests.

Verified in source:

1. Supabase Gateway JWT verification is enabled on the deployed function.
2. The function calls Supabase Auth `getUser()` with the caller's Authorization header.
3. MFA/AAL is checked before crossing into service-role operations.
4. The active-session RPC is checked before privileged call work.
5. The caller must be an active conversation member.
6. 1:1 calls require friendship and reject blocks, restrictions and pending/declined message requests.
7. Call creation is rate-limited.
8. Provider meeting creation happens only after those authorization checks.
9. Provider participant tokens are issued server-side.
10. Provider credentials are never returned to the Android client.
11. Join operations atomically claim the invitation before requesting the provider token.
12. Unauthorized/non-members cannot receive a participant token.

### New reliability fix

A provider meeting could previously become orphaned if the Supabase `call_sessions` insert or participant insert failed after Cloudflare created the meeting.

The call-session function now deactivates the Cloudflare meeting when either database insert fails.

The patched function was deployed to the destination as Edge Function version **2**, with `verify_jwt=true`.

## Push verification

Reviewed:

- `supabase/functions/nexo-push-worker/index.ts`
- `supabase/functions/_shared/nexo_push_payload.ts`
- `supabase/functions/_shared/nexo_push_payload_test.ts`
- `app/src/main/java/com/nexo/community/NexoFirebaseMessagingService.kt`

Verified in source/tests:

1. Push worker requires a POST request.
2. Supabase Edge Function JWT verification is enabled.
3. The worker additionally requires JWT role `service_role`.
4. FCM service-account credentials remain server-side.
5. FCM messages use an explicit data-field allowlist.
6. Arbitrary queue payload fields are not spread into FCM.
7. Direct/group message previews are replaced with generic text.
8. Encrypted-message previews remain generic.
9. Incoming-call pushes use a 90-second TTL.
10. Incoming-call payloads contain IDs/metadata rather than provider credentials.
11. Invalid FCM tokens with `UNREGISTERED` are deactivated.
12. Android registers FCM tokens against the authenticated Supabase user/device.
13. Android does not log the FCM token value.
14. Android creates the local notification from the data payload.

The destination push worker was previously running a privacy-weaker implementation that included an FCM `notification` block and did not apply the repository's current generic-message policy. The current repository implementation was deployed as Edge Function version **2**, with `verify_jwt=true`.

## Automated verification

Latest GitHub Actions run for the current code checkpoint:

- Migration filename guard: **passed**
- Migration reconciliation inventory guard: **passed**
- Migration SQL token comparison: **passed**
- Security-invariant SQL structure guard: **passed**
- Friend/group push migration source contract: **passed**
- Edge Function security gate tests: **passed**
- Push payload privacy/delivery contract tests: **passed**
- Registration client-IP trust tests: **passed**
- Integration-test target safety guard: **passed**
- Live Supabase security integration test: **skipped by configuration**
- Live two-account social/messaging test: **skipped by configuration**
- Android JVM test/build pipeline: still running at the time of this document checkpoint

## Two-physical-device acceptance checklist

### Device setup

- [ ] Device A and Device B use different NEXO accounts.
- [ ] Both accounts are active and have notification permission enabled.
- [ ] Both devices have fresh FCM tokens registered under the correct Supabase user.
- [ ] Both devices have current NEXO build.
- [ ] Device B is backgrounded/locked before ringing.

### Incoming call

- [ ] A starts a 1:1 audio call to B.
- [ ] Supabase creates exactly one call session.
- [ ] Cloudflare creates exactly one provider meeting.
- [ ] B receives an FCM wake-up within the 90-second call window.
- [ ] FCM payload contains only notification IDs/metadata.
- [ ] No provider token, Cloudflare API key, service-role key or Firebase credential appears in the payload.
- [ ] B can accept the call.
- [ ] B receives a provider participant token only after authorization.
- [ ] A and B join the same RealtimeKit meeting.
- [ ] Audio works in foreground and background states.
- [ ] End call terminates the provider meeting and local call state.

### Video

- [ ] Repeat the flow as a video call.
- [ ] Camera/microphone permissions behave correctly.
- [ ] Video join succeeds for both devices.
- [ ] Ending the call leaves no orphan provider meeting.

### Unauthorized cases

- [ ] A blocked user cannot start a 1:1 call.
- [ ] A non-member cannot join a group call.
- [ ] A revoked session receives no participant token.
- [ ] An AAL1 session requiring MFA receives no participant token.
- [ ] A stale/expired invitation receives no participant token.
- [ ] Direct HTTP access to `nexo-push-worker` with a normal authenticated-user JWT is rejected.
- [ ] A stale FCM token is deactivated after Firebase returns `UNREGISTERED`.

### Failure recovery

- [ ] Simulate provider meeting creation followed by DB insert failure; verify provider cleanup.
- [ ] Simulate participant insert failure; verify provider cleanup.
- [ ] Reject/decline a call and verify provider cleanup.
- [ ] Kill/restart the recipient app during ringing and verify the 90-second push boundary.
- [ ] Disconnect/reconnect network during an active call and verify lifecycle recovery.

**Live-device status:** not executable from this repository automation environment. The checklist remains open until two physical Android devices complete it.


# Source: docs/CODESPACES_BUILD.md

# Build NEXO in GitHub Codespaces

This workflow runs the Android build on a GitHub-hosted cloud Linux machine. Your personal device is only a browser/remote display if you choose to connect from it; it is not used as a build computer or self-hosted runner. The build does not consume GitHub Actions runner minutes.

## Free allowance and cost controls

Personal GitHub Free accounts currently include 120 Codespaces core-hours and 15 GB-month of Codespaces storage. A 2-core codespace consumes two core-hours for each active hour. This is separate from GitHub Actions included compute, but it is limited and is not unlimited free compute.

Before creating a codespace:
- Check the Codespaces section at https://github.com/settings/billing/usage.
- Do not add a payment method or increase a spending limit for this setup.
- Choose a 2-core machine.
- Stop the codespace whenever you are not actively using it.
- Delete it when you no longer need the environment; storage is counted while it exists.

If GitHub says the free Codespaces quota is exhausted, stop here. Do not enable paid usage.

## Create the cloud codespace

1. Open GitHub in a browser and sign in to the account that owns djashiq94/NEXO-Android.
2. Open https://github.com/djashiq94/NEXO-Android.
3. Confirm the repository is still private.
4. Tap **Code**, then **Codespaces**.
5. Tap **Create codespace on main**. If GitHub offers machine choices, select the smallest 2-core option.
6. Wait for the browser-based VS Code environment to finish creating the container. First setup downloads the Android SDK and Gradle and may take several minutes.
7. Let the setup terminal finish. Do not paste passwords, personal access tokens, Supabase service-role keys, or other secrets into the terminal.

## Build the debug APK

Before the first release from this Codespace, complete the **One-time signing setup for in-app updates** section below. It must finish successfully before building, so future APKs have the same signing certificate as the app currently installed on your device. You only need to sync the key once.

After that one-time setup, open the Codespaces terminal (Terminal > New Terminal) and run:

    git pull origin main
    bash ci/build-apk-codespaces.sh

The script runs Android JVM unit tests, builds the four ABI-specific debug APKs, and verifies their signing certificate against the shared GitHub key. When the Codespaces secret `NEXO_APPWRITE_API_KEY` is configured, it publishes all four ABI APKs to Appwrite Storage and verifies the release manifest. Without that secret, the APK build completes but publication is skipped; no APK is uploaded to either provider.

The release build produces four ABI-specific APKs: `nexo-arm64-v8a.apk`, `nexo-armeabi-v7a.apk`, `nexo-x86_64.apk`, and `nexo-x86.apk`.

    artifacts/nexo-arm64-v8a-debug.apk
    artifacts/nexo-armeabi-v7a-debug.apk
    artifacts/nexo-x86_64-debug.apk
    artifacts/nexo-x86-debug.apk

For normal updates, use **NEXO → Settings → App updates → Check now** after the script confirms publication. The Explorer download is available for manual testing, but the in-app updater is the preferred installation route.

## One-time signing and Appwrite release setup

The APK currently installed from this Codespace is signed with this Codespace's Android debug keystore. GitHub Actions must use that exact same certificate, or Android will reject an update and may require uninstalling the installed app.

1. Keep the Codespace used to build the currently installed APK until the key sync succeeds. Do not delete or recreate it beforehand.
2. Pull the latest scripts and run the signing-key sync helper:

       git pull origin main
       bash ci/sync-debug-signing-key.sh

3. The helper verifies that `~/.android/debug.keystore` matches the previously built universal APK or the arm64-v8a APK created by this Codespace, then uploads that exact key without printing or committing it to:
   - GitHub Actions repository secret `NEXO_DEBUG_KEYSTORE_BASE64`.
   - GitHub Codespaces user secret `NEXO_DEBUG_KEYSTORE_BASE64`, restricted to `djashiq94/NEXO-Android`.
4. In Appwrite Console, create a narrowly scoped API key for the isolated NEXO Appwrite project. Grant only `files.read`, `files.write`, `rows.read`, and `rows.write`. Save the key in:
   - GitHub Actions repository secret `NEXO_APPWRITE_API_KEY`.
   - GitHub Codespaces user secret `NEXO_APPWRITE_API_KEY`, restricted to `djashiq94/NEXO-Android`.

   The Codespaces secret is separate from the Actions repository secret; add it to the Codespaces secrets settings as well. Never paste the API key into source, `local.properties`, shell history, terminal output, or the Android app.
5. GitHub may open a browser/device-code sign-in during signing-key sync. Complete it in the account that can administer this private repository, granting the requested `repo` and `codespace` scopes. The default Codespaces token cannot manage these secrets; the helper deliberately uses the separately stored GitHub CLI login.
6. If the helper reports a signing-certificate mismatch or cannot save either signing secret, stop. Do not install another APK or uninstall NEXO. The currently installed app must keep its original certificate.
7. Once the signing secret and Appwrite API key are saved, run:

       bash ci/build-apk-codespaces.sh

   The script verifies the shared signing key, runs JVM tests, builds the four ABI APKs, verifies signatures, uploads the four ABI variants to Appwrite, verifies file metadata and public-read access, writes and reads back the `latest` manifest, and only then removes older Appwrite release APKs.
8. When the script confirms the Appwrite manifest has been publicly verified, install through **NEXO → Settings → App updates → Check now**. Prefer the in-app updater; it chooses the device-compatible ABI and checks the checksum, package, version and signing certificate before asking Android to install.

The GitHub Actions workflow still requires the signing secret `NEXO_DEBUG_KEYSTORE_BASE64` before APK packaging. If the Appwrite key is missing on an ordinary push, the build can complete but publication is skipped. A manually requested publication fails clearly when `NEXO_APPWRITE_API_KEY` is missing.

Codespaces and GitHub Actions use `ci/publish_appwrite_release.py`. The Android updater checks the Appwrite release row first and temporarily falls back to the legacy Supabase manifest so existing installations can bridge to Appwrite. Supabase user data and media references are not changed by APK publication.

## Stop the codespace

When finished, open https://github.com/codespaces, open the menu for the NEXO codespace, and choose **Stop**. Do not leave it running in the background.

## Scope and limitations

- This is a manual build environment, not an always-on CI runner.
- It does not run Android emulator UI tests.
- It publishes the NEXO APK variants and update manifest to Appwrite only when `NEXO_APPWRITE_API_KEY` is configured; the release script verifies all four file uploads and the public manifest read-back before cleanup.
- It does not deploy Supabase migrations or change the production database. The retired Supabase APK publisher is not called by this build script.
- The build script does not require or expose Supabase service-role credentials. The Appwrite release API key is kept in a GitHub Codespaces secret and passed only to the publisher process.
- The APK is a debug build, not a production-signed release.
- Codespaces quota and machine availability are controlled by GitHub and can change.


## Verified Codespaces build — 8 December 2026

The owner reported a successful run of `bash ci/build-apk-codespaces.sh` from the Codespaces terminal on the exact current `main` source commit:

| Field | Result |
|---|---|
| Source commit | `15c60783f433851d477ef91d5629368d34be89f8` |
| Version | `0.2.3+cs.15c60783` |
| Version code | `2026120800` |
| Migration filename fixture suite | Passed |
| Full repository migration filename check | Passed: 113 files, only the four documented legacy collision groups |
| Gradle JVM unit-test task | `:app:testArm64V8aDebugUnitTest` — BUILD SUCCESSFUL |
| APK assembly | `:app:assembleArm64V8aDebug` plus the three remaining ABI assemble tasks — BUILD SUCCESSFUL |
| Universal debug APK | `artifacts/nexo-universal-debug.apk` (61 MB) |
| ABI APK publication | arm64-v8a (44,910,538 bytes); armeabi-v7a (43,097,536 bytes); x86 (44,829,336 bytes); x86_64 (46,252,719 bytes) |
| Update manifest | `nexo-app-updates/latest.json` uploaded, read back and verified |
| Final script result | `NEXO APK build and in-app update publication completed.` |

The build completed despite non-fatal Kotlin/Java deprecation and Media3 annotation warnings. It did not run the Android emulator/Compose instrumentation suite or the Deno/SQL integration suites; those remain separate acceptance gates. The output reports the JVM test task as successful but does not include a test-count summary, so this record does not invent one.

The four ABI artifacts and the update manifest were published through the existing authenticated app-update publisher. The universal APK remains in the Codespaces workspace at the path above. This was a debug build, not a production-signed release.


## Pinned Deno security tests in Codespaces

The Codespaces builder now invokes `ci/test-deno-codespaces.sh` after environment prerequisites and before Gradle/JVM/APK work. It installs the official Deno **2.9.8** Linux binary for x86_64 or AArch64 only when needed, verifies the archive SHA-256 from the immutable official GitHub release metadata, records/verifies the installed executable checksum on reuse, and runs:

| Test file | Current Deno test cases |
|---|---:|
| `supabase/functions/nexo-call-session/security_test.ts` | 6 |
| `supabase/functions/_shared/nexo_push_payload_test.ts` | 5 |
| `supabase/functions/_shared/nexo_registration_client_ip_test.ts` | 7 |
| `supabase/tests/integration_test_safety_test.ts` | 6 |
| **Total** | **24** |

These four suites import local source only and require no Supabase credentials, network permission, destructive-test approval or database access. The live security and social/messaging integration suites are deliberately excluded; they remain gated on dedicated non-production project/account credentials and the explicit mutation allowlist.

GitHub Actions uses the same pinned Deno 2.9.8 version. The Codespaces runner is now wired in source but has not yet been executed; the next current-main Codespaces build must show the actual Deno test summary before this gate can be marked complete.

Deno release provenance:
- [Official Deno v2.9.8 release](https://github.com/denoland/deno/releases/tag/v2.9.8)
- [Deno manual installation and release-checksum guidance](https://docs.deno.com/runtime/getting_started/installation/)


### Deno runner source validation

On 8 December 2026, the checked-in `ci/test-deno-codespaces.sh` content was mirrored into a temporary shell file and `bash -n` completed successfully. The current assistant execution environment does not contain a Deno binary, so the four Deno suites were not run here. The Codespaces builder itself also executes `bash -n` against the checked-out helper before invoking it, then fails fast if any Deno test fails.


## JVM test result summary

After `:app:testDebugUnitTest` succeeds, the Codespaces builder parses all `app/build/test-results/testArm64V8aDebugUnitTest/TEST-*.xml` reports and prints the aggregate test count, failures, errors, skipped count, suite count and report count. It fails closed if no reports or no test cases are found, any report is malformed, or failures/errors are present. This makes the next build's JVM test count available for the README acceptance record.

The summarizer's aggregation logic was checked with synthetic JUnit XML fixtures (two suites, five tests, one skipped, zero failures/errors). This is only a parser/aggregation check; it is not evidence that the NEXO JVM test suite has run after the latest source changes.

## Latest owner-reported build — 8 December 2026



- **Source commit:** `6229b47164a87c972698f0f35039a75f82158e6f`
- **App version:** `0.2.3+cs.6229b471`
- **Version code:** `2026120801`
- **Migration filename guard:** passed (113 files; four documented legacy collision groups only).
- **Pinned Deno:** 2.9.8 installed and executed; all four pure suites passed **24/24**.
- **Android JVM:** `:app:testDebugUnitTest` passed; **207 tests, 0 failures, 0 errors, 0 skipped; 32 suites / 32 XML reports**.
- **APK:** `:app:assembleDebug` passed and produced `artifacts/nexo-universal-debug.apk` (reported 61 MB).
- **Release publication:** all four ABI APKs (arm64-v8a, armeabi-v7a, x86_64, x86) uploaded; `latest.json` published and read back; publisher reported successful verification of all four ABI records.
- **Warnings:** Kotlin API/deprecation/redundant-nullability warnings remain in LiveFeedScreen, NexoProfileAlbumsScreen and OtherUserProfileScreen. Native libraries that could not be stripped were packaged unchanged; Gradle still completed successfully.
- **Scope boundary:** This command does not execute Compose instrumentation, SQL/live integration tests or physical-device acceptance. No production migration or Edge Function deployment was performed.

The owner pasted the complete successful terminal output in the development conversation on 8 December. The connected assistant did not independently control the Codespaces terminal.


## 8 December 2026 — Compose instrumentation compile repair awaiting rerun

The owner supplied an emulator-test log from `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`. Gradle reached `:app:compileDebugAndroidTestKotlin`, but Android-test Kotlin compilation failed; no test methods ran. The reported source issues were corrected in 16 test files on the existing `main` branch, through commit `6662318ad4e6845dc0cfd4b746aaf48e07cc7d65`. Changes are confined to `app/src/androidTest`: import/API corrections, Compose state delegate imports, separate text-field actions, and the missing photo-filter arguments/assertions for the Story overlay test. No production Android source or backend/production data was changed.

**Next required validation:** pull the latest `main` and rerun `./gradlew connectedDebugAndroidTest --stacktrace --console=plain` on the Codespaces emulator. Do not mark the Compose instrumentation gate complete until Android-test Kotlin compilation and all instrumentation tests succeed. The successful Deno/JVM/APK run recorded above remains attached to source `6229b47164a87c972698f0f35039a75f82158e6f`, not this newer repair head.


## 8 December 2026 — Compose test dependency resolution follow-up

A second owner-supplied `connectedDebugAndroidTest` run showed `androidx.compose.ui:ui-test-junit4` unresolved with an empty version in `debugAndroidTestRuntimeClasspath`, plus an invalid top-level `onNode` import. The app Compose BOM was not constraining the Android-test dependency configuration. Added the same `2024.12.01` Compose BOM to `androidTestImplementation`, and removed the top-level `onNode` import because it is provided as a Compose test-rule member. Commits: `93523e7f6f501ae92c0f9334656e62a1c79b55df` and `773cb2a183370465fd78f06a49533e133f3e80bb`.

The push-triggered Actions run `47994090249` failed before any workflow step (`steps=null`), so it did not compile or execute the tests. **The Codespaces dependency-resolution and instrumentation run still needs to be repeated on latest `main`.** Do not treat this source correction as test-pass evidence.


## Running Compose instrumentation from Codespaces

The standard Codespaces setup installs Android platform tools, platform 37 and build-tools 37.0.0, but intentionally does not install an emulator or a large system image as part of every Codespace creation. Therefore, running `./gradlew connectedDebugAndroidTest` directly with no ADB target will compile/package the instrumentation APK and then stop with `DeviceException: No connected devices!`.

Use the opt-in helper from the repository root after pulling current `main`:

```bash
bash ci/run-compose-ui-tests-codespaces.sh
```

The helper checks for an already connected ADB device. When none is online, it installs the Android Emulator and API 35 Google APIs system image, creates a Pixel 6 AVD using the API 35 Google APIs x86_64 system image on an x86_64 Linux host, starts it headlessly using TCG software CPU emulation (`ANDROID_I_WANT_MY_TCG=yes`, `-accel off`) and the current `-gpu software` renderer, waits up to 900 seconds for Android boot completion, runs `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`, and shuts down the disposable emulator when the command exits. First use downloads the emulator and system image; later uses reuse the installed SDK packages and AVD. It does not publish an APK or change any backend/production data. The boot timeout is 900 seconds by default and can be changed with `NEXO_EMULATOR_BOOT_TIMEOUT_SECONDS`.

### Latest owner-reported instrumentation result — 8 December 2026

- `:app:compileDebugAndroidTestKotlin` completed successfully.
- Android-test resource processing, Dex tasks and `:app:packageDebugAndroidTest` completed successfully.
- Remaining compiler output was deprecation warnings for the legacy `createComposeRule` API; they are not compilation errors.
- `:app:connectedDebugAndroidTest` failed because ADB had **no connected devices**. No Compose test methods ran, so the emulator execution gate remains open.
- The helper `ci/run-compose-ui-tests-codespaces.sh` was added in commit `2833293763c75fca8a75b7a722b144a33286061b` and hardened in commit `559edc24d2c3b7456608eec2a78f5d544b26eb28`; its source passed `bash -n` after the portability and timeout updates. The assistant session cannot independently boot the owner's Codespace emulator, so actual test output is still required.


### Emulator host compatibility

The opt-in helper targets x86_64 Linux Codespaces. It exits with an explanatory message on Linux ARM64 instead of trying to run an SDK emulator host package that is not generally shipped for Linux ARM64. The emulator's software CPU mode is very slow compared with KVM and is intended as a best-effort fallback. The helper uses a 900-second boot timeout by default. See the Android Emulator command-line and acceleration documentation: https://developer.android.com/studio/run/emulator-commandline and https://developer.android.com/studio/run/emulator-acceleration.


## Emulator startup troubleshooting — X11 host library

A Codespaces run reported that the emulator process exited before boot with `libX11.so.6: cannot open shared object file`. This is a Linux host shared-library issue, not a Compose/Kotlin source error. The SDK XML schema warnings printed by `sdkmanager` were non-fatal because it completed downloading/unzipping the packages.

The opt-in helper now installs the emulator package before choosing the executable and prefers `emulator-headless` when present. Recent Android Emulator releases provide a Linux headless build without the X11/PulseAudio dependencies. When only the standard emulator binary is available, the helper checks its linked libraries with `ldd`, installs `libx11-6` if `libX11.so.6` is specifically missing, and reports any remaining missing libraries before attempting to boot.

After pulling latest `main`, retry:

```bash
bash ci/run-compose-ui-tests-codespaces.sh
```

No boot or Compose instrumentation pass has yet been recorded for the latest helper revision. The script still uses the x86_64 host check, API 35 AVD, TCG/software CPU mode and 900-second boot timeout.

Official references: https://developer.android.com/studio/releases/emulator and https://chromium.googlesource.com/chromium/src/+/HEAD/docs/android_emulator.md.


The helper selects launch flags by executable: `emulator-headless` is inherently headless and does not receive `-no-window`; the standard `emulator` fallback receives `-no-window`. This adjustment is in commit `3396523ac944231001b0dd50923815ea8e63acef` and still needs a Codespaces boot/test run.


### Emulator graphics backend follow-up — SwiftShader

The next owner-supplied run cleared the direct `libX11.so.6` dependency, but Android Emulator 37.3.10 still exited during EGL/GLES initialization: `-gpu software` selected the ANGLE/`swangle` GLES backend, whose library attempted to load `libXext.so.6`. The helper now explicitly starts with `-gpu swiftshader` and exports `ANDROID_EMU_VK_ICD=swiftshader` so both software graphics paths use SwiftShader. This avoids selecting the ANGLE backend that caused the reported crash. The standard emulator's direct `libX11.so.6` host dependency check remains in place.

Pull the latest `main` and retry:

```bash
git pull --ff-only origin main
bash ci/run-compose-ui-tests-codespaces.sh
```

This adjustment is not yet boot-tested. Keep the Compose instrumentation gate open until the AVD boots and Gradle reports all instrumentation tests complete. Android's official guidance lists `swiftshader` as a software graphics mode and describes it as suitable for headless servers without host GPU/OpenGL libraries.


### SwiftShader X11-XCB runtime dependency

The latest headless boot attempt confirmed that both Vulkan and GLES selected SwiftShader, but the emulator then reported that it could not load `libX11-xcb.so.1`. This is a dynamically loaded library, so the earlier `ldd` check against the launcher does not list it. The helper now checks the host library cache and installs Debian's `libx11-xcb1` package if missing. The existing `libx11-6` fallback remains for the emulator launcher.

The next run should use:

```bash
git pull --ff-only origin main
bash ci/run-compose-ui-tests-codespaces.sh
```

The package is documented by Debian as the Xlib/XCB interface library and provides `libX11-xcb.so.1` on amd64. The helper change is a targeted host prerequisite only; it does not change NEXO runtime code or backend state. Emulator boot is still unverified.


The subsequent helper refinement in commit `aa6cb7574cd061010eb5cd1167b103d0585cca45` makes the `ldconfig` probe read the full output rather than exiting early on the first grep match; this avoids an unnecessary upstream SIGPIPE with `pipefail` enabled.


### Android emulator ports are not browser previews

The emulator helper uses Android's console/ADB TCP ports, not an HTTP server. In particular, port 5554 is the emulator console and 5555 is its ADB transport; port 5037 is the local ADB server. A browser URL ending in `-5554.app.github.dev` that returns HTTP 502 is therefore not a valid emulator health check.

The dev-container configuration now ignores automatic forwarding for port 5037 and emulator ports 5554–5585. If port 5554 is already forwarded in the current Codespaces session, open the **Ports** panel and choose **Stop Forwarding Port** for that row, then close the browser tab. This does not stop the emulator itself. The updated port attributes take effect when Codespaces applies/reloads the dev-container configuration.

Check the emulator in the terminal:

```bash
adb devices -l
adb -s emulator-5554 shell getprop sys.boot_completed
```

If ADB does not list `emulator-5554 device`, inspect `build/nexo-codespaces-emulator.log`. The browser 502 alone says nothing about whether the AVD booted.


### 8 December 2026 — Android Emulator 37.3.x does not fit no-KVM x86_64 Codespaces

The owner-reported run showed Emulator 37.3.10 using the forced TCG path (`-accel off`) and stopping before Android boot completed. Host memory/cgroup diagnostics showed 4.1 GiB available and no OOM events or kills. This was not established as a memory problem or a SwiftShader/X11 dependency failure.

The compatibility risk is the emulator CPU mode: reports show that Emulator 37.3.10 refused to run x86_64 guests without hardware acceleration when TCG was not explicitly opted into, while Emulator 37.2.13 retained a TCG fallback on a no-KVM Linux host. The owner-provided helper did set `ANDROID_I_WANT_MY_TCG=yes`, so this version difference is a strong compatibility concern but is not yet proven to be the sole cause of the reported shutdown ([Mozilla Bugzilla #2095683](https://bugzilla.mozilla.org/show_bug.cgi?id=2095683)).

The helper now installs the API 35 Google APIs image and platform tools, then installs checksum-pinned **Android Emulator 37.2.13** from Google's official redirector (`emulator-linux_x64-16740729.zip`) rather than `sdkmanager`'s latest release. The SHA-256 is verified before replacing the SDK emulator folder. The helper retains `ANDROID_I_WANT_MY_TCG=yes`, checks KVM with `-accel-check`, and launches with `-accel auto` so it uses hardware acceleration when available and otherwise falls back to TCG on the pinned release. SwiftShader remains the graphics renderer. It also reports the emulator process exit status if startup fails. This is a test-tool compatibility pin only; it does not affect the NEXO app's build toolchain or normal APK builder.

Run after pulling current `main`:

```bash
git pull --ff-only origin main
bash ci/run-compose-ui-tests-codespaces.sh 2>&1 | tee build/compose-ui-test-run.log
```

The first run downloads the pinned emulator archive (about 350 MB) and verifies its SHA-256. Emulator boot and Compose instrumentation execution still need owner-provided terminal evidence. Do not close the Compose/M0 gate until `sys.boot_completed=1` and Gradle reports the instrumentation result.

Sources: [Android VM acceleration requirements](https://developer.android.com/studio/run/emulator-acceleration), [Mozilla report on Emulator 37.3.x x86_64 hardware-acceleration requirement](https://bugzilla.mozilla.org/show_bug.cgi?id=2095683), [Emulator archive listing with the 37.2.13 Linux package/checksum](https://www.androiddevtools.cn/android-emulator).

The helper runs `emulator -accel-check` before launch. When KVM is available it uses `-accel auto`; when KVM is absent it explicitly selects `-accel off`, while retaining `ANDROID_I_WANT_MY_TCG=yes`. Android's command-line documentation states that the opt-in environment variable is required for software CPU emulation. The latest owner run had `-accel auto` despite `/dev/kvm` being absent, which explains the exact `x86_64 emulation currently requires hardware acceleration` error. The helper now selects the documented TCG mode for this case and still captures the process exit status if another startup failure occurs.


### 8 December 2026 — Local Codespaces emulator is blocked without KVM

The latest owner run used pinned Emulator 37.2.13 with the explicit TCG mode (`-accel off` and `ANDROID_I_WANT_MY_TCG=yes`). SwiftShader initialized and both required X11/XCB libraries loaded. The emulator then segfaulted (exit status 139) during startup, before `sys.boot_completed`; the Compose instrumentation suite never started. The previous `-accel auto` attempt failed because `/dev/kvm` is absent. The `stop: Not implemented` line is present near the end of the log but does not prove the root cause by itself.

The Codespaces local helper now requires a usable `/dev/kvm` when it must start an AVD. It exits early with a clear explanation on a no-KVM host rather than spending time re-running TCG, which already crashed in this environment. An already-connected ADB device can still be used by the script.

A separate `.github/workflows/compose-ui-tests.yml` workflow has been added for the KVM-capable GitHub-hosted Linux runner. It installs the KVM udev permission rule, verifies `/dev/kvm` is present/readable/writable, starts an API 35 Google APIs x86_64 Pixel 6 emulator with hardware acceleration, and executes `connectedDebugAndroidTest`. It does not publish APKs or access Supabase. GitHub's hosted-runner KVM availability guidance: [hardware-accelerated Android virtualization for 2-vCPU Linux runners](https://blog.github.com/changelog/2024-04-02-github-actions-hardware-accelerated-android-virtualization-now-available/). Action usage: [ReactiveCircus Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner).

The earlier TCG instructions in the preceding troubleshooting notes are historical and are **not** the recommended path for this particular Codespaces host. The Compose test gate remains open until the new workflow produces a completed Gradle test result.

### 8 December 2026 — KVM-backed GitHub Actions workflow did not receive a runner

The dedicated `.github/workflows/compose-ui-tests.yml` workflow was triggered on commit `18c5913b61187ff139fdfadce90dc565288de96f` as run `48012158880`. It was retried once. Both attempts terminated in about two seconds before any step ran:

- Attempt 1: job `147292436674`, `runner_id=0`, empty `runner_name`, `steps=[]`, no logs.
- Attempt 2: job `147292846058`, `runner_id=0`, empty `runner_name`, `steps=[]`, no logs.

The workflow never reached checkout, KVM setup, emulator installation or Gradle. This is a runner assignment failure, not a Compose test failure or workflow-step error. For private repositories, GitHub Actions uses the account's included compute quota and additional usage is billable; check the run's summary annotation, **Settings → Billing and plans → Usage** (Actions minutes/spending limit), and **Settings → Actions → General** (hosted-runner policy). If those settings are valid and the zero-runner failure persists, send GitHub Support both job IDs and run ID `48012158880`. GitHub's documentation: [Actions billing and usage](https://docs.github.com/en/actions/concepts/billing-and-usage); [workflow troubleshooting](https://docs.github.com/en/actions/how-tos/troubleshoot-workflows).

The Compose instrumentation gate remains open. No Android emulator started in this workflow, so it provides no test pass/fail data. The local Codespaces helper already exits early when `/dev/kvm` is unavailable.

### 9 December 2026 — Compose keyboard type imports in shared form field

The Codespaces build on source `dcf90f9852753aa49cc26c2ec883a6022ff9522e` passed the migration filename guard and all 24 pure Deno security tests, then failed at `:app:compileDebugKotlin`. The new shared `NexoOutlinedTextField` had imported `KeyboardOptions` and `KeyboardActions` from `androidx.compose.ui.text.input`. The correct Compose package is `androidx.compose.foundation.text`, as already used elsewhere in NEXO. Both imports were corrected in commit `f97af7323631461a88fc2c9725216fa2d82c51db`. The targeted JVM test, Android-test source compile and APK assembly did not run past this production compilation error. Re-run the owner-side Codespaces commands after pulling the fix; no build pass is claimed yet.


## Owner-reported APK build success after the Compose import correction — 9 December 2026

The owner confirmed that the Codespaces APK build completed successfully after the shared-field component's `KeyboardOptions` and `KeyboardActions` imports were corrected in commit `f97af7323631461a88fc2c9725216fa2d82c51db`.

The confirmation did not include the exact source SHA, generated version, JVM/Deno test totals, APK variant/signature summary or publication read-back. Record this only as an owner-reported APK build success; do not infer those missing details or treat it as Compose emulator, backend integration, two-device or Crashlytics acceptance.

The latest `main` head inspected before subsequent typography changes was `cbe9b5289a5e54e7d0e59f642afadb329ed2f0db`. Later UI source commits `14cc5f2294122287e100ed9cc032b8f42c62a5c2` and `6ffb1b19ec7335e3a979320366229e552f10a6cd` centralize two Story display text styles; `f2a202f16afb17ba74f4523d1b30f2316e0ef213` and `d99731e1b963ace03e68c51e002d64660bf93e33` extend and adopt the shared empty-state component. Those changes were then followed by shared-field API and screen commits `c623a1e1a53ce45b39dc6daecb700ef78a0b1b9d`, `3b70604139ca0101a9cbdd091d0a44f342f0e994`, `9a0e3013db3c882191f24ec23f7f457df2becdd6`, `6d1dda7e8c4df1546b98cdb5c487e86a4068a9fc`, `80f7d5f63cb79e8614d1bae45ed8490c8a59a2dd`, `c13a0785cd00c1010290a46c7f50e8436427bbc0`, `944d713d1885a324d7d947e369c54d3e92501a84`, `a720a0a7348eba846adf9bfb0494c52b0b85541f`, `245ec1c0003441b2af3a58246f432f2fb64f73a7`, `f1e107bb283ca596530558205f3ca2f296f84cd1`, and Compose regression `114b74d0f76f3d8d8ef3b2070163e06d12c763e8`; the trailing-icon parameter was then appended to the end of the shared-field signature in `62e17ae7463981ddb7054675b7780e78ebdf7920` to preserve positional-call compatibility. Subsequent shared-state commits `3b9a4571ee45ef21e34df4fffc6af42a73739553`, `35061dda80fed43e815979e221781c8b056e015b`, `5a82f8311d3ab24ddaad5acfe9e5c5cd9bb3c36c`, `4f4329bd8b9e3a0e0eda669e2c156f9dc8c71d78`, `73b01cb0ae0125cc4cb806a1c004415bdd0fea74` and `ec6f087a869d8f3058751a51a9ddcdb357b4f852` preserve the Home feed title size/weight through shared tokens, and the stale-import cleanup commits `fab9119f24c26ea9af2a03f4170d17e59f697528`, `fb546907205049ed35820eb8ce77446c7b104efb`, `296618c1e603c1f2631244b94f403544c4dcdd8c`, `26ee888d083bedd9b1b1d9b47abff4775f6ed469` also postdate the owner-reported build. The Home empty-state refinements are commits `73b01cb0ae0125cc4cb806a1c004415bdd0fea74` and `ec6f087a869d8f3058751a51a9ddcdb357b4f852`, and compact-state Compose source coverage is commit `852d64490db4a144940ef78e5a0ac0702de0af0a`. The NEXO type-scale updates are typography commit `988c6e16040767114ed083c0c5872a22d37ac24a` and Compose regression `668a3ebf6bcc4a56fa84ff9d2ac3d0b1478a27a4`; Compose run #229 / `48252721307` also failed before steps (`steps=null`). Shared-surface test commit `78b47a5a8eb019620bbcae5ca8a69a47a75f5cc2` triggered Build #1975 / run `48253172329` and Compose #230 / run `48253172388`; both again failed before steps (`steps=null`), so neither provided code verification. Build #1971 / run `48252233855` and Compose #226 / run `48252233884` failed before any steps (`steps=null`); they are runner-start failures and provide no compile/test result. The current source audit now finds the only direct Material `OutlinedTextField` call inside the shared wrapper; current-source reads of the audited screens show their generic Card/Button/TextButton primitives are routed through NEXO wrappers. All listed UI source changes require a fresh current-main build and Compose verification.



## Additional shared UI source changes after the owner-reported APK build

The following NEXO radius-token commits were created after the owner's successful APK build and have only been source-read-back; they still require a current-main Gradle/JVM/APK and Compose run:

- Chat: `89c603eaa01b85dfb978912522e2ecd9725f1411`
- Video player: `88985d1411983fa8f993e7224506d221d30eec3f`
- Contact QR: `d1892d210d33da784bf770f98de62e9e38dad8c1`
- Stories: `7a2a3141da9ac1acc124916fe74272a6b7f97315`
- Edit Profile: `75e82fc6dea1ca1a2c981d8ba077281a3a41293e`
- Featured Profile: `20270e2f30249ddbe065f494f55e95465868ca54`
- Profile: `2f55f4695190e94d4d4a551fc92f36f1e1ef41b9`
- Home feed: `3480c98bfce5cc77e0b0bdbb5e8108cfec06af68`
- Discover: `9ca2ee0bdc78b7623075a28aeaf2365ca94085bd`
- Profile Albums: `bf845c5330d40aca7a5163fe76c2127c20b0ce40`

This migration replaces only exact existing 8/12/16/20dp corner-radius literals with equal-valued `NexoRadii` tokens. It does not change visual dimensions. No successful build/test is claimed for these commits.



## Page-heading semantics follow-up — current-main build required

The shared TalkBack heading wrapper, test and page migrations postdate the owner-reported APK build:

- Component: `f6f09c4a38b92ea879e34c14330a9272b16b9bb2`
- Compose semantics test: `b074ec190fde425b8741fe2032eab907c2e45fd7`
- Page migrations: `496d4a228c1eed39132fabd239d86566f53820f9`, `b088ab92c9680b3043e338a319cd24da43f01b46`, `7db033fbb01b38f22ba2ce441768e462d8c38ae1`, `9da0c85c68f9664b58750dabccddf61536df4bad`, `af40f6ec0dacdf13d48dc44fbcdf1fa7147f2b1e`, `9065dd39124463c76f092786b49b80ba3cd9568c`, `d5895fcc03d2f53a750ed897f6aa25fa2c851189`, `8423b4ef8ed2e4e00061c8be9d42ab7dfecc1f4f`, `b1e17bf621c752ee7d5e1c54aee1d2b0039e83a6`, `488aba758d8d5a7095b0c45c6261d30541aba5a0`, `1ea516235f55c730da053007d2cec27de476bad2`.

A full current-main APK/JVM build and Compose run are still required before these changes are marked verified. The code change adds TalkBack heading semantics only; UI text and typography are retained.



Latest accessibility source workflows: Build #1998 / run `48254210605`, Compose #253 / run `48254210631`, and Compose #242 / run `48253930011` all failed before any job steps (`steps=null`). No Gradle compilation or emulator tests were executed for the heading changes. The owner-reported APK build remains valid for its reported SHA only; it does not cover subsequent UI commits.



## Shared input focus test — latest hosted workflow result

- Test commit: `f7f7ed94115eb75689664839e0f2ff53f875398a`.
- Build #1999 / run `48254706309` and Compose #254 / run `48254706156` both failed before the first job step (`steps=null`). No checkout, Gradle compilation or Compose instrumentation ran.
- The new source regression requests focus through `FocusRequester`, asserts focus on the shared field and enters text. It remains unexecuted until the KVM/runner allocation issue is resolved.
- Run a fresh Codespaces build and Compose suite on current `main`; actual Android keyboard/IME and lifecycle focus restoration remain separate device acceptance items.



## Shared text-field IME action test — latest hosted result

- Test source commit: `494cd0b58028ae85a6b0be54f7bff0a4834301b6`.
- Build #2000 / run `48255110579` failed before the first job step (`steps=null`); no checkout or Gradle execution occurred. No Compose run was returned for this commit.
- The new regression exercises the `Done` IME callback through the shared text-field wrapper. It remains unexecuted until Codespaces or a working emulator/Compose runner can compile the latest `main`.

## 9 December 2026 — Subsequent owner-reported Codespaces build

The owner confirmed a successful Codespaces build after the shared Chat contrast hardening changes. The exact built HEAD, APK version, JVM/Deno totals, four-ABI hashes/signing details and update-manifest readback were not supplied. Record this as an owner-reported success only; it does not establish Compose emulator, live non-production Supabase, two-device or Crashlytics acceptance. The preceding detailed build record remains the latest fully traceable one.

### Static migration report validation added after that build report

The repository now includes ci/migration_reconciliation_guard.py and ci/test_migration_reconciliation_guard.py. They validate the checked-in CSV against the local SQL filename inventory and verify its exact-match flags. Both the Codespaces build script and Android Actions workflow invoke them. The owner-reported build predates this guard, so the next current-main Codespaces run must execute it. The guard does not query Supabase or reconcile historical deployment state.

## 9 December 2026 — Owner-confirmed build with migration inventory guard

The owner confirmed that `bash ci/build-apk-codespaces.sh` completed successfully after pulling main commit `7eeb37ddd577bc4c657d61c17b0fc3da23652412`. That script runs the new 12-test Python migration-report guard and checks the complete 113-file repository inventory before running the Deno/JVM/Gradle/APK pipeline. This is owner-reported script success for the named source commit; the message did not include APK version, hashes, JVM/Deno totals or manifest readback. Do not infer those details.

A subsequent integration-target hardening commit rejects non-standard HTTPS ports on otherwise matching Supabase project URLs. It postdates this successful build and needs another current-main Codespaces run.

## 9 December 2026 — Owner-confirmed current-main Codespaces run

The owner confirmed the full Codespaces builder completed successfully after synchronizing source commit `f9f1973440bf49bd0fa1efe29ee4feeb22aa7c50`. The `ci/build-apk-codespaces.sh` script runs the migration inventory unit/regression guard, the current four pure Deno test files (25 cases, including the additional non-standard-port rejection), and the JVM/Gradle/APK artifact preparation and in-app update publication sequence. Record this as an owner-reported successful full-script run on the named commit. The owner did not include the APK version, ABI hashes, JVM count, signature details or manifest readback, so those particulars remain unspecified.

Separate Compose instrumentation remains unverified: workflow #267 attempt 2 failed before any step (`steps=null`, independent step lookup empty). Live non-production Supabase integration and physical two-device acceptance also remain open.

## 9 December 2026 — SQL test source repair and next Codespaces verification

The SQL invariants file was restored from the last valid source revision and the subsequent notification/push assertions were preserved in one transaction. A five-test database-free Python structure guard is now included in `ci/build-apk-codespaces.sh` and `.github/workflows/android-debug.yml`. It detects duplicate rollback blocks, unmatched `$needle$` fragments, post-rollback text and missing key assertion families. This is not PostgreSQL execution.

The owner-confirmed full Codespaces build on `f9f1973` predates this new SQL structure guard. Android Actions Build #2014 / run `48278773519` for the repair commit failed before the first workflow step; it did not execute any checks. Next run `bash ci/build-apk-codespaces.sh` on current main to run the Python structural test and full build. The SQL security suite itself still requires an isolated non-production database; the sole connected Supabase project is production.

## 10 December 2026 — Exact full Codespaces build and four-ABI publication

**Source SHA:** `c00928f68c1ad53414b6c5e8b2472e12df01ca4d`  
**App version:** `0.2.3+cs.c00928f6`  
**Version code:** `2026121000`  
**Command:** `bash ci/build-apk-codespaces.sh`

The owner supplied the complete terminal output. All release-script gates before emulator provisioning passed:

| Gate | Result |
|---|---:|
| Migration filename baseline and fixture regression | Passed |
| Python migration reconciliation guard | 12/12 |
| Pure Deno Edge Function/security tests (Deno 2.9.8) | 25/25 |
| Python SQL-invariant structural guard | 6/6 |
| Android Kotlin/Gradle debug compilation | Passed |
| Android JVM unit tests | 249/249, 0 failures/errors/skips; 41 suites/reports |
| Universal debug APK assembly | Passed |
| Four-ABI APK signing/upload and update manifest publication/readback | Passed; four ABI records |

### Published ABI artifacts

| ABI | Uploaded size |
|---|---:|
| arm64-v8a | 44,992,438 bytes |
| armeabi-v7a | 43,179,440 bytes |
| x86 | 44,911,240 bytes |
| x86_64 | 46,334,623 bytes |

The publisher reported all four ABI uploads successful, then published and verified `latest.json` for `0.2.3+cs.c00928f6`. The universal debug APK was assembled locally at `artifacts/nexo-universal-debug.apk` (the user's terminal output reported 61 MB).

### Emulator / Compose boundary

The Codespaces host did not expose a usable `/dev/kvm`. The local Compose helper correctly refused to retry software-only TCG because an earlier TCG emulator process on this host had crashed with SIGSEGV (exit 139) before Android boot. This is a host capability limitation, not an APK/JVM build failure.

The dedicated `.github/workflows/compose-ui-tests.yml` workflow is configured to enable/check KVM on an Ubuntu 24.04 runner, launch an API 35 Google APIs x86_64 emulator, run `./gradlew connectedDebugAndroidTest --stacktrace --console=plain`, and upload instrumentation reports. The previous Compose #278 run (run `48283833506`, head `851c3b10486e73b41ca98251ab1c666aed5a4acd`) failed before steps. One controlled retry was accepted; its job `148865351106` is queued as of this record. Do not mark Compose instrumentation complete until the retry actually runs and its reports are inspected.

### What this build does not prove

- The six SQL checks inspect source structure only; they do not execute PostgreSQL security invariants.
- Migration CSV/file consistency is not proof that the 113 tracked migrations reproduce the 112 live ledger records.
- Live integration/social/messaging tests remain disabled until a dedicated non-production project and disposable accounts are available and approved.
- Compose UI, TalkBack traversal, real video first-frame rendering, media/call lifecycle, push delivery and physical-device acceptance remain open.

This exact Codespaces result supersedes the earlier build notes that lacked a source SHA, test totals, APK version or publication readback. It does not close the KVM/Compose or production-migration safety gates.



## 10 December 2026 — Accessibility source added after verified build

The exact successful build above is for `c00928f68c1ad53414b6c5e8b2472e12df01ca4d`. Subsequent UI-only accessibility commits were added afterward:

- Auth / registration / country dialog / password recovery headings: `69e9c724e53824ad9a3777acc9e5f1d44c113448`.
- Edit Profile page and section headings: `f5b9746ca81c2a940d183810958ab8919552f48d`.
- MFA security-check failure heading: `ef3ab3634681a4077ae59f47192369e928cbe3e4`.
- Compose regression for MFA failure heading: `4fc455479a572fea5fcd07f0372c410738832193`.

These changes only attach heading semantics through the existing shared component and preserve existing text styles/behavior. They require a fresh current-main Codespaces build and Android-test compilation; the 10 December successful build does not include them.

Android Build #2030 / run `48462524066` for the latest test commit failed before any step (job `148866201398`, empty step list). The single controlled retry of Compose #278 / run `48283833506` was attempt 2 and also failed before any step (job `148865351106`, empty step list; log download returned `BlobNotFound`). Neither failure provides source compilation or instrumentation evidence.


## 10 December 2026 — Owner build confirmation and root-tab state follow-up

The owner confirmed a successful Codespaces APK build after the Auth, Edit Profile and MFA heading-semantics commits. The exact checked-out source SHA, app version, test totals, ABI upload sizes and manifest readback were not included with that confirmation. It is recorded as owner-reported success without inventing those details.

The following root-tab state source changes were added afterward and are not covered by that build:

- Account-scoped `NexoAccountTabContent` helper: `ba4e74ae9bd04da5ff3237c2a905b4fcdc0b648f`.
- MainActivity integration for adaptive Messages and other root routes: `bc5b90cd906552835bf2c5320d101fd11e442ce9`.
- Compose regression for tab state round-tripping and account isolation: `457c00994d4b5fedc1b8ad748f59d439009ebb05`.

Android Build #2033 / run `48464191791` (job `148871873221`) and Compose #285 / run `48464191736` (job `148871873168`) both terminated before the first job step; independent step queries returned empty arrays. No Gradle or instrumentation step ran. A fresh Codespaces build is required for the tab-state source commits. The Compose/KVM and physical-device acceptance gates remain open.

## 10 December 2026 — Shared dialog migration and build guard

A further 30 direct Material AlertDialog call sites have been migrated to NexoAlertDialog across Settings, Chat, Groups, Home feed, Messages, MainActivity, Stories and Edit Profile. This applies the shared NEXO dialog surface and merged heading semantics while preserving each existing callback and action guard.

Added ci/test_shared_design_system_dialogs.py and integrated it into the Codespaces build script and Android Build workflow. It scans production Kotlin screen sources for direct Material dialog calls and allows the single delegation inside NexoDesignSystem.kt. Read-back confirms one direct Material dialog call remains, in that shared wrapper. The guard has not yet been executed by the owner in Codespaces; the hosted build/Compose runners remain separate verification gates.

Dialog migration commits: Settings 186918c1f40731fd6c9f1785a0148f68f5773423; Chat 5a9dcf5b1513938c7c6e70fdcb8cbd0dce81da80; Groups f98ac92ec3860dce6673b8ea02abb83f319e90e3; Home feed d307d51caad0572f5853d984f167f564954d7d05; Messages 7bcf2d9f00085889d8e1b34ca50aae92d81852bf; MainActivity ae2b1bc6f0e3a9e8d46e638e3747f0baabbd350e; Stories 7ca54e2f05946050226259f708a240feab7cc1ed; Edit Profile 4e8a4e3f2a25b8486c899c1e48eb126c931672e1; guard 6a5e63850152d3f887f2562674a97e7079b8b88a; build script 1b39d9a9e83522e14c82b5e3a0fb13b2b9868f0b; Android workflow 01454d2f1c4a26da78585be9eb5b997228d726cf.

The latest app source and build guard changes postdate the owner-confirmed APK build. No build or emulator result is inferred.
## 10 December 2026 — Home feed and comment retry-state follow-up

Added a pure `NexoFeedContentState` resolver and five JVM tests. Home feed now distinguishes loading, failed initial load, successful empty and existing content. A failed initial request renders the shared retryable error state instead of a success-empty message; cached posts remain visible during refresh and refresh failure.

The post Comments dialog's first-page load failure now has an in-place Retry action. The extracted initial loader resets cursors, blocks duplicate loads, propagates cancellation, catches exceptions and always resets its loading flag. Older-comment paging also converts thrown exceptions into visible errors without advancing the cursor.

Commits: feed resolver `f6b7c098bbb14c110d086b1e70223d22a4871f80`; JVM tests `278ec5d6be42f1ddd1c23e38ccb419063b8cce01`; LiveFeed integration `6dc2f800dfdf00206b9f8bbe00e42e7d9a86232e`; resolver wiring `bcee9a3f20593a2f33519d0e9e0004b7ec4e2bc1`; first-page comment retry `ded9169a63825f361ef4b503a6f521660797df16`; older-comment exception handling `11227f46c698b28ac70008f211a8b56976dd5894`.

These commits postdate the last owner-confirmed build. The new JVM tests and Compose behavior remain unverified until the next Codespaces build and working emulator test run.
## 10 December 2026 — Home Stories and Friends retry-state follow-up

Extracted the existing Home Stories and Friends fetch logic into reusable load functions. The Stories strip now displays the shared retryable error component, and HomeConnectionsStrip receives an explicit Retry callback. Its successful-empty message is separated from the load-error state. The initial request and retry reuse the same repository calls and pagination parameters.

Source commit: `188b2a67fbaab2b038973553487be811da1e53b3`. This source commit postdates the owner-confirmed APK build and still requires a fresh Codespaces compile/JVM run and Compose/device acceptance.


## 10 December 2026 — Build #2052 / Compose #304 runner status

Android Build #2052 / run `48466068481` (job `148878307823`) and Compose #304 / run `48466068464` (job `148878308443`) both terminated before their first job step; independent job records expose no steps. No Python dialog architecture guard, Gradle/JVM test or emulator task executed. This is a hosted runner allocation/startup result only. A future Codespaces run must include the latest feed/comment/Stories/Friends UI source and the newly added Home feed state JVM tests.

## 10 December 2026 — Additional TalkBack heading updates

Added shared heading semantics to the Chat conversation title, the foldable Reels information-pane title, and Profile Albums section/detail titles without changing their visual typography. Commits: `3a841fc8c76c01c5ba5c60c9299cb25cea60305e`, `f6e2805664841d33039a1c37a9d4eafa1ff68a4c`, `302e3302c6ec3a0f7b1d0e60e7696952b2ab85a8`. These changes postdate the last owner-confirmed APK build and need current-main compilation plus TalkBack/device verification.
## 10 December 2026 — Empty load-error message hardening

Returned Home feed, Friends, and post-comment failures now normalize null/blank messages to visible retry guidance. This protects the new distinction between a genuine empty feed and an initial load failure. Source commit: `47013384f02f451202616748f6f03a0b28bb18ed`. It has not yet been covered by the owner's next Codespaces build.
## 10 December 2026 — Navigation state-restoration follow-up

Added a `rememberSaveable` UI-owner ID separate from the theme-preference owner, so the account-scoped tab state holder can be restored under the correct account key before authentication session rehydration completes. Added Compose coverage for the owner key across saved-state recreation.

Search/filter drafts now persist across tab switches in Friends, Discover, Groups, Messages and Channels. The screen data continues to load via the existing repositories.

Adaptive Messages now keeps nested saved state for the inbox and each conversation ID. Compact inbox/Chat navigation restores the inbox draft and keeps one conversation's state separate from another; Compose tests cover round-trips and saved-state recreation.

Source/test commits: owner ID `73bb6275d182de56ed2c2d6e8a19d6dd681ff31a`; owner-key test `b507cbbc1ab8c4282b349269ddcf11684dfdd44f`; search state migrations `c1f6d83148bb68298adc37cec91496543d7c61dc`, `c5299469734bc5196b97f53c11a989ab3a8e5aac`, `f50978c73d7f7e2d0667d355b894506818b98823`, `8927620675b732fda6114f90dc8a813ba3881926`, `41f0b26178aaa3fc9920b257ba078f81e2ad96b6`; nested holder `c97552ab515f532841ee08eca06c24a250451a82`; MainActivity conversation key `5bb05e197a3ce6e242841df222ac24bcb4c818cd`; UI tests `1c272bb5b7155025f5ae0c994108ff0f00123367`, `a522642baf16bd746566199d2ccb20c5b45e6b2e`.

Android Build #2067 / run `48467184844` (job `148882078401`) and Compose #319 / run `48467184876` (job `148882077941`) both failed before steps; separate step queries returned empty lists. No Gradle or instrumentation result exists. These changes need a fresh Codespaces build and working Compose runner.
## 10 December 2026 — Root browse-state retention follow-up

Preserved lightweight browse selections with `rememberSaveable`: Home and Reels feed scopes; Groups' My groups/Invitations selection; Alerts category and unread-only filter; Messages missed-call filter; own/member Profile sections; other-member relationship-list type/search; and the selected member Profile Album ID. Album content is re-requested using the existing album refresh effect when the saved ID returns; no protected album item data is serialized. Volatile operations and unsent content drafts remain transient.

Commits: Home `a1f435b75690f076410067711a038d957ece2520`; Reels `5367df682e9376c425a63200776ddfc2de8451ec`; Groups `fc4b04bfd03e3aeed26ce44d61618fbf3f1c2e67`; Alerts `e2df9905ea869c9a7a8feab6722ab87dde99d480`; Messages `62759265f9d7eb4f5f062ffd1f42fb1e299f320c`; own Profile `5262103c89c7a46e480679d94b119735f71689d1`; member Profile `d3dab3f80def1492beb5e447ecd96b00ae2cd7f5`; Profile Albums `2da7ee19a317ceb18faef48afeae0b7fc2b69e7d`.

These UI source changes postdate the owner-confirmed build. Fresh Codespaces compilation/JVM execution, Compose saved-state tests and real-device acceptance remain pending.
## 10 December 2026 — Home/Reels deep-scroll restoration

Home and main Reels now save the first-visible list item index and scroll offset, keyed by their saved content scope. On return to the same scope, they re-fetch pages through the existing repository contracts until the saved item is reachable, up to eight additional pages, then restore the position. Changing the scope still resets to the top. Restoration stops safely on request failure or no paging progress; Reels' automatic near-end paging is paused during catch-up and resumes afterward. Profile Reels is unchanged.

Added three JVM tests for first scope entry, scope change and same-scope restoration. Commits: Home `5655dcf6ed71536f6c81245d87a364b5ebe98ccd`; Reels `91c6370b055fff1901e7427fc12a126048f9d12b`; helper `916fafa81113c6ab14cd776d350c5db6ee4b58f3`; tests `65e2d25457959f781a0ea4bde9f60654224b9af5`.

Android Build #2079 / run `48468159020` (job `148885355312`) and Compose #331 / run `48468158941` (job `148885354668`) failed before their first job step; no source guard, Gradle/JVM or emulator action ran. Current source requires the next owner Codespaces build and working Compose runner.
## 10 December 2026 — Diagnosis of the supplied Kotlin compilation failure

The supplied Codespaces log for source `f014323f917fe41021628a851f800a0e01e9f908` passed the migration filename guard, 25 Deno security tests, 12 migration reconciliation tests, 6 SQL structure tests and 2 shared-dialog architecture tests. It then failed during `:app:compileDebugKotlin`.

Two missing `mutableIntStateOf` references in `NexoShortVideoScreen.kt` caused the related state type-inference/compare diagnostics. Four `NotificationsScreen.kt` errors came from `LaunchedEffect` blocks referencing the local `reloadNotifications()` helper before its declaration.

Fixes on `main`: `c41fadfe24870015e027b9490316ccceb6abbf74` imports `androidx.compose.runtime.mutableIntStateOf`; `0650e1f090e52ddf7d593339fadd624d31d394f5` moves the filter and realtime effects after `reloadNotifications()` is declared. The existing saved index/offset state, scroll restoration, realtime subscription and 45-second reconciliation behavior are preserved.

The supplied build stopped before JVM tests and before universal/ABI APK assembly or publication. Its pre-test candidate version `0.2.3+cs.f014323f` / code `2026121002` is not a successful app release. A fresh build from current `main` is required to verify these fixes.
## 10 December 2026 — Hosted verification after compiler fixes

Android Build #2087 / run `48472733774` (job `148900720819`) and Compose #339 / run `48472733376` (job `148900719654`) both finished before any job step; independent job queries returned empty step arrays. No code was checked out, no Kotlin compilation or JVM tests ran, and the emulator did not start. This hosted runner result is not a verdict on the source fixes. Use the next Codespaces build to verify the current main revision.

## 13 December 2026 — Current-main verification update

The owner ran the following checks after the migration documentation refresh:

- Friend/group push migration source-contract suite: **20/20 passed**.
- Pinned Deno 2.9.8 pure security/payload/target-safety suites: **25/25 passed**.
- Android `:app:testDebugUnitTest`: **BUILD SUCCESSFUL**; Gradle reported `FROM-CACHE` for the test task in the supplied log, and no individual test count was emitted.
- Migration reconciliation inventory: **114 tracked files**, **112 exact mapped/live identities**, **2 tracked-only files**, **0 live-only rows**; all 13 reconciliation guard tests passed.
- Migration filename guard and fixture tests passed.
- No APK was assembled or published during this verification; no production migration or database object was changed.

A root `.gitignore` was added for generated Gradle/Android build outputs, APK packaging directories, Python bytecode and Supabase CLI temporary state. User workspace files and custom instructions are intentionally not covered by these ignore rules.


## 17 December 2026 — Story media and instrumentation follow-up

- On `main`, commit `56e875dacc19d15df14425d20d1b8d2e4167a330` separates Story view tracking from signed-media authorization/loading. A slow or failed `onMarkViewed` operation no longer serially delays `onLoadMedia`. A Compose regression test holds view tracking open while asserting media loading proceeds; the media retry test also asserts that retrying media does not send a second view-tracking request.
- The owner’s 15 December instrumentation compile log at source `6b8d421655ded0e8f518bbdb0d9c922274264096` showed three test-source import/API errors. The small correction is recorded in commit `563b603d1946c99fb581446451689c95d9574fa6`.
- Automatic GitHub Actions Build #2094 (run `49971834686`) and Compose #342 (run `49971834625`) for the initial Story change ended before any job steps. Follow-up Build #2095 (run `49971930768`) and Compose #343 (run `49971930742`) for the strengthened media-retry regression also ended with empty job-step lists. The #2094 log endpoint returned `BlobNotFound`; none of these jobs checked out source, compiled Kotlin, or executed tests.
- The owner reports Codespaces is currently unavailable because its included monthly usage is exhausted. Therefore the Story change and instrumentation-test import fixes have **not** been compiled or runtime-tested. After a usable build environment returns, pull latest `main`, run `./gradlew --no-daemon --max-workers=2 :app:assembleDebugAndroidTest --stacktrace --console=plain`, then run the Compose suite on a KVM-capable emulator. Do not infer a passing test result from the source commit or empty Actions job.
- No APK was assembled or published, and no production Supabase schema, data, trigger, queue, ACL, or Storage object was changed.


## 17 December 2026 — Sticker message and picker accessibility follow-up

- Commit `3bdbc266b900f77bdca1b76b026188114cae7af2` removes the duplicate initial sticker-send coroutine from the sticker grid. Initial sends and the existing Retry sticker action now share `sendPendingStickerMessage()`, including the same idempotency-key resolution, error handling, cancellation handling and success cleanup. The existing JVM cases in `NexoDraftMessageSendKeyTest.kt` already cover same-sticker retry key reuse and choosing a different sticker after an unresolved send.
- Commit `c21be08fbc7c111105da212a784ab4b6a48a8102` extracts `NexoStickerPackAction`, exposes its current selection with the Compose `Selected` semantics property, and adds `NexoStickerPickerUiTest.kt` to verify that selection updates after a pack is clicked. Commit `a26ea8f4fe54ea4a2c5dcb99f6491891f4f9d95a` removes an unused test import.
- A repository source audit reviewed all 23 Android instrumentation Kotlin files for explicit Material icon imports and commonly used Compose UI-test action/assertion imports. No additional missing imports were found after the 15 December compile-log fixes. The new sticker picker UI test's `SemanticsProperties.Selected` assertion follows the existing pattern in `NexoShortVideoShareAccessibilityUiTest.kt`.
- Android Build #2097 (run `49972550140`) and Compose #345 (run `49972550257`) ended with empty job-step lists. Neither executed checkout, Kotlin compilation, JVM tests or instrumentation. No current-main build result is established.
- Codespaces remains unavailable due the owner's reported monthly included-usage limit. All changes above are source-reviewed only and require Gradle/JVM/Compose validation when a build environment is available. No APK was assembled or published. No Supabase production schema, data, trigger, queue, ACL or Storage object was changed.


## 17 December 2026 — Other-member profile state isolation

- Commit `207f6d981d88ba62a5b53071da521f2eebd3352d` keys the other-member profile's transient action state, messaging state, inline messages, friend-request IDs and confirmation dialogs by the viewed `userId`. Switching directly from one member profile to another now receives fresh target-scoped state instead of reusing the previous member's transient UI state.
- Commit `8008c9bf181e717bb3209a93b501646496e19a03` extracts the eight transient values into `NexoOtherMemberProfileTransientState`, returned by the `userId`-keyed `rememberNexoOtherMemberProfileTransientState` helper. Commits `29b0feead4d5bc9230e932f2d4e2458ecc72b0d6` and `d00f3eeaf477a2c384a01578f8b93efbd85957e6` add and refine `NexoOtherUserProfileStateUiTest.kt`; it switches the same composition from member A to member B and checks all eight fields return to defaults. The test is authored but has not been compiled or executed.
- No APK was assembled or published, no branch was created, and no production Supabase schema or data was changed.


The profile-state patch triggered Android Build #2099 / run `49983645142` (job `154070435130`) and Compose #347 / run `49983645206` (job `154070435519`). Both jobs completed as failures with empty step arrays; no checkout, Gradle task, Kotlin compilation, JVM test or instrumentation test ran. This hosted-runner result does not validate or invalidate the source patch.


The state-holder/test commits triggered Android Build #2102 / run `49983841723` (job `154071084215`) and Compose #350 / run `49983841811` (job `154071085111`). Both jobs completed as failures with empty step arrays. No checkout, Gradle task, Kotlin compilation, JVM test or instrumentation test ran. This is a runner startup failure, not a test failure.


## 17 December 2026 — Messenger conversation-scoped transient state

- Commit `a44072aa12b4fd1ce51d5a27a48358a96c7a53ad` extracts the four previously unkeyed transient values in `ChatScreen` (initial loading, attachment upload, message sending and inline error) into `NexoChatTransientUiState`, created by `rememberNexoChatTransientUiState(conversationId)`. This prevents these flags/messages from following the composable when it is reused for another conversation.
- Commit `9a70e35332b8f5c2684925414df7e1db87eec194` adds `NexoChatTransientStateUiTest.kt`. The test changes the conversation ID inside one composition and checks that the new state holder starts with loading enabled, both busy flags disabled, and no previous error.
- Android Build #2103 / run `49984917643` (job `154074573996`) and Compose #351 / run `49984917652` (job `154074573943`) were triggered for the source change. Android Build #2104 / run `49984931535` (job `154074621036`) and Compose #352 / run `49984931344` (job `154074618694`) are the latest test-source runs. The latest Build #2104 and Compose #352 jobs completed as failures with empty step arrays; no checkout, Gradle task, Kotlin compilation, JVM test or instrumentation test ran. Treat these as runner startup failures, not test failures.
- The Messenger state-holder change and regression test are source-reviewed only. Fresh Kotlin compilation and Compose/device execution remain required when a usable build environment is available. No APK was assembled or published, no branch was created, and no production Supabase schema or data was changed.


## 17 December 2026 — Messenger concurrent refresh protection

- Added a per-resource NexoLatestRequestGuard to the chat screen. Conversation refreshes now check that their request is still the newest after each suspending read and before publishing messages, attachments, reactions, starred/pinned state, loading state or errors. A delayed older response cannot overwrite a newer refresh.
- Receipt refreshes use a separate generation guard, so overlapping Realtime/reconnect receipt reads cannot clear and repopulate the receipt map out of order. Empty receipt results clear state only when their request remains current.
- Added JVM regression coverage for latest-request invalidation and unknown request tokens. These tests are authored but have not been executed because Codespaces remains unavailable; Kotlin compilation and runtime verification remain open.
- This is a client-side stale-result guard only. It does not alter Supabase RPCs, schema, policies, triggers, receipt semantics or stored data. No APK was assembled or published.

- Android Build #2105 / run `49985945684` (job `154077929452`) and Compose #353 / run `49985945457` (job `154077929463`) both completed with failure before their first step; independent step queries returned empty arrays. Neither job checked out source, compiled Kotlin or executed tests. The stale-response guard commit `746f5a5ff889355ecc4bbf77d760c3201dc732ea` therefore remains source-reviewed only.


## 17 December 2026 — Messenger Realtime burst coalescing

- Replaced direct per-event message/receipt refresh calls with separate conflated refresh queues. A short quiet window collapses bursts before a database read begins; while a refresh is running, further events retain only one pending follow-up, so Realtime-driven refreshes are serialized rather than overlapping.
- Reconnect reconciliation now queues a full conversation refresh through the same message worker. That refresh already reloads receipt state, avoiding the former second receipt read during reconnect.
- Added a JVM coroutine regression test that sends bursts both before and during an active refresh, verifies one follow-up is retained, and asserts refresh operations never overlap.
- Source only; Codespaces remains unavailable. The test has not been compiled or executed. No APK was assembled or published and no production Supabase schema, policies, RPCs, triggers, receipts or stored data were changed.

- Android Build #2106 / run `49986387473` (job `154079350543`) and Compose #354 / run `49986387367` (job `154079350128`) both completed with failure before their first step; independent step queries returned empty arrays. Neither job checked out source, compiled Kotlin, or executed tests. Realtime burst-coalescing changes in commit `70bbdabe88445d90d3aab791e68973ab0b41bde4` remain source-reviewed only.


## 17 December 2026 — Targeted reaction refresh and guarded older-page publication

- Reaction add/remove actions no longer reload the complete 100-message conversation, receipts, attachments, reactions, starred messages and pinned messages. They now query reactions only for the affected message; per-message request guards prevent older targeted reaction responses from overwriting newer ones.
- Older-page attachment, reaction and receipt reads now run concurrently for the same cursor page. The page is published to the message list only after metadata results complete.
- A full conversation refresh invalidates any older-page request already in flight. Pagination also verifies the cursor anchor before applying results and uses a tested de-duplication helper that preserves server page order while dropping repeated message IDs.
- Added JVM regression coverage for repeated IDs across the current list and a cursor page. Codespaces remains unavailable, so new code and tests have not been compiled or run. No APK was assembled or published and no production Supabase objects or data were changed.

- Android Build #2107 / run `49987806508` (job `154083955017`) and Compose #355 / run `49987806515` (job `154083954914`) were started for the pagination/reaction changes and both completed with failure before their first steps. Independent step queries returned empty arrays; no checkout, Gradle compilation, JVM test or instrumentation test ran. Commit `d7a7ce46f86c0badd68d41e7b7ba03fd29fdecae` is source-reviewed only.

- Android Build #2108 / run `49987885606` (job `154084214939`) and Compose #356 / run `49987885573` (job `154084214499`) followed the reaction-refresh guard update in commit `3ff9405e0f9c0365fc24bba97a437aa99860e6e9`. Both jobs completed with failure and empty step arrays; no checkout, source compilation, JVM tests or instrumentation tests ran. Both commits in this pagination/reaction follow-up remain source-reviewed only.


## 17 December 2026 — Messenger scoped refresh modes

- Split the full conversation refresh from ordinary message refreshes using `NexoConversationRefreshMode`. Initial conversation entry and the explicit Refresh button use FULL mode; Realtime events, reconnect reconciliation, message sends, attachment/voice sends, deletes and other message changes use the default MESSAGES_ONLY mode.
- Routine message refreshes still load the current message page, bulk read state, receipts, attachments and reactions. They now skip group/channel role lookup, disappearing timer lookup, muted-conversation lookup and the separate starred/pinned collection queries.
- Star/unstar and pin/unpin actions already update their local Compose state after a successful RPC, so these collections do not need to be reloaded after ordinary message actions. The user-triggered full refresh remains available to synchronize settings and starred/pinned collections from other devices.
- Added JVM tests asserting the two refresh-mode resource plans. Codespaces remains unavailable, so the source and tests have not been compiled or executed. No APK was built/published and no Supabase production objects or data were changed.

- Compose #357 / run `49989218844` (job `154088528010`) followed the scoped refresh update in commit `453df1552b7d54d58f49da24d197ddbf39da27fb`. The job completed with failure and an independent step query returned an empty list; no checkout, Kotlin compilation or instrumentation test ran. The new refresh-mode source and JVM tests remain source-reviewed only.


## 17 December 2026 — Messenger concurrent conversation metadata reads

- Once the conversation's bulk read-state RPC completes, independent metadata reads now run as structured sibling coroutines: attachments, reactions and receipts on every refresh, plus starred and pinned collections on FULL refreshes. Each result is applied as its own read completes rather than waiting for the slowest sibling.
- Metadata publication remains guarded by the latest conversation request. Reaction rows retain per-message request guards, and receipt publication additionally checks that the parent conversation request is still current. The receipt query still starts after `markConversationRead`, so it sees the updated read state.
- Added JVM regression tests that hold all operations at a gate to prove they start concurrently, and that cancel the parent load to verify all sibling operations are cancelled.
- Source-only change: Codespaces is unavailable under the owner's reported included-usage limit, so this commit has not been compiled or run. No APK was assembled or published, and no production Supabase object or data was changed.


- Android Build #2110 / run `50015736786` (job `154176304091`) and Compose #358 / run `50015736639` (job `154176304386`) followed the concurrent metadata change in commit `1ad90e84e839c96def09e820ea12dec587740f09`. Both runs completed as failures; separate job-step queries returned empty arrays. Neither job checked out source, compiled Kotlin, ran JVM tests or started instrumentation. Treat these as runner startup failures, not code/test failures. The new concurrency helper and regression tests remain source-reviewed only.


## 17 December 2026 — Messenger initial page/settings overlap

- FULL conversation refresh now starts the initial 100-message page concurrently with the independent group-role, disappearing-timer and muted-conversation reads. Those three settings reads also run concurrently with one another.
- The message-page callback publishes the messages and continues the existing bulk read-state and metadata flow without waiting for settings. Settings publish only while their conversation request remains current. A newer refresh cancels the previous settings child immediately; stale message-page results are discarded. The helper also propagates parent cancellation and cancels settings if page processing fails.
- Added JVM tests for page-first publication while settings remain pending, superseding-refresh cancellation, and parent cancellation.
- Source-only change. Codespaces remains unavailable under the owner's reported included-usage limit, so compilation and runtime tests have not been executed. No APK was assembled or published and no production Supabase object or data was changed.


- Compose #359 / run `50016677808` (job `154179468259`) followed the strengthened settings/page overlap regression in commit `e7aa3eb1388001b50be1c6d5d23571b9660c9092`. The job completed as a failure and its independent step query returned an empty array; no checkout, Kotlin compilation, JVM tests or instrumentation ran. This is a runner startup failure, not a test result. The settings-overlap changes remain source-reviewed only.


## 17 December 2026 — Empty conversation page read reduction

- FULL refresh now skips the separate starred-message and pinned-message collection reads when the first message page is empty. Those collections are only consumed by per-message action rows in ChatScreen; with no loaded messages, no row can display a star/pin state. The client also clears the two cached ID sets when a successful page is empty, preventing stale state from a previous page from lingering.
- The bulk mark-conversation-read RPC is intentionally retained even for an empty page. Its SQL contract also clears a manual-unread marker, updates the member's last-read timestamp, and applies pending disappearing-message expiry rules; skipping it would change behavior.
- Added JVM tests for FULL/non-empty, FULL/empty and MESSAGES_ONLY page plans. This saves two repository RPCs on empty FULL-refresh pages without changing server behavior.
- Source-only change. Codespaces remains unavailable under the owner's reported included-usage limit, so compilation and test execution remain pending. No APK was built/published and no production Supabase object or data was changed.


- Android Build #2113 / run `50017366057` (job `154181796241`) and Compose #361 / run `50017366104` (job `154181795289`) followed the empty-page collection-read reduction and its test-name cleanup. Both ended as failures before the first job step; independent step queries returned empty arrays. No checkout, Kotlin compilation, JVM tests or instrumentation ran. Treat these as runner startup failures, not code/test failures. The empty-page query-plan change remains source-reviewed only.


## 17 December 2026 — Message-page column projection

- `MessagingRepository.loadMessages` now explicitly selects only the 11 serialized `NexoMessageRow` fields instead of returning every column on the messages table. This shared repository method serves both the initial 100-message page and cursor-based older pages, so both requests use the narrower response.
- The projection keeps all fields represented by the existing serializable row model, including the send idempotency key. It leaves the decoder, RLS/visibility enforcement, conversation filter, composite cursor, descending database ordering, chronological reversal, limit and offset/range behavior unchanged. Database-only columns such as server expiry metadata are no longer transferred to this client query.
- Added a JVM test that compares the selected PostgREST column names with the Kotlin serialization descriptor, requiring exact coverage and no duplicates. Future row-model changes must update the projection.
- Source-only change. Codespaces remains unavailable under the owner's reported included-usage limit, so compilation and test execution remain pending. No APK was built/published and no production Supabase object or data was changed.


- Android Build #2114 / run `50023692766` (job `154203347438`) followed the message-page column projection in commit `89be4f889afdc7f379c79a8af07a2223fae016b3`. The run completed as a failure and its independent job-step query returned an empty array. No checkout, Gradle task, Kotlin compilation, JVM test, APK assembly or publication ran. Treat this as a runner startup failure, not a source/test verdict. The projection and descriptor regression test remain source-reviewed only.


## 20 December 2026 — Messenger page-first metadata loading

- The initial message page is now published and chat loading controls are unlocked immediately after the message query returns. Attachments and reactions then load in parallel with the bulk mark-read operation and (for FULL refreshes with messages) starred/pinned collections.
- Receipt reads remain sequenced after the mark-read RPC, preserving delivered/read receipt semantics and disappearing-message behavior. Every asynchronous result still checks the current conversation generation; reaction updates also retain per-message guards. Stale page callbacks are rejected before publishing and before unlocking the chat.
- Added JVM tests verifying the chat becomes usable while metadata tasks remain pending and stale pages neither publish nor start metadata reads.
- Source-only change. Codespaces is unavailable under the owner's reported usage limit, so Gradle compilation and test execution remain pending. No APK was built/published and no production Supabase object or data was changed.


- Android Build #2115 / run `50583565643` (job `156081837606`) and Compose #363 / run `50583565634` (job `156081837285`) followed the page-first metadata change in commit `14fd99c14e14615fd1f895bc0fb22f70cc354f5c`. Both completed as failures; independent job-step queries returned empty arrays. Neither checked out source, compiled Kotlin, ran JVM tests or started instrumentation. These are runner startup failures, not source/test failures. The page-first metadata code and its four JVM coroutine tests remain source-reviewed only.


# Source: docs/CONTENT_AUDIENCE_PRIVACY_AUDIT_20261229.md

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
- Depends on the already-tracked forward-only prerequisites `20261221100000_nexo_legacy_feed_privacy_hardening.sql` and `20261229120000_nexo_post_interaction_visibility_hardening.sql` for the legacy offset feed, comment and reaction RPCs. The new audience migration deliberately does not duplicate those replacements.
- Adds `default_post_visibility` and `default_story_visibility` to the existing `profile_privacy` row. These are composer defaults, not authorization shortcuts.
- Android source adds Post/Story custom audience pickers, custom RPC calls, full friend-list loading for the audience picker, and saved default audience controls in Privacy Settings.

Regression artifacts:
- `supabase/tests/content_audience_security.sql`
- `ci/test_content_audience_privacy.py`
- `supabase/tests/security_invariants.sql` now asserts audience table RLS/ACL, default privacy fields, shared helper branches and legacy RPC helper usage.

## Verification status

- **VERIFIED BY TEST:** The three ordered forward migrations (legacy feed hardening, post interaction hardening, then content audiences) were replayed against the destination schema inside a transaction. The dedicated positive/negative audience SQL test and the new Post/Story security-invariant block returned no SQL errors/assertion exceptions. The test checked owner access, included-friend access, excluded-member denial, legacy feed and by-ID denial, comment/reaction denial, Only me Post/Story denial, Story media Storage denial, rejection of non-friends in custom audiences, direct audience-table privilege denial, and reciprocal-block revocation for both Post and Story.
- **VERIFIED BY TEST:** A read-only post-replay catalog check confirmed the transaction rolled back: both audience tables absent, default privacy column absent, and migration version `20261229160000` absent from the live migration ledger.
- **NOT PASSED (unrelated existing invariant):** Running the entire `security_invariants.sql` in the same replay stopped earlier at `Member profile RPC does not safely handle missing companion rows and profile locks` (PL/pgSQL DO block line 745), before reaching the new audience assertions. The new audience assertion block was separately executed after the three migrations and passed. This pre-existing profile RPC invariant must be resolved before the full security suite can be marked green.
- **CODE ONLY:** Android composer, Story creator and Privacy Settings wiring. CI/JVM/instrumentation compilation is still required before considering source integration validated.
- **NEEDS LIVE DEVICE:** Real two-account Post/Story/Reels viewing, signed media retrieval, share/repost paths and audience changes after unfriend/block.
- **NOT DEPLOYED:** The migration is tracked but not applied to production. No production schema or user content was changed.

## Remaining P0 acceptance

1. Run the new Python source guard and full Android CI on a stable main commit.
2. Resolve the unrelated existing member-profile invariant failure, then run the entire updated `security_invariants.sql` in a disposable test project.
3. Add/execute a two-account authenticated PostgREST integration test, including direct RPC, Storage path, unfriend and reciprocal-block cases.
4. Wire custom audience selection into Post edit and Story post-share UI; the initial Post and Story creation paths are implemented in source.
5. Apply the three ordered migrations only after clean CI and full disposable-project security replay; then verify the live migration ledger and ACLs.


# Source: docs/CRASHLYTICS_VERIFICATION.md

# NEXO Crashlytics verification

## Purpose

This procedure checks whether the installed NEXO Android debug build can queue a non-fatal report for the configured Firebase Android app. It does not intentionally crash or restart the app and does not attach account IDs, email addresses, message contents, signed media URLs or authentication data.

## Expected Firebase project and Android app

- Firebase project ID: `nexo-community-e94ab`
- Android application ID: `com.nexo.community`
- Firebase Android app ID is read from the matching client entry in `app/google-services.json`; do not copy it into a second configuration file.

## Source configuration audit — 7 December 2026

The current `main` source was inspected without sending a test report:

- Root `build.gradle.kts` applies Google Services plugin `4.4.2` and Firebase Crashlytics Gradle plugin `3.0.8`; `app/build.gradle.kts` applies both plugins.
- The app depends on Firebase BoM `34.0.0`, Firebase Messaging and Firebase Crashlytics.
- `app/google-services.json` declares Firebase project `nexo-community-e94ab` and one Android client for `com.nexo.community`; the Firebase Android app ID is `1:822099385043:android:ea8d34d4fa306aaae4d226`.
- The manifest does not set `firebase_crashlytics_collection_enabled=false`; the app has no call to `setCrashlyticsCollectionEnabled(false)`. Firebase's standard initialization provider is supplied by the Google Services/Firebase dependency path; `NexoApplication` does not separately disable collection.
- No `buildTypes` block enables R8/minification in `app/build.gradle.kts`; therefore there is currently no app-obfuscation mapping-file upload path to verify. Revisit if release minification is enabled later.
- `NexoDiagnostics.record` logs sanitized metadata and only records a non-fatal when the caller supplies a Throwable. It replaces the exception message/cause with a fixed safe label while preserving the stack trace. The debug verification control is restricted in both UI and reporting code.
- A source review found one call-launch catch block in `ChatScreen` that bypassed the sanitizer by sending the raw exception to logcat and Crashlytics. It now uses `buildNexoCallLaunchFailureDetail` to allowlist `audio`/`video` and the exception class, then calls `CallDiagnostics.record`; the raw exception message and request/provider data are omitted. A JVM test checks that token/URL/message-like text is absent from the diagnostic detail. Source commits: `73ad5a61038ecc835f76e73f7699fbe534eb97c6` and follow-up helper/test changes `16604608f44831485835267f416c9bc3e1f14a81`, `37232279f567b15902e5cecc9ec431e11e642c99`, `89b5394e44fdaaba746ec628ef261f38b87dd607`.
- A follow-up review found the RealtimeKit SDK initialization/join callbacks and several call exception paths still passed raw SDK messages or Throwable objects directly to logcat, bypassing the shared sanitizer. Those paths now emit fixed log labels and an allowlisted `initialization`/`room_join` stage only; the original provider message, `MeetingError.toString()` and exception message are omitted. Added `buildNexoCallSdkFailureDetail` and a regression test with token/URL-like input. Commits: helper `b52623296872bbc1e5b81a9a44f45d5ea17f5467`, call-path fix `760b66035dace99643e74405e2fb7c265a8b3028`, test `82b876cfeed5f3a2559ea8735b49a7325bb23005`.
- The current `NexoCrashlyticsVerificationTest` contains eight JVM test methods covering non-fatal error gating, debug-only verification permission, static-screen-key filtering, call-launch/call-SDK redaction, filtered SDK log export and shared diagnostic-detail URL/resource-identifier redaction. A temporary standalone Kotlin/JVM harness compiled copied pure helper implementations and the current checked-in test-method bodies, then passed 5/5 methods with a local JUnit assertion shim. Separately, the owner-reported 8 December Codespaces build on source commit `15c60783f433851d477ef91d5629368d34be89f8` completed `:app:testDebugUnitTest` and `:app:assembleDebug` successfully; the log provided no JVM test-count summary. Subsequent Kotlin/test-source commits postdate that build, so the newest `main` still needs a fresh Codespaces run. This confirms the task passed on the earlier snapshot only; it does not verify latest-main compilation.

**Verification status:** Gradle/Firebase wiring and source privacy paths are present. The actual Firebase dashboard delivery check remains **NOT VERIFIED** until a current debug APK queues the fixed non-fatal report, the app relaunches online and the matching non-fatal issue appears in the specified Firebase project.

## Additional non-fatal sources — 8 December 2026

- Home feed cursor-load failures now call `NexoDiagnostics.record("feed_load_failed", ..., throwable)` for both repository `Result.failure` and thrown exceptions. Diagnostic context is constructed from an allowlist of feed scopes (`all`, `latest`, `friends`, `following`, `favorites`) plus a refresh boolean.
- Post creation/draft-media upload/publish failures now call `NexoDiagnostics.record("post_publish_failed", ..., throwable)`. The only event detail is a media count clamped to 0–10 and whether a text-background style was selected.
- Both paths pass the actual exception to the shared NEXO Crashlytics bridge. The bridge keeps the stack trace but replaces exception messages/causes before upload. Post text, media URIs, filenames, storage paths, account identifiers and raw backend/provider messages are not included in these added diagnostic details.
- Ordinary success events and failures without a supplied Throwable remain local-history/Crashlytics breadcrumbs rather than separate non-fatal issues. This is intentional; Crashlytics is an issue/crash reporting service, not a mirror of every NEXO diagnostic event.
- Added JVM coverage for feed-scope allowlisting and bounded post-publish metadata. Source commits: `d10523647c62bc5ac5f5eb234102da340c96f1f8`, `a60cbe7f109fffc91e343d5b6aa73465781eb9a9`, `f78bd8051d106bbf80a4c6d8370eff4ed2202c7f`, `9c02b628526c99087d6d384a9f125d803cb6fa9c`, `12e87813fc3dad33967a3fb89966f8769ea4336c`, `227fc6983cbf766dce39f1342cc212ace1f3d87d`.

## In-app verification

1. Build and install the current debug APK.
2. Open NEXO → Settings → RealtimeKit diagnostics.
3. In a debuggable build, locate **Crashlytics delivery check**.
4. Tap **Send Crashlytics test report** once.
5. Confirm the local diagnostic report contains `crashlytics_verification_report_queued`.
6. Close and reopen NEXO while the device has internet access.
7. Open the Crashlytics dashboard for project `nexo-community-e94ab` and the Android app `com.nexo.community`. Look for a non-fatal issue with the message `NEXO Crashlytics verification test (debug build).`.

## Non-fatal reporting policy

- NEXO diagnostic events are always retained in local diagnostics history and sent as Crashlytics log breadcrumbs when collection is available.
- A diagnostic event name ending in _failed or _error is not enough to create a separate Crashlytics issue. NEXO records a non-fatal issue only when the caller supplies an actual Throwable.
- Before the exception is passed to Crashlytics, the original exception message/cause is replaced with a fixed safe exception class label while retaining its stack trace. This prevents request URLs, query parameters and backend response text from leaking through exception messages.
- The debug verification button remains a deliberate, fixed-message non-fatal test and is separate from ordinary event logging.

## Crash context and privacy-safe video diagnostics

- The `nexo_current_screen` custom key is updated only from a `screen_visible` event with a static screen label. Dynamic route arguments, member IDs, paths and URLs are rejected.
- Video thumbnail extraction failures are recorded as deduplicated breadcrumbs using only phase, URI scheme and exception class. A missing poster does not create a separate non-fatal issue for every tile.
- Media3 player initialization, preparation, release and playback failures are reported with safe error codes/types. Signed URLs, query strings, message contents and account identifiers are not attached.
- Filtered RealtimeKit/network logcat lines redact complete HTTP/WebSocket URLs, JWTs, bearer credentials, API keys, email/phone values and user/member/conversation/call identifiers before diagnostic export.
- The shared local/Crashlytics diagnostic detail sanitizer also removes complete HTTP/HTTPS/WebSocket URLs and redacts URL/URI/host/path fields plus storage object paths and room/participant/profile/post/group/device/conversation/call/user/member identifiers. A JVM regression test covers signed-media URL and private-resource identifier examples.
- These breadcrumbs improve diagnosis but do not replace Android system crash logs for native crashes, process termination or ANRs.

## Interpretation

- The in-app status means the SDK accepted the non-fatal report call; it does **not** prove Firebase received or processed the report.
- Crashlytics uploads recorded non-fatal reports on a subsequent app launch. Allow processing time before concluding that delivery failed.
- A matching non-fatal issue is evidence that the installed build reached the configured Crashlytics app.
- If the issue does not appear after a subsequent online launch, collect Android logs containing `FirebaseCrashlytics`, `FirebaseApp`, `Crashlytics report upload` or `GoogleApiManager`, and verify that the Firebase Console is on the expected project/app.
- Do not create a forced-crash button or enable Crashlytics collection from this test action.

## Implementation safeguards

- The control is visible only when Android marks the installed application as debuggable.
- The reporting method independently enforces the same debug-build restriction.
- The event is a non-fatal `IllegalStateException` with a fixed, non-identifying message.
- Temporary custom keys identify the test report, build type and app version; they are cleared immediately after queuing so later real crash reports are not labelled as verification tests.
- The feature does not alter Crashlytics collection settings or add Firebase Analytics.

## Latest build baseline — 8 December 2026

The owner reported a successful current-main Codespaces build on source `6229b47164a87c972698f0f35039a75f82158e6f`, app version `0.2.3+cs.6229b471`. Gradle executed the Crashlytics mapping/version-control injection tasks, the Android JVM suite passed 207/207, and the debug universal/four-ABI APKs were assembled and published. This confirms build-time plugin/resource wiring on that source snapshot; it does **not** confirm that the debug verification report was uploaded to Firebase. The matching non-fatal issue must still be observed in Firebase project `nexo-community-e94ab` after installing the build, tapping the verification action and relaunching online.


# Source: docs/DATABASE_ACCESS_REVIEW.md

# NEXO database access and advisor review

**Audit date:** 7 December 2026  
**Project:** Connected NEXO Supabase project `ruerfdxpbywfyqtgzopi`  
**Mode:** Read-only catalog and Supabase advisor checks. No database objects, grants, Auth settings or indexes were changed.

## Function grants

A live catalog query over 277 functions in the public schema found:

| Scope | Count |
|---|---:|
| Public functions | 277 |
| Callable by `authenticated` | 226 |
| Authenticated-callable SECURITY DEFINER | 219 |
| Authenticated-callable SECURITY INVOKER | 7 |
| Callable by `anon` | 1 |
| Callable by PUBLIC | 1 |
| Anon-callable SECURITY DEFINER | 0 |
| PUBLIC-callable SECURITY DEFINER | 0 |

The one function callable by anon/PUBLIC is `nexo_set_updated_at()`. It returns trigger, assigns `NEW.updated_at := now()`, and is attached only to BEFORE UPDATE triggers on `account_settings`, `member_private`, `profile_privacy` and `profiles`. It is not an ordinary PostgREST data RPC.

### Authenticated SECURITY INVOKER routines reviewed

- `nexo_messaging_get_my_conversation_memberships`: requires a user session and active profile, then returns only the caller's own active memberships.
- `nexo_messaging_get_my_inbox_summaries`: requires an active signed-in profile, then filters summaries to the caller's active conversation memberships and non-deleted/non-expired latest message.
- `nexo_messaging_mark_conversation_unread` and `nexo_messaging_set_conversation_archived`: update only the caller's own active conversation-membership row.
- `nexo_notifications_publish_system(integer)`: delegates to the smallint SECURITY DEFINER overload, which requires an active platform-admin authorization check.
- `nexo_posts_get_comments`: delegates to `nexo_internal.nexo_posts_get_comments`; the internal routine requires `auth.uid()` and calls `nexo_posts_can_view_post` before returning comment data.
- `nexo_set_updated_at()`: trigger-only timestamp helper above.

The `nexo_internal` schema has USAGE for `authenticated` but not `anon`; the internal comments helper is separately authenticated and visibility-gated.

## SECURITY DEFINER inventory

The 219 authenticated-callable SECURITY DEFINER routines are a per-RPC review inventory, not 219 confirmed vulnerabilities. The catalog pass found zero SECURITY DEFINER routines executable by anon or PUBLIC, all such functions have an explicit empty `search_path`, and no blanket grant changes were made. Each function still needs an explicit authorization review of its `auth.uid()` handling, active-account checks, delegated helpers, record ownership, and mutation bounds. The legacy `nexo_posts_get_feed(integer,integer)` is a specific confirmed exception requiring a forward migration: it is authenticated-callable but misses the shared post/block/profile-lock visibility helper. See [LEGACY_POST_FEED_RPC_REMEDIATION.md](LEGACY_POST_FEED_RPC_REMEDIATION.md).

## High-impact notification and push writers

A direct function-grant check covered the notification writer and queue-worker RPCs:

- `nexo_notifications_record(integer/smallint)`: SECURITY DEFINER, EXECUTE only for `service_role`; not callable by anon or authenticated.
- `nexo_push_enqueue_to_active_devices`: SECURITY DEFINER, EXECUTE only for `service_role`.
- `nexo_push_claim_batch`, `nexo_push_mark_delivered`, and `nexo_push_mark_failed`: SECURITY DEFINER, EXECUTE only for `service_role`.
- `nexo_notifications_publish_system`: authenticated EXECUTE exists, but the SECURITY DEFINER implementation requires `nexo_notifications_can_publish_system()`, which checks an active platform-admin account and `admin_role = 'admin'`.
- `nexo_call_transition`, `nexo_call_cleanup_claim`, `nexo_call_cleanup_complete` and `nexo_call_cleanup_fail` were also found to be service-role-only in the separate call-worker audit.

This verifies grants and the key admin check, not a blanket review of every server-side event trigger. The pending friend/group push migration remains a separate issue because some live triggers still do not enqueue push jobs.

## RLS and Storage context

- 65 public tables are RLS-enabled.
- 46 public tables have no RLS policies, but none of those 46 has direct anon/authenticated table privileges. These are default-deny through table grants plus RLS.
- No direct anon table grants were found across the 65 public tables; 19 have direct authenticated table privileges.
- No public-schema views/materialized views were found.
- Seven Storage media buckets are private; the updater bucket is public and restricted to APK/JSON MIME types. `storage.objects` has RLS enabled and 27 authenticated-only policies, with no anon policies. A global MFA/AAL2 policy gates enrolled accounts.
- A separate signed-URL/two-account Storage boundary acceptance remains pending.

## Supabase advisor results

| Finding | Count | Severity | Recommended review |
|---|---:|---|---|
| Leaked-password protection disabled | 1 | Warning | Enable Auth leaked-password protection after current Auth policy and user-experience review |
| Authenticated SECURITY DEFINER callable | 219 | Warning | Review per function; revoke only where the client/API should not invoke it |
| Auth/RLS initplan warnings | 19 | Warning | Wrap stable `auth.<function>()` policy expressions in `(select auth.<function>())` where semantics remain equivalent |
| Unindexed foreign keys | 44 | Info | Add covering indexes only where query plans/workloads justify them |
| Unused indexes | 32 | Info | Review longer-term workload before dropping; low volume or recent creation can make indexes appear unused |
| Duplicate index | 1 pair | Warning | `message_reports.idx_message_reports_status` and `idx_nexo_message_reports_review` are identical; choose one only after checking dependent constraints and query use |

No critical-severity issues were returned in the latest Supabase issue check.

References:
- [Leaked password protection](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection)
- [Database linter 0029 — authenticated SECURITY DEFINER](https://supabase.com/docs/guides/database/database-linter?lint=0029_authenticated_security_definer_function_executable)
- [Database linter 0003 — auth RLS initplan](https://supabase.com/docs/guides/database/database-linter?lint=0003_auth_rls_initplan)
- [Database linter 0001 — unindexed foreign keys](https://supabase.com/docs/guides/database/database-linter?lint=0001_unindexed_foreign_keys)
- [Database linter 0005 — unused indexes](https://supabase.com/docs/guides/database/database-linter?lint=0005_unused_index)
- [Database linter 0009 — duplicate index](https://supabase.com/docs/guides/database/database-linter?lint=0009_duplicate_index)

## M0 constraints

- The Supabase account currently exposes one project only: the connected NEXO project. It has no development branches.
- No disposable non-production project/accounts are available, so destructive live integration suites remain disabled.
- Migration history remains unreconciled (112 live ledger rows versus 113 source files; 35 exact version/name matches, 76 mapped version drifts, two source-only files and one live-only record). No schema or permission patch can be safely deployed until a linked CLI migration reconciliation/replay workflow is available.
- No Auth setting, function grant, RLS policy, index, table, Storage object or Edge Function was modified during this audit.


## 8 December 2026 — refreshed Supabase advisor and duplicate-index verification

Read-only Supabase advisor refresh (observed at 2026-12-08 03:37 UTC):

| Area | Finding | Count | Level |
|---|---|---:|---|
| Security | RLS enabled, no policy | 46 | INFO |
| Security | Authenticated-callable SECURITY DEFINER functions | 219 | WARN |
| Security | Leaked-password protection disabled | 1 | WARN |
| Performance | Unindexed foreign keys | 44 | INFO |
| Performance | Auth RLS initplan | 19 | WARN |
| Performance | Unused indexes | 32 | INFO |
| Performance | Duplicate indexes | 1 pair | WARN |
| Health | Advisor findings | 0 | — |

The detailed catalog recheck for the duplicate pair on `public.message_reports` confirms both are ordinary, non-unique B-tree indexes on exactly `(status, created_at DESC)`:

- `idx_message_reports_status`
- `idx_nexo_message_reports_review`

Neither index backs a database constraint. The current `pg_stat_user_indexes` snapshot shows zero scans/reads/fetches for both and each occupies 8 KB. A zero scan count is not proof an index is unnecessary under future workload, so this audit does not drop either index. Once migration history is reconciled, a forward cleanup can retain one index and remove the redundant copy after workload/query-plan review. Do not issue direct production DDL.

These advisor counts are a refreshed snapshot, not newly introduced defects. The RLS/no-policy findings and authenticated SECURITY DEFINER warnings require per-object interpretation; do not blanket-add policies or revoke all client-callable functions. No critical-level advisor finding appeared in the refreshed security/performance/health responses.

## 9 December 2026 — Refreshed advisor and SECURITY DEFINER grant review

**Audit mode:** read-only Supabase `get_issues` warning-level snapshot plus catalog queries against the sole connected NEXO project (`ruerfdxpbywfyqtgzopi`). No Auth setting, function grant, RLS policy, index, table, migration or user data was changed.

### Current warning snapshot

| Finding | Count | Interpretation / next action |
|---|---:|---|
| Leaked-password protection disabled | 1 | Auth setting warning. Review UX/policy and enable through project Auth configuration only after an explicit product decision. |
| Auth RLS initplan | 19 | Performance warning across own-row policies on `account_settings`, `conversation_members`, `member_consents`, `member_notifications`, `member_private`, `nexo_diagnostic_audit`, `nexo_security_events`, `profile_pinned_posts`, `profile_privacy`, `profiles` and `user_devices`. The inspected expressions compare the current user ID with the owned row; a forward migration can use `(select auth.uid())` after semantic review. |
| Authenticated-callable SECURITY DEFINER | 219 | A per-function review inventory, not 219 confirmed vulnerabilities. The fresh catalog query confirms all 219 are authenticated-only, none are anon-callable, and all 219 have an explicit empty `search_path`. Authorization and exposure still require per-function review. |
| Duplicate index | 1 pair | `message_reports.idx_message_reports_status` and `idx_nexo_message_reports_review` have identical B-tree definitions on `(status, created_at DESC)`. No index was dropped; retain one only after migration-history reconciliation and workload/query review. |

The warning-level check returned completed security, performance and health checks and no critical finding in this snapshot. The exact live duplicate-index definitions were confirmed from `pg_indexes`; both are ordinary non-unique indexes.

### Narrow internal-helper grant exposure identified

- Live `public.nexo_profile_lock_blocks_view(uuid,uuid)` is a `SECURITY DEFINER` boolean helper with `search_path=''`. Its ACL is `{postgres=X/postgres,authenticated=X/postgres,service_role=X/postgres}`; `anon` and `PUBLIC` cannot execute it, but `authenticated` can call it through the public RPC surface.
- Its second parameter `p_viewer_user_id` defaults to `auth.uid()`, but the function body does not require a caller-supplied value to equal `auth.uid()`. It evaluates owner/viewer block, friendship and profile-lock state for the two UUIDs supplied. This creates a potential pairwise privacy-information oracle for authenticated callers who know user IDs; this is an exposure finding, not evidence that it has been exploited.
- Repository code search found no Android or Edge Function direct caller. The tracked source grant appears in `supabase/migrations/20261204070906_nexo_profile_lock_privacy_enforcement.sql`, where authenticated was explicitly granted execution.
- A fresh live dependency query found eight other public functions that reference this helper; all eight are `SECURITY DEFINER` routines owned by `postgres`: `nexo_can_view_member_profile_media`, `nexo_get_member_friends`, `nexo_get_member_profile`, `nexo_posts_can_view_post`, `nexo_posts_get_member_profile`, `nexo_posts_get_member_reels`, `nexo_profile_albums_can_view_album`, and `nexo_profile_pinned_post_get`. They pass the actual caller identity from `auth.uid()` or a value assigned from it.
- **Recommended narrow forward fix after migration reconciliation:** revoke direct `EXECUTE` from `authenticated` on `public.nexo_profile_lock_blocks_view(uuid,uuid)` while retaining `service_role` execution if required. The eight internal callers remain `SECURITY DEFINER` and owned by `postgres`, so they should continue invoking the helper as its owner; verify this with the SQL security invariants and two-account tests before deployment. Do not blanket-revoke the other 218 functions.

### Test-environment boundary

- `list_projects` returned only the connected `NEXO` project (`ruerfdxpbywfyqtgzopi`), which is production. `list_branches` returned zero development branches.
- The migration ledger remains at 112 live records; the unresolved live-only `nexo_call_lifecycle_reliability` record is still present. The only tracked live-independent source snapshot has 113 SQL files and the reconciliation gate remains open.
- No non-production project or development branch is currently available for destructive/live integration tests. Those suites remain disabled. No branch/project was created because no environment or cost approval was available and migration history is not yet reconciled.

### No production remediation performed

The following remain queued behind migration reconciliation and isolated acceptance: the helper grant restriction, the 19 policy performance rewrites, duplicate-index cleanup, any broader SECURITY DEFINER review, and the Auth leaked-password-protection setting. No production database or Auth configuration was changed.

## 9 December 2026 — SQL security-invariant script integrity repair

A history audit found the checked-in `supabase/tests/security_invariants.sql` first became malformed in commit `78b63b6259aa5eab8566a38f6b253900ad7656cd`. That change left multiple `ROLLBACK` statements inside one source file, duplicated the remaining PL/pgSQL body, and introduced unmatched `$needle$` fragments. Later test-assertion commits inherited the malformed tail. The test file was rebuilt from its last structurally valid revision, `88e71ed56a0a2eaae15c72b041adfcbbf417f890`, with the subsequent intended notification and push assertions reapplied in one continuous DO block.

The restored source includes assertions for post reaction/comment, friend-request creation/acceptance, group invitations, mentions, birthdays, normalized push-trigger state, idempotency index and private legacy push-trigger functions. A new expected-grant assertion specifies that `nexo_profile_lock_blocks_view(uuid,uuid)` must not be directly executable by `authenticated` or `anon`, while `service_role` retains execution; it also verifies all eight existing SECURITY DEFINER callers remain present. This is a future remediation contract; no production ACL was modified.

`ci/test_security_invariants_structure.py` is added and wired into the Codespaces builder and Android Actions. It is a source-structure test only, not a PostgreSQL syntax/runtime test. The actual SQL invariants still require execution in a disposable non-production project after migration reconciliation.

### Follow-up parameter-binding sweep

A targeted live-catalog scan of authenticated-callable SECURITY DEFINER functions with `viewer`, `actor` or `sender_id` parameters returned four routines:

- `nexo_friend_list_custom_audience_save(p_viewer_user_ids uuid[])`: binds ownership to `v_user_id := auth.uid()` and validates each selected ID against active friendship and block state before writing the caller's own audience.
- `nexo_messaging_can_send_private_message(p_sender_id, p_recipient_id)`: rejects unless `p_sender_id IS NOT DISTINCT FROM auth.uid()`.
- `nexo_stories_can_view(p_story_id, p_viewer_id)`: requires `p_viewer_id = auth.uid()` before evaluating story visibility.
- `nexo_profile_lock_blocks_view(p_owner_user_id, p_viewer_user_id)`: unlike the other three, does not require `p_viewer_user_id = auth.uid()` and remains directly executable by authenticated users in the live ACL.

This is a narrow parameter-name-based review, not proof that all 219 routines are safe. Within this small caller-supplied viewer/actor set, it confirms why the profile-lock helper grant is the focused candidate for remediation rather than a reason to remove client EXECUTE from all access-check RPCs.

## 9 December 2026 — Profile-lock helper caller-owner regression tightened

The forward-only SQL security invariant now requires each of the eight specifically audited SECURITY DEFINER callers of `nexo_profile_lock_blocks_view(uuid,uuid)` to remain owned by the Supabase `postgres` role and to retain the helper reference. This records the owner-context assumption needed before revoking direct `authenticated` execution on the internal helper. The database-free Python guard now checks the exact eight caller signatures and the intended helper privilege assertions, rather than relying only on the aggregate count of eight.

Source commits: SQL owner assertion `d94dee2cbab026339f4ce98029b468326c621990`; static caller-inventory test `efc86ec69e49afb55e4844e0234cf5b5b6c7c54c`. The last owner-reported Codespaces success preceded these changes, so a fresh builder run is required. This is test-source hardening only; no production grant/schema change was performed, and SQL runtime execution remains gated on migration reconciliation and an isolated non-production database.

### Live catalog verification of the eight owner-context callers

A fresh read-only query against the connected production catalog returned all eight expected signatures. Every row reports `function_owner = postgres`, `security_definer = true`, and `owner_can_execute_helper = true`. The helper privilege check reports `authenticated_can_execute_helper = true` and `service_role_can_execute_helper = true` for all eight rows (these two values describe the helper ACL, repeated per caller). This directly confirms the owner-context assumption used by the forward SQL invariant while also confirming that the client-facing grant has not yet been removed. The query was SELECT-only; no grant or other production state was changed.

### Exact helper ACL semantics in the source guard

A final static-test review tightened `ci/test_security_invariants_structure.py` again: it now matches the complete SQL privilege expression, specifically requiring `authenticated` and `anon` to be denied helper EXECUTE while `service_role` retains it. Checking only that the three role names appeared somewhere in the block could allow an accidental role/negation swap to pass. Commit: `a57d956f250d9100215a494caa5e5f01d2153f68`. This is a source-only guard improvement and still requires a current-main Codespaces run; no production grant was changed.

### Exact live helper ACL snapshot

A direct `pg_proc`/ACL read of `public.nexo_profile_lock_blocks_view(uuid,uuid)` returned owner `postgres`, `prosecdef = true`, `proconfig = {search_path=""}`, and ACL `{postgres=X/postgres,authenticated=X/postgres,service_role=X/postgres}`. Effective privilege checks returned `anon=false`, `authenticated=true`, `service_role=true`. This confirms the focused RPC exposure is authenticated-only (not anon/PUBLIC); the planned authenticated revoke is still pending migration reconciliation and isolated acceptance. SELECT-only; no ACL changes.

## 10 December 2026 — Migration source recovery update

A read-only query confirmed that the live `supabase_migrations.schema_migrations` record for `20261202052806 / nexo_call_lifecycle_reliability` retained one full SQL statement in `statements text[]` (no rollback array). That exact SQL has now been restored to `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql`. It includes the initial expiry RPC, its original ACL and the one-minute call-expiry cron schedule. A current catalog read confirms the active scheduler is job ID 4. The tracked later `20261202080000` migration explains the current function-body and grant overlay; it does not replace the scheduler.

The updated repository snapshot is **114 tracked SQL files / 112 live migration rows**, with **112 mapped**, **36 exact**, **76 version-drifted**, **2 tracked files without ledger entries** (`posts_foundation` and the friend/group push migration), and **zero live-only rows**. The updated filename-order comparison reports **12 adjacent descents / 204 pairwise disagreements**. The source file/CSV/documentation restoration did not execute the recovered SQL or modify production.

The connected account still exposes no non-production project or branch. SQL security invariants and destructive/two-account integration tests remain disabled until an isolated environment is provisioned through an approved path. No production database, cron, Auth, Storage or Edge Function change was made.

## 10 December 2026 — Migration source fidelity recovery

The live migration-history table exposes one SQL statement for each of its 112 rows. Fourteen mapped tracked migration files, including the previously live-only call-lifecycle source, have been restored from exact statements[1] payloads and byte-for-byte verified. This is source recovery only: no DDL, ACL, cron, migration-ledger, Auth/Storage or user-data change was performed.

The restored sources include the missing conversation-album delete RPC, the applied accepted-message-request behavior, and the historical idempotent-send sequence (initial 10,000-character migration followed by the separate 4,000-character contract-fix migration). See docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.

Migration history remains unreconciled: 114 tracked SQL files / 112 live rows, 76 timestamp/name drifts, two tracked-only migrations, four duplicate-prefix groups, 12 adjacent descents and 204 pairwise order disagreements. No non-production project or development branch is exposed by the connected Supabase account, so destructive and two-account integration tests remain disabled.

## 10 December 2026 — posts_foundation and legacy feed RPC

A read-only exact-pattern scan of all 112 live migration statements found no CREATE TABLE definition for `public.posts`, `public.post_reactions` or `public.post_comments`, and no base definitions for `nexo_posts_create` or `nexo_posts_get_feed`. The tracked posts_foundation file remains absent from the live ledger. The live tables and RPCs do exist with later extensions; their original deployment event cannot be attributed from the current ledger.

All three tables have RLS enabled, no policies, and no direct anon/authenticated table grants. Aggregate row counts only: 7 posts, 11 reactions, 6 comments.

The legacy `nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER and authenticated-executable; its body does not call the shared post visibility helper or check profile-lock/block state. Current Android Home uses the protected cursor RPC, but the legacy endpoint remains directly callable. Preserve the existing forward-migration remediation plan and test in a non-production two-account environment after migration history reconciliation. No production change was made.

## 10 December 2026 — Friend-request and group-invitation push trigger audit

Live catalog inspection confirms each relationship table currently has an inbox trigger plus a separate legacy push-only trigger. The inbox trigger functions write member_notifications but do not enqueue FCM; the legacy push-only functions enqueue old sender_id/invited_by route payloads. Friend-request acceptance also enqueues using old sender_id metadata. There is no generic FCM trigger on member_notifications.

The queue has unique event/device deduplication on recipient_id, device_id, notification_type and payload.event_id. The integer-priority notification-record overload and the push enqueue routine are present. Both writer RPCs are SECURITY DEFINER and deny direct authenticated/anon execution. Legacy push-only functions are likewise not directly executable by clients.

The tracked but unapplied migration replaces inbox trigger function bodies with normalized route payloads and a conditional central-writer gate, and removes the two legacy push-only triggers. It has been reviewed but not applied. Complete migration-order reconciliation and isolated two-account push/deduplication tests remain required. No production trigger, function, ACL, queue or data was changed.

## 10 December 2026 — Registration rate-limit provenance and cleanup audit

The saved Library catalog export function definition for `nexo_check_registration_availability(text,text,text)` matches the live `pg_get_functiondef` exactly after newline normalization. The live table `nexo_registration_check_limits` has three columns (`ip_hash` primary key, `window_started_at` default now(), `request_count` default 0), RLS enabled, no policies, no direct anon/authenticated grants and only the PK index. The RPC has empty search_path, SECURITY DEFINER and EXECUTE only for postgres/service_role.

An exact-pattern scan across the 112 migration-history statements found no CREATE TABLE source for this table and no stored CREATE OR REPLACE FUNCTION statement for this RPC. No registration-specific cron job exists. Two table rows are currently expired and older than one day; no hash or row contents were queried. Do not manually delete them as a production remediation. The original table source and deployment order remain unresolved; bounded cleanup belongs in a future forward migration after CLI/order reconciliation and disposable replay.



## 10 December 2026 — Historical evidence review and applied-ledger filename alignment

- Historical review result for `20261201120000_posts_foundation.sql`: source introduced in Git commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. GitHub reports no push workflow run associated with that commit; the repository workflows are Android/build workflows and contain no Supabase migration deploy command. No relevant pull request/deployment artifact was recovered. The live ledger has no row or stored SQL statement defining the base posts tables or foundation RPCs. The tables and RPCs nevertheless exist in production. The 12:00 filename timestamp is a plausible sequence slot after the 10:26 comment-reader function migration and before the 16:06 media ALTER migration, but this is not proof of execution. Whether the schema predated the ledger snapshot or was applied outside tracked migrations remains unknown.
- Historical review result for `20261207090000_nexo_friend_request_group_invitation_push.sql`: the Git source was introduced and later amended on 7 December; no live migration row exists. Live friend-request and group-invitation tables still have legacy push-only insert triggers enabled. Keep the source pending for isolated two-account tests.
- Repository-only alignment has now been prepared for the 112 migrations that are actually recorded in the live ledger. **76 filenames were renamed** to `<live_version>_<live_name>.sql`; 36 were already exact. The two tracked-only files above remain unchanged. Every mapped migration name now matches its ledger version and name.
- Every rename reuses the original Git blob SHA; migration SQL bytes are unchanged. The 112-row order audit now reports **0 adjacent descents / 0 pairwise order disagreements**; all 114 tracked filenames have unique 14-digit prefixes.
- **Important operational boundary:** this is a repository filename alignment only. It does not prove a clean replay or authorize `supabase db push`. A read-only `supabase migration list --remote` is expected to show 112 matching applied migrations plus the two tracked-only local files. Do not run `db push`, `migration repair`, `db reset --linked`, production DDL or replay until the posts-foundation provenance is resolved and an isolated non-production replay passes.
- This alignment is one atomic Git commit on the existing `main` branch. No branch was created and no production database object, migration-ledger row, data, trigger or function was changed.


# Source: docs/DESTINATION_MIGRATION_LEDGER_RECONCILIATION.md

# Destination Supabase Migration Ledger Reconciliation

**Audit date:** 2026-12-27  
**Destination project:** `jkulhszqwgfuyqnqhnes` (NEXO)  
**Scope:** read-only comparison of the live destination migration ledger against the tracked destination/transfer migration artifacts.

## Current live ledger

The live destination ledger contains **64 rows**. The latest row is:

`20261227094157 / nexo_auth_registration_trigger_login_fix`

The complete read-only snapshot is recorded in [DESTINATION_MIGRATION_LEDGER.csv](DESTINATION_MIGRATION_LEDGER.csv).

### Result

| Check | Result |
|---|---:|
| Live ledger rows | 64 |
| Live ledger versions unique | Yes |
| Live ledger order monotonic | Yes |
| Tracked destination migration artifacts matching version + name | 63 |
| Same-name tracked source with timestamp mismatch | 1 |
| Missing destination artifact | 0 |
| New forward migration created by this audit | 1, not applied |

The single mismatch is now resolved as a provenance mapping (without changing either history):

- Live ledger identity: `20261227094157_nexo_auth_registration_trigger_login_fix`
- Tracked source: `supabase/migrations/20261227094200_nexo_auth_registration_trigger_login_fix.sql`
- The authoritative live ledger row stores the applied SQL in `supabase_migrations.schema_migrations.statements[1]` and records `created_by=aropu2017@gmail.com`.
- GitHub commit `8e47074143f1bff747d17226a0875ad19271649c` introduced the registration-trigger SQL at **2026-12-27 09:41:50Z**, seven seconds before the live migration version `20261227094157` was recorded. Its commit diff contains the registration-trigger SQL corresponding to the live ledger statement.
- The repository's current filename uses `20261227094200`, so the mismatch is a **filename/timestamp rename after the applied deployment**, not evidence that a different migration body was deployed.
- A normalized whole-statement comparison is intentionally not used as proof because the tracked file contains explanatory comments and the live ledger statement does not preserve those comments identically. The authoritative mapping is therefore commit provenance + live stored statement + ledger identity.
- Do not rename, delete, edit, or add a duplicate migration merely to make the timestamps align.

## Important distinction: source history vs destination history

The existing `docs/MIGRATION_RECONCILIATION.csv` describes the earlier production/source migration history and the repository's transfer placeholders. It must not be interpreted as proof that all source migrations were replayed into the new destination.

The current destination was established through the tracked transfer migration family, whose rows intentionally preserve migration history without copying historical production data or secrets into source control.

The destination ledger therefore has its own reconciliation artifact: `docs/DESTINATION_MIGRATION_LEDGER.csv`.

## Replay status

A clean-room replay of the entire repository migration directory is **not yet proven**.

Reasons:

1. The repository contains historical source migrations that belong to the original production lineage.
2. The destination ledger uses transfer/history placeholders for the cross-account migration.
3. The original pre-history schema provenance is not equivalent to a fresh Supabase migration replay.
4. The latest registration-trigger fix has an identity/timestamp mismatch between the live ledger and tracked source.
5. The new SECURITY DEFINER hardening migration created by this task is intentionally **not applied** until it has passed isolated replay/acceptance and is added to the destination deployment sequence.

## Deterministic reconciliation procedure

1. Keep every applied migration SQL immutable.
2. Treat the 64-row destination ledger snapshot as authoritative for destination migration identity.
3. Treat `20261227094200_nexo_auth_registration_trigger_login_fix.sql` as a tracked source candidate, not as byte-exact proof of `20261227094157`.
4. Before the next destination schema deployment, compare the stored `supabase_migrations.schema_migrations.statements[1]` for `20261227094157` against the tracked source after normalization and record the exact provenance result.
5. Apply new schema changes only through new timestamped migrations after the destination migration sequence has been validated.
6. Never repair the live migration ledger manually to make repository filenames appear aligned.
7. For the new SECURITY DEFINER hardening migration, first execute the focused SQL fixture against the disposable Supabase project, then use the normal Supabase migration deployment path so the destination ledger records the new migration identity.

## Verification checklist

- [x] Read live destination migration ledger.
- [x] Confirmed 64 live rows.
- [x] Confirmed latest live version/name.
- [x] Confirmed the login-fix live statement exists.
- [x] Recorded all live destination identities in `DESTINATION_MIGRATION_LEDGER.csv`.
- [x] Identified the single tracked/live identity mismatch.
- [x] No applied migration was edited or deleted.
- [x] No migration ledger row was modified.
- [ ] Full clean-room replay from an empty Supabase platform.
- [x] Provenance mapping for the 20261227094157 login-fix source established from the live stored statement, ledger metadata, and GitHub commit `8e47074143f1bff747d17226a0875ad19271649c`.
- [x] Isolated replay of the new SECURITY DEFINER hardening migration.
- [x] Production/destination application of the hardening migration through the normal migration mechanism.

## Safety boundary

No live destination DDL, data, Storage object, migration-ledger row, Edge Function deployment, or user data was changed by this reconciliation audit.

# Source: docs/DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md

# Disposable PostgreSQL execution evidence — 26 December 2026

**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Environment:** Existing non-production Supabase project `NEXO-Isolated-DB-Validation`  
**PostgreSQL:** 17.12  
**Execution channel:** Direct SQL execution against the isolated project's PostgreSQL database  
**Production:** Not accessed or modified

## Why this execution route was used

GitHub-hosted Actions jobs repeatedly failed before runner allocation (`runner_id=0`, no steps). The local environment did not provide a PostgreSQL server/client. The isolated Supabase project's PostgreSQL SQL execution endpoint was available even though its Data API remained quota-restricted.

The existing focused test runners intentionally reject remote database URLs. Those protections were not weakened. Instead, the existing fixture SQL, migration/function source and assertion SQL were executed in temporary, dedicated schemas within the isolated project's PostgreSQL database.

## Friend/group push integration

Executed, in one transaction with explicit rollback:

1. `ci/postgres/friend_group_push_fixture.sql`, namespace-isolated.
2. The source-derived smallint and integer overloads of `nexo_notifications_record`.
3. The source-derived `nexo_push_enqueue_to_active_devices` implementation, with the fixture's Vault and HTTP shims kept inside the isolated test schema.
4. `supabase/migrations/20261207090000_nexo_friend_request_group_invitation_push.sql`.
5. `ci/postgres/friend_group_push_assertions.sql`.

All 12 assertion groups completed without a PostgreSQL exception. Coverage includes inbox/push fan-out, per-device idempotency, preferences, reciprocal blocks, inactive/self-event suppression, acceptance routing and deduplication, group-invitation grouping, trigger preservation/removal, helper ACL/security context, and no external HTTP dispatch.

## Legacy-feed privacy integration

1. `ci/postgres/legacy_feed_privacy_fixture.sql`, including a schema-local `uid()` shim driven by the same request-claim setting.
2. The source-derived `nexo_profile_lock_blocks_view` helper.
3. The source-derived `nexo_posts_can_view_post` helper with the same profile-lock guard insertion used by the checked-in loopback runner.
4. `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
5. `ci/postgres/legacy_feed_privacy_assertions.sql`.

All 8 assertion groups completed without a PostgreSQL exception. Coverage includes catalog signature/return contract, profile lock, reciprocal blocks, audience rules, recursive shared-source visibility, discovery redaction, profile-photo visibility, aggregates, owner visibility, inactive/deleted content and authenticated-only RPC grants.

## Isolation and cleanup evidence

- Each suite used a dedicated temporary schema; all `public`, Vault, network shim and Auth references were redirected into that schema.
- Each suite was wrapped in an explicit transaction ending in `ROLLBACK`; no test rows, functions, triggers or schemas were retained.
- One initial friend/group attempt correctly stopped on an assertion caused by a schema-name string not yet being redirected. The corrected rerun succeeded; the same schema could be recreated, proving the failed transaction left no schema behind.
- A post-run catalog query on PostgreSQL 17.12 reported zero residual test schemas, 46 user tables (unchanged from the pre-run count), and zero tables in the production-style `public` schema.
- The test fixture's Vault contained no credentials and the HTTP shim recorded no outbound dispatch call.

## Evidence boundary and remaining work

This is genuine PostgreSQL execution evidence for the focused SQL fixtures and assertions on the isolated Supabase PostgreSQL engine. It is **not** an execution of the original Python/psql loopback runners, a complete Supabase Auth/JWT/PostgREST/Storage/Realtime test, or a full historical migration replay. The schema qualification and isolated Auth shim are test harness adaptations; results must not be represented as proof of production equivalence.

The GitHub Actions runner-allocation issue remains. The database-free Python source regression suite remains unexecuted. The full migration baseline and posts-foundation provenance remain unresolved. The Data API quota restriction still blocks end-to-end PostgREST/API validation.

## Gate status

- [x] Friend/group trigger, inbox and push-queue SQL acceptance executed against disposable PostgreSQL.
- [x] Legacy-feed privacy SQL acceptance executed against disposable PostgreSQL.
- [x] Successful transaction rollback and failed friend/group attempt cleanup checked.
- [ ] Database-free Python source regression suite successfully executed.
- [ ] Full ordered migration replay against an authoritative baseline.
- [ ] Auth/JWT/PostgREST/Storage/Realtime platform integration acceptance.
- [ ] Migration provenance and baseline blockers reconciled.

**Milestone remains OPEN.** No production database changes, live data changes, billing/quota changes, APK build or release occurred.

# Source: docs/DISPOSABLE_SUPABASE_PLATFORM_PREFLIGHT_20261226.md

# Disposable Supabase Platform Preflight — 26 December 2026

## Environment

- Project: `NEXO-Isolated-DB-Validation`
- Project ref: `bltdihxanlahiqbzquvc`
- Region: `ap-south-1` (Mumbai)
- PostgreSQL: `17.12.0.012`
- Status at verification: `ACTIVE_HEALTHY`
- Monthly project quote before creation: `$0`
- Scope: read-only PostgreSQL catalog inspection only.

This is a newly provisioned disposable project, separate from production NEXO. No production database connection/query/write/export was made. Disposable-only changes include extension installation, the exact MFA DDL compatibility probe, and the forward-only MFA internal-function hardening migration. No synthetic Auth user/factor records or secrets were inserted.

## Expanded catalog preflight

The initial expanded SELECT completed successfully and returned **29 probes: 20 available, 9 unavailable**. The two missing extensions were then installed in the disposable project, and a follow-up catalog query confirmed **27 available, 2 unavailable**.

| Probe | Available | Evidence |
|---|---:|---|
| role: anon | Yes | `pg_roles.rolname` |
| role: authenticated | Yes | `pg_roles.rolname` |
| role: service_role | Yes | `pg_roles.rolname` |
| role: authenticator | Yes | `pg_roles.rolname` |
| schema: auth | Yes | `pg_namespace.nspname` |
| relation: auth.users | Yes | `to_regclass` |
| function: auth.uid() | Yes | `to_regprocedure` |
| function: auth.jwt() | Yes | `to_regprocedure` |
| function: auth.role() | Yes | `to_regprocedure` |
| relation: auth.mfa_factors | Yes | `to_regclass` |
| relation: auth.sessions | Yes | `to_regclass` |
| schema: storage | Yes | `pg_namespace.nspname` |
| relation: storage.objects | Yes | `to_regclass` |
| relation: storage.buckets | Yes | `to_regclass` |
| function: storage.foldername(text) | Yes | `to_regprocedure` |
| schema: realtime | Yes | `pg_namespace.nspname` |
| schema: cron | Yes after isolated extension install (initially absent) | `pg_namespace.nspname` |
| relation: cron.job | Yes after isolated extension install (initially absent) | `to_regclass` |
| function: cron.schedule | Yes after isolated extension install (initially absent) | `pg_proc.proname` |
| schema: net | Yes after isolated extension install (initially absent) | `pg_namespace.nspname` |
| function: net.http_post | Yes after isolated extension install (initially absent) | `pg_proc.proname` |
| publication: supabase_realtime | Yes | `pg_publication.pubname` |
| schema: vault | Yes | `pg_namespace.nspname` |
| relation: vault.decrypted_secrets | Yes | `to_regclass` |
| extension: pg_net | Yes after isolated extension install (initially absent) | `pg_extension.extname` |
| extension: pg_cron | Yes after isolated extension install (initially absent) | `pg_extension.extname` |
| extension: supabase_vault | Yes | `pg_extension.extname` |
| PostgREST pre-request setting | No | `current_setting(..., true)` |
| authenticator role pgrst.db_pre_request config | No | `pg_db_role_setting.setconfig` |

Additional catalog observations:

- The `authenticator` role has `statement_timeout`, `lock_timeout`, and preload-library settings, but no `pgrst.db_pre_request` entry.
- `pg_available_extensions` confirmed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available. Both were installed successfully in the disposable project using a dedicated migration named `enable_isolated_pg_cron_and_pg_net`. Follow-up catalog checks confirmed the `cron` and `net` schemas, `cron.job`, `cron.schedule` / `cron.unschedule`, `net.http_request_queue`, and `net.http_post` now exist.
- No cron job was scheduled and no `net.http_post` request was submitted by this work. Installing the extensions is not evidence of scheduler execution or HTTP delivery.
- The Supabase issue scan initially flagged `pg_net` in `public`. After the schema-placement correction, a fresh issue scan returned zero findings and complete security/performance/health check statuses.
- The `supabase_realtime` publication exists with `puballtables=false`; migration-specific table membership and actual Realtime delivery remain to be tested.
- Auth and Storage relations are owned by the Supabase platform. They must not be replaced with locally fabricated relations in this Supabase-compatible environment.
- The Vault schema/relation and extension exist. No Vault secret values were read or inserted by this work.
- `pg_net` is registered in the `extensions` schema (version 0.20.4); its API objects remain in `net`. The first install briefly registered it in `public`, but after verifying both request and response queues were empty, it was dropped and recreated in `extensions` per current Supabase guidance.

## Migration dependency implications

1. **Auth:** keep real platform roles, Auth relations and helper functions. Add synthetic test identities/factors/sessions only through a disposable Auth path. Validate signed JWT claims, role mapping, MFA and session revocation via actual Auth/PostgREST requests. A hand-written `auth.uid()` function or request-claim GUC is only a narrow SQL fixture.
2. **Storage:** retain real `storage.objects`, `storage.buckets` and helper functions. Use synthetic buckets and objects through the Storage service. Validate policies, ownership, uploads, deletes and cleanup with service requests. Empty fake tables are not an acceptable replacement.
3. **Realtime:** retain the real publication/schema; assert the required NEXO tables are members after migrations, then validate authorization and delivery through the Realtime service. Publication existence alone is not proof.
4. **Vault:** retain the platform Vault relation but keep it empty. Tests that need worker configuration should use an isolated no-secret stub or inert synthetic values. Never copy production secrets.
5. **Cron and pg_net:** initially absent but available and now installed in this disposable project (`pg_cron` 1.6.4 and `pg_net` 0.20.4). Use the real extensions for catalog/DDL compatibility. Keep worker URLs and Vault secrets unset; test scheduling with inert commands and HTTP through a local-only capture path. Actual scheduled execution and outbound delivery remain untested. Do not permit external network calls.
6. **PostgREST pre-request:** absent from both current setting and authenticator role configuration. Test actual PostgREST role configuration and hook execution in an isolated environment. Direct invocation of the NEXO hook does not prove the request hook is wired.

Source migration groupings:

- Auth identity: 83 direct `auth.uid()` hits; Auth user relation: 14 files.
- MFA/AAL: `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql`.
- Session lifecycle/revocation: `20261204065511_nexo_per_session_management_and_revocation.sql`.
- Cron scheduling: `20261201170824`, `20261202052806`, `20261202064310`, `20261202094527`, `20261203080308`.
- Realtime publication/authorization: call and notification migration paths documented in the per-file matrix.
- Storage: posts/media, messaging, stories, conversation albums, broadcast, profile albums, app-update and comment-media paths.
- Vault/HTTP: message-expiry, story expiry, call-provider cleanup and push-dispatch paths.

## Verification boundary and next actions

- The expanded catalog SELECT was executed successfully against the disposable project's PostgreSQL database before and after extension installation (20/29, then 27/29 probes available). The extension installation itself completed successfully through Supabase's migration operation.
- The SELECT body was run through Supabase's SQL execution interface; psql-only `\\pset` client directives were omitted.
- The Python source guard, psql runner, focused friend/group and legacy-feed PostgreSQL suites, migration replay, rollback, teardown/recovery, Auth API/PostgREST request flow, Storage API, Realtime delivery, cron execution and pg_net delivery remain unexecuted.
- The full ordered migration replay remains blocked by the missing authoritative pre-history schema baseline and the unresolved provenance of the tracked-only posts foundation. Do not fabricate bootstrap DDL or migration-ledger rows.
- Keep **Isolated Database Validation and Migration Readiness OPEN**.

## 26 December 2026 — Disposable extension enablement follow-up

- Read-only `pg_available_extensions` inspection showed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available to the disposable project but not installed.
- Installed both extensions only in `NEXO-Isolated-DB-Validation` using the disposable migration `enable_isolated_pg_cron_and_pg_net`. Supabase reported success.
- Follow-up catalog verification confirmed `cron` and `net` schemas, `cron.job`, `cron.schedule(text,text,text)`, `cron.unschedule`, `net.http_request_queue`, and `net.http_post`. The expanded preflight now reports **27/29 probes available**; the only missing probes are the current-session PostgREST setting and the authenticator role-level `pgrst.db_pre_request` configuration.
- No cron job was scheduled and no HTTP request was dispatched. No NEXO application migration was replayed. No production resource was touched.

## 26 December 2026 — pg_net schema placement and advisor recheck

- The first isolated `pg_net` installation registered the non-relocatable extension in `public`, and the Supabase issue scan surfaced one `extension_in_public` warning.
- Before correction, read-only checks confirmed both `net.http_request_queue` and `net._http_response` were empty. No project migration depended on pg_net yet and no worker requests had been submitted.
- Following current Supabase guidance, dropped and recreated `pg_net` with `SCHEMA extensions`. Verification confirmed `pg_net` 0.20.4 is registered in `extensions`, while its API remains in the `net` schema. `pg_cron` 1.6.4 and `supabase_vault` 0.3.2 remain installed.
- Re-ran the targeted catalog check: pg_cron, pg_net, `cron.job`, `cron.schedule`, and `net.http_post` are present; the authenticator `pgrst.db_pre_request` role setting remains absent.
- Re-ran Supabase project issues after the correction: **zero findings**; security, performance and health checks each report complete.
- No cron jobs or HTTP requests were started. The operation changed only the disposable project's extension registration. Production NEXO remains untouched.

## 26 December 2026 — MFA/PostgREST migration-specific platform probe

- Applied the exact tracked migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to the disposable project under the isolated test migration name `isolated_mfa_pre_request_platform_probe`. Supabase reported success.
- Read-only catalog verification confirmed `authenticator` now has `pgrst.db_pre_request=public.nexo_mfa_pre_request`; the restrictive `storage.objects` policy `nexo_require_aal2_for_enrolled_users` exists for `authenticated`; both NEXO MFA functions exist as SECURITY DEFINER functions with empty search_path.
- The platform pre-request role-setting probe is now present. The current-session `current_setting('pgrst.db_pre_request')` probe remains absent because the catalog query runs as the administrative database session, not as the PostgREST authenticator role. Overall: **28/29 probes available**, with that session-scoped probe not applicable to the administrative connection.
- A post-migration Supabase issue scan returned three warning findings: direct RPC execution of `public.nexo_mfa_pre_request()` by anon/authenticated and `public.nexo_mfa_access_allowed()` by authenticated. These are produced by the tracked migration's grants. They require a security/API exposure review; this validation did not modify the source migration or revoke grants because the hook and RLS policy depend on the intended execution context.
- **Boundary:** successful DDL/catalog compatibility only. No signed Auth JWT was sent through PostgREST, no MFA factor was enrolled, no request-hook execution or session enforcement was tested end-to-end, and no Storage upload or Realtime delivery was attempted. This isolated migration probe is not full ordered replay.

## 26 December 2026 — MFA internal-function exposure hardening

### Root cause

The tracked MFA migration placed two `SECURITY DEFINER` functions in the exposed `public` schema:

- `nexo_mfa_pre_request()` must be executable by `anon`, `authenticated`, and `service_role` so PostgREST can run the hook under request roles.
- `nexo_mfa_access_allowed()` must be executable by `authenticated` and `service_role` because the restrictive RLS policies invoke it.

Their direct grants were intentional for those execution contexts, but keeping them in `public` also exposed them as direct RPC endpoints. Supabase's security advisor correctly flagged one anonymous and two authenticated SECURITY DEFINER RPC surfaces.

### Forward-only correction

Added `supabase/migrations/20261226100000_nexo_mfa_internal_function_hardening.sql`. It:

- Creates/restricts the `private` schema and grants only the schema usage required by request/RLS roles.
- Moves both existing functions from `public` to `private` without changing their function bodies or SECURITY DEFINER/search_path properties.
- Restricts `nexo_mfa_access_allowed()` execution to authenticated/service_role.
- Keeps `nexo_mfa_pre_request()` executable by anon/authenticated/service_role for internal PostgREST pre-request invocation.
- Repoints the existing NEXO restrictive MFA policies (including Storage objects) to the private helper.
- Changes the authenticator setting to `private.nexo_mfa_pre_request` and reloads PostgREST configuration.

The historical migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` was not modified.

### Disposable-project execution evidence

Applied the exact new migration to `NEXO-Isolated-DB-Validation`; Supabase returned success. Follow-up PostgreSQL catalog and role checks verified:

- Both functions now reside in `private`, remain SECURITY DEFINER with owner `postgres`, and retain empty search_path.
- `anon` no longer has EXECUTE on the policy helper; authenticated/service_role retain it.
- The pre-request function remains executable by anon/authenticated/service_role.
- `authenticator` now points to `private.nexo_mfa_pre_request`.
- The Storage restrictive MFA policy now calls `private.nexo_mfa_access_allowed()`.
- Direct SQL role-context smoke calls to the pre-request function as anon and authenticated both returned normally; the policy helper returned `true` for a session without a user identity, as designed.

The Supabase security issue scan now returns **zero security findings** with the security check complete.

### Remaining verification limits

This is DDL, ACL, policy-catalog and SQL role-context evidence, not an end-to-end API proof. No signed JWT was sent through PostgREST; no actual API request verified that the private-schema pre-request hook runs after configuration reload. No synthetic Auth user/factor was enrolled, so the AAL2 rejection path remains untested. Storage upload and Realtime behavior remain untested. No production project was accessed or changed.

## 26 December 2026 — CI runner allocation recheck after MFA hardening

- Push-triggered runs for the new migration both failed before runner allocation:
  - Isolated DB validation: `51896178889`
  - Friend/group PostgreSQL integration: `51896178902`
- Both job records show `runner_id=0`, an empty runner name and `steps=[]`. No Python tests, psql runner, fixture, or PostgreSQL service ran.
- The successful disposable Supabase migration/catalog/ACL checks are independent database evidence; they do not substitute for the blocked focused CI suites or signed-JWT PostgREST verification.

## 26 December 2026 — PostgREST request probe blocked by project service restriction

### Request path and evidence

- Confirmed the disposable project remained `ACTIVE_HEALTHY` for database access and PostgreSQL 17.12.0.012. The `authenticator` role retained `pgrst.db_pre_request=private.nexo_mfa_pre_request`.
- Confirmed `pg_net` 0.20.4 is installed in `extensions` and its `net` HTTP worker is available. Submitted a read-only GET to the project's Data API through `net.http_get` using the disposable project's legacy anon JWT. This was a real outbound request from the disposable database, not a direct SQL invocation of the hook.
- A first GET to the PostgREST root returned HTTP 401 with `Invalid API key` and a hint that only a service-role key is accepted for that root endpoint. This response is endpoint-specific and does not establish hook behavior.
- A second GET targeted `/rest/v1/profiles?select=id&limit=0` with the anon JWT. The gateway returned HTTP **402**: `Service for this project is restricted ... exceed_storage_size_quota`. The response was stored as pg_net request ID 2. This means the Data API request was rejected by the platform restriction before a usable PostgREST response could be observed; the hook's execution is therefore **not verified**.
- A read-only aggregate query of `storage.objects` returned 0 objects and 0 bytes from object metadata. This does not explain the platform quota flag or prove that all storage accounting is empty; no deletion, quota reset, plan change, or spend-cap change was attempted.
- PostgREST logs in the inspected 15-minute window contained configuration reload/schema-cache messages but no request record attributable to the two pg_net probes. No signed user JWT or MFA-enrolled identity was used.

### Interpretation and next action

The database connection and SQL execution path remain available, but the project's Data API is currently blocked by the reported storage quota restriction. Do not attempt to bypass the platform restriction with Appwrite, an alternate endpoint, or service-role credentials. Do not upgrade the plan, remove spend caps, delete objects, or otherwise alter quota settings autonomously.

The next prerequisite is owner/platform resolution of the disposable project's `exceed_storage_size_quota` restriction through Supabase project usage/support controls. After the Data API is restored without changing production, repeat the GET using the anon JWT and inspect PostgREST request evidence; then create synthetic Auth user/factor state and verify AAL1 rejection and AAL2 acceptance. Keep all tests in the disposable project.

**Status:** MFA catalog/ACL hardening remains verified; actual PostgREST hook execution and signed-JWT/AAL2 behavior remain blocked and unverified. Milestone remains OPEN. Production was not accessed or modified. No APK build/release occurred.

# Source: docs/E2EE_ARCHITECTURE.md

# NEXO End-to-End Encryption (E2EE) — Architecture and Audit

**Status:** Architecture proposal / audit only. **No E2EE implementation is enabled. No production schema, message behavior, key records, or UI claims were changed by this document.**  
**Audit date:** 5 December 2026  
**Android package:** `com.nexo.community`  
**Supabase project:** NEXO production project (read-only metadata/schema inspection for this audit)

> **Security claim policy:** NEXO must not describe messages, attachments, or calls as end-to-end encrypted until a complete client-side protocol implementation has passed interoperability, authorization, lifecycle, recovery, abuse and independent security review. Account MFA, HTTPS/TLS, Android Keystore session encryption, private Storage buckets and RLS are valuable controls, but none by itself provides E2EE.

## 1. Executive finding

The current app sends ordinary message text to the Supabase message RPC and stores attachment objects in the existing private message-media bucket. The `messages` table has a plaintext-capable `body` column; the `message_attachments` table records ordinary Storage bucket/path and media metadata. The Android `MessagingRepository` and `ChatScreen` contain no message encryption/decryption or protocol-state handling, and `app/build.gradle.kts` has no dedicated messaging cryptography/protocol dependency.

The app does have `NexoKeystoreCrypto`, which uses AES-GCM with an Android Keystore key. It is used by `NexoEncryptedSessionManager` to encrypt Supabase Auth access/refresh session data at rest in local SharedPreferences. This protects local session storage; it does **not** encrypt messages before they reach Supabase, and it is not an E2EE message protocol.

### Live Supabase audit

Read-only inspection of the live project found the following:

| Object | Live schema | Current state | Interpretation |
|---|---|---|---|
| `user_encryption_keys` | `user_id`, `device_id`, `key_id`, `public_key`, `algorithm` (default `X25519`), `key_version`, `revoked_at` | 0 rows | Public-key registry shape exists; no user's device key has been registered |
| `conversation_encryption_settings` | `conversation_id`, `encryption_enabled` (default false), `protocol` (default `NEXO-E2EE`), `key_version`, audit fields | 0 rows | No conversation is configured as encrypted; a protocol label is not an implementation |
| `conversation_key_envelopes` | `conversation_id`, `user_id`, `device_id`, `key_version`, `encrypted_key_material` | 0 rows | No conversation key envelope has been created |
| `messages` | `body text` remains present | 23 rows with non-null body at audit time | Existing text is not client-side encrypted by NEXO |
| `message_attachments` | Storage bucket/path, file name, MIME type, size and media metadata | 5 rows at audit time | The attachment record does not carry an E2EE ciphertext/protocol/key reference |

The three encryption tables have RLS enabled. At audit time there were no policies on these tables and neither `anon` nor `authenticated` had direct table SELECT/INSERT/UPDATE privileges. This is a **default-deny** state; do not add broad table policies or grants just to make the Android client access them. The intended access path needs a reviewed, least-privilege RPC/API contract.

Six live `SECURITY DEFINER` RPCs exist. Their current privilege check showed `anon_execute = false` and `authenticated_execute = true`:

| RPC | Existing check/behavior observed | Outstanding protocol gap |
|---|---|---|
| `nexo_encryption_register_public_key` | Requires an active device belonging to `auth.uid()`; validates key ID, public-key string and algorithm lengths; registers a public key | Algorithm is only length-checked (not allow-listed); no identity-key signature, proof of possession, protocol key-package/prekey or key-transparency verification |
| `nexo_encryption_get_conversation_public_keys` | Requires active conversation membership; returns active members' non-revoked public keys for active devices | No signed identity binding or verified-key status is returned |
| `nexo_encryption_get_my_key_envelopes` | Requires active conversation membership; returns envelopes for `auth.uid()` in that conversation | No client protocol state, envelope authentication or device recovery semantics |
| `nexo_encryption_set_conversation` | Requires active membership; only group admins can change a group's encryption setting; increments key version on update | Can set a flag/version but cannot create or validate a protocol session, ensure key coverage or guarantee rekeying |
| `nexo_encryption_store_key_envelope` | Requires active encrypted-conversation membership; requires an active recipient device with a non-revoked public key; checks current key version; stores opaque envelope bytes as text | Server cannot prove the envelope is cryptographically correct; there is no sender signature/key-package binding or post-membership-change epoch workflow |
| `nexo_encryption_revoke_public_key` | Revokes a key belonging to `auth.uid()` | Does not itself invalidate old envelopes, create new sessions or force all affected conversations to rotate keys |

All six functions use an empty `search_path` and check the authenticated user/membership/device context in the function body. This is a positive baseline, not a completed security audit. Any future changes must re-check function owners, grants, nested SECURITY DEFINER calls, active-session/AAL enforcement, RLS and storage boundaries.

### Project-wide Supabase Security Advisor context

A read-only Security Advisor snapshot taken on 5 December 2026 also reported:

- 40 project tables with RLS enabled but no policies (INFO). The three E2EE tables are among them. For those three, a separate privilege query confirmed that `anon` and `authenticated` have no direct SELECT/INSERT/UPDATE privileges, so this is currently a closed/default-deny configuration rather than evidence of public table exposure. Other tables require their own grants/RPC audit; do not generalize this result.
- 195 authenticated-callable `SECURITY DEFINER` functions (WARN). This is a generic linter signal, not proof that each function is unsafe. NEXO deliberately exposes several RPCs to authenticated users; each must be audited for identity, ownership, membership, active-session/AAL, fixed search path and least-privilege grants. The six E2EE RPCs were inspected individually for their main user/device/membership guards, but still require adversarial SQL tests and security review.
- Supabase Auth leaked-password protection was reported disabled (WARN). This is a separate account-security backlog item; it was not changed during the E2EE audit because enabling it affects signup/password-update acceptance and needs its own configuration and regression test plan.

No corresponding encryption migration files or Android call sites for these RPCs were found in the current tracked `main` tree. Treat the live schema/functions as **database-side groundwork that has not been reconciled into the repository migration source of truth**. Export/reconcile them through the normal migration workflow before modifying them; do not hand-edit production objects.

## 2. Security goals and trust boundaries

### Goals

1. Only the intended, currently authorized participant devices can recover plaintext message content and attachment contents.
2. The delivery service, database, object storage, push service and routine operators receive ciphertext, not message plaintext or attachment keys.
3. Support asynchronous delivery, multiple devices per user, offline recipients, out-of-order/duplicate delivery and safe state recovery.
4. Provide authenticated identity/key changes, user-verifiable safety numbers or QR fingerprints, and clear alerts when a contact's identity key changes.
5. Provide forward secrecy and a defined post-compromise recovery story through an established ratcheting/group protocol.
6. Remove a departed, blocked or revoked device from future key epochs; do not retroactively claim that a recipient who already received plaintext can be made to forget it.
7. Keep authorization, account status, blocks, restrictions, group membership, message requests and rate limits enforced on the server independently of message encryption.

### Explicit non-goals / residual metadata

E2EE does not automatically hide who communicates with whom, conversation membership, timestamps, delivery/read events, attachment sizes, network addresses or message frequency. Those remain metadata unless a separate, reviewed privacy design reduces them.

E2EE cannot protect content after a participant's device is compromised, unlocked and controlled by an attacker, or after a participant deliberately exports, screenshots or forwards plaintext. Server-side backups of plaintext must not exist in an E2EE mode. Push notification bodies must be generic and must never include plaintext messages.

Calling encryption is a separate design. The existing Cloudflare RealtimeKit/SFU call path must not be described as E2EE unless media-frame encryption and key distribution are separately implemented and independently validated end to end.

## 3. Protocol selection — decision still open

**Do not implement a home-grown handshake, ratchet, key derivation scheme, group-key distribution or serialization format.** Select an established protocol and a maintained implementation with a documented security model, interoperable test vectors, reproducible builds, licensing clarity, Android support and a support/upgrade path.

Candidates to evaluate in a contained proof of concept:

- **One-to-one asynchronous messaging:** the Signal design family uses an asynchronous initial key agreement (PQXDH in the current published specification) followed by the Double Ratchet. The ratchet derives new message keys and is intended to provide forward secrecy and recovery properties. The official `libsignal` repository exposes Java APIs backed by Rust and publishes an Android artifact, but its maintainers explicitly say external use is unsupported and APIs/implementations may change. That makes it a candidate for technical study, **not an automatic production dependency**.
- **Group conversations:** IETF MLS (RFC 9420) specifies asynchronous group key establishment, group membership epochs, forward secrecy and post-compromise security. RFC 9750 describes the architecture for deploying MLS. A maintained, compatible Android/Kotlin implementation must be identified and validated before selecting it.
- **Unified protocol option:** evaluate whether a suitable MLS implementation can safely and efficiently serve both direct conversations (two-member MLS groups) and larger group conversations. Compare it with a hybrid pairwise/MLS design; do not choose two protocol families without an explicit migration/interoperability plan.

### Library qualification gate

Before adding a dependency, produce a written comparison covering:

- Maintainer, release cadence, security response process, supported protocol revision and known advisories.
- Android Java/Kotlin API stability, Rust/JNI/native requirements, ABI coverage for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, minimum SDK 26, JDK/NDK toolchain compatibility and release APK size impact.
- License and redistribution requirements; supported use outside the library maintainer's own application.
- Persistent protocol-state format, database migration/versioning, crash-safe transactions, concurrent sending/receiving and multi-device operation.
- Cross-implementation test vectors and independent review history.
- Recovery, key transparency, identity verification and account/device revocation support.
- No release dependency may be added until a small isolated prototype compiles for all four ABIs and its interoperability tests pass.

## 4. Proposed key and device model

Keep account identity, device identity, protocol session state and message/attachment keys separate.

1. **Account identity root:** an account-level signing identity used to authenticate devices. Its private material must not be stored on the NEXO server. The exact algorithm/format is selected by the qualified protocol implementation.
2. **Device identity:** each registered device gets a distinct protocol identity and a signing binding to the account identity. A device public key must be authenticated as belonging to that account; an arbitrary public-key upload is not sufficient.
3. **Protocol key material:** one-time/rotating prekeys or MLS KeyPackages are generated and consumed/rotated according to the selected protocol. Public material can be stored server-side; private protocol state must remain on participant devices.
4. **Local protection:** use Android Keystore for non-exportable wrapping/signing keys where supported and for encrypting persisted protocol state. If the protocol requires software-managed private keys, encrypt them at rest with a Keystore-protected wrapping key. Do not assume every protocol curve/key type is hardware-backed on every supported Android device; detect actual security level/capability and fail safely.
5. **Conversation state:** maintain a protocol/session identifier and version, ratchet or MLS epoch state, replay/duplicate protection, and a clear mapping between conversation membership and cryptographic participants.
6. **Message key lifecycle:** derive a fresh per-message key from the protocol state, use an authenticated-encryption mode, and securely discard no-longer-needed message/chain keys in accordance with the protocol. Do not persist a single permanent conversation AES key and reuse it indefinitely.

### Device inventory and verification

- A new device must publish a protocol key package only after authenticating its account identity.
- Existing trusted devices should approve or securely transfer trust to a new device; a server-side session login alone must not make a device silently trusted for E2EE.
- Contacts need a safety-number/QR comparison or an equally strong verification path.
- Identity-key changes, reinstallation, lost devices, restored backups and new devices must trigger clear UI and security events.
- Device removal/revocation must update the protocol state and rotate conversation keys for remaining participants.

## 5. Direct and group conversation lifecycle

### Direct messages

1. Fetch the recipient's authenticated, active device key packages using a scoped API.
2. Verify the recipient identity binding and any key-transparency proof before establishing a session.
3. Establish the asynchronous session using the selected audited protocol.
4. Encrypt plaintext and authenticated metadata on the sender device. Store only protocol ciphertext/header and essential delivery metadata.
5. Recipient devices decrypt locally and update protocol state atomically with successful processing.
6. Handle replay, out-of-order messages, skipped-key limits, duplicate delivery, device offline state and protocol-state rollback according to the protocol specification.

### Group messages

Use an authenticated group protocol with explicit membership epochs. Adding/removing a participant, losing a device, revoking a device, changing a member's key or detecting compromise must create and distribute a new group epoch. New epoch keys must not be available to removed members. Define whether a newly added member can read any historical messages; default to **no historical access** unless the group explicitly and securely chooses otherwise.

### Message transport/database representation

For an E2EE-enabled conversation, the server must never receive plaintext in `messages.body`. The implementation will need a versioned payload contract (exact field names deferred until library/protocol selection) for protocol identifier/version, ciphertext, authenticated protocol headers, sender-device identity and required non-secret metadata.

- Existing unencrypted conversations remain clearly marked unencrypted. Do not silently label old plaintext rows as encrypted.
- When encryption is enabled, all clients participating in that conversation must advertise protocol support and complete key establishment before sending an encrypted-mode message.
- Prevent mixed plaintext/ciphertext fallbacks that silently downgrade a protected conversation. A downgrade or unsupported-device state must be explicit and block secure-mode sending rather than falling back invisibly.
- Search, previews, message forwarding, edit/delete, reply, reactions, receipts, pin/star, disappearing messages and moderation/reporting require explicit E2EE-compatible designs. Server-side search and content moderation cannot inspect ciphertext; use client-side search and abuse-report flows where the user deliberately submits decrypted evidence.

## 6. Attachment and voice-message encryption

1. Generate a fresh random data-encryption key per attachment (or per bounded encrypted chunk set) on the sender device.
2. Encrypt the file locally using the selected protocol's reviewed AEAD construction; bind conversation ID, attachment ID, content type, size, and chunk index/version as authenticated associated data where appropriate.
3. Encrypt filenames, captions, MIME details, thumbnails and duration metadata when those fields would reveal sensitive content. Do not leave plaintext thumbnail previews or audio waveforms in object storage.
4. Wrap the attachment data key to the recipient devices using the conversation protocol; never upload the data key itself.
5. Upload ciphertext only to the existing private Storage bucket. The server may store ciphertext size/hash and non-sensitive routing metadata.
6. Recipients download ciphertext using normal membership-authorized short-lived URLs and decrypt locally after authenticating the envelope.
7. Support resumable encrypted chunk uploads/downloads, tamper detection, retry and signed-URL refresh without reusing an AEAD nonce/key pair.
8. Treat voice notes, video thumbnails, shared albums, forwarded attachments and media in notifications as part of the same encryption boundary.

## 7. Recovery, backup and compromise response

Recovery is an explicit product/security decision, not a server-side password reset.

- **Preferred baseline:** secure device-to-device transfer from an already trusted device, authenticated by the account identity and an explicit user approval ceremony.
- **Optional user-controlled recovery:** a high-entropy recovery secret or passphrase-derived wrapping key can protect an encrypted backup. The server stores only the encrypted backup; the server must never hold the recovery secret or plaintext account/message keys. Recovery must be designed against offline guessing and include rate limiting where a server-mediated attempt exists.
- **Recovery loss:** users must be told that loss of all trusted devices and the recovery secret may make historical E2EE content unrecoverable. Do not imply that a normal email/password reset restores encryption keys.
- **Device compromise/revocation:** revoke device identity and server sessions; reject its future key packages; advance every affected direct/group session or MLS epoch; show affected contacts a key-change warning; audit completion.
- **Algorithm compromise/version change:** specify a protocol-version migration and force fresh sessions/epochs. Do not mutate serialized state in place without a reversible migration and compatibility matrix.

## 8. Server-side authorization and Supabase requirements

The existing encryption tables are currently default-denied and the six current RPCs are authenticated-only. Preserve that posture until a full API contract has been threat-modeled.

For future changes:

- Keep direct table privileges revoked for `anon` and `authenticated` unless a documented use case requires a narrowly scoped policy. Prefer narrowly scoped RPCs or service-internal functions with strong `auth.uid()`, active-session, AAL and membership checks.
- Keep every SECURITY DEFINER function's search path fixed/empty, schema-qualify objects, audit its owner and every callable nested function, and explicitly grant only the required roles.
- Enforce sender/recipient device membership, active-device state, current protocol epoch/version, group membership and revoked key status on every key-envelope operation.
- Verify key packages/signatures/identity bindings on clients. Server-side storage of an uploaded `public_key` string is not proof that it belongs to the claimed person.
- Add rate limits and abuse controls for registration, key retrieval, envelope distribution and epoch changes.
- Trigger rekey on group membership changes, block/removal where required, device revocation and account compromise. Ensure a stale envelope cannot restore access to a previous epoch.
- Keep the key/envelope schema and functions represented in checked-in, ordered SQL migrations. Current live DB objects were not found in the tracked migration files; reconcile this drift before extending the schema.
- Never place private keys, recovery secrets or plaintext message data in Edge Function logs, diagnostics, crash reports, analytics, push payloads or support traces.

## 9. Implementation phases and acceptance gates

| Stage | Deliverable | Exit criteria |
|---|---|---|
| 0 — Audit and threat model | Current-state inventory, explicit security goals, metadata analysis and misuse cases | Security reviewer signs off threat model; current plaintext/E2EE boundaries documented |
| 1 — Protocol/library spike | Minimal isolated Android prototype for direct and group protocol candidates | Supported license/API, reproducible four-ABI build, cross-implementation test vectors, persistence/restart and offline tests pass |
| 2 — Device/key foundation | Authenticated device identities, public key packages, verification UI, protected local protocol state, restricted server APIs | Multi-device registration, key replacement/revocation, RLS/RPC grants and negative authorization tests pass |
| 3 — One-to-one encrypted text | Client encrypt/decrypt, ratchet state, ciphertext transport, explicit E2EE UI | Database/Storage contain no plaintext for protected test chats; two-account/multi-device tamper/replay/offline tests pass |
| 4 — Media and voice | Per-attachment keys, encrypted media, thumbnails and voice payloads | Storage only contains ciphertext; tampering, retry/resume and signed-URL paths cannot reveal plaintext |
| 5 — Group E2EE | Authenticated group protocol/epochs, joins/leaves/removal and key rotation | Removed members cannot decrypt new-epoch messages; newly added members get only the chosen history policy |
| 6 — Recovery and operational hardening | Trusted-device transfer, optional user-held recovery, alerts and migration | Loss/revoke/restore scenarios pass; security and privacy review complete |
| 7 — Limited rollout | Clearly labeled opt-in E2EE test cohort with rollback and no downgrade | Independent penetration/protocol review; privacy review; production incident/rollback plan; two-account and multi-device device acceptance |

**Release gate:** Do not mark E2EE complete or display a lock/“end-to-end encrypted” claim until Stages 0–7, including independent review, pass. Transport TLS, account MFA, local session encryption, RLS, or the existence of the current schema/RPCs do not satisfy this gate.

## 10. Required security test matrix

- Direct two-account setup; identity key/fingerprint verification; wrong-key substitution; key change warning.
- Three or more participants; add, remove, leave, block, restrict and device revocation; new epoch behavior.
- Offline recipient; duplicate, replayed, delayed and out-of-order ciphertext; skipped-key limit; concurrent sends on two devices.
- App crash/process death during encrypt/decrypt and state persistence; app reinstall; multi-account switch; secure device transfer.
- Corrupt ciphertext, altered authenticated metadata, truncated payload, nonce misuse and old/revoked envelope rejection.
- Attachment ciphertext-only Storage inspection; MIME/filename/thumbnail metadata privacy; tampered chunk and interrupted upload.
- Server/RLS/Storage negative tests: non-member, removed member, blocked member, revoked device, AAL1, revoked session and anonymous requests.
- Database/Edge Function/push/analytics/diagnostic/log inspection to prove plaintext and private key material are absent.
- Protocol version migration, old-client handling and downgrade attempts.
- Independent cryptographic implementation/protocol review and documented residual risks.

## 11. Source and standards references

- [RFC 9420 — The Messaging Layer Security (MLS) Protocol](https://www.rfc-editor.org/rfc/rfc9420.html): group key establishment, membership epochs, forward secrecy and post-compromise security.
- [RFC 9750 — The Messaging Layer Security Architecture](https://www.rfc-editor.org/rfc/rfc9750.html): architecture and deployment considerations for MLS.
- [Signal Double Ratchet specification](https://signal.org/docs/specifications/doubleratchet/): asynchronous one-to-one ratcheting and per-message key derivation.
- [Signal PQXDH specification](https://signal.org/docs/specifications/pqxdh/): asynchronous initial key agreement.
- [Signal libsignal repository](https://github.com/signalapp/libsignal): Java/Android distribution information and explicit external-use/API stability limitations.
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore): local key protection and non-exportable key capabilities.

## 12. Current conclusion

NEXO has **E2EE schema/API groundwork only**, not an end-to-end encrypted messaging implementation. The live key tables are empty and default-denied; the current app sends plaintext-capable message bodies and does not invoke the key RPCs. The next safe step is protocol/library qualification and migration reconciliation, not flipping `encryption_enabled`, granting direct table access, or changing the current messaging UI.

# Source: docs/EDGE_FUNCTION_SOURCE_AUDIT.md

# NEXO Edge Function source and deployment reconciliation

**Audit date:** 7 December 2026  
**Project:** Connected NEXO Supabase project  
**Purpose:** Compare active Edge Function deployment metadata and source with the current `main` branch. Read-only audit; no function was deployed or reconfigured.

## Deployment inventory

| Edge Function | Active version | Gateway JWT verification | Source comparison at audit |
|---|---:|---:|---|
| `nexo-call-session` | 12 | Enabled | Both deployed files match `main` byte-for-byte |
| `nexo-call-cleanup-worker` | 2 | Enabled | Matches `main` byte-for-byte |
| `nexo-message-expiry-worker` | 9 | Enabled | Matches `main` byte-for-byte |
| `nexo-stories-expiry-worker` | 1 | Enabled | Matches `main` byte-for-byte |
| `nexo-realtimekit-webhook` | 2 | Disabled | Matches `main`; validates the `rtk-signature` using the provider's published RSA public key |
| `nexo-app-update-publisher` | 7 | Disabled | **Does not match `main`**: deployed version 7 still accepts one `universal` APK and concatenates signed URLs; tracked `main` now requires four ABI variants, normalizes signed URLs and preserves all historical APK artifacts. Deployment pending CI. |
| `nexo-registration-check` | 4 | Disabled | Original deployed source was restored to `main`; tracked source now contains a pending rate-limit IP hardening change not yet deployed |
| `nexo-push-worker` | 9 | Enabled | Live deployment differs from `main`; see below |

Three functions have Gateway JWT verification disabled because they implement their own public-endpoint controls: RealtimeKit signature verification, the pre-auth registration availability key/rate-limit contract, and GitHub token/build validation. This does not make the static app publishable key a user identity credential. The remaining five functions require a valid Supabase JWT at the gateway; the push worker also checks for the `service_role` role in the verified bearer JWT.

## Registration availability recovery and follow-up

- Active deployed function: `nexo-registration-check` version 4; deployment verification setting is `verify_jwt=false`.
- Recovered deployed `index.ts` from the live Supabase function source and committed it as `supabase/functions/nexo-registration-check/index.ts`. The initial restored file was byte-identical to deployed version 4.
- The endpoint validates the app's public Supabase API key, validates email/mobile input, hashes a request IP and calls `nexo_check_registration_availability` using the service-role client. The database function has `SECURITY DEFINER`, an empty search path and EXECUTE granted only to `service_role`; `anon` and `authenticated` cannot execute it directly.
- Live table `public.nexo_registration_check_limits` has `ip_hash` as its primary key, RLS enabled, no policies and no direct `anon` or `authenticated` table privileges. The RPC permits 12 checks per IP-hash window per minute.
- The deployed function originally trusted the first `X-Forwarded-For` element before `CF-Connecting-IP`. Cloudflare documents `CF-Connecting-IP` as the consistent origin-facing visitor-IP header and warns that `X-Forwarded-For` can contain multiple proxy-provided values; the first value is not a safe trust anchor when callers can supply an initial header. See [Cloudflare HTTP headers](https://developers.cloudflare.com/fundamentals/reference/http-headers/) and [Supabase Edge Function logging](https://supabase.com/docs/guides/functions/logging).
- Updated the tracked function to use only `CF-Connecting-IP` for the IP hash and return 503 when it is absent or malformed. It does not fall back to `X-Forwarded-For` or `X-Real-IP`.
- Hardened `supabase/functions/_shared/nexo_registration_client_ip.ts` to validate dotted-decimal IPv4, reject hostnames/shorthand/octal-looking/out-of-range addresses, validate IPv6 including IPv4-mapped IPv6, and canonicalize IPv6 before hashing so equivalent textual addresses share one rate-limit bucket.
- Expanded the Deno test file to seven test groups covering trusted-header precedence, no fallback, missing/empty/multi-value rejection, malformed IPv4/hostnames, IPv6 normalization, embedded IPv4 tails, zero-run tie-breaking, malformed group counts and ambiguous compression. The CI workflow already invokes this test file.
- Final source provenance: helper commit `c52618e547ed8bb53efe6d62de07f5195bd502f8` (blob `b28f4f2b12d36ae472c365d81cea0854a65b022c`); test commit `59b9fcd02712b633e3614e8a8f58440de18e4f9f` (blob `e5cb223a5cdfed6c845b26c3045cae6838169fea`). Earlier helper revisions were superseded.
- A standalone Node 22 harness using a source-equivalent copy of the helper logic passed 19/19 IPv4/IPv6 vectors (7 valid, 12 invalid); this is not a Deno test run or an Edge Function runtime test. GitHub Actions runner allocation has repeatedly failed before steps, so the Codespaces builder is now also wired to install checksum-pinned Deno 2.9.8 and run the four pure local test suites (24 current test cases) before Gradle. This runner change is source-present and shell-syntax checked; the actual Deno run remains pending the next Codespaces build.
- **Pending deployment:** Active version 4 has not been updated. The tracked change is not live until a reviewed deployment is performed and verified. No Edge Function was deployed as part of this audit.
- **Missing database source:** No registration-named SQL migration or matching registration RPC/table source was found in the tracked migration inventory/repository code search. The live table/RPC are not yet represented by a reproducible, ordered migration source. Do not invent a migration timestamp or apply a reconstructed migration before linked CLI history/local replay reconciliation.

### Registration database function — partial historical source recovered (8 December 2026)

A prior-session Library artifact, `Pasted text(3).txt`, contains a complete catalog-exported definition for `public.nexo_check_registration_availability(text,text,text)`. The saved 2,777-character definition was compared with a fresh live `pg_get_functiondef` result; after newline normalization, the definitions match exactly.

A read-only live catalog snapshot confirms:

- Table `public.nexo_registration_check_limits` has exactly three columns: `ip_hash text NOT NULL` (primary key), `window_started_at timestamptz NOT NULL DEFAULT now()`, and `request_count integer NOT NULL DEFAULT 0`.
- RLS is enabled, RLS is not forced, and there are no policies.
- The only index/constraint is the primary key on `ip_hash`.
- Table ACLs expose privileges only to `postgres` and `service_role`; no direct `anon` or `authenticated` table privileges are present.
- The RPC is `SECURITY DEFINER`, has an empty `search_path`, and its EXECUTE ACL contains only `postgres` and `service_role`; no `anon`, `authenticated` or PUBLIC execution grant exists.
- The table currently has one generic `nexo_diagnostic_audit_trigger` AFTER INSERT/UPDATE/DELETE. Its audit function records column names/operation for authenticated actors and deliberately returns without writing a user-attributed audit row when `auth.uid()` is NULL, as is the case for service-role/background writes. This is a later diagnostics overlay, not evidence that it belonged to the original registration table creation.

The saved function body itself validates non-null/maximum-length email, mobile and IP-hash values; enforces 12 requests per IP hash per minute; checks email in `auth.users`; and checks mobile in both Auth metadata and `member_private`. The live definition matches the saved artifact exactly after newline normalization.

**What remains unrecovered:** the original SQL migration or deployment artifact that created the table/function, its exact historical version/name, the source sequence in which RLS/grants were configured, and any other DDL/data side effects from that deployment. The saved artifact is a definition export, not the original migration file. This is partial source recovery only; do not invent a migration timestamp, add it to `supabase/migrations`, or replay/apply reconstructed SQL before the complete migration-history and local replay gates are cleared.
- **Cleanup gap (read-only recheck, 8 December 2026):** No registration-specific `cron.job` entry exists. `public.nexo_registration_check_limits` currently contains 2 rows; both are older than seven days and both windows expired more than one minute ago (oldest `2026-11-28 09:18:15.003261+00`, newest `2026-11-28 10:40:36.876669+00`). The table has only its `ip_hash` primary-key index. Each new IP hash can add another row; stale rows are not globally deleted by the RPC. Add a bounded retention cleanup only through a reviewed migration after migration history is reconciled; do not manually delete production rows as part of this audit.

## Push worker deployment drift

- Active deployed function: `nexo-push-worker` version 9; Gateway JWT verification is enabled.
- The deployed v9 source still contains an FCM `notification` block and its older payload allowlist/display-text logic.
- Current `main` instead imports `supabase/functions/_shared/nexo_push_payload.ts` and sends a data-only FCM request, with an allowlist of notification/event/target fields, generic text for direct/group messages, high priority and a 90-second TTL only for incoming-call notifications.
- The current shared payload builder has five Deno tests. The Android `NexoFirebaseMessagingService` reads title/body and routing metadata from the FCM data map and constructs the local notification.
- The source change is a deliberate notification-delivery and privacy update, not a safe reason to overwrite the tracked source with the older deployment. However, current deployed behavior remains stale until a tested deployment is performed.
- Do not deploy the push worker until the pure Deno payload/privacy suite runs successfully, a dedicated non-production integration project is available, and push delivery is verified with two test accounts/devices. The pure 24-test Codespaces Deno runner is source-wired but not yet executed; it does not replace the live two-account delivery suite.

## Milestone 0 follow-up

- [x] Compare all eight active Edge Function deployments with current `main`.
- [x] Recover the original deployed registration-check source to the repository.
- [x] Add a source-tested Cloudflare client-IP extraction helper and CI step; IPv4/IPv6 canonicalization source and seven Deno test groups are present, but actual Deno execution remains pending.
- [x] Identify the deployed push-worker drift from the tracked data-only implementation.
- [ ] Execute registration IP and push-payload Deno tests on a working runner.
- [ ] Reconcile/recover the registration RPC and rate-limit table migration source through the linked Supabase CLI workflow.
- [ ] Add and verify a retention-cleanup migration for stale registration IP hashes.
- [ ] Deploy and verify the registration IP fix only after the source tests pass.
- [ ] Deploy and verify the push data-only payload update only after isolated integration and notification-device acceptance pass.

**Status: audit complete; deployment and test acceptance remain open.**

### 10 December 2026 — Registration RPC/table provenance refresh

The Library artifact `Pasted text(3).txt` remains available. Its `nexo_check_registration_availability(text,text,text)` function definition (2,777 characters) was read and compared with a fresh live `pg_get_functiondef`; exact equality holds after newline normalization.

A fresh read-only catalog query confirms:
- `public.nexo_registration_check_limits` has only three columns: `ip_hash text NOT NULL` (primary key), `window_started_at timestamptz NOT NULL DEFAULT now()`, and `request_count integer NOT NULL DEFAULT 0`.
- RLS enabled, not forced; zero policies; only the primary-key index; no direct anon/authenticated table privileges.
- `nexo_check_registration_availability(text,text,text)` is `SECURITY DEFINER`, `search_path=''`, EXECUTE granted to postgres/service_role only, denied to authenticated/anon/PUBLIC.
- Exact-pattern scan across all 112 stored migration statements finds zero CREATE TABLE definitions for `public.nexo_registration_check_limits` and zero CREATE OR REPLACE FUNCTION definitions for the RPC.
- No registration cleanup cron job exists. The table contains two rows; both windows are older than one day and expired. No IP hashes or row-level data were returned.

This is verified RPC-definition source recovery, not a recovered original migration. The table's original CREATE TABLE statement, migration identity/order and any other deployment side effects remain unknown. Do not create a guessed migration timestamp, add reconstructed SQL under `supabase/migrations`, execute DDL or manually delete the two stale rows.

**Next safe step:** after the linked CLI migration-fetch/order reconciliation and isolated replay are available, create a reviewed forward migration for a bounded retention cleanup (for example, bounded deletion of old expired IP-hash windows) with SQL tests for active-window preservation, batch limits and repeated-run idempotency. Test on a disposable non-production project before deployment.

## APK publisher reconciliation — 29 December 2026

- Live Supabase reports `nexo-app-update-publisher` version 7 with `verify_jwt=false`.
- Retrieved live source shows a one-universal-APK contract, while the tracked `main` workflow and function source use four ABI-specific APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`). This contract drift explains why release publication cannot be assumed to work even when APK compilation succeeds.
- The live and tracked code both build signed upload URLs by concatenating `SUPABASE_URL` and the SDK's `signedUrl`; this is invalid if the SDK returns an absolute URL. Tracked source now uses `absoluteSignedUrl()` to handle absolute and relative SDK responses.
- Tracked cleanup is explicitly a no-op. No previously published APK/update object is eligible for automatic deletion, in accordance with the project's preservation requirement.
- Added `ci/test_nexo_app_update_publisher.py` and wired it into `android-debug.yml` to assert four-ABI parity, URL normalization and no APK deletion.
- **Pending:** CI run #2670, followed by deployment of the reviewed `main` function source and a live prepare/publish contract check. The production function has not yet been changed.

# Source: docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md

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

# Source: docs/FEATURE_SCHEMA_GAPS.md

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

- Home-feed optimistic reactions/comments with conditional rollback and authoritative server reconciliation.
- Visible “Why this post?” explanation using the existing recommendation-reason field and preference controls.
- Story media authorization/loading is independent of best-effort view tracking (with regression coverage in `NexoStoriesUiTest.kt`); device acceptance remains open.
- Searchable local sticker collections using the current text-message transport.
- Basic Create Reel flow using an MP4 post attachment, selected audience and the existing draft/publish RPCs.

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

# Source: docs/FULL_APP_DB_RECONCILIATION_20261229.md

# NEXO Full App ↔ Database Reconciliation

**Audit date:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android` (`main`)  
**Live Supabase project:** `jkulhszqwgfuyqnqhnes`

## Scope

Read-only reconciliation of the Android source, tracked Supabase migrations, live migration ledger, public schema, RPC surface, RLS policies, triggers and Storage buckets. No production schema/data changes were made by this audit.

## Current inventory

| Surface | Live / source count | Interpretation |
|---|---:|---|
| Tracked migration SQL files | 196 | Includes historical, recovered, draft and intentionally unapplied migrations |
| Live migration-ledger rows | 77 | Current production migration history |
| Public tables | 71 | Includes application and backend-support tables |
| Public functions | 288 | Includes client RPCs, SECURITY DEFINER helpers and backend functions |
| Public RLS policies | 61 | Direct table access remains constrained |
| Public triggers | 84 | Includes notification, cleanup and synchronization infrastructure |
| Storage buckets | 9 | Includes private application media and release/update storage |

The 196-versus-77 migration count is **migration-history drift, not proof that 119 migrations should be applied**. Many tracked files are historical/recovered/draft work, and some production objects came through the large transfer migration set.

## Live migration groups

The current production ledger contains:

- Initial post/comment foundations.
- A large `nexo_transfer_*` sequence covering schema, constraints, functions, triggers, RLS, Storage and transferred application data.
- App-release storage.
- Marketplace foundation/media storage.
- Security/auth hardening.
- Privacy/messaging/profile-media hardening.
- Notification/push hardening.
- Messenger metadata/realtime/member-preference/global-search work.
- Conversation deletion-for-me.
- Messenger RPC ACL hardening.
- R2 media/worker scheduling.
- Push-worker cron fallback.

The four post-thumbnail migrations and the thumbnail Edge Function remain source-side work unless separately confirmed in the live ledger; they must not be inferred as deployed from source presence alone.

## Feature contract reconciliation

### Green — implemented on both sides

- Authentication/session management
- Profiles and profile privacy
- Friends/follows/restrictions/blocking
- Posts/feed/reactions/comments
- Stories
- Messaging/conversations/message requests
- Groups/group invitations
- Broadcast channels
- Notifications and notification preferences
- FCM device registration/push delivery
- Presence
- Profile albums
- Featured profile content
- Pinned profile posts
- Contact QR
- Security/device management
- MFA
- Content moderation/reporting
- Marketplace foundation/media
- App update/release storage
- Call-session backend and Cloudflare call orchestration

These are architecture-level matches; device acceptance is tracked separately where applicable.

### Yellow — source/backend contract exists but needs live acceptance or deeper contract verification

- Story reactions/replies/viewer list
- Story media editing/playback
- Comment reactions and media attachments
- Feed cursor pagination/ranking snapshots
- Broadcast-channel discovery/pagination
- Marketplace end-to-end UI
- Messenger metadata/realtime/member preferences/global search
- Call lifecycle/provider cleanup
- Reels based on MP4 post attachments
- Persistent post-thumbnail processing/consumption

### Red / intentionally not implemented

These are not permitted to be presented as fully persistent features until a reviewed backend contract exists:

- Scheduled posts
- Structured post mentions/tags
- Post check-ins/location
- Feelings/activities
- Story Highlights
- Group polls
- Licensed Reel audio/catalogue
- Rich saved Reel drafts
- Persistent server-generated Reel/custom thumbnails
- Creator-side Reel moderation/appeals
- Rich server-side media processing beyond the currently deployed contracts

The absence of these tables/RPCs is intentional according to the feature-gap audit; do not create client-only persistence.

## Database-only objects that are not missing Android features

The following classes of live objects are backend infrastructure and do not require direct Android screens:

- push queues
- cleanup queues
- security/audit logs
- registration rate-limit state
- call-provider cleanup jobs
- encryption/key envelopes
- internal SECURITY DEFINER helpers
- worker/cron support
- server-side notification trigger functions

## Android-only/client-side state

Some Android functionality intentionally does not have a persistent database row:

- local sticker catalogue
- transient video poster frames
- local media-editing previews
- Compose/UI loading/filter state
- playback state
- local optimistic interaction state before server reconciliation

These are not database gaps.

## Migration-history blockers

Do **not**:

1. apply all GitHub-only migrations;
2. mark unknown migrations as applied;
3. edit an already-applied migration;
4. replay `posts_foundation` simply because its source file exists;
5. deploy the thumbnail schema/function solely because its source exists.

The known legacy `nexo_posts_get_feed(integer,integer)` compatibility RPC remains a separate security-remediation item because current Home uses the protected cursor feed instead.

## Contract verification executed in this audit

A representative sweep of Android PostgREST usage found 26 explicit RPC calls, including groups, Stories, channels, profile albums/featured/pins, feed/reels, notifications, presence, restrictions and push-device management. **All 26 names were found in the live public function catalog.** `nexo_notifications_publish_system` has two live overloads and therefore remains a call-signature review item, but the function name itself exists.

### Messenger location sharing — follow-up verification (29 Dec 2026)

The previous red classification for chat location sharing is superseded by implementation and live verification:
- Android has runtime location permission handling, current-location acquisition, the sendLocation RPC call, and a location-message renderer.
- The message_locations table is in the production supabase_realtime publication.
- The production migration ledger contains nexo_realtime_message_locations (live version verified independently of the repository filename prefix).
- RLS is enabled. The authenticated SELECT policy only exposes non-expired rows for messages the active conversation member may view, and requires the message not be deleted.
- Android subscribes to message_locations changes and refreshes the conversation.

This is source/database verification, not physical-device acceptance. Test on two devices before claiming full end-to-end runtime acceptance.

A direct Android table-query sweep found 17 table names:
`conversation_members`, `call_sessions`, `profiles`, `post_attachments`, `push_notification_queue`, `notification_preferences`, `nexo_app_releases`, `stories`, `messages`, `message_attachments`, `conversations`, `member_private`, `marketplace_listing_images`, `nexo_diagnostic_audit`, `call_participants`, `user_notes`, and `profile_privacy`. **All 17 exist in the live public schema.**

This is an important positive result: the sampled Android client is not currently pointing at obviously nonexistent production tables/RPCs.

## Next execution order

1. Build a canonical migration ledger reconciliation using live names/versions plus GitHub source provenance.
2. Classify every GitHub-only migration as **historical/recovered**, **draft**, **superseded**, **intentionally unapplied**, or **candidate for deployment**.
3. Map every Android repository/RPC call to a production RPC signature.
4. Map every user-facing database capability to its Android consumer.
5. Add CI checks so new Android calls cannot silently depend on unapplied migrations.
6. Re-run live security/RLS checks after the reconciliation.
7. Only then implement the next missing feature contract.

## Safety

This document records audit findings only. No production data, Storage objects, migration ledger rows, RLS policies or database functions were modified as part of the full-app reconciliation.

# Source: docs/ISOLATED_DATABASE_VALIDATION_PLAN.md

## 21 December 2026 — Native endpoint URL regression CI wiring

The isolated database workflow now has an explicit step for `ci/test_validate_native_stack_database_url.py`; its six URL parser cases are no longer merely included in the path filter. The combined-runner static guard also checks that the regression command remains wired into the local runner.

The GitHub Actions PostgreSQL service uses port 5432, which remains supported by the dedicated friend/group and legacy-feed URL guards. The native-stack URL validator is a separate contract for Supabase CLI native ports (54322 or 20000–32767).

**Status:** source and workflow wiring committed. Awaiting exact local test execution and an actual hosted/Codespaces run; no PostgreSQL integration result is claimed.
# NEXO — Isolated Database Validation and Migration Readiness

**Status:** In progress  
**Authorized scope:** Isolated, non-production validation only  
**Production boundary:** No production database operations, live-data changes, or production-affecting actions.

## Current baseline

- \`main\` checkpoint at milestone start: \`d17cd6a445dd290c9e8e7cd6a2fd65256c811559\`.
- The live migration ledger has 112 mapped migration identities. The repository contains 115 migration sources: 112 mapped and three held tracked-only candidates.
- The held sources are \`20261201120000_posts_foundation.sql\`, \`20261207090000_nexo_friend_request_group_invitation_push.sql\`, and \`20261221100000_nexo_legacy_feed_privacy_hardening.sql\`.
- The posts foundation's historical deployment provenance remains unresolved. Do not replay it as an ordinary timestamped migration or invent a ledger entry.
- The friend/group push candidate has an owner-reported 13 December isolated PostgreSQL run with 12 assertion groups passing. A later repeated-accepted-status regression was added and needs a fresh runtime rerun.
- The legacy-feed privacy candidate has 11/11 source-contract checks reported passing in a temporary fixture. PostgreSQL runtime and two-account acceptance remain pending.

## Latest source hardening — 21 December 2026

Both friend/group and legacy-feed disposable PostgreSQL runners convert malformed URL parsing failures into explicit fail-closed stops before connection attempts. Regression cases cover malformed bracketed IPv6 authorities and non-numeric ports. These source guards remain unexecuted until a hosted or Codespaces runner is available.

The friend/group disposable PostgreSQL runner now converts malformed URL parsing errors into an explicit fail-closed stop before connection attempts. Regression cases cover malformed bracketed IPv6 authorities and non-numeric ports. This source guard remains unexecuted until a hosted or Codespaces test runner is available.

### Combined native endpoint URL guard — source prepared (21 December 2026)

The combined native runner now delegates CLI-generated PostgreSQL URL validation to `ci/validate_native_stack_database_url.py`. It rejects malformed authorities/ports and requires the exact loopback host, approved native port, postgres user, admin database path, and no query or fragment before creating either test database. Direct unit regressions and a runner-order guard were added and wired into the local harness.

**Status:** committed source only; the new tests have not executed in this session. PostgreSQL acceptance and teardown/recovery still require a real Codespaces or hosted runner.

## Execution sequence

1. Build isolated test coverage for held candidates. Keep narrow synthetic fixtures separate from a full historical migration replay. The legacy-feed fixture derives shared audience/block and profile-lock helper definitions from tracked migration sources, applies the candidate migration to a loopback-only database, and tests privacy and compatibility behavior.
2. Run both focused PostgreSQL suites on a fresh disposable native stack or dedicated PostgreSQL service. Confirm results on the same source checkpoint.
3. Resolve posts-foundation provenance using repository history and available deployment artifacts. Do not infer execution from filename timestamps. If no authoritative record exists, design a documented local bootstrap baseline without changing production.
4. Validate full migration replay only after the baseline is understood. Replay in order in a fresh isolated environment, verify schema objects, grants, constraints, and data-integrity invariants, and test recovery by recreating the disposable environment.
5. Publish evidence and readiness assessment. Record exact commit, PostgreSQL version, migration set, commands, test totals, output/exit codes, recovery result, and unresolved limitations. Update execution log and roadmap.

## Validation boundary

- Every database URL must pass a fail-closed loopback/database-name guard.
- No production Supabase URL, production secret, live account, or live data is accepted by test runners.
- Test fixtures use synthetic identities and are disposable.
- Local HTTP/Vault helpers remain offline or intercepted; no FCM dispatch is part of PostgreSQL acceptance.
- Failed runs are recovered by destroying/recreating the isolated stack, not by touching production.
- A narrow fixture pass is not a full 112-migration replay and must not be described as one.

## Exit evidence

- Repeatable environment setup and teardown instructions.
- Passing loopback target safety tests.
- Verified PostgreSQL execution of both focused candidate migrations.
- Schema, grant, privacy, notification-queue, and data-integrity assertions.
- Verified recovery/recreation after a failed test run.
- A documented finding on posts-foundation provenance and a separate decision on full-history replay feasibility.
- Updated \`README.md\`, \`EXECUTION_LOG.md\`, migration reconciliation, provenance, and two-account acceptance records.

## Explicit exclusions

No APK rebuild or publishing; no production database changes; no production migration, repair, reset, or DDL; no modification of live user data; no feature development; no deployment or production configuration changes.

## Native runner lifecycle safeguards

The combined Codespaces runner is designed to create a fresh local native PostgreSQL stack under `/tmp`, validate the CLI-returned connection URL as loopback-only before creating two named disposable databases, and destroy the stack through an EXIT trap on success or failure. `ci/test_isolated_database_native_runner.py` statically checks these lifecycle and command-boundary safeguards. The static guard does not prove that stack startup, database execution, or teardown has succeeded; those outcomes require a real run and captured exit status.

## Current execution blocker (21 December 2026)

Five GitHub Actions executions/retries relevant to this gate (`50730159459`, `50730296884`, `50730331833` attempt 1, `50730331833` attempt 2, and `50731046112`) failed before runner allocation with `steps=null`. The friend/group workflow also failed before runner allocation (`50729992606` and `50731046086`). No validation command executed. The current assistant runtime also lacks PostgreSQL/Supabase CLI and container tooling and is not attached to the owner's Codespace. Runtime acceptance is therefore pending, not failed or passed. The next execution command in the owner's non-root Codespace is `bash ci/run_isolated_database_validation_native_postgres.sh`; capture output and exit status without sharing generated connection URLs or credentials.

### Additional privacy regression coverage (source prepared; runtime pending)

The legacy-feed fixture now explicitly exercises both directions of a block, positive visibility of a public post after profile unlock, redaction of a friends-only profile photo from a non-friend, and owner visibility of an only-me post. Matching source guards keep these assertions from being silently removed. These cases still require execution on isolated PostgreSQL before they count as runtime evidence.

The expanded privacy assertions are committed at `027e46bb371e298842103f981722ae51c12b0dfa`. The push correctly triggered both database workflows, confirming the path filters; their jobs still failed before any step ran. No test result should be inferred from these failures.

## Runtime catalog contract guard — source prepared (21 December 2026)

The legacy-feed PostgreSQL acceptance assertions now inspect the installed `public.nexo_posts_get_feed(integer, integer)` entry in `pg_catalog.pg_proc`. They require the RPC to remain STABLE and SECURITY DEFINER, retain an empty `search_path`, preserve both default arguments, and expose the exact legacy eleven output names and PostgreSQL types. This complements the existing runtime ACL checks and source-level signature test. A matching Python source guard ensures the catalog assertions remain present.

**Status:** committed source only. The SQL block and Python guard have not executed because hosted jobs still fail before runner allocation and no local PostgreSQL runtime is attached to this session. Do not count this as a passing test.

## Catalog guard CI attempt (21 December 2026)

The catalog SQL commit triggered both database workflows (runs `50731364922` and `50731364970`); the source-guard commit triggered isolated validation (`50731381217`). All three jobs failed before runner allocation with `steps=null`. The workflow path filters were verified to include `ci/postgres/**` and the legacy-feed guard files. No step or test ran, and the catalog SQL remains runtime-unverified.

## 21 December 2026 — Legacy-feed guard import defect fixed

- Source review found that `ci/test_legacy_feed_privacy_postgres_runner.py` referenced `ASSERTIONS` in multiple test methods without importing it from `test_legacy_feed_privacy_postgres.py`. Those methods would raise `NameError` when executed.
- Imported the shared assertion-file path and added an explicit fixture-existence test. The corrected Python source passed a syntax compilation check in the available assistant runtime.
- **Verification boundary:** syntax compilation is not execution of the full guard suite. The actual test methods remain unexecuted because GitHub Actions jobs have failed before runner allocation and no PostgreSQL/Codespaces runtime is attached here.

## 21 December 2026 — Post-fix workflow result

The guard-import fix at `9355c83445bfab2bd15e4a89e8e7dcec60a53778` triggered isolated database workflow run `50733888499`. Its job again failed before runner allocation with `steps=null`; no checkout or test step ran. The fix is source-reviewed and syntax-compiled, but the test suite remains unexecuted.

## 21 December 2026 — Legacy-feed profile-photo regression expansion

The synthetic legacy-feed PostgreSQL assertions now verify both redaction and allowed visibility: friends-only profile photos are hidden from non-friends; friends can see a friends-only photo; non-friends can see a public-profile photo; and owners can see their own photo. The Python runner guard requires these assertions to remain present.

**Status:** source prepared and committed; PostgreSQL execution remains pending. This does not close the isolated acceptance gate.

## 21 December 2026 — Current execution environment status

The latest source checkpoint is `1bf062dfc8a435163448e5e08a7ad7613825a07e`. Source content review confirms the new profile-photo assertions and their static guard are present, but no test execution is claimed. A shallow clone attempt from the available execution container failed because GitHub DNS could not resolve. Codespaces is unavailable under the monthly free-usage limit, while hosted Actions jobs have failed before allocating a runner. The next meaningful gate remains actual execution of the database-free Python guards followed by both disposable PostgreSQL suites; do not close the milestone based on source inspection.

## 21 December 2026 — Migration-history source audit checkpoint

The latest read-only GitHub review reconfirmed the original `posts_foundation` introduction commit (`a5b0127273f1788e76589a774f78f5454b913650`) and its SQL contents. No associated deployment workflow or authoritative deployment artifact is recorded in the repository history reviewed. The 12:00 filename prefix remains only a plausible slot between the 10:26 comment-reader migration and the 16:06 posts-media ALTER; it is not evidence of execution. The source creates base tables with `IF NOT EXISTS` and replaces early RPC bodies, including the legacy offset feed, so blind late replay against an extended schema is unsafe.

Current inventory remains **115 tracked sources / 112 mapped / 3 held candidates**. No provenance resolution or replay occurred in this checkpoint. Continue to keep the foundation out of replay until its origin is established or a separate, documented non-production bootstrap is designed and verified.

## 21 December 2026 — Fresh replay bootstrap design

### Dependency result

The current 112-entry applied history is not independently replayable from an empty database using only its recorded SQL sequence. The first recorded posts-dependent migration is `20261201102602_nexo_posts_comments_read.sql`; it defines a comment-read function that references `public.posts` and `public.post_comments`. The base tables are supplied only by the tracked-only `20261201120000_posts_foundation.sql`, whose filename timestamp is later than that first dependent migration. The next recorded posts migration, `20261201160600_nexo_posts_media_attachments.sql`, alters `public.posts` and adds attachment infrastructure.

A second dependency is function-level: `20261205100949_nexo_post_background_styles.sql` calls `public.nexo_posts_create(text,text)`, which is defined only in the held foundation source. Other early migrations wrap or replace foundation comment/reaction RPCs. Therefore a tables-only stub is not sufficient for a faithful replay; required foundation RPC dependencies must be present before the migrations that call them.

### Safe disposable strategy (design only; not yet implemented)

1. Start a fresh native Supabase PostgreSQL stack and create two isolated test databases. Keep the existing loopback-only URL validator and teardown trap. Do not use any remote URL or production credential.
2. Verify the native stack's prerequisite platform objects before replay: required roles/extensions, `auth.users`, `auth.uid()`, and the minimum Auth-compatible environment. The current combined runner excludes the Auth service, so the bootstrap must explicitly validate which Auth schema objects are supplied by the database image. If missing, create only a clearly synthetic local Auth prerequisite in each disposable database; never connect this bootstrap to production.
3. Provision the posts foundation as a **local bootstrap prerequisite**, not as an applied migration: create the base posts/reactions/comments schema and the specific foundation RPCs required by later migrations. Keep this bootstrap SQL in a clearly named `ci/postgres` file, record its source relationship to the held foundation migration, and make its intent explicit in comments. It must not insert a row into `supabase_migrations.schema_migrations` or modify the tracked migration timestamp/order.
4. Apply the 112 ledger-mapped migration files in the reconciled live version order. Fail immediately on the first SQL error. Do not silently skip, reorder, repair, or mark any migration as applied without execution.
5. Apply the two forward candidates only in separate, explicit acceptance phases after the 112-history replay: legacy-feed privacy hardening, then friend/group push. Keep their tests isolated so a failure identifies the candidate responsible. Do not treat either candidate as part of the 112 historical migrations.
6. Run schema/catalog/ACL/constraint checks, source-specific security assertions and synthetic two-account scenarios. Verify that the final legacy feed is hardened and that no legacy push-only trigger remains. Confirm the exact migration ledger contains the 112 replayed identities and no fabricated posts-foundation row.
7. Destroy the stack on both success and failure, then create a second fresh stack and repeat the full sequence. Capture exit codes, migration counts, assertion counts and teardown confirmation. A one-time success is not sufficient for reproducibility.

### Safety and status

- This is a proposed non-production bootstrap design, not an executed replay and not proof that all 112 migrations are currently replayable.
- The original `posts_foundation` source remains held and must not be run as an ordinary timestamped migration or represented as a production-applied ledger entry. Any local bootstrap derivative must be reviewed against it and must be limited to disposable databases.
- The existing friend/group and legacy-feed fixtures are narrow synthetic harnesses; they do not substitute for the full-history replay described above.
- No production DB operation, migration repair, remote push, APK build or release is authorized by this design.

### Implementation gate

Before creating the bootstrap SQL or runner, complete a dependency inventory of all foundation objects consumed by the 112 migrations, verify the Auth prerequisite contract on the native stack, and add static guards proving that the bootstrap is local-only, is executed before the first dependent migration, and never writes to the migration ledger. Then obtain a working disposable PostgreSQL runner and validate each stage in order.

## Posts foundation dependency inventory (21 December 2026)

The source-level inventory is recorded in [POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md](POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md). It enumerates the base posts tables and five RPCs, the first mapped consumer's social-graph/profile/Auth dependencies, later schema overlays, and the local-only bootstrap safety boundary. Auth and Storage runtime prerequisites remain unverified until inspected on an actual disposable native stack. This document does not establish migration replayability.

## 21 December 2026 — Pre-history baseline scope refinement

The posts-specific inventory found that the foundation and first comments-reader consumer also require `profiles`, `friendships`, and `user_follows`. A code-search pass did not surface an authoritative mapped migration defining those base tables; this is not yet a complete proof of absence. Treat their origin as an additional baseline question. The local pre-history prerequisite may need to represent a minimal synthetic social/profile baseline as well as posts tables/RPCs, but must not claim to reproduce production history. Before implementation, scan the full 112-file mapped set and earlier schema history for the actual DDL and exact required columns. The native-stack Auth/roles/Storage/extensions contract remains unverified. See `POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.

## 21 December 2026 — Full-replay baseline provenance blocker

Repository-structure review confirms `supabase/` currently contains only `functions/`, `migrations/`, and `tests/`; no tracked `seed.sql`, `config.toml`, or schema-baseline directory was found. `docs/BACKEND_MIGRATION_PLAN.md` independently records that the original base DDL is absent from the tracked repository. The minimal profiles/friendships/follows definitions in `ci/postgres/legacy_feed_privacy_fixture.sql` are test-only synthetic objects and cannot stand in for the complete platform baseline or a full 112-migration replay.

**Gate:** do not implement or claim a full-replay bootstrap until an authoritative schema-only baseline is recovered or a clearly scoped synthetic baseline is explicitly accepted as limited validation (not production-history replay). Keep the existing focused suites isolated. No production catalog/data access or changes are part of this task. See `POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.

## 21 December 2026 — Baseline artifact cross-check

The existing friend/group and legacy-feed SQL fixtures are intentionally narrow and are not production schema snapshots. The Appwrite profile JSON is also non-authoritative: its own source note says it was derived from Android models, the minimal push fixture, and repository audit notes; it models only the initial three-table profile slice. The database-access review is a catalog/security summary, not complete base DDL. None can be used as a faithful pre-history baseline. Do not derive full replay bootstrap SQL from these artifacts. An approved schema-only export or a clearly scoped synthetic baseline is still required; production export/access was not initiated.

## 21 December 2026 — Repository backup/snapshot availability check

A read-only GitHub repository inventory was performed against `main`:

- Recursive Git tree contained 481 entries and was not truncated.
- No tracked backup, database dump, schema snapshot, seed, or baseline SQL artifact was found. The only schema-named JSON files are the Appwrite target-provider profile/storage design snapshots; neither is a PostgreSQL source export.
- GitHub Actions artifact listing returned zero artifacts.
- GitHub Releases listing returned an empty collection.
- Repository-wide source search found no `pg_dump` implementation or checked-in database backup workflow.

This establishes only that no recoverable baseline is currently discoverable in the repository's tracked tree, current Actions artifacts, or Releases. It does **not** prove that no backup exists in an external backup provider, local secure archive, or Supabase-managed backup facility. No external storage was enumerated, no database export was requested, and no production database was accessed.

**Next gate:** obtain an already-existing schema-only artifact from an approved non-production/backup source through its owner, or explicitly scope synthetic validation. Do not create a fresh production export as an autonomous step.

# Source: docs/LEGACY_FEED_RPC_ACCEPTANCE.md

# Legacy-feed RPC isolated acceptance plan

**Status:** forward-only privacy candidates passed synthetic PostgreSQL 17 acceptance; production deployment remains gated  
**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Branch:** `main`  
**Reviewed:** 26 December 2026

The tracked-only `20261201120000_posts_foundation.sql` defines
`public.nexo_posts_get_feed(integer,integer)` as an authenticated-executable
SECURITY DEFINER function. Its legacy visibility filter checks the post's
own audience and friendship/follower relationships, but does not delegate to
the later shared `nexo_posts_can_view_post(uuid)` helper and does not check
blocks or profile-lock state.

This is a source-confirmed gap, not a claim that every deployed copy has this
exact definition. The foundation migration is absent from the authoritative
migration ledger and its deployment provenance remains unresolved.

## Migration-order gate

- Do not replay, renumber, mark deployed, or fabricate a ledger entry for the
  posts foundation migration.
- First reconcile the authoritative base schema and migration history.
- After a clean disposable replay, author a forward-only migration preserving
  the legacy RPC signature, return columns, owner, volatility, empty
  search_path and intended grants.
- The candidate filter should delegate to the final shared visibility helper
  so profile locks, reciprocal blocks, audience rules and shared-source
  visibility are consistently enforced.
- Do not revoke or remove the RPC solely because the current Android source
  has no call site; older installed clients may still use it.

## Required disposable acceptance

Use two synthetic Auth identities and synthetic posts/relationships only.

1. Ordinary public post with no block or lock: visible to the permitted viewer.
2. Public post whose author has locked their profile: absent for an unrelated viewer.
3. Public post where author blocks viewer: absent.
4. Public post where viewer blocks author: absent.
5. Friends-only post: visible only to the correctly related account.
6. Followers-only post: visible only in the intended follower direction.
7. Shared/reposted post: hidden when the source post is not visible.
8. Author's own post remains visible.
9. Inactive/deleted post remains absent.
10. Existing function signature, return shape, owner, SECURITY DEFINER,
    empty search_path and ACL remain as approved.
11. Legacy RPC and current cursor RPC produce compatible visibility decisions
    for the same synthetic matrix.
12. Successful and failed test paths remove only the disposable synthetic
    records and leave the isolated database in a known state.

## Current evidence boundary

### Verified isolated PostgreSQL 17 run — 30 December 2026

GitHub Actions workflow [News Feed PostgreSQL validation #5](https://github.com/djashiq94/NEXO-Android/actions/runs/52670331534) completed successfully on commit `cb5d3221b5d971f7baf2dc45bd882e31edbffccf`.

The job created an ephemeral PostgreSQL 17 service and an allowlisted loopback database, installed the synthetic Supabase-shaped fixture, installed source-derived shared visibility/profile-lock helpers, applied the forward-only legacy-feed and post-interaction candidates, and ran the acceptance assertions.

Passed cases include:
- Legacy RPC catalog contract: STABLE, SECURITY DEFINER, empty search path, two default arguments, original eleven output columns and types.
- Active-viewer requirement and authenticated-only EXECUTE; anonymous and inactive viewers are denied.
- Profile lock, both block directions, friends/followers/only-me audiences, recursive repost-source visibility, inactive authors and deleted posts.
- Profile discovery redaction, profile-photo visibility, aggregates and owner visibility.
- Comment creation and reaction create/replace/remove contracts.
- Comment/reaction denial for profile-locked authors, reciprocal blocks, hidden shared sources and inactive viewers.

The disposable database was a synthetic schema, not a full authoritative Supabase migration replay. This run does not establish that the candidate migrations are compatible with every live object/owner/ACL or that the original Dec 3–5 migration lineage is resolved.

### Cursor RPC synthetic runtime extension — 30 December 2026

The same disposable PostgreSQL workflow now installs the mapped final cursor-RPC definition from the ranking-snapshot source into the synthetic fixture (without replaying or recording the historical migration). Workflow [#6 / 52671185264](https://github.com/djashiq94/NEXO-Android/actions/runs/52671185264) passed the extended suite.

Cursor runtime cases passed:
- Latest-scope timestamp/ID keyset pages, exact page membership, no duplicate/skip, and terminal `page_has_more`.
- Recommended-scope favorite priority, keyset continuation, and stable `next_cursor_ranked_at` propagation between pages.
- Friends, Following and Favorites scope membership.
- Hidden-post feedback, member snoozes, profile locks, blocks and reposts with inaccessible sources.
- Rejection of incomplete/cross-scope cursors, invalid scopes/page sizes and inactive viewers.

These cursor cases use a separate synthetic identity set in the same disposable database from the legacy-RPC assertions. They do not yet compare both RPCs against the exact same two-account visibility matrix.

### Shared legacy/cursor visibility parity — 30 December 2026

The cursor assertions now compare the legacy offset RPC and cursor RPC over the same synthetic post matrix for two distinct viewers. Cursor-only hide/snooze preferences are first removed for this parity comparison (their negative filtering cases were already asserted separately). The test compares the ordered post-ID arrays from both RPCs for each viewer, including friend/follower relationships, a profile-locked author, a blocked author and a repost of an inaccessible source.

Workflow [#11 / 52671667004](https://github.com/djashiq94/NEXO-Android/actions/runs/52671667004), commit `b81e2485e1892cef6d3107666f47276931dfa71d`: **PASS**. The log contains `PASS: legacy/cursor visibility parity for the same two-viewer post matrix`.

### Live catalog recheck — 30 December 2026

A read-only catalog query against the live NEXO project confirmed:
- `nexo_posts_get_feed(integer,integer)`: SECURITY DEFINER, empty search path, owner `postgres`, authenticated EXECUTE; no shared visibility-helper call, active-account check or block check in the current body.
- `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)`: SECURITY DEFINER, empty search path, owner `postgres`, authenticated EXECUTE; neither current body calls the shared visibility helper or checks active viewer/block state.
- `nexo_posts_get_feed_cursor` continues to call the shared helper and check active viewer/block visibility.
- Candidate versions `20261221100000` and `20261229120000` are absent from `supabase_migrations.schema_migrations`.

No production migration or ACL change was made. The three live mutation/read paths above remain P0 privacy findings until forward-only candidates are deployed after provenance and non-production acceptance gates.

### Still open

- Run the guarded Deno two-account integration suite against a dedicated non-production Supabase project; current Android workflow logs show those integration tests as ignored when credentials are absent.
- Reconcile the exact live function owner/signatures/ACL and migration order against the candidate SQL before deployment.
- The Dec 3–5 applied-history provenance remains unresolved; do not replay those historical migrations.
- Do not apply either candidate to production until those gates are closed.

No production schema, ACL, migration ledger, data or Storage object was changed by the isolated run.

# Source: docs/LEGACY_POST_FEED_RPC_REMEDIATION.md

# Legacy post-feed RPC privacy finding

**Audit date:** 7 December 2026  
**Status:** Confirmed by live function definition and grants; regression tests added; remediation pending migration-history reconciliation.

## Finding

The connected database still exposes `public.nexo_posts_get_feed(integer, integer)` as an authenticated-executable `SECURITY DEFINER` RPC.

Live catalog contract:
- `SECURITY DEFINER`, `search_path TO ''`.
- EXECUTE granted to `authenticated` and `service_role`; denied to `anon` and `PUBLIC`.
- The `posts`, `post_reactions` and `post_comments` tables themselves have no direct SELECT/INSERT/UPDATE/DELETE grants for `authenticated`.
- The RPC returns post text, author name, username and profile-photo URL.
- Its current `WHERE` clause enforces the post's `visibility` field but does not call `nexo_posts_can_view_post`, does not exclude rows related to a block, and does not enforce profile lock. It also does not re-check recursive shared-post visibility.

Consequently, a caller with any authenticated account can invoke this old RPC directly and request public posts that the app's current profile/timeline policy would hide because the author blocked them or locked their profile. This is a server-side RPC exposure even though direct table access is denied.

## Source and call-site provenance

- Git history shows the tracked posts foundation SQL was introduced by `a5b0127273f1788e76589a774f78f5454b913650` on 1 December 2026. Its absence from the live migration ledger is therefore a ledger/provenance mismatch, not an untracked-file mystery.
- Repository code search found no current caller of `PostsRepository.loadFeed` or the legacy RPC. `LiveFeedScreen` uses `loadFeedCursor`; the legacy method remains in `PostsRepository`, and direct authenticated RPC calls plus older installed APKs remain compatibility/security concerns.
- The source-history and call-site checks do not authorize replaying the foundation migration or revoking the old RPC.

## Current app usage

- Current `LiveFeedScreen` loads Home pages through `PostsRepository.loadFeedCursor`, which calls `nexo_posts_get_feed_cursor`.
- The current cursor function calls `nexo_posts_can_view_post` and applies block checks.
- The recommended/favorites/scoped offset wrappers delegate to service-role-only base functions. Those bases call `nexo_posts_can_view_post` and apply block checks; the favorites wrapper also applies the helper directly.
- The legacy `PostsRepository.loadFeed` method remains in source, but no current app call site for it was found in repository search. No direct Android caller of `nexo_posts_get_feed` was found. The RPC nevertheless remains remotely callable by authenticated users.

## Regression coverage added

The guarded two-account Deno integration suite now checks the old RPC in two states:
1. Account A has a public post and profile lock enabled; Account B must not receive that post from the legacy feed RPC.
2. Account A has a public post and blocks Account B; Account B must not receive that post from the legacy feed RPC.

The assertions accept either a permission-denied response (if the old RPC is later retired) or a successful response that omits the protected post. They run only after the non-production project/ref, mutation opt-in and exact test-account ID safeguards pass.

**These tests are source-only and have not run.** Current GitHub Actions attempts fail before the first workflow step, and no connected Codespaces terminal is available.

## Remediation plan

Preferred compatibility-preserving fix after migration reconciliation:
- Preserve the existing function signature and return columns for older client compatibility.
- Add `and public.nexo_posts_can_view_post(p.id)` to the candidate filter. This helper enforces active author status, profile lock, bidirectional blocks, audience visibility and visibility of a shared source post.
- Preserve existing function owner, volatility, empty search_path and EXECUTE grants, then verify using the two-account test.
- Inspect actual old APK telemetry/compatibility before choosing to revoke or remove the legacy RPC; do not assume an unreferenced source method proves no installed older APK calls it.

The function's source is part of the unmatched `20261201120000_posts_foundation.sql` file, whose ledger provenance is unresolved. Do not replay or mass-repair that migration before linked Supabase CLI reconciliation and fresh local replay. A forward fix should be authored as an ordered CLI migration after that gate, verified locally and in a disposable non-production project, then deployed.

## M0 status

- [x] Confirm legacy RPC signature, security mode, and grants in the live catalog.
- [x] Compare legacy RPC behavior against the protected cursor, favorites and scoped feed implementations.
- [x] Confirm current Home uses the protected cursor feed; no direct caller of the old RPC is present in current source search.
- [x] Add profile-lock and block regression assertions to the guarded two-account integration test.
- [ ] Run the regression suite on a dedicated non-production project.
- [ ] Apply an ordered, reviewed forward migration preserving the old RPC contract and adding the shared visibility helper.
- [ ] Verify the fixed RPC against two accounts, including public posts, locked profiles, blocks, shared posts and ordinary visible posts.

No live function grant or database object was changed during this audit.

## 10 December 2026 — Refreshed production read-only verification

A current read-only catalog query reconfirmed the live legacy RPC contract:
- SECURITY DEFINER with an empty search_path;
- EXECUTE for authenticated, no EXECUTE for anon;
- the body has no call to `nexo_posts_can_view_post`, no `nexo_profile_lock_blocks_view`, and no `user_blocks` check;
- it filters by the post's own audience value but does not enforce the shared post/profile visibility helper.

A full live migration-statement pattern scan also found zero exact stored DDL definitions for the three foundation tables (`posts`, `post_reactions`, `post_comments`) and zero exact base definitions for `nexo_posts_create` and `nexo_posts_get_feed`. The tracked `posts_foundation` migration remains source-only with unknown original deployment provenance. Current live table row counts are 7 posts, 11 reactions and 6 comments; these are aggregate counts only.

Current Android Home calls the protected `nexo_posts_get_feed_cursor` through `PostsRepository.loadFeedCursor`; no current production Android caller of the legacy offset RPC was found. The legacy endpoint remains authenticated-callable, so it is still a server-side compatibility/privacy risk. The guarded Deno two-account regression assertions exist but have not run.

No direct production change was performed. Keep the forward migration behind the migration-order and non-production test gates.

# Source: docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md

# Migration-by-Migration Auth, Storage and Platform Dependency Matrix

**Status: SOURCE-LEVEL PLATFORM PREREQUISITE CLASSIFICATION COMPLETE TO THE EVIDENCE BELOW — exhaustive transitive graph and runtime compatibility remain OPEN.**

Inventory at this checkpoint: 117 tracked SQL sources comprising 112 live-ledger-mapped identities, four tracked-only candidates, and one forward-only MFA hardening source. The original direct-token table covers the 112 mapped identities plus the MFA hardening source; the four candidate sources are classified in the overlay below. Negative findings do not rule out indirect dependencies.

## Related semantic review

- [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md): selected indirect function, policy, trigger and scheduled-job dependency chains; partial source-level analysis only.

## Classification

- Auth users / uid / jwt / MFA / sessions: direct source references.
- Storage objects / buckets / helpers: direct references to Storage relations or helper functions.
- Realtime: direct Realtime publication/schema integration references.
- Vault / Cron / pg_net: direct references to platform extension schemas/functions.
- PostgREST hook: direct pgrst.db_pre_request configuration.
- A dash means the token was not found in the inspected source text; it does not rule out indirect dependency through a called function, trigger, policy, or later migration.

## Per-migration direct-source matrix

| Tracked migration file | Auth users | Auth uid | Auth JWT / MFA / sessions | Storage objects | Storage buckets / helpers | Realtime | Vault | Cron | pg_net | PostgREST hook |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 20261201160600_nexo_posts_media_attachments.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261201161343_nexo_posts_media_limit_ten.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202075035_nexo_conversation_shared_albums.sql | Yes | Yes | — | Yes | Helper | — | — | — | — | — |
| 20261202075328_nexo_album_register_existing_uploaded_object.sql | — | Yes | — | Yes | Helper | — | — | — | — | — |
| 20261202094050_nexo_messaging_upload_limit_50mb.sql | — | — | — | — | Buckets | — | — | — | — | — |
| 20261202094527_nexo_stories_foundation.sql | Yes | Yes | — | Yes | Buckets | — | Yes | Yes | Yes | — |
| 20261202104816_nexo_broadcast_channels.sql | Yes | Yes | — | — | Helper | — | — | — | — | — |
| 20261202105228_nexo_broadcast_channel_realtime_privacy.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203025712_nexo_in_app_notification_center.sql | — | Yes | — | — | — | Yes | — | — | — | — |
| 20261203030446_nexo_notification_audit_trigger.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203030816_nexo_notification_push_block_guard.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203034316_20261203060000_nexo_notification_remaining_features.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203064624_nexo_push_event_driven_dispatch.sql | — | — | — | — | — | — | Yes | — | Yes | — |
| 20261203065305_nexo_social_notification_inbox_backfill.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203075107_nexo_notification_unread_controls.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203080308_nexo_mentions_birthdays_story_notifications.sql | — | Yes | — | — | — | — | — | Yes | — | — |
| 20261203114150_nexo_social_feed_and_profile_media_20261203123000.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203170106_nexo_profile_photo_albums.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql | — | Yes | JWT + MFA | Yes | — | — | — | — | — | Yes |
| 20261204064551_nexo_mfa_realtime_enforcement.sql | — | — | — | — | — | Yes | — | — | — | — |
| 20261204065511_nexo_per_session_management_and_revocation.sql | — | Yes | JWT + MFA + sessions | — | — | — | — | — | — | — |
| 20261205120435_20261205152000_nexo_post_comment_media.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql | — | — | — | Yes | — | — | — | — | — | — |
| 20261201170824_nexo_message_expiry_cleanup_worker.sql | — | — | — | — | — | — | Yes | Yes | Yes | — |
| 20261202033109_nexo_audio_video_calls.sql | — | Yes | — | — | — | Yes | — | — | — | — |
| 20261202052806_nexo_call_lifecycle_reliability.sql | — | — | — | — | — | — | — | Yes | — | — |
| 20261202064310_nexo_call_provider_cleanup_queue.sql | — | — | — | — | — | — | Yes | Yes | Yes | — |

The table records literal source-token presence, not full SQL dependency semantics. For example, a migration that calls a helper created earlier may rely on Auth or Storage without mentioning the platform object itself.

## Additional per-migration direct-source matrix (remaining 86 files)

Codes are expanded in the column headers; `Yes` records a literal token match in that migration source only. A dash is a negative token scan, not proof of no indirect platform dependency.

| Tracked migration file | Auth users | Auth uid | Auth JWT / MFA / sessions | Storage objects | Storage buckets / helpers | Realtime | Vault | Cron | pg_net | PostgREST hook |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 20261201102602_nexo_posts_comments_read.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201104220_fix_presence_visibility_public.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201142448_nexo_disappearing_messages.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201144350_nexo_block_unblock_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201151722_nexo_message_requests_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201151751_nexo_message_request_display_details.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201152609_nexo_restrict_member_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201153619_nexo_restrict_message_request_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201153712_nexo_restrict_accepted_request_messaging.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201162051_nexo_messaging_inbox_controls.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201162654_nexo_messaging_inbox_rpc_hardening.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201164809_nexo_discreet_restrict_friend_messaging.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201165725_20261201223000_nexo_discreet_restrict_direct_conversation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201170949_nexo_message_expiry_lookup_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261201175904_nexo_messaging_inbox_summaries.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201181112_nexo_message_gif_mime_support.sql | — | Yes | — | Yes | — | — | — | — | — | — |
| 20261201181149_nexo_message_gif_storage_mime_support.sql | — | — | — | — | Yes | — | — | — | — | — |
| 20261202000333_nexo_posts_unregistered_media_cleanup.sql | — | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261202030807_nexo_posts_update_rpc.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202051440_nexo_incoming_call_push_notifications.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202054049_nexo_call_expiry_tracks_historical_join.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202055708_nexo_call_participant_leave_finalize.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202062555_nexo_call_atomic_lifecycle_transitions.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202062732_nexo_call_transition_preserve_historical_join.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202071000_nexo_posts_comment_management.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202072548_nexo_read_receipt_privacy.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202073401_nexo_chat_theme_preferences.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202075259_nexo_album_remove_item_nonnull_result.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202075544_nexo_drop_album_delete_until_storage_cleanup.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202081915_nexo_custom_friend_list_audience.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202084009_nexo_member_friend_list_view.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202085012_nexo_member_follow_list_view.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202094627_nexo_stories_retention_soft_delete.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202094941_nexo_stories_internal_visibility_helper.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202102802_nexo_contact_qr_discovery.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202183738_nexo_app_wide_diagnostic_audit.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202183938_nexo_diagnostic_audit_actor_time_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203035754_nexo_notification_trigger_priority_casts.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203043614_nexo_public_app_update_bucket.sql | — | — | — | — | Yes | — | — | — | — | — |
| 20261203055617_nexo_notification_integer_priority_compatibility.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203071626_nexo_system_announcement_priority_compatibility.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203111549_nexo_profile_timeline_and_my_counts.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203164215_nexo_post_shares.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203164635_nexo_feed_reposts.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203165034_nexo_repost_interaction_authorization.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203170656_nexo_profile_album_item_limit.sql | — | Yes | — | Yes | — | — | — | — | — | — |
| 20261203172414_nexo_profile_featured_items.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203172739_nexo_profile_featured_order_compaction.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203172856_nexo_profile_featured_order_by_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203174256_nexo_short_video_feed_and_content_reports.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203175111_nexo_content_report_audit_fk_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203180703_nexo_transparent_for_you_recommendations.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203181117_nexo_feed_preferences_favorites.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203181300_nexo_recommended_feed_rpc_grants_hardening.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203181336_nexo_recommended_feed_base_rpc_private.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203181403_nexo_feed_preferences_reset.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203181528_nexo_feed_preferences_apply_all_scopes.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203182102_nexo_posts_get_feed_favorites.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203185601_nexo_feed_preferences_filtered_pagination.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204064855_nexo_security_devices_and_alerts.sql | Yes | Yes | Yes | — | — | — | — | — | — | — |
| 20261204064945_nexo_security_event_access.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204070906_nexo_profile_lock_privacy_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204074458_nexo_profile_pinned_posts.sql | Yes | Yes | Yes | — | — | — | — | — | — | — |
| 20261204074658_nexo_profile_reels.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204074916_nexo_security_function_execute_hardening.sql | — | — | Yes | — | — | — | — | — | — | — |
| 20261205095850_nexo_profile_timeline_lock_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205100949_nexo_post_background_styles.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205101554_nexo_nested_post_comment_replies.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205101657_nexo_comment_reply_visibility_guard.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205115834_20261205150000_nexo_post_comment_reactions.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261205120116_20261205151000_nexo_comment_reaction_lifecycle_hardening.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205121209_20261205154000_nexo_comment_cursor_and_reporting.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205121237_20261205155000_nexo_comment_report_withdrawal.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205122248_20261205160000_nexo_story_post_shares.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205122651_20261205161000_nexo_story_visibility_grants.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205123009_20261205170000_nexo_feed_cursor_pagination.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205123349_20261205172000_nexo_feed_cursor_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205124926_20261205180000_nexo_story_reactions_replies.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205125339_20261205182000_nexo_story_owner_viewer_list.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261206034241_nexo_messaging_idempotent_text_send.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261206035038_nexo_messaging_idempotent_text_send_contract_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261226100000_nexo_mfa_internal_function_hardening.sql | — | — | Yes | Yes | — | — | — | — | — | Yes |

## Platform dependency contract and validation boundary

| Platform surface | Minimum genuine dependency | Focused PostgreSQL fixtures can validate | Requires Supabase-compatible disposable platform |
|---|---|---|---|
| Auth identity | Real auth.users, signed JWT verification, auth.uid(), role claims | Claim-shim logic and isolated authorization predicates only | Signup/sign-in, signed JWT, role mapping, token expiry/revocation, session identity |
| MFA / AAL | Auth factor/session records, auth.jwt(), actual AAL claims, PostgREST pre-request hook | SQL policy/helper logic and ACLs | Factor enrol/verify, AAL1 rejection, AAL2 acceptance, hook invocation over Data API |
| Storage | Real Storage service, storage.objects, storage.buckets, path helpers, ownership metadata | Synthetic metadata/policy logic only | Bucket operations, signed upload/download, ownership, RLS enforcement, delete/orphan cleanup |
| Realtime | Publication membership plus Realtime service authorization/delivery | SQL publication membership or trigger-side row logic where included | Authenticated channel join, private-channel authorization, actual event delivery |
| Vault | Real Vault schema and secret access semantics | Inert secret stubs / absence-of-secret safety checks | Secret retrieval by worker with disposable-only synthetic values |
| Cron | pg_cron catalog and scheduler execution context | Job DDL/catalog and inert schedule assertions | Actual scheduled execution, idempotency and cleanup |
| pg_net / HTTP | pg_net queue/response semantics and network boundary | Local capture or inert queue logic | Controlled HTTP delivery to local capture endpoint; never external production endpoints |
| PostgREST hook | PostgREST configuration, authenticator role config and actual API request | Direct function call and role ACL checks | Request-path invocation, JWT role context, response behavior and logs |

## Disposable-project evidence

- Separate project NEXO-Isolated-DB-Validation is PostgreSQL 17.12 and was reported ACTIVE_HEALTHY at latest check.
- Catalog preflight confirmed Auth roles and core Auth relations/functions, Storage relations/helpers, Realtime schema/publication, Vault relation/extension, and authenticator role.
- pg_cron 1.6.4 and pg_net 0.20.4 were installed in the disposable project only.
- MFA helper hardening was applied and catalog/ACL/policy checks passed.
- Data API probe to /rest/v1/profiles?select=id&limit=0 returned HTTP 402 with exceed_storage_size_quota. A usable PostgREST response and request-hook execution were not obtained.
- PostgREST logs in the inspected window show service startup/config/schema-cache reloads, including a schema cache with zero relations and three RPCs; they do not show a successful probe request. This is not evidence that the quota restriction cleared.
- No synthetic Auth identity/factor, signed JWT, Storage object, Realtime client, Vault secret, cron job, or external HTTP delivery was created/tested.

## Gates and remaining work

1. Source coverage: The direct token scan now covers all 112 live-ledger-mapped migration sources plus the forward-only MFA hardening migration. Next, review indirect dependencies through called functions/triggers/policies. This remains a lexical inventory, not a semantic dependency graph.
2. Auth/PostgREST runtime: owner/platform must resolve the disposable project's Data API quota restriction without changing production. Then prove hook invocation by an actual request and test synthetic AAL1/AAL2 identities through Auth.
3. Storage runtime: use only synthetic disposable buckets/objects and Storage API requests.
4. Realtime runtime: verify migration-specific publication membership and real authenticated event delivery.
5. Cron/Vault/pg_net: use inert commands and disposable-only synthetic values; prove scheduler and local-capture delivery without external destinations.
6. PostgreSQL acceptance suites: restore a usable free runner/runtime and execute friend/group and legacy-feed suites, including teardown on success and failure.
7. Full replay: remains blocked by missing authoritative pre-history schema provenance and held posts-foundation candidate. Do not fabricate baseline DDL or migration-ledger rows.

No production database, live data, production secrets, APK build, or release was used. Keep Isolated Database Validation and Migration Readiness OPEN.

## Effective platform prerequisite overlay — 26 December 2026

This overlay resolves the direct-token inventory into migration-level prerequisites where the source call graph has been traced. It distinguishes direct source references, inherited dependencies through functions/policies/triggers, and service behavior that SQL fixtures cannot prove. The direct-source tables above cover the 112 ledger-mapped files plus the forward-only MFA hardening source (113 direct-source rows); this section adds the four tracked-only candidates and the transitive platform edges established by the semantic review.

### Source inventory reconciliation

| Source class | Count | Replay disposition |
|---|---:|---|
| Live-ledger-mapped migration identities | 112 | Historical order only, after baseline provenance is recovered |
| Tracked-only candidates held outside the ledger | 4 | Do not replay as historical migrations or insert ledger rows |
| Forward-only MFA internal-function hardening | 1 | Source candidate; requires ordered disposable replay and API/policy acceptance |
| **Tracked SQL source total** | **117** | Inventory count, not proof that the set is a clean bootstrap |

The four tracked-only candidates are 20261201120000_posts_foundation.sql, 20261207090000_nexo_friend_request_group_invitation_push.sql, 20261221100000_nexo_legacy_feed_privacy_hardening.sql, and 20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql. The MFA hardening file is 20261226100000_nexo_mfa_internal_function_hardening.sql. The three historical candidates remain held for provenance/replay reasons; the follow-list and MFA files are forward-only candidates and are not evidence of production deployment.

### Additional per-source platform classification

| Migration source | Direct platform dependency | Inherited prerequisite / behavior | Focused PostgreSQL can establish | Genuine platform runtime still required |
|---|---|---|---|---|
| 20261201120000_posts_foundation.sql (tracked-only) | auth.users FK; auth.uid() in five RPCs | profiles, friendships, user_follows are pre-history social relations; role grants require Supabase role semantics | Table/function DDL, constraints, RPC logic against explicitly synthetic social/Auth contracts | Auth-managed FK/cascade semantics and signed-JWT identity through PostgREST |
| 20261207090000_nexo_friend_request_group_invitation_push.sql (tracked-only) | No direct platform token in this replacement source | Replaced triggers call the central notification writer and nexo_push_enqueue_to_active_devices(); that helper reads Vault and queues net.http_post through pg_net | Trigger binding, inbox writer acceptance, queue persistence, suppression, deduplication, inert Vault/HTTP boundary | Actual Vault secret retrieval, pg_net request lifecycle and isolated worker delivery; never external production endpoints |
| 20261221100000_nexo_legacy_feed_privacy_hardening.sql (tracked-only) | auth.uid() | Calls nexo_posts_can_view_post(); inherits profile status/privacy, profile-lock, reciprocal blocks, friendship/follower audience and recursive-share graph | Return contract, pagination, helper logic, synthetic two-account visibility and redaction | Signed Auth identity and RLS/PostgREST request behavior |
| 20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql (tracked-only) | No direct Auth/Storage token in the patch | Rewrites an RPC whose existing body uses auth.uid() and calls nexo_profile_lock_blocks_view(); inherits profile/friendship/follow/custom-audience/block state | Function replacement anchor, idempotency, signature/ACL preservation and synthetic lock/audience assertions | Authenticated PostgREST caller identity and real role/RLS request context |
| 20261226100000_nexo_mfa_internal_function_hardening.sql (forward-only) | Auth JWT/MFA/session objects; Storage policy; PostgREST hook configuration | Moves final helper/hook definitions to private, repoints policies and depends on the final per-session hook body | Catalog/schema/ACL/policy references and direct helper assertions | Actual Auth factor/session lifecycle, signed claims, authenticator request hook, Storage policy request |

### Migration families with transitive platform requirements

| Migration(s) | Effective platform prerequisite | SQL-only evidence boundary | Required platform acceptance |
|---|---|---|---|
| 20261202094527_nexo_stories_foundation.sql | Auth identity + profiles/blocks/friendships/follows + Storage objects/buckets/path helper + Vault + Cron + pg_net | Story/feed/path helper logic and synthetic social/object metadata | Auth user identity; Storage upload/read/delete ownership; scheduled expiry; Vault secret read and local-only worker HTTP capture |
| 20261202094627_nexo_stories_retention_soft_delete.sql, 20261202094941_nexo_stories_internal_visibility_helper.sql, 20261205122248_20261205160000_nexo_story_post_shares.sql, 20261205122651_20261205161000_nexo_story_visibility_grants.sql, 20261205124926_20261205180000_nexo_story_reactions_replies.sql, 20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql, 20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql, 20261205125339_20261205182000_nexo_story_owner_viewer_list.sql | Inherit story Auth/social audience and, where media paths are involved, Storage policy execution; later grants replace earlier helper ACLs | Function, grant, helper and policy catalog checks; synthetic audience cases | Two-account Auth/PostgREST and Storage API access matrix; confirm final ACL after all replacements |
| 20261201160600_nexo_posts_media_attachments.sql, 20261201161343_nexo_posts_media_limit_ten.sql, 20261202000333_nexo_posts_unregistered_media_cleanup.sql | Auth identity; Storage objects/buckets/path helper and owner metadata | Attachment metadata, limits, helper logic and cleanup predicates using synthetic objects | Storage API upload, ownership, registered/unregistered deletion and cleanup behavior |
| 20261202075035_nexo_conversation_shared_albums.sql, 20261202075328_nexo_album_register_existing_uploaded_object.sql, 20261202094050_nexo_messaging_upload_limit_50mb.sql, 20261203170106_nexo_profile_photo_albums.sql, 20261203170656_nexo_profile_album_item_limit.sql, 20261201181112_nexo_message_gif_mime_support.sql, 20261201181149_nexo_message_gif_storage_mime_support.sql, 20261203043614_nexo_public_app_update_bucket.sql | Auth-bound ownership plus Storage bucket/object metadata and policy/helper semantics | Bucket DDL/configuration, path checks, size/MIME constraints and policy predicates | Real Storage bucket/object API, upload/download, signed URL and owner/delete behavior |
| 20261205120435_20261205152000_nexo_post_comment_media.sql, 20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql | Auth identity + Storage object/path ownership; comment media policy helpers | Policy expressions and helper logic with synthetic owner/path/object rows | Storage INSERT/SELECT/DELETE policy enforcement and orphan cleanup using synthetic Storage objects |
| 20261203025712_nexo_in_app_notification_center.sql, 20261202105228_nexo_broadcast_channel_realtime_privacy.sql, 20261202033109_nexo_audio_video_calls.sql, 20261204064551_nexo_mfa_realtime_enforcement.sql | Realtime publication/schema membership and Auth-aware row/channel authorization | Publication membership, SQL policies and row transitions | Authenticated Realtime channel join, authorization denial, and actual event delivery/filtering |
| 20261203030446_nexo_notification_audit_trigger.sql, 20261202183738_nexo_app_wide_diagnostic_audit.sql, 20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql | Auth actor attribution via auth.uid(); trigger install timing | Trigger presence, synthetic actor/transaction metadata, changed-column-only payload | Verify request actor vs background/service writes through real request roles; inspect persisted audit metadata |
| 20261203030816_nexo_notification_push_block_guard.sql, 20261203034316_20261203060000_nexo_notification_remaining_features.sql, 20261203035754_nexo_notification_trigger_priority_casts.sql, 20261203055617_nexo_notification_integer_priority_compatibility.sql, 20261203071626_nexo_system_announcement_priority_compatibility.sql, 20261203080308_nexo_mentions_birthdays_story_notifications.sql, 20261203065305_nexo_social_notification_inbox_backfill.sql, 20261203075107_nexo_notification_unread_controls.sql, 20261207090000_nexo_friend_request_group_invitation_push.sql | Inherited Auth identity/social graph/preferences and central notification writer; push paths inherit Vault/pg_net from enqueue helper; birthday path inherits Cron | Trigger/writer logic, preference/block suppression, grouping, durable queue and inert network capture | Real Auth actor context; scheduled birthday execution; Vault/pg_net worker path and controlled local delivery |
| 20261203064624_nexo_push_event_driven_dispatch.sql, 20261201170824_nexo_message_expiry_cleanup_worker.sql, 20261202064310_nexo_call_provider_cleanup_queue.sql | Vault secret reads + pg_net HTTP queue; Cron for scheduled workers; queue/trigger portions remain PostgreSQL | Queue persistence, idempotent state transitions, job registration and local HTTP capture | Scheduler execution context, Vault secret resolution and pg_net completion/error lifecycle against local capture only |
| 20261202052806_nexo_call_lifecycle_reliability.sql | pg_cron scheduler invoking expiry routine | Job catalog and expiry routine/idempotency logic | Actual scheduled execution with synthetic stale calls and repeat-run assertions |
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql, 20261204065511_nexo_per_session_management_and_revocation.sql, 20261204064855_nexo_security_devices_and_alerts.sql, 20261204074916_nexo_security_function_execute_hardening.sql, 20261226100000_nexo_mfa_internal_function_hardening.sql | Auth JWT claims, MFA factor records, Auth sessions, Storage policy, PostgREST authenticator hook; later migration replaces helper/hook bodies and schema | Catalog/ACL, helper logic with synthetic claims and session rows | Auth factor enrollment/verification, signed AAL1/AAL2 claims, session revocation invalidation, actual PostgREST hook invocation and Storage request policy |
| 20261202104816_nexo_broadcast_channels.sql | Auth identity and conversation membership; its row policy calls a SECURITY DEFINER membership helper | Function/policy logic, owner/search_path/ACL and synthetic membership | Authenticated PostgREST query plus proof that helper is not directly exposed as an RPC; Realtime delivery is separately gated |
| 20261202051440_nexo_incoming_call_push_notifications.sql | Auth identity and notification/push helper chain | Trigger/writer and queue state using synthetic actors | Real request identity and, if delivery is exercised, Vault/pg_net worker boundary |

The remaining migrations whose direct-source matrix contains only PostgreSQL DDL, indexes, constraints, or calls to already-covered Auth-aware RPCs do not require a separate external service merely to parse/apply their SQL. Their transitive caller requirements are inherited from the rows above. A dash in the lexical matrix still must not be interpreted as proof of platform independence where the final function/policy/trigger call graph has not been checked.

### Execution-environment mapping

| Validation layer | Smallest suitable disposable environment | What it proves | Current status |
|---|---|---|---|
| PostgreSQL DDL, functions, triggers, constraints, ACL/catalog | PostgreSQL 17 disposable database with synthetic, namespace-isolated fixtures | SQL engine behavior and the explicitly modeled schema contract | Focused PostgreSQL 17.12 runs passed for friend/group push (12 groups), legacy-feed privacy (8 groups), and follow-list profile-lock candidate; not a complete replay |
| Auth + PostgREST + MFA | Full Supabase-compatible disposable stack with Auth and Data API enabled, separate synthetic users/factors/JWT sessions | Real signed JWT, role mapping, request hook, session revocation and RLS behavior | Blocked: isolated Data API returned HTTP 402 exceed_storage_size_quota; no quota/billing change authorized |
| Storage | Same disposable Supabase stack with Storage API enabled and synthetic buckets/objects | Platform ownership metadata, API operations and policy evaluation | Catalog preflight only; no Storage API request/objects tested |
| Realtime | Same stack plus two synthetic authenticated clients | Channel authorization and actual event delivery | Publication/schema preflight only; no clients or event delivery tested |
| Cron + Vault + pg_net | PostgreSQL 17.12 stack with pg_cron/pg_net and Vault-compatible secrets, plus local capture endpoint | Scheduler, secret access, durable HTTP queue and delivery lifecycle | Extension/catalog preflight and inert SQL evidence only; no scheduled job, secret or HTTP dispatch run |
| Full ordered replay | Disposable PostgreSQL + Supabase platform services plus authoritative baseline and exact ledger snapshot | Reproducible application of all applicable migrations in recorded order | Blocked by missing authoritative pre-history schema and unresolved posts-foundation provenance |

### Matrix completion criteria and evidence limits

- Direct-source classification now covers the 112 mapped migrations, four tracked-only candidates and one forward-only MFA hardening source (117 SQL files total).
- Indirect dependency edges above are source-confirmed where the semantic review identifies the called function, policy, trigger or job. They are not runtime proof; untraced edges remain explicitly unresolved.
- The PostgreSQL-only column does not mean safe to replay without the missing social base schema, migration ordering and final function replacement analysis.
- The isolated Supabase project has PostgreSQL 17.12, and catalog preflight previously confirmed Auth/Storage/Realtime/Vault objects, pg_cron 1.6.4 and pg_net 0.20.4. That preflight does not demonstrate usable API or worker behavior.
- The Data API HTTP 402 quota restriction, GitHub Actions runner allocation failure, and missing authoritative baseline remain separate blockers. Do not change billing/quota, relax loopback protections, fabricate baseline DDL, or write production migration-ledger rows.
- **Disposition:** migration-level platform prerequisites are classified to the source evidence currently available; end-to-end platform compatibility and complete ordered replay remain OPEN.

# Source: docs/MIGRATION_AUTH_STORAGE_PLATFORM_MATRIX.md

**Prepared:** 26 December 2026  
**Branch:** `main`  
**Scope:** all 115 tracked SQL migration files in the current repository tree. The live-ledger reconciliation remains 112 mapped identities plus three held tracked-only candidates.  
**Evidence level:** complete tracked-source inventory and focused source inspection, supplemented by a read-only catalog preflight on the disposable Supabase project documented below. This matrix is not a SQL parse, migration replay, end-to-end platform test, or deployment assertion.

## How to read this matrix

- `Auth identity` means the migration calls `auth.uid()`; a valid test must set request claims and verify behavior, not merely create the function.
- `Auth user relation` means the migration references `auth.users` (usually as a foreign-key target); this needs an Auth-compatible relation and referential behavior.
- `Auth JWT/MFA/session catalog` means the migration reads JWT claims and/or Auth-owned MFA/session relations.
- `Storage platform` means it uses Storage schema objects, helpers, bucket metadata, or object metadata. The sub-tags identify the specific references found.
- `Realtime`, `Vault`, `net.http_post`, `service_role`, and `PostgREST` identify additional platform dependencies. Vault/HTTP fixtures in the friend/group test are deliberately inert offline shims, not real service integrations.
- A row with no marker means only that the targeted search terms did not surface a direct dependency. It does **not** prove that the migration is standalone: it may depend on earlier NEXO tables, roles, extensions, triggers, RLS state, PostgREST, or platform behavior indirectly.

## Complete tracked migration matrix

| Migration file (canonical filename) | Direct Auth / Storage / platform dependencies found |
|---|---|
| `20261201102602_nexo_posts_comments_read.sql` | Auth identity (`auth.uid()`) |
| `20261201104220_fix_presence_visibility_public.sql` | Auth identity (`auth.uid()`) |
| `20261201120000_posts_foundation.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261201142448_nexo_disappearing_messages.sql` | Auth identity (`auth.uid()`) |
| `20261201144350_nexo_block_unblock_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201151722_nexo_message_requests_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201151751_nexo_message_request_display_details.sql` | Auth identity (`auth.uid()`) |
| `20261201152609_nexo_restrict_member_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201153619_nexo_restrict_message_request_enforcement.sql` | Auth identity (`auth.uid()`) |
| `20261201153712_nexo_restrict_accepted_request_messaging.sql` | Auth identity (`auth.uid()`) |
| `20261201160600_nexo_posts_media_attachments.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261201161343_nexo_posts_media_limit_ten.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261201162051_nexo_messaging_inbox_controls.sql` | Auth identity (`auth.uid()`) |
| `20261201162654_nexo_messaging_inbox_rpc_hardening.sql` | Auth identity (`auth.uid()`) |
| `20261201164809_nexo_discreet_restrict_friend_messaging.sql` | Auth identity (`auth.uid()`) |
| `20261201165725_20261201223000_nexo_discreet_restrict_direct_conversation.sql` | Auth identity (`auth.uid()`) |
| `20261201170824_nexo_message_expiry_cleanup_worker.sql` | Auth identity (`auth.uid()`); Vault; `net.http_post`; `service_role` |
| `20261201170949_nexo_message_expiry_lookup_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261201175904_nexo_messaging_inbox_summaries.sql` | Auth identity (`auth.uid()`) |
| `20261201181112_nexo_message_gif_mime_support.sql` | Storage platform; `storage.objects` |
| `20261201181149_nexo_message_gif_storage_mime_support.sql` | Storage platform; `storage.buckets` |
| `20261202000333_nexo_posts_unregistered_media_cleanup.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202030807_nexo_posts_update_rpc.sql` | Auth identity (`auth.uid()`) |
| `20261202033109_nexo_audio_video_calls.sql` | Auth identity (`auth.uid()`); Realtime publication/authorization |
| `20261202051440_nexo_incoming_call_push_notifications.sql` | Auth identity (`auth.uid()`) |
| `20261202052806_nexo_call_lifecycle_reliability.sql` | `service_role` |
| `20261202054049_nexo_call_expiry_tracks_historical_join.sql` | `service_role` |
| `20261202055708_nexo_call_participant_leave_finalize.sql` | `service_role` |
| `20261202062555_nexo_call_atomic_lifecycle_transitions.sql` | `service_role` |
| `20261202062732_nexo_call_transition_preserve_historical_join.sql` | `service_role` |
| `20261202064310_nexo_call_provider_cleanup_queue.sql` | Realtime publication/authorization; Vault; `net.http_post`; `service_role` |
| `20261202071000_nexo_posts_comment_management.sql` | Auth identity (`auth.uid()`) |
| `20261202072548_nexo_read_receipt_privacy.sql` | Auth identity (`auth.uid()`) |
| `20261202073401_nexo_chat_theme_preferences.sql` | Auth identity (`auth.uid()`) |
| `20261202075035_nexo_conversation_shared_albums.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202075259_nexo_album_remove_item_nonnull_result.sql` | Auth identity (`auth.uid()`) |
| `20261202075328_nexo_album_register_existing_uploaded_object.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202075544_nexo_drop_album_delete_until_storage_cleanup.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202081915_nexo_custom_friend_list_audience.sql` | Auth identity (`auth.uid()`) |
| `20261202084009_nexo_member_friend_list_view.sql` | Auth identity (`auth.uid()`) |
| `20261202085012_nexo_member_follow_list_view.sql` | Auth identity (`auth.uid()`) |
| `20261202094050_nexo_messaging_upload_limit_50mb.sql` | Storage platform; `storage.buckets` |
| `20261202094527_nexo_stories_foundation.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; Vault; `net.http_post`; `service_role` |
| `20261202094627_nexo_stories_retention_soft_delete.sql` | Auth identity (`auth.uid()`) |
| `20261202094941_nexo_stories_internal_visibility_helper.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202102802_nexo_contact_qr_discovery.sql` | Auth identity (`auth.uid()`) |
| `20261202104816_nexo_broadcast_channels.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.foldername()` |
| `20261202105228_nexo_broadcast_channel_realtime_privacy.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202183738_nexo_app_wide_diagnostic_audit.sql` | Auth identity (`auth.uid()`) |
| `20261202183938_nexo_diagnostic_audit_actor_time_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203025712_nexo_in_app_notification_center.sql` | Auth identity (`auth.uid()`); Realtime publication/authorization |
| `20261203030446_nexo_notification_audit_trigger.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203030816_nexo_notification_push_block_guard.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203034316_20261203060000_nexo_notification_remaining_features.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203035754_nexo_notification_trigger_priority_casts.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203043614_nexo_public_app_update_bucket.sql` | Storage platform; `storage.buckets` |
| `20261203055617_nexo_notification_integer_priority_compatibility.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203064624_nexo_push_event_driven_dispatch.sql` | Vault; `net.http_post`; `service_role` |
| `20261203065305_nexo_social_notification_inbox_backfill.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203071626_nexo_system_announcement_priority_compatibility.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203075107_nexo_notification_unread_controls.sql` | Auth identity (`auth.uid()`) |
| `20261203080308_nexo_mentions_birthdays_story_notifications.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261203111549_nexo_profile_timeline_and_my_counts.sql` | Auth identity (`auth.uid()`) |
| `20261203114150_nexo_social_feed_and_profile_media_20261203123000.sql` | Auth identity (`auth.uid()`) |
| `20261203164215_nexo_post_shares.sql` | Auth identity (`auth.uid()`) |
| `20261203164635_nexo_feed_reposts.sql` | Auth identity (`auth.uid()`) |
| `20261203165034_nexo_repost_interaction_authorization.sql` | Auth identity (`auth.uid()`) |
| `20261203170106_nexo_profile_photo_albums.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261203170656_nexo_profile_album_item_limit.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects` |
| `20261203172414_nexo_profile_featured_items.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203172739_nexo_profile_featured_order_compaction.sql` | Auth identity (`auth.uid()`) |
| `20261203172856_nexo_profile_featured_order_by_fix.sql` | Auth identity (`auth.uid()`) |
| `20261203174256_nexo_short_video_feed_and_content_reports.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203175111_nexo_content_report_audit_fk_fix.sql` | Auth identity (`auth.uid()`) |
| `20261203180703_nexo_transparent_for_you_recommendations.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181117_nexo_feed_preferences_favorites.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203181300_nexo_recommended_feed_rpc_grants_hardening.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181336_nexo_recommended_feed_base_rpc_private.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181403_nexo_feed_preferences_reset.sql` | Auth identity (`auth.uid()`) |
| `20261203181528_nexo_feed_preferences_apply_all_scopes.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203182102_nexo_posts_get_feed_favorites.sql` | Auth identity (`auth.uid()`) |
| `20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203185601_nexo_feed_preferences_filtered_pagination.sql` | Auth identity (`auth.uid()`) |
| `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` | Auth identity (`auth.uid()`); Auth JWT/MFA/session catalog; Storage platform; `storage.objects`; `service_role`; PostgREST `authenticator` / `pgrst.db_pre_request` |
| `20261204064551_nexo_mfa_realtime_enforcement.sql` | Realtime publication/authorization |
| `20261204064855_nexo_security_devices_and_alerts.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261204064945_nexo_security_event_access.sql` | Auth identity (`auth.uid()`) |
| `20261204065511_nexo_per_session_management_and_revocation.sql` | Auth identity (`auth.uid()`); Auth JWT/MFA/session catalog |
| `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | Auth identity (`auth.uid()`); `service_role`; Storage platform (generic schema reference) |
| `20261204074458_nexo_profile_pinned_posts.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261204074658_nexo_profile_reels.sql` | Auth identity (`auth.uid()`) |
| `20261204074916_nexo_security_function_execute_hardening.sql` | `service_role` |
| `20261205095850_nexo_profile_timeline_lock_enforcement.sql` | Auth identity (`auth.uid()`) |
| `20261205100949_nexo_post_background_styles.sql` | Auth identity (`auth.uid()`) |
| `20261205101554_nexo_nested_post_comment_replies.sql` | Auth identity (`auth.uid()`) |
| `20261205101657_nexo_comment_reply_visibility_guard.sql` | Auth identity (`auth.uid()`) |
| `20261205115834_20261205150000_nexo_post_comment_reactions.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261205120116_20261205151000_nexo_comment_reaction_lifecycle_hardening.sql` | Auth identity (`auth.uid()`) |
| `20261205120435_20261205152000_nexo_post_comment_media.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql` | Storage platform; `storage.objects`; `service_role` |
| `20261205121209_20261205154000_nexo_comment_cursor_and_reporting.sql` | Auth identity (`auth.uid()`) |
| `20261205121237_20261205155000_nexo_comment_report_withdrawal.sql` | Auth identity (`auth.uid()`) |
| `20261205122248_20261205160000_nexo_story_post_shares.sql` | Auth identity (`auth.uid()`) |
| `20261205122651_20261205161000_nexo_story_visibility_grants.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205123009_20261205170000_nexo_feed_cursor_pagination.sql` | Auth identity (`auth.uid()`) |
| `20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql` | Auth identity (`auth.uid()`) |
| `20261205123349_20261205172000_nexo_feed_cursor_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205124926_20261205180000_nexo_story_reactions_replies.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql` | Auth identity (`auth.uid()`) |
| `20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205125339_20261205182000_nexo_story_owner_viewer_list.sql` | Auth identity (`auth.uid()`) |
| `20261206034241_nexo_messaging_idempotent_text_send.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261206035038_nexo_messaging_idempotent_text_send_contract_fix.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261207090000_nexo_friend_request_group_invitation_push.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261221100000_nexo_legacy_feed_privacy_hardening.sql` | Auth identity (`auth.uid()`) |

## Cross-cutting platform contract

### Auth

1. `auth.uid()` is present in 83 migration files. The legacy-feed focused fixture provides only a synthetic claim-backed implementation reading `request.jwt.claim.sub`. It can support that test's narrowly defined caller identity cases; it does not emulate Supabase JWT verification, refresh/session lifecycle, MFA, Auth triggers, Auth grants, or the Auth service.
2. `auth.users` appears in 14 migration files. A faithful foreign-key test requires an isolated Auth-compatible user relation with realistic primary-key and deletion semantics. The current legacy-feed fixture instead links synthetic posts to its own synthetic profiles and does not create `auth.users`.
3. MFA enforcement reads `auth.jwt()` and `auth.mfa_factors`, and configures `authenticator` with `pgrst.db_pre_request`. Per-session management additionally reads/deletes `auth.sessions` and consumes the JWT `session_id` claim. Neither focused fixture models this contract. A genuine isolated Supabase-compatible Auth + PostgREST environment is required to validate MFA and session revocation behavior.
4. Roles `anon`, `authenticated`, `service_role`, and `authenticator` must be distinguished. Creating NOLOGIN role names is enough for some SQL ACL parsing but does not reproduce Supabase role membership, ownership, JWT-to-database-role switching, PostgREST pre-request execution, or service authorization.

### Storage

1. Storage dependencies are spread across posts media, message GIF/upload, story media, conversation albums, broadcast media, public app-update bucket, profile albums, comment media, and MFA policy migrations.
2. The references require more than empty `storage.objects` / `storage.buckets` tables: migrations inspect bucket configuration and object ownership/metadata, use `storage.foldername(text)`, and in some cases rely on Storage RLS/policy execution and object lifecycle semantics.
3. Neither focused fixture provisions Storage schema or a Storage service. The legacy-feed privacy fixture has no media behavior. The friend/group push fixture has no Storage contract. Therefore **no existing focused PostgreSQL fixture validates Storage-dependent migrations**.
4. A real isolated Supabase Storage service backed by its own disposable PostgreSQL schema is needed for end-to-end object policy, upload, ownership, bucket and cleanup acceptance. A synthetic schema-only harness could parse/test selected SQL contracts but must be labelled synthetic and cannot prove Storage API behavior.

### Other platform services

- Realtime-related migrations cover call/realtime publication or authorization concerns. Neither focused fixture starts Realtime or validates publication delivery/authorization end to end.
- Vault and `net.http_post` are referenced by background/push workers. The friend/group fixture deliberately provides an empty Vault table and a local HTTP capture shim, which validates that the tested push-enqueue path remains offline and captures the expected payload. It does not validate Vault secret decryption, pg_net extension behavior, network delivery, FCM, or scheduled worker execution.
- The MFA migration's `NOTIFY pgrst, 'reload config'` and `pgrst.db_pre_request` setting require PostgREST to prove request-hook execution. Plain PostgreSQL can only validate the SQL catalog/role-setting aspects.

## What the two existing focused PostgreSQL fixtures can validate

| Fixture / runner | What it can validate | What it cannot validate |
|---|---|---|
| `ci/postgres/friend_group_push_fixture.sql` + `ci/test_friend_group_push_postgres.py` | The held friend/group push candidate against a deliberately narrow schema; synthetic profiles, blocks, friend requests, group invitations, notification inbox and device/queue tables; trigger replacement; idempotent enqueue behavior; role ACLs represented in the fixture; no-secret Vault stub; local `net.http_post` capture; two-account synthetic assertions. | Full migration history; real Auth/JWT/session behavior; Storage; Realtime delivery; Vault decryption; real pg_net/network behavior; PostgREST; actual FCM delivery; production schema equivalence. |
| `ci/postgres/legacy_feed_privacy_fixture.sql` + `ci/test_legacy_feed_privacy_postgres.py` | The held legacy-feed privacy candidate with source-derived visibility/profile-lock helpers; claim-backed synthetic `auth.uid()`; simplified profiles/privacy/friendships/follows/blocks/posts/reactions/comments; audience/block/profile-lock/photo-discovery/compatibility assertions. | Auth users, MFA, JWT signature/claims validation, Auth sessions/revocation, PostgREST hooks, Storage, Realtime, full base schema, full 112-migration replay, production equivalence. |
| `ci/run_isolated_database_validation_native_postgres.sh` | Starts a disposable local PostgreSQL stack (configured to exclude Auth, Realtime, Storage, REST and other services), creates two allowlisted databases, runs the two focused suites, and attempts teardown on success/failure. | It does not itself provision a complete Supabase platform stack; its configured exclusions mean platform dependencies outside the narrow fixtures are not tested. Its lifecycle behavior also remains unverified until actually executed. |

## Validation tier classification

| Tier | Suitable checks | Required environment | Current status |
|---|---|---|---|
| A — Source/static | Migration filename/order inventory; direct dependency tags; ACL/policy/function source contracts; fixture isolation guards; loopback URL validation; no-ledger-write and cleanup source guards. | Repository + Python | Source inspection only for this expanded matrix; do not count as PostgreSQL acceptance. |
| B — Focused synthetic PostgreSQL | Friend/group push candidate; legacy-feed privacy candidate; their narrow assertions and offline capture behavior. | Disposable PostgreSQL 17; current fixture and runner | Existing workflow is configured; latest runs 51895387132 and 51895390787 failed before runner allocation (runner_id=0, steps=[]). No Tier B suite execution evidence. |
| C — Supabase platform integration | Auth user lifecycle, verified JWT claims, role mapping, MFA factors/AAL, session revocation, PostgREST pre-request hook, Storage buckets/objects/policies/path helpers, Realtime publication/auth, Vault and pg_net service semantics. | Disposable Supabase-compatible stack with Auth, REST/PostgREST, Storage, Realtime and required extensions/services enabled; synthetic accounts and empty secrets only | Disposable project created; 28/29 catalog probes present after enabling pg_cron/pg_net and applying the MFA migration-specific platform probe. Auth/PostgREST request flows, Storage API, Realtime delivery, scheduled execution, HTTP delivery and full service semantics remain untested. |
| D — Full migration replay | Authoritative pre-history baseline + all 112 ledger-mapped migrations in exact order + separately scoped forward candidates + catalog/data invariants and rollback/recovery. | Disposable full Supabase-compatible environment and authoritative schema baseline | Blocked: authoritative base DDL/provenance remains missing; no full replay bootstrap may be fabricated. |

## Execution order and gates

1. Keep the two existing focused suites as Tier B acceptance tests. When a runner becomes available, execute both on fresh isolated databases and capture logs plus successful/failed teardown evidence.
2. Build an isolated Supabase-compatible Tier C environment. Verify platform objects before migration execution: Auth schemas/tables/functions/roles, PostgREST role switching and pre-request hook, Storage schemas/helpers/buckets/objects, Realtime publication, Vault and pg_net. Do not use production credentials or data.
3. Add dedicated Tier C tests for Auth users/JWT/MFA/session behavior, Storage upload/object ownership/policy/delete behavior, Realtime publication/authorization, and worker integration with local-only HTTP capture.
4. Do not claim Tier D until an authoritative pre-history schema baseline is recovered from an approved existing artifact and the exact ordered replay succeeds. The tracked-only posts foundation and two forward candidates must retain their separately documented provenance/status. Never fabricate a live migration-ledger row.

This document was compiled from the complete 115-file GitHub migration tree and targeted repository code-search results, plus inspection of both focused SQL fixtures, their Python runners, the native isolated runner, the isolated workflow, and the MFA/session migrations. Search-hit tags are evidence of direct references; they are not a SQL AST dependency analysis and cannot prove that untagged files have no transitive platform dependencies.

A disposable Supabase PostgreSQL 17.12.0.012 catalog query was executed successfully (29 probes: 20 present, 9 absent). No SQL parser, migration replay, Python integration suite, teardown test, Auth/PostgREST request flow, Storage API test, Realtime delivery test, cron/pg_net execution, production DB access, or production export was executed. Keep the milestone OPEN.

### Additional source-search results

The targeted `service_role` search surfaced these 17 migration files: `20261202052806`, `20261202054049`, `20261202055708`, `20261202062555`, `20261202062732`, `20261202064310`, `20261203064624`, `20261203080308`, `20261204064129`, `20261204070906`, `20261204074916`, `20261205120746`, `20261206034241`, `20261206035038`, `20261201170824`, and `20261202094527`. The search result reported 17 matches; the visible result list contained 16 paths, so the seventeenth file is intentionally not guessed here. This illustrates why search-hit totals are not treated as an exhaustive AST-derived inventory.

The broad `storage.` search additionally surfaced `20261204070906_nexo_profile_lock_privacy_enforcement.sql`; it is tagged as a generic Storage platform reference even though it was not in the narrower `storage.objects`, `storage.buckets`, or `storage.foldername` result sets.

## 26 December 2026 — Disposable Supabase platform preflight (runtime evidence)

**Environment:** newly created disposable Supabase project `NEXO-Isolated-DB-Validation`, project ref `bltdihxanlahiqbzquvc`, region `ap-south-1`, PostgreSQL 17.12.0.012, status `ACTIVE_HEALTHY`. The project is separate from the production NEXO project. The following catalog checks were read-only SELECTs; no migrations, schema changes, secrets, synthetic rows, or live user data were applied.

**Result:** 29 catalog probes: 20 available and 9 absent.

| Platform prerequisite | Observed result | Required treatment before replay |
|---|---|---|
| Roles `anon`, `authenticated`, `service_role`, `authenticator` | All present | Use the real Supabase roles. Verify effective role switching/grants through PostgREST; catalog presence alone is insufficient. |
| Auth schema, `auth.users`, `auth.mfa_factors`, `auth.sessions` | Present | Do not synthesize these relations in the Supabase-compatible test. Add synthetic test users/factors/sessions only through an isolated Auth test path; verify JWT claims and session revocation through actual requests. |
| `auth.uid()`, `auth.jwt()`, `auth.role()` | All present | Exercise through real authenticated/anonymous PostgREST requests. A direct SQL session or claim GUC stub is not equivalent to JWT verification and role mapping. |
| Storage schema, `storage.objects`, `storage.buckets`, `storage.foldername(text)` | Present | Keep actual Storage-owned relations/helpers. Use disposable buckets and synthetic objects for policy/upload/ownership/delete tests; do not create fake replacement tables over the platform schema. |
| Realtime schema and `supabase_realtime` publication | Present; publication is not configured for all tables | Verify migration-specific publication membership, RLS/authorization and actual Realtime delivery separately. Do not replace the publication with a dummy schema. |
| Vault schema, `vault.decrypted_secrets`, `supabase_vault` extension | Present | Keep test Vault empty. Where worker tests need credentials, use a no-secret stub or synthetic inert values only in a disposable harness; never copy production secrets. |
| `pg_cron`, `cron` schema, `cron.job`, `cron.schedule` | All absent | Try supported extension enablement only in this disposable project. If unavailable, use a documented inert cron shim for DDL/function tests and separately test scheduler semantics; never claim cron execution from a stub. |
| `pg_net`, `net` schema, `net.http_post` | All absent | Try supported extension enablement only in this disposable project. Otherwise use the existing local HTTP-capture shim for offline queue tests; test actual pg_net delivery separately in a compatible environment. |
| PostgREST current pre-request setting and authenticator role-level `pgrst.db_pre_request` | Both absent | Configure only on disposable PostgREST-compatible runtime, then verify the hook runs for authenticated requests. A catalog-only role setting or direct function call is not an end-to-end substitute. |

The `authenticator` role has baseline settings for statement/lock timeout and preload libraries, but no `pgrst.db_pre_request` entry. The Realtime publication exists with `puballtables=false`. The Vault schema/relation and extension exist, but this probe did not inspect secret values and no secret was inserted by this work.

**Migration groups affected:** Auth identity is widespread (83 direct `auth.uid()` source hits); Auth user foreign keys occur in 14 files; MFA/AAL enforcement is in `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql`; session lifecycle/revocation is in `20261204065511_nexo_per_session_management_and_revocation.sql). Storage dependencies span posts/media, messages, stories, albums, broadcast, profile and comment-media migrations. Realtime publication/authorization dependencies include call and notification migrations. Cron scheduling occurs in `20261201170824`, `20261202052806`, `20261202064310`, `20261202094527`, and `20261203080308`. Vault/HTTP worker dependencies include the message-expiry, story, call-cleanup and push-dispatch migration paths. The per-file table above remains the source inventory; these groupings are a runtime prerequisite map, not a complete SQL AST dependency graph.

**Execution boundary:** the expanded SELECT probe was executed against the disposable project's PostgreSQL database and returned the 29 rows above. The repository's psql script includes \\pset client directives, so the same SELECT body was sent through the Supabase SQL execution interface without those client-only directives. No Python regression suite, focused fixture, migration replay, rollback, cleanup lifecycle, PostgREST request, Auth API flow, Storage upload, Realtime delivery, cron job, or pg_net request has yet been executed. Do not mark the milestone complete.

## 26 December 2026 — Focused PostgreSQL workflow recheck

- The two isolated database workflow runs triggered by the preflight source changes, `51895387132` and `51895390787`, both failed before runner allocation. Both job records report `runner_id=0`, empty runner name and `steps=[]`.
- No Python source guard, shell runner, PostgreSQL service, fixture, or acceptance assertion executed in either run. These results confirm the GitHub-hosted runner allocation blocker persists; they are not test failures.
- The Supabase disposable project is not a safe substitute for Tier B focused fixtures: the fixtures intentionally create synthetic `auth.uid()` and HTTP capture objects, while a genuine Supabase project owns the Auth, Vault and net schemas. The Python runners also explicitly reject non-loopback database URLs. Do not bypass those safety boundaries.
- Tier B friend/group and legacy-feed PostgreSQL acceptance remain unexecuted. Tier C catalog and the isolated MFA DDL probe have actual PostgreSQL evidence, but no Auth/PostgREST request or Storage/Realtime service flow was tested.

# Source: docs/MIGRATION_ORDER_RECONCILIATION.md

# Migration filename and live-ledger order reconciliation

**Audit date:** 8 December 2026  
**Scope:** Read-only comparison of `docs/MIGRATION_RECONCILIATION.csv`, tracked migration filename prefixes and the live Supabase migration ledger for project `ruerfdxpbywfyqtgzopi`.

## Verified inventory

- Tracked repository migration files: **114**.
- Live Supabase migration ledger rows: **112**.
- Tracked files mapped to a live ledger row by canonical migration name: **112**.
- Exact version-and-name matches: **36**.
- Name-mapped but version-mismatched tracked files: **76**.
- Tracked files without a live ledger row: **2** — `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- Live-only ledger rows: **0**. The original `20261202052806 / nexo_call_lifecycle_reliability` SQL is now restored to source.

These counts reconcile as 36 + 76 = 112 mapped tracked files, plus two tracked files absent from the ledger; all 112 live ledger records now map to a tracked SQL source file.

## Additional filename-prefix collisions

The 114 tracked SQL files contain only 109 distinct 14-digit filename prefixes. Four prefixes are reused by multiple files:

| Prefix | Files sharing the prefix |
|---|---|
| `20261202100000` | `nexo_call_participant_leave_finalize`; `nexo_custom_friend_list_audience` |
| `20261202120000` | `nexo_call_atomic_lifecycle_transitions`; `nexo_member_follow_list_view` |
| `20261202130000` | `nexo_call_transition_preserve_historical_join`; `nexo_chat_theme_preferences`; `nexo_posts_comment_management` |
| `20261202140000` | `nexo_conversation_shared_albums`; `nexo_read_receipt_privacy` |

This is five excess files beyond one file per unique prefix. The shared prefixes do not provide a unique timestamp order between those files. The lexical filename tie-break used for the comparison below is analytical only; it is not a verified historical deployment order.

## Relative-order comparison

For the 112 name-mapped tracked migrations, the audit compared tracked filename order (14-digit prefix, then filename as a deterministic tie-break) with the order of the corresponding records in the live migration ledger.

- **12 adjacent order descents** occur in the tracked-file sequence: a file that appears later by tracked filename prefix has an earlier position in the live ledger than the preceding mapped file.
- Across all mapped file pairs, there are **204 relative-order disagreements** between tracked filename order and live-ledger order.
- Representative examples:
  - `20261201181149_nexo_message_gif_storage_mime_support.sql` maps to live version `20261201181149`, but the later tracked file `20261201151722_nexo_message_requests_foundation.sql` maps to earlier live version `20261201151722`.
  - `20261202064310_nexo_call_provider_cleanup_queue.sql` maps to `20261202064310`, while the later tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` maps to `20261202054049`.
  - `20261203043614_nexo_public_app_update_bucket.sql` maps to `20261203043614`, while the later tracked `20261203030816_nexo_notification_push_block_guard.sql` maps to `20261203030816`.
  - `20261203182102_nexo_posts_get_feed_favorites.sql` maps to `20261203182102`, while the later tracked `20261203170106_nexo_profile_photo_albums.sql` maps to `20261203170106`.

The 204 figure counts pairs whose relative order differs; it is not a count of failed migrations or proof that a specific schema object is incorrect. The 12 adjacent descents are the sequence boundaries visible directly in the tracked-file order.

## Safety interpretation and required next steps

This is more than a uniform version-offset problem. The combination of 76 version mismatches, four duplicate local prefixes, 12 adjacent descents, 204 pairwise order disagreements and two tracked files without live ledger rows means that bulk-renaming files, inserting guessed ledger rows, deleting ledger history, or replaying the current migration directory could change migration order or reapply historical DDL.

Do not:
- mass-renumber or rename migration files to make their prefixes resemble the live versions;
- insert, delete or edit live migration-ledger rows;
- replay either tracked-but-unapplied migration based only on source presence or partial catalog equivalence;
- apply a new production migration until the historical sequence is reconciled.

The live-only call migration source is recovered directly from the read-only `supabase_migrations.schema_migrations.statements` record and restored as a tracked SQL file. The remaining safe path is to use the current Supabase CLI in a linked working copy to compare local and remote history read-only, verify the exact migration sequence and investigate the two tracked files absent from the ledger. Only after that work should a disposable non-production project replay the intended files and run security/integration suites. Do not use `migration repair`, `db push` or a guessed baseline to make the current histories appear aligned.

**No live database object, ledger row, user data, Edge Function or repository migration SQL was changed during this audit.**

## Supabase guidance cross-check

The current Supabase troubleshooting guide states that migrations are applied sequentially, identifies timestamp conflicts as a migration-order problem, and says migration files should have unique timestamps; it also warns that later changes must receive later timestamps when they depend on earlier changes: [Supabase — Troubleshooting, “Migration order problems”](https://supabase.com/docs/guides/deployment/branching/troubleshooting#migration-order-problems). This independently supports treating the four duplicate-prefix groups and the measured relative-order drift as a replay blocker. The guidance's general rename/reset advice must not be applied blindly here because the live production ledger and historical deployment order are not yet reconciled.

## Non-production environment availability

A fresh read-only Supabase project inventory for the connected account returned one project, `NEXO` (`ruerfdxpbywfyqtgzopi`), and `list_branches` returned no development branches. This means no isolated non-production project or Supabase development branch is currently exposed by the connected account tools. It does not prove that an unrelated external project does not exist. Do not create a new project or branch as part of this audit; first settle the migration recovery path and obtain owner authorization for any new infrastructure or spend.

## Preventing additional filename collisions

Added `ci/check-migration-filenames.sh` and fixture regression coverage in `ci/test-migration-filenames.sh`. The guard:
- validates every top-level migration filename against the 14-digit timestamp plus lowercase snake-case format;
- permits only the exact four documented historical collision groups, and checks their exact membership so files cannot be added to or silently removed from those groups;
- rejects any new duplicate timestamp prefix.

The GitHub Actions workflow runs the fixture test and repository check immediately after checkout. The Codespaces APK builder runs the same checks before Gradle wrapper verification or Android build setup.

Validation performed for this change:
- `bash -n` passed for both scripts.
- The fixture test passed: it accepted the documented baseline and rejected a new duplicate timestamp, a malformed filename, a removed legacy group member and an extra file added to a legacy collision group.
- The tracked reconciliation CSV was checked against the naming rule: all 113 tracked SQL filenames are well-formed, with 108 distinct prefixes and exactly the four documented duplicate groups.
- The real GitHub-hosted workflow has not executed the new steps yet; Build #1713 failed before checkout. The next working CI or the owner's Codespaces assembly will run the checks against the checked-out tree.

This guard prevents future collisions but does not repair historical ledger ordering, prove actual production deployment order, or authorize migration replay.

## Additional live object family — registration rate-limit database source

The migration-order inventory above counts only tracked migration files and live migration-ledger records. A separate current-live schema review confirms `public.nexo_registration_check_limits` and `public.nexo_check_registration_availability(text,text,text)` exist, but no corresponding tracked migration source or named migration-ledger row has been recovered. A prior-session catalog export contains the full RPC definition and its normalized body was verified to match the live catalog exactly. The table's exact columns, primary key, RLS/policy state, table ACL, RPC ACL and later generic diagnostic trigger have also been documented in [EDGE_FUNCTION_SOURCE_AUDIT.md](EDGE_FUNCTION_SOURCE_AUDIT.md).

This recovery narrows the unknowns to the original table/function migration and its deployment ordering/side effects; it does not resolve the migration history. It is deliberately excluded from the 113 tracked-file / 112 live-ledger arithmetic above because no source migration file or corresponding ledger record has been identified. Do not synthesize a historical migration or use this partial definition export as permission to apply DDL.

## 8 December 2026 — Live-only call lifecycle migration residual scheduler

A deeper read-only comparison narrows the migration's surviving footprint but confirms one concrete live-only side effect:

**Active expiry cron job not represented in tracked migrations**
- Live `cron.job` contains job ID `4`, owner `postgres`, name `nexo-call-expiry-every-minute`, schedule `* * * * *`, active `true`, command `select public.nexo_calls_expire_stale_invitations();`.
- A repository-wide GitHub code search for the exact job name returned no match. Search for `cron.schedule` found only the tracked Stories expiry, call-provider cleanup, message-expiry and daily-birthday schedules; none creates the call-expiry job.
- Tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` defines/revokes/grants the expiry RPC but does **not** create or update a cron schedule. Therefore the live schedule cannot be reproduced from that tracked file.

**What the deeper catalog comparison does establish**
- Live `call_sessions` and `call_participants` columns, baseline constraints and indexes match `20261202033109_nexo_audio_video_calls.sql`.
- Live `call_provider_cleanup_jobs`, its columns/constraints/index, service-role queue/claim/complete/fail functions, terminal-status enqueue trigger and provider-cleanup cron are explained by `20261202064310_nexo_call_provider_cleanup_queue.sql`, including that migration's terminal-call backfill.
- The live bodies of `nexo_calls_expire_stale_invitations`, `nexo_call_participant_leave`, `nexo_call_transition` and `nexo_call_queue_provider_cleanup` match their corresponding tracked later migration definitions after whitespace normalization.
- The additional `nexo_diagnostic_audit_trigger` overlays on the call tables are introduced by the tracked app-wide diagnostic audit migration. The missed-call notification function/trigger are introduced by tracked notification migrations. The AAL2 policy overlay is part of the later tracked MFA enforcement migration. These later overlays are not attributed to the live-only lifecycle row.

**Interpretation:** several live lifecycle routines were replaced or extended by later tracked migrations, but the active call-expiry cron schedule remains a production side effect for which no tracked migration source has been found. This is enough to reject the claim that the live-only migration is fully superseded. Do not synthesize a migration, remove/unschedule the production job, baseline the row, or mark it reconciled. Its original source, precise introduction time/order and any remaining historical DDL/backfill effects remain unknown.

No production database, cron job, migration ledger row, table, function, grant or user data was changed.

### Expiry scheduler runtime evidence (read-only, 8 December 2026)

The live cron.job row is not merely configured: the cron.job_run_details snapshot for job ID 4 reports **1,440 runs in the preceding 24 hours, all 1,440 succeeded and zero non-successful runs**. First inspected run: 2026-12-07 04:17:00.046525+00; latest inspected run: 2026-12-08 04:16:00.153515+00; average runtime approximately 0.0129 seconds; longest runtime approximately 0.371 seconds.

This proves the live expiry scheduler is actively executing. It does not prove that any call rows were expired: pg_cron's return_message = '1 row' reports the single scalar function-result row, not the integer value returned by the expiry function. No call/session row contents were queried for this check.

The scheduler's creator remains unknown. The missing live-only migration is temporally adjacent in the ledger, but absent tracked source alone cannot distinguish a migration-created job from a manual dashboard/SQL operation. Keep the scheduler as an unexplained live side effect and preserve the no-baseline/no-replay gate.

## GitHub pull-request history check — live-only call migration

A search of all pull requests in the current repository for `call`, `calling`, `RealtimeKit`, `audio video`, `expiry`, `cron`, `provider cleanup`, `missed call` and `nexo_call_lifecycle_reliability` found only PR #2 (“Add app-wide diagnostics and improve call/realtime tracing”) for call/RealtimeKit terms. Its merged diff contains the app-wide diagnostics/audit migration and Android tracing changes, but no `nexo-call-expiry-every-minute` cron definition and no `nexo_call_lifecycle_reliability` source file. No call-expiry/provider-cleanup PR was found in the repository's available PR search results.

This confirms the currently accessible PR record does not recover the missing migration, but does not exclude a manually applied SQL script, a deleted branch/commit outside the PR search index, or a deployment artifact not stored in GitHub. Keep the live-only migration unresolved.

## 9 December 2026 — CLI v3-safe read-only ledger recheck

- A fresh read-only Supabase project check reports NEXO as `ACTIVE_HEALTHY` on PostgreSQL `17.12.0.002`.
- The Supabase migration-list API returned **112** live records, latest `20261206035038 / nexo_messaging_idempotent_text_send_contract_fix`.
- Reconciled the current CSV's full `live_version + live_name` pairs against the live ledger: **113** tracked SQL files; **111** mappings present in the live ledger; **35** exact timestamp-and-name matches; **76** mapped version drifts; **2** tracked files without a live ledger row (`20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`); and **1** live-only row (`20261202052806 / nexo_call_lifecycle_reliability`). No tracked CSV mapping was stale. These counts agree with the earlier reconciliation; they do not explain the original deployment order or recover missing historical SQL.
- Supabase's 4 November 2026 CLI v3 breaking-change notice says database commands, including `migration list`, target the local stack by default. For the next **read-only remote** CLI comparison, first check `supabase --version`, ensure the intended project is linked, then use `supabase migration list --remote`. Do not rely on the CLI v2 default or omit the target flag. The current Supabase CLI reference describes the command as comparing local migration files with the remote `supabase_migrations.schema_migrations` history.
- Do not use `migration repair`, `db push`, `db pull`, `db reset` or any DDL to force the histories to match. The missing live-only call migration still has an unexplained active expiry-cron side effect, so its provenance gate stays open.
- Evidence sources: [Supabase CLI v3 breaking-change notice](https://supabase.com/changelog?types=breaking-change) and [Supabase migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list).
- This was a metadata/catalog/CSV comparison only. No migration command was run, no migration file was altered, and no live database object or ledger record was changed.

## 9 December 2026 — Static migration-report inventory guard

A repository-side validation guard was added at ci/migration_reconciliation_guard.py, with its standard-library regression suite in ci/test_migration_reconciliation_guard.py. The guard checks that every top-level tracked SQL migration has exactly one CSV local_file row, that there are no unknown or duplicate local rows, that live migration versions/names are syntactically valid and versions are unique, and that each version_and_name_exact value is arithmetically consistent with the recorded local filename and live version/name pair. It also validates the two classes of intentionally unmatched record: tracked files with no live-ledger mapping and live-only ledger rows.

The latest repository-tree/CSV inspection found 113 tracked SQL files and 113 corresponding local-file rows, 111 mapped records (35 exact and 76 non-exact), two tracked files without a live mapping, and one live-only row. The guard is wired into the Codespaces APK builder and Android Actions workflow. Its fixture suite completed 11 cases in an isolated scratch runtime; the repository-backed test was skipped there because no complete checkout was mounted. A current-main Codespaces run is still needed to execute all 12 test methods, including the live repository CSV/file check.

Scope boundary: this guard validates only the local migration inventory and its checked-in report. It does not query Supabase, prove whether a migration executed, establish deployment order, validate SQL object equivalence, recover the live-only call lifecycle migration or explain the active nexo-call-expiry-every-minute scheduler. The 113/112/111/35/76/2/1 historical reconciliation remains open; no migration, ledger row, schema object or production scheduler was modified.

## 10 December 2026 — Pre-recovery read-only production-ledger recheck (superseded by the source-recovery audit below)

- The connected NEXO project remains `ACTIVE_HEALTHY` on PostgreSQL `17.12.0.002`.
- A fresh Supabase migration-list read returned **112** records, from `20261201102602 / nexo_posts_comments_read` through `20261206035038 / nexo_messaging_idempotent_text_send_contract_fix`. This is unchanged from the 9 December snapshot.
- The repository reconciliation remains **113** tracked SQL files, **111** name-mapped live records, **35** exact timestamp/name matches, **76** mapped version drifts, **2** tracked files without ledger rows, and **1** live-only ledger row (`20261202052806 / nexo_call_lifecycle_reliability`). The two missing tracked rows remain `posts_foundation` and `nexo_friend_request_group_invitation_push`. No new live ledger entry appeared and no existing mapping became reconciled by this check.
- A fresh development-branch inventory returned **zero** Supabase branches. The connected account therefore still exposes no isolated non-production branch/project for destructive SQL or social/messaging integration tests.
- **Decision:** keep the migration replay/baselining gate closed. The 76 version drifts, four historical filename-collision groups, 11 adjacent order descents, 203 pairwise order disagreements, missing tracked rows and unexplained live-only call-expiry scheduler still require trusted deployment artifacts and an isolated replay target. Do not edit the production ledger, apply DDL, remove cron jobs, or create paid infrastructure to bypass the gate.
- This was a read-only metadata check. No schema, migration history, Edge Function, cron job, Storage policy or user data was changed.

## 10 December 2026 — Exact live-history source recovery and updated order audit

A read-only query of `supabase_migrations.schema_migrations` confirmed that this table preserves the full applied SQL in its `statements text[]` column. The record `20261202052806 / nexo_call_lifecycle_reliability` contains exactly one statement and a null rollback array. That exact statement was restored as `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql`; no SQL was executed as part of recovery.

The recovered statement:
- creates the initial `nexo_calls_expire_stale_invitations()` SECURITY DEFINER function with an empty search path and 90-second expiry rule;
- revokes execution from PUBLIC, anon and authenticated, and grants it to postgres/service_role;
- replaces any existing `nexo-call-expiry-every-minute` job with a once-per-minute cron schedule invoking that function.

A live read-only query confirms the scheduler remains active as job ID 4, named `nexo-call-expiry-every-minute`, schedule `* * * * *`, command `select public.nexo_calls_expire_stale_invitations();`. The current live function body is the later historical-join version in tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` (it checks `joined_at is not null` and grants execution only to service_role). That later tracked file changes the function body and grant; it does not unschedule or recreate the cron job. This explains the scheduler's source and the later routine overlay without attributing an invented second side effect.

Updated inventory after restoration:
- **114** tracked SQL files; **112** live ledger records; **112** live-to-source mappings.
- **36** exact version/name mappings and **76** mapped version drifts.
- **2** tracked files still absent from the live ledger: `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- **0** live-only ledger rows.
- **109** distinct filename prefixes and the same four documented duplicate-prefix groups.
- Filename-order comparison against live ledger order now shows **12 adjacent descents** and **204 pairwise disagreements**. One additional inversion is directly explained by the recovered file prefix `20261202052806` sorting before the tracked incoming-call-push file prefix `20261202060000`, while the live ledger places incoming-call push (`20261202051440`) immediately before the recovered call-lifecycle record (`20261202052806`). This is evidence of historical filename/order drift, not permission to reorder or repair remote history.

The source restoration and report updates are repository-only. No live schema object, function, grant, cron schedule, migration-ledger row or user data was changed. Migration replay, migration repair, forward DDL, and destructive tests remain blocked until the remaining history/order questions are resolved and an isolated non-production environment is available.

## 10 December 2026 — Applied SQL source recovery (14 byte-exact files)

The live migration-history inventory contains 112 rows, each with exactly one stored SQL statement and no non-empty rollback array. Fourteen mapped historical source files have been restored from the statement payloads and verified byte-for-byte against the corresponding statements[1] value. The complete file/version list is in docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.

This restores the original call-lifecycle cron statement, accepted-message-request preservation, the conversation-album delete RPC, and the original 10,000-character idempotent text-send migration. The later 4,000-character contract-fix migration remains unchanged.

Inventory figures remain 114 tracked files, 112 live rows, 112 mappings, 36 exact timestamp/name matches, 76 version/name drifts, two tracked-only files, zero live-only rows, 109 distinct filename prefixes, 12 adjacent order descents and 204 pairwise disagreements. Source recovery does not reconcile migration timestamp/order drift or decide whether either tracked-only file is safe to apply.

The connected account exposes only production NEXO and no development branches. No SQL was replayed, no migration ledger row was repaired, no forward DDL run, and no production object or user data changed. Continue with the documented Supabase CLI migration-fetch workflow from Codespaces, then complete a full order review and isolated replay only after a non-production target is available.

## 10 December 2026 — Reproducible 112-row filename-order recheck

- Re-read the current live migration list and reconciliation CSV. All 112 live ledger rows map one-to-one to tracked migration files. The two tracked-only files have no live-ledger sequence position and are excluded from pairwise order calculations.
- Compared live ledger order to tracked filename order using the 14-digit prefix and then the full filename as a deterministic tie-break for the four shared-prefix groups. Result: **9 adjacent descents and 204 pairwise order disagreements**. The 36 exact filename/version/name matches and 76 filename drifts remain unchanged.
- The earlier historical note's 12-adjacent-descent figure is not reproduced by this explicit 112-row method; the reason for that three-descent difference is not yet established. The 204 pairwise count is reproduced. Use 9/204 as the current method-defined result and retain the earlier 12 figure only as a historical snapshot until its calculation is traced.
- The per-row sequence, filename rank, displacement and inversion count are recorded in `docs/MIGRATION_ORDER_AUDIT.csv` (commit `814d5b8ec8cb0a5fc3c2984e0b5152963121916a`). Four duplicate-prefix groups and both tracked-only migrations remain unresolved. No migration file was renamed, replayed or edited; no live ledger or production database state was changed.

## 10 December 2026 — Prepared exact filename alignment plan

- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.

## 10 December 2026 — Historical review and atomic filename alignment

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The two source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all 114 tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.

## 13 December 2026 — Refreshed repository inventory and mapped-order verification

A fresh read of the current `main` branch's migration directory and `docs/MIGRATION_RECONCILIATION.csv` confirms the post-alignment state:

- **114** tracked SQL migration files and **114** unique, well-formed 14-digit timestamp prefixes; no duplicate prefixes or malformed filenames.
- **112** CSV mappings have exact local filename / live version / live name identity. The CSV marks all 112 as `yes`.
- **2** tracked-only files remain unmapped: `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- **0** live-only CSV rows.
- Sorting the 112 mapped tracked filenames and their mapped live versions yields identical sequences: **0 mapped-order position mismatches**.

This current inventory supersedes the earlier pre-alignment counts below that described 76 version drifts, four duplicate-prefix groups and nonzero pairwise order disagreements. Those entries are retained as dated historical audit notes, not current-state findings.

The two tracked-only sources remain deployment blockers for different reasons: posts-foundation deployment provenance is unresolved, and friend/group push still requires isolated runtime acceptance. There is still no approval to replay either file or to apply production DDL. This repository inventory check does not establish a fresh end-to-end replay from an empty database.

## 21 December 2026 — Current inventory correction

The historical 114-file / two-tracked-only figures in earlier sections are snapshots from before the legacy-feed privacy forward-fix was added. Current `main` inventory is **115 tracked SQL files / 115 reconciliation rows / 112 live-mapped migrations / 3 tracked-only candidates**. The held candidates are `20261201120000_posts_foundation.sql`, `20261207090000_nexo_friend_request_group_invitation_push.sql`, and `20261221100000_nexo_legacy_feed_privacy_hardening.sql`.

All 115 filename prefixes are unique. Only the 112 mapped files participate in the applied-order comparison; those reproduce the reconciled live order. The three tracked-only sources are excluded and must not be treated as applied. In particular, the legacy-feed file is a forward-only candidate, while the posts-foundation historical deployment provenance remains unresolved. This inventory update does not establish full replayability or authorize migration repair, replay, or production DDL.

# Source: docs/MIGRATION_SOURCE_DRIFT_AUDIT.md

# NEXO migration SQL source-drift audit

**Audit date:** 10 December 2026  
**Project:** production NEXO (ruerfdxpbywfyqtgzopi)  
**Mode:** read-only history retrieval and repository source recovery. No migration was replayed.

## Authoritative history

The live supabase_migrations.schema_migrations table stores applied SQL in statements text[]. A read-only aggregate query over all 112 ledger rows returned exactly one statement per row (minimum and maximum cardinality both 1), zero null/empty statement arrays, and zero non-empty rollback arrays. This is a recoverable provenance source; the stored SQL was not executed against production.

## Fourteen recovered source files

Each of the following tracked files was read back from GitHub and compared byte-for-byte with the one live statements[1] value for its mapped ledger version. All 14 comparisons returned exact equality.

| File | Live version | Recovered history |
|---|---:|---|
| 20261202052806_nexo_call_lifecycle_reliability.sql | 20261202052806 | Initial 90-second expiry function, grants and one-minute nexo-call-expiry-every-minute scheduler. |
| 20261201153619_nexo_restrict_message_request_enforcement.sql | 20261201153619 | Preserves accepted message-request state and timestamps on conflict in both direct-message request paths. |
| 20261201162051_nexo_messaging_inbox_controls.sql | 20261201162051 | Exact inbox-control SQL, including the recorded qualified aggregate call. |
| 20261201175904_nexo_messaging_inbox_summaries.sql | 20261201175904 | Exact inbox summary RPC and function comment metadata. |
| 20261202075035_nexo_conversation_shared_albums.sql | 20261202075035 | Missing nexo_albums_delete(uuid) RPC and its execute ACL. |
| 20261202183738_nexo_app_wide_diagnostic_audit.sql | 20261202183738 | Exact diagnostic audit trigger routine and declarations. |
| 20261203164635_nexo_feed_reposts.sql | 20261203164635 | Exact applied repost RPC. |
| 20261203181117_nexo_feed_preferences_favorites.sql | 20261203181117 | Exact favorites, feedback and snooze migration. |
| 20261203181528_nexo_feed_preferences_apply_all_scopes.sql | 20261203181528 | Exact feed-scope SQL function bodies and delimiters. |
| 20261203182102_nexo_posts_get_feed_favorites.sql | 20261203182102 | Exact favorite-feed function and joins. |
| 20261206034241_nexo_messaging_idempotent_text_send.sql | 20261206034241 | Initial applied idempotent-send implementation: 10,000-character guard and original profile/membership checks. |
| 20261201164809_nexo_discreet_restrict_friend_messaging.sql | 20261201164809 | Exact recorded restriction/messaging implementation and variable declarations. |
| 20261202094527_nexo_stories_foundation.sql | 20261202094527 | Exact Story foundation, including table-comment metadata. |
| 20261203080308_nexo_mentions_birthdays_story_notifications.sql | 20261203080308 | Exact applied mention/birthday/story notification trigger statement. |

Commits: original call-lifecycle source recovery 2e550809e1d84c78f4e65d8bbfd31fd062152d8a; ten mapped source recoveries 1cfb84b4a501f260f974104922d1c91adeaaf67d; final three 3babbcb2d5e646326e8fc02fe0d831b2103f64b1.

## Historical sequence preserved

The first idempotent text-send migration (live version 20261206034241; tracked filename prefix 20261206090000) installed the 10,000-character guard and its original membership checks. The subsequent 20261206035038 / nexo_messaging_idempotent_text_send_contract_fix migration changes that function to the 4,000-character contract and later account/membership checks. The later migration's tracked source already matches its live statement and was not changed. Restoring the first file preserves the applied two-step history.

The original call-lifecycle statement creates the one-minute expiry scheduler. The later tracked 20261202054049_nexo_call_expiry_tracks_historical_join.sql changes the expiry function body/grant but does not remove that scheduler.

## Inventory and remaining blockers

- 114 tracked migration files; 112 live ledger rows; 112 live-to-source name mappings.
- 36 exact timestamp/name mappings and 76 timestamp/name drifts.
- Two tracked files still have no ledger row: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql.
- Zero live-only ledger rows.
- The four documented duplicate-prefix groups remain; there are 109 distinct filename prefixes.
- Filename-prefix order versus ledger order still shows 12 adjacent descents and 204 pairwise order disagreements.

The 14 recovered files solve missing/overwritten SQL source for those individual applied rows; they do not solve the 76 timestamp drifts, establish the original full deployment order, or decide whether either tracked-but-unapplied file should be applied.

## Runtime connection retirement

The historical migration-source audit above was performed against the former production project `ruerfdxpbywfyqtgzopi`. That project is retired as an application/database target. The repository helper `ci/audit-live-migration-history-codespaces.sh` has been removed so a future Codespaces run cannot reconnect to the former project through `NEXO_SUPABASE_DB_URL`.

Do not recreate that helper or restore a connection secret for the former project. The historical 112-row comparison and source-drift findings remain documentation only. Any future live database operation must explicitly target the current production project `jkulhszqwgfuyqnqhnes` or an approved disposable non-production project, with the target validated before connecting. No production migration ledger rows are to be rewritten as part of this retirement.

Old-project identifiers retained elsewhere in this report and in safety tests are historical evidence or negative safety assertions; they are not connection targets.

## 10 December 2026 — posts_foundation provenance and live-footprint audit

### Migration-history query
- Confirmed the original tracked source was added in Git commit `a5b0127273f1788e76589a774f78f5454b913650` on 1 December 2026; the main-branch blob is identical to the historical feature-branch copy.
- Searched all 112 live migration statements using exact DDL/function patterns. Result: **zero** live statements define `CREATE TABLE public.posts`, `CREATE TABLE public.post_reactions`, or `CREATE TABLE public.post_comments`; **zero** live statements define `public.nexo_posts_create(...)` or the legacy `public.nexo_posts_get_feed(...)`. This is stronger than the prior broad substring search; it avoids counting later foreign-key references or similarly named functions such as `nexo_posts_create_draft`.
- One later live migration (`20261203165034 / nexo_repost_interaction_authorization`) does define/redefine `nexo_posts_toggle_reaction` and `nexo_posts_add_comment`; those function definitions do not account for the missing base-table DDL or base create/feed RPCs.

### Current live base-table footprint (read-only)
- `public.posts`, `public.post_reactions`, and `public.post_comments` all exist.
- Their base columns/constraints are recognizable, with later extensions: `posts.shared_post_id`, a `draft` status and relaxed zero-length lower caption bound; `post_comments.parent_comment_id` and thread indexes; later feed cursor/share indexes.
- All three tables have RLS enabled, no policies, and no direct anon/authenticated table grants. The table boundary is therefore not direct PostgREST table access; clients rely on authenticated RPCs.
- Aggregate row counts only (no row contents read): **7 posts**, **11 reactions**, **6 comments**. Existing production data shows the feature is in use, but does not prove which historical mechanism created the base schema.

**Conclusion:** the live database contains the posts foundation objects, but the original migration's application event is not represented in the current 112-row ledger and cannot be attributed to another stored migration statement from this audit. Possible explanations such as a direct SQL/dashboard application or a lost ledger entry cannot be distinguished from current evidence. Keep `posts_foundation` as tracked-source-only / deployment-provenance-unresolved. Do not replay it, insert a guessed ledger row, or mark it applied merely because the objects exist.

### Legacy feed RPC security follow-up
The current live `public.nexo_posts_get_feed(integer,integer)` remains `SECURITY DEFINER`, EXECUTE for authenticated, not anon. Exact catalog inspection confirms that its body has no call to `nexo_posts_can_view_post`, no `nexo_profile_lock_blocks_view`, and no `user_blocks` predicate. It checks audience visibility (public/friends/followers) but does not enforce the shared active-author/profile-lock/block/recursive-share boundary. The function is therefore a confirmed legacy privacy-boundary gap.

Repository search confirmed current `LiveFeedScreen` uses `PostsRepository.loadFeedCursor` / `nexo_posts_get_feed_cursor`; the legacy function remains in the repository's older method/test surface and can still be invoked through the authenticated RPC endpoint. `supabase/tests/social_messaging_integration_test.ts` contains profile-lock and block regression assertions for this legacy RPC. The test has not run because no dedicated non-production test project/accounts are available.

**Queued remediation:** after CLI history/order reconciliation, author a forward migration that preserves the existing signature/return contract but adds `public.nexo_posts_can_view_post(p.id)` (or retires the RPC only after old-client compatibility is verified). Preserve the function owner, SECURITY DEFINER mode, empty search path and grants unless reviewed otherwise. Run the two-account profile-lock/block/shared-post test against a disposable non-production project before deployment. No production change was made in this audit.

## 10 December 2026 — Friend-request/group-invitation push migration audit

The tracked-only source 20261207090000_nexo_friend_request_group_invitation_push.sql was compared read-only with the current live trigger catalog.

### Current live trigger state
- friend_requests has enabled nexo_notifications_friend_request_insert and nexo_notifications_friend_request_accepted inbox triggers, plus enabled legacy nexo_push_friend_request_insert.
- group_invitations has enabled nexo_notifications_group_invitation_insert, the existing Realtime invitation trigger, plus enabled legacy nexo_push_group_invitation_insert.
- The current nexo_notifications_on_friend_request and nexo_notifications_on_group_invitation trigger functions write inbox rows through nexo_notifications_record but do not enqueue FCM pushes. The current acceptance function does enqueue a push, but uses the legacy sender_id route payload.
- member_notifications has only its diagnostic-audit trigger in the live catalog; there is no generic trigger that dispatches FCM from every inbox insertion.
- The legacy push-only functions nexo_push_on_friend_request and nexo_push_on_group_invitation are SECURITY DEFINER but have no direct EXECUTE permission for authenticated, anon or PUBLIC. Their effect is through the enabled table triggers.

### Queue/writer compatibility
- The live unique index uq_nexo_push_event_device on push_notification_queue enforces uniqueness for (recipient_id, device_id, notification_type, payload ->> 'event_id') whenever event_id is present.
- The live integer-priority overload of nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text) exists. It validates priority and delegates to the smallint implementation.
- nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb) exists; it enqueues to active devices and attempts a batched immediate worker dispatch with scheduled-worker fallback. Both writer RPCs are SECURITY DEFINER and deny direct authenticated/anon execution. The new tracked trigger functions call them under their own SECURITY DEFINER context.

### Tracked source design
The unapplied migration:
- upgrades the existing friend-request inbox trigger function to enqueue a normalized push only when nexo_notifications_record returns an accepted inbox notification ID;
- does the same for group invitations, including a group-title-aware notification/push body;
- upgrades friend-request acceptance route metadata from legacy sender_id to target_id plus target_type='profile';
- drops the two legacy push-only insert triggers to remove the old payload path and prevent duplicate enqueues.

This is not a deployment approval. The source migration is absent from live history and has not been applied. No migration or trigger was changed. Keep it pending until the full migration version/order reconciliation is complete and the new trigger path passes isolated two-account push-delivery, preference-disable, blocked-user, event-deduplication and route-navigation tests. Production remains read-only.

## 10 December 2026 — Registration rate-limit partial source recovery

The prior-session Library artifact `Pasted text(3).txt` was located again and read. Its full 2,777-character definition for `public.nexo_check_registration_availability(text,text,text)` matches the current live `pg_get_functiondef` exactly after CRLF/LF newline normalization.

A new exact-pattern scan of all 112 live migration statements found zero definitions for `CREATE TABLE public.nexo_registration_check_limits` and zero definitions for `CREATE OR REPLACE FUNCTION public.nexo_check_registration_availability`. This confirms the previous finding that the table's original creation migration/source is missing from the migration inventory. The current table schema is exactly three columns (`ip_hash` PK, `window_started_at timestamptz default now()`, `request_count integer default 0`), RLS enabled, no policies, only the PK index, and no direct anon/authenticated grants. The function is SECURITY DEFINER with empty search_path and service_role/postgres-only EXECUTE. No registration cleanup cron exists. Two rows remain in the table; both windows are expired and older than one day. No row contents or hashes were read.

This is partial source recovery for the RPC body. It does not identify the original table-creation statement, version/name, deployment order or any additional side effects. Do not synthesize an original migration, modify live history, execute DDL or delete the stale rows. Keep bounded stale-hash cleanup as a future forward migration after linked CLI reconciliation and non-production replay.

## Codespaces CLI audit workspace configuration

This section records a historical, retired workflow. The former helper and its remote migration-fetch/list commands are no longer present in the repository. Do not recreate the helper, configure its former Codespaces secret, or run any command against the retired project. Historical command examples below are archival evidence only.

## 10 December 2026 — IPv4-compatible Supabase migration audit connection

- The owner's latest Codespaces run passed the CLI bootstrap and temporary config.jsonc setup, then Supabase reported that the Codespaces network does not support IPv6. The read-only fetch could not connect using the project reference's direct database endpoint; no migration SQL was fetched and no database change occurred.
- Historical note: the former helper once accepted `NEXO_SUPABASE_DB_URL` to connect to the retired production project. That helper has been deleted; this variable must not be configured or reused.
- Do not add the former project's Session Pooler URL as a Codespaces secret. The old Opu connection has been disconnected; the current Supabase account should expose only the new NEXO project.
- Any future database audit must explicitly target the current production project `jkulhszqwgfuyqnqhnes` or an approved disposable non-production project. Validate the target before connecting; do not reuse the retired helper or old credentials.

## 10 December 2026 — Live migration SQL byte-integrity comparison

- Bypassed the Codespaces IPv6 limitation without changing the audit script or production: used the connected Supabase integration for a read-only SELECT against `supabase_migrations.schema_migrations` and GitHub's read-only contents API for tracked migration blob metadata.
- The live ledger returned 112 rows, each with exactly one stored SQL statement. All 112 rows map to a tracked migration source through `docs/MIGRATION_RECONCILIATION.csv`; the two tracked-only migrations remain outside the live ledger and there are no live-only rows.
- Computed each live statement's Git blob SHA-1 using the canonical `blob <UTF-8-byte-length>\0<statement-bytes>` encoding and compared it with the GitHub blob SHA for its mapped tracked SQL file. Result: **69 exact byte matches; 43 byte mismatches**.
- Breakdown: of 36 migrations whose tracked filename version/name exactly matches the live ledger, 17 are byte-exact and 19 differ. Of 76 filename version/name drifts, 52 are byte-exact and 24 differ. Every live row has one statement; no tracked source was missing.
- The 43 byte mismatches are not automatically semantic SQL changes. Initial spot-checks include comment-only and final-newline differences as well as substantive source-length/content differences. Review each source diff before restoring or editing any migration. Do not overwrite sources blindly, rename migrations, repair the ledger or replay SQL as part of this audit.
- Per-migration hashes, byte lengths, filename status and exact-match flags are recorded in `docs/MIGRATION_SQL_BLOB_AUDIT.csv` (commit `a6d59a2c1999632a432b29f0780629e542c578e3`). This operation executed SELECT only; no schema, data, ACL, cron or migration-ledger changes were made.

## 10 December 2026 — SQL lexical-token equivalence review completed

- Reviewed all 43 byte-mismatched live/tracked source pairs in batches against their live `statements[1]` payloads. A second lexical comparison strips SQL line/block comments, ignores insignificant whitespace, preserves quoted string values and quoted identifiers, tokenizes operators/punctuation, and applies PostgreSQL's case-folding behavior for unquoted identifiers.
- Result: **43/43 byte-mismatched pairs have identical SQL token streams**. Together with the 69 byte-exact pairs, all **112/112 applied migrations have token-equivalent tracked SQL sources**. No executable SQL-token discrepancy was detected in the mapped sources.
- This is a source-integrity check, not a PostgreSQL parser/type-check or a runtime test. It does not authorize replaying any migration. Keep the 43 tracked files unchanged; their raw-byte differences are comments/formatting/whitespace and should not be “recovered” by replacing source text.
- Content provenance is therefore reconciled at token level. Remaining migration work is filename/version alignment and the four duplicate-prefix groups, while retaining the two tracked-only migrations as pending and preserving the unresolved deployment provenance of `posts_foundation`.

## 10 December 2026 — Tracked-only migration provenance and filename-alignment plan

- Completed a fresh read-only production catalog/history review. The connected Supabase account exposes one project (NEXO, ACTIVE_HEALTHY) and zero development branches. No non-production replay target is currently available; no new branch/project was created.
- `20261201120000_posts_foundation.sql`: Git path history shows its only introduction commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. A precise regex scan of all 112 live migration statements found zero base CREATE TABLE statements for `public.posts`, `public.post_reactions`, or `public.post_comments`, and zero definitions for `nexo_posts_create` or `nexo_posts_get_feed`. Those tables and RPCs exist in production, but their original migration/deployment provenance is not in the current ledger. The first ledger migration, `20261201102602_nexo_posts_comments_read.sql`, references posts and comments before the tracked foundation's 12:00 filename prefix. Live tables contain later extensions and aggregate counts are 7 posts, 11 reactions and 6 comments; all three tables have RLS enabled, zero policies and no direct anon/authenticated table privileges. Do not replay, renumber or mark the foundation applied. The live legacy feed RPC remains authenticated-executable SECURITY DEFINER without shared profile-lock/block visibility checks; record as a separate forward-fix item after provenance/replay gates.
- `20261207090000_nexo_friend_request_group_invitation_push.sql`: Git history shows initial addition on 7 December 03:23:09 UTC, accepted-friend route update at 03:23:42 UTC and legacy trigger cleanup at 16:49:50 UTC. It is absent from the 112-row ledger. The live inbox triggers for new friend requests and group invitations do not enqueue FCM; the old push-only triggers remain enabled on both tables. The acceptance trigger already enqueues but retains legacy route metadata. The integer-priority notification writer overload, active-device enqueue function and event-id deduplication index exist. Legacy push-only trigger functions have no direct anon/authenticated EXECUTE. Keep this migration pending for isolated two-account preference/block/deduplication/navigation tests; when ready, generate a new timestamp after the live ledger maximum rather than treating the 7 December prefix as applied history.
- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.

## 10 December 2026 — Posts-foundation dependency-window clarification

The 10:26 live migration creates the PL/pgSQL comment-reader that refers to posts/comments, but does not alter those base tables. A read-only scan shows the first live migration that actually alters a base post table is 16:06 (`20261201160600 / nexo_posts_media_attachments`). The tracked foundation file's 12:00 prefix lies between them, so it is a plausible location in the historical sequence. This does not prove the foundation was executed or registered outside the migration ledger. Its deployment event remains unresolved; do not replay or mark it applied based on timestamp fit alone.

## 13 December 2026 — Supabase CLI fetched-source lexical comparison

A fresh read-only audit was run in Codespaces against production project `ruerfdxpbywfyqtgzopi` using Supabase CLI **3.6.0** and the shared Session Pooler.

### Fetch and inventory results

- Remote migration SQL fetched: **112 / 112**.
- Reconciliation CSV live mappings: **112 / 112**.
- Missing fetched files: **0**.
- Missing tracked source files: **0**.
- CLI byte-for-byte matches: **0 / 112**.

The zero byte-match result is expected from the CLI fetch representation and is not, by itself, source drift. CLI 3.6.0 reconstructs each fetched file from the recorded `statements` array by joining statements with `";\\n"` and appending a final `";\\n"`. Representative fetched files showed one additional terminal semicolon and formatting/comment differences compared with repository sources.

### Normalized lexical comparison

A separate read-only Python comparison tokenized each migration, including dollar-quoted function bodies, while preserving string literals, quoted identifiers, SQL operators and comment hints. It ignored whitespace and ordinary SQL comments, normalized unquoted word case, and removed exactly one duplicate terminal semicolon token from each fetched CLI representation when the final two tokens were semicolons. The `pg-delta: transaction=false` directive was checked independently.

| Check | Result |
|---|---:|
| Migrations compared | 112 |
| CLI reconstructed byte matches | 0 |
| Expected duplicate terminal semicolon removed | 112 |
| Normalized SQL-token matches | **112** |
| Normalized SQL-token mismatches | **0** |
| Transaction-directive mismatches | **0** |

**Interpretation:** the current fetched statement representations and the 112 mapped tracked sources have matching tokens under this normalizer. This resolves the earlier apparent source drift caused by CLI reconstruction and formatting/comments. The custom lexer is not a PostgreSQL parser and this comparison is not a formal proof of semantic equivalence, successful replay, migration deployment order, or the correctness of current production objects.

The audit used only remote history fetch/list and local file reads. No production SQL was replayed; no migration was repaired or pushed; no production DDL, data, grant, cron job or ledger row was changed. Temporary evidence was preserved in the Codespaces workspace at the time of the run under `/tmp/nexo-migration-audit.yDobUr`; the path is ephemeral and should not be treated as a permanent artifact.

## 13 December 2026 — Reproducible token-comparison tooling added

The manual lexical comparison described above has now been converted into a reusable, standard-library-only tool:

- `ci/compare_migration_sql_tokens.py` compares all mapped local/fetched migration pairs and writes `normalized-token-comparison.csv` plus `normalized-token-comparison.json`.
- `ci/test_migration_sql_token_compare.py` contains 17 unit cases for whitespace/comments, identifier and literal preservation, dollar-quoted bodies, escape/Unicode strings, SQL operators and hints, nested comments, transaction directives and the one-semicolon normalization rule, plus inventory/evidence output.
- The read-only CLI audit helper runs the unit suite and the inventory comparison after fetching the live migration files. The Codespaces builder, Android CI source checks and isolated native PostgreSQL runner also run the unit suite.

**Historical verification note:** The 13 December comparator's original verification procedure referenced a now-retired Codespaces helper and Session Pooler secret. That connection workflow has been removed and must not be rerun. The recorded historical 112/112 comparison remains an archival result, not permission to reconnect to the retired project.

## 15 December 2026 — New comparator execution result

The owner ran the checked-in comparator through the read-only Codespaces audit helper. The comparator's 17 unit tests passed. The CLI fetched 112/112 remote SQL files and mapped 112/112 repository sources. The new normalized comparator returned **98 token matches and 14 token mismatches**, with zero transaction-directive mismatches and zero missing local/fetched sources. It wrote `normalized-token-comparison.csv` and `normalized-token-comparison.json` under `/tmp/nexo-migration-audit.VPXsqV`, then exited nonzero as designed.

This does not overturn or reproduce the earlier manual 112/112 lexical comparison: it demonstrates that the newly implemented lexer has 14 differences from that manual result which need examination. The CSV includes the first differing token index and token pair for every mismatch. Inspect those exact rows first. Do not relax the comparison or call the source gate passed until each mismatch is understood and the corrected tool is rerun against the complete 112-file fetched set. The run remained read-only and did not alter production.

## 15 December 2026 — Checked-in comparator passes full live-history audit

The owner reran the corrected read-only Codespaces audit after fixing the DO-block language-default regression:

- Comparator regression suite: **21 tests passed** (the audit runs this suite before the remote fetch/comparison and would stop on any test failure).
- Supabase CLI-fetched production migration files: **112 / 112**.
- Reconciliation CSV live mappings and tracked sources: **112 / 112**.
- Normalized SQL-token comparison: **112 / 112 matched; 0 mismatches**.
- CLI duplicate terminal semicolons normalized: **112**.
- The audit completed with the explicit result: `Migration SQL token comparison: PASS (112/112 matched; 112 CLI duplicate terminal semicolons normalized).`

This supersedes the preceding 15 December entry that recorded 98 matches and 14 mismatches. The correction was confined to the comparison tool: formatting and ordinary comments in executable dollar-quoted function/DO bodies are normalized as SQL code, while SQL string literals, quoted identifiers, operators, optimizer hints, and non-code dollar-quoted literals remain significant. Both bare `DO $$...$$` and explicit `DO LANGUAGE plpgsql $$...$$` forms are handled with PostgreSQL's default language preserved; explicitly different languages are not normalized to the default.

The audit is still a conservative lexical comparison, not a PostgreSQL parser, semantic-equivalence proof, fresh replay or verification of current database objects. It used read-only migration fetch/list and local comparison. The audit output confirms **no database mutation command was run**. No migration repair, push, replay, production DDL, ledger update, data write or APK build occurred.

**Next gate:** proceed with Compose instrumentation/emulator validation on the current `main` source. Keep the production migration no-write boundary. The two tracked-only SQL sources remain unapplied, and deployment ordering/replayability remains unresolved.

## 21 December 2026 — Legacy offset feed privacy forward-fix prepared

- Confirmed the legacy authenticated `public.nexo_posts_get_feed(integer,integer)` implementation originated in the tracked-only `posts_foundation` source and is still callable, although the current Home UI uses the cursor feed.
- The old RPC's original query applies its own basic public/friends/followers predicate and returns profile name, username and photo fields without the later shared visibility helper. It therefore bypasses the later profile-lock and mutual-block protections and does not recursively enforce visibility of shared originals.
- Added `20261221100000_nexo_legacy_feed_privacy_hardening.sql` as a forward-only replacement. It preserves the existing 11-column response contract, argument defaults, clamped limit/offset behavior, SECURITY DEFINER mode, empty search_path and authenticated-only EXECUTE grant. It uses `nexo_posts_can_view_post(p.id)` and the existing profile-discovery flags.
- Added eight source-contract tests in `ci/test_legacy_feed_privacy_migration.py`; all eleven passed in a temporary local fixture, including dependency checks for the shared visibility/profile-lock helpers and the existing two-account profile-lock/block assertions. The existing `supabase/tests/social_messaging_integration_test.ts` includes two-account legacy-feed assertions for profile lock and block behavior.
- Added the candidate as a third tracked-only row in the reconciliation CSV and filename-alignment plan. The applied ledger remains 112 rows; this candidate has no live version/name mapping and must not be counted as applied.
- Added the test to the offline publisher-check workflow and Codespaces verification script. Backend migration/test changes are now excluded from the Android APK push workflow so they do not automatically request an APK build.
- **Gate:** static source checks only. No PostgreSQL parse, full replay, two-account execution, production migration, APK build or publication occurred. Keep this migration unapplied until a disposable non-production baseline and two-account acceptance pass. The posts-foundation provenance blocker remains unresolved.

## 21 December 2026 — Current tracked-only inventory reconciliation

A later repository inventory supersedes the earlier 114-file / two-tracked-only snapshots in this document:

- Current `main` contains **115 SQL migration sources** and **115 reconciliation CSV rows**.
- **112** sources map one-to-one to the 112 live migration identities; **3** remain deliberately tracked-only: `20261201120000_posts_foundation.sql`, `20261207090000_nexo_friend_request_group_invitation_push.sql`, and `20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
- All **115** tracked filename prefixes are unique. The 112 mapped filenames reproduce the reconciled live migration order; the three held candidates are excluded from that applied-order calculation.
- The third candidate is a forward-only compatibility/privacy fix. Its presence in Git does not mean it is applied. The two original tracked-only sources also remain absent from the ledger.
- The posts-foundation provenance finding is unchanged: its introduction commit and plausible 12:00 sequence slot are known, but no authoritative deployment event or ledger statement proves it ran. Keep it held; do not replay, renumber, mark applied, or invent a baseline.

Earlier 114/2 and 113/2 counts above are retained as dated audit snapshots, not current inventory. No production migration or database operation was performed by this reconciliation.

# Source: docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md

# NEXO migration filename alignment plan

**Prepared:** 10 December 2026  
**Status:** The 76 mapped filename changes were applied atomically on `main`; all 112 mapped source blobs were preserved. The original two tracked-only migrations remain held out; a third forward-only legacy-feed privacy candidate is now held separately. Full migration replay and production deployment remain blocked.  
**Scope:** Repository path alignment and read-only source verification only. No production Supabase state was changed.

## Verified input

- Live Supabase ledger: 112 rows.
- Tracked migration directory: 115 SQL files.
- Every live row maps to one tracked source. There are 36 exact filename/version/name matches and 76 filename identity mismatches.
- The separate SQL integrity audit confirms 69 byte-exact source matches and 43 byte-different but token-equivalent sources. The proposed rename operation must preserve each file's Git blob bytes.
- The 112 live versions are unique. The exact proposed target paths in `MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` are unique and conflict with no unrelated existing migration filename.

## Proposed mapped-file alignment

Target convention: `<live_version>_<live_name>.sql`.

| Action | Count |
|---|---:|
| Already exact; no rename | 36 |
| Rename 14-digit prefix only | 59 |
| Rename prefix and filename suffix | 17 |
| Total mapped to live ledger | 112 |
| Unmapped tracked files held unchanged | 3 |

The 76 renames eliminate the four duplicate-prefix groups because each target uses its unique live ledger version. Sorting the 112 aligned files by their 14-digit prefix will then reproduce the live ledger order exactly. The row-by-row current and target paths are in `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv`.

Supabase's [migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list) says only migration timestamps are compared to identify local/remote differences. The proposed convention aligns both version and name for audit clarity, but the timestamp prefix is the identity used by that command.

## Tracked-only sources — do not include in the applied-history rename batch

### `20261201120000_posts_foundation.sql`

- Git history shows it was added in commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC.
- No one of the 112 live migration statements contains the base CREATE TABLE DDL for `public.posts`, `public.post_reactions`, or `public.post_comments`, or the foundation `nexo_posts_create` / `nexo_posts_get_feed` creation statements.
- The live tables nevertheless exist, contain data, have RLS enabled, no table policies and no direct anon/authenticated table privileges. Their schema includes later additions such as `posts.shared_post_id` and `post_comments.parent_comment_id`.
- Crucially, the first recorded migration `20261201102602_nexo_posts_comments_read.sql` creates a comment-read function that joins `public.post_comments` to `public.posts`. The tracked foundation file's prefix is 12:00, later than that dependent migration. The existing evidence does not establish when or how the tables and foundation RPCs first entered production.
- **Decision:** retain the source and its current path; do not assign it a guessed live version, insert a ledger row, replay it, or fold it into an invented baseline. A clean replay of the 112 recorded migrations is not yet proven reproducible. Recover the pre-ledger baseline/deployment artifact before declaring migration history replayable.

### `20261207090000_nexo_friend_request_group_invitation_push.sql`

- Git history shows this source was added on 7 December and subsequently amended to add accepted-friend route normalization and remove two legacy push-only triggers.
- It is absent from the live ledger. Current production still has the old push-only insert triggers enabled on both `friend_requests` and `group_invitations`; the current friend-request and group-invitation inbox trigger functions do not enqueue device pushes. The acceptance notification function still uses legacy route metadata.
- The integer-priority overload of `nexo_notifications_record`, the active-device push enqueue function and the event-id queue deduplication index exist. The legacy push-only trigger functions remain non-callable directly by anon/authenticated roles.
- **Decision:** keep it as an unapplied candidate. Do not rename it into the applied history or run it in production. Validate it on an isolated non-production environment with two accounts, notification preferences, blocked-user cases, queue deduplication, acceptance routing and group navigation. When approved, generate a fresh migration timestamp after the current ledger maximum and carry forward the reviewed SQL; do not rely on the stale 7 December prefix.

## Remaining gates before any full baseline replay or migration deployment

1. Recover authoritative deployment evidence proving whether `posts_foundation` was executed in the candidate 12:00 slot (between the 10:26 comment-reader function migration and the 16:06 media-attachment ALTER migration), or whether the base schema predated this ledger snapshot. If provenance cannot be recovered, design and validate a separate non-production bootstrap/baseline without changing production. Do not fabricate a production ledger row or baseline from the current schema.
2. Prepare a complete, isolated, disposable PostgreSQL baseline and verify all applicable migrations in order. The narrow friend/group push fixture documented below is not a replay of the 112 recorded migrations and does not resolve `posts_foundation`.
3. Keep all tracked-only sources out of the applied ledger. The `posts_foundation` source must not be replayed until its baseline provenance is explained. The friend/group push candidate has passed a narrow isolated PostgreSQL trigger test, but real non-production account/device acceptance is still required; if approved later, give the reviewed SQL a fresh timestamp after the live ledger maximum.
4. The 76 path-only renames are already applied and the mapped filename/version/name guards plus read-only CLI source comparison have passed; do not repeat or reverse that alignment as part of a database change.
5. The 13 Dec read-only CLI fetch retrieved 112/112 migration SQL files; its normalized SQL-token comparison matched 112/112 mapped tracked files with zero token mismatches and zero `pg-delta: transaction=false` mismatches. This is source evidence, not a PostgreSQL parse or replay result.
6. Do not use `migration repair`, `db push`, `db reset --linked`, production DDL or production replay as part of alignment. A read-only list result is not a replay test.

## Current disposition

- **Filename plan:** complete; all 76 mapped paths were aligned to the live `<version>_<name>.sql` identities in one atomic `main` commit. The 112 mapped SQL blob IDs were unchanged.
- **Read-only source comparison:** Supabase CLI 3.6.0 fetched all 112 live SQL records. CLI-reconstructed bytes differed in formatting/terminal delimiters, but the independent normalized SQL-token comparison matched **112/112**, with zero token or transaction-directive mismatches. This is lexical comparison, not PostgreSQL parsing or replay proof.
- **Three source-only migrations:** `posts_foundation`, friend/group push, and legacy-feed privacy hardening remain absent from the production migration ledger. None was marked applied or deployed.
- **Production migration ledger/schema:** unchanged by repository path alignment, source fetch and local tests.
- **Replayability:** still blocked by unresolved posts baseline provenance and the absence of a verified full ordered local replay.
- **Friend/group push:** narrow local PostgreSQL trigger integration passed on 13 Dec; dedicated non-production Supabase accounts/devices and actual FCM delivery remain pending.

## 10 December 2026 — Posts dependency-window refinement

A focused scan of all recorded statements that reference `public.posts`, `public.post_reactions` or `public.post_comments` found:
- `20261201102602 / nexo_posts_comments_read` first creates the comment-reader function and refers to the base posts/comments tables in its PL/pgSQL query.
- `20261201160600 / nexo_posts_media_attachments` is the first live migration whose statement actually alters one of the base post tables.
- The tracked `20261201120000_posts_foundation.sql` timestamp lies between those two live versions. This is a plausible place in the sequence for the missing foundation source, but does not prove it was deployed then or registered in a non-ledger way.

The required evidence is therefore the original application/deployment event for the 12:00 source (or confirmation that the base schema predates the current ledger snapshot). The migration remains tracked-only and is not renamed, replayed or marked applied.

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.

## 10 December 2026 — Post-alignment remote identity verification

- Owner-run Codespaces validation passed: 13 reconciliation-guard tests; historical static inventory reported 114 tracked SQL files, 114 CSV rows, 112 mapped/exact, zero mismatches and two tracked-only rows. The current inventory now also includes the separately held legacy-feed privacy candidate.
- A fresh read-only migration listing from the connected NEXO project returned 112 applied migration identities. The complete remote (version, name) set matches the 112 mapped rows in docs/MIGRATION_RECONCILIATION.csv: 112 exact pairs, zero missing, zero extra, no duplicate remote versions. Every mapped path is <live_version>_<live_name>.sql.
- The two tracked-only sources remain absent from remote history: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql. This confirms current ledger identity only; it does not prove the historical execution event for the posts foundation or authorize deployment of either file.
- No database writes or production changes were performed. Continue source provenance and isolated-test planning; keep push, migration repair, linked reset and replay blocked until an isolated non-production target is available.
## 10 December 2026 — Detailed source and live-trigger review

- The live database has three inbox-event trigger bindings that predate the pending push file: friend-request insert, friend-request accepted-status update, and group-invitation insert. The earlier tracked notification-center migration creates those trigger bindings. The pending file does not create new triggers; it replaces the bound SECURITY DEFINER functions.
- The live database still has the legacy push-only insert triggers for friend requests and group invitations. The current inbox handlers for those two event types do not call the enqueue helper; the acceptance handler does. The pending source adds enqueue calls after successful central-writer insertion and drops the two legacy push-only triggers, consolidating the path and avoiding duplicate pushes.
- Read-only catalog inspection confirms the integer and smallint priority overloads of `nexo_notifications_record`, plus `nexo_push_enqueue_to_active_devices`, are present. The helper functions are SECURITY DEFINER, use an empty search_path and deny direct anon/authenticated EXECUTE. No missing trigger binding or missing dependency was found for this source.
- The posts foundation source uses `CREATE TABLE IF NOT EXISTS` and older `CREATE OR REPLACE` RPCs. Since production tables have since been extended and the base feed definition lacks later profile-lock/block enforcement, a late replay could revert behavior without reconciling existing tables. Historical execution remains unresolved; do not replay or mark it applied.
- These findings remain read-only/static. The friend/group push change still needs an isolated two-account run for preference gates, inactive/self/blocked actors, acceptance and invitation routes, deduplication and exactly-once queueing before it can be deployed.

## 13 December 2026 — Isolated friend/group push PostgreSQL runtime result

The owner ran `bash ci/run_friend_group_push_native_postgres.sh` successfully in Codespaces. The runner safety/source-extraction suite passed 14/14, the friend/group push source-contract suite passed 20/20, and the pending candidate migration applied to a fresh disposable local PostgreSQL database. All 12 runtime assertion groups passed, covering notification and push-queue behavior for friend requests, accepted requests and group invitations; preference and pending-state suppression; bidirectional block, inactive-account and self-event suppression; active-device fan-out and per-device deduplication; existing inbox-trigger binding preservation and legacy push-trigger removal; internal function privileges/search paths; and the empty Vault/no-outbound-HTTP boundary. The local native stack was destroyed after the run.

This fixture uses synthetic profile rows, an empty local Vault and an intercepted local HTTP helper. It is not a Supabase Auth test, full historical migration replay, FCM dispatch, Android notification receipt or production deployment. A subsequent source update adds a repeated-already-accepted status-update regression; rerun the native PostgreSQL harness on that newer commit before recording that additional case as passed.

### `20261221100000_nexo_legacy_feed_privacy_hardening.sql`

- This new forward-only candidate replaces the deprecated authenticated `nexo_posts_get_feed(integer,integer)` implementation while preserving its 11-column return contract, parameter defaults, clamped pagination behavior, SECURITY DEFINER mode, empty search path and authenticated-only EXECUTE grant.
- The replacement delegates post visibility to `nexo_posts_can_view_post(p.id)`, which incorporates the shared audience, mutual-block, profile-lock, active-author and recursive-share boundary. It also restores name, username and profile-photo discovery filtering from `profile_privacy`.
- Eleven Python source-contract tests passed locally in a temporary fixture, including guards for the shared audience/block/share helper, profile-lock hardening, and the existing two-account profile-lock/block assertions. This is not PostgreSQL parsing, migration replay or two-account runtime acceptance.
- **Decision:** keep this source-only candidate unapplied. The original posts foundation provenance remains unresolved, no disposable full migration replay target is currently available, and the existing social integration test must be run against a dedicated non-production project after a safe baseline exists. Never apply this migration to production as a shortcut.

## 21 December 2026 — Fresh replay dependency implications

The posts-foundation gap is a concrete clean-replay dependency, not only an unexplained history discrepancy. The first recorded posts-dependent migration, `20261201102602_nexo_posts_comments_read.sql`, references `public.posts` and `public.post_comments` before the held foundation source's 12:00 filename prefix. The later `20261205100949_nexo_post_background_styles.sql` also calls `public.nexo_posts_create(text,text)`, a foundation RPC not defined by the 112 mapped migration sources. Thus replaying only the 112 files from an empty database is not expected to work without a pre-history prerequisite.

A safe local test may use a separately named, disposable bootstrap prerequisite derived from the foundation's required base schema and RPC dependencies, followed by the 112 mapped migrations in exact live order. Such a bootstrap must not be inserted into the migration ledger, treated as proof of historical production deployment, or connected to production. The old foundation feed RPC must be replaced by the held legacy-feed privacy forward-fix before any feed acceptance tests are considered complete. The friend/group candidate remains a separate post-history acceptance phase.

This is a design conclusion from source dependencies, not an executed replay. Full dependency enumeration, native-stack Auth prerequisite verification, and bootstrap implementation remain open.

## 21 December 2026 — Posts foundation dependency inventory

The separate [posts-foundation bootstrap dependency inventory](POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md) records the three base table definitions, five foundation RPCs, their columns and social-graph dependencies, indexes, constraints, RLS and ACL behavior, and later mapped migration overlays. It confirms that the first mapped consumer is not self-contained: the comment-reader function also depends on profiles, friendships, user_follows, `auth.uid()`, and the Supabase roles. The SQL-language foundation feed RPC requires its referenced profile/social-graph relations to exist when it is created. The media migration later adds Storage schema/function prerequisites.

The combined native runner excludes the Auth service. Whether the native database image still initializes `auth.users`, `auth.uid()`, the expected roles, Storage objects and extensions remains **unverified** until an actual disposable stack can be inspected. Source fixtures that create an Auth shim are not evidence of the native image contract. No bootstrap SQL has been created and no replay was run. Keep `posts_foundation` held and never create a synthetic migration-ledger row.

A follow-up repository search also surfaced no authoritative mapped base-table CREATE statement for `profiles`, `friendships`, or `user_follows`; this is not proof of absence until all 112 mapped sources and earlier schema history are scanned. Treat these as unresolved pre-history prerequisites and expand the disposable baseline design accordingly. Do not create bootstrap SQL until their source/order is established.

## 21 December 2026 — Missing pre-history schema baseline

The tracked Supabase tree contains functions, migrations and tests only; there is no checked-in `seed.sql`, `config.toml`, or schema-baseline directory. `docs/BACKEND_MIGRATION_PLAN.md` explicitly records that the original base DDL is missing. The focused legacy-feed SQL fixture supplies simplified synthetic profiles, friendships, follows, privacy and posts tables solely for its narrow assertions; it is not authoritative provenance and cannot bootstrap the 112-migration history. The first mapped posts-comment reader already consumes the social/profile relations, while the media migration requires Supabase Storage objects. Full replay bootstrap is blocked until an authoritative schema-only baseline is recovered or a limited synthetic baseline is explicitly defined as such. No production query/export/change was performed.

The current candidate artifacts were checked and rejected as substitutes for the missing original base DDL. The two SQL fixtures are narrow synthetic acceptance fixtures; the Appwrite profile slice is explicitly derived from Android models, the minimal push fixture, and audit notes; and the database-access review is a catalog/security summary rather than a complete schema export. In particular, the friend/group fixture's four-column profile and the legacy-feed fixture's simplified relationships cannot establish the original profile/friendship/follow DDL or Auth foreign-key contract. Keep the full replay/bootstrap gate closed until an authoritative schema-only artifact is available or a limited synthetic baseline is separately scoped and labeled.

Read-only inventory of the complete current Git tree (481 entries, non-truncated) found no tracked PostgreSQL schema dump, backup archive, seed baseline, or schema-only SQL. The only schema JSON files are Appwrite target-provider snapshots and are not authoritative Supabase DDL. The repository's GitHub Actions artifact collection is empty and its Releases collection is empty. A source search found no `pg_dump` workflow. This proves only that no such artifact is currently discoverable in the repository tree, current Actions artifacts, or Releases; it does not establish whether a copy exists in an external backup provider or managed backup facility. No production DB access/export and no external storage enumeration occurred.

# Source: docs/NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md

# NEXO News Feed migration provenance reconciliation

**Reviewed:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android`, branch `main`  
**Supabase destination:** `jkulhszqwgfuyqnqhnes`  
**Scope:** posts foundation, Dec 3–5 feed/repost/preferences/cursor migrations, and Dec 26 transfer/baseline sequence  
**Safety:** read-only catalog and migration-ledger inspection; no live schema, data, Storage, ACL, or ledger changes

## Executive result

The earlier `docs/POSTS_FOUNDATION_PROVENANCE.md` statement that `20261201120000_posts_foundation` was absent from the destination ledger is stale. The current destination migration ledger contains `20261201120000 / posts_foundation`, and the internal `supabase_migrations.schema_migrations` row contains 28 statements (8,618 total statement characters). The repository provenance matrix also classifies this exact version/name as `LIVE_MAPPED`.

The Dec 3–5 feed migrations are different: their individual versions are not present in the destination migration ledger, and `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` currently marks them `PRE_TRANSFER_UNMAPPED`. The Dec 26 transfer sequence does, however, contain a consolidated object-level schema/function snapshot that can be mapped to the live News Feed catalog. This establishes the current object transfer path, but it does **not** prove that each original Dec 3–5 migration was separately applied or that its exact historical SQL bytes are represented in the transfer snapshot.

**P0-1 outcome:** object-level transfer mapping established for the core feed; original per-migration Dec 3–5 lineage and byte-for-byte historical equivalence remain unresolved. Do not replay Dec 3–5 migrations.

## 1. Migration-ledger facts

Read-only `list_migrations` and catalog checks returned these relevant ledger identities:

| Destination version | Ledger name | Source/role | Evidence |
|---|---|---|---|
| `20261201120000` | `posts_foundation` | Initial posts/reactions/comments base | Live ledger row; 28 stored statements; 8,618 statement characters |
| `20261226114737` | `nexo_transfer_schema_tables` | Consolidated table definitions | Stored transfer SQL contains CREATE TABLE definitions for posts, reactions, comments, attachments, background styles, and feed preference tables |
| `20261226114841` | `nexo_transfer_constraints_local` | Local table constraints | Present in destination ledger |
| `20261226114844` | `nexo_transfer_constraints_fk` | Foreign-key constraints | Present in destination ledger |
| `20261226114913` | `nexo_transfer_indexes_1` | Consolidated indexes | Present in destination ledger |
| `20261226115055` | `nexo_transfer_functions_v2_1` | Consolidated function definitions | Stored transfer SQL contains current feed RPC definitions |
| `20261226115113` | `nexo_transfer_triggers` | Trigger definitions | Present in destination ledger |
| `20261226115125` | `nexo_transfer_rls_enable` | RLS enablement | Present in destination ledger |
| `20261226115128` | `nexo_transfer_policies` | Policy snapshot | Present in destination ledger |
| `20261226115521` | `nexo_transfer_data_posts` | Posts data-transfer stage | Stored statement is a data-transfer statement, not the source DDL |
| `20261226115526` | `nexo_transfer_data_post_reactions` | Reaction data-transfer stage | Stored statement is a data-transfer statement |
| `20261226115532` | `nexo_transfer_data_post_comments` | Comment data-transfer stage | Stored statement is a data-transfer statement |
| `20261226115543` | `nexo_transfer_data_post_attachments` | Attachment data-transfer stage | Present in destination ledger |
| `20261226115654` | `nexo_transfer_data_post_background_styles` | Background-style data-transfer stage | Present in destination ledger |

The tracked Dec 26 transfer SQL files are intentionally no-op synchronization placeholders. They are not the SQL payloads stored in the destination migration ledger. The destination's stored migration statements—not the placeholder file bodies—were therefore used for this object mapping. No row contents, credentials, or user-generated post text were read.

## 2. Dec 3–5 source-to-transfer object map

| Original tracked source | Feed objects/features represented in the current destination | Dec 26 transfer representation | Mapping status |
|---|---|---|---|
| `20261203164215_nexo_post_shares.sql` | `nexo_posts_can_view_post(uuid)`, share-related message/post linkage | `functions_v2_1`; table definitions/constraints in transfer schema/constraint stages | Object-level mapped; original per-file ledger lineage unresolved |
| `20261203164635_nexo_feed_reposts.sql` | Shared-post visibility and repost/feed RPC foundations | `functions_v2_1`; `posts.shared_post_id` in `schema_tables`; constraints/indexes in transfer stages | Object-level mapped; exact historical migration application not proven |
| `20261203165034_nexo_repost_interaction_authorization.sql` | Expected shared-visibility authorization for `nexo_posts_add_comment`, `nexo_posts_toggle_reaction`, and the internal comments reader | The live internal comments reader uses the shared helper, but the live add-comment/reaction RPCs still contain the older direct audience predicates; the Dec 26 `functions_v2_1` snapshot preserves those older bodies | **PARTIAL / MISMATCH** — the expected mutation hardening is not represented in the current live definitions; see the P1 correction candidate below |
| `20261203180703_nexo_transparent_for_you_recommendations.sql` | Recommended feed base and recommendation metadata | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203181117_nexo_feed_preferences_favorites.sql` | `feed_member_favorites`, `feed_post_feedback`, `feed_member_snoozes`; favorite/feedback/snooze/reset RPCs | Tables in `schema_tables`; functions in `functions_v2_1`; RLS/ACL stages | Object-level mapped; exact historical migration application not proven |
| `20261203181528_nexo_feed_preferences_apply_all_scopes.sql` | Scoped/recommended feed wrappers and hidden/snoozed filtering | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203182102_nexo_posts_get_feed_favorites.sql` | Favorites feed RPC | `functions_v2_1` | Object-level mapped; exact historical migration application not proven |
| `20261203185601_nexo_feed_preferences_filtered_pagination.sql` | Filtered feed pagination behavior | Consolidated function snapshot in `functions_v2_1` | Object-level mapping requires per-function historical comparison |
| `20261205100949_nexo_post_background_styles.sql` | `post_background_styles` | Table in `schema_tables`; data stage `20261226115654` | Object-level mapped |
| `20261205101554_nexo_nested_post_comment_replies.sql` | `post_comments.parent_comment_id` | Column appears in `schema_tables`; constraints stage | Object-level mapped |
| `20261205115834_20261205150000_nexo_post_comment_reactions.sql` | `post_comment_reactions` | Table/constraints/indexes transfer stages | Object-level mapped |
| `20261205123009_20261205170000_nexo_feed_cursor_pagination.sql` | `nexo_posts_get_feed_cursor` keyset pagination | `functions_v2_1` | Live function definition matches normalized whitespace form embedded in stored transfer SQL |
| `20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql` | `ranking_as_of` cursor snapshot, deterministic recommendation ordering | `functions_v2_1` | Live function definition matches normalized whitespace form embedded in stored transfer SQL |
| `20261205123349_20261205172000_nexo_feed_cursor_index.sql` | Feed cursor indexes | `indexes_1` | Object-level mapped; index-by-index historical source comparison remains open |

### Direct object-level checks

- The stored `20261226114737 / nexo_transfer_schema_tables` SQL contains `CREATE TABLE IF NOT EXISTS` definitions for `posts`, `post_reactions`, `post_comments`, `post_attachments`, `post_background_styles`, `feed_member_favorites`, `feed_post_feedback`, and `feed_member_snoozes`.
- The stored `20261226115055 / nexo_transfer_functions_v2_1` SQL contains the live definitions of `nexo_posts_can_view_post`, `nexo_posts_get_feed_cursor`, recommended/scoped feed base functions, and the favorite/feedback/snooze/reset RPCs.
- A normalized-whitespace catalog comparison found the current live definitions of those eight functions at positive offsets inside the stored `functions_v2_1` statement. This is evidence that the live function bodies are represented in the transfer snapshot, not proof of the original Dec 3–5 migration event.
- The live catalog confirms all nine inspected feed/post tables have RLS enabled and no direct `anon` or `authenticated` table grants. The current access boundary remains RPC-based.
- The live cursor RPC is SECURITY DEFINER with an empty search path, requires an active viewer profile, uses the shared post visibility helper, excludes mutual blocks, hidden posts and active snoozes, and supports the five current scopes.

## 3. Legacy feed privacy is a separate unresolved P0

The live `public.nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER and authenticated-executable, but its current body does not call `nexo_posts_can_view_post` and does not require an active viewer profile. It therefore remains a weaker alternate access path than the cursor RPC.

The existing forward-only candidate `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql` was amended to:
- preserve the legacy two-integer signature and eleven-column result;
- retain the empty search path, STABLE and SECURITY DEFINER execution context;
- return no rows for anonymous callers as before;
- reject authenticated callers whose profile is not active;
- delegate each returned post to `nexo_posts_can_view_post`, which enforces audience, reciprocal blocks, profile lock, active author and recursive shared-source visibility;
- retain authenticated EXECUTE while denying PUBLIC/anon.

The candidate remains **CODE ONLY / NOT APPLIED**. The local container available in this session has no PostgreSQL server/client or Supabase CLI, and no dedicated non-production database credentials/branch were available. Production was not used for synthetic writes or candidate application. The existing loopback-only native PostgreSQL runner remains the intended validation path.

## 4. P1 post-interaction visibility defect discovered during live audit

The live catalog definitions of `public.nexo_posts_add_comment(uuid,text)` and `public.nexo_posts_toggle_reaction(uuid,text)` still contain the original direct audience checks. Neither calls `public.nexo_posts_can_view_post(uuid)`; both omit the active-viewer profile check. This differs from the tracked `20261203165034_nexo_repost_interaction_authorization.sql` source, which delegates both mutations to the shared helper. The current live internal comments reader does use the shared helper, and the threaded comment cursor, comment reaction, comment update/delete, and background-style read paths inspected also delegate to it.

Added the forward-only candidate `supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql`. It preserves the two existing mutation signatures/results, SECURITY DEFINER + empty search_path context and authenticated ACL, while adding active-viewer enforcement and the shared visibility helper. Added synthetic profile-lock, mutual-block, hidden shared-source, active-viewer and reaction-toggle assertions to the loopback-only PostgreSQL fixture; the runner now applies both privacy candidates before assertions. The candidate is **CODE ONLY / NOT APPLIED** pending isolated PostgreSQL execution.

Added live-catalog assertions to `supabase/tests/security_invariants.sql` for the nine feed tables' RLS/no-direct-grant boundary, cursor RPC execution context and privacy filters, legacy offset RPC active-viewer/shared-visibility requirements, post mutation helper/active-viewer requirements, and shared helper block/profile-lock/repost recursion. The structure guard `ci/test_security_invariants_structure.py` now requires these assertions. The SQL invariant suite contains read-only catalog checks inside a transaction. It was executed against the live project after the new assertions were added. It failed at line 252 with `Legacy News Feed RPC does not enforce active viewer and shared post visibility`; all earlier checks in the block (including feed-table RLS/no-direct-grant and cursor RPC invariants) completed without raising. The block stopped before the post-mutation assertions. No DDL or DML was present in this test and no production schema/data change occurred. The interaction mutation invariant remains unverified by this run.

Extended `supabase/tests/social_messaging_integration_test.ts` to assert that a non-friend cannot comment or react to a public post from a profile-locked member and that a blocked account cannot comment or react to the author's public post. These are gated two-account checks and have not run.

The Android Home screen already implements guarded optimistic reaction/comment-count updates with rollback on failure or cancellation; the pure-state regression suite covers stale rollback protection and non-negative counts. The cursor row-to-next-cursor mapping was extracted into `NexoFeedCursorRow.toNextCursor(scope)` so the recommended feed's `next_cursor_ranked_at` value is explicitly preserved. Added JVM tests for the recommended ranking snapshot, chronological cursor mapping and missing cursor identity. These source/JVM tests still require a current Android CI run.

### P1 query, pagination and Android acceptance review

- The live cursor query uses a fixed `ranking_as_of` snapshot, stable relevance/favorite/feedback ordering with created-at/post-ID tie breakers, timestamp+ID keyset pagination for chronological scopes, `p_limit + 1` has-more detection, and visibility/blocks/hidden/snooze filters.
- Live index inventory includes the active-feed cursor index on `posts(created_at DESC,id DESC)`, post reaction `(post_id)`, active comment `(post_id,created_at)`, root/reply comment cursor indexes, viewer-leading preference primary keys, both friendship directions, and the reverse `user_blocks(blocked_id)` index.
- Android Home increments a request token on refresh, discards stale scope responses, de-duplicates appended pages by post ID, prevents concurrent load-more calls, and restores scroll position by loading cursor pages. It has explicit Refresh and inline error feedback; no automatic connectivity-reconnect observer was found in this screen.
- Live row counts are only 1 post, 2 reactions, 3 comments, and zero attachments/favorites/feedback/snoozes. This is insufficient for a meaningful ranking or query-plan performance benchmark; no latency or scale claim is made.
- The source review and index inventory are **CODE ONLY / READ-ONLY CATALOG EVIDENCE**. Android JVM tests, load/reconnect behavior, media authorization and two-account interaction acceptance still need CI or live-device execution.

## 5. Remaining P0 gates

1. Run `ci/run_isolated_database_validation_native_postgres.sh` on a host with the Supabase CLI native stack and PostgreSQL support. It creates only allowlisted loopback databases and runs synthetic legacy-feed acceptance.
2. Expand/execute the cursor RPC two-identity fixture for page-boundary stability, ranking snapshot stability, hidden/snoozed filtering and block/profile-lock/shared-post visibility.
3. Run the guarded Deno two-account social suite on a dedicated non-production project after credentials and mutation opt-in are configured.
4. After isolated tests pass, review the migration against the exact live catalog signature/owner/ACL and migration order; do not apply it to production until the baseline is reconciled and the owner explicitly authorizes deployment.

## 6. Final classification

- Initial posts foundation ledger identity: **LIVE_MAPPED** (version/name match; 28 stored statements). Its earlier repository provenance note has been superseded.
- Dec 3–5 feed migration objects: **OBJECT-LEVEL TRANSFER MAPPED** where listed above; original per-file applied-history lineage remains **UNRESOLVED**. The 3 Dec interaction-hardening migration is a specific mismatch for the live post-comment/reaction mutation definitions.
- Dec 26 transfer migrations: **LIVE_MAPPED** by version/name; tracked SQL files are no-op placeholders, not the production DDL/data payloads.
- Legacy offset RPC privacy correction: **CODE ONLY / NOT APPLIED**; isolated runtime validation pending.
- Production schema/data/Storage/RLS/ACL/migration ledger: **UNCHANGED** by this reconciliation.

# Source: docs/NEXO_FACEBOOK_MESSENGER_PRODUCT_AUDIT_20261226.md

# NEXO Product, UI/UX and Platform Audit — Facebook + Messenger Benchmark

**Audit date:** 26 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Database:** Supabase project `jkulhszqwgfuyqnqhnes`  
**Scope:** Read-only product/source/database audit plus development planning. No production feature schema was changed by this audit.

## 1. Executive result

NEXO already has a surprisingly broad social + messaging foundation. The Android source contains dedicated surfaces for Feed/Discover, Friends, Groups, Stories, Reels/short video, Profiles, Notifications, Channels, Messenger, calls, QR contacts, privacy/security and a shared design system. The database contains the corresponding social/messaging/security primitives, including posts, comments, reactions, stories, friendships/follows, conversations/messages, attachments, receipts, reactions, disappearing messages, profile privacy, notification queues, device/security records and platform-admin controls.

The main gap is **product completeness and UX coherence**, not the absence of a social foundation.

The development goal should therefore be:

> **Build a NEXO experience that matches the best interaction patterns of Facebook and Messenger, while keeping NEXO's own identity, privacy model and architecture.**

We should not copy Meta's proprietary assets, source code, trademarks, or pixel-for-pixel visual identity. We can reproduce the underlying interaction patterns users already understand—feed composition, story creation, reactions, comment threads, chat gestures, conversation organization, navigation hierarchy, media viewers, privacy controls, notifications and community management—and improve them with NEXO-specific privacy, reliability and accessibility.

## 2. Current NEXO platform audit

### Repository

The repository is a Kotlin Android application with Jetpack Compose UI and a large checked-in Supabase migration/test surface. The current tree includes dedicated implementations/tests for:

- Authentication and registration
- Home/feed and recommendations
- Discover/search
- Profiles and profile editing
- Friends/friend requests
- Groups
- Stories and Story creation/viewing
- Reels/short video and media editing
- Messenger/chat
- Channels
- Voice/video calls
- Notifications
- QR contacts
- Privacy and messaging privacy
- Security/session/device management
- Moderation/reporting
- Shared media, albums and attachments
- Shared design system and UI tests
- Automated Android and database validation workflows

The current shared design system already defines NEXO colors, spacing, radii, typography, light/dark themes, responsive widths, loading/error surfaces and accessibility semantics.

### Database

Current public database inventory:

- **65 public tables**
- **277 public functions**
- **47 public policies**
- **80 public triggers**
- **173 public indexes**
- **129 foreign keys**
- **3 sequences**

The current destination database is intentionally low-data/clean after the recent legacy-profile cleanup. The three service Auth accounts remain, while the three unwanted legacy Ashiqur profiles and their associated data were removed.

Important existing schema families include:

**Social**
- `profiles`
- `posts`
- `post_attachments`
- `post_comments`
- `post_comment_reactions`
- `post_comment_attachments`
- `post_reactions`
- `post_background_styles`
- `stories`
- `story_reactions`
- `story_replies`
- `story_views`
- `friendships`
- `friend_requests`
- `user_follows`
- `user_blocks`
- `user_restrictions`
- `profile_photo_albums`
- `profile_featured_items`
- `profile_pinned_posts`

**Messaging**
- `conversations`
- `conversation_members`
- `messages`
- `message_attachments`
- `message_reactions`
- `message_receipts`
- `message_deletions`
- `message_pins`
- `message_stars`
- `message_requests`
- `message_privacy_settings`
- `conversation_albums`
- `conversation_album_items`
- `conversation_notification_settings`
- `conversation_encryption_settings`
- `conversation_key_envelopes`

**Security / operations**
- `nexo_platform_admins`
- `nexo_moderation_audit_log`
- `nexo_security_events`
- `user_devices`
- `user_encryption_keys`
- `push_notification_queue`
- `notification_preferences`
- `nexo_diagnostic_audit`
- `nexo_system_announcements`
- `nexo_app_releases`

## 3. Facebook benchmark

Meta's current Facebook direction emphasizes a cleaner feed, prominent Reels/Friends/Marketplace/Profile navigation, immersive search, streamlined Story/post creation, better commenting, profile interest discovery and stronger local/exploration surfaces. Meta also describes Local/Explore, full-screen video, Groups, Events, Marketplace and Live as major discovery/community surfaces. citeturn947325search7turn947325search0

### NEXO already matches well

- Feed/posts
- Reactions
- Comments and replies
- Stories
- Reels/short video
- Friends/following
- Groups
- Profiles
- Notifications
- Search/Discover
- Privacy controls
- Moderation/reporting
- Media attachments
- Profile media/albums
- Feed personalization/favorites/snooze
- Responsive Compose UI

### High-priority Facebook gaps

1. **Marketplace**
   - Listing creation
   - Category/condition/price
   - Location
   - Seller profile
   - Buyer/seller messaging
   - Saved listings
   - Search/filter/sort
   - Report/block
   - Seller management

2. **Events**
   - Event creation
   - RSVP/Maybe/Decline
   - Date/time/location
   - Guest list
   - Event discussion
   - Reminders
   - Share/invite

3. **Live**
   - Live creation
   - Viewer count
   - Live comments/reactions
   - Moderator controls
   - Replay/archive
   - Notifications

4. **Pages / creator identity**
   - Public creator/business pages
   - Page roles
   - Page content
   - Page inbox
   - Page analytics
   - Verification/badges

5. **Advanced discovery**
   - Local
   - Explore
   - Topic/category hubs
   - Better full-screen search results
   - Interest-based recommendations

6. **Post composition depth**
   - Feelings/activities
   - People tagging
   - Hashtags
   - Check-ins
   - Scheduling
   - Rich link previews
   - Better audience composer
   - Draft management

7. **Profile depth**
   - Featured collections
   - Interests
   - Life-event style sections
   - Better mutual/common-interest discovery
   - Public creator/business modes

## 4. Messenger benchmark

Messenger's product direction emphasizes private, expressive and reliable communication. Meta has made end-to-end encryption the default for personal messages and provides secure-storage mechanisms for encrypted chat history across devices. citeturn947325search12

Meta also supports community-oriented conversation structures, including Messenger Communities with topic-based chats and moderation tools. citeturn947325search0turn947325search9

- One-to-one messaging
- Group conversations
- Message requests
- Text/media attachments
- Reactions
- Receipts/read state
- Typing indicators
- Pins/stars
- Message deletion
- Disappearing-message backend
- Privacy settings
- Conversation albums/shared media
- Calls
- Channels
- Community/group architecture
- Encryption-related schema
- Device/security/session management
- Push notification queue
- Moderation/reporting

### High-priority Messenger gaps

1. **Polished conversation list**
   - Unread grouping
   - Favorites
   - Pinned conversations
   - Archive
   - Spam/message-request separation
   - Search
   - Better online/active indicators

2. **Modern composer**
   - One-tap camera
   - Gallery
   - Voice recording
   - Document/file sharing
   - GIF/sticker architecture
   - Location sharing
   - Contact sharing
   - Polls
   - Reply/quote
   - Forward
   - Edit
   - Unsend/delete-for-everyone
   - Disappearing-message controls

3. **Conversation details**
   - Media/files/links tabs
   - Search in conversation
   - Nicknames
   - Themes
   - Notification controls
   - Member management
   - Admin/moderator roles
   - Shared album
   - Encryption/security status

4. **Calling UX**
   - Full-screen incoming call experience
   - Minimized call window
   - Speaker/Bluetooth routing
   - Camera flip
   - Mute/video controls
   - Group-call participant management
   - Reconnect/failure UX

5. **Community messaging**
   - Community container
   - Topic rooms
   - Announcement room
   - Moderator tools
   - Join/leave/invite
   - QR/share invite
   - Member roles

## 5. Facebook vs Messenger vs NEXO

| Product area | Facebook | Messenger | NEXO today | NEXO target |
|---|---|---|---|---|
| Feed | Excellent | Shared content | Strong | Excellent |
| Stories | Excellent | Story reactions/sharing | Strong | Excellent |
| Reels/video | Excellent | Shared media | Strong foundation | Excellent |
| Friends/following | Excellent | Contacts | Strong | Excellent |
| Groups/communities | Excellent | Communities | Strong groups/channels | Unified communities |
| 1:1 chat | Basic | Excellent | Strong | Excellent |
| Group chat | Basic | Excellent | Strong | Excellent |
| Calls | Live/video | Excellent | Present | Excellent |
| Marketplace | Excellent | Seller chat | Missing | Add |
| Events | Excellent | Event conversations | Missing | Add |
| Live | Excellent | Live interaction | Missing | Add |
| Pages/business | Excellent | Business inbox | Missing | Add |
| Search | Strong | Conversation search | Discover exists | Unified search |
| Notifications | Strong | Strong | Strong backend | Unified inbox |
| Privacy | Broad controls | E2EE/security | Strong security architecture | NEXO advantage |
| Moderation | Mature | Mature | Strong foundation | Admin-grade |
| Media editing | Mature | Mature | Good foundation | Better creator studio |
| Scheduled content | Mature | Limited | Missing | Add |
| Polls | Mature | Mature | Missing | Add |
| Location sharing | Mature | Mature | Missing | Add |
| Tags/mentions | Mature | Mentions | Partial notification foundation | Add full graph |
| Memories | Mature | Memories | Missing | Add |
| Creator analytics | Mature | Business tools | Missing | Add |
| Accessibility | Mature | Mature | Good semantics foundation | Systematic audit |
| Offline/resilience | Mature | Mature | Improving | Offline-first |
| Cross-device continuity | Mature | Mature | Architecture exists | Complete |

## 6. UI/UX direction

### Do not build a Facebook clone

NEXO should use **familiar interaction patterns, not a pixel-for-pixel clone**.

Target principles:

- Facebook-level information architecture
- Messenger-level chat ergonomics
- NEXO visual identity
- NEXO privacy/security defaults
- Fewer unnecessary screens
- Stronger empty/loading/error states
- Better accessibility
- Consistent bottom navigation
- Consistent top app bars
- Full-screen media viewers
- Gesture-friendly actions
- Contextual bottom sheets
- Progressive disclosure
- One-hand mobile operation
- Responsive tablet/foldable layouts
- Dark mode parity
- Motion that explains state changes rather than decorating them

### Proposed primary navigation

**Home**
- For You
- Friends
- Following
- Latest
- Stories
- Reels

**Communities**
- Groups
- Channels
- Communities
- Events

**Create**
- Post
- Story
- Reel
- Event
- Marketplace listing
- Live

**Messages**
- All
- Favorites
- Requests
- Groups
- Communities

**Profile**
- Timeline
- Photos
- Reels
- Friends
- Followers
- Saved
- Settings
- Privacy/Security

A unified **Search** entry should search people, posts, groups, messages, events, listings, hashtags and topics without forcing the user to understand which subsystem owns the content.

## 7. Missing database contracts to add

The next schema work should be deliberate and feature-driven.

### P0 — essential

- Post mentions/tags
- Hashtags
- Feelings/activities
- Check-ins/locations
- Polls/options/votes
- Scheduled posts
- Conversation polls
- Conversation locations
- Message edit/version history
- Forwarded-message metadata
- Conversation archives/favorites
- Unified search index/contracts

### P1 — major product surfaces

- Marketplace listings/items/categories/saved items
- Events/RSVPs/reminders
- Pages/creator/business accounts
- Live sessions/viewers/moderation
- Memories
- Creator insights
- Community/topic rooms

### P2 — differentiation

- AI-assisted composition/search/moderation
- Smart feed explanations
- Seller tools
- Creator studio
- Advanced recommendations
- Cross-device drafts
- Offline queue/sync

Every new table/function must include:
- RLS
- authorization contract
- privacy rules
- moderation/report path
- indexes
- deletion/retention behavior
- notification behavior where applicable
- Android repository/RPC contract
- integration tests
- migration replay evidence

## 8. Development roadmap

### Phase 0 — Audit and foundation
- Complete source/UI/database feature matrix
- Freeze the NEXO design tokens
- Define navigation architecture
- Resolve existing migration-provenance blockers
- Establish disposable full-stack acceptance environment
- Add UI regression snapshots/flows
- Audit accessibility

### Phase 1 — Facebook-quality core
- Redesign Home/feed navigation
- Upgrade composer
- Upgrade Stories
- Upgrade Reels
- Upgrade profile
- Unified search
- Advanced comments/replies
- Mentions/tags
- Hashtags
- Check-ins
- Better notifications

### Phase 2 — Messenger-quality core
- Conversation inbox redesign
- Modern composer
- Reply/edit/forward/unsend
- Voice messages
- Polls
- Location sharing
- Conversation search
- Media/files/links tabs
- Themes/nicknames
- Archive/favorites
- Improved calls
- Community chat model

### Phase 3 — Facebook missing surfaces
- Marketplace
- Events
- Live
- Pages/business profiles
- Creator tools
- Memories
- Local/Explore

### Phase 4 — NEXO advantage
- Stronger privacy defaults
- Transparent privacy/audience explanations
- Security center
- Device/session center
- E2EE status and recovery
- Offline-first messaging
- Better accessibility
- Low-bandwidth mode
- Data saver/media quality controls
- Export/delete controls

### Phase 5 — Quality gate
Every feature must pass:

1. Android UI test
2. Repository/unit test
3. PostgreSQL contract test
4. RLS/security test
5. Two-account authorization test
6. Notification test
7. Media lifecycle test where applicable
8. Offline/retry test where applicable
9. Accessibility test
10. Release APK size/signing/update test

## 9. Immediate development priority

The first implementation sprint should **not** start with Marketplace or Live.

Start with the surfaces users touch constantly:

1. **Global navigation redesign**
2. **Home/feed UX**
3. **Messenger inbox + chat UX**
4. **Post/Story/Reel composer**
5. **Profile UX**
6. **Search**
7. **Notifications**
8. **Comments/replies**
9. **Calls**
10. **Then Marketplace/Events/Live**

This gives NEXO a visibly better daily experience before adding large new backend domains.

## 10. Audit conclusion

NEXO is no longer a basic social-app prototype. It already has the architecture for a serious Facebook + Messenger-class product.

The biggest opportunity is to turn the existing breadth into a **single coherent product experience**:

**Facebook-grade discovery + Messenger-grade communication + NEXO-grade privacy/security.**

The development plan should prioritize UX consistency and core interaction quality first, then add the missing commercial/community surfaces, and finally use NEXO's privacy, security, low-bandwidth and reliability capabilities as differentiation.

**Audit status:** COMPLETE for source/schema planning.  
**Implementation status:** PLANNED — no feature implementation was performed by this audit.  
**Production safety:** No live social feature schema or user data was changed by this audit.

# Source: docs/NEXO_MESSENGER_CLOUDFLARE_SETUP.md

# NEXO Messenger Cloudflare media and translation

## Current deployment boundary

The connected Cloudflare account currently has no R2 bucket or Worker script, and the R2 API reports that R2 is not enabled. Android therefore continues to use the existing private Supabase Storage bucket until a Worker URL is configured. Do not switch the app to R2 before the Worker is deployed and its health endpoint returns status ok.

## R2 media Worker

1. Enable R2 in the Cloudflare Dashboard for the NEXO account.
2. Create the private R2 bucket named nexo-message-media.
3. From the repository root, deploy:

~~~bash
   npx wrangler deploy --config workers/nexo-messenger-media/wrangler.jsonc
   ~~~

4. Create two independent random secrets (at least 32 characters) and set them on the Worker:

~~~bash
   npx wrangler secret put MEDIA_URL_SIGNING_SECRET --config workers/nexo-messenger-media/wrangler.jsonc
   npx wrangler secret put MEDIA_INTERNAL_SECRET --config workers/nexo-messenger-media/wrangler.jsonc
   ~~~

5. Set the same MEDIA_INTERNAL_SECRET value in Supabase Edge Function secrets:

~~~bash
   supabase secrets set --project-ref jkulhszqwgfuyqnqhnes NEXO_MESSENGER_MEDIA_WORKER_URL=https://<deployed-worker-host> NEXO_MESSENGER_MEDIA_INTERNAL_SECRET=<same-worker-internal-secret>
   ~~~

6. Add the GitHub Actions repository secret NEXO_MESSENGER_MEDIA_WORKER_URL with the deployed Worker URL. New APK builds will then use R2 for Messenger attachments. If the secret is absent, the app keeps using private Supabase Storage.
7. Verify GET https://<deployed-worker-host>/health returns status ok.

The Worker validates the Supabase JWT and active conversation membership, validates MIME types against file magic bytes, limits uploads to 50 MB, stores objects under user/conversation-scoped paths, and issues short-lived signed download URLs. The expiry Edge Function uses the internal delete endpoint for R2 objects.

## Required secrets

| Secret | Location | Purpose |
|---|---|---|
| MEDIA_URL_SIGNING_SECRET | Cloudflare Worker | HMAC-signs short-lived download URLs |
| MEDIA_INTERNAL_SECRET | Cloudflare Worker and Supabase Edge Functions | Authenticates expiry cleanup requests |
| NEXO_MESSENGER_MEDIA_WORKER_URL | Supabase Edge Functions and GitHub Actions | Deployed Worker base URL |
| CLOUDFLARE_API_TOKEN | Supabase Edge Functions | Workers AI translation and existing RealtimeKit calling integration |
| nexo_service_role_key | Supabase Vault | Authorizes scheduled push and expiry Edge Function calls |

The Supabase project URL and publishable key are non-secret Worker variables in wrangler.jsonc. Never put a service-role key in Android, GitHub source, Worker public variables, or the APK.

## Translation

The nexo-message-translate Edge Function is deployed with JWT verification enabled. It reads messages under the caller's RLS context and uses Cloudflare Workers AI. English-to-Bengali uses @cf/ai4bharat/indictrans2-en-indic-1B; other supported language pairs use @cf/meta/m2m100-1.2b.

The required provider secret is CLOUDFLARE_API_TOKEN in Supabase Edge Function secrets. If it is missing or lacks Workers AI permissions, the app shows a translation configuration error without affecting message send/receive.

## Push and expiry scheduling

The database migration enables pg_cron and pg_net and installs the service-role-only helper public.nexo_messenger_schedule_workers(). It does not schedule jobs until the service-role secret is safely present in Vault.

In Supabase SQL Editor, store the existing service-role JWT in Vault, then schedule:

~~~sql
select vault.create_secret('<SUPABASE_SERVICE_ROLE_JWT>', 'nexo_service_role_key');
select public.nexo_messenger_schedule_workers();
~~~

The helper schedules push delivery every minute and message expiry cleanup every five minutes. Confirm the jobs in Database -> Cron and verify their latest run status.

# Source: docs/NEXO_NEWS_FEED_DEVELOPMENT_PLAN_AND_AUDIT_20261229.md

# NEXO News Feed Development Plan and Baseline Audit

**Date:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Branch audited:** `main`  
**Audit scope:** Android Home/News Feed source, tracked SQL/migrations, active NEXO Supabase database  
**Mode:** Read-only production audit plus source-only hardening and disposable PostgreSQL acceptance. No production schema, ACL, migration ledger, data, or Storage changes were performed.

## Executive summary

NEXO already has a substantial News Feed foundation. The current Android Home uses the cursor-based feed RPC and exposes For You, Friends, Following, Latest and Favorites. The backend has authenticated feed preference RPCs, private/RPC-only feed preference tables, audience-aware feed filtering, a deterministic recommendation score and a fixed ranking timestamp for cursor pagination.

The next development effort should **extend the existing feed, not rebuild it**. Before any new schema work, resolve the known migration-history/provenance gap and close the legacy offset-feed privacy issue. Then complete acceptance and performance work on existing capabilities before adding the missing post-composition and discovery features.

## 1. Priority roadmap

### P0 — Baseline integrity and privacy gates (blocking)

1. Reconcile the posts/feed schema and migration provenance between tracked migrations, transfer/baseline migrations and the live database.
2. Keep the legacy `nexo_posts_get_feed(integer,integer)` endpoint from becoming an alternate privacy path. Its live definition is SECURITY DEFINER, callable by authenticated users, and lacks the shared `nexo_posts_can_view_post`, mutual-block and active-account checks present in the current cursor feed. Implement the already documented forward-only correction only after baseline reconciliation and isolated replay.
3. Preserve the current RPC-only data boundary: do not grant direct authenticated table access to posts, reactions, comments, attachments or feed preference tables as a shortcut.
4. Repeatable synthetic PostgreSQL 17 tests now cover the legacy offset RPC, cursor pagination/ranking, two-viewer cross-RPC visibility parity, and comment/reaction privacy. Live Auth/PostgREST two-account tests remain pending dedicated non-production credentials.
5. Dedicated Android workflow [#7](https://github.com/djashiq94/NEXO-Android/actions/runs/52673573615) passed source contracts and Android JVM unit tests. Keep physical-device acceptance explicitly pending until performed.

**Exit criteria:** authoritative migration mapping, clean disposable replay for the relevant baseline and feed migrations, passing legacy/cursor privacy assertions, and reproducible Android CI.

### P1 — Finish and harden the existing News Feed

1. Synthetic PostgreSQL acceptance now verifies Latest and For You keyset pages, page boundaries, no gaps/duplicates, and all five scopes. Changing engagement/favorite state during an in-flight sequence and realistic-volume performance remain open.
2. Fixed `ranking_as_of` propagation across recommended page 1/page 2 now passes synthetic PostgreSQL acceptance. Mutating favorite/show-more/show-less state between pages remains a separate acceptance case.
3. Benchmark the candidate query at realistic post/reaction/comment volumes. Review correlated reaction/comment counts and visibility-helper costs before adding indexes or denormalized counters.
4. Verify optimistic reaction/comment updates and rollback behavior, seven reactions, comment edit/delete, one-level replies, comment reactions and media attachment authorization.
5. Empty/loading/error/retry, refresh and scroll restoration are implemented; a validated-connectivity observer now retries failed/in-flight initial feed loads after reconnection. The reconnect policy has JVM tests and Android workflow #7 passed; physical-device acceptance remains pending.
6. Confirm Hide, Show more, Show less, 30-day Snooze, Favorites and Reset behavior across every feed scope and after sign-out/sign-in.
7. Review recommendation quality. The current score is deterministic and primarily relationship-, recency- and aggregate-engagement-based; it is not a behavioral personalization model. Keep explanations honest and avoid implying signals (watch time, clicks, interests) that are not actually collected.

**Exit criteria:** automated pagination/privacy/optimistic-state tests pass, query plan is acceptable, and two-account/device acceptance is recorded.

### P2 — Complete the post composer and interaction model

Build server contracts before UI controls. Suggested order:

1. **People tagging and mentions:** post-to-member relation, mention parsing/validation, visibility-aware rendering, notifications, edit/delete cleanup, block/restrict handling and anti-spam limits.
2. **Hashtags:** normalized tags and post-tag relation, canonicalization, duplicate handling, safe search/discovery RPC and moderation controls.
3. **Feelings and activities:** controlled catalogue, optional entity reference, privacy-aware display and moderation.
4. **Post polls:** poll, options and votes; one-vote/multi-vote rules, close time, edit rules, result visibility, idempotency and Realtime refresh. Do not confuse this with the separate Messenger group-chat poll feature.
5. **Check-ins / location:** opt-in location selection, coarse-vs-precise visibility, explicit audience intersection, removal/edit behavior and no location exposure through previews/search unless authorized.
6. **Scheduled posts:** timezone-aware schedule state, create/edit/cancel RPCs, idempotent publisher, retry/dead-letter handling and full privacy/account-status revalidation at publication time.
7. **Rich link previews:** safe URL normalization, server-side metadata fetching with SSRF protections, cache/refresh policy and preview authorization.

Existing text/photo/video posting, audience selection, drafts, edit/delete, repost attribution and post background styles should be reused. Background styles are already represented in the current post schema/client; do not rebuild them.

### P3 — Discovery and feed relevance

1. Add a dedicated Explore/Discover feed for public, privacy-authorized posts.
2. Add trending topics/hashtags with spam resistance, minimum cohort thresholds and freshness windows.
3. Add interest-based discovery only with transparent, user-controllable signals and privacy-safe storage.
4. Add local discovery only with explicit location consent and coarse location by default.
5. Expand unified search to posts, people, groups, channels and hashtags through authorization-aware RPCs; do not query private content directly.
6. Add feed controls for topic/creator interests and a clear explanation of why suggested content appears.

**Exit criteria:** every discovery result reuses the same visibility/block/profile-lock rules as the main feed and has abuse/ranking tests.

### P4 — Creator and ecosystem capabilities

1. Creator insights (reach, impressions, engagement and retention) with clear metric definitions and privacy thresholds.
2. Richer Reels creator tooling, custom thumbnails and licensed audio only after provider/licensing and media-processing design.
3. Live video, Events, Pages/business profiles, Marketplace and Memories as separately scoped product initiatives, not prerequisites for completing the core News Feed.

## 2. Current implementation inventory

| Capability | Audit classification | Evidence / boundary |
|---|---|---|
| For You, Friends, Following, Latest, Favorites | Implemented in source/backend | `LiveFeedScreen` scopes and `nexo_posts_get_feed_cursor` |
| Keyset feed pagination | Implemented; acceptance pending | Cursor carries ranking/favorite/feedback/time/post ID; backend returns has-more and next cursor |
| Recommendation explanation | Implemented | `recommendation_reason`, `is_suggested`, “Why this post?” UI |
| Favorites, Hide, Show more/less, Snooze, Reset | Implemented | Authenticated preference RPCs and UI actions |
| Text/photo/video posts and multi-media | Implemented | Existing post and attachment path |
| Post background styles | Implemented | Existing background-style table/RPC/client model |
| Audience controls and edit/delete | Implemented | Existing post RPCs; live/device acceptance remains required |
| Seven post reactions | Implemented | Existing reaction RPC/client path |
| Comments and one-level replies | Implemented | `parent_comment_id` and cursor-thread RPC; not unlimited nested threads |
| Comment reactions and attachments | Backend/source foundation present | Live two-account/device acceptance remains open |
| Stories | Implemented foundation | Existing Stories feed/create/view/share paths |
| Reels | Implemented foundation | Reels use eligible published MP4 post attachments |
| People tagging / post mentions | Missing | No matching live post-mention table/RPC found |
| Hashtags / hashtag discovery | Missing | No matching live hashtag tables/RPC found |
| Feelings / activities | Missing | No post activity contract found |
| Post check-ins / location | Missing | No post-location contract found |
| Scheduled posts | Missing | No scheduled-post table/publisher contract found |
| Post polls | Missing | No post poll/options/votes tables found; Messenger polls are a separate feature |
| Rich link previews | Not established | Requires explicit source/backend audit and contract |
| Explore/trending feed | Missing/incomplete | No feed-trending topic contract found |
| Creator analytics | Missing | No feed/creator insights contract established |
| Live, Events, Marketplace, Pages, Memories | Separate ecosystem gaps | Not core-feed blockers |

## 3. Android source audit

- `app/src/main/java/com/nexo/community/LiveFeedScreen.kt` owns the Home feed UI, five feed tabs, page loading, scroll restoration, feed preference actions, post interactions, and the “Why this post?” explanation.
- `app/src/main/java/com/nexo/community/PostsRepository.kt` defines `NexoFeedCursor`, validates scope-specific cursor fields, calls `nexo_posts_get_feed_cursor`, hydrates post background styles, and exposes preference RPC calls.
- The For You cursor includes score, favorite priority, feedback priority, ranking snapshot timestamp, creation timestamp and post ID. Other scopes use timestamp + post ID.
- Existing tests include feed content-state, optimistic reaction and cursor serialization coverage. `NexoFeedReconnectPolicy` and its JVM tests were added; dedicated Android workflow #7 compiled the app and passed JVM tests. Physical-device acceptance remains pending.
- The existing acceptance checklist marks two-account and physical-device feed acceptance as pending. Preserve that status until actual testing.

## 4. Live Supabase audit (read-only)

**Project:** NEXO, ref `jkulhszqwgfuyqnqhnes`, PostgreSQL 17.12, active/healthy.

### Feed tables and access boundary

- Live tables include `posts`, `post_reactions`, `post_comments`, `post_attachments`, `post_comment_reactions`, `feed_member_favorites`, `feed_post_feedback` and `feed_member_snoozes`.
- RLS is enabled on all eight inspected tables.
- The inspected tables have no direct `anon` or `authenticated` table grants; their ACLs are limited to database owner/service role. The feed is therefore intentionally exposed through authenticated RPCs rather than direct table access.
- No explicit `pg_policies` rows were present for those eight tables in the live catalog query. With no direct client table grants, this is not a reason to add broad grants; keep the RPC-only boundary unless a future design explicitly requires a narrowly scoped policy.
- The live project is a newly migrated environment with very small current social row counts. Those counts are not representative performance evidence.
- Read-only catalog recheck on 30 December confirmed `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` are also SECURITY DEFINER/authenticated-executable and their live bodies do not call `nexo_posts_can_view_post`, check active viewer status, or check blocks.

### Current cursor RPC

- `public.nexo_posts_get_feed_cursor` exists, is SECURITY DEFINER, has an empty search path, and is executable by authenticated users.
- Its live body checks `auth.uid()`, active profile status, supported scope/page size, `nexo_posts_can_view_post`, mutual blocks, friend/following/favorites scope, hidden posts and active snoozes.
- Recommended ranking uses relationship priority, recency and aggregate reactions/comments, with favorite and show-more/show-less priorities. The cursor preserves a fixed ranking timestamp to avoid score drift between pages.
- This is a sensible baseline, but ranking quality, query cost and multi-page behavior still need representative automated and two-account acceptance.

### Confirmed legacy privacy gap

- `public.nexo_posts_get_feed(integer,integer)` still exists as SECURITY DEFINER and is executable by authenticated users.
- Its live body does **not** contain `nexo_posts_can_view_post`, a `user_blocks` check, or an active-account check.
- The current Android Home uses the cursor RPC, not this legacy offset RPC, but an authenticated caller or older client can still invoke the legacy endpoint. Treat this as a P0 server-side privacy gap.
- A tracked forward-only remediation and isolated acceptance plan already exist. Do not apply it until migration baseline/order reconciliation is complete; do not blindly revoke the old RPC without assessing older-client compatibility.

### Migration provenance

- The live migration ledger contains the 26 December transfer/baseline sequence and later hardening/messaging migrations through `20261229110235 / nexo_messaging_private_helper_repoint`.
- Historical tracked feed migrations dated 3–5 December are not individually represented by matching names/versions in this destination ledger, while their resulting feed objects/functions exist in the live database.
- The repository documents the broader posts-foundation provenance problem: the original posts foundation source is not a proven replayable baseline, and transfer migrations may have established the current schema. Reconcile the final live definitions against the transfer SQL and tracked feature SQL before generating or applying any new feed migration.
- This audit did not modify the migration ledger or attempt a replay.

### Advisor signal

- Current Supabase issues include the existing leaked-password-protection warning and a large set of authenticated SECURITY DEFINER findings. Many are intentional app RPCs; they require semantic review, not blanket revocation.
- The feed RPCs intentionally use SECURITY DEFINER with explicit authentication/visibility checks and an empty search path. Keep this distinction in the review.

## 5. Implementation gates and non-goals

1. Do not add schema or production changes until migration provenance is reconciled and relevant migrations replay cleanly in a disposable environment.
2. Do not weaken RLS or add direct table grants to make the Android UI work.
3. Do not add UI controls before their server-side data, authorization, moderation, notification and deletion contracts exist.
4. Do not replace the current cursor feed with offset pagination.
5. Do not claim behavioral personalization until NEXO actually collects and validates the relevant signals.
6. Do not mark device acceptance complete based on source inspection or CI alone.

## 6. Audit outcome

**Decision: SYNTHETIC PRIVACY/PAGINATION ACCEPTANCE PASSED; PRODUCTION MIGRATION AND P2 IMPLEMENTATION STILL GATED.**

Both forward-only privacy candidates pass the isolated PostgreSQL 17 fixture, including cursor pagination and two-viewer legacy/cursor parity. The live legacy offset, comment and reaction RPCs remain vulnerable until those candidates are deployed. Production application is still blocked by unresolved Dec 3–5 migration provenance and the absence of dedicated non-production Auth/PostgREST credentials. P2+ composition work remains gated.

## 7. References

- `app/src/main/java/com/nexo/community/LiveFeedScreen.kt`
- `app/src/main/java/com/nexo/community/PostsRepository.kt`
- `supabase/migrations/20261205123009_20261205170000_nexo_feed_cursor_pagination.sql`
- `supabase/migrations/20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql`
- `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`
- `docs/LEGACY_POST_FEED_RPC_REMEDIATION.md`
- `docs/POSTS_FOUNDATION_PROVENANCE.md`
- `docs/FEATURE_SCHEMA_GAPS.md`
- `docs/FACEBOOK_HOME_PROFILE_ACCEPTANCE.md`

## 8. 30 December 2026 implementation and acceptance update

### Completed synthetic acceptance
- GitHub Actions [News Feed PostgreSQL validation #11](https://github.com/djashiq94/NEXO-Android/actions/runs/52671667004) passed on a disposable PostgreSQL 17 service.
- Both forward-only candidates passed synthetic tests: `20261221100000_nexo_legacy_feed_privacy_hardening.sql` and `20261229120000_nexo_post_interaction_visibility_hardening.sql`.
- The suite also installs the mapped final cursor-RPC definition as a test fixture (not a replay of the historical migration), and passes timestamp/ID keyset pagination, recommended priority order, ranking snapshot propagation, Friends/Following/Favorites scope rules, hidden/snoozed/profile-lock/block/repost-source filters, cursor validation, inactive-viewer denial, and legacy/cursor visibility parity for the same post matrix under two synthetic viewers.
- This is synthetic PostgreSQL evidence, not a full authoritative Supabase migration replay or live PostgREST/Auth test. Candidate migrations remain unapplied in production.

### P1 reconnect reliability
- `LiveFeedScreen` now observes validated Android network availability through `ConnectivityManager.NetworkCallback`, unregisters on disposal, and refreshes the feed when connectivity returns if the prior load failed or the initial request was still in flight.
- The retry policy is isolated in `NexoFeedReconnectPolicy.kt` with JVM tests for offline-to-online, in-flight initial load, healthy state, and no-transition cases.
- Static source contract passes in News Feed PostgreSQL workflow #12. Independent Android workflow [#7](https://github.com/djashiq94/NEXO-Android/actions/runs/52673573615) passed Kotlin compilation and JVM unit tests. This remains code/CI acceptance only; do not mark physical-device runtime acceptance complete.

### Live production recheck — read-only
- `nexo_posts_get_feed(integer,integer)` remains SECURITY DEFINER, authenticated-executable, empty-search-path, and lacks shared visibility, active-viewer and block checks.
- `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)` remain SECURITY DEFINER/authenticated-executable and also lack those shared visibility/active-viewer/block checks.
- `nexo_posts_get_feed_cursor` continues to call the shared visibility helper and check active viewer/blocks.
- The two candidate migration versions are absent from `supabase_migrations.schema_migrations`. No production migration was applied.
- The existing APK release gate now requires explicit workflow dispatch approval. The earlier main-push workflow had already published release `0.2.3+2873`; this continuation did not alter its nine inventoried Storage APK objects or publish another release.

## 9. 30 December 2026 — ACL parity, P2 gate, and live-test environment

- The live catalog confirms explicit `authenticated` and `service_role` grants on the legacy offset feed, comment creation and reaction toggle RPCs. The forward-only candidates now explicitly preserve both grants while revoking `PUBLIC` and `anon`.
- Static source checks and the complete disposable PostgreSQL 17 migration/behavior suite passed in [workflow #17](https://github.com/djashiq94/NEXO-Android/actions/runs/52675307252), including the new service-role ACL assertions. This is not a live PostgREST/Auth two-account test.
- Production migration ledger still does not contain either candidate version. No production DDL, ACL, data, or migration ledger mutation has occurred.
- The only existing Supabase development branch is `main` with status `MIGRATIONS_FAILED`; do not reset or use it. A new branch was quoted at **$0.01344/hour**. Explicit cost approval is required before creating it.
- An un-applied profile-wall/tag-review migration appeared in a single-file commit. It was removed from `main` in commit `b0f3e358e8a0b2a690a808eaf1855edf6f0021f3` to enforce the P2+ composition gate. Do not reintroduce it until P0 provenance and live legacy privacy gates close.
- Current priority remains P0 migration provenance and non-production live Auth/PostgREST validation; P1 device acceptance follows. P2+ composition remains gated.

### Android CI correction note — 30 December 2026
- Android News Feed workflow #17 failed Kotlin compilation on `MarketplaceRepository.loadListingImages` due to a missing return statement; the cursor/reconnect source-contract step passed.
- The missing return was added in commit `e5cc37c8901bb013dfa1fa565b7473d3a1967249`. Workflow [#18](https://github.com/djashiq94/NEXO-Android/actions/runs/52675489908) is still running; current Android JVM acceptance for the latest code is pending.
- A separate P2 profile-wall/tag SQL test fixture exists but is not wired into CI and was not executed. The corresponding P2 migration remains removed and unapplied.
- The current Supabase branch record is still not a usable isolated Auth/PostgREST environment. Creating a fresh branch is quoted at $0.01344/hour and requires explicit cost approval.

# Source: docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md

# Policy-helper ACL and isolated acceptance manifest

**Status:** source-audited; runtime-unverified; remediation gated  
**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Last reviewed:** 26 December 2026  
**Branch:** `main`

## Purpose and guardrails

This manifest converts the source-level SECURITY DEFINER findings into a deterministic acceptance plan. It is not an applied migration, a production ACL report, or evidence of successful runtime validation.

- Use only a disposable, isolated PostgreSQL/Supabase-compatible environment with synthetic identities and records.
- Do not connect these tests to production, import production data, or use live user tokens.
- Do not change migration history, apply corrective ACL changes, or relocate functions until the baseline/provenance review and clean replay gate are satisfied.
- Never revoke a helper's execution privilege while an RLS/Storage policy still references it. Policy rewrites and required schema/function privileges must be validated together.
- Record the exact migration commit/order, PostgreSQL version, role, schema exposure configuration, command, exit status and cleanup outcome for every run.

## Source inventory and required disposition

| Family | Source migration(s) | Helper(s) | Current source-level ACL/call shape | Required disposition |
|---|---|---|---|---|
| Profile lock | `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | `nexo_profile_lock_blocks_view(uuid,uuid)` | SECURITY DEFINER, empty search_path; authenticated and service_role grants; eight internal SECURITY DEFINER callers | Deny direct authenticated/anon EXECUTE; preserve service_role and all eight owner-context callers. Existing SQL invariant already describes this contract. |
| Story audience | `20261202094527_nexo_stories_foundation.sql`; `20261202094941_nexo_stories_internal_visibility_helper.sql`; later `20261205122651_20261205161000_nexo_story_visibility_grants.sql` | `nexo_stories_can_view(uuid,uuid)` | Arbitrary viewer UUID is not bound to auth.uid(); internal revoke is later reversed by authenticated grant; feed/RPC helpers call it internally | Remove direct authenticated/anon EXECUTE in a forward migration after replay; retain owner-context calls. Do not confuse this with the separate Storage path predicate. |
| Story Storage | Same story foundation and later grant migration | `nexo_stories_can_view_storage_path(text)` | SECURITY DEFINER path predicate; used by Storage SELECT policy; authenticated grant | Preserve policy evaluation. Prefer private-schema relocation plus policy rewrite if PostgREST exposure is confirmed; otherwise document exact exposed-schema decision and test it. |
| Comment-media Storage | `20261205120435_20261205152000_nexo_post_comment_media.sql` | `nexo_comments_can_upload_media(text)`, `nexo_comments_can_view_media(text)`, `nexo_comments_can_delete_media(text)` | SECURITY DEFINER, empty search_path; authenticated grants; each is referenced by its matching Storage INSERT/SELECT/DELETE policy and no other source caller was found | Treat as policy-only candidates. Move to private and rewrite policies together if supported by role privileges/schema usage; do not simply revoke authenticated EXECUTE. |
| Profile albums | `20261203170106_nexo_profile_photo_albums.sql` and replacement `20261203172856_nexo_profile_featured_order_by_fix.sql` | `nexo_profile_albums_can_view_album(uuid)`, `nexo_profile_albums_can_upload(text)`, `nexo_profile_albums_can_view_media(text)`, `nexo_profile_albums_can_delete_media(text)` | SECURITY DEFINER, empty search_path; authenticated grants. Album visibility is used by SECURITY DEFINER album/featured functions; upload/view/delete predicates are used by Storage policies. | Deny direct client RPC access to internal album visibility helper where caller chain permits. For Storage predicates, use coordinated private-schema + policy rewrites or justify public exposure explicitly; preserve Storage role execution. |

## Migration-order checkpoints

1. Establish the authoritative pre-migration schema and resolve the untracked `posts_foundation` provenance blocker.
2. Reconcile the tracked SQL set against the applied migration ledger. Do not treat filename ordering or lexical source scans as proof of replay.
3. Replay the approved baseline into a newly disposable database and capture a clean catalog snapshot.
4. Apply migrations in authoritative ledger order, including the story internal-helper revoke followed by the later story grant. Capture effective ACLs after each replacement boundary.
5. Apply any approved corrective forward migration only after the source/replay mismatch is understood. Keep the migration additive and forward-only; never rewrite historical migration SQL.
6. Capture final `pg_proc`, `pg_namespace`, `pg_roles`, `pg_class`, `pg_policy`, ownership, ACL and PostgREST exposed-schema evidence.
7. Run the acceptance cases below, then repeat cleanup on both success and deliberate failure.

## Ordered isolated acceptance cases

### A. Catalog and ACL assertions

- For each helper, assert exact schema, argument signature, SECURITY DEFINER flag, owner, volatility and empty `search_path`.
- Assert the final direct EXECUTE ACL for PUBLIC, anon, authenticated and service_role independently using `has_function_privilege`.
- Assert all intended SECURITY DEFINER callers remain owner-controlled and their function definitions still reference the helper.
- Assert policy-only helpers are not exposed as client-callable RPCs if moved to `private`; verify schema USAGE and function EXECUTE for the role that actually evaluates Storage policies.
- Assert final policy expressions reference the final helper schema/signature and preserve the intended command, bucket and role scope.
- Assert no overload with a different signature accidentally remains exposed.

### B. Profile-lock two-account cases

Use synthetic users A and B with active profiles, then vary privacy, friendship and reciprocal block state.

- A's own profile remains readable according to the product's self-access contract.
- B cannot read A's locked profile-only fields when not an accepted friend.
- Accepted friendship enables only the fields allowed by the privacy contract.
- Either-direction block suppresses access.
- Exercise member profile, DOB/private fields, friend list, profile media, post/feed/Reels, albums and pinned-post paths.
- Authenticated and anon direct helper EXECUTE are denied; service_role remains allowed; all eight recorded callers continue working.

### C. Story audience cases

Create synthetic stories for public, friends and followers audiences with owner/viewer profile states and relationship variations.

- Owner access, eligible public access, accepted-friend access and follower-direction access match the visibility contract.
- Reverse follower direction does not grant access.
- Either-direction block, expired story, inactive owner or inactive viewer denies access.
- Story feed, reaction, reply and viewer-list RPCs still work for authorized callers.
- Authenticated direct invocation of the arbitrary-viewer helper is denied; internal SECURITY DEFINER callers continue to work.
- Storage media SELECT follows the same audience decision; unrelated users cannot infer private story paths through a client RPC.

### D. Comment-media Storage cases

- Upload accepts only the caller's own path and an active eligible comment on a visible active post.
- Read accepts only registered, active attachments whose post is visible to the current caller.
- Delete accepts the comment author or post author for registered attachments, and only the uploading owner for eligible unregistered cleanup objects.
- Blocked, unrelated, inactive, malformed-path and cross-owner requests fail.
- Verify INSERT/SELECT/DELETE policy roles and helper execution after any private-schema relocation.
- Confirm direct RPC exposure matches the chosen schema-exposure design.

### E. Profile-album Storage and RPC cases

- Owner can create/manage own albums and upload/remove eligible items.
- Public/friends/followers album visibility combines with owner profile visibility as implemented.
- Reciprocal block and ineligible relationship deny reads.
- Unregistered orphan cleanup remains restricted to the album owner and expected path.
- Featured-item listing and candidate RPCs continue to honor album visibility and profile-lock rules.
- Verify all three Storage policy commands after helper relocation and policy rewrite.

### F. Lifecycle and cleanup

- Run the suite from a clean disposable database.
- Force a deliberate assertion failure after setup and prove cleanup still runs.
- Prove success and failure leave no temporary database, role, schema, fixture identity or synthetic object behind.
- Preserve complete logs and machine-readable pass/fail summaries.

## Current evidence and blockers

- Source migrations, existing SQL invariants and exact-name caller searches were inspected.
- A static regression check is being added for the known story grant reversal and policy/helper linkage.
- No disposable PostgreSQL migration replay, PostgREST request, Storage API request or two-account runtime suite has been executed for these helper families.
- GitHub-hosted PostgreSQL jobs previously failed before runner allocation; the disposable Supabase Data API is restricted by `exceed_storage_size_quota`.
- Full replay remains blocked by authoritative base-schema and posts-foundation provenance gaps.

**Gate status:** no runtime acceptance case above is complete. The milestone remains OPEN.

### Conversation-member policy helper

| Family | Migration | Helper | Finding | Safe direction |
|---|---|---|---|---|
| Conversation membership RLS | `20261202104816_nexo_broadcast_channels.sql` | `nexo_messaging_can_view_conversation_member(uuid,uuid)` | SECURITY DEFINER, empty search_path, authenticated EXECUTE; referenced by the conversation_members SELECT policy. It checks caller membership and then a supplied target user's membership. Exact-name source search found no caller beyond that policy. | Treat as policy-only. Relocate to an unexposed schema and rewrite the policy together after replay; preserve the RLS evaluator's schema/function privileges. Verify direct PostgREST RPC is unavailable. Do not blindly revoke authenticated EXECUTE while the policy references it. |

Add this helper to catalog/ACL assertions and the policy-helper acceptance suite. Synthetic cases must cover direct conversations, groups, channels, active/left memberships, admin visibility and unrelated target IDs. Validate both policy behavior and the absence of a public RPC endpoint.

### Member follow-list profile-lock enforcement

| RPC | Definition | Profile-lock enforcement | Finding |
|---|---|---|---|
| `nexo_get_member_friends(uuid,integer,integer)` | `20261202084009_nexo_member_friend_list_view.sql` | Explicitly patched by `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | Expected lock gate present in replacement source. |
| `nexo_get_member_follow_list(uuid,text,integer,integer)` | `20261202085012_nexo_member_follow_list_view.sql` | No equivalent patch found in the inspected enforcement migration or exact-name repository search. | Potential profile-lock bypass for follower/following lists; runtime behavior not yet tested. |

**Required isolated cases:** locked target with public/friends/custom list visibility; both followers and following; eligible/ineligible friendship; either-direction block; inactive target; field redaction for listed users; verify both RPCs have consistent lock behavior. Keep this gap visible until a forward-only fix passes full replay and two-account PostgreSQL/PostgREST acceptance.

### Follow-list profile-lock runtime reproduction (26 December 2026)

- Disposable PostgreSQL 17.12 test used a transaction-scoped synthetic schema, two accounts (non-friend viewer A and locked target B), and a third listed member C. The source-derived lock helper returned `true` for A/B while the source-derived current follow-list RPC returned one row for both `followers` and `following` under public list visibility.
- The eligible-friend case retained access; a reciprocal block caused the follow-list RPC to reject access.
- The transaction ended in ROLLBACK. A post-run catalog query confirmed no temporary schema remained and the public schema remained untouched (zero application tables in this isolated project).
- This reproduces the function-logic gap in a synthetic PostgreSQL fixture; it is not a full migration replay or PostgREST integration test, and does not prove the production deployed function body.
- **Required next acceptance:** add a reusable fixture and assertions covering public/friends/custom list visibility, both directions, friend eligibility, reciprocal blocks, inactive target, listed-member field redaction and cleanup. Then validate the friends-list/follow-list parity after a forward-only candidate replacement in a disposable full replay. Keep production remediation gated.

### Reusable follow-list fixture draft (26 December 2026)

- Added `ci/postgres/follow_list_profile_lock_fixture.sql` and `ci/postgres/follow_list_profile_lock_assertions.sql`. The draft builds a synthetic Supabase-shaped schema, installs the source follow-list migration, and covers the known locked-target reproduction, both list directions, friendship, friends/custom audience gates, reciprocal blocks, inactive target, listed-member redaction and cleanup by disposable-database teardown.
- The draft is **not accepted or wired into CI yet**. Initial direct execution attempts against the isolated PostgreSQL project exposed an unresolved assertion/runtime mismatch. The earlier focused manual reproduction remains valid evidence for the narrow locked non-friend/public-list case, but the broader reusable suite has not passed.
- Workflow wiring was deliberately withheld until the fixture can pass end-to-end. Do not treat these draft SQL files as a completed regression suite or use them against production.

# Source: docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md

# Posts foundation bootstrap dependency inventory

**Prepared:** 21 December 2026  
**Branch:** `main`  
**Status:** Source-level inventory; no bootstrap SQL or PostgreSQL replay has been executed.

A local pre-history bootstrap cannot safely be implemented as a blind copy of `20261201120000_posts_foundation.sql`. The held source is an ordinary migration transaction that assumes a Supabase-compatible Auth schema, database roles, and pre-existing social graph/profile tables. The bootstrap must be a separately named local fixture, must be explicitly scoped to disposable loopback databases, and must never write to `supabase_migrations.schema_migrations`.

The source inventory below is sufficient to define the base posts contract, but the native-stack Auth contract and exact earliest-history availability of every referenced social table remain runtime/source-order gates. Do not infer that the native PostgreSQL stack supplies Auth objects merely because the Auth service is excluded.

## Foundation-owned objects

### Tables, columns, constraints and indexes

| Object | Foundation contract | Enforced relationships / constraints | Indexes |
|---|---|---|---|
| `public.posts` | `id uuid`, `author_id uuid`, `content text`, `visibility text`, `status text`, `created_at timestamptz`, `updated_at timestamptz`, `deleted_at timestamptz` | PK id; author_id → `auth.users(id)` ON DELETE CASCADE; visibility in public/friends/followers/only_me; status in active/hidden/deleted; trimmed content length 1–5000 | Partial `posts_feed_created_idx(created_at DESC)` for active/non-deleted rows; `posts_author_created_idx(author_id, created_at DESC)` |
| `public.post_reactions` | `id uuid`, `post_id uuid`, `user_id uuid`, `reaction text`, `created_at timestamptz` | PK id; post_id → posts(id) ON DELETE CASCADE; user_id → auth.users(id) ON DELETE CASCADE; reaction in like/love/care/haha/wow/sad/angry; unique(post_id,user_id) | `post_reactions_post_idx(post_id)`; unique constraint index on (post_id,user_id) |
| `public.post_comments` | `id uuid`, `post_id uuid`, `author_id uuid`, `body text`, `status text`, `created_at timestamptz`, `updated_at timestamptz` | PK id; post_id → posts(id) ON DELETE CASCADE; author_id → auth.users(id) ON DELETE CASCADE; status in active/hidden/deleted; trimmed body length 1–2000 | Partial `post_comments_post_created_idx(post_id, created_at ASC)` for active comments |

All three tables have RLS enabled. The migration revokes all direct table privileges from `anon` and `authenticated`; it creates no table policies. Do not add broad table grants or policies in a bootstrap.

### Foundation RPCs

| RPC | Signature and return | Direct dependencies |
|---|---|---|
| `nexo_posts_create` | (text, text DEFAULT 'friends') → uuid | `auth.uid()`; posts(author_id,content,visibility) |
| `nexo_posts_get_feed` | (integer DEFAULT 30, integer DEFAULT 0) → 11-column table: post_id, author_id, author_name, username, profile_photo_url, content, visibility, created_at, reaction_count, comment_count, viewer_reaction | posts; post_reactions; post_comments; profiles(id,first_name,last_name,username,profile_photo_url); friendships(user_one_id,user_two_id); user_follows(follower_id,following_id); `auth.uid()` |
| `nexo_posts_toggle_reaction` | (uuid, text DEFAULT 'like') → table(reacted boolean,reaction_count bigint) | posts visibility columns; friendships; user_follows; post_reactions(post_id,user_id,reaction); `auth.uid()` |
| `nexo_posts_add_comment` | (uuid,text) → uuid | posts visibility columns; friendships; user_follows; post_comments(post_id,author_id,body); `auth.uid()` |
| `nexo_posts_delete` | (uuid) → boolean | posts(id,author_id,status,deleted_at,updated_at); `auth.uid()` |

All five RPCs are SECURITY DEFINER with an empty search_path. The migration revokes EXECUTE from PUBLIC and anon, then grants EXECUTE to authenticated. There are no triggers in this foundation migration.

## External prerequisites

| Prerequisite | Evidence in source | Status / required action |
|---|---|---|
| Supabase Auth relation | Three author/user foreign keys reference `auth.users(id)` | Native stack currently excludes the Auth service. Verify whether its Postgres image still initializes this relation and required key/role ownership. If absent, create a minimal synthetic Auth contract only inside the disposable test databases. |
| `auth.uid()` | Used by all five RPCs; comment-reader migration also uses it | Verify function presence and behavior on native stack. If absent, use a local request-claim shim matching the narrow fixture contract; never connect to remote Auth. |
| Roles `anon`, `authenticated` | Foundation revokes/grants privileges to both | Verify existence before replay. Create NOLOGIN local roles only if absent and only in the disposable databases. |
| `gen_random_uuid()`, `now()`, `btrim()`, `char_length()`, `greatest()`, `least()`, `count()` | Defaults, checks and RPC bodies | PostgreSQL built-ins/extensions must be available; verify rather than assume extension state. |
| `public.profiles` | Feed RPC joins profiles and reads first_name, last_name, username, profile_photo_url | Must exist before creating the SQL-language feed RPC. Establish its actual migration order and exact columns. |
| `public.friendships` | Feed, reaction and comment visibility checks read user_one_id/user_two_id | Must exist before feed SQL function creation; verify earliest mapped migration. |
| `public.user_follows` | Feed, reaction and comment visibility checks read follower_id/following_id | Must exist before feed SQL function creation; verify earliest mapped migration. |

## Ordered migration consumers and later overlays

1. `20261201102602_nexo_posts_comments_read.sql` is the first mapped posts-dependent migration. It creates the comments reader against posts/comments and also requires profiles, friendships, user_follows, `auth.uid()`, and the authenticated/anon roles. The held foundation filename prefix is later than this consumer, so the base posts prerequisite must be installed before this migration in a fresh replay.
2. `20261201160600_nexo_posts_media_attachments.sql` alters the posts status/content checks, creates attachments, and defines media/draft RPCs. It also uses Storage schema objects (`storage.buckets`, `storage.objects`, `storage.foldername(text)`) which are separate platform prerequisites and must be checked before the full replay.
3. `20261202030807_nexo_posts_update_rpc.sql` adds the post-update surface; `20261202071000_nexo_posts_comment_management.sql` adds comment update/delete management. Their exact runtime dependencies must be retained in the ordered replay rather than copied into the pre-history bootstrap.
4. `20261203164215_nexo_post_shares.sql` adds shared-post behavior and the shared visibility helper. `20261203164635_nexo_feed_reposts.sql` extends posts with shared-post linkage/constraints and adds repost/feed behavior.
5. `20261203165034_nexo_repost_interaction_authorization.sql` replaces the foundation add-comment and toggle-reaction RPC bodies with shared visibility-helper checks. Do not freeze the older RPC implementations as the final accepted behavior.
6. `20261205100949_nexo_post_background_styles.sql` calls `public.nexo_posts_create(text,text)`. This proves that the base create RPC, not just the three tables, is needed before this later migration.
7. Later migrations add further schema such as nested-comment parent linkage, comment reactions, pinned/featured posts and related feed/profile functions. These belong to their original ordered migration files; do not pre-apply them in the bootstrap.

The foundation `nexo_posts_get_feed` implementation is an older offset feed. The separate held candidate `20261221100000_nexo_legacy_feed_privacy_hardening.sql` must be applied only as a post-history forward-fix in the disposable acceptance phase before legacy-feed privacy assertions. The friend/group push candidate remains a separate post-history phase.

## Bootstrap boundary and static safety requirements

- The fixture must have a distinct name and location (for example, `ci/postgres/posts_foundation_pre_history_bootstrap.sql`), and its header must state that it is not a migration and is not evidence of production deployment.
- It may create only the base posts objects and the minimum synthetic prerequisites demonstrably needed at that point in replay. It must not copy later schema overlays or silently reorder any of the 112 mapped migrations.
- The runner must validate the loopback-only native database URL before opening any connection; no Supabase project URL, credentials, or remote fallback may be accepted.
- Run the bootstrap before `20261201102602_nexo_posts_comments_read.sql`; assert the expected base objects and required dependencies exist before continuing.
- Never insert, update, or delete a row in `supabase_migrations.schema_migrations` for the bootstrap.
- Keep the three held candidates outside the 112 historical migration count. Apply the legacy-feed and friend/group candidates only in their separately named post-history acceptance phases.
- Use synthetic users and request claims only. Do not import production rows, secrets, storage objects, or credentials.
- Always destroy the disposable stack on success and failure; record teardown confirmation.

## Verification boundary and unresolved questions

This inventory was produced by GitHub source inspection of the held foundation migration, the first dependent comment-reader migration, the media/update/comment/share/repost/background migrations, and the existing narrow PostgreSQL fixtures. It is not a PostgreSQL parse, full dependency graph proof, migration replay, Auth runtime inspection, or successful native-stack run.

Before writing bootstrap SQL:
1. Verify exact migration order and source definitions for profiles, friendships and user_follows before the first posts-dependent migration.
2. Verify native-stack roles, Auth relation/function, Storage schema/functions, and extension availability on an actual disposable stack. Current runner configuration excludes the Auth service; source review alone cannot prove what the database image initializes.
3. Convert this matrix into static assertions that the bootstrap contains no migration-ledger writes, the runner invokes it before the first dependent migration, and only validated loopback endpoints are accepted.

No production database was accessed or changed. No APK was built or released.

## Additional baseline finding — pre-existing social graph schema

The foundation and first comments-reader consumer also rely on `public.profiles`, `public.friendships`, and `public.user_follows`. A repository code-search pass for their base CREATE TABLE definitions surfaced the synthetic fixture definitions and references from migrations, but did not surface an authoritative mapped migration that creates these three base tables. This search result is a warning, not a complete proof of absence; the complete 112-file source inventory has not yet been mechanically scanned for every possible DDL spelling.

Therefore the bootstrap design must not assume these relations are created by the 112 replay files before the first consumer. Before implementing it, trace their actual origin from the migration inventory and earlier project schema history. If their base DDL predates the 112-row ledger snapshot, they are part of the separately documented pre-history baseline contract and must be represented only with minimal synthetic local schema in the disposable replay. Include the exact columns needed by the foundation feed and all earlier migrations, not only the columns listed in this posts-specific matrix. This also means the pre-history baseline is potentially broader than the three posts tables plus RPCs.

Do not treat a narrow `legacy_feed_privacy_fixture.sql` as evidence of the true production baseline: it is a synthetic, purpose-built fixture and already creates simplified profiles/friendships/follows/posts tables.

## 21 December 2026 — Baseline provenance gate (expanded)

A further repository-structure review strengthens the unresolved-baseline finding:

- The tracked `supabase/` root contains only `functions/`, `migrations/`, and `tests/`; it has no tracked `seed.sql`, `config.toml`, or separate schema-baseline directory.
- The migration plan explicitly records that the tracked repository lacks the original base DDL for profiles and related tables (see `docs/BACKEND_MIGRATION_PLAN.md`, Phase 2, item 3).
- The focused legacy-feed fixture creates a deliberately minimal synthetic `profiles`, `friendships`, and `user_follows` schema. It is an isolated acceptance fixture, not recovered source DDL and not a complete bootstrap for all 112 migrations.
- The first mapped posts-comments reader (10:26) already references `profiles`, `friendships`, and `user_follows`; the held posts foundation source is not a replacement for those baseline objects. The later 16:06 media migration additionally requires Storage schema/functions and storage objects.

**Engineering gate:** stop before implementing any full-replay bootstrap. The missing base-schema provenance is a blocker, not permission to invent an approximate production baseline. The next safe route is to recover an authoritative schema-only baseline artifact from an approved source or create a carefully labeled synthetic baseline with an explicit, finite scope that cannot be represented as a replay of the full production history. If no authoritative artifact is available, limit the runner to the already isolated focused acceptance suites and report full replay as blocked.

Do not query, export, or mutate production as part of this autonomous task. Any future read-only production catalog recovery must be explicitly scoped and approved separately; no production rows or secrets are needed.

A cross-check of the two focused PostgreSQL fixtures and the Appwrite profile-slice snapshot confirms that neither is a recoverable production baseline:

- `ci/postgres/friend_group_push_fixture.sql` explicitly calls itself a narrow Supabase-shaped schema, not a production dump. Its `profiles` relation contains only `id`, `account_status`, `first_name`, and `last_name`; it is purpose-built for the friend/group notification migration.
- `ci/postgres/legacy_feed_privacy_fixture.sql` is a purpose-built privacy test fixture. It creates simplified `profiles`, `friendships`, `user_follows`, and posts relations, but does not create `auth.users` or reproduce the posts foundation's original foreign-key/RLS/ACL history. Its posts tables differ from the held foundation contract.
- `appwrite/schema/profile-tables.json` explicitly says its profile slice was derived from Android serialization models, the minimal PostgreSQL push fixture, and repository security-audit notes. It contains only `profiles`, `member_private`, and `profile_privacy`; it is a target-provider design snapshot, not an authoritative Supabase schema export. It cannot establish the exact original PostgreSQL columns, constraints, indexes, triggers, policies, or relationship-table definitions.
- `docs/DATABASE_ACCESS_REVIEW.md` is a read-only catalog/security summary, not a schema-only dump. It provides useful aggregate counts and object-specific security findings but does not supply the complete base DDL needed for replay.

**Decision:** no checked-in artifact reviewed in this cycle can be promoted to the pre-history baseline. Do not copy either fixture or the Appwrite schema JSON into a full-replay bootstrap. Continue to require an approved schema-only source artifact or a deliberately limited synthetic baseline whose scope is explicit and whose acceptance claims do not imply production equivalence. No production export was initiated.

## 26 December 2026 — Supabase platform/Auth dependency expansion

A read-only GitHub code-search pass across `supabase/migrations/` expanded the platform contract beyond the original posts foundation. These counts are search-hit counts (files containing the queried token), not unique object counts or a complete SQL parser result:

| Platform dependency | Search hits | Source implications |
|---|---:|---|
| `auth.users` | 14 files | Foreign-key targets for posts, stories, albums, device/security and other user-owned records. |
| `auth.uid()` | 83 files | Caller identity dependency across a broad set of RPCs, policies and triggers. |
| `auth.jwt()` | 2 files | MFA/session enforcement reads JWT claims, including AAL and role. |
| `auth.mfa_factors` | 2 files | MFA policy and pre-request enforcement depend on Auth's factor catalog. |
| `auth.sessions` | 1 file | Per-session management/revocation depends on Auth session records. |
| `service_role` | 17 files | Several privileged functions explicitly grant or check the Supabase service role. |
| `storage.objects` | 11 files | Media ownership/metadata, cleanup and access checks depend on Storage's object catalog. |
| `storage.buckets` | 7 files | Migrations create/update bucket configuration. |
| `storage.foldername(text)` | 7 files | Storage path policy/function dependency. |

Additional platform-role contract found in source:
- `anon` and `authenticated` are referenced by the foundation's revoke/grant statements and throughout migration ACL/policy definitions.
- `authenticator` is altered by `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to set `pgrst.db_pre_request`; this is a PostgREST integration contract, not just a PostgreSQL role-existence requirement.
- `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` calls `auth.jwt()`, reads `auth.mfa_factors`, and installs restrictive policies including on `storage.objects`.
- `20261204065511_nexo_per_session_management_and_revocation.sql` also reads Auth MFA/session state and therefore requires more than a stub `auth.uid()` function for meaningful replay.
- The migrations use `gen_random_uuid()`; no tracked migration contains a `CREATE EXTENSION` statement. PostgreSQL 17 provides `gen_random_uuid()` as a core function, but the target runtime must still verify the function and other expected platform objects directly.

### Native-stack implication

The combined native runner starts PostgreSQL while excluding `auth`, `storage`, `rest`, and other Supabase services. Its configuration is not proof that the database image initializes any Auth or Storage schema objects. No live native-stack catalog was available to inspect. Consequently:
1. A minimal `auth.uid()` shim alone is insufficient for full replay: the migration set also references `auth.users`, `auth.jwt()`, `auth.mfa_factors`, and `auth.sessions`, and expects role/PostgREST behavior.
2. A minimal Storage table stub is insufficient for full replay: migrations call Storage path helpers and inspect ownership/metadata, while the MFA migration creates policies on `storage.objects`.
3. The existing focused PostgreSQL fixtures remain narrow acceptance fixtures. Their success would not prove full Supabase Auth/Storage platform compatibility.
4. Before any bootstrap SQL is written, enumerate every required Auth/Storage object and behavior by migration phase, then choose either a real isolated Supabase-compatible stack or a deliberately bounded synthetic platform contract. Label synthetic behavior explicitly and do not call it a full Supabase replay.

### Verification boundary

This is source-level discovery only, based on GitHub code-search results and inspection of the MFA, posts foundation, first posts consumer, media, feed-favorites and security migrations. Search counts are indicative; they do not prove absence of unreturned references or runtime availability. No PostgreSQL catalog was queried, no SQL parsed/executed, no migration replayed, and no test suite executed. The native runner remains unverified until a usable disposable runtime is available.

# Source: docs/POSTS_FOUNDATION_PROVENANCE.md

# Posts foundation provenance and replay gate

**Reviewed:** 26 December 2026  
**Branch:** `main`  
**Milestone:** Isolated Database Validation and Migration Readiness (**OPEN**)  
**Decision:** The 26 December 2026 statement below that the foundation was absent from the destination ledger is superseded by the 29 December read-only reconciliation. The live ledger contains `20261201120000 / posts_foundation`; see [News Feed migration provenance reconciliation](NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md). This confirms the version/name ledger mapping, not byte-for-byte source equivalence or a clean-room replay.

## Repository provenance established

The posts foundation was introduced by commit
[`a5b0127273f1788e76589a774f78f5454b913650`](https://github.com/djashiq94/NEXO-Android/commit/a5b0127273f1788e76589a774f78f5454b913650)
(`Add secure posts, reactions and comments schema`, 1 December 2026
10:16:43 UTC). The commit adds exactly one file:
`supabase/migrations/20261201120000_posts_foundation.sql`.
The commit metadata identifies the repository owner as author and committer.
The available GitHub search for repository PRs matching `posts` returned no
results, and code searches for the migration timestamp/name and migration
ledger terms returned no results. These negative search results are limited
to the connected GitHub search surface; they do not prove that no external
deployment event or private record exists.

No authoritative deployment record, migration-ledger row, schema dump,
baseline SQL, seed, or Supabase configuration artifact has been produced in
the repository evidence reviewed for this gate. The existing migration
mapping distinguishes tracked SQL files from migration-ledger identities;
a tracked file alone is not proof of application.

**Provenance status: unresolved / not authorized for ordered replay.** Do not
infer deployment from its filename, Git commit date, subsequent feature
migrations, or the existence of a live object with a matching name. Do not
insert a fabricated migration-ledger row, renumber the migration, or apply it
to production.

## Source dependency findings

| Consumer | Dependency | Ordering consequence |
|---|---|---|
| `20261201102602_nexo_posts_comments_read.sql` | Creates/uses the comments-read path referencing `public.posts` and `public.post_comments`. Its timestamp sorts before the foundation. | The filename chronology is not replayable as-is without an independently proven pre-existing schema or a reconciled corrected migration history. |
| `20261205100949_nexo_post_background_styles.sql` | Creates `post_background_styles` referencing `public.posts`, and calls `public.nexo_posts_create(text,text)`. | Requires both the foundation table and function before this migration executes. |
| `20261221100000_nexo_legacy_feed_privacy_hardening.sql` | Replaces/guards the legacy feed RPC introduced by the foundation candidate. | Its isolated focused fixture validates a source-derived function contract, not proof that the foundation was deployed or that the complete preceding history is reproducible. |
| Later post, media, reaction, comment and shared-visibility migrations | Depend on combinations of the posts tables, RPCs, policies and helpers introduced/replaced over time. | Must be inventoried against final definitions and exact prerequisites before a full replay. |

The foundation itself also references platform/base objects not created by
it, including `auth.users`, `auth.uid()`, `public.profiles`,
`public.friendships`, and `public.user_follows`. Those prerequisites need
authoritative baseline provenance; synthetic test shims can validate a
focused function but cannot establish the deployed base schema.

## Replay decision and required evidence

1. Obtain an authoritative, sanitized schema-only baseline or documented
   migration-ledger snapshot from the environment owner, with production
   access/export handled only under explicit authorization. No live user
   rows are needed.
2. Reconcile that baseline with every ledger identity and tracked migration.
   Record the exact source commit/hash for each deployed migration.
3. Determine whether the posts foundation was actually deployed outside the
   ledger, and if so obtain a verifiable deployment artifact/event. If it
   was not deployed, design a corrected forward migration sequence rather
   than silently moving historical timestamps or fabricating ledger rows.
4. Build a disposable baseline from the authoritative artifact, then replay
   the complete ordered migration set from a clean database. Capture
   per-migration success/failure and catalog/ACL/policy/function checks.
5. Run posts-specific two-identity authorization assertions, including
   profile locks, reciprocal blocks, audience rules, shared-source
   visibility, comment reads, background-style RPCs and legacy-feed
   compatibility.
6. Verify rollback/recovery and zero residual synthetic data. Separately
   validate Auth, PostgREST, Storage, Realtime, cron/Vault/pg_net dependencies
   in a Supabase-compatible disposable environment.

## Evidence classification

- **Verified:** GitHub commit/file provenance and source-level dependency
  edges described above.
- **Previously runtime-verified:** focused legacy-feed privacy assertions
  executed against the isolated PostgreSQL 17.12 engine in a transaction
  with explicit rollback (see
  [disposable PostgreSQL execution evidence](DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md)).
- **Not verified:** foundation deployment provenance, authoritative
  pre-migration base schema, complete ordered migration replay, full
  Supabase platform integration, or production deployed function bodies.
- **Unchanged blockers:** isolated Data API quota restriction and GitHub
  Actions runner allocation failures. No quota/billing setting was changed.

## Safety and milestone status

No production database, live data, migration ledger, billing/quota setting,
APK or release was changed. No new branch was created. This document is an
evidence record, not permission to apply the foundation or any corrective
migration. **Isolated Database Validation and Migration Readiness remains
OPEN.**

## Next target

Reconcile the authoritative base-schema provenance for `profiles`,
`friendships`, and `user_follows` and the Auth platform objects required
by the first migration set. If no safe authoritative artifact is available,
record the precise owner-provided evidence needed and continue the independent
migration dependency matrix without fabricating a baseline.

## Base social schema and platform prerequisite provenance (26 December 2026)

The follow-on [Pre-history base schema and Supabase platform provenance matrix](BASE_SCHEMA_PROVENANCE_MATRIX.md) records the minimum source-confirmed fields referenced by the first migrations and distinguishes those references from authoritative DDL. It also expands the runtime prerequisites to Auth, Storage, PostgREST, Realtime and scheduled worker services. No base DDL artifact was recovered; do not implement a full-history bootstrap or claim production equivalence from synthetic fixtures.

## Superseding destination-ledger check (29 December 2026)

The current destination ledger contains `20261201120000 / posts_foundation`. The internal ledger row contains 28 stored statements with 8,618 total statement characters. The current `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` marks this version/name as `LIVE_MAPPED`. The previous “absent from ledger” conclusion was correct for the 26 December checkpoint but is no longer current.

The Dec 3–5 feed migrations remain individually absent from the destination ledger and are marked `PRE_TRANSFER_UNMAPPED` in the current matrix. Their active News Feed objects have been mapped at the consolidated transfer-object level in the 29 December reconciliation report. That mapping does not authorize replaying those historical migrations or prove their individual deployment events.

# Source: docs/PRODUCTION_ADVISOR_REVIEW_20261213.md

# Production Supabase Advisor Review — 13 December 2026

**Project:** NEXO (`ruerfdxpbywfyqtgzopi`)  
**Database:** PostgreSQL 17.12  
**Review mode:** Read-only advisor and catalog inspection  
**Status:** Findings reviewed; no production settings, policies, indexes, functions, data or migration history changed.

## 1. Current warning summary

A fresh Supabase project issue check returned:

| Advisor issue | Current affected count | Review result |
|---|---:|---|
| Auth RLS Initialization Plan | 19 | All 19 policies were inspected in `pg_catalog.pg_policies`; each uses a row-independent `auth.uid()` call and is a candidate for the scalar-subquery optimization below. |
| Duplicate Index | 1 | Two identical `message_reports` indexes were confirmed; no index was dropped. |
| Leaked Password Protection Disabled | 1 | Supabase documents this Auth feature as Pro-plan-and-above; the connected organization is on the Free plan. This is a plan limitation, not an Android source-code defect. |
| Signed-In Users Can Execute SECURITY DEFINER Function | 219 | This is an aggregate warning requiring per-function review. No blanket EXECUTE revokes were made. |

The performance issue check was complete. The security issue check was complete. A separate current `get_issues(type=all, severity=critical)` check returned **zero critical issues**, with security, performance and health checks marked complete. These results are a point-in-time assessment and can change as the project changes.

## 2. RLS initplan findings — 19 policies across 11 tables

All policies below are permissive policies whose role array is `{authenticated}`. The current expressions were read from `pg_catalog.pg_policies`; the table, command, and predicates are reproduced here to preserve the reviewed scope.

| Table | Policy | Command | Current predicate(s) |
|---|---|---|---|
| `account_settings` | Members can update own account settings | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `account_settings` | Members can view own account settings | SELECT | USING: `auth.uid() = user_id` |
| `conversation_members` | Members can update own inbox controls | UPDATE | USING and WITH CHECK: `user_id = auth.uid() AND left_at IS NULL` |
| `member_consents` | Members can record own consent | INSERT | WITH CHECK: `auth.uid() = user_id` |
| `member_consents` | Members can view own consents | SELECT | USING: `auth.uid() = user_id` |
| `member_notifications` | Members can read their own notifications | SELECT | USING: `recipient_id = auth.uid() AND deleted_at IS NULL` |
| `member_private` | Members can update own private information | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `member_private` | Members can view own private information | SELECT | USING: `auth.uid() = user_id` |
| `nexo_diagnostic_audit` | Users can read their own diagnostic audit events | SELECT | USING: `actor_id = auth.uid()` |
| `nexo_security_events` | nexo_security_events_mark_own_read | UPDATE | USING and WITH CHECK: `user_id = auth.uid()` |
| `nexo_security_events` | nexo_security_events_select_own | SELECT | USING: `user_id = auth.uid()` |
| `profile_pinned_posts` | profile_pinned_posts_select_own | SELECT | USING: `user_id = auth.uid()` |
| `profile_privacy` | Members can update own privacy settings | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `profile_privacy` | Members can view own privacy settings | SELECT | USING: `auth.uid() = user_id` |
| `profiles` | Members can update own profile | UPDATE | USING and WITH CHECK: `auth.uid() = id` |
| `profiles` | Members can view own profile | SELECT | USING: `auth.uid() = id` |
| `user_devices` | Users can register own devices | INSERT | WITH CHECK: `auth.uid() = user_id` |
| `user_devices` | Users can update own devices | UPDATE | USING and WITH CHECK: `auth.uid() = user_id` |
| `user_devices` | Users can view own devices | SELECT | USING: `auth.uid() = user_id` |

### Recommended source-level transformation

Supabase's current RLS guidance explains that wrapping a row-independent helper call in a scalar subquery lets PostgreSQL plan it as an initPlan and cache its result per statement. It explicitly demonstrates `(select auth.uid())` and says this is appropriate only when the result does not depend on row data.

For these 19 policies, the reviewed expression-only transformation is:

- `auth.uid()` → `(select auth.uid())` in each existing USING expression.
- The same replacement in each existing WITH CHECK expression for UPDATE policies.
- Preserve the current comparison column, `left_at IS NULL`, `deleted_at IS NULL`, policy name, command, permissive mode and `authenticated` role unchanged.

Examples:

```sql
-- Before
auth.uid() = user_id

-- Candidate expression
(select auth.uid()) = user_id

-- Before
user_id = auth.uid() AND left_at IS NULL

-- Candidate expression
user_id = (select auth.uid()) AND left_at IS NULL
```

This is a candidate optimization, not an applied change. The next implementation must be a forward-only SQL migration, retain every policy's complete existing semantics and role scope, and be validated on a disposable non-production database before any production deployment. Do not bulk-edit live policies or directly execute DDL in production.

## 3. Leaked-password protection — plan-gated

The current security advisor reports `auth_leaked_password_protection` as disabled. Supabase's password-security documentation says leaked-password protection uses the HaveIBeenPwned Pwned Passwords service and is available on the Pro plan and above. The connected NEXO organization is on the Free plan, so this warning cannot be remediated by an Android code change or an SQL migration.

The same Supabase documentation says password minimum length (at least 8 recommended) and required character classes are configurable separately. The current configured values were not exposed by the connected read-only Supabase tools during this review, so this record does not claim they are weak or strong. The owner can review those settings in the Supabase Auth dashboard; no Auth configuration was changed.

## 4. Additional security warning — SECURITY DEFINER RPC inventory

The current advisor reports **219** public SECURITY DEFINER functions executable by `authenticated`. A read-only catalog aggregate independently found:

| Catalog check | Count |
|---|---:|
| Public SECURITY DEFINER functions | 269 |
| Executable by `anon` | 0 |
| Executable by `authenticated` | 219 |
| Executable by `service_role` | 269 |
| Functions with a `search_path` function configuration | 269 |

The function-configuration breakdown was then read directly from `pg_proc.proconfig`:

| Function search_path | Count | Authenticated-executable | Anon-executable |
|---|---:|---:|---:|
| `search_path=""` | 267 | 219 | 0 |
| `search_path=pg_catalog` | 1 | 0 | 0 |
| `search_path=pg_catalog, public, auth` | 1 | 0 | 0 |

The two non-empty-path routines are `rls_auto_enable()` (pg_catalog only) and `nexo_capture_diagnostic_audit()` (pg_catalog, public, auth); both are service-role-only by their ACL, with no anon or authenticated EXECUTE. The latter resolves `auth.uid()` through the auth schema in its configured path and fully qualifies its public audit table. These two service-role-only functions still merit a separate owner/trigger-context review, but they are not part of the 219 authenticated-executable warning.

The existence of an authenticated-executable SECURITY DEFINER RPC is not, by itself, proof of a vulnerability: NEXO deliberately exposes some user-facing RPCs that enforce authorization inside the function. The catalog confirms all 219 authenticated-executable functions use an empty search_path, which is a positive hardening result, but it does not establish that each function's authorization logic is correct. Each function still needs an individual review of its body, grants, caller authorization and exposed purpose. Do not blanket-revoke EXECUTE from all 219 functions; doing so could break intended application flows. The separate internal-helper grant issue already listed in the M0 plan must be addressed only after the migration baseline/dependency review.

## 5. Additional performance warning — duplicate indexes

The advisor reports one duplicate-index finding on `public.message_reports`. Catalog inspection confirmed these exact definitions:

```sql
CREATE INDEX idx_message_reports_status
  ON public.message_reports USING btree (status, created_at DESC);

CREATE INDEX idx_nexo_message_reports_review
  ON public.message_reports USING btree (status, created_at DESC);
```

Both indexes reported `idx_scan = 0`, `idx_tup_read = 0`, and `idx_tup_fetch = 0`; each is 8 KiB. The database statistics reset timestamp was 19 November 2026 16:32 UTC, and the current database process started 13 December 2026 05:53 UTC. This means the zero counters cover the available statistics window since 19 November, but the window may not include every periodic/admin workload. No index was dropped. A future cleanup requires reviewing index definitions, all application query patterns, migration ownership and an observation period before proposing a drop in a separate migration.

## 6. Changelog and documentation review

- Supabase's current RLS guide was updated 7 December 2026 and documents the `(select auth.uid())` initPlan technique.
- Supabase's current password-security guide says leaked-password protection is Pro-plan-and-above.
- The 2026 Supabase changelog includes the CLI v3 breaking change that hosted-project operations now require explicit targeting/confirmation; the NEXO read-only migration helper uses an explicit `--remote` target and does not run database mutations.

## 7. Scope and next gates

- This review used Supabase issue reports and catalog-only SELECT queries. No application row data was read.
- No production policy, function grant, index, Auth setting, migration, or storage object changed.
- The 19-policy RLS review is complete; optimization implementation remains blocked on a disposable non-production replay/test environment and the full migration-baseline issue.
- The leaked-password-protection warning is blocked by the current Free plan; minimum-length/character configuration remains unverified.
- The 219 SECURITY DEFINER warnings need a separate per-function security review; the duplicate index needs a separate workload/ownership review.
- Keep Milestone 0 open until the outstanding emulator, complete baseline, non-production and device acceptance gates are genuinely passed.

# Source: docs/PROFILE_LOCK_HELPER_GRANT_REVIEW_20261213.md

# Profile-lock Helper EXECUTE Review — 13 December 2026

**Project:** NEXO (`ruerfdxpbywfyqtgzopi`)  
**Review mode:** Read-only Postgres catalog inspection  
**Status:** Proposed least-privilege grant change documented; no production ACL or function changed.

## 1. Helper definition and current ACL

Catalog inspection returned:

- Signature: `public.nexo_profile_lock_blocks_view(uuid, uuid)` (second parameter has default `auth.uid()`).
- Owner: `postgres`.
- Language/volatility/security: SQL, STABLE, SECURITY DEFINER.
- Function config: `search_path=""`.
- Current ACL: `postgres=X/postgres, authenticated=X/postgres, service_role=X/postgres`.
- Direct EXECUTE checks: `anon=false`, `authenticated=true`, `service_role=true`.

The body returns a boolean based on owner/viewer identity, existence of the owner's profile-privacy row, bidirectional block relationships and friendship status when the profile is locked. Because the helper accepts both owner and viewer IDs, direct client execution can query the relationship result for supplied identities. The intended design recorded in the M0 plan is to keep it internal and let the owning SECURITY DEFINER profile/read RPCs call it.

## 2. Eight current SECURITY DEFINER callers

A read-only scan of `pg_proc.prosrc` found eight callers. All are owned by `postgres`, are SECURITY DEFINER, and have `search_path=""`:

| Caller | Signature |
|---|---|
| `nexo_can_view_member_profile_media` | `(text)` |
| `nexo_get_member_friends` | `(uuid, integer, integer)` |
| `nexo_get_member_profile` | `(uuid)` |
| `nexo_posts_can_view_post` | `(uuid)` |
| `nexo_posts_get_member_profile` | `(uuid, integer, integer)` |
| `nexo_posts_get_member_reels` | `(uuid, integer, integer)` |
| `nexo_profile_albums_can_view_album` | `(uuid)` |
| `nexo_profile_pinned_post_get` | `(uuid)` |

All eight callers currently remain executable by `authenticated` and `service_role`, with `anon` execution denied. Since these functions execute with their `postgres` owner privileges, their nested calls to this helper should continue to resolve through the owner's EXECUTE privilege after the direct `authenticated` grant is removed. This still needs a disposable PostgreSQL regression test before deployment.

## 3. Proposed least-privilege ACL delta

After the full migration baseline/provenance issue is resolved and the exact forward migration is tested on a disposable non-production database, the intended ACL delta is limited to:

```sql
REVOKE EXECUTE
ON FUNCTION public.nexo_profile_lock_blocks_view(uuid, uuid)
FROM authenticated;

-- Preserve the existing service-role grant explicitly.
GRANT EXECUTE
ON FUNCTION public.nexo_profile_lock_blocks_view(uuid, uuid)
TO service_role;
```

Do not revoke from `postgres`; the function owner retains owner privileges. The current catalog already denies `anon`, so no anon grant needs to be introduced. Do not alter the helper body, its SECURITY DEFINER property, its empty search_path, its argument defaults or the eight public caller functions as part of this ACL-only change.

## 4. Required regression assertions before deployment

On the isolated PostgreSQL replay:

1. `has_function_privilege('authenticated', 'public.nexo_profile_lock_blocks_view(uuid,uuid)', 'EXECUTE')` is false.
2. `has_function_privilege('anon', ...)` is false.
3. `has_function_privilege('service_role', ...)` is true.
4. The `postgres` function owner retains EXECUTE.
5. All eight caller functions remain SECURITY DEFINER, owned by `postgres`, and configured with an empty search_path.
6. All eight caller functions retain their intended client grants and still successfully exercise their profile-lock/block filtering paths under synthetic test identities.
7. A negative direct authenticated RPC invocation of the helper is denied, while an authenticated caller invoking an authorized public caller still gets the expected filtered result.

## 5. Gate

This is a read-only review and ACL proposal, not a migration or production authorization. The actual change remains gated on the full ordered non-production baseline/replay and the regression suite above. No production database object, role grant, function, row, index, Auth setting, Storage object or migration ledger was changed.

# Source: docs/SECURITY_DEFINER_AUDIT_20261227.md

# NEXO SECURITY DEFINER Audit — 2026-12-27

**Destination project:** `jkulhszqwgfuyqnqhnes`  
**Method:** read-only PostgreSQL catalog inspection + repository SQL/source inspection.

## Live catalog inventory

The current destination contains **275 SECURITY DEFINER functions in the public schema**.

| Metric | Current destination |
|---|---:|
| Public SECURITY DEFINER functions | 275 |
| Private SECURITY DEFINER functions | 0 in the destination catalog at audit time |
| Public SECURITY DEFINER functions executable by `authenticated` | 259 |
| Public SECURITY DEFINER functions executable by `anon` | 4 |
| Public SECURITY DEFINER functions executable by PUBLIC | 4 |

The authenticated count is **not** a vulnerability count. Many are legitimate client RPC contracts that enforce their own authorization. The audit therefore separates normal client RPCs from policy-only/internal helpers.

## Direct anon/PUBLIC exposure

The four public-schema SECURITY DEFINER functions currently executable by `anon` are:

1. `public.nexo_check_registration_availability(text,text,text)`
2. `public.nexo_realtime_broadcast_feed_hint()`
3. `public.nexo_realtime_broadcast_message_event()`
4. `public.nexo_realtime_broadcast_notification_event()`

All four are outside the intended client RPC surface.

The new hardening migration revokes `PUBLIC`, `anon` and `authenticated` execution for these functions and retains trusted server execution.

## Policy-only SECURITY DEFINER helpers selected for private-schema isolation

The new migration isolates these policy/helper functions:

- `nexo_albums_can_delete`
- `nexo_albums_can_upload`
- `nexo_albums_can_view`
- `nexo_can_view_member_profile_media`
- `nexo_comments_can_delete_media`
- `nexo_comments_can_upload_media`
- `nexo_comments_can_view_media`
- `nexo_groups_can_delete_avatar`
- `nexo_groups_can_upload_avatar`
- `nexo_groups_can_view_avatar`
- `nexo_messaging_can_delete_unregistered_media`
- `nexo_messaging_can_upload_to_conversation`
- `nexo_messaging_can_view_conversation_member`
- `nexo_messaging_can_view_message`
- `nexo_messaging_is_active_conversation_member`
- `nexo_posts_can_delete_unregistered_media`
- `nexo_posts_can_upload_media`
- `nexo_posts_can_view_media`
- `nexo_profile_albums_can_delete_media`
- `nexo_profile_albums_can_upload`
- `nexo_profile_albums_can_view_media`
- `nexo_realtime_presence_can_publish`
- `nexo_realtime_presence_can_view`
- `nexo_stories_can_view_storage_path`

These are used by RLS/Storage policy evaluation and should not be direct Data API RPC contracts.

## Internal arbitrary-viewer helpers

The migration also removes client execution from:

- `public.nexo_profile_lock_blocks_view(uuid,uuid)`
- `public.nexo_stories_can_view(uuid,uuid)`
- `public.nexo_profile_albums_can_view_album(uuid)`

Their existing SECURITY DEFINER callers continue to execute with their owner context.

## MFA boundary

The destination currently lacks the private MFA helper boundary expected by the repository security invariants. The new migration:

- moves/retains `nexo_mfa_access_allowed()` and `nexo_mfa_pre_request()` in `private`;
- removes client execution from any remaining public copies;
- repoints MFA restrictive policies to the private helper;
- configures `authenticator.pgrst.db_pre_request` to use `private.nexo_mfa_pre_request`;
- locks both functions to an empty `search_path`.

## Migration and test

Migration:

`supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql`

Test coverage:

`supabase/tests/security_invariants.sql`

The migration was executed inside a transaction-scoped synthetic fixture on the separate `NEXO-Isolated-DB-Validation` project. The migration and assertions completed successfully; the transaction was rolled back.

The current destination was **not** modified by this hardening migration during the audit. This preserves migration-ledger integrity and keeps deployment on the normal migration path.

## Remaining audit scope

The remaining 259 authenticated-executable SECURITY DEFINER functions require per-function classification as either:

- legitimate client RPC with explicit caller authorization;
- internal function that should be revoked;
- policy helper that should move to `private`;
- trigger/worker function that should be service-role/postgres only.

This is a continuing P1 hardening stream. The current migration addresses the confirmed policy-only/internal exposure set without blindly revoking legitimate application RPCs.

# Source: docs/SECURITY_DEFINER_RPC_CLASSIFICATION_20261227.md

# Authenticated SECURITY DEFINER RPC classification — 2026-12-27

Live destination project: `jkulhszqwgfuyqnqhnes`. Read-only catalog inventory found **221** public-schema SECURITY DEFINER functions executable by `authenticated`.

Supabase documents that SECURITY DEFINER functions run with owner privileges and that execution grants form a separate API boundary; client-callable functions therefore require explicit authorization semantics. citeturn493893search0turn493893search1

| Function | Arguments | Classification | Basis / action |
|---|---|---|---|
| `nexo_albums_add_item` | `p_album_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_create` | `p_conversation_id uuid, p_title text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_is_active_member` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_items` | `p_album_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_list` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_remove_item` | `p_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_are_friends` | `p_user_one uuid, p_user_two uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_auth_sessions_get_my` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_auth_sessions_revoke` | `p_session_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_block_user` | `p_blocked_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_cancel_friend_request` | `p_request_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_create` | `p_title text, p_description text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_discover` | `p_search text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_get_members` | `p_conversation_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_join` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_leave` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_set_publisher` | `p_conversation_id uuid, p_target_user_id uuid, p_is_publisher boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_cleanup_custom_friend_list_audience_on_unfriend` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_comments_get_orphan_media_paths` | `p_older_than timestamp with time zone, p_limit integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_contact_qr_get_or_create` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_resolve` | `p_contact_code text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_revoke` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_rotate` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_submit_comment_report` | `p_comment_id uuid, p_reason text, p_details text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_submit_report` | `p_post_id uuid, p_attachment_id uuid, p_reason text, p_details text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_withdraw_own_comment_report` | `p_report_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_create_message_privacy_settings_for_verified_user` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_discover_members` | `p_search text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_get_conversation_public_keys` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_get_my_key_envelopes` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_register_public_key` | `p_device_id uuid, p_key_id text, p_public_key text, p_algorithm text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_revoke_public_key` | `p_key_id text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_set_conversation` | `p_conversation_id uuid, p_enabled boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_store_key_envelope` | `p_conversation_id uuid, p_user_id uuid, p_device_id uuid, p_key_version integer, p_encrypted_key_material text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_get_favorites` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_reset_preferences` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_set_post_feedback` | `p_post_id uuid, p_action text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_snooze_member` | `p_member_id uuid, p_days integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_toggle_favorite` | `p_member_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_follow_user` | `p_following_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_friend_list_custom_audience_list` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_friend_list_custom_audience_save` | `p_viewer_user_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_blocked_users` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_incoming_friend_requests` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_follow_list` | `p_target_user_id uuid, p_list_type text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_friends` | `p_target_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_profile` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_my_friends` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_my_profile_counts` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_outgoing_friend_request` | `p_receiver_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_relationship_status` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_restricted_users` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_accept_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_broadcast_invitation_event` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_groups_can_receive_invitation_broadcast` | `p_user_id uuid` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_groups_change_member_role` | `p_conversation_id uuid, p_member_id uuid, p_new_role text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_create` | `p_title text, p_description text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_decline_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_get_my_invitations` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_get_pending_invitations` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_invite` | `p_conversation_id uuid, p_invited_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_leave` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_remove_member` | `p_conversation_id uuid, p_member_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_revoke_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_set_invite_policy` | `p_conversation_id uuid, p_policy text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_update_profile` | `p_conversation_id uuid, p_title text, p_description text, p_avatar_path text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_guard_pending_message_request` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_handle_verified_user` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_is_user_blocked_by_me` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_is_user_restricted_by_me` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_add_reaction` | `p_message_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_can_send_private_message` | `p_sender_id uuid, p_recipient_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_can_use_typing_channel` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_delete_message` | `p_message_id uuid, p_delete_for text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_edit_text` | `p_message_id uuid, p_new_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_forward_text` | `p_source_message_id uuid, p_destination_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_chat_theme` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_my_message_requests` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_my_starred_messages` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_or_create_direct_conversation` | `p_user_one uuid, p_user_two uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_pinned_messages` | `p_conversation_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_unread_counts` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_conversation_read` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_delivered` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_read` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_pin_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_remove_reaction` | `p_message_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_reply_text` | `p_conversation_id uuid, p_reply_to_message_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_respond_to_message_request` | `p_request_id uuid, p_accept boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_search_messages` | `p_conversation_id uuid, p_search_query text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_attachment` | `p_conversation_id uuid, p_storage_path text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_post_share` | `p_conversation_id uuid, p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_text` | `p_conversation_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_text` | `p_conversation_id uuid, p_body text, p_client_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_set_chat_theme` | `p_conversation_id uuid, p_theme text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_set_disappearing_timer` | `p_conversation_id uuid, p_timer_seconds integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_star_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_start_direct_conversation` | `p_recipient_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_submit_report` | `p_reason text, p_details text, p_message_id uuid, p_reported_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_unpin_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_unstar_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_update_privacy` | `p_allow_messages_from text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_update_read_receipts` | `p_show_read_receipts boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_audit_history` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_comment_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_content_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_message_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_is_platform_admin` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_record_action` | `p_action_type text, p_target_type text, p_target_id uuid, p_reason text, p_metadata jsonb` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_review_content_report` | `p_report_id uuid, p_new_status text, p_resolution_note text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_review_message_report` | `p_report_id uuid, p_new_status text, p_resolution_note text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_can_publish_system` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_daily_birthdays` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_delete` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_feed` | `p_limit integer, p_offset integer, p_category text, p_unread_only boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_my_muted_conversations` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_preferences` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_unread_count` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_all_read` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_read` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_unread` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_on_follow` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_mention` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_message` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_missed_call` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_post_comment` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_post_reaction` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_story_view` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_publish_system` | `p_title text, p_body text, p_priority smallint` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_set_conversation_mute` | `p_conversation_id uuid, p_muted_until timestamp with time zone` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_update_preferences` | `p_preferences jsonb` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_add_comment` | `p_post_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_add_comment_reply` | `p_post_id uuid, p_body text, p_parent_comment_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_can_view_post` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_cleanup_comment_reactions_after_comment_status` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_cleanup_comment_reactions_after_post_visibility` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_create` | `p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_draft` | `p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_repost` | `p_post_id uuid, p_comment text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_with_background` | `p_content text, p_visibility text, p_background_style text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_delete` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_delete_comment` | `p_comment_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_discard_draft` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_enqueue_comment_media_cleanup` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_enqueue_post_comment_media_cleanup` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_get_attachments` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_background_styles` | `p_post_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_by_id` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comment_attachments` | `p_comment_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comment_reaction_summaries` | `p_comment_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comments_threaded` | `p_post_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comments_threaded_cursor` | `p_post_id uuid, p_after_created_at timestamp with time zone, p_after_comment_id uuid, p_limit integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed` | `p_limit integer, p_offset integer` | **Unsafe Direct-RPC Exposure** | Legacy feed RPC lacks the shared post visibility helper; preserve it for separate compatibility-safe remediation. |
| `nexo_posts_get_feed_cursor` | `p_scope text, p_limit integer, p_after_score double precision, p_after_favorite_priority integer, p_after_feedback_priority integer, p_after_created_at timestamp with time zone, p_after_post_id uuid, p_ranking_as_of timestamp with time zone` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_favorites` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_recommended` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_recommended_base` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_scoped` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_scoped_base` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_media` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_profile` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_reels` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_video_feed_scoped` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_publish_draft` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_register_attachment` | `p_post_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_register_comment_attachment` | `p_comment_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_toggle_comment_reaction` | `p_comment_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_toggle_reaction` | `p_post_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_update` | `p_post_id uuid, p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_update_comment` | `p_comment_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_can_publish` | `p_target_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_can_view` | `p_target_user_id uuid, p_visibility_type text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_get_last_active` | `p_target_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_update_last_active` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_create` | `p_title text, p_description text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_delete_empty` | `p_album_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_items` | `p_album_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_list` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_register_item` | `p_album_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_remove_item` | `p_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_reorder_items` | `p_album_id uuid, p_item_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_update` | `p_album_id uuid, p_title text, p_description text, p_visibility text, p_cover_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_add` | `p_item_type text, p_source_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_candidates` | `p_owner_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_list` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_remove` | `p_featured_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_reorder` | `p_item_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_pin_post` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_pinned_post_get` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_unpin_post` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_claim_batch` | `p_batch_size integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_deactivate_other_devices` | `p_keep_device_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_defer` | `p_notification_id uuid, p_next_attempt_at timestamp with time zone, p_reason text` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_enqueue_to_active_devices` | `p_recipient_id uuid, p_notification_type text, p_title text, p_body text, p_payload jsonb` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_get_my_delivery_status` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_get_my_devices` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_mark_delivered` | `p_notification_id uuid` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_mark_failed` | `p_notification_id uuid, p_failure_reason text` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_recover_stale_jobs` | `p_stale_minutes integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_register_device` | `p_device_token text, p_platform text, p_device_name text, p_app_version text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_remove_device` | `p_device_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_respond_friend_request` | `p_request_id uuid, p_decision text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_restrict_user` | `p_restricted_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_security_events_get_my` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_security_events_mark_read` | `p_event_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_send_friend_request` | `p_receiver_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_store_registration_metadata` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_stories_create` | `p_story_type text, p_caption text, p_visibility text, p_media_path text, p_mime_type text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_create_post_share` | `p_post_id uuid, p_caption text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_delete` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_feed` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_reactions` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_replies` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_viewers` | `p_story_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_mark_viewed` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_reply` | `p_story_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_set_reaction` | `p_story_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unblock_user` | `p_blocked_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unfollow_user` | `p_following_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unfriend_user` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unrestrict_user` | `p_restricted_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |

## Remediation drafted

Forward-only migration: `supabase/migrations/20261227110000_nexo_revoke_internal_security_definer_client_execute.sql`. It targets only the 26 clearly internal/trigger/worker routines, revoking `public`, `anon`, and `authenticated` EXECUTE while retaining `postgres`/service_role execution. It deliberately does not revoke legitimate client RPCs such as `nexo_notifications_can_publish_system` or `nexo_push_deactivate_other_devices`.

The known unsafe legacy `nexo_posts_get_feed(integer,integer)` remains a separate remediation item; do not blanket-revoke it because current Android Home uses the protected cursor feed path and compatibility behavior still needs isolated two-account validation.

## Validation status

- Live catalog inventory: **VERIFIED BY TEST / READ-ONLY CATALOG** — 221 functions enumerated.
- New ACL migration: **CODE ONLY / NOT APPLIED**.
- Isolated disposable validation DB: **NOT AVAILABLE**; do not recommend live application yet.
- Existing full `supabase/tests/security_invariants.sql`: previously **VERIFIED BY LIVE DESTINATION SQL TEST** before this new migration; rerun is required after any application.

# Source: docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md

# Semantic Auth, Storage and Platform Dependency Review

**Status: PARTIAL — selected high-impact dependency chains traced from migration definitions, policies, functions and jobs. Full 117-source call-graph review and runtime validation remain OPEN.**

This review supplements the lexical matrix in [MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md](MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md). A direct-token match is not a complete dependency; a negative token result is not evidence of independence.

## Confirmed source-level dependency chains

| Entry point / migration | Indirect dependency chain | Runtime implication |
|---|---|---|
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql and 20261204065511_nexo_per_session_management_and_revocation.sql | Restrictive public-table, Storage and Realtime policies call the shared nexo_mfa_access_allowed() helper. The helper evaluates auth.uid(), JWT AAL/session claims, auth.mfa_factors and auth.sessions. The later session migration replaces both the helper and pre-request hook definitions with live-session checks. | Needs genuine Auth sessions, MFA factor state, JWT claims and policy evaluation. SQL-only claim shims cannot prove Auth lifecycle or request behavior. |
| 20261204064551_nexo_mfa_realtime_enforcement.sql | Realtime messages restrictive policy calls the shared MFA/session helper; Realtime does not pass through the PostgREST pre-request hook. | Needs Realtime policy evaluation plus authenticated channel join/delivery. A successful REST request does not validate Realtime. |
| 20261226100000_nexo_mfa_internal_function_hardening.sql | Moves both MFA helpers from public to private, repoints named public MFA policies, updates the Storage restrictive policy, and configures authenticator.pgrst.db_pre_request to invoke the private hook. Existing policy references depend on the function object, not a textual schema name. | Needs schema exposure/configuration, role ACL, actual PostgREST hook invocation, and Storage policy checks. Catalog checks alone are insufficient. |
| 20261202000333_nexo_posts_unregistered_media_cleanup.sql | Storage DELETE policy calls nexo_posts_can_delete_unregistered_media(); that SECURITY DEFINER helper uses auth.uid(), storage.foldername(), storage.objects owner metadata, and public.post_attachments to prevent deletion of registered media. The policy's registered-media branch independently joins public.post_attachments to public.posts and checks author ownership. | Requires Storage metadata semantics and real Storage API deletion tests with synthetic objects; a PostgreSQL fixture can test only a deliberately faithful metadata/policy substitute. |
| 20261202094527_nexo_stories_foundation.sql | Story visibility is not a single-table check: nexo_stories_can_view() joins owner/viewer profiles, checks both account_status values, checks reciprocal user_blocks, then applies friendships or follower direction according to story visibility. nexo_stories_can_view_storage_path() resolves a Storage object path to a story and delegates to that audience helper. nexo_stories_feed() also delegates to the same helper. Story creation validates the authenticated active profile and verifies storage.objects bucket, path, owner and metadata size. The expiry cron reads vault.decrypted_secrets and calls net.http_post for the worker. | Needs Auth identity, profiles, blocks, friendships, follows, Storage object ownership/metadata, Vault, Cron and controlled pg_net HTTP capture. A feed-only SQL test does not prove Storage path authorization. |
| 20261203064624_nexo_push_event_driven_dispatch.sql | Notification trigger/function callers enqueue device rows through nexo_push_enqueue_to_active_devices(); it filters active devices and active profiles, reads two Vault secrets, and submits net.http_post. A transaction-local setting coalesces dispatch requests; enqueue failure is intentionally non-fatal because scheduled fallback processing remains. | Requires trigger transaction tests, synthetic Vault secrets and local-only HTTP capture. Queue persistence, HTTP enqueue and worker delivery are distinct assertions. The complete upstream trigger call graph remains to be enumerated. |
| 20261202052806_nexo_call_lifecycle_reliability.sql | pg_cron invokes nexo_calls_expire_stale_invitations() directly; the function updates call and participant terminal states. | Requires pg_cron execution-context and idempotent state-transition tests; does not require a worker secret for this specific expiry job. |
| 20261202064310_nexo_call_provider_cleanup_queue.sql | A call_sessions status transition trigger creates durable cleanup jobs. Service-role-only RPCs claim, complete and fail jobs; the scheduled job reads Vault secrets and invokes the external cleanup worker through net.http_post. Provider integration is a separate worker boundary. | Validate trigger/queue retry semantics in PostgreSQL, then test the provider worker separately with a disposable provider stub. Cron/Vault/pg_net are required for scheduled dispatch, not for the trigger's durable enqueue itself. |

## Newly traced transitive chains (26 December 2026)

### Story audience and media authorization

Source inspection of the complete story foundation migration established these dependency edges:

- nexo_stories_feed() → nexo_stories_can_view(story_id, auth.uid()).
- nexo_stories_can_view_storage_path(path) → matching public.stories.media_path → nexo_stories_can_view(story_id, auth.uid()).
- nexo_stories_can_view() → public.profiles (owner and viewer active state), public.user_blocks (both block directions), public.friendships (either normalized pair orientation) and public.user_follows (viewer follows story owner).
- nexo_stories_create() → auth.uid() + active public.profiles + storage.objects lookup by bucket/path/owner + metadata size.
- Storage policies call the path helper; the helper then applies the same story audience rules as the feed.

This means a Storage authorization fixture must include the complete social relationship and account-status dependency, not just a fake storage.objects row. It also means story visibility can regress through a helper dependency even when the Storage policy expression itself is unchanged.

### Session revocation and MFA request enforcement

Source inspection of the per-session migration established:

- nexo_push_register_device() → auth.uid() + active public.profiles + auth.jwt()->>'session_id' → public.user_devices.auth_session_id.
- nexo_auth_sessions_get_my() → current JWT session_id + auth.sessions (including expiry and refresh metadata).
- nexo_auth_sessions_revoke() → current JWT session guard + target auth.sessions row lock + disables matching public.user_devices + deletes the target auth.sessions row + writes public.nexo_security_events.
- The migration replaces nexo_mfa_pre_request() to require a syntactically valid session claim and a matching live Auth session for authenticated Data API requests, in addition to the verified-factor/AAL2 check established earlier.
- The later private-function hardening migration moves the final hook/helper definitions and repoints policy references. Migration-order analysis must therefore resolve the final function body and schema, not stop at the original MFA migration.

These are direct Auth-platform dependencies. A SQL-only test can inspect state-transition logic but cannot prove that deleting an Auth session invalidates a previously issued JWT on the next PostgREST request.

## Security invariant regression corrected

The forward-only MFA hardening migration moves the helper functions to private, but supabase/tests/security_invariants.sql still referenced the old public signatures and expected the hook's old client-role grants.

Updated the invariant source to:
- Resolve both helpers under private.
- Assert that the old public RPC signatures are absent.
- Assert the private hook execute grants for anon, authenticated and service_role (internal PostgREST request-role contract).
- Assert the private policy helper is executable by authenticated/service_role but not anon.
- Assert the authenticator role setting points to private.nexo_mfa_pre_request.
- Exercise the private helper/hook for the existing revoked-session synthetic-claim assertions.

This is a source correction only. The SQL invariant suite has **not** been executed against PostgreSQL or Supabase after the edit.

## Remaining semantic review

1. Trace every SECURITY DEFINER function called by policies, triggers, RPCs and scheduled jobs, including transitive helper calls, across all 112 ledger migrations.
2. Resolve all trigger-to-function and policy-to-function edges, including notification event producers and the complete upstream caller set for push enqueue.
3. Review dynamic SQL, extension functions, ownership, grants, search_path, schema exposure and function replacement order; token scans alone do not cover these.
4. Review migration-order effects where later migrations replace functions or policies, including the three held tracked-only candidates.
5. Turn each platform edge into a disposable runtime assertion once a usable Auth/PostgREST/Storage/Realtime/Cron/Vault/pg_net environment is available.

## Evidence boundary

- Source files were fetched from GitHub main and inspected; the security invariant file was edited to match the current private-helper contract.
- The newly documented story and session chains are source-level dependency findings, not executed assertions.
- No PostgreSQL SQL suite, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run as part of this source review.
- The disposable Data API remains blocked by the previously observed HTTP 402 exceed_storage_size_quota; hosted PostgreSQL runner allocation remains unavailable.
- No production database, live data, production secret, billing/quota setting, APK or release was touched.
- The active Isolated Database Validation and Migration Readiness milestone remains OPEN.

## Notification producer and audit-trigger graph (26 December 2026)

Source inspection of the notification migrations adds these producer-to-writer edges:

- Friend-request insert trigger → recipient notification preference → nexo_notifications_record().
- Friend-request acceptance trigger → sender preference → nexo_notifications_record() → nexo_push_enqueue_to_active_devices() when the writer returns a notification ID. The subsequent push-block-guard migration explicitly changes the earlier implementation so a suppressed inbox event cannot still enqueue a push; final-state analysis must use the replacement function.
- Group invitation insert trigger → invited-user group preference + conversation title → nexo_notifications_record(). This migration version writes the inbox row; later candidate migrations must be reviewed separately before claiming push coverage.
- Message insert trigger → conversation type + active conversation members + per-user preferences + conversation mute settings + member mute state + direct-message restriction state → nexo_notifications_record(). This producer does not itself call push enqueue in the inspected definition.
- Post reaction/comment triggers → active, non-deleted post author + recipient preference → nexo_notifications_record() → push enqueue only when the central writer returns an ID.
- Follow insert trigger → following-user preference → central writer → push enqueue.
- Missed-call status transition trigger → unjoined invited participants + calls preference → central writer → push enqueue.
- Mention triggers on posts/comments → username lookup + post visibility/friendship/follower checks + block checks + mention preference → central writer → push enqueue.
- Story-view insert trigger → story owner/expiry + story-view preference + reciprocal block check → central writer. The story-view table's intended write path is the story-mark-viewed RPC, which first checks the shared story audience helper.
- Daily birthday cron → active profiles + member_private DOB + profile_privacy DOB visibility + friendship + recipient preference → central writer → push enqueue. Its date boundary is explicitly Asia/Dhaka; scheduler execution and timezone behavior need isolated runtime assertions.
- System announcement RPC → admin predicate (nexo_platform_admins + active profile) → announcement row → active recipients/preferences → central writer → push enqueue.

The shared nexo_notifications_record() is a second-line gate: it rejects missing/invalid recipient data, self-events, inactive recipients, inactive actors, and either-direction blocks before inserting/upserting the unread grouped notification. Push callers that test its returned ID inherit that suppression. The first friend-acceptance implementation did not gate push on this return value; the later push-block-guard migration fixes that ordering. This is a concrete migration-replacement dependency, not merely a token match.

The notification audit trigger added to public.member_notifications calls nexo_capture_diagnostic_audit(). That SECURITY DEFINER trigger function calls auth.uid(), records only actor/table/operation/changed-column names/transaction ID, and deliberately omits unauthenticated service/background writes. Its dynamic installation loop attaches the audit trigger to public tables existing at that migration point; later-created tables are not automatically covered unless a later migration adds a trigger explicitly. The separate member_notifications trigger is an explicit later attachment.

Runtime test implications:
- Verify both the final replacement trigger function and actual trigger bindings after the entire migration sequence; testing the earlier definition alone would miss the push-suppression fix.
- Exercise notification writer suppression (inactive actor/recipient, self-event, reciprocal block), preference off, mute/restriction, grouped inbox upsert, and push enqueue as separate assertions.
- Verify cron job registration separately from execution, and use synthetic DOB/privacy/friendship rows only.
- Validate audit attribution and changed-column metadata with synthetic rows; assert that values and sensitive row payloads are not persisted.
- None of these producer chains has been runtime-executed in this review.

## Profile-lock helper privilege and owner-context dependency (26 December 2026)

The profile-lock migration defines `public.nexo_profile_lock_blocks_view(uuid,uuid)` as a `SECURITY DEFINER` helper with an empty search path. Its second argument defaults to `auth.uid()`, but the function body evaluates the supplied viewer UUID and does not require that value to equal the authenticated caller.

The migration explicitly grants EXECUTE to `authenticated` and `service_role` after revoking PUBLIC/anon. That makes the helper directly callable as an authenticated RPC with caller-selected owner/viewer UUID pairs. The read-only catalog review recorded in `docs/DATABASE_ACCESS_REVIEW.md` confirms the live ACL at audit time was authenticated=true, anon=false, service_role=true. This is a narrow privacy-information exposure candidate, not evidence of exploitation.

The helper is an internal dependency of eight SECURITY DEFINER callers, all recorded as postgres-owned in the catalog review:

1. `nexo_can_view_member_profile_media(text)`
2. `nexo_get_member_friends(uuid,integer,integer)`
3. `nexo_get_member_profile(uuid)`
4. `nexo_posts_can_view_post(uuid)`
5. `nexo_posts_get_member_profile(uuid,integer,integer)`
6. `nexo_posts_get_member_reels(uuid,integer,integer)`
7. `nexo_profile_albums_can_view_album(uuid)`
8. `nexo_profile_pinned_post_get(uuid)`

The existing `supabase/tests/security_invariants.sql` already expresses the intended least-privilege contract: authenticated and anon must not execute the helper directly; service_role retains EXECUTE; all eight callers remain postgres-owned SECURITY DEFINER functions and retain the helper reference. This is a test contract only. The inspected migration history still contains the authenticated grant, and no corrective forward migration has been deployed or added as part of this review.

**Safe remediation boundary:** do not alter the connected production ACL and do not insert an unverified migration into the unreconciled history. Once the migration baseline is reconciled and a disposable replay is available, prepare a narrow forward migration revoking direct authenticated EXECUTE while preserving the owner-context helper calls. Validate both the ACL and all eight caller paths before any production deployment is considered.

Runtime acceptance assertions:
- authenticated and anon direct EXECUTE are false; service_role EXECUTE is true;
- each of the eight callers remains SECURITY DEFINER, postgres-owned, and references the helper;
- two-account tests prove profile, DOB, friend-list, post/feed/Reels, album/media and pinned-post visibility still enforce lock/block/friend rules;
- no client-facing endpoint exposes the helper's arbitrary viewer parameter through another wrapper.

The source-level security invariant exists, but neither it nor the eight caller paths were executed in PostgreSQL during this review. Keep this item classified as **source-confirmed, runtime-unverified, remediation gated by migration reconciliation**.

## Storage-policy helper exposure and caller graph (26 December 2026)

Source review of `20261205120435_20261205152000_nexo_post_comment_media.sql` identified three SECURITY DEFINER predicates in the exposed `public` schema:

- `nexo_comments_can_upload_media(text)` checks the caller's Auth identity, the three-segment storage path (caller UUID / post UUID / comment UUID), comment authorship/status, active post state, allowed reply depth and shared post visibility.
- `nexo_comments_can_view_media(text)` checks whether the supplied path belongs to an active comment attachment whose post passes `nexo_posts_can_view_post()`. It does not independently reject a null Auth identity; its effective identity boundary is inherited from the post-visibility helper.
- `nexo_comments_can_delete_media(text)` permits deletion for a registered attachment's comment author or post author; otherwise it permits only a caller-owned, unregistered object under the caller's expected path structure.

The same migration grants EXECUTE on all three functions to `authenticated`. Repository-wide exact-name code search found their only source references are the three Storage RLS policies (INSERT, SELECT and DELETE) in that migration; no other migration, RPC or application caller was found. They therefore appear to be Storage-policy implementation helpers rather than intended client RPCs. Because they are in `public` and authenticated-callable, they are eligible for direct PostgREST RPC exposure where the public schema is exposed. The boolean path predicates may provide a narrow path/authorization oracle; this is a hardening candidate, not evidence of exploitation or demonstrated data disclosure.

**Remediation direction (not applied):** after migration provenance is reconciled and isolated replay is available, consider moving these policy-only helpers to the existing unexposed `private` schema and updating the three Storage policy expressions. Preserve the required `USAGE` and `EXECUTE` permissions for the Storage policy evaluation role; do not simply revoke authenticated EXECUTE while the policies still reference the public functions. Verify the actual API schema-exposure configuration before treating schema relocation as sufficient.

Runtime acceptance assertions:
- the three Storage policies reference the final private helper signatures and preserve their INSERT/SELECT/DELETE scopes;
- authenticated Storage upload/read/delete requests still pass and fail for the intended synthetic owner, comment author, post author, visible viewer, blocked viewer, and unrelated viewer cases;
- registered comment media cannot be deleted by an unrelated caller, and unregistered cleanup remains limited to the uploading owner;
- the helper signatures are not exposed as public PostgREST RPC endpoints, while policy evaluation retains required role/schema privileges;
- all three functions retain SECURITY DEFINER, an empty search_path, and the intended caller-identity/path checks.

**Evidence boundary:** migration source inspection and exact-name repository search only. No SQL, PostgreSQL, Storage API or PostgREST runtime test was executed. The milestone remains OPEN.

## Story and profile-album policy helper exposure; migration replacement conflict (26 December 2026)

### Story audience helper — authenticated arbitrary-viewer predicate

The story foundation defines `public.nexo_stories_can_view(p_story_id, p_viewer_id default auth.uid())` as STABLE SECURITY DEFINER with an empty search_path. Its body evaluates the supplied viewer UUID and does not bind it to `auth.uid()`. It returns a boolean after evaluating story expiry, both profiles' active state, reciprocal blocks, friendship orientation or follower direction.

The migration sequence contains a concrete grant regression:
- `20261202094941_nexo_stories_internal_visibility_helper.sql` revokes EXECUTE from PUBLIC, anon **and authenticated**, explicitly describing the arbitrary-viewer helper as internal.
- `20261205122651_20261205161000_nexo_story_visibility_grants.sql` later grants EXECUTE back to authenticated on both `nexo_stories_can_view(uuid,uuid)` and `nexo_stories_can_view_storage_path(text)`.

The later migration therefore reverses the earlier internal-only ACL for the arbitrary-viewer helper. Exact-name source search found the helper is used by the story feed, storage-path predicate and SECURITY DEFINER story RPCs (including reactions/replies and viewer listing); no client feature needs to supply an arbitrary viewer UUID. This is a source-confirmed potential story-audience relationship oracle, not evidence of exploitation or story-content disclosure.

**Remediation direction (not applied):** after migration order and provenance are reconciled, prepare a forward-only migration that removes authenticated direct EXECUTE from `nexo_stories_can_view(uuid,uuid)`, retaining the owner-context calls from SECURITY DEFINER functions. Keep the Storage policy's separate path predicate working; consider relocating that policy-only predicate to `private` with a corresponding Storage policy rewrite if schema exposure is verified. Do not revoke the path predicate's role privileges without first preserving policy evaluation.

### Profile-album policy predicates

The profile-album migration defines four SECURITY DEFINER helpers with empty search_path: `nexo_profile_albums_can_view_album(uuid)`, `nexo_profile_albums_can_upload(text)`, `nexo_profile_albums_can_view_media(text)` and `nexo_profile_albums_can_delete_media(text)`. It grants all four to authenticated. Source inspection shows the album-visibility helper is called by SECURITY DEFINER album/featured-item functions and the media-view helper; the other three are used by Storage INSERT/SELECT/DELETE policies. The three Storage predicates bind checks to `auth.uid()` and the caller's path/album owner, while the album visibility predicate uses the current caller's profile visibility, block and friendship/follower state.

These helpers are also eligible for direct RPC exposure in the public schema. The album-visibility helper appears internal and does not require a client direct grant if its SECURITY DEFINER callers retain owner-context execution. The three policy predicates have the same policy-execution constraint as comment-media helpers: move them to an unexposed schema and rewrite the policies together rather than blindly revoking authenticated EXECUTE.

### Isolated acceptance requirements

- Story helper: authenticated direct EXECUTE denied; anon denied; required SECURITY DEFINER callers retain owner-context execution; two-account tests prove story feed, reactions, replies, viewer listing and Storage media access remain correct for public/friends/followers, blocked, expired and inactive-profile cases.
- Profile albums: direct RPC access to internal visibility helper denied; Storage upload/view/delete policies still evaluate for owner, eligible viewer, blocked viewer and unrelated viewer; registered media cannot be removed by unrelated callers.
- Catalog assertions verify owner, SECURITY DEFINER, empty search_path, final ACL, private-schema usage and exact final policy expressions after ordered replay.
- These are source-level migration findings only. No SQL, PostgreSQL, PostgREST or Storage API runtime test was executed; no migration or ACL was changed.

## Conversation-member RLS helper — direct RPC exposure candidate (26 December 2026)

Source inspection of `20261202104816_nexo_broadcast_channels.sql` identified `public.nexo_messaging_can_view_conversation_member(uuid,uuid)` as a policy-only predicate with a broader direct-call surface:

- It is SECURITY DEFINER with an empty search_path and is granted EXECUTE to `authenticated`.
- The `conversation_members` SELECT policy calls it for each candidate row, passing the row's conversation and target user IDs.
- Its body verifies that the caller is an active member of the conversation, then returns whether the caller-selected target user is also an active member. For non-channel conversations it returns true for any target member; for channels it additionally restricts target identities to self or channel admins.
- Exact-name repository search found only the function definition/grant and its RLS policy as source callers. No Android or other RPC caller was found.

The policy needs the predicate to evaluate other rows, so a blind authenticated EXECUTE revoke would break policy evaluation. However, because the same function is exposed in `public`, an authenticated client can call it directly with arbitrary conversation and target-user IDs, turning the RLS helper into a membership-probing RPC. This is a source-confirmed exposure candidate, not evidence of exploitation or a demonstrated disclosure of message content.

**Remediation direction (not applied):** after migration baseline reconciliation and disposable replay, move this policy-only helper into the unexposed `private` schema (or another verified non-API schema), rewrite the SELECT policy to reference it, and grant only the schema/function privileges required for RLS evaluation. Verify the actual PostgREST exposed-schema configuration. Do not simply revoke authenticated execution while the policy still references the public function.

**Isolated acceptance:** confirm the final policy references the private helper; authenticated users can still select only rows allowed by the policy; direct `/rpc/nexo_messaging_can_view_conversation_member` is unavailable through PostgREST; synthetic direct/group/channel membership cases preserve expected participant visibility; unrelated and non-member targets cannot be probed; owner, SECURITY DEFINER, empty search_path, schema USAGE and effective policy-role EXECUTE are verified after full ordered replay.

**Evidence boundary:** source inspection and exact-name GitHub search only. No SQL/Python suite, PostgreSQL runtime, PostgREST request or two-account test was executed. No migration, ACL, production database or live data was changed. The milestone remains OPEN.

## Member follow-list profile-lock enforcement gap (26 December 2026)

Source review found a likely privacy enforcement inconsistency between the member friends-list and member follow-list RPCs:

- `nexo_get_member_friends(uuid,integer,integer)` is explicitly patched in `20261204070906_nexo_profile_lock_privacy_enforcement.sql` to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and reject access when the target profile is locked for the viewer.
- `nexo_get_member_follow_list(uuid,text,integer,integer)`, defined in `20261202085012_nexo_member_follow_list_view.sql`, checks account status, friend-list visibility, friendship/custom audience, reciprocal blocks and per-listed-member field redaction, but the inspected function body does not call the profile-lock helper.
- Exact-name repository search found the follow-list RPC used by `FriendsRepository.loadMemberFollowList`; the profile-lock enforcement migration contains a targeted replacement for the friends-list RPC but no equivalent follow-list replacement.

**Potential impact:** a viewer who should be denied access to a locked member's profile may still obtain the target's follower/following list when the separate friend-list visibility setting permits it. This is a source-level authorization gap candidate; no live request or two-account runtime test has demonstrated exposure. The product contract must confirm whether profile lock is intended to cover follow lists (the adjacent friends-list patch strongly suggests it is).

**Remediation direction (not applied):** after migration baseline reconciliation, add a forward-only replacement of `nexo_get_member_follow_list` that applies the same profile-lock gate immediately after validating that the target profile exists and before returning any relationship rows. Preserve its existing public RPC signature, pagination, audience checks, reciprocal-block checks, and field-level redaction. Validate both `followers` and `following` list types for locked/unlocked profiles, accepted/unaccepted friendship, custom audience, reciprocal blocks, inactive accounts and self-access behavior. Do not edit the historical migration or apply a production change.

**Evidence boundary:** migration and Android caller source inspection plus exact-name repository search only. No Python suite, PostgreSQL runtime, PostgREST request or synthetic two-account test was executed. Milestone remains OPEN.

## Member follow-list profile-lock gap — disposable PostgreSQL reproduction (26 December 2026)

The existing non-production Supabase project `NEXO-Isolated-DB-Validation` (PostgreSQL 17.12, Mumbai) was checked before execution. Its public schema had no NEXO application tables or follow-list RPC, so the test did not modify or rely on an existing application schema.

A transaction-scoped, schema-isolated fixture was created with synthetic viewer A, locked target B and listed member C. It used the source-derived profile-lock helper and a faithful schema-qualified copy of the current follow-list RPC definition from `20261202085012_nexo_member_follow_list_view.sql`. The real `auth.uid()` function was driven by a synthetic request claim. The SQL transaction ended in ROLLBACK.

**Observed PostgreSQL result:** the lock helper returned `true` for non-friend A viewing locked B, but the current follow-list RPC returned C for both `followers` and `following` when B's independent `friend_list_visibility` was `public`. An eligible A-B friendship made the lock helper return `false` and preserved access. An A-B block caused the RPC to reject access. No assertion raised an exception.

Post-run catalog verification confirmed the temporary schema was absent, the public schema still had zero application tables, and `public.profiles` remained absent. This is actual PostgreSQL 17.12 execution evidence for the source-derived function in an isolated synthetic schema. It is **not** a full migration replay, proof of the deployed production function, or PostgREST/API integration test.

**Conclusion:** the suspected source-level gap is now reproduced at the PostgreSQL function-logic level. Keep remediation gated on authoritative baseline reconciliation and full ordered disposable replay. The next acceptance step is a reusable fixture covering friends/follow list parity, public/friends/custom audiences, both list directions, inactive targets, reciprocal blocks, listed-user field redaction and cleanup. Do not apply a production migration or change production data.

## Migration-level prerequisite closure and remaining untraced edges (26 December 2026)

The linked migration-by-migration platform prerequisite matrix now overlays the lexical inventory with the migration-specific effective dependencies established by this semantic review. It explicitly classifies the four tracked-only candidates and the forward-only MFA hardening source, and separates PostgreSQL fixture coverage from Auth, PostgREST, Storage, Realtime and scheduled-worker requirements.

### Final-state replacement rules for replay

- Resolve the last definition of each replaced function and the last policy/trigger binding after all applicable migrations. In particular: the story helper's internal revoke is later reversed by the story-visibility grant migration; the friend-accept push implementation is corrected by the push-block guard; the per-session migration replaces the original MFA pre-request hook; and the MFA hardening candidate moves the final helper/hook to private.
- Treat push queue persistence, Vault lookup, pg_net enqueue, scheduled worker execution and external delivery as distinct gates. The friend/group candidate inherits Vault/pg_net requirements through the shared enqueue helper even though those platform tokens are absent from the candidate file itself.
- Treat Storage object metadata/policy evaluation as distinct from ordinary PostgreSQL tables. A synthetic storage.objects row can test predicate logic but cannot prove Storage API ownership or signed URL behavior.
- Treat Realtime publication membership, SQL authorization and actual authenticated channel delivery as separate gates; PostgREST request success is not a substitute for Realtime authorization.
- Treat auth.uid()/claim shims as SQL fixture support only. They do not validate signed JWT trust, Auth factor/session lifecycle, PostgREST role mapping or request-hook invocation.

### Residual semantic work

This pass closes the platform prerequisite classification for the source edges documented above, but it does not claim every transitive call edge across every migration has been exhaustively proven. The remaining semantic audit must still inspect dynamic SQL, all policy-to-function references, all trigger bindings after replacement, extension ownership/configuration, schema exposure, function ACLs and later migration replacements. Any untraced call edge remains unverified rather than being classified as independent.

No migration was reordered, no tracked-only source was inserted into the ledger, no SQL was applied to production, and no runtime gate was inferred from static inspection. The milestone remains OPEN.

# Source: docs/STORY_HIGHLIGHTS_DESIGN.md

# Story Highlights — implementation contract

**Status:** Design prepared; implementation is blocked pending migration-history reconciliation.  
**Product behavior:** Profile owners can create named, permanent Story Highlight collections, choose a cover, order collections and items, and choose an audience. Other members see only collections and items they are authorized to view.

## Non-negotiable lifecycle rules

1. Stories remain 24-hour content. Highlighting a Story must never extend its expires_at, clear deleted_at, or change the Story feed's expiry rules.
2. A Highlight owns an independent copy of media. The copy lives in the existing private nexo-story-media bucket under the owner's namespace, e.g. <user-id>/highlights/<uuid>/<filename>. The Story expiry worker may delete the original Story object without deleting the Highlight copy.
3. Text Stories copy their text into the Highlight item. Image/video Stories copy the media object and retain the validated MIME type. Reference-only post_share Stories are not eligible for Highlights in the first release because their original-post privacy can change independently.
4. Deleting or expiring the source Story does not delete the Highlight item. The source Story ID is nullable and becomes null when the source row is hard-deleted. The copied content remains subject to the stored source audience.
5. Removing an item, deleting a collection, or deleting the account queues copied media for cleanup. A worker removes Storage objects first and deletes queue rows only after successful removal. A failed Storage deletion remains retryable.
6. Never expose a Storage path or a long-lived public URL. Highlight reads use authenticated RPCs and short-lived signed URLs after a live authorization check.

## Audience and privacy model

Each collection stores the audience selected by its owner (public, friends, or followers). Each item also stores the audience of its source Story at the moment it is highlighted. A viewer must pass both audience checks at read time, and must not be blocked in either direction. Friend/follower relationships and account status are evaluated live; an audience that becomes narrower because a relationship changes must immediately stop granting access. The collection audience can narrow access but can never widen the source Story audience.

Profile-lock/privacy checks must be applied consistently with the existing member-profile visibility contract. A hidden or locked profile must not leak collection titles, covers, item counts, captions, media paths, or viewer identities.

## Proposed schema and RPC surface

- story_highlights: owner, title (1–40 chars), collection visibility, optional cover item ID, stable sort position, timestamps.
- story_highlight_items: collection, nullable source Story ID, copied media path (nullable for text), Story type (text, image, video), copied caption, MIME type, source visibility, stable item position, timestamps.
- story_highlight_media_cleanup_queue: unique Storage path and enqueue timestamp; inaccessible directly to client roles.
- Authenticated RPCs:
  - nexo_stories_get_highlight_sources(): owner-only list of the caller's still-live, non-deleted, non-share Stories that may be highlighted.
  - nexo_stories_create_highlight(title, story_id, copied_media_path): create a collection and first item atomically; validate ownership, active account, live Story, exact source audience, media type, owner-prefixed copied path and existence of the copied Storage object.
  - nexo_stories_add_highlight_item(highlight_id, story_id, copied_media_path): append an eligible Story only when its source audience can be safely intersected with the collection audience; reject duplicates and enforce collection/item limits.
  - nexo_stories_get_highlights(member_id) and nexo_stories_get_highlight_items(highlight_id): return only rows passing live owner, block, audience and profile-visibility checks.
  - nexo_stories_set_highlight_cover(highlight_id, item_id), nexo_stories_reorder_highlights(ids), nexo_stories_reorder_highlight_items(highlight_id, ids): owner-only operations that validate complete, duplicate-free membership before changing order.
  - nexo_stories_remove_highlight_item(highlight_id, item_id) and nexo_stories_delete_highlight(highlight_id): owner-only removal with cleanup queueing.
- Storage read authorization must extend the existing nexo_stories_can_view_storage_path helper to resolve either an active Story media path or an authorized Highlight item path. Existing Story authorization must remain unchanged.
- Storage insert/delete policies remain owner-prefix scoped. No direct anon or authenticated table grants are added; tables use RLS and all client access goes through narrow RPCs.
- The expiry worker must keep its existing Story cleanup semantics and add a separate bounded pass for the Highlight cleanup queue. It must never select Highlight objects based on Story expiry.

## Android delivery

- Add repository models and RPC methods for source selection, collection CRUD, item loading, cover selection and ordering.
- Add a profile Highlights strip to both own and other-member profiles. Owner controls (create/add/remove, cover, reorder, delete) are shown only on the owner's profile; other members receive read-only cards.
- Add a compact create dialog (title, eligible Story picker, audience selector) and a viewer that uses signed media URLs. Explain that effective access is the intersection of the Highlight audience and each source Story's audience.
- Keep the section absent when the viewer cannot view profile details. Do not infer permission from a hidden UI control; the RPC and Storage policy remain authoritative.
- Add JVM/Compose tests for models, limits, ordering, empty states, owner controls and hidden-profile behavior, plus two-account integration assertions for owner/friend/follower/non-friend/blocked users, audience narrowing, source expiry/deletion and cleanup retry.

## Migration-history gate

The live project and repository were compared on 5 December 2026: 110 tracked migration files and 110 live migration records. A normalized feature-name comparison maps 109 live records to tracked SQL sources; one tracked file (posts_foundation) has no live-name match and one live record (nexo_call_lifecycle_reliability, version 20261202052806) has no tracked source. However, only 35 entries match both the exact 14-digit version and migration name; 74 mapped migrations have version/name timestamp drift. The inbox-summary source was recovered as supabase/migrations/20261201175904_nexo_messaging_inbox_summaries.sql. See docs/MIGRATION_RECONCILIATION.csv for the per-file mapping. The migration history must be reconciled using the per-file mapping in docs/MIGRATION_RECONCILIATION.csv before applying another social-schema migration.

The connected tools can inspect and apply remote SQL but do not provide the required local supabase migration new / supabase db pull / migration repair / local replay workflow in this session. Do not use apply_migration to bypass that gate, and do not make client-only UI that claims Highlights are saved. The inbox-summary migration source has been reconstructed from the live pg_proc definition and ACL; the remaining call-lifecycle migration source must be recovered or safely baselined. The migration map shows 74 additional files whose feature names map but whose version numbers differ from the applied history. Once a linked CLI environment is available, reconcile versions with the CLI's migration repair workflow, review a full local replay, run security advisors, then generate/deploy the Highlights migration and verify its RPC/Storage contract.

# Source: docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md

# NEXO Cross-Account Supabase Migration — Destination Readiness and Source Inventory

**Assessment date:** 26 December 2026  
**Status:** Destination reachable; application migration NOT READY  
**Scope:** Read-only destination catalog/configuration inspection and repository source inventory  
**Production boundary:** The original production project was not queried, exported, modified, paused, or reconfigured during this assessment. No live data or secrets were copied.

## 1. Destination identity and health

| Field | Verified value |
|---|---|
| Supabase organization | `NEXO` |
| Organization ID | `xzxvwxnguftennvkooxv` |
| Destination project | `NEXO` |
| Project ref | `jkulhszqwgfuyqnqhnes` |
| Region | `ap-northeast-1` (Tokyo) |
| Status | `ACTIVE_HEALTHY` |
| PostgreSQL | `17.12.0.012` |

**Region correction:** This destination project is in Tokyo. The separate pre-existing `NEXO-Isolated-DB-Validation` project is the one in Mumbai (`ap-south-1`). Do not confuse the two projects.

The destination organization ID differs from the original NEXO organization's ID, so the new project is under the separately connected destination organization.

## 2. Destination catalog preflight

All checks below were read-only. The destination has Supabase platform schemas and managed objects, but no NEXO application schema has been replayed.

| Area | Observed state | Readiness |
|---|---|---|
| Project/database | Active, PostgreSQL 17.12 | PASS |
| Core roles | `anon`, `authenticated`, `service_role`, `authenticator`, `postgres` present | PASS |
| Auth platform schema | Present; `auth.users` has 0 rows | Platform present; NEXO Auth config unverified |
| NEXO application relations | No tables/views/materialized views in `public` | EMPTY as expected |
| Project migration ledger | Supabase project migration list is empty | EMPTY |
| Auth platform migration history | 85 platform migration records | Not NEXO migration history |
| Storage platform schema | Present; 0 buckets and 0 objects | EMPTY |
| Storage platform migration history | 84 platform migration records | Not NEXO migration history |
| Realtime platform schema | Present; `supabase_realtime` publication exists | Platform present |
| Realtime publication membership | No tables currently published | NOT CONFIGURED |
| Realtime platform migration history | 101 platform migration records | Not NEXO migration history |
| Vault | `supabase_vault` installed; 0 secret metadata rows | EMPTY |
| `pg_cron` | Available version 1.6.4; not installed | BLOCKED |
| `pg_net` | Available version 0.20.4; not installed | BLOCKED |
| PostgREST pre-request hook | `pgrst.db_pre_request` absent; authenticator role config has no hook | NOT CONFIGURED |
| Edge Functions | No functions deployed | EMPTY |
| Security advisor | Two warnings for `public.rls_auto_enable()` EXECUTE grants to anon/authenticated | REVIEW REQUIRED |
| Performance/health advisors | No findings; checks completed | PASS at this snapshot |

Installed extensions observed: `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements`, and `supabase_vault`. The extension catalog lists many more as available; availability is not installation.

The `ensure_rls` DDL event trigger is active and invokes `public.rls_auto_enable()`. The Security Advisor flags that SECURITY DEFINER event-trigger function because its ACL includes anon and authenticated. Do not blindly remove the function or event trigger: review the warning and determine whether its direct EXECUTE grants can be narrowed without breaking the platform's automatic-RLS event-trigger behavior. No ACL change was made.

The 41 relations returned by the all-schema table inventory are Supabase-managed Auth, Storage, Vault, and Realtime objects. Their internal migration rows are platform history, not evidence that NEXO migrations have run.

### Not exposed by the available read-only integration

The current connector did not expose authoritative values for Auth provider settings (email confirmation, OTP, JWT expiry/signing configuration), SMTP, Storage service settings, Realtime service settings, Edge Function secrets, or project-level network/integration configuration. These remain **unverified**, not assumed correct. No API key or secret was retrieved.

## 3. Repository migration inventory

Repository checkpoint inspected: `main`, latest observed commit `880fa4dc41affae7cc0939acef28a5195d22ea1a` (26 December 2026).

The tracked SQL inventory is:

- **117 SQL sources total**
- **112** source identities mapped to the previously reconciled live migration ledger
- **4 tracked-only candidates** whose deployment status must not be inferred from filenames:
  - `20261201120000_posts_foundation.sql`
  - `20261207090000_nexo_friend_request_group_invitation_push.sql`
  - `20261221100000_nexo_legacy_feed_privacy_hardening.sql`
  - `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`
- **1 forward-only hardening candidate**:
  - `20261226100000_nexo_mfa_internal_function_hardening.sql`

Do not fabricate migration-ledger rows, rewrite historical timestamps, or promote held candidates into the historical replay without authoritative provenance.

### Critical baseline/provenance blocker

The repository still lacks an authoritative pre-history schema baseline for the social foundation, including complete DDL and security metadata for `profiles`, `friendships`, `user_follows`, `profile_privacy`, and related objects. The earliest mapped migrations already consume some of these objects.

No tracked `seed.sql`, `config.toml`, or authoritative schema-baseline directory was identified. The focused SQL fixtures and Appwrite target schema are deliberately synthetic/partial; they are not substitutes for production DDL. The deployment provenance of `posts_foundation` also remains unresolved.

**Result:** Full ordered migration replay is blocked until a sanitized, authoritative schema-only baseline and matching migration-history evidence are recovered or a separately scoped synthetic bootstrap is explicitly approved as limited validation (not production-equivalent history).

## 4. Edge Function source inventory

Eight Edge Function entrypoints are tracked in `supabase/functions/`:

1. `nexo-call-session` — call session/token and session-security path.
2. `nexo-call-cleanup-worker` — call-provider resource cleanup; Cloudflare RealtimeKit integration.
3. `nexo-message-expiry-worker` — message-expiry worker.
4. `nexo-stories-expiry-worker` — story-expiry worker.
5. `nexo-realtimekit-webhook` — verifies Cloudflare RealtimeKit webhook signatures.
6. `nexo-app-update-publisher` — publishes update artifacts/manifest to Storage after GitHub workflow validation.
7. `nexo-registration-check` — email/mobile registration-availability endpoint.
8. `nexo-push-worker` — FCM push delivery.

The destination currently has **zero deployed functions**. The tracked source audit from 7 December 2026 is a historical deployment snapshot, not a fresh live inventory of the original project. It recorded deployment drift for `nexo-push-worker` and a pending registration-check source hardening change; reconcile these before any deployment.

Source-referenced runtime configuration includes Supabase URL/service-role credentials, the registration endpoint's publishable/anon key, `FCM_SERVICE_ACCOUNT_JSON`, Cloudflare API/account/RealtimeKit app credentials, and a GitHub token for update publishing. These are names/categories only; no values are recorded here. Recreate secrets on the destination through a secure dashboard/secret-management path after source/version review. Never commit them or put service-role/secret keys in the Android client.

## 5. Storage inventory

The source references these bucket identifiers:

- `nexo-profile-media`
- `nexo-message-media`
- `nexo-story-media`
- `nexo-profile-album-media`
- `nexo-post-media`
- `nexo-comment-media`
- `nexo-app-updates`

The destination currently has no buckets or objects. The source inventory does not prove that all seven buckets were created by tracked migrations; in particular, `nexo-message-media` is referenced and altered by later migrations, so its creation provenance must be reconciled. Bucket privacy, MIME allowlists, size limits, object ownership, signed upload/download behavior, and every Storage RLS policy must be reconstructed and tested together.

The update bucket is a legacy Supabase update path; current Appwrite update hosting and the remaining Supabase fallback URLs must be reconciled before deciding whether its objects should be copied.

### 5.1 APK artifact transfer and retention (owner requirement, 26 December 2026)

- **Do not copy historical APK archives** from the original Supabase project, repository folders, old backups, or other storage providers into the destination.
- The destination may receive **at most the four newest eligible APK files** required by the currently supported release/update flow. Determine recency from a fresh source Storage object listing and cross-check each candidate against the authoritative release manifest, version, ABI, checksum, and signing identity before transfer. A timestamp alone does not establish that an APK is a supported release.
- If fewer than four eligible current APKs exist, retain fewer; do not fill the set with obsolete files. If the four newest objects are inconsistent with the current release manifest or ABI policy, stop and reconcile rather than copying them.
- GitHub Actions currently reports zero retained workflow artifacts, and the repository Releases endpoint currently reports no releases/assets. These are not a substitute for inspecting the source Supabase update bucket.
- The repository contains legacy APK cleanup scripts that target the original production project and hard-code an expected inventory of 316 APKs plus four exact keeper paths. They were not run. Treat that inventory as stale until a fresh, authorized Storage listing confirms it. Do not run their destructive apply mode as part of destination migration.
- This retention rule governs **destination migration scope only**. It does not authorize deleting historical APKs from the original production bucket. Source cleanup is a separate destructive operation and remains untouched unless separately authorized.

## 6. Platform dependency map

| Platform area | NEXO dependency | Destination gap / required acceptance |
|---|---|---|
| Auth | `auth.users`, identities, `auth.uid()`, `auth.jwt()`, sessions, MFA/AAL and request claims | Configure Auth deliberately; test email confirmation, OTP, password login, JWT role/claim mapping, MFA, session revocation and user-ID preservation with synthetic accounts |
| PostgREST | RPCs, RLS, grants, exposed schemas and the MFA/session pre-request hook | Configure `pgrst.db_pre_request` only after the final forward-only hook migration is reconciled; test real HTTP requests |
| Storage | Seven source-referenced buckets, object ownership/metadata, signed URLs and policy helpers | Install buckets/policies and test upload/read/delete/ownership/orphan cleanup through Storage API |
| Realtime | Private channels, broadcast/notification/call events and publication membership | Add only the required tables after migration review; test authenticated joins, authorization and actual delivery |
| Vault | Worker URL/key lookup | Keep destination Vault empty until secure destination-specific configuration is approved |
| Cron | Expiry, cleanup and daily notification schedules | Install/configure `pg_cron` only in destination after reviewing exact schedules and commands; test inert/synthetic jobs first |
| pg_net | Push and worker HTTP dispatch | Install/configure `pg_net` only in destination; intercept test requests and prevent external delivery during validation |
| Edge Functions | Eight source entrypoints | Reconcile source/deployment drift, JWT verification modes, imports and secret names; deploy to destination only after database prerequisites and synthetic acceptance |
| External services | Firebase Cloud Messaging, Cloudflare RealtimeKit, GitHub Actions/update publishing | Use dedicated test credentials/endpoints; do not redirect production webhooks or push traffic during readiness work |

SQL fixtures can validate selected function logic, triggers, catalog state and ACLs. They cannot prove Auth API/JWT behavior, PostgREST hook invocation, Storage service semantics, Realtime delivery, scheduled execution, or real outbound HTTP/FCM/Cloudflare behavior.

## 7. Safe migration sequence

1. **Freeze and preserve source evidence.** Keep the original project running and untouched. Obtain an approved sanitized schema-only export and matching migration ledger/history artifact through a controlled owner-approved route. Do not export user data in this phase.
2. **Reconcile source history.** Resolve the pre-history social schema, posts-foundation provenance, the four tracked-only candidates and the forward-only MFA hardening source. Establish the final migration order and replacement definitions.
3. **Prepare destination platform prerequisites.** Confirm supported extension versions and install only the required destination extensions; configure the PostgREST hook, Realtime publication and platform settings from reviewed source. Keep Vault empty and external dispatch inert.
4. **Replay schema in a disposable/synthetic phase.** Apply the reviewed baseline and ordered migration set to a disposable environment first. Compare object definitions, constraints, indexes, RLS, policies, triggers, grants, functions and migration ledger.
5. **Run service acceptance.** Use synthetic Auth accounts and dedicated test credentials to verify Auth/PostgREST, Storage, Realtime, Edge Functions, Cron/Vault/pg_net, push payload privacy, and Cloudflare call lifecycle. Verify rollback/recreation.
6. **Plan data transfer separately.** Only after schema/service acceptance and explicit authorization, plan export/import of production Auth users, application rows, and Storage objects. Preserve stable user IDs and foreign keys; do not copy active sessions or assume existing JWTs remain valid under a new signing configuration. Never copy source Vault secrets blindly. Exclude historical APK archives; transfer no more than the four newest manifest-verified supported APK files, and do not delete source APKs.
7. **Cut over last.** Update Android endpoint/publishable key and any update-manifest/fallback URLs only after destination parity, backup, rollback, and user-session renewal behavior are approved. Keep the old project available as rollback until acceptance is complete.

## 8. Current decision and next target

**Decision:** Destination identity and database reachability are verified. The destination is an empty Supabase platform shell, not a migrated NEXO backend. It is not ready for application migration or Android cutover.

**Next engineering target:** recover the authoritative sanitized pre-history schema and matching migration-history evidence, then produce a reviewed ordered replay manifest. Keep the APK transfer allowlist capped at the four newest manifest-verified supported files; no historical APK archive is in migration scope. In parallel, prepare a destination-only platform prerequisite checklist for `pg_cron`, `pg_net`, PostgREST hook configuration, Realtime publication membership, Auth settings, Storage buckets and Edge Function secret names. Do not apply migrations, install extensions, create buckets, deploy functions, copy data, alter secrets, or switch the Android app until the relevant source and acceptance gates are satisfied.

## 9. Verification and safety record

- Destination project metadata, table inventory, installed extensions, migration ledger, Edge Function list, publication membership, Vault metadata, role presence, PostgREST pre-request setting and Security/Performance/Health advisors were inspected read-only.
- Repository source and documentation were inspected on `main`.
- No migration was applied; no destination DDL/configuration was changed.
- No production query, export, write, pause, reset, or configuration change was made.
- No user data, secrets, APK, or release artifact was copied or built.
- No tests or full migration replay were run as part of this inventory.