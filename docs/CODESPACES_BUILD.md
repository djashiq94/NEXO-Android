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

Open the Codespaces terminal (Terminal > New Terminal) and run:

    bash ci/build-apk-codespaces.sh

The script runs Android JVM unit tests, builds the universal and four ABI-specific debug APKs, verifies their signing certificate, and publishes the update to Supabase. Publication is accepted only when GitHub confirms that the authenticated account can write to the private repository and the built commit is exactly the current `main` branch.

The universal APK is also saved as:

    artifacts/nexo-universal-debug.apk

For normal updates, use **NEXO → Settings → App updates → Check now** after the script confirms publication. The Explorer download is available for manual testing, but the in-app updater is the preferred installation route.

## One-time signing setup for in-app updates

The APK currently installed from this Codespace is signed with this Codespace's Android debug keystore. GitHub Actions must use that exact same certificate, or Android will reject an update and may require uninstalling the installed app.

1. Keep the Codespace used to build the currently installed APK. Do not delete or recreate it before exporting its key.
2. In its terminal, run:

       bash ci/sync-debug-signing-key.sh

3. The helper checks that `~/.android/debug.keystore` matches the APK built in this Codespace, then pipes the keystore directly into GitHub's repository Actions secret store as `NEXO_DEBUG_KEYSTORE_BASE64`. It does not print the keystore or commit it to the repository.
4. If the helper reports a certificate mismatch, stop. Do not install another APK or uninstall NEXO; the key must be reconciled before the next release.
5. After the secret is uploaded, both Codespaces and GitHub Actions can use the same debug signing identity. The Codespaces publisher additionally verifies the account's repository write permission and that the source commit is the current `main` SHA before it creates upload URLs.

The Actions workflow intentionally fails before APK packaging when this secret is missing. It no longer relies on a runner cache that could restore a different debug certificate.

Codespaces now publishes four ABI-specific APKs and the update manifest to Supabase through the authenticated `nexo-app-update-publisher` Edge Function. It does not expose the service-role key or place a GitHub token in the repository. Android version codes use a UTC date-based sequence plus the increasing GitHub workflow run number (for Actions), or the current manifest's next available code (for Codespaces), so releases remain newer than the timestamp-versioned APK already installed.

## Stop the codespace

When finished, open https://github.com/codespaces, open the menu for the NEXO codespace, and choose **Stop**. Do not leave it running in the background.

## Scope and limitations

- This is a manual build environment, not an always-on CI runner.
- It does not run Android emulator UI tests.
- It publishes the NEXO APK variants and update manifest to Supabase only after the server verifies repository write access and the exact current main-branch commit.
- It does not deploy Supabase migrations or Edge Functions.
- The build script does not require or expose Supabase service-role credentials.
- The APK is a debug build, not a production-signed release.
- Codespaces quota and machine availability are controlled by GitHub and can change.
