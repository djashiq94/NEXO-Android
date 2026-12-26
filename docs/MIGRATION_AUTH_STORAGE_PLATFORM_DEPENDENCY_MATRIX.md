# Migration-by-Migration Auth, Storage and Platform Dependency Matrix

**Status: DIRECT SOURCE INVENTORY COMPLETE — indirect dependency review and runtime compatibility validation remain OPEN.**

Baseline at this checkpoint: 116 tracked SQL files, 112 live-ledger-mapped identities, 3 held tracked-only candidates, and 1 forward-only MFA hardening migration not yet part of the production ledger. Direct token inspection now covers 113 sources (112 mapped identities plus the forward-only hardening migration). Negative findings do not rule out indirect dependencies.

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
