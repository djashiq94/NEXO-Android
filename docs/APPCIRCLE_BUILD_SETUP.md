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
