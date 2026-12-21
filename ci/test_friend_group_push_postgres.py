#!/usr/bin/env python3
"""Run the pending friend/group push migration against a disposable local PostgreSQL DB."""

from __future__ import annotations

import os
import re
import subprocess
import sys
import time
from pathlib import Path
from urllib.parse import unquote, urlsplit


ROOT = Path(__file__).resolve().parents[1]
DATABASE_ENV = "NEXO_FRIEND_GROUP_TEST_DATABASE_URL"
PRODUCTION_PROJECT_REF = "ruerfdxpbywfyqtgzopi"

FIXTURE = ROOT / "ci/postgres/friend_group_push_fixture.sql"
ASSERTIONS = ROOT / "ci/postgres/friend_group_push_assertions.sql"
PENDING_MIGRATION = (
    ROOT
    / "supabase/migrations/20261207090000_nexo_friend_request_group_invitation_push.sql"
)

WRITER_SOURCE = (
    ROOT / "supabase/migrations/20261203025712_nexo_in_app_notification_center.sql"
)
INTEGER_WRITER_SOURCE = (
    ROOT / "supabase/migrations/20261203055617_nexo_notification_integer_priority_compatibility.sql"
)
PUSH_HELPER_SOURCE = (
    ROOT / "supabase/migrations/20261203064624_nexo_push_event_driven_dispatch.sql"
)


def require_file(path: Path) -> None:
    if not path.is_file():
        raise SystemExit(f"Required test source is missing: {path.relative_to(ROOT)}")


def validate_database_url(value: str) -> None:
    """Fail closed unless the URL points to this exact loopback-only test database."""
    try:
        parsed = urlsplit(value)
        hostname = (parsed.hostname or "").lower()
        database = unquote(parsed.path.lstrip("/"))
        port = parsed.port
    except ValueError:
        raise SystemExit("Safety stop: malformed PostgreSQL test URL.") from None

    if PRODUCTION_PROJECT_REF in value:
        raise SystemExit("Safety stop: production Supabase project reference is forbidden.")
    if parsed.scheme not in {"postgres", "postgresql"}:
        raise SystemExit("Safety stop: test target must use a PostgreSQL URL.")
    if hostname not in {"127.0.0.1", "localhost", "::1"}:
        raise SystemExit("Safety stop: PostgreSQL integration tests accept loopback targets only.")
    # 5432 is the disposable GitHub Actions service port. Supabase CLI v3
    # uses 54322 by default or assigns a local project port in 20000-32767.
    allowed_local_port = (
        port in {5432, 54322}
        or (port is not None and 20000 <= port <= 32767)
    )
    if not allowed_local_port or database != "nexo_friend_group_test":
        raise SystemExit(
            "Safety stop: expected an approved local port and database "
            "nexo_friend_group_test."
        )
    if parsed.username != "postgres" or parsed.query or parsed.fragment:
        raise SystemExit("Safety stop: unexpected PostgreSQL test connection options.")

    # Deliberately do not inspect or print any other Supabase connection variables.
    print("Safety guard: loopback PostgreSQL target validated (no remote Supabase URL is used).")


def extract_function(path: Path, function_name: str, signature_marker: str) -> str:
    source = path.read_text(encoding="utf-8")
    pattern = re.compile(
        r"create\s+or\s+replace\s+function\s+public\."
        + re.escape(function_name)
        + r"\s*\(.*?\$function\$;",
        re.IGNORECASE | re.DOTALL,
    )
    matches = pattern.findall(source)
    if len(matches) != 1:
        raise SystemExit(
            f"Expected exactly one {function_name} definition in {path.relative_to(ROOT)}; "
            f"found {len(matches)}."
        )

    function_sql = matches[0]
    if signature_marker.lower() not in function_sql.lower():
        raise SystemExit(
            f"{function_name} signature in {path.relative_to(ROOT)} "
            f"does not contain expected marker {signature_marker!r}."
        )
    return function_sql


def run_psql(database_url: str, *, file: Path | None = None, sql: str | None = None) -> None:
    command = [
        "psql",
        "-X",
        "--no-psqlrc",
        "--set=ON_ERROR_STOP=1",
        "--dbname",
        database_url,
    ]
    if file is not None:
        command.extend(["--file", str(file)])
        subprocess.run(command, cwd=ROOT, check=True)
        return
    if sql is not None:
        command.extend(["--file", "-"])
        subprocess.run(command, cwd=ROOT, input=sql, text=True, check=True)
        return
    raise ValueError("run_psql requires either a file or SQL text")


def main() -> int:
    database_url = os.environ.get(DATABASE_ENV, "")
    if not database_url:
        raise SystemExit(
            f"Set {DATABASE_ENV} to the dedicated loopback-only test database URL."
        )
    validate_database_url(database_url)

    for path in (
        FIXTURE,
        ASSERTIONS,
        PENDING_MIGRATION,
        WRITER_SOURCE,
        INTEGER_WRITER_SOURCE,
        PUSH_HELPER_SOURCE,
    ):
        require_file(path)

    if shutil_which("psql") is None:
        raise SystemExit("psql is required; install the PostgreSQL client first.")

    # Wait briefly for the disposable PostgreSQL service to accept connections.
    ready = False
    for _attempt in range(30):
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
        if result.returncode == 0 and result.stdout.strip() == "nexo_friend_group_test":
            ready = True
            break
        time.sleep(1)
    if not ready:
        raise SystemExit("The isolated PostgreSQL test database did not become ready.")

    print("1/4 Creating the isolated two-account Supabase-shaped fixture...")
    run_psql(database_url, file=FIXTURE)

    print("2/4 Installing current notification writer and push-enqueue function bodies...")
    writer_sql = extract_function(
        WRITER_SOURCE,
        "nexo_notifications_record",
        "p_priority smallint",
    )
    integer_writer_sql = extract_function(
        INTEGER_WRITER_SOURCE,
        "nexo_notifications_record",
        "p_priority integer",
    )
    push_helper_sql = extract_function(
        PUSH_HELPER_SOURCE,
        "nexo_push_enqueue_to_active_devices",
        "p_payload jsonb",
    )
    # Keep the actual enqueue implementation, but grant only the service role;
    # the migration's SECURITY DEFINER trigger handlers invoke it as owner.
    install_sql = "\n\n".join(
        [writer_sql, integer_writer_sql, push_helper_sql]
    ) + """
REVOKE ALL ON FUNCTION public.nexo_push_enqueue_to_active_devices(
    uuid, text, text, text, jsonb
) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.nexo_push_enqueue_to_active_devices(
    uuid, text, text, text, jsonb
) TO service_role;
"""
    run_psql(database_url, sql=install_sql)

    print("3/4 Applying the pending friend/group push migration to local PostgreSQL...")
    run_psql(database_url, file=PENDING_MIGRATION)

    print("4/4 Running two-account trigger, inbox, push-queue and safety assertions...")
    run_psql(database_url, file=ASSERTIONS)

    print(
        "PASS: PostgreSQL runtime integration completed. "
        "No Supabase remote, Vault credential or external HTTP service was used."
    )
    return 0


def shutil_which(command: str) -> str | None:
    # Avoid importing subprocess helpers just to check one executable.
    from shutil import which

    return which(command)


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except subprocess.CalledProcessError as exc:
        print(f"PostgreSQL integration failed (exit {exc.returncode}).", file=sys.stderr)
        raise SystemExit(exc.returncode)
