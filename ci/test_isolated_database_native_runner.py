from __future__ import annotations
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RUNNER = ROOT / "ci/run_isolated_database_validation_native_postgres.sh"

class IsolatedNativeRunnerSafetyTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = RUNNER.read_text(encoding="utf-8")
        cls.lower = cls.source.lower()

    def test_stack_is_native_and_disposable(self):
        self.assertIn("--runtime native", self.source)
        self.assertIn("mktemp -d /tmp/nexo-db-validation.", self.source)
        self.assertIn("trap cleanup exit", self.lower)

    def test_cleanup_destroys_stack_after_success_or_failure(self):
        self.assertIn('"$supabase_cli" stack destroy', self.lower)
        self.assertIn("trap cleanup exit", self.lower)
        self.assertIn("if [[ \"$stack_attempted\" == \"1\" ]]", self.lower)

    def test_runner_refuses_root_without_explicit_native_user(self):
        self.assertIn('if [[ "$(id -u)" == "0" ]]', self.source)
        self.assertIn("printenv supabase_native_postgres_user", self.lower)

    def test_local_endpoint_is_checked_before_database_creation(self):
        self.assertIn("127.0.0.1", self.source)
        self.assertIn("ruerfdxpbywfyqtgzopi", self.source)
        self.assertIn("safety stop: native stack did not return an approved loopback endpoint", self.lower)
        self.assertLess(self.lower.index("safety stop: native stack did not return"), self.lower.index("create_test_db nexo_friend_group_test"))

    def test_only_expected_disposable_databases_are_created(self):
        self.assertIn("create_test_db nexo_friend_group_test", self.lower)
        self.assertIn("create_test_db nexo_legacy_feed_test", self.lower)
        self.assertIn("nexo_friend_group_test", self.lower)
        self.assertIn("nexo_legacy_feed_test", self.lower)

    def test_both_postgres_suites_are_invoked(self):
        self.assertIn("python3 ci/test_friend_group_push_postgres.py", self.lower)
        self.assertIn("python3 ci/test_legacy_feed_privacy_postgres.py", self.lower)

    def test_no_linked_or_production_migration_command_exists(self):
        for forbidden in ("supabase db push", "migration repair", "db reset --linked", "migration up --linked"):
            with self.subTest(forbidden=forbidden):
                self.assertNotIn(forbidden, self.lower)

if __name__ == "__main__":
    unittest.main(verbosity=2)
