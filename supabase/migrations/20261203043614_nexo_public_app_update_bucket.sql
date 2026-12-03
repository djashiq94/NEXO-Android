-- Public read-only bucket for signed NEXO application updates.
-- Upload access is issued only by the GitHub-run-validated update publisher.
insert into storage.buckets (
    id,
    name,
    public,
    file_size_limit,
    allowed_mime_types
)
values (
    'nexo-app-updates',
    'nexo-app-updates',
    true,
    104857600,
    array[
        'application/vnd.android.package-archive',
        'application/json'
    ]::text[]
)
on conflict (id) do update
set
    name = excluded.name,
    public = true,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;
