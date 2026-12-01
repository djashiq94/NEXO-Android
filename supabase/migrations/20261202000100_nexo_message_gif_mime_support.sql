CREATE OR REPLACE FUNCTION public.nexo_messaging_send_attachment(
    p_conversation_id uuid,
    p_storage_path text
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $function$
DECLARE
    v_sender_id uuid := auth.uid();
    v_message_id uuid;
    v_mime_type text;
    v_size_text text;
    v_file_size bigint;
    v_file_name text;
    v_message_type text;
BEGIN
    IF v_sender_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required'
            USING ERRCODE = '28000';
    END IF;

    IF p_conversation_id IS NULL
       OR p_storage_path IS NULL
       OR pg_catalog.btrim(p_storage_path) = '' THEN
        RAISE EXCEPTION 'Invalid attachment information'
            USING ERRCODE = '22023';
    END IF;

    IF NOT public.nexo_messaging_can_upload_to_conversation(
        p_conversation_id, p_storage_path
    ) THEN
        RAISE EXCEPTION 'Attachment upload is not permitted'
            USING ERRCODE = '42501';
    END IF;

    SELECT
        o.metadata ->> 'mimetype',
        o.metadata ->> 'size'
    INTO v_mime_type, v_size_text
    FROM storage.objects o
    WHERE o.bucket_id = 'nexo-message-media'
      AND o.name = p_storage_path
      AND o.owner = v_sender_id
      AND o.is_delete_marker = FALSE
      AND o.archived_at IS NULL;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Uploaded attachment not found or not owned by sender'
            USING ERRCODE = '42501';
    END IF;

    IF v_mime_type IS NULL
       OR v_size_text IS NULL
       OR v_size_text !~ '^[0-9]+$'
       OR pg_catalog.length(v_size_text) > 8 THEN
        RAISE EXCEPTION 'Invalid attachment metadata'
            USING ERRCODE = '22023';
    END IF;

    v_file_size := v_size_text::bigint;

    IF v_file_size <= 0 OR v_file_size > 10485760 THEN
        RAISE EXCEPTION 'Attachment must be between 1 byte and 10 MB'
            USING ERRCODE = '22023';
    END IF;

    CASE v_mime_type
        WHEN 'image/jpeg' THEN v_message_type := 'image';
        WHEN 'image/png' THEN v_message_type := 'image';
        WHEN 'image/webp' THEN v_message_type := 'image';
        WHEN 'image/gif' THEN v_message_type := 'image';
        WHEN 'video/mp4' THEN v_message_type := 'video';
        WHEN 'audio/mp4' THEN v_message_type := 'voice';
        WHEN 'audio/aac' THEN v_message_type := 'voice';
        WHEN 'audio/mpeg' THEN v_message_type := 'voice';
        WHEN 'audio/ogg' THEN v_message_type := 'voice';
        WHEN 'audio/webm' THEN v_message_type := 'voice';
        WHEN 'application/pdf' THEN v_message_type := 'file';
        ELSE
            RAISE EXCEPTION 'Unsupported attachment type'
                USING ERRCODE = '22023';
    END CASE;

    v_file_name := pg_catalog.split_part(p_storage_path, '/', 3);

    IF v_file_name IS NULL
       OR v_file_name = ''
       OR pg_catalog.length(v_file_name) > 255 THEN
        RAISE EXCEPTION 'Invalid attachment filename'
            USING ERRCODE = '22023';
    END IF;

    INSERT INTO public.messages (
        conversation_id, sender_id, message_type, body
    )
    VALUES (
        p_conversation_id, v_sender_id, v_message_type, NULL
    )
    RETURNING id INTO v_message_id;

    INSERT INTO public.message_attachments (
        message_id, storage_bucket, storage_path,
        file_name, mime_type, file_size_bytes
    )
    VALUES (
        v_message_id, 'nexo-message-media', p_storage_path,
        v_file_name, v_mime_type, v_file_size
    );

    UPDATE public.conversations
    SET updated_at = pg_catalog.now()
    WHERE id = p_conversation_id;

    RETURN v_message_id;
END;
$function$;
