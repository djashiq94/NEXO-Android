from __future__ import annotations

import contextlib
import io
import unittest
from pathlib import Path

from test_friend_group_push_postgres import (
    ASSERTIONS,
    INTEGER_WRITER_SOURCE,
    PUSH_HELPER_SOURCE,
    WRITER_SOURCE,
    extract_function,
    validate_database_url,
)


VALID_LOCAL_URL = (
    "postgresql://postgres:postgres@127.0.0.1:5432/nexo_friend_group_test"
)


class FriendGroupPostgresRunnerGuardTests(unittest.TestCase):
    def test_exact_loopback_test_database_is_accepted(self) -> None:
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            validate_database_url(VALID_LOCAL_URL)
        self.assertIn("loopback PostgreSQL target validated", output.getvalue())

    def test_hosted_supabase_database_is_rejected(self) -> None:
        with self.assertRaises(SystemExit):
            validate_database_url(
                "postgresql://postgres:secret@db.example.supabase.co:5432/postgres"
            )

    def test_connected_production_project_reference_is_rejected_even_on_loopback(self) -> None:
        with self.assertRaises(SystemExit):
            validate_database_url(
                VALID_LOCAL_URL + "?application_name=ruerfdxpbywfyqtgzopi"
            )

    def test_non_test_database_name_is_rejected(self) -> None:
        with self.assertRaises(SystemExit):
            validate_database_url(
                "postgresql://postgres:postgres@127.0.0.1:5432/postgres"
            )

    def test_non_loopback_host_is_rejected(self) -> None:
        for hostname in ("10.0.0.2", "localhost.example", "db.internal"):
            with self.subTest(hostname=hostname):
                value = VALID_LOCAL_URL.replace("127.0.0.1", hostname)
                with self.assertRaises(SystemExit):
                    validate_database_url(value)

    def test_supabase_native_stack_default_port_is_accepted(self) -> None:
        url = VALID_LOCAL_URL.replace(":5432/", ":54322/")
        validate_database_url(url)

    def test_supabase_native_stack_automatic_port_is_accepted(self) -> None:
        for port in (20000, 24567, 32767):
            with self.subTest(port=port):
                url = VALID_LOCAL_URL.replace(":5432/", f":{port}/")
                validate_database_url(url)

    def test_nonstandard_port_is_rejected(self) -> None:
        for port in (6543, 19999, 32768, 54323):
            with self.subTest(port=port):
                url = VALID_LOCAL_URL.replace(":5432/", f":{port}/")
                with self.assertRaises(SystemExit):
                    validate_database_url(url)

    def test_non_postgres_user_is_rejected(self) -> None:
        with self.assertRaises(SystemExit):
            validate_database_url(VALID_LOCAL_URL.replace("postgres:postgres@", "tester:pass@"))

    def test_connection_options_and_fragments_are_rejected(self) -> None:
        for suffix in ("?sslmode=require", "#production"):
            with self.subTest(suffix=suffix):
                with self.assertRaises(SystemExit):
                    validate_database_url(VALID_LOCAL_URL + suffix)

    def test_malformed_authority_is_rejected_without_traceback(self) -> None:
        for value in (
            "postgresql://postgres:postgres@[::1/nexo_friend_group_test",
            "postgresql://postgres:postgres@127.0.0.1:invalid/nexo_friend_group_test",
        ):
            with self.subTest(value=value), self.assertRaises(SystemExit):
                validate_database_url(value)


class NativeRunnerFeatureFlagTests(unittest.TestCase):
    def test_native_stack_uses_the_documented_experimental_flag(self) -> None:
        runner = (
            Path(__file__).resolve().parent
            / "run_friend_group_push_native_postgres.sh"
        ).read_text(encoding="utf-8")
        self.assertIn("SUPABASE_EXPERIMENTAL_STACK=1", runner)
        self.assertNotIn("SUPABASE_EXPERIMENTAL_STACK_ENABLED", runner)


class FriendGroupPostgresRuntimeAssertionSourceTests(unittest.TestCase):
    def test_repeated_accepted_status_update_is_covered(self) -> None:
        assertions = ASSERTIONS.read_text(encoding="utf-8").lower()
        self.assertRegex(
            assertions,
            r"update\s+public\.friend_requests\s+"
            r"set\s+status\s*=\s*'accepted'\s+"
            r"where\s+id\s*=\s*v_acceptance_request\s*;",
        )
        self.assertIn(
            "repeated accepted status update must not increment inbox event_count",
            assertions,
        )
        self.assertIn(
            "repeated accepted status update must not duplicate push",
            assertions,
        )


class FriendGroupPostgresSourceExtractionTests(unittest.TestCase):
    def test_extracts_the_live_notification_writer_body(self) -> None:
        function_sql = extract_function(
            WRITER_SOURCE,
            "nexo_notifications_record",
            "p_priority smallint",
        ).lower()
        self.assertIn("public.user_blocks", function_sql)
        self.assertIn("account_status = 'active'", function_sql)
        self.assertIn("on conflict (recipient_id, group_key)", function_sql)

    def test_extracts_the_integer_compatibility_overload(self) -> None:
        function_sql = extract_function(
            INTEGER_WRITER_SOURCE,
            "nexo_notifications_record",
            "p_priority integer",
        ).lower()
        self.assertIn("coalesce(p_priority, 1)::smallint", function_sql)

    def test_extracts_the_real_active_device_enqueue_helper(self) -> None:
        function_sql = extract_function(
            PUSH_HELPER_SOURCE,
            "nexo_push_enqueue_to_active_devices",
            "p_payload jsonb",
        ).lower()
        self.assertIn("from public.user_devices d", function_sql)
        self.assertIn("d.is_active = true", function_sql)
        self.assertIn("on conflict do nothing", function_sql)
        self.assertIn("from vault.decrypted_secrets", function_sql)
        self.assertIn("net.http_post", function_sql)


if __name__ == "__main__":
    unittest.main(verbosity=2)
