# NEXO SECURITY DEFINER Audit — 2026-12-27

**Destination project:** `jkulhszqwgfuyqnqhnes`  
**Method:** read-only PostgreSQL catalog inspection + repository SQL/source inspection.

## Live catalog inventory

The current destination contains **275 SECURITY DEFINER functions in the public schema**.

| Metric | Current destination |
|---|---:|
| Public SECURITY DEFINER functions | 275 |
| Private SECURITY DEFINER functions | 0 in the destination catalog at audit time |
| Public SECURITY DEFINER functions executable by `authenticated` | 259 |
| Public SECURITY DEFINER functions executable by `anon` | 4 |
| Public SECURITY DEFINER functions executable by PUBLIC | 4 |

The authenticated count is **not** a vulnerability count. Many are legitimate client RPC contracts that enforce their own authorization. The audit therefore separates normal client RPCs from policy-only/internal helpers.

## Direct anon/PUBLIC exposure

The four public-schema SECURITY DEFINER functions currently executable by `anon` are:

1. `public.nexo_check_registration_availability(text,text,text)`
2. `public.nexo_realtime_broadcast_feed_hint()`
3. `public.nexo_realtime_broadcast_message_event()`
4. `public.nexo_realtime_broadcast_notification_event()`

All four are outside the intended client RPC surface.

The new hardening migration revokes `PUBLIC`, `anon` and `authenticated` execution for these functions and retains trusted server execution.

## Policy-only SECURITY DEFINER helpers selected for private-schema isolation

The new migration isolates these policy/helper functions:

- `nexo_albums_can_delete`
- `nexo_albums_can_upload`
- `nexo_albums_can_view`
- `nexo_can_view_member_profile_media`
- `nexo_comments_can_delete_media`
- `nexo_comments_can_upload_media`
- `nexo_comments_can_view_media`
- `nexo_groups_can_delete_avatar`
- `nexo_groups_can_upload_avatar`
- `nexo_groups_can_view_avatar`
- `nexo_messaging_can_delete_unregistered_media`
- `nexo_messaging_can_upload_to_conversation`
- `nexo_messaging_can_view_conversation_member`
- `nexo_messaging_can_view_message`
- `nexo_messaging_is_active_conversation_member`
- `nexo_posts_can_delete_unregistered_media`
- `nexo_posts_can_upload_media`
- `nexo_posts_can_view_media`
- `nexo_profile_albums_can_delete_media`
- `nexo_profile_albums_can_upload`
- `nexo_profile_albums_can_view_media`
- `nexo_realtime_presence_can_publish`
- `nexo_realtime_presence_can_view`
- `nexo_stories_can_view_storage_path`

These are used by RLS/Storage policy evaluation and should not be direct Data API RPC contracts.

## Internal arbitrary-viewer helpers

The migration also removes client execution from:

- `public.nexo_profile_lock_blocks_view(uuid,uuid)`
- `public.nexo_stories_can_view(uuid,uuid)`
- `public.nexo_profile_albums_can_view_album(uuid)`

Their existing SECURITY DEFINER callers continue to execute with their owner context.

## MFA boundary

The destination currently lacks the private MFA helper boundary expected by the repository security invariants. The new migration:

- moves/retains `nexo_mfa_access_allowed()` and `nexo_mfa_pre_request()` in `private`;
- removes client execution from any remaining public copies;
- repoints MFA restrictive policies to the private helper;
- configures `authenticator.pgrst.db_pre_request` to use `private.nexo_mfa_pre_request`;
- locks both functions to an empty `search_path`.

## Migration and test

Migration:

`supabase/migrations/20261227100000_nexo_security_definer_policy_helper_hardening.sql`

Test coverage:

`supabase/tests/security_invariants.sql`

The migration was executed inside a transaction-scoped synthetic fixture on the separate `NEXO-Isolated-DB-Validation` project. The migration and assertions completed successfully; the transaction was rolled back.

The current destination was **not** modified by this hardening migration during the audit. This preserves migration-ledger integrity and keeps deployment on the normal migration path.

## Remaining audit scope

The remaining 259 authenticated-executable SECURITY DEFINER functions require per-function classification as either:

- legitimate client RPC with explicit caller authorization;
- internal function that should be revoked;
- policy helper that should move to `private`;
- trigger/worker function that should be service-role/postgres only.

This is a continuing P1 hardening stream. The current migration addresses the confirmed policy-only/internal exposure set without blindly revoking legitimate application RPCs.
