# NEXO migration filename alignment plan

**Prepared:** 10 December 2026  
**Status:** PREPARED — NOT APPLIED  
**Scope:** Repository-only planning. No migration files were renamed and no Supabase state was changed.

## Verified input

- Live Supabase ledger: 112 rows.
- Tracked migration directory: 114 SQL files.
- Every live row maps to one tracked source. There are 36 exact filename/version/name matches and 76 filename identity mismatches.
- The separate SQL integrity audit confirms 69 byte-exact source matches and 43 byte-different but token-equivalent sources. The proposed rename operation must preserve each file's Git blob bytes.
- The 112 live versions are unique. The exact proposed target paths in `MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` are unique and conflict with no unrelated existing migration filename.

## Proposed mapped-file alignment

Target convention: `<live_version>_<live_name>.sql`.

| Action | Count |
|---|---:|
| Already exact; no rename | 36 |
| Rename 14-digit prefix only | 59 |
| Rename prefix and filename suffix | 17 |
| Total mapped to live ledger | 112 |
| Unmapped tracked files held unchanged | 2 |

The 76 renames eliminate the four duplicate-prefix groups because each target uses its unique live ledger version. Sorting the 112 aligned files by their 14-digit prefix will then reproduce the live ledger order exactly. The row-by-row current and target paths are in `docs/MIGRATION_FILENAME_ALIGNMENT_PLAN.csv`.

Supabase's [migration list CLI reference](https://supabase.com/docs/reference/cli/supabase-migration-list) says only migration timestamps are compared to identify local/remote differences. The proposed convention aligns both version and name for audit clarity, but the timestamp prefix is the identity used by that command.

## Two tracked-only sources — do not include in the rename batch

### `20261201120000_posts_foundation.sql`

- Git history shows it was added in commit `a5b0127273f1788e76589a774f78f5454b913650` at 2026-12-01 10:16:43 UTC.
- No one of the 112 live migration statements contains the base CREATE TABLE DDL for `public.posts`, `public.post_reactions`, or `public.post_comments`, or the foundation `nexo_posts_create` / `nexo_posts_get_feed` creation statements.
- The live tables nevertheless exist, contain data, have RLS enabled, no table policies and no direct anon/authenticated table privileges. Their schema includes later additions such as `posts.shared_post_id` and `post_comments.parent_comment_id`.
- Crucially, the first recorded migration `20261201102602_nexo_posts_comments_read.sql` creates a comment-read function that joins `public.post_comments` to `public.posts`. The tracked foundation file's prefix is 12:00, later than that dependent migration. The existing evidence does not establish when or how the tables and foundation RPCs first entered production.
- **Decision:** retain the source and its current path; do not assign it a guessed live version, insert a ledger row, replay it, or fold it into an invented baseline. A clean replay of the 112 recorded migrations is not yet proven reproducible. Recover the pre-ledger baseline/deployment artifact before declaring migration history replayable.

### `20261207090000_nexo_friend_request_group_invitation_push.sql`

- Git history shows this source was added on 7 December and subsequently amended to add accepted-friend route normalization and remove two legacy push-only triggers.
- It is absent from the live ledger. Current production still has the old push-only insert triggers enabled on both `friend_requests` and `group_invitations`; the current friend-request and group-invitation inbox trigger functions do not enqueue device pushes. The acceptance notification function still uses legacy route metadata.
- The integer-priority overload of `nexo_notifications_record`, the active-device push enqueue function and the event-id queue deduplication index exist. The legacy push-only trigger functions remain non-callable directly by anon/authenticated roles.
- **Decision:** keep it as an unapplied candidate. Do not rename it into the applied history or run it in production. Validate it on an isolated non-production environment with two accounts, notification preferences, blocked-user cases, queue deduplication, acceptance routing and group navigation. When approved, generate a fresh migration timestamp after the current ledger maximum and carry forward the reviewed SQL; do not rely on the stale 7 December prefix.

## Required gates before applying the 76 repository renames

1. Recover authoritative deployment evidence proving whether `posts_foundation` was executed in the candidate 12:00 slot (between the 10:26 comment-reader function migration and the 16:06 media-attachment ALTER migration), or whether the base schema predated this ledger snapshot. If provenance cannot be recovered, design and validate a separate non-production bootstrap/baseline without changing production. Do not fabricate a production ledger row or baseline from the current schema.
2. Prepare an isolated, disposable non-production database. The connected account currently exposes only the production NEXO project for this work; no branch/project is authorized for replay.
3. Review the complete `MIGRATION_FILENAME_ALIGNMENT_PLAN.csv` and verify the intended exact version/name mapping.
4. Apply all 76 path changes in one atomic Git tree commit on the existing `main` branch. Preserve all 112 mapped source blobs byte-for-byte; do not edit SQL bodies. Update `MIGRATION_RECONCILIATION.csv`, the source/order audit manifests, the filename guard and its fixture tests in the same commit.
5. Run the static filename and reconciliation guards, verify the Git blob IDs are unchanged, and use `supabase migration list --remote` only after an IPv4-compatible Session pooler URL is securely configured. The read-only CLI list must show 112 matching applied versions and the two tracked-only files as local-only.
6. Do not use `migration repair`, `db push`, `db reset --linked`, production DDL or production replay as part of alignment. A read-only list result is not a replay test.

## Current disposition

- **Filename plan:** complete and collision-free.
- **Repository rename:** intentionally not applied.
- **Production migration ledger/schema:** unchanged.
- **Replayability:** blocked by unresolved posts baseline provenance.
- **Social push:** pending isolated two-account regression.


## 10 December 2026 — Posts dependency-window refinement

A focused scan of all recorded statements that reference `public.posts`, `public.post_reactions` or `public.post_comments` found:
- `20261201102602 / nexo_posts_comments_read` first creates the comment-reader function and refers to the base posts/comments tables in its PL/pgSQL query.
- `20261201160600 / nexo_posts_media_attachments` is the first live migration whose statement actually alters one of the base post tables.
- The tracked `20261201120000_posts_foundation.sql` timestamp lies between those two live versions. This is a plausible place in the sequence for the missing foundation source, but does not prove it was deployed then or registered in a non-ledger way.

The required evidence is therefore the original application/deployment event for the 12:00 source (or confirmation that the base schema predates the current ledger snapshot). The migration remains tracked-only and is not renamed, replayed or marked applied.


## 10 December 2026 — Historical review and atomic filename alignment

- The original `posts_foundation` Git commit (`a5b0127273f1788e76589a774f78f5454b913650`, 2026-12-01 10:16:43 UTC) has no associated GitHub push-workflow run. Repository workflows are Android/build automation and no Supabase migration-deployment workflow or relevant PR was found. The live migration ledger contains no posts base DDL. The tracked source's 12:00 timestamp fits between the 10:26 comment-reader migration and the first 16:06 posts-table ALTER, but timing alone does not prove that it was executed. Whether the base schema predated the ledger snapshot or was applied manually remains unresolved.
- The tracked friend/group push source is absent from the live ledger and the legacy push-only triggers remain enabled. It remains pending and must be isolated-tested before any deployment.
- Renamed the 76 non-exact, ledger-mapped migration paths to their recorded `<live_version>_<live_name>.sql` identities in a single atomic Git tree commit. The other 36 mapped files were already exact. The two source-only migrations remain at their original paths and are explicitly held out.
- All 112 mapped SQL blob IDs are unchanged; only Git paths changed. The updated filename guard rejects every duplicate 14-digit prefix; the updated reconciliation guard requires each mapped path to equal the live ledger version/name. Current order audit is 0 adjacent descents / 0 pairwise disagreements, and all 114 tracked prefixes are unique.
- This does not prove fresh replay. A CLI read-only migration list should show 112 mapped applied versions plus two local-only candidates. Do not run `supabase db push`, migration repair, reset-linked or production DDL while either tracked-only source remains pending and until an isolated non-production replay is available.

## 10 December 2026 — Post-alignment remote identity verification

- Owner-run Codespaces validation passed: 13 reconciliation-guard tests; static inventory reports 114 tracked SQL files, 114 CSV rows, 112 mapped/exact, zero mismatches, two tracked-only and zero live-only rows. All 114 migration filename prefixes are unique.
- A fresh read-only migration listing from the connected NEXO project returned 112 applied migration identities. The complete remote (version, name) set matches the 112 mapped rows in docs/MIGRATION_RECONCILIATION.csv: 112 exact pairs, zero missing, zero extra, no duplicate remote versions. Every mapped path is <live_version>_<live_name>.sql.
- The two tracked-only sources remain absent from remote history: 20261201120000_posts_foundation.sql and 20261207090000_nexo_friend_request_group_invitation_push.sql. This confirms current ledger identity only; it does not prove the historical execution event for the posts foundation or authorize deployment of either file.
- No database writes or production changes were performed. Continue source provenance and isolated-test planning; keep push, migration repair, linked reset and replay blocked until an isolated non-production target is available.
## 10 December 2026 — Detailed source and live-trigger review

- The live database has three inbox-event trigger bindings that predate the pending push file: friend-request insert, friend-request accepted-status update, and group-invitation insert. The earlier tracked notification-center migration creates those trigger bindings. The pending file does not create new triggers; it replaces the bound SECURITY DEFINER functions.
- The live database still has the legacy push-only insert triggers for friend requests and group invitations. The current inbox handlers for those two event types do not call the enqueue helper; the acceptance handler does. The pending source adds enqueue calls after successful central-writer insertion and drops the two legacy push-only triggers, consolidating the path and avoiding duplicate pushes.
- Read-only catalog inspection confirms the integer and smallint priority overloads of `nexo_notifications_record`, plus `nexo_push_enqueue_to_active_devices`, are present. The helper functions are SECURITY DEFINER, use an empty search_path and deny direct anon/authenticated EXECUTE. No missing trigger binding or missing dependency was found for this source.
- The posts foundation source uses `CREATE TABLE IF NOT EXISTS` and older `CREATE OR REPLACE` RPCs. Since production tables have since been extended and the base feed definition lacks later profile-lock/block enforcement, a late replay could revert behavior without reconciling existing tables. Historical execution remains unresolved; do not replay or mark it applied.
- These findings remain read-only/static. The friend/group push change still needs an isolated two-account run for preference gates, inactive/self/blocked actors, acceptance and invitation routes, deduplication and exactly-once queueing before it can be deployed.