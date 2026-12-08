#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CHECKER="$SCRIPT_DIR/check-migration-filenames.sh"
TMP_ROOT="$(mktemp -d)"
trap 'rm -rf "$TMP_ROOT"' EXIT
FIXTURE="$TMP_ROOT/migrations"
mkdir -p "$FIXTURE"

touch \
  "$FIXTURE/20261202100000_nexo_call_participant_leave_finalize.sql" \
  "$FIXTURE/20261202100000_nexo_custom_friend_list_audience.sql" \
  "$FIXTURE/20261202120000_nexo_call_atomic_lifecycle_transitions.sql" \
  "$FIXTURE/20261202120000_nexo_member_follow_list_view.sql" \
  "$FIXTURE/20261202130000_nexo_call_transition_preserve_historical_join.sql" \
  "$FIXTURE/20261202130000_nexo_chat_theme_preferences.sql" \
  "$FIXTURE/20261202130000_nexo_posts_comment_management.sql" \
  "$FIXTURE/20261202140000_nexo_conversation_shared_albums.sql" \
  "$FIXTURE/20261202140000_nexo_read_receipt_privacy.sql" \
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
expect_failure "new duplicate timestamp" bash "$CHECKER" "$FIXTURE"
rm "$FIXTURE/20261208093000_nexo_duplicate_version.sql"

touch "$FIXTURE/not_a_timestamp_migration.sql"
expect_failure "malformed migration filename" bash "$CHECKER" "$FIXTURE"
rm "$FIXTURE/not_a_timestamp_migration.sql"

rm "$FIXTURE/20261202130000_nexo_posts_comment_management.sql"
expect_failure "changed legacy collision group" bash "$CHECKER" "$FIXTURE"
touch "$FIXTURE/20261202130000_nexo_posts_comment_management.sql"

touch "$FIXTURE/20261202130000_nexo_unapproved_fourth_file.sql"
expect_failure "extra file in legacy collision group" bash "$CHECKER" "$FIXTURE"

echo "Migration filename guard tests passed: baseline accepted; new duplicate, malformed name and legacy-group changes rejected."
