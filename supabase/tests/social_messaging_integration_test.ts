import { createClient, type SupabaseClient } from "jsr:@supabase/supabase-js@2";
import { isSafeNexoIntegrationTestTarget } from "./_shared/integration_test_safety.ts";

function assert(condition: unknown, message: string): asserts condition {
  if (!condition) throw new Error(message);
}

type TestClient = SupabaseClient<any, "public", any, any, any>;
type TestAccount = { client: TestClient; userId: string };

type RelationshipStatus = {
  is_friend: boolean;
  is_following: boolean;
  is_followed_by: boolean;
  outgoing_request_pending: boolean;
  incoming_request_pending: boolean;
};

type RelationshipAction = {
  success: boolean;
  status: string;
  request_id?: string | null;
};

async function rpc<T>(
  client: TestClient,
  name: string,
  params: Record<string, unknown> = {},
): Promise<T> {
  const { data, error } = await client.rpc(name, params);
  if (error) throw new Error("RPC " + name + " failed: " + error.message);
  return data as T;
}

async function safeRpc(
  client: TestClient,
  name: string,
  params: Record<string, unknown> = {},
): Promise<void> {
  try {
    await client.rpc(name, params);
  } catch {
    // Cleanup is best-effort so it does not hide the original test failure.
  }
}

async function signIn(email: string, password: string, label: string): Promise<TestAccount> {
  const client = createClient(supabaseUrl!, publishableKey!, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data, error } = await client.auth.signInWithPassword({ email, password });
  assert(!error && data.user && data.session, label + " test-account sign-in failed.");
  return { client, userId: data.user.id };
}

async function cancelOutgoingRequest(client: TestClient, recipientId: string): Promise<void> {
  try {
    const requests = await rpc<Array<{ request_id: string }>>(
      client,
      "nexo_get_outgoing_friend_request",
      { p_receiver_id: recipientId },
    );
    for (const request of requests ?? []) {
      await safeRpc(client, "nexo_cancel_friend_request", {
        p_request_id: request.request_id,
      });
    }
  } catch {
    // The pair may have no pending request or the account may lack that relationship.
  }
}

async function resetPair(a: TestAccount, b: TestAccount): Promise<void> {
  await safeRpc(a.client, "nexo_unblock_user", { p_blocked_user_id: b.userId });
  await safeRpc(b.client, "nexo_unblock_user", { p_blocked_user_id: a.userId });
  await safeRpc(a.client, "nexo_unrestrict_user", { p_restricted_user_id: b.userId });
  await safeRpc(b.client, "nexo_unrestrict_user", { p_restricted_user_id: a.userId });
  await safeRpc(a.client, "nexo_unfriend_user", { p_other_user_id: b.userId });
  await safeRpc(b.client, "nexo_unfriend_user", { p_other_user_id: a.userId });
  await safeRpc(a.client, "nexo_unfollow_user", { p_following_id: b.userId });
  await safeRpc(b.client, "nexo_unfollow_user", { p_following_id: a.userId });
  await cancelOutgoingRequest(a.client, b.userId);
  await cancelOutgoingRequest(b.client, a.userId);
}

type NotificationFeedTestRow = {
  notification_id: string;
  notification_type: string;
  actor_id: string | null;
  target_type: string | null;
  target_id: string | null;
  last_event_at: string;
};

async function readSocialNotifications(
  client: TestClient,
): Promise<NotificationFeedTestRow[]> {
  return await rpc<NotificationFeedTestRow[]>(
    client,
    "nexo_notifications_get_feed",
    { p_limit: 100, p_offset: 0, p_category: "social" },
  );
}

async function readMessage(
  client: TestClient,
  messageId: string,
): Promise<Record<string, unknown>> {
  const { data, error } = await client
    .from("messages")
    .select("id,body,reply_to_message_id,edited_at,deleted_at,expires_at")
    .eq("id", messageId)
    .maybeSingle();
  assert(!error, "Could not read a test message through the participant account.");
  assert(data, "Expected participant-visible message was not returned.");
  return data as Record<string, unknown>;
}

// This suite resets relationships, privacy settings, posts and messages
// between its two test accounts. It must only run against a dedicated,
// explicitly approved non-production Supabase project.
const supabaseUrl = Deno.env.get("NEXO_SOCIAL_TEST_SUPABASE_URL");
const publishableKey = Deno.env.get("NEXO_SOCIAL_TEST_PUBLISHABLE_KEY");
const accountAEmail = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_A_EMAIL");
const accountAPassword = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_A_PASSWORD");
const accountBEmail = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_B_EMAIL");
const accountBPassword = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_B_PASSWORD");
const expectedAccountAUserId = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_A_USER_ID");
const expectedAccountBUserId = Deno.env.get("NEXO_SOCIAL_TEST_ACCOUNT_B_USER_ID");
const safeTarget = isSafeNexoIntegrationTestTarget({
  url: supabaseUrl,
  projectRef: Deno.env.get("NEXO_TEST_SUPABASE_PROJECT_REF"),
  allowMutations: Deno.env.get("NEXO_TEST_ALLOW_MUTATIONS"),
});
const enabled = Boolean(
  supabaseUrl && publishableKey && accountAEmail && accountAPassword &&
    accountBEmail && accountBPassword && expectedAccountAUserId &&
    expectedAccountBUserId && safeTarget,
);
if (
  (supabaseUrl || publishableKey || accountAEmail || accountAPassword ||
    accountBEmail || accountBPassword) && !enabled
) {
  console.warn(
    "Live social/messaging integration test ignored: configure two dedicated non-production accounts, the matching project ref and NEXO_TEST_ALLOW_MUTATIONS=true.",
  );
}

Deno.test({
  name: "live two-account friend, notification, follow, direct-message and privacy integration",
  ignore: !enabled,
  fn: async () => {
    let accountA: TestAccount | null = null;
    let accountB: TestAccount | null = null;
    let conversationId: string | null = null;
    let profilePrivacySnapshot: {
      profile_visibility: string;
      profile_locked: boolean;
      workplace_visibility: string | null;
      education_visibility: string | null;
    } | null = null;
    let privateInfoSnapshot: { workplace: string | null; education: string | null } | null = null;
    let pinnedPostSnapshot: string | null = null;
    let pinnedPostSnapshotCaptured = false;
    const ownedMessages: Array<{ client: TestClient; id: string }> = [];
    const ownedNotifications: Array<{ client: TestClient; id: string }> = [];
    const ownedPosts: Array<{ client: TestClient; id: string }> = [];
    const ownedStories: Array<{ client: TestClient; id: string }> = [];
    const ownedCommentMedia: Array<{ client: TestClient; path: string }> = [];
    const ownedCommentReports: Array<{ client: TestClient; id: string }> = [];
    const runTag = "nexo-social-" + crypto.randomUUID();

    try {
      const a = await signIn(accountAEmail!, accountAPassword!, "Account A");
      accountA = a;
      const b = await signIn(accountBEmail!, accountBPassword!, "Account B");
      accountB = b;

      assert(
        a.userId === expectedAccountAUserId && b.userId === expectedAccountBUserId,
        "Social integration credentials did not match the explicitly allowed test-account IDs.",
      );
      assert(a.userId !== b.userId, "The two integration-test credentials must belong to different users.");
      await resetPair(a, b);

      // Profile-lock acceptance: a public profile and public post must remain
      // hidden from a non-friend when the owner enables profile lock.
      const privacyBefore = await a.client
        .from("profile_privacy")
        .select("profile_visibility,profile_locked,workplace_visibility,education_visibility")
        .eq("user_id", a.userId)
        .single();
      assert(
        !privacyBefore.error && privacyBefore.data,
        "Could not snapshot Account A's profile privacy before the profile-lock test.",
      );
      profilePrivacySnapshot = {
        profile_visibility: privacyBefore.data.profile_visibility,
        profile_locked: privacyBefore.data.profile_locked,
        workplace_visibility: privacyBefore.data.workplace_visibility,
        education_visibility: privacyBefore.data.education_visibility,
      };

      const privateInfoBefore = await a.client
        .from("member_private")
        .select("workplace,education")
        .eq("user_id", a.userId)
        .single();
      assert(
        !privateInfoBefore.error && privateInfoBefore.data,
        "Could not snapshot Account A's private work and education details.",
      );
      privateInfoSnapshot = {
        workplace: privateInfoBefore.data.workplace,
        education: privateInfoBefore.data.education,
      };

      const lockEnabled = await a.client
        .from("profile_privacy")
        .update({
          profile_visibility: "public",
          profile_locked: true,
          workplace_visibility: "friends",
          education_visibility: "only_me",
        })
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!lockEnabled.error && lockEnabled.data, "Could not enable profile lock on the dedicated test account.");

      const privateInfoUpdated = await a.client
        .from("member_private")
        .update({
          workplace: runTag + " Workplace",
          education: runTag + " Education",
        })
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!privateInfoUpdated.error && privateInfoUpdated.data, "Could not set private work and education test values.");

      const publicProfilePreview = await rpc<Array<{
        can_view_profile_details: boolean;
        can_view_friend_list: boolean;
        date_of_birth: string | null;
        workplace: string | null;
        education: string | null;
      }>>(
        a.client,
        "nexo_get_my_profile_preview_v2",
        { p_viewer_user_id: null },
      );
      assert(
        publicProfilePreview.length === 1 &&
          publicProfilePreview[0].can_view_profile_details === false &&
          publicProfilePreview[0].can_view_friend_list === false &&
          publicProfilePreview[0].date_of_birth === null &&
          publicProfilePreview[0].workplace === null &&
          publicProfilePreview[0].education === null,
        "The owner preview did not apply profile-lock restrictions to the public audience.",
      );
      const nonFriendPreview = await a.client.rpc("nexo_get_my_profile_preview_v2", {
        p_viewer_user_id: b.userId,
      });
      assert(
        Boolean(nonFriendPreview.error),
        "The owner preview accepted a selected viewer who is not an active friend.",
      );

      const profileLockPostId = await rpc<string>(
        a.client,
        "nexo_posts_create",
        {
          p_content: runTag + " temporary profile-lock regression post",
          p_visibility: "public",
        },
      );
      ownedPosts.push({ client: a.client, id: profileLockPostId });

      const pinnedBefore = await rpc<Array<{ pinned_post_id: string }>>(
        a.client,
        "nexo_profile_pinned_post_get",
        { p_member_user_id: a.userId },
      );
      pinnedPostSnapshot = pinnedBefore[0]?.pinned_post_id ?? null;
      pinnedPostSnapshotCaptured = true;
      const pinned = await rpc<boolean>(
        a.client,
        "nexo_profile_pin_post",
        { p_post_id: profileLockPostId },
      );
      assert(pinned, "The dedicated profile owner could not pin the test post.");

      const ownerPinned = await rpc<Array<{ pinned_post_id: string }>>(
        a.client,
        "nexo_profile_pinned_post_get",
        { p_member_user_id: a.userId },
      );
      assert(
        ownerPinned.some((row) => row.pinned_post_id === profileLockPostId),
        "The profile owner could not read their own pinned post.",
      );
      const nonFriendPinned = await rpc<Array<{ pinned_post_id: string }>>(
        b.client,
        "nexo_profile_pinned_post_get",
        { p_member_user_id: a.userId },
      );
      assert(
        !nonFriendPinned.some((row) => row.pinned_post_id === profileLockPostId),
        "A non-friend could read the pinned post from a locked profile.",
      );

      const lockedMemberProfile = await rpc<Array<{
        can_view_profile_details: boolean;
        can_view_friend_list: boolean;
        date_of_birth: string | null;
        workplace: string | null;
        education: string | null;
        friends_count: number | null;
        followers_count: number | null;
        following_count: number | null;
      }>>(
        b.client,
        "nexo_get_member_profile_v2",
        { p_member_user_id: a.userId },
      );
      assert(
        lockedMemberProfile.length === 1 &&
          lockedMemberProfile[0].can_view_profile_details === false &&
          lockedMemberProfile[0].can_view_friend_list === false &&
          lockedMemberProfile[0].date_of_birth === null &&
          lockedMemberProfile[0].workplace === null &&
          lockedMemberProfile[0].education === null &&
          lockedMemberProfile[0].friends_count === null &&
          lockedMemberProfile[0].followers_count === null &&
          lockedMemberProfile[0].following_count === null,
        "The non-friend received profile, DOB or relationship-list details while the profile was locked.",
      );

      const ownerTimeline = await rpc<Array<{ post_id: string }>>(
        a.client,
        "nexo_posts_get_member_profile",
        { p_member_user_id: a.userId, p_limit: 20, p_offset: 0 },
      );
      assert(
        ownerTimeline.some((post) => post.post_id === profileLockPostId),
        "The profile owner could not read their own timeline while profile lock was enabled.",
      );

      const lockedTimeline = await rpc<Array<{ post_id: string }>>(
        b.client,
        "nexo_posts_get_member_profile",
        { p_member_user_id: a.userId, p_limit: 20, p_offset: 0 },
      );
      assert(
        !lockedTimeline.some((post) => post.post_id === profileLockPostId),
        "A non-friend could read a public profile timeline post while profile lock was enabled.",
      );

      // The deprecated offset feed RPC is still granted to authenticated
      // users. It must not bypass the shared block/profile-lock visibility
      // contract, even though the current Home UI uses the cursor RPC.
      const lockedLegacyFeed = await b.client.rpc("nexo_posts_get_feed", {
        p_limit: 50,
        p_offset: 0,
      });
      assert(
        Boolean(lockedLegacyFeed.error) ||
          !((lockedLegacyFeed.data as Array<{ post_id: string }> | null) ?? [])
            .some((post) => post.post_id === profileLockPostId),
        "The legacy offset feed RPC exposed a public post from a profile-locked member.",
      );

      const lockedCommentAttempt = await b.client.rpc("nexo_posts_add_comment", {
        p_post_id: profileLockPostId,
        p_body: runTag + " locked profile comment must be denied",
      });
      assert(
        Boolean(lockedCommentAttempt.error),
        "A non-friend could comment on a public post from a profile-locked member.",
      );
      const lockedReactionAttempt = await b.client.rpc("nexo_posts_toggle_reaction", {
        p_post_id: profileLockPostId,
        p_reaction: "like",
      });
      assert(
        Boolean(lockedReactionAttempt.error),
        "A non-friend could react to a public post from a profile-locked member.",
      );

      if (pinnedPostSnapshot) {
        await rpc(a.client, "nexo_profile_pin_post", { p_post_id: pinnedPostSnapshot });
      } else {
        await rpc(a.client, "nexo_profile_unpin_post");
      }
      pinnedPostSnapshotCaptured = false;

      await rpc(a.client, "nexo_posts_delete", { p_post_id: profileLockPostId });
      ownedPosts.pop();

      const restoredPrivacy = await a.client
        .from("profile_privacy")
        .update(profilePrivacySnapshot!)
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!restoredPrivacy.error && restoredPrivacy.data, "Could not restore Account A's original profile privacy.");
      profilePrivacySnapshot = null;

      // A block must override public profile visibility even when profile lock is off.
      const privacyBeforeBlock = await a.client
        .from("profile_privacy")
        .select("profile_visibility,profile_locked,workplace_visibility,education_visibility")
        .eq("user_id", a.userId)
        .single();
      assert(!privacyBeforeBlock.error && privacyBeforeBlock.data, "Could not snapshot profile privacy before block acceptance.");
      profilePrivacySnapshot = {
        profile_visibility: privacyBeforeBlock.data.profile_visibility,
        profile_locked: privacyBeforeBlock.data.profile_locked,
        workplace_visibility: privacyBeforeBlock.data.workplace_visibility,
        education_visibility: privacyBeforeBlock.data.education_visibility,
      };
      const publicUnlocked = await a.client
        .from("profile_privacy")
        .update({ profile_visibility: "public", profile_locked: false })
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!publicUnlocked.error && publicUnlocked.data, "Could not prepare the public profile for block acceptance.");

      const blockedProfilePostId = await rpc<string>(
        a.client,
        "nexo_posts_create_with_background",
        {
          p_content: runTag + " temporary blocked-profile background post",
          p_visibility: "public",
          p_background_style: "ocean",
        },
      );
      ownedPosts.push({ client: a.client, id: blockedProfilePostId });

      const ownerBackgroundStyles = await rpc<Array<{ post_id: string; background_style: string }>>(
        a.client,
        "nexo_posts_get_background_styles",
        { p_post_ids: [blockedProfilePostId] },
      );
      assert(
        ownerBackgroundStyles.some((row) => row.post_id === blockedProfilePostId && row.background_style === "ocean"),
        "The owner could not retrieve their text-post background metadata.",
      );
      const publicViewerBackgroundStyles = await rpc<Array<{ post_id: string; background_style: string }>>(
        b.client,
        "nexo_posts_get_background_styles",
        { p_post_ids: [blockedProfilePostId] },
      );
      assert(
        publicViewerBackgroundStyles.some((row) => row.post_id === blockedProfilePostId && row.background_style === "ocean"),
        "A viewer allowed to read the public post could not retrieve its background metadata.",
      );

      await rpc(a.client, "nexo_block_user", { p_blocked_user_id: b.userId });

      const blockedFriendPreview = await a.client.rpc("nexo_get_my_profile_preview_v2", {
        p_viewer_user_id: b.userId,
      });
      assert(
        Boolean(blockedFriendPreview.error),
        "The owner preview accepted a selected friend after a reciprocal block.",
      );

      const blockedMemberProfile = await rpc<Array<{
        can_view_profile_details: boolean;
        can_view_friend_list: boolean;
        workplace: string | null;
        education: string | null;
        friends_count: number | null;
        followers_count: number | null;
        following_count: number | null;
      }>>(
        b.client,
        "nexo_get_member_profile_v2",
        { p_member_user_id: a.userId },
      );
      assert(
        blockedMemberProfile.length === 1 &&
          blockedMemberProfile[0].can_view_profile_details === false &&
          blockedMemberProfile[0].can_view_friend_list === false &&
          blockedMemberProfile[0].workplace === null &&
          blockedMemberProfile[0].education === null &&
          blockedMemberProfile[0].friends_count === null &&
          blockedMemberProfile[0].followers_count === null &&
          blockedMemberProfile[0].following_count === null,
        "A blocked account unexpectedly received profile details or relationship-list counts.",
      );
      const blockedTimeline = await rpc<Array<{ post_id: string }>>(
        b.client,
        "nexo_posts_get_member_profile",
        { p_member_user_id: a.userId, p_limit: 20, p_offset: 0 },
      );
      assert(
        !blockedTimeline.some((post) => post.post_id === blockedProfilePostId),
        "A blocked account could read a public profile timeline post.",
      );

      const blockedLegacyFeed = await b.client.rpc("nexo_posts_get_feed", {
        p_limit: 50,
        p_offset: 0,
      });
      assert(
        Boolean(blockedLegacyFeed.error) ||
          !((blockedLegacyFeed.data as Array<{ post_id: string }> | null) ?? [])
            .some((post) => post.post_id === blockedProfilePostId),
        "The legacy offset feed RPC exposed a public post after the author blocked the viewer.",
      );

      const blockedCommentAttempt = await b.client.rpc("nexo_posts_add_comment", {
        p_post_id: blockedProfilePostId,
        p_body: runTag + " blocked post comment must be denied",
      });
      assert(
        Boolean(blockedCommentAttempt.error),
        "A blocked account could comment on the author's public post.",
      );
      const blockedReactionAttempt = await b.client.rpc("nexo_posts_toggle_reaction", {
        p_post_id: blockedProfilePostId,
        p_reaction: "love",
      });
      assert(
        Boolean(blockedReactionAttempt.error),
        "A blocked account could react to the author's public post.",
      );
      const blockedBackgroundStyles = await rpc<Array<{ post_id: string; background_style: string }>>(
        b.client,
        "nexo_posts_get_background_styles",
        { p_post_ids: [blockedProfilePostId] },
      );
      assert(
        !blockedBackgroundStyles.some((row) => row.post_id === blockedProfilePostId),
        "A blocked account could retrieve background metadata for a public post.",
      );

      await rpc(a.client, "nexo_unblock_user", { p_blocked_user_id: b.userId });
      await rpc(a.client, "nexo_posts_delete", { p_post_id: blockedProfilePostId });
      ownedPosts.pop();
      const restoredAfterBlock = await a.client
        .from("profile_privacy")
        .update(profilePrivacySnapshot!)
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!restoredAfterBlock.error && restoredAfterBlock.data, "Could not restore profile privacy after block acceptance.");
      profilePrivacySnapshot = null;

      const bNotificationsBeforeRequest = await readSocialNotifications(b.client);
      const bNotificationIdsBeforeRequest = new Set(
        bNotificationsBeforeRequest.map((row) => row.notification_id),
      );

      const sentRequest = await rpc<RelationshipAction>(
        a.client,
        "nexo_send_friend_request",
        { p_receiver_id: b.userId },
      );
      assert(sentRequest?.success === true, "Account A could not send a friend request to Account B.");

      const outgoing = await rpc<Array<{ request_id: string }>>(
        a.client,
        "nexo_get_outgoing_friend_request",
        { p_receiver_id: b.userId },
      );
      const requestId = sentRequest.request_id ?? outgoing?.[0]?.request_id;
      assert(typeof requestId === "string" && requestId.length > 0, "The outgoing friend-request ID was not returned.");

      const pendingRequestNotification = (await readSocialNotifications(b.client)).find(
        (row) =>
          !bNotificationIdsBeforeRequest.has(row.notification_id) &&
          row.notification_type === "friend_request" &&
          row.actor_id === a.userId &&
          row.target_type === "profile" &&
          row.target_id === a.userId,
      );
      assert(
        pendingRequestNotification,
        "Account B did not receive the friend-request inbox notification with Account A's profile target.",
      );
      ownedNotifications.push({
        client: b.client,
        id: pendingRequestNotification.notification_id,
      });

      const aNotificationsBeforeAcceptance = await readSocialNotifications(a.client);
      const aNotificationIdsBeforeAcceptance = new Set(
        aNotificationsBeforeAcceptance.map((row) => row.notification_id),
      );

      const accepted = await rpc<RelationshipAction>(
        b.client,
        "nexo_respond_friend_request",
        { p_request_id: requestId, p_decision: "accepted" },
      );
      assert(accepted?.success === true, "Account B could not accept Account A's friend request.");

      const acceptedRequestNotification = (await readSocialNotifications(a.client)).find(
        (row) =>
          !aNotificationIdsBeforeAcceptance.has(row.notification_id) &&
          row.notification_type === "friend_request_accepted" &&
          row.actor_id === b.userId &&
          row.target_type === "profile" &&
          row.target_id === b.userId,
      );
      assert(
        acceptedRequestNotification,
        "Account A did not receive the accepted-friend inbox notification with Account B's profile target.",
      );
      ownedNotifications.push({
        client: a.client,
        id: acceptedRequestNotification.notification_id,
      });

      const aFriendState = await rpc<RelationshipStatus>(
        a.client,
        "nexo_get_relationship_status",
        { p_other_user_id: b.userId },
      );
      const bFriendState = await rpc<RelationshipStatus>(
        b.client,
        "nexo_get_relationship_status",
        { p_other_user_id: a.userId },
      );
      assert(aFriendState.is_friend && bFriendState.is_friend, "The accepted friendship did not appear for both accounts.");

      const friendProfilePreview = await rpc<Array<{
        is_friend: boolean;
        can_view_profile_details: boolean;
        workplace: string | null;
        education: string | null;
      }>>(
        a.client,
        "nexo_get_my_profile_preview_v2",
        { p_viewer_user_id: b.userId },
      );
      assert(
        friendProfilePreview.length === 1 &&
          friendProfilePreview[0].is_friend &&
          friendProfilePreview[0].can_view_profile_details &&
          friendProfilePreview[0].workplace === runTag + " Workplace" &&
          friendProfilePreview[0].education === null,
        "The owner preview did not apply friend access to the locked profile.",
      );
      const friendMemberProfileV2 = await rpc<Array<{
        workplace: string | null;
        education: string | null;
      }>>(
        b.client,
        "nexo_get_member_profile_v2",
        { p_member_user_id: a.userId },
      );
      assert(
        friendMemberProfileV2.length === 1 &&
          friendMemberProfileV2[0].workplace === runTag + " Workplace" &&
          friendMemberProfileV2[0].education === null,
        "The other-member profile RPC did not enforce field-level workplace and education audiences.",
      );

      // Follow state is directional and independent from friendship.
      await rpc(a.client, "nexo_follow_user", { p_following_id: b.userId });
      await rpc(b.client, "nexo_follow_user", { p_following_id: a.userId });
      const mutualFollowProfile = await rpc<Array<{
        is_friend: boolean;
        is_following: boolean;
        is_followed_by: boolean;
        can_view_friend_list: boolean;
        friends_count: number | null;
        followers_count: number | null;
        following_count: number | null;
      }>>(
        b.client,
        "nexo_get_member_profile",
        { p_member_user_id: a.userId },
      );
      assert(
        mutualFollowProfile.length === 1 &&
          mutualFollowProfile[0].is_friend &&
          mutualFollowProfile[0].is_following &&
          mutualFollowProfile[0].is_followed_by &&
          mutualFollowProfile[0].can_view_friend_list &&
          mutualFollowProfile[0].friends_count !== null &&
          mutualFollowProfile[0].followers_count !== null &&
          mutualFollowProfile[0].following_count !== null,
        "The profile RPC did not preserve directional follow state and friend-visible relationship counts.",
      );

      // Friends retain access to a locked profile, its timeline and pinned post.
      const privacyBeforeFriendLock = await a.client
        .from("profile_privacy")
        .select("profile_visibility,profile_locked,workplace_visibility,education_visibility")
        .eq("user_id", a.userId)
        .single();
      assert(!privacyBeforeFriendLock.error && privacyBeforeFriendLock.data, "Could not snapshot profile privacy before friend acceptance.");
      profilePrivacySnapshot = {
        profile_visibility: privacyBeforeFriendLock.data.profile_visibility,
        profile_locked: privacyBeforeFriendLock.data.profile_locked,
        workplace_visibility: privacyBeforeFriendLock.data.workplace_visibility,
        education_visibility: privacyBeforeFriendLock.data.education_visibility,
      };
      const friendLockEnabled = await a.client
        .from("profile_privacy")
        .update({ profile_visibility: "public", profile_locked: true })
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!friendLockEnabled.error && friendLockEnabled.data, "Could not enable profile lock for friend acceptance.");

      const friendProfilePostId = await rpc<string>(
        a.client,
        "nexo_posts_create",
        {
          p_content: runTag + " temporary friend profile-lock post",
          p_visibility: "public",
        },
      );
      ownedPosts.push({ client: a.client, id: friendProfilePostId });

      const secondFeedPostId = await rpc<string>(
        a.client,
        "nexo_posts_create",
        {
          p_content: runTag + " second feed cursor post",
          p_visibility: "public",
        },
      );
      ownedPosts.push({ client: a.client, id: secondFeedPostId });

      type FeedCursorTestRow = {
        post_id: string;
        page_has_more: boolean;
        next_cursor_score: number | null;
        next_cursor_favorite_priority: number | null;
        next_cursor_feedback_priority: number | null;
        next_cursor_ranked_at: string | null;
        next_cursor_created_at: string | null;
        next_cursor_post_id: string | null;
      };
      const firstFriendsFeedPage = await rpc<FeedCursorTestRow[]>(
        b.client,
        "nexo_posts_get_feed_cursor",
        { p_scope: "friends", p_limit: 1 },
      );
      assert(
        firstFriendsFeedPage.length === 1 &&
          firstFriendsFeedPage[0].page_has_more &&
          firstFriendsFeedPage[0].next_cursor_created_at !== null &&
          firstFriendsFeedPage[0].next_cursor_post_id !== null,
        "The Friends feed did not return a timestamp/ID-only continuation cursor.",
      );
      const nextFriendsFeedPage = await rpc<FeedCursorTestRow[]>(
        b.client,
        "nexo_posts_get_feed_cursor",
        {
          p_scope: "friends",
          p_limit: 1,
          p_after_created_at: firstFriendsFeedPage[0].next_cursor_created_at,
          p_after_post_id: firstFriendsFeedPage[0].next_cursor_post_id,
        },
      );
      assert(
        nextFriendsFeedPage.length === 1 &&
          nextFriendsFeedPage[0].post_id !== firstFriendsFeedPage[0].post_id,
        "The Friends feed cursor repeated the previous post or skipped its next page.",
      );

      const firstRecommendedFeedPage = await rpc<FeedCursorTestRow[]>(
        b.client,
        "nexo_posts_get_feed_cursor",
        { p_scope: "all", p_limit: 1 },
      );
      assert(
        firstRecommendedFeedPage.length === 1 &&
          firstRecommendedFeedPage[0].page_has_more &&
          firstRecommendedFeedPage[0].next_cursor_score !== null &&
          firstRecommendedFeedPage[0].next_cursor_favorite_priority !== null &&
          firstRecommendedFeedPage[0].next_cursor_feedback_priority !== null &&
          firstRecommendedFeedPage[0].next_cursor_ranked_at !== null &&
          firstRecommendedFeedPage[0].next_cursor_created_at !== null &&
          firstRecommendedFeedPage[0].next_cursor_post_id !== null,
        "The Recommended feed did not return its complete ranking cursor tuple.",
      );
      const nextRecommendedFeedPage = await rpc<FeedCursorTestRow[]>(
        b.client,
        "nexo_posts_get_feed_cursor",
        {
          p_scope: "all",
          p_limit: 1,
          p_after_score: firstRecommendedFeedPage[0].next_cursor_score,
          p_after_favorite_priority: firstRecommendedFeedPage[0].next_cursor_favorite_priority,
          p_after_feedback_priority: firstRecommendedFeedPage[0].next_cursor_feedback_priority,
          p_ranking_as_of: firstRecommendedFeedPage[0].next_cursor_ranked_at,
          p_after_created_at: firstRecommendedFeedPage[0].next_cursor_created_at,
          p_after_post_id: firstRecommendedFeedPage[0].next_cursor_post_id,
        },
      );
      assert(
        nextRecommendedFeedPage.length === 1 &&
          nextRecommendedFeedPage[0].post_id !== firstRecommendedFeedPage[0].post_id,
        "The Recommended feed cursor repeated the first post or failed to advance.",
      );

      const invalidRecommendedFeedCursor = await b.client.rpc(
        "nexo_posts_get_feed_cursor",
        {
          p_scope: "all",
          p_limit: 1,
          p_after_created_at: firstRecommendedFeedPage[0].next_cursor_created_at,
          p_after_post_id: firstRecommendedFeedPage[0].next_cursor_post_id,
          p_after_score: firstRecommendedFeedPage[0].next_cursor_score,
          p_after_favorite_priority: firstRecommendedFeedPage[0].next_cursor_favorite_priority,
          p_after_feedback_priority: firstRecommendedFeedPage[0].next_cursor_feedback_priority,
        },
      );
      assert(
        Boolean(invalidRecommendedFeedCursor.error),
        "The Recommended feed accepted a partially supplied ranking cursor.",
      );

      const sharedStoryId = await rpc<string>(
        b.client,
        "nexo_stories_create_post_share",
        {
          p_post_id: friendProfilePostId,
          p_caption: runTag + " shared story",
          p_visibility: "public",
        },
      );
      ownedStories.push({ client: b.client, id: sharedStoryId });
      const sharerStoryFeed = await rpc<Array<{
        story_id: string;
        story_type: string;
        shared_post_id: string | null;
        shared_post_author_name: string | null;
        shared_post_content: string | null;
      }>>(
        b.client,
        "nexo_stories_feed",
        { p_limit: 50, p_offset: 0 },
      );
      const ownSharedStory = sharerStoryFeed.find((story) => story.story_id === sharedStoryId);
      assert(
        ownSharedStory?.story_type === "post_share" &&
          ownSharedStory.shared_post_id === friendProfilePostId &&
          ownSharedStory.shared_post_content?.includes("temporary friend profile-lock post"),
        "The story feed did not expose the original post reference to its authorized sharer.",
      );
      const sourceAuthorStoryFeed = await rpc<Array<{ story_id: string; shared_post_id: string | null }>>(
        a.client,
        "nexo_stories_feed",
        { p_limit: 50, p_offset: 0 },
      );
      assert(
        sourceAuthorStoryFeed.some((story) => story.story_id === sharedStoryId && story.shared_post_id === friendProfilePostId),
        "The original post owner could not see the authorized public share story.",
      );

      const initialStoryReactions = await rpc<Array<{
        reaction: string | null;
        reaction_count: number;
        viewer_reaction: string | null;
      }>>(a.client, "nexo_stories_get_reactions", { p_story_id: sharedStoryId });
      assert(
        initialStoryReactions.length === 1 &&
          initialStoryReactions[0].reaction_count === 0 &&
          initialStoryReactions[0].viewer_reaction === null,
        "A new story did not return an empty reaction summary.",
      );
      const reactedStory = await rpc<Array<{
        reaction: string | null;
        reaction_count: number;
        viewer_reaction: string | null;
      }>>(a.client, "nexo_stories_set_reaction", {
        p_story_id: sharedStoryId,
        p_reaction: "love",
      });
      assert(
        reactedStory.some((item) =>
          item.reaction === "love" &&
          item.reaction_count === 1 &&
          item.viewer_reaction === "love"
        ),
        "The story owner/friend reaction summary did not include the sender's reaction.",
      );
      const ownerReactionView = await rpc<Array<{
        reaction: string | null;
        reaction_count: number;
        viewer_reaction: string | null;
      }>>(b.client, "nexo_stories_get_reactions", { p_story_id: sharedStoryId });
      assert(
        ownerReactionView.some((item) =>
          item.reaction === "love" &&
          item.reaction_count === 1 &&
          item.viewer_reaction === null
        ),
        "The story owner could not see the aggregate reaction without impersonating the reactor.",
      );

      const storyReplyId = await rpc<string>(a.client, "nexo_stories_reply", {
        p_story_id: sharedStoryId,
        p_body: runTag + " private story reply",
      });
      const senderReplies = await rpc<Array<{ reply_id: string; body: string; sender_id: string }>>(
        a.client,
        "nexo_stories_get_replies",
        { p_story_id: sharedStoryId },
      );
      const ownerReplies = await rpc<Array<{ reply_id: string; body: string; sender_id: string }>>(
        b.client,
        "nexo_stories_get_replies",
        { p_story_id: sharedStoryId },
      );
      assert(
        senderReplies.some((reply) => reply.reply_id === storyReplyId && reply.sender_id === a.userId) &&
          ownerReplies.some((reply) => reply.reply_id === storyReplyId && reply.sender_id === a.userId),
        "A story reply was not readable to both the sender and story owner.",
      );

      await rpc(a.client, "nexo_stories_mark_viewed", { p_story_id: sharedStoryId });
      const ownerStoryViewers = await rpc<Array<{ viewer_id: string; viewer_name: string }>>(
        b.client,
        "nexo_stories_get_viewers",
        { p_story_id: sharedStoryId, p_limit: 30, p_offset: 0 },
      );
      assert(
        ownerStoryViewers.some((viewer) => viewer.viewer_id === a.userId),
        "The story owner could not see an authorized viewer identity.",
      );
      const firstOwnerViewerPage = await rpc<Array<{ viewer_id: string }>>(
        b.client,
        "nexo_stories_get_viewers",
        { p_story_id: sharedStoryId, p_limit: 1, p_offset: 0 },
      );
      const secondOwnerViewerPage = await rpc<Array<{ viewer_id: string }>>(
        b.client,
        "nexo_stories_get_viewers",
        { p_story_id: sharedStoryId, p_limit: 1, p_offset: 1 },
      );
      assert(
        firstOwnerViewerPage.length === 1 &&
          firstOwnerViewerPage[0].viewer_id === a.userId &&
          secondOwnerViewerPage.length === 0,
        "The owner-only Story viewer-list RPC did not honor its page limit and offset.",
      );
      const nonOwnerViewerList = await a.client.rpc("nexo_stories_get_viewers", {
        p_story_id: sharedStoryId,
        p_limit: 30,
        p_offset: 0,
      });
      assert(
        Boolean(nonOwnerViewerList.error),
        "A story viewer could read the owner's viewer-identity list.",
      );

      const pinnedBeforeFriend = await rpc<Array<{ pinned_post_id: string }>>(
        a.client,
        "nexo_profile_pinned_post_get",
        { p_member_user_id: a.userId },
      );
      pinnedPostSnapshot = pinnedBeforeFriend[0]?.pinned_post_id ?? null;
      pinnedPostSnapshotCaptured = true;
      await rpc(a.client, "nexo_profile_pin_post", { p_post_id: friendProfilePostId });

      const friendMemberProfile = await rpc<Array<{ can_view_profile_details: boolean }>>(
        b.client,
        "nexo_get_member_profile",
        { p_member_user_id: a.userId },
      );
      assert(
        friendMemberProfile.length === 1 && friendMemberProfile[0].can_view_profile_details === true,
        "An accepted friend could not view a locked profile.",
      );
      const friendTimeline = await rpc<Array<{ post_id: string }>>(
        b.client,
        "nexo_posts_get_member_profile",
        { p_member_user_id: a.userId, p_limit: 20, p_offset: 0 },
      );
      assert(
        friendTimeline.some((post) => post.post_id === friendProfilePostId),
        "An accepted friend could not view a locked profile timeline.",
      );
      const friendPinned = await rpc<Array<{ pinned_post_id: string }>>(
        b.client,
        "nexo_profile_pinned_post_get",
        { p_member_user_id: a.userId },
      );
      assert(
        friendPinned.some((row) => row.pinned_post_id === friendProfilePostId),
        "An accepted friend could not view the pinned post on a locked profile.",
      );

      const parentCommentId = await rpc<string>(
        a.client,
        "nexo_posts_add_comment",
        { p_post_id: friendProfilePostId, p_body: runTag + " parent comment" },
      );
      const replyCommentId = await rpc<string>(
        b.client,
        "nexo_posts_add_comment_reply",
        {
          p_post_id: friendProfilePostId,
          p_parent_comment_id: parentCommentId,
          p_body: runTag + " threaded reply",
        },
      );
      const secondRootCommentId = await rpc<string>(
        a.client,
        "nexo_posts_add_comment",
        { p_post_id: friendProfilePostId, p_body: runTag + " second root comment" },
      );

      type CursorCommentRow = {
        comment_id: string;
        parent_comment_id: string | null;
        body: string;
        page_has_more: boolean;
        next_cursor_created_at: string | null;
        next_cursor_comment_id: string | null;
      };
      const firstCommentPage = await rpc<CursorCommentRow[]>(
        a.client,
        "nexo_posts_get_comments_threaded_cursor",
        { p_post_id: friendProfilePostId, p_limit: 1 },
      );
      assert(
        firstCommentPage.length === 2 &&
          firstCommentPage.some((comment) => comment.comment_id === parentCommentId) &&
          firstCommentPage.some((comment) => comment.comment_id === replyCommentId) &&
          firstCommentPage.every((comment) => comment.page_has_more) &&
          firstCommentPage[0].next_cursor_created_at !== null &&
          firstCommentPage[0].next_cursor_comment_id !== null,
        "The first cursor page split a parent/reply thread or failed to provide a continuation cursor.",
      );

      const secondCommentPage = await rpc<CursorCommentRow[]>(
        a.client,
        "nexo_posts_get_comments_threaded_cursor",
        {
          p_post_id: friendProfilePostId,
          p_after_created_at: firstCommentPage[0].next_cursor_created_at,
          p_after_comment_id: firstCommentPage[0].next_cursor_comment_id,
          p_limit: 1,
        },
      );
      assert(
        secondCommentPage.length === 1 &&
          secondCommentPage[0].comment_id === secondRootCommentId &&
          !secondCommentPage[0].page_has_more,
        "The second cursor page duplicated or skipped the next root thread.",
      );
      const incompleteCommentCursor = await a.client.rpc(
        "nexo_posts_get_comments_threaded_cursor",
        {
          p_post_id: friendProfilePostId,
          p_after_created_at: firstCommentPage[0].next_cursor_created_at,
          p_limit: 1,
        },
      );
      assert(Boolean(incompleteCommentCursor.error), "The comment cursor accepted a timestamp without its comment ID.");

      const commentReportId = await rpc<string>(
        b.client,
        "nexo_content_submit_comment_report",
        {
          p_comment_id: parentCommentId,
          p_reason: "spam",
          p_details: runTag + " comment report fixture",
        },
      );
      assert(Boolean(commentReportId), "Account B could not submit a report for Account A's comment.");
      ownedCommentReports.push({ client: b.client, id: commentReportId });
      const duplicateCommentReport = await b.client.rpc(
        "nexo_content_submit_comment_report",
        {
          p_comment_id: parentCommentId,
          p_reason: "spam",
          p_details: runTag + " duplicate comment report fixture",
        },
      );
      assert(Boolean(duplicateCommentReport.error), "The same member could submit duplicate reports for one comment.");
      const selfCommentReport = await a.client.rpc(
        "nexo_content_submit_comment_report",
        {
          p_comment_id: parentCommentId,
          p_reason: "spam",
          p_details: runTag + " self report fixture",
        },
      );
      assert(Boolean(selfCommentReport.error), "A member could report their own comment.");
      const directCommentReportRead = await b.client
        .from("content_reports")
        .select("id")
        .eq("id", commentReportId)
        .maybeSingle();
      assert(
        Boolean(directCommentReportRead.error),
        "A member could directly inspect private moderation report records.",
      );
      const withdrawnCommentReport = await rpc<boolean>(
        b.client,
        "nexo_content_withdraw_own_comment_report",
        { p_report_id: commentReportId },
      );
      assert(withdrawnCommentReport, "A member could not withdraw their own pending comment report.");
      const repeatWithdrawnReport = await rpc<boolean>(
        b.client,
        "nexo_content_withdraw_own_comment_report",
        { p_report_id: commentReportId },
      );
      assert(!repeatWithdrawnReport, "A withdrawn comment report was not removed.");

      const threadedComments = await rpc<Array<{
        comment_id: string;
        parent_comment_id: string | null;
        body: string;
      }>>(
        a.client,
        "nexo_posts_get_comments_threaded",
        { p_post_id: friendProfilePostId, p_limit: 50, p_offset: 0 },
      );
      assert(
        threadedComments.some((comment) => comment.comment_id === parentCommentId && comment.parent_comment_id === null) &&
          threadedComments.some((comment) => comment.comment_id === replyCommentId && comment.parent_comment_id === parentCommentId),
        "The threaded comments RPC did not preserve the reply-to-parent relationship.",
      );

      type CommentReactionState = {
        comment_id: string;
        reaction_count: number;
        viewer_reaction: string | null;
      };
      const firstReaction = await rpc<CommentReactionState[]>(
        b.client,
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: parentCommentId, p_reaction: "love" },
      );
      assert(
        firstReaction.length === 1 &&
          firstReaction[0].comment_id === parentCommentId &&
          firstReaction[0].reaction_count === 1 &&
          firstReaction[0].viewer_reaction === "love",
        "Account B could not add a love reaction to an accessible comment.",
      );

      const authorSummary = await rpc<CommentReactionState[]>(
        a.client,
        "nexo_posts_get_comment_reaction_summaries",
        { p_comment_ids: [parentCommentId] },
      );
      assert(
        authorSummary.length === 1 &&
          authorSummary[0].reaction_count === 1 &&
          authorSummary[0].viewer_reaction === null,
        "The comment owner did not receive the aggregate count without another user's reaction identity.",
      );

      const changedReaction = await rpc<CommentReactionState[]>(
        b.client,
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: parentCommentId, p_reaction: "haha" },
      );
      assert(
        changedReaction.length === 1 &&
          changedReaction[0].reaction_count === 1 &&
          changedReaction[0].viewer_reaction === "haha",
        "Changing a comment reaction created a duplicate reaction row.",
      );

      const removedReaction = await rpc<CommentReactionState[]>(
        b.client,
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: parentCommentId, p_reaction: "haha" },
      );
      assert(
        removedReaction.length === 1 &&
          removedReaction[0].reaction_count === 0 &&
          removedReaction[0].viewer_reaction === null,
        "Selecting the current comment reaction did not remove it.",
      );

      const invalidReaction = await b.client.rpc(
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: parentCommentId, p_reaction: "star" },
      );
      assert(Boolean(invalidReaction.error), "An unsupported comment reaction was accepted.");

      const directReactionRead = await b.client
        .from("post_comment_reactions")
        .select("comment_id")
        .limit(1);
      assert(
        Boolean(directReactionRead.error),
        "A client could directly read private comment-reaction rows instead of using the aggregate RPC.",
      );

      const replyReaction = await rpc<CommentReactionState[]>(
        b.client,
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: replyCommentId, p_reaction: "care" },
      );
      assert(
        replyReaction.length === 1 && replyReaction[0].reaction_count === 1,
        "Account B could not react to its own threaded reply.",
      );
      const pngBytes = Uint8Array.from(
        atob("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/p6sAAAAASUVORK5CYII="),
        (character) => character.charCodeAt(0),
      );
      const commentMediaPaths: string[] = [];
      const commentAttachmentIds: string[] = [];
      for (const [index] of Array.from({ length: 4 }).entries()) {
        const commentMediaPath = `${b.userId}/${friendProfilePostId}/${replyCommentId}/${crypto.randomUUID()}-${index}.png`;
        const uploadCommentMedia = await b.client.storage
          .from("nexo-comment-media")
          .upload(commentMediaPath, pngBytes, {
            contentType: "image/png",
            upsert: false,
          });
        assert(!uploadCommentMedia.error, `Account B could not upload comment attachment ${index + 1}.`);
        commentMediaPaths.push(commentMediaPath);
        ownedCommentMedia.push({ client: b.client, path: commentMediaPath });

        const commentAttachmentId = await rpc<string>(
          b.client,
          "nexo_posts_register_comment_attachment",
          {
            p_comment_id: replyCommentId,
            p_storage_path: commentMediaPath,
            p_file_name: `reply-image-${index + 1}.png`,
            p_mime_type: "image/png",
            p_file_size_bytes: pngBytes.byteLength,
            p_sort_order: index,
          },
        );
        assert(Boolean(commentAttachmentId), `Comment attachment ${index + 1} was not registered.`);
        commentAttachmentIds.push(commentAttachmentId);
      }
      const commentMediaPath = commentMediaPaths[0];

      const visibleCommentMedia = await rpc<Array<{
        attachment_id: string;
        comment_id: string;
        storage_path: string;
        mime_type: string;
        sort_order: number;
      }>>(
        a.client,
        "nexo_posts_get_comment_attachments",
        { p_comment_ids: [replyCommentId] },
      );
      assert(
        visibleCommentMedia.length === 4 &&
          commentAttachmentIds.every((id) =>
            visibleCommentMedia.some((attachment) => attachment.attachment_id === id)
          ) &&
          visibleCommentMedia.map((attachment) => attachment.sort_order).sort().join(",") === "0,1,2,3" &&
          commentMediaPaths.every((path) =>
            visibleCommentMedia.some((attachment) => attachment.storage_path === path)
          ),
        "The accepted friend could not read all four ordered comment media attachments.",
      );

      const fifthAttachmentAttempt = await b.client.rpc(
        "nexo_posts_register_comment_attachment",
        {
          p_comment_id: replyCommentId,
          p_storage_path: commentMediaPaths[0],
          p_file_name: "reply-image-over-limit.png",
          p_mime_type: "image/png",
          p_file_size_bytes: pngBytes.byteLength,
          p_sort_order: 3,
        },
      );
      assert(
        Boolean(fifthAttachmentAttempt.error),
        "A comment accepted more than four registered media attachments.",
      );

      const signedCommentMedia = await a.client.storage
        .from("nexo-comment-media")
        .createSignedUrl(commentMediaPath, 60);
      assert(
        !signedCommentMedia.error && Boolean(signedCommentMedia.data?.signedUrl),
        "An accepted friend could not receive a short-lived URL for authorized comment media.",
      );

      const directAttachmentRead = await b.client
        .from("post_comment_attachments")
        .select("id")
        .limit(1);
      assert(
        Boolean(directAttachmentRead.error),
        "A client could directly read private comment attachment metadata.",
      );

      await rpc(a.client, "nexo_block_user", { p_blocked_user_id: b.userId });
      const blockedCommentMedia = await rpc<Array<{ attachment_id: string }>>(
        b.client,
        "nexo_posts_get_comment_attachments",
        { p_comment_ids: [replyCommentId] },
      );
      assert(
        blockedCommentMedia.length === 0,
        "A blocked member retained access to private comment media metadata.",
      );
      const blockedSignedUrl = await b.client.storage
        .from("nexo-comment-media")
        .createSignedUrl(commentMediaPath, 60);
      assert(
        Boolean(blockedSignedUrl.error),
        "A blocked member could still sign a URL for comment media.",
      );
      await rpc(a.client, "nexo_unblock_user", { p_blocked_user_id: b.userId });

      const deletedReply = await rpc<boolean>(
        a.client,
        "nexo_posts_delete_comment",
        { p_comment_id: replyCommentId },
      );
      assert(deletedReply, "The post owner could not delete a reply for lifecycle cleanup testing.");
      const deletedReplySummary = await rpc<CommentReactionState[]>(
        a.client,
        "nexo_posts_get_comment_reaction_summaries",
        { p_comment_ids: [replyCommentId] },
      );
      assert(
        deletedReplySummary.length === 0,
        "A soft-deleted comment remained eligible for reaction-summary reads.",
      );
      const deletedCommentMedia = await rpc<Array<{ attachment_id: string }>>(
        a.client,
        "nexo_posts_get_comment_attachments",
        { p_comment_ids: [replyCommentId] },
      );
      assert(
        deletedCommentMedia.length === 0,
        "A soft-deleted comment still exposed private attachment metadata.",
      );
      const deletedMediaSignedUrl = await b.client.storage
        .from("nexo-comment-media")
        .createSignedUrl(commentMediaPath, 60);
      assert(
        Boolean(deletedMediaSignedUrl.error),
        "A soft-deleted comment still allowed new signed media URLs.",
      );
      const reactToDeletedReply = await b.client.rpc(
        "nexo_posts_toggle_comment_reaction",
        { p_comment_id: replyCommentId, p_reaction: "care" },
      );
      assert(
        Boolean(reactToDeletedReply.error),
        "A reaction could be added after the comment was deleted.",
      );

      const madeOriginalPrivate = await rpc<boolean>(
        a.client,
        "nexo_posts_update",
        {
          p_post_id: friendProfilePostId,
          p_content: runTag + " temporary friend profile-lock post",
          p_visibility: "only_me",
        },
      );
      assert(madeOriginalPrivate, "Could not change the original post audience for the story privacy regression.");
      const sharerFeedAfterPrivacyChange = await rpc<Array<{ story_id: string }>>(
        b.client,
        "nexo_stories_feed",
        { p_limit: 50, p_offset: 0 },
      );
      assert(
        !sharerFeedAfterPrivacyChange.some((story) => story.story_id === sharedStoryId),
        "The story owner continued seeing a shared story after losing access to the original post.",
      );
      const deniedNewShare = await b.client.rpc(
        "nexo_stories_create_post_share",
        {
          p_post_id: friendProfilePostId,
          p_caption: runTag + " forbidden share",
          p_visibility: "public",
        },
      );
      assert(
        Boolean(deniedNewShare.error),
        "A member without access to the original Only me post could create a new story share.",
      );
      const authorizedSourceOwnerStillSeesStory = await rpc<Array<{ story_id: string }>>(
        a.client,
        "nexo_stories_feed",
        { p_limit: 50, p_offset: 0 },
      );
      assert(
        authorizedSourceOwnerStillSeesStory.some((story) => story.story_id === sharedStoryId),
        "The original post owner lost access to their own source while the sharing member remains unblocked.",
      );

      if (pinnedPostSnapshot) {
        await rpc(a.client, "nexo_profile_pin_post", { p_post_id: pinnedPostSnapshot });
      } else {
        await rpc(a.client, "nexo_profile_unpin_post");
      }
      pinnedPostSnapshotCaptured = false;
      await rpc(b.client, "nexo_stories_delete", { p_story_id: sharedStoryId });
      ownedStories.pop();
      await rpc(a.client, "nexo_posts_delete", { p_post_id: friendProfilePostId });
      ownedPosts.pop();
      const restoredFriendPrivacy = await a.client
        .from("profile_privacy")
        .update(profilePrivacySnapshot!)
        .eq("user_id", a.userId)
        .select("user_id")
        .single();
      assert(!restoredFriendPrivacy.error && restoredFriendPrivacy.data, "Could not restore profile privacy after friend acceptance.");
      profilePrivacySnapshot = null;

      await rpc(a.client, "nexo_follow_user", { p_following_id: b.userId });
      const followingState = await rpc<RelationshipStatus>(
        a.client,
        "nexo_get_relationship_status",
        { p_other_user_id: b.userId },
      );
      const followedState = await rpc<RelationshipStatus>(
        b.client,
        "nexo_get_relationship_status",
        { p_other_user_id: a.userId },
      );
      assert(followingState.is_following, "Account A's follow action was not persisted.");
      assert(followedState.is_followed_by, "Account B did not see Account A as a follower.");
      await rpc(a.client, "nexo_unfollow_user", { p_following_id: b.userId });

      conversationId = await rpc<string>(
        a.client,
        "nexo_messaging_start_direct_conversation",
        { p_recipient_id: b.userId },
      );
      assert(typeof conversationId === "string" && conversationId.length > 0, "A direct conversation was not created.");
      await rpc(a.client, "nexo_messaging_set_disappearing_timer", {
        p_conversation_id: conversationId,
        p_timer_seconds: 0,
      });

      const originalBody = runTag + " original message";
      const messageId = await rpc<string>(
        a.client,
        "nexo_messaging_send_text",
        { p_conversation_id: conversationId, p_body: originalBody },
      );
      ownedMessages.push({ client: a.client, id: messageId });
      const received = await readMessage(b.client, messageId);
      assert(received.body === originalBody, "Account B did not receive the direct message content.");

      await rpc(b.client, "nexo_messaging_add_reaction", {
        p_message_id: messageId,
        p_reaction: "👍",
      });
      const { data: reaction, error: reactionError } = await b.client
        .from("message_reactions")
        .select("message_id,user_id,reaction")
        .eq("message_id", messageId)
        .eq("user_id", b.userId)
        .eq("reaction", "👍")
        .maybeSingle();
      assert(!reactionError && reaction, "Account B's message reaction was not persisted.");

      const replyBody = runTag + " reply";
      const replyId = await rpc<string>(
        b.client,
        "nexo_messaging_reply_text",
        {
          p_conversation_id: conversationId,
          p_reply_to_message_id: messageId,
          p_body: replyBody,
        },
      );
      ownedMessages.push({ client: b.client, id: replyId });
      const reply = await readMessage(a.client, replyId);
      assert(reply.body === replyBody && reply.reply_to_message_id === messageId, "The reply did not preserve its parent-message reference.");

      const editedBody = runTag + " edited message";
      const editResult = await rpc<boolean>(
        a.client,
        "nexo_messaging_edit_text",
        { p_message_id: messageId, p_new_body: editedBody },
      );
      assert(editResult === true, "The sender could not edit the test message.");
      const edited = await readMessage(b.client, messageId);
      assert(edited.body === editedBody && Boolean(edited.edited_at), "The edited message was not synchronized to Account B.");

      const deleteBody = runTag + " delete-for-everyone";
      const deleteId = await rpc<string>(
        a.client,
        "nexo_messaging_send_text",
        { p_conversation_id: conversationId, p_body: deleteBody },
      );
      ownedMessages.push({ client: a.client, id: deleteId });
      const deleteResult = await rpc<boolean>(
        a.client,
        "nexo_messaging_delete_message",
        { p_message_id: deleteId, p_delete_for: "everyone" },
      );
      assert(deleteResult === true, "Delete-for-everyone did not complete.");
      // Deleted-for-everyone rows are deliberately hidden by
      // nexo_messaging_can_view_message(), so the recipient should no longer
      // be able to select the row through RLS.
      const { data: deletedVisible, error: deletedReadError } = await b.client
        .from("messages")
        .select("id")
        .eq("id", deleteId)
        .maybeSingle();
      assert(
        !deletedReadError && deletedVisible === null,
        "The deleted-for-everyone message remained visible to Account B.",
      );

      // Reused direct conversations may have a timer from an earlier test.
      // Reset it before testing the explicit one-day expiry case.
      await rpc(a.client, "nexo_messaging_set_disappearing_timer", {
        p_conversation_id: conversationId,
        p_timer_seconds: 86400,
      });
      const expiringBody = runTag + " disappearing message";
      const expiringId = await rpc<string>(
        a.client,
        "nexo_messaging_send_text",
        { p_conversation_id: conversationId, p_body: expiringBody },
      );
      ownedMessages.push({ client: a.client, id: expiringId });
      await rpc(b.client, "nexo_messaging_mark_read", { p_message_id: expiringId });
      const expiringMessage = await readMessage(b.client, expiringId);
      assert(Boolean(expiringMessage.expires_at), "Reading a message with a timer did not schedule its expiry.");
      await rpc(a.client, "nexo_messaging_set_disappearing_timer", {
        p_conversation_id: conversationId,
        p_timer_seconds: 0,
      });

      await rpc(a.client, "nexo_block_user", { p_blocked_user_id: b.userId });
      const blockedStart = await b.client.rpc(
        "nexo_messaging_start_direct_conversation",
        { p_recipient_id: a.userId },
      );
      assert(Boolean(blockedStart.error), "A blocked account unexpectedly started a direct conversation.");
      await rpc(a.client, "nexo_unblock_user", { p_blocked_user_id: b.userId });

      await rpc(a.client, "nexo_unfriend_user", { p_other_user_id: b.userId });
      await rpc(a.client, "nexo_restrict_user", { p_restricted_user_id: b.userId });
      const restrictedSend = await b.client.rpc(
        "nexo_messaging_send_text",
        {
          p_conversation_id: conversationId,
          p_body: runTag + " restricted send must be rejected",
        },
      );
      assert(Boolean(restrictedSend.error), "A restricted non-friend unexpectedly sent a private message.");
      await rpc(a.client, "nexo_unrestrict_user", { p_restricted_user_id: b.userId });
    } finally {
      if (accountA && pinnedPostSnapshotCaptured) {
        if (pinnedPostSnapshot) {
          await safeRpc(accountA.client, "nexo_profile_pin_post", {
            p_post_id: pinnedPostSnapshot,
          });
        } else {
          await safeRpc(accountA.client, "nexo_profile_unpin_post");
        }
      }
      if (accountA && profilePrivacySnapshot) {
        await accountA.client
          .from("profile_privacy")
          .update(profilePrivacySnapshot!)
          .eq("user_id", accountA.userId);
      }
      if (accountA && privateInfoSnapshot) {
        await accountA.client
          .from("member_private")
          .update(privateInfoSnapshot)
          .eq("user_id", accountA.userId);
      }
      if (accountA && accountB) {
        for (const post of ownedPosts) {
          await safeRpc(post.client, "nexo_posts_delete", { p_post_id: post.id });
        }
        if (conversationId) {
          await safeRpc(accountA.client, "nexo_messaging_set_disappearing_timer", {
            p_conversation_id: conversationId,
            p_timer_seconds: 0,
          });
        }
        for (const message of ownedMessages) {
          await safeRpc(message.client, "nexo_messaging_delete_message", {
            p_message_id: message.id,
            p_delete_for: "everyone",
          });
        }
        for (const report of ownedCommentReports) {
          await safeRpc(report.client, "nexo_content_withdraw_own_comment_report", {
            p_report_id: report.id,
          });
        }
        for (const story of ownedStories) {
          await safeRpc(story.client, "nexo_stories_delete", { p_story_id: story.id });
        }
        for (const media of ownedCommentMedia) {
          await media.client.storage.from("nexo-comment-media").remove([media.path]).catch(() => undefined);
        }
        await resetPair(accountA, accountB);
        for (const notification of ownedNotifications) {
          await safeRpc(notification.client, "nexo_notifications_delete", {
            p_notification_id: notification.id,
          });
        }
      }
      await Promise.all([
        accountA?.client.auth.signOut().catch(() => undefined),
        accountB?.client.auth.signOut().catch(() => undefined),
      ]);
    }
  },
});
