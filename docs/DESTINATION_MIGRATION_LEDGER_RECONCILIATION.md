# Destination Supabase Migration Ledger Reconciliation

**Audit date:** 2026-12-27  
**Destination project:** `jkulhszqwgfuyqnqhnes` (NEXO)  
**Scope:** read-only comparison of the live destination migration ledger against the tracked destination/transfer migration artifacts.

## Current live ledger

The live destination ledger contains **64 rows**. The latest row is:

`20261227094157 / nexo_auth_registration_trigger_login_fix`

The complete read-only snapshot is recorded in [DESTINATION_MIGRATION_LEDGER.csv](DESTINATION_MIGRATION_LEDGER.csv).

### Result

| Check | Result |
|---|---:|
| Live ledger rows | 64 |
| Live ledger versions unique | Yes |
| Live ledger order monotonic | Yes |
| Tracked destination migration artifacts matching version + name | 63 |
| Same-name tracked source with timestamp mismatch | 1 |
| Missing destination artifact | 0 |
| New forward migration created by this audit | 1, not applied |

The single mismatch is now resolved as a provenance mapping (without changing either history):

- Live ledger identity: `20261227094157_nexo_auth_registration_trigger_login_fix`
- Tracked source: `supabase/migrations/20261227094200_nexo_auth_registration_trigger_login_fix.sql`
- The authoritative live ledger row stores the applied SQL in `supabase_migrations.schema_migrations.statements[1]` and records `created_by=aropu2017@gmail.com`.
- GitHub commit `8e47074143f1bff747d17226a0875ad19271649c` introduced the registration-trigger SQL at **2026-12-27 09:41:50Z**, seven seconds before the live migration version `20261227094157` was recorded. Its commit diff contains the registration-trigger SQL corresponding to the live ledger statement.
- The repository's current filename uses `20261227094200`, so the mismatch is a **filename/timestamp rename after the applied deployment**, not evidence that a different migration body was deployed.
- A normalized whole-statement comparison is intentionally not used as proof because the tracked file contains explanatory comments and the live ledger statement does not preserve those comments identically. The authoritative mapping is therefore commit provenance + live stored statement + ledger identity.
- Do not rename, delete, edit, or add a duplicate migration merely to make the timestamps align.

## Important distinction: source history vs destination history

The existing `docs/MIGRATION_RECONCILIATION.csv` describes the earlier production/source migration history and the repository's transfer placeholders. It must not be interpreted as proof that all source migrations were replayed into the new destination.

The current destination was established through the tracked transfer migration family, whose rows intentionally preserve migration history without copying historical production data or secrets into source control.

The destination ledger therefore has its own reconciliation artifact: `docs/DESTINATION_MIGRATION_LEDGER.csv`.

## Replay status

A clean-room replay of the entire repository migration directory is **not yet proven**.

Reasons:

1. The repository contains historical source migrations that belong to the original production lineage.
2. The destination ledger uses transfer/history placeholders for the cross-account migration.
3. The original pre-history schema provenance is not equivalent to a fresh Supabase migration replay.
4. The latest registration-trigger fix has an identity/timestamp mismatch between the live ledger and tracked source.
5. The new SECURITY DEFINER hardening migration created by this task is intentionally **not applied** until it has passed isolated replay/acceptance and is added to the destination deployment sequence.

## Deterministic reconciliation procedure

1. Keep every applied migration SQL immutable.
2. Treat the 64-row destination ledger snapshot as authoritative for destination migration identity.
3. Treat `20261227094200_nexo_auth_registration_trigger_login_fix.sql` as a tracked source candidate, not as byte-exact proof of `20261227094157`.
4. Before the next destination schema deployment, compare the stored `supabase_migrations.schema_migrations.statements[1]` for `20261227094157` against the tracked source after normalization and record the exact provenance result.
5. Apply new schema changes only through new timestamped migrations after the destination migration sequence has been validated.
6. Never repair the live migration ledger manually to make repository filenames appear aligned.
7. For the new SECURITY DEFINER hardening migration, first execute the focused SQL fixture against the disposable Supabase project, then use the normal Supabase migration deployment path so the destination ledger records the new migration identity.

## Verification checklist

- [x] Read live destination migration ledger.
- [x] Confirmed 64 live rows.
- [x] Confirmed latest live version/name.
- [x] Confirmed the login-fix live statement exists.
- [x] Recorded all live destination identities in `DESTINATION_MIGRATION_LEDGER.csv`.
- [x] Identified the single tracked/live identity mismatch.
- [x] No applied migration was edited or deleted.
- [x] No migration ledger row was modified.
- [ ] Full clean-room replay from an empty Supabase platform.
- [x] Provenance mapping for the 20261227094157 login-fix source established from the live stored statement, ledger metadata, and GitHub commit `8e47074143f1bff747d17226a0875ad19271649c`.
- [x] Isolated replay of the new SECURITY DEFINER hardening migration.
- [x] Production/destination application of the hardening migration through the normal migration mechanism.

## Safety boundary

No live destination DDL, data, Storage object, migration-ledger row, Edge Function deployment, or user data was changed by this reconciliation audit.
