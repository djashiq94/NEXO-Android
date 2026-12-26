from __future__ import annotations

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PREFLIGHT = ROOT / "ci/postgres/native_supabase_platform_preflight.sql"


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
            "publication: supabase_realtime",
            "schema: vault",
            "relation: vault.decrypted_secrets",
            "extension: pg_net",
            "extension: supabase_vault",
            "PostgREST pre-request setting",
        ):
            with self.subTest(probe=probe):
                self.assertIn(probe, self.source)

    def test_report_exposes_boolean_availability_without_mutating_objects(self):
        self.assertIn("SELECT probe, available, evidence", self.source)
        self.assertIn("ORDER BY probe", self.source)
        self.assertIn("to_regclass(", self.lower)
        self.assertIn("to_regprocedure(", self.lower)


if __name__ == "__main__":
    unittest.main(verbosity=2)
