# Migration-by-migration Auth, Storage and platform dependency matrix

**Prepared:** 26 December 2026  
**Branch:** `main`  
**Scope:** all 115 tracked SQL migration files in the current repository tree. The live-ledger reconciliation remains 112 mapped identities plus three held tracked-only candidates.  
**Evidence level:** complete tracked-source inventory and focused source inspection, supplemented by a read-only catalog preflight on the disposable Supabase project documented below. This matrix is not a SQL parse, migration replay, end-to-end platform test, or deployment assertion.

## How to read this matrix

- `Auth identity` means the migration calls `auth.uid()`; a valid test must set request claims and verify behavior, not merely create the function.
- `Auth user relation` means the migration references `auth.users` (usually as a foreign-key target); this needs an Auth-compatible relation and referential behavior.
- `Auth JWT/MFA/session catalog` means the migration reads JWT claims and/or Auth-owned MFA/session relations.
- `Storage platform` means it uses Storage schema objects, helpers, bucket metadata, or object metadata. The sub-tags identify the specific references found.
- `Realtime`, `Vault`, `net.http_post`, `service_role`, and `PostgREST` identify additional platform dependencies. Vault/HTTP fixtures in the friend/group test are deliberately inert offline shims, not real service integrations.
- A row with no marker means only that the targeted search terms did not surface a direct dependency. It does **not** prove that the migration is standalone: it may depend on earlier NEXO tables, roles, extensions, triggers, RLS state, PostgREST, or platform behavior indirectly.

## Complete tracked migration matrix

| Migration file (canonical filename) | Direct Auth / Storage / platform dependencies found |
|---|---|
| `20261201102602_nexo_posts_comments_read.sql` | Auth identity (`auth.uid()`) |
| `20261201104220_fix_presence_visibility_public.sql` | Auth identity (`auth.uid()`) |
| `20261201120000_posts_foundation.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261201142448_nexo_disappearing_messages.sql` | Auth identity (`auth.uid()`) |
| `20261201144350_nexo_block_unblock_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201151722_nexo_message_requests_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201151751_nexo_message_request_display_details.sql` | Auth identity (`auth.uid()`) |
| `20261201152609_nexo_restrict_member_foundation.sql` | Auth identity (`auth.uid()`) |
| `20261201153619_nexo_restrict_message_request_enforcement.sql` | Auth identity (`auth.uid()`) |
| `20261201153712_nexo_restrict_accepted_request_messaging.sql` | Auth identity (`auth.uid()`) |
| `20261201160600_nexo_posts_media_attachments.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261201161343_nexo_posts_media_limit_ten.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261201162051_nexo_messaging_inbox_controls.sql` | Auth identity (`auth.uid()`) |
| `20261201162654_nexo_messaging_inbox_rpc_hardening.sql` | Auth identity (`auth.uid()`) |
| `20261201164809_nexo_discreet_restrict_friend_messaging.sql` | Auth identity (`auth.uid()`) |
| `20261201165725_20261201223000_nexo_discreet_restrict_direct_conversation.sql` | Auth identity (`auth.uid()`) |
| `20261201170824_nexo_message_expiry_cleanup_worker.sql` | Auth identity (`auth.uid()`); Vault; `net.http_post`; `service_role` |
| `20261201170949_nexo_message_expiry_lookup_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261201175904_nexo_messaging_inbox_summaries.sql` | Auth identity (`auth.uid()`) |
| `20261201181112_nexo_message_gif_mime_support.sql` | Storage platform; `storage.objects` |
| `20261201181149_nexo_message_gif_storage_mime_support.sql` | Storage platform; `storage.buckets` |
| `20261202000333_nexo_posts_unregistered_media_cleanup.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202030807_nexo_posts_update_rpc.sql` | Auth identity (`auth.uid()`) |
| `20261202033109_nexo_audio_video_calls.sql` | Auth identity (`auth.uid()`); Realtime publication/authorization |
| `20261202051440_nexo_incoming_call_push_notifications.sql` | Auth identity (`auth.uid()`) |
| `20261202052806_nexo_call_lifecycle_reliability.sql` | `service_role` |
| `20261202054049_nexo_call_expiry_tracks_historical_join.sql` | `service_role` |
| `20261202055708_nexo_call_participant_leave_finalize.sql` | `service_role` |
| `20261202062555_nexo_call_atomic_lifecycle_transitions.sql` | `service_role` |
| `20261202062732_nexo_call_transition_preserve_historical_join.sql` | `service_role` |
| `20261202064310_nexo_call_provider_cleanup_queue.sql` | Realtime publication/authorization; Vault; `net.http_post`; `service_role` |
| `20261202071000_nexo_posts_comment_management.sql` | Auth identity (`auth.uid()`) |
| `20261202072548_nexo_read_receipt_privacy.sql` | Auth identity (`auth.uid()`) |
| `20261202073401_nexo_chat_theme_preferences.sql` | Auth identity (`auth.uid()`) |
| `20261202075035_nexo_conversation_shared_albums.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202075259_nexo_album_remove_item_nonnull_result.sql` | Auth identity (`auth.uid()`) |
| `20261202075328_nexo_album_register_existing_uploaded_object.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects`; `storage.foldername()` |
| `20261202075544_nexo_drop_album_delete_until_storage_cleanup.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202081915_nexo_custom_friend_list_audience.sql` | Auth identity (`auth.uid()`) |
| `20261202084009_nexo_member_friend_list_view.sql` | Auth identity (`auth.uid()`) |
| `20261202085012_nexo_member_follow_list_view.sql` | Auth identity (`auth.uid()`) |
| `20261202094050_nexo_messaging_upload_limit_50mb.sql` | Storage platform; `storage.buckets` |
| `20261202094527_nexo_stories_foundation.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; Vault; `net.http_post`; `service_role` |
| `20261202094627_nexo_stories_retention_soft_delete.sql` | Auth identity (`auth.uid()`) |
| `20261202094941_nexo_stories_internal_visibility_helper.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202102802_nexo_contact_qr_discovery.sql` | Auth identity (`auth.uid()`) |
| `20261202104816_nexo_broadcast_channels.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.foldername()` |
| `20261202105228_nexo_broadcast_channel_realtime_privacy.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261202183738_nexo_app_wide_diagnostic_audit.sql` | Auth identity (`auth.uid()`) |
| `20261202183938_nexo_diagnostic_audit_actor_time_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203025712_nexo_in_app_notification_center.sql` | Auth identity (`auth.uid()`); Realtime publication/authorization |
| `20261203030446_nexo_notification_audit_trigger.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203030816_nexo_notification_push_block_guard.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203034316_20261203060000_nexo_notification_remaining_features.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203035754_nexo_notification_trigger_priority_casts.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203043614_nexo_public_app_update_bucket.sql` | Storage platform; `storage.buckets` |
| `20261203055617_nexo_notification_integer_priority_compatibility.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203064624_nexo_push_event_driven_dispatch.sql` | Vault; `net.http_post`; `service_role` |
| `20261203065305_nexo_social_notification_inbox_backfill.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203071626_nexo_system_announcement_priority_compatibility.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203075107_nexo_notification_unread_controls.sql` | Auth identity (`auth.uid()`) |
| `20261203080308_nexo_mentions_birthdays_story_notifications.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261203111549_nexo_profile_timeline_and_my_counts.sql` | Auth identity (`auth.uid()`) |
| `20261203114150_nexo_social_feed_and_profile_media_20261203123000.sql` | Auth identity (`auth.uid()`) |
| `20261203164215_nexo_post_shares.sql` | Auth identity (`auth.uid()`) |
| `20261203164635_nexo_feed_reposts.sql` | Auth identity (`auth.uid()`) |
| `20261203165034_nexo_repost_interaction_authorization.sql` | Auth identity (`auth.uid()`) |
| `20261203170106_nexo_profile_photo_albums.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261203170656_nexo_profile_album_item_limit.sql` | Auth identity (`auth.uid()`); Storage platform; `storage.objects` |
| `20261203172414_nexo_profile_featured_items.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203172739_nexo_profile_featured_order_compaction.sql` | Auth identity (`auth.uid()`) |
| `20261203172856_nexo_profile_featured_order_by_fix.sql` | Auth identity (`auth.uid()`) |
| `20261203174256_nexo_short_video_feed_and_content_reports.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203175111_nexo_content_report_audit_fk_fix.sql` | Auth identity (`auth.uid()`) |
| `20261203180703_nexo_transparent_for_you_recommendations.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181117_nexo_feed_preferences_favorites.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261203181300_nexo_recommended_feed_rpc_grants_hardening.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181336_nexo_recommended_feed_base_rpc_private.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203181403_nexo_feed_preferences_reset.sql` | Auth identity (`auth.uid()`) |
| `20261203181528_nexo_feed_preferences_apply_all_scopes.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203182102_nexo_posts_get_feed_favorites.sql` | Auth identity (`auth.uid()`) |
| `20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261203185601_nexo_feed_preferences_filtered_pagination.sql` | Auth identity (`auth.uid()`) |
| `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` | Auth identity (`auth.uid()`); Auth JWT/MFA/session catalog; Storage platform; `storage.objects`; `service_role`; PostgREST `authenticator` / `pgrst.db_pre_request` |
| `20261204064551_nexo_mfa_realtime_enforcement.sql` | Realtime publication/authorization |
| `20261204064855_nexo_security_devices_and_alerts.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261204064945_nexo_security_event_access.sql` | Auth identity (`auth.uid()`) |
| `20261204065511_nexo_per_session_management_and_revocation.sql` | Auth identity (`auth.uid()`); Auth JWT/MFA/session catalog |
| `20261204070906_nexo_profile_lock_privacy_enforcement.sql` | Auth identity (`auth.uid()`); `service_role`; Storage platform (generic schema reference) |
| `20261204074458_nexo_profile_pinned_posts.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261204074658_nexo_profile_reels.sql` | Auth identity (`auth.uid()`) |
| `20261204074916_nexo_security_function_execute_hardening.sql` | `service_role` |
| `20261205095850_nexo_profile_timeline_lock_enforcement.sql` | Auth identity (`auth.uid()`) |
| `20261205100949_nexo_post_background_styles.sql` | Auth identity (`auth.uid()`) |
| `20261205101554_nexo_nested_post_comment_replies.sql` | Auth identity (`auth.uid()`) |
| `20261205101657_nexo_comment_reply_visibility_guard.sql` | Auth identity (`auth.uid()`) |
| `20261205115834_20261205150000_nexo_post_comment_reactions.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261205120116_20261205151000_nexo_comment_reaction_lifecycle_hardening.sql` | Auth identity (`auth.uid()`) |
| `20261205120435_20261205152000_nexo_post_comment_media.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`); Storage platform; `storage.objects`; `storage.buckets`; `storage.foldername()` |
| `20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql` | Storage platform; `storage.objects`; `service_role` |
| `20261205121209_20261205154000_nexo_comment_cursor_and_reporting.sql` | Auth identity (`auth.uid()`) |
| `20261205121237_20261205155000_nexo_comment_report_withdrawal.sql` | Auth identity (`auth.uid()`) |
| `20261205122248_20261205160000_nexo_story_post_shares.sql` | Auth identity (`auth.uid()`) |
| `20261205122651_20261205161000_nexo_story_visibility_grants.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205123009_20261205170000_nexo_feed_cursor_pagination.sql` | Auth identity (`auth.uid()`) |
| `20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql` | Auth identity (`auth.uid()`) |
| `20261205123349_20261205172000_nexo_feed_cursor_index.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205124926_20261205180000_nexo_story_reactions_replies.sql` | Auth identity (`auth.uid()`); Auth user relation (`auth.users`) |
| `20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql` | Auth identity (`auth.uid()`) |
| `20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261205125339_20261205182000_nexo_story_owner_viewer_list.sql` | Auth identity (`auth.uid()`) |
| `20261206034241_nexo_messaging_idempotent_text_send.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261206035038_nexo_messaging_idempotent_text_send_contract_fix.sql` | Auth identity (`auth.uid()`); `service_role` |
| `20261207090000_nexo_friend_request_group_invitation_push.sql` | No direct Auth/Storage/platform marker surfaced in targeted source searches |
| `20261221100000_nexo_legacy_feed_privacy_hardening.sql` | Auth identity (`auth.uid()`) |

## Cross-cutting platform contract

### Auth

1. `auth.uid()` is present in 83 migration files. The legacy-feed focused fixture provides only a synthetic claim-backed implementation reading `request.jwt.claim.sub`. It can support that test's narrowly defined caller identity cases; it does not emulate Supabase JWT verification, refresh/session lifecycle, MFA, Auth triggers, Auth grants, or the Auth service.
2. `auth.users` appears in 14 migration files. A faithful foreign-key test requires an isolated Auth-compatible user relation with realistic primary-key and deletion semantics. The current legacy-feed fixture instead links synthetic posts to its own synthetic profiles and does not create `auth.users`.
3. MFA enforcement reads `auth.jwt()` and `auth.mfa_factors`, and configures `authenticator` with `pgrst.db_pre_request`. Per-session management additionally reads/deletes `auth.sessions` and consumes the JWT `session_id` claim. Neither focused fixture models this contract. A genuine isolated Supabase-compatible Auth + PostgREST environment is required to validate MFA and session revocation behavior.
4. Roles `anon`, `authenticated`, `service_role`, and `authenticator` must be distinguished. Creating NOLOGIN role names is enough for some SQL ACL parsing but does not reproduce Supabase role membership, ownership, JWT-to-database-role switching, PostgREST pre-request execution, or service authorization.

### Storage

1. Storage dependencies are spread across posts media, message GIF/upload, story media, conversation albums, broadcast media, public app-update bucket, profile albums, comment media, and MFA policy migrations.
2. The references require more than empty `storage.objects` / `storage.buckets` tables: migrations inspect bucket configuration and object ownership/metadata, use `storage.foldername(text)`, and in some cases rely on Storage RLS/policy execution and object lifecycle semantics.
3. Neither focused fixture provisions Storage schema or a Storage service. The legacy-feed privacy fixture has no media behavior. The friend/group push fixture has no Storage contract. Therefore **no existing focused PostgreSQL fixture validates Storage-dependent migrations**.
4. A real isolated Supabase Storage service backed by its own disposable PostgreSQL schema is needed for end-to-end object policy, upload, ownership, bucket and cleanup acceptance. A synthetic schema-only harness could parse/test selected SQL contracts but must be labelled synthetic and cannot prove Storage API behavior.

### Other platform services

- Realtime-related migrations cover call/realtime publication or authorization concerns. Neither focused fixture starts Realtime or validates publication delivery/authorization end to end.
- Vault and `net.http_post` are referenced by background/push workers. The friend/group fixture deliberately provides an empty Vault table and a local HTTP capture shim, which validates that the tested push-enqueue path remains offline and captures the expected payload. It does not validate Vault secret decryption, pg_net extension behavior, network delivery, FCM, or scheduled worker execution.
- The MFA migration's `NOTIFY pgrst, 'reload config'` and `pgrst.db_pre_request` setting require PostgREST to prove request-hook execution. Plain PostgreSQL can only validate the SQL catalog/role-setting aspects.

## What the two existing focused PostgreSQL fixtures can validate

| Fixture / runner | What it can validate | What it cannot validate |
|---|---|---|
| `ci/postgres/friend_group_push_fixture.sql` + `ci/test_friend_group_push_postgres.py` | The held friend/group push candidate against a deliberately narrow schema; synthetic profiles, blocks, friend requests, group invitations, notification inbox and device/queue tables; trigger replacement; idempotent enqueue behavior; role ACLs represented in the fixture; no-secret Vault stub; local `net.http_post` capture; two-account synthetic assertions. | Full migration history; real Auth/JWT/session behavior; Storage; Realtime delivery; Vault decryption; real pg_net/network behavior; PostgREST; actual FCM delivery; production schema equivalence. |
| `ci/postgres/legacy_feed_privacy_fixture.sql` + `ci/test_legacy_feed_privacy_postgres.py` | The held legacy-feed privacy candidate with source-derived visibility/profile-lock helpers; claim-backed synthetic `auth.uid()`; simplified profiles/privacy/friendships/follows/blocks/posts/reactions/comments; audience/block/profile-lock/photo-discovery/compatibility assertions. | Auth users, MFA, JWT signature/claims validation, Auth sessions/revocation, PostgREST hooks, Storage, Realtime, full base schema, full 112-migration replay, production equivalence. |
| `ci/run_isolated_database_validation_native_postgres.sh` | Starts a disposable local PostgreSQL stack (configured to exclude Auth, Realtime, Storage, REST and other services), creates two allowlisted databases, runs the two focused suites, and attempts teardown on success/failure. | It does not itself provision a complete Supabase platform stack; its configured exclusions mean platform dependencies outside the narrow fixtures are not tested. Its lifecycle behavior also remains unverified until actually executed. |

## Validation tier classification

| Tier | Suitable checks | Required environment | Current status |
|---|---|---|---|
| A — Source/static | Migration filename/order inventory; direct dependency tags; ACL/policy/function source contracts; fixture isolation guards; loopback URL validation; no-ledger-write and cleanup source guards. | Repository + Python | Source inspection only for this expanded matrix; do not count as PostgreSQL acceptance. |
| B — Focused synthetic PostgreSQL | Friend/group push candidate; legacy-feed privacy candidate; their narrow assertions and offline capture behavior. | Disposable PostgreSQL 17; current fixture and runner | Existing workflow is configured; latest runs 51895387132 and 51895390787 failed before runner allocation (runner_id=0, steps=[]). No Tier B suite execution evidence. |
| C — Supabase platform integration | Auth user lifecycle, verified JWT claims, role mapping, MFA factors/AAL, session revocation, PostgREST pre-request hook, Storage buckets/objects/policies/path helpers, Realtime publication/auth, Vault and pg_net service semantics. | Disposable Supabase-compatible stack with Auth, REST/PostgREST, Storage, Realtime and required extensions/services enabled; synthetic accounts and empty secrets only | Disposable project created; 28/29 catalog probes present after enabling pg_cron/pg_net and applying the MFA migration-specific platform probe. Auth/PostgREST request flows, Storage API, Realtime delivery, scheduled execution, HTTP delivery and full service semantics remain untested. |
| D — Full migration replay | Authoritative pre-history baseline + all 112 ledger-mapped migrations in exact order + separately scoped forward candidates + catalog/data invariants and rollback/recovery. | Disposable full Supabase-compatible environment and authoritative schema baseline | Blocked: authoritative base DDL/provenance remains missing; no full replay bootstrap may be fabricated. |

## Execution order and gates

1. Keep the two existing focused suites as Tier B acceptance tests. When a runner becomes available, execute both on fresh isolated databases and capture logs plus successful/failed teardown evidence.
2. Build an isolated Supabase-compatible Tier C environment. Verify platform objects before migration execution: Auth schemas/tables/functions/roles, PostgREST role switching and pre-request hook, Storage schemas/helpers/buckets/objects, Realtime publication, Vault and pg_net. Do not use production credentials or data.
3. Add dedicated Tier C tests for Auth users/JWT/MFA/session behavior, Storage upload/object ownership/policy/delete behavior, Realtime publication/authorization, and worker integration with local-only HTTP capture.
4. Do not claim Tier D until an authoritative pre-history schema baseline is recovered from an approved existing artifact and the exact ordered replay succeeds. The tracked-only posts foundation and two forward candidates must retain their separately documented provenance/status. Never fabricate a live migration-ledger row.

## Verification boundary

This document was compiled from the complete 115-file GitHub migration tree and targeted repository code-search results, plus inspection of both focused SQL fixtures, their Python runners, the native isolated runner, the isolated workflow, and the MFA/session migrations. Search-hit tags are evidence of direct references; they are not a SQL AST dependency analysis and cannot prove that untagged files have no transitive platform dependencies.

A disposable Supabase PostgreSQL 17.12.0.012 catalog query was executed successfully (29 probes: 20 present, 9 absent). No SQL parser, migration replay, Python integration suite, teardown test, Auth/PostgREST request flow, Storage API test, Realtime delivery test, cron/pg_net execution, production DB access, or production export was executed. Keep the milestone OPEN.


### Additional source-search results

The targeted `service_role` search surfaced these 17 migration files: `20261202052806`, `20261202054049`, `20261202055708`, `20261202062555`, `20261202062732`, `20261202064310`, `20261203064624`, `20261203080308`, `20261204064129`, `20261204070906`, `20261204074916`, `20261205120746`, `20261206034241`, `20261206035038`, `20261201170824`, and `20261202094527`. The search result reported 17 matches; the visible result list contained 16 paths, so the seventeenth file is intentionally not guessed here. This illustrates why search-hit totals are not treated as an exhaustive AST-derived inventory.

The broad `storage.` search additionally surfaced `20261204070906_nexo_profile_lock_privacy_enforcement.sql`; it is tagged as a generic Storage platform reference even though it was not in the narrower `storage.objects`, `storage.buckets`, or `storage.foldername` result sets.


## 26 December 2026 — Disposable Supabase platform preflight (runtime evidence)

**Environment:** newly created disposable Supabase project `NEXO-Isolated-DB-Validation`, project ref `bltdihxanlahiqbzquvc`, region `ap-south-1`, PostgreSQL 17.12.0.012, status `ACTIVE_HEALTHY`. The project is separate from the production NEXO project. The following catalog checks were read-only SELECTs; no migrations, schema changes, secrets, synthetic rows, or live user data were applied.

**Result:** 29 catalog probes: 20 available and 9 absent.

| Platform prerequisite | Observed result | Required treatment before replay |
|---|---|---|
| Roles `anon`, `authenticated`, `service_role`, `authenticator` | All present | Use the real Supabase roles. Verify effective role switching/grants through PostgREST; catalog presence alone is insufficient. |
| Auth schema, `auth.users`, `auth.mfa_factors`, `auth.sessions` | Present | Do not synthesize these relations in the Supabase-compatible test. Add synthetic test users/factors/sessions only through an isolated Auth test path; verify JWT claims and session revocation through actual requests. |
| `auth.uid()`, `auth.jwt()`, `auth.role()` | All present | Exercise through real authenticated/anonymous PostgREST requests. A direct SQL session or claim GUC stub is not equivalent to JWT verification and role mapping. |
| Storage schema, `storage.objects`, `storage.buckets`, `storage.foldername(text)` | Present | Keep actual Storage-owned relations/helpers. Use disposable buckets and synthetic objects for policy/upload/ownership/delete tests; do not create fake replacement tables over the platform schema. |
| Realtime schema and `supabase_realtime` publication | Present; publication is not configured for all tables | Verify migration-specific publication membership, RLS/authorization and actual Realtime delivery separately. Do not replace the publication with a dummy schema. |
| Vault schema, `vault.decrypted_secrets`, `supabase_vault` extension | Present | Keep test Vault empty. Where worker tests need credentials, use a no-secret stub or synthetic inert values only in a disposable harness; never copy production secrets. |
| `pg_cron`, `cron` schema, `cron.job`, `cron.schedule` | All absent | Try supported extension enablement only in this disposable project. If unavailable, use a documented inert cron shim for DDL/function tests and separately test scheduler semantics; never claim cron execution from a stub. |
| `pg_net`, `net` schema, `net.http_post` | All absent | Try supported extension enablement only in this disposable project. Otherwise use the existing local HTTP-capture shim for offline queue tests; test actual pg_net delivery separately in a compatible environment. |
| PostgREST current pre-request setting and authenticator role-level `pgrst.db_pre_request` | Both absent | Configure only on disposable PostgREST-compatible runtime, then verify the hook runs for authenticated requests. A catalog-only role setting or direct function call is not an end-to-end substitute. |

The `authenticator` role has baseline settings for statement/lock timeout and preload libraries, but no `pgrst.db_pre_request` entry. The Realtime publication exists with `puballtables=false`. The Vault schema/relation and extension exist, but this probe did not inspect secret values and no secret was inserted by this work.

**Migration groups affected:** Auth identity is widespread (83 direct `auth.uid()` source hits); Auth user foreign keys occur in 14 files; MFA/AAL enforcement is in `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql`; session lifecycle/revocation is in `20261204065511_nexo_per_session_management_and_revocation.sql). Storage dependencies span posts/media, messages, stories, albums, broadcast, profile and comment-media migrations. Realtime publication/authorization dependencies include call and notification migrations. Cron scheduling occurs in `20261201170824`, `20261202052806`, `20261202064310`, `20261202094527`, and `20261203080308`. Vault/HTTP worker dependencies include the message-expiry, story, call-cleanup and push-dispatch migration paths. The per-file table above remains the source inventory; these groupings are a runtime prerequisite map, not a complete SQL AST dependency graph.

**Execution boundary:** the expanded SELECT probe was executed against the disposable project's PostgreSQL database and returned the 29 rows above. The repository's psql script includes \\pset client directives, so the same SELECT body was sent through the Supabase SQL execution interface without those client-only directives. No Python regression suite, focused fixture, migration replay, rollback, cleanup lifecycle, PostgREST request, Auth API flow, Storage upload, Realtime delivery, cron job, or pg_net request has yet been executed. Do not mark the milestone complete.


## 26 December 2026 — Disposable extension enablement follow-up

- Read-only `pg_available_extensions` inspection showed `pg_cron` 1.6.4 and `pg_net` 0.20.4 were available to the disposable project but not installed.
- Installed both extensions only in `NEXO-Isolated-DB-Validation` using the disposable migration `enable_isolated_pg_cron_and_pg_net`. Supabase reported success.
- Follow-up catalog verification confirmed `cron` and `net` schemas, `cron.job`, `cron.schedule(text,text,text)`, `cron.unschedule`, `net.http_request_queue`, and `net.http_post`. The expanded preflight now reports **27/29 probes available**; the only missing probes are the current-session PostgREST setting and the authenticator role-level `pgrst.db_pre_request` configuration.
- No cron job was scheduled and no HTTP request was dispatched. No NEXO application migration was replayed. No production resource was touched.


## 26 December 2026 — pg_net schema placement and advisor recheck

- The first isolated `pg_net` installation registered the non-relocatable extension in `public`, and the Supabase issue scan surfaced one `extension_in_public` warning.
- Before correction, read-only checks confirmed both `net.http_request_queue` and `net._http_response` were empty. No project migration depended on pg_net yet and no worker requests had been submitted.
- Following current Supabase guidance, dropped and recreated `pg_net` with `SCHEMA extensions`. Verification confirmed `pg_net` 0.20.4 is registered in `extensions`, while its API remains in the `net` schema. `pg_cron` 1.6.4 and `supabase_vault` 0.3.2 remain installed.
- Re-ran the targeted catalog check: pg_cron, pg_net, `cron.job`, `cron.schedule`, and `net.http_post` are present; the authenticator `pgrst.db_pre_request` role setting remains absent.
- Re-ran Supabase project issues after the correction: **zero findings**; security, performance and health checks each report complete.
- No cron jobs or HTTP requests were started. The operation changed only the disposable project's extension registration. Production NEXO remains untouched.


## 26 December 2026 — MFA/PostgREST migration-specific platform probe

- Applied the exact tracked migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` to the disposable project under the isolated test migration name `isolated_mfa_pre_request_platform_probe`. Supabase reported success.
- Read-only catalog verification confirmed `authenticator` now has `pgrst.db_pre_request=public.nexo_mfa_pre_request`; the restrictive `storage.objects` policy `nexo_require_aal2_for_enrolled_users` exists for `authenticated`; both NEXO MFA functions exist as SECURITY DEFINER functions with empty search_path.
- The platform pre-request role-setting probe is now present. The current-session `current_setting('pgrst.db_pre_request')` probe remains absent because the catalog query runs as the administrative database session, not as the PostgREST authenticator role. Overall: **28/29 probes available**, with that session-scoped probe not applicable to the administrative connection.
- A post-migration Supabase issue scan returned three warning findings: direct RPC execution of `public.nexo_mfa_pre_request()` by anon/authenticated and `public.nexo_mfa_access_allowed()` by authenticated. These are produced by the tracked migration's grants. They require a security/API exposure review; this validation did not modify the source migration or revoke grants because the hook and RLS policy depend on the intended execution context.
- **Boundary:** successful DDL/catalog compatibility only. No signed Auth JWT was sent through PostgREST, no MFA factor was enrolled, no request-hook execution or session enforcement was tested end-to-end, and no Storage upload or Realtime delivery was attempted. This isolated migration probe is not full ordered replay.


## 26 December 2026 — Focused PostgreSQL workflow recheck

- The two isolated database workflow runs triggered by the preflight source changes, `51895387132` and `51895390787`, both failed before runner allocation. Both job records report `runner_id=0`, empty runner name and `steps=[]`.
- No Python source guard, shell runner, PostgreSQL service, fixture, or acceptance assertion executed in either run. These results confirm the GitHub-hosted runner allocation blocker persists; they are not test failures.
- The Supabase disposable project is not a safe substitute for Tier B focused fixtures: the fixtures intentionally create synthetic `auth.uid()` and HTTP capture objects, while a genuine Supabase project owns the Auth, Vault and net schemas. The Python runners also explicitly reject non-loopback database URLs. Do not bypass those safety boundaries.
- Tier B friend/group and legacy-feed PostgreSQL acceptance remain unexecuted. Tier C catalog and the isolated MFA DDL probe have actual PostgreSQL evidence, but no Auth/PostgREST request or Storage/Realtime service flow was tested.


## 26 December 2026 — MFA internal-function exposure hardening

### Root cause

The tracked MFA migration placed two `SECURITY DEFINER` functions in the exposed `public` schema:

- `nexo_mfa_pre_request()` must be executable by `anon`, `authenticated`, and `service_role` so PostgREST can run the hook under request roles.
- `nexo_mfa_access_allowed()` must be executable by `authenticated` and `service_role` because the restrictive RLS policies invoke it.

Their direct grants were intentional for those execution contexts, but keeping them in `public` also exposed them as direct RPC endpoints. Supabase's security advisor correctly flagged one anonymous and two authenticated SECURITY DEFINER RPC surfaces.

### Forward-only correction

Added `supabase/migrations/20261226100000_nexo_mfa_internal_function_hardening.sql`. It:

- Creates/restricts the `private` schema and grants only the schema usage required by request/RLS roles.
- Moves both existing functions from `public` to `private` without changing their function bodies or SECURITY DEFINER/search_path properties.
- Restricts `nexo_mfa_access_allowed()` execution to authenticated/service_role.
- Keeps `nexo_mfa_pre_request()` executable by anon/authenticated/service_role for internal PostgREST pre-request invocation.
- Repoints the existing NEXO restrictive MFA policies (including Storage objects) to the private helper.
- Changes the authenticator setting to `private.nexo_mfa_pre_request` and reloads PostgREST configuration.

The historical migration `20261204064129_nexo_mfa_totp_and_aal_enforcement.sql` was not modified.

### Disposable-project execution evidence

Applied the exact new migration to `NEXO-Isolated-DB-Validation`; Supabase returned success. Follow-up PostgreSQL catalog and role checks verified:

- Both functions now reside in `private`, remain SECURITY DEFINER with owner `postgres`, and retain empty search_path.
- `anon` no longer has EXECUTE on the policy helper; authenticated/service_role retain it.
- The pre-request function remains executable by anon/authenticated/service_role.
- `authenticator` now points to `private.nexo_mfa_pre_request`.
- The Storage restrictive MFA policy now calls `private.nexo_mfa_access_allowed()`.
- Direct SQL role-context smoke calls to the pre-request function as anon and authenticated both returned normally; the policy helper returned `true` for a session without a user identity, as designed.

The Supabase security issue scan now returns **zero security findings** with the security check complete.

### Remaining verification limits

This is DDL, ACL, policy-catalog and SQL role-context evidence, not an end-to-end API proof. No signed JWT was sent through PostgREST; no actual API request verified that the private-schema pre-request hook runs after configuration reload. No synthetic Auth user/factor was enrolled, so the AAL2 rejection path remains untested. Storage upload and Realtime behavior remain untested. No production project was accessed or changed.


## 26 December 2026 — CI runner allocation recheck after MFA hardening

- Push-triggered runs for the new migration both failed before runner allocation:
  - Isolated DB validation: `51896178889`
  - Friend/group PostgreSQL integration: `51896178902`
- Both job records show `runner_id=0`, an empty runner name and `steps=[]`. No Python tests, psql runner, fixture, or PostgreSQL service ran.
- The successful disposable Supabase migration/catalog/ACL checks are independent database evidence; they do not substitute for the blocked focused CI suites or signed-JWT PostgREST verification.
