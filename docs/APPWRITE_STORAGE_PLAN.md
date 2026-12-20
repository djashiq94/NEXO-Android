# NEXO Appwrite storage and release strategy

**Status (20 December 2026):** The isolated Appwrite project now has a private storage bucket and a public-read release-manifest table. Supabase remains the production backend and the current Android app-update source. No APKs, media, backups, or user data have been copied or deleted.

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

The Android updater must fetch the public manifest row, select the device ABI, download from the Appwrite bucket, and retain the existing package-name, version-code, SHA-256 and signing-certificate checks. Do not build or publish an APK merely to test the pipeline.

## Required GitHub Actions configuration

Create a repository Actions secret named `NEXO_APPWRITE_API_KEY` after creating a narrowly scoped Appwrite API key. Required scopes for the release publisher are `files.read`, `files.write`, `rows.read`, and `rows.write`. The key must be used only by GitHub Actions, never embedded in the APK, Android source, or public repository.

The Appwrite Console/GitHub secret configuration is a one-time owner action because the connected GitHub integration cannot write repository secrets. Never paste the API key into a source file, issue, commit, build log, or Android configuration.

## Free-plan capacity and migration boundaries

Appwrite Free currently lists 2 GB total storage, 5 GB monthly bandwidth, a 50 MB per-file limit, one Storage bucket, one TablesDB database, and two Functions. The current profile API already consumes one Function slot. Free-plan storage uploads stop when the storage quota is exceeded; the project must be monitored and cleaned before it reaches the limit.

The four ABI APK variants from the current build are each designed to fit below 49 MB. The universal APK has been reported at about 61 MB, so it must not be uploaded to this Free bucket. Keep only one current four-ABI release set after verification; do not migrate the historical APK archive wholesale.

Supabase Free currently includes 1 GB Storage. The existing over-quota state is not fixed by simply copying the historical archive to Appwrite: that archive can exceed Appwrite's entire 2 GB allowance. Keep the Supabase source intact while designing a safe inventory and cleanup. Do not delete existing Supabase objects until their ownership, references, recovery requirements, and replacement URLs have been verified.

## Next implementation sequence

1. Add a GitHub Actions release publisher using the Appwrite API key secret, plus an explicit manual publish gate.
2. Change the Android update checker to read `nexo_releases/latest` and trust only Appwrite release URLs.
3. Change the Codespaces build script to publish to Appwrite instead of the Supabase update publisher; preserve the existing signing-key and version-code safeguards.
4. Test upload, metadata read-back, manifest read-back, ABI selection, download checksum, signing-certificate match, and old-release cleanup in the isolated project.
5. Only then switch future APK releases to Appwrite. Do not change production Supabase storage references in the same release.
6. Separately inventory the existing Supabase media buckets and plan a media migration gateway. Preserve private access semantics and update each row's storage reference atomically only after its file has been verified in Appwrite.
7. Add a separate scheduled encrypted database backup workflow and restore drill. Backups must not share release cleanup rules.

## References

- Appwrite pricing: https://appwrite.io/pricing
- Appwrite Free plan limits and quota behavior: https://appwrite.io/docs/advanced/billing/free
- Supabase pricing: https://supabase.com/pricing
- Supabase manual database backup guidance: https://supabase.com/docs/guides/platform/backups
