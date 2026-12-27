-- NEXO post media thumbnail metadata contract.
-- Phase 2 additive contract only. Thumbnail objects are generated/uploaded by a
-- trusted processing path in a later milestone; this migration stores metadata only.
-- Existing media paths, Storage buckets, Storage policies and source objects are untouched.

begin;

alter table public.post_attachments
  add column if not exists thumbnail_storage_bucket text,
  add column if not exists thumbnail_storage_path text,
  add column if not exists thumbnail_mime_type text,
  add column if not exists thumbnail_file_size_bytes bigint,
  add column if not exists thumbnail_width integer,
  add column if not exists thumbnail_height integer;

do $constraints$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.post_attachments'::regclass
      and conname = 'post_attachments_thumbnail_metadata_consistency'
  ) then
    alter table public.post_attachments
      add constraint post_attachments_thumbnail_metadata_consistency
      check (
        (
          thumbnail_storage_path is null
          and thumbnail_storage_bucket is null
          and thumbnail_mime_type is null
          and thumbnail_file_size_bytes is null
          and thumbnail_width is null
          and thumbnail_height is null
        )
        or
        (
          thumbnail_storage_path is not null
          and thumbnail_storage_bucket = 'nexo-post-media'
          and thumbnail_storage_path ~ (
            '^' || author_id::text || '/' || post_id::text || '/thumb_[A-Za-z0-9._-]{1,180}$'
          )
          and thumbnail_mime_type in ('image/jpeg','image/png','image/webp')
          and thumbnail_file_size_bytes between 1 and 5242880
          and thumbnail_width between 1 and 4096
          and thumbnail_height between 1 and 4096
        )
      );
  end if;
end;
$constraints$;

create unique index if not exists post_attachments_thumbnail_storage_path_unique
  on public.post_attachments(thumbnail_storage_bucket, thumbnail_storage_path)
  where thumbnail_storage_path is not null;

commit;
