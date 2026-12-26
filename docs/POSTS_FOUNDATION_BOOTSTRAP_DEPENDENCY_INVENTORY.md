# Posts foundation bootstrap dependency inventory

**Prepared:** 21 December 2026  
**Branch:** `main`  
**Status:** Source-level inventory; no bootstrap SQL or PostgreSQL replay has been executed.

## Decision

A local pre-history bootstrap cannot safely be implemented as a blind copy of `20261201120000_posts_foundation.sql`. The held source is an ordinary migration transaction that assumes a Supabase-compatible Auth schema, database roles, and pre-existing social graph/profile tables. The bootstrap must be a separately named local fixture, must be explicitly scoped to disposable loopback databases, and must never write to `supabase_migrations.schema_migrations`.

The source inventory below is sufficient to define the base posts contract, but the native-stack Auth contract and exact earliest-history availability of every referenced social table remain runtime/source-order gates. Do not infer that the native PostgreSQL stack supplies Auth objects merely because the Auth service is excluded.

## Foundation-owned objects

### Tables, columns, constraints and indexes

| Object | Foundation contract | Enforced relationships / constraints | Indexes |
|---|---|---|---|
| `public.posts` | `id uuid`, `author_id uuid`, `content text`, `visibility text`, `status text`, `created_at timestamptz`, `updated_at timestamptz`, `deleted_at timestamptz` | PK id; author_id → `auth.users(id)` ON DELETE CASCADE; visibility in public/friends/followers/only_me; status in active/hidden/deleted; trimmed content length 1–5000 | Partial `posts_feed_created_idx(created_at DESC)` for active/non-deleted rows; `posts_author_created_idx(author_id, created_at DESC)` |
| `public.post_reactions` | `id uuid`, `post_id uuid`, `user_id uuid`, `reaction text`, `created_at timestamptz` | PK id; post_id → posts(id) ON DELETE CASCADE; user_id → auth.users(id) ON DELETE CASCADE; reaction in like/love/care/haha/wow/sad/angry; unique(post_id,user_id) | `post_reactions_post_idx(post_id)`; unique constraint index on (post_id,user_id) |
| `public.post_comments` | `id uuid`, `post_id uuid`, `author_id uuid`, `body text`, `status text`, `created_at timestamptz`, `updated_at timestamptz` | PK id; post_id → posts(id) ON DELETE CASCADE; author_id → auth.users(id) ON DELETE CASCADE; status in active/hidden/deleted; trimmed body length 1–2000 | Partial `post_comments_post_created_idx(post_id, created_at ASC)` for active comments |

All three tables have RLS enabled. The migration revokes all direct table privileges from `anon` and `authenticated`; it creates no table policies. Do not add broad table grants or policies in a bootstrap.

### Foundation RPCs

| RPC | Signature and return | Direct dependencies |
|---|---|---|
| `nexo_posts_create` | (text, text DEFAULT 'friends') → uuid | `auth.uid()`; posts(author_id,content,visibility) |
| `nexo_posts_get_feed` | (integer DEFAULT 30, integer DEFAULT 0) → 11-column table: post_id, author_id, author_name, username, profile_photo_url, content, visibility, created_at, reaction_count, comment_count, viewer_reaction | posts; post_reactions; post_comments; profiles(id,first_name,last_name,username,profile_photo_url); friendships(user_one_id,user_two_id); user_follows(follower_id,following_id); `auth.uid()` |
| `nexo_posts_toggle_reaction` | (uuid, text DEFAULT 'like') → table(reacted boolean,reaction_count bigint) | posts visibility columns; friendships; user_follows; post_reactions(post_id,user_id,reaction); `auth.uid()` |
| `nexo_posts_add_comment` | (uuid,text) → uuid | posts visibility columns; friendships; user_follows; post_comments(post_id,author_id,body); `auth.uid()` |
| `nexo_posts_delete` | (uuid) → boolean | posts(id,author_id,status,deleted_at,updated_at); `auth.uid()` |

All five RPCs are SECURITY DEFINER with an empty search_path. The migration revokes EXECUTE from PUBLIC and anon, then grants EXECUTE to authenticated. There are no triggers in this foundation migration.

## External prerequisites

| Prerequisite | Evidence in source | Status / required action |
|---|---|---|
| Supabase Auth relation | Three author/user foreign keys reference `auth.users(id)` | Native stack currently excludes the Auth service. Verify whether its Postgres image still initializes this relation and required key/role ownership. If absent, create a minimal synthetic Auth contract only inside the disposable test databases. |
| `auth.uid()` | Used by all five RPCs; comment-reader migration also uses it | Verify function presence and behavior on native stack. If absent, use a local request-claim shim matching the narrow fixture contract; never connect to remote Auth. |
| Roles `anon`, `authenticated` | Foundation revokes/grants privileges to both | Verify existence before replay. Create NOLOGIN local roles only if absent and only in the disposable databases. |
| `gen_random_uuid()`, `now()`, `btrim()`, `char_length()`, `greatest()`, `least()`, `count()` | Defaults, checks and RPC bodies | PostgreSQL built-ins/extensions must be available; verify rather than assume extension state. |
| `public.profiles` | Feed RPC joins profiles and reads first_name, last_name, username, profile_photo_url | Must exist before creating the SQL-language feed RPC. Establish its actual migration order and exact columns. |
| `public.friendships` | Feed, reaction and comment visibility checks read user_one_id/user_two_id | Must exist before feed SQL function creation; verify earliest mapped migration. |
| `public.user_follows` | Feed, reaction and comment visibility checks read follower_id/following_id | Must exist before feed SQL function creation; verify earliest mapped migration. |

## Ordered migration consumers and later overlays

1. `20261201102602_nexo_posts_comments_read.sql` is the first mapped posts-dependent migration. It creates the comments reader against posts/comments and also requires profiles, friendships, user_follows, `auth.uid()`, and the authenticated/anon roles. The held foundation filename prefix is later than this consumer, so the base posts prerequisite must be installed before this migration in a fresh replay.
2. `20261201160600_nexo_posts_media_attachments.sql` alters the posts status/content checks, creates attachments, and defines media/draft RPCs. It also uses Storage schema objects (`storage.buckets`, `storage.objects`, `storage.foldername(text)`) which are separate platform prerequisites and must be checked before the full replay.
3. `20261202030807_nexo_posts_update_rpc.sql` adds the post-update surface; `20261202071000_nexo_posts_comment_management.sql` adds comment update/delete management. Their exact runtime dependencies must be retained in the ordered replay rather than copied into the pre-history bootstrap.
4. `20261203164215_nexo_post_shares.sql` adds shared-post behavior and the shared visibility helper. `20261203164635_nexo_feed_reposts.sql` extends posts with shared-post linkage/constraints and adds repost/feed behavior.
5. `20261203165034_nexo_repost_interaction_authorization.sql` replaces the foundation add-comment and toggle-reaction RPC bodies with shared visibility-helper checks. Do not freeze the older RPC implementations as the final accepted behavior.
6. `20261205100949_nexo_post_background_styles.sql` calls `public.nexo_posts_create(text,text)`. This proves that the base create RPC, not just the three tables, is needed before this later migration.
7. Later migrations add further schema such as nested-comment parent linkage, comment reactions, pinned/featured posts and related feed/profile functions. These belong to their original ordered migration files; do not pre-apply them in the bootstrap.

The foundation `nexo_posts_get_feed` implementation is an older offset feed. The separate held candidate `20261221100000_nexo_legacy_feed_privacy_hardening.sql` must be applied only as a post-history forward-fix in the disposable acceptance phase before legacy-feed privacy assertions. The friend/group push candidate remains a separate post-history phase.

## Bootstrap boundary and static safety requirements

- The fixture must have a distinct name and location (for example, `ci/postgres/posts_foundation_pre_history_bootstrap.sql`), and its header must state that it is not a migration and is not evidence of production deployment.
- It may create only the base posts objects and the minimum synthetic prerequisites demonstrably needed at that point in replay. It must not copy later schema overlays or silently reorder any of the 112 mapped migrations.
- The runner must validate the loopback-only native database URL before opening any connection; no Supabase project URL, credentials, or remote fallback may be accepted.
- Run the bootstrap before `20261201102602_nexo_posts_comments_read.sql`; assert the expected base objects and required dependencies exist before continuing.
- Never insert, update, or delete a row in `supabase_migrations.schema_migrations` for the bootstrap.
- Keep the three held candidates outside the 112 historical migration count. Apply the legacy-feed and friend/group candidates only in their separately named post-history acceptance phases.
- Use synthetic users and request claims only. Do not import production rows, secrets, storage objects, or credentials.
- Always destroy the disposable stack on success and failure; record teardown confirmation.

## Verification boundary and unresolved questions

This inventory was produced by GitHub source inspection of the held foundation migration, the first dependent comment-reader migration, the media/update/comment/share/repost/background migrations, and the existing narrow PostgreSQL fixtures. It is not a PostgreSQL parse, full dependency graph proof, migration replay, Auth runtime inspection, or successful native-stack run.

Before writing bootstrap SQL:
1. Verify exact migration order and source definitions for profiles, friendships and user_follows before the first posts-dependent migration.
2. Verify native-stack roles, Auth relation/function, Storage schema/functions, and extension availability on an actual disposable stack. Current runner configuration excludes the Auth service; source review alone cannot prove what the database image initializes.
3. Convert this matrix into static assertions that the bootstrap contains no migration-ledger writes, the runner invokes it before the first dependent migration, and only validated loopback endpoints are accepted.

No production database was accessed or changed. No APK was built or released.


## Additional baseline finding — pre-existing social graph schema

The foundation and first comments-reader consumer also rely on `public.profiles`, `public.friendships`, and `public.user_follows`. A repository code-search pass for their base CREATE TABLE definitions surfaced the synthetic fixture definitions and references from migrations, but did not surface an authoritative mapped migration that creates these three base tables. This search result is a warning, not a complete proof of absence; the complete 112-file source inventory has not yet been mechanically scanned for every possible DDL spelling.

Therefore the bootstrap design must not assume these relations are created by the 112 replay files before the first consumer. Before implementing it, trace their actual origin from the migration inventory and earlier project schema history. If their base DDL predates the 112-row ledger snapshot, they are part of the separately documented pre-history baseline contract and must be represented only with minimal synthetic local schema in the disposable replay. Include the exact columns needed by the foundation feed and all earlier migrations, not only the columns listed in this posts-specific matrix. This also means the pre-history baseline is potentially broader than the three posts tables plus RPCs.

Do not treat a narrow `legacy_feed_privacy_fixture.sql` as evidence of the true production baseline: it is a synthetic, purpose-built fixture and already creates simplified profiles/friendships/follows/posts tables.


## 21 December 2026 — Baseline provenance gate (expanded)

A further repository-structure review strengthens the unresolved-baseline finding:

- The tracked `supabase/` root contains only `functions/`, `migrations/`, and `tests/`; it has no tracked `seed.sql`, `config.toml`, or separate schema-baseline directory.
- The migration plan explicitly records that the tracked repository lacks the original base DDL for profiles and related tables (see `docs/BACKEND_MIGRATION_PLAN.md`, Phase 2, item 3).
- The focused legacy-feed fixture creates a deliberately minimal synthetic `profiles`, `friendships`, and `user_follows` schema. It is an isolated acceptance fixture, not recovered source DDL and not a complete bootstrap for all 112 migrations.
- The first mapped posts-comments reader (10:26) already references `profiles`, `friendships`, and `user_follows`; the held posts foundation source is not a replacement for those baseline objects. The later 16:06 media migration additionally requires Storage schema/functions and storage objects.

**Engineering gate:** stop before implementing any full-replay bootstrap. The missing base-schema provenance is a blocker, not permission to invent an approximate production baseline. The next safe route is to recover an authoritative schema-only baseline artifact from an approved source or create a carefully labeled synthetic baseline with an explicit, finite scope that cannot be represented as a replay of the full production history. If no authoritative artifact is available, limit the runner to the already isolated focused acceptance suites and report full replay as blocked.

Do not query, export, or mutate production as part of this autonomous task. Any future read-only production catalog recovery must be explicitly scoped and approved separately; no production rows or secrets are needed.


## 21 December 2026 — Baseline artifact cross-check

A cross-check of the two focused PostgreSQL fixtures and the Appwrite profile-slice snapshot confirms that neither is a recoverable production baseline:

- `ci/postgres/friend_group_push_fixture.sql` explicitly calls itself a narrow Supabase-shaped schema, not a production dump. Its `profiles` relation contains only `id`, `account_status`, `first_name`, and `last_name`; it is purpose-built for the friend/group notification migration.
- `ci/postgres/legacy_feed_privacy_fixture.sql` is a purpose-built privacy test fixture. It creates simplified `profiles`, `friendships`, `user_follows`, and posts relations, but does not create `auth.users` or reproduce the posts foundation's original foreign-key/RLS/ACL history. Its posts tables differ from the held foundation contract.
- `appwrite/schema/profile-tables.json` explicitly says its profile slice was derived from Android serialization models, the minimal PostgreSQL push fixture, and repository security-audit notes. It contains only `profiles`, `member_private`, and `profile_privacy`; it is a target-provider design snapshot, not an authoritative Supabase schema export. It cannot establish the exact original PostgreSQL columns, constraints, indexes, triggers, policies, or relationship-table definitions.
- `docs/DATABASE_ACCESS_REVIEW.md` is a read-only catalog/security summary, not a schema-only dump. It provides useful aggregate counts and object-specific security findings but does not supply the complete base DDL needed for replay.

**Decision:** no checked-in artifact reviewed in this cycle can be promoted to the pre-history baseline. Do not copy either fixture or the Appwrite schema JSON into a full-replay bootstrap. Continue to require an approved schema-only source artifact or a deliberately limited synthetic baseline whose scope is explicit and whose acceptance claims do not imply production equivalence. No production export was initiated.


## 26 December 2026 — Supabase platform/Auth dependency expansion

A read-only GitHub code-search pass across `supabase/migrations/` expanded the platform contract beyond the original posts foundation. These counts are search-hit counts (files containing the queried token), not unique object counts or a complete SQL parser result:

| Platform dependency | Search hits | Source implications |
|---|---:|---|
| `auth.users` | 14 files | Foreign-key targets for posts, stories, albums, device/security and other user-owned records. |
| `auth.uid()` | 83 files | Caller identity dependency across a broad set of RPCs, policies and triggers. |
| `auth.jwt()` | 2 files | MFA/session enforcement reads JWT claims, including AAL and role. |
| `auth.mfa_factors` | 2 files | MFA policy and pre-request enforcement depend on Auth's factor catalog. |
| `auth.sessions` | 1 file | Per-session management/revocation depends on Auth session records. |
| `service_role` | 17 files | Several privileged functions explicitly grant or check the Supabase service role. |
| `storage.objects` | 11 files | Media ownership/metadata, cleanup and access checks depend on Storage's object catalog. |
| `storage.buckets` | 7 files | Migrations create/update bucket configuration. |
| `storage.foldername(text)` | 7 files | Storage path policy/function dependency. |

Additional platform-role contract found in source:
- `anon` and `authenticated` are referenced by the foundation's revoke/grant statements and throughout migration ACL/policy definitions.
- `authenticator` is altered by `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to set `pgrst.db_pre_request`; this is a PostgREST integration contract, not just a PostgreSQL role-existence requirement.
- `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` calls `auth.jwt()`, reads `auth.mfa_factors`, and installs restrictive policies including on `storage.objects`.
- `20261204065511_nexo_per_session_management_and_revocation.sql` also reads Auth MFA/session state and therefore requires more than a stub `auth.uid()` function for meaningful replay.
- The migrations use `gen_random_uuid()`; no tracked migration contains a `CREATE EXTENSION` statement. PostgreSQL 17 provides `gen_random_uuid()` as a core function, but the target runtime must still verify the function and other expected platform objects directly.

### Native-stack implication

The combined native runner starts PostgreSQL while excluding `auth`, `storage`, `rest`, and other Supabase services. Its configuration is not proof that the database image initializes any Auth or Storage schema objects. No live native-stack catalog was available to inspect. Consequently:
1. A minimal `auth.uid()` shim alone is insufficient for full replay: the migration set also references `auth.users`, `auth.jwt()`, `auth.mfa_factors`, and `auth.sessions`, and expects role/PostgREST behavior.
2. A minimal Storage table stub is insufficient for full replay: migrations call Storage path helpers and inspect ownership/metadata, while the MFA migration creates policies on `storage.objects`.
3. The existing focused PostgreSQL fixtures remain narrow acceptance fixtures. Their success would not prove full Supabase Auth/Storage platform compatibility.
4. Before any bootstrap SQL is written, enumerate every required Auth/Storage object and behavior by migration phase, then choose either a real isolated Supabase-compatible stack or a deliberately bounded synthetic platform contract. Label synthetic behavior explicitly and do not call it a full Supabase replay.

### Verification boundary

This is source-level discovery only, based on GitHub code-search results and inspection of the MFA, posts foundation, first posts consumer, media, feed-favorites and security migrations. Search counts are indicative; they do not prove absence of unreturned references or runtime availability. No PostgreSQL catalog was queried, no SQL parsed/executed, no migration replayed, and no test suite executed. The native runner remains unverified until a usable disposable runtime is available.
