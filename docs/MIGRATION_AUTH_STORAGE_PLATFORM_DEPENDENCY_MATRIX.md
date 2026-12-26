# Migration-by-Migration Auth, Storage and Platform Dependency Matrix

**Status: SOURCE-LEVEL PLATFORM PREREQUISITE CLASSIFICATION COMPLETE TO THE EVIDENCE BELOW — exhaustive transitive graph and runtime compatibility remain OPEN.**

Inventory at this checkpoint: 117 tracked SQL sources comprising 112 live-ledger-mapped identities, four tracked-only candidates, and one forward-only MFA hardening source. The original direct-token table covers the 112 mapped identities plus the MFA hardening source; the four candidate sources are classified in the overlay below. Negative findings do not rule out indirect dependencies.

## Related semantic review

- [Semantic Auth, Storage and Platform Dependency Review](docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md): selected indirect function, policy, trigger and scheduled-job dependency chains; partial source-level analysis only.

## Classification

- Auth users / uid / jwt / MFA / sessions: direct source references.
- Storage objects / buckets / helpers: direct references to Storage relations or helper functions.
- Realtime: direct Realtime publication/schema integration references.
- Vault / Cron / pg_net: direct references to platform extension schemas/functions.
- PostgREST hook: direct pgrst.db_pre_request configuration.
- A dash means the token was not found in the inspected source text; it does not rule out indirect dependency through a called function, trigger, policy, or later migration.

## Per-migration direct-source matrix

| Tracked migration file | Auth users | Auth uid | Auth JWT / MFA / sessions | Storage objects | Storage buckets / helpers | Realtime | Vault | Cron | pg_net | PostgREST hook |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 20261201160600_nexo_posts_media_attachments.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261201161343_nexo_posts_media_limit_ten.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202075035_nexo_conversation_shared_albums.sql | Yes | Yes | — | Yes | Helper | — | — | — | — | — |
| 20261202075328_nexo_album_register_existing_uploaded_object.sql | — | Yes | — | Yes | Helper | — | — | — | — | — |
| 20261202094050_nexo_messaging_upload_limit_50mb.sql | — | — | — | — | Buckets | — | — | — | — | — |
| 20261202094527_nexo_stories_foundation.sql | Yes | Yes | — | Yes | Buckets | — | Yes | Yes | Yes | — |
| 20261202104816_nexo_broadcast_channels.sql | Yes | Yes | — | — | Helper | — | — | — | — | — |
| 20261202105228_nexo_broadcast_channel_realtime_privacy.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203025712_nexo_in_app_notification_center.sql | — | Yes | — | — | — | Yes | — | — | — | — |
| 20261203030446_nexo_notification_audit_trigger.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203030816_nexo_notification_push_block_guard.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203034316_20261203060000_nexo_notification_remaining_features.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203064624_nexo_push_event_driven_dispatch.sql | — | — | — | — | — | — | Yes | — | Yes | — |
| 20261203065305_nexo_social_notification_inbox_backfill.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203075107_nexo_notification_unread_controls.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203080308_nexo_mentions_birthdays_story_notifications.sql | — | Yes | — | — | — | — | — | Yes | — | — |
| 20261203114150_nexo_social_feed_and_profile_media_20261203123000.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203170106_nexo_profile_photo_albums.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql | — | Yes | JWT + MFA | Yes | — | — | — | — | — | Yes |
| 20261204064551_nexo_mfa_realtime_enforcement.sql | — | — | — | — | — | Yes | — | — | — | — |
| 20261204065511_nexo_per_session_management_and_revocation.sql | — | Yes | JWT + MFA + sessions | — | — | — | — | — | — | — |
| 20261205120435_20261205152000_nexo_post_comment_media.sql | Yes | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql | — | — | — | Yes | — | — | — | — | — | — |
| 20261201170824_nexo_message_expiry_cleanup_worker.sql | — | — | — | — | — | — | Yes | Yes | Yes | — |
| 20261202033109_nexo_audio_video_calls.sql | — | Yes | — | — | — | Yes | — | — | — | — |
| 20261202052806_nexo_call_lifecycle_reliability.sql | — | — | — | — | — | — | — | Yes | — | — |
| 20261202064310_nexo_call_provider_cleanup_queue.sql | — | — | — | — | — | — | Yes | Yes | Yes | — |

The table records literal source-token presence, not full SQL dependency semantics. For example, a migration that calls a helper created earlier may rely on Auth or Storage without mentioning the platform object itself.

## Additional per-migration direct-source matrix (remaining 86 files)

Codes are expanded in the column headers; `Yes` records a literal token match in that migration source only. A dash is a negative token scan, not proof of no indirect platform dependency.

| Tracked migration file | Auth users | Auth uid | Auth JWT / MFA / sessions | Storage objects | Storage buckets / helpers | Realtime | Vault | Cron | pg_net | PostgREST hook |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 20261201102602_nexo_posts_comments_read.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201104220_fix_presence_visibility_public.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201142448_nexo_disappearing_messages.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201144350_nexo_block_unblock_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201151722_nexo_message_requests_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201151751_nexo_message_request_display_details.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201152609_nexo_restrict_member_foundation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201153619_nexo_restrict_message_request_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201153712_nexo_restrict_accepted_request_messaging.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201162051_nexo_messaging_inbox_controls.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201162654_nexo_messaging_inbox_rpc_hardening.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201164809_nexo_discreet_restrict_friend_messaging.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201165725_20261201223000_nexo_discreet_restrict_direct_conversation.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201170949_nexo_message_expiry_lookup_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261201175904_nexo_messaging_inbox_summaries.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261201181112_nexo_message_gif_mime_support.sql | — | Yes | — | Yes | — | — | — | — | — | — |
| 20261201181149_nexo_message_gif_storage_mime_support.sql | — | — | — | — | Yes | — | — | — | — | — |
| 20261202000333_nexo_posts_unregistered_media_cleanup.sql | — | Yes | — | Yes | Yes | — | — | — | — | — |
| 20261202030807_nexo_posts_update_rpc.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202051440_nexo_incoming_call_push_notifications.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202054049_nexo_call_expiry_tracks_historical_join.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202055708_nexo_call_participant_leave_finalize.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202062555_nexo_call_atomic_lifecycle_transitions.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202062732_nexo_call_transition_preserve_historical_join.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202071000_nexo_posts_comment_management.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202072548_nexo_read_receipt_privacy.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202073401_nexo_chat_theme_preferences.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202075259_nexo_album_remove_item_nonnull_result.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202075544_nexo_drop_album_delete_until_storage_cleanup.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202081915_nexo_custom_friend_list_audience.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202084009_nexo_member_friend_list_view.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202085012_nexo_member_follow_list_view.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202094627_nexo_stories_retention_soft_delete.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202094941_nexo_stories_internal_visibility_helper.sql | — | — | — | — | — | — | — | — | — | — |
| 20261202102802_nexo_contact_qr_discovery.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202183738_nexo_app_wide_diagnostic_audit.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261202183938_nexo_diagnostic_audit_actor_time_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203035754_nexo_notification_trigger_priority_casts.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203043614_nexo_public_app_update_bucket.sql | — | — | — | — | Yes | — | — | — | — | — |
| 20261203055617_nexo_notification_integer_priority_compatibility.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203071626_nexo_system_announcement_priority_compatibility.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203111549_nexo_profile_timeline_and_my_counts.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203164215_nexo_post_shares.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203164635_nexo_feed_reposts.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203165034_nexo_repost_interaction_authorization.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203170656_nexo_profile_album_item_limit.sql | — | Yes | — | Yes | — | — | — | — | — | — |
| 20261203172414_nexo_profile_featured_items.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203172739_nexo_profile_featured_order_compaction.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203172856_nexo_profile_featured_order_by_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203174256_nexo_short_video_feed_and_content_reports.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203175111_nexo_content_report_audit_fk_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203180703_nexo_transparent_for_you_recommendations.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203181117_nexo_feed_preferences_favorites.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261203181300_nexo_recommended_feed_rpc_grants_hardening.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203181336_nexo_recommended_feed_base_rpc_private.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203181403_nexo_feed_preferences_reset.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203181528_nexo_feed_preferences_apply_all_scopes.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203182102_nexo_posts_get_feed_favorites.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql | — | — | — | — | — | — | — | — | — | — |
| 20261203185601_nexo_feed_preferences_filtered_pagination.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204064855_nexo_security_devices_and_alerts.sql | Yes | Yes | Yes | — | — | — | — | — | — | — |
| 20261204064945_nexo_security_event_access.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204070906_nexo_profile_lock_privacy_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204074458_nexo_profile_pinned_posts.sql | Yes | Yes | Yes | — | — | — | — | — | — | — |
| 20261204074658_nexo_profile_reels.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261204074916_nexo_security_function_execute_hardening.sql | — | — | Yes | — | — | — | — | — | — | — |
| 20261205095850_nexo_profile_timeline_lock_enforcement.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205100949_nexo_post_background_styles.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205101554_nexo_nested_post_comment_replies.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205101657_nexo_comment_reply_visibility_guard.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205115834_20261205150000_nexo_post_comment_reactions.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261205120116_20261205151000_nexo_comment_reaction_lifecycle_hardening.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205121209_20261205154000_nexo_comment_cursor_and_reporting.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205121237_20261205155000_nexo_comment_report_withdrawal.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205122248_20261205160000_nexo_story_post_shares.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205122651_20261205161000_nexo_story_visibility_grants.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205123009_20261205170000_nexo_feed_cursor_pagination.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205123234_20261205171000_nexo_feed_cursor_ranking_snapshot.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205123349_20261205172000_nexo_feed_cursor_index.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205124926_20261205180000_nexo_story_reactions_replies.sql | Yes | Yes | — | — | — | — | — | — | — | — |
| 20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql | — | — | — | — | — | — | — | — | — | — |
| 20261205125339_20261205182000_nexo_story_owner_viewer_list.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261206034241_nexo_messaging_idempotent_text_send.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261206035038_nexo_messaging_idempotent_text_send_contract_fix.sql | — | Yes | — | — | — | — | — | — | — | — |
| 20261226100000_nexo_mfa_internal_function_hardening.sql | — | — | Yes | Yes | — | — | — | — | — | Yes |

## Platform dependency contract and validation boundary

| Platform surface | Minimum genuine dependency | Focused PostgreSQL fixtures can validate | Requires Supabase-compatible disposable platform |
|---|---|---|---|
| Auth identity | Real auth.users, signed JWT verification, auth.uid(), role claims | Claim-shim logic and isolated authorization predicates only | Signup/sign-in, signed JWT, role mapping, token expiry/revocation, session identity |
| MFA / AAL | Auth factor/session records, auth.jwt(), actual AAL claims, PostgREST pre-request hook | SQL policy/helper logic and ACLs | Factor enrol/verify, AAL1 rejection, AAL2 acceptance, hook invocation over Data API |
| Storage | Real Storage service, storage.objects, storage.buckets, path helpers, ownership metadata | Synthetic metadata/policy logic only | Bucket operations, signed upload/download, ownership, RLS enforcement, delete/orphan cleanup |
| Realtime | Publication membership plus Realtime service authorization/delivery | SQL publication membership or trigger-side row logic where included | Authenticated channel join, private-channel authorization, actual event delivery |
| Vault | Real Vault schema and secret access semantics | Inert secret stubs / absence-of-secret safety checks | Secret retrieval by worker with disposable-only synthetic values |
| Cron | pg_cron catalog and scheduler execution context | Job DDL/catalog and inert schedule assertions | Actual scheduled execution, idempotency and cleanup |
| pg_net / HTTP | pg_net queue/response semantics and network boundary | Local capture or inert queue logic | Controlled HTTP delivery to local capture endpoint; never external production endpoints |
| PostgREST hook | PostgREST configuration, authenticator role config and actual API request | Direct function call and role ACL checks | Request-path invocation, JWT role context, response behavior and logs |

## Disposable-project evidence

- Separate project NEXO-Isolated-DB-Validation is PostgreSQL 17.12 and was reported ACTIVE_HEALTHY at latest check.
- Catalog preflight confirmed Auth roles and core Auth relations/functions, Storage relations/helpers, Realtime schema/publication, Vault relation/extension, and authenticator role.
- pg_cron 1.6.4 and pg_net 0.20.4 were installed in the disposable project only.
- MFA helper hardening was applied and catalog/ACL/policy checks passed.
- Data API probe to /rest/v1/profiles?select=id&limit=0 returned HTTP 402 with exceed_storage_size_quota. A usable PostgREST response and request-hook execution were not obtained.
- PostgREST logs in the inspected window show service startup/config/schema-cache reloads, including a schema cache with zero relations and three RPCs; they do not show a successful probe request. This is not evidence that the quota restriction cleared.
- No synthetic Auth identity/factor, signed JWT, Storage object, Realtime client, Vault secret, cron job, or external HTTP delivery was created/tested.

## Gates and remaining work

1. Source coverage: The direct token scan now covers all 112 live-ledger-mapped migration sources plus the forward-only MFA hardening migration. Next, review indirect dependencies through called functions/triggers/policies. This remains a lexical inventory, not a semantic dependency graph.
2. Auth/PostgREST runtime: owner/platform must resolve the disposable project's Data API quota restriction without changing production. Then prove hook invocation by an actual request and test synthetic AAL1/AAL2 identities through Auth.
3. Storage runtime: use only synthetic disposable buckets/objects and Storage API requests.
4. Realtime runtime: verify migration-specific publication membership and real authenticated event delivery.
5. Cron/Vault/pg_net: use inert commands and disposable-only synthetic values; prove scheduler and local-capture delivery without external destinations.
6. PostgreSQL acceptance suites: restore a usable free runner/runtime and execute friend/group and legacy-feed suites, including teardown on success and failure.
7. Full replay: remains blocked by missing authoritative pre-history schema provenance and held posts-foundation candidate. Do not fabricate baseline DDL or migration-ledger rows.

No production database, live data, production secrets, APK build, or release was used. Keep Isolated Database Validation and Migration Readiness OPEN.


## Effective platform prerequisite overlay — 26 December 2026

This overlay resolves the direct-token inventory into migration-level prerequisites where the source call graph has been traced. It distinguishes direct source references, inherited dependencies through functions/policies/triggers, and service behavior that SQL fixtures cannot prove. The direct-source tables above cover the 112 ledger-mapped files plus the forward-only MFA hardening source (113 direct-source rows); this section adds the four tracked-only candidates and the transitive platform edges established by the semantic review.

### Source inventory reconciliation

| Source class | Count | Replay disposition |
|---|---:|---|
| Live-ledger-mapped migration identities | 112 | Historical order only, after baseline provenance is recovered |
| Tracked-only candidates held outside the ledger | 4 | Do not replay as historical migrations or insert ledger rows |
| Forward-only MFA internal-function hardening | 1 | Source candidate; requires ordered disposable replay and API/policy acceptance |
| **Tracked SQL source total** | **117** | Inventory count, not proof that the set is a clean bootstrap |

The four tracked-only candidates are 20261201120000_posts_foundation.sql, 20261207090000_nexo_friend_request_group_invitation_push.sql, 20261221100000_nexo_legacy_feed_privacy_hardening.sql, and 20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql. The MFA hardening file is 20261226100000_nexo_mfa_internal_function_hardening.sql. The three historical candidates remain held for provenance/replay reasons; the follow-list and MFA files are forward-only candidates and are not evidence of production deployment.

### Additional per-source platform classification

| Migration source | Direct platform dependency | Inherited prerequisite / behavior | Focused PostgreSQL can establish | Genuine platform runtime still required |
|---|---|---|---|---|
| 20261201120000_posts_foundation.sql (tracked-only) | auth.users FK; auth.uid() in five RPCs | profiles, friendships, user_follows are pre-history social relations; role grants require Supabase role semantics | Table/function DDL, constraints, RPC logic against explicitly synthetic social/Auth contracts | Auth-managed FK/cascade semantics and signed-JWT identity through PostgREST |
| 20261207090000_nexo_friend_request_group_invitation_push.sql (tracked-only) | No direct platform token in this replacement source | Replaced triggers call the central notification writer and nexo_push_enqueue_to_active_devices(); that helper reads Vault and queues net.http_post through pg_net | Trigger binding, inbox writer acceptance, queue persistence, suppression, deduplication, inert Vault/HTTP boundary | Actual Vault secret retrieval, pg_net request lifecycle and isolated worker delivery; never external production endpoints |
| 20261221100000_nexo_legacy_feed_privacy_hardening.sql (tracked-only) | auth.uid() | Calls nexo_posts_can_view_post(); inherits profile status/privacy, profile-lock, reciprocal blocks, friendship/follower audience and recursive-share graph | Return contract, pagination, helper logic, synthetic two-account visibility and redaction | Signed Auth identity and RLS/PostgREST request behavior |
| 20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql (tracked-only) | No direct Auth/Storage token in the patch | Rewrites an RPC whose existing body uses auth.uid() and calls nexo_profile_lock_blocks_view(); inherits profile/friendship/follow/custom-audience/block state | Function replacement anchor, idempotency, signature/ACL preservation and synthetic lock/audience assertions | Authenticated PostgREST caller identity and real role/RLS request context |
| 20261226100000_nexo_mfa_internal_function_hardening.sql (forward-only) | Auth JWT/MFA/session objects; Storage policy; PostgREST hook configuration | Moves final helper/hook definitions to private, repoints policies and depends on the final per-session hook body | Catalog/schema/ACL/policy references and direct helper assertions | Actual Auth factor/session lifecycle, signed claims, authenticator request hook, Storage policy request |

### Migration families with transitive platform requirements

| Migration(s) | Effective platform prerequisite | SQL-only evidence boundary | Required platform acceptance |
|---|---|---|---|
| 20261202094527_nexo_stories_foundation.sql | Auth identity + profiles/blocks/friendships/follows + Storage objects/buckets/path helper + Vault + Cron + pg_net | Story/feed/path helper logic and synthetic social/object metadata | Auth user identity; Storage upload/read/delete ownership; scheduled expiry; Vault secret read and local-only worker HTTP capture |
| 20261202094627_nexo_stories_retention_soft_delete.sql, 20261202094941_nexo_stories_internal_visibility_helper.sql, 20261205122248_20261205160000_nexo_story_post_shares.sql, 20261205122651_20261205161000_nexo_story_visibility_grants.sql, 20261205124926_20261205180000_nexo_story_reactions_replies.sql, 20261205125013_20261205181000_nexo_story_reply_profile_and_reaction_result_fix.sql, 20261205125123_20261205181500_nexo_story_reply_execute_privileges.sql, 20261205125339_20261205182000_nexo_story_owner_viewer_list.sql | Inherit story Auth/social audience and, where media paths are involved, Storage policy execution; later grants replace earlier helper ACLs | Function, grant, helper and policy catalog checks; synthetic audience cases | Two-account Auth/PostgREST and Storage API access matrix; confirm final ACL after all replacements |
| 20261201160600_nexo_posts_media_attachments.sql, 20261201161343_nexo_posts_media_limit_ten.sql, 20261202000333_nexo_posts_unregistered_media_cleanup.sql | Auth identity; Storage objects/buckets/path helper and owner metadata | Attachment metadata, limits, helper logic and cleanup predicates using synthetic objects | Storage API upload, ownership, registered/unregistered deletion and cleanup behavior |
| 20261202075035_nexo_conversation_shared_albums.sql, 20261202075328_nexo_album_register_existing_uploaded_object.sql, 20261202094050_nexo_messaging_upload_limit_50mb.sql, 20261203170106_nexo_profile_photo_albums.sql, 20261203170656_nexo_profile_album_item_limit.sql, 20261201181112_nexo_message_gif_mime_support.sql, 20261201181149_nexo_message_gif_storage_mime_support.sql, 20261203043614_nexo_public_app_update_bucket.sql | Auth-bound ownership plus Storage bucket/object metadata and policy/helper semantics | Bucket DDL/configuration, path checks, size/MIME constraints and policy predicates | Real Storage bucket/object API, upload/download, signed URL and owner/delete behavior |
| 20261205120435_20261205152000_nexo_post_comment_media.sql, 20261205120746_20261205153000_nexo_comment_media_orphan_sweep.sql | Auth identity + Storage object/path ownership; comment media policy helpers | Policy expressions and helper logic with synthetic owner/path/object rows | Storage INSERT/SELECT/DELETE policy enforcement and orphan cleanup using synthetic Storage objects |
| 20261203025712_nexo_in_app_notification_center.sql, 20261202105228_nexo_broadcast_channel_realtime_privacy.sql, 20261202033109_nexo_audio_video_calls.sql, 20261204064551_nexo_mfa_realtime_enforcement.sql | Realtime publication/schema membership and Auth-aware row/channel authorization | Publication membership, SQL policies and row transitions | Authenticated Realtime channel join, authorization denial, and actual event delivery/filtering |
| 20261203030446_nexo_notification_audit_trigger.sql, 20261202183738_nexo_app_wide_diagnostic_audit.sql, 20261203185358_nexo_diagnostic_trigger_function_not_rpc.sql | Auth actor attribution via auth.uid(); trigger install timing | Trigger presence, synthetic actor/transaction metadata, changed-column-only payload | Verify request actor vs background/service writes through real request roles; inspect persisted audit metadata |
| 20261203030816_nexo_notification_push_block_guard.sql, 20261203034316_20261203060000_nexo_notification_remaining_features.sql, 20261203035754_nexo_notification_trigger_priority_casts.sql, 20261203055617_nexo_notification_integer_priority_compatibility.sql, 20261203071626_nexo_system_announcement_priority_compatibility.sql, 20261203080308_nexo_mentions_birthdays_story_notifications.sql, 20261203065305_nexo_social_notification_inbox_backfill.sql, 20261203075107_nexo_notification_unread_controls.sql, 20261207090000_nexo_friend_request_group_invitation_push.sql | Inherited Auth identity/social graph/preferences and central notification writer; push paths inherit Vault/pg_net from enqueue helper; birthday path inherits Cron | Trigger/writer logic, preference/block suppression, grouping, durable queue and inert network capture | Real Auth actor context; scheduled birthday execution; Vault/pg_net worker path and controlled local delivery |
| 20261203064624_nexo_push_event_driven_dispatch.sql, 20261201170824_nexo_message_expiry_cleanup_worker.sql, 20261202064310_nexo_call_provider_cleanup_queue.sql | Vault secret reads + pg_net HTTP queue; Cron for scheduled workers; queue/trigger portions remain PostgreSQL | Queue persistence, idempotent state transitions, job registration and local HTTP capture | Scheduler execution context, Vault secret resolution and pg_net completion/error lifecycle against local capture only |
| 20261202052806_nexo_call_lifecycle_reliability.sql | pg_cron scheduler invoking expiry routine | Job catalog and expiry routine/idempotency logic | Actual scheduled execution with synthetic stale calls and repeat-run assertions |
| 20261204064129_nexo_mfa_totp_and_aal_enforcement.sql, 20261204065511_nexo_per_session_management_and_revocation.sql, 20261204064855_nexo_security_devices_and_alerts.sql, 20261204074916_nexo_security_function_execute_hardening.sql, 20261226100000_nexo_mfa_internal_function_hardening.sql | Auth JWT claims, MFA factor records, Auth sessions, Storage policy, PostgREST authenticator hook; later migration replaces helper/hook bodies and schema | Catalog/ACL, helper logic with synthetic claims and session rows | Auth factor enrollment/verification, signed AAL1/AAL2 claims, session revocation invalidation, actual PostgREST hook invocation and Storage request policy |
| 20261202104816_nexo_broadcast_channels.sql | Auth identity and conversation membership; its row policy calls a SECURITY DEFINER membership helper | Function/policy logic, owner/search_path/ACL and synthetic membership | Authenticated PostgREST query plus proof that helper is not directly exposed as an RPC; Realtime delivery is separately gated |
| 20261202051440_nexo_incoming_call_push_notifications.sql | Auth identity and notification/push helper chain | Trigger/writer and queue state using synthetic actors | Real request identity and, if delivery is exercised, Vault/pg_net worker boundary |

The remaining migrations whose direct-source matrix contains only PostgreSQL DDL, indexes, constraints, or calls to already-covered Auth-aware RPCs do not require a separate external service merely to parse/apply their SQL. Their transitive caller requirements are inherited from the rows above. A dash in the lexical matrix still must not be interpreted as proof of platform independence where the final function/policy/trigger call graph has not been checked.

### Execution-environment mapping

| Validation layer | Smallest suitable disposable environment | What it proves | Current status |
|---|---|---|---|
| PostgreSQL DDL, functions, triggers, constraints, ACL/catalog | PostgreSQL 17 disposable database with synthetic, namespace-isolated fixtures | SQL engine behavior and the explicitly modeled schema contract | Focused PostgreSQL 17.12 runs passed for friend/group push (12 groups), legacy-feed privacy (8 groups), and follow-list profile-lock candidate; not a complete replay |
| Auth + PostgREST + MFA | Full Supabase-compatible disposable stack with Auth and Data API enabled, separate synthetic users/factors/JWT sessions | Real signed JWT, role mapping, request hook, session revocation and RLS behavior | Blocked: isolated Data API returned HTTP 402 exceed_storage_size_quota; no quota/billing change authorized |
| Storage | Same disposable Supabase stack with Storage API enabled and synthetic buckets/objects | Platform ownership metadata, API operations and policy evaluation | Catalog preflight only; no Storage API request/objects tested |
| Realtime | Same stack plus two synthetic authenticated clients | Channel authorization and actual event delivery | Publication/schema preflight only; no clients or event delivery tested |
| Cron + Vault + pg_net | PostgreSQL 17.12 stack with pg_cron/pg_net and Vault-compatible secrets, plus local capture endpoint | Scheduler, secret access, durable HTTP queue and delivery lifecycle | Extension/catalog preflight and inert SQL evidence only; no scheduled job, secret or HTTP dispatch run |
| Full ordered replay | Disposable PostgreSQL + Supabase platform services plus authoritative baseline and exact ledger snapshot | Reproducible application of all applicable migrations in recorded order | Blocked by missing authoritative pre-history schema and unresolved posts-foundation provenance |

### Matrix completion criteria and evidence limits

- Direct-source classification now covers the 112 mapped migrations, four tracked-only candidates and one forward-only MFA hardening source (117 SQL files total).
- Indirect dependency edges above are source-confirmed where the semantic review identifies the called function, policy, trigger or job. They are not runtime proof; untraced edges remain explicitly unresolved.
- The PostgreSQL-only column does not mean safe to replay without the missing social base schema, migration ordering and final function replacement analysis.
- The isolated Supabase project has PostgreSQL 17.12, and catalog preflight previously confirmed Auth/Storage/Realtime/Vault objects, pg_cron 1.6.4 and pg_net 0.20.4. That preflight does not demonstrate usable API or worker behavior.
- The Data API HTTP 402 quota restriction, GitHub Actions runner allocation failure, and missing authoritative baseline remain separate blockers. Do not change billing/quota, relax loopback protections, fabricate baseline DDL, or write production migration-ledger rows.
- **Disposition:** migration-level platform prerequisites are classified to the source evidence currently available; end-to-end platform compatibility and complete ordered replay remain OPEN.
