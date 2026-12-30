begin;

do $$
declare
    v_owner uuid;
    v_author uuid;
    v_stranger uuid;
    v_wall_post uuid;
    v_rejected_post uuid;
    v_tag_post uuid;
    v_custom_post uuid;
    v_tag_id uuid;
    v_custom_tag_id uuid;
begin
    select f.user_one_id, f.user_two_id
      into v_owner, v_author
      from public.friendships f
      join public.profiles p1 on p1.id = f.user_one_id and p1.account_status = 'active'
      join public.profiles p2 on p2.id = f.user_two_id and p2.account_status = 'active'
     where not exists (
        select 1 from public.user_blocks b
        where (b.blocker_id = f.user_one_id and b.blocked_id = f.user_two_id)
           or (b.blocker_id = f.user_two_id and b.blocked_id = f.user_one_id)
     )
     limit 1;
    if v_owner is null or v_author is null then
        raise exception 'An active, unblocked friendship is required for profile review tests';
    end if;

    select p.id into v_stranger
      from public.profiles p
     where p.account_status = 'active'
       and p.id not in (v_owner, v_author)
       and not exists (
           select 1 from public.friendships f
           where (f.user_one_id = v_owner and f.user_two_id = p.id)
              or (f.user_two_id = v_owner and f.user_one_id = p.id)
              or (f.user_one_id = v_author and f.user_two_id = p.id)
              or (f.user_two_id = v_author and f.user_one_id = p.id)
       )
       and not exists (
           select 1 from public.user_blocks b
           where (b.blocker_id = v_owner and b.blocked_id = p.id)
              or (b.blocker_id = p.id and b.blocked_id = v_owner)
              or (b.blocker_id = v_author and b.blocked_id = p.id)
              or (b.blocker_id = p.id and b.blocked_id = v_author)
       )
     limit 1;
    if v_stranger is null then
        raise exception 'An active non-friend member is required for profile review tests';
    end if;

    update public.profile_privacy
       set profile_visibility = 'public',
           profile_locked = false,
           who_can_post_on_profile = 'everyone',
           review_profile_posts_before_appearing = true,
           who_can_tag_me = 'friends',
           review_tags_before_appearing = true
     where user_id = v_owner;
    update public.profile_privacy
       set profile_visibility = 'public',
           profile_locked = false,
           who_can_post_on_profile = 'everyone',
           review_profile_posts_before_appearing = true
     where user_id = v_author;

    perform set_config('request.jwt.claim.sub', v_author::text, true);
    v_wall_post := public.nexo_posts_create_on_profile(v_owner, 'Pending profile wall post');
    if not exists (
        select 1 from public.posts p
        where p.id = v_wall_post
          and p.profile_target_user_id = v_owner
          and p.profile_review_status = 'pending'
    ) then
        raise exception 'Profile wall post did not enter pending review';
    end if;
    if not public.nexo_profile_can_post_on_profile(v_owner) then
        raise exception 'Allowed author cannot post on a profile configured for everyone';
    end if;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if not public.nexo_profile_can_post_on_profile(v_owner) then
        raise exception 'Everyone profile-post permission did not allow a non-friend';
    end if;
    insert into public.user_blocks(blocker_id, blocked_id) values (v_owner, v_author);
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    if public.nexo_profile_can_post_on_profile(v_owner) then
        raise exception 'Reciprocal block did not deny profile posting';
    end if;
    delete from public.user_blocks where blocker_id = v_owner and blocked_id = v_author;
    if not public.nexo_posts_can_view_post(v_wall_post) then
        raise exception 'Profile wall-post author cannot view their pending post';
    end if;

    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not public.nexo_posts_can_view_post(v_wall_post) then
        raise exception 'Profile owner cannot view a pending wall post';
    end if;
    if not exists (
        select 1 from public.nexo_posts_get_profile_post_reviews(30,0) r
        where r.post_id = v_wall_post
    ) then
        raise exception 'Profile owner cannot retrieve pending profile-post review';
    end if;

    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if public.nexo_posts_can_view_post(v_wall_post) then
        raise exception 'Non-owner can retrieve an unreviewed profile wall post';
    end if;
    if exists (
        select 1 from public.nexo_posts_get_member_profile(v_owner,50,0) p
        where p.post_id = v_wall_post
    ) then
        raise exception 'Unreviewed profile wall post leaked through profile timeline';
    end if;
    if public.nexo_posts_review_profile_post(v_wall_post,'approve') then
        raise exception 'Non-owner can approve another member profile post';
    end if;

    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not public.nexo_posts_review_profile_post(v_wall_post,'approve') then
        raise exception 'Profile owner could not approve a pending profile post';
    end if;

    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if not public.nexo_posts_can_view_post(v_wall_post) then
        raise exception 'Approved public profile wall post is not visible to an authorized public viewer';
    end if;
    if not exists (
        select 1 from public.nexo_posts_get_member_profile(v_owner,50,0) p
        where p.post_id = v_wall_post
    ) then
        raise exception 'Approved profile wall post is missing from the profile timeline';
    end if;

    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    v_rejected_post := public.nexo_posts_create_on_profile(v_author, 'Rejected profile wall post');
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    if not public.nexo_posts_review_profile_post(v_rejected_post,'reject') then
        raise exception 'Profile owner could not reject a pending profile post';
    end if;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if public.nexo_posts_can_view_post(v_rejected_post) then
        raise exception 'Rejected profile wall post is visible to a non-owner';
    end if;

    update public.profile_privacy
       set who_can_post_on_profile = 'friends'
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    if not public.nexo_profile_can_post_on_profile(v_owner) then
        raise exception 'Friend cannot post when profile permission is friends';
    end if;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if public.nexo_profile_can_post_on_profile(v_owner) then
        raise exception 'Non-friend can post when profile permission is friends';
    end if;

    update public.profile_privacy
       set review_profile_posts_before_appearing = false
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    v_wall_post := public.nexo_posts_create_on_profile(v_owner, 'Approved without profile review');
    if not exists (
        select 1 from public.posts p
        where p.id = v_wall_post and p.profile_review_status = 'approved'
    ) then
        raise exception 'Disabled profile-post review did not publish an allowed wall post immediately';
    end if;
    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not public.nexo_posts_can_view_post(v_wall_post) then
        raise exception 'Profile owner cannot view a wall post published without review';
    end if;
    update public.profile_privacy
       set review_profile_posts_before_appearing = true
     where user_id = v_owner;

    update public.profile_privacy
       set who_can_post_on_profile = 'nobody'
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    begin
        perform public.nexo_posts_create_on_profile(v_owner, 'Denied profile wall post');
        raise exception 'Profile post creation ignored the nobody setting';
    exception when insufficient_privilege then
        null;
    end;

    update public.profile_privacy
       set who_can_tag_me = 'friends',
           review_tags_before_appearing = true
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    v_tag_post := public.nexo_posts_create('Tag review test post','public');
    v_tag_id := public.nexo_posts_tag_member(v_tag_post,v_owner);

    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not exists (
        select 1 from public.nexo_posts_get_my_pending_tags(30,0) t
        where t.tag_id = v_tag_id and t.post_id = v_tag_post
    ) then
        raise exception 'Tagged member cannot retrieve a pending tag review';
    end if;
    if not public.nexo_posts_review_tag(v_tag_id,'approve') then
        raise exception 'Tagged member could not approve their tag';
    end if;
    if not exists (
        select 1 from public.nexo_posts_get_approved_tags(v_tag_post) t
        where t.tagged_user_id = v_owner
    ) then
        raise exception 'Approved tag is not returned to viewers of the post';
    end if;
    if not public.nexo_posts_remove_my_tag(v_tag_id) then
        raise exception 'Tagged member could not remove their approved tag';
    end if;
    if exists (
        select 1 from public.nexo_posts_get_approved_tags(v_tag_post) t
        where t.tagged_user_id = v_owner
    ) then
        raise exception 'Removed tag is still visible';
    end if;

    update public.profile_privacy
       set who_can_tag_me = 'nobody'
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    v_tag_post := public.nexo_posts_create('Tag permission test post','public');
    begin
        perform public.nexo_posts_tag_member(v_tag_post,v_owner);
        raise exception 'Tag creation ignored the nobody setting';
    exception when insufficient_privilege then
        null;
    end;

    update public.profile_privacy
       set who_can_tag_me = 'friends'
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    v_tag_post := public.nexo_posts_create('Non-friend tag test post','public');
    begin
        perform public.nexo_posts_tag_member(v_tag_post,v_owner);
        raise exception 'Non-friend tagged a member whose tag permission is friends';
    exception when insufficient_privilege then
        null;
    end;

    update public.profile_privacy
       set who_can_tag_me = 'everyone',
           review_tags_before_appearing = true
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    v_tag_post := public.nexo_posts_create('Everyone tag permission test','public');
    v_tag_id := public.nexo_posts_tag_member(v_tag_post,v_owner);
    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not exists (
        select 1 from public.nexo_posts_get_my_pending_tags(30,0) t
        where t.tag_id = v_tag_id
    ) then
        raise exception 'Everyone tag permission did not allow a non-friend tag request';
    end if;
    if not public.nexo_posts_review_tag(v_tag_id,'approve') then
        raise exception 'Tagged member could not approve an Everyone-permitted tag';
    end if;
    if not public.nexo_posts_remove_my_tag(v_tag_id) then
        raise exception 'Tagged member could not remove an Everyone-permitted tag';
    end if;

    update public.profile_privacy
       set who_can_tag_me = 'everyone',
           review_tags_before_appearing = false
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    v_tag_post := public.nexo_posts_create('Tag without review test','public');
    v_tag_id := public.nexo_posts_tag_member(v_tag_post,v_owner);
    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if exists (
        select 1 from public.nexo_posts_get_my_pending_tags(30,0) t
        where t.tag_id = v_tag_id
    ) then
        raise exception 'Disabled tag review left an approved tag pending';
    end if;
    if not exists (
        select 1 from public.nexo_posts_get_approved_tags(v_tag_post) t
        where t.tagged_user_id = v_owner
    ) then
        raise exception 'Disabled tag review did not publish an allowed tag immediately';
    end if;
    if not public.nexo_posts_remove_my_tag(v_tag_id) then
        raise exception 'Tagged member could not remove a tag published without review';
    end if;

    update public.profile_privacy
       set who_can_tag_me = 'friends',
           review_tags_before_appearing = true
     where user_id = v_owner;
    perform set_config('request.jwt.claim.sub', v_author::text, true);
    v_custom_post := public.nexo_posts_create_custom('Custom audience tag boundary',array[v_owner]);
    v_custom_tag_id := public.nexo_posts_tag_member(v_custom_post,v_owner);
    perform set_config('request.jwt.claim.sub', v_owner::text, true);
    if not public.nexo_posts_review_tag(v_custom_tag_id,'approve') then
        raise exception 'Custom-audience tag could not be approved by tagged member';
    end if;
    perform set_config('request.jwt.claim.sub', v_stranger::text, true);
    if public.nexo_posts_can_view_post(v_custom_post) then
        raise exception 'Approved tag granted access to an excluded custom-audience viewer';
    end if;
    if exists (
        select 1 from public.nexo_posts_get_approved_tags(v_custom_post) t
        where t.tagged_user_id = v_owner
    ) then
        raise exception 'Excluded viewer can retrieve approved tags for a restricted post';
    end if;

    if not (select relrowsecurity from pg_class where oid='public.post_tags'::regclass) then
        raise exception 'Post tags table must have RLS enabled';
    end if;
    if has_table_privilege('authenticated','public.post_tags','SELECT')
       or has_table_privilege('authenticated','public.post_tags','INSERT')
       or has_table_privilege('authenticated','public.post_tags','UPDATE') then
        raise exception 'Client roles have direct post_tags table access';
    end if;
    if has_function_privilege('anon','public.nexo_posts_tag_member(uuid,uuid)','EXECUTE')
       or has_function_privilege('anon','public.nexo_posts_review_tag(uuid,text)','EXECUTE')
       or not has_function_privilege('authenticated','public.nexo_posts_tag_member(uuid,uuid)','EXECUTE')
       or not has_function_privilege('authenticated','public.nexo_posts_review_tag(uuid,text)','EXECUTE') then
        raise exception 'Post tag RPC execute ACL is incorrect';
    end if;
end;
$$;

rollback;
