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

declare -A seen_prefixes=()
for file in "${files[@]}"; do
  name="${file##*/}"
  if [[ ! "$name" =~ ^([0-9]{14})_[a-z0-9][a-z0-9_]*\.sql$ ]]; then
    fail "invalid migration filename '$name'; expected YYYYMMDDHHMMSS_lower_snake_case.sql"
  fi
  prefix="${BASH_REMATCH[1]}"
  if [[ -n "${seen_prefixes[$prefix]:-}" ]]; then
    fail "duplicate timestamp prefix $prefix: '${seen_prefixes[$prefix]}' and '$name'"
  fi
  seen_prefixes["$prefix"]="$name"
done

echo "Migration filename guard passed: ${#files[@]} files; all 14-digit timestamp prefixes are unique."
