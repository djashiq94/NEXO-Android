-- Profile wall-post and tag-review controls, reusing profile_privacy,
-- friendships, blocks, and the shared Post visibility boundary.
-- Existing posts remain approved and unchanged; new profile-wall posts may
-- remain pending until the profile owner reviews them.

begin;

alter table public.profile_privacy
    add column if not exists who_can_post_on_profile text not null default 'friends'
        check (who_can_post_on_profile in ('everyone','friends','nobody'));
alter table public.profile_privacy
    add column if not exists who_can_tag_me text not null default 'friends'
        check (who_can_tag_me in ('everyone','friends','nobody'));
alter table public.profile_privacy
    add column if not exists review_profile_posts_before_appearing boolean not null default true;
alter table public.profile_privacy
    add column if not exists review_tags_before_appearing boolean not null default true;

alter table public.posts
    add column if not exists profile_target_user_id uuid
        references public.profiles(id) on delete cascade;
alter table public.posts
    add column if not exists profile_review_status text not null default 'approved'
        check (profile_review_status in ('pending','approved','rejected'));
alter table public.posts
    add column if not exists profile_reviewed_at timestamptz;

do $migration$
begin
    if not exists (
        select 1 from pg_constraint
        where conrelid = 'public.posts'::regclass
          and conname = 'posts_profile_target_not_author'
    ) then
        alter table public.posts
            add constraint posts_profile_target_not_author
            check (profile_target_user_id is null or profile_target_user_id <> author_id);
    end if;
end;
$migration$;

create index if not exists posts_profile_target_timeline_idx
    on public.posts(profile_target_user_id, created_at desc, id desc)
    where profile_target_user_id is not null and status = 'active' and deleted_at is null;

create table if not exists public.post_tags (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts(id) on delete cascade,
    tagged_user_id uuid not null references public.profiles(id) on delete cascade,
    tagger_user_id uuid not null references public.profiles(id) on delete cascade,
    status text not null default 'pending'
        check (status in ('pending','approved','rejected','removed')),
    created_at timestamptz not null default now(),
    reviewed_at timestamptz,
    constraint post_tags_post_member_unique unique (post_id, tagged_user_id),
    constraint post_tags_no_self_tag check (tagged_user_id <> tagger_user_id)
);

create index if not exists post_tags_tagged_status_created_idx
    on public.post_tags(tagged_user_id, status, created_at desc);
create index if not exists post_tags_post_status_idx
    on public.post_tags(post_id, status);

alter table public.post_tags enable row level security;
revoke all on table public.post_tags from public, anon, authenticated;

-- Internal arbitrary-viewer evaluator. App-facing reads continue through
-- public.nexo_posts_can_view_post(auth.uid()); tags never grant post access.
create or replace function private.nexo_posts_can_view_post_for_viewer(
    p_post_id uuid,
    p_viewer_id uuid
)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select p_viewer_id is not null and exists (
        select 1
        from public.posts p
        join public.profiles author_profile on author_profile.id = p.author_id
        left join public.profile_privacy author_privacy on author_privacy.user_id = author_profile.id
        where p.id = p_post_id
          and p.status = 'active'
          and p.deleted_at is null
          and author_profile.account_status = 'active'
          and exists (
              select 1 from public.profiles viewer_profile
              where viewer_profile.id = p_viewer_id
                and viewer_profile.account_status = 'active'
          )
          and (
              p.author_id = p_viewer_id
              or not coalesce(author_privacy.profile_locked, false)
              or exists (
                  select 1 from public.friendships f
                  where (f.user_one_id = p_viewer_id and f.user_two_id = p.author_id)
                     or (f.user_two_id = p_viewer_id and f.user_one_id = p.author_id)
              )
          )
          and (
              p.author_id = p_viewer_id
              or (
                  not exists (
                      select 1 from public.user_blocks b
                      where (b.blocker_id = p_viewer_id and b.blocked_id = p.author_id)
                         or (b.blocker_id = p.author_id and b.blocked_id = p_viewer_id)
                  )
                  and (
                      p.visibility = 'public'
                      or (
                          p.visibility = 'friends'
                          and exists (
                              select 1 from public.friendships f
                              where (f.user_one_id = p_viewer_id and f.user_two_id = p.author_id)
                                 or (f.user_two_id = p_viewer_id and f.user_one_id = p.author_id)
                          )
                      )
                      or (
                          p.visibility = 'followers'
                          and exists (
                              select 1 from public.user_follows uf
                              where uf.follower_id = p_viewer_id
                                and uf.following_id = p.author_id
                          )
                      )
                      or (
                          p.visibility = 'custom'
                          and exists (
                              select 1
                              from public.post_custom_audience a
                              join public.friendships f
                                on (f.user_one_id = p.author_id and f.user_two_id = a.viewer_user_id)
                                or (f.user_two_id = p.author_id and f.user_one_id = a.viewer_user_id)
                              where a.post_id = p.id
                                and a.owner_user_id = p.author_id
                                and a.viewer_user_id = p_viewer_id
                          )
                      )
                  )
              )
          )
          and (
              p.profile_target_user_id is null
              or exists (
                  select 1
                  from public.profiles target_profile
                  left join public.profile_privacy target_privacy
                    on target_privacy.user_id = target_profile.id
                  where target_profile.id = p.profile_target_user_id
                    and target_profile.account_status = 'active'
                    and not exists (
                        select 1 from public.user_blocks b
                        where (b.blocker_id = p_viewer_id and b.blocked_id = p.profile_target_user_id)
                           or (b.blocker_id = p.profile_target_user_id and b.blocked_id = p_viewer_id)
                    )
                    and (
                        p.profile_review_status = 'approved'
                        or (
                            p.profile_review_status = 'pending'
                            and p_viewer_id in (p.author_id, p.profile_target_user_id)
                        )
                    )
                    and (
                        p_viewer_id in (p.author_id, p.profile_target_user_id)
                        or (
                            (
                                not coalesce(target_privacy.profile_locked, false)
                                or exists (
                                    select 1 from public.friendships f
                                    where (f.user_one_id = p_viewer_id and f.user_two_id = p.profile_target_user_id)
                                       or (f.user_two_id = p_viewer_id and f.user_one_id = p.profile_target_user_id)
                                )
                            )
                            and (
                                coalesce(target_privacy.profile_visibility, 'friends') = 'public'
                                or (
                                    coalesce(target_privacy.profile_visibility, 'friends') = 'friends'
                                    and exists (
                                        select 1 from public.friendships f
                                        where (f.user_one_id = p_viewer_id and f.user_two_id = p.profile_target_user_id)
                                           or (f.user_two_id = p_viewer_id and f.user_one_id = p.profile_target_user_id)
                                    )
                                )
                            )
                        )
                    )
              )
          )
          and (
              p.shared_post_id is null
              or private.nexo_posts_can_view_post_for_viewer(p.shared_post_id, p_viewer_id)
          )
    );
$function$;

revoke all on function private.nexo_posts_can_view_post_for_viewer(uuid,uuid)
    from public, anon, authenticated;

create or replace function public.nexo_posts_can_view_post(p_post_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select private.nexo_posts_can_view_post_for_viewer(p_post_id, auth.uid());
$function$;

-- Extend the existing profile timeline RPC rather than adding a parallel feed.
do $migration$
declare
    v_definition text;
    v_old text := 'where p.author_id = p_member_user_id';
    v_new text := 'where ((p.author_id = p_member_user_id and p.profile_target_user_id is null) or p.profile_target_user_id = p_member_user_id)';
begin
    v_definition := pg_get_functiondef(
        'public.nexo_posts_get_member_profile(uuid,integer,integer)'::regprocedure
    );
    if position('p.profile_target_user_id = p_member_user_id' in lower(v_definition)) = 0 then
        if position(v_old in v_definition) = 0 then
            raise exception 'Could not locate the existing member profile timeline filter';
        end if;
        v_definition := replace(v_definition, v_old, v_new);
        execute v_definition;
    end if;
end;
$migration$;

create or replace function public.nexo_profile_can_post_on_profile(p_profile_user_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $function$
    select auth.uid() is not null and exists (
        select 1
        from public.profiles actor
        join public.profiles target on target.id = p_profile_user_id
        left join public.profile_privacy privacy on privacy.user_id = target.id
        where actor.id = auth.uid()
          and actor.account_status = 'active'
          and target.id <> auth.uid()
          and target.account_status = 'active'
          and coalesce(privacy.who_can_post_on_profile, 'friends') <> 'nobody'
          and not exists (
              select 1 from public.user_blocks b
              where (b.blocker_id = auth.uid() and b.blocked_id = target.id)
                 or (b.blocker_id = target.id and b.blocked_id = auth.uid())
          )
          and not public.nexo_profile_lock_blocks_view(target.id, auth.uid())
          and (
              coalesce(privacy.who_can_post_on_profile, 'friends') = 'everyone'
              or exists (
                  select 1 from public.friendships f
                  where (f.user_one_id = auth.uid() and f.user_two_id = target.id)
                     or (f.user_two_id = auth.uid() and f.user_one_id = target.id)
              )
          )
    );
$function$;

create or replace function public.nexo_posts_create_on_profile(
    p_profile_user_id uuid,
    p_content text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_author_id uuid := auth.uid();
    v_permission text;
    v_review_required boolean;
    v_visibility text;
    v_post_id uuid;
begin
    if v_author_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_profile_user_id is null or p_profile_user_id = v_author_id then
        raise exception 'Choose another member profile' using errcode = '22023';
    end if;
    if p_content is null or char_length(btrim(p_content)) not between 1 and 5000 then
        raise exception 'Post text must be between 1 and 5000 characters' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles author
        where author.id = v_author_id and author.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    select
        coalesce(privacy.who_can_post_on_profile, 'friends'),
        coalesce(privacy.review_profile_posts_before_appearing, true)
    into v_permission, v_review_required
    from public.profiles target
    left join public.profile_privacy privacy on privacy.user_id = target.id
    where target.id = p_profile_user_id
      and target.account_status = 'active';

    if not found then
        raise exception 'Profile is unavailable' using errcode = '42501';
    end if;
    if v_permission = 'nobody' then
        raise exception 'This member is not accepting profile posts' using errcode = '42501';
    end if;
    if exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_author_id and b.blocked_id = p_profile_user_id)
           or (b.blocker_id = p_profile_user_id and b.blocked_id = v_author_id)
    ) then
        raise exception 'Profile posts are unavailable' using errcode = '42501';
    end if;
    if public.nexo_profile_lock_blocks_view(p_profile_user_id, v_author_id) then
        raise exception 'Profile posts are available only to approved friends' using errcode = '42501';
    end if;
    if v_permission = 'friends' and not exists (
        select 1 from public.friendships f
        where (f.user_one_id = v_author_id and f.user_two_id = p_profile_user_id)
           or (f.user_two_id = v_author_id and f.user_one_id = p_profile_user_id)
    ) then
        raise exception 'Only friends can post on this profile' using errcode = '42501';
    end if;

    v_visibility := case when v_permission = 'everyone' then 'public' else 'friends' end;

    insert into public.posts(
        author_id, content, visibility, profile_target_user_id,
        profile_review_status, profile_reviewed_at
    )
    values (
        v_author_id, btrim(p_content), v_visibility, p_profile_user_id,
        case when v_review_required then 'pending' else 'approved' end,
        case when v_review_required then null else now() end
    )
    returning id into v_post_id;

    return v_post_id;
end;
$function$;

create or replace function public.nexo_posts_get_profile_post_reviews(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    post_id uuid,
    author_id uuid,
    author_name text,
    username text,
    content text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_owner_id uuid := auth.uid();
begin
    if v_owner_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid profile post review page' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_owner_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    return query
    select
        p.id, p.author_id,
        pg_catalog.btrim(coalesce(author.first_name, '') || ' ' || coalesce(author.last_name, '')),
        author.username::text, p.content, p.created_at
    from public.posts p
    join public.profiles author on author.id = p.author_id
    where p.profile_target_user_id = v_owner_id
      and p.profile_review_status = 'pending'
      and p.status = 'active'
      and p.deleted_at is null
      and author.account_status = 'active'
    order by p.created_at desc, p.id desc
    limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_posts_review_profile_post(
    p_post_id uuid,
    p_decision text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_decision is null or p_decision not in ('approve','reject') then
        raise exception 'Invalid profile post review decision' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = auth.uid() and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    update public.posts p
       set profile_review_status = case when p_decision = 'approve' then 'approved' else 'rejected' end,
           profile_reviewed_at = now(),
           updated_at = now()
     where p.id = p_post_id
       and p.profile_target_user_id = auth.uid()
       and p.profile_review_status = 'pending'
       and p.status = 'active'
       and p.deleted_at is null;

    return found;
end;
$function$;

create or replace function public.nexo_posts_tag_member(
    p_post_id uuid,
    p_tagged_user_id uuid
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_tagger_id uuid := auth.uid();
    v_tag_permission text;
    v_review_required boolean;
    v_status text;
    v_tag_id uuid;
begin
    if v_tagger_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_post_id is null or p_tagged_user_id is null or p_tagged_user_id = v_tagger_id then
        raise exception 'Choose another active member to tag' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_tagger_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.posts p
        where p.id = p_post_id
          and p.author_id = v_tagger_id
          and p.status = 'active'
          and p.deleted_at is null
    ) then
        raise exception 'Only the post author can add tags' using errcode = '42501';
    end if;
    if not private.nexo_posts_can_view_post_for_viewer(p_post_id, p_tagged_user_id) then
        raise exception 'The selected member cannot view this post' using errcode = '42501';
    end if;

    select
        coalesce(privacy.who_can_tag_me, 'friends'),
        coalesce(privacy.review_tags_before_appearing, true)
    into v_tag_permission, v_review_required
    from public.profiles target
    left join public.profile_privacy privacy on privacy.user_id = target.id
    where target.id = p_tagged_user_id
      and target.account_status = 'active';

    if not found then
        raise exception 'Tagged member is unavailable' using errcode = '42501';
    end if;
    if v_tag_permission = 'nobody' then
        raise exception 'This member is not accepting tags' using errcode = '42501';
    end if;
    if exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_tagger_id and b.blocked_id = p_tagged_user_id)
           or (b.blocker_id = p_tagged_user_id and b.blocked_id = v_tagger_id)
    ) then
        raise exception 'Tagging is unavailable' using errcode = '42501';
    end if;
    if v_tag_permission = 'friends' and not exists (
        select 1 from public.friendships f
        where (f.user_one_id = v_tagger_id and f.user_two_id = p_tagged_user_id)
           or (f.user_two_id = v_tagger_id and f.user_one_id = p_tagged_user_id)
    ) then
        raise exception 'Only friends can tag this member' using errcode = '42501';
    end if;

    v_status := case when v_review_required then 'pending' else 'approved' end;
    insert into public.post_tags(post_id, tagged_user_id, tagger_user_id, status)
    values (p_post_id, p_tagged_user_id, v_tagger_id, v_status)
    on conflict (post_id, tagged_user_id) do update
       set tagger_user_id = excluded.tagger_user_id,
           status = excluded.status,
           created_at = now(),
           reviewed_at = null
     where public.post_tags.status in ('rejected','removed')
    returning id into v_tag_id;

    if v_tag_id is null then
        select t.id into v_tag_id
        from public.post_tags t
        where t.post_id = p_post_id and t.tagged_user_id = p_tagged_user_id;
    end if;

    return v_tag_id;
end;
$function$;

create or replace function public.nexo_posts_get_my_pending_tags(
    p_limit integer default 30,
    p_offset integer default 0
)
returns table (
    tag_id uuid,
    post_id uuid,
    tagger_user_id uuid,
    tagger_name text,
    username text,
    post_content text,
    created_at timestamptz
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_limit is null or p_limit not between 1 and 100
       or p_offset is null or p_offset not between 0 and 10000 then
        raise exception 'Invalid tag review page' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = v_viewer_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    return query
    select
        t.id, p.id, t.tagger_user_id,
        pg_catalog.btrim(coalesce(tagger.first_name, '') || ' ' || coalesce(tagger.last_name, '')),
        tagger.username::text, p.content, t.created_at
    from public.post_tags t
    join public.posts p on p.id = t.post_id
    join public.profiles tagger on tagger.id = t.tagger_user_id
    where t.tagged_user_id = v_viewer_id
      and t.status = 'pending'
      and p.status = 'active'
      and p.deleted_at is null
      and tagger.account_status = 'active'
      and private.nexo_posts_can_view_post_for_viewer(p.id, v_viewer_id)
    order by t.created_at desc, t.id desc
    limit p_limit offset p_offset;
end;
$function$;

create or replace function public.nexo_posts_review_tag(
    p_tag_id uuid,
    p_decision text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if p_decision is null or p_decision not in ('approve','reject') then
        raise exception 'Invalid tag review decision' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = auth.uid() and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    update public.post_tags t
       set status = case when p_decision = 'approve' then 'approved' else 'rejected' end,
           reviewed_at = now()
     where t.id = p_tag_id
       and t.tagged_user_id = auth.uid()
       and t.status = 'pending'
       and private.nexo_posts_can_view_post_for_viewer(t.post_id, auth.uid());

    return found;
end;
$function$;

create or replace function public.nexo_posts_get_approved_tags(p_post_id uuid)
returns table (
    tagged_user_id uuid,
    username text,
    first_name text,
    last_name text
)
language sql
stable
security definer
set search_path = ''
as $function$
    select target.id, target.username::text, target.first_name, target.last_name
    from public.post_tags t
    join public.profiles target on target.id = t.tagged_user_id
    where t.post_id = p_post_id
      and t.status = 'approved'
      and target.account_status = 'active'
      and public.nexo_posts_can_view_post(p_post_id)
      and exists (
          select 1 from public.profiles viewer
          where viewer.id = auth.uid() and viewer.account_status = 'active'
      )
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = auth.uid() and b.blocked_id = target.id)
             or (b.blocker_id = target.id and b.blocked_id = auth.uid())
      )
    order by t.created_at, t.id;
$function$;

create or replace function public.nexo_posts_remove_my_tag(p_tag_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
    if auth.uid() is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p
        where p.id = auth.uid() and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    update public.post_tags t
       set status = 'removed',
           reviewed_at = now()
     where t.id = p_tag_id
       and t.status in ('pending','approved')
       and (t.tagged_user_id = auth.uid() or t.tagger_user_id = auth.uid());
    return found;
end;
$function$;

revoke all on function public.nexo_profile_can_post_on_profile(uuid) from public, anon;
grant execute on function public.nexo_profile_can_post_on_profile(uuid) to authenticated;
revoke all on function public.nexo_posts_create_on_profile(uuid,text) from public, anon;
grant execute on function public.nexo_posts_create_on_profile(uuid,text) to authenticated;
revoke all on function public.nexo_posts_get_profile_post_reviews(integer,integer) from public, anon;
grant execute on function public.nexo_posts_get_profile_post_reviews(integer,integer) to authenticated;
revoke all on function public.nexo_posts_review_profile_post(uuid,text) from public, anon;
grant execute on function public.nexo_posts_review_profile_post(uuid,text) to authenticated;
revoke all on function public.nexo_posts_tag_member(uuid,uuid) from public, anon;
grant execute on function public.nexo_posts_tag_member(uuid,uuid) to authenticated;
revoke all on function public.nexo_posts_get_my_pending_tags(integer,integer) from public, anon;
grant execute on function public.nexo_posts_get_my_pending_tags(integer,integer) to authenticated;
revoke all on function public.nexo_posts_review_tag(uuid,text) from public, anon;
grant execute on function public.nexo_posts_review_tag(uuid,text) to authenticated;
revoke all on function public.nexo_posts_get_approved_tags(uuid) from public, anon;
grant execute on function public.nexo_posts_get_approved_tags(uuid) to authenticated;
revoke all on function public.nexo_posts_remove_my_tag(uuid) from public, anon;
grant execute on function public.nexo_posts_remove_my_tag(uuid) to authenticated;

commit;
