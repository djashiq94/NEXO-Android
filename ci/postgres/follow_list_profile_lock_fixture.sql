-- Disposable Supabase-shaped fixture for member follow-list profile-lock acceptance.
-- Run only against a fresh disposable PostgreSQL database.
\set ON_ERROR_STOP on

DO $roles$
BEGIN
 IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='anon') THEN CREATE ROLE anon NOLOGIN; END IF;
 IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='authenticated') THEN CREATE ROLE authenticated NOLOGIN; END IF;
 IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='service_role') THEN CREATE ROLE service_role NOLOGIN; END IF;
END;
$roles$;

CREATE SCHEMA auth;
CREATE OR REPLACE FUNCTION auth.uid() RETURNS uuid
LANGUAGE sql STABLE
AS $uid$
 SELECT NULLIF(pg_catalog.current_setting('request.jwt.claim.sub', true), '')::uuid;
$uid$;

CREATE TABLE public.profiles (
 id uuid PRIMARY KEY, account_status text NOT NULL DEFAULT 'active',
 member_id bigint, username text, first_name text, last_name text,
 profile_photo_url text
);
CREATE TABLE public.profile_privacy (
 user_id uuid PRIMARY KEY REFERENCES public.profiles(id),
 profile_locked boolean NOT NULL DEFAULT false,
 friend_list_visibility text NOT NULL DEFAULT 'public',
 profile_visibility text NOT NULL DEFAULT 'public',
 allow_username_discovery boolean NOT NULL DEFAULT true,
 allow_name_discovery boolean NOT NULL DEFAULT true
);
CREATE TABLE public.friendships (
 user_one_id uuid NOT NULL, user_two_id uuid NOT NULL,
 PRIMARY KEY(user_one_id,user_two_id), CHECK(user_one_id<>user_two_id)
);
CREATE TABLE public.user_blocks (
 blocker_id uuid NOT NULL, blocked_id uuid NOT NULL,
 PRIMARY KEY(blocker_id,blocked_id), CHECK(blocker_id<>blocked_id)
);
CREATE TABLE public.user_follows (
 follower_id uuid NOT NULL, following_id uuid NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY(follower_id,following_id), CHECK(follower_id<>following_id)
);
CREATE TABLE public.friend_list_custom_audience (
 owner_user_id uuid NOT NULL, viewer_user_id uuid NOT NULL,
 PRIMARY KEY(owner_user_id,viewer_user_id)
);

CREATE OR REPLACE FUNCTION public.nexo_profile_lock_blocks_view(
 p_owner_user_id uuid, p_viewer_user_id uuid DEFAULT auth.uid()
) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path=''
AS $lock$
 SELECT CASE
  WHEN p_owner_user_id IS NULL OR p_viewer_user_id IS NULL THEN true
  WHEN p_owner_user_id=p_viewer_user_id THEN false
  WHEN NOT EXISTS (SELECT 1 FROM public.profile_privacy pp WHERE pp.user_id=p_owner_user_id) THEN true
  WHEN EXISTS (SELECT 1 FROM public.user_blocks b
   WHERE (b.blocker_id=p_owner_user_id AND b.blocked_id=p_viewer_user_id)
      OR (b.blocker_id=p_viewer_user_id AND b.blocked_id=p_owner_user_id)) THEN true
  ELSE coalesce((SELECT pp.profile_locked FROM public.profile_privacy pp
                 WHERE pp.user_id=p_owner_user_id),false)
       AND NOT EXISTS (SELECT 1 FROM public.friendships f
        WHERE (f.user_one_id=p_owner_user_id AND f.user_two_id=p_viewer_user_id)
           OR (f.user_two_id=p_owner_user_id AND f.user_one_id=p_viewer_user_id))
 END;
$lock$;
GRANT EXECUTE ON FUNCTION public.nexo_profile_lock_blocks_view(uuid,uuid) TO authenticated, service_role;
