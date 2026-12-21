

## 21 December 2026 — Native endpoint URL regression CI wiring

The isolated database workflow now has an explicit step for `ci/test_validate_native_stack_database_url.py`; its six URL parser cases are no longer merely included in the path filter. The combined-runner static guard also checks that the regression command remains wired into the local runner.

The GitHub Actions PostgreSQL service uses port 5432, which remains supported by the dedicated friend/group and legacy-feed URL guards. The native-stack URL validator is a separate contract for Supabase CLI native ports (54322 or 20000–32767).

**Status:** source and workflow wiring committed. Awaiting exact local test execution and an actual hosted/Codespaces run; no PostgreSQL integration result is claimed.
# NEXO — Isolated Database Validation and Migration Readiness

**Status:** In progress  
**Authorized scope:** Isolated, non-production validation only  
**Production boundary:** No production database operations, live-data changes, or production-affecting actions.

## Current baseline

- \`main\` checkpoint at milestone start: \`d17cd6a445dd290c9e8e7cd6a2fd65256c811559\`.
- The live migration ledger has 112 mapped migration identities. The repository contains 115 migration sources: 112 mapped and three held tracked-only candidates.
- The held sources are \`20261201120000_posts_foundation.sql\`, \`20261207090000_nexo_friend_request_group_invitation_push.sql\`, and \`20261221100000_nexo_legacy_feed_privacy_hardening.sql\`.
- The posts foundation's historical deployment provenance remains unresolved. Do not replay it as an ordinary timestamped migration or invent a ledger entry.
- The friend/group push candidate has an owner-reported 13 December isolated PostgreSQL run with 12 assertion groups passing. A later repeated-accepted-status regression was added and needs a fresh runtime rerun.
- The legacy-feed privacy candidate has 11/11 source-contract checks reported passing in a temporary fixture. PostgreSQL runtime and two-account acceptance remain pending.

## Latest source hardening — 21 December 2026

Both friend/group and legacy-feed disposable PostgreSQL runners convert malformed URL parsing failures into explicit fail-closed stops before connection attempts. Regression cases cover malformed bracketed IPv6 authorities and non-numeric ports. These source guards remain unexecuted until a hosted or Codespaces runner is available.

The friend/group disposable PostgreSQL runner now converts malformed URL parsing errors into an explicit fail-closed stop before connection attempts. Regression cases cover malformed bracketed IPv6 authorities and non-numeric ports. This source guard remains unexecuted until a hosted or Codespaces test runner is available.

### Combined native endpoint URL guard — source prepared (21 December 2026)

The combined native runner now delegates CLI-generated PostgreSQL URL validation to `ci/validate_native_stack_database_url.py`. It rejects malformed authorities/ports and requires the exact loopback host, approved native port, postgres user, admin database path, and no query or fragment before creating either test database. Direct unit regressions and a runner-order guard were added and wired into the local harness.

**Status:** committed source only; the new tests have not executed in this session. PostgreSQL acceptance and teardown/recovery still require a real Codespaces or hosted runner.

## Execution sequence

1. Build isolated test coverage for held candidates. Keep narrow synthetic fixtures separate from a full historical migration replay. The legacy-feed fixture derives shared audience/block and profile-lock helper definitions from tracked migration sources, applies the candidate migration to a loopback-only database, and tests privacy and compatibility behavior.
2. Run both focused PostgreSQL suites on a fresh disposable native stack or dedicated PostgreSQL service. Confirm results on the same source checkpoint.
3. Resolve posts-foundation provenance using repository history and available deployment artifacts. Do not infer execution from filename timestamps. If no authoritative record exists, design a documented local bootstrap baseline without changing production.
4. Validate full migration replay only after the baseline is understood. Replay in order in a fresh isolated environment, verify schema objects, grants, constraints, and data-integrity invariants, and test recovery by recreating the disposable environment.
5. Publish evidence and readiness assessment. Record exact commit, PostgreSQL version, migration set, commands, test totals, output/exit codes, recovery result, and unresolved limitations. Update execution log and roadmap.

## Validation boundary

- Every database URL must pass a fail-closed loopback/database-name guard.
- No production Supabase URL, production secret, live account, or live data is accepted by test runners.
- Test fixtures use synthetic identities and are disposable.
- Local HTTP/Vault helpers remain offline or intercepted; no FCM dispatch is part of PostgreSQL acceptance.
- Failed runs are recovered by destroying/recreating the isolated stack, not by touching production.
- A narrow fixture pass is not a full 112-migration replay and must not be described as one.

## Exit evidence

- Repeatable environment setup and teardown instructions.
- Passing loopback target safety tests.
- Verified PostgreSQL execution of both focused candidate migrations.
- Schema, grant, privacy, notification-queue, and data-integrity assertions.
- Verified recovery/recreation after a failed test run.
- A documented finding on posts-foundation provenance and a separate decision on full-history replay feasibility.
- Updated \`README.md\`, \`EXECUTION_LOG.md\`, migration reconciliation, provenance, and two-account acceptance records.

## Explicit exclusions

No APK rebuild or publishing; no production database changes; no production migration, repair, reset, or DDL; no modification of live user data; no feature development; no deployment or production configuration changes.


## Native runner lifecycle safeguards

The combined Codespaces runner is designed to create a fresh local native PostgreSQL stack under `/tmp`, validate the CLI-returned connection URL as loopback-only before creating two named disposable databases, and destroy the stack through an EXIT trap on success or failure. `ci/test_isolated_database_native_runner.py` statically checks these lifecycle and command-boundary safeguards. The static guard does not prove that stack startup, database execution, or teardown has succeeded; those outcomes require a real run and captured exit status.


## Current execution blocker (21 December 2026)

Five GitHub Actions executions/retries relevant to this gate (`50730159459`, `50730296884`, `50730331833` attempt 1, `50730331833` attempt 2, and `50731046112`) failed before runner allocation with `steps=null`. The friend/group workflow also failed before runner allocation (`50729992606` and `50731046086`). No validation command executed. The current assistant runtime also lacks PostgreSQL/Supabase CLI and container tooling and is not attached to the owner's Codespace. Runtime acceptance is therefore pending, not failed or passed. The next execution command in the owner's non-root Codespace is `bash ci/run_isolated_database_validation_native_postgres.sh`; capture output and exit status without sharing generated connection URLs or credentials.


### Additional privacy regression coverage (source prepared; runtime pending)

The legacy-feed fixture now explicitly exercises both directions of a block, positive visibility of a public post after profile unlock, redaction of a friends-only profile photo from a non-friend, and owner visibility of an only-me post. Matching source guards keep these assertions from being silently removed. These cases still require execution on isolated PostgreSQL before they count as runtime evidence.

The expanded privacy assertions are committed at `027e46bb371e298842103f981722ae51c12b0dfa`. The push correctly triggered both database workflows, confirming the path filters; their jobs still failed before any step ran. No test result should be inferred from these failures.


## Runtime catalog contract guard — source prepared (21 December 2026)

The legacy-feed PostgreSQL acceptance assertions now inspect the installed `public.nexo_posts_get_feed(integer, integer)` entry in `pg_catalog.pg_proc`. They require the RPC to remain STABLE and SECURITY DEFINER, retain an empty `search_path`, preserve both default arguments, and expose the exact legacy eleven output names and PostgreSQL types. This complements the existing runtime ACL checks and source-level signature test. A matching Python source guard ensures the catalog assertions remain present.

**Status:** committed source only. The SQL block and Python guard have not executed because hosted jobs still fail before runner allocation and no local PostgreSQL runtime is attached to this session. Do not count this as a passing test.


## Catalog guard CI attempt (21 December 2026)

The catalog SQL commit triggered both database workflows (runs `50731364922` and `50731364970`); the source-guard commit triggered isolated validation (`50731381217`). All three jobs failed before runner allocation with `steps=null`. The workflow path filters were verified to include `ci/postgres/**` and the legacy-feed guard files. No step or test ran, and the catalog SQL remains runtime-unverified.


## 21 December 2026 — Legacy-feed guard import defect fixed

- Source review found that `ci/test_legacy_feed_privacy_postgres_runner.py` referenced `ASSERTIONS` in multiple test methods without importing it from `test_legacy_feed_privacy_postgres.py`. Those methods would raise `NameError` when executed.
- Imported the shared assertion-file path and added an explicit fixture-existence test. The corrected Python source passed a syntax compilation check in the available assistant runtime.
- **Verification boundary:** syntax compilation is not execution of the full guard suite. The actual test methods remain unexecuted because GitHub Actions jobs have failed before runner allocation and no PostgreSQL/Codespaces runtime is attached here.



## 21 December 2026 — Post-fix workflow result

The guard-import fix at `9355c83445bfab2bd15e4a89e8e7dcec60a53778` triggered isolated database workflow run `50733888499`. Its job again failed before runner allocation with `steps=null`; no checkout or test step ran. The fix is source-reviewed and syntax-compiled, but the test suite remains unexecuted.



## 21 December 2026 — Legacy-feed profile-photo regression expansion

The synthetic legacy-feed PostgreSQL assertions now verify both redaction and allowed visibility: friends-only profile photos are hidden from non-friends; friends can see a friends-only photo; non-friends can see a public-profile photo; and owners can see their own photo. The Python runner guard requires these assertions to remain present.

**Status:** source prepared and committed; PostgreSQL execution remains pending. This does not close the isolated acceptance gate.


## 21 December 2026 — Current execution environment status

The latest source checkpoint is `1bf062dfc8a435163448e5e08a7ad7613825a07e`. Source content review confirms the new profile-photo assertions and their static guard are present, but no test execution is claimed. A shallow clone attempt from the available execution container failed because GitHub DNS could not resolve. Codespaces is unavailable under the monthly free-usage limit, while hosted Actions jobs have failed before allocating a runner. The next meaningful gate remains actual execution of the database-free Python guards followed by both disposable PostgreSQL suites; do not close the milestone based on source inspection.


## 21 December 2026 — Migration-history source audit checkpoint

The latest read-only GitHub review reconfirmed the original `posts_foundation` introduction commit (`a5b0127273f1788e76589a774f78f5454b913650`) and its SQL contents. No associated deployment workflow or authoritative deployment artifact is recorded in the repository history reviewed. The 12:00 filename prefix remains only a plausible slot between the 10:26 comment-reader migration and the 16:06 posts-media ALTER; it is not evidence of execution. The source creates base tables with `IF NOT EXISTS` and replaces early RPC bodies, including the legacy offset feed, so blind late replay against an extended schema is unsafe.

Current inventory remains **115 tracked sources / 112 mapped / 3 held candidates**. No provenance resolution or replay occurred in this checkpoint. Continue to keep the foundation out of replay until its origin is established or a separate, documented non-production bootstrap is designed and verified.


## 21 December 2026 — Fresh replay bootstrap design

### Dependency result

The current 112-entry applied history is not independently replayable from an empty database using only its recorded SQL sequence. The first recorded posts-dependent migration is `20261201102602_nexo_posts_comments_read.sql`; it defines a comment-read function that references `public.posts` and `public.post_comments`. The base tables are supplied only by the tracked-only `20261201120000_posts_foundation.sql`, whose filename timestamp is later than that first dependent migration. The next recorded posts migration, `20261201160600_nexo_posts_media_attachments.sql`, alters `public.posts` and adds attachment infrastructure.

A second dependency is function-level: `20261205100949_nexo_post_background_styles.sql` calls `public.nexo_posts_create(text,text)`, which is defined only in the held foundation source. Other early migrations wrap or replace foundation comment/reaction RPCs. Therefore a tables-only stub is not sufficient for a faithful replay; required foundation RPC dependencies must be present before the migrations that call them.

### Safe disposable strategy (design only; not yet implemented)

1. Start a fresh native Supabase PostgreSQL stack and create two isolated test databases. Keep the existing loopback-only URL validator and teardown trap. Do not use any remote URL or production credential.
2. Verify the native stack's prerequisite platform objects before replay: required roles/extensions, `auth.users`, `auth.uid()`, and the minimum Auth-compatible environment. The current combined runner excludes the Auth service, so the bootstrap must explicitly validate which Auth schema objects are supplied by the database image. If missing, create only a clearly synthetic local Auth prerequisite in each disposable database; never connect this bootstrap to production.
3. Provision the posts foundation as a **local bootstrap prerequisite**, not as an applied migration: create the base posts/reactions/comments schema and the specific foundation RPCs required by later migrations. Keep this bootstrap SQL in a clearly named `ci/postgres` file, record its source relationship to the held foundation migration, and make its intent explicit in comments. It must not insert a row into `supabase_migrations.schema_migrations` or modify the tracked migration timestamp/order.
4. Apply the 112 ledger-mapped migration files in the reconciled live version order. Fail immediately on the first SQL error. Do not silently skip, reorder, repair, or mark any migration as applied without execution.
5. Apply the two forward candidates only in separate, explicit acceptance phases after the 112-history replay: legacy-feed privacy hardening, then friend/group push. Keep their tests isolated so a failure identifies the candidate responsible. Do not treat either candidate as part of the 112 historical migrations.
6. Run schema/catalog/ACL/constraint checks, source-specific security assertions and synthetic two-account scenarios. Verify that the final legacy feed is hardened and that no legacy push-only trigger remains. Confirm the exact migration ledger contains the 112 replayed identities and no fabricated posts-foundation row.
7. Destroy the stack on both success and failure, then create a second fresh stack and repeat the full sequence. Capture exit codes, migration counts, assertion counts and teardown confirmation. A one-time success is not sufficient for reproducibility.

### Safety and status

- This is a proposed non-production bootstrap design, not an executed replay and not proof that all 112 migrations are currently replayable.
- The original `posts_foundation` source remains held and must not be run as an ordinary timestamped migration or represented as a production-applied ledger entry. Any local bootstrap derivative must be reviewed against it and must be limited to disposable databases.
- The existing friend/group and legacy-feed fixtures are narrow synthetic harnesses; they do not substitute for the full-history replay described above.
- No production DB operation, migration repair, remote push, APK build or release is authorized by this design.

### Implementation gate

Before creating the bootstrap SQL or runner, complete a dependency inventory of all foundation objects consumed by the 112 migrations, verify the Auth prerequisite contract on the native stack, and add static guards proving that the bootstrap is local-only, is executed before the first dependent migration, and never writes to the migration ledger. Then obtain a working disposable PostgreSQL runner and validate each stage in order.

## Posts foundation dependency inventory (21 December 2026)

The source-level inventory is recorded in [POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md](POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md). It enumerates the base posts tables and five RPCs, the first mapped consumer's social-graph/profile/Auth dependencies, later schema overlays, and the local-only bootstrap safety boundary. Auth and Storage runtime prerequisites remain unverified until inspected on an actual disposable native stack. This document does not establish migration replayability.

## 21 December 2026 — Pre-history baseline scope refinement

The posts-specific inventory found that the foundation and first comments-reader consumer also require `profiles`, `friendships`, and `user_follows`. A code-search pass did not surface an authoritative mapped migration defining those base tables; this is not yet a complete proof of absence. Treat their origin as an additional baseline question. The local pre-history prerequisite may need to represent a minimal synthetic social/profile baseline as well as posts tables/RPCs, but must not claim to reproduce production history. Before implementation, scan the full 112-file mapped set and earlier schema history for the actual DDL and exact required columns. The native-stack Auth/roles/Storage/extensions contract remains unverified. See `POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.

## 21 December 2026 — Full-replay baseline provenance blocker

Repository-structure review confirms `supabase/` currently contains only `functions/`, `migrations/`, and `tests/`; no tracked `seed.sql`, `config.toml`, or schema-baseline directory was found. `docs/BACKEND_MIGRATION_PLAN.md` independently records that the original base DDL is absent from the tracked repository. The minimal profiles/friendships/follows definitions in `ci/postgres/legacy_feed_privacy_fixture.sql` are test-only synthetic objects and cannot stand in for the complete platform baseline or a full 112-migration replay.

**Gate:** do not implement or claim a full-replay bootstrap until an authoritative schema-only baseline is recovered or a clearly scoped synthetic baseline is explicitly accepted as limited validation (not production-history replay). Keep the existing focused suites isolated. No production catalog/data access or changes are part of this task. See `POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md`.


## 21 December 2026 — Baseline artifact cross-check

The existing friend/group and legacy-feed SQL fixtures are intentionally narrow and are not production schema snapshots. The Appwrite profile JSON is also non-authoritative: its own source note says it was derived from Android models, the minimal push fixture, and repository audit notes; it models only the initial three-table profile slice. The database-access review is a catalog/security summary, not complete base DDL. None can be used as a faithful pre-history baseline. Do not derive full replay bootstrap SQL from these artifacts. An approved schema-only export or a clearly scoped synthetic baseline is still required; production export/access was not initiated.


## 21 December 2026 — Repository backup/snapshot availability check

A read-only GitHub repository inventory was performed against `main`:

- Recursive Git tree contained 481 entries and was not truncated.
- No tracked backup, database dump, schema snapshot, seed, or baseline SQL artifact was found. The only schema-named JSON files are the Appwrite target-provider profile/storage design snapshots; neither is a PostgreSQL source export.
- GitHub Actions artifact listing returned zero artifacts.
- GitHub Releases listing returned an empty collection.
- Repository-wide source search found no `pg_dump` implementation or checked-in database backup workflow.

This establishes only that no recoverable baseline is currently discoverable in the repository's tracked tree, current Actions artifacts, or Releases. It does **not** prove that no backup exists in an external backup provider, local secure archive, or Supabase-managed backup facility. No external storage was enumerated, no database export was requested, and no production database was accessed.

**Next gate:** obtain an already-existing schema-only artifact from an approved non-production/backup source through its owner, or explicitly scope synthetic validation. Do not create a fresh production export as an autonomous step.
