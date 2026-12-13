#!/usr/bin/env bash
# Run the friend/group push PostgreSQL integration against a fresh, local-only
# Supabase native stack. The stack lives outside the repository and is destroyed
# on exit, including when the integration assertions fail.
set -Eeuo pipefail

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

SUPABASE_CLI="${SUPABASE_CLI:-supabase}"
STACK_NAME="nexo-friend-group-push-test"
STACK_PROJECT_DIR="$(mktemp -d "${TMPDIR:-/tmp}/nexo-fgp-native.XXXXXX")"
STACK_ATTEMPTED=0

cleanup() {
    local destroy_ok=0

    if [[ "$STACK_ATTEMPTED" == "1" ]]; then
        if SUPABASE_EXPERIMENTAL_STACK_ENABLED=1 "$SUPABASE_CLI" stack destroy \
            --workdir "$STACK_PROJECT_DIR" \
            --stack "$STACK_NAME" \
            --yes >/dev/null 2>&1; then
            destroy_ok=1
        fi

        if [[ "$destroy_ok" == "1" ]]; then
            rm -rf -- "$STACK_PROJECT_DIR"
            echo "Local native PostgreSQL stack destroyed."
        else
            echo "WARNING: stack cleanup could not be confirmed." >&2
            echo "Retry with:" >&2
            echo "SUPABASE_EXPERIMENTAL_STACK_ENABLED=1 $SUPABASE_CLI stack destroy --workdir '$STACK_PROJECT_DIR' --stack '$STACK_NAME' --yes" >&2
        fi
    else
        rm -rf -- "$STACK_PROJECT_DIR"
    fi
}
trap cleanup EXIT

if ! command -v "$SUPABASE_CLI" >/dev/null 2>&1; then
    echo "Supabase CLI was not found. Install it before running this test." >&2
    exit 1
fi

if ! command -v psql >/dev/null 2>&1; then
    echo "PostgreSQL client psql is required. Install postgresql-client first." >&2
    exit 1
fi

if ! command -v python3 >/dev/null 2>&1; then
    echo "Python 3 is required." >&2
    exit 1
fi

if [[ "$(id -u)" == "0" && -z "${SUPABASE_NATIVE_POSTGRES_USER:-}" ]]; then
    echo "The Supabase native runtime cannot initialize PostgreSQL as root." >&2
    echo "Run Codespaces as its normal non-root user, or configure a dedicated" >&2
    echo "non-root SUPABASE_NATIVE_POSTGRES_USER as described by Supabase." >&2
    exit 1
fi

echo "=== Database-free safety and source checks ==="
python3 ci/test_friend_group_push_postgres_runner.py
python3 ci/test_friend_group_push_migration.py

mkdir -p "$STACK_PROJECT_DIR/supabase"

# A blank temporary workdir has no config or linked project. Supabase uses
# defaults and writes any stack lock/state outside the NEXO repository.
echo "=== Starting disposable native PostgreSQL only ==="
echo "Runtime: native | Stack: $STACK_NAME | Workdir: temporary directory"
STACK_ATTEMPTED=1
if ! SUPABASE_EXPERIMENTAL_STACK_ENABLED=1 "$SUPABASE_CLI" stack start \
    --workdir "$STACK_PROJECT_DIR" \
    --stack "$STACK_NAME" \
    --runtime native \
    --exclude rest,auth,realtime,storage,functions,studio,mail,analytics,pooler \
    --eager >/dev/null 2>&1; then
    echo "Native local stack startup failed. CLI startup output was suppressed because it can include generated local credentials." >&2
    echo "No hosted Supabase database URL is used by this script." >&2
    exit 1
fi

# Keep the CLI's locally generated DB URL in memory only; never echo it or write
# it into repository files, logs, or a dotenv file.
STATUS_JSON="$(SUPABASE_EXPERIMENTAL_STACK_ENABLED=1 "$SUPABASE_CLI" stack status \
    --workdir "$STACK_PROJECT_DIR" \
    --stack "$STACK_NAME" \
    --env \
    --output-format json 2>/dev/null)"

ADMIN_DATABASE_URL="$(printf '%s' "$STATUS_JSON" | python3 -c '
import json
import sys

data = json.load(sys.stdin)
env = data.get("env", data) if isinstance(data, dict) else {}
url = env.get("DB_URL") if isinstance(env, dict) else None
if not isinstance(url, str) or not url:
    raise SystemExit("Local stack did not export DB_URL.")
print(url)
')"
unset STATUS_JSON

TEST_DATABASE_URL="$(NEXO_LOCAL_ADMIN_DATABASE_URL="$ADMIN_DATABASE_URL" python3 - <<'PY'
import os
import sys
from urllib.parse import unquote, urlsplit, urlunsplit

production_ref = "ruerfdxpbywfyqtgzopi"
value = os.environ.get("NEXO_LOCAL_ADMIN_DATABASE_URL", "")
try:
    parsed = urlsplit(value)
    port = parsed.port
except ValueError:
    raise SystemExit("Safety stop: malformed local PostgreSQL endpoint.") from None

allowed_port = port == 54322 or (
    port is not None and 20000 <= port <= 32767
)
if (
    production_ref in value
    or parsed.scheme not in {"postgres", "postgresql"}
    or (parsed.hostname or "").lower() != "127.0.0.1"
    or not allowed_port
    or parsed.username != "postgres"
    or unquote(parsed.path.lstrip("/")) != "postgres"
    or parsed.query
    or parsed.fragment
):
    raise SystemExit("Safety stop: CLI did not return the expected local-only PostgreSQL endpoint.")

print(urlunsplit((parsed.scheme, parsed.netloc, "/nexo_friend_group_test", "", "")))
PY
)"
unset ADMIN_DATABASE_URL

# Each run receives a unique temporary project identity and an empty new stack.
# Refuse an unexpected pre-existing test database rather than dropping it.
EXISTING_TEST_DB="$(psql -X --no-psqlrc --set=ON_ERROR_STOP=1 \
    --dbname "$TEST_DATABASE_URL" --tuples-only --no-align \
    --command "SELECT 1 FROM pg_catalog.pg_database WHERE datname = 'nexo_friend_group_test'" 2>/dev/null || true)"
if [[ -n "$EXISTING_TEST_DB" ]]; then
    echo "Safety stop: expected a fresh test database, but one already exists." >&2
    exit 1
fi

# Derive the admin URL by changing only the database path; all host/port/user
# assertions above are performed before this command is allowed to run.
ADMIN_DATABASE_URL="${TEST_DATABASE_URL%/nexo_friend_group_test}/postgres"
psql -X --no-psqlrc --set=ON_ERROR_STOP=1 \
    --dbname "$ADMIN_DATABASE_URL" \
    --command "CREATE DATABASE nexo_friend_group_test" >/dev/null
unset ADMIN_DATABASE_URL

export NEXO_FRIEND_GROUP_TEST_DATABASE_URL="$TEST_DATABASE_URL"
unset TEST_DATABASE_URL

echo "=== Applying and validating the pending migration on local PostgreSQL ==="
python3 ci/test_friend_group_push_postgres.py

echo "PASS: isolated native PostgreSQL friend/group push integration completed."
echo "The local database used synthetic test identities, an empty Vault, and a local HTTP capture shim."
echo "No production Supabase project, production secret, FCM dispatch, or APK build was used."
