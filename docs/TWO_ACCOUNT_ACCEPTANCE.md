# NEXO — Two-Account Device Acceptance Checklist

**Purpose:** Validate the existing NEXO social, profile, security, messaging and notification flows end to end with two ordinary test accounts.

**Status as of 5 December 2026:** Prepared; not yet executed. The latest CI-verified APK is Build #771 (`0.2.3+771`). Source changes made after that build—including the shared design-system migration and status-bar inset fix—must not be treated as device-verified until a new build has passed and the exact installed version is recorded.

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

- `NEXO_SECURITY_TEST_SUPABASE_URL` and `NEXO_SECURITY_TEST_PUBLISHABLE_KEY` — the same non-production Supabase project/key used by the existing security integration test.
- `NEXO_SOCIAL_TEST_ACCOUNT_A_EMAIL` and `NEXO_SOCIAL_TEST_ACCOUNT_A_PASSWORD`.
- `NEXO_SOCIAL_TEST_ACCOUNT_B_EMAIL` and `NEXO_SOCIAL_TEST_ACCOUNT_B_PASSWORD`.

**Important:** These must be two separate, verified, active, non-production test users dedicated to this suite—not personal or production accounts. The suite deliberately resets the friendship, follow, block and restriction relationship between the two users, creates a direct conversation if one does not exist, and deletes test messages for both participants during cleanup. Do not configure ordinary users as test accounts.

The automated suite checks friend request/acceptance from both account views, follow state, direct-message delivery, a message reaction, reply linkage, edit synchronization, delete-for-everyone visibility, disappearing-message expiry scheduling, block enforcement and restricted-message enforcement. It does not verify push-notification delivery, group-chat behavior or Android UI/device behavior; retain the corresponding manual checks below.

## 2. Build and app-shell sanity

- [ ] Confirm the installed package is `com.nexo.community` and record the exact version name/code.
- [ ] Launch, background, foreground and restart the app. Verify the signed-in session restores without duplicate toolbars or a toolbar overlapping the Android status bar/notch.
- [ ] Check Home, Friends, Videos, Groups and Profile bottom navigation, plus Search, Messages, Alerts and drawer navigation.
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

## 5. Direct and group messaging

### Direct conversation

- [ ] Start a direct conversation from A to B and verify the same conversation appears in both inboxes.
- [ ] Send text in both directions. Confirm realtime delivery without manual screen refresh.
- [ ] Verify the typing indicator appears and clears appropriately.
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

- [ ] With B's app in the background, send a direct message from A. Confirm a push notification arrives on B's device.
- [ ] Tap the notification and confirm it opens the intended conversation rather than a generic Home screen.
- [ ] Generate a friend-request notification and confirm the deep link opens the relevant request/profile surface.
- [ ] Mark notifications read/unread and delete a test notification; verify inbox count and list state remain consistent after refresh/restart.
- [ ] Change notification preferences and quiet hours, then verify behavior against the configured settings.
- [ ] Confirm duplicate events do not create repeated identical push notifications for one action.
- [ ] Repeat a push-delivery check with the app foregrounded and verify the in-app notification state stays consistent.

## 7. Result recording

Fill this table during the test. Do not mark an item passed because its source code exists; pass requires an observed device result.

| Area | Result (Not run / Pass / Fail) | Notes / evidence reference |
|---|---|---|
| Build and app shell | Not run | |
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
