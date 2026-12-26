

### 26 December 2026 — Semantic dependency graph extended

- Extended [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) with source-traced story audience/media authorization and session-revocation/MFA request chains.
- Story access transitively depends on owner/viewer profile status, reciprocal blocks, friendship orientation, follower direction, and Storage object owner/size metadata. Story feed and Storage path authorization share the audience helper.
- Session revocation depends on signed JWT session_id plus live auth.sessions state, and mutates device registration and security-event records. The final pre-request hook is later moved into the private schema; migration-order review must use the final function definition.
- These are source-level findings only. No PostgreSQL suite, Auth API, Storage API, Realtime, cron or worker runtime test was executed. The semantic graph remains partial and the milestone remains OPEN.


### 26 December 2026 — Notification dependency graph extended

- Traced notification producer chains from friend requests, messages, group invitations, post reactions/comments, follows, mentions, story views, missed calls, birthdays and system announcements into the shared inbox writer and push queue.
- Identified a migration-replacement dependency: the later push-block-guard migration gates push enqueue on a successful inbox-writer result, correcting the earlier friend-accept/reaction/comment definitions.
- Traced the member_notifications audit trigger to the metadata-only diagnostic audit function. The semantic review records dynamic trigger installation timing and runtime assertions still required.
- Source review only; no PostgreSQL or platform runtime test was executed. Milestone remains OPEN.


### 26 December 2026 — Profile-lock helper privilege dependency

- Added a source-traced security dependency finding for `nexo_profile_lock_blocks_view(uuid,uuid)`: its authenticated EXECUTE grant exposes a caller-selected viewer UUID parameter, while eight postgres-owned SECURITY DEFINER functions depend on it internally.
- The existing SQL invariant records the intended narrow ACL (deny direct authenticated/anon EXECUTE; retain service_role and all eight owner-context callers). No corrective migration was added because migration provenance/replay remains unresolved.
- Treat as source-confirmed, runtime-unverified, and remediation-gated. Do not change production ACLs until isolated replay and two-account validation are available.


### 26 December 2026 — Comment-media Storage policy helper review

- Traced the three comment-media SECURITY DEFINER predicates used by Storage INSERT/SELECT/DELETE policies. All are authenticated-callable in the public schema, and exact-name source search found no callers outside those policies.
- Recorded the narrow direct-RPC/path-oracle hardening candidate and a safe migration direction: move policy-only helpers to the unexposed private schema only with policy rewrites and preserved Storage-policy role privileges.
- Source review only; no SQL, PostgreSQL, PostgREST or Storage API runtime test was executed. No migration or ACL was changed; milestone remains OPEN.


### 26 December 2026 — Story and profile-album helper grant review

- Found a migration replacement conflict: the story internal-visibility migration revokes authenticated execution on the arbitrary-viewer story predicate, but a later grant migration restores it. The SECURITY DEFINER helper accepts a caller-supplied viewer UUID without binding it to the caller, creating a potential story-audience relationship oracle.
- Traced profile-album SECURITY DEFINER visibility and Storage-policy predicates; their authenticated grants also create direct public-schema RPC candidates, with policy execution requiring a coordinated private-schema/policy rewrite rather than a blind revoke.
- Added source evidence, migration ordering and isolated acceptance requirements to the semantic dependency review. No ACL/migration changes or runtime tests were performed; milestone remains OPEN.


### 26 December 2026 — Policy-helper ACL acceptance manifest

- Added [Policy-helper ACL and Isolated Acceptance Manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md), consolidating the profile-lock, story-audience, comment-media and profile-album helper families into an ordered catalog/ACL, two-account, Storage-policy and cleanup acceptance plan.
- Added `ci/test_policy_helper_acl_source.py` to detect the known story internal-revoke/later-grant regression, profile-lock source/invariant mismatch, and comment-media/profile-album helper-to-policy source linkage.
- Wired the source regression test into the isolated database validation workflow. This is a source-level guard, not a PostgreSQL runtime test or proof of deployed ACLs.
- The manifest explicitly keeps remediation gated on authoritative migration baseline reconciliation and disposable replay. No corrective migration or production change was made; milestone remains OPEN.


### 26 December 2026 — Legacy-feed RPC acceptance guard

- Added [Legacy-feed RPC isolated acceptance plan](docs/LEGACY_FEED_RPC_ACCEPTANCE.md) for the authenticated SECURITY DEFINER legacy offset-feed endpoint.
- Extended the policy-helper source regression suite to make the tracked foundation's missing shared-visibility/block checks explicit and keep remediation gated on migration-history reconciliation and disposable replay.
- This guard documents a known source-level gap; it is not a runtime test or evidence of the deployed function body. No migration, ACL, production database or live data was changed. Milestone remains OPEN.


### 26 December 2026 — Disposable PostgreSQL runtime evidence

- Executed the focused friend/group push and legacy-feed privacy SQL fixtures, source-derived helper functions, candidate migrations and assertion blocks against the existing isolated Supabase PostgreSQL 17.12 engine in separate namespace-isolated transactions with explicit rollback.
- Friend/group: all 12 assertion groups completed without exception. Legacy-feed: all 8 assertion groups completed without exception. Post-run catalog checks found no residual test schemas and confirmed the pre-existing user-table count remained 46.
- This is actual focused PostgreSQL SQL runtime evidence, not execution of the original Python/psql loopback runners or full Supabase platform integration. See [Disposable PostgreSQL execution evidence](docs/DISPOSABLE_POSTGRESQL_EXECUTION_20261226.md). The Python source guard, full migration replay and Auth/JWT/PostgREST/Storage/Realtime gates remain open.


### 26 December 2026 — Conversation-member policy helper exposure review

- Traced `nexo_messaging_can_view_conversation_member(uuid,uuid)` from its SECURITY DEFINER definition and authenticated grant to the `conversation_members` SELECT RLS policy. The helper accepts a caller-selected target user and returns membership visibility after confirming the caller belongs to the conversation.
- Exact-name source search found no other caller. This creates a potential direct PostgREST membership-probing endpoint because the helper is in exposed `public`; the RLS policy itself still needs the predicate, so a blind revoke is unsafe.
- Recorded a migration-gated remediation direction: relocate the helper to an unexposed schema, rewrite the policy in the same forward migration, preserve the role/schema privileges needed for RLS, and verify the public RPC is unavailable.
- **Verification:** GitHub source inspection and exact-name search only. No Python/SQL test, disposable PostgreSQL replay, PostgREST request or two-account runtime test was executed. No ACL/migration/production resource changed. Milestone remains OPEN.


### 26 December 2026 — Member follow-list profile-lock gap

- Compared `nexo_get_member_friends` with `nexo_get_member_follow_list` and traced both Android RPC callers. The profile-lock enforcement migration patches the friends-list RPC to call `nexo_profile_lock_blocks_view`, but no corresponding patch was found for the follow-list RPC.
- Recorded a potential inconsistency: follower/following lists may remain readable for a locked target when the independent friend-list visibility setting permits access. This is source evidence only, not a demonstrated live disclosure.
- Recommended a forward-only replacement after baseline reconciliation, preserving RPC signature, audience logic, reciprocal blocks and field redaction; added isolated acceptance requirements for both list directions.
- **Verification:** source inspection and exact-name repository search only. No Python suite, SQL runtime, PostgREST or two-account acceptance executed. No production changes.


### 26 December 2026 — Follow-list profile-lock gap reproduced in disposable PostgreSQL

- A transaction-scoped synthetic PostgreSQL 17.12 test reproduced the suspected gap: a non-friend viewer was blocked by the profile-lock helper but received rows from both the locked target's followers and following RPC paths when list visibility was public.
- Eligible friendship preserved access and a reciprocal block denied it. The transaction rolled back; post-run catalog checks found no residual fixture schema and no application tables or data in the isolated project's public schema.
- Evidence and limitations are recorded in [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md) and [Policy-helper ACL and Isolated Acceptance Manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md). This is isolated function-logic evidence, not a full migration replay, PostgREST test or proof of production deployed behavior.
- Do not apply a production fix until migration baseline reconciliation and full disposable replay are complete. Milestone remains OPEN.


### 26 December 2026 — Follow-list regression fixture draft

- Added draft disposable PostgreSQL fixture/assertion files under `ci/postgres/follow_list_profile_lock_*`. They are intended to cover locked-target access, both list directions, audience gates, blocks, inactive targets and field redaction.
- The broader draft did not yet pass its first isolated execution; its expected-public-list case unexpectedly received `Member follow list is unavailable`. It is intentionally not wired into CI until corrected and rerun successfully. See [the policy-helper acceptance manifest](docs/POLICY_HELPER_ACL_ACCEPTANCE_MANIFEST.md).
- The earlier narrow PostgreSQL reproduction remains documented independently. No production changes were made; milestone remains OPEN.


### 26 December 2026 — Follow-list reusable fixture audience-denial correction

- Root cause identified: the RPC raises the generic `Member follow list is unavailable.` exception when a viewer fails the friends-only or custom-audience gate; the draft incorrectly expected an empty result set for those denied requests.
- Corrected both negative audience assertions to require that exact denial exception and to fail if access unexpectedly succeeds or a different exception is raised. Existing positive custom-audience, friendship, reciprocal-block, inactive-target, redaction and both-direction cases remain unchanged.
- **Runtime verification:** executed the complete transformed fixture, source migration and corrected assertion block against the isolated Supabase PostgreSQL 17.12 project in a transaction-scoped schema, with synthetic identities and explicit `ROLLBACK`. The full assertion block completed without PostgreSQL exception. This validates the SQL logic in the disposable namespace, not a full ordered migration replay or PostgREST/Auth/Storage/Realtime integration.
- The test was not yet wired into GitHub Actions; runner allocation remains a separate blocker. The reusable fixture is now runtime-passed at the SQL-assertion level, pending making its environment setup compatible with Supabase's pre-existing `auth` schema and wiring it into CI only after native runner execution is available.
- No production schema/data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Milestone remains OPEN.


### 26 December 2026 — Forward-only follow-list profile-lock candidate validated in isolation

- Added tracked candidate migration `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`. It patches the existing `nexo_get_member_follow_list(uuid,text,integer,integer)` definition at the active-target validation boundary to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and raise the existing generic unavailable error when the locked profile is not viewable.
- The candidate preserves the RPC signature/return shape, pagination, friend-list visibility and custom-audience rules, reciprocal-block checks, listed-user field redaction, SECURITY DEFINER/search_path attributes and existing ACLs by using `CREATE OR REPLACE` through `pg_get_functiondef`. It fails closed if the expected source anchor is absent and safely no-ops if the gate is already present.
- Updated the reusable follow-list assertions: locked non-friends must be denied for both followers and following; eligible friends retain access. The other audience, block, inactive-target and redaction assertions remain in place.
- **Disposable PostgreSQL 17.12 runtime:** executed the fixture, original function migration, candidate migration twice, catalog/ACL assertions, and complete follow-list acceptance block in one transaction-scoped schema. All completed without exception; the second migration application verified idempotent no-op behavior. Catalog checks confirmed the helper gate exists, authenticated EXECUTE remains granted, and anon EXECUTE remains denied. Explicit ROLLBACK completed.
- **Scope limits:** the test used schema-qualified adaptation because the disposable Supabase project already owns its `auth` schema; the reusable fixture still needs a native fresh-PostgreSQL runner path and CI execution. This is focused SQL runtime evidence, not authoritative full migration replay, PostgREST/Auth integration, or production deployed-state evidence. The candidate is tracked source only; it has not been applied to production or added to any migration ledger.
- **Safety:** no production DB/live data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Isolated Database Validation and Migration Readiness remains OPEN.


### 26 December 2026 — Follow-list acceptance wired into isolated CI

- Added a dedicated ephemeral `nexo_follow_list_test` PostgreSQL database to `.github/workflows/isolated-database-validation.yml` and a four-step psql sequence: fixture, original follow-list RPC migration, forward-only profile-lock candidate, and acceptance assertions. The workflow already triggers for SQL fixtures and Supabase migrations, so the candidate and test changes are covered.
- GitHub Actions run [#51](https://github.com/djashiq94/NEXO-Android/actions/runs/51914552498) failed before runner steps were allocated; the job returned `steps: null`. CI execution therefore remains blocked by runner provisioning and does not confirm or contradict the isolated PostgreSQL pass.
- The fixture is wired but has not yet run natively on GitHub-hosted PostgreSQL. Its successful runtime evidence remains the schema-adapted PostgreSQL 17.12 execution recorded above. Milestone remains OPEN.


### 26 December 2026 — Posts foundation provenance gate

- Recorded the repository provenance of `20261201120000_posts_foundation.sql`: introduced as a one-file commit, with no authoritative deployment artifact, migration-ledger evidence or base-schema dump established in the reviewed repository evidence.
- Mapped the timestamp inversion with the posts-comments read migration and the later background-style migration's table/function prerequisites. A tracked migration is not evidence that it was applied.
- Added [Posts foundation provenance and replay gate](docs/POSTS_FOUNDATION_PROVENANCE.md). The foundation remains held from ordered replay until an authoritative sanitized baseline and deployment/ledger provenance are reconciled. No migration ledger, production DB, live data, quota, APK or release was changed; milestone remains OPEN.


### 26 December 2026 — Pre-history base schema provenance matrix

- Consolidated the source-confirmed minimum dependencies for `profiles`, `friendships`, `user_follows`, `profile_privacy`, friend requests, and the Auth/Storage/PostgREST platform contracts. The earliest tracked migrations assume these objects already exist; the native runner excludes Auth/Storage/REST.
- Explicitly distinguished production DDL (not present as an authoritative artifact) from the synthetic legacy-feed/friend-group fixtures and the Appwrite target profile slice. None can be promoted into a production-equivalent baseline.
- Added [Pre-history base schema and Supabase platform provenance matrix](docs/BASE_SCHEMA_PROVENANCE_MATRIX.md). Full replay remains blocked pending an approved sanitized schema-only artifact, matching ledger snapshot and a compatible disposable platform stack. No production access/export or changes, quota changes, APK build or release occurred; milestone remains OPEN.


### 26 December 2026 — Migration-by-migration platform prerequisite classification

- Expanded docs/MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md from the 112 mapped migration lexical inventory to a 117-source inventory: 112 ledger-mapped files, four tracked-only candidates and the forward-only MFA hardening source.
- Added migration-specific effective prerequisites for Auth/JWT/MFA/session, Storage, PostgREST, Realtime, Vault, Cron and pg_net, including inherited dependencies through notification enqueue, story visibility and Storage policy helpers.
- Explicitly separated focused PostgreSQL assertions from genuine platform API/service acceptance. The matrix does not claim a full transitive call graph or runtime compatibility; unresolved edges remain unverified.
- The isolated PostgreSQL 17.12 focused runs remain bounded evidence only. Auth/PostgREST is still blocked by the isolated Data API HTTP 402 quota response; Storage API, Realtime delivery and scheduled Vault/pg_net worker execution remain untested. Full replay remains blocked by missing authoritative pre-history DDL and posts-foundation provenance. No production, billing/quota, APK or release action occurred; milestone remains OPEN.


### 26 December 2026 — Separate-account Supabase destination readiness inventory

- Verified the separately connected destination organization `xzxvwxnguftennvkooxv` and project `jkulhszqwgfuyqnqhnes` on `main`. The destination is ACTIVE_HEALTHY on PostgreSQL 17.12.0.012 in `ap-northeast-1` (Tokyo); Mumbai is the separate `NEXO-Isolated-DB-Validation` project, not this destination.
- Read-only destination catalog preflight found no NEXO application relations, no project migrations, no deployed Edge Functions, no Storage buckets/objects, no Auth users and no Vault secret metadata. Core platform roles/schemas and the `supabase_realtime` publication exist, but no tables are members of that publication.
- Installed extensions are `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements` and `supabase_vault`. `pg_cron` 1.6.4 and `pg_net` 0.20.4 are available but not installed. The PostgREST pre-request hook is not configured. Security Advisor reports two EXECUTE-grant warnings for the `public.rls_auto_enable()` SECURITY DEFINER event-trigger handler; the active `ensure_rls` event trigger was preserved and no ACL change was made.
- Added [Cross-Account Supabase Migration — Destination Readiness and Source Inventory](docs/SUPABASE_CROSS_ACCOUNT_MIGRATION_INVENTORY.md), covering the 117 SQL sources (112 mapped, four tracked-only candidates, one forward-only hardening candidate), eight Edge Function entrypoints, seven source-referenced Storage buckets, external integrations, platform gaps, and safe migration/cutover sequence.
- Full replay remains blocked by missing authoritative pre-history social schema DDL and unresolved posts-foundation deployment provenance. Destination Auth/Storage/Realtime/API settings and function secrets remain unverified where not exposed by the connector. No extension, migration, bucket, function, secret, user data, or Android configuration was changed. Original production was not queried or modified; no data export, APK build, or release occurred.
- **Next target:** recover the approved sanitized pre-history schema and matching migration-history evidence, then produce the ordered replay manifest. Keep destination platform preparation and synthetic service acceptance separate from any production data transfer.


### 26 December 2026 — Cross-account APK transfer boundary

- Confirmed the separate destination project is still an empty application shell: no public NEXO tables, project migration entries, or deployed Edge Functions. No APKs or other data were copied.
- GitHub Actions currently lists zero workflow artifacts and the repository Releases endpoint lists no releases/assets. These checks do not establish the current contents of the original Supabase update bucket.
- Recorded the owner's APK retention rule in the cross-account migration inventory: do not copy historical APK archives; allow at most the four newest eligible APKs after release-manifest, ABI, checksum and signing-identity verification. If fewer than four are eligible, retain fewer.
- Inspected the existing legacy cleanup scripts. They target the original production project and contain a hard-coded 316-object inventory and four fixed keeper paths; they were not run. Source APK deletion is separate from destination migration and remains unauthorized.
- Read-only source project table metadata was inspected for inventory context; no source rows were exported or modified. No destination writes, production data transfer, APK build, release or Android endpoint change occurred.
- **Next target:** recover authoritative pre-history schema and migration-ledger provenance; prepare the ordered replay manifest. Keep historical APKs out of the migration.


### 26 December 2026 — Facebook + Messenger product/UI/UX audit and development plan

- Completed a repository + active Supabase product audit focused on bringing NEXO to Facebook-class social discovery and Messenger-class communication quality.
- Confirmed the existing NEXO foundation already includes Feed/Discover, Friends, Groups, Stories, Reels/short video, Profiles, Notifications, Channels, Messenger, calls, QR contacts, privacy/security, moderation, media/album flows and a shared responsive Compose design system.
- Confirmed the active database contains 65 public tables, 277 public functions, 47 public policies, 80 public triggers, 173 public indexes and 129 foreign keys, with dedicated social, messaging, security, notification and media schema families.
- Identified major product gaps: Marketplace, Events, Live, Pages/business/creator identity, Memories, advanced discovery/Local/Explore, full post tagging/mentions/hashtags/check-ins, scheduled publishing, conversation polls/location sharing, richer message editing/forwarding/unsend, advanced creator analytics and a unified cross-domain search experience.
- Benchmarked current Meta product direction: cleaner/immersive Feed and search, prominent Reels/Friends/Marketplace/Profile navigation, streamlined Story/post creation, improved comments, Local/Explore surfaces, Messenger Communities and default personal-message end-to-end encryption. See the detailed audit for source references.
- UX direction: adopt familiar Facebook/Messenger interaction patterns rather than copying proprietary source code, assets, trademarks or a pixel-for-pixel visual identity. NEXO will retain its own visual language and use privacy, security, accessibility, reliability and low-bandwidth behavior as differentiators.
- Development sequence: (1) navigation/feed/composer foundation, (2) Messenger-quality inbox/chat/calls, (3) unified search/notifications/comments/profile, (4) Marketplace/Events/Live/Pages/Memories, (5) NEXO privacy/security/offline/low-bandwidth differentiation, and (6) full release/security/accessibility acceptance.
- Added [NEXO Facebook + Messenger Product Audit](docs/NEXO_FACEBOOK_MESSENGER_PRODUCT_AUDIT_20261226.md) with the feature matrix, database contract plan, UX architecture and phased roadmap.
- This audit did not modify production social feature schema or live user data.
