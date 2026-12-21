# NEXO migration filename alignment plan

**Prepared:** 10 December 2026  
**Status:** The 76 mapped filename changes were applied atomically on `main`; all 112 mapped source blobs were preserved. The original two tracked-only migrations remain held out; a third forward-only legacy-feed privacy candidate is now held separately. Full migration replay and production deployment remain blocked.  
**Scope:** Repository path alignment and read-only source verification only. No production Supabase state was changed.

## Verified input

- Live Supabase ledger: 112 rows.
- Tracked migration directory: 115 SQL files.
- Every live row maps to one tracked source. There are 36 exact filename/version/name matches and 76 filename identity mismatches.
- The separate SQL integrity audit confirms 69 byte-exact source matches and 43 byte-different but token-equivalent sources. The proposed rename operation must preserve each file's Git blob bytes.
- The 112 live versions are unique. The exact proposed target paths in `MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` are unique and conflict with no unrelated existing migration filename.

## Proposed mapped-file alignment

Target convention: `<live_version>_<live_name>.sql`.

| Action | Count |
|---|---:|
| Already exact; no rename | 36 |
| Rename 14-digit prefix only | 59 |
| Rename prefix and filename suffix | 17 |
| Total mapped to live ledger | 112 |
| Unmapped tracked files held unchanged | 3 |

The 76 renames eliminate the four duplicate-prefix groups because each target uses its unique live ledger version. Sorting the 112 aligned files by their 14-digit prefix will then reproduce the live ledger order exactly. The row-by-row current and target paths are in `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv`.

Supabase's [migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list) says only migration timestamps are compared to identify local/remote differences. The proposed convention aligns both version and name for audit clarity, but the timestamp prefix is the identity used by that command.

## Tracked-only sources — do not include in the applied-history rename batch

### `20261201120000_posts_foundation.sql`

- Git history shows it was added in commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC.
- No one of the 112 live migration statements contains the base CREATE TABLE DDL for `public.posts`, `public.post_reactions`, or `public.post_comments`, or the foundation `nexo_posts_create` / `nexo_posts_get_feed` creation statements.
- The live tables nevertheless exist, contain data, have RLS enabled, no table policies and no direct anon/authenticated table privileges. Their schema includes later additions such as `posts.shared_post_id` and `post_comments.parent_comment_id`.
- Crucially, the first recorded migration `20261201102602_nexo_posts_comments_read.sql` creates a comment-read function that joins `public.post_comments` to `public.posts`. The tracked foundation file's prefix is 12:00, later than that dependent migration. The existing evidence does not establish when or how the tables and foundation RPCs first entered production.
- **Decision:** retain the source and its current path; do not assign it a guessed live version, insert a ledger row, replay it, or fold it into an invented baseline. A clean replay of the 112 recorded migrations is not yet proven reproducible. Recover the pre-ledger baseline/deployment artifact before declaring migration history replayable.

### `20261207090000_nexo_friend_request_group_invitation_push.sql`

- Git history shows this source was added on 7 December and subsequently amended to add accepted-friend route normalization and remove two legacy push-only triggers.
- It is absent from the live ledger. Current production still has the old push-only insert triggers enabled on both `friend_requests` and `group_invitations`; the current friend-request and group-invitation inbox trigger functions do not enqueue device pushes. The acceptance notification function still uses legacy route metadata.
- The integer-priority overload of `nexo_notifications_record`, the active-device push enqueue function and the event-id queue deduplication index exist. The legacy push-only trigger functions remain non-callable directly by anon/authenticated roles.
- **Decision:** keep it as an unapplied candidate. Do not rename it into the applied history or run it in production. Validate it on an isolated non-production environment with two accounts, notification preferences, blocked-user cases, queue deduplication, acceptance routing and group navigation. When approved, generate a fresh migration timestamp after the current ledger maximum and carry forward the reviewed SQL; do not rely on the stale 7 December prefix.

## Remaining gates before any full baseline replay or migration deployment

1. Recover authoritative deployment evidence proving whether `posts_foundation` was executed in the candidate 12:00 slot (between the 10:26 comment-reader function migration and the 16:06 media-attachment ALTER migration), or whether the base schema predated this ledger snapshot. If provenance cannot be recovered, design and validate a separate non-production bootstrap/baseline without changing production. Do not fabricate a production ledger row or baseline from the current schema.
2. Prepare a complete, isolated, disposable PostgreSQL baseline and verify all applicable migrations in order. The narrow friend/group push fixture documented below is not a replay of the 112 recorded migrations and does not resolve `posts_foundation`.
3. Keep all tracked-only sources out of the applied ledger. The `posts_foundation` source must not be replayed until its baseline provenance is explained. The friend/group push candidate has passed a narrow isolated PostgreSQL trigger test, but real non-production account/device acceptance is still required; if approved later, give the reviewed SQL a fresh timestamp after the live ledger maximum.
4. The 76 path-only renames are already applied and the mapped filename/version/name guards plus read-only CLI source comparison have passed; do not repeat or reverse that alignment as part of a database change.
5. The 13 Dec read-only CLI fetch retrieved 112/112 migration SQL files; its normalized SQL-token comparison matched 112/112 mapped tracked files with zero token mismatches and zero `pg-delta: transaction=false` mismatches. This is source evidence, not a PostgreSQL parse or replay result.
6. Do not use `migration repair`, `db push`, `db reset --linked`, production DDL or production replay as part of alignment. A read-only list result is not a replay test.

## Current disposition

- **Filename plan:** complete; all 76 mapped paths were aligned to the live `<version>_<name>.sql` identities in one atomic `main` commit. The 112 mapped SQL blob IDs were unchanged.
- **Read-only source comparison:** Supabase CLI 3.6.0 fetched all 112 live SQL records. CLI-reconstructed bytes differed in formatting/terminal delimiters, but the independent normalized SQL-token comparison matched **112/112**, with zero token or transaction-directive mismatches. This is lexical comparison, not PostgreSQL parsing or replay proof.
- **Three source-only migrations:** `posts_foundation`, friend/group push, and legacy-feed privacy hardening remain absent from the production migration ledger. None was marked applied or deployed.
- **Production migration ledger/schema:** unchanged by repository path alignment, source fetch and local tests.
- **Replayability:** still blocked by unresolved posts baseline provenance and the absence of a verified full ordered local replay.
- **Friend/group push:** narrow local PostgreSQL trigger integration passed on 13 Dec; dedicated non-production Supabase accounts/devices and actual FCM delivery remain pending.


## 10 December 2026 — Posts dependency-window refinement

A focused scan of all recorded statements that reference `public.posts`, `public.post_reactions` or `public.post_comments` found:
- `20261201102602 / nexo_posts_comments_read` first creates the comment-reader function and refers to the base posts/comments tables in its PL/pgSQL query.
- `20261201160600 / nexo_posts_media_attachments` is the first live migration whose statement actually alters one of the base post tables.
- The tracked `20261201120000_posts_foundation.sql` timestamp lies between those two live versions. This is a plausible place in the sequence for the missing foundation source, but does not prove it was deployed then or registered in a non-ledger way.

The required evidence is therefore the original application/deployment event for the 12:00 source (or confirmation that the base schema predates the current ledger snapshot). The migration remains tracked-only and is not renamed, replayed or marked applied.


## 10 December 2026 — Historical review and atomic filename alignment

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.

## 10 December 2026 — Post-alignment remote identity verification

- Owner-run Codespaces validation passed: 13 reconciliation-guard tests; historical static inventory reported 114 tracked SQL files, 114 CSV rows, 112 mapped/exact, zero mismatches and two tracked-only rows. The current inventory now also includes the separately held legacy-feed privacy candidate.
- A fresh read-only migration listing from the connected NEXO project returned 112 applied migration identities. The complete remote (version, name) set matches the 112 mapped rows in docs/MIGRATION_RECONCILIATION.csv: 112 exact pairs, zero missing, zero extra, no duplicate remote versions. Every mapped path is <live_version>_<live_name>.sql.
- The two tracked-only sources remain absent from remote history: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql. This confirms current ledger identity only; it does not prove the historical execution event for the posts foundation or authorize deployment of either file.
- No database writes or production changes were performed. Continue source provenance and isolated-test planning; keep push, migration repair, linked reset and replay blocked until an isolated non-production target is available.
## 10 December 2026 — Detailed source and live-trigger review

- The live database has three inbox-event trigger bindings that predate the pending push file: friend-request insert, friend-request accepted-status update, and group-invitation insert. The earlier tracked notification-center migration creates those trigger bindings. The pending file does not create new triggers; it replaces the bound SECURITY DEFINER functions.
- The live database still has the legacy push-only insert triggers for friend requests and group invitations. The current inbox handlers for those two event types do not call the enqueue helper; the acceptance handler does. The pending source adds enqueue calls after successful central-writer insertion and drops the two legacy push-only triggers, consolidating the path and avoiding duplicate pushes.
- Read-only catalog inspection confirms the integer and smallint priority overloads of `nexo_notifications_record`, plus `nexo_push_enqueue_to_active_devices`, are present. The helper functions are SECURITY DEFINER, use an empty search_path and deny direct anon/authenticated EXECUTE. No missing trigger binding or missing dependency was found for this source.
- The posts foundation source uses `CREATE TABLE IF NOT EXISTS` and older `CREATE OR REPLACE` RPCs. Since production tables have since been extended and the base feed definition lacks later profile-lock/block enforcement, a late replay could revert behavior without reconciling existing tables. Historical execution remains unresolved; do not replay or mark it applied.
- These findings remain read-only/static. The friend/group push change still needs an isolated two-account run for preference gates, inactive/self/blocked actors, acceptance and invitation routes, deduplication and exactly-once queueing before it can be deployed.

## 13 December 2026 — Isolated friend/group push PostgreSQL runtime result

The owner ran `bash ci/run_friend_group_push_native_postgres.sh` successfully in Codespaces. The runner safety/source-extraction suite passed 14/14, the friend/group push source-contract suite passed 20/20, and the pending candidate migration applied to a fresh disposable local PostgreSQL database. All 12 runtime assertion groups passed, covering notification and push-queue behavior for friend requests, accepted requests and group invitations; preference and pending-state suppression; bidirectional block, inactive-account and self-event suppression; active-device fan-out and per-device deduplication; existing inbox-trigger binding preservation and legacy push-trigger removal; internal function privileges/search paths; and the empty Vault/no-outbound-HTTP boundary. The local native stack was destroyed after the run.

This fixture uses synthetic profile rows, an empty local Vault and an intercepted local HTTP helper. It is not a Supabase Auth test, full historical migration replay, FCM dispatch, Android notification receipt or production deployment. A subsequent source update adds a repeated-already-accepted status-update regression; rerun the native PostgreSQL harness on that newer commit before recording that additional case as passed.

### `20261221100000_nexo_legacy_feed_privacy_hardening.sql`

- This new forward-only candidate replaces the deprecated authenticated `nexo_posts_get_feed(integer,integer)` implementation while preserving its 11-column return contract, parameter defaults, clamped pagination behavior, SECURITY DEFINER mode, empty search path and authenticated-only EXECUTE grant.
- The replacement delegates post visibility to `nexo_posts_can_view_post(p.id)`, which incorporates the shared audience, mutual-block, profile-lock, active-author and recursive-share boundary. It also restores name, username and profile-photo discovery filtering from `profile_privacy`.
- Eleven Python source-contract tests passed locally in a temporary fixture, including guards for the shared audience/block/share helper, profile-lock hardening, and the existing two-account profile-lock/block assertions. This is not PostgreSQL parsing, migration replay or two-account runtime acceptance.
- **Decision:** keep this source-only candidate unapplied. The original posts foundation provenance remains unresolved, no disposable full migration replay target is currently available, and the existing social integration test must be run against a dedicated non-production project after a safe baseline exists. Never apply this migration to production as a shortcut.


## 21 December 2026 — Fresh replay dependency implications

The posts-foundation gap is a concrete clean-replay dependency, not only an unexplained history discrepancy. The first recorded posts-dependent migration, `20261201102602_nexo_posts_comments_read.sql`, references `public.posts` and `public.post_comments` before the held foundation source's 12:00 filename prefix. The later `20261205100949_nexo_post_background_styles.sql` also calls `public.nexo_posts_create(text,text)`, a foundation RPC not defined by the 112 mapped migration sources. Thus replaying only the 112 files from an empty database is not expected to work without a pre-history prerequisite.

A safe local test may use a separately named, disposable bootstrap prerequisite derived from the foundation's required base schema and RPC dependencies, followed by the 112 mapped migrations in exact live order. Such a bootstrap must not be inserted into the migration ledger, treated as proof of historical production deployment, or connected to production. The old foundation feed RPC must be replaced by the held legacy-feed privacy forward-fix before any feed acceptance tests are considered complete. The friend/group candidate remains a separate post-history acceptance phase.

This is a design conclusion from source dependencies, not an executed replay. Full dependency enumeration, native-stack Auth prerequisite verification, and bootstrap implementation remain open.


## 21 December 2026 — Posts foundation dependency inventory

The separate [posts-foundation bootstrap dependency inventory](POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md) records the three base table definitions, five foundation RPCs, their columns and social-graph dependencies, indexes, constraints, RLS and ACL behavior, and later mapped migration overlays. It confirms that the first mapped consumer is not self-contained: the comment-reader function also depends on profiles, friendships, user_follows, `auth.uid()`, and the Supabase roles. The SQL-language foundation feed RPC requires its referenced profile/social-graph relations to exist when it is created. The media migration later adds Storage schema/function prerequisites.

The combined native runner excludes the Auth service. Whether the native database image still initializes `auth.users`, `auth.uid()`, the expected roles, Storage objects and extensions remains **unverified** until an actual disposable stack can be inspected. Source fixtures that create an Auth shim are not evidence of the native image contract. No bootstrap SQL has been created and no replay was run. Keep `posts_foundation` held and never create a synthetic migration-ledger row.

A follow-up repository search also surfaced no authoritative mapped base-table CREATE statement for `profiles`, `friendships`, or `user_follows`; this is not proof of absence until all 112 mapped sources and earlier schema history are scanned. Treat these as unresolved pre-history prerequisites and expand the disposable baseline design accordingly. Do not create bootstrap SQL until their source/order is established.

## 21 December 2026 — Missing pre-history schema baseline

The tracked Supabase tree contains functions, migrations and tests only; there is no checked-in `seed.sql`, `config.toml`, or schema-baseline directory. `docs/BACKEND_MIGRATION_PLAN.md` explicitly records that the original base DDL is missing. The focused legacy-feed SQL fixture supplies simplified synthetic profiles, friendships, follows, privacy and posts tables solely for its narrow assertions; it is not authoritative provenance and cannot bootstrap the 112-migration history. The first mapped posts-comment reader already consumes the social/profile relations, while the media migration requires Supabase Storage objects. Full replay bootstrap is blocked until an authoritative schema-only baseline is recovered or a limited synthetic baseline is explicitly defined as such. No production query/export/change was performed.


## 21 December 2026 — Baseline artifact cross-check

The current candidate artifacts were checked and rejected as substitutes for the missing original base DDL. The two SQL fixtures are narrow synthetic acceptance fixtures; the Appwrite profile slice is explicitly derived from Android models, the minimal push fixture, and audit notes; and the database-access review is a catalog/security summary rather than a complete schema export. In particular, the friend/group fixture's four-column profile and the legacy-feed fixture's simplified relationships cannot establish the original profile/friendship/follow DDL or Auth foreign-key contract. Keep the full replay/bootstrap gate closed until an authoritative schema-only artifact is available or a limited synthetic baseline is separately scoped and labeled.


## 21 December 2026 — Repository backup/snapshot availability check

Read-only inventory of the complete current Git tree (481 entries, non-truncated) found no tracked PostgreSQL schema dump, backup archive, seed baseline, or schema-only SQL. The only schema JSON files are Appwrite target-provider snapshots and are not authoritative Supabase DDL. The repository's GitHub Actions artifact collection is empty and its Releases collection is empty. A source search found no `pg_dump` workflow. This proves only that no such artifact is currently discoverable in the repository tree, current Actions artifacts, or Releases; it does not establish whether a copy exists in an external backup provider or managed backup facility. No production DB access/export and no external storage enumeration occurred.
