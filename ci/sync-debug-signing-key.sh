#!/usr/bin/env bash
set -euo pipefail
set +x

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
REPO="djashiq94/NEXO-Android"
KEYSTORE="${HOME}/.android/debug.keystore"
APK="${ROOT_DIR}/app/build/outputs/apk/debug/app-universal-debug.apk"
ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"

for command_name in gh keytool base64; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "Required command not found: $command_name" >&2
    exit 1
  }
done

if [[ ! -s "$KEYSTORE" ]]; then
  echo "The Codespaces debug keystore was not found at $KEYSTORE." >&2
  echo "Do not generate a replacement: it would not match the APK already installed." >&2
  exit 1
fi

if [[ ! -s "$APK" ]]; then
  echo "The previously built APK was not found at $APK." >&2
  echo "Rebuild the current installed version in this same Codespace before exporting its signing key." >&2
  exit 1
fi

APKSIGNER="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner -perm -u+x 2>/dev/null | sort -V | tail -n 1)"
if [[ -z "$APKSIGNER" ]]; then
  echo "Android apksigner was not found under $ANDROID_HOME/build-tools." >&2
  exit 1
fi

KEY_FINGERPRINT="$(keytool -list -v -keystore "$KEYSTORE" -storepass android -alias androiddebugkey 2>/dev/null \
  | awk -F': ' '/SHA256:/{print $2; exit}' | tr -d ':' | tr '[:upper:]' '[:lower:]')"
APK_FINGERPRINT="$("$APKSIGNER" verify --print-certs "$APK" 2>/dev/null \
  | sed -n 's/^Signer #1 certificate SHA-256 digest: //p' | head -n 1 \
  | tr -d ':' | tr '[:upper:]' '[:lower:]')"

if [[ -z "$KEY_FINGERPRINT" || -z "$APK_FINGERPRINT" || "$KEY_FINGERPRINT" != "$APK_FINGERPRINT" ]]; then
  echo "The local debug keystore does not match the APK artifact's signing certificate." >&2
  echo "Keystore fingerprint: ${KEY_FINGERPRINT:-unavailable}" >&2
  echo "APK fingerprint:      ${APK_FINGERPRINT:-unavailable}" >&2
  echo "No GitHub secret was changed. Do not uninstall the currently installed app." >&2
  exit 1
fi

echo "Verified the Codespaces keystore matches the existing APK."
echo "Signing certificate SHA-256: $KEY_FINGERPRINT"
echo "Checking the stored GitHub CLI login for $REPO..."
if ! env -u GH_TOKEN -u GITHUB_TOKEN gh auth status --hostname github.com >/dev/null 2>&1; then
  echo "One-time GitHub authorization is required. Complete the browser/device-code sign-in when prompted."
  env -u GH_TOKEN -u GITHUB_TOKEN gh auth login --hostname github.com --web --scopes repo,codespace
else
  env -u GH_TOKEN -u GITHUB_TOKEN gh auth refresh --hostname github.com --scopes repo,codespace
fi
env -u GH_TOKEN -u GITHUB_TOKEN gh auth status --hostname github.com >/dev/null

echo "Uploading the keystore as an Actions repository secret and a Codespaces user secret restricted to $REPO..."
echo "The keystore bytes will not be printed or committed."
base64 -w 0 "$KEYSTORE" | env -u GH_TOKEN -u GITHUB_TOKEN gh secret set NEXO_DEBUG_KEYSTORE_BASE64 --app actions --repo "$REPO"
base64 -w 0 "$KEYSTORE" | env -u GH_TOKEN -u GITHUB_TOKEN gh secret set NEXO_DEBUG_KEYSTORE_BASE64 --app codespaces --user --repos "$REPO"

# Keep a local, non-secret fingerprint marker so the release script can refuse
# to publish before this same signing identity has been handed to both services.
printf '%s\n' "$KEY_FINGERPRINT" > "$HOME/.android/nexo-debug-key-github-synced.sha256"
chmod 600 "$HOME/.android/nexo-debug-key-github-synced.sha256"

echo "Completed. GitHub Actions and future NEXO Codespaces can now restore the same debug signing certificate."
