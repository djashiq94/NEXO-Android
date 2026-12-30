-- Run only in a disposable database or inside a transaction that is rolled back.
-- Exercises actual Post/Story RPCs as owner, included friend and excluded member.
begin;
do $test$
declare
    v_owner uuid;
    v_friend uuid;
    v_stranger uuid;
    v_post_id uuid;
    v_story_id uuid;
    v_media_story_id uuid;
    v_only_me_post_id uuid;
    v_only_me_story_id uuid;
    v_denied boolean := false;
begin
    select p.id into v_owner
    from public.profiles p
    where p.account_status='active'
      and exists (
          select 1 from public.friendships f
          where f.user_one_id=p.id or f.user_two_id=p.id
      )
    order by p.id limit 1;
    select case when f.user_one_id=v_owner then f.user_two_id else f.user_one_id end
    into v_friend
    from public.friendships f
    join public.profiles fp on fp.id = case when f.user_one_id=v_owner then f.user_two_id else f.user_one_id end
    where (f.user_one_id=v_owner or f.user_two_id=v_owner)
      and fp.account_status='active'
    order by f.id limit 1;
    select p.id into v_stranger
    from public.profiles p
    where p.account_status='active'
      and p.id not in (v_owner,v_friend)
      and not exists (
          select 1 from public.friendships f
          where (f.user_one_id=v_owner and f.user_two_id=p.id)
             or (f.user_two_id=v_owner and f.user_one_id=p.id)
      )
    order by p.id limit 1;
    if v_owner is null or v_friend is null or v_stranger is null then
        raise exception 'Audience security test requires three active profiles';
    end if;

    insert into public.profile_privacy(user_id,profile_visibility,profile_locked)
    values(v_owner,'public',false)
    on conflict(user_id) do update set profile_locked=false;

    if not exists(select 1 from public.friendships f where
       (f.user_one_id=v_owner and f.user_two_id=v_friend) or
       (f.user_one_id=v_friend and f.user_two_id=v_owner)) then
        insert into public.friendships(user_one_id,user_two_id) values(v_owner,v_friend);
    end if;

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_owner::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_owner::text,true);
    v_post_id := public.nexo_posts_create_custom('Audience test post',array[v_friend]);
    insert into public.post_attachments(
        post_id,author_id,media_type,mime_type,storage_bucket,storage_path,
        file_name,file_size_bytes,sort_order
    ) values (
        v_post_id,v_owner,'video','video/mp4','nexo-post-media',
        v_owner::text || '/' || v_post_id::text || '/audience-test.mp4',
        'audience-test.mp4',12,0
    );
    if not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Post owner cannot view own custom post';
    end if;
    if not exists (
        select 1 from public.nexo_posts_get_custom_audience(v_post_id) a
        where a.viewer_user_id = v_friend
    ) then
        raise exception 'Post owner cannot retrieve the existing custom audience for editing';
    end if;

    v_story_id := public.nexo_stories_create_post_share_custom(v_post_id,'Audience test story',array[v_friend]);
    if not public.nexo_stories_can_view(v_story_id,v_owner) then
        raise exception 'Story owner cannot view own custom story';
    end if;

    insert into public.stories(user_id,story_type,caption,media_path,mime_type,visibility,expires_at)
    values(v_owner,'image','Audience test media',v_owner::text || '/audience-test.jpg','image/jpeg','custom',pg_catalog.now()+interval '1 hour')
    returning id into v_media_story_id;
    insert into public.story_custom_audience(story_id,owner_user_id,viewer_user_id)
    values(v_media_story_id,v_owner,v_friend);

    v_only_me_post_id := public.nexo_posts_create('Only me test post','only_me');
    v_only_me_story_id := public.nexo_stories_create('text','Only me test story','only_me',null,null);

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_friend::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_friend::text,true);
    if not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Included friend cannot view custom post';
    end if;
    if not public.nexo_stories_can_view(v_story_id,v_friend) then
        raise exception 'Included friend cannot view custom story';
    end if;
    if not public.nexo_stories_can_view_storage_path(v_owner::text || '/audience-test.jpg') then
        raise exception 'Included friend cannot retrieve custom Story media';
    end if;
    if public.nexo_posts_can_view_post(v_only_me_post_id) then
        raise exception 'Friend can view an Only me Post';
    end if;
    if public.nexo_stories_can_view(v_only_me_story_id,v_friend) then
        raise exception 'Friend can view an Only me Story';
    end if;
    if not exists(select 1 from public.nexo_posts_get_feed(50,0) f where f.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom post through legacy feed';
    end if;
    if not exists(select 1 from public.nexo_posts_get_feed_cursor('latest',50,null,null,null,null,null,null) f where f.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom post through cursor feed';
    end if;
    if not exists(select 1 from public.nexo_posts_get_member_profile(v_owner,50,0) p where p.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom post through profile timeline';
    end if;
    if not exists(select 1 from public.nexo_posts_get_member_reels(v_owner,30,0) r where r.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom video through profile Reels';
    end if;
    if not exists(select 1 from public.nexo_posts_get_video_feed_scoped(30,0,'all') v where v.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom video through video feed';
    end if;
    if not exists(select 1 from public.nexo_stories_feed(100,0) s where s.story_id=v_story_id) then
        raise exception 'Included friend cannot retrieve custom story through story feed';
    end if;

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_stranger::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_stranger::text,true);
    if public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Excluded member can view custom post';
    end if;
    v_denied := false;
    begin
        perform public.nexo_posts_get_custom_audience(v_post_id);
    exception when insufficient_privilege then
        v_denied := true;
    end;
    if not v_denied then raise exception 'Non-owner can inspect private custom audience membership'; end if;
    if public.nexo_stories_can_view(v_story_id,v_stranger) then
        raise exception 'Excluded member can view custom story';
    end if;
    if public.nexo_stories_can_view_storage_path(v_owner::text || '/audience-test.jpg') then
        raise exception 'Excluded member can retrieve custom Story media through Storage authorization';
    end if;
    if public.nexo_posts_can_view_post(v_only_me_post_id) then
        raise exception 'Excluded member can view an Only me Post';
    end if;
    if public.nexo_stories_can_view(v_only_me_story_id,v_stranger) then
        raise exception 'Excluded member can view an Only me Story';
    end if;
    if has_table_privilege('authenticated','public.post_custom_audience','SELECT')
       or has_table_privilege('authenticated','public.story_custom_audience','SELECT') then
        raise exception 'Authenticated user can directly select private audience membership rows';
    end if;
    if exists(select 1 from public.nexo_posts_get_feed(50,0) f where f.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom post through legacy feed';
    end if;
    if exists(select 1 from public.nexo_posts_get_feed_cursor('latest',50,null,null,null,null,null,null) f where f.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom post through cursor feed';
    end if;
    if exists(select 1 from public.nexo_posts_get_member_profile(v_owner,50,0) p where p.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom post through profile timeline';
    end if;
    if exists(select 1 from public.nexo_posts_get_member_reels(v_owner,30,0) r where r.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom video through profile Reels';
    end if;
    if exists(select 1 from public.nexo_posts_get_video_feed_scoped(30,0,'all') v where v.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom video through video feed';
    end if;
    if exists(select 1 from public.nexo_posts_get_by_id(v_post_id) p) then
        raise exception 'Excluded member can retrieve custom post by ID';
    end if;
    if exists(select 1 from public.nexo_stories_feed(100,0) s where s.story_id=v_story_id) then
        raise exception 'Excluded member can retrieve custom story through feed';
    end if;
    begin
        perform public.nexo_posts_add_comment(v_post_id,'unauthorized comment');
    exception when insufficient_privilege then
        v_denied := true;
    end;
    if not v_denied then raise exception 'Excluded member could comment on custom post'; end if;
    v_denied := false;
    begin
        perform public.nexo_posts_toggle_reaction(v_post_id,'like');
    exception when insufficient_privilege then
        v_denied := true;
    end;
    if not v_denied then raise exception 'Excluded member could react to custom post'; end if;

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_owner::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_owner::text,true);
    v_denied := false;
    begin
        perform public.nexo_posts_set_custom_audience(v_post_id,array[v_stranger]);
    exception when invalid_parameter_value then
        v_denied := true;
    end;
    if not v_denied then raise exception 'Owner could add a non-friend to a custom Post audience'; end if;

    insert into public.user_blocks(blocker_id,blocked_id) values(v_friend,v_owner)
    on conflict do nothing;
    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_friend::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_friend::text,true);
    if public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Reciprocal block did not revoke custom post access';
    end if;
    if public.nexo_stories_can_view(v_story_id,v_friend) then
        raise exception 'Reciprocal block did not revoke custom story access';
    end if;
end;
$test$;
rollback;
