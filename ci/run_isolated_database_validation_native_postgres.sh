#!/usr/bin/env bash
# Run NEXO's focused database acceptance suites on a fresh local-only native stack.
set -Eeuo pipefail
ROOT="$(cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"
SUPABASE_CLI="supabase"
STACK_NAME="nexo-isolated-db-validation"
STACK_PROJECT_DIR="$(mktemp -d /tmp/nexo-db-validation.XXXXXX)"
STACK_ATTEMPTED=0
cleanup() {
  local destroyed=0
  if [[ "$STACK_ATTEMPTED" == "1" ]]; then
    if SUPABASE_EXPERIMENTAL_STACK=1 "$SUPABASE_CLI" stack destroy --workdir "$STACK_PROJECT_DIR" --stack "$STACK_NAME" --yes >/dev/null 2>&1; then destroyed=1; fi
    if [[ "$destroyed" == "1" ]]; then
      rm -rf -- "$STACK_PROJECT_DIR"
      echo "Disposable local PostgreSQL stack destroyed."
    else
      echo "WARNING: local stack cleanup was not confirmed." >&2
      echo "Retry with: SUPABASE_EXPERIMENTAL_STACK=1 $SUPABASE_CLI stack destroy --workdir '$STACK_PROJECT_DIR' --stack '$STACK_NAME' --yes" >&2
    fi
  else
    rm -rf -- "$STACK_PROJECT_DIR"
  fi
}
trap cleanup EXIT
for command in "$SUPABASE_CLI" psql python3; do
  command -v "$command" >/dev/null 2>&1 || { echo "Required command not found: $command" >&2; exit 1; }
done
if [[ "$(id -u)" == "0" ]] && [[ -z "$(printenv SUPABASE_NATIVE_POSTGRES_USER || true)" ]]; then
  echo "Run as a non-root user; native PostgreSQL refuses root initialization." >&2
  exit 1
fi
echo "=== Database-free safety and source checks ==="
python3 ci/test_friend_group_push_postgres_runner.py
python3 ci/test_friend_group_push_migration.py
python3 ci/test_legacy_feed_privacy_migration.py
python3 ci/test_legacy_feed_privacy_postgres_runner.py
python3 ci/test_isolated_database_native_runner.py
python3 ci/test_validate_native_stack_database_url.py
python3 ci/test_native_supabase_platform_preflight.py
python3 ci/test_migration_sql_token_compare.py
mkdir -p "$STACK_PROJECT_DIR/supabase"
echo "=== Starting a fresh disposable native PostgreSQL stack ==="
STACK_ATTEMPTED=1
if ! SUPABASE_EXPERIMENTAL_STACK=1 "$SUPABASE_CLI" stack start --workdir "$STACK_PROJECT_DIR" --stack "$STACK_NAME" --runtime native --exclude rest,auth,realtime,storage,functions,studio,mail,analytics,pooler --eager >/dev/null 2>&1; then
  echo "Native stack startup failed; no hosted database URL is configured." >&2
  exit 1
fi
STATUS_JSON="$(SUPABASE_EXPERIMENTAL_STACK=1 "$SUPABASE_CLI" stack status --workdir "$STACK_PROJECT_DIR" --stack "$STACK_NAME" --env --output-format json 2>/dev/null)"
ADMIN_URL="$(printf '%s' "$STATUS_JSON" | python3 -c '
import json,sys
data=json.load(sys.stdin)
env=data.get("env",data) if isinstance(data,dict) else {}
url=env.get("DB_URL") if isinstance(env,dict) else None
if not isinstance(url,str) or not url: raise SystemExit("Local stack did not export DB_URL.")
print(url)
')"
unset STATUS_JSON
BASE_URL="$(python3 ci/validate_native_stack_database_url.py "$ADMIN_URL")"
unset ADMIN_URL
echo "=== Read-only Supabase platform catalog preflight (diagnostic; missing services do not block focused suites) ==="
psql -X --no-psqlrc --set=ON_ERROR_STOP=1 --dbname "$BASE_URL/postgres" --file ci/postgres/native_supabase_platform_preflight.sql
create_test_db() {
  local name="$1" exists
  case "$name" in
    nexo_friend_group_test|nexo_legacy_feed_test) ;;
    *)
      echo "Safety stop: database name is not on the disposable test allowlist." >&2
      exit 1
      ;;
  esac
  exists="$(psql -X --no-psqlrc --set=ON_ERROR_STOP=1 --dbname "$BASE_URL/postgres" --tuples-only --no-align --command "SELECT 1 FROM pg_catalog.pg_database WHERE datname = '$name'")"
  if [[ -n "$exists" ]]; then echo "Safety stop: expected fresh database $name already exists." >&2; exit 1; fi
  psql -X --no-psqlrc --set=ON_ERROR_STOP=1 --dbname "$BASE_URL/postgres" --command "CREATE DATABASE $name" >/dev/null
}
create_test_db nexo_friend_group_test
create_test_db nexo_legacy_feed_test
export NEXO_FRIEND_GROUP_TEST_DATABASE_URL="$BASE_URL/nexo_friend_group_test"
export NEXO_LEGACY_FEED_TEST_DATABASE_URL="$BASE_URL/nexo_legacy_feed_test"
echo "=== Friend/group push PostgreSQL acceptance ==="
python3 ci/test_friend_group_push_postgres.py
echo "=== Legacy-feed privacy PostgreSQL acceptance ==="
python3 ci/test_legacy_feed_privacy_postgres.py
echo "PASS: both isolated PostgreSQL suites completed on disposable synthetic data."
