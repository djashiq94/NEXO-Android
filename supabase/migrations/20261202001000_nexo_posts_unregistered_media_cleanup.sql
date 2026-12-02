BEGIN;

CREATE OR REPLACE FUNCTION public.nexo_posts_can_delete_unregistered_media(p_storage_path text)
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
    v_user_id uuid := auth.uid();
BEGIN
    IF v_user_id IS NULL OR p_storage_path IS NULL THEN
        RETURN FALSE;
    END IF;

    IF cardinality(storage.foldername(p_storage_path)) <> 2
       OR (storage.foldername(p_storage_path))[1] <> v_user_id::text THEN
        RETURN FALSE;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM storage.objects o
        WHERE o.bucket_id = 'nexo-post-media'
          AND o.name = p_storage_path
          AND o.owner = v_user_id
    ) THEN
        RETURN FALSE;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.post_attachments a
        WHERE a.storage_bucket = 'nexo-post-media'
          AND a.storage_path = p_storage_path
    ) THEN
        RETURN FALSE;
    END IF;

    RETURN TRUE;
END;
$function$;

REVOKE ALL ON FUNCTION public.nexo_posts_can_delete_unregistered_media(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.nexo_posts_can_delete_unregistered_media(text) TO authenticated;

DROP POLICY IF EXISTS "Authors delete own post media" ON storage.objects;
CREATE POLICY "Authors delete own post media"
ON storage.objects FOR DELETE TO authenticated
USING (
    bucket_id = 'nexo-post-media'
    AND (
        (
            (storage.foldername(name))[1] = auth.uid()::text
            AND EXISTS (
                SELECT 1
                FROM public.post_attachments a
                JOIN public.posts p ON p.id = a.post_id
                WHERE a.storage_path = objects.name
                  AND p.author_id = auth.uid()
            )
        )
        OR public.nexo_posts_can_delete_unregistered_media(name)
    )
);

COMMIT;
