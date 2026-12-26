from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PREFLIGHT = ROOT / "ci/postgres/native_supabase_platform_preflight.sql"
RUNNER = ROOT / "ci/run_isolated_database_validation_native_postgres.sh"
WORKFLOW = ROOT / ".github/workflows/isolated-database-validation.yml"


class NativeSupabasePlatformPreflightTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.source = PREFLIGHT.read_text(encoding="utf-8")
        cls.lower = cls.source.lower()

    def test_probe_is_read_only_catalog_inspection(self):
        self.assertRegex(self.lower, r"^-- read-only catalog probe")
        self.assertIn("from pg_catalog.pg_roles", self.lower)
        self.assertIn("from pg_catalog.pg_namespace", self.lower)
        self.assertIn("from pg_catalog.pg_extension", self.lower)
        self.assertNotRegex(self.lower, r"\b(create|alter|drop|insert|update|delete|truncate|grant|revoke)\s+")
        self.assertNotIn("supabase_migrations.schema_migrations", self.lower)

    def test_auth_contract_is_explicit(self):
        for probe in (
            "role: anon",
            "role: authenticated",
            "role: service_role",
            "role: authenticator",
            "relation: auth.users",
            "function: auth.uid()",
            "function: auth.jwt()",
            "function: auth.role()",
            "relation: auth.mfa_factors",
            "relation: auth.sessions",
        ):
            with self.subTest(probe=probe):
                self.assertIn(probe, self.source)

    def test_storage_realtime_vault_and_postgrest_contract_is_explicit(self):
        for probe in (
            "relation: storage.objects",
            "relation: storage.buckets",
            "function: storage.foldername(text)",
            "schema: realtime",
            "schema: cron",
            "relation: cron.job",
            "function: cron.schedule",
            "schema: net",
            "function: net.http_post",
            "publication: supabase_realtime",
            "schema: vault",
            "relation: vault.decrypted_secrets",
            "extension: pg_net",
            "extension: pg_cron",
            "extension: supabase_vault",
            "PostgREST pre-request setting",
            "authenticator role pgrst.db_pre_request config",
        ):
            with self.subTest(probe=probe):
                self.assertIn(probe, self.source)

    def test_preflight_is_wired_after_loopback_validation_and_before_database_creation(self):
        runner = RUNNER.read_text(encoding="utf-8").lower()
        self.assertIn("python3 ci/test_native_supabase_platform_preflight.py", runner)
        self.assertIn("--file ci/postgres/native_supabase_platform_preflight.sql", runner)
        self.assertLess(runner.index("validate_native_stack_database_url.py \"$admin_url\""), runner.index("--file ci/postgres/native_supabase_platform_preflight.sql"))
        self.assertLess(runner.index("--file ci/postgres/native_supabase_platform_preflight.sql"), runner.index("create_test_db nexo_friend_group_test"))
        workflow = WORKFLOW.read_text(encoding="utf-8").lower()
        self.assertIn("ci/test_native_supabase_platform_preflight.py", workflow)
        self.assertIn("--file ci/postgres/native_supabase_platform_preflight.sql", workflow)

    def test_report_exposes_boolean_availability_without_mutating_objects(self):
        self.assertIn("SELECT probe, available, evidence", self.source)
        self.assertIn("ORDER BY probe", self.source)
        self.assertIn("to_regclass(", self.lower)
        self.assertIn("to_regprocedure(", self.lower)


if __name__ == "__main__":
    unittest.main(verbosity=2)
