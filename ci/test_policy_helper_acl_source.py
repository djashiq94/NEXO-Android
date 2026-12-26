from __future__ import annotations

import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
MIGRATIONS = ROOT / "supabase" / "migrations"


def migration(name: str) -> str:
    return (MIGRATIONS / name).read_text(encoding="utf-8").lower()


def compact(sql: str) -> str:
    return re.sub(r"\s+", " ", sql).strip()


class PolicyHelperAclSourceTests(unittest.TestCase):
    """Source-regression guards only; these do not prove deployed ACL/runtime state."""

    def test_story_arbitrary_viewer_helper_grant_reversal_is_detected(self):
        internal = compact(
            migration("20261202094941_nexo_stories_internal_visibility_helper.sql")
        )
        later_grant = compact(
            migration("20261205122651_20261205161000_nexo_story_visibility_grants.sql")
        )
        self.assertRegex(
            internal,
            r"revoke all on function public\.nexo_stories_can_view\(uuid,uuid\) "
            r"from public, anon, authenticated;",
        )
        self.assertRegex(
            later_grant,
            r"grant execute on function public\.nexo_stories_can_view\(uuid,uuid\) "
            r"to authenticated;",
        )
        self.assertRegex(
            later_grant,
            r"grant execute on function public\.nexo_stories_can_view_storage_path\(text\) "
            r"to authenticated;",
        )

    def test_story_visibility_helper_is_arbitrary_viewer_security_definer(self):
        foundation = migration("20261202094527_nexo_stories_foundation.sql")
        match = re.search(
            r"create or replace function public\.nexo_stories_can_view\(.*?\$function\$;",
            foundation,
            re.DOTALL,
        )
        self.assertIsNotNone(match)
        definition = match.group(0)
        self.assertIn("p_viewer_id uuid default auth.uid()", definition)
        self.assertIn("security definer", definition)
        self.assertIn("set search_path = ''", definition)
        self.assertIn("p_viewer_id is not null", definition)

    def test_profile_lock_migration_and_sql_invariant_disagree_on_direct_grant(self):
        profile_lock = compact(
            migration("20261204070906_nexo_profile_lock_privacy_enforcement.sql")
        )
        invariant = compact(
            (ROOT / "supabase" / "tests" / "security_invariants.sql").read_text(
                encoding="utf-8"
            ).lower()
        )
        self.assertIn(
            "grant execute on function public.nexo_profile_lock_blocks_view(uuid, uuid) "
            "to authenticated, service_role;",
            profile_lock,
        )
        self.assertIn(
            "'public.nexo_profile_lock_blocks_view(uuid,uuid)', 'execute'",
            invariant,
        )
        self.assertIn("authenticated", invariant)
        self.assertIn("service_role", invariant)

    def test_comment_media_policy_helpers_are_granted_and_policy_referenced(self):
        source = compact(
            migration("20261205120435_20261205152000_nexo_post_comment_media.sql")
        )
        cases = (
            (
                "nexo_comments_can_upload_media",
                "on storage.objects for insert to authenticated",
                "members upload own comment media",
            ),
            (
                "nexo_comments_can_view_media",
                "on storage.objects for select to authenticated",
                "members view permitted comment media",
            ),
            (
                "nexo_comments_can_delete_media",
                "on storage.objects for delete to authenticated",
                "authors delete own comment media",
            ),
        )
        for helper, policy_command, policy_name in cases:
            with self.subTest(helper=helper):
                self.assertIn(
                    f"create or replace function public.{helper}(", source
                )
                self.assertIn(f"grant execute on function public.{helper}(text) to authenticated;", source)
                self.assertIn(policy_command, source)
                self.assertIn(f'create policy "{policy_name}"', source)
                self.assertIn(f"public.{helper}(name)", source)

    def test_profile_album_helper_grants_and_storage_policy_linkage(self):
        source = compact(
            migration("20261203170106_nexo_profile_photo_albums.sql")
        )
        cases = (
            ("nexo_profile_albums_can_view_album", "uuid"),
            ("nexo_profile_albums_can_upload", "text"),
            ("nexo_profile_albums_can_view_media", "text"),
            ("nexo_profile_albums_can_delete_media", "text"),
        )
        for helper, argument in cases:
            with self.subTest(helper=helper):
                self.assertIn(
                    f"grant execute on function public.{helper}({argument}) to authenticated;",
                    source,
                )
                self.assertIn(f"create or replace function public.{helper}(", source)
                self.assertIn("security definer", source)
                self.assertIn("set search_path=''", source)

        self.assertIn("public.nexo_profile_albums_can_upload(name)", source)
        self.assertIn("public.nexo_profile_albums_can_view_media(name)", source)
        self.assertIn("public.nexo_profile_albums_can_delete_media(name)", source)

    def test_featured_item_replacement_still_calls_album_visibility_helper(self):
        replacement = compact(
            migration("20261203172856_nexo_profile_featured_order_by_fix.sql")
        )
        self.assertIn("create or replace function public.nexo_profile_featured_list", replacement)
        self.assertIn("public.nexo_profile_albums_can_view_album(a.id)", replacement)


    def test_conversation_member_policy_helper_is_policy_only_and_target_parameterized(self):
        source = compact(
            migration("20261202104816_nexo_broadcast_channels.sql")
        )
        match = re.search(
            r"create or replace function public\.nexo_messaging_can_view_conversation_member\(.*?\$function\$;",
            source,
            re.DOTALL,
        )
        self.assertIsNotNone(match)
        definition = match.group(0)
        self.assertIn("security definer", definition)
        self.assertIn("set search_path = ''", definition)
        self.assertIn("p_target_user_id", definition)
        self.assertIn("target_member.user_id = p_target_user_id", definition)
        self.assertNotIn("and p_target_user_id = auth.uid()", definition)
        self.assertIn(
            "grant execute on function public.nexo_messaging_can_view_conversation_member(uuid, uuid) to authenticated;",
            source,
        )
        self.assertIn(
            "using (public.nexo_messaging_can_view_conversation_member(conversation_id, user_id))",
            source,
        )

    def test_member_follow_list_profile_lock_gap_remains_explicit(self):
        follow_source = compact(
            migration("20261202085012_nexo_member_follow_list_view.sql")
        )
        match = re.search(
            r"create or replace function public\\.nexo_get_member_follow_list\\(.*?\\$function\\$;",
            follow_source,
            re.DOTALL,
        )
        self.assertIsNotNone(match)
        follow_definition = match.group(0)
        self.assertIn("security definer", follow_definition)
        self.assertIn("p_target_user_id", follow_definition)
        # Known source-level gap: keep visible until a forward-only correction
        # is replayed and accepted with synthetic locked/unlocked accounts.
        self.assertNotIn("nexo_profile_lock_blocks_view", follow_definition)

        lock_migration = compact(
            migration("20261204070906_nexo_profile_lock_privacy_enforcement.sql")
        )
        self.assertIn(
            "public.nexo_profile_lock_blocks_view(p_target_user_id, v_viewer_id)",
            lock_migration,
        )
        self.assertIn(
            "public.nexo_get_member_friends(uuid,integer,integer)",
            lock_migration,
        )
        self.assertNotIn(
            "public.nexo_get_member_follow_list(uuid,text,integer,integer)",
            lock_migration,
        )

    def test_legacy_feed_rpc_visibility_gap_is_explicit_and_remediation_gated(self):
        source = compact(
            migration("20261201120000_posts_foundation.sql")
        )
        match = re.search(
            r"create or replace function public\.nexo_posts_get_feed\(.*?\$\$;",
            source,
            re.DOTALL,
        )
        self.assertIsNotNone(match)
        definition = match.group(0)
        self.assertIn("security definer", definition)
        self.assertIn("grant execute on function public.nexo_posts_get_feed(integer,integer) to authenticated;", source)
        # This is a known source-level gap, deliberately asserted until the
        # unmatched foundation migration is reconciled and a forward fix is tested.
        self.assertNotIn("nexo_posts_can_view_post", definition)
        self.assertNotIn("user_blocks", definition)
        self.assertIn("profile lock", (ROOT / "docs" / "LEGACY_POST_FEED_RPC_REMEDIATION.md").read_text(encoding="utf-8").lower())
        self.assertIn("do not replay", (ROOT / "docs" / "LEGACY_POST_FEED_RPC_REMEDIATION.md").read_text(encoding="utf-8").lower())


if __name__ == "__main__":
    unittest.main()
