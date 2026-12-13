# Profile-lock Helper EXECUTE Review — 13 December 2026

**Project:** NEXO (`ruerfdxpbywfyqtgzopi`)  
**Review mode:** Read-only Postgres catalog inspection  
**Status:** Proposed least-privilege grant change documented; no production ACL or function changed.

## 1. Helper definition and current ACL

Catalog inspection returned:

- Signature: `public.nexo_profile_lock_blocks_view(uuid, uuid)` (second parameter has default `auth.uid()`).
- Owner: `postgres`.
- Language/volatility/security: SQL, STABLE, SECURITY DEFINER.
- Function config: `search_path=""`.
- Current ACL: `postgres=X/postgres, authenticated=X/postgres, service_role=X/postgres`.
- Direct EXECUTE checks: `anon=false`, `authenticated=true`, `service_role=true`.

The body returns a boolean based on owner/viewer identity, existence of the owner's profile-privacy row, bidirectional block relationships and friendship status when the profile is locked. Because the helper accepts both owner and viewer IDs, direct client execution can query the relationship result for supplied identities. The intended design recorded in the M0 plan is to keep it internal and let the owning SECURITY DEFINER profile/read RPCs call it.

## 2. Eight current SECURITY DEFINER callers

A read-only scan of `pg_proc.prosrc` found eight callers. All are owned by `postgres`, are SECURITY DEFINER, and have `search_path=""`:

| Caller | Signature |
|---|---|
| `nexo_can_view_member_profile_media` | `(text)` |
| `nexo_get_member_friends` | `(uuid, integer, integer)` |
| `nexo_get_member_profile` | `(uuid)` |
| `nexo_posts_can_view_post` | `(uuid)` |
| `nexo_posts_get_member_profile` | `(uuid, integer, integer)` |
| `nexo_posts_get_member_reels` | `(uuid, integer, integer)` |
| `nexo_profile_albums_can_view_album` | `(uuid)` |
| `nexo_profile_pinned_post_get` | `(uuid)` |

All eight callers currently remain executable by `authenticated` and `service_role`, with `anon` execution denied. Since these functions execute with their `postgres` owner privileges, their nested calls to this helper should continue to resolve through the owner's EXECUTE privilege after the direct `authenticated` grant is removed. This still needs a disposable PostgreSQL regression test before deployment.

## 3. Proposed least-privilege ACL delta

After the full migration baseline/provenance issue is resolved and the exact forward migration is tested on a disposable non-production database, the intended ACL delta is limited to:

```sql
REVOKE EXECUTE
ON FUNCTION public.nexo_profile_lock_blocks_view(uuid, uuid)
FROM authenticated;

-- Preserve the existing service-role grant explicitly.
GRANT EXECUTE
ON FUNCTION public.nexo_profile_lock_blocks_view(uuid, uuid)
TO service_role;
```

Do not revoke from `postgres`; the function owner retains owner privileges. The current catalog already denies `anon`, so no anon grant needs to be introduced. Do not alter the helper body, its SECURITY DEFINER property, its empty search_path, its argument defaults or the eight public caller functions as part of this ACL-only change.

## 4. Required regression assertions before deployment

On the isolated PostgreSQL replay:

1. `has_function_privilege('authenticated', 'public.nexo_profile_lock_blocks_view(uuid,uuid)', 'EXECUTE')` is false.
2. `has_function_privilege('anon', ...)` is false.
3. `has_function_privilege('service_role', ...)` is true.
4. The `postgres` function owner retains EXECUTE.
5. All eight caller functions remain SECURITY DEFINER, owned by `postgres`, and configured with an empty search_path.
6. All eight caller functions retain their intended client grants and still successfully exercise their profile-lock/block filtering paths under synthetic test identities.
7. A negative direct authenticated RPC invocation of the helper is denied, while an authenticated caller invoking an authorized public caller still gets the expected filtered result.

## 5. Gate

This is a read-only review and ACL proposal, not a migration or production authorization. The actual change remains gated on the full ordered non-production baseline/replay and the regression suite above. No production database object, role grant, function, row, index, Auth setting, Storage object or migration ledger was changed.
