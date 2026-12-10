begin;

create table if not exists public.profile_pinned_posts (
    user_id uuid primary key references auth.users(id) on delete cascade,
    post_id uuid not null unique references public.posts(id) on delete cascade,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.profile_pinned_posts enable row level security;
revoke all on table public.profile_pinned_posts from anon, authenticated;
grant select on table public.profile_pinned_posts to authenticated;

drop policy if exists profile_pinned_posts_select_own on public.profile_pinned_posts;
create policy profile_pinned_posts_select_own
    on public.profile_pinned_posts
    for select to authenticated
    using (user_id = auth.uid());

drop policy if exists nexo_require_aal2_for_enrolled_users on public.profile_pinned_posts;
create policy nexo_require_aal2_for_enrolled_users
    on public.profile_pinned_posts
    as restrictive
    for all to authenticated
    using (public.nexo_mfa_access_allowed())
    with check (public.nexo_mfa_access_allowed());

create or replace function public.nexo_profile_pin_post(p_post_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_post_id is null then
        raise exception 'Choose a post to pin.' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.posts p
        where p.id = p_post_id
          and p.author_id = v_user_id
          and p.status = 'active'
          and p.deleted_at is null
    ) then
        raise exception 'Only your active posts can be pinned.' using errcode = '42501';
    end if;

    insert into public.profile_pinned_posts(user_id, post_id, created_at, updated_at)
    values (v_user_id, p_post_id, now(), now())
    on conflict (user_id)
    do update set post_id = excluded.post_id, updated_at = now();

    return true;
end;
$$;

create or replace function public.nexo_profile_unpin_post()
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_deleted integer;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    delete from public.profile_pinned_posts where user_id = v_user_id;
    get diagnostics v_deleted = row_count;
    return v_deleted > 0;
end;
$$;

create or replace function public.nexo_profile_pinned_post_get(p_member_user_id uuid)
returns table(pinned_post_id uuid)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_viewer_id uuid := auth.uid();
    v_visibility text;
    v_is_friend boolean := false;
    v_post_id uuid;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if p_member_user_id is null then
        return;
    end if;

    select pp.profile_visibility
    into v_visibility
    from public.profiles pr
    join public.profile_privacy pp on pp.user_id = pr.id
    where pr.id = p_member_user_id
      and pr.account_status = 'active';

    if not found then return; end if;

    if p_member_user_id <> v_viewer_id then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_viewer_id and b.blocked_id = p_member_user_id)
               or (b.blocker_id = p_member_user_id and b.blocked_id = v_viewer_id)
        ) then return; end if;

        if public.nexo_profile_lock_blocks_view(p_member_user_id, v_viewer_id) then
            return;
        end if;

        select exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_viewer_id and f.user_two_id = p_member_user_id)
               or (f.user_one_id = p_member_user_id and f.user_two_id = v_viewer_id)
        ) into v_is_friend;

        if not (v_visibility = 'public' or (v_visibility = 'friends' and v_is_friend)) then
            return;
        end if;
    end if;

    select pin.post_id
    into v_post_id
    from public.profile_pinned_posts pin
    join public.posts p on p.id = pin.post_id
    where pin.user_id = p_member_user_id
      and p.author_id = p_member_user_id
      and p.status = 'active'
      and p.deleted_at is null
      and public.nexo_posts_can_view_post(p.id);

    if v_post_id is not null then
        return query select v_post_id;
    end if;
end;
$$;

-- Place an eligible pinned post first in the paginated member timeline. The
-- same visibility helper still decides whether the post can be returned.
do $$
declare
    v_definition text;
    v_old text := 'order by p.created_at desc, p.id desc limit p_limit offset p_offset;';
    v_new text := 'order by case when exists (select 1 from public.profile_pinned_posts pin where pin.user_id = p_member_user_id and pin.post_id = p.id) then 0 else 1 end, p.created_at desc, p.id desc limit p_limit offset p_offset;';
begin
    v_definition := pg_get_functiondef('public.nexo_posts_get_member_profile(uuid,integer,integer)'::regprocedure);
    if position(v_old in v_definition) = 0 then
        raise exception 'Could not locate the member timeline ordering clause for pinned-post prioritization';
    end if;
    execute replace(v_definition, v_old, v_new);
end;
$$;

revoke all on function public.nexo_profile_pin_post(uuid) from public, anon;
revoke all on function public.nexo_profile_unpin_post() from public, anon;
revoke all on function public.nexo_profile_pinned_post_get(uuid) from public, anon;
grant execute on function public.nexo_profile_pin_post(uuid) to authenticated;
grant execute on function public.nexo_profile_unpin_post() to authenticated;
grant execute on function public.nexo_profile_pinned_post_get(uuid) to authenticated;

commit;
