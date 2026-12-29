from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = (ROOT / "supabase/migrations/20261229160000_nexo_content_audience_privacy_enforcement.sql").read_text()
SQL_TEST = (ROOT / "supabase/tests/content_audience_security.sql").read_text()


class ContentAudiencePrivacyTests(unittest.TestCase):
    def test_private_audience_tables_are_rls_locked(self):
        for table in ("post_custom_audience", "story_custom_audience"):
            self.assertIn(f"create table if not exists public.{table}", MIGRATION)
            self.assertIn(f"alter table public.{table} enable row level security", MIGRATION)
            self.assertIn(f"revoke all on public.{table} from public, anon, authenticated", MIGRATION)

    def test_post_and_story_visibility_share_server_predicates(self):
        self.assertIn("p.visibility = 'custom'", MIGRATION)
        self.assertIn("s.visibility = 'custom'", MIGRATION)
        self.assertIn("public.nexo_posts_can_view_post(p.id)", MIGRATION)
        self.assertIn("public.nexo_stories_can_view", MIGRATION)
        self.assertIn("not exists (", MIGRATION)
        self.assertIn("public.user_blocks", MIGRATION)
        self.assertIn("default_post_visibility", MIGRATION)
        self.assertIn("default_story_visibility", MIGRATION)
        self.assertIn("public.friendships", MIGRATION)

    def test_legacy_post_rpc_and_mutations_use_shared_authorization(self):
        for rpc in (
            "nexo_posts_get_feed",
            "nexo_posts_add_comment",
            "nexo_posts_toggle_reaction",
        ):
            body = MIGRATION.split(f"function public.{rpc}(", 1)[1]
            self.assertIn("public.nexo_posts_can_view_post", body.split("$function$;", 1)[0])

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
            "Excluded member can retrieve custom story through feed",
            "Excluded member could comment on custom post",
            "Excluded member could react to custom post",
            "Reciprocal block did not revoke custom post access",
            "Reciprocal block did not revoke custom story access",
        ):
            self.assertIn(marker, SQL_TEST)

    def test_migration_has_no_destructive_data_or_storage_operations(self):
        lowered = MIGRATION.lower()
        for forbidden in ("drop table", "truncate ", "delete from public.posts", "delete from public.stories", "storage.objects"):
            self.assertNotIn(forbidden, lowered)


if __name__ == "__main__":
    unittest.main()
