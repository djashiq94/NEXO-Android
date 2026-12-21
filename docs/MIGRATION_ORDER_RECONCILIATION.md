# Migration filename and live-ledger order reconciliation

**Audit date:** 8 December 2026  
**Scope:** Read-only comparison of `docs/MIGRATION_RECONCILIATION.csv`, tracked migration filename prefixes and the live Supabase migration ledger for project `ruerfdxpbywfyqtgzopi`.

## Verified inventory

- Tracked repository migration files: **114**.
- Live Supabase migration ledger rows: **112**.
- Tracked files mapped to a live ledger row by canonical migration name: **112**.
- Exact version-and-name matches: **36**.
- Name-mapped but version-mismatched tracked files: **76**.
- Tracked files without a live ledger row: **2** — `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- Live-only ledger rows: **0**. The original `20261202052806 / nexo_call_lifecycle_reliability` SQL is now restored to source.

These counts reconcile as 36 + 76 = 112 mapped tracked files, plus two tracked files absent from the ledger; all 112 live ledger records now map to a tracked SQL source file.

## Additional filename-prefix collisions

The 114 tracked SQL files contain only 109 distinct 14-digit filename prefixes. Four prefixes are reused by multiple files:

| Prefix | Files sharing the prefix |
|---|---|
| `20261202100000` | `nexo_call_participant_leave_finalize`; `nexo_custom_friend_list_audience` |
| `20261202120000` | `nexo_call_atomic_lifecycle_transitions`; `nexo_member_follow_list_view` |
| `20261202130000` | `nexo_call_transition_preserve_historical_join`; `nexo_chat_theme_preferences`; `nexo_posts_comment_management` |
| `20261202140000` | `nexo_conversation_shared_albums`; `nexo_read_receipt_privacy` |

This is five excess files beyond one file per unique prefix. The shared prefixes do not provide a unique timestamp order between those files. The lexical filename tie-break used for the comparison below is analytical only; it is not a verified historical deployment order.

## Relative-order comparison

For the 112 name-mapped tracked migrations, the audit compared tracked filename order (14-digit prefix, then filename as a deterministic tie-break) with the order of the corresponding records in the live migration ledger.

- **12 adjacent order descents** occur in the tracked-file sequence: a file that appears later by tracked filename prefix has an earlier position in the live ledger than the preceding mapped file.
- Across all mapped file pairs, there are **204 relative-order disagreements** between tracked filename order and live-ledger order.
- Representative examples:
  - `20261201181149_nexo_message_gif_storage_mime_support.sql` maps to live version `20261201181149`, but the later tracked file `20261201151722_nexo_message_requests_foundation.sql` maps to earlier live version `20261201151722`.
  - `20261202064310_nexo_call_provider_cleanup_queue.sql` maps to `20261202064310`, while the later tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` maps to `20261202054049`.
  - `20261203043614_nexo_public_app_update_bucket.sql` maps to `20261203043614`, while the later tracked `20261203030816_nexo_notification_push_block_guard.sql` maps to `20261203030816`.
  - `20261203182102_nexo_posts_get_feed_favorites.sql` maps to `20261203182102`, while the later tracked `20261203170106_nexo_profile_photo_albums.sql` maps to `20261203170106`.

The 204 figure counts pairs whose relative order differs; it is not a count of failed migrations or proof that a specific schema object is incorrect. The 12 adjacent descents are the sequence boundaries visible directly in the tracked-file order.

## Safety interpretation and required next steps

This is more than a uniform version-offset problem. The combination of 76 version mismatches, four duplicate local prefixes, 12 adjacent descents, 204 pairwise order disagreements and two tracked files without live ledger rows means that bulk-renaming files, inserting guessed ledger rows, deleting ledger history, or replaying the current migration directory could change migration order or reapply historical DDL.

Do not:
- mass-renumber or rename migration files to make their prefixes resemble the live versions;
- insert, delete or edit live migration-ledger rows;
- replay either tracked-but-unapplied migration based only on source presence or partial catalog equivalence;
- apply a new production migration until the historical sequence is reconciled.

The live-only call migration source is recovered directly from the read-only `supabase_migrations.schema_migrations.statements` record and restored as a tracked SQL file. The remaining safe path is to use the current Supabase CLI in a linked working copy to compare local and remote history read-only, verify the exact migration sequence and investigate the two tracked files absent from the ledger. Only after that work should a disposable non-production project replay the intended files and run security/integration suites. Do not use `migration repair`, `db push` or a guessed baseline to make the current histories appear aligned.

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


## 8 December 2026 — Live-only call lifecycle migration residual scheduler

A deeper read-only comparison narrows the migration's surviving footprint but confirms one concrete live-only side effect:

**Active expiry cron job not represented in tracked migrations**
- Live `cron.job` contains job ID `4`, owner `postgres`, name `nexo-call-expiry-every-minute`, schedule `* * * * *`, active `true`, command `select public.nexo_calls_expire_stale_invitations();`.
- A repository-wide GitHub code search for the exact job name returned no match. Search for `cron.schedule` found only the tracked Stories expiry, call-provider cleanup, message-expiry and daily-birthday schedules; none creates the call-expiry job.
- Tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` defines/revokes/grants the expiry RPC but does **not** create or update a cron schedule. Therefore the live schedule cannot be reproduced from that tracked file.

**What the deeper catalog comparison does establish**
- Live `call_sessions` and `call_participants` columns, baseline constraints and indexes match `20261202033109_nexo_audio_video_calls.sql`.
- Live `call_provider_cleanup_jobs`, its columns/constraints/index, service-role queue/claim/complete/fail functions, terminal-status enqueue trigger and provider-cleanup cron are explained by `20261202064310_nexo_call_provider_cleanup_queue.sql`, including that migration's terminal-call backfill.
- The live bodies of `nexo_calls_expire_stale_invitations`, `nexo_call_participant_leave`, `nexo_call_transition` and `nexo_call_queue_provider_cleanup` match their corresponding tracked later migration definitions after whitespace normalization.
- The additional `nexo_diagnostic_audit_trigger` overlays on the call tables are introduced by the tracked app-wide diagnostic audit migration. The missed-call notification function/trigger are introduced by tracked notification migrations. The AAL2 policy overlay is part of the later tracked MFA enforcement migration. These later overlays are not attributed to the live-only lifecycle row.

**Interpretation:** several live lifecycle routines were replaced or extended by later tracked migrations, but the active call-expiry cron schedule remains a production side effect for which no tracked migration source has been found. This is enough to reject the claim that the live-only migration is fully superseded. Do not synthesize a migration, remove/unschedule the production job, baseline the row, or mark it reconciled. Its original source, precise introduction time/order and any remaining historical DDL/backfill effects remain unknown.

No production database, cron job, migration ledger row, table, function, grant or user data was changed.


### Expiry scheduler runtime evidence (read-only, 8 December 2026)

The live cron.job row is not merely configured: the cron.job_run_details snapshot for job ID 4 reports **1,440 runs in the preceding 24 hours, all 1,440 succeeded and zero non-successful runs**. First inspected run: 2026-12-07 04:17:00.046525+00; latest inspected run: 2026-12-08 04:16:00.153515+00; average runtime approximately 0.0129 seconds; longest runtime approximately 0.371 seconds.

This proves the live expiry scheduler is actively executing. It does not prove that any call rows were expired: pg_cron's return_message = '1 row' reports the single scalar function-result row, not the integer value returned by the expiry function. No call/session row contents were queried for this check.

The scheduler's creator remains unknown. The missing live-only migration is temporally adjacent in the ledger, but absent tracked source alone cannot distinguish a migration-created job from a manual dashboard/SQL operation. Keep the scheduler as an unexplained live side effect and preserve the no-baseline/no-replay gate.


## GitHub pull-request history check — live-only call migration

A search of all pull requests in the current repository for `call`, `calling`, `RealtimeKit`, `audio video`, `expiry`, `cron`, `provider cleanup`, `missed call` and `nexo_call_lifecycle_reliability` found only PR #2 (“Add app-wide diagnostics and improve call/realtime tracing”) for call/RealtimeKit terms. Its merged diff contains the app-wide diagnostics/audit migration and Android tracing changes, but no `nexo-call-expiry-every-minute` cron definition and no `nexo_call_lifecycle_reliability` source file. No call-expiry/provider-cleanup PR was found in the repository's available PR search results.

This confirms the currently accessible PR record does not recover the missing migration, but does not exclude a manually applied SQL script, a deleted branch/commit outside the PR search index, or a deployment artifact not stored in GitHub. Keep the live-only migration unresolved.


## 9 December 2026 — CLI v3-safe read-only ledger recheck

- A fresh read-only Supabase project check reports NEXO as `ACTIVE_HEALTHY` on PostgreSQL `17.12.0.002`.
- The Supabase migration-list API returned **112** live records, latest `20261206035038 / nexo_messaging_idempotent_text_send_contract_fix`.
- Reconciled the current CSV's full `live_version + live_name` pairs against the live ledger: **113** tracked SQL files; **111** mappings present in the live ledger; **35** exact timestamp-and-name matches; **76** mapped version drifts; **2** tracked files without a live ledger row (`20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`); and **1** live-only row (`20261202052806 / nexo_call_lifecycle_reliability`). No tracked CSV mapping was stale. These counts agree with the earlier reconciliation; they do not explain the original deployment order or recover missing historical SQL.
- Supabase's 4 November 2026 CLI v3 breaking-change notice says database commands, including `migration list`, target the local stack by default. For the next **read-only remote** CLI comparison, first check `supabase --version`, ensure the intended project is linked, then use `supabase migration list --remote`. Do not rely on the CLI v2 default or omit the target flag. The current Supabase CLI reference describes the command as comparing local migration files with the remote `supabase_migrations.schema_migrations` history.
- Do not use `migration repair`, `db push`, `db pull`, `db reset` or any DDL to force the histories to match. The missing live-only call migration still has an unexplained active expiry-cron side effect, so its provenance gate stays open.
- Evidence sources: [Supabase CLI v3 breaking-change notice](https://supabase.com/changelog?types=breaking-change) and [Supabase migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list).
- This was a metadata/catalog/CSV comparison only. No migration command was run, no migration file was altered, and no live database object or ledger record was changed.

## 9 December 2026 — Static migration-report inventory guard

A repository-side validation guard was added at ci/migration_reconciliation_guard.py, with its standard-library regression suite in ci/test_migration_reconciliation_guard.py. The guard checks that every top-level tracked SQL migration has exactly one CSV local_file row, that there are no unknown or duplicate local rows, that live migration versions/names are syntactically valid and versions are unique, and that each version_and_name_exact value is arithmetically consistent with the recorded local filename and live version/name pair. It also validates the two classes of intentionally unmatched record: tracked files with no live-ledger mapping and live-only ledger rows.

The latest repository-tree/CSV inspection found 113 tracked SQL files and 113 corresponding local-file rows, 111 mapped records (35 exact and 76 non-exact), two tracked files without a live mapping, and one live-only row. The guard is wired into the Codespaces APK builder and Android Actions workflow. Its fixture suite completed 11 cases in an isolated scratch runtime; the repository-backed test was skipped there because no complete checkout was mounted. A current-main Codespaces run is still needed to execute all 12 test methods, including the live repository CSV/file check.

Scope boundary: this guard validates only the local migration inventory and its checked-in report. It does not query Supabase, prove whether a migration executed, establish deployment order, validate SQL object equivalence, recover the live-only call lifecycle migration or explain the active nexo-call-expiry-every-minute scheduler. The 113/112/111/35/76/2/1 historical reconciliation remains open; no migration, ledger row, schema object or production scheduler was modified.

## 10 December 2026 — Pre-recovery read-only production-ledger recheck (superseded by the source-recovery audit below)

- The connected NEXO project remains `ACTIVE_HEALTHY` on PostgreSQL `17.12.0.002`.
- A fresh Supabase migration-list read returned **112** records, from `20261201102602 / nexo_posts_comments_read` through `20261206035038 / nexo_messaging_idempotent_text_send_contract_fix`. This is unchanged from the 9 December snapshot.
- The repository reconciliation remains **113** tracked SQL files, **111** name-mapped live records, **35** exact timestamp/name matches, **76** mapped version drifts, **2** tracked files without ledger rows, and **1** live-only ledger row (`20261202052806 / nexo_call_lifecycle_reliability`). The two missing tracked rows remain `posts_foundation` and `nexo_friend_request_group_invitation_push`. No new live ledger entry appeared and no existing mapping became reconciled by this check.
- A fresh development-branch inventory returned **zero** Supabase branches. The connected account therefore still exposes no isolated non-production branch/project for destructive SQL or social/messaging integration tests.
- **Decision:** keep the migration replay/baselining gate closed. The 76 version drifts, four historical filename-collision groups, 11 adjacent order descents, 203 pairwise order disagreements, missing tracked rows and unexplained live-only call-expiry scheduler still require trusted deployment artifacts and an isolated replay target. Do not edit the production ledger, apply DDL, remove cron jobs, or create paid infrastructure to bypass the gate.
- This was a read-only metadata check. No schema, migration history, Edge Function, cron job, Storage policy or user data was changed.

## 10 December 2026 — Exact live-history source recovery and updated order audit

A read-only query of `supabase_migrations.schema_migrations` confirmed that this table preserves the full applied SQL in its `statements text[]` column. The record `20261202052806 / nexo_call_lifecycle_reliability` contains exactly one statement and a null rollback array. That exact statement was restored as `supabase/migrations/20261202052806_nexo_call_lifecycle_reliability.sql`; no SQL was executed as part of recovery.

The recovered statement:
- creates the initial `nexo_calls_expire_stale_invitations()` SECURITY DEFINER function with an empty search path and 90-second expiry rule;
- revokes execution from PUBLIC, anon and authenticated, and grants it to postgres/service_role;
- replaces any existing `nexo-call-expiry-every-minute` job with a once-per-minute cron schedule invoking that function.

A live read-only query confirms the scheduler remains active as job ID 4, named `nexo-call-expiry-every-minute`, schedule `* * * * *`, command `select public.nexo_calls_expire_stale_invitations();`. The current live function body is the later historical-join version in tracked `20261202054049_nexo_call_expiry_tracks_historical_join.sql` (it checks `joined_at is not null` and grants execution only to service_role). That later tracked file changes the function body and grant; it does not unschedule or recreate the cron job. This explains the scheduler's source and the later routine overlay without attributing an invented second side effect.

Updated inventory after restoration:
- **114** tracked SQL files; **112** live ledger records; **112** live-to-source mappings.
- **36** exact version/name mappings and **76** mapped version drifts.
- **2** tracked files still absent from the live ledger: `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- **0** live-only ledger rows.
- **109** distinct filename prefixes and the same four documented duplicate-prefix groups.
- Filename-order comparison against live ledger order now shows **12 adjacent descents** and **204 pairwise disagreements**. One additional inversion is directly explained by the recovered file prefix `20261202052806` sorting before the tracked incoming-call-push file prefix `20261202060000`, while the live ledger places incoming-call push (`20261202051440`) immediately before the recovered call-lifecycle record (`20261202052806`). This is evidence of historical filename/order drift, not permission to reorder or repair remote history.

The source restoration and report updates are repository-only. No live schema object, function, grant, cron schedule, migration-ledger row or user data was changed. Migration replay, migration repair, forward DDL, and destructive tests remain blocked until the remaining history/order questions are resolved and an isolated non-production environment is available.

## 10 December 2026 — Applied SQL source recovery (14 byte-exact files)

The live migration-history inventory contains 112 rows, each with exactly one stored SQL statement and no non-empty rollback array. Fourteen mapped historical source files have been restored from the statement payloads and verified byte-for-byte against the corresponding statements[1] value. The complete file/version list is in docs/MIGRATION_SOURCE_DRIFT_AUDIT.md.

This restores the original call-lifecycle cron statement, accepted-message-request preservation, the conversation-album delete RPC, and the original 10,000-character idempotent text-send migration. The later 4,000-character contract-fix migration remains unchanged.

Inventory figures remain 114 tracked files, 112 live rows, 112 mappings, 36 exact timestamp/name matches, 76 version/name drifts, two tracked-only files, zero live-only rows, 109 distinct filename prefixes, 12 adjacent order descents and 204 pairwise disagreements. Source recovery does not reconcile migration timestamp/order drift or decide whether either tracked-only file is safe to apply.

The connected account exposes only production NEXO and no development branches. No SQL was replayed, no migration ledger row was repaired, no forward DDL run, and no production object or user data changed. Continue with the documented Supabase CLI migration-fetch workflow from Codespaces, then complete a full order review and isolated replay only after a non-production target is available.


## 10 December 2026 — Reproducible 112-row filename-order recheck

- Re-read the current live migration list and reconciliation CSV. All 112 live ledger rows map one-to-one to tracked migration files. The two tracked-only files have no live-ledger sequence position and are excluded from pairwise order calculations.
- Compared live ledger order to tracked filename order using the 14-digit prefix and then the full filename as a deterministic tie-break for the four shared-prefix groups. Result: **9 adjacent descents and 204 pairwise order disagreements**. The 36 exact filename/version/name matches and 76 filename drifts remain unchanged.
- The earlier historical note's 12-adjacent-descent figure is not reproduced by this explicit 112-row method; the reason for that three-descent difference is not yet established. The 204 pairwise count is reproduced. Use 9/204 as the current method-defined result and retain the earlier 12 figure only as a historical snapshot until its calculation is traced.
- The per-row sequence, filename rank, displacement and inversion count are recorded in `docs/MIGRATION_ORDER_AUDIT.csv` (commit `814d5b8ec8cb0a5fc3c2984e0b5152963121916a`). Four duplicate-prefix groups and both tracked-only migrations remain unresolved. No migration file was renamed, replayed or edited; no live ledger or production database state was changed.


## 10 December 2026 — Prepared exact filename alignment plan

- Prepared `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and `docs/MIGRATION_TRACKED_ONLY_PROVENANCE.md`. Of 112 ledger-mapped files, 36 already match; propose 59 prefix-only renames and 17 prefix+name renames. All 112 proposed destination names are unique and have no unrelated filename collisions. The four duplicate-prefix groups disappear under the proposed live-version prefixes. The two tracked-only files remain unchanged and outside the rename batch.
- The rename operation is deliberately not applied: the posts foundation's true pre-ledger deployment position is unresolved, and the migration chain is not yet proven replayable from scratch. Once the baseline is recovered and an isolated target is authorized, perform all 76 path changes as one atomic Git tree commit, preserve every SQL blob byte-for-byte, and update the reconciliation CSV, audit manifests, filename guard and tests together.
- Supabase's CLI migration-list reference explicitly says only timestamps are compared between local and remote history. The plan aligns both timestamp and recorded name for provenance clarity; no migration repair, db push, reset --linked, production DDL, schema mutation or ledger edit was run.


## 10 December 2026 — Historical review and atomic filename alignment

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The two source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all 114 tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.


## 13 December 2026 — Refreshed repository inventory and mapped-order verification

A fresh read of the current `main` branch's migration directory and `docs/MIGRATION_RECONCILIATION.csv` confirms the post-alignment state:

- **114** tracked SQL migration files and **114** unique, well-formed 14-digit timestamp prefixes; no duplicate prefixes or malformed filenames.
- **112** CSV mappings have exact local filename / live version / live name identity. The CSV marks all 112 as `yes`.
- **2** tracked-only files remain unmapped: `20261201120000_posts_foundation.sql` and `20261207090000_nexo_friend_request_group_invitation_push.sql`.
- **0** live-only CSV rows.
- Sorting the 112 mapped tracked filenames and their mapped live versions yields identical sequences: **0 mapped-order position mismatches**.

This current inventory supersedes the earlier pre-alignment counts below that described 76 version drifts, four duplicate-prefix groups and nonzero pairwise order disagreements. Those entries are retained as dated historical audit notes, not current-state findings.

The two tracked-only sources remain deployment blockers for different reasons: posts-foundation deployment provenance is unresolved, and friend/group push still requires isolated runtime acceptance. There is still no approval to replay either file or to apply production DDL. This repository inventory check does not establish a fresh end-to-end replay from an empty database.


## 21 December 2026 — Current inventory correction

The historical 114-file / two-tracked-only figures in earlier sections are snapshots from before the legacy-feed privacy forward-fix was added. Current `main` inventory is **115 tracked SQL files / 115 reconciliation rows / 112 live-mapped migrations / 3 tracked-only candidates**. The held candidates are `20261201120000_posts_foundation.sql`, `20261207090000_nexo_friend_request_group_invitation_push.sql`, and `20261221100000_nexo_legacy_feed_privacy_hardening.sql`.

All 115 filename prefixes are unique. Only the 112 mapped files participate in the applied-order comparison; those reproduce the reconciled live order. The three tracked-only sources are excluded and must not be treated as applied. In particular, the legacy-feed file is a forward-only candidate, while the posts-foundation historical deployment provenance remains unresolved. This inventory update does not establish full replayability or authorize migration repair, replay, or production DDL.
