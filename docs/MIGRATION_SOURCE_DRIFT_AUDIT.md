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
| 20261202075035_nexo_conversation_shared_albums.sql | 20261202075035 | Missing nexo_albums_delete(uuid) RPC and its execute ACL. |
| 20261202183738_nexo_app_wide_diagnostic_audit.sql | 20261202183738 | Exact diagnostic audit trigger routine and declarations. |
| 20261203164635_nexo_feed_reposts.sql | 20261203164635 | Exact applied repost RPC. |
| 20261203181117_nexo_feed_preferences_favorites.sql | 20261203181117 | Exact favorites, feedback and snooze migration. |
| 20261203181528_nexo_feed_preferences_apply_all_scopes.sql | 20261203181528 | Exact feed-scope SQL function bodies and delimiters. |
| 20261203182102_nexo_posts_get_feed_favorites.sql | 20261203182102 | Exact favorite-feed function and joins. |
| 20261206034241_nexo_messaging_idempotent_text_send.sql | 20261206034241 | Initial applied idempotent-send implementation: 10,000-character guard and original profile/membership checks. |
| 20261201164809_nexo_discreet_restrict_friend_messaging.sql | 20261201164809 | Exact recorded restriction/messaging implementation and variable declarations. |
| 20261202094527_nexo_stories_foundation.sql | 20261202094527 | Exact Story foundation, including table-comment metadata. |
| 20261203080308_nexo_mentions_birthdays_story_notifications.sql | 20261203080308 | Exact applied mention/birthday/story notification trigger statement. |

Commits: original call-lifecycle source recovery 2e550809e1d84c78f4e65d8bbfd31fd062152d8a; ten mapped source recoveries 1cfb84b4a501f260f974104922d1c91adeaaf67d; final three 3babbcb2d5e646326e8fc02fe0d831b2103f64b1.

## Historical sequence preserved

The first idempotent text-send migration (live version 20261206034241; tracked filename prefix 20261206090000) installed the 10,000-character guard and its original membership checks. The subsequent 20261206035038 / nexo_messaging_idempotent_text_send_contract_fix migration changes that function to the 4,000-character contract and later account/membership checks. The later migration's tracked source already matches its live statement and was not changed. Restoring the first file preserves the applied two-step history.

The original call-lifecycle statement creates the one-minute expiry scheduler. The later tracked 20261202054049_nexo_call_expiry_tracks_historical_join.sql changes the expiry function body/grant but does not remove that scheduler.

## Inventory and remaining blockers

- 114 tracked migration files; 112 live ledger rows; 112 live-to-source name mappings.
- 36 exact timestamp/name mappings and 76 timestamp/name drifts.
- Two tracked files still have no ledger row: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql.
- Zero live-only ledger rows.
- The four documented duplicate-prefix groups remain; there are 109 distinct filename prefixes.
- Filename-prefix order versus ledger order still shows 12 adjacent descents and 204 pairwise order disagreements.

The 14 recovered files solve missing/overwritten SQL source for those individual applied rows; they do not solve the 76 timestamp drifts, establish the original full deployment order, or decide whether either tracked-but-unapplied file should be applied.

## Next safe sequence

1. In Codespaces, first add the user Codespaces secret `NEXO_SUPABASE_DB_URL` and restrict its repository access to `djashiq94/NEXO-Android`. Its value must be the exact **Shared Session Pooler (Supavisor)** connection URL copied from Supabase Dashboard → Connect → Session pooler; use port `5432`, not the transaction pooler's `6543` and not the direct `db.<project-ref>.supabase.co` endpoint. Stop and restart the existing Codespace so the new secret is injected. Never echo, paste or commit the URL. Confirm only that it exists, run `bash -n ci/audit-live-migration-history-codespaces.sh`, then run the helper. The helper fails before CLI bootstrap when the secret is missing or is not a PostgreSQL Session Pooler URL on port 5432; when configured, it uses the URL for both read-only `migration fetch` and `migration list`. It prefers an installed Supabase CLI, then `npx` with Node.js 20+, and finally the official checksum-verifying Linux installer in an isolated `/tmp` directory. It fetches applied SQL into a separate temporary workspace and compares all 112 live statements with CSV-mapped tracked files. Supabase confirms Session Pooler mode is IPv4-compatible on all plans. See [Supabase connection modes](https://supabase.com/docs/guides/database/connecting-to-postgres), [GitHub Codespaces secrets](https://docs.github.com/en/codespaces/managing-your-codespaces/managing-your-account-specific-secrets-for-github-codespaces), [Supabase CLI installation](https://supabase.com/docs/guides/local-development/cli/getting-started), and the [official installer](https://github.com/supabase/cli/blob/develop/install).
2. Compare fetched output, tracked file names and all 112 live version/name records. Review each diff; do not blindly overwrite or rename the remaining history.
3. Resolve the four filename collision groups and version/order drift without editing production ledger rows or using migration repair as a shortcut.
4. Only after the order is understood, replay intended sources in a disposable non-production project and run SQL security, push and two-account tests.

The connected account currently exposes only the production NEXO project and zero development branches. No paid project/branch was created. No production schema object, function, grant, cron schedule, migration ledger row, Edge Function, Storage policy or user data was changed.

## 10 December 2026 — posts_foundation provenance and live-footprint audit

### Migration-history query
- Confirmed the original tracked source was added in Git commit `a5b0127273f1788e76589a774f78f5454b913650` on 1 December 2026; the main-branch blob is identical to the historical feature-branch copy.
- Searched all 112 live migration statements using exact DDL/function patterns. Result: **zero** live statements define `CREATE TABLE public.posts`, `CREATE TABLE public.post_reactions`, or `CREATE TABLE public.post_comments`; **zero** live statements define `public.nexo_posts_create(...)` or the legacy `public.nexo_posts_get_feed(...)`. This is stronger than the prior broad substring search; it avoids counting later foreign-key references or similarly named functions such as `nexo_posts_create_draft`.
- One later live migration (`20261203165034 / nexo_repost_interaction_authorization`) does define/redefine `nexo_posts_toggle_reaction` and `nexo_posts_add_comment`; those function definitions do not account for the missing base-table DDL or base create/feed RPCs.

### Current live base-table footprint (read-only)
- `public.posts`, `public.post_reactions`, and `public.post_comments` all exist.
- Their base columns/constraints are recognizable, with later extensions: `posts.shared_post_id`, a `draft` status and relaxed zero-length lower caption bound; `post_comments.parent_comment_id` and thread indexes; later feed cursor/share indexes.
- All three tables have RLS enabled, no policies, and no direct anon/authenticated table grants. The table boundary is therefore not direct PostgREST table access; clients rely on authenticated RPCs.
- Aggregate row counts only (no row contents read): **7 posts**, **11 reactions**, **6 comments**. Existing production data shows the feature is in use, but does not prove which historical mechanism created the base schema.

**Conclusion:** the live database contains the posts foundation objects, but the original migration's application event is not represented in the current 112-row ledger and cannot be attributed to another stored migration statement from this audit. Possible explanations such as a direct SQL/dashboard application or a lost ledger entry cannot be distinguished from current evidence. Keep `posts_foundation` as tracked-source-only / deployment-provenance-unresolved. Do not replay it, insert a guessed ledger row, or mark it applied merely because the objects exist.

### Legacy feed RPC security follow-up
The current live `public.nexo_posts_get_feed(integer,integer)` remains `SECURITY DEFINER`, EXECUTE for authenticated, not anon. Exact catalog inspection confirms that its body has no call to `nexo_posts_can_view_post`, no `nexo_profile_lock_blocks_view`, and no `user_blocks` predicate. It checks audience visibility (public/friends/followers) but does not enforce the shared active-author/profile-lock/block/recursive-share boundary. The function is therefore a confirmed legacy privacy-boundary gap.

Repository search confirmed current `LiveFeedScreen` uses `PostsRepository.loadFeedCursor` / `nexo_posts_get_feed_cursor`; the legacy function remains in the repository's older method/test surface and can still be invoked through the authenticated RPC endpoint. `supabase/tests/social_messaging_integration_test.ts` contains profile-lock and block regression assertions for this legacy RPC. The test has not run because no dedicated non-production test project/accounts are available.

**Queued remediation:** after CLI history/order reconciliation, author a forward migration that preserves the existing signature/return contract but adds `public.nexo_posts_can_view_post(p.id)` (or retires the RPC only after old-client compatibility is verified). Preserve the function owner, SECURITY DEFINER mode, empty search path and grants unless reviewed otherwise. Run the two-account profile-lock/block/shared-post test against a disposable non-production project before deployment. No production change was made in this audit.

## 10 December 2026 — Friend-request/group-invitation push migration audit

The tracked-only source 20261207090000_nexo_friend_request_group_invitation_push.sql was compared read-only with the current live trigger catalog.

### Current live trigger state
- friend_requests has enabled nexo_notifications_friend_request_insert and nexo_notifications_friend_request_accepted inbox triggers, plus enabled legacy nexo_push_friend_request_insert.
- group_invitations has enabled nexo_notifications_group_invitation_insert, the existing Realtime invitation trigger, plus enabled legacy nexo_push_group_invitation_insert.
- The current nexo_notifications_on_friend_request and nexo_notifications_on_group_invitation trigger functions write inbox rows through nexo_notifications_record but do not enqueue FCM pushes. The current acceptance function does enqueue a push, but uses the legacy sender_id route payload.
- member_notifications has only its diagnostic-audit trigger in the live catalog; there is no generic trigger that dispatches FCM from every inbox insertion.
- The legacy push-only functions nexo_push_on_friend_request and nexo_push_on_group_invitation are SECURITY DEFINER but have no direct EXECUTE permission for authenticated, anon or PUBLIC. Their effect is through the enabled table triggers.

### Queue/writer compatibility
- The live unique index uq_nexo_push_event_device on push_notification_queue enforces uniqueness for (recipient_id, device_id, notification_type, payload ->> 'event_id') whenever event_id is present.
- The live integer-priority overload of nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text) exists. It validates priority and delegates to the smallint implementation.
- nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb) exists; it enqueues to active devices and attempts a batched immediate worker dispatch with scheduled-worker fallback. Both writer RPCs are SECURITY DEFINER and deny direct authenticated/anon execution. The new tracked trigger functions call them under their own SECURITY DEFINER context.

### Tracked source design
The unapplied migration:
- upgrades the existing friend-request inbox trigger function to enqueue a normalized push only when nexo_notifications_record returns an accepted inbox notification ID;
- does the same for group invitations, including a group-title-aware notification/push body;
- upgrades friend-request acceptance route metadata from legacy sender_id to target_id plus target_type='profile';
- drops the two legacy push-only insert triggers to remove the old payload path and prevent duplicate enqueues.

This is not a deployment approval. The source migration is absent from live history and has not been applied. No migration or trigger was changed. Keep it pending until the full migration version/order reconciliation is complete and the new trigger path passes isolated two-account push-delivery, preference-disable, blocked-user, event-deduplication and route-navigation tests. Production remains read-only.

## 10 December 2026 — Registration rate-limit partial source recovery

The prior-session Library artifact `Pasted text(3).txt` was located again and read. Its full 2,777-character definition for `public.nexo_check_registration_availability(text,text,text)` matches the current live `pg_get_functiondef` exactly after CRLF/LF newline normalization.

A new exact-pattern scan of all 112 live migration statements found zero definitions for `CREATE TABLE public.nexo_registration_check_limits` and zero definitions for `CREATE OR REPLACE FUNCTION public.nexo_check_registration_availability`. This confirms the previous finding that the table's original creation migration/source is missing from the migration inventory. The current table schema is exactly three columns (`ip_hash` PK, `window_started_at timestamptz default now()`, `request_count integer default 0`), RLS enabled, no policies, only the PK index, and no direct anon/authenticated grants. The function is SECURITY DEFINER with empty search_path and service_role/postgres-only EXECUTE. No registration cleanup cron exists. Two rows remain in the table; both windows are expired and older than one day. No row contents or hashes were read.

This is partial source recovery for the RPC body. It does not identify the original table-creation statement, version/name, deployment order or any additional side effects. Do not synthesize an original migration, modify live history, execute DDL or delete the stale rows. Keep bounded stale-hash cleanup as a future forward migration after linked CLI reconciliation and non-production replay.



## Codespaces CLI audit workspace configuration

NEXO does not commit a Supabase local-stack configuration. The read-only migration-history audit therefore creates a minimal `supabase/config.jsonc` inside its isolated `/tmp/nexo-migration-audit.*` workspace. It does not require or copy a repository `supabase/config.toml`. The explicit `migration fetch --remote=ruerfdxpbywfyqtgzopi` and `migration list --remote=ruerfdxpbywfyqtgzopi` arguments continue to select the intended hosted project. No local config is added to the Android repository.


## 10 December 2026 — IPv4-compatible Supabase migration audit connection

- The owner's latest Codespaces run passed the CLI bootstrap and temporary config.jsonc setup, then Supabase reported that the Codespaces network does not support IPv6. The read-only fetch could not connect using the project reference's direct database endpoint; no migration SQL was fetched and no database change occurred.
- Updated ci/audit-live-migration-history-codespaces.sh to accept an optional NEXO_SUPABASE_DB_URL environment variable. When set, the helper requires a PostgreSQL URL on a Supabase pooler host and passes it as the explicit --remote=<url> target for both migration fetch and migration list. Without it, the existing explicit project-ref behavior remains. The connection string is not intentionally printed or committed.
- For an IPv4-only Codespace, configure NEXO_SUPABASE_DB_URL as a Codespaces secret using the project's Session pooler connection string (not a direct database host). Keep the password private; URL-encode special characters in it. Do not paste the URL into chat or commit it.
- Next owner verification: pull the commit, run bash -n ci/audit-live-migration-history-codespaces.sh, then run the audit with the secret available in the terminal environment. The workflow remains limited to remote migration fetch/list and local comparison; no repair, push, replay, DDL or data writes.


## 10 December 2026 — Live migration SQL byte-integrity comparison

- Bypassed the Codespaces IPv6 limitation without changing the audit script or production: used the connected Supabase integration for a read-only SELECT against `supabase_migrations.schema_migrations` and GitHub's read-only contents API for tracked migration blob metadata.
- The live ledger returned 112 rows, each with exactly one stored SQL statement. All 112 rows map to a tracked migration source through `docs/MIGRATION_RECONCILIATION.csv`; the two tracked-only migrations remain outside the live ledger and there are no live-only rows.
- Computed each live statement's Git blob SHA-1 using the canonical `blob <UTF-8-byte-length>\0<statement-bytes>` encoding and compared it with the GitHub blob SHA for its mapped tracked SQL file. Result: **69 exact byte matches; 43 byte mismatches**.
- Breakdown: of 36 migrations whose tracked filename version/name exactly matches the live ledger, 17 are byte-exact and 19 differ. Of 76 filename version/name drifts, 52 are byte-exact and 24 differ. Every live row has one statement; no tracked source was missing.
- The 43 byte mismatches are not automatically semantic SQL changes. Initial spot-checks include comment-only and final-newline differences as well as substantive source-length/content differences. Review each source diff before restoring or editing any migration. Do not overwrite sources blindly, rename migrations, repair the ledger or replay SQL as part of this audit.
- Per-migration hashes, byte lengths, filename status and exact-match flags are recorded in `docs/MIGRATION_SQL_BLOB_AUDIT.csv` (commit `a6d59a2c1999632a432b29f0780629e542c578e3`). This operation executed SELECT only; no schema, data, ACL, cron or migration-ledger changes were made.


## 10 December 2026 — SQL lexical-token equivalence review completed

- Reviewed all 43 byte-mismatched live/tracked source pairs in batches against their live `statements[1]` payloads. A second lexical comparison strips SQL line/block comments, ignores insignificant whitespace, preserves quoted string values and quoted identifiers, tokenizes operators/punctuation, and applies PostgreSQL's case-folding behavior for unquoted identifiers.
- Result: **43/43 byte-mismatched pairs have identical SQL token streams**. Together with the 69 byte-exact pairs, all **112/112 applied migrations have token-equivalent tracked SQL sources**. No executable SQL-token discrepancy was detected in the mapped sources.
- This is a source-integrity check, not a PostgreSQL parser/type-check or a runtime test. It does not authorize replaying any migration. Keep the 43 tracked files unchanged; their raw-byte differences are comments/formatting/whitespace and should not be “recovered” by replacing source text.
- Content provenance is therefore reconciled at token level. Remaining migration work is filename/version alignment and the four duplicate-prefix groups, while retaining the two tracked-only migrations as pending and preserving the unresolved deployment provenance of `posts_foundation`.


## 10 December 2026 — Tracked-only migration provenance and filename-alignment plan

- Completed a fresh read-only production catalog/history review. The connected Supabase account exposes one project (NEXO, ACTIVE_HEALTHY) and zero development branches. No non-production replay target is currently available; no new branch/project was created.
- `20261201120000_posts_foundation.sql`: Git path history shows its only introduction commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC. A precise regex scan of all 112 live migration statements found zero base CREATE TABLE statements for `public.posts`, `public.post_reactions`, or `public.post_comments`, and zero definitions for `nexo_posts_create` or `nexo_posts_get_feed`. Those tables and RPCs exist in production, but their original migration/deployment provenance is not in the current ledger. The first ledger migration, `20261201102602_nexo_posts_comments_read.sql`, references posts and comments before the tracked foundation's 12:00 filename prefix. Live tables contain later extensions and aggregate counts are 7 posts, 11 reactions and 6 comments; all three tables have RLS enabled, zero policies and no direct anon/authenticated table privileges. Do not replay, renumber or mark the foundation applied. The live legacy feed RPC remains authenticated-executable SECURITY DEFINER without shared profile-lock/block visibility checks; record as a separate forward-fix item after provenance/replay gates.
- `20261207090000_nexo_friend_request_group_invitation_push.sql`: Git history shows initial addition on 7 December 03:23:09 UTC, accepted-friend route update at 03:23:42 UTC and legacy trigger cleanup at 16:49:50 UTC. It is absent from the 112-row ledger. The live inbox triggers for new friend requests and group invitations do not enqueue FCM; the old push-only triggers remain enabled on both tables. The acceptance trigger already enqueues but retains legacy route metadata. The integer-priority notification writer overload, active-device enqueue function and event-id deduplication index exist. Legacy push-only trigger functions have no direct anon/authenticated EXECUTE. Keep this migration pending for isolated two-account preference/block/deduplication/navigation tests; when ready, generate a new timestamp after the live ledger maximum rather than treating the 7 December prefix as applied history.
- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.

## 10 December 2026 — Posts-foundation dependency-window clarification

The 10:26 live migration creates the PL/pgSQL comment-reader that refers to posts/comments, but does not alter those base tables. A read-only scan shows the first live migration that actually alters a base post table is 16:06 (`20261201160600 / nexo_posts_media_attachments`). The tracked foundation file's 12:00 prefix lies between them, so it is a plausible location in the historical sequence. This does not prove the foundation was executed or registered outside the migration ledger. Its deployment event remains unresolved; do not replay or mark it applied based on timestamp fit alone.


## 10 December 2026 — Historical review and atomic filename alignment

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The two source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all 114 tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.


## 13 December 2026 — Supabase CLI fetched-source lexical comparison

A fresh read-only audit was run in Codespaces against production project `ruerfdxpbywfyqtgzopi` using Supabase CLI **3.6.0** and the shared Session Pooler.

### Fetch and inventory results

- Remote migration SQL fetched: **112 / 112**.
- Reconciliation CSV live mappings: **112 / 112**.
- Missing fetched files: **0**.
- Missing tracked source files: **0**.
- CLI byte-for-byte matches: **0 / 112**.

The zero byte-match result is expected from the CLI fetch representation and is not, by itself, source drift. CLI 3.6.0 reconstructs each fetched file from the recorded `statements` array by joining statements with `";\\n"` and appending a final `";\\n"`. Representative fetched files showed one additional terminal semicolon and formatting/comment differences compared with repository sources.

### Normalized lexical comparison

A separate read-only Python comparison tokenized each migration, including dollar-quoted function bodies, while preserving string literals, quoted identifiers, SQL operators and comment hints. It ignored whitespace and ordinary SQL comments, normalized unquoted word case, and removed exactly one duplicate terminal semicolon token from each fetched CLI representation when the final two tokens were semicolons. The `pg-delta: transaction=false` directive was checked independently.

| Check | Result |
|---|---:|
| Migrations compared | 112 |
| CLI reconstructed byte matches | 0 |
| Expected duplicate terminal semicolon removed | 112 |
| Normalized SQL-token matches | **112** |
| Normalized SQL-token mismatches | **0** |
| Transaction-directive mismatches | **0** |

**Interpretation:** the current fetched statement representations and the 112 mapped tracked sources have matching tokens under this normalizer. This resolves the earlier apparent source drift caused by CLI reconstruction and formatting/comments. The custom lexer is not a PostgreSQL parser and this comparison is not a formal proof of semantic equivalence, successful replay, migration deployment order, or the correctness of current production objects.

The audit used only remote history fetch/list and local file reads. No production SQL was replayed; no migration was repaired or pushed; no production DDL, data, grant, cron job or ledger row was changed. Temporary evidence was preserved in the Codespaces workspace at the time of the run under `/tmp/nexo-migration-audit.yDobUr`; the path is ephemeral and should not be treated as a permanent artifact.

## 13 December 2026 — Reproducible token-comparison tooling added

The manual lexical comparison described above has now been converted into a reusable, standard-library-only tool:

- `ci/compare_migration_sql_tokens.py` compares all mapped local/fetched migration pairs and writes `normalized-token-comparison.csv` plus `normalized-token-comparison.json`.
- `ci/test_migration_sql_token_compare.py` contains 17 unit cases for whitespace/comments, identifier and literal preservation, dollar-quoted bodies, escape/Unicode strings, SQL operators and hints, nested comments, transaction directives and the one-semicolon normalization rule, plus inventory/evidence output.
- The read-only CLI audit helper runs the unit suite and the inventory comparison after fetching the live migration files. The Codespaces builder, Android CI source checks and isolated native PostgreSQL runner also run the unit suite.

**New-tool verification is pending.** The earlier 112/112 result above came from the manual comparator in the 13 December Codespaces session; it does not certify this newly checked-in implementation. Rerun `python3 ci/test_migration_sql_token_compare.py` and, with the Session Pooler secret available, rerun `bash ci/audit-live-migration-history-codespaces.sh`. Inspect the resulting token-comparison CSV/JSON. This workflow remains read-only: it fetches and compares SQL, and never runs migration repair, push, replay or production DDL.

## 15 December 2026 — New comparator execution result

The owner ran the checked-in comparator through the read-only Codespaces audit helper. The comparator's 17 unit tests passed. The CLI fetched 112/112 remote SQL files and mapped 112/112 repository sources. The new normalized comparator returned **98 token matches and 14 token mismatches**, with zero transaction-directive mismatches and zero missing local/fetched sources. It wrote `normalized-token-comparison.csv` and `normalized-token-comparison.json` under `/tmp/nexo-migration-audit.VPXsqV`, then exited nonzero as designed.

This does not overturn or reproduce the earlier manual 112/112 lexical comparison: it demonstrates that the newly implemented lexer has 14 differences from that manual result which need examination. The CSV includes the first differing token index and token pair for every mismatch. Inspect those exact rows first. Do not relax the comparison or call the source gate passed until each mismatch is understood and the corrected tool is rerun against the complete 112-file fetched set. The run remained read-only and did not alter production.


## 15 December 2026 — Checked-in comparator passes full live-history audit

The owner reran the corrected read-only Codespaces audit after fixing the DO-block language-default regression:

- Comparator regression suite: **21 tests passed** (the audit runs this suite before the remote fetch/comparison and would stop on any test failure).
- Supabase CLI-fetched production migration files: **112 / 112**.
- Reconciliation CSV live mappings and tracked sources: **112 / 112**.
- Normalized SQL-token comparison: **112 / 112 matched; 0 mismatches**.
- CLI duplicate terminal semicolons normalized: **112**.
- The audit completed with the explicit result: `Migration SQL token comparison: PASS (112/112 matched; 112 CLI duplicate terminal semicolons normalized).`

This supersedes the preceding 15 December entry that recorded 98 matches and 14 mismatches. The correction was confined to the comparison tool: formatting and ordinary comments in executable dollar-quoted function/DO bodies are normalized as SQL code, while SQL string literals, quoted identifiers, operators, optimizer hints, and non-code dollar-quoted literals remain significant. Both bare `DO $$...$$` and explicit `DO LANGUAGE plpgsql $$...$$` forms are handled with PostgreSQL's default language preserved; explicitly different languages are not normalized to the default.

The audit is still a conservative lexical comparison, not a PostgreSQL parser, semantic-equivalence proof, fresh replay or verification of current database objects. It used read-only migration fetch/list and local comparison. The audit output confirms **no database mutation command was run**. No migration repair, push, replay, production DDL, ledger update, data write or APK build occurred.

**Next gate:** proceed with Compose instrumentation/emulator validation on the current `main` source. Keep the production migration no-write boundary. The two tracked-only SQL sources remain unapplied, and deployment ordering/replayability remains unresolved.

## 21 December 2026 — Legacy offset feed privacy forward-fix prepared

- Confirmed the legacy authenticated `public.nexo_posts_get_feed(integer,integer)` implementation originated in the tracked-only `posts_foundation` source and is still callable, although the current Home UI uses the cursor feed.
- The old RPC's original query applies its own basic public/friends/followers predicate and returns profile name, username and photo fields without the later shared visibility helper. It therefore bypasses the later profile-lock and mutual-block protections and does not recursively enforce visibility of shared originals.
- Added `20261221100000_nexo_legacy_feed_privacy_hardening.sql` as a forward-only replacement. It preserves the existing 11-column response contract, argument defaults, clamped limit/offset behavior, SECURITY DEFINER mode, empty search_path and authenticated-only EXECUTE grant. It uses `nexo_posts_can_view_post(p.id)` and the existing profile-discovery flags.
- Added eight source-contract tests in `ci/test_legacy_feed_privacy_migration.py`; all eleven passed in a temporary local fixture, including dependency checks for the shared visibility/profile-lock helpers and the existing two-account profile-lock/block assertions. The existing `supabase/tests/social_messaging_integration_test.ts` includes two-account legacy-feed assertions for profile lock and block behavior.
- Added the candidate as a third tracked-only row in the reconciliation CSV and filename-alignment plan. The applied ledger remains 112 rows; this candidate has no live version/name mapping and must not be counted as applied.
- Added the test to the offline publisher-check workflow and Codespaces verification script. Backend migration/test changes are now excluded from the Android APK push workflow so they do not automatically request an APK build.
- **Gate:** static source checks only. No PostgreSQL parse, full replay, two-account execution, production migration, APK build or publication occurred. Keep this migration unapplied until a disposable non-production baseline and two-account acceptance pass. The posts-foundation provenance blocker remains unresolved.


## 21 December 2026 — Current tracked-only inventory reconciliation

A later repository inventory supersedes the earlier 114-file / two-tracked-only snapshots in this document:

- Current `main` contains **115 SQL migration sources** and **115 reconciliation CSV rows**.
- **112** sources map one-to-one to the 112 live migration identities; **3** remain deliberately tracked-only: `20261201120000_posts_foundation.sql`, `20261207090000_nexo_friend_request_group_invitation_push.sql`, and `20261221100000_nexo_legacy_feed_privacy_hardening.sql`.
- All **115** tracked filename prefixes are unique. The 112 mapped filenames reproduce the reconciled live migration order; the three held candidates are excluded from that applied-order calculation.
- The third candidate is a forward-only compatibility/privacy fix. Its presence in Git does not mean it is applied. The two original tracked-only sources also remain absent from the ledger.
- The posts-foundation provenance finding is unchanged: its introduction commit and plausible 12:00 sequence slot are known, but no authoritative deployment event or ledger statement proves it ran. Keep it held; do not replay, renumber, mark applied, or invent a baseline.

Earlier 114/2 and 113/2 counts above are retained as dated audit snapshots, not current inventory. No production migration or database operation was performed by this reconciliation.
