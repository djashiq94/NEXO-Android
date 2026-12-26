

## 26 December 2026 — Transitive story and session dependency review

- Re-fetched the relevant migration sources from GitHub main and traced the story foundation's helper graph: feed and Storage-path access both delegate to the story audience helper; that helper depends on owner/viewer profile status, both block directions, normalized friendship pairs, and viewer-to-owner follow direction. Story creation additionally checks Storage bucket/path/owner and metadata size.
- Traced per-session behavior: device registration binds the device to JWT session_id; session listing reads auth.sessions; revocation locks and deletes the target user's Auth session, disables devices bound to that session, and writes a security event. The migration replaces the PostgREST pre-request hook with a live-session check; the later forward-only hardening migration moves the final hook/helper into private.
- Extended docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with these chains, runtime implications, and the explicit remaining upstream notification-trigger/call-graph work. Updated README.md to point to the new evidence.
- **Verification:** GitHub main source inspection and documentation update only. No SQL parser, Python suite, PostgreSQL fixture, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run. This is not runtime validation.
- **Blockers unchanged:** disposable Data API returns HTTP 402 exceed_storage_size_quota; GitHub Actions PostgreSQL jobs still fail before runner allocation; authoritative pre-history schema provenance remains unresolved.
- **Safety:** production database and live data untouched; no secrets, quota/billing changes, APK build/release, or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** enumerate upstream notification trigger producers and complete remaining policy/trigger-to-function edges, then map each to focused-fixture versus genuine Supabase runtime coverage.


## 26 December 2026 — Notification producer and audit dependency review

- Inspected the in-app notification center, notification audit trigger, push-block guard, remaining-notification features and mentions/birthdays/story-view migration sources.
- Traced notification producer paths for friend requests/acceptance, group invitations, direct/group messages, post reactions/comments, follows, mentions, story views, missed calls, daily birthdays and system announcements. Mapped each path to the central inbox writer and, where present, push enqueue.
- Confirmed the later push-block-guard migration replaces friend-accept/reaction/comment producer definitions so push enqueue occurs only when the central writer returns a notification ID. This migration-order dependency must be validated against the final function definition, not the earlier migration body.
- Traced the explicit member_notifications audit trigger to nexo_capture_diagnostic_audit(), which attributes authenticated actors and stores operation/changed-column metadata rather than row values. The generic trigger-installation loop applies only to public tables existing at that migration point; later tables need explicit trigger coverage.
- **Verification:** GitHub source inspection and documentation update only. No SQL/Python test, PostgreSQL runtime, migration replay, Auth/Storage/Realtime request, cron execution or pg_net dispatch ran.
- **Remaining:** verify final trigger bindings, producer suppression/idempotency, cron execution, and audit behavior in disposable PostgreSQL. The disposable Data API quota restriction and hosted runner allocation blocker remain unchanged. Production remains untouched; no APK build/release or branch creation. Milestone remains OPEN.
