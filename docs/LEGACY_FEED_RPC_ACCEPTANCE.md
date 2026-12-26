# Legacy-feed RPC isolated acceptance plan

**Status:** source-confirmed authorization gap; runtime-unverified; remediation gated  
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

The static source guard verifies that the tracked foundation still contains
the known legacy filter gap and that its remediation remains explicitly
gated. It does not prove the live database function body, deployed ACL,
two-account behavior, or migration replay. The guarded Deno acceptance suite
has not run. The milestone gate remains blocked until an actual disposable
runtime execution is recorded.
