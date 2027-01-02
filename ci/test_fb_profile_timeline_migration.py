from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20270102073000_nexo_fb_profile_timeline_parity.sql"


class ProfileTimelineParityMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = MIGRATION.read_text(encoding="utf-8").lower()

    def test_tables_enable_rls_and_cover_user_indexes(self):
        for table in (
            "public.profile_notes",
            "public.profile_links",
            "public.profile_experience_items",
            "public.profile_preferences",
        ):
            with self.subTest(table=table):
                self.assertIn(f"create table if not exists {table}", self.sql)
                self.assertIn(f"alter table {table} enable row level security", self.sql)
        self.assertIn("create index if not exists idx_profile_links_user_sort", self.sql)
        self.assertIn("create index if not exists idx_profile_experience_user_type_sort", self.sql)

    def test_rpcs_are_security_definer_and_authenticated_only(self):
        expected_funcs = (
            "nexo_profile_get_extended_details(uuid)",
            "nexo_profile_upsert_note(text, text)",
            "nexo_profile_clear_note()",
            "nexo_profile_upsert_link(uuid, text, text, text, text)",
            "nexo_profile_delete_link(uuid)",
            "nexo_profile_upsert_experience(uuid, text, text, text, text, boolean, text)",
            "nexo_profile_delete_experience(uuid)",
            "nexo_profile_update_preferences(boolean, boolean, text, text, boolean)",
            "nexo_profile_archive_post(uuid, boolean)",
            "nexo_profile_get_archive(integer, integer)",
            "nexo_stories_my_archive(integer, integer)",
            "nexo_posts_get_my_reels_filtered(text, integer, integer)",
            "nexo_posts_get_tagged_photos(uuid, integer, integer)",
        )
        self.assertIn("set search_path = ''", self.sql)
        for fn in expected_funcs:
            with self.subTest(fn=fn):
                self.assertIn(f"revoke all on function public.{fn} from public, anon", self.sql)
                self.assertIn(f"grant execute on function public.{fn} to authenticated", self.sql)

    def test_extended_details_and_tagged_photos_respect_blocks_and_post_visibility(self):
        self.assertGreaterEqual(self.sql.count("from public.user_blocks"), 2)
        self.assertIn("nexo_posts_can_view_post(p.id)", self.sql)
        self.assertIn("n.expires_at > pg_catalog.now()", self.sql)
        self.assertIn("^https?://", self.sql)

    def test_rls_initplan_followup_wraps_auth_uid(self):
        fix_sql = (ROOT / "supabase/migrations/20270102081122_nexo_fix_profile_rls_initplan.sql").read_text(encoding="utf-8").lower()
        for policy in (
            "profile_notes_owner_all",
            "profile_links_owner_all",
            "profile_experience_items_owner_all",
            "profile_preferences_owner_all",
        ):
            self.assertIn(policy, fix_sql)
        self.assertEqual(fix_sql.count("(select auth.uid()) = user_id"), 8)


if __name__ == "__main__":
    unittest.main()
