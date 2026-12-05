# NEXO — Engineering Execution Log

**Date opened:** 5 December 2026  
**Repository:** `djashiq94/NEXO-Android`  
**Branch:** `main`  
**Operating rule:** Separate source implementation from build, CI, backend and device verification. Never mark a workstream complete based only on code presence.

## Current verified baseline

- Last CI-verified APK: Build **#771**, version **0.2.3+771**, Actions run [47285720034](https://github.com/djashiq94/NEXO-Android/actions/runs/47285720034), source commit `b9baeaca8482800b5a2a871ebbf671c07fc45833`.
- Current source already includes TOTP MFA/AAL2 enforcement, active-session revocation, registered-device management, security alerts and AES-GCM encrypted local account sessions.
- Latest shared design-system migration and the custom toolbar `statusBarsPadding()` fix are committed but have not been compiled or accepted on a device in this execution.
- Main tree inventory at the start of this execution: 185 tracked files (223 tree entries including directories), 90 SQL migrations, 2 Compose instrumentation test files and 1 JVM unit-test file.
- The existing tests contain 18 test methods: 10 shared design-system tests, 4 profile pin/Reels tests and 4 MFA assurance-gate unit tests. These are not a substitute for live two-account backend acceptance.

## 5 December 2026 — Documentation reconciliation and Phase 1 investigation

### Completed

- Reconciled `README.md` with the current product parity report and the eight-priority roadmap.
- Removed the stale claim that Auth MFA, active-session/device management and encrypted local session handling were absent.
- Added an explicit security boundary: account security does not prove E2EE, and no E2EE claim is permitted before implementation and independent assessment of client cryptography and key lifecycle.
- Updated the last verified build snapshot to #771 and refreshed the repository inventory to 185 files / 90 migrations.
- Added [the two-account device acceptance checklist](TWO_ACCOUNT_ACCEPTANCE.md) covering account signup/email verification, TOTP MFA, session revocation, friend requests, follow/unfollow, profile lock, block/restrict, direct/group messaging, message actions, disappearing messages and push notifications.

### Actions/CI investigation

Checked the latest four runs after Build #771:

| Workflow run | Job ID | Job start to finish (UTC) | Runner ID | Steps | Result |
|---|---:|---|---:|---:|---|
| [#942 / 47486883799](https://github.com/djashiq94/NEXO-Android/actions/runs/47486883799) | 145570469352 | 06:02:52–06:02:54 | 0 | 0 | Failure before runner allocation |
| [#943 / 47487008632](https://github.com/djashiq94/NEXO-Android/actions/runs/47487008632) | 145570870294 | 06:04:17–06:04:19 | 0 | 0 | Failure before runner allocation |
| [#944 / 47487011969](https://github.com/djashiq94/NEXO-Android/actions/runs/47487011969) | 145570881289 | 06:04:20–06:04:21 | 0 | 0 | Failure before runner allocation |
| [#945 / 47488390624](https://github.com/djashiq94/NEXO-Android/actions/runs/47488390624) | 145575254190 | 06:20:15–06:20:17 | 0 | 0 | Failure before runner allocation |

- The direct job records report `runner_id=0`, an empty runner name and an empty steps array for all four runs.
- The wrapper has no log URL; downloading #945's job log returns GitHub's `BlobNotFound` response.
- These runs did not check out the repository, restore dependencies, invoke Gradle, compile Kotlin or run tests. They do **not** prove a source-code failure.
- The current workflow requests `ubuntu-latest`. The connected GitHub tools do not expose the account's Actions billing/quota settings, so the exact external cause (for example runner allocation/service or account usage restriction) cannot be identified from the available job metadata. No speculative source edit or runner-label change was made.
- This execution has GitHub repository/Actions metadata access, but no interactive Codespaces terminal or Android emulator-control tool. The Codespaces build and physical-device verification therefore remain unrun.

### Phase 1 status

- [x] Reconcile product parity/security status and update README.
- [x] Inspect current post-#771 workflow job records and distinguish pre-runner failures from build/test failures.
- [x] Prepare manual two-account acceptance cases.
- [ ] Restore a usable hosted runner or run the build in the owner's active Codespace.
- [ ] Run `bash ci/build-apk-codespaces.sh` in the original signing-key Codespace; retain the current installed APK and require the four-ABI publisher verification before any install.
- [ ] Run `testDebugUnitTest` and `connectedDebugAndroidTest` successfully for the latest source.
- [ ] Execute the two-account device checklist and record evidence.

## Next work order

1. Resolve the Actions runner-startup/account-usage blocker or use the original Codespace to perform the JVM build and four-ABI publication.
2. Run the emulator Compose suite, especially shared controls and profile pin/Reels UI.
3. Execute the two-account auth/privacy/messaging/push checklist.
4. Only after Phase 1 has a clean testable baseline, proceed to call reliability, voice-message polish and the E2EE architecture audit. Do not deploy new schema or cryptographic code without a threat model, current Supabase documentation review, SQL/RLS/grant review and verification plan.

## Commit record

- README parity/security reconciliation: `2df1ff4ea9bd2dd7e5be6ab6cb0df8d8b587ea96`.
- README repository inventory/runner diagnosis update: `688daa42da410a27c91eab3f74ea0b84c9f7c9de`.
- The commit creating this execution log is recorded in the GitHub commit history after creation.

### Controlled Actions retry — 5 December 2026

- Retried the failed job for workflow run #945 once through GitHub Actions. GitHub accepted the retry, but run attempt 2 again failed before runner allocation: job ID `145580225679`, `runner_id=0`, empty runner name, zero steps, start `06:38:27Z`, finish `06:38:28Z`.
- No checkout, setup, dependency resolution, Gradle invocation, Kotlin compilation or test ran. Repeated retries are not useful until the hosted-runner/account-usage issue is cleared. No workflow YAML or application source changes were made to mask this external blocker.
- Latest documentation-link commit on `main`: `bd00acd710a6110090c3d83b43c1d22b0f88aa66`.

### Runner-trigger cleanup and diagnostic handoff — 5 December 2026

- Added `docs/ACTIONS_RUNNER_DIAGNOSTICS.md` with the exact failed job/run IDs, runner labels, timestamps, evidence boundaries, and non-spending checks for owner billing/usage and repository Actions policy.
- The public GitHub Status page currently shows Actions operational and no incident reported for 5 December; its 4 December Actions incident is marked resolved. The NEXO jobs failed on 5 December after the reported resolution. This does not exclude a private account/repository-specific restriction.
- Confirmed the two additional documentation commits (#946 and #947) also failed before runner allocation: #946 job `145580153420` and #947 job `145580306941`, both `ubuntu-latest`, `runner_id=0`, empty runner name, zero steps and 1–2 second duration.
- Fixed the repository workflow's push `paths-ignore` list to include `EXECUTION_LOG.md`. README, `docs/**`, CI helpers, devcontainer setup and workflow files are already ignored. `workflow_dispatch` remains enabled. The workflow-only fix is ignored by its own push trigger.
- Updated README's repository inventory to 188 tracked files, 90 migrations and the currently present three JVM/Compose test source files. This count includes the new diagnostics guide and all documentation files.
- No Gradle, Kotlin compile, JVM test, Android emulator test, Codespaces build or device acceptance could be run from this connected session. Latest verified APK remains Build #771 (`0.2.3+771`).

**New commits:** workflow path-ignore fix `2fd6cf9ffc3a3a9c927642c73233b6b0b3d8a133`; runner diagnostics guide `555f2bedb365ffefa23a0a49918d1695f3cc40e4`; README link/inventory refresh `4f01eaf36035adab4598f9cc238870a885dfcb6d`.

**Phase 1 remains blocked** on a usable build environment and owner-controlled device/test accounts. The first outstanding manual diagnostic is to inspect the failed run summary annotation and private-repository Actions usage/policy; do not enable paid usage as a workaround.
