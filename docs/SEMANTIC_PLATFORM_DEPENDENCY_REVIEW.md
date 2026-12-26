# Semantic Auth, Storage and Platform Dependency Review

**Status: PARTIAL — selected high-impact dependency chains traced from migration definitions, policies, functions and jobs. Full 113-source call-graph review and runtime validation remain OPEN.**

This review supplements the lexical matrix in [MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md](MIGRATION_AUTH_STORAGE_PLATFORM_DEPENDENCY_MATRIX.md). A direct-token match is not a complete dependency; a negative token result is not evidence of independence.

## Confirmed source-level dependency chains

| Entry point / migration | Indirect dependency chain | Runtime implication |
|---|---|---|
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql and 20261204065511_nexo_per_session_management_and_revocation.sql | Restrictive public-table, Storage and Realtime policies call the shared nexo_mfa_access_allowed() helper. The helper evaluates auth.uid(), JWT AAL/session claims, auth.mfa_factors and auth.sessions. The later session migration replaces both the helper and pre-request hook definitions with live-session checks. | Needs genuine Auth sessions, MFA factor state, JWT claims and policy evaluation. SQL-only claim shims cannot prove Auth lifecycle or request behavior. |
| 20261204064551_nexo_mfa_realtime_enforcement.sql | Realtime messages restrictive policy calls the shared MFA/session helper; Realtime does not pass through the PostgREST pre-request hook. | Needs Realtime policy evaluation plus authenticated channel join/delivery. A successful REST request does not validate Realtime. |
| 20261226100000_nexo_mfa_internal_function_hardening.sql | Moves both MFA helpers from public to private, repoints named public MFA policies, updates the Storage restrictive policy, and configures authenticator.pgrst.db_pre_request to invoke the private hook. Existing policy references depend on the function object, not a textual schema name. | Needs schema exposure/configuration, role ACL, actual PostgREST hook invocation, and Storage policy checks. Catalog checks alone are insufficient. |
| 20261202000333_nexo_posts_unregistered_media_cleanup.sql | Storage DELETE policy calls nexo_posts_can_delete_unregistered_media(); that SECURITY DEFINER helper uses auth.uid(), storage.foldername(), storage.objects owner metadata, and public.post_attachments to prevent deletion of registered media. The policy's registered-media branch independently joins public.post_attachments to public.posts and checks author ownership. | Requires Storage metadata semantics and real Storage API deletion tests with synthetic objects; a PostgreSQL fixture can test only a deliberately faithful metadata/policy substitute. |
| 20261202094527_nexo_stories_foundation.sql | Story visibility is not a single-table check: nexo_stories_can_view() joins owner/viewer profiles, checks both account_status values, checks reciprocal user_blocks, then applies friendships or follower direction according to story visibility. nexo_stories_can_view_storage_path() resolves a Storage object path to a story and delegates to that audience helper. nexo_stories_feed() also delegates to the same helper. Story creation validates the authenticated active profile and verifies storage.objects bucket, path, owner and metadata size. The expiry cron reads vault.decrypted_secrets and calls net.http_post for the worker. | Needs Auth identity, profiles, blocks, friendships, follows, Storage object ownership/metadata, Vault, Cron and controlled pg_net HTTP capture. A feed-only SQL test does not prove Storage path authorization. |
| 20261203064624_nexo_push_event_driven_dispatch.sql | Notification trigger/function callers enqueue device rows through nexo_push_enqueue_to_active_devices(); it filters active devices and active profiles, reads two Vault secrets, and submits net.http_post. A transaction-local setting coalesces dispatch requests; enqueue failure is intentionally non-fatal because scheduled fallback processing remains. | Requires trigger transaction tests, synthetic Vault secrets and local-only HTTP capture. Queue persistence, HTTP enqueue and worker delivery are distinct assertions. The complete upstream trigger call graph remains to be enumerated. |
| 20261202052806_nexo_call_lifecycle_reliability.sql | pg_cron invokes nexo_calls_expire_stale_invitations() directly; the function updates call and participant terminal states. | Requires pg_cron execution-context and idempotent state-transition tests; does not require a worker secret for this specific expiry job. |
| 20261202064310_nexo_call_provider_cleanup_queue.sql | A call_sessions status transition trigger creates durable cleanup jobs. Service-role-only RPCs claim, complete and fail jobs; the scheduled job reads Vault secrets and invokes the external cleanup worker through net.http_post. Provider integration is a separate worker boundary. | Validate trigger/queue retry semantics in PostgreSQL, then test the provider worker separately with a disposable provider stub. Cron/Vault/pg_net are required for scheduled dispatch, not for the trigger's durable enqueue itself. |

## Newly traced transitive chains (26 December 2026)

### Story audience and media authorization

Source inspection of the complete story foundation migration established these dependency edges:

- nexo_stories_feed() → nexo_stories_can_view(story_id, auth.uid()).
- nexo_stories_can_view_storage_path(path) → matching public.stories.media_path → nexo_stories_can_view(story_id, auth.uid()).
- nexo_stories_can_view() → public.profiles (owner and viewer active state), public.user_blocks (both block directions), public.friendships (either normalized pair orientation) and public.user_follows (viewer follows story owner).
- nexo_stories_create() → auth.uid() + active public.profiles + storage.objects lookup by bucket/path/owner + metadata size.
- Storage policies call the path helper; the helper then applies the same story audience rules as the feed.

This means a Storage authorization fixture must include the complete social relationship and account-status dependency, not just a fake storage.objects row. It also means story visibility can regress through a helper dependency even when the Storage policy expression itself is unchanged.

### Session revocation and MFA request enforcement

Source inspection of the per-session migration established:

- nexo_push_register_device() → auth.uid() + active public.profiles + auth.jwt()->>'session_id' → public.user_devices.auth_session_id.
- nexo_auth_sessions_get_my() → current JWT session_id + auth.sessions (including expiry and refresh metadata).
- nexo_auth_sessions_revoke() → current JWT session guard + target auth.sessions row lock + disables matching public.user_devices + deletes the target auth.sessions row + writes public.nexo_security_events.
- The migration replaces nexo_mfa_pre_request() to require a syntactically valid session claim and a matching live Auth session for authenticated Data API requests, in addition to the verified-factor/AAL2 check established earlier.
- The later private-function hardening migration moves the final hook/helper definitions and repoints policy references. Migration-order analysis must therefore resolve the final function body and schema, not stop at the original MFA migration.

These are direct Auth-platform dependencies. A SQL-only test can inspect state-transition logic but cannot prove that deleting an Auth session invalidates a previously issued JWT on the next PostgREST request.

## Security invariant regression corrected

The forward-only MFA hardening migration moves the helper functions to private, but supabase/tests/security_invariants.sql still referenced the old public signatures and expected the hook's old client-role grants.

Updated the invariant source to:
- Resolve both helpers under private.
- Assert that the old public RPC signatures are absent.
- Assert the private hook execute grants for anon, authenticated and service_role (internal PostgREST request-role contract).
- Assert the private policy helper is executable by authenticated/service_role but not anon.
- Assert the authenticator role setting points to private.nexo_mfa_pre_request.
- Exercise the private helper/hook for the existing revoked-session synthetic-claim assertions.

This is a source correction only. The SQL invariant suite has **not** been executed against PostgreSQL or Supabase after the edit.

## Remaining semantic review

1. Trace every SECURITY DEFINER function called by policies, triggers, RPCs and scheduled jobs, including transitive helper calls, across all 112 ledger migrations.
2. Resolve all trigger-to-function and policy-to-function edges, including notification event producers and the complete upstream caller set for push enqueue.
3. Review dynamic SQL, extension functions, ownership, grants, search_path, schema exposure and function replacement order; token scans alone do not cover these.
4. Review migration-order effects where later migrations replace functions or policies, including the three held tracked-only candidates.
5. Turn each platform edge into a disposable runtime assertion once a usable Auth/PostgREST/Storage/Realtime/Cron/Vault/pg_net environment is available.

## Evidence boundary

- Source files were fetched from GitHub main and inspected; the security invariant file was edited to match the current private-helper contract.
- The newly documented story and session chains are source-level dependency findings, not executed assertions.
- No PostgreSQL SQL suite, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run as part of this source review.
- The disposable Data API remains blocked by the previously observed HTTP 402 exceed_storage_size_quota; hosted PostgreSQL runner allocation remains unavailable.
- No production database, live data, production secret, billing/quota setting, APK or release was touched.
- The active Isolated Database Validation and Migration Readiness milestone remains OPEN.


## Notification producer and audit-trigger graph (26 December 2026)

Source inspection of the notification migrations adds these producer-to-writer edges:

- Friend-request insert trigger → recipient notification preference → nexo_notifications_record().
- Friend-request acceptance trigger → sender preference → nexo_notifications_record() → nexo_push_enqueue_to_active_devices() when the writer returns a notification ID. The subsequent push-block-guard migration explicitly changes the earlier implementation so a suppressed inbox event cannot still enqueue a push; final-state analysis must use the replacement function.
- Group invitation insert trigger → invited-user group preference + conversation title → nexo_notifications_record(). This migration version writes the inbox row; later candidate migrations must be reviewed separately before claiming push coverage.
- Message insert trigger → conversation type + active conversation members + per-user preferences + conversation mute settings + member mute state + direct-message restriction state → nexo_notifications_record(). This producer does not itself call push enqueue in the inspected definition.
- Post reaction/comment triggers → active, non-deleted post author + recipient preference → nexo_notifications_record() → push enqueue only when the central writer returns an ID.
- Follow insert trigger → following-user preference → central writer → push enqueue.
- Missed-call status transition trigger → unjoined invited participants + calls preference → central writer → push enqueue.
- Mention triggers on posts/comments → username lookup + post visibility/friendship/follower checks + block checks + mention preference → central writer → push enqueue.
- Story-view insert trigger → story owner/expiry + story-view preference + reciprocal block check → central writer. The story-view table's intended write path is the story-mark-viewed RPC, which first checks the shared story audience helper.
- Daily birthday cron → active profiles + member_private DOB + profile_privacy DOB visibility + friendship + recipient preference → central writer → push enqueue. Its date boundary is explicitly Asia/Dhaka; scheduler execution and timezone behavior need isolated runtime assertions.
- System announcement RPC → admin predicate (nexo_platform_admins + active profile) → announcement row → active recipients/preferences → central writer → push enqueue.

The shared nexo_notifications_record() is a second-line gate: it rejects missing/invalid recipient data, self-events, inactive recipients, inactive actors, and either-direction blocks before inserting/upserting the unread grouped notification. Push callers that test its returned ID inherit that suppression. The first friend-acceptance implementation did not gate push on this return value; the later push-block-guard migration fixes that ordering. This is a concrete migration-replacement dependency, not merely a token match.

The notification audit trigger added to public.member_notifications calls nexo_capture_diagnostic_audit(). That SECURITY DEFINER trigger function calls auth.uid(), records only actor/table/operation/changed-column names/transaction ID, and deliberately omits unauthenticated service/background writes. Its dynamic installation loop attaches the audit trigger to public tables existing at that migration point; later-created tables are not automatically covered unless a later migration adds a trigger explicitly. The separate member_notifications trigger is an explicit later attachment.

Runtime test implications:
- Verify both the final replacement trigger function and actual trigger bindings after the entire migration sequence; testing the earlier definition alone would miss the push-suppression fix.
- Exercise notification writer suppression (inactive actor/recipient, self-event, reciprocal block), preference off, mute/restriction, grouped inbox upsert, and push enqueue as separate assertions.
- Verify cron job registration separately from execution, and use synthetic DOB/privacy/friendship rows only.
- Validate audit attribution and changed-column metadata with synthetic rows; assert that values and sensitive row payloads are not persisted.
- None of these producer chains has been runtime-executed in this review.


## Profile-lock helper privilege and owner-context dependency (26 December 2026)

The profile-lock migration defines `public.nexo_profile_lock_blocks_view(uuid,uuid)` as a `SECURITY DEFINER` helper with an empty search path. Its second argument defaults to `auth.uid()`, but the function body evaluates the supplied viewer UUID and does not require that value to equal the authenticated caller.

The migration explicitly grants EXECUTE to `authenticated` and `service_role` after revoking PUBLIC/anon. That makes the helper directly callable as an authenticated RPC with caller-selected owner/viewer UUID pairs. The read-only catalog review recorded in `docs/DATABASE_ACCESS_REVIEW.md` confirms the live ACL at audit time was authenticated=true, anon=false, service_role=true. This is a narrow privacy-information exposure candidate, not evidence of exploitation.

The helper is an internal dependency of eight SECURITY DEFINER callers, all recorded as postgres-owned in the catalog review:

1. `nexo_can_view_member_profile_media(text)`
2. `nexo_get_member_friends(uuid,integer,integer)`
3. `nexo_get_member_profile(uuid)`
4. `nexo_posts_can_view_post(uuid)`
5. `nexo_posts_get_member_profile(uuid,integer,integer)`
6. `nexo_posts_get_member_reels(uuid,integer,integer)`
7. `nexo_profile_albums_can_view_album(uuid)`
8. `nexo_profile_pinned_post_get(uuid)`

The existing `supabase/tests/security_invariants.sql` already expresses the intended least-privilege contract: authenticated and anon must not execute the helper directly; service_role retains EXECUTE; all eight callers remain postgres-owned SECURITY DEFINER functions and retain the helper reference. This is a test contract only. The inspected migration history still contains the authenticated grant, and no corrective forward migration has been deployed or added as part of this review.

**Safe remediation boundary:** do not alter the connected production ACL and do not insert an unverified migration into the unreconciled history. Once the migration baseline is reconciled and a disposable replay is available, prepare a narrow forward migration revoking direct authenticated EXECUTE while preserving the owner-context helper calls. Validate both the ACL and all eight caller paths before any production deployment is considered.

Runtime acceptance assertions:
- authenticated and anon direct EXECUTE are false; service_role EXECUTE is true;
- each of the eight callers remains SECURITY DEFINER, postgres-owned, and references the helper;
- two-account tests prove profile, DOB, friend-list, post/feed/Reels, album/media and pinned-post visibility still enforce lock/block/friend rules;
- no client-facing endpoint exposes the helper's arbitrary viewer parameter through another wrapper.

The source-level security invariant exists, but neither it nor the eight caller paths were executed in PostgreSQL during this review. Keep this item classified as **source-confirmed, runtime-unverified, remediation gated by migration reconciliation**.


## Storage-policy helper exposure and caller graph (26 December 2026)

Source review of `20261205120435_20261205152000_nexo_post_comment_media.sql` identified three SECURITY DEFINER predicates in the exposed `public` schema:

- `nexo_comments_can_upload_media(text)` checks the caller's Auth identity, the three-segment storage path (caller UUID / post UUID / comment UUID), comment authorship/status, active post state, allowed reply depth and shared post visibility.
- `nexo_comments_can_view_media(text)` checks whether the supplied path belongs to an active comment attachment whose post passes `nexo_posts_can_view_post()`. It does not independently reject a null Auth identity; its effective identity boundary is inherited from the post-visibility helper.
- `nexo_comments_can_delete_media(text)` permits deletion for a registered attachment's comment author or post author; otherwise it permits only a caller-owned, unregistered object under the caller's expected path structure.

The same migration grants EXECUTE on all three functions to `authenticated`. Repository-wide exact-name code search found their only source references are the three Storage RLS policies (INSERT, SELECT and DELETE) in that migration; no other migration, RPC or application caller was found. They therefore appear to be Storage-policy implementation helpers rather than intended client RPCs. Because they are in `public` and authenticated-callable, they are eligible for direct PostgREST RPC exposure where the public schema is exposed. The boolean path predicates may provide a narrow path/authorization oracle; this is a hardening candidate, not evidence of exploitation or demonstrated data disclosure.

**Remediation direction (not applied):** after migration provenance is reconciled and isolated replay is available, consider moving these policy-only helpers to the existing unexposed `private` schema and updating the three Storage policy expressions. Preserve the required `USAGE` and `EXECUTE` permissions for the Storage policy evaluation role; do not simply revoke authenticated EXECUTE while the policies still reference the public functions. Verify the actual API schema-exposure configuration before treating schema relocation as sufficient.

Runtime acceptance assertions:
- the three Storage policies reference the final private helper signatures and preserve their INSERT/SELECT/DELETE scopes;
- authenticated Storage upload/read/delete requests still pass and fail for the intended synthetic owner, comment author, post author, visible viewer, blocked viewer, and unrelated viewer cases;
- registered comment media cannot be deleted by an unrelated caller, and unregistered cleanup remains limited to the uploading owner;
- the helper signatures are not exposed as public PostgREST RPC endpoints, while policy evaluation retains required role/schema privileges;
- all three functions retain SECURITY DEFINER, an empty search_path, and the intended caller-identity/path checks.

**Evidence boundary:** migration source inspection and exact-name repository search only. No SQL, PostgreSQL, Storage API or PostgREST runtime test was executed. The milestone remains OPEN.


## Story and profile-album policy helper exposure; migration replacement conflict (26 December 2026)

### Story audience helper — authenticated arbitrary-viewer predicate

The story foundation defines `public.nexo_stories_can_view(p_story_id, p_viewer_id default auth.uid())` as STABLE SECURITY DEFINER with an empty search_path. Its body evaluates the supplied viewer UUID and does not bind it to `auth.uid()`. It returns a boolean after evaluating story expiry, both profiles' active state, reciprocal blocks, friendship orientation or follower direction.

The migration sequence contains a concrete grant regression:
- `20261202094941_nexo_stories_internal_visibility_helper.sql` revokes EXECUTE from PUBLIC, anon **and authenticated**, explicitly describing the arbitrary-viewer helper as internal.
- `20261205122651_20261205161000_nexo_story_visibility_grants.sql` later grants EXECUTE back to authenticated on both `nexo_stories_can_view(uuid,uuid)` and `nexo_stories_can_view_storage_path(text)`.

The later migration therefore reverses the earlier internal-only ACL for the arbitrary-viewer helper. Exact-name source search found the helper is used by the story feed, storage-path predicate and SECURITY DEFINER story RPCs (including reactions/replies and viewer listing); no client feature needs to supply an arbitrary viewer UUID. This is a source-confirmed potential story-audience relationship oracle, not evidence of exploitation or story-content disclosure.

**Remediation direction (not applied):** after migration order and provenance are reconciled, prepare a forward-only migration that removes authenticated direct EXECUTE from `nexo_stories_can_view(uuid,uuid)`, retaining the owner-context calls from SECURITY DEFINER functions. Keep the Storage policy's separate path predicate working; consider relocating that policy-only predicate to `private` with a corresponding Storage policy rewrite if schema exposure is verified. Do not revoke the path predicate's role privileges without first preserving policy evaluation.

### Profile-album policy predicates

The profile-album migration defines four SECURITY DEFINER helpers with empty search_path: `nexo_profile_albums_can_view_album(uuid)`, `nexo_profile_albums_can_upload(text)`, `nexo_profile_albums_can_view_media(text)` and `nexo_profile_albums_can_delete_media(text)`. It grants all four to authenticated. Source inspection shows the album-visibility helper is called by SECURITY DEFINER album/featured-item functions and the media-view helper; the other three are used by Storage INSERT/SELECT/DELETE policies. The three Storage predicates bind checks to `auth.uid()` and the caller's path/album owner, while the album visibility predicate uses the current caller's profile visibility, block and friendship/follower state.

These helpers are also eligible for direct RPC exposure in the public schema. The album-visibility helper appears internal and does not require a client direct grant if its SECURITY DEFINER callers retain owner-context execution. The three policy predicates have the same policy-execution constraint as comment-media helpers: move them to an unexposed schema and rewrite the policies together rather than blindly revoking authenticated EXECUTE.

### Isolated acceptance requirements

- Story helper: authenticated direct EXECUTE denied; anon denied; required SECURITY DEFINER callers retain owner-context execution; two-account tests prove story feed, reactions, replies, viewer listing and Storage media access remain correct for public/friends/followers, blocked, expired and inactive-profile cases.
- Profile albums: direct RPC access to internal visibility helper denied; Storage upload/view/delete policies still evaluate for owner, eligible viewer, blocked viewer and unrelated viewer; registered media cannot be removed by unrelated callers.
- Catalog assertions verify owner, SECURITY DEFINER, empty search_path, final ACL, private-schema usage and exact final policy expressions after ordered replay.
- These are source-level migration findings only. No SQL, PostgreSQL, PostgREST or Storage API runtime test was executed; no migration or ACL was changed.


## Conversation-member RLS helper — direct RPC exposure candidate (26 December 2026)

Source inspection of `20261202104816_nexo_broadcast_channels.sql` identified `public.nexo_messaging_can_view_conversation_member(uuid,uuid)` as a policy-only predicate with a broader direct-call surface:

- It is SECURITY DEFINER with an empty search_path and is granted EXECUTE to `authenticated`.
- The `conversation_members` SELECT policy calls it for each candidate row, passing the row's conversation and target user IDs.
- Its body verifies that the caller is an active member of the conversation, then returns whether the caller-selected target user is also an active member. For non-channel conversations it returns true for any target member; for channels it additionally restricts target identities to self or channel admins.
- Exact-name repository search found only the function definition/grant and its RLS policy as source callers. No Android or other RPC caller was found.

The policy needs the predicate to evaluate other rows, so a blind authenticated EXECUTE revoke would break policy evaluation. However, because the same function is exposed in `public`, an authenticated client can call it directly with arbitrary conversation and target-user IDs, turning the RLS helper into a membership-probing RPC. This is a source-confirmed exposure candidate, not evidence of exploitation or a demonstrated disclosure of message content.

**Remediation direction (not applied):** after migration baseline reconciliation and disposable replay, move this policy-only helper into the unexposed `private` schema (or another verified non-API schema), rewrite the SELECT policy to reference it, and grant only the schema/function privileges required for RLS evaluation. Verify the actual PostgREST exposed-schema configuration. Do not simply revoke authenticated execution while the policy still references the public function.

**Isolated acceptance:** confirm the final policy references the private helper; authenticated users can still select only rows allowed by the policy; direct `/rpc/nexo_messaging_can_view_conversation_member` is unavailable through PostgREST; synthetic direct/group/channel membership cases preserve expected participant visibility; unrelated and non-member targets cannot be probed; owner, SECURITY DEFINER, empty search_path, schema USAGE and effective policy-role EXECUTE are verified after full ordered replay.

**Evidence boundary:** source inspection and exact-name GitHub search only. No SQL/Python suite, PostgreSQL runtime, PostgREST request or two-account test was executed. No migration, ACL, production database or live data was changed. The milestone remains OPEN.


## Member follow-list profile-lock enforcement gap (26 December 2026)

Source review found a likely privacy enforcement inconsistency between the member friends-list and member follow-list RPCs:

- `nexo_get_member_friends(uuid,integer,integer)` is explicitly patched in `20261204070906_nexo_profile_lock_privacy_enforcement.sql` to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and reject access when the target profile is locked for the viewer.
- `nexo_get_member_follow_list(uuid,text,integer,integer)`, defined in `20261202085012_nexo_member_follow_list_view.sql`, checks account status, friend-list visibility, friendship/custom audience, reciprocal blocks and per-listed-member field redaction, but the inspected function body does not call the profile-lock helper.
- Exact-name repository search found the follow-list RPC used by `FriendsRepository.loadMemberFollowList`; the profile-lock enforcement migration contains a targeted replacement for the friends-list RPC but no equivalent follow-list replacement.

**Potential impact:** a viewer who should be denied access to a locked member's profile may still obtain the target's follower/following list when the separate friend-list visibility setting permits it. This is a source-level authorization gap candidate; no live request or two-account runtime test has demonstrated exposure. The product contract must confirm whether profile lock is intended to cover follow lists (the adjacent friends-list patch strongly suggests it is).

**Remediation direction (not applied):** after migration baseline reconciliation, add a forward-only replacement of `nexo_get_member_follow_list` that applies the same profile-lock gate immediately after validating that the target profile exists and before returning any relationship rows. Preserve its existing public RPC signature, pagination, audience checks, reciprocal-block checks, and field-level redaction. Validate both `followers` and `following` list types for locked/unlocked profiles, accepted/unaccepted friendship, custom audience, reciprocal blocks, inactive accounts and self-access behavior. Do not edit the historical migration or apply a production change.

**Evidence boundary:** migration and Android caller source inspection plus exact-name repository search only. No Python suite, PostgreSQL runtime, PostgREST request or synthetic two-account test was executed. Milestone remains OPEN.


## Member follow-list profile-lock gap — disposable PostgreSQL reproduction (26 December 2026)

The existing non-production Supabase project `NEXO-Isolated-DB-Validation` (PostgreSQL 17.12, Mumbai) was checked before execution. Its public schema had no NEXO application tables or follow-list RPC, so the test did not modify or rely on an existing application schema.

A transaction-scoped, schema-isolated fixture was created with synthetic viewer A, locked target B and listed member C. It used the source-derived profile-lock helper and a faithful schema-qualified copy of the current follow-list RPC definition from `20261202085012_nexo_member_follow_list_view.sql`. The real `auth.uid()` function was driven by a synthetic request claim. The SQL transaction ended in ROLLBACK.

**Observed PostgreSQL result:** the lock helper returned `true` for non-friend A viewing locked B, but the current follow-list RPC returned C for both `followers` and `following` when B's independent `friend_list_visibility` was `public`. An eligible A-B friendship made the lock helper return `false` and preserved access. An A-B block caused the RPC to reject access. No assertion raised an exception.

Post-run catalog verification confirmed the temporary schema was absent, the public schema still had zero application tables, and `public.profiles` remained absent. This is actual PostgreSQL 17.12 execution evidence for the source-derived function in an isolated synthetic schema. It is **not** a full migration replay, proof of the deployed production function, or PostgREST/API integration test.

**Conclusion:** the suspected source-level gap is now reproduced at the PostgreSQL function-logic level. Keep remediation gated on authoritative baseline reconciliation and full ordered disposable replay. The next acceptance step is a reusable fixture covering friends/follow list parity, public/friends/custom audiences, both list directions, inactive targets, reciprocal blocks, listed-user field redaction and cleanup. Do not apply a production migration or change production data.


### 26 December 2026 — Forward-only follow-list profile-lock candidate validated in isolation

- Added tracked candidate migration `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`. It patches the existing `nexo_get_member_follow_list(uuid,text,integer,integer)` definition at the active-target validation boundary to call `nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)` and raise the existing generic unavailable error when the locked profile is not viewable.
- The candidate preserves the RPC signature/return shape, pagination, friend-list visibility and custom-audience rules, reciprocal-block checks, listed-user field redaction, SECURITY DEFINER/search_path attributes and existing ACLs by using `CREATE OR REPLACE` through `pg_get_functiondef`. It fails closed if the expected source anchor is absent and safely no-ops if the gate is already present.
- Updated the reusable follow-list assertions: locked non-friends must be denied for both followers and following; eligible friends retain access. The other audience, block, inactive-target and redaction assertions remain in place.
- **Disposable PostgreSQL 17.12 runtime:** executed the fixture, original function migration, candidate migration twice, catalog/ACL assertions, and complete follow-list acceptance block in one transaction-scoped schema. All completed without exception; the second migration application verified idempotent no-op behavior. Catalog checks confirmed the helper gate exists, authenticated EXECUTE remains granted, and anon EXECUTE remains denied. Explicit ROLLBACK completed.
- **Scope limits:** the test used schema-qualified adaptation because the disposable Supabase project already owns its `auth` schema; the reusable fixture still needs a native fresh-PostgreSQL runner path and CI execution. This is focused SQL runtime evidence, not authoritative full migration replay, PostgREST/Auth integration, or production deployed-state evidence. The candidate is tracked source only; it has not been applied to production or added to any migration ledger.
- **Safety:** no production DB/live data, migration ledger, ACL, quota/billing, APK, release or branch was changed. Isolated Database Validation and Migration Readiness remains OPEN.


## Migration-level prerequisite closure and remaining untraced edges (26 December 2026)

The linked migration-by-migration platform prerequisite matrix now overlays the lexical inventory with the migration-specific effective dependencies established by this semantic review. It explicitly classifies the four tracked-only candidates and the forward-only MFA hardening source, and separates PostgreSQL fixture coverage from Auth, PostgREST, Storage, Realtime and scheduled-worker requirements.

### Final-state replacement rules for replay

- Resolve the last definition of each replaced function and the last policy/trigger binding after all applicable migrations. In particular: the story helper's internal revoke is later reversed by the story-visibility grant migration; the friend-accept push implementation is corrected by the push-block guard; the per-session migration replaces the original MFA pre-request hook; and the MFA hardening candidate moves the final helper/hook to private.
- Treat push queue persistence, Vault lookup, pg_net enqueue, scheduled worker execution and external delivery as distinct gates. The friend/group candidate inherits Vault/pg_net requirements through the shared enqueue helper even though those platform tokens are absent from the candidate file itself.
- Treat Storage object metadata/policy evaluation as distinct from ordinary PostgreSQL tables. A synthetic storage.objects row can test predicate logic but cannot prove Storage API ownership or signed URL behavior.
- Treat Realtime publication membership, SQL authorization and actual authenticated channel delivery as separate gates; PostgREST request success is not a substitute for Realtime authorization.
- Treat auth.uid()/claim shims as SQL fixture support only. They do not validate signed JWT trust, Auth factor/session lifecycle, PostgREST role mapping or request-hook invocation.

### Residual semantic work

This pass closes the platform prerequisite classification for the source edges documented above, but it does not claim every transitive call edge across every migration has been exhaustively proven. The remaining semantic audit must still inspect dynamic SQL, all policy-to-function references, all trigger bindings after replacement, extension ownership/configuration, schema exposure, function ACLs and later migration replacements. Any untraced call edge remains unverified rather than being classified as independent.

No migration was reordered, no tracked-only source was inserted into the ledger, no SQL was applied to production, and no runtime gate was inferred from static inspection. The milestone remains OPEN.
