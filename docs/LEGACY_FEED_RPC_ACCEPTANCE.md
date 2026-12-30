# Legacy-feed RPC isolated acceptance plan

**Status:** forward-only privacy candidates passed synthetic PostgreSQL 17 acceptance; production deployment remains gated  
**Milestone:** Isolated Database Validation and Migration Readiness (OPEN)  
**Branch:** `main`  
**Reviewed:** 26 December 2026

## Scope

The tracked-only `20261201120000_posts_foundation.sql` defines
`public.nexo_posts_get_feed(integer,integer)` as an authenticated-executable
SECURITY DEFINER function. Its legacy visibility filter checks the post's
own audience and friendship/follower relationships, but does not delegate to
the later shared `nexo_posts_can_view_post(uuid)` helper and does not check
blocks or profile-lock state.

This is a source-confirmed gap, not a claim that every deployed copy has this
exact definition. The foundation migration is absent from the authoritative
migration ledger and its deployment provenance remains unresolved.

## Migration-order gate

- Do not replay, renumber, mark deployed, or fabricate a ledger entry for the
  posts foundation migration.
- First reconcile the authoritative base schema and migration history.
- After a clean disposable replay, author a forward-only migration preserving
  the legacy RPC signature, return columns, owner, volatility, empty
  search_path and intended grants.
- The candidate filter should delegate to the final shared visibility helper
  so profile locks, reciprocal blocks, audience rules and shared-source
  visibility are consistently enforced.
- Do not revoke or remove the RPC solely because the current Android source
  has no call site; older installed clients may still use it.

## Required disposable acceptance

Use two synthetic Auth identities and synthetic posts/relationships only.

1. Ordinary public post with no block or lock: visible to the permitted viewer.
2. Public post whose author has locked their profile: absent for an unrelated viewer.
3. Public post where author blocks viewer: absent.
4. Public post where viewer blocks author: absent.
5. Friends-only post: visible only to the correctly related account.
6. Followers-only post: visible only in the intended follower direction.
7. Shared/reposted post: hidden when the source post is not visible.
8. Author's own post remains visible.
9. Inactive/deleted post remains absent.
10. Existing function signature, return shape, owner, SECURITY DEFINER,
    empty search_path and ACL remain as approved.
11. Legacy RPC and current cursor RPC produce compatible visibility decisions
    for the same synthetic matrix.
12. Successful and failed test paths remove only the disposable synthetic
    records and leave the isolated database in a known state.

## Current evidence boundary

### Verified isolated PostgreSQL 17 run — 30 December 2026

GitHub Actions workflow [News Feed PostgreSQL validation #5](https://github.com/djashiq94/NEXO-Android/actions/runs/52670331534) completed successfully on commit `cb5d3221b5d971f7baf2dc45bd882e31edbffccf`.

The job created an ephemeral PostgreSQL 17 service and an allowlisted loopback database, installed the synthetic Supabase-shaped fixture, installed source-derived shared visibility/profile-lock helpers, applied the forward-only legacy-feed and post-interaction candidates, and ran the acceptance assertions.

Passed cases include:
- Legacy RPC catalog contract: STABLE, SECURITY DEFINER, empty search path, two default arguments, original eleven output columns and types.
- Active-viewer requirement and authenticated-only EXECUTE; anonymous and inactive viewers are denied.
- Profile lock, both block directions, friends/followers/only-me audiences, recursive repost-source visibility, inactive authors and deleted posts.
- Profile discovery redaction, profile-photo visibility, aggregates and owner visibility.
- Comment creation and reaction create/replace/remove contracts.
- Comment/reaction denial for profile-locked authors, reciprocal blocks, hidden shared sources and inactive viewers.

The disposable database was a synthetic schema, not a full authoritative Supabase migration replay. This run does not establish that the candidate migrations are compatible with every live object/owner/ACL or that the original Dec 3–5 migration lineage is resolved.

### Cursor RPC synthetic runtime extension — 30 December 2026

The same disposable PostgreSQL workflow now installs the mapped final cursor-RPC definition from the ranking-snapshot source into the synthetic fixture (without replaying or recording the historical migration). Workflow [#6 / 52671185264](https://github.com/djashiq94/NEXO-Android/actions/runs/52671185264) passed the extended suite.

Cursor runtime cases passed:
- Latest-scope timestamp/ID keyset pages, exact page membership, no duplicate/skip, and terminal `page_has_more`.
- Recommended-scope favorite priority, keyset continuation, and stable `next_cursor_ranked_at` propagation between pages.
- Friends, Following and Favorites scope membership.
- Hidden-post feedback, member snoozes, profile locks, blocks and reposts with inaccessible sources.
- Rejection of incomplete/cross-scope cursors, invalid scopes/page sizes and inactive viewers.

These cursor cases use a separate synthetic identity set in the same disposable database from the legacy-RPC assertions. They do not yet compare both RPCs against the exact same two-account visibility matrix.

### Shared legacy/cursor visibility parity — 30 December 2026

The cursor assertions now compare the legacy offset RPC and cursor RPC over the same synthetic post matrix for two distinct viewers. Cursor-only hide/snooze preferences are first removed for this parity comparison (their negative filtering cases were already asserted separately). The test compares the ordered post-ID arrays from both RPCs for each viewer, including friend/follower relationships, a profile-locked author, a blocked author and a repost of an inaccessible source.

Workflow [#11 / 52671667004](https://github.com/djashiq94/NEXO-Android/actions/runs/52671667004), commit `b81e2485e1892cef6d3107666f47276931dfa71d`: **PASS**. The log contains `PASS: legacy/cursor visibility parity for the same two-viewer post matrix`.

### Live catalog recheck — 30 December 2026

A read-only catalog query against the live NEXO project confirmed:
- `nexo_posts_get_feed(integer,integer)`: SECURITY DEFINER, empty search path, owner `postgres`, authenticated EXECUTE; no shared visibility-helper call, active-account check or block check in the current body.
- `nexo_posts_add_comment(uuid,text)` and `nexo_posts_toggle_reaction(uuid,text)`: SECURITY DEFINER, empty search path, owner `postgres`, authenticated EXECUTE; neither current body calls the shared visibility helper or checks active viewer/block state.
- `nexo_posts_get_feed_cursor` continues to call the shared helper and check active viewer/block visibility.
- Candidate versions `20261221100000` and `20261229120000` are absent from `supabase_migrations.schema_migrations`.

No production migration or ACL change was made. The three live mutation/read paths above remain P0 privacy findings until forward-only candidates are deployed after provenance and non-production acceptance gates.

### Still open

- Run the guarded Deno two-account integration suite against a dedicated non-production Supabase project; current Android workflow logs show those integration tests as ignored when credentials are absent.
- Reconcile the exact live function owner/signatures/ACL and migration order against the candidate SQL before deployment.
- The Dec 3–5 applied-history provenance remains unresolved; do not replay those historical migrations.
- Do not apply either candidate to production until those gates are closed.

No production schema, ACL, migration ledger, data or Storage object was changed by the isolated run.
