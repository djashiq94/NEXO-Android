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
