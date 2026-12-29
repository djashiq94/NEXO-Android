from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MIGRATION = ROOT / "supabase/migrations/20261229180000_nexo_profile_work_education_visibility.sql"


class ProfileWorkEducationPrivacyMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = MIGRATION.read_text(encoding="utf-8").lower()

    def test_reuses_existing_tables_without_backfill_or_defaults(self):
        self.assertIn("alter table public.profile_privacy", self.sql)
        self.assertIn("add column if not exists workplace_visibility text", self.sql)
        self.assertIn("add column if not exists education_visibility text", self.sql)
        self.assertNotIn("create table", self.sql)
        self.assertNotIn("update public.profile_privacy", self.sql)
        self.assertNotIn("insert into public.profile_privacy", self.sql)
        self.assertNotIn("insert into public.member_private", self.sql)
        self.assertNotIn("update public.member_private", self.sql)
        self.assertNotIn("delete from public.member_private", self.sql)
        self.assertNotIn("default 'only_me'", self.sql)

    def test_other_member_payload_uses_base_profile_visibility(self):
        self.assertIn("public.nexo_get_member_profile(p_member_user_id)", self.sql)
        self.assertIn("v_profile.can_view_profile_details", self.sql)
        self.assertIn("v_profile.is_friend", self.sql)
        self.assertIn("coalesce(pp.workplace_visibility, 'only_me')", self.sql)
        self.assertIn("coalesce(pp.education_visibility, 'only_me')", self.sql)
        self.assertIn("v_workplace_visibility = 'public'", self.sql)
        self.assertIn("v_education_visibility = 'public'", self.sql)
        self.assertIn("workplace text", self.sql)
        self.assertIn("education text", self.sql)

    def test_preview_v2_reuses_owner_only_preview_and_friend_audience(self):
        self.assertIn("public.nexo_get_my_profile_preview(p_viewer_user_id)", self.sql)
        self.assertIn("v_owner_id uuid := auth.uid()", self.sql)
        self.assertIn("v_profile.can_view_profile_details", self.sql)
        self.assertIn("v_profile.is_friend", self.sql)

    def test_rpc_grants_are_authenticated_only(self):
        for name in ("nexo_get_member_profile_v2", "nexo_get_my_profile_preview_v2"):
            self.assertIn(f"revoke all on function public.{name}(uuid) from public, anon", self.sql)
            self.assertIn(f"grant execute on function public.{name}(uuid) to authenticated", self.sql)


if __name__ == "__main__":
    unittest.main()
