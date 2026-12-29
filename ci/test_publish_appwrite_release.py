#!/usr/bin/env python3
"""Offline regression tests for the Appwrite APK release publisher."""
from __future__ import annotations

import importlib.util
import json
import os
import tempfile
import unittest
from argparse import Namespace
from unittest.mock import patch
from pathlib import Path

MODULE_PATH = Path(__file__).with_name("publish_appwrite_release.py")
SPEC = importlib.util.spec_from_file_location("publish_appwrite_release", MODULE_PATH)
assert SPEC and SPEC.loader
publisher = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(publisher)


class AppwriteReleasePublisherTests(unittest.TestCase):
    def test_collects_all_four_abi_apks_and_hashes(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename, _ in publisher.ABI_FILES.values():
                (folder / filename).write_bytes(b"test-apk-" + filename.encode())
            variants = publisher.collect_apks(folder)
        self.assertEqual([item["abi"] for item in variants], list(publisher.ABI_FILES))
        self.assertEqual(len(variants), 4)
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

    def test_rejects_apk_larger_than_appwrite_bucket_limit(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename, _ in publisher.ABI_FILES.values():
                (folder / filename).write_bytes(b"x")
            oversized_name = publisher.ABI_FILES["arm64-v8a"][0]
            with (folder / oversized_name).open("wb") as stream:
                stream.truncate(publisher.MAX_FILE_BYTES + 1)
            with self.assertRaisesRegex(publisher.AppwriteError, "each Appwrite Free upload must be at most"):
                publisher.collect_apks(folder)

    def test_file_ids_are_valid_and_within_appwrite_limit(self):
        file_id = publisher._safe_file_id(
            2_026_122_000, "1234567890", "12", "arm64"
        )
        self.assertLessEqual(len(file_id), 36)
        self.assertRegex(file_id, r"^[A-Za-z0-9][A-Za-z0-9._-]{0,35}$")

    def test_manifest_contains_all_four_abi_urls_and_integrity_fields(self):
        variants = [
            {
                "abi": abi,
                "sha256": (hex(index + 10)[2:] * 64)[:64],
                "size_bytes": 1234 + index,
                "file_id": f"file-{index}",
            }
            for index, abi in enumerate(publisher.ABI_FILES)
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
        self.assertEqual({item["abi"] for item in manifest["apk_variants"]}, set(publisher.ABI_FILES))
        primary = next(item for item in manifest["apk_variants"] if item["abi"] == "arm64-v8a")
        self.assertEqual(manifest["apk_url"], primary["apk_url"])
        self.assertIn("/storage/buckets/nexo_assets/files/file-0/download", manifest["apk_url"])
        self.assertEqual(manifest["apk_sha256"], primary["apk_sha256"])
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

    def test_cleanup_retains_latest_two_distinct_releases(self):
        files = [
            {"$id": "release-105-arm64", "name": "nexo-release-105-run-arm64.apk"},
            {"$id": "release-104-arm64", "name": "nexo-release-104-run-arm64.apk"},
            {"$id": "release-103-arm64", "name": "nexo-release-103-run-arm64.apk"},
            {"$id": "release-103-x86", "name": "nexo-release-103-run-x86.apk"},
            {"$id": "backup", "name": "database-backup-2026-12-20.sql.gz"},
            {"$id": "unrelated", "name": "profile-photo.jpg"},
            {"$id": "unknown", "name": "nexo-release-invalid.apk"},
        ]
        self.assertEqual(
            publisher.old_release_file_ids(files, {"release-105-arm64"}),
            ["release-103-arm64", "release-103-x86"],
        )
        self.assertEqual(
            publisher.old_release_file_ids(files, {"release-105-arm64"}, keep_releases=3),
            [],
        )

    def test_cleanup_fails_closed_for_invalid_retention_count(self):
        with self.assertRaises(ValueError):
            publisher.old_release_file_ids([], set(), keep_releases=0)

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

    def test_upload_file_sends_valid_sequential_chunk_headers_and_readback(self):
        class FakeClient:
            def __init__(self, file_size, filename):
                self.file_size = file_size
                self.filename = filename
                self.requests = []
                self.public_reads = 0

            def request(self, method, path, **kwargs):
                self.requests.append((method, path, kwargs))
                return 201, b'{"$id":"release-file"}', {}

            def get_file(self, file_id, *, public=False):
                self.assert_file_id = file_id
                if public:
                    self.public_reads += 1
                return {
                    "$id": file_id,
                    "name": self.filename,
                    "sizeOriginal": self.file_size,
                    "chunksUploaded": 2,
                    "chunksTotal": 2,
                }

        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            apk = folder / "sample.apk"
            apk.write_bytes(b"a" * (publisher.CHUNK_BYTES + 17))
            file_size = apk.stat().st_size
            client = FakeClient(file_size, "nexo-release-sample.apk")
            publisher.upload_file(
                client, apk, file_id="release-file", filename="nexo-release-sample.apk"
            )

        self.assertEqual(len(client.requests), 2)
        first_method, first_path, first = client.requests[0]
        second_method, second_path, second = client.requests[1]
        self.assertEqual((first_method, second_method), ("POST", "POST"))
        self.assertEqual(first_path, second_path)
        self.assertIn(
            f"bytes 0-{publisher.CHUNK_BYTES - 1}/{file_size}",
            first["extra_headers"]["Content-Range"],
        )
        self.assertEqual(
            second["extra_headers"]["Content-Range"],
            f"bytes {publisher.CHUNK_BYTES}-{file_size - 1}/{file_size}",
        )
        self.assertEqual(second["extra_headers"]["X-Appwrite-ID"], "release-file")
        self.assertNotIn("X-Appwrite-ID", first["extra_headers"])
        self.assertIn(b'name="fileId"', first["body"])
        self.assertIn(b'name="permissions[]"', first["body"])
        self.assertNotIn(b'name="permissions[]"', second["body"])
        self.assertEqual(client.public_reads, 1)

    def test_publish_deletes_old_apks_only_after_public_manifest_readback(self):
        class FakeClient:
            last_instance = None

            def __init__(self, endpoint, project_id, api_key):
                self.row = None
                self.uploaded = []
                self.deleted_old = []
                FakeClient.last_instance = self

            def delete_file(self, file_id):
                if file_id in {"old-release-file", "previous-release-file"}:
                    self.deleted_old.append(file_id)

            def upsert_release_row(self, data):
                self.row = data

            def get_public_row(self):
                return {
                    "manifest_json": self.row["manifest_json"],
                    "version_code": self.row["version_code"],
                    "build_sha": self.row["build_sha"],
                }

            def list_release_files(self):
                return [
                    *[
                        {
                            "$id": item["file_id"],
                            "name": item["stored_name"],
                        }
                        for item in self.uploaded
                    ],
                    {"$id": "previous-release-file", "name": "nexo-release-2026121901-run-arm64.apk"},
                    {"$id": "old-release-file", "name": "nexo-release-2026121801-run-arm64.apk"},
                ]

        def fake_upload(client, path, *, file_id, filename):
            client.uploaded.append({"file_id": file_id, "stored_name": filename})
            return {"name": filename}

        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename, _ in publisher.ABI_FILES.values():
                (folder / filename).write_bytes(b"valid test bytes")
            args = Namespace(
                apk_dir=folder,
                version_code=2026122001,
                version_name="0.2.4-test",
                build_sha="d" * 40,
                build_number=12,
                run_id="unit-test-run",
                run_attempt="1",
                release_notes="publisher test",
            )
            with patch.dict(os.environ, {"NEXO_APPWRITE_API_KEY": "unit-test-key"}):
                with patch.object(publisher, "AppwriteClient", FakeClient):
                    with patch.object(publisher, "upload_file", fake_upload):
                        with patch.object(publisher, "time") as fake_time:
                            fake_time.strftime.return_value = "2026-12-20T00:00:00Z"
                            fake_time.gmtime.return_value = None
                            manifest = publisher.publish(args)

        self.assertEqual(manifest["version_code"], args.version_code)
        # The prior release is deleted only after the manifest read-back passed.
        self.assertEqual(FakeClient.last_instance.deleted_old, ["old-release-file"])

    def test_manifest_readback_failure_does_not_delete_previous_release(self):
        class FakeClient:
            last_instance = None

            def __init__(self, endpoint, project_id, api_key):
                self.row = None
                self.deleted_old = []
                FakeClient.last_instance = self

            def delete_file(self, file_id):
                if file_id == "old-release-file":
                    self.deleted_old.append(file_id)

            def upsert_release_row(self, data):
                self.row = data

            def get_public_row(self):
                manifest = json.loads(self.row["manifest_json"])
                manifest["version_code"] += 1
                return {
                    "manifest_json": json.dumps(manifest),
                    "version_code": self.row["version_code"],
                    "build_sha": self.row["build_sha"],
                }

            def list_release_files(self):
                return [{"$id": "old-release-file", "name": "nexo-release-older.apk"}]

        def fake_upload(client, path, *, file_id, filename):
            return {"name": filename}

        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            for filename, _ in publisher.ABI_FILES.values():
                (folder / filename).write_bytes(b"valid test bytes")
            args = Namespace(
                apk_dir=folder,
                version_code=2026122002,
                version_name="0.2.4-test",
                build_sha="e" * 40,
                build_number=13,
                run_id="unit-test-fail",
                run_attempt="1",
                release_notes="publisher test",
            )
            with patch.dict(os.environ, {"NEXO_APPWRITE_API_KEY": "unit-test-key"}):
                with patch.object(publisher, "AppwriteClient", FakeClient):
                    with patch.object(publisher, "upload_file", fake_upload):
                        with self.assertRaises(publisher.AppwriteError):
                            publisher.publish(args)

        self.assertEqual(FakeClient.last_instance.deleted_old, [])

    def test_upload_size_limit_is_less_than_or_equal_to_bucket_cap(self):
        self.assertEqual(publisher.MAX_FILE_BYTES, 50_000_000)
        self.assertEqual(publisher.CHUNK_BYTES, 5 * 1024 * 1024)
        self.assertLess(publisher.CHUNK_BYTES, publisher.MAX_FILE_BYTES)


if __name__ == "__main__":
    unittest.main(verbosity=2)
