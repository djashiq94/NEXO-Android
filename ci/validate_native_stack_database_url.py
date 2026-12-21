#!/usr/bin/env python3
"""Validate and normalize the Supabase CLI's disposable native PostgreSQL URL."""
from __future__ import annotations

import sys
from urllib.parse import urlsplit, urlunsplit

PRODUCTION_PROJECT_REF = "ruerfdxpbywfyqtgzopi"


def validated_base_url(value: str) -> str:
    """Return a pathless admin URL only for the exact approved local endpoint."""
    try:
        parsed = urlsplit(value)
        hostname = (parsed.hostname or "").lower()
        port = parsed.port
        username = parsed.username
        database_path = parsed.path
    except ValueError:
        raise SystemExit("Safety stop: malformed native-stack URL.") from None

    allowed_port = port == 54322 or (
        port is not None and 20000 <= port <= 32767
    )
    if (
        PRODUCTION_PROJECT_REF in value.lower()
        or parsed.scheme not in {"postgres", "postgresql"}
        or hostname != "127.0.0.1"
        or not allowed_port
        or username != "postgres"
        or database_path != "/postgres"
        or parsed.query
        or parsed.fragment
    ):
        raise SystemExit(
            "Safety stop: native stack did not return an approved loopback endpoint."
        )

    return urlunsplit((parsed.scheme, parsed.netloc, "", "", ""))


def main() -> int:
    value = sys.argv[1] if len(sys.argv) == 2 else ""
    if not value:
        raise SystemExit("Safety stop: native-stack database URL is missing.")
    print(validated_base_url(value))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
