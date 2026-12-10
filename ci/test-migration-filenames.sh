#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CHECKER="$SCRIPT_DIR/check-migration-filenames.sh"
TMP_ROOT="$(mktemp -d)"
trap 'rm -rf "$TMP_ROOT"' EXIT
FIXTURE="$TMP_ROOT/migrations"
mkdir -p "$FIXTURE"

touch \
  "$FIXTURE/20261201102602_nexo_posts_comments_read.sql" \
  "$FIXTURE/20261201120000_posts_foundation.sql" \
  "$FIXTURE/20261207090000_nexo_friend_request_group_invitation_push.sql" \
  "$FIXTURE/20261208093000_nexo_new_feature.sql"

bash "$CHECKER" "$FIXTURE"

expect_failure() {
  local description="$1"
  shift
  if "$@" >/dev/null 2>&1; then
    echo "Migration filename guard test failed: $description was accepted." >&2
    exit 1
  fi
}

touch "$FIXTURE/20261208093000_nexo_duplicate_version.sql"
expect_failure "duplicate timestamp prefix" bash "$CHECKER" "$FIXTURE"
rm "$FIXTURE/20261208093000_nexo_duplicate_version.sql"

touch "$FIXTURE/not_a_timestamp_migration.sql"
expect_failure "malformed migration filename" bash "$CHECKER" "$FIXTURE"

echo "Migration filename guard tests passed: unique baseline accepted; duplicate timestamp and malformed filename rejected."
