-- Verify the internal arbitrary-viewer Post evaluator does not call the public
-- profile-lock helper, which is intentionally bound to auth.uid(). The base
-- profile/tag migration performs equivalent owner/viewer lock, friendship and
-- reciprocal-block checks inline using its trusted p_viewer_id parameter.

begin;

do $assert$
declare
    v_definition text;
begin
    select pg_get_functiondef(
        'private.nexo_posts_can_view_post_for_viewer(uuid,uuid)'::regprocedure
    ) into v_definition;

    if position('public.nexo_profile_lock_blocks_view(' in lower(v_definition)) > 0
       or position('auth.uid()' in lower(v_definition)) > 0 then
        raise exception 'Internal arbitrary-viewer Post evaluator must not depend on the auth.uid()-bound public profile-lock helper';
    end if;

    if position('author_privacy.profile_locked' in lower(v_definition)) = 0
       or position('target_privacy.profile_locked' in lower(v_definition)) = 0
       or position('public.user_blocks' in lower(v_definition)) = 0
       or position('public.friendships' in lower(v_definition)) = 0 then
        raise exception 'Internal arbitrary-viewer Post evaluator is missing profile-lock, friendship, or reciprocal-block enforcement';
    end if;
end;
$assert$;

commit;
