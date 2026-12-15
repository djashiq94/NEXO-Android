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
