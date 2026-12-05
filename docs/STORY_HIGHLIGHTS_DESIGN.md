# Story Highlights — implementation contract

**Status:** Design prepared; implementation is blocked pending migration-history reconciliation.  
**Product behavior:** Profile owners can create named, permanent Story Highlight collections, choose a cover, order collections and items, and choose an audience. Other members see only collections and items they are authorized to view.

## Non-negotiable lifecycle rules

1. Stories remain 24-hour content. Highlighting a Story must never extend its expires_at, clear deleted_at, or change the Story feed's expiry rules.
2. A Highlight owns an independent copy of media. The copy lives in the existing private nexo-story-media bucket under the owner's namespace, e.g. <user-id>/highlights/<uuid>/<filename>. The Story expiry worker may delete the original Story object without deleting the Highlight copy.
3. Text Stories copy their text into the Highlight item. Image/video Stories copy the media object and retain the validated MIME type. Reference-only post_share Stories are not eligible for Highlights in the first release because their original-post privacy can change independently.
4. Deleting or expiring the source Story does not delete the Highlight item. The source Story ID is nullable and becomes null when the source row is hard-deleted. The copied content remains subject to the stored source audience.
5. Removing an item, deleting a collection, or deleting the account queues copied media for cleanup. A worker removes Storage objects first and deletes queue rows only after successful removal. A failed Storage deletion remains retryable.
6. Never expose a Storage path or a long-lived public URL. Highlight reads use authenticated RPCs and short-lived signed URLs after a live authorization check.

## Audience and privacy model

Each collection stores the audience selected by its owner (public, friends, or followers). Each item also stores the audience of its source Story at the moment it is highlighted. A viewer must pass both audience checks at read time, and must not be blocked in either direction. Friend/follower relationships and account status are evaluated live; an audience that becomes narrower because a relationship changes must immediately stop granting access. The collection audience can narrow access but can never widen the source Story audience.

Profile-lock/privacy checks must be applied consistently with the existing member-profile visibility contract. A hidden or locked profile must not leak collection titles, covers, item counts, captions, media paths, or viewer identities.

## Proposed schema and RPC surface

- story_highlights: owner, title (1–40 chars), collection visibility, optional cover item ID, stable sort position, timestamps.
- story_highlight_items: collection, nullable source Story ID, copied media path (nullable for text), Story type (text, image, video), copied caption, MIME type, source visibility, stable item position, timestamps.
- story_highlight_media_cleanup_queue: unique Storage path and enqueue timestamp; inaccessible directly to client roles.
- Authenticated RPCs:
  - nexo_stories_get_highlight_sources(): owner-only list of the caller's still-live, non-deleted, non-share Stories that may be highlighted.
  - nexo_stories_create_highlight(title, story_id, copied_media_path): create a collection and first item atomically; validate ownership, active account, live Story, exact source audience, media type, owner-prefixed copied path and existence of the copied Storage object.
  - nexo_stories_add_highlight_item(highlight_id, story_id, copied_media_path): append an eligible Story only when its source audience can be safely intersected with the collection audience; reject duplicates and enforce collection/item limits.
  - nexo_stories_get_highlights(member_id) and nexo_stories_get_highlight_items(highlight_id): return only rows passing live owner, block, audience and profile-visibility checks.
  - nexo_stories_set_highlight_cover(highlight_id, item_id), nexo_stories_reorder_highlights(ids), nexo_stories_reorder_highlight_items(highlight_id, ids): owner-only operations that validate complete, duplicate-free membership before changing order.
  - nexo_stories_remove_highlight_item(highlight_id, item_id) and nexo_stories_delete_highlight(highlight_id): owner-only removal with cleanup queueing.
- Storage read authorization must extend the existing nexo_stories_can_view_storage_path helper to resolve either an active Story media path or an authorized Highlight item path. Existing Story authorization must remain unchanged.
- Storage insert/delete policies remain owner-prefix scoped. No direct anon or authenticated table grants are added; tables use RLS and all client access goes through narrow RPCs.
- The expiry worker must keep its existing Story cleanup semantics and add a separate bounded pass for the Highlight cleanup queue. It must never select Highlight objects based on Story expiry.

## Android delivery

- Add repository models and RPC methods for source selection, collection CRUD, item loading, cover selection and ordering.
- Add a profile Highlights strip to both own and other-member profiles. Owner controls (create/add/remove, cover, reorder, delete) are shown only on the owner's profile; other members receive read-only cards.
- Add a compact create dialog (title, eligible Story picker, audience selector) and a viewer that uses signed media URLs. Explain that effective access is the intersection of the Highlight audience and each source Story's audience.
- Keep the section absent when the viewer cannot view profile details. Do not infer permission from a hidden UI control; the RPC and Storage policy remain authoritative.
- Add JVM/Compose tests for models, limits, ordering, empty states, owner controls and hidden-profile behavior, plus two-account integration assertions for owner/friend/follower/non-friend/blocked users, audience narrowing, source expiry/deletion and cleanup retry.

## Migration-history gate

The live project and repository were compared on 5 December 2026: 110 tracked migration files and 110 live migration records. A normalized feature-name comparison maps 109 live records to tracked SQL sources; one tracked file (posts_foundation) has no live-name match and one live record (nexo_call_lifecycle_reliability, version 20261202052806) has no tracked source. However, only 35 entries match both the exact 14-digit version and migration name; 74 mapped migrations have version/name timestamp drift. The inbox-summary source was recovered as supabase/migrations/20261201175904_nexo_messaging_inbox_summaries.sql. See docs/MIGRATION_RECONCILIATION.csv for the per-file mapping. The migration history must be reconciled using the per-file mapping in docs/MIGRATION_RECONCILIATION.csv before applying another social-schema migration.

The connected tools can inspect and apply remote SQL but do not provide the required local supabase migration new / supabase db pull / migration repair / local replay workflow in this session. Do not use apply_migration to bypass that gate, and do not make client-only UI that claims Highlights are saved. The inbox-summary migration source has been reconstructed from the live pg_proc definition and ACL; the remaining call-lifecycle migration source must be recovered or safely baselined. The migration map shows 74 additional files whose feature names map but whose version numbers differ from the applied history. Once a linked CLI environment is available, reconcile versions with the CLI's migration repair workflow, review a full local replay, run security advisors, then generate/deploy the Highlights migration and verify its RPC/Storage contract.
