from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = (ROOT / "supabase/migrations/20261229160000_nexo_content_audience_privacy_enforcement.sql").read_text()
LEGACY_FEED_MIGRATION = (ROOT / "supabase/migrations/20261221100000_nexo_legacy_feed_privacy_hardening.sql").read_text()
INTERACTION_MIGRATION = (ROOT / "supabase/migrations/20261229120000_nexo_post_interaction_visibility_hardening.sql").read_text()
SQL_TEST = (ROOT / "supabase/tests/content_audience_security.sql").read_text()
POST_REPOSITORY = (ROOT / "app/src/main/java/com/nexo/community/PostsRepository.kt").read_text()
STORY_REPOSITORY = (ROOT / "app/src/main/java/com/nexo/community/StoriesRepository.kt").read_text()
FEED_UI = (ROOT / "app/src/main/java/com/nexo/community/LiveFeedScreen.kt").read_text()
STORY_UI = (ROOT / "app/src/main/java/com/nexo/community/StoriesComponents.kt").read_text()
REEL_CREATOR = (ROOT / "app/src/main/java/com/nexo/community/NexoReelCreator.kt").read_text()
PRIVACY_UI = (ROOT / "app/src/main/java/com/nexo/community/PrivacySettingsScreen.kt").read_text()
PROFILE_MODELS = (ROOT / "app/src/main/java/com/nexo/community/ProfileModels.kt").read_text()


class ContentAudiencePrivacyTests(unittest.TestCase):
    def test_private_audience_tables_are_rls_locked(self):
        for table in ("post_custom_audience", "story_custom_audience"):
            self.assertIn(f"create table if not exists public.{table}", MIGRATION)
            self.assertIn(f"alter table public.{table} enable row level security", MIGRATION)
            self.assertIn(f"revoke all on public.{table} from public, anon, authenticated", MIGRATION)

    def test_post_and_story_visibility_share_server_predicates(self):
        self.assertIn("p.visibility = 'custom'", MIGRATION)
        self.assertIn("s.visibility = 'custom'", MIGRATION)
        self.assertIn("public.nexo_posts_can_view_post(p.shared_post_id)", MIGRATION)
        self.assertIn("public.nexo_stories_can_view", MIGRATION)
        self.assertIn("not exists (", MIGRATION)
        self.assertIn("public.user_blocks", MIGRATION)
        self.assertIn("default_post_visibility", MIGRATION)
        self.assertIn("default_story_visibility", MIGRATION)
        self.assertIn("public.friendships", MIGRATION)

    def test_existing_forward_migrations_harden_legacy_post_rpc_and_mutations(self):
        self.assertIn("public.nexo_posts_can_view_post(p.id)", LEGACY_FEED_MIGRATION)
        self.assertIn("public.nexo_posts_can_view_post(p_post_id)", INTERACTION_MIGRATION)
        self.assertIn("viewer_profile.account_status = 'active'", LEGACY_FEED_MIGRATION)
        self.assertIn("viewer_profile.account_status = 'active'", INTERACTION_MIGRATION)
        self.assertNotIn("create or replace function public.nexo_posts_get_feed(", MIGRATION)
        self.assertNotIn("create or replace function public.nexo_posts_add_comment(", MIGRATION)
        self.assertNotIn("create or replace function public.nexo_posts_toggle_reaction(", MIGRATION)

    def test_custom_audience_writes_are_owner_scoped_and_friend_only(self):
        for rpc in (
            "nexo_posts_set_custom_audience",
            "nexo_posts_create_custom",
            "nexo_posts_update_custom",
            "nexo_stories_create_with_custom_audience",
            "nexo_stories_create_post_share_custom",
        ):
            self.assertIn(f"function public.{rpc}(", MIGRATION)
        self.assertIn("Custom audiences can contain only active, unblocked friends", MIGRATION)
        self.assertIn("p.author_id = v_owner", MIGRATION)
        self.assertIn("where id = v_story_id and user_id = v_owner", MIGRATION)

    def test_negative_and_positive_runtime_cases_are_present(self):
        for marker in (
            "Included friend cannot view custom post",
            "Excluded member can view custom post",
            "Excluded member can retrieve custom post through legacy feed",
            "Excluded member can retrieve custom post through cursor feed",
            "Excluded member can retrieve custom post through profile timeline",
            "Excluded member can retrieve custom video through profile Reels",
            "Excluded member can retrieve custom video through video feed",
            "Excluded member can retrieve custom story through feed",
            "Excluded member could comment on custom post",
            "Excluded member could react to custom post",
            "Reciprocal block did not revoke custom post access",
            "Reciprocal block did not revoke custom story access",
        ):
            self.assertIn(marker, SQL_TEST)

    def test_post_timeline_and_reels_are_covered_by_negative_sql_cases(self):
        self.assertIn("nexo_posts_get_feed_cursor('latest'", SQL_TEST)
        self.assertIn("nexo_posts_get_member_profile(v_owner", SQL_TEST)
        self.assertIn("nexo_posts_get_member_reels(v_owner", SQL_TEST)
        self.assertIn("nexo_posts_get_video_feed_scoped(30,0,'all')", SQL_TEST)
        self.assertIn("Excluded member can retrieve custom video through profile Reels", SQL_TEST)

    def test_android_post_composer_calls_custom_audience_rpcs(self):
        self.assertIn('"nexo_posts_create_custom"', POST_REPOSITORY)
        self.assertIn('"nexo_posts_set_custom_audience"', POST_REPOSITORY)
        self.assertIn('visibility == "custom"', FEED_UI)
        self.assertIn("Custom audience", FEED_UI)

    def test_android_post_edit_supports_custom_audiences(self):
        self.assertIn("updatePostCustom(post.postId, content, audienceUserIds)", FEED_UI)
        self.assertIn("onEdit(editDraft, editVisibility, editCustomAudienceIds)", FEED_UI)
        self.assertIn('editVisibility == "custom"', FEED_UI)
        self.assertIn("FriendsRepository.loadAllCustomFriendAudienceMembers()", FEED_UI)
        self.assertIn("loadPostCustomAudience(post.postId)", FEED_UI)

    def test_reel_creator_uses_post_custom_audience_before_publish(self):
        self.assertIn('"custom" to "Custom"', REEL_CREATOR)
        self.assertIn('if (audience == "custom") "only_me" else audience', REEL_CREATOR)
        self.assertIn("PostsRepository.setPostCustomAudience", REEL_CREATOR)
        self.assertIn("customAudienceUserIds.isNotEmpty()", REEL_CREATOR)

    def test_story_post_share_ui_passes_custom_audience_to_server_rpc(self):
        self.assertIn("StoriesRepository.createPostShareStory(", FEED_UI)
        self.assertIn("customAudienceUserIds = storyShareCustomAudienceIds", FEED_UI)
        self.assertIn('storyShareVisibility == "custom"', FEED_UI)
        self.assertIn("storyShareCustomAudienceIds.isNotEmpty()", FEED_UI)

    def test_android_story_composer_calls_custom_audience_rpcs(self):
        self.assertIn('"nexo_stories_create_with_custom_audience"', STORY_REPOSITORY)
        self.assertIn('"nexo_stories_create_post_share_custom"', STORY_REPOSITORY)
        self.assertIn("onSubmitCustom", STORY_UI)
        self.assertIn('visibility == "custom"', STORY_UI)

    def test_default_content_audiences_extend_existing_profile_privacy(self):
        self.assertIn("defaultPostVisibility", PROFILE_MODELS)
        self.assertIn("defaultStoryVisibility", PROFILE_MODELS)
        self.assertIn("Default post audience", PRIVACY_UI)
        self.assertIn("Default Story audience", PRIVACY_UI)
        self.assertIn("defaultPostVisibility = it", PRIVACY_UI)
        self.assertIn("defaultStoryVisibility = it", PRIVACY_UI)

        # These controls are represented in the local privacy model/UI, but the
        # destination profile_privacy table has not been migrated for them yet.
        # Do not serialize unsupported columns into the deployed update payload.
        payload = PRIVACY_UI.split("NexoProfilePrivacyUpdate(", 1)[1].split(")", 1)[0]
        for deployed_field in (
            "profileVisibility",
            "dobVisibility",
            "friendListVisibility",
            "onlineStatusVisibility",
            "lastActiveVisibility",
            "friendRequestPermission",
            "followingPermission",
            "allowNameDiscovery",
            "allowUsernameDiscovery",
            "profileLocked",
        ):
            self.assertIn(f"{deployed_field} =", payload)
        for pending_field in (
            "defaultPostVisibility",
            "defaultStoryVisibility",
            "whoCanPostOnProfile",
            "whoCanTagMe",
            "reviewProfilePostsBeforeAppearing",
            "reviewTagsBeforeAppearing",
            "workplaceVisibility",
            "educationVisibility",
        ):
            self.assertNotIn(f"{pending_field} =", payload)

        self.assertIn("hasPendingUnsupportedSettings", PRIVACY_UI)
        self.assertIn("not yet available on the destination database", PRIVACY_UI)

    def test_migration_has_no_destructive_data_or_storage_operations(self):
        lowered = MIGRATION.lower()
        for forbidden in ("drop table", "truncate ", "delete from public.posts", "delete from public.stories", "storage.objects"):
            self.assertNotIn(forbidden, lowered)


if __name__ == "__main__":
    unittest.main()
