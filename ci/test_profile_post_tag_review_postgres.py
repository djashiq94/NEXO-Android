#!/usr/bin/env python3
"""Run profile wall-post/tag-review SQL tests against disposable loopback PostgreSQL only."""
from __future__ import annotations

import os
import subprocess
import time
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
ENV_NAME = "NEXO_PROFILE_TAG_REVIEW_TEST_DATABASE_URL"
PRODUCTION_REFS = {"jkulhszqwgfuyqnqhnes", "ruerfdxpbywfyqtgzopi"}
FIXTURE = ROOT / "ci/postgres/profile_post_tag_review_fixture.sql"
BASE_MIGRATION = ROOT / "supabase/migrations/20261230110000_nexo_profile_post_tag_review_controls.sql"
VIEWER_FIX_MIGRATION = ROOT / "supabase/migrations/20261230120000_nexo_profile_tag_viewer_lock_context.sql"
ASSERTIONS = ROOT / "supabase/tests/profile_post_tag_review_security.sql"


def validate_database_url(value: str) -> None:
    try:
        parsed = urlsplit(value)
        hostname = (parsed.hostname or "").lower()
        port = parsed.port
        database = unquote(parsed.path.lstrip("/"))
    except ValueError:
        raise SystemExit("Safety stop: malformed PostgreSQL URL.") from None

    if any(ref in value for ref in PRODUCTION_REFS):
        raise SystemExit("Safety stop: production Supabase reference is forbidden.")
    if parsed.scheme not in {"postgres", "postgresql"}:
        raise SystemExit("Safety stop: PostgreSQL URL required.")
    if hostname != "127.0.0.1":
        raise SystemExit("Safety stop: only IPv4 loopback is permitted.")
    if port not in {5432, 54322}:
        raise SystemExit("Safety stop: unapproved local PostgreSQL port.")
    if database != "nexo_profile_tag_review_test":
        raise SystemExit("Safety stop: wrong disposable database name.")
    if parsed.username != "postgres" or parsed.query or parsed.fragment:
        raise SystemExit("Safety stop: unexpected connection options.")
    print("Safety guard: loopback disposable PostgreSQL target validated.")


def run_psql(database_url: str, sql_file: Path) -> None:
    subprocess.run(
        [
            "psql",
            "-X",
            "--no-psqlrc",
            "--set=ON_ERROR_STOP=1",
            "--dbname",
            database_url,
            "--file",
            str(sql_file),
        ],
        cwd=ROOT,
        check=True,
    )


def main() -> int:
    database_url = os.environ.get(ENV_NAME, "")
    if not database_url:
        raise SystemExit(f"Set {ENV_NAME} to a loopback-only disposable database URL.")
    validate_database_url(database_url)

    required = (FIXTURE, BASE_MIGRATION, VIEWER_FIX_MIGRATION, ASSERTIONS)
    for path in required:
        if not path.is_file():
            raise SystemExit(f"Required source missing: {path.relative_to(ROOT)}")

    ready = False
    for _ in range(30):
        result = subprocess.run(
            [
                "psql",
                "-X",
                "--no-psqlrc",
                "--set=ON_ERROR_STOP=1",
                "--dbname",
                database_url,
                "--tuples-only",
                "--no-align",
                "--command",
                "SELECT current_database()",
            ],
            cwd=ROOT,
            text=True,
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            check=False,
        )
        if result.returncode == 0 and result.stdout.strip() == "nexo_profile_tag_review_test":
            ready = True
            break
        time.sleep(1)

    if not ready:
        raise SystemExit("Disposable profile/tag-review PostgreSQL database did not become ready.")

    print("1/4 Creating synthetic Supabase-shaped profile/social fixture...")
    run_psql(database_url, FIXTURE)
    print("2/4 Applying the forward-only profile-post/tag-review migration...")
    run_psql(database_url, BASE_MIGRATION)
    print("3/4 Applying the private arbitrary-viewer profile-lock correction...")
    run_psql(database_url, VIEWER_FIX_MIGRATION)
    print("4/4 Running positive/negative profile-post and tag-review SQL assertions...")
    run_psql(database_url, ASSERTIONS)
    print("Profile-post/tag-review PostgreSQL assertions passed; all test mutations were rolled back.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
