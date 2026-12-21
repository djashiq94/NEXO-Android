from __future__ import annotations

import re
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
        self.assertIn('if [[ "$stack_attempted" == "1" ]]', self.lower)

    def test_runner_refuses_root_without_explicit_native_user(self):
        self.assertIn('if [[ "$(id -u)" == "0" ]]', self.source)
        self.assertIn("printenv supabase_native_postgres_user", self.lower)

    def test_strict_url_validator_runs_before_any_database_creation(self):
        self.assertIn("python3 ci/validate_native_stack_database_url.py", self.lower)
        self.assertIn("python3 ci/test_validate_native_stack_database_url.py", self.lower)
        self.assertLess(
            self.lower.index("python3 ci/validate_native_stack_database_url.py"),
            self.lower.index("create_test_db nexo_friend_group_test"),
        )

    def test_only_expected_disposable_databases_are_created(self):
        calls = re.findall(
            r"^\s*create_test_db\s+([a-z0-9_]+)\s*$",
            self.lower,
            re.MULTILINE,
        )
        self.assertEqual(
            calls,
            ["nexo_friend_group_test", "nexo_legacy_feed_test"],
            "The runner may create only the two named disposable databases.",
        )
        self.assertRegex(
            self.lower,
            r'case "\$name" in\s+nexo_friend_group_test\|nexo_legacy_feed_test\)',
        )
        self.assertNotRegex(self.lower, r"\bdrop\s+database\b")

    def test_cleanup_is_armed_before_stack_start_and_preserves_failed_cleanup_state(self):
        attempted = self.lower.index("stack_attempted=1")
        start = self.lower.index('"$supabase_cli" stack start')
        self.assertLess(attempted, start)
        cleanup_success = self.lower.index('if [[ "$destroyed" == "1" ]]')
        remove_workdir = self.lower.index('rm -rf -- "$stack_project_dir"', cleanup_success)
        cleanup_failure = self.lower.index("warning: local stack cleanup was not confirmed")
        self.assertLess(cleanup_success, remove_workdir)
        self.assertLess(remove_workdir, cleanup_failure)
        self.assertIn("retry with:", self.lower)

    def test_acceptance_suites_receive_only_their_named_test_database_urls(self):
        friend_create = self.lower.index("create_test_db nexo_friend_group_test")
        legacy_create = self.lower.index("create_test_db nexo_legacy_feed_test")
        friend_export = self.lower.index(
            "export nexo_friend_group_test_database_url="
        )
        legacy_export = self.lower.index(
            "export nexo_legacy_feed_test_database_url="
        )
        friend_suite = self.lower.index(
            "python3 ci/test_friend_group_push_postgres.py"
        )
        legacy_suite = self.lower.index(
            "python3 ci/test_legacy_feed_privacy_postgres.py"
        )
        self.assertLess(friend_create, friend_export)
        self.assertLess(legacy_create, legacy_export)
        self.assertLess(friend_export, friend_suite)
        self.assertLess(legacy_export, legacy_suite)
        self.assertIn(
            'database_env = "nexo_friend_group_test_database_url"',
            (ROOT / "ci/test_friend_group_push_postgres.py").read_text(
                encoding="utf-8"
            ).lower(),
        )
        self.assertIn(
            'database_env = "nexo_legacy_feed_test_database_url"',
            (ROOT / "ci/test_legacy_feed_privacy_postgres.py").read_text(
                encoding="utf-8"
            ).lower(),
        )

    def test_both_postgres_suites_are_invoked(self):
        self.assertIn("python3 ci/test_friend_group_push_postgres.py", self.lower)
        self.assertIn("python3 ci/test_legacy_feed_privacy_postgres.py", self.lower)

    def test_no_linked_or_production_migration_command_exists(self):
        for forbidden in (
            "supabase db push",
            "migration repair",
            "db reset --linked",
            "migration up --linked",
        ):
            with self.subTest(forbidden=forbidden):
                self.assertNotIn(forbidden, self.lower)


if __name__ == "__main__":
    unittest.main(verbosity=2)
