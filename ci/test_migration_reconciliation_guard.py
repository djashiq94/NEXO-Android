from __future__ import annotations

import csv
import tempfile
import unittest
from pathlib import Path

from migration_reconciliation_guard import validate_inventory


REPO_ROOT = Path(__file__).resolve().parents[1]
HEADERS = (
    "local_file",
    "live_version",
    "live_name",
    "version_and_name_exact",
    "notes",
)


class MigrationReconciliationGuardTests(unittest.TestCase):
    def run_fixture(self, filenames, rows):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            migrations = root / "supabase" / "migrations"
            docs = root / "docs"
            migrations.mkdir(parents=True)
            docs.mkdir()
            for filename in filenames:
                (migrations / filename).write_text("-- fixture\n", encoding="utf-8")
            with (docs / "MIGRATION_RECONCILIATION.csv").open(
                "w", encoding="utf-8", newline=""
            ) as handle:
                writer = csv.writer(handle)
                writer.writerow(HEADERS)
                writer.writerows(rows)
            return validate_inventory(root)

    def test_checked_in_report_matches_current_repository(self):
        if not (REPO_ROOT / "supabase" / "migrations").is_dir():
            self.skipTest("test is running outside a full repository checkout")
        summary = validate_inventory(REPO_ROOT)
        self.assertGreater(summary["tracked_files"], 0)
        self.assertEqual(summary["tracked_files"], summary["csv_file_rows"])

    def test_valid_exact_unmapped_and_live_only_rows(self):
        summary = self.run_fixture(
            [
                "20261201000000_alpha.sql",
                "20261202000000_beta.sql",
                "20261203000000_unmapped.sql",
            ],
            [
                ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", "exact"],
                ["20261202000000_beta.sql", "20261202000000", "beta", "yes", "exact"],
                ["20261203000000_unmapped.sql", "", "", "no", "not in ledger"],
                ["", "20261204000000", "legacy_only", "no", "live only"],
            ],
        )
        self.assertEqual(
            summary,
            {
                "tracked_files": 3,
                "csv_file_rows": 3,
                "mapped": 2,
                "exact": 2,
                "version_name_mismatches": 0,
                "unmapped_tracked": 1,
                "live_only_rows": 1,
            },
        )

    def test_rejects_missing_tracked_file_row(self):
        with self.assertRaisesRegex(ValueError, "missing from CSV"):
            self.run_fixture(
                ["20261201000000_alpha.sql", "20261202000000_beta.sql"],
                [["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""]],
            )

    def test_rejects_duplicate_local_file_rows(self):
        row = ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""]
        with self.assertRaisesRegex(ValueError, "repeats local_file"):
            self.run_fixture(["20261201000000_alpha.sql"], [row, row])

    def test_accepts_explicit_mapped_filename_version_drift(self):
        summary = self.run_fixture(
            ["20261201000000_alpha.sql"],
            [["20261201000000_alpha.sql", "20261202000000", "alpha", "no", "explicit drift"]],
        )
        self.assertEqual(summary["mapped"], 1)
        self.assertEqual(summary["exact"], 0)
        self.assertEqual(summary["version_name_mismatches"], 1)

    def test_rejects_duplicate_filename_timestamp_prefix(self):
        with self.assertRaisesRegex(ValueError, "duplicate migration filename prefix"):
            self.run_fixture(
                ["20261201000000_alpha.sql", "20261201000000_pending.sql"],
                [
                    ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""],
                    ["20261201000000_pending.sql", "", "", "no", "held"],
                ],
            )

    def test_rejects_no_flag_for_exact_mapping(self):
        with self.assertRaisesRegex(ValueError, "expected 'yes'"):
            self.run_fixture(
                ["20261201000000_alpha.sql"],
                [["20261201000000_alpha.sql", "20261201000000", "alpha", "no", ""]],
            )

    def test_rejects_partial_live_mapping(self):
        with self.assertRaisesRegex(ValueError, "both live_version and live_name"):
            self.run_fixture(
                ["20261201000000_alpha.sql"],
                [["20261201000000_alpha.sql", "", "alpha", "no", ""]],
            )

    def test_rejects_live_only_row_without_identity(self):
        with self.assertRaisesRegex(ValueError, "must identify a live-only migration"):
            self.run_fixture(
                ["20261201000000_alpha.sql"],
                [
                    ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""],
                    ["", "", "", "no", "missing identity"],
                ],
            )

    def test_rejects_malformed_tracked_filename(self):
        with self.assertRaisesRegex(ValueError, "filename is malformed"):
            self.run_fixture(
                ["not_a_migration.sql"],
                [["not_a_migration.sql", "", "", "no", ""]],
            )

    def test_rejects_untracked_csv_filename(self):
        with self.assertRaisesRegex(ValueError, "untracked SQL file"):
            self.run_fixture(
                ["20261201000000_alpha.sql"],
                [
                    ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""],
                    ["20261202000000_ghost.sql", "20261202000000", "ghost", "yes", ""],
                ],
            )

    def test_rejects_repeated_live_migration_version(self):
        with self.assertRaisesRegex(ValueError, "repeats live migration version"):
            self.run_fixture(
                ["20261201000000_alpha.sql", "20261202000000_beta.sql"],
                [
                    ["20261201000000_alpha.sql", "20261201000000", "alpha", "yes", ""],
                    ["20261202000000_beta.sql", "20261201000000", "beta", "no", ""],
                ],
            )

    def test_rejects_header_drift(self):
        with tempfile.TemporaryDirectory() as temp_dir:
            root = Path(temp_dir)
            migrations = root / "supabase" / "migrations"
            docs = root / "docs"
            migrations.mkdir(parents=True)
            docs.mkdir()
            (migrations / "20261201000000_alpha.sql").write_text(
                "-- fixture\n", encoding="utf-8"
            )
            (docs / "MIGRATION_RECONCILIATION.csv").write_text(
                "local_file,live_version,live_name,exact,notes\n"
                "20261201000000_alpha.sql,20261201000000,alpha,yes,exact\n",
                encoding="utf-8",
            )
            with self.assertRaisesRegex(ValueError, "CSV header must be exactly"):
                validate_inventory(root)


if __name__ == "__main__":
    unittest.main()
