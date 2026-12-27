# Authenticated SECURITY DEFINER RPC classification — 2026-12-27

Live destination project: `jkulhszqwgfuyqnqhnes`. Read-only catalog inventory found **221** public-schema SECURITY DEFINER functions executable by `authenticated`.

Supabase documents that SECURITY DEFINER functions run with owner privileges and that execution grants form a separate API boundary; client-callable functions therefore require explicit authorization semantics. citeturn493893search0turn493893search1

| Function | Arguments | Classification | Basis / action |
|---|---|---|---|
| `nexo_albums_add_item` | `p_album_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_create` | `p_conversation_id uuid, p_title text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_is_active_member` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_items` | `p_album_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_list` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_albums_remove_item` | `p_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_are_friends` | `p_user_one uuid, p_user_two uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_auth_sessions_get_my` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_auth_sessions_revoke` | `p_session_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_block_user` | `p_blocked_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_cancel_friend_request` | `p_request_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_create` | `p_title text, p_description text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_discover` | `p_search text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_get_members` | `p_conversation_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_join` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_leave` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_channels_set_publisher` | `p_conversation_id uuid, p_target_user_id uuid, p_is_publisher boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_cleanup_custom_friend_list_audience_on_unfriend` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_comments_get_orphan_media_paths` | `p_older_than timestamp with time zone, p_limit integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_contact_qr_get_or_create` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_resolve` | `p_contact_code text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_revoke` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_contact_qr_rotate` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_submit_comment_report` | `p_comment_id uuid, p_reason text, p_details text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_submit_report` | `p_post_id uuid, p_attachment_id uuid, p_reason text, p_details text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_content_withdraw_own_comment_report` | `p_report_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_create_message_privacy_settings_for_verified_user` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_discover_members` | `p_search text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_get_conversation_public_keys` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_get_my_key_envelopes` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_register_public_key` | `p_device_id uuid, p_key_id text, p_public_key text, p_algorithm text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_revoke_public_key` | `p_key_id text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_set_conversation` | `p_conversation_id uuid, p_enabled boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_encryption_store_key_envelope` | `p_conversation_id uuid, p_user_id uuid, p_device_id uuid, p_key_version integer, p_encrypted_key_material text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_get_favorites` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_reset_preferences` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_set_post_feedback` | `p_post_id uuid, p_action text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_snooze_member` | `p_member_id uuid, p_days integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_feed_toggle_favorite` | `p_member_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_follow_user` | `p_following_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_friend_list_custom_audience_list` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_friend_list_custom_audience_save` | `p_viewer_user_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_blocked_users` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_incoming_friend_requests` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_follow_list` | `p_target_user_id uuid, p_list_type text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_friends` | `p_target_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_member_profile` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_my_friends` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_my_profile_counts` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_outgoing_friend_request` | `p_receiver_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_relationship_status` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_get_restricted_users` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_accept_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_broadcast_invitation_event` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_groups_can_receive_invitation_broadcast` | `p_user_id uuid` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_groups_change_member_role` | `p_conversation_id uuid, p_member_id uuid, p_new_role text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_create` | `p_title text, p_description text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_decline_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_get_my_invitations` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_get_pending_invitations` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_invite` | `p_conversation_id uuid, p_invited_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_leave` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_remove_member` | `p_conversation_id uuid, p_member_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_revoke_invitation` | `p_invitation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_set_invite_policy` | `p_conversation_id uuid, p_policy text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_groups_update_profile` | `p_conversation_id uuid, p_title text, p_description text, p_avatar_path text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_guard_pending_message_request` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_handle_verified_user` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_is_user_blocked_by_me` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_is_user_restricted_by_me` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_add_reaction` | `p_message_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_can_send_private_message` | `p_sender_id uuid, p_recipient_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_can_use_typing_channel` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_delete_message` | `p_message_id uuid, p_delete_for text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_edit_text` | `p_message_id uuid, p_new_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_forward_text` | `p_source_message_id uuid, p_destination_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_chat_theme` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_my_message_requests` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_my_starred_messages` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_or_create_direct_conversation` | `p_user_one uuid, p_user_two uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_pinned_messages` | `p_conversation_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_get_unread_counts` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_conversation_read` | `p_conversation_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_delivered` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_mark_read` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_pin_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_remove_reaction` | `p_message_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_reply_text` | `p_conversation_id uuid, p_reply_to_message_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_respond_to_message_request` | `p_request_id uuid, p_accept boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_search_messages` | `p_conversation_id uuid, p_search_query text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_attachment` | `p_conversation_id uuid, p_storage_path text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_post_share` | `p_conversation_id uuid, p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_text` | `p_conversation_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_send_text` | `p_conversation_id uuid, p_body text, p_client_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_set_chat_theme` | `p_conversation_id uuid, p_theme text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_set_disappearing_timer` | `p_conversation_id uuid, p_timer_seconds integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_star_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_start_direct_conversation` | `p_recipient_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_submit_report` | `p_reason text, p_details text, p_message_id uuid, p_reported_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_unpin_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_unstar_message` | `p_message_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_update_privacy` | `p_allow_messages_from text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_messaging_update_read_receipts` | `p_show_read_receipts boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_audit_history` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_comment_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_content_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_get_message_reports` | `p_status text, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_is_platform_admin` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_record_action` | `p_action_type text, p_target_type text, p_target_id uuid, p_reason text, p_metadata jsonb` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_review_content_report` | `p_report_id uuid, p_new_status text, p_resolution_note text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_moderation_review_message_report` | `p_report_id uuid, p_new_status text, p_resolution_note text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_can_publish_system` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_daily_birthdays` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_delete` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_feed` | `p_limit integer, p_offset integer, p_category text, p_unread_only boolean` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_my_muted_conversations` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_preferences` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_get_unread_count` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_all_read` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_read` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_mark_unread` | `p_notification_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_on_follow` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_mention` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_message` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_missed_call` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_post_comment` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_post_reaction` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_on_story_view` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_notifications_publish_system` | `p_title text, p_body text, p_priority smallint` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_set_conversation_mute` | `p_conversation_id uuid, p_muted_until timestamp with time zone` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_notifications_update_preferences` | `p_preferences jsonb` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_add_comment` | `p_post_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_add_comment_reply` | `p_post_id uuid, p_body text, p_parent_comment_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_can_view_post` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_cleanup_comment_reactions_after_comment_status` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_cleanup_comment_reactions_after_post_visibility` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_create` | `p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_draft` | `p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_repost` | `p_post_id uuid, p_comment text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_create_with_background` | `p_content text, p_visibility text, p_background_style text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_delete` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_delete_comment` | `p_comment_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_discard_draft` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_enqueue_comment_media_cleanup` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_enqueue_post_comment_media_cleanup` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_posts_get_attachments` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_background_styles` | `p_post_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_by_id` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comment_attachments` | `p_comment_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comment_reaction_summaries` | `p_comment_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comments_threaded` | `p_post_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_comments_threaded_cursor` | `p_post_id uuid, p_after_created_at timestamp with time zone, p_after_comment_id uuid, p_limit integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed` | `p_limit integer, p_offset integer` | **Unsafe Direct-RPC Exposure** | Legacy feed RPC lacks the shared post visibility helper; preserve it for separate compatibility-safe remediation. |
| `nexo_posts_get_feed_cursor` | `p_scope text, p_limit integer, p_after_score double precision, p_after_favorite_priority integer, p_after_feedback_priority integer, p_after_created_at timestamp with time zone, p_after_post_id uuid, p_ranking_as_of timestamp with time zone` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_favorites` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_recommended` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_recommended_base` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_scoped` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_feed_scoped_base` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_media` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_profile` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_member_reels` | `p_member_user_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_get_video_feed_scoped` | `p_limit integer, p_offset integer, p_scope text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_publish_draft` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_register_attachment` | `p_post_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_register_comment_attachment` | `p_comment_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_toggle_comment_reaction` | `p_comment_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_toggle_reaction` | `p_post_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_update` | `p_post_id uuid, p_content text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_posts_update_comment` | `p_comment_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_can_publish` | `p_target_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_can_view` | `p_target_user_id uuid, p_visibility_type text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_get_last_active` | `p_target_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_presence_update_last_active` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_create` | `p_title text, p_description text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_delete_empty` | `p_album_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_items` | `p_album_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_list` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_register_item` | `p_album_id uuid, p_storage_path text, p_file_name text, p_mime_type text, p_file_size_bytes bigint, p_sort_order integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_remove_item` | `p_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_reorder_items` | `p_album_id uuid, p_item_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_albums_update` | `p_album_id uuid, p_title text, p_description text, p_visibility text, p_cover_item_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_add` | `p_item_type text, p_source_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_candidates` | `p_owner_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_list` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_remove` | `p_featured_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_featured_reorder` | `p_item_ids uuid[]` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_pin_post` | `p_post_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_pinned_post_get` | `p_member_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_profile_unpin_post` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_claim_batch` | `p_batch_size integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_deactivate_other_devices` | `p_keep_device_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_defer` | `p_notification_id uuid, p_next_attempt_at timestamp with time zone, p_reason text` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_enqueue_to_active_devices` | `p_recipient_id uuid, p_notification_type text, p_title text, p_body text, p_payload jsonb` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_get_my_delivery_status` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_get_my_devices` | `` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_mark_delivered` | `p_notification_id uuid` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_mark_failed` | `p_notification_id uuid, p_failure_reason text` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_recover_stale_jobs` | `p_stale_minutes integer` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_push_register_device` | `p_device_token text, p_platform text, p_device_name text, p_app_version text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_push_remove_device` | `p_device_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_respond_friend_request` | `p_request_id uuid, p_decision text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_restrict_user` | `p_restricted_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_security_events_get_my` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_security_events_mark_read` | `p_event_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_send_friend_request` | `p_receiver_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_store_registration_metadata` | `` | **Policy-Only / Internal Helper** | No Android client caller found; trigger/worker/scheduled path. Include in forward-only ACL hardening. |
| `nexo_stories_create` | `p_story_type text, p_caption text, p_visibility text, p_media_path text, p_mime_type text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_create_post_share` | `p_post_id uuid, p_caption text, p_visibility text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_delete` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_feed` | `p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_reactions` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_replies` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_get_viewers` | `p_story_id uuid, p_limit integer, p_offset integer` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_mark_viewed` | `p_story_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_reply` | `p_story_id uuid, p_body text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_stories_set_reaction` | `p_story_id uuid, p_reaction text` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unblock_user` | `p_blocked_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unfollow_user` | `p_following_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unfriend_user` | `p_other_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |
| `nexo_unrestrict_user` | `p_restricted_user_id uuid` | **Intentional Client API** | App-facing RPC or authorization-aware API; retain pending deeper per-function semantic review. |

## Remediation drafted

Forward-only migration: `supabase/migrations/20261227110000_nexo_revoke_internal_security_definer_client_execute.sql`. It targets only the 26 clearly internal/trigger/worker routines, revoking `public`, `anon`, and `authenticated` EXECUTE while retaining `postgres`/service_role execution. It deliberately does not revoke legitimate client RPCs such as `nexo_notifications_can_publish_system` or `nexo_push_deactivate_other_devices`.

The known unsafe legacy `nexo_posts_get_feed(integer,integer)` remains a separate remediation item; do not blanket-revoke it because current Android Home uses the protected cursor feed path and compatibility behavior still needs isolated two-account validation.

## Validation status

- Live catalog inventory: **VERIFIED BY TEST / READ-ONLY CATALOG** — 221 functions enumerated.
- New ACL migration: **CODE ONLY / NOT APPLIED**.
- Isolated disposable validation DB: **NOT AVAILABLE**; do not recommend live application yet.
- Existing full `supabase/tests/security_invariants.sql`: previously **VERIFIED BY LIVE DESTINATION SQL TEST** before this new migration; rerun is required after any application.
