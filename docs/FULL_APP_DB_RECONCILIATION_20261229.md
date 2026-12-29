# NEXO Full App ↔ Database Reconciliation

**Audit date:** 29 December 2026  
**Repository:** `djashiq94/NEXO-Android` (`main`)  
**Live Supabase project:** `jkulhszqwgfuyqnqhnes`

## Scope

Read-only reconciliation of the Android source, tracked Supabase migrations, live migration ledger, public schema, RPC surface, RLS policies, triggers and Storage buckets. No production schema/data changes were made by this audit.

## Current inventory

| Surface | Live / source count | Interpretation |
|---|---:|---|
| Tracked migration SQL files | 196 | Includes historical, recovered, draft and intentionally unapplied migrations |
| Live migration-ledger rows | 77 | Current production migration history |
| Public tables | 71 | Includes application and backend-support tables |
| Public functions | 288 | Includes client RPCs, SECURITY DEFINER helpers and backend functions |
| Public RLS policies | 61 | Direct table access remains constrained |
| Public triggers | 84 | Includes notification, cleanup and synchronization infrastructure |
| Storage buckets | 9 | Includes private application media and release/update storage |

The 196-versus-77 migration count is **migration-history drift, not proof that 119 migrations should be applied**. Many tracked files are historical/recovered/draft work, and some production objects came through the large transfer migration set.

## Live migration groups

The current production ledger contains:

- Initial post/comment foundations.
- A large `nexo_transfer_*` sequence covering schema, constraints, functions, triggers, RLS, Storage and transferred application data.
- App-release storage.
- Marketplace foundation/media storage.
- Security/auth hardening.
- Privacy/messaging/profile-media hardening.
- Notification/push hardening.
- Messenger metadata/realtime/member-preference/global-search work.
- Conversation deletion-for-me.
- Messenger RPC ACL hardening.
- R2 media/worker scheduling.
- Push-worker cron fallback.

The four post-thumbnail migrations and the thumbnail Edge Function remain source-side work unless separately confirmed in the live ledger; they must not be inferred as deployed from source presence alone.

## Feature contract reconciliation

### Green — implemented on both sides

- Authentication/session management
- Profiles and profile privacy
- Friends/follows/restrictions/blocking
- Posts/feed/reactions/comments
- Stories
- Messaging/conversations/message requests
- Groups/group invitations
- Broadcast channels
- Notifications and notification preferences
- FCM device registration/push delivery
- Presence
- Profile albums
- Featured profile content
- Pinned profile posts
- Contact QR
- Security/device management
- MFA
- Content moderation/reporting
- Marketplace foundation/media
- App update/release storage
- Call-session backend and Cloudflare call orchestration

These are architecture-level matches; device acceptance is tracked separately where applicable.

### Yellow — source/backend contract exists but needs live acceptance or deeper contract verification

- Story reactions/replies/viewer list
- Story media editing/playback
- Comment reactions and media attachments
- Feed cursor pagination/ranking snapshots
- Broadcast-channel discovery/pagination
- Marketplace end-to-end UI
- Messenger metadata/realtime/member preferences/global search
- Call lifecycle/provider cleanup
- Reels based on MP4 post attachments
- Persistent post-thumbnail processing/consumption

### Red / intentionally not implemented

These are not permitted to be presented as fully persistent features until a reviewed backend contract exists:

- Scheduled posts
- Structured post mentions/tags
- Post check-ins/location
- Feelings/activities
- Story Highlights
- Group polls
- Licensed Reel audio/catalogue
- Rich saved Reel drafts
- Persistent server-generated Reel/custom thumbnails
- Creator-side Reel moderation/appeals
- Rich server-side media processing beyond the currently deployed contracts

The absence of these tables/RPCs is intentional according to the feature-gap audit; do not create client-only persistence.

## Database-only objects that are not missing Android features

The following classes of live objects are backend infrastructure and do not require direct Android screens:

- push queues
- cleanup queues
- security/audit logs
- registration rate-limit state
- call-provider cleanup jobs
- encryption/key envelopes
- internal SECURITY DEFINER helpers
- worker/cron support
- server-side notification trigger functions

## Android-only/client-side state

Some Android functionality intentionally does not have a persistent database row:

- local sticker catalogue
- transient video poster frames
- local media-editing previews
- Compose/UI loading/filter state
- playback state
- local optimistic interaction state before server reconciliation

These are not database gaps.

## Migration-history blockers

Do **not**:

1. apply all GitHub-only migrations;
2. mark unknown migrations as applied;
3. edit an already-applied migration;
4. replay `posts_foundation` simply because its source file exists;
5. deploy the thumbnail schema/function solely because its source exists.

The known legacy `nexo_posts_get_feed(integer,integer)` compatibility RPC remains a separate security-remediation item because current Home uses the protected cursor feed instead.

## Contract verification executed in this audit

A representative sweep of Android PostgREST usage found 26 explicit RPC calls, including groups, Stories, channels, profile albums/featured/pins, feed/reels, notifications, presence, restrictions and push-device management. **All 26 names were found in the live public function catalog.** `nexo_notifications_publish_system` has two live overloads and therefore remains a call-signature review item, but the function name itself exists.

### Messenger location sharing — follow-up verification (29 Dec 2026)

The previous red classification for chat location sharing is superseded by implementation and live verification:
- Android has runtime location permission handling, current-location acquisition, the sendLocation RPC call, and a location-message renderer.
- The message_locations table is in the production supabase_realtime publication.
- The production migration ledger contains nexo_realtime_message_locations (live version verified independently of the repository filename prefix).
- RLS is enabled. The authenticated SELECT policy only exposes non-expired rows for messages the active conversation member may view, and requires the message not be deleted.
- Android subscribes to message_locations changes and refreshes the conversation.

This is source/database verification, not physical-device acceptance. Test on two devices before claiming full end-to-end runtime acceptance.

A direct Android table-query sweep found 17 table names:
`conversation_members`, `call_sessions`, `profiles`, `post_attachments`, `push_notification_queue`, `notification_preferences`, `nexo_app_releases`, `stories`, `messages`, `message_attachments`, `conversations`, `member_private`, `marketplace_listing_images`, `nexo_diagnostic_audit`, `call_participants`, `user_notes`, and `profile_privacy`. **All 17 exist in the live public schema.**

This is an important positive result: the sampled Android client is not currently pointing at obviously nonexistent production tables/RPCs.

## Next execution order

1. Build a canonical migration ledger reconciliation using live names/versions plus GitHub source provenance.
2. Classify every GitHub-only migration as **historical/recovered**, **draft**, **superseded**, **intentionally unapplied**, or **candidate for deployment**.
3. Map every Android repository/RPC call to a production RPC signature.
4. Map every user-facing database capability to its Android consumer.
5. Add CI checks so new Android calls cannot silently depend on unapplied migrations.
6. Re-run live security/RLS checks after the reconciliation.
7. Only then implement the next missing feature contract.

## Safety

This document records audit findings only. No production data, Storage objects, migration ledger rows, RLS policies or database functions were modified as part of the full-app reconciliation.
