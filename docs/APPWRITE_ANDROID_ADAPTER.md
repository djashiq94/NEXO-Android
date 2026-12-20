# NEXO Appwrite Android adapter

**Status:** Initial client/configuration scaffold committed. Supabase remains the active production backend.

## Configuration

The Android build accepts these optional values:

- Gradle property `nexoAppwriteEndpoint` or environment variable `NEXO_APPWRITE_ENDPOINT`.
- Gradle property `nexoAppwriteProjectId` or environment variable `NEXO_APPWRITE_PROJECT_ID`.

The endpoint defaults to `https://cloud.appwrite.io/v1`. The project ID defaults to empty. An empty project ID leaves Appwrite disabled, so a normal build does not make Appwrite requests.

For local development, add values to the untracked `local.properties` file or supply environment variables to Gradle. The endpoint and project ID are public client configuration, not secrets. Never put an Appwrite API key in the Android app or commit one to Git.

Example local Gradle properties (replace the project ID with the value from the isolated evaluation project):

```properties
nexoAppwriteEndpoint=https\://cloud.appwrite.io/v1
nexoAppwriteProjectId=YOUR_EVALUATION_PROJECT_ID
```

## Current adapter surface

- `NexoAppwrite.initialize(context)` creates the SDK client only when a project ID is configured.
- `NexoAppwrite.client` exposes the configured SDK client.
- `NexoAppwrite.account` exposes the Appwrite Account service for isolated evaluation work.
- `NexoAppwrite.isConfigured` reports whether initialization succeeded.
- `NexoAppwriteSettingsTest` covers endpoint defaults, whitespace normalization, and disabled-by-default behavior.

## Deliberate boundaries

- `NexoApplication` initializes this optional client, but all existing repositories continue using Supabase.
- Do not reuse the encrypted Supabase session format as an Appwrite session.
- Do not switch the current multi-account flow to Appwrite until a separate Appwrite session store and account-slot isolation have been designed and tested.
- No database writes, user imports, Storage migration, Realtime subscriptions, or Functions are performed by this scaffold.
- Do not add Appwrite API keys to the Android client. Privileged operations belong in trusted server-side Functions.
- Production Supabase remains untouched until a full dry run and acceptance suite pass.

## Next implementation steps

1. Add an Appwrite-specific encrypted session store and define per-account client isolation.
2. Implement sign-up/sign-in/session restoration against a test project.
3. Create the minimal TablesDB schema for profiles and validate row permissions with two test accounts.
4. Add migration parity tests before moving any NEXO feature repository.
