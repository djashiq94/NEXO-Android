-- Raise private conversation attachments and shared album media to the
-- the current Supabase Free-plan file ceiling. Android uses file-backed
-- resumable transfers; post media remains separately capped at 25 MiB.

alter table public.conversation_album_items
  drop constraint if exists conversation_album_items_file_size_bytes_check;

alter table public.conversation_album_items
  add constraint conversation_album_items_file_size_bytes_check
  check (file_size_bytes between 1 and 52428800);

update storage.buckets
set file_size_limit = 52428800
where id = 'nexo-message-media';

do $migration$
declare
  v_definition text;
begin
  v_definition := pg_get_functiondef(
    'public.nexo_messaging_send_attachment(uuid,text)'::regprocedure
  );
  v_definition := replace(v_definition, '10485760', '52428800');
  v_definition := replace(v_definition, '10 MB', '50 MB');
  execute v_definition;

  v_definition := pg_get_functiondef(
    'public.nexo_albums_add_item(uuid,text,text,text,bigint)'::regprocedure
  );
  v_definition := replace(v_definition, '10485760', '52428800');
  execute v_definition;
end;
$migration$;
