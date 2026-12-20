# NEXO Appwrite Profile API

Single authenticated Appwrite Function for the first NEXO profile migration slice.

## Deployed isolated Function

- Function ID: `nexo_profile_api`
- Deployment ID: `6b277c82052156bf3146`
- Runtime: Node.js 22
- Entrypoint: `src/main.js`
- Build command: `npm install`
- TablesDB: `nexo_main`
- Execution role: `users/verified`
- Ephemeral key scopes: `rows.read`, `rows.write`
- Function build status: `ready`
- Custom domains, events and schedules: disabled

The Function is deployed only in the isolated `NEXO-Migration-Test` Appwrite project. It does not connect to production Supabase.

## Routes

- `GET /health` — authenticated runtime health check.
- `POST /profile/provision` — idempotently creates the caller's three profile rows.
- `GET /profile/me` — reads only the caller's profile, private info and privacy settings.
- `PATCH /profile/me` — updates a strict profile field allowlist.
- `PATCH /profile/me/private` — updates a strict private-information allowlist.
- `GET /profile/me/privacy` — reads only the caller's privacy row.
- `PATCH /profile/me/privacy` — updates validated privacy choices.

The caller identity comes from Appwrite's execution headers and is verified by `Account.get()` using the injected user JWT. User IDs in request bodies are never accepted. The Function's ephemeral API key is limited to row reads and writes. Every created row receives an explicit empty permissions array (`$permissions: []`). Even the owner cannot access TablesDB directly from the client. Reads and writes must pass through this Function, which verifies the user JWT and takes the target user ID only from the verified account response. Unverified accounts are rejected.

Cross-member profile reads are deliberately disabled until Appwrite friendship, block, custom-audience and profile-lock checks have been migrated and tested. In particular, public profile settings are not enough to bypass block state or locked-profile behavior.

## Source and tests

The complete local source and test tree is archived in `source-and-tests.tar.gz`. Extract it into an empty directory:

```sh
tar -xzf source-and-tests.tar.gz -C .
npm install
npm test
npm run check
```

The archive includes `package.json`, `src/`, `test/`, and this README. It matches the source used for the deployment above.

Local verification on the current repository source: **16 tests passed**, and JavaScript syntax checks passed. The committed archive above contains the original 15-test bundle; the added two-identity isolation regression lives separately at `test/profile-isolation.test.js`. Copy that file into the extracted bundle's `test/` directory to reproduce the 16-test result.

The two-identity test uses mocked Appwrite services. It does not replace live two-account Appwrite integration tests. A live unauthenticated `GET /health` probe returned HTTP 401 as expected. No live test accounts or profile rows have been created in the evaluation project.
