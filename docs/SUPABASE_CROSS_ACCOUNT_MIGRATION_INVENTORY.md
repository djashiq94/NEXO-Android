# NEXO Cross-Account Supabase Migration — Destination Readiness and Source Inventory

**Assessment date:** 26 December 2026  
**Status:** Destination reachable; application migration NOT READY  
**Scope:** Read-only destination catalog/configuration inspection and repository source inventory  
**Production boundary:** The original production project was not queried, exported, modified, paused, or reconfigured during this assessment. No live data or secrets were copied.

## 1. Destination identity and health

| Field | Verified value |
|---|---|
| Supabase organization | `NEXO` |
| Organization ID | `xzxvwxnguftennvkooxv` |
| Destination project | `NEXO` |
| Project ref | `jkulhszqwgfuyqnqhnes` |
| Region | `ap-northeast-1` (Tokyo) |
| Status | `ACTIVE_HEALTHY` |
| PostgreSQL | `17.12.0.012` |

**Region correction:** This destination project is in Tokyo. The separate pre-existing `NEXO-Isolated-DB-Validation` project is the one in Mumbai (`ap-south-1`). Do not confuse the two projects.

The destination organization ID differs from the original NEXO organization's ID, so the new project is under the separately connected destination organization.

## 2. Destination catalog preflight

All checks below were read-only. The destination has Supabase platform schemas and managed objects, but no NEXO application schema has been replayed.

| Area | Observed state | Readiness |
|---|---|---|
| Project/database | Active, PostgreSQL 17.12 | PASS |
| Core roles | `anon`, `authenticated`, `service_role`, `authenticator`, `postgres` present | PASS |
| Auth platform schema | Present; `auth.users` has 0 rows | Platform present; NEXO Auth config unverified |
| NEXO application relations | No tables/views/materialized views in `public` | EMPTY as expected |
| Project migration ledger | Supabase project migration list is empty | EMPTY |
| Auth platform migration history | 85 platform migration records | Not NEXO migration history |
| Storage platform schema | Present; 0 buckets and 0 objects | EMPTY |
| Storage platform migration history | 84 platform migration records | Not NEXO migration history |
| Realtime platform schema | Present; `supabase_realtime` publication exists | Platform present |
| Realtime publication membership | No tables currently published | NOT CONFIGURED |
| Realtime platform migration history | 101 platform migration records | Not NEXO migration history |
| Vault | `supabase_vault` installed; 0 secret metadata rows | EMPTY |
| `pg_cron` | Available version 1.6.4; not installed | BLOCKED |
| `pg_net` | Available version 0.20.4; not installed | BLOCKED |
| PostgREST pre-request hook | `pgrst.db_pre_request` absent; authenticator role config has no hook | NOT CONFIGURED |
| Edge Functions | No functions deployed | EMPTY |
| Security advisor | Two warnings for `public.rls_auto_enable()` EXECUTE grants to anon/authenticated | REVIEW REQUIRED |
| Performance/health advisors | No findings; checks completed | PASS at this snapshot |

Installed extensions observed: `plpgsql`, `pgcrypto`, `uuid-ossp`, `pg_stat_statements`, and `supabase_vault`. The extension catalog lists many more as available; availability is not installation.

The `ensure_rls` DDL event trigger is active and invokes `public.rls_auto_enable()`. The Security Advisor flags that SECURITY DEFINER event-trigger function because its ACL includes anon and authenticated. Do not blindly remove the function or event trigger: review the warning and determine whether its direct EXECUTE grants can be narrowed without breaking the platform's automatic-RLS event-trigger behavior. No ACL change was made.

The 41 relations returned by the all-schema table inventory are Supabase-managed Auth, Storage, Vault, and Realtime objects. Their internal migration rows are platform history, not evidence that NEXO migrations have run.

### Not exposed by the available read-only integration

The current connector did not expose authoritative values for Auth provider settings (email confirmation, OTP, JWT expiry/signing configuration), SMTP, Storage service settings, Realtime service settings, Edge Function secrets, or project-level network/integration configuration. These remain **unverified**, not assumed correct. No API key or secret was retrieved.

## 3. Repository migration inventory

Repository checkpoint inspected: `main`, latest observed commit `880fa4dc41affae7cc0939acef28a5195d22ea1a` (26 December 2026).

The tracked SQL inventory is:

- **117 SQL sources total**
- **112** source identities mapped to the previously reconciled live migration ledger
- **4 tracked-only candidates** whose deployment status must not be inferred from filenames:
  - `20261201120000_posts_foundation.sql`
  - `20261207090000_nexo_friend_request_group_invitation_push.sql`
  - `20261221100000_nexo_legacy_feed_privacy_hardening.sql`
  - `20261226120000_nexo_member_follow_list_profile_lock_enforcement.sql`
- **1 forward-only hardening candidate**:
  - `20261226100000_nexo_mfa_internal_function_hardening.sql`

Do not fabricate migration-ledger rows, rewrite historical timestamps, or promote held candidates into the historical replay without authoritative provenance.

### Critical baseline/provenance blocker

The repository still lacks an authoritative pre-history schema baseline for the social foundation, including complete DDL and security metadata for `profiles`, `friendships`, `user_follows`, `profile_privacy`, and related objects. The earliest mapped migrations already consume some of these objects.

No tracked `seed.sql`, `config.toml`, or authoritative schema-baseline directory was identified. The focused SQL fixtures and Appwrite target schema are deliberately synthetic/partial; they are not substitutes for production DDL. The deployment provenance of `posts_foundation` also remains unresolved.

**Result:** Full ordered migration replay is blocked until a sanitized, authoritative schema-only baseline and matching migration-history evidence are recovered or a separately scoped synthetic bootstrap is explicitly approved as limited validation (not production-equivalent history).

## 4. Edge Function source inventory

Eight Edge Function entrypoints are tracked in `supabase/functions/`:

1. `nexo-call-session` — call session/token and session-security path.
2. `nexo-call-cleanup-worker` — call-provider resource cleanup; Cloudflare RealtimeKit integration.
3. `nexo-message-expiry-worker` — message-expiry worker.
4. `nexo-stories-expiry-worker` — story-expiry worker.
5. `nexo-realtimekit-webhook` — verifies Cloudflare RealtimeKit webhook signatures.
6. `nexo-app-update-publisher` — publishes update artifacts/manifest to Storage after GitHub workflow validation.
7. `nexo-registration-check` — email/mobile registration-availability endpoint.
8. `nexo-push-worker` — FCM push delivery.

The destination currently has **zero deployed functions**. The tracked source audit from 7 December 2026 is a historical deployment snapshot, not a fresh live inventory of the original project. It recorded deployment drift for `nexo-push-worker` and a pending registration-check source hardening change; reconcile these before any deployment.

Source-referenced runtime configuration includes Supabase URL/service-role credentials, the registration endpoint's publishable/anon key, `FCM_SERVICE_ACCOUNT_JSON`, Cloudflare API/account/RealtimeKit app credentials, and a GitHub token for update publishing. These are names/categories only; no values are recorded here. Recreate secrets on the destination through a secure dashboard/secret-management path after source/version review. Never commit them or put service-role/secret keys in the Android client.

## 5. Storage inventory

The source references these bucket identifiers:

- `nexo-profile-media`
- `nexo-message-media`
- `nexo-story-media`
- `nexo-profile-album-media`
- `nexo-post-media`
- `nexo-comment-media`
- `nexo-app-updates`

The destination currently has no buckets or objects. The source inventory does not prove that all seven buckets were created by tracked migrations; in particular, `nexo-message-media` is referenced and altered by later migrations, so its creation provenance must be reconciled. Bucket privacy, MIME allowlists, size limits, object ownership, signed upload/download behavior, and every Storage RLS policy must be reconstructed and tested together.

The update bucket is a legacy Supabase update path; current Appwrite update hosting and the remaining Supabase fallback URLs must be reconciled before deciding whether its objects should be copied.



### 5.1 APK artifact transfer and retention (owner requirement, 26 December 2026)

- **Do not copy historical APK archives** from the original Supabase project, repository folders, old backups, or other storage providers into the destination.
- The destination may receive **at most the four newest eligible APK files** required by the currently supported release/update flow. Determine recency from a fresh source Storage object listing and cross-check each candidate against the authoritative release manifest, version, ABI, checksum, and signing identity before transfer. A timestamp alone does not establish that an APK is a supported release.
- If fewer than four eligible current APKs exist, retain fewer; do not fill the set with obsolete files. If the four newest objects are inconsistent with the current release manifest or ABI policy, stop and reconcile rather than copying them.
- GitHub Actions currently reports zero retained workflow artifacts, and the repository Releases endpoint currently reports no releases/assets. These are not a substitute for inspecting the source Supabase update bucket.
- The repository contains legacy APK cleanup scripts that target the original production project and hard-code an expected inventory of 316 APKs plus four exact keeper paths. They were not run. Treat that inventory as stale until a fresh, authorized Storage listing confirms it. Do not run their destructive apply mode as part of destination migration.
- This retention rule governs **destination migration scope only**. It does not authorize deleting historical APKs from the original production bucket. Source cleanup is a separate destructive operation and remains untouched unless separately authorized.

## 6. Platform dependency map

| Platform area | NEXO dependency | Destination gap / required acceptance |
|---|---|---|
| Auth | `auth.users`, identities, `auth.uid()`, `auth.jwt()`, sessions, MFA/AAL and request claims | Configure Auth deliberately; test email confirmation, OTP, password login, JWT role/claim mapping, MFA, session revocation and user-ID preservation with synthetic accounts |
| PostgREST | RPCs, RLS, grants, exposed schemas and the MFA/session pre-request hook | Configure `pgrst.db_pre_request` only after the final forward-only hook migration is reconciled; test real HTTP requests |
| Storage | Seven source-referenced buckets, object ownership/metadata, signed URLs and policy helpers | Install buckets/policies and test upload/read/delete/ownership/orphan cleanup through Storage API |
| Realtime | Private channels, broadcast/notification/call events and publication membership | Add only the required tables after migration review; test authenticated joins, authorization and actual delivery |
| Vault | Worker URL/key lookup | Keep destination Vault empty until secure destination-specific configuration is approved |
| Cron | Expiry, cleanup and daily notification schedules | Install/configure `pg_cron` only in destination after reviewing exact schedules and commands; test inert/synthetic jobs first |
| pg_net | Push and worker HTTP dispatch | Install/configure `pg_net` only in destination; intercept test requests and prevent external delivery during validation |
| Edge Functions | Eight source entrypoints | Reconcile source/deployment drift, JWT verification modes, imports and secret names; deploy to destination only after database prerequisites and synthetic acceptance |
| External services | Firebase Cloud Messaging, Cloudflare RealtimeKit, GitHub Actions/update publishing | Use dedicated test credentials/endpoints; do not redirect production webhooks or push traffic during readiness work |

SQL fixtures can validate selected function logic, triggers, catalog state and ACLs. They cannot prove Auth API/JWT behavior, PostgREST hook invocation, Storage service semantics, Realtime delivery, scheduled execution, or real outbound HTTP/FCM/Cloudflare behavior.

## 7. Safe migration sequence

1. **Freeze and preserve source evidence.** Keep the original project running and untouched. Obtain an approved sanitized schema-only export and matching migration ledger/history artifact through a controlled owner-approved route. Do not export user data in this phase.
2. **Reconcile source history.** Resolve the pre-history social schema, posts-foundation provenance, the four tracked-only candidates and the forward-only MFA hardening source. Establish the final migration order and replacement definitions.
3. **Prepare destination platform prerequisites.** Confirm supported extension versions and install only the required destination extensions; configure the PostgREST hook, Realtime publication and platform settings from reviewed source. Keep Vault empty and external dispatch inert.
4. **Replay schema in a disposable/synthetic phase.** Apply the reviewed baseline and ordered migration set to a disposable environment first. Compare object definitions, constraints, indexes, RLS, policies, triggers, grants, functions and migration ledger.
5. **Run service acceptance.** Use synthetic Auth accounts and dedicated test credentials to verify Auth/PostgREST, Storage, Realtime, Edge Functions, Cron/Vault/pg_net, push payload privacy, and Cloudflare call lifecycle. Verify rollback/recreation.
6. **Plan data transfer separately.** Only after schema/service acceptance and explicit authorization, plan export/import of production Auth users, application rows, and Storage objects. Preserve stable user IDs and foreign keys; do not copy active sessions or assume existing JWTs remain valid under a new signing configuration. Never copy source Vault secrets blindly. Exclude historical APK archives; transfer no more than the four newest manifest-verified supported APK files, and do not delete source APKs.
7. **Cut over last.** Update Android endpoint/publishable key and any update-manifest/fallback URLs only after destination parity, backup, rollback, and user-session renewal behavior are approved. Keep the old project available as rollback until acceptance is complete.

## 8. Current decision and next target

**Decision:** Destination identity and database reachability are verified. The destination is an empty Supabase platform shell, not a migrated NEXO backend. It is not ready for application migration or Android cutover.

**Next engineering target:** recover the authoritative sanitized pre-history schema and matching migration-history evidence, then produce a reviewed ordered replay manifest. Keep the APK transfer allowlist capped at the four newest manifest-verified supported files; no historical APK archive is in migration scope. In parallel, prepare a destination-only platform prerequisite checklist for `pg_cron`, `pg_net`, PostgREST hook configuration, Realtime publication membership, Auth settings, Storage buckets and Edge Function secret names. Do not apply migrations, install extensions, create buckets, deploy functions, copy data, alter secrets, or switch the Android app until the relevant source and acceptance gates are satisfied.

## 9. Verification and safety record

- Destination project metadata, table inventory, installed extensions, migration ledger, Edge Function list, publication membership, Vault metadata, role presence, PostgREST pre-request setting and Security/Performance/Health advisors were inspected read-only.
- Repository source and documentation were inspected on `main`.
- No migration was applied; no destination DDL/configuration was changed.
- No production query, export, write, pause, reset, or configuration change was made.
- No user data, secrets, APK, or release artifact was copied or built.
- No tests or full migration replay were run as part of this inventory.
