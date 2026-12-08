#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
MIGRATIONS_DIR="${1:-$ROOT_DIR/supabase/migrations}"

fail() {
  echo "Migration filename guard: $*" >&2
  exit 1
}

[[ -d "$MIGRATIONS_DIR" ]] || fail "migration directory not found: $MIGRATIONS_DIR"

shopt -s nullglob
files=("$MIGRATIONS_DIR"/*.sql)
(("${#files[@]}" > 0)) || fail "no top-level SQL migration files found in $MIGRATIONS_DIR"

declare -A groups=()
for file in "${files[@]}"; do
  name="${file##*/}"
  if [[ ! "$name" =~ ^([0-9]{14})_[a-z0-9][a-z0-9_]*\.sql$ ]]; then
    fail "invalid migration filename '$name'; expected YYYYMMDDHHMMSS_lower_snake_case.sql"
  fi
  prefix="${BASH_REMATCH[1]}"
  groups["$prefix"]+="${name}"$'\n'
done

assert_legacy_group() {
  local prefix="$1"
  shift
  local expected actual
  expected="$(printf '%s\n' "$@" | LC_ALL=C sort)"
  actual="$(printf '%s' "${groups[$prefix]:-}" | sed '/^$/d' | LC_ALL=C sort)"
  if [[ "$actual" != "$expected" ]]; then
    echo "Migration filename guard: historical collision group $prefix changed." >&2
    echo "Expected:" >&2
    printf '  %s\n' "$@" >&2
    echo "Found:" >&2
    if [[ -n "$actual" ]]; then
      while IFS= read -r item; do printf '  %s\n' "$item" >&2; done <<< "$actual"
    else
      echo "  (none)" >&2
    fi
    exit 1
  fi
}

# These exact collisions pre-date this guard and are retained as historical
# facts. Do not add files to them or change their membership as a workaround.
assert_legacy_group "20261202100000" \
  "20261202100000_nexo_call_participant_leave_finalize.sql" \
  "20261202100000_nexo_custom_friend_list_audience.sql"
assert_legacy_group "20261202120000" \
  "20261202120000_nexo_call_atomic_lifecycle_transitions.sql" \
  "20261202120000_nexo_member_follow_list_view.sql"
assert_legacy_group "20261202130000" \
  "20261202130000_nexo_call_transition_preserve_historical_join.sql" \
  "20261202130000_nexo_chat_theme_preferences.sql" \
  "20261202130000_nexo_posts_comment_management.sql"
assert_legacy_group "20261202140000" \
  "20261202140000_nexo_conversation_shared_albums.sql" \
  "20261202140000_nexo_read_receipt_privacy.sql"

for prefix in "${!groups[@]}"; do
  count="$(printf '%s' "${groups[$prefix]}" | awk 'END { print NR }')"
  if (( count > 1 )); then
    case "$prefix" in
      20261202100000|20261202120000|20261202130000|20261202140000)
        ;;
      *)
        fail "unexpected duplicate timestamp prefix $prefix; assign a unique 14-digit migration version"
        ;;
    esac
  fi
done

echo "Migration filename guard passed: ${#files[@]} files; only the four documented legacy collision groups remain."
