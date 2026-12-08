# Migration filename and live-ledger order reconciliation

**Audit date:** 8 December 2026  
**Scope:** Read-only comparison of `docs/MIGRATION_RECONCILIATION.csv`, tracked migration filename prefixes and the live Supabase migration ledger for project `ruerfdxpbywfyqtgzopi`.

## Verified inventory

- Tracked repository migration files: **113**.
- Live Supabase migration ledger rows: **112**.
- Tracked files mapped to a live ledger row by canonical migration name: **111**.
- Exact version-and-name matches: **35**.
- Name-mapped but version-mismatched tracked files: **76**.
- Tracked files without a live ledger row: **2** — `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- Live-only ledger row: **1** — `20261202052806 / nexo_call_lifecycle_reliability`.

These counts reconcile as 35 + 76 = 111 mapped tracked files, plus two tracked files absent from the ledger; the live ledger contains the 111 mapped rows plus one live-only row.

## Additional filename-prefix collisions

The 113 tracked SQL files contain only 108 distinct 14-digit filename prefixes. Four prefixes are reused by multiple files:

| Prefix | Files sharing the prefix |
|---|---|
| `20261202100000` | `nexo_call_participant_leave_finalize`; `nexo_custom_friend_list_audience` |
| `20261202120000` | `nexo_call_atomic_lifecycle_transitions`; `nexo_member_follow_list_view` |
| `20261202130000` | `nexo_call_transition_preserve_historical_join`; `nexo_chat_theme_preferences`; `nexo_posts_comment_management` |
| `20261202140000` | `nexo_conversation_shared_albums`; `nexo_read_receipt_privacy` |

This is five excess files beyond one file per unique prefix. The shared prefixes do not provide a unique timestamp order between those files. The lexical filename tie-break used for the comparison below is analytical only; it is not a verified historical deployment order.

## Relative-order comparison

For the 111 name-mapped tracked migrations, the audit compared tracked filename order (14-digit prefix, then filename as a deterministic tie-break) with the order of the corresponding records in the live migration ledger.

- **11 adjacent order descents** occur in the tracked-file sequence: a file that appears later by tracked filename prefix has an earlier position in the live ledger than the preceding mapped file.
- Across all mapped file pairs, there are **203 relative-order disagreements** between tracked filename order and live-ledger order.
- Representative examples:
  - `20261201181149_nexo_message_gif_storage_mime_support.sql` maps to live version `20261201181149`, but the later tracked file `20261201211500_nexo_message_requests_foundation.sql` maps to earlier live version `20261201151722`.
  - `20261202064100_nexo_call_provider_cleanup_queue.sql` maps to `20261202064310`, while the later tracked `20261202080000_nexo_call_expiry_tracks_historical_join.sql` maps to `20261202054049`.
  - `20261203043614_nexo_public_app_update_bucket.sql` maps to `20261203043614`, while the later tracked `20261203050000_nexo_notification_push_block_guard.sql` maps to `20261203030816`.
  - `20261203182102_nexo_posts_get_feed_favorites.sql` maps to `20261203182102`, while the later tracked `20261203190000_nexo_profile_photo_albums.sql` maps to `20261203170106`.

The 203 figure counts pairs whose relative order differs; it is not a count of failed migrations or proof that a specific schema object is incorrect. The 11 adjacent descents are the sequence boundaries visible directly in the tracked-file order.

## Safety interpretation and required next steps

This is more than a uniform version-offset problem. The combination of 76 version mismatches, four duplicate local prefixes, 11 adjacent descents, 203 pairwise order disagreements, two missing tracked ledger entries and one live-only row means that bulk-renaming files, inserting guessed ledger rows, deleting ledger history, or replaying the current migration directory could change migration order or reapply historical DDL.

Do not:
- mass-renumber or rename migration files to make their prefixes resemble the live versions;
- insert, delete or edit live migration-ledger rows;
- replay either missing migration or the live-only migration based only on filename or partial catalog equivalence;
- apply a new production migration until the historical sequence is reconciled.

Next safe evidence sources are a trusted Supabase CLI/deployment working copy, version-controlled migration backups, or verified deployment artifacts that preserve the original migration files and exact applied order. Once recovered, reconcile the full ordered sequence in a disposable non-production project and run the security/integration suites before authoring forward fixes.

**No live database object, ledger row, user data, Edge Function or repository migration SQL was changed during this audit.**


## Supabase guidance cross-check

The current Supabase troubleshooting guide states that migrations are applied sequentially, identifies timestamp conflicts as a migration-order problem, and says migration files should have unique timestamps; it also warns that later changes must receive later timestamps when they depend on earlier changes: [Supabase — Troubleshooting, “Migration order problems”](https://supabase.com/docs/guides/deployment/branching/troubleshooting#migration-order-problems). This independently supports treating the four duplicate-prefix groups and the measured relative-order drift as a replay blocker. The guidance's general rename/reset advice must not be applied blindly here because the live production ledger and historical deployment order are not yet reconciled.

## Non-production environment availability

A fresh read-only Supabase project inventory for the connected account returned one project, `NEXO` (`ruerfdxpbywfyqtgzopi`), and `list_branches` returned no development branches. This means no isolated non-production project or Supabase development branch is currently exposed by the connected account tools. It does not prove that an unrelated external project does not exist. Do not create a new project or branch as part of this audit; first settle the migration recovery path and obtain owner authorization for any new infrastructure or spend.


## Preventing additional filename collisions

Added `ci/check-migration-filenames.sh` and fixture regression coverage in `ci/test-migration-filenames.sh`. The guard:
- validates every top-level migration filename against the 14-digit timestamp plus lowercase snake-case format;
- permits only the exact four documented historical collision groups, and checks their exact membership so files cannot be added to or silently removed from those groups;
- rejects any new duplicate timestamp prefix.

The GitHub Actions workflow runs the fixture test and repository check immediately after checkout. The Codespaces APK builder runs the same checks before Gradle wrapper verification or Android build setup.

Validation performed for this change:
- `bash -n` passed for both scripts.
- The fixture test passed: it accepted the documented baseline and rejected a new duplicate timestamp, a malformed filename, a removed legacy group member and an extra file added to a legacy collision group.
- The tracked reconciliation CSV was checked against the naming rule: all 113 tracked SQL filenames are well-formed, with 108 distinct prefixes and exactly the four documented duplicate groups.
- The real GitHub-hosted workflow has not executed the new steps yet; Build #1713 failed before checkout. The next working CI or the owner's Codespaces assembly will run the checks against the checked-out tree.

This guard prevents future collisions but does not repair historical ledger ordering, prove actual production deployment order, or authorize migration replay.


## Additional live object family — registration rate-limit database source

The migration-order inventory above counts only tracked migration files and live migration-ledger records. A separate current-live schema review confirms `public.nexo_registration_check_limits` and `public.nexo_check_registration_availability(text,text,text)` exist, but no corresponding tracked migration source or named migration-ledger row has been recovered. A prior-session catalog export contains the full RPC definition and its normalized body was verified to match the live catalog exactly. The table's exact columns, primary key, RLS/policy state, table ACL, RPC ACL and later generic diagnostic trigger have also been documented in [EDGE_FUNCTION_SOURCE_AUDIT.md](EDGE_FUNCTION_SOURCE_AUDIT.md).

This recovery narrows the unknowns to the original table/function migration and its deployment ordering/side effects; it does not resolve the migration history. It is deliberately excluded from the 113 tracked-file / 112 live-ledger arithmetic above because no source migration file or corresponding ledger record has been identified. Do not synthesize a historical migration or use this partial definition export as permission to apply DDL.
