from __future__ import annotations

import unittest

from validate_native_stack_database_url import validated_base_url

VALID = "postgresql://postgres:postgres@127.0.0.1:54322/postgres"


class NativeStackDatabaseUrlTests(unittest.TestCase):
    def test_valid_default_native_port_is_normalized(self):
        self.assertEqual(
            validated_base_url(VALID),
            "postgresql://postgres:postgres@127.0.0.1:54322",
        )

    def test_valid_dynamic_native_port_is_allowed(self):
        self.assertEqual(
            validated_base_url(VALID.replace(":54322/", ":24567/")),
            "postgresql://postgres:postgres@127.0.0.1:24567",
        )

    def test_malformed_authority_and_port_are_rejected(self):
        values = (
            "postgresql://postgres:postgres@[::1/postgres",
            "postgresql://postgres:postgres@127.0.0.1:invalid/postgres",
        )
        for value in values:
            with self.subTest(value=value), self.assertRaises(SystemExit):
                validated_base_url(value)

    def test_remote_and_non_loopback_hosts_are_rejected(self):
        values = (
            VALID.replace("127.0.0.1", "db.example.supabase.co"),
            VALID.replace("127.0.0.1", "localhost"),
            VALID.replace("127.0.0.1", "10.0.0.2"),
            VALID.replace("127.0.0.1", "::1"),
        )
        for value in values:
            with self.subTest(value=value), self.assertRaises(SystemExit):
                validated_base_url(value)

    def test_wrong_scheme_user_database_and_ports_are_rejected(self):
        values = (
            VALID.replace("postgresql://", "https://"),
            VALID.replace("postgres:postgres@", "tester:secret@"),
            VALID.replace("/postgres", "/nexo_friend_group_test"),
            VALID.replace(":54322/", ":5432/"),
            VALID.replace(":54322/", ":32768/"),
        )
        for value in values:
            with self.subTest(value=value), self.assertRaises(SystemExit):
                validated_base_url(value)

    def test_query_fragment_and_production_reference_are_rejected(self):
        values = (
            VALID + "?sslmode=require",
            VALID + "#production",
            VALID + "?application_name=jkulhszqwgfuyqnqhnes",
        )
        for value in values:
            with self.subTest(value=value), self.assertRaises(SystemExit):
                validated_base_url(value)


if __name__ == "__main__":
    unittest.main(verbosity=2)
