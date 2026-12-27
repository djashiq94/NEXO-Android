-- NEXO SECURITY DEFINER client-surface reduction for trigger/worker-only routines.
-- Forward-only migration. Existing applied migrations are immutable.
-- These routines have no Android client caller and are invoked by database triggers,
-- scheduled/worker paths, or server-side push processing. Remove direct Data API
-- execution from authenticated/anon while retaining owner/service execution.

begin;

do $do$
declare
  v_signature text;
  v_signatures constant text[] := array[
    'public.nexo_cleanup_custom_friend_list_audience_on_unfriend()',
    'public.nexo_create_message_privacy_settings_for_verified_user()',
    'public.nexo_groups_broadcast_invitation_event()',
    'public.nexo_groups_can_receive_invitation_broadcast(uuid)',
    'public.nexo_guard_pending_message_request()',
    'public.nexo_handle_verified_user()',
    'public.nexo_notifications_on_follow()',
    'public.nexo_notifications_on_mention()',
    'public.nexo_notifications_on_message()',
    'public.nexo_notifications_on_missed_call()',
    'public.nexo_notifications_on_post_comment()',
    'public.nexo_notifications_on_post_reaction()',
    'public.nexo_notifications_on_story_view()',
    'public.nexo_posts_cleanup_comment_reactions_after_comment_status()',
    'public.nexo_posts_cleanup_comment_reactions_after_post_visibility()',
    'public.nexo_posts_enqueue_comment_media_cleanup()',
    'public.nexo_posts_enqueue_post_comment_media_cleanup()',
    'public.nexo_store_registration_metadata()',
    'public.nexo_comments_get_orphan_media_paths(timestamptz,integer)',
    'public.nexo_notifications_daily_birthdays()',
    'public.nexo_notifications_can_publish_system()',
    'public.nexo_push_claim_batch(integer)',
    'public.nexo_push_defer(uuid,timestamptz,text)',
    'public.nexo_push_enqueue_to_active_devices(uuid,text,text,text,jsonb)',
    'public.nexo_push_mark_delivered(uuid)',
    'public.nexo_push_mark_failed(uuid,text)',
    'public.nexo_push_recover_stale_jobs(integer)'
  ];
begin
  foreach v_signature in array v_signatures loop
    if to_regprocedure(v_signature) is not null then
      execute format('revoke execute on function %s from public, anon, authenticated', v_signature);
      execute format('grant execute on function %s to postgres, service_role', v_signature);
    end if;
  end loop;
end;
$do$;

commit;
