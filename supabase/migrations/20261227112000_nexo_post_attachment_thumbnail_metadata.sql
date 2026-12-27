-- NEXO post media thumbnail metadata contract.
-- Phase 2 draft only: additive, nullable metadata. No thumbnail object is created,
-- no existing media path is changed, and no Storage policy is altered.
-- Do not apply until migration reconciliation and isolated replay gates pass.

begin;

alter table public.post_attachments
  add column if not exists thumbnail_storage_bucket text,
  add column if not exists thumbnail_storage_path text,
  add column if not exists thumbnail_mime_type text,
  add column if not exists thumbnail_file_size_bytes bigint,
  add column if not exists thumbnail_width integer,
  add column if not exists thumbnail_height integer;

alter table public.post_attachments
  drop constraint if exists post_attachments_thumbnail_metadata_consistency;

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
      and thumbnail_storage_bucket is not null
      and thumbnail_mime_type is not null
      and thumbnail_file_size_bytes is not null
      and thumbnail_file_size_bytes > 0
      and thumbnail_width is not null
      and thumbnail_width > 0
      and thumbnail_height is not null
      and thumbnail_height > 0
    )
  );

commit;
