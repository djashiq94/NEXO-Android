from __future__ import annotations

import re
import unittest
from pathlib import Path


REPO_ROOT = Path(__file__).resolve().parents[1]
MIGRATION_PATH = (
    REPO_ROOT
    / "supabase"
    / "migrations"
    / "20261207090000_nexo_friend_request_group_invitation_push.sql"
)


def extract_handler(name: str) -> tuple[str, str]:
    sql = MIGRATION_PATH.read_text(encoding="utf-8")
    pattern = re.compile(
        r"create\s+or\s+replace\s+function\s+public\."
        + re.escape(name)
        + r"\s*\(\s*\)\s*returns\s+trigger\b"
        + r"(?P<header>.*?)as\s+\$function\$"
        + r"(?P<body>.*?)\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    matches = list(pattern.finditer(sql))
    if len(matches) != 1:
        raise AssertionError(
            f"Expected exactly one trigger handler for {name}; found {len(matches)}."
        )
    match = matches[0]
    return match.group(0).lower(), match.group("body").lower()


class FriendGroupPushMigrationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.sql = MIGRATION_PATH.read_text(encoding="utf-8").lower()
        cls.handlers = {
            name: extract_handler(name)
            for name in (
                "nexo_notifications_on_friend_request",
                "nexo_notifications_on_friend_request_accepted",
                "nexo_notifications_on_group_invitation",
            )
        }

    def assert_hardened_internal_handler(self, name: str) -> None:
        block, _body = self.handlers[name]
        self.assertIn("returns trigger", block)
        self.assertIn("language plpgsql", block)
        self.assertIn("security definer", block)
        self.assertRegex(block, r"set\s+search_path\s*=\s*''")
        self.assertRegex(
            self.sql,
            r"revoke\s+all\s+on\s+function\s+public\."
            + re.escape(name)
            + r"\s*\(\s*\)\s+from\s+public\s*,\s*anon\s*,\s*authenticated\s*;",
        )
        self.assertNotRegex(
            self.sql,
            r"grant\s+execute\s+on\s+function\s+public\."
            + re.escape(name)
            + r"\s*\(\s*\)",
        )

    def assert_writer_gates_push(self, name: str) -> str:
        body = self.handlers[name][1]
        writer = body.find("v_notification_id := public.nexo_notifications_record(")
        gate = body.find("if v_notification_id is not null then")
        enqueue = body.find("perform public.nexo_push_enqueue_to_active_devices(")
        self.assertGreaterEqual(writer, 0, f"{name} must use the central notification writer.")
        self.assertGreater(gate, writer, f"{name} must check the writer result before enqueue.")
        self.assertGreater(enqueue, gate, f"{name} must enqueue only after the accepted inbox event.")
        self.assertEqual(
            body.count("perform public.nexo_push_enqueue_to_active_devices("),
            1,
            f"{name} must have one push-enqueue call.",
        )
        return body

    def test_only_the_three_existing_inbox_handlers_are_replaced(self):
        names = re.findall(
            r"create\s+or\s+replace\s+function\s+public\.([a-z0-9_]+)\s*\(",
            self.sql,
        )
        self.assertEqual(
            sorted(names),
            [
                "nexo_notifications_on_friend_request",
                "nexo_notifications_on_friend_request_accepted",
                "nexo_notifications_on_group_invitation",
            ],
        )
        self.assertNotRegex(self.sql, r"\bcreate\s+trigger\b")

    def test_every_replacement_handler_is_internal_and_hardened(self):
        for name in self.handlers:
            with self.subTest(function=name):
                self.assert_hardened_internal_handler(name)

    def test_friend_request_checks_recipient_preference_and_pending_state(self):
        body = self.handlers["nexo_notifications_on_friend_request"][1]
        self.assertIn("if new.status <> 'pending' then", body)
        self.assertRegex(
            body,
            r"coalesce\(np\.friend_requests_enabled,\s*true\)\s+into\s+v_enabled",
        )
        self.assertIn("where np.user_id = new.receiver_id", body)
        self.assertIn("if not coalesce(v_enabled, true) then", body)

    def test_friend_request_push_is_gated_and_recipient_is_receiver(self):
        body = self.assert_writer_gates_push("nexo_notifications_on_friend_request")
        self.assertIn("new.receiver_id,", body)
        self.assertIn("'friend_request',", body)
        self.assertIn("'event_id', new.id::text", body)
        self.assertIn("'event_type', 'friend_request'", body)
        self.assertIn("'target_id', new.sender_id::text", body)
        self.assertIn("'target_type', 'profile'", body)

    def test_accepted_request_checks_original_sender_preference(self):
        body = self.handlers["nexo_notifications_on_friend_request_accepted"][1]
        self.assertIn("old.status = 'pending' and new.status = 'accepted'", body)
        self.assertIn("where np.user_id = new.sender_id", body)
        self.assertIn("coalesce(np.friend_requests_enabled, true)", body)
        self.assertIn("if coalesce(v_enabled, true) then", body)

    def test_accepted_request_push_uses_normalized_profile_route(self):
        body = self.assert_writer_gates_push(
            "nexo_notifications_on_friend_request_accepted"
        )
        self.assertIn("new.sender_id,", body)
        self.assertIn("'friend_request_accepted',", body)
        self.assertIn("'event_id', new.id::text", body)
        self.assertIn("'event_type', 'friend_request_accepted'", body)
        self.assertIn("'target_id', new.receiver_id::text", body)
        self.assertIn("'target_type', 'profile'", body)
        self.assertNotIn("'sender_id',", body)

    def test_group_invitation_checks_recipient_preference_and_pending_state(self):
        body = self.handlers["nexo_notifications_on_group_invitation"][1]
        self.assertIn("if new.status <> 'pending' then", body)
        self.assertRegex(
            body,
            r"coalesce\(np\.group_notifications_enabled,\s*true\)\s+into\s+v_enabled",
        )
        self.assertIn("where np.user_id = new.invited_user_id", body)
        self.assertIn("if not coalesce(v_enabled, true) then", body)

    def test_group_invitation_push_uses_conversation_route(self):
        body = self.assert_writer_gates_push(
            "nexo_notifications_on_group_invitation"
        )
        self.assertIn("new.invited_user_id,", body)
        self.assertIn("'group_invitation',", body)
        self.assertIn("'event_id', new.id::text", body)
        self.assertIn("'event_type', 'group_invitation'", body)
        self.assertIn("'target_id', new.conversation_id::text", body)
        self.assertIn("'target_type', 'conversation'", body)

    def test_group_title_is_loaded_from_the_invited_conversation(self):
        body = self.handlers["nexo_notifications_on_group_invitation"][1]
        self.assertRegex(
            body,
            r"select\s+c\.title\s+into\s+v_group_title\s+from\s+public\.conversations\s+c\s+where\s+c\.id\s*=\s*new\.conversation_id",
        )

    def test_only_the_two_legacy_push_triggers_are_removed(self):
        drops = re.findall(
            r"drop\s+trigger\s+if\s+exists\s+([a-z0-9_]+)\s+on\s+public\.([a-z0-9_]+)\s*;",
            self.sql,
        )
        self.assertEqual(
            sorted(drops),
            sorted(
                [
                    ("nexo_push_friend_request_insert", "friend_requests"),
                    ("nexo_push_group_invitation_insert", "group_invitations"),
                ]
            ),
        )
        self.assertNotIn("nexo_notifications_friend_request_insert", self.sql)
        self.assertNotIn("nexo_notifications_friend_request_accepted", [
            name for name, _table in drops
        ])
        self.assertNotIn("nexo_notifications_group_invitation_insert", [
            name for name, _table in drops
        ])
        self.assertNotIn("nexo_groups_invitation_realtime_trigger", self.sql)

    def test_migration_does_not_recreate_schema_or_add_duplicate_triggers(self):
        self.assertNotRegex(self.sql, r"\b(create|alter)\s+table\b")
        self.assertNotRegex(self.sql, r"\bcreate\s+trigger\b")
        self.assertEqual(self.sql.count("drop trigger if exists "), 2)


if __name__ == "__main__":
    unittest.main()
