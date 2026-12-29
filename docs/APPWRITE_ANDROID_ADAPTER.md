# NEXO Appwrite Android adapter

**Status:** Optional Appwrite client, device-based account adapter, encrypted cookie persistence, the initial profile TablesDB schema, and a verified-user-only profile Function are configured in the isolated evaluation project. The Function is deployed and ready. Supabase remains the active production backend. No Appwrite user rows or production data have been imported.

## Configuration

The Android build accepts these optional values:

- Gradle property `nexoAppwriteEndpoint` or environment variable `NEXO_APPWRITE_ENDPOINT`.
- Gradle property `nexoAppwriteProjectId` or environment variable `NEXO_APPWRITE_PROJECT_ID`.

The endpoint defaults to `https://sgp.cloud.appwrite.io/v1` for the Singapore evaluation project. The project ID defaults to empty in Android builds. An empty project ID leaves Appwrite disabled, so a normal build does not make Appwrite requests. The isolated project is `NEXO-Migration-Test` (`6b2763a8000a2cf88760`); the project ID is public client configuration, not a secret.

For local development, add values to the untracked `local.properties` file or supply environment variables to Gradle. The endpoint and project ID are public client configuration, not secrets. Never put an Appwrite API key in the Android app or commit one to Git.

## SDK and client lifecycle

- The adapter pins Appwrite Android SDK `32.0.0`, which includes the account-device methods required for native account switching.
- `NexoAppwrite` owns one shared `Client` and one `Account` service.
- Do not create one Appwrite `Client` per saved account. The Android SDK uses a shared preference file named `myCookie`; separate clients would compete for the active session and device cookies.
- Appwrite account switching uses one device per app installation. The device holds one session per user and Appwrite switches the active session by session ID.

## Encrypted cookie persistence

`NexoAppwriteCookieContext` intercepts the SDK's `myCookie` preference file and returns `NexoAppwriteEncryptedSharedPreferences` instead of ordinary preferences.

- Every stored value is AES-GCM encrypted with a non-exportable Android Keystore key.
- The preference-file name and entry key are supplied as AES-GCM authenticated additional data (AAD).
- Legacy plaintext entries are encrypted and synchronously committed before the SDK reads them.
- Decryption or KeyStore errors fail closed. There is no plaintext fallback.
- The SDK's expected `SharedPreferencesCookieStore` contract remains intact: it can enumerate cookie values, write URI-to-cookie JSON strings, remove entries, and clear the store.

Five instrumented tests cover encryption at rest, legacy migration, key-binding integrity, removal/clear behavior, and restoration through a newly constructed Appwrite SDK cookie store. The SDK restoration test uses the actual `SharedPreferencesCookieStore` and a domain-qualified cookie. They require execution on an Android emulator before the security gate can be marked verified.

## Isolated account operations

`NexoAppwriteAccounts` currently provides:

- `ensureDevice()` to create or reuse the app-installation device.
- `signIn(email, password)` to add an account to that device.
- `listAccounts()` to return safe account/session summaries.
- `switchAccount(sessionId)` to activate one of the device's sessions.
- `removeAccount(sessionId)` to remove one account while restoring the previously active one when possible.
- `signOutActive()` and `signOutAll()` for scoped sign-out.

The account summary intentionally excludes session secrets, device secrets, provider access tokens, and refresh tokens. Session IDs are identifiers, not authentication credentials. After switching accounts, the caller must clear account-scoped caches and Realtime subscriptions; this adapter does not yet change the active NEXO UI or repository layer.

## Appwrite APK update channel

The isolated project now has a public-read release manifest table at `nexo_main.nexo_releases` and a private Storage bucket named `nexo_assets`. The release manifest row is intended to use the stable row ID `latest`; no row or APK files have been published yet.

The app updater now:

1. Reads the Appwrite release row from the public TablesDB endpoint using the public project ID.
2. Parses `manifest_json`, selects the first compatible ABI in Android's device-preference order (`Build.SUPPORTED_ABIS`), and accepts APK URLs only from the configured Appwrite `nexo_assets` bucket or the temporary legacy Supabase release prefix.
3. Downloads the APK and verifies byte count, SHA-256, package ID, version code and signing certificate before handing it to Android's installer flow.
4. Uses the legacy Supabase `latest.json` manifest only as a transition fallback when the Appwrite manifest cannot be read. Keep this fallback until at least one Appwrite release has been installed and verified on a real device.

The release publisher is source-controlled at `ci/publish_appwrite_release.py`. It is shared by GitHub Actions and the Codespaces build script. It uploads exactly four ABI variants (`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`), with no universal APK, verifies each file's metadata and public-read permission, writes the release manifest, reads it back, and retains the four variants from the newest two release versions (eight APKs total) and only removes older recognized release APKs after public manifest read-back. It uses a server-side Appwrite API key from the GitHub secret `NEXO_APPWRITE_API_KEY`; no API key is embedded in the Android application.

**Verification status:** The source and offline regression tests are committed, but the first Appwrite release-check workflow run failed before any job steps started. Kotlin compilation, the Appwrite upload flow and an in-app update installation have not yet been verified. The key has not been configured in GitHub Actions or Codespaces secrets, and the Storage bucket and release table remain empty. Do not call Appwrite the active update channel until the first real release and device installation pass.

## Deliberate boundaries

- `NexoApplication` initializes optional Appwrite configuration, but all existing repositories and screens continue using Supabase.
- The isolated Appwrite evaluation project is configured, but Appwrite authentication and profile repositories are not wired into the NEXO UI. Existing repositories and screens continue using Supabase.
- No TablesDB schema, user import, Storage migration, Realtime subscription, or Functions migration is included.
- Supabase production remains untouched until the security, compatibility, data-parity, and acceptance gates pass.
- Do not add Appwrite API keys to the Android client. Privileged operations belong in trusted server-side Functions.

## Initial profile TablesDB schema

The isolated evaluation database now contains these three tables:

| Table | Purpose | Android model contract |
|---|---|---|
| `profiles` | Member identity, username, names, profile media paths and status | `NexoProfile`, `NexoProfileUpdate` |
| `member_private` | Date of birth and private member details | `NexoPrivateInfo`, `NexoPrivateInfoUpdate` |
| `profile_privacy` | Visibility, discovery and profile-lock settings | `NexoProfilePrivacy`, `NexoProfilePrivacyUpdate` |

Schema-as-code snapshot: [`appwrite/schema/profile-tables.json`](../appwrite/schema/profile-tables.json).

### Identity and migration linkage

- Each TableDB row ID will equal the corresponding Appwrite Auth user's `$id`.
- The `user_id` column mirrors that Appwrite Auth ID for compatibility with NEXO's current data contracts.
- `profiles.legacy_supabase_user_id` is nullable and unique. It is reserved for mapping a legacy Supabase Auth UUID to the Appwrite user ID; it is not a credential.
- `member_id` remains nullable and unique until a trusted provisioning Function assigns it. Do not generate it on the Android client.
- Email remains in Appwrite Auth, not duplicated in the profile table.

### Access policy

All three tables currently have empty table-level permissions (`$permissions: []`) and row security enabled. No rows exist and no per-row grants have been created. This intentionally prevents direct client/table access at this stage.

All three tables retain empty table-level permissions and `rowSecurity: true`. The deployed Function also creates rows with an explicit empty permissions array, so even the owner cannot bypass server-side validation through direct TablesDB access. Every read and write must pass through the Function. Cross-member profile views remain disabled until friendship, block, custom-audience and profile-lock data and checks have been migrated and tested. `member_private` is only returned to the verified account owner. Do not replace these checks with public table reads or client-side filtering.

The historical `profile_photo_url` and `cover_photo_url` field names are retained for Android model compatibility, but values should be Storage object paths. A Function should issue a signed URL only after checking effective access.

### Schema completeness boundary

The tracked repository does not contain the original full DDL for the base `profiles`, `member_private`, and `profile_privacy` tables. This first slice is based on the Android serialization models, the limited PostgreSQL test fixture, and documented owner-only RLS rules. It is not yet proof of full schema parity. Recover/compare the complete live source columns, constraints, defaults, triggers, and indexes before any production import. Privacy choice values also require a server-side allowlist review before exposing update operations.

## Deployed trusted profile Function

The isolated Appwrite project now has Function `nexo_profile_api`:

- Deployment: `6b277c82052156bf3146` (build status: `ready`).
- Runtime: Node.js 22; entrypoint `src/main.js`; 15-second timeout.
- Execution permission: `users/verified` only.
- Per-execution API key scopes: `rows.read`, `rows.write` only.
- No events, schedule, custom domain, or API key committed to Git.

The Function validates `x-appwrite-user-id` against `x-appwrite-user-jwt` by calling `Account.get()`, rejects unverified email accounts, and derives the target user ID only from the verified Appwrite account response. Its TablesDB API key is the ephemeral key supplied for that execution. All created rows explicitly use `permissions: []`; this keeps direct client TablesDB access disabled even for the owner and forces reads/writes through the server-side field allowlists.

Implemented routes:

| Method | Route | Behavior |
|---|---|---|
| GET | `/health` | Authenticated runtime check |
| POST | `/profile/provision` | Idempotently create the caller's profile, private-info and privacy rows |
| GET | `/profile/me` | Read only the caller's three rows |
| PATCH | `/profile/me` | Update allowed profile fields |
| PATCH | `/profile/me/private` | Update allowed private-information fields |
| GET | `/profile/me/privacy` | Read the caller's privacy row |
| PATCH | `/profile/me/privacy` | Update validated privacy choices |

Cross-member routes return `501` intentionally. The friendship, block, custom-audience and profile-lock checks are not yet available in Appwrite, so the Function does not reveal another member's profile even when a profile visibility setting says `public`.

Local Function checks: **16 tests passed** (`npm test`), including a mocked two-account isolation test that provisions two identities, updates one profile, confirms the other remains unchanged, keeps cross-member reads disabled, and verifies empty direct-row permissions for all six rows. JavaScript syntax checks passed (`npm run check`). This is a local mock, not a live Appwrite two-account integration test. A live unauthenticated `GET /health` execution returned HTTP `401`, confirming the endpoint fails closed without an Appwrite user session. No live authenticated account test has been run yet because this evaluation project has no test users or profile rows. Live provisioning, authenticated reads/updates, and direct client TablesDB denial remain acceptance gates. The Android cookie-storage instrumentation tests also remain pending on a working emulator runner.

Function source, package metadata and a source/test bundle are stored under [`appwrite/functions/nexo-profile-api/`](../appwrite/functions/nexo-profile-api/). The focused two-identity isolation simulation is in [`test/profile-isolation.test.js`](../appwrite/functions/nexo-profile-api/test/profile-isolation.test.js).

## Next implementation steps

1. Configure the Appwrite release API key as GitHub Actions and Codespaces secrets, then obtain successful offline publisher CI results.
2. Publish a controlled first release to the isolated Appwrite project and verify an in-app update on an Android device before removing the legacy Supabase updater fallback.
3. Run all five Android instrumented cookie-storage tests and verify persistence across an app restart.
4. Create two disposable, verified Appwrite test accounts and run authenticated provisioning/read/update tests for each account; verify direct TablesDB reads/writes remain denied.
5. Migrate friendship, block, custom-audience and profile-lock checks before enabling any cross-member profile route.
6. Wire the Appwrite client-side Function execution calls into a non-production profile flow only after the two-account tests pass.
7. Complete migration parity tests before moving any NEXO feature repository.
