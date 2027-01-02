-- Forward migration: Facebook Edit Profile structured details & Comments parity (downvotes, sheet metadata, threaded group comments)
begin;

-- =========================================================
-- 1. Support 'high_school' in profile_experience_items
-- =========================================================
alter table public.profile_experience_items
    drop constraint if exists profile_experience_items_entry_type_check;

alter table public.profile_experience_items
    add constraint profile_experience_items_entry_type_check
    check (entry_type in ('work', 'education', 'high_school'));

create or replace function public.nexo_profile_upsert_experience(
    p_id uuid default null,
    p_entry_type text default 'work',
    p_organization text default '',
    p_role_or_degree text default null,
    p_subtitle text default null,
    p_is_current boolean default false,
    p_visibility text default 'friends'
)
returns public.profile_experience_items
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_type text := lower(pg_catalog.btrim(coalesce(p_entry_type, 'work')));
    v_org text := pg_catalog.btrim(coalesce(p_organization, ''));
    v_role text := nullif(pg_catalog.btrim(coalesce(p_role_or_degree, '')), '');
    v_sub text := nullif(pg_catalog.btrim(coalesce(p_subtitle, '')), '');
    v_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_visibility)), ''), 'friends');
    v_next_sort integer;
    v_row public.profile_experience_items;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if v_type not in ('work', 'education', 'high_school') then
        raise exception 'Entry type must be work, education, or high_school.' using errcode = '22023';
    end if;
    if char_length(v_org) not between 1 and 120 then
        raise exception 'Organization name must be 1 to 120 characters.' using errcode = '22023';
    end if;
    if v_role is not null and char_length(v_role) > 120 then
        raise exception 'Role or degree cannot exceed 120 characters.' using errcode = '22023';
    end if;
    if v_sub is not null and char_length(v_sub) > 120 then
        raise exception 'Subtitle cannot exceed 120 characters.' using errcode = '22023';
    end if;
    if v_vis not in ('public', 'friends', 'only_me') then
        raise exception 'Invalid experience visibility.' using errcode = '22023';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtext('nexo_profile_exp:' || v_user_id::text));

    if p_id is null then
        if (select pg_catalog.count(*) from public.profile_experience_items where user_id = v_user_id) >= 24 then
            raise exception 'You can add up to 24 work and education items.' using errcode = '22023';
        end if;
        select coalesce(pg_catalog.max(sort_order) + 1, 0) into v_next_sort
        from public.profile_experience_items where user_id = v_user_id;

        insert into public.profile_experience_items (
            user_id, entry_type, organization, role_or_degree, subtitle, is_current, visibility, sort_order
        )
        values (
            v_user_id, v_type, v_org, v_role, v_sub, coalesce(p_is_current, false), v_vis, v_next_sort
        )
        returning * into v_row;
    else
        update public.profile_experience_items
        set entry_type = v_type,
            organization = v_org,
            role_or_degree = v_role,
            subtitle = v_sub,
            is_current = coalesce(p_is_current, false),
            visibility = v_vis
        where id = p_id and user_id = v_user_id
        returning * into v_row;
        if not found then
            raise exception 'Experience item not found.' using errcode = '42501';
        end if;
    end if;

    return v_row;
end;
$function$;

-- =========================================================
-- 2. Structured Facebook Edit Profile details table & RPCs
-- =========================================================
create table if not exists public.profile_about_details (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    category text not null default '',
    pinned_detail_keys jsonb not null default '[]'::jsonb,
    city_visibility text not null default 'public' check (city_visibility in ('public', 'friends', 'only_me')),
    hometown_visibility text not null default 'public' check (hometown_visibility in ('public', 'friends', 'only_me')),
    relationship_status text not null default '',
    relationship_partner text not null default '',
    relationship_visibility text not null default 'friends' check (relationship_visibility in ('public', 'friends', 'only_me')),
    family_members jsonb not null default '[]'::jsonb,
    family_visibility text not null default 'friends' check (family_visibility in ('public', 'friends', 'only_me')),
    gender_visibility text not null default 'only_me' check (gender_visibility in ('public', 'friends', 'only_me')),
    languages jsonb not null default '[]'::jsonb,
    languages_visibility text not null default 'only_me' check (languages_visibility in ('public', 'friends', 'only_me')),
    hobbies jsonb not null default '[]'::jsonb,
    hobbies_visibility text not null default 'public' check (hobbies_visibility in ('public', 'friends', 'only_me')),
    interests_music text not null default '',
    interests_tv text not null default '',
    interests_movies text not null default '',
    interests_games text not null default '',
    interests_sports text not null default '',
    places_lived text not null default '',
    contact_email text not null default '',
    contact_email_visibility text not null default 'only_me' check (contact_email_visibility in ('public', 'friends', 'only_me')),
    phone_visibility text not null default 'only_me' check (phone_visibility in ('public', 'friends', 'only_me')),
    promo_offer_title text not null default '',
    promo_offer_url text,
    social_handles_visibility text not null default 'friends' check (social_handles_visibility in ('public', 'friends', 'only_me')),
    updated_at timestamptz not null default now()
);

alter table public.profile_about_details enable row level security;
revoke all on table public.profile_about_details from public, anon, authenticated;

drop policy if exists profile_about_details_owner_all on public.profile_about_details;
create policy profile_about_details_owner_all
    on public.profile_about_details
    for all
    to authenticated
    using ((select auth.uid()) = user_id)
    with check ((select auth.uid()) = user_id);

create or replace function public.nexo_profile_get_about_details(
    p_member_user_id uuid default null
)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_target_id uuid := coalesce(p_member_user_id, v_viewer_id);
    v_is_owner boolean;
    v_is_friend boolean := false;
    v_locked boolean := false;
    v_row public.profile_about_details;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if v_target_id is null then
        raise exception 'Profile unavailable' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.profiles vp where vp.id = v_viewer_id and vp.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if not exists (
        select 1 from public.profiles tp where tp.id = v_target_id and tp.account_status = 'active'
    ) then
        raise exception 'Profile unavailable' using errcode = '42501';
    end if;

    v_is_owner := (v_viewer_id = v_target_id);

    if not v_is_owner then
        if exists (
            select 1 from public.user_blocks b
            where (b.blocker_id = v_viewer_id and b.blocked_id = v_target_id)
               or (b.blocker_id = v_target_id and b.blocked_id = v_viewer_id)
        ) then
            raise exception 'Profile unavailable' using errcode = '42501';
        end if;
        select exists (
            select 1 from public.friendships f
            where (f.user_one_id = v_viewer_id and f.user_two_id = v_target_id)
               or (f.user_one_id = v_target_id and f.user_two_id = v_viewer_id)
        ) into v_is_friend;

        select coalesce(pp.profile_locked, false) into v_locked
        from public.profile_privacy pp where pp.user_id = v_target_id;
    end if;

    select * into v_row
    from public.profile_about_details d
    where d.user_id = v_target_id;

    if not found then
        return jsonb_build_object(
            'user_id', v_target_id,
            'category', '',
            'pinned_detail_keys', '[]'::jsonb,
            'city_visibility', 'public',
            'hometown_visibility', 'public',
            'relationship_status', '',
            'relationship_partner', '',
            'relationship_visibility', 'friends',
            'family_members', '[]'::jsonb,
            'family_visibility', 'friends',
            'gender_visibility', 'only_me',
            'languages', '[]'::jsonb,
            'languages_visibility', 'only_me',
            'hobbies', '[]'::jsonb,
            'hobbies_visibility', 'public',
            'interests_music', '',
            'interests_tv', '',
            'interests_movies', '',
            'interests_games', '',
            'interests_sports', '',
            'places_lived', '',
            'contact_email', '',
            'contact_email_visibility', 'only_me',
            'phone_visibility', 'only_me',
            'promo_offer_title', '',
            'promo_offer_url', null,
            'social_handles_visibility', 'friends'
        );
    end if;

    if v_is_owner then
        return to_jsonb(v_row);
    end if;

    return jsonb_build_object(
        'user_id', v_row.user_id,
        'category', case when not v_locked or v_is_friend then v_row.category else '' end,
        'pinned_detail_keys', case when not v_locked or v_is_friend then v_row.pinned_detail_keys else '[]'::jsonb end,
        'city_visibility', v_row.city_visibility,
        'hometown_visibility', v_row.hometown_visibility,
        'relationship_status', case
            when v_row.relationship_visibility = 'public' and not v_locked then v_row.relationship_status
            when v_row.relationship_visibility = 'friends' and v_is_friend then v_row.relationship_status
            else ''
        end,
        'relationship_partner', case
            when v_row.relationship_visibility = 'public' and not v_locked then v_row.relationship_partner
            when v_row.relationship_visibility = 'friends' and v_is_friend then v_row.relationship_partner
            else ''
        end,
        'relationship_visibility', v_row.relationship_visibility,
        'family_members', case
            when v_row.family_visibility = 'public' and not v_locked then v_row.family_members
            when v_row.family_visibility = 'friends' and v_is_friend then v_row.family_members
            else '[]'::jsonb
        end,
        'family_visibility', v_row.family_visibility,
        'gender_visibility', v_row.gender_visibility,
        'languages', case
            when v_row.languages_visibility = 'public' and not v_locked then v_row.languages
            when v_row.languages_visibility = 'friends' and v_is_friend then v_row.languages
            else '[]'::jsonb
        end,
        'languages_visibility', v_row.languages_visibility,
        'hobbies', case
            when v_row.hobbies_visibility = 'public' and not v_locked then v_row.hobbies
            when v_row.hobbies_visibility = 'friends' and v_is_friend then v_row.hobbies
            else '[]'::jsonb
        end,
        'hobbies_visibility', v_row.hobbies_visibility,
        'interests_music', case when not v_locked or v_is_friend then v_row.interests_music else '' end,
        'interests_tv', case when not v_locked or v_is_friend then v_row.interests_tv else '' end,
        'interests_movies', case when not v_locked or v_is_friend then v_row.interests_movies else '' end,
        'interests_games', case when not v_locked or v_is_friend then v_row.interests_games else '' end,
        'interests_sports', case when not v_locked or v_is_friend then v_row.interests_sports else '' end,
        'places_lived', case when not v_locked or v_is_friend then v_row.places_lived else '' end,
        'contact_email', case
            when v_row.contact_email_visibility = 'public' and not v_locked then v_row.contact_email
            when v_row.contact_email_visibility = 'friends' and v_is_friend then v_row.contact_email
            else ''
        end,
        'contact_email_visibility', v_row.contact_email_visibility,
        'phone_visibility', v_row.phone_visibility,
        'promo_offer_title', case when not v_locked or v_is_friend then v_row.promo_offer_title else '' end,
        'promo_offer_url', case when not v_locked or v_is_friend then v_row.promo_offer_url else null end,
        'social_handles_visibility', v_row.social_handles_visibility
    );
end;
$function$;

revoke all on function public.nexo_profile_get_about_details(uuid) from public, anon;
grant execute on function public.nexo_profile_get_about_details(uuid) to authenticated;

create or replace function public.nexo_profile_upsert_about_details(
    p_payload jsonb
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_cat text := pg_catalog.btrim(coalesce(p_payload->>'category', ''));
    v_pinned jsonb := coalesce(p_payload->'pinned_detail_keys', '[]'::jsonb);
    v_city_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'city_visibility')), ''), 'public');
    v_hometown_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'hometown_visibility')), ''), 'public');
    v_rel_status text := pg_catalog.btrim(coalesce(p_payload->>'relationship_status', ''));
    v_rel_partner text := pg_catalog.btrim(coalesce(p_payload->>'relationship_partner', ''));
    v_rel_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'relationship_visibility')), ''), 'friends');
    v_family jsonb := coalesce(p_payload->'family_members', '[]'::jsonb);
    v_family_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'family_visibility')), ''), 'friends');
    v_gender_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'gender_visibility')), ''), 'only_me');
    v_langs jsonb := coalesce(p_payload->'languages', '[]'::jsonb);
    v_langs_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'languages_visibility')), ''), 'only_me');
    v_hobbies jsonb := coalesce(p_payload->'hobbies', '[]'::jsonb);
    v_hobbies_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'hobbies_visibility')), ''), 'public');
    v_music text := pg_catalog.btrim(coalesce(p_payload->>'interests_music', ''));
    v_tv text := pg_catalog.btrim(coalesce(p_payload->>'interests_tv', ''));
    v_movies text := pg_catalog.btrim(coalesce(p_payload->>'interests_movies', ''));
    v_games text := pg_catalog.btrim(coalesce(p_payload->>'interests_games', ''));
    v_sports text := pg_catalog.btrim(coalesce(p_payload->>'interests_sports', ''));
    v_places text := pg_catalog.btrim(coalesce(p_payload->>'places_lived', ''));
    v_email text := pg_catalog.btrim(coalesce(p_payload->>'contact_email', ''));
    v_email_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'contact_email_visibility')), ''), 'only_me');
    v_phone_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'phone_visibility')), ''), 'only_me');
    v_promo_title text := pg_catalog.btrim(coalesce(p_payload->>'promo_offer_title', ''));
    v_promo_url text := nullif(pg_catalog.btrim(coalesce(p_payload->>'promo_offer_url', '')), '');
    v_social_vis text := coalesce(nullif(lower(pg_catalog.btrim(p_payload->>'social_handles_visibility')), ''), 'friends');
    v_row public.profile_about_details;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    if v_city_vis not in ('public', 'friends', 'only_me')
       or v_hometown_vis not in ('public', 'friends', 'only_me')
       or v_rel_vis not in ('public', 'friends', 'only_me')
       or v_family_vis not in ('public', 'friends', 'only_me')
       or v_gender_vis not in ('public', 'friends', 'only_me')
       or v_langs_vis not in ('public', 'friends', 'only_me')
       or v_hobbies_vis not in ('public', 'friends', 'only_me')
       or v_email_vis not in ('public', 'friends', 'only_me')
       or v_phone_vis not in ('public', 'friends', 'only_me')
       or v_social_vis not in ('public', 'friends', 'only_me') then
        raise exception 'Invalid visibility option.' using errcode = '22023';
    end if;

    if jsonb_typeof(v_pinned) <> 'array' or jsonb_array_length(v_pinned) > 20
       or jsonb_typeof(v_family) <> 'array' or jsonb_array_length(v_family) > 20
       or jsonb_typeof(v_langs) <> 'array' or jsonb_array_length(v_langs) > 20
       or jsonb_typeof(v_hobbies) <> 'array' or jsonb_array_length(v_hobbies) > 30 then
        raise exception 'Too many profile detail entries.' using errcode = '22023';
    end if;

    if char_length(v_cat) > 80
       or char_length(v_rel_status) > 60
       or char_length(v_rel_partner) > 100
       or char_length(v_music) > 300
       or char_length(v_tv) > 300
       or char_length(v_movies) > 300
       or char_length(v_games) > 300
       or char_length(v_sports) > 300
       or char_length(v_places) > 400
       or char_length(v_email) > 160
       or char_length(v_promo_title) > 140 then
        raise exception 'One or more profile detail fields exceed allowed length.' using errcode = '22023';
    end if;

    if v_promo_url is not null and (v_promo_url !~* '^https?://[^\s]+$' or char_length(v_promo_url) > 500) then
        raise exception 'Offer link must start with https:// or http://.' using errcode = '22023';
    end if;

    insert into public.profile_about_details (
        user_id, category, pinned_detail_keys, city_visibility, hometown_visibility,
        relationship_status, relationship_partner, relationship_visibility,
        family_members, family_visibility, gender_visibility,
        languages, languages_visibility, hobbies, hobbies_visibility,
        interests_music, interests_tv, interests_movies, interests_games, interests_sports,
        places_lived, contact_email, contact_email_visibility, phone_visibility,
        promo_offer_title, promo_offer_url, social_handles_visibility, updated_at
    )
    values (
        v_user_id, v_cat, v_pinned, v_city_vis, v_hometown_vis,
        v_rel_status, v_rel_partner, v_rel_vis,
        v_family, v_family_vis, v_gender_vis,
        v_langs, v_langs_vis, v_hobbies, v_hobbies_vis,
        v_music, v_tv, v_movies, v_games, v_sports,
        v_places, v_email, v_email_vis, v_phone_vis,
        v_promo_title, v_promo_url, v_social_vis, pg_catalog.now()
    )
    on conflict (user_id) do update
    set category = excluded.category,
        pinned_detail_keys = excluded.pinned_detail_keys,
        city_visibility = excluded.city_visibility,
        hometown_visibility = excluded.hometown_visibility,
        relationship_status = excluded.relationship_status,
        relationship_partner = excluded.relationship_partner,
        relationship_visibility = excluded.relationship_visibility,
        family_members = excluded.family_members,
        family_visibility = excluded.family_visibility,
        gender_visibility = excluded.gender_visibility,
        languages = excluded.languages,
        languages_visibility = excluded.languages_visibility,
        hobbies = excluded.hobbies,
        hobbies_visibility = excluded.hobbies_visibility,
        interests_music = excluded.interests_music,
        interests_tv = excluded.interests_tv,
        interests_movies = excluded.interests_movies,
        interests_games = excluded.interests_games,
        interests_sports = excluded.interests_sports,
        places_lived = excluded.places_lived,
        contact_email = excluded.contact_email,
        contact_email_visibility = excluded.contact_email_visibility,
        phone_visibility = excluded.phone_visibility,
        promo_offer_title = excluded.promo_offer_title,
        promo_offer_url = excluded.promo_offer_url,
        social_handles_visibility = excluded.social_handles_visibility,
        updated_at = excluded.updated_at
    returning * into v_row;

    return to_jsonb(v_row);
end;
$function$;

revoke all on function public.nexo_profile_upsert_about_details(jsonb) from public, anon;
grant execute on function public.nexo_profile_upsert_about_details(jsonb) to authenticated;

-- =========================================================
-- 3. Post comments parity: downvotes + rich sheet metadata
-- =========================================================
create table if not exists public.post_comment_downvotes (
    comment_id uuid not null references public.post_comments(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);

alter table public.post_comment_downvotes enable row level security;
revoke all on table public.post_comment_downvotes from public, anon, authenticated;

create or replace function public.nexo_posts_toggle_comment_downvote(
    p_comment_id uuid
)
returns table (
    comment_id uuid,
    viewer_downvoted boolean
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_post_id uuid;
    v_exists boolean := false;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext('downvote:' || p_comment_id::text),
        pg_catalog.hashtext(v_user_id::text)
    );

    select c.post_id
      into v_post_id
      from public.post_comments c
     where c.id = p_comment_id
       and c.status = 'active'
       and (
           c.parent_comment_id is null
           or exists (
               select 1 from public.post_comments parent
               where parent.id = c.parent_comment_id and parent.status = 'active'
           )
       )
     for share of c;

    if v_post_id is null or not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Comment unavailable' using errcode = '42501';
    end if;

    select exists (
        select 1 from public.post_comment_downvotes d
        where d.comment_id = p_comment_id and d.user_id = v_user_id
    ) into v_exists;

    if v_exists then
        delete from public.post_comment_downvotes
         where comment_id = p_comment_id and user_id = v_user_id;
        return query select p_comment_id, false;
    else
        insert into public.post_comment_downvotes (comment_id, user_id)
        values (p_comment_id, v_user_id);
        return query select p_comment_id, true;
    end if;
end;
$function$;

revoke all on function public.nexo_posts_toggle_comment_downvote(uuid) from public, anon;
grant execute on function public.nexo_posts_toggle_comment_downvote(uuid) to authenticated;

create or replace function public.nexo_posts_get_comment_sheet_meta(
    p_post_id uuid,
    p_comment_ids uuid[] default '{}'
)
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_viewer_id uuid := auth.uid();
    v_share_count bigint := 0;
    v_post_top_reactions jsonb := '[]'::jsonb;
    v_comment_extras jsonb := '[]'::jsonb;
begin
    if v_viewer_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.nexo_posts_can_view_post(p_post_id) then
        raise exception 'Post unavailable' using errcode = '42501';
    end if;

    select pg_catalog.count(*)
      into v_share_count
      from public.posts sp
     where sp.shared_post_id = p_post_id
       and sp.status = 'active'
       and sp.deleted_at is null
       and not exists (
           select 1 from public.user_blocks b
           where (b.blocker_id = v_viewer_id and b.blocked_id = sp.author_id)
              or (b.blocker_id = sp.author_id and b.blocked_id = v_viewer_id)
       );

    select coalesce(jsonb_agg(t.reaction order by t.cnt desc, t.reaction asc), '[]'::jsonb)
      into v_post_top_reactions
      from (
          select r.reaction, pg_catalog.count(*) as cnt
            from public.post_reactions r
            join public.profiles rp on rp.id = r.user_id
           where r.post_id = p_post_id
             and rp.account_status = 'active'
             and not exists (
                 select 1 from public.user_blocks b
                 where (b.blocker_id = v_viewer_id and b.blocked_id = r.user_id)
                    or (b.blocker_id = r.user_id and b.blocked_id = v_viewer_id)
             )
           group by r.reaction
           order by cnt desc, r.reaction asc
           limit 3
      ) t;

    if coalesce(array_length(p_comment_ids, 1), 0) > 0 then
        select coalesce(jsonb_agg(
            jsonb_build_object(
                'comment_id', c.id,
                'author_verified', (coalesce(pref.verified_badge_visible, true) and (pr.email_verified or pr.phone_verified)),
                'viewer_following_author', (
                    c.author_id = v_viewer_id
                    or exists (
                        select 1 from public.user_follows uf
                        where uf.follower_id = v_viewer_id and uf.following_id = c.author_id
                    )
                ),
                'viewer_downvoted', exists (
                    select 1 from public.post_comment_downvotes dv
                    where dv.comment_id = c.id and dv.user_id = v_viewer_id
                ),
                'top_reactions', coalesce((
                    select jsonb_agg(tr.reaction order by tr.cnt desc, tr.reaction asc)
                    from (
                        select cr.reaction, pg_catalog.count(*) as cnt
                        from public.post_comment_reactions cr
                        where cr.comment_id = c.id
                        group by cr.reaction
                        order by cnt desc, cr.reaction asc
                        limit 2
                    ) tr
                ), '[]'::jsonb)
            )
        ), '[]'::jsonb)
        into v_comment_extras
        from public.post_comments c
        join public.profiles pr on pr.id = c.author_id
        left join public.profile_preferences pref on pref.user_id = c.author_id
        where c.post_id = p_post_id
          and c.id = any(p_comment_ids)
          and c.status = 'active';
    end if;

    return jsonb_build_object(
        'post_share_count', v_share_count,
        'post_top_reactions', v_post_top_reactions,
        'comment_extras', v_comment_extras
    );
end;
$function$;

revoke all on function public.nexo_posts_get_comment_sheet_meta(uuid, uuid[]) from public, anon;
grant execute on function public.nexo_posts_get_comment_sheet_meta(uuid, uuid[]) to authenticated;

-- =========================================================
-- 4. Community group comments parity: replies, reactions, downvotes
-- =========================================================
alter table public.community_group_post_comments
    add column if not exists parent_comment_id uuid references public.community_group_post_comments(id) on delete cascade;

create index if not exists idx_community_group_post_comments_parent
    on public.community_group_post_comments(parent_comment_id)
    where deleted_at is null;

create table if not exists public.community_group_post_comment_reactions (
    comment_id uuid not null references public.community_group_post_comments(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    reaction text not null check (reaction in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry')),
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);

alter table public.community_group_post_comment_reactions enable row level security;
revoke all on table public.community_group_post_comment_reactions from public, anon, authenticated;

create table if not exists public.community_group_post_comment_downvotes (
    comment_id uuid not null references public.community_group_post_comments(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);

alter table public.community_group_post_comment_downvotes enable row level security;
revoke all on table public.community_group_post_comment_downvotes from public, anon, authenticated;

create or replace function public.nexo_group_feed_list_comments_v2(
    p_post_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    comment_id uuid,
    post_id uuid,
    parent_comment_id uuid,
    author_id uuid,
    author_name text,
    body text,
    created_at timestamptz,
    is_own_comment boolean,
    reaction_count bigint,
    viewer_reaction text,
    viewer_downvoted boolean
)
language plpgsql
stable
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_conv_id uuid;
    v_author_id uuid;
    v_limit integer := greatest(1, least(coalesce(p_limit, 50), 100));
    v_offset integer := greatest(0, coalesce(p_offset, 0));
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
      join public.profiles post_author on post_author.id = gp.author_id
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved'
       and post_author.account_status = 'active';

    if v_conv_id is null then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'group'
    ) or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
           or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Group membership required' using errcode = '42501';
    end if;

    return query
    select
        c.id as comment_id,
        c.post_id,
        c.parent_comment_id,
        c.author_id,
        case
            when c.author_id = v_user_id or coalesce(ap.allow_name_discovery, false) then
                coalesce(
                    nullif(pg_catalog.btrim(coalesce(a.first_name, '') || ' ' || coalesce(a.last_name, '')), ''),
                    'NEXO member'
                )
            else 'NEXO member'
        end as author_name,
        c.body,
        c.created_at,
        (c.author_id = v_user_id) as is_own_comment,
        (
            select pg_catalog.count(*)
            from public.community_group_post_comment_reactions cr
            join public.profiles cp on cp.id = cr.user_id
            where cr.comment_id = c.id
              and cp.account_status = 'active'
              and not exists (
                  select 1 from public.user_blocks ub
                  where (ub.blocker_id = v_user_id and ub.blocked_id = cr.user_id)
                     or (ub.blocker_id = cr.user_id and ub.blocked_id = v_user_id)
              )
        ) as reaction_count,
        (
            select cr.reaction
            from public.community_group_post_comment_reactions cr
            where cr.comment_id = c.id and cr.user_id = v_user_id
            limit 1
        ) as viewer_reaction,
        exists (
            select 1
            from public.community_group_post_comment_downvotes dv
            where dv.comment_id = c.id and dv.user_id = v_user_id
        ) as viewer_downvoted
    from public.community_group_post_comments c
    join public.profiles a on a.id = c.author_id
    left join public.profile_privacy ap on ap.user_id = c.author_id
    where c.post_id = p_post_id
      and c.deleted_at is null
      and a.account_status = 'active'
      and not exists (
          select 1 from public.user_blocks b
          where (b.blocker_id = v_user_id and b.blocked_id = c.author_id)
             or (b.blocker_id = c.author_id and b.blocked_id = v_user_id)
      )
    order by c.created_at asc, c.id asc
    limit v_limit offset v_offset;
end;
$function$;

revoke all on function public.nexo_group_feed_list_comments_v2(uuid, integer, integer) from public, anon;
grant execute on function public.nexo_group_feed_list_comments_v2(uuid, integer, integer) to authenticated;

create or replace function public.nexo_group_feed_add_comment_reply(
    p_post_id uuid,
    p_parent_comment_id uuid,
    p_body text
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_clean text := pg_catalog.btrim(coalesce(p_body, ''));
    v_conv_id uuid;
    v_author_id uuid;
    v_comment_id uuid;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not exists (
        select 1 from public.profiles p where p.id = v_user_id and p.account_status = 'active'
    ) then
        raise exception 'Active profile required' using errcode = '42501';
    end if;
    if pg_catalog.char_length(v_clean) < 1 or pg_catalog.char_length(v_clean) > 2000 then
        raise exception 'Comment must be between 1 and 2,000 characters' using errcode = '22023';
    end if;

    select gp.conversation_id, gp.author_id
      into v_conv_id, v_author_id
      from public.community_group_posts gp
     where gp.id = p_post_id
       and gp.deleted_at is null
       and gp.approval_status = 'approved';

    if v_conv_id is null then
        raise exception 'Group post unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations c on c.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and c.conversation_type = 'group'
    ) or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
           or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Cannot reply on this group post' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.community_group_post_comments parent
        where parent.id = p_parent_comment_id
          and parent.post_id = p_post_id
          and parent.deleted_at is null
          and parent.parent_comment_id is null
    ) then
        raise exception 'Parent comment unavailable' using errcode = '22023';
    end if;

    insert into public.community_group_post_comments (post_id, parent_comment_id, author_id, body)
    values (p_post_id, p_parent_comment_id, v_user_id, v_clean)
    returning id into v_comment_id;

    return v_comment_id;
end;
$function$;

revoke all on function public.nexo_group_feed_add_comment_reply(uuid, uuid, text) from public, anon;
grant execute on function public.nexo_group_feed_add_comment_reply(uuid, uuid, text) to authenticated;

create or replace function public.nexo_group_feed_toggle_comment_reaction(
    p_comment_id uuid,
    p_reaction text default 'like'
)
returns table (
    comment_id uuid,
    reaction_count bigint,
    viewer_reaction text
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_reaction text := lower(pg_catalog.btrim(coalesce(p_reaction, 'like')));
    v_conv_id uuid;
    v_author_id uuid;
    v_existing text;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if v_reaction not in ('like', 'love', 'care', 'haha', 'wow', 'sad', 'angry') then
        raise exception 'Invalid reaction' using errcode = '22023';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext('grp_cmt_react:' || p_comment_id::text),
        pg_catalog.hashtext(v_user_id::text)
    );

    select gp.conversation_id, c.author_id
      into v_conv_id, v_author_id
      from public.community_group_post_comments c
      join public.community_group_posts gp on gp.id = c.post_id
     where c.id = p_comment_id
       and c.deleted_at is null
       and gp.deleted_at is null
       and gp.approval_status = 'approved';

    if v_conv_id is null then
        raise exception 'Comment unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations conv on conv.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and conv.conversation_type = 'group'
    ) or exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = v_user_id and b.blocked_id = v_author_id)
           or (b.blocker_id = v_author_id and b.blocked_id = v_user_id)
    ) then
        raise exception 'Cannot react to this comment' using errcode = '42501';
    end if;

    select r.reaction into v_existing
      from public.community_group_post_comment_reactions r
     where r.comment_id = p_comment_id and r.user_id = v_user_id;

    if v_existing is null then
        insert into public.community_group_post_comment_reactions (comment_id, user_id, reaction)
        values (p_comment_id, v_user_id, v_reaction);
    elsif v_existing = v_reaction then
        delete from public.community_group_post_comment_reactions
         where comment_id = p_comment_id and user_id = v_user_id;
    else
        update public.community_group_post_comment_reactions
           set reaction = v_reaction, created_at = pg_catalog.now()
         where comment_id = p_comment_id and user_id = v_user_id;
    end if;

    return query
    select
        p_comment_id,
        pg_catalog.count(r.user_id),
        pg_catalog.max(r.reaction) filter (where r.user_id = v_user_id)
      from public.community_group_post_comment_reactions r
     where r.comment_id = p_comment_id;
end;
$function$;

revoke all on function public.nexo_group_feed_toggle_comment_reaction(uuid, text) from public, anon;
grant execute on function public.nexo_group_feed_toggle_comment_reaction(uuid, text) to authenticated;

create or replace function public.nexo_group_feed_toggle_comment_downvote(
    p_comment_id uuid
)
returns table (
    comment_id uuid,
    viewer_downvoted boolean
)
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user_id uuid := auth.uid();
    v_conv_id uuid;
    v_exists boolean := false;
begin
    if v_user_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;

    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtext('grp_cmt_dv:' || p_comment_id::text),
        pg_catalog.hashtext(v_user_id::text)
    );

    select gp.conversation_id
      into v_conv_id
      from public.community_group_post_comments c
      join public.community_group_posts gp on gp.id = c.post_id
     where c.id = p_comment_id
       and c.deleted_at is null
       and gp.deleted_at is null
       and gp.approval_status = 'approved';

    if v_conv_id is null then
        raise exception 'Comment unavailable' using errcode = '42501';
    end if;

    if not exists (
        select 1
        from public.conversation_members cm
        join public.conversations conv on conv.id = cm.conversation_id
        where cm.conversation_id = v_conv_id
          and cm.user_id = v_user_id
          and cm.left_at is null
          and conv.conversation_type = 'group'
    ) then
        raise exception 'Group membership required' using errcode = '42501';
    end if;

    select exists (
        select 1 from public.community_group_post_comment_downvotes dv
        where dv.comment_id = p_comment_id and dv.user_id = v_user_id
    ) into v_exists;

    if v_exists then
        delete from public.community_group_post_comment_downvotes
         where comment_id = p_comment_id and user_id = v_user_id;
        return query select p_comment_id, false;
    else
        insert into public.community_group_post_comment_downvotes (comment_id, user_id)
        values (p_comment_id, v_user_id);
        return query select p_comment_id, true;
    end if;
end;
$function$;

revoke all on function public.nexo_group_feed_toggle_comment_downvote(uuid) from public, anon;
grant execute on function public.nexo_group_feed_toggle_comment_downvote(uuid) to authenticated;

commit;
