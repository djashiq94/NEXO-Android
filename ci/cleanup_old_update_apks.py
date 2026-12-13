#!/usr/bin/env python3
"""Safely retain the four newest NEXO update APKs and remove older APK objects.

Uses the Supabase Storage HTTP API, never DELETEs storage.objects via SQL.
Dry-run by default. Pass --apply to remove the older APKs.
"""

from __future__ import annotations

import argparse
import getpass
import json
import sys
import urllib.error
import urllib.request
from datetime import datetime
from typing import Any


PROJECT_REF = "ruerfdxpbywfyqtgzopi"
PROJECT_URL = f"https://{PROJECT_REF}.supabase.co"
BUCKET = "nexo-app-updates"
PREFIX = "releases"
EXPECTED_APK_COUNT = 316
KEEP_COUNT = 4

EXPECTED_KEEPERS = {
    "releases/nexo-2026121002-2026121002-x86_64.apk",
    "releases/nexo-2026121002-2026121002-x86.apk",
    "releases/nexo-2026121002-2026121002-armeabi-v7a.apk",
    "releases/nexo-2026121002-2026121002-arm64-v8a.apk",
}

PAGE_SIZE = 1000
DELETE_BATCH_SIZE = 1000


class StorageApiError(RuntimeError):
    pass


def request_json(
    method: str,
    endpoint: str,
    api_key: str,
    payload: dict[str, Any] | None = None,
) -> Any:
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    request = urllib.request.Request(
        f"{PROJECT_URL}{endpoint}",
        data=body,
        method=method,
        headers={
            "apikey": api_key,
            "Authorization": f"Bearer {api_key}",
            "Content-Type": "application/json",
            "Accept": "application/json",
            "User-Agent": "NEXO-APK-Retention-Cleanup/1.0",
        },
    )
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            raw = response.read()
    except urllib.error.HTTPError as exc:
        # Do not include headers, request bodies or credentials in the output.
        message = exc.read(2048).decode("utf-8", errors="replace")
        raise StorageApiError(
            f"Supabase Storage API returned HTTP {exc.code}: {message}"
        ) from None
    except urllib.error.URLError as exc:
        raise StorageApiError(
            f"Could not reach the Supabase Storage API: {exc.reason}"
        ) from None

    if not raw:
        return None
    try:
        return json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        raise StorageApiError("Supabase Storage API returned an unexpected response.") from None


def full_path(name: str) -> str:
    # Storage list(prefix='releases') returns names relative to that folder.
    if name.startswith(f"{PREFIX}/"):
        path = name
    else:
        path = f"{PREFIX}/{name}"
    if not path.startswith(f"{PREFIX}/") or ".." in path.split("/"):
        raise StorageApiError("Unexpected object path returned; refusing cleanup.")
    if path.count("/") != 1:
        raise StorageApiError("Unexpected nested release path; refusing cleanup.")
    return path


def parse_timestamp(value: str | None) -> datetime:
    if not value:
        raise StorageApiError("An APK is missing created_at; cannot safely rank it.")
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        raise StorageApiError("An APK has an invalid created_at timestamp.") from None


def list_apks(api_key: str) -> list[dict[str, Any]]:
    items: list[dict[str, Any]] = []
    offset = 0

    while True:
        page = request_json(
            "POST",
            f"/storage/v1/object/list/{BUCKET}",
            api_key,
            {
                "prefix": PREFIX,
                "limit": PAGE_SIZE,
                "offset": offset,
                "sortBy": {"column": "created_at", "order": "desc"},
            },
        )
        if not isinstance(page, list):
            raise StorageApiError("Storage list response was not a JSON array.")

        for item in page:
            if not isinstance(item, dict):
                continue
            name = item.get("name")
            if not isinstance(name, str):
                continue
            metadata = item.get("metadata") or {}
            is_apk = name.lower().endswith(".apk") or (
                isinstance(metadata, dict)
                and str(metadata.get("mimetype", "")).lower()
                == "application/vnd.android.package-archive"
            )
            if not is_apk:
                continue

            try:
                size = int(metadata.get("size", 0) or 0)
            except (TypeError, ValueError):
                raise StorageApiError(
                    f"APK metadata size is invalid for {name!r}."
                ) from None

            items.append(
                {
                    "path": full_path(name),
                    "created_at": parse_timestamp(item.get("created_at")),
                    "size_bytes": size,
                }
            )

        offset += len(page)
        if len(page) < PAGE_SIZE:
            break

    return sorted(
        items,
        key=lambda item: (item["created_at"], item["path"]),
        reverse=True,
    )


def delete_paths(api_key: str, paths: list[str]) -> None:
    for start in range(0, len(paths), DELETE_BATCH_SIZE):
        batch = paths[start : start + DELETE_BATCH_SIZE]
        request_json(
            "DELETE",
            f"/storage/v1/object/{BUCKET}",
            api_key,
            {"prefixes": batch},
        )
        print(f"Storage API removed batch {start + 1}-{start + len(batch)} of {len(paths)}.")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--apply",
        action="store_true",
        help="permanently delete APKs older than the four verified newest APK files",
    )
    args = parser.parse_args()

    print("NEXO Supabase APK retention audit")
    print(f"Project: {PROJECT_REF}")
    print(f"Bucket: {BUCKET}")
    print(f"Folder: {PREFIX}/")
    print("Scope is limited to .apk files; all non-APK objects are excluded.")

    api_key = getpass.getpass(
        "Paste the project's legacy service_role key (input hidden; never share it in chat): "
    ).strip()
    if not api_key:
        raise StorageApiError("No Storage API key was provided.")

    apks = list_apks(api_key)
    if len(apks) != EXPECTED_APK_COUNT:
        raise StorageApiError(
            f"Safety stop: expected {EXPECTED_APK_COUNT} APKs from the verified inventory, "
            f"but Storage API listed {len(apks)}. No files were deleted."
        )

    newest_paths = {item["path"] for item in apks[:KEEP_COUNT]}
    if newest_paths != EXPECTED_KEEPERS:
        print("Current four newest APKs:")
        for item in apks[:KEEP_COUNT]:
            print(f"  {item['path']} | {item['created_at'].isoformat()}")
        raise StorageApiError(
            "Safety stop: the newest four differ from the reviewed inventory. "
            "No files were deleted."
        )

    retained = apks[:KEEP_COUNT]
    removals = apks[KEEP_COUNT:]
    removable_bytes = sum(item["size_bytes"] for item in removals)

    print(f"Total APKs found: {len(apks)}")
    print(f"Will retain: {len(retained)}")
    for item in retained:
        print(f"  KEEP  {item['path']} | {item['created_at'].isoformat()}")
    print(f"Will remove: {len(removals)}")
    print(f"Estimated reclaimed storage: {removable_bytes:,} bytes ({removable_bytes / (1024**3):.2f} GiB)")

    if not args.apply:
        print("DRY RUN ONLY — no objects were deleted. Re-run with --apply to perform cleanup.")
        return 0

    confirmation = f"DELETE {len(removals)} OLD APK FILES"
    typed = input(f"Type exactly '{confirmation}' to continue: ").strip()
    if typed != confirmation:
        print("Confirmation did not match. Nothing was deleted.")
        return 2

    paths = [item["path"] for item in removals]
    delete_paths(api_key, paths)

    # Verify through Storage API that only the exact reviewed newest four remain.
    remaining = list_apks(api_key)
    remaining_paths = {item["path"] for item in remaining}
    if len(remaining) != KEEP_COUNT or remaining_paths != EXPECTED_KEEPERS:
        missing = sorted(EXPECTED_KEEPERS - remaining_paths)
        unexpected = sorted(remaining_paths - EXPECTED_KEEPERS)
        raise StorageApiError(
            "Post-delete verification did not match the four-file retention target. "
            f"Remaining APK count={len(remaining)}, missing={missing}, unexpected={unexpected}."
        )

    print("SUCCESS: exactly the four newest APKs remain in the update folder.")
    print("All other object types and all other buckets were left untouched.")
    print("Storage quota reporting may take a short time to refresh.")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except StorageApiError as exc:
        print(f"STOP: {exc}", file=sys.stderr)
        raise SystemExit(1)
    except KeyboardInterrupt:
        print("Interrupted. No further requests were sent.", file=sys.stderr)
        raise SystemExit(130)
