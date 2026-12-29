# NEXO Appwrite storage and release strategy

**Status (20 December 2026):** The isolated Appwrite project has a private Storage bucket and a public-read release-manifest table. The four-ABI publisher and build integrations are source-controlled; Appwrite remains an optional release destination and has not been activated for production updates. The Codemagic workflow has not yet been run; the earlier GitHub-hosted release CI job failed before its first step, so current source tests and Kotlin compilation remain unverified. The Appwrite API key has not been configured. No APKs, media, backups, or user data have been copied or deleted; Supabase remains the production backend.

## Architecture decision

- Supabase remains the only production source of truth for authentication, profiles, friendships, groups, posts, comments, stories, messages, notifications, calls, and their relational rules.
- Appwrite Storage is the target for new APK releases first. This is the lowest-risk storage migration because APKs are immutable release artifacts and do not need user ownership or private-media access rules.
- Appwrite TablesDB `nexo_main.nexo_releases` holds one public-readable `latest` release row. The row is not created until a release pipeline publishes its first Appwrite APK set.
- Appwrite Storage bucket `nexo_assets` is private by default. Only each versioned APK file receives public read permission. The bucket itself has no public permissions.
- New profile, post, story, message, album, and group media must remain on the current Supabase paths until an authenticated Appwrite media gateway validates Supabase sessions, checks owner/conversation/group membership and block/privacy rules, and issues controlled downloads. Do not expose user media by making the bucket public.
- Database backups are a separate, encrypted, integrity-checked workflow. Do not write production records into the Appwrite profile evaluation tables as part of the storage migration.

## Provisioned Appwrite resources

Project: `NEXO-Migration-Test` (`6b2763a8000a2cf88760`), region `sgp`, endpoint `https://sgp.cloud.appwrite.io/v1`.

### Storage bucket: `nexo_assets`

- Bucket permissions: empty (private).
- Per-file security: enabled.
- Encryption and antivirus scanning: enabled.
- Image metadata stripping: enabled.
- Compression and image transformations: disabled.
- Maximum object size: 50,000,000 bytes.
- Allowed extensions: apk, json, jpg, jpeg, png, webp, gif, mp4, m4v, mov, pdf, txt, zip, gz, sql.
- Current stored bytes: 0.

### Release manifest table: `nexo_main.nexo_releases`

- Row security: enabled.
- Table permission: `read("any")`; no public write permission.
- Intended singleton row ID: `latest`.
- Columns: `manifest_json`, `version_code`, `version_name`, `build_sha`, `published_at`.
- No release row or APK has been published yet.

The schema snapshot is `appwrite/schema/storage-and-releases.json`.

## Release publication acceptance rules

The release publisher must:

1. Build exactly four APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) using the existing NEXO signing certificate.
2. Reject any APK if it exceeds the Appwrite 50 MB object limit.
3. Calculate the SHA-256 and exact byte size of every APK locally.
4. Upload all four APKs with unique version/run/ABI file IDs and only `read("any")` permission.
5. Read every uploaded file's metadata back and compare ID, name and size.
6. Publish the manifest row only after the upload passes verification.
7. Read the public manifest row back and validate its version, build SHA, all four ABI URLs, hashes and sizes.
8. Only after successful manifest read-back, retain the four APKs from the newest release and the four APKs from the immediately previous release (eight files total); delete older recognized NEXO APK objects only.
9. If any step fails, do not delete the previous release and do not publish an unverified manifest.

The Android updater selects the first compatible ABI in `Build.SUPPORTED_ABIS` order and retains package-name, version-code, SHA-256 and signing-certificate checks. A temporary read-only Supabase manifest fallback remains so already-installed builds can bridge to the first Appwrite release. Do not remove the fallback until Appwrite publication and a real in-app update have passed acceptance testing. Do not build or publish an APK merely to test the pipeline.

## Required GitHub, Codespaces and Codemagic configuration

Create a narrowly scoped Appwrite API key in the isolated NEXO Appwrite project. The release publisher requires only:

- `files.read`
- `files.write`
- `rows.read`
- `rows.write`

Store the key only in the build services you intend to use, restricted to this repository where supported:

- GitHub Actions repository secret: `NEXO_APPWRITE_API_KEY`.
- Codemagic application-level secret in the `nexo-secrets` variable group: `NEXO_APPWRITE_API_KEY` (optional; without it, Codemagic builds and retains the APK artifact but does not publish it).
- GitHub Codespaces user secret: `NEXO_APPWRITE_API_KEY` (optional legacy build path).

The GitHub Actions workflow, Codemagic workflow, and Codespaces script read their own respective secret scopes. Configure each service separately; secrets are not automatically shared between GitHub and Codemagic.

The Appwrite API key is never placed in Android BuildConfig, the APK, source, manifest, shell command arguments, logs, or checked-in files. It is read by the Python release publisher from its process environment. Never paste the key into ChatGPT or GitHub source files.

The connected GitHub integration cannot create repository or Codespaces secrets. Configure GitHub secrets in repository Settings. Configure Codemagic variables in the app's Environment variables settings, using the `nexo-secrets` group and marking both values Secret. Never paste either value into chat or commit it to source.



### Codemagic cloud build

The root-level `codemagic.yaml` defines one `main`-branch workflow. It runs the repository's offline checks and Android JVM tests, builds four ABI-specific APK flavors (`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`), verifies every APK against the shared signing certificate, and exports all four files under `release-apks/`.

In Codemagic, connect `djashiq94/NEXO-Android`, select the `main` branch, and scan for the root `codemagic.yaml`. Create an application-level environment variable group named `nexo-secrets` containing:

- `NEXO_DEBUG_KEYSTORE_BASE64` — required Secret containing the exact existing NEXO debug keystore, base64 encoded.
- `NEXO_APPWRITE_API_KEY` — optional Secret with only `files.read`, `files.write`, `rows.read`, and `rows.write` scopes. Add it only when ready to enable automatic Appwrite release publishing.

**Signing-key safety:** do not generate a replacement keystore. Android will reject an update if its signing certificate differs from the installed NEXO app. GitHub does not reveal the value of an existing Actions secret, so it cannot be copied out of GitHub's secret settings; the exact original keystore file or its securely held base64 value is needed to configure Codemagic. If that original key is unavailable, keep the current installed app and do not publish a replacement-signed APK.

The Codemagic workflow publishes only from `main`, only after all four APKs pass size and certificate checks, and only when `NEXO_APPWRITE_API_KEY` is configured. Without that optional key, the build produces an artifact and skips Appwrite changes. The workflow does not modify Supabase production data.

## Free-plan capacity and migration boundaries

Appwrite Free currently lists 2 GB total storage, 5 GB monthly bandwidth, a 50 MB per-file limit, one Storage bucket, one TablesDB database, and two Functions. The current profile API already consumes one Function slot. Free-plan storage uploads stop when the storage quota is exceeded; the project must be monitored and cleaned before it reaches the limit.

Build and publish exactly four ABI-specific APKs per release: `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`. The update manifest lists all four variants, and the Android updater chooses the first compatible ABI in `Build.SUPPORTED_ABIS` order. Retain exactly the four APKs from the newest release and the four APKs from the immediately previous release (eight APKs total).

Supabase Free currently includes 1 GB Storage. The existing over-quota state is not fixed by simply copying the historical archive to Appwrite: that archive can exceed Appwrite's entire 2 GB allowance. Keep the Supabase source intact while designing a safe inventory and cleanup. Do not delete existing Supabase objects until their ownership, references, recovery requirements, and replacement URLs have been verified.

## Current implementation and remaining acceptance work

### Source integration committed to main

- `ci/publish_appwrite_release.py` uploads all four ABI-specific APKs in Appwrite Storage chunks, validates size and SHA-256 locally, verifies uploaded file metadata and public per-file reads, writes the `latest` TablesDB row, reads it back publicly, and only then deletes older NEXO APK release objects.
- `.github/workflows/android-debug.yml` calls the publisher only after the Android build, signature checks and four-APK preparation pass. A normal push without the Appwrite secret skips publication; a manually requested publish fails clearly when the secret is missing.
- `codemagic.yaml` provides an alternate cloud build path for the same four ABI APKs, with the same signing-certificate check and optional Appwrite publisher. It is committed but has not yet been executed.
- `ci/build-apk-codespaces.sh` now calls the same publisher instead of the Supabase update publisher. It reads the Appwrite and legacy Supabase version codes to keep the next release monotonic.
- `AppUpdateRepository.kt` reads Appwrite first, validates the release URL, and downloads with project header, byte-count, SHA-256, package, version and signing-certificate checks. It retains a temporary legacy Supabase manifest fallback for installed versions.
- `ci/test_publish_appwrite_release.py` and `.github/workflows/appwrite-release-checks.yml` add offline publisher checks without requiring an APK build or Appwrite API key.

### Still required before Appwrite becomes the active update channel

1. Configure the existing `NEXO_DEBUG_KEYSTORE_BASE64` in Codemagic's `nexo-secrets` group. Add `NEXO_APPWRITE_API_KEY` to Codemagic and/or GitHub Actions only when ready to publish; use the four scopes above. Codespaces secrets are optional if that build path is no longer used.
2. Run the Codemagic workflow and obtain a successful result for offline checks, Android JVM tests, Kotlin compilation, all four ABI APKs, and the signing-certificate comparison. The earlier GitHub-hosted release CI job failed before its first step, so it did not provide a source-test result. The Kotlin updater changes remain uncompiled until a real builder run succeeds.
3. When explicitly ready for a first release, publish all four APKs from the existing shared signing certificate. Verify all four Appwrite objects, public manifest read-back, and safe cleanup of stale NEXO APK objects in the isolated project.
4. Install the update on a test Android device through NEXO's in-app updater. Verify the installed app data is preserved and Android accepts the package and signature. Keep the Supabase fallback until this passes.
5. Only after that acceptance test, treat Appwrite as the primary release destination. Continue to keep Supabase production authentication, database, functions and user-media references unchanged.

### Next storage migration stages

6. Inventory existing Supabase media objects and database references without deleting or rewriting them.
7. Build an authenticated Appwrite media gateway that validates Supabase JWTs and enforces ownership, conversation membership, group membership, block state and privacy before issuing upload/download access.
8. Migrate one media category at a time, first with test objects, then new uploads; update existing file references only after object checksums and access behavior match.
9. Build a separate scheduled encrypted backup flow for Supabase data and selected Storage objects, then perform a restore drill. Backup retention must never share the APK cleanup policy.

## References

- Appwrite pricing: https://appwrite.io/pricing
- Appwrite Free plan limits and quota behavior: https://appwrite.io/docs/advanced/billing/free
- Supabase pricing: https://supabase.com/pricing
- Supabase manual database backup guidance: https://supabase.com/docs/guides/platform/backups
