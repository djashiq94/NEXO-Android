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

## Current status interpretation

- The GitHub Status page checked on 5 December 2026 showed Actions operational and no incident reported for 5 December. It listed a resolved Actions incident on 4 December. The NEXO failed jobs above occurred on 5 December after that incident's reported resolution, so the public incident timeline alone does not establish their cause.
- GitHub's documentation confirms that private repositories use plan-dependent included compute for hosted runners: [Actions billing and usage](https://docs.github.com/en/actions/concepts/billing-and-usage).
- The connected repository tools cannot inspect the owner's private billing usage, budget enforcement, personal account restrictions or organization Actions policy. The exact reason therefore remains unconfirmed until the owner checks the account/repository settings or GitHub Support provides the annotation.
- GitHub Codespaces is a separate manual build path. The NEXO Codespaces builder runs `testDebugUnitTest`, creates universal and four ABI APKs, checks the shared signing certificate and publishes through the authenticated Supabase update publisher. It does not run the emulator UI test suite; that still needs a working emulator workflow.
- The current ChatGPT session does not provide an interactive Codespaces terminal or Android emulator controller, so it cannot run those commands in the owner's existing Codespace.

## Repository-side prevention

The Android workflow's push `paths-ignore` now includes `EXECUTION_LOG.md`. README, documentation, CI helper scripts, devcontainer setup and workflow-only edits are already ignored. This prevents execution-log-only commits from starting unnecessary Android build jobs. Manual `workflow_dispatch` remains available.
