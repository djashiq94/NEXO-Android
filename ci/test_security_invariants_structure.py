from __future__ import annotations

import unittest
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[1]
SQL_PATH = REPO_ROOT / "supabase" / "tests" / "security_invariants.sql"


class SecurityInvariantSqlStructureTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.sql = SQL_PATH.read_text(encoding="utf-8")
        cls.lines = cls.sql.splitlines()

    def test_single_transaction_do_block_and_rollback(self):
        self.assertEqual(sum(line == "begin;" for line in self.lines), 1)
        self.assertEqual(sum(line == "do $$" for line in self.lines), 1)
        self.assertEqual(sum(line == "$$;" for line in self.lines), 1)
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
        authenticated_check = (
            "if has_function_privilege(\n"
            "        'authenticated',\n"
            "        'public.nexo_profile_lock_blocks_view(uuid,uuid)',\n"
            "        'EXECUTE'\n"
            "    )"
        )
        service_role_check = (
            "or not has_function_privilege(\n"
            "        'service_role',\n"
            "        'public.nexo_profile_lock_blocks_view(uuid,uuid)',\n"
            "        'EXECUTE'\n"
            "    )"
        )
        self.assertIn(authenticated_check, self.sql)
        self.assertIn(service_role_check, self.sql)
        self.assertIn("v_policy_count <> 8", self.sql)


if __name__ == "__main__":
    unittest.main()
