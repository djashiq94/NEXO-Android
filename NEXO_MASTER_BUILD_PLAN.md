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
