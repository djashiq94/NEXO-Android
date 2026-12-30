from __future__ import annotations

import re
import unittest
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[1]
SQL_PATH = REPO_ROOT / "supabase" / "tests" / "security_invariants.sql"


class SecurityInvariantSqlStructureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = SQL_PATH.read_text(encoding="utf-8")
        cls.lines = cls.sql.splitlines()

    def test_single_transaction_two_do_blocks_and_rollback(self):
        self.assertEqual(sum(line == "begin;" for line in self.lines), 1)
        self.assertEqual(sum(line == "do " + chr(36) * 2 for line in self.lines), 2)
        self.assertEqual(sum(line == chr(36) * 2 + ";" for line in self.lines), 2)
        self.assertEqual(sum(line == "rollback;" for line in self.lines), 1)
        self.assertEqual(self.lines[0], "-- NEXO security integration invariants.")
        self.assertEqual(self.lines[-1], "rollback;")

    def test_no_leftover_replacement_tokens_or_text_after_rollback(self):
        self.assertNotIn("$needle$", self.sql)
        rollback_index = self.lines.index("rollback;")
        self.assertEqual(
            [line for line in self.lines[rollback_index + 1:] if line.strip()],
            [],
            "Unexpected SQL text appears after the transaction rollback.",
        )

    def test_news_feed_rpc_and_table_privacy_contracts_are_present(self):
        expected = (
            "public.nexo_posts_get_feed_cursor(text,integer,double precision,integer,integer,timestamptz,uuid,timestamptz)",
            "public.nexo_posts_get_feed(integer,integer)",
            "public.nexo_posts_add_comment(uuid,text)",
            "public.nexo_posts_toggle_reaction(uuid,text)",
            "viewer_profile.account_status = ''active''",
            "nexo_posts_can_view_post(p.id)",
            "nexo_posts_can_view_post(p_post_id)",
            "feed_post_feedback",
            "feed_member_snoozes",
            "nexo_profile_lock_blocks_view",
            "has_table_privilege('authenticated'",
            "has_table_privilege('anon'",
            "News Feed table",
        )
        for value in expected:
            with self.subTest(value=value):
                self.assertIn(value, self.sql)

    def test_social_notification_contracts_are_present_once(self):
        expected = (
            "nexo_notifications_on_friend_request()",
            "nexo_notifications_on_friend_request_accepted()",
            "nexo_notifications_on_group_invitation()",
            "nexo_notifications_on_mention()",
            "nexo_notifications_daily_birthdays()",
            "nexo_notifications_on_post_reaction()",
            "nexo_notifications_on_post_comment()",
        )
        for function_name in expected:
            with self.subTest(function=function_name):
                self.assertEqual(self.sql.count(function_name), 1)

    def test_legacy_push_trigger_and_writer_privacy_assertions_remain(self):
        expected = (
            "nexo_push_friend_request_insert",
            "nexo_push_group_invitation_insert",
            "uq_nexo_push_event_device",
            "nexo_push_on_friend_request()",
            "nexo_push_on_group_invitation()",
            "nexo_notifications_record(uuid,uuid,text,text,integer,text,text,text,uuid,text)",
        )
        for value in expected:
            with self.subTest(value=value):
                self.assertIn(value, self.sql)

    def test_profile_lock_helper_requires_internal_execution(self):
        grant_start = self.sql.index(
            "-- Profile-lock visibility helper is internal; caller-supplied viewer IDs must not be a client RPC."
        )
        caller_start = self.sql.index(
            "-- Its current callers must retain owner-context execution after the client grant is removed.",
            grant_start,
        )
        grant_block = self.sql[grant_start:caller_start]
        helper_signature = "'public.nexo_profile_lock_blocks_view(uuid,uuid)'"

        expected_grant_check = """if has_function_privilege(
        'authenticated',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) or has_function_privilege(
        'anon',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) or not has_function_privilege(
        'service_role',
        'public.nexo_profile_lock_blocks_view(uuid,uuid)',
        'EXECUTE'
    ) then"""
        self.assertEqual(grant_block.count(helper_signature), 3)
        self.assertIn(expected_grant_check, grant_block)

    def test_profile_lock_helper_internal_caller_inventory_and_owner(self):
        caller_start = self.sql.index(
            "-- Its current callers must retain owner-context execution after the client grant is removed."
        )
        next_section = self.sql.index(
            "-- Internal security hooks and trigger functions must not be exposed as client RPCs.",
            caller_start,
        )
        caller_block = self.sql[caller_start:next_section]
        expected_callers = (
            "public.nexo_can_view_member_profile_media(text)",
            "public.nexo_get_member_friends(uuid,integer,integer)",
            "public.nexo_get_member_profile(uuid)",
            "private.nexo_posts_can_view_post_for_viewer(uuid,uuid)",
            "public.nexo_posts_get_member_profile(uuid,integer,integer)",
            "public.nexo_posts_get_member_reels(uuid,integer,integer)",
            "public.nexo_profile_albums_can_view_album(uuid)",
            "public.nexo_profile_pinned_post_get(uuid)",
        )
        actual_callers = tuple(
            re.findall(r"'((?:public|private)\.[a-z0-9_]+\([^']*\))'::regprocedure", caller_block)
        )

        self.assertEqual(actual_callers, expected_callers)
        self.assertIn("and p.prosecdef", caller_block)
        self.assertIn("and pg_get_userbyid(p.proowner) = 'postgres'", caller_block)
        self.assertIn(
            "position('nexo_profile_lock_blocks_view' in pg_get_functiondef(p.oid)) > 0;",
            caller_block,
        )
        self.assertIn("if v_policy_count <> 8 then", caller_block)


if __name__ == "__main__":
    unittest.main()
