-- Enforce the maximum of 10 media files per post at the database boundary.
-- sort_order is already constrained to the inclusive range 0..9.
begin;

create unique index if not exists post_attachments_post_sort_order_unique
  on public.post_attachments(post_id, sort_order);

commit;
