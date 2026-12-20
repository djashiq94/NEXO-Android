# NEXO Appwrite Android adapter

**Status:** Optional Appwrite client, device-based account adapter, encrypted cookie persistence, and the first profile TablesDB schema slice are configured for isolated evaluation. Supabase remains the active production backend. The Appwrite project contains schema only; no user rows or production data have been imported.

## Configuration

The Android build accepts these optional values:

- Gradle property `nexoAppwriteEndpoint` or environment variable `NEXO_APPWRITE_ENDPOINT`.
- Gradle property `nexoAppwriteProjectId` or environment variable `NEXO_APPWRITE_PROJECT_ID`.

The endpoint defaults to `https://cloud.appwrite.io/v1`. The project ID defaults to empty. An empty project ID leaves Appwrite disabled, so a normal build does not make Appwrite requests.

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

## Deliberate boundaries

- `NexoApplication` initializes optional Appwrite configuration, but all existing repositories and screens continue using Supabase.
- No cloud project is configured; no Appwrite network operation is performed during app startup.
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

The eventual provisioning Function must create rows and assign owner-only read/update permissions. Cross-member profile views must go through a server-side Function that enforces profile visibility, DOB visibility, friend relationship, block, and profile-lock rules. `member_private` must never be directly readable by another member. Do not replace these checks with a public table read or client-side filtering.

The historical `profile_photo_url` and `cover_photo_url` field names are retained for Android model compatibility, but values should be Storage object paths. A Function should issue a signed URL only after checking effective access.

### Schema completeness boundary

The tracked repository does not contain the original full DDL for the base `profiles`, `member_private`, and `profile_privacy` tables. This first slice is based on the Android serialization models, the limited PostgreSQL test fixture, and documented owner-only RLS rules. It is not yet proof of full schema parity. Recover/compare the complete live source columns, constraints, defaults, triggers, and indexes before any production import. Privacy choice values also require a server-side allowlist review before exposing update operations.

## Next implementation steps

1. Run all five Android instrumented cookie-storage tests and verify persistence across an app restart.
2. Configure an isolated Appwrite evaluation project and test account-device behavior on Android.
3. Wire Appwrite authentication and account switching into a non-production test flow after the security/device checks pass.
4. Add two-account permission tests and implement the trusted profile provisioning/read Functions against the locked-down TablesDB schema.
5. Complete migration parity tests before moving any NEXO feature repository.
