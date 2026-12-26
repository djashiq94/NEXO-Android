# Pre-history base schema and Supabase platform provenance matrix

**Reviewed:** 26 December 2026  
**Branch:** `main`  
**Milestone:** Isolated Database Validation and Migration Readiness (**OPEN**)  
**Scope:** Repository evidence only. No production catalog query/export or database operation was performed in this review.

## Decision

The repository does not contain an authoritative, complete pre-history DDL artifact for the social base tables or the Supabase Auth/Storage platform schemas. The 117 tracked migration files are not a complete fresh-database bootstrap: the first mapped migration already refers to `public.profiles`, `public.friendships`, and `public.user_follows`, and the native runner configuration excludes the Auth and Storage services.

Do not create a purported production-equivalent baseline from focused fixtures, Android models, the Appwrite target schema, or inferred column lists. A separately labeled synthetic contract may be used only for bounded focused tests, with explicit limits. Full ordered replay remains blocked until an approved authoritative schema-only artifact and a compatible disposable platform environment are available.

## Evidence reviewed

1. The 117-entry `supabase/migrations/` directory on `main` begins with `20261201102602_nexo_posts_comments_read.sql`; no earlier base-schema migration appears in that tracked migration directory.
2. That first migration reads `profiles(id, first_name, last_name, username, profile_photo_url)`, `friendships(user_one_id,user_two_id)`, and `user_follows(follower_id,following_id)`, in addition to `posts` and `post_comments`.
3. `20261201104220_fix_presence_visibility_public.sql` already reads `profile_privacy(user_id, online_status_visibility, last_active_visibility)` and `friendships`.
4. `20261201144350_nexo_block_unblock_foundation.sql` creates `user_blocks`, but assumes `profiles(id,account_status)`, `friendships`, `friend_requests`, and `user_follows` already exist.
5. `20261202084009_nexo_member_friend_list_view.sql` and `20261202085012_nexo_member_follow_list_view.sql` assume `profiles`, `profile_privacy`, `friendships`, `friend_list_custom_audience`, and `user_follows`.
6. `docs/POSTS_FOUNDATION_BOOTSTRAP_DEPENDENCY_INVENTORY.md` records the post-specific dependencies and the native-stack Auth/Storage limitations.
7. `docs/BACKEND_MIGRATION_PLAN.md` Phase 2 explicitly says the original base DDL is absent from the tracked repository.
8. `ci/postgres/legacy_feed_privacy_fixture.sql` creates a deliberately minimal Supabase-shaped test schema. Its profile/social definitions are fixture contracts, not recovered production DDL.
9. `appwrite/schema/profile-tables.json` states its profile slice was derived from Android serialization models, the minimal push fixture and repository audit notes. It is a target-provider design, not a Supabase source schema.
10. `docs/DATABASE_ACCESS_REVIEW.md` is a catalog/security summary and aggregate report, not a schema-only dump with full column, constraint, trigger, policy and index definitions.

## Social base object dependency matrix

| Object | Source-confirmed minimum referenced contract | What remains unknown / not to infer |
|---|---|---|
| `public.profiles` | `id`; `account_status`; `first_name`; `last_name`; `username`; `profile_photo_url`. Other migrations and RPCs reference additional profile attributes. | Complete columns/types/nullability/defaults, PK/FK details, uniqueness, checks/enums, triggers, RLS policies, indexes, grants, generated values and historical evolution. |
| `public.friendships` | `user_one_id`; `user_two_id`. Consumers test both orientations; block code deletes normalized LEAST/GREATEST pairs. | Whether all historical rows are normalized, PK/unique/check constraints, FKs, timestamps, triggers, RLS/policies, indexes and grants. Do not assume the fixture's simple two-column primary key is authoritative. |
| `public.user_follows` | `follower_id`; `following_id`. Consumers use directional follower-to-following semantics. | PK/unique/FK constraints, self-follow rule, timestamps, trigger side effects, RLS/policies, indexes and grants. |
| `public.profile_privacy` | `user_id`; online/last-active visibility; friend-list visibility; later profile-lock and other privacy fields. | Full column set, allowed values, defaults, constraints, FK behavior, RLS and trigger definitions. |
| `public.friend_requests` | Sender/receiver/status fields are assumed by the block foundation and notification/messaging migrations. | Full schema, state machine constraints, unique pending-pair semantics, triggers and indexes. |
| `public.friend_list_custom_audience` | Referenced by member friend/follow list audience logic. | Exact DDL, relationship semantics, RLS, grants and lifecycle. |

The table above is a dependency checklist, not proposed DDL. The minimum field lists are not sufficient to build a full replay baseline.

## Supabase Auth and role contract

| Platform object | Source dependency | Required validation / limitation |
|---|---|---|
| `auth.users(id)` | Foreign-key target for user-owned records including posts, stories, media, and other features. | Verify actual Auth-managed relation, ownership, PK and cascade semantics on a genuine disposable Supabase-compatible stack. A hand-made users table is only a synthetic FK shim. |
| `auth.uid()` | Broad request-identity dependency across RPCs, policies and triggers. | Verify JWT claim parsing and role context through PostgREST. A request-setting SQL shim validates only fixture logic. |
| `auth.jwt()` | MFA/session enforcement reads JWT claims such as role, AAL and session identifiers. | A stub cannot prove signed-token parsing, claim trust or request lifecycle. |
| `auth.mfa_factors` | MFA policy and pre-request enforcement. | Requires Auth-compatible factor state and behavior; a plain placeholder relation is not end-to-end validation. |
| `auth.sessions` | Per-session listing/revocation and live-session checks. | Requires Auth session lifecycle and JWT invalidation behavior. |
| `anon`, `authenticated`, `service_role` | Migration GRANT/REVOKE and privileged function contracts. | Verify role existence, memberships, bypass-RLS and ownership semantics; local NOLOGIN roles are acceptable only as explicitly synthetic fixture support. |
| `authenticator` | PostgREST pre-request hook configuration through `pgrst.db_pre_request`. | Requires actual PostgREST authenticator connection role and request-hook execution, not just role creation. |

## Supabase Storage and API contract

| Platform object | Source dependency | Required validation / limitation |
|---|---|---|
| `storage.objects` | Media ownership, metadata, object-path authorization, cleanup and Storage policies. | Verify Storage-managed columns, owner semantics, RLS and policy execution with Storage API. A hand-built table is not Storage integration. |
| `storage.buckets` | Bucket creation/configuration and media policies. | Verify actual Storage schema and bucket API behavior. |
| `storage.foldername(text)` | Storage path parsing in policies/functions. | Verify the platform helper signature and behavior. |
| PostgREST `authenticator` / `pgrst.db_pre_request` | MFA/session request enforcement. | Must test an actual PostgREST request with valid and revoked sessions. Direct SQL does not execute the PostgREST request lifecycle. |
| Realtime | Realtime publication/subscription and authorization behavior are separate from table DDL. | Require a Supabase-compatible Realtime service and two authenticated clients; SQL replay alone cannot prove delivery or RLS filtering. |
| Cron / Vault / pg_net | Scheduled queue/cleanup and worker dispatch paths. | Separate PostgreSQL trigger/queue persistence tests from scheduled execution and external worker delivery. Use synthetic Vault values and local-only HTTP capture in disposable tests. |

The existing native runner starts PostgreSQL while excluding Auth, Storage, REST and other platform services. It cannot establish these platform contracts by source inspection alone. The previously observed Data API quota restriction and hosted-runner allocation failures remain independent execution blockers; do not alter billing/quota or weaken remote-URL guards to work around them.

## Fixture and target-schema evidence boundaries

- `legacy_feed_privacy_fixture.sql`: useful for the specific legacy-feed privacy assertions. It defines only simplified profile/privacy/friendship/block/follow/post relations and does not reproduce the complete base schema or Auth platform.
- `friend_group_push_fixture.sql`: purpose-built narrow notification test schema; its profile shape is intentionally smaller still.
- `appwrite/schema/profile-tables.json`: Appwrite target-provider slice, explicitly derived from Android models, a narrow fixture and audit notes. It is not source DDL and cannot establish Supabase constraints, triggers, RLS or indexes.
- `DATABASE_ACCESS_REVIEW.md`: prior read-only catalog findings and aggregate counts; not sufficient to recreate the complete base schema.

Do not merge these partial artifacts and label the result production-equivalent.

## Required authoritative evidence

Before full replay, obtain through an explicitly approved, read-only and sanitized process:

1. A schema-only dump or equivalent authoritative catalog DDL from the actual source Supabase project, excluding all user rows, secrets, Auth credentials and Storage object contents.
2. A matching migration-ledger snapshot and exact migration identities/source hashes.
3. Complete definitions for the social base tables, functions, types, triggers, policies, indexes, ownership and grants that predate the 112-row ledger history.
4. The Auth and Storage platform version/contract required by the migration set, plus a disposable environment that can reproduce those services.
5. A reconciliation report distinguishing objects created by pre-history baseline, each of the 112 ledger migrations, and the three tracked-only candidates.

This review did not access or export production. Any future production catalog recovery/export requires separate explicit authorization and must remain schema-only.

## Safe next implementation boundary

Until authoritative artifacts are available, continue only:
- source-level dependency inventory and migration replacement analysis;
- static guards for fixture boundaries, URL validation and no-ledger-write behavior;
- focused disposable PostgreSQL suites whose synthetic contracts are stated precisely;
- documentation of the exact prerequisites and evidence still missing.

Do not implement a full-history bootstrap, fabricate historical DDL, edit migration timestamps, alter migration ledger rows, run production DDL, or claim Supabase platform compatibility from SQL fixture success.

## Verification and status

- **Verified this review:** GitHub main file inventory and source inspection of the earliest migrations, block/member-list consumers, fixture, Appwrite schema note and migration plan.
- **Not executed:** SQL parsing/runtime, Auth/PostgREST/Storage/Realtime tests, full ordered replay or production catalog/export.
- **Production:** untouched.
- **Milestone:** **OPEN**.
