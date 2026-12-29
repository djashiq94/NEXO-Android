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
    v_denied boolean := false;
begin
    select id into v_owner from public.profiles where account_status='active' order by id limit 1;
    select id into v_friend from public.profiles where account_status='active' and id<>v_owner order by id limit 1;
    select id into v_stranger from public.profiles where account_status='active' and id not in (v_owner,v_friend) order by id limit 1;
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
    if not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Post owner cannot view own custom post';
    end if;

    v_story_id := public.nexo_stories_create_post_share_custom(v_post_id,'Audience test story',array[v_friend]);
    if not public.nexo_stories_can_view(v_story_id,v_owner) then
        raise exception 'Story owner cannot view own custom story';
    end if;

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_friend::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_friend::text,true);
    if not public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Included friend cannot view custom post';
    end if;
    if not public.nexo_stories_can_view(v_story_id,v_friend) then
        raise exception 'Included friend cannot view custom story';
    end if;
    if not exists(select 1 from public.nexo_posts_get_feed(50,0) f where f.post_id=v_post_id) then
        raise exception 'Included friend cannot retrieve custom post through legacy feed';
    end if;
    if not exists(select 1 from public.nexo_stories_feed(100,0) s where s.story_id=v_story_id) then
        raise exception 'Included friend cannot retrieve custom story through story feed';
    end if;

    perform pg_catalog.set_config('request.jwt.claims',jsonb_build_object('sub',v_stranger::text,'role','authenticated')::text,true);
    perform pg_catalog.set_config('request.jwt.claim.sub',v_stranger::text,true);
    if public.nexo_posts_can_view_post(v_post_id) then
        raise exception 'Excluded member can view custom post';
    end if;
    if public.nexo_stories_can_view(v_story_id,v_stranger) then
        raise exception 'Excluded member can view custom story';
    end if;
    if exists(select 1 from public.nexo_posts_get_feed(50,0) f where f.post_id=v_post_id) then
        raise exception 'Excluded member can retrieve custom post through legacy feed';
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
