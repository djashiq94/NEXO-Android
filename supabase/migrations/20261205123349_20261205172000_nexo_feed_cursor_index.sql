-- Support stable Home feed chronological seek ordering.
begin;
create index if not exists idx_posts_active_feed_cursor
    on public.posts (created_at desc, id desc)
    where status = 'active' and deleted_at is null;
commit;