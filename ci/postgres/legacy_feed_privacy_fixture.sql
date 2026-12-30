-- Disposable Supabase-shaped schema for the legacy-feed privacy integration.
\set ON_ERROR_STOP on
DO $roles$
BEGIN
 IF NOT EXISTS(SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='anon') THEN CREATE ROLE anon NOLOGIN; END IF;
 IF NOT EXISTS(SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='authenticated') THEN CREATE ROLE authenticated NOLOGIN; END IF;
 IF NOT EXISTS(SELECT 1 FROM pg_catalog.pg_roles WHERE rolname='service_role') THEN CREATE ROLE service_role NOLOGIN; END IF;
END;
$roles$;
CREATE SCHEMA IF NOT EXISTS auth;
CREATE OR REPLACE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE AS $uid$
 SELECT NULLIF(pg_catalog.current_setting('request.jwt.claim.sub',true),'')::uuid;
$uid$;
CREATE TABLE public.profiles(id uuid PRIMARY KEY,account_status text NOT NULL DEFAULT 'active',first_name text,last_name text,username text,profile_photo_url text);
CREATE TABLE public.profile_privacy(user_id uuid PRIMARY KEY REFERENCES public.profiles(id),profile_visibility text NOT NULL DEFAULT 'friends',profile_locked boolean NOT NULL DEFAULT false,allow_name_discovery boolean NOT NULL DEFAULT true,allow_username_discovery boolean NOT NULL DEFAULT true);
CREATE TABLE public.friendships(user_one_id uuid NOT NULL,user_two_id uuid NOT NULL,PRIMARY KEY(user_one_id,user_two_id),CHECK(user_one_id<>user_two_id));
CREATE TABLE public.user_blocks(blocker_id uuid NOT NULL,blocked_id uuid NOT NULL,PRIMARY KEY(blocker_id,blocked_id),CHECK(blocker_id<>blocked_id));
CREATE TABLE public.user_follows(follower_id uuid NOT NULL,following_id uuid NOT NULL,PRIMARY KEY(follower_id,following_id),CHECK(follower_id<>following_id));
CREATE TABLE public.posts(id uuid PRIMARY KEY,author_id uuid NOT NULL REFERENCES public.profiles(id),content text NOT NULL DEFAULT '',visibility text NOT NULL,status text NOT NULL DEFAULT 'active',deleted_at timestamptz,created_at timestamptz NOT NULL DEFAULT now(),shared_post_id uuid REFERENCES public.posts(id));
CREATE TABLE public.post_reactions(id uuid PRIMARY KEY DEFAULT gen_random_uuid(),post_id uuid NOT NULL REFERENCES public.posts(id),user_id uuid NOT NULL REFERENCES public.profiles(id),reaction text NOT NULL);
CREATE TABLE public.post_comments(id uuid PRIMARY KEY DEFAULT gen_random_uuid(),post_id uuid NOT NULL REFERENCES public.posts(id),author_id uuid REFERENCES public.profiles(id),body text,status text NOT NULL DEFAULT 'active');
