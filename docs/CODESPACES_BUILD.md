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
