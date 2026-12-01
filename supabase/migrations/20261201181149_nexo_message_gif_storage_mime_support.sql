UPDATE storage.buckets
SET allowed_mime_types = CASE
    WHEN allowed_mime_types IS NULL THEN ARRAY['image/gif']::text[]
    WHEN NOT ('image/gif' = ANY(allowed_mime_types))
        THEN array_append(allowed_mime_types, 'image/gif')
    ELSE allowed_mime_types
END
WHERE id = 'nexo-message-media';
