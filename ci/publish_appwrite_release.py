#!/usr/bin/env python3
"""Publish four verified ABI-specific NEXO APKs to Appwrite Storage.

The API key is read only from NEXO_APPWRITE_API_KEY. It must never be
written to the repository, APK, manifest, or logs.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path
from typing import Any

DEFAULT_ENDPOINT = "https://sgp.cloud.appwrite.io/v1"
DEFAULT_PROJECT_ID = "6b2763a8000a2cf88760"
BUCKET_ID = "nexo_assets"
DATABASE_ID = "nexo_main"
TABLE_ID = "nexo_releases"
ROW_ID = "latest"
MAX_FILE_BYTES = 50_000_000
CHUNK_BYTES = 5 * 1024 * 1024
RELEASE_PREFIX = "nexo-release-"
ABI_FILES = {
    "arm64-v8a": ("nexo-arm64-v8a.apk", "arm64"),
    "armeabi-v7a": ("nexo-armeabi-v7a.apk", "armv7"),
    "x86_64": ("nexo-x86_64.apk", "x64"),
    "x86": ("nexo-x86.apk", "x86"),
}


class AppwriteError(RuntimeError):
    pass


def _json_bytes(value: Any) -> bytes:
    return json.dumps(value, separators=(",", ":"), ensure_ascii=False).encode("utf-8")


def _response_error(error: urllib.error.HTTPError) -> AppwriteError:
    try:
        body = error.read(4096).decode("utf-8", errors="replace")
        parsed = json.loads(body)
        message = parsed.get("message") or parsed.get("type") or body
    except Exception:
        message = "Appwrite returned an unreadable error response."
    return AppwriteError(f"Appwrite HTTP {error.code}: {message}")


class AppwriteClient:
    def __init__(
        self,
        endpoint: str,
        project_id: str,
        api_key: str,
        opener=urllib.request.urlopen,
    ) -> None:
        self.endpoint = endpoint.rstrip("/")
        self.project_id = project_id
        self.api_key = api_key
        self.opener = opener

    def request(
        self,
        method: str,
        path: str,
        *,
        body: bytes | None = None,
        content_type: str | None = "application/json",
        authenticated: bool = True,
        extra_headers: dict[str, str] | None = None,
        timeout: int = 180,
    ) -> tuple[int, bytes, dict[str, str]]:
        headers = {"X-Appwrite-Project": self.project_id, "Accept": "application/json"}
        if authenticated:
            headers["X-Appwrite-Key"] = self.api_key
        if content_type:
            headers["Content-Type"] = content_type
        if extra_headers:
            headers.update(extra_headers)
        request = urllib.request.Request(
            self.endpoint + path, data=body, headers=headers, method=method
        )
        try:
            with self.opener(request, timeout=timeout) as response:
                return response.status, response.read(), dict(response.headers.items())
        except urllib.error.HTTPError as error:
            raise _response_error(error) from error
        except urllib.error.URLError as error:
            raise AppwriteError(f"Could not reach Appwrite: {error.reason}") from error
        except OSError as error:
            # urllib may surface socket timeouts and local I/O failures directly.
            raise AppwriteError(f"Appwrite request failed: {error}") from error

    def json_request(
        self,
        method: str,
        path: str,
        *,
        data: Any | None = None,
        authenticated: bool = True,
    ) -> dict[str, Any]:
        body = None if data is None else _json_bytes(data)
        status, raw, _ = self.request(
            method, path, body=body, authenticated=authenticated
        )
        if status == 204 or not raw:
            return {}
        try:
            value = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise AppwriteError("Appwrite returned invalid JSON.") from error
        if not isinstance(value, dict):
            raise AppwriteError("Appwrite returned an unexpected JSON response.")
        return value

    def get_public_row(self) -> dict[str, Any]:
        return self.json_request(
            "GET",
            f"/tablesdb/{DATABASE_ID}/tables/{TABLE_ID}/rows/{ROW_ID}",
            authenticated=False,
        )

    def upsert_release_row(self, data: dict[str, Any]) -> dict[str, Any]:
        return self.json_request(
            "PUT",
            f"/tablesdb/{DATABASE_ID}/tables/{TABLE_ID}/rows/{ROW_ID}",
            data={"data": data, "permissions": ['read("any")']},
        )

    def get_file(self, file_id: str, *, public: bool = False) -> dict[str, Any]:
        return self.json_request(
            "GET",
            f"/storage/buckets/{BUCKET_ID}/files/{urllib.parse.quote(file_id, safe='')}",
            authenticated=not public,
        )

    def delete_file(self, file_id: str) -> None:
        self.request(
            "DELETE",
            f"/storage/buckets/{BUCKET_ID}/files/{urllib.parse.quote(file_id, safe='')}",
            body=None,
            content_type=None,
        )

    def list_release_files(self) -> list[dict[str, Any]]:
        files: list[dict[str, Any]] = []
        cursor: str | None = None
        seen_cursors: set[str] = set()

        for _ in range(100):
            query_items = [
                ("search", RELEASE_PREFIX),
                ("total", "true"),
                ("queries[]", json.dumps({"method": "limit", "values": [100]})),
            ]
            if cursor:
                query_items.append(
                    ("queries[]", json.dumps({"method": "cursorAfter", "values": [cursor]}))
                )
            query = urllib.parse.urlencode(query_items)
            page = self.json_request(
                "GET",
                f"/storage/buckets/{BUCKET_ID}/files?{query}",
            )
            page_files = page.get("files", [])
            if not isinstance(page_files, list):
                raise AppwriteError("Appwrite file listing did not contain a files array.")
            files.extend(item for item in page_files if isinstance(item, dict))
            if len(page_files) < 100:
                return files
            last_id = page_files[-1].get("$id") or page_files[-1].get("id")
            if not isinstance(last_id, str) or not last_id or last_id in seen_cursors:
                raise AppwriteError("Appwrite file-list pagination returned an invalid cursor.")
            seen_cursors.add(last_id)
            cursor = last_id

        raise AppwriteError("Appwrite file listing exceeded the 100-page safety limit.")


def _multipart(
    *,
    boundary: str,
    file_id: str | None,
    filename: str,
    chunk: bytes,
    first_chunk: bool,
) -> bytes:
    marker = f"--{boundary}\r\n".encode()
    parts: list[bytes] = []
    if first_chunk:
        parts.extend([
            marker,
            b'Content-Disposition: form-data; name="fileId"\r\n\r\n',
            (file_id or "").encode("ascii") + b"\r\n",
        ])
    parts.extend([
        marker,
        (
            f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'
            "Content-Type: application/vnd.android.package-archive\r\n\r\n"
        ).encode("utf-8"),
        chunk,
        b"\r\n",
    ])
    if first_chunk:
        parts.extend([
            marker,
            b'Content-Disposition: form-data; name="permissions[]"\r\n\r\n',
            b'read("any")\r\n',
        ])
    parts.append(f"--{boundary}--\r\n".encode())
    return b"".join(parts)


def _safe_file_id(version_code: int, run_id: str, attempt: str, abi_short: str) -> str:
    safe_run = re.sub(r"[^A-Za-z0-9_-]", "", run_id)[:10] or "manual"
    safe_attempt = re.sub(r"[^A-Za-z0-9_-]", "", attempt)[:3] or "1"
    value = f"v{version_code}-r{safe_run}-a{safe_attempt}-{abi_short}"
    if len(value) > 36:
        raise AppwriteError("Generated Appwrite file ID exceeds the 36-character limit.")
    return value


def upload_file(
    client: AppwriteClient,
    path: Path,
    *,
    file_id: str,
    filename: str,
) -> dict[str, Any]:
    size = path.stat().st_size
    if size <= 0 or size > MAX_FILE_BYTES:
        raise AppwriteError(
            f"{filename} is {size} bytes; Appwrite permits files up to {MAX_FILE_BYTES} bytes."
        )

    total_chunks = (size + CHUNK_BYTES - 1) // CHUNK_BYTES
    file_endpoint = f"/storage/buckets/{BUCKET_ID}/files"
    last_response: dict[str, Any] | None = None

    with path.open("rb") as stream:
        start = 0
        chunk_number = 0
        while start < size:
            chunk = stream.read(min(CHUNK_BYTES, size - start))
            if not chunk:
                raise AppwriteError(f"Unexpected end of file while reading {filename}.")
            end = start + len(chunk) - 1
            boundary = "nexo" + uuid.uuid4().hex
            first = chunk_number == 0
            body = _multipart(
                boundary=boundary,
                file_id=file_id,
                filename=filename,
                chunk=chunk,
                first_chunk=first,
            )
            extra_headers = {"Cache-Control": "no-store"}
            if total_chunks > 1:
                extra_headers["Content-Range"] = f"bytes {start}-{end}/{size}"
            if not first:
                extra_headers["X-Appwrite-ID"] = file_id

            _, raw, _ = client.request(
                "POST",
                file_endpoint,
                body=body,
                content_type=f"multipart/form-data; boundary={boundary}",
                extra_headers=extra_headers,
            )
            if raw:
                try:
                    parsed = json.loads(raw.decode("utf-8"))
                except (UnicodeDecodeError, json.JSONDecodeError) as error:
                    raise AppwriteError(f"Appwrite returned invalid upload metadata for {filename}.") from error
                if isinstance(parsed, dict):
                    last_response = parsed
            start = end + 1
            chunk_number += 1

    metadata = client.get_file(file_id)
    returned_id = metadata.get("$id") or metadata.get("id")
    if returned_id != file_id:
        raise AppwriteError(f"Appwrite did not confirm the expected file ID for {filename}.")
    if metadata.get("name") != filename:
        raise AppwriteError(f"Appwrite stored an unexpected filename for {filename}.")
    if int(metadata.get("sizeOriginal", -1)) != size:
        raise AppwriteError(f"Appwrite file size did not match the local APK for {filename}.")
    chunks_uploaded = metadata.get("chunksUploaded")
    chunks_total = metadata.get("chunksTotal")
    if chunks_uploaded is not None and chunks_total is not None:
        if int(chunks_uploaded) != int(chunks_total):
            raise AppwriteError(f"Appwrite reports an incomplete upload for {filename}.")

    # Confirm the individual-file public read permission works without an API key.
    public_metadata = client.get_file(file_id, public=True)
    if (public_metadata.get("$id") or public_metadata.get("id")) != file_id:
        raise AppwriteError(f"Public read verification failed for {filename}.")
    return metadata


def collect_apks(apk_dir: Path) -> list[dict[str, Any]]:
    variants: list[dict[str, Any]] = []
    for abi, (filename, abi_short) in ABI_FILES.items():
        path = apk_dir / filename
        if not path.is_file():
            raise AppwriteError(f"Required APK variant is missing: {path}")
        size = path.stat().st_size
        if size <= 0 or size > MAX_FILE_BYTES:
            raise AppwriteError(
                f"{filename} is {size} bytes; each Appwrite Free upload must be at most {MAX_FILE_BYTES} bytes."
            )
        digest = hashlib.sha256()
        with path.open("rb") as stream:
            for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                digest.update(chunk)
        variants.append({
            "abi": abi,
            "path": path,
            "filename": filename,
            "abi_short": abi_short,
            "size_bytes": size,
            "sha256": digest.hexdigest(),
        })
    return variants


def row_manifest(row: dict[str, Any]) -> dict[str, Any]:
    raw = row.get("manifest_json")
    if raw is None and isinstance(row.get("data"), dict):
        raw = row["data"].get("manifest_json")
    if isinstance(raw, str):
        try:
            value = json.loads(raw)
        except json.JSONDecodeError as error:
            raise AppwriteError("Appwrite release row contains invalid manifest JSON.") from error
        if isinstance(value, dict):
            return value
    raise AppwriteError("Appwrite release row is missing manifest_json.")


def old_release_file_ids(
    files: list[dict[str, Any]],
    keep_ids: set[str],
    *,
    keep_releases: int = 2,
) -> list[str]:
    """Return APK objects older than the newest N distinct release versions.

    Keep every ABI/file belonging to either retained version. Unknown filenames
    and malformed version codes are preserved fail-safe rather than deleted.
    """
    if keep_releases < 1:
        raise ValueError("At least one release must be retained.")

    version_by_file_id: dict[str, int] = {}
    for item in files:
        file_id = item.get("$id") or item.get("id")
        name = item.get("name")
        if not isinstance(file_id, str) or not file_id:
            continue
        if not isinstance(name, str) or not name.startswith(RELEASE_PREFIX):
            continue
        match = re.match(r"^nexo-release-(\d+)-", name)
        if match:
            version_by_file_id[file_id] = int(match.group(1))

    retained_versions = set(
        sorted(set(version_by_file_id.values()), reverse=True)[:keep_releases]
    )
    return [
        file_id
        for file_id, version_code in version_by_file_id.items()
        if file_id not in keep_ids and version_code not in retained_versions
    ]


def build_manifest(
    variants: list[dict[str, Any]],
    *,
    endpoint: str,
    project_id: str,
    version_code: int,
    version_name: str,
    build_sha: str,
    build_number: int,
    release_notes: str,
    published_at: str,
) -> dict[str, Any]:
    published_variants = []
    for variant in variants:
        url = (
            f"{endpoint.rstrip('/')}/storage/buckets/{BUCKET_ID}/files/"
            f"{urllib.parse.quote(variant['file_id'], safe='')}/download"
        )
        published_variants.append({
            "abi": variant["abi"],
            "apk_url": url,
            "apk_sha256": variant["sha256"],
            "apk_size_bytes": variant["size_bytes"],
            "file_id": variant["file_id"],
        })
    primary = next(item for item in published_variants if item["abi"] == "arm64-v8a")
    return {
        "package_name": "com.nexo.community",
        "version_code": version_code,
        "version_name": version_name,
        "build_number": build_number,
        "build_sha": build_sha,
        "apk_url": primary["apk_url"],
        "apk_sha256": primary["apk_sha256"],
        "apk_size_bytes": primary["apk_size_bytes"],
        "apk_variants": published_variants,
        "release_notes": release_notes[:300],
        "published_at": published_at,
        "storage_provider": "appwrite",
    }


def publish(args: argparse.Namespace) -> dict[str, Any]:
    api_key = os.environ.get("NEXO_APPWRITE_API_KEY", "").strip()
    if not api_key:
        raise AppwriteError("NEXO_APPWRITE_API_KEY is not configured.")
    if not re.fullmatch(r"[a-fA-F0-9]{40}", args.build_sha):
        raise AppwriteError("BUILD_SHA must be a full 40-character Git commit SHA.")
    if args.version_code <= 0:
        raise AppwriteError("VERSION_CODE must be positive.")
    if not args.version_name.strip():
        raise AppwriteError("VERSION_NAME must not be empty.")

    endpoint = os.environ.get("NEXO_APPWRITE_ENDPOINT", DEFAULT_ENDPOINT).rstrip("/")
    project_id = os.environ.get("NEXO_APPWRITE_PROJECT_ID", DEFAULT_PROJECT_ID).strip()
    if not endpoint.startswith("https://") or not project_id:
        raise AppwriteError("A valid HTTPS Appwrite endpoint and project ID are required.")
    client = AppwriteClient(endpoint, project_id, api_key)

    local_variants = collect_apks(args.apk_dir)
    uploaded: list[dict[str, Any]] = []
    keep_ids: set[str] = set()
    run_id = args.run_id or "codespaces-" + args.build_sha[:8]
    attempt = args.run_attempt or "1"

    for local in local_variants:
        file_id = _safe_file_id(args.version_code, run_id, attempt, local["abi_short"])
        filename = (
            f"{RELEASE_PREFIX}{args.version_code}-{re.sub(r'[^A-Za-z0-9_-]', '', run_id)[:10]}-"
            f"{local['abi_short']}.apk"
        )
        # Repeatedly triggering the same job is safe: remove a stale incomplete
        # object with this exact deterministic ID before recreating it.
        try:
            client.delete_file(file_id)
        except AppwriteError as error:
            if "HTTP 404" not in str(error):
                raise
        metadata = upload_file(
            client,
            local["path"],
            file_id=file_id,
            filename=filename,
        )
        keep_ids.add(file_id)
        uploaded.append({
            **local,
            "file_id": file_id,
            "stored_name": metadata["name"],
        })
        print(f"Verified Appwrite upload: {local['abi']} ({local['size_bytes']} bytes).")

    published_at = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
    manifest = build_manifest(
        uploaded,
        endpoint=endpoint,
        project_id=project_id,
        version_code=args.version_code,
        version_name=args.version_name,
        build_sha=args.build_sha,
        build_number=args.build_number,
        release_notes=args.release_notes,
        published_at=published_at,
    )
    manifest_row_data = {
        "manifest_json": json.dumps(manifest, separators=(",", ":"), ensure_ascii=False),
        "version_code": args.version_code,
        "version_name": args.version_name,
        "build_sha": args.build_sha,
        "published_at": published_at,
    }

    client.upsert_release_row(manifest_row_data)
    readback = client.get_public_row()
    confirmed = row_manifest(readback)
    if (
        confirmed.get("version_code") != args.version_code
        or confirmed.get("build_sha") != args.build_sha
        or len(confirmed.get("apk_variants", [])) != len(ABI_FILES)
        or {item.get("abi") for item in confirmed["apk_variants"]} != set(ABI_FILES)
        or {item.get("file_id") for item in confirmed["apk_variants"]} != keep_ids
    ):
        raise AppwriteError(
            "The Appwrite release manifest could not be verified. Previous APKs were retained."
        )

    print(
        f"Published and publicly verified NEXO {args.version_name} "
        f"(versionCode {args.version_code}) in Appwrite."
    )

    # Cleanup is intentionally the final step. A failure before public manifest
    # verification must never remove the previously active update set.
    old_files = client.list_release_files()
    deleted = 0
    for file_id in old_release_file_ids(old_files, keep_ids):
        client.delete_file(file_id)
        deleted += 1
    print(f"Removed {deleted} older NEXO APK release files after manifest verification.")
    return manifest


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk-dir", type=Path, default=Path("release-apks"))
    parser.add_argument("--version-code", type=int, required=True)
    parser.add_argument("--version-name", required=True)
    parser.add_argument("--build-sha", required=True)
    parser.add_argument("--build-number", type=int, default=0)
    parser.add_argument("--run-id", default="")
    parser.add_argument("--run-attempt", default="1")
    parser.add_argument("--release-notes", default="")
    return parser.parse_args()


def main() -> int:
    try:
        publish(parse_args())
        return 0
    except AppwriteError as error:
        print(f"Appwrite release publication failed: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
