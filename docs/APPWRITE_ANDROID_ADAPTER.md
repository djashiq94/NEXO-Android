# NEXO Appwrite Android adapter

**Status:** Optional Appwrite client, device-based account adapter, and encrypted cookie persistence are committed for isolated evaluation. Supabase remains the active production backend. No Appwrite project has been configured and no production data or configuration has been changed.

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

## Next implementation steps

1. Run all five Android instrumented cookie-storage tests and verify persistence across an app restart.
2. Configure an isolated Appwrite evaluation project and test account-device behavior on Android.
3. Wire Appwrite authentication and account switching into a non-production test flow after the security/device checks pass.
4. Add profile TablesDB schema and permission tests using two test accounts.
5. Complete migration parity tests before moving any NEXO feature repository.
