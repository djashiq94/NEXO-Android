#!/usr/bin/env bash
set -euo pipefail
set +x

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DENO_VERSION="2.9.8"
DENO_BIN_DIR="$HOME/.local/bin"
DENO_BIN="$DENO_BIN_DIR/deno"
DENO_CHECKSUM_FILE="$HOME/.local/share/nexo-deno-$DENO_VERSION.sha256"

for command_name in curl sha256sum unzip install head awk; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "Required command not found for the pinned Deno runner: $command_name" >&2
    exit 1
  }
done

case "$(uname -m)" in
  x86_64)
    DENO_TARGET="x86_64-unknown-linux-gnu"
    DENO_ARCHIVE_SHA256="e890975bc2549807bbcc0b584ffafda72cc7c93349dd99c80483dd784f6c4609"
    ;;
  aarch64|arm64)
    DENO_TARGET="aarch64-unknown-linux-gnu"
    DENO_ARCHIVE_SHA256="d49596c20b9788cf8f5d8ddf644103d4bde56ed239753f0bdb92ba9361d51905"
    ;;
  *)
    echo "Unsupported Codespaces architecture for the pinned Deno runtime: $(uname -m)" >&2
    exit 1
    ;;
esac

mkdir -p "$DENO_BIN_DIR" "$HOME/.local/share"
export PATH="$DENO_BIN_DIR:$PATH"

deno_is_verified() {
  [[ -x "$DENO_BIN" && -s "$DENO_CHECKSUM_FILE" ]] || return 1
  [[ "$("$DENO_BIN" --version | head -n 1)" == "deno $DENO_VERSION "* ]] || return 1
  local expected actual
  expected="$(cat "$DENO_CHECKSUM_FILE")"
  actual="$(sha256sum "$DENO_BIN" | awk '{print $1}')"
  [[ "$expected" == "$actual" ]]
}

if deno_is_verified; then
  echo "Reusing checksum-verified Deno $DENO_VERSION."
else
  echo "Installing checksum-pinned Deno $DENO_VERSION for $DENO_TARGET..."
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf "$TMP_DIR"' EXIT
  ARCHIVE="$TMP_DIR/deno.zip"
  URL="https://github.com/denoland/deno/releases/download/v$DENO_VERSION/deno-$DENO_TARGET.zip"
  curl --fail --silent --show-error --location "$URL" -o "$ARCHIVE"
  printf '%s  %s\n' "$DENO_ARCHIVE_SHA256" "$ARCHIVE" | sha256sum --check --status || {
    echo "Deno $DENO_VERSION archive checksum verification failed." >&2
    exit 1
  }
  mkdir -p "$TMP_DIR/unpacked"
  unzip -q "$ARCHIVE" -d "$TMP_DIR/unpacked"
  [[ -s "$TMP_DIR/unpacked/deno" ]] || {
    echo "The verified Deno archive did not contain the expected executable." >&2
    exit 1
  }
  install -m 0755 "$TMP_DIR/unpacked/deno" "$DENO_BIN"
  sha256sum "$DENO_BIN" | awk '{print $1}' > "$DENO_CHECKSUM_FILE"
  trap - EXIT
  rm -rf "$TMP_DIR"
fi

"$DENO_BIN" --version

echo "Running pure NEXO Edge Function/security Deno tests..."
cd "$ROOT_DIR"
"$DENO_BIN" test \
  supabase/functions/nexo-call-session/security_test.ts \
  supabase/functions/_shared/nexo_push_payload_test.ts \
  supabase/functions/_shared/nexo_registration_client_ip_test.ts \
  supabase/functions/_shared/nexo_post_thumbnail_rules_test.ts \
  supabase/tests/integration_test_safety_test.ts

echo "All pure NEXO Deno unit/security guard tests passed."
