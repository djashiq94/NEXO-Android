from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20261229160000_nexo_profile_companion_row_reliability.sql"


class ProfileCompanionMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = MIGRATION.read_text(encoding="utf-8").lower()

    def test_companion_trigger_is_insert_only_and_idempotent(self):
        self.assertIn("create trigger nexo_profile_companion_rows_after_insert", self.sql)
        self.assertIn("after insert on public.profiles", self.sql)
        self.assertIn("insert into public.member_private (user_id)", self.sql)
        self.assertIn("insert into public.profile_privacy (user_id)", self.sql)
        self.assertGreaterEqual(self.sql.count("on conflict (user_id) do nothing"), 2)
        self.assertNotIn("update public.member_private", self.sql)
        self.assertNotIn("update public.profile_privacy", self.sql)
        self.assertNotIn("delete from public.member_private", self.sql)
        self.assertNotIn("delete from public.profile_privacy", self.sql)

    def test_trigger_function_is_not_a_client_rpc(self):
        self.assertIn("security definer", self.sql)
        self.assertIn("set search_path = ''", self.sql)
        self.assertIn(
            "revoke all on function public.nexo_ensure_profile_companion_rows() "
            "from public, anon, authenticated",
            self.sql,
        )

    def test_missing_privacy_uses_conservative_defaults(self):
        self.assertIn("left join public.profile_privacy pp on pp.user_id = p.id", self.sql)
        self.assertIn("coalesce(pp.profile_visibility, 'friends')", self.sql)
        self.assertIn("coalesce(pp.dob_visibility, 'only_me')", self.sql)
        self.assertIn("coalesce(pp.friend_list_visibility, 'friends')", self.sql)
        self.assertIn("coalesce(pp.allow_name_discovery, false)", self.sql)
        self.assertIn("coalesce(pp.allow_username_discovery, false)", self.sql)

    def test_profile_details_and_relationship_lists_respect_lock_and_blocks(self):
        self.assertEqual(self.sql.count("not public.nexo_profile_lock_blocks_view(v_target_id, v_viewer_id)"), 3)
        self.assertIn("from public.friendships f", self.sql)
        self.assertIn("from public.user_follows uf", self.sql)
        self.assertIn("and (v_profile_visibility = 'public'", self.sql)
        self.assertIn("v_friend_list_visibility = 'custom'", self.sql)

    def test_private_information_is_left_joined_and_rpc_acl_is_authenticated_only(self):
        self.assertIn("left join public.member_private mp on mp.user_id = p.id", self.sql)
        self.assertIn("revoke all on function public.nexo_get_member_profile(uuid) from public, anon", self.sql)
        self.assertIn("grant execute on function public.nexo_get_member_profile(uuid) to authenticated", self.sql)


if __name__ == "__main__":
    unittest.main()
