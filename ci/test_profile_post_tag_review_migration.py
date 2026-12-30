from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "supabase/migrations/20261230110000_nexo_profile_post_tag_review_controls.sql"
FIX = ROOT / "supabase/migrations/20261230120000_nexo_profile_tag_viewer_lock_context.sql"
SECURITY = ROOT / "supabase/tests/profile_post_tag_review_security.sql"
INVARIANTS = ROOT / "supabase/tests/security_invariants.sql"
MODELS = ROOT / "app/src/main/java/com/nexo/community/ProfileModels.kt"
PRIVACY_UI = ROOT / "app/src/main/java/com/nexo/community/PrivacySettingsScreen.kt"
REVIEW_REPOSITORY = ROOT / "app/src/main/java/com/nexo/community/ProfileReviewRepository.kt"


class ProfilePostTagReviewMigrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.base = BASE.read_text(encoding="utf-8").lower()
        cls.fix = FIX.read_text(encoding="utf-8").lower()
        cls.security = SECURITY.read_text(encoding="utf-8").lower()
        cls.invariants = INVARIANTS.read_text(encoding="utf-8").lower()
        cls.models = MODELS.read_text(encoding="utf-8").lower()
        cls.privacy_ui = PRIVACY_UI.read_text(encoding="utf-8").lower()
        cls.review_repository = REVIEW_REPOSITORY.read_text(encoding="utf-8").lower()

    def test_profile_privacy_and_post_review_contract_extends_existing_tables(self):
        for column in (
            "who_can_post_on_profile",
            "who_can_tag_me",
            "review_profile_posts_before_appearing",
            "review_tags_before_appearing",
        ):
            with self.subTest(column=column):
                self.assertIn(column, self.base)
        self.assertIn("alter table public.posts", self.base)
        self.assertIn("profile_target_user_id", self.base)
        self.assertIn("profile_review_status", self.base)
        self.assertNotIn("create table public.profile_privacy", self.base)

    def test_post_tags_are_private_and_rpc_mediated(self):
        self.assertIn("create table if not exists public.post_tags", self.base)
        self.assertIn("alter table public.post_tags enable row level security", self.base)
        self.assertIn(
            "revoke all on table public.post_tags from public, anon, authenticated",
            self.base,
        )
        self.assertIn("unique (post_id, tagged_user_id)", self.base)

    def test_tag_creation_requires_post_ownership_visibility_and_target_permission(self):
        start = self.base.index("create or replace function public.nexo_posts_tag_member")
        end = self.base.index("create or replace function public.nexo_posts_get_my_pending_tags", start)
        body = self.base[start:end]
        for requirement in (
            "p.author_id = v_tagger_id",
            "private.nexo_posts_can_view_post_for_viewer(p_post_id, p_tagged_user_id)",
            "who_can_tag_me",
            "review_tags_before_appearing",
            "public.user_blocks",
            "public.friendships",
            "case when v_review_required then 'pending' else 'approved' end",
        ):
            with self.subTest(requirement=requirement):
                self.assertIn(requirement, body)

    def test_private_viewer_profile_lock_fix_does_not_weaken_public_helper(self):
        self.assertIn(
            "private.nexo_posts_can_view_post_for_viewer(uuid,uuid)",
            self.fix,
        )
        self.assertIn("author_privacy.profile_locked", self.fix)
        self.assertIn("target_privacy.profile_locked", self.fix)
        self.assertIn("public.user_blocks", self.fix)
        self.assertIn("public.friendships", self.fix)
        self.assertIn("auth.uid()", self.fix)
        self.assertNotIn("create or replace function public.nexo_profile_lock_blocks_view", self.fix)

    def test_internal_evaluator_and_security_invariants_use_arbitrary_viewer_lock_checks(self):
        for source in (self.base, self.fix, self.invariants):
            with self.subTest(source="migration or invariant"):
                self.assertIn("author_privacy.profile_locked", source)
                self.assertIn("target_privacy.profile_locked", source)
                self.assertIn("public.user_blocks", source)
                self.assertIn("public.friendships", source)

    def test_android_settings_expose_backend_review_preferences_and_inbox(self):
        for field in (
            "whocanpostonprofile",
            "whocantagme",
            "reviewprofilepostsbeforeappearing",
            "reviewtagsbeforeappearing",
        ):
            with self.subTest(field=field):
                self.assertIn(field, self.models)
                self.assertIn(field, self.privacy_ui)
        for rpc in (
            "nexo_posts_get_profile_post_reviews",
            "nexo_posts_get_my_pending_tags",
            "nexo_posts_review_profile_post",
            "nexo_posts_review_tag",
        ):
            with self.subTest(rpc=rpc):
                self.assertIn(rpc, self.review_repository)
        self.assertIn("tag never gives someone access", self.privacy_ui)
        self.assertIn("profile post from", self.privacy_ui)
        self.assertIn("tagged you", self.privacy_ui)

    def test_sql_regression_covers_review_denials_and_no_tag_access_bypass(self):
        for assertion in (
            "Profile wall-post author cannot view their pending post",
            "Everyone profile-post permission did not allow a non-friend",
            "Reciprocal block did not deny profile posting",
            "Non-owner can retrieve an unreviewed profile wall post",
            "Profile owner could not approve a pending profile post",
            "friend cannot post when profile permission is friends",
            "Profile post creation ignored the nobody setting",
            "Disabled profile-post review did not publish an allowed wall post immediately",
            "Tagged member cannot retrieve a pending tag review",
            "Tagged member could not approve their tag",
            "Tag creation ignored the nobody setting",
            "Non-friend tagged a member whose tag permission is friends",
            "Everyone tag permission did not allow a non-friend tag request",
            "Disabled tag review did not publish an allowed tag immediately",
            "Approved tag granted access to an excluded custom-audience viewer",
            "Excluded viewer can retrieve approved tags for a restricted post",
        ):
            with self.subTest(assertion=assertion):
                self.assertIn(assertion.lower(), self.security)


if __name__ == "__main__":
    unittest.main()
