

## 26 December 2026 — Transitive story and session dependency review

- Re-fetched the relevant migration sources from GitHub main and traced the story foundation's helper graph: feed and Storage-path access both delegate to the story audience helper; that helper depends on owner/viewer profile status, both block directions, normalized friendship pairs, and viewer-to-owner follow direction. Story creation additionally checks Storage bucket/path/owner and metadata size.
- Traced per-session behavior: device registration binds the device to JWT session_id; session listing reads auth.sessions; revocation locks and deletes the target user's Auth session, disables devices bound to that session, and writes a security event. The migration replaces the PostgREST pre-request hook with a live-session check; the later forward-only hardening migration moves the final hook/helper into private.
- Extended docs/SEMANTIC_PLATFORM_DEPENDENCY_REVIEW.md with these chains, runtime implications, and the explicit remaining upstream notification-trigger/call-graph work. Updated README.md to point to the new evidence.
- **Verification:** GitHub main source inspection and documentation update only. No SQL parser, Python suite, PostgreSQL fixture, migration replay, Auth API request, Storage API operation, Realtime delivery, cron execution, Vault lookup or pg_net request was run. This is not runtime validation.
- **Blockers unchanged:** disposable Data API returns HTTP 402 exceed_storage_size_quota; GitHub Actions PostgreSQL jobs still fail before runner allocation; authoritative pre-history schema provenance remains unresolved.
- **Safety:** production database and live data untouched; no secrets, quota/billing changes, APK build/release, or branch creation. Isolated Database Validation and Migration Readiness remains OPEN.
- **Next target:** enumerate upstream notification trigger producers and complete remaining policy/trigger-to-function edges, then map each to focused-fixture versus genuine Supabase runtime coverage.
