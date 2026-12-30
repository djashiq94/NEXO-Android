# NEXO Privacy Preview Audit Log

This file records the bounded continuation of the Profile/View-as-Others privacy investigation. It is an audit trail, not authorization to deploy pending database migrations.

## 01 — Preview contract scope

The Android client calls `nexo_get_my_profile_preview_v2(p_viewer_user_id)` and decodes one `NexoOtherMemberProfile`. The audit scope is limited to this existing contract; no alternate privacy engine or duplicate profile model is introduced.

## 02 — Public preview semantics

A null viewer represents the public audience. The client already sends JSON null for `p_viewer_user_id`; no client-side audience bypass is added.

## 03 — Friend preview semantics

A non-null viewer represents a selected member. Authorization must remain server-side; the client must never infer friendship as permission.

## 04 — Block exclusion

Preview authorization must exclude blocked relationships on the server. The Android layer treats a failed or unavailable preview as unavailable rather than attempting a fallback query that could reveal data.

## 05 — Profile-lock boundary

Profile-lock behavior remains owned by the server preview contract. No client-side override is added for locked profiles.

## 06 — Profile visibility default

The migration contract uses a conservative `friends` default for profile visibility. The client does not invent a more permissive default.

## 07 — Date-of-birth visibility

Date of birth remains governed by the server audience rule, with `only_me` as the conservative default. The preview model accepts null when the field is filtered.

## 08 — Friend-list visibility

Friend-list visibility remains a server decision, including custom audiences. The client does not enumerate or synthesize a custom audience during preview.

## 09 — Custom audience boundary

Custom friend-list membership must be checked by the database contract. The Android preview path only renders the returned payload.

## 10 — Workplace visibility

Workplace visibility is expected from the forward-only profile work/education migration. Destination deployment remains blocked pending provenance and isolated authorization evidence.

## 11 — Education visibility

Education visibility follows the same server-side field-level rule as workplace visibility. No direct `member_private` read is used as a preview fallback.

## 12 — RPC execution grants

The reviewed migration contract grants preview RPC execution to `authenticated` and revokes it from `public` and `anon`. No client change weakens these grants.

## 13 — Search-path hardening

The owner-only preview migration contract requires an empty search path for the security-definer function. This is a migration invariant, not a client responsibility.

## 14 — Owner identity

The preview contract binds ownership to `auth.uid()`. The Android caller cannot supply an owner identity to impersonate another account.

## 15 — Viewer identity

The viewer ID is an audience input, not an authorization credential. Server authorization must independently validate the viewer relationship.

## 16 — AAL2 boundary

The destination `profile_privacy` policy includes the existing restrictive MFA/AAL2 helper. No preview or save fix may bypass that policy.

## 17 — Save error recovery

Privacy Save exceptions now pass through `nexoUserMessage`, so authorization failures provide session/two-step recovery guidance instead of raw backend text.

## 18 — Preview error recovery

Preview failures use a safe audience-independent fallback stating that privacy settings remain in effect. Database diagnostics are not rendered.

## 19 — Diagnostic suppression

The `PostgrestException` schema-cache case is explicitly covered by JVM regression testing. Technical markers are classified before generic `does not exist` wording.

## 20 — Profile payload model

`NexoOtherMemberProfile` contains the preview fields required by the current client: identity, media, basic profile fields, relationship flags, counts, and visibility booleans.

## 21 — Destination schema delta

Read-only destination inspection previously showed the preview RPCs and work/education visibility columns absent. This remains a deployment blocker, not a reason to weaken the client.

## 22 — Migration provenance

The forward-only preview migrations are source candidates only. The source migration ledger/provenance remains insufficient for production deployment.

## 23 — Migration reconciliation

`docs/MIGRATION_RECONCILIATION.csv` records both preview migrations as not applied to the destination. The audit preserves that status.

## 24 — No backfill invariant

The work/education migration contract is designed without profile-data backfill or mutation of existing private rows. Production deployment remains separately blocked.

## 25 — No duplicate-system invariant

The preview work reuses existing profiles, privacy, relationship, and audience structures. No parallel social graph or privacy store is authorized.

## 26 — Filename integrity

Migration filenames remain forward-only and must pass the repository migration filename/reconciliation guards before CI acceptance.

## 27 — Universal APK boundary

Android release validation remains exactly one universal APK containing all four supported ABIs. Privacy work must not introduce release variants.

## 28 — Publication boundary

Push-triggered CI does not publish the APK. Publication remains restricted to an explicitly authorized manual `workflow_dispatch` with `publish_release=true`.

## 29 — Physical verification boundary

Current evidence remains source-reviewed and CI-verified; no claim of physical-device privacy reproduction or production database modification is made.
