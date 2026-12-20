# NEXO Appwrite storage and release strategy

**Status (20 December 2026):** The isolated Appwrite project has a private Storage bucket and a public-read release-manifest table. The Appwrite publisher, GitHub Actions publication step, Codespaces publisher integration and Appwrite-first Android update lookup are now committed to `main`. The release CI job did not start its first step on its initial run, so source tests and Kotlin compilation are not yet verified. The Appwrite API key has not been configured in GitHub secrets. No APKs, media, backups, or user data have been copied or deleted; Supabase remains the production backend.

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

1. Build all four ABI variants using the existing NEXO signing certificate.
2. Reject any variant larger than the Appwrite 50 MB object limit.
3. Calculate SHA-256 and exact byte size locally.
4. Upload each APK with a unique version/run/ABI file ID and only `read("any")` permission.
5. Read each uploaded file's metadata back and compare ID, name and size.
6. Publish the manifest row only after all four uploads pass verification.
7. Read the public manifest row back and validate its version, build SHA, APK IDs/URLs, hashes and sizes.
8. Only after successful manifest read-back, delete all older release APK objects. Keep the current four ABI variants.
9. If any step fails, do not delete the previous release and do not publish a partial manifest.

The Android updater now fetches the public Appwrite manifest row first, selects the device ABI, downloads from the Appwrite bucket, and retains the package-name, version-code, SHA-256 and signing-certificate checks. A temporary read-only Supabase manifest fallback remains so already-installed builds can bridge to the first Appwrite release. Do not remove the fallback until Appwrite publication and a real in-app update have passed acceptance testing. Do not build or publish an APK merely to test the pipeline.

## Required GitHub and Codespaces configuration

Create a narrowly scoped Appwrite API key in the isolated NEXO Appwrite project. The release publisher requires only:

- `files.read`
- `files.write`
- `rows.read`
- `rows.write`

Store the key in both locations, restricted to `djashiq94/NEXO-Android` where applicable:

- GitHub Actions repository secret: `NEXO_APPWRITE_API_KEY`.
- GitHub Codespaces user secret: `NEXO_APPWRITE_API_KEY`.

The Actions workflow uses the repository secret. The manual Codespaces build script uses the Codespaces user secret. These are separate GitHub secret scopes and both must be configured if both build paths are to publish.

The Appwrite API key is never placed in Android BuildConfig, the APK, source, manifest, shell command arguments, logs, or checked-in files. It is read by the Python release publisher from its process environment. Never paste the key into ChatGPT or GitHub source files.

The GitHub integration connected to this session cannot create repository or Codespaces secrets. This is a one-time owner setup in GitHub Settings.

## Free-plan capacity and migration boundaries

Appwrite Free currently lists 2 GB total storage, 5 GB monthly bandwidth, a 50 MB per-file limit, one Storage bucket, one TablesDB database, and two Functions. The current profile API already consumes one Function slot. Free-plan storage uploads stop when the storage quota is exceeded; the project must be monitored and cleaned before it reaches the limit.

The four ABI APK variants from the current build are each designed to fit below 49 MB. The universal APK has been reported at about 61 MB, so it must not be uploaded to this Free bucket. Keep only one current four-ABI release set after verification; do not migrate the historical APK archive wholesale.

Supabase Free currently includes 1 GB Storage. The existing over-quota state is not fixed by simply copying the historical archive to Appwrite: that archive can exceed Appwrite's entire 2 GB allowance. Keep the Supabase source intact while designing a safe inventory and cleanup. Do not delete existing Supabase objects until their ownership, references, recovery requirements, and replacement URLs have been verified.

## Current implementation and remaining acceptance work

### Source integration committed to main

- `ci/publish_appwrite_release.py` uploads the four supported ABI variants in Appwrite Storage chunks, validates size and SHA-256 locally, verifies uploaded file metadata and public per-file reads, writes the `latest` TablesDB row, reads it back publicly, and only then deletes older NEXO APK release objects.
- `.github/workflows/android-debug.yml` calls the publisher only after the Android build, signature checks and four-ABI preparation pass. A normal push without the Appwrite secret skips publication; a manually requested publish fails clearly when the secret is missing.
- `ci/build-apk-codespaces.sh` now calls the same publisher instead of the Supabase update publisher. It reads the Appwrite and legacy Supabase version codes to keep the next release monotonic.
- `AppUpdateRepository.kt` reads Appwrite first, validates the release URL, and downloads with project header, byte-count, SHA-256, package, version and signing-certificate checks. It retains a temporary legacy Supabase manifest fallback for installed versions.
- `ci/test_publish_appwrite_release.py` and `.github/workflows/appwrite-release-checks.yml` add offline publisher checks without requiring an APK build or Appwrite API key.

### Still required before Appwrite becomes the active update channel

1. Configure `NEXO_APPWRITE_API_KEY` in GitHub Actions repository secrets and Codespaces user secrets with the four scopes above.
2. Obtain a successful run of `Appwrite release publisher checks`. Both attempts of workflow run `50596623128` and subsequent workflow runs `50596987901` and `50597070667` also failed before any job steps started (their job step lists were empty); an intermediate run was cancelled when a newer commit arrived. These are runner-startup failures, not passing or failing source-test results. The Kotlin updater changes remain source-only and have not been compiled.
3. Build and publish a controlled first release from the existing shared signing certificate. Verify all four Appwrite objects, public manifest read-back, and deletion of stale release objects in the isolated project.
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
