begin;

-- Internal notification writers are invoked by SECURITY DEFINER triggers/functions.
-- They are not client RPC contracts.
revoke all on function public.nexo_notifications_record(
  uuid,uuid,text,text,smallint,text,text,text,uuid,text
) from public, anon, authenticated;

revoke all on function public.nexo_notifications_record(
  uuid,uuid,text,text,integer,text,text,text,uuid,text
) from public, anon, authenticated;

alter function public.nexo_notifications_record(
  uuid,uuid,text,text,smallint,text,text,text,uuid,text
) set search_path to '';

alter function public.nexo_notifications_record(
  uuid,uuid,text,text,integer,text,text,text,uuid,text
) set search_path to '';

commit;