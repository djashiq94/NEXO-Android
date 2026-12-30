-- Minimal disposable Supabase-shaped schema for profile wall-post and tag-review tests.
\set ON_ERROR_STOP on

create extension if not exists pgcrypto;

do $roles$
begin
    if not exists (select 1 from pg_roles where rolname = 'anon') then create role anon nologin; end if;
    if not exists (select 1 from pg_roles where rolname = 'authenticated') then create role authenticated nologin; end if;
    if not exists (select 1 from pg_roles where rolname = 'service_role') then create role service_role nologin; end if;
end;
$roles$;

create schema if not exists auth;
create schema if not exists private;

create or replace function auth.uid()
returns uuid
language sql
stable
as $uid$
    select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid;
$uid$;

create table public.profiles (
    id uuid primary key,
    account_status text not null default 'active',
    first_name text,
    last_name text,
    username text
);

create table public.profile_privacy (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    profile_visibility text not null default 'friends',
    profile_locked boolean not null default false,
    allow_name_discovery boolean not null default false,
    allow_username_discovery boolean not null default false
);

create table public.friendships (
    user_one_id uuid not null references public.profiles(id),
    user_two_id uuid not null references public.profiles(id),
    primary key (user_one_id, user_two_id),
    check (user_one_id <> user_two_id)
);

create table public.user_blocks (
    blocker_id uuid not null references public.profiles(id),
    blocked_id uuid not null references public.profiles(id),
    primary key (blocker_id, blocked_id),
    check (blocker_id <> blocked_id)
);

create table public.user_follows (
    follower_id uuid not null references public.profiles(id),
    following_id uuid not null references public.profiles(id),
    primary key (follower_id, following_id),
    check (follower_id <> following_id)
);

create table public.posts (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references public.profiles(id),
    content text not null default '',
    visibility text not null,
    status text not null default 'active',
    deleted_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    shared_post_id uuid references public.posts(id)
);

create table public.post_custom_audience (
    post_id uuid not null references public.posts(id) on delete cascade,
    owner_user_id uuid not null references public.profiles(id) on delete cascade,
    viewer_user_id uuid not null references public.profiles(id) on delete cascade,
    primary key (post_id, viewer_user_id)
);

create or replace function public.nexo_profile_lock_blocks_view(
    p_owner_user_id uuid,
    p_viewer_user_id uuid default auth.uid()
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select case
        when p_owner_user_id is null or p_viewer_user_id is null then true
        when p_viewer_user_id <> auth.uid() then true
        when p_owner_user_id = p_viewer_user_id then false
        when not exists (
            select 1 from public.profiles p
            where p.id = p_owner_user_id and p.account_status = 'active'
        ) then true
        when exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = p_owner_user_id and b.blocked_id = p_viewer_user_id)
               or (b.blocker_id = p_viewer_user_id and b.blocked_id = p_owner_user_id)
        ) then true
        else coalesce((
            select privacy.profile_locked
            from public.profile_privacy privacy
            where privacy.user_id = p_owner_user_id
        ), false)
        and not exists (
            select 1 from public.friendships f
            where (f.user_one_id = p_owner_user_id and f.user_two_id = p_viewer_user_id)
               or (f.user_two_id = p_owner_user_id and f.user_one_id = p_viewer_user_id)
        )
    end;
$function$;

create or replace function public.nexo_posts_can_view_post(p_post_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select exists (
        select 1 from public.posts p
        where p.id = p_post_id and p.author_id = auth.uid()
    );
$function$;

create or replace function public.nexo_posts_get_member_profile(
    p_member_user_id uuid,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (post_id uuid)
language sql
stable
security definer
set search_path = ''
as $function$
    select p.id
    from public.posts p
    where p.author_id = p_member_user_id
      and p.status = 'active'
      and p.deleted_at is null
      and public.nexo_posts_can_view_post(p.id)
    order by p.created_at desc, p.id desc
    limit p_limit offset p_offset;
$function$;

create or replace function public.nexo_posts_create(
    p_content text,
    p_visibility text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_post_id uuid;
begin
    insert into public.posts(author_id, content, visibility)
    values (auth.uid(), p_content, p_visibility)
    returning id into v_post_id;
    return v_post_id;
end;
$function$;

create or replace function public.nexo_posts_create_custom(
    p_content text,
    p_viewer_user_ids uuid[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_post_id uuid;
    v_viewer_id uuid;
begin
    insert into public.posts(author_id, content, visibility)
    values (auth.uid(), p_content, 'custom')
    returning id into v_post_id;

    foreach v_viewer_id in array p_viewer_user_ids loop
        insert into public.post_custom_audience(post_id, owner_user_id, viewer_user_id)
        values (v_post_id, auth.uid(), v_viewer_id);
    end loop;

    return v_post_id;
end;
$function$;

insert into public.profiles(id, account_status, first_name, last_name, username)
values
    ('10000000-0000-4000-8000-000000000001', 'active', 'Profile', 'Owner', 'profile_owner'),
    ('10000000-0000-4000-8000-000000000002', 'active', 'Post', 'Author', 'post_author'),
    ('10000000-0000-4000-8000-000000000003', 'active', 'Unrelated', 'Member', 'unrelated_member');

insert into public.profile_privacy(user_id, profile_visibility, profile_locked)
values
    ('10000000-0000-4000-8000-000000000001', 'public', false),
    ('10000000-0000-4000-8000-000000000002', 'public', false),
    ('10000000-0000-4000-8000-000000000003', 'public', false);

insert into public.friendships(user_one_id, user_two_id)
values ('10000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000002');
