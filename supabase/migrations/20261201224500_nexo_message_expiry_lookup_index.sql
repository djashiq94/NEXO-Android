CREATE INDEX IF NOT EXISTS messages_expiry_cleanup_idx
ON public.messages (expires_at, id)
WHERE expires_at IS NOT NULL;
