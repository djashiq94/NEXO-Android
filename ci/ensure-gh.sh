#!/usr/bin/env bash
# Install GitHub CLI from the OS package when available, otherwise from the
# official GitHub CLI release archive with SHA-256 verification.
set -euo pipefail

if command -v gh >/dev/null 2>&1; then
  return 0 2>/dev/null || exit 0
fi

LOCAL_BIN="$HOME/.local/bin"
mkdir -p "$LOCAL_BIN"
echo "GitHub CLI (gh) is missing. Installing it..."

if command -v apt-get >/dev/null 2>&1 && command -v sudo >/dev/null 2>&1; then
  if sudo apt-get update && sudo apt-get install -y gh; then
    hash -r
    if command -v gh >/dev/null 2>&1; then
      return 0 2>/dev/null || exit 0
    fi
  fi
  echo "OS package installation unavailable; using the official release archive."
fi

for required in curl python3 tar sha256sum; do
  command -v "$required" >/dev/null 2>&1 || {
    echo "Cannot bootstrap GitHub CLI: required utility '$required' is missing." >&2
    return 1 2>/dev/null || exit 1
  }
done

machine="$(uname -m)"
case "$machine" in
  x86_64|amd64) arch="amd64" ;;
  aarch64|arm64) arch="arm64" ;;
  *)
    echo "Automatic GitHub CLI installation does not support architecture: $machine" >&2
    return 1 2>/dev/null || exit 1
    ;;
esac

release_json="$(curl -fsSL https://api.github.com/repos/cli/cli/releases/latest)"
read -r archive_name checksum_name archive_url checksum_url < <(
  RELEASE_JSON="$release_json" ARCH="$arch" python3 - <<'PY'
import json, os
release = json.loads(os.environ["RELEASE_JSON"])
version = release["tag_name"].lstrip("v")
prefix = f"gh_{version}_linux_{os.environ['ARCH']}"
assets = {asset["name"]: asset["browser_download_url"] for asset in release.get("assets", [])}
archive = prefix + ".tar.gz"
checksums = f"gh_{version}_checksums.txt"
if archive not in assets or checksums not in assets:
    raise SystemExit("The official GitHub CLI release is missing its archive or checksum file.")
print(archive, checksums, assets[archive], assets[checksums])
PY
)

temp_dir="$(mktemp -d)"
cleanup_gh_install() { rm -rf "$temp_dir"; }
trap cleanup_gh_install RETURN
curl -fsSL "$archive_url" -o "$temp_dir/$archive_name"
curl -fsSL "$checksum_url" -o "$temp_dir/$checksum_name"
(cd "$temp_dir" && grep -F "  $archive_name" "$checksum_name" | sha256sum -c -)
tar -xzf "$temp_dir/$archive_name" -C "$temp_dir"
install -m 0755 "$temp_dir/${archive_name%.tar.gz}/bin/gh" "$LOCAL_BIN/gh"
export PATH="$LOCAL_BIN:$PATH"
hash -r
command -v gh >/dev/null 2>&1 || {
  echo "GitHub CLI installation did not complete successfully." >&2
  return 1 2>/dev/null || exit 1
}
echo "Installed $(gh --version | head -n 1)"
