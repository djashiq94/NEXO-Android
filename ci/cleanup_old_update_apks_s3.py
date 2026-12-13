#!/usr/bin/env python3
"""Retain the four newest NEXO APKs and remove older APKs through Supabase S3.

Dry-run by default. Use --apply after reviewing the retention plan.
This never touches storage.objects via SQL and never deletes non-APK objects.
"""

from __future__ import annotations

import argparse
import getpass
import sys
from datetime import datetime
from typing import Any

try:
    import boto3
    from botocore.config import Config
    from botocore.exceptions import BotoCoreError, ClientError
except ImportError:
    print(
        "Missing boto3. Install it in a temporary virtual environment first:\n"
        "  python3 -m venv /tmp/nexo-s3-venv\n"
        "  /tmp/nexo-s3-venv/bin/pip install boto3",
        file=sys.stderr,
    )
    raise SystemExit(2)


PROJECT_REF = "ruerfdxpbywfyqtgzopi"
REGION = "ap-northeast-1"
ENDPOINT_URL = f"https://{PROJECT_REF}.storage.supabase.co/storage/v1/s3"
BUCKET = "nexo-app-updates"
PREFIX = "releases/"
EXPECTED_APK_COUNT = 316
KEEP_COUNT = 4

EXPECTED_KEEPERS = {
    "releases/nexo-2026121002-2026121002-x86_64.apk",
    "releases/nexo-2026121002-2026121002-x86.apk",
    "releases/nexo-2026121002-2026121002-armeabi-v7a.apk",
    "releases/nexo-2026121002-2026121002-arm64-v8a.apk",
}

DELETE_BATCH_SIZE = 1000


class CleanupError(RuntimeError):
    pass


def create_client(access_key_id: str, secret_access_key: str):
    return boto3.client(
        "s3",
        endpoint_url=ENDPOINT_URL,
        region_name=REGION,
        aws_access_key_id=access_key_id,
        aws_secret_access_key=secret_access_key,
        config=Config(
            signature_version="s3v4",
            s3={"addressing_style": "path"},
            retries={"max_attempts": 3, "mode": "standard"},
            connect_timeout=15,
            read_timeout=60,
        ),
    )


def list_apks(client: Any) -> list[dict[str, Any]]:
    result: list[dict[str, Any]] = []
    paginator = client.get_paginator("list_objects_v2")

    for page in paginator.paginate(Bucket=BUCKET, Prefix=PREFIX, PaginationConfig={"PageSize": 1000}):
        for obj in page.get("Contents", []):
            key = obj.get("Key")
            if not isinstance(key, str) or not key.lower().endswith(".apk"):
                continue
            modified = obj.get("LastModified")
            if not isinstance(modified, datetime):
                raise CleanupError(f"Missing or invalid LastModified for {key!r}.")
            size = obj.get("Size")
            if not isinstance(size, int) or size < 0:
                raise CleanupError(f"Missing or invalid object size for {key!r}.")
            if not key.startswith(PREFIX) or ".." in key.split("/"):
                raise CleanupError("Storage returned an unexpected object path; refusing cleanup.")
            result.append(
                {
                    "path": key,
                    "last_modified": modified,
                    "size_bytes": size,
                }
            )

    return sorted(
        result,
        key=lambda item: (item["last_modified"], item["path"]),
        reverse=True,
    )


def print_plan(apks: list[dict[str, Any]]) -> list[dict[str, Any]]:
    if len(apks) != EXPECTED_APK_COUNT:
        raise CleanupError(
            f"Expected {EXPECTED_APK_COUNT} APK objects, but S3 listed {len(apks)}. "
            "No deletion was attempted."
        )

    keepers = apks[:KEEP_COUNT]
    keeper_paths = {item["path"] for item in keepers}
    if keeper_paths != EXPECTED_KEEPERS:
        print("S3 currently reports these four newest APKs:")
        for item in keepers:
            print(f"  {item['path']} | {item['last_modified'].isoformat()}")
        raise CleanupError(
            "The four newest S3 objects do not match the reviewed database inventory. "
            "No deletion was attempted."
        )

    deletions = apks[KEEP_COUNT:]
    reclaimed_bytes = sum(item["size_bytes"] for item in deletions)
    print(f"Project: {PROJECT_REF} ({REGION})")
    print(f"Bucket/prefix: {BUCKET}/{PREFIX}")
    print(f"APK objects found: {len(apks)}")
    print("Files to KEEP:")
    for item in keepers:
        print(
            f"  KEEP {item['path']} | "
            f"{item['last_modified'].isoformat()} | {item['size_bytes']:,} bytes"
        )
    print(f"APK objects to DELETE: {len(deletions)}")
    print(
        f"Estimated object bytes to remove: {reclaimed_bytes:,} "
        f"({reclaimed_bytes / (1024 ** 3):.2f} GiB)"
    )
    print("All non-APK objects are excluded.")
    print("Only exact keys returned by the S3 listing under releases/ will be removed.")
    return deletions


def remove_apks(client: Any, deletions: list[dict[str, Any]]) -> None:
    keys = [item["path"] for item in deletions]
    for start in range(0, len(keys), DELETE_BATCH_SIZE):
        batch = keys[start : start + DELETE_BATCH_SIZE]
        response = client.delete_objects(
            Bucket=BUCKET,
            Delete={
                "Objects": [{"Key": key} for key in batch],
                "Quiet": True,
            },
        )
        errors = response.get("Errors", [])
        if errors:
            sample = [
                f"{item.get('Key', '<unknown>')}: {item.get('Code', 'unknown')}"
                for item in errors[:5]
            ]
            raise CleanupError(
                f"S3 reported {len(errors)} deletion errors in a batch: "
                + "; ".join(sample)
            )
        print(f"Storage API accepted deletion batch {start + 1}-{start + len(batch)} of {len(keys)}.")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--apply",
        action="store_true",
        help="permanently delete APKs older than the four verified newest APK objects",
    )
    args = parser.parse_args()

    print("NEXO Supabase S3 APK retention cleanup")
    print("Credentials are entered privately and are never printed or saved.")
    access_key_id = input("S3 Access Key ID: ").strip()
    secret_access_key = getpass.getpass("S3 Secret Access Key (hidden): ").strip()
    if not access_key_id or not secret_access_key:
        raise CleanupError("Both S3 access key values are required.")

    client = create_client(access_key_id, secret_access_key)

    try:
        versioning = client.get_bucket_versioning(Bucket=BUCKET)
        versioning_status = versioning.get("Status", "Disabled")
        if versioning_status != "Disabled":
            raise CleanupError(
                f"Bucket versioning is {versioning_status!r}, not 'Disabled'. "
                "Refusing S3 deletion because it may create delete markers instead of freeing storage."
            )

        apks = list_apks(client)
        deletions = print_plan(apks)

        if not args.apply:
            print("DRY RUN ONLY — no objects were deleted. Re-run with --apply to perform cleanup.")
            return 0

        confirmation = f"DELETE {len(deletions)} OLD APK FILES"
        typed = input(f"Type exactly '{confirmation}' to continue: ").strip()
        if typed != confirmation:
            print("Confirmation did not match. Nothing was deleted.")
            return 2

        remove_apks(client, deletions)

        remaining = list_apks(client)
        remaining_paths = {item["path"] for item in remaining}
        if len(remaining) != KEEP_COUNT or remaining_paths != EXPECTED_KEEPERS:
            missing = sorted(EXPECTED_KEEPERS - remaining_paths)
            unexpected = sorted(remaining_paths - EXPECTED_KEEPERS)
            raise CleanupError(
                "Post-delete verification did not match the four-file target. "
                f"Remaining APK count={len(remaining)}, "
                f"missing={missing}, unexpected={unexpected}."
            )

        print("SUCCESS: exactly the four newest APKs remain.")
        print("All non-APK objects and all other buckets were left untouched.")
        print("Revoke/delete the temporary S3 access key in the Supabase dashboard now.")
        print("Storage usage reporting may take time to recalculate.")
        return 0

    except ClientError as exc:
        response = exc.response or {}
        error = response.get("Error", {})
        metadata = response.get("ResponseMetadata", {})
        status = metadata.get("HTTPStatusCode", "unknown")
        code = error.get("Code", "unknown")
        message = error.get("Message", "No further details available.")
        raise CleanupError(
            f"S3 request failed (HTTP {status}, {code}): {message}"
        ) from None
    except BotoCoreError as exc:
        # Avoid dumping request/session details that could include credential metadata.
        raise CleanupError(f"S3 client error: {type(exc).__name__}") from None


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except CleanupError as exc:
        print(f"STOP: {exc}", file=sys.stderr)
        raise SystemExit(1)
    except KeyboardInterrupt:
        print("Interrupted. Inspect the bucket before retrying.", file=sys.stderr)
        raise SystemExit(130)
