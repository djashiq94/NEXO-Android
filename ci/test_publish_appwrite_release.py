#!/usr/bin/env python3
"""Offline regression tests for the Appwrite APK release publisher."""
from __future__ import annotations

import importlib.util
import tempfile
import unittest
from pathlib import Path

MODULE_PATH = Path(__file__).with_name("publish_appwrite_release.py")
SPEC = importlib.util.spec_from_file_location("publish_appwrite_release", MODULE_PATH)
assert SPEC and SPEC.loader
publisher = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(publisher)


class AppwriteReleasePublisherTests(unittest.TestCase):
    def test_collects_all_four_supported_abis_and_hashes(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename in ("nexo-arm64-v8a.apk", "nexo-armeabi-v7a.apk",
                             "nexo-x86.apk", "nexo-x86_64.apk"):
                (folder / filename).write_bytes(b"test-apk-" + filename.encode())
            variants = publisher.collect_apks(folder)
        self.assertEqual(
            [item["abi"] for item in variants],
            ["arm64-v8a", "armeabi-v7a", "x86", "x86_64"],
        )
        self.assertTrue(all(len(item["sha256"]) == 64 for item in variants))

    def test_missing_abi_fails_closed(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            (folder / "nexo-arm64-v8a.apk").write_bytes(b"x")
            with self.assertRaises(publisher.AppwriteError):
                publisher.collect_apks(folder)

    def test_rejects_zero_or_over_limit_apk(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename in publisher.ABI_FILES.values():
                (folder / filename[0]).write_bytes(b"")
            with self.assertRaises(publisher.AppwriteError):
                publisher.collect_apks(folder)

    def test_file_ids_are_valid_and_within_appwrite_limit(self):
        file_id = publisher._safe_file_id(
            2_026_122_000, "1234567890", "12", "arm64"
        )
        self.assertLessEqual(len(file_id), 36)
        self.assertRegex(file_id, r"^[A-Za-z0-9][A-Za-z0-9._-]{0,35}$")

    def test_manifest_contains_four_abi_urls_and_integrity_fields(self):
        variants = [
            {
                "abi": abi,
                "sha256": "a" * 64,
                "size_bytes": 1234,
                "file_id": f"file-{index}",
            }
            for index, abi in enumerate(("arm64-v8a", "armeabi-v7a", "x86", "x86_64"))
        ]
        manifest = publisher.build_manifest(
            variants,
            endpoint=publisher.DEFAULT_ENDPOINT,
            project_id=publisher.DEFAULT_PROJECT_ID,
            version_code=123,
            version_name="0.2.4-test",
            build_sha="b" * 40,
            build_number=8,
            release_notes="Unit-test release",
            published_at="2026-12-20T00:00:00Z",
        )
        self.assertEqual(manifest["package_name"], "com.nexo.community")
        self.assertEqual(len(manifest["apk_variants"]), 4)
        self.assertEqual(manifest["apk_url"], manifest["apk_variants"][0]["apk_url"])
        self.assertIn("/storage/buckets/nexo_assets/files/file-0/download", manifest["apk_url"])
        self.assertEqual(manifest["apk_sha256"], "a" * 64)
        self.assertEqual(manifest["storage_provider"], "appwrite")

    def test_row_manifest_accepts_current_and_nested_data_envelopes(self):
        expected = {"version_code": 55, "build_sha": "c" * 40, "apk_variants": []}
        self.assertEqual(
            publisher.row_manifest({"manifest_json": __import__("json").dumps(expected)}),
            expected,
        )
        self.assertEqual(
            publisher.row_manifest({"data": {"manifest_json": __import__("json").dumps(expected)}}),
            expected,
        )

    def test_row_manifest_rejects_malformed_json(self):
        with self.assertRaises(publisher.AppwriteError):
            publisher.row_manifest({"manifest_json": "{broken"})

    def test_cleanup_only_selects_old_release_apks(self):
        files = [
            {"$id": "old-one", "name": "nexo-release-100-run-arm64.apk"},
            {"$id": "current", "name": "nexo-release-101-run-arm64.apk"},
            {"$id": "backup", "name": "database-backup-2026-12-20.sql.gz"},
            {"$id": "unrelated", "name": "profile-photo.jpg"},
            {"name": "nexo-release-invalid.apk"},
        ]
        self.assertEqual(
            publisher.old_release_file_ids(files, {"current"}),
            ["old-one"],
        )

    def test_multipart_permissions_are_added_only_to_first_chunk(self):
        first = publisher._multipart(
            boundary="test-boundary",
            file_id="release-id",
            filename="nexo-release.apk",
            chunk=b"first",
            first_chunk=True,
        )
        next_chunk = publisher._multipart(
            boundary="test-boundary",
            file_id="release-id",
            filename="nexo-release.apk",
            chunk=b"next",
            first_chunk=False,
        )
        self.assertIn(b'name="fileId"', first)
        self.assertIn(b'name="permissions[]"', first)
        self.assertNotIn(b'name="permissions[]"', next_chunk)
        self.assertIn(b"first", first)
        self.assertIn(b"next", next_chunk)

    def test_upload_size_limit_is_less_than_or_equal_to_bucket_cap(self):
        self.assertEqual(publisher.MAX_FILE_BYTES, 50_000_000)
        self.assertEqual(publisher.CHUNK_BYTES, 5 * 1024 * 1024)
        self.assertLess(publisher.CHUNK_BYTES, publisher.MAX_FILE_BYTES)


if __name__ == "__main__":
    unittest.main(verbosity=2)
