# NEXO — Two-Account Device Acceptance Checklist

**Purpose:** Validate the existing NEXO social, profile, security, messaging and notification flows end to end with two ordinary test accounts.

**Status as of 9 December 2026:** Prepared; not yet executed. The owner has reported a successful Codespaces APK build after the presence retry JUnit test-discovery correction. The report did not include an exact source SHA, app version or test totals. A subsequent test-only commit, `a21525cd896516ed8805cde145d8631f3e98b8bd`, adds two presence-retry JVM cases and postdates that build, so the current head still needs a fresh build/test run. This build report does not establish Compose execution, two-account backend integration or physical-device acceptance. GitHub Build #1907 / Compose run #162 failed before their job steps were created (`steps=null`), so neither produced a code-test result. Continue only with dedicated non-production accounts and the explicit mutation guard below.

**Automated-test safety gate (8 December 2026):** Both live integration suites use `supabase/tests/_shared/integration_test_safety.ts`. They run only when `NEXO_TEST_ALLOW_MUTATIONS=true`, `NEXO_TEST_SUPABASE_PROJECT_REF` is a valid non-production 20-character project ref, and the configured HTTPS URL host exactly matches that ref (`<project-ref>.supabase.co`). The connected live project ref `ruerfdxpbywfyqtgzopi`, custom domains, HTTP URLs, mismatched refs and generic `SUPABASE_URL` fallback are rejected. The guard itself has six pure Deno tests. A new pinned Deno 2.9.8 Codespaces runner now executes those six guard tests plus the six call-session, five push-payload and seven registration-IP tests (24 total) before Gradle; GitHub Actions uses the same pinned version. This runner is source-wired and shell-syntax checked, but no Deno runtime test execution is claimed yet. The destructive two-account integration suites remain separate and require the dedicated non-production project/account secrets below.

## 1. Safe test setup

- [ ] Use two dedicated, non-production test accounts: **Account A** and **Account B**. Do not use another person's account or real private content.
- [ ] For the automated social/messaging Deno suite, use email-confirmed, active accounts that are distinct and have no verified TOTP factor enrolled; MFA enrollment/challenge is tested separately by the security integration suite. These accounts must be disposable and dedicated because the automated suite resets their relationship state.
- [ ] Use two Android devices when available. Record device model, Android version, app version, build commit and date. The owner's known test devices are Galaxy S24 and Motorola Edge 50; no device run is implied by this document.
- [ ] Ensure both test accounts have working email inbox access. Mobile OTP registration and mobile-number recovery remain deferred and are not part of this test.
- [ ] Enable push notifications for NEXO in Android settings on both devices. Confirm network access and background notification permission.
- [ ] For session-revocation testing, create two valid sessions for the same test account on the two devices; then sign back into Account B after that test if needed.
- [ ] Use only the currently published APK whose package/version and signing certificate have been verified by the release process. Never uninstall the existing NEXO app to work around a signature mismatch.
- [ ] Do not run destructive tests against production accounts or data. Remove only the test content created during this acceptance pass.

**Evidence handling:** Record pass/fail, observed behavior and sanitized screenshots. Never record passwords, TOTP setup keys/codes, access/refresh tokens, private message contents, service credentials or personal device identifiers.

### Optional live Supabase two-account CI suite

A live integration test is now available at `supabase/tests/social_messaging_integration_test.ts`. The Android workflow invokes it after the Deno setup step. It runs only when all dedicated Account A/Account B test credentials are present; otherwise Deno marks the test as ignored.

Configure these GitHub Actions repository secrets to enable it:

- `NEXO_SECURITY_TEST_SUPABASE_URL` and `NEXO_SECURITY_TEST_PUBLISHABLE_KEY` — the dedicated non-production Supabase project URL and publishable key shared by both suites.
- `NEXO_TEST_SUPABASE_PROJECT_REF` — the exact 20-character ref for that non-production project. It must match the Supabase URL host and must not be `ruerfdxpbywfyqtgzopi`.
- `NEXO_TEST_ALLOW_MUTATIONS` — set to the exact value `true` only after verifying the project is a disposable test environment. This is an explicit opt-in because these suites mutate test-account state.
- `NEXO_SECURITY_TEST_EMAIL`, `NEXO_SECURITY_TEST_PASSWORD` and `NEXO_SECURITY_TEST_USER_ID` — a separate disposable test account for TOTP enrollment/removal and session-revocation acceptance.
- `NEXO_SOCIAL_TEST_ACCOUNT_A_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_A_PASSWORD` and `NEXO_SOCIAL_TEST_ACCOUNT_A_USER_ID`.
- `NEXO_SOCIAL_TEST_ACCOUNT_B_EMAIL`, `NEXO_SOCIAL_TEST_ACCOUNT_B_PASSWORD` and `NEXO_SOCIAL_TEST_ACCOUNT_B_USER_ID`.

Each suite verifies the authenticated Supabase user ID against the configured allowlist before performing any mutation. A credential that signs in as a different account fails before TOTP enrollment or relationship/content cleanup.

Without the project-ref and mutation-approval secrets, both live suites are ignored. The shared safety guard rejects the connected live project even if the opt-in secret is accidentally set. The security suite no longer falls back to generic `SUPABASE_URL` or `SUPABASE_PUBLISHABLE_KEY` environment variables.

**Important:** These must be two separate, verified, active, non-production test users dedicated to this suite—not personal or production accounts. The suite deliberately resets the friendship, follow, block and restriction relationship between the two users, creates a direct conversation if one does not exist, and deletes test messages for both participants during cleanup. Do not configure ordinary users as test accounts.

The automated suite checks friend request/acceptance from both account views, follow state, direct-message delivery, a message reaction, reply linkage, edit synchronization, delete-for-everyone visibility, disappearing-message expiry scheduling, block enforcement, restricted-message enforcement, profile-lock/block visibility through the legacy `nexo_posts_get_feed` RPC, and cleanup. The legacy-feed privacy replacement is now prepared as the unapplied candidate `20261221100000_nexo_legacy_feed_privacy_hardening.sql`; its source contract is guarded by `ci/test_legacy_feed_privacy_migration.py`. Until that migration is replayed and accepted on a disposable non-production baseline, the live RPC must still be treated as a known privacy gap. The suite does not verify push-notification delivery, group-chat behavior or Android UI/device behavior; retain the corresponding manual checks below.

## 2. Build and app-shell sanity

- [ ] Confirm the installed package is `com.nexo.community` and record the exact version name/code.
- [ ] Launch, background, foreground and restart the app. Verify the signed-in session restores without duplicate toolbars or a toolbar overlapping the Android status bar/notch.
- [ ] Check Home, Friends, Reels, Groups and Profile bottom navigation, plus Search, Messages, Alerts and drawer navigation.
- [ ] Rotate/recreate the app while on Home, Reels, Messages and Settings; verify the selected root destination is restored, while a stale conversation/member target is not reopened after process recreation or account switch.
- [ ] Open Settings and verify the account/security, privacy, notification and app-update destinations are reachable.
- [ ] Confirm light/dark mode and Android system font scaling do not make primary navigation or actions unusable.

## 3. Signup, login, TOTP MFA and session revocation

### Account creation and email verification

- [ ] Register Account A using email and the supported registration fields.
- [ ] Complete the email verification flow and sign in.
- [ ] Repeat for Account B.
- [ ] Verify invalid credentials and incomplete/invalid registration fields produce a clear error without creating a partial signed-in state.
- [ ] Confirm password recovery through the supported email route. Do not treat mobile-number recovery as available.

### TOTP MFA

- [ ] Enroll a TOTP authenticator for Account A using the in-app QR/manual setup flow.
- [ ] Complete factor verification and confirm the account reports MFA as enrolled.
- [ ] Sign out and sign back in from a fresh session. Confirm the MFA challenge is required before entering authenticated app screens.
- [ ] Enter an invalid code and confirm access remains gated; then complete a valid challenge.
- [ ] Verify an account without an enrolled MFA factor is not incorrectly forced through the MFA challenge.
- [ ] Verify MFA factor removal follows the app's confirmation and server response, and the next login reflects the updated state.

### Active sessions and revocation

- [ ] Sign in to Account A on both devices, creating two active sessions.
- [ ] From one session, open the active-session inventory and identify the other session using the displayed safe device/session metadata.
- [ ] Revoke the other session.
- [ ] On the revoked device, attempt an authenticated refresh/action. Confirm protected NEXO access is rejected and the app returns to the appropriate signed-out/re-authentication state.
- [ ] Confirm the current session cannot accidentally revoke itself through the “other session” action.
- [ ] Review registered notification devices and remove a test device; verify it no longer remains active for push delivery.
- [ ] Confirm relevant security events/alerts are visible to the account owner.

## 4. Friend graph, follow, block, restrict and profile lock

Use Account A on Device 1 and Account B on Device 2.

- [ ] From A, send a friend request to B. Confirm B receives the appropriate in-app/push notification.
- [ ] Accept the request from B. Verify the relationship state and friend lists update for both accounts.
- [ ] Unfriend and verify both views update; send and accept a new request for subsequent tests.
- [ ] Test follow and unfollow separately from friendship. Confirm the following/follower relationship changes independently and does not silently create a friendship.
- [ ] Set the profile privacy/lock controls for A. Open A's profile from B while not friends and verify restricted details/media/timeline items are not exposed beyond the configured privacy rules.
- [ ] Accept the friend request again and verify B sees only information permitted to friends.
- [ ] Block B from A. Verify B cannot continue unauthorized profile, feed, messaging or relationship interactions with A. Confirm the blocked state is reflected in the UI.
- [ ] Unblock B and verify behavior returns according to the current relationship/privacy settings.
- [ ] Restrict B from A. Verify the expected limited interaction behavior while keeping the restriction distinct from blocking; remove the restriction afterward.
- [ ] Confirm no hidden/private profile media URL can be used to bypass the same privacy rules.
- [ ] With B viewing A's online status in Home, Chat or Profile, interrupt and restore B's network; verify B receives A's current presence without reopening the screen.
- [ ] With A online in the foreground, interrupt and restore A's network; verify A re-publishes presence and B sees the online state recover without reopening the screen. Then background A or sign it out and verify presence stops.

## 5. Direct and group messaging

### Direct conversation

- [ ] Start a direct conversation from A to B and verify the same conversation appears in both inboxes.
- [ ] On a tablet or foldable in wide layout, verify the Messages inbox remains visible beside the selected conversation; confirm the phone layout still uses full-screen chat and Back returns to the inbox.
- [ ] Send text in both directions. Confirm realtime delivery without manual screen refresh.
- [ ] While the Messages inbox is open on B, interrupt and restore B's network while A sends a message; verify the inbox reconnects without leaving the screen and the affected conversation preview/unread state refreshes.
- [ ] Verify the typing indicator appears and clears appropriately.
- [ ] While A is typing in the direct conversation, interrupt and restore A's network connection; verify B's typing indicator recovers without reopening Chat, does not remain stuck, and clears when A empties the composer.
- [ ] With both accounts in the same direct conversation, interrupt and restore A's network; verify the message/receipt channel reconnects without reopening Chat, messages sent during the gap appear after recovery, and delivery/read state catches up only as allowed by the active receipt privacy setting.
- [ ] Verify sent/delivered/read receipts when the relevant privacy settings allow them; then disable read receipts and confirm the expected privacy behavior.
- [ ] React to a message and confirm the reaction is synchronized on both devices.
- [ ] Reply/quote a prior message and verify the reply references the intended message.
- [ ] Edit an eligible text message and verify the updated content is synchronized.
- [ ] Test delete-for-me and verify it does not delete the message for the other participant.
- [ ] Test delete-for-everyone on a test message and verify the intended removal state is synchronized to both participants.
- [ ] Pin and star a message; verify the relevant conversation views and unpin/unstarring behavior.
- [ ] Send a supported image, video or document test attachment. Confirm the receiving account can access it and a non-member/blocked account cannot access private media.
- [ ] Record and send a voice message; verify playback starts and stops cleanly and does not continue unexpectedly after leaving the conversation.

### Disappearing messages

- [ ] Enable a disappearing-message timer using one of the options presented by the app.
- [ ] Exchange test messages and verify the configured retention behavior on both participants' devices.
- [ ] Disable the timer and verify new messages follow the normal retention policy.
- [ ] Do not use real or important content for this test.

### Group conversation

- [ ] Create a group conversation with A and B.
- [ ] Verify both members can send and receive messages and that the group appears in each inbox.
- [ ] Test reactions, replies, edits and deletion permissions in the group.
- [ ] Verify a removed/blocked/non-member account cannot retrieve group content or private attachments.

## 6. Push and in-app notifications

- [ ] With B's app in the background, send a direct message from A. Confirm a push notification arrives on B's device and shows only the generic `New message` text, not message contents.
- [ ] Tap the direct-message notification and confirm it opens the correct conversation rather than a generic Home screen. Repeat with a group message.
- [ ] Generate a pending friend request from A to B. Confirm B receives both the in-app entry and push; tap the push and confirm it opens A's profile/request context.
- [ ] Accept that request from B. Confirm A receives the accepted-request push, and tapping it opens B's profile.
- [ ] Create a group invitation from A to B. Confirm B receives the in-app entry and push, and tapping the push opens Groups → Invitations.
- [ ] Mention B in a visible post/comment from A. Confirm B's notification tap opens the mentioned post, subject to the same post visibility rules.
- [ ] Generate a birthday notification for a friend with DOB visibility that permits it. Confirm the push tap opens that friend's profile.
- [ ] Send an incoming call. Confirm its push tap opens the associated conversation and does not auto-answer the call; verify a missed-call push opens Call History.
- [ ] With B's direct Chat open, interrupt B's network, start a call from A, then restore B's network; verify the invitation appears through the 5-second server refresh while Realtime reconnects, without leaving Chat. After recovery, verify a later invitation also arrives through Realtime and no stale/duplicate incoming-call dialog remains.
- [ ] Generate post reactions and comments on one post from multiple test actions. Confirm each event type updates one shade card for that post; events for a different post and the other event type remain separate cards.
- [ ] Generate a missed call and confirm its push opens Messages → Call History with the Missed filter selected.
- [ ] Confirm each notification event is handled through NEXO's data-only FCM path while foregrounded and backgrounded; verify title/body, target metadata and tap destination are consistent.
- [ ] Disable the relevant category preference and repeat a friend request/group invitation/reaction. Confirm neither the inbox event nor a push is generated for the disabled category.
- [ ] Block A and B in both directions as appropriate, then repeat an event that would otherwise notify the other account. Confirm the central notification writer prevents both inbox and push delivery for blocked relationships.
- [ ] Mark notifications read/unread and delete a test notification; verify inbox count and list state remain consistent after refresh/restart.
- [ ] Change notification preferences and quiet hours, then verify behavior against the configured settings.
- [ ] Repeat a push-delivery check with the app foregrounded and verify the in-app notification state stays consistent.
- [ ] Verify Android notification permission/channel disabled behavior is graceful and does not crash or leak message text.

**Historical build baseline (8 December 2026):** Codespaces build passed on `6229b47164a87c972698f0f35039a75f82158e6f`; pinned Deno pure security suites passed 24/24 and Android JVM tests passed 207/207. This snapshot predates the 9 December Realtime and call-cleanup changes and is not a current-main build or two-account/live integration acceptance.

**Prerequisite:** Apply `supabase/migrations/20261207090000_nexo_friend_request_group_invitation_push.sql` to the dedicated test project before testing new friend-request/group-invitation pushes. The migration has only been committed to source and has not been applied to the live project. Run `deno test supabase/functions/_shared/nexo_push_payload_test.ts` and the current Android JVM suite as part of the build gate before recording a full pass.

## 7. Result recording

Fill this table during the test. Do not mark an item passed because its source code exists; pass requires an observed device result.

| Area | Result (Not run / Pass / Fail) | Notes / evidence reference |
|---|---|---|
| Build and app shell | Pass | Codespaces current-main commit `6229b47164a87c972698f0f35039a75f82158e6f`; Deno 24/24, JVM 207/207, debug APK assembled and four ABI update manifest verified. Physical-device install/login still not performed. |
| Signup, email verification and login | Not run | |
| TOTP enrollment and challenge | Not run | |
| Session revocation and device management | Not run | |
| Friend requests and follow/unfollow | Not run | |
| Profile lock and privacy | Not run | |
| Block and restrict | Not run | |
| Direct messaging and realtime | Not run | |
| Reactions, replies, edits and deletions | Not run | |
| Disappearing messages | Not run | |
| Group conversation | Not run | |
| Push and in-app notifications | Not run | |

## 8. Known boundaries

- This checklist does not claim that a build, emulator test or physical-device test has passed.
- Mobile OTP and mobile-number recovery remain explicitly deferred by the owner.
- TOTP MFA/session controls are account and access protections; they are not end-to-end encryption.
- Do not advertise E2EE until client-side encryption, identity/key verification, key rotation, recovery, attachment encryption and independent security review are complete.
- Audio/video call reconnection, full group-call behavior, call history and screen-sharing readiness belong to the next calling-reliability workstream and should be tested separately.

## 10 December 2026 — Friend-request and group-invitation push acceptance

The existing automated two-account social suite verifies the in-app friend-request and acceptance records, but it does not inspect the push queue or confirm Android delivery. The current group suite does not exercise the invitation push route. The new static source-contract guard is `ci/test_friend_group_push_migration.py`; it is not a substitute for live integration.

After the pending migration has been applied **only to a disposable non-production project**, use two dedicated accounts and two devices with active NEXO device registrations:

1. **Friend request enabled:** set Account B's friend-request notification preference on, send a request from A to B, and verify B receives one inbox record and one push per active device. The event type must be `friend_request`, with target type `profile` and target ID A.
2. **Friend request disabled:** turn the preference off for B, send a fresh request, and verify the trigger creates neither the inbox event nor a push. Restore the preference after the test.
3. **Acceptance:** turn the preference on for A, have B accept the request, and verify A receives one event and push per active device. The normalized route must point to B's profile, not expose the legacy `sender_id` payload key.
4. **Group invitation enabled:** A creates a temporary group and invites B. Verify B receives one `group_invitation` inbox event and one push per active device. The payload must use `target_type=conversation`, `target_id=<conversation UUID>`, and the invitation row ID as `event_id`. Tapping the push must open Groups > Invitations.
5. **Group invitation disabled:** disable B's group-notification preference, issue another invitation, and verify neither an inbox event nor a push is created. Restore the preference.
6. **Block/inactive/self cases:** using only disposable identities and approved fixture setup, verify the central notification writer rejects self-events, inactive actors/recipients and either-direction blocks, and that rejected inbox writes do not enqueue pushes. Do not bypass the public RPCs with direct production table writes.
7. **Deduplication and legacy-path removal:** verify a single queue row per event/device under the queue's unique event/device key; verify no duplicate event comes from the legacy push-only triggers; verify both old trigger names are absent while the inbox and Realtime triggers remain enabled.
8. **Delivery and cleanup:** record queue status and actual Android delivery on both devices, then remove only test-created relationships/content. Delete the disposable Supabase branch/project after the run rather than leaving a billable test environment running.

Never use production accounts or production devices signed into personal accounts for this destructive suite. Keep all passwords and service credentials out of logs and chat. The friend/group source migration remains unapplied to production.
## 10 December 2026 — Source guard result and live-test environment status

- **Owner-run Codespaces pass:** **19/19 tests passed** in `ci/test_friend_group_push_migration.py` (`Ran 19 tests in 0.110s; OK`) after the inbox-grouping versus invitation-row FCM event-ID assertion was added. The suite statically checks trigger replacement, preference checks, writer-result gating, event/route fields, function privileges, FCM payload forwarding, Android invitation navigation and the separate inbox/push deduplication identities. It does not execute PostgreSQL or prove FCM delivery.
- **Latest owner-run Codespaces pass:** **20/20 tests passed** in `ci/test_friend_group_push_migration.py` (`Ran 20 tests in 0.151s; OK`). This includes the `singleTop` / `onNewIntent` dispatch check. It remains source-level verification only; the suite does not execute PostgreSQL or prove FCM delivery.
- **Still pending:** database-level trigger execution, queue rows for active devices, preference-off suppression in PostgreSQL, event/device deduplication under actual triggers, Android notification delivery and Groups > Invitations navigation.
- Supabase dashboard branches rebuild from the production migration history, which omits the posts foundation; GitHub-connected branches rebuild from the repository migration files but require a separate PR branch. The project's single-main policy remains unchanged. No remote test branch or project was created.
- Next: check whether Docker Engine and Docker Compose are available in the Codespace. Use a disposable local Supabase stack for migration replay and database-level tests if supported. Do not point the destructive test suite at the connected production project.

## 13 December 2026 — Fresh source, Deno and Android JVM verification

Owner-run Codespaces verification on the current `main` checkout:

- `python3 ci/test_friend_group_push_migration.py`: **20/20 passed**. This remains static source-contract validation, not PostgreSQL trigger execution or live FCM delivery.
- `bash ci/test-deno-codespaces.sh`: **25/25 passed** under checksum-verified Deno 2.9.8. Coverage includes six call-session security cases, five push-payload/privacy cases, seven registration client-IP cases and seven integration-test target-safety cases.
- `./gradlew --no-daemon --max-workers=2 :app:testDebugUnitTest --console=plain`: **BUILD SUCCESSFUL**. Gradle reported the test task as `FROM-CACHE`; the supplied output did not print an individual JVM test count.
- No APK assembly, publication, migration replay or production mutation was performed in this verification run.

The remaining friend/group push acceptance still requires a disposable non-production PostgreSQL target and two dedicated test accounts/devices to verify real trigger execution, preference-off suppression, queue deduplication, legacy-trigger removal, FCM delivery and Groups > Invitations navigation. Production remains excluded by the shared integration-test safety gate.


## 13 December 2026 — isolated friend/group push PostgreSQL runtime gate

A dedicated workflow, `.github/workflows/friend-group-push-postgres.yml`, now provisions a fresh PostgreSQL 17 service container for each run. It uses a literal loopback connection to the disposable `nexo_friend_group_test` database and does not read repository secrets, `NEXO_SUPABASE_DB_URL`, or any hosted Supabase URL.

The runner, `ci/test_friend_group_push_postgres.py`, rejects non-loopback hosts, any database name other than `nexo_friend_group_test`, and the connected production project reference. It creates only a narrow Supabase-shaped fixture for two synthetic profiles and their notification/device rows. It installs the current notification-writer implementation from `20261203025712_nexo_in_app_notification_center.sql`, the integer-priority compatibility overload from `20261203055617_nexo_notification_integer_priority_compatibility.sql`, and the real active-device enqueue implementation from `20261203064624_nexo_push_event_driven_dispatch.sql`. It then applies the pending `20261207090000_nexo_friend_request_group_invitation_push.sql` to that disposable database.

The SQL runtime assertions cover pending friend requests, accepted-request routing, group-invitation routing and grouping, notification preferences, inactive actors/recipients, self-events, bidirectional blocks, active-device filtering, per-device event deduplication, preservation of existing inbox trigger bindings, removal of the two legacy push-only triggers, and internal-function grants/search paths. The fixture leaves Vault empty and replaces `net.http_post` with a local capture function; the test fails if any outbound worker request is attempted.

**Scope:** this is a real PostgreSQL/PLpgSQL trigger test using the current NEXO writer and queue-helper function bodies, not a replay of all 114 historical migrations and not a full Supabase Auth/Realtime/Storage stack. The two profile rows are synthetic database identities, not Supabase Auth users. The worker dispatch is deliberately disabled, so this does not establish Firebase delivery or Android/device notification acceptance. Those remain separate acceptance gates.

The workflow runs the new PostgreSQL runtime gate followed by the existing 20-case static migration-source contract suite. The first hosted workflow result must be reviewed before the candidate migration can be considered runtime-validated. No APK build, production connection, production migration, or production database change is part of this workflow.


### PostgreSQL harness follow-up — hosted runner unavailable

The database-free harness guard/source-extraction suite is now in `ci/test_friend_group_push_postgres_runner.py` and is the first step in the PostgreSQL workflow. It covers exact loopback target acceptance, remote/production/non-test target rejection, and extraction of the actual current notification-writer and active-device enqueue function bodies.

The workflow was pushed and retried on 13 December 2026. GitHub reported the job as failed before runner assignment (`runner_id=0`, empty runner name, zero job steps); the job-log endpoint had no log blob. Therefore **neither the 13 guard/source-extraction checks nor the SQL runtime assertions have executed in GitHub Actions**. This is an Actions runner-allocation/startup blocker, not a test failure or a successful runtime result. Keep runtime acceptance pending until the job actually starts and its step results are reviewed.


## 13 December 2026 — Codespaces native PostgreSQL route

The owner's environment probe confirmed Supabase CLI 3.6.0, Linux x86-64, glibc 2.36 and no Docker CLI. Supabase's native runtime supports Linux amd64 with glibc 2.35 or later, so Docker is not required for this isolated database gate.

The self-cleaning runner is `ci/run_friend_group_push_native_postgres.sh`. It creates a fresh temporary project directory outside the repository, starts a named Supabase native stack with every capability except PostgreSQL excluded, reads the local `DB_URL` into process memory without printing or persisting it, creates the dedicated `nexo_friend_group_test` database, and invokes the PostgreSQL runtime and static source-contract suites. On exit it destroys only that uniquely rooted local test stack. It does not read `NEXO_SUPABASE_DB_URL`, use a linked Supabase project, or call hosted Supabase APIs.

The database URL guard now accepts only loopback PostgreSQL endpoints on the GitHub service port `5432`, Supabase's local default `54322`, or the native stack's automatic local-port range `20000–32767`; the database name must remain exactly `nexo_friend_group_test`, and the role must remain `postgres`. Hosted URLs and the connected production project reference remain explicitly rejected.

**Runtime result: not yet run.** The source/guard checks passed in the owner's probe before this native runner was added. The native stack and PL/pgSQL assertions still require an owner-run Codespaces execution of `bash ci/run_friend_group_push_native_postgres.sh`. Do not mark PostgreSQL runtime acceptance passed until that command reports its final PASS and the cleanup result is reviewed. The fixture continues to use synthetic database identities, an empty Vault and an intercepted local HTTP function; it does not establish Firebase delivery or Android-device acceptance.

No APK build, production migration, production connection or production database change is part of this route.

## 13 December 2026 — Owner-run native PostgreSQL integration passed

The owner ran `bash ci/run_friend_group_push_native_postgres.sh` on Codespaces after commit `c95815f2e4f8698daf21620d7408a8701586758f`. The final output reported:

- Native local Supabase PostgreSQL runtime started successfully and was destroyed on exit.
- Runner safety/source-extraction tests: **14/14 passed**.
- Friend/group push migration source-contract tests: **20/20 passed**.
- The candidate migration was applied to the disposable local database, and all **12 runtime assertion groups** passed: friend request delivery and two-device fan-out; event/device deduplication; friend-request preference suppression; bidirectional block suppression; inactive actor/recipient and self-event suppression; acceptance recipient and normalized route; acceptance preference suppression; group-invitation inbox grouping and per-invitation event IDs; group preference and pending-state suppression; preservation of existing inbox trigger bindings with removal of only legacy push-only triggers; function ACL/SECURITY DEFINER/empty-search-path checks; and no Vault secrets or outbound HTTP dispatch.
- The test used two synthetic PostgreSQL profile rows, not Supabase Auth accounts. It did not replay all historical migrations or use a full Supabase stack. The local HTTP capture shim prevented external worker/FCM dispatch.

**Acceptance status:** the candidate SQL has isolated PostgreSQL trigger/runtime evidence. Dedicated non-production Supabase accounts/devices, actual Firebase delivery, notification tap/navigation on Android, and cleanup acceptance remain pending. The migration remains unapplied to production; this local result is not a production deployment authorization.

## 21 December 2026 — Legacy offset feed remediation status

- The deprecated authenticated `nexo_posts_get_feed(integer,integer)` RPC has a reviewed forward-only source replacement in `supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
- The replacement delegates post visibility to `nexo_posts_can_view_post` and restores profile discovery-field filtering. It preserves the legacy 11-column contract and pagination behavior.
- Static source guard: **11/11 tests passed** locally in a temporary fixture. The test suite also asserts that this two-account Deno acceptance file still exercises both profile-locked and blocked legacy-feed cases.
- **Not accepted/deployed:** a disposable full migration baseline and dedicated non-production Supabase test accounts are still unavailable. Run this suite only against the dedicated non-production target after the baseline is safely reconstructed. Do not point it at production or apply the candidate there.


## Isolated database milestone — legacy-feed PostgreSQL acceptance

A new disposable local PostgreSQL fixture is available at `ci/postgres/legacy_feed_privacy_fixture.sql`, with runtime assertions in `ci/postgres/legacy_feed_privacy_assertions.sql`. The runner derives the shared audience/block helper and profile-lock helper from tracked migrations, applies the held legacy-feed privacy migration, and exercises synthetic Account A/B/C identities. It checks profile lock, friendship, mutual block, post audiences, recursive repost visibility, profile-discovery redaction, aggregates, inactive/deleted posts, pagination compatibility, and authenticated-only function grants. It accepts only a loopback PostgreSQL URL for the exact `nexo_legacy_feed_test` database and rejects the known production project reference. This is a narrow migration acceptance fixture, not full migration-history replay or live two-device acceptance. Runtime execution remains pending until the isolated runner is available.
