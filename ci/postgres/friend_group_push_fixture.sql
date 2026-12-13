-- Disposable PostgreSQL fixture for the pending friend/group push migration.
-- This is intentionally a narrow Supabase-shaped schema, not a production dump.
\set ON_ERROR_STOP on

DO $roles$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'anon') THEN
        EXECUTE 'CREATE ROLE anon NOLOGIN';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'authenticated') THEN
        EXECUTE 'CREATE ROLE authenticated NOLOGIN';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'service_role') THEN
        EXECUTE 'CREATE ROLE service_role NOLOGIN';
    END IF;
END;
$roles$;

CREATE TABLE public.profiles (
    id uuid PRIMARY KEY,
    account_status text NOT NULL DEFAULT 'active',
    first_name text,
    last_name text
);

CREATE TABLE public.user_blocks (
    blocker_id uuid NOT NULL,
    blocked_id uuid NOT NULL,
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE TABLE public.notification_preferences (
    user_id uuid PRIMARY KEY,
    friend_requests_enabled boolean DEFAULT true,
    group_notifications_enabled boolean DEFAULT true
);

CREATE TABLE public.member_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id uuid NOT NULL,
    actor_id uuid,
    notification_type text NOT NULL,
    category text NOT NULL,
    priority smallint NOT NULL DEFAULT 1,
    title text NOT NULL,
    body text NOT NULL DEFAULT '',
    target_type text,
    target_id uuid,
    group_key text NOT NULL,
    event_count integer NOT NULL DEFAULT 1,
    created_at timestamptz NOT NULL DEFAULT now(),
    last_event_at timestamptz NOT NULL DEFAULT now(),
    read_at timestamptz,
    deleted_at timestamptz,
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX member_notifications_unread_group_uidx
    ON public.member_notifications (recipient_id, group_key)
    WHERE read_at IS NULL AND deleted_at IS NULL;

CREATE TABLE public.conversations (
    id uuid PRIMARY KEY,
    title text
);

CREATE TABLE public.friend_requests (
    id uuid PRIMARY KEY,
    sender_id uuid NOT NULL,
    receiver_id uuid NOT NULL,
    status text NOT NULL
);

CREATE TABLE public.group_invitations (
    id uuid PRIMARY KEY,
    invited_by uuid NOT NULL,
    invited_user_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    status text NOT NULL
);

CREATE TABLE public.user_devices (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    is_active boolean NOT NULL DEFAULT true
);

CREATE TABLE public.push_notification_queue (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    recipient_id uuid NOT NULL,
    device_id uuid NOT NULL,
    notification_type text NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    payload jsonb NOT NULL DEFAULT '{}'::jsonb
);

CREATE UNIQUE INDEX uq_nexo_push_event_device
    ON public.push_notification_queue (
        recipient_id,
        device_id,
        notification_type,
        (payload ->> 'event_id')
    )
    WHERE payload ? 'event_id';

-- Keep the real push helper entirely offline during this test. Its Vault lookups
-- return no credentials, and even an accidental HTTP call is captured locally.
-- Supabase PostgreSQL builds may already provide these extension schemas.
-- Reuse them when present; the fresh test database must contain no Vault secrets.
CREATE SCHEMA IF NOT EXISTS vault;
CREATE TABLE IF NOT EXISTS vault.decrypted_secrets (
    name text PRIMARY KEY,
    decrypted_secret text
);

CREATE SCHEMA IF NOT EXISTS net;
CREATE TABLE IF NOT EXISTS net.http_post_calls (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    url text NOT NULL,
    body jsonb NOT NULL
);

CREATE OR REPLACE FUNCTION net.http_post(
    url text,
    headers jsonb,
    body jsonb,
    timeout_milliseconds integer
)
RETURNS bigint
LANGUAGE plpgsql
AS $http$
BEGIN
    INSERT INTO net.http_post_calls (url, body) VALUES ($1, $3);
    RETURN 1;
END;
$http$;

-- These three placeholder handlers represent the existing live trigger bindings.
-- The pending migration replaces the functions without replacing the triggers.
CREATE OR REPLACE FUNCTION public.nexo_notifications_on_friend_request()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $stub$
BEGIN
    RETURN NEW;
END;
$stub$;

CREATE OR REPLACE FUNCTION public.nexo_notifications_on_friend_request_accepted()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $stub$
BEGIN
    RETURN NEW;
END;
$stub$;

CREATE OR REPLACE FUNCTION public.nexo_notifications_on_group_invitation()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $stub$
BEGIN
    RETURN NEW;
END;
$stub$;

CREATE TRIGGER nexo_notifications_friend_request_insert
    AFTER INSERT ON public.friend_requests
    FOR EACH ROW
    EXECUTE FUNCTION public.nexo_notifications_on_friend_request();

CREATE TRIGGER nexo_notifications_friend_request_accepted_update
    AFTER UPDATE OF status ON public.friend_requests
    FOR EACH ROW
    EXECUTE FUNCTION public.nexo_notifications_on_friend_request_accepted();

CREATE TRIGGER nexo_notifications_group_invitation_insert
    AFTER INSERT ON public.group_invitations
    FOR EACH ROW
    EXECUTE FUNCTION public.nexo_notifications_on_group_invitation();

-- These legacy triggers must be removed by the candidate migration to prevent
-- a second, non-centralized enqueue path from firing alongside the inbox handler.
CREATE FUNCTION public.nexo_legacy_push_friend_request()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $legacy$
BEGIN
    PERFORM public.nexo_push_enqueue_to_active_devices(
        NEW.receiver_id,
        'friend_request_legacy',
        'Legacy friend request',
        'Legacy path',
        jsonb_build_object('event_id', NEW.id::text, 'event_type', 'friend_request_legacy')
    );
    RETURN NEW;
END;
$legacy$;

CREATE FUNCTION public.nexo_legacy_push_group_invitation()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $legacy$
BEGIN
    PERFORM public.nexo_push_enqueue_to_active_devices(
        NEW.invited_user_id,
        'group_invitation_legacy',
        'Legacy group invitation',
        'Legacy path',
        jsonb_build_object('event_id', NEW.id::text, 'event_type', 'group_invitation_legacy')
    );
    RETURN NEW;
END;
$legacy$;

CREATE TRIGGER nexo_push_friend_request_insert
    AFTER INSERT ON public.friend_requests
    FOR EACH ROW
    EXECUTE FUNCTION public.nexo_legacy_push_friend_request();

CREATE TRIGGER nexo_push_group_invitation_insert
    AFTER INSERT ON public.group_invitations
    FOR EACH ROW
    EXECUTE FUNCTION public.nexo_legacy_push_group_invitation();
