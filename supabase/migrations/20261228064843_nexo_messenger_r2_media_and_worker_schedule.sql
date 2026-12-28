-- NEXO Messenger R2 attachment metadata and scheduled worker foundation.
-- R2 remains opt-in until Cloudflare R2 is enabled and the Worker URL is configured.
CREATE OR REPLACE FUNCTION public.nexo_messaging_send_r2_attachment(
 p_conversation_id uuid,p_storage_path text,p_file_name text,p_mime_type text,p_file_size_bytes bigint
) RETURNS uuid LANGUAGE plpgsql SECURITY DEFINER SET search_path TO '' AS $function$
DECLARE v_sender_id uuid:=auth.uid(); v_message_id uuid; v_message_type text;
BEGIN
 IF v_sender_id IS NULL THEN RAISE EXCEPTION 'Authentication required' USING ERRCODE='28000'; END IF;
 IF p_conversation_id IS NULL OR p_storage_path IS NULL OR pg_catalog.btrim(p_storage_path)=''
   OR p_file_name IS NULL OR pg_catalog.btrim(p_file_name)='' OR pg_catalog.length(p_file_name)>255
   OR p_file_name ~ '[/\\]' OR p_file_size_bytes IS NULL OR p_file_size_bytes<1 OR p_file_size_bytes>52428800
 THEN RAISE EXCEPTION 'Invalid attachment information' USING ERRCODE='22023'; END IF;
 IF p_mime_type NOT IN ('image/jpeg','image/png','image/webp','image/gif','video/mp4','audio/mp4','audio/aac','audio/mpeg','audio/ogg','audio/webm','application/pdf')
 THEN RAISE EXCEPTION 'Unsupported attachment type' USING ERRCODE='22023'; END IF;
 IF NOT EXISTS(SELECT 1 FROM public.profiles p WHERE p.id=v_sender_id AND p.account_status='active')
 THEN RAISE EXCEPTION 'Active account required' USING ERRCODE='42501'; END IF;
 IF NOT EXISTS(SELECT 1 FROM public.conversation_members cm WHERE cm.conversation_id=p_conversation_id AND cm.user_id=v_sender_id AND cm.left_at IS NULL AND cm.deleted_at IS NULL)
 THEN RAISE EXCEPTION 'Active conversation membership required' USING ERRCODE='42501'; END IF;
 IF NOT public.nexo_messaging_can_upload_to_conversation(p_conversation_id,p_storage_path)
 THEN RAISE EXCEPTION 'Attachment upload is not permitted' USING ERRCODE='42501'; END IF;
 v_message_type:=CASE WHEN p_mime_type LIKE 'image/%' THEN 'image' WHEN p_mime_type='video/mp4' THEN 'video' WHEN p_mime_type LIKE 'audio/%' THEN 'voice' ELSE 'file' END;
 INSERT INTO public.messages(conversation_id,sender_id,message_type,body) VALUES(p_conversation_id,v_sender_id,v_message_type,NULL) RETURNING id INTO v_message_id;
 INSERT INTO public.message_attachments(message_id,storage_bucket,storage_path,file_name,mime_type,file_size_bytes)
 VALUES(v_message_id,'nexo-r2',p_storage_path,p_file_name,p_mime_type,p_file_size_bytes);
 UPDATE public.conversations SET updated_at=pg_catalog.now() WHERE id=p_conversation_id;
 RETURN v_message_id;
END;
$function$;
REVOKE ALL ON FUNCTION public.nexo_messaging_send_r2_attachment(uuid,text,text,text,bigint) FROM PUBLIC,anon;
GRANT EXECUTE ON FUNCTION public.nexo_messaging_send_r2_attachment(uuid,text,text,text,bigint) TO authenticated,service_role;
CREATE SCHEMA IF NOT EXISTS extensions;
CREATE EXTENSION IF NOT EXISTS pg_cron WITH SCHEMA pg_catalog;
CREATE EXTENSION IF NOT EXISTS pg_net WITH SCHEMA extensions;
CREATE OR REPLACE FUNCTION public.nexo_messenger_schedule_workers()
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path TO '' AS $function$
DECLARE v_job record;
BEGIN
 IF NOT EXISTS(SELECT 1 FROM vault.decrypted_secrets s WHERE s.name='nexo_service_role_key' AND pg_catalog.length(s.decrypted_secret)>20) THEN RETURN false; END IF;
 FOR v_job IN SELECT j.jobid FROM cron.job j WHERE j.jobname IN('nexo-push-worker','nexo-message-expiry-worker')
 LOOP PERFORM cron.unschedule(v_job.jobid); END LOOP;
 PERFORM cron.schedule('nexo-push-worker','* * * * *',$job$
 SELECT net.http_post(
  url:='https://jkulhszqwgfuyqnqhnes.supabase.co/functions/v1/nexo-push-worker',
  headers:=jsonb_build_object('Content-Type','application/json','apikey',(SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name='nexo_service_role_key' LIMIT 1),'Authorization','Bearer '||(SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name='nexo_service_role_key' LIMIT 1)),
  body:='{}'::jsonb,timeout_milliseconds:=10000
 );
 $job$);
 PERFORM cron.schedule('nexo-message-expiry-worker','*/5 * * * *',$job$
 SELECT net.http_post(
  url:='https://jkulhszqwgfuyqnqhnes.supabase.co/functions/v1/nexo-message-expiry-worker',
  headers:=jsonb_build_object('Content-Type','application/json','apikey',(SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name='nexo_service_role_key' LIMIT 1),'Authorization','Bearer '||(SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name='nexo_service_role_key' LIMIT 1)),
  body:='{}'::jsonb,timeout_milliseconds:=10000
 );
 $job$);
 RETURN true;
END;
$function$;
REVOKE ALL ON FUNCTION public.nexo_messenger_schedule_workers() FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.nexo_messenger_schedule_workers() TO service_role;
COMMENT ON FUNCTION public.nexo_messenger_schedule_workers() IS 'Schedules NEXO push delivery every minute and message expiry cleanup every five minutes after nexo_service_role_key is stored in Supabase Vault.';
DO $verify$
BEGIN
 IF NOT has_function_privilege('authenticated','public.nexo_messaging_send_r2_attachment(uuid,text,text,text,bigint)','EXECUTE')
 OR has_function_privilege('anon','public.nexo_messaging_send_r2_attachment(uuid,text,text,text,bigint)','EXECUTE')
 THEN RAISE EXCEPTION 'R2 attachment RPC grants are incorrect'; END IF;
 IF has_function_privilege('authenticated','public.nexo_messenger_schedule_workers()','EXECUTE')
 OR NOT has_function_privilege('service_role','public.nexo_messenger_schedule_workers()','EXECUTE')
 THEN RAISE EXCEPTION 'Messenger worker scheduler grants are incorrect'; END IF;
END;
$verify$;
