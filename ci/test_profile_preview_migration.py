from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20261229170000_nexo_profile_view_as_others_preview.sql"


class ProfilePreviewMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = MIGRATION.read_text(encoding="utf-8").lower()

    def test_preview_is_an_owner_only_security_definer_rpc(self):
        self.assertIn("create or replace function public.nexo_get_my_profile_preview", self.sql)
        self.assertIn("v_owner_id uuid := auth.uid()", self.sql)
        self.assertIn("set search_path to ''", self.sql)
        self.assertIn("revoke all on function public.nexo_get_my_profile_preview(uuid) from public, anon", self.sql)
        self.assertIn("grant execute on function public.nexo_get_my_profile_preview(uuid) to authenticated", self.sql)

    def test_friend_preview_requires_active_friend_and_no_block(self):
        self.assertIn("viewer.account_status = 'active'", self.sql)
        self.assertIn("from public.friendships f", self.sql)
        self.assertIn("from public.user_blocks b", self.sql)
        self.assertIn("not v_is_friend or exists", self.sql)
        self.assertIn("friend preview is available only for an active, unblocked friend", self.sql)

    def test_preview_reuses_profile_field_audience_rules(self):
        for clause in (
            "coalesce(pp.profile_visibility, 'friends')",
            "coalesce(pp.dob_visibility, 'only_me')",
            "coalesce(pp.friend_list_visibility, 'friends')",
            "not v_profile_locked or v_is_friend",
            "v_profile_visibility = 'public'",
            "v_dob_visibility = 'public'",
            "v_friend_list_visibility = 'custom'",
            "public.friend_list_custom_audience",
        ):
            with self.subTest(clause=clause):
                self.assertIn(clause, self.sql)

    def test_preview_does_not_create_duplicate_profile_or_relationship_tables(self):
        self.assertNotIn("create table", self.sql)
        self.assertNotIn("insert into public.profiles", self.sql)
        self.assertNotIn("insert into public.member_private", self.sql)
        self.assertNotIn("insert into public.profile_privacy", self.sql)


if __name__ == "__main__":
    unittest.main()
