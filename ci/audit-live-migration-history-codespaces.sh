#!/usr/bin/env bash
set -euo pipefail
set +x

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROJECT_REF="ruerfdxpbywfyqtgzopi"
EXPECTED_LIVE_ROWS=112

fail() {
  echo "NEXO migration-history audit: $*" >&2
  exit 1
}

# This Codespaces network is IPv4-only. Require Supavisor session mode before
# installing the CLI so a missing secret never falls back to the IPv6 endpoint.
[[ -n "${NEXO_SUPABASE_DB_URL:-}" ]] || fail "NEXO_SUPABASE_DB_URL is required in this IPv4-only Codespace. Add the NEXO Session Pooler URL as a Codespaces secret, then stop and restart the Codespace."
[[ "$NEXO_SUPABASE_DB_URL" =~ ^postgres(ql)?:// ]] || fail "NEXO_SUPABASE_DB_URL must be a PostgreSQL connection URL."
[[ "$NEXO_SUPABASE_DB_URL" == *".pooler.supabase.com:5432/"* ]] || fail "NEXO_SUPABASE_DB_URL must use the Supabase shared Session Pooler host on port 5432 (not the direct endpoint or transaction pooler)."


# Prefer an explicitly installed CLI. Otherwise use an ephemeral npm-cache
# install so this audit does not modify package.json, lockfiles or node_modules.
SUPABASE_CMD=()
if command -v supabase >/dev/null 2>&1; then
  SUPABASE_CMD=(supabase)
elif command -v npx >/dev/null 2>&1 && command -v node >/dev/null 2>&1; then
  NODE_MAJOR="$(node -p 'Number(process.versions.node.split(".")[0])' 2>/dev/null || echo 0)"
  [[ "$NODE_MAJOR" -ge 20 ]] || fail "Supabase CLI via npx requires Node.js 20 or later; detected major version $NODE_MAJOR."
  SUPABASE_CMD=(npx --yes --package supabase@latest supabase)
  echo "Supabase CLI is not installed globally; using the npm-cache CLI via npx (Node.js $NODE_MAJOR)."
elif command -v curl >/dev/null 2>&1; then
  # Codespaces images may omit both Supabase CLI and Node.js. Use Supabase's
  # official checksum-verifying installer, isolated under /tmp.
  BOOTSTRAP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/nexo-supabase-cli.XXXXXX")"
  trap 'rm -rf "$BOOTSTRAP_DIR"' EXIT
  INSTALLER="$BOOTSTRAP_DIR/install-supabase-cli.sh"
  echo "Supabase CLI and Node.js are unavailable; bootstrapping the official Linux CLI into a temporary directory."
  curl -fsSL https://raw.githubusercontent.com/supabase/cli/main/install -o "$INSTALLER" || fail "Could not download the official Supabase CLI installer."
  bash -n "$INSTALLER" || fail "Downloaded Supabase CLI installer failed its shell syntax check."
  bash "$INSTALLER" --install-dir "$BOOTSTRAP_DIR/bin" --no-modify-path
  [[ -x "$BOOTSTRAP_DIR/bin/supabase" ]] || fail "The official installer did not produce a Supabase CLI executable."
  SUPABASE_CMD=("$BOOTSTRAP_DIR/bin/supabase")
else
  fail "Supabase CLI is unavailable and curl is not installed; cannot bootstrap the official CLI."
fi

command -v python3 >/dev/null 2>&1 || fail "python3 is required."
echo "Running migration SQL token-comparator unit tests..."
python3 "$ROOT_DIR/ci/test_migration_sql_token_compare.py"
[[ -d "$ROOT_DIR/supabase/migrations" ]] || fail "supabase/migrations directory was not found."
[[ -f "$ROOT_DIR/docs/MIGRATION_RECONCILIATION.csv" ]] || fail "migration reconciliation CSV was not found."

CLI_VERSION="$("${SUPABASE_CMD[@]}" --version 2>&1 | tail -n 1)"
FETCH_HELP="$("${SUPABASE_CMD[@]}" migration fetch --help 2>&1 || true)"
LIST_HELP="$("${SUPABASE_CMD[@]}" migration list --help 2>&1 || true)"
if ! grep -q -- '--remote' <<< "$FETCH_HELP" || ! grep -q -- '--remote' <<< "$LIST_HELP"; then
  fail "the current workflow requires a Supabase CLI exposing --remote on fetch and list. Detected: $CLI_VERSION"
fi

# Use the configured shared Session Pooler (Supavisor) for both
# read-only history commands. Never print or store the connection URL.
REMOTE_TARGET="--remote=$NEXO_SUPABASE_DB_URL"
echo "Using the configured Supabase Session Pooler for IPv4-compatible read-only history access (connection details redacted)."

# All fetched SQL is kept outside the repository migration directory.
AUDIT_DIR="$(mktemp -d "${TMPDIR:-/tmp}/nexo-migration-audit.XXXXXX")"
mkdir -p "$AUDIT_DIR/supabase/migrations"
# NEXO intentionally has no committed Supabase local-stack config. The audit
# needs only a valid CLI project directory; its explicit --remote target below
# selects the hosted project. Keep this minimal config isolated in /tmp.
cat > "$AUDIT_DIR/supabase/config.jsonc" <<'CONFIG'
{
  "$schema": "https://supabase.com/schemas/config/v1.json",
  "project_id": "nexo-migration-audit"
}
CONFIG

cat > "$AUDIT_DIR/README.txt" <<INFO
NEXO live migration-history audit
Project ref: $PROJECT_REF
Supabase CLI: $CLI_VERSION
Fetched at UTC: $(date -u +%Y-%m-%dT%H:%M:%SZ)

This temporary workspace contains fetched migration SQL and comparison evidence.
It does not modify the repository migration directory or run repair, push, DDL,
or data writes.
INFO

(
  cd "$AUDIT_DIR"
  echo "Fetching applied migration SQL from remote project $PROJECT_REF..."
  "${SUPABASE_CMD[@]}" migration fetch "$REMOTE_TARGET" 2>&1 | tee "$AUDIT_DIR/fetch.log"
  echo "Listing the remote migration history..."
  "${SUPABASE_CMD[@]}" migration list "$REMOTE_TARGET" 2>&1 | tee "$AUDIT_DIR/list.log"
)

FETCHED_COUNT="$(find "$AUDIT_DIR/supabase/migrations" -maxdepth 1 -type f -name '*.sql' | wc -l | tr -d ' ')"
[[ "$FETCHED_COUNT" == "$EXPECTED_LIVE_ROWS" ]] || fail "expected $EXPECTED_LIVE_ROWS fetched SQL files, found $FETCHED_COUNT. Evidence preserved at $AUDIT_DIR"

python3 - "$ROOT_DIR" "$AUDIT_DIR" "$PROJECT_REF" "$CLI_VERSION" "$EXPECTED_LIVE_ROWS" <<'PY'
from __future__ import annotations
import csv, hashlib, json, pathlib, sys
from datetime import datetime, timezone

root, audit = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
project_ref, cli_version, expected = sys.argv[3], sys.argv[4], int(sys.argv[5])
source_dir = root / "supabase" / "migrations"
fetched_dir = audit / "supabase" / "migrations"
with (root / "docs" / "MIGRATION_RECONCILIATION.csv").open("r", encoding="utf-8-sig", newline="") as handle:
    rows = list(csv.DictReader(handle))

required = {"local_file", "live_version", "live_name", "version_and_name_exact", "notes"}
if not rows or not required.issubset(rows[0]):
    raise SystemExit("Migration reconciliation CSV is missing required columns.")
mapped = [r for r in rows if r["live_version"].strip() and r["live_name"].strip()]
files = sorted(fetched_dir.glob("*.sql"))
if len(mapped) != expected or len(files) != expected:
    raise SystemExit(f"Expected {expected} mappings/files; found {len(mapped)} mappings and {len(files)} fetched files.")

seen = set()
records = []
counts = {"exact_byte_match": 0, "source_differs": 0, "no_tracked_source": 0, "tracked_source_missing": 0, "missing_fetched_file": 0}
for row in mapped:
    version, name = row["live_version"].strip(), row["live_name"].strip()
    key = (version, name)
    if key in seen:
        raise SystemExit(f"Duplicate CSV live mapping: {version} / {name}")
    seen.add(key)
    expected_file = fetched_dir / f"{version}_{name}.sql"
    if expected_file.is_file():
        fetched = expected_file
    else:
        candidates = list(fetched_dir.glob(f"{version}_*.sql"))
        if len(candidates) != 1:
            status = "missing_fetched_file"
            counts[status] += 1
            records.append({"live_version":version,"live_name":name,"local_file":row["local_file"],"fetched_file":"","comparison":status,"tracked_sha256":"","fetched_sha256":""})
            continue
        fetched = candidates[0]

    local_name = row["local_file"].strip()
    fetched_hash = hashlib.sha256(fetched.read_bytes()).hexdigest()
    if not local_name:
        status, local_hash = "no_tracked_source", ""
    else:
        local = source_dir / local_name
        if not local.is_file():
            status, local_hash = "tracked_source_missing", ""
        else:
            local_bytes, fetched_bytes = local.read_bytes(), fetched.read_bytes()
            local_hash = hashlib.sha256(local_bytes).hexdigest()
            status = "exact_byte_match" if local_bytes == fetched_bytes else "source_differs"
    counts[status] += 1
    records.append({"live_version":version,"live_name":name,"local_file":local_name,"fetched_file":fetched.name,"comparison":status,"tracked_sha256":local_hash,"fetched_sha256":fetched_hash})

report = audit / "source-comparison.csv"
with report.open("w", encoding="utf-8", newline="") as handle:
    writer = csv.DictWriter(handle, fieldnames=list(records[0]))
    writer.writeheader()
    writer.writerows(records)
summary = {
    "project_ref": project_ref,
    "cli_version": cli_version,
    "fetched_at_utc": datetime.now(timezone.utc).isoformat(),
    "expected_live_rows": expected,
    "fetched_files": len(files),
    "csv_live_mappings": len(mapped),
    **counts,
    "comparison_csv": str(report),
    "scope": "read-only remote fetch; no migration replay, repair, push or production DDL"
}
(audit / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
print(json.dumps(summary, indent=2))
print(f"Evidence preserved in {audit}")
PY

echo "Comparing fetched SQL with mapped tracked sources at the token level..."
python3 "$ROOT_DIR/ci/compare_migration_sql_tokens.py" \
  --repo-root "$ROOT_DIR" \
  --fetched-dir "$AUDIT_DIR/supabase/migrations" \
  --csv "$ROOT_DIR/docs/MIGRATION_RECONCILIATION.csv" \
  --output-dir "$AUDIT_DIR" \
  --expected-count "$EXPECTED_LIVE_ROWS"

echo "Migration source comparison finished. No database mutation command was run."
