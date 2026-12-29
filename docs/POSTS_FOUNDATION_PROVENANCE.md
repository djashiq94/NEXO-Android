# Posts foundation provenance and replay gate

**Reviewed:** 26 December 2026  
**Branch:** `main`  
**Milestone:** Isolated Database Validation and Migration Readiness (**OPEN**)  
**Decision:** The 26 December 2026 statement below that the foundation was absent from the destination ledger is superseded by the 29 December read-only reconciliation. The live ledger contains `20261201120000 / posts_foundation`; see [News Feed migration provenance reconciliation](NEWS_FEED_MIGRATION_PROVENANCE_RECONCILIATION_20261229.md). This confirms the version/name ledger mapping, not byte-for-byte source equivalence or a clean-room replay.

## Repository provenance established

The posts foundation was introduced by commit
[`a5b0127273f1788e76589a774f78f5454b913650`](https://github.com/djashiq94/NEXO-Android/commit/a5b0127273f1788e76589a774f78f5454b913650)
(`Add secure posts, reactions and comments schema`, 1 December 2026
10:16:43 UTC). The commit adds exactly one file:
`supabase/migrations/20261201120000_posts_foundation.sql`.
The commit metadata identifies the repository owner as author and committer.
The available GitHub search for repository PRs matching `posts` returned no
results, and code searches for the migration timestamp/name and migration
ledger terms returned no results. These negative search results are limited
to the connected GitHub search surface; they do not prove that no external
deployment event or private record exists.

No authoritative deployment record, migration-ledger row, schema dump,
baseline SQL, seed, or Supabase configuration artifact has been produced in
the repository evidence reviewed for this gate. The existing migration
mapping distinguishes tracked SQL files from migration-ledger identities;
a tracked file alone is not proof of application.

**Provenance status: unresolved / not authorized for ordered replay.** Do not
infer deployment from its filename, Git commit date, subsequent feature
migrations, or the existence of a live object with a matching name. Do not
insert a fabricated migration-ledger row, renumber the migration, or apply it
to production.

## Source dependency findings

| Consumer | Dependency | Ordering consequence |
|---|---|---|
| `20261201102602_nexo_posts_comments_read.sql` | Creates/uses the comments-read path referencing `public.posts` and `public.post_comments`. Its timestamp sorts before the foundation. | The filename chronology is not replayable as-is without an independently proven pre-existing schema or a reconciled corrected migration history. |
| `20261205100949_nexo_post_background_styles.sql` | Creates `post_background_styles` referencing `public.posts`, and calls `public.nexo_posts_create(text,text)`. | Requires both the foundation table and function before this migration executes. |
| `20261221100000_nexo_legacy_feed_privacy_hardening.sql` | Replaces/guards the legacy feed RPC introduced by the foundation candidate. | Its isolated focused fixture validates a source-derived function contract, not proof that the foundation was deployed or that the complete preceding history is reproducible. |
| Later post, media, reaction, comment and shared-visibility migrations | Depend on combinations of the posts tables, RPCs, policies and helpers introduced/replaced over time. | Must be inventoried against final definitions and exact prerequisites before a full replay. |

The foundation itself also references platform/base objects not created by
it, including `auth.users`, `auth.uid()`, `public.profiles`,
`public.friendships`, and `public.user_follows`. Those prerequisites need
authoritative baseline provenance; synthetic test shims can validate a
focused function but cannot establish the deployed base schema.

## Replay decision and required evidence

1. Obtain an authoritative, sanitized schema-only baseline or documented
   migration-ledger snapshot from the environment owner, with production
   access/export handled only under explicit authorization. No live user
   rows are needed.
2. Reconcile that baseline with every ledger identity and tracked migration.
   Record the exact source commit/hash for each deployed migration.
3. Determine whether the posts foundation was actually deployed outside the
   ledger, and if so obtain a verifiable deployment artifact/event. If it
   was not deployed, design a corrected forward migration sequence rather
   than silently moving historical timestamps or fabricating ledger rows.
4. Build a disposable baseline from the authoritative artifact, then replay
   the complete ordered migration set from a clean database. Capture
   per-migration success/failure and catalog/ACL/policy/function checks.
5. Run posts-specific two-identity authorization assertions, including
   profile locks, reciprocal blocks, audience rules, shared-source
   visibility, comment reads, background-style RPCs and legacy-feed
   compatibility.
6. Verify rollback/recovery and zero residual synthetic data. Separately
   validate Auth, PostgREST, Storage, Realtime, cron/Vault/pg_net dependencies
   in a Supabase-compatible disposable environment.

## Evidence classification

- **Verified:** GitHub commit/file provenance and source-level dependency
  edges described above.
- **Previously runtime-verified:** focused legacy-feed privacy assertions
  executed against the isolated PostgreSQL 17.12 engine in a transaction
  with explicit rollback (see
  [disposable PostgreSQL execution evidence](DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md)).
- **Not verified:** foundation deployment provenance, authoritative
  pre-migration base schema, complete ordered migration replay, full
  Supabase platform integration, or production deployed function bodies.
- **Unchanged blockers:** isolated Data API quota restriction and GitHub
  Actions runner allocation failures. No quota/billing setting was changed.

## Safety and milestone status

No production database, live data, migration ledger, billing/quota setting,
APK or release was changed. No new branch was created. This document is an
evidence record, not permission to apply the foundation or any corrective
migration. **Isolated Database Validation and Migration Readiness remains
OPEN.**

## Next target

Reconcile the authoritative base-schema provenance for `profiles`,
`friendships`, and `user_follows` and the Auth platform objects required
by the first migration set. If no safe authoritative artifact is available,
record the precise owner-provided evidence needed and continue the independent
migration dependency matrix without fabricating a baseline.


## Base social schema and platform prerequisite provenance (26 December 2026)

The follow-on [Pre-history base schema and Supabase platform provenance matrix](BASE_SCHEMA_PROVENANCE_MATRIX.md) records the minimum source-confirmed fields referenced by the first migrations and distinguishes those references from authoritative DDL. It also expands the runtime prerequisites to Auth, Storage, PostgREST, Realtime and scheduled worker services. No base DDL artifact was recovered; do not implement a full-history bootstrap or claim production equivalence from synthetic fixtures.


## Superseding destination-ledger check (29 December 2026)

The current destination ledger contains `20261201120000 / posts_foundation`. The internal ledger row contains 28 stored statements with 8,618 total statement characters. The current `docs/MIGRATION_PROVENANCE_MATRIX_20261229.csv` marks this version/name as `LIVE_MAPPED`. The previous “absent from ledger” conclusion was correct for the 26 December checkpoint but is no longer current.

The Dec 3–5 feed migrations remain individually absent from the destination ledger and are marked `PRE_TRANSFER_UNMAPPED` in the current matrix. Their active News Feed objects have been mapped at the consolidated transfer-object level in the 29 December reconciliation report. That mapping does not authorize replaying those historical migrations or prove their individual deployment events.
