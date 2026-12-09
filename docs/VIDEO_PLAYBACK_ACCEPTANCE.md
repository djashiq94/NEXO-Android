# NEXO video preview and playback acceptance

This checklist covers the shared Media3 video player and transient poster-frame previews introduced in the 7 December 2026 implementation batch.

## Implemented source behavior

- One lifecycle-aware Media3 ExoPlayer component renders inside Compose with a TextureView surface.
- The viewer reports readiness only after the first rendered video frame, not merely after player preparation.
- Loading, playback failure, retry, play/pause, seeking, repeat and mute are handled by the shared player; the app lifecycle pauses playback and resumes only when playback was intended and the user did not manually pause.
- Local picker URIs and the existing authorized short-lived signed media URLs are supported. Poster extraction is best-effort and runs on the I/O dispatcher. Poster frames are in-memory only and capped to a 720 px longest edge. If a device/vendor retriever cannot return a scaled frame, a full-frame fallback is attempted only when source dimensions are known and no edge exceeds 1,920 px; unknown or larger sources skip that memory-heavier fallback while playback remains available.
- No public Storage bucket, public URL, direct object-path display, new database field, migration or upload contract was introduced.

## Build and automated-test baseline (9 December 2026)

The owner has since reported a successful Codespaces APK build after pulling the presence retry JUnit test-discovery correction. The confirmation did not include the exact source SHA, app version or Deno/JVM test totals, so those values are not inferred. Two additional JVM tests were committed afterward in `a21525cd896516ed8805cde145d8631f3e98b8bd`; the current `main` therefore still needs a fresh build/test run. No Android emulator/Compose instrumentation or physical-device playback acceptance is claimed. The 8 December build record below remains historical evidence for its earlier source snapshot.

## Android device acceptance

- [ ] Home feed single-video post: wait for a real poster frame, tap to open the immersive viewer, verify the first video frame appears, playback, pause/resume, seek, retry, close and reopen.
- [ ] Home feed multi-attachment post: mixed photo/video rows show photos and real video poster frames without losing the existing photo open action.
- [ ] Post composer: selecting an MP4 displays its actual first-frame thumbnail; remove/reselect still works and publishing still uses the original validated media/edit-export path.
- [ ] Profile Photos/Videos gallery: each video tile displays its poster and opens the same immersive viewer; private/audience-filtered items remain inaccessible when authorization denies the signed URL.
- [ ] Story strip and Story creator: video stories display a poster; the creator previews the selected local MP4 in-app; trim/crop/effect exports still publish the edited derivative.
- [ ] Story viewer: video plays in-app with controls and retry; advancing/dismissing a story releases the previous player.
- [ ] Reels feed and profile Reels: active page plays, inactive pages pause, scrolling does not leave multiple decoders playing, mute state applies, repeat works, and app background/foreground does not override a manual pause.
- [ ] Reel creator: selected local MP4 has a preview before trim/crop/effect controls; source file remains unchanged by preview and the established export/upload validation still runs.
- [ ] Reels comment attachments and Home comment attachments: video posters are shown and tap-to-play stays in-app.
- [ ] Messenger message attachments, shared-media gallery and conversation albums: private video posters load, tapping opens inline playback, retry works after an expired/failed signed URL, and non-video documents retain their external Open behavior.
- [ ] Slow network, offline, expired signed URL and unsupported/invalid MP4 all produce a clear loading/error state rather than an indefinitely blank black player.
- [ ] Rotate the device and background/foreground the app during playback; confirm player release/resume, screen composition, seek controls and audio focus remain correct.
- [ ] Verify both light/dark themes, TalkBack labels, Android notification/call interruptions and memory/decoder behavior after opening and closing several videos.

- [ ] Synchronous player construction or media preparation failures must transition the host viewer out of its loading overlay and display its existing retry/error state; verify both failure paths with a test-only invalid media source or injected player failure where available.

## Crash diagnostics

- [ ] Trigger a preview extraction failure with an unavailable test-only media URL; verify diagnostics show only phase, URI scheme and exception type, with no host, path or token.
- [ ] Trigger a Media3 playback error and confirm Crashlytics records `video_player_error` with an error code/name and the current static screen key.
- [ ] Confirm repeated identical thumbnail failures are deduplicated within the app process and do not create one non-fatal issue per media tile.

## Build and automated verification

- [x] Run `bash ci/build-apk-codespaces.sh` on current `main` commit `6229b47164a87c972698f0f35039a75f82158e6f`; pinned Deno 2.9.8 passed 24/24, JVM tests passed 207/207, and `:app:assembleDebug` plus four-ABI update publication succeeded. This does not replace the Compose/emulator or physical-device checks below.
- [ ] Run the Compose UI suite on an emulator/device and confirm the video viewer/player surfaces render first frames rather than only displaying placeholders.
- [ ] Test authorized remote signed URLs and local Photo Picker content URIs on physical devices; confirm the poster extraction fallback never blocks playback.
- [ ] Verify no regression in video upload, Story trimming/cropping/effects, Reel publishing, private Storage policy enforcement or signed URL expiry.

The 14 JVM test methods cover time formatting, viewport visibility, thumbnail-size calculations, privacy-safe video diagnostic metadata (including player lifecycle phases), and bounded poster-fallback eligibility. They do not prove hardware decoding, first-frame rendering, remote signed-URL behavior, Compose surface composition or device lifecycle acceptance. Keep all device and build checkboxes open until verified.
