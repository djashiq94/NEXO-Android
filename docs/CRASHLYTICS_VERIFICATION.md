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
