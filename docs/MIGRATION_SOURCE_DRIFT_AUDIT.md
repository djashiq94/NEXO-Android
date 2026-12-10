# NEXO migration SQL source-drift audit

**Audit date:** 10 December 2026  
**Project:** production NEXO (ruerfdxpbywfyqtgzopi)  
**Mode:** read-only history retrieval and repository source recovery. No migration was replayed.

## Authoritative history

The live supabase_migrations.schema_migrations table stores applied SQL in statements text[]. A read-only aggregate query over all 112 ledger rows returned exactly one statement per row (minimum and maximum cardinality both 1), zero null/empty statement arrays, and zero non-empty rollback arrays. This is a recoverable provenance source; the stored SQL was not executed against production.

## Fourteen recovered source files

Each of the following tracked files was read back from GitHub and compared byte-for-byte with the one live statements[1] value for its mapped ledger version. All 14 comparisons returned exact equality.

| File | Live version | Recovered history |
|---|---:|---|
| 20261202052806_nexo_call_lifecycle_reliability.sql | 20261202052806 | Initial 90-second expiry function, grants and one-minute nexo-call-expiry-every-minute scheduler. |
| 20261201153619_nexo_restrict_message_request_enforcement.sql | 20261201153619 | Preserves accepted message-request state and timestamps on conflict in both direct-message request paths. |
| 20261201162051_nexo_messaging_inbox_controls.sql | 20261201162051 | Exact inbox-control SQL, including the recorded qualified aggregate call. |
| 20261201175904_nexo_messaging_inbox_summaries.sql | 20261201175904 | Exact inbox summary RPC and function comment metadata. |
| 20261202140000_nexo_conversation_shared_albums.sql | 20261202075035 | Missing nexo_albums_delete(uuid) RPC and its execute ACL. |
| 20261203010000_nexo_app_wide_diagnostic_audit.sql | 20261202183738 | Exact diagnostic audit trigger routine and declarations. |
| 20261203170000_nexo_feed_reposts.sql | 20261203164635 | Exact applied repost RPC. |
| 20261203181117_nexo_feed_preferences_favorites.sql | 20261203181117 | Exact favorites, feedback and snooze migration. |
| 20261203181528_nexo_feed_preferences_apply_all_scopes.sql | 20261203181528 | Exact feed-scope SQL function bodies and delimiters. |
| 20261203182102_nexo_posts_get_feed_favorites.sql | 20261203182102 | Exact favorite-feed function and joins. |
| 20261206090000_nexo_messaging_idempotent_text_send.sql | 20261206034241 | Initial applied idempotent-send implementation: 10,000-character guard and original profile/membership checks. |
| 20261201164809_nexo_discreet_restrict_friend_messaging.sql | 20261201164809 | Exact recorded restriction/messaging implementation and variable declarations. |
| 20261202094527_nexo_stories_foundation.sql | 20261202094527 | Exact Story foundation, including table-comment metadata. |
| 20261203081000_nexo_mentions_birthdays_story_notifications.sql | 20261203080308 | Exact applied mention/birthday/story notification trigger statement. |

Commits: original call-lifecycle source recovery 2e550809e1d84c78f4e65d8bbfd31fd062152d8a; ten mapped source recoveries 1cfb84b4a501f260f974104922d1c91adeaaf67d; final three 3babbcb2d5e646326e8fc02fe0d831b2103f64b1.

## Historical sequence preserved

The first idempotent text-send migration (live version 20261206034241; tracked filename prefix 20261206090000) installed the 10,000-character guard and its original membership checks. The subsequent 20261206035038 / nexo_messaging_idempotent_text_send_contract_fix migration changes that function to the 4,000-character contract and later account/membership checks. The later migration's tracked source already matches its live statement and was not changed. Restoring the first file preserves the applied two-step history.

The original call-lifecycle statement creates the one-minute expiry scheduler. The later tracked 20261202080000_nexo_call_expiry_tracks_historical_join.sql changes the expiry function body/grant but does not remove that scheduler.

## Inventory and remaining blockers

- 114 tracked migration files; 112 live ledger rows; 112 live-to-source name mappings.
- 36 exact timestamp/name mappings and 76 timestamp/name drifts.
- Two tracked files still have no ledger row: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql.
- Zero live-only ledger rows.
- The four documented duplicate-prefix groups remain; there are 109 distinct filename prefixes.
- Filename-prefix order versus ledger order still shows 12 adjacent descents and 204 pairwise order disagreements.

The 14 recovered files solve missing/overwritten SQL source for those individual applied rows; they do not solve the 76 timestamp drifts, establish the original full deployment order, or decide whether either tracked-but-unapplied file should be applied.

## Next safe sequence

1. In linked Codespaces, inspect supabase migration fetch --help and use the current CLI's documented fetch workflow to retrieve applied migration files from history. Supabase documents this as “Fetch migration files from history table”: https://supabase.com/docs/reference/cli/supabase-migration-fetch.
2. Compare fetched output, tracked file names and all 112 live version/name records. Review each diff; do not blindly overwrite or rename the remaining history.
3. Resolve the four filename collision groups and version/order drift without editing production ledger rows or using migration repair as a shortcut.
4. Only after the order is understood, replay intended sources in a disposable non-production project and run SQL security, push and two-account tests.

The connected account currently exposes only the production NEXO project and zero development branches. No paid project/branch was created. No production schema object, function, grant, cron schedule, migration ledger row, Edge Function, Storage policy or user data was changed.
