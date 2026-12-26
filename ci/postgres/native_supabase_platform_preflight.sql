-- Read-only catalog probe for the disposable Supabase native PostgreSQL stack.
-- This is diagnostic evidence only: it creates/alters no objects and never connects remotely.
\pset pager off
\pset null '(missing)'
SELECT probe, available, evidence
FROM (
  VALUES
    ('role: anon', EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'anon'), 'pg_roles.rolname'),
    ('role: authenticated', EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'authenticated'), 'pg_roles.rolname'),
    ('role: service_role', EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'service_role'), 'pg_roles.rolname'),
    ('role: authenticator', EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'authenticator'), 'pg_roles.rolname'),
    ('schema: auth', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'auth'), 'pg_namespace.nspname'),
    ('relation: auth.users', pg_catalog.to_regclass('auth.users') IS NOT NULL, 'to_regclass(auth.users)'),
    ('function: auth.uid()', pg_catalog.to_regprocedure('auth.uid()') IS NOT NULL, 'to_regprocedure(auth.uid())'),
    ('function: auth.jwt()', pg_catalog.to_regprocedure('auth.jwt()') IS NOT NULL, 'to_regprocedure(auth.jwt())'),
    ('function: auth.role()', pg_catalog.to_regprocedure('auth.role()') IS NOT NULL, 'to_regprocedure(auth.role())'),
    ('relation: auth.mfa_factors', pg_catalog.to_regclass('auth.mfa_factors') IS NOT NULL, 'to_regclass(auth.mfa_factors)'),
    ('relation: auth.sessions', pg_catalog.to_regclass('auth.sessions') IS NOT NULL, 'to_regclass(auth.sessions)'),
    ('schema: storage', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'storage'), 'pg_namespace.nspname'),
    ('relation: storage.objects', pg_catalog.to_regclass('storage.objects') IS NOT NULL, 'to_regclass(storage.objects)'),
    ('relation: storage.buckets', pg_catalog.to_regclass('storage.buckets') IS NOT NULL, 'to_regclass(storage.buckets)'),
    ('function: storage.foldername(text)', pg_catalog.to_regprocedure('storage.foldername(text)') IS NOT NULL, 'to_regprocedure(storage.foldername(text))'),
    ('schema: realtime', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'realtime'), 'pg_namespace.nspname'),
    ('schema: cron', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'cron'), 'pg_namespace.nspname'),
    ('relation: cron.job', pg_catalog.to_regclass('cron.job') IS NOT NULL, 'to_regclass(cron.job)'),
    ('function: cron.schedule', EXISTS (SELECT 1 FROM pg_catalog.pg_proc p JOIN pg_catalog.pg_namespace n ON n.oid = p.pronamespace WHERE n.nspname = 'cron' AND p.proname = 'schedule'), 'pg_proc.proname'),
    ('schema: net', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'net'), 'pg_namespace.nspname'),
    ('function: net.http_post', EXISTS (SELECT 1 FROM pg_catalog.pg_proc p JOIN pg_catalog.pg_namespace n ON n.oid = p.pronamespace WHERE n.nspname = 'net' AND p.proname = 'http_post'), 'pg_proc.proname'),
    ('publication: supabase_realtime', EXISTS (SELECT 1 FROM pg_catalog.pg_publication WHERE pubname = 'supabase_realtime'), 'pg_publication.pubname'),
    ('schema: vault', EXISTS (SELECT 1 FROM pg_catalog.pg_namespace WHERE nspname = 'vault'), 'pg_namespace.nspname'),
    ('relation: vault.decrypted_secrets', pg_catalog.to_regclass('vault.decrypted_secrets') IS NOT NULL, 'to_regclass(vault.decrypted_secrets)'),
    ('extension: pg_net', EXISTS (SELECT 1 FROM pg_catalog.pg_extension WHERE extname = 'pg_net'), 'pg_extension.extname'),
    ('extension: pg_cron', EXISTS (SELECT 1 FROM pg_catalog.pg_extension WHERE extname = 'pg_cron'), 'pg_extension.extname'),
    ('extension: supabase_vault', EXISTS (SELECT 1 FROM pg_catalog.pg_extension WHERE extname = 'supabase_vault'), 'pg_extension.extname'),
    ('PostgREST pre-request setting', NULLIF(pg_catalog.current_setting('pgrst.db_pre_request', true), '') IS NOT NULL, 'current_setting(pgrst.db_pre_request, true)'),
    ('authenticator role pgrst.db_pre_request config', EXISTS (
        SELECT 1
        FROM pg_catalog.pg_db_role_setting s
        JOIN pg_catalog.pg_roles r ON r.oid = s.setrole
        CROSS JOIN LATERAL pg_catalog.unnest(s.setconfig) AS cfg
        WHERE r.rolname = 'authenticator'
          AND s.setdatabase = 0
          AND cfg LIKE 'pgrst.db_pre_request=%'
    ), 'pg_db_role_setting.setconfig')
) AS checks(probe, available, evidence)
ORDER BY probe;
