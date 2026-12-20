#!/usr/bin/env bash
set -euo pipefail
set +x

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

echo "Checking the migration filename baseline..."
bash "$ROOT_DIR/ci/test-migration-filenames.sh"
bash "$ROOT_DIR/ci/check-migration-filenames.sh"

# Keep the optional read-only Supabase history audit helper syntactically valid.
bash -n "$ROOT_DIR/ci/audit-live-migration-history-codespaces.sh"

# Verify the checked-in Gradle Wrapper JAR before executing repository build logic.
GRADLE_WRAPPER_JAR="$ROOT_DIR/gradle/wrapper/gradle-wrapper.jar"
GRADLE_WRAPPER_JAR_SHA256="497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7"
if [[ ! -s "$GRADLE_WRAPPER_JAR" ]] || ! printf '%s  %s\n' "$GRADLE_WRAPPER_JAR_SHA256" "$GRADLE_WRAPPER_JAR" | sha256sum --check --status; then
  echo "The Gradle Wrapper JAR is missing or does not match the official Gradle 9.5.0 checksum." >&2
  echo "Refusing to execute an unverified build wrapper." >&2
  exit 1
fi
echo "Verified the official Gradle 9.5.0 Wrapper JAR checksum."

export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
GRADLE="$ROOT_DIR/gradlew"
chmod +x "$GRADLE"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Android build tools are incomplete; running repository setup..."
  test -f ".devcontainer/setup-android.sh"
  bash .devcontainer/setup-android.sh
  # Re-read the environment after setup has resolved JAVA_HOME and PATH.
  source "$HOME/.bashrc"
  export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
  chmod +x "$GRADLE"
  export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
fi

if [[ ! -x "$GRADLE" ]]; then
  echo "The repository Gradle wrapper is not executable: $GRADLE." >&2
  exit 1
fi
if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Android SDK setup did not produce sdkmanager." >&2
  exit 1
fi

for command_name in curl python3 keytool base64 sha256sum unzip; do
  command -v "$command_name" >/dev/null 2>&1 || {
    echo "Required command not found: $command_name" >&2
    exit 1
  }
done

echo "Checking the Deno test runner script syntax..."
bash -n "$ROOT_DIR/ci/test-deno-codespaces.sh"
echo "Running pure Edge Function and security Deno tests..."
bash "$ROOT_DIR/ci/test-deno-codespaces.sh"

# Some slim Codespaces images ship /usr/bin/python3 without its standard
# library package. Fail early and repair the distro package before any JSON
# parsing is attempted later in this script.
if ! python3 -c 'import json; print("Python JSON standard library: OK")' >/dev/null 2>&1; then
  echo "Python's standard-library json module is missing; repairing Python packages..."
  if ! command -v sudo >/dev/null 2>&1 || ! command -v apt-get >/dev/null 2>&1; then
    echo "Cannot repair Python automatically: sudo and apt-get are required." >&2
    exit 1
  fi
  sudo apt-get update
  sudo apt-get install --reinstall -y python3 python3.11 libpython3.11-stdlib
  python3 -c 'import json; print("Python JSON standard library: OK")'
fi

echo "Validating the checked-in migration reconciliation report..."
python3 "$ROOT_DIR/ci/test_migration_reconciliation_guard.py"
python3 "$ROOT_DIR/ci/migration_reconciliation_guard.py"
python3 "$ROOT_DIR/ci/test_migration_sql_token_compare.py"
echo "Checking the database security-invariant SQL structure..."
python3 "$ROOT_DIR/ci/test_security_invariants_structure.py"
python3 "$ROOT_DIR/ci/test_friend_group_push_migration.py"
echo "Checking shared NEXO dialog component usage..."
python3 "$ROOT_DIR/ci/test_shared_design_system_dialogs.py"

if [[ "$(git branch --show-current)" != "main" ]]; then
  echo "Release builds must be created from the main branch." >&2
  exit 1
fi
if ! git diff --quiet || ! git diff --cached --quiet; then
  echo "Tracked source changes are present. Commit/push them to main before publishing." >&2
  exit 1
fi

echo "Restoring the approved NEXO launcher icon resources..."
unzip -o NEXO-Android-Icon-Resources.zip -d .

BUILD_SHA="$(git rev-parse HEAD)"
VERSION_DAY="$(date -u +%Y%m%d)"
APPWRITE_MANIFEST_URL="https://sgp.cloud.appwrite.io/v1/tablesdb/nexo_main/tables/nexo_releases/rows/latest"
LEGACY_MANIFEST_URL="https://ruerfdxpbywfyqtgzopi.supabase.co/storage/v1/object/public/nexo-app-updates/latest.json"
LATEST_VERSION_CODE=0
APPWRITE_MANIFEST_FILE="$(mktemp)"
LEGACY_MANIFEST_FILE="$(mktemp)"
trap 'rm -f "$APPWRITE_MANIFEST_FILE" "$LEGACY_MANIFEST_FILE"' EXIT

APPWRITE_STATUS="$(curl --silent --show-error --location --output "$APPWRITE_MANIFEST_FILE" --write-out '%{http_code}' \
  -H "X-Appwrite-Project: 6b2763a8000a2cf88760" \
  "$APPWRITE_MANIFEST_URL?nocache=$(date +%s)")"
if [[ "$APPWRITE_STATUS" == "200" ]]; then
  APPWRITE_VERSION_CODE="$(python3 - "$APPWRITE_MANIFEST_FILE" <<'PY'
import json,sys
row=json.load(open(sys.argv[1]))
raw=row.get("manifest_json") or (row.get("data") or {}).get("manifest_json")
manifest=json.loads(raw) if isinstance(raw,str) else {}
print(int(manifest.get("version_code",0)))
PY
)"
  LATEST_VERSION_CODE="$APPWRITE_VERSION_CODE"
elif [[ "$APPWRITE_STATUS" != "404" ]]; then
  echo "Could not read the Appwrite release manifest (HTTP $APPWRITE_STATUS)." >&2
  exit 1
fi

LEGACY_STATUS="$(curl --silent --show-error --location --output "$LEGACY_MANIFEST_FILE" --write-out '%{http_code}' \
  "$LEGACY_MANIFEST_URL?nocache=$(date +%s)")"
if [[ "$LEGACY_STATUS" == "200" ]]; then
  LEGACY_VERSION_CODE="$(python3 -c 'import json,sys; print(int(json.load(open(sys.argv[1])).get("version_code",0)))' "$LEGACY_MANIFEST_FILE")"
  if (( LEGACY_VERSION_CODE > LATEST_VERSION_CODE )); then
    LATEST_VERSION_CODE="$LEGACY_VERSION_CODE"
  fi
elif [[ "$LEGACY_STATUS" != "404" ]]; then
  echo "Could not read the legacy NEXO update manifest (HTTP $LEGACY_STATUS)." >&2
  exit 1
fi

VERSION_CODE="$(python3 - "$VERSION_DAY" "$LATEST_VERSION_CODE" <<'PY'
import sys
day = int(sys.argv[1])
latest = int(sys.argv[2])
candidate = max(day * 100, latest + 1)
if candidate <= 0 or candidate > 2_100_000_000:
    raise SystemExit(f"Android version code is outside the supported range: {candidate}")
print(candidate)
PY
)"
VERSION_NAME="0.2.3+cs.${BUILD_SHA:0:8}"
RELEASE_NOTES="$(git log -1 --pretty=%s | cut -c1-300)"

if [[ ! -s "$HOME/.android/debug.keystore" ]]; then
  if [[ -n "${NEXO_DEBUG_KEYSTORE_BASE64:-}" ]]; then
    echo "Restoring the shared signing certificate from the repository-scoped Codespaces secret..."
    mkdir -p "$HOME/.android"
    printf '%s' "$NEXO_DEBUG_KEYSTORE_BASE64" | base64 --decode > "$HOME/.android/debug.keystore"
    chmod 600 "$HOME/.android/debug.keystore"
  else
    echo "The shared Codespaces signing secret is not available in this environment." >&2
    echo "Keep the original Codespace or recreate it after the one-time signing sync completes." >&2
    exit 1
  fi
fi
KEY_FINGERPRINT="$(keytool -list -v -keystore "$HOME/.android/debug.keystore" -storepass android -alias androiddebugkey 2>/dev/null | awk -F': ' '/SHA256:/{print $2; exit}' | tr -d ':' | tr '[:upper:]' '[:lower:]')"
if [[ -z "$KEY_FINGERPRINT" ]]; then
  echo "The shared Android signing keystore could not be opened." >&2
  exit 1
fi
# When a repository-scoped Codespaces secret is injected, compare the local
# file with that canonical key even when a debug.keystore already exists.
if [[ -n "${NEXO_DEBUG_KEYSTORE_BASE64:-}" ]]; then
  EXPECTED_KEYSTORE="$(mktemp)"
  trap 'rm -f "$APPWRITE_MANIFEST_FILE" "$LEGACY_MANIFEST_FILE" "$EXPECTED_KEYSTORE"' EXIT
  printf '%s' "$NEXO_DEBUG_KEYSTORE_BASE64" | base64 --decode > "$EXPECTED_KEYSTORE"
  EXPECTED_KEY_FINGERPRINT="$(keytool -list -v -keystore "$EXPECTED_KEYSTORE" -storepass android -alias androiddebugkey 2>/dev/null | awk -F': ' '/SHA256:/{print $2; exit}' | tr -d ':' | tr '[:upper:]' '[:lower:]')"
  if [[ -z "$EXPECTED_KEY_FINGERPRINT" || "$KEY_FINGERPRINT" != "$EXPECTED_KEY_FINGERPRINT" ]]; then
    echo "The local debug keystore does not match the shared GitHub signing secret." >&2
    echo "Refusing to publish an APK that Android cannot install over the current NEXO app." >&2
    exit 1
  fi
  rm -f "$EXPECTED_KEYSTORE"
fi
SYNC_MARKER="$HOME/.android/nexo-debug-key-github-synced.sha256"
if [[ -z "${NEXO_DEBUG_KEYSTORE_BASE64:-}" && ( ! -s "$SYNC_MARKER" || "$(cat "$SYNC_MARKER")" != "$KEY_FINGERPRINT" ) ]]; then
  echo "This Codespace cannot prove that its signing key is the one synchronized to GitHub." >&2
  echo "Run ci/sync-debug-signing-key.sh in the original Codespace first." >&2
  exit 1
fi

echo "Building NEXO source $BUILD_SHA as $VERSION_NAME (code $VERSION_CODE)."
echo "Stopping stale Gradle daemons..."
"$GRADLE" --stop || true

GRADLE_BUILD_ARGS=(--no-daemon --max-workers=2 --stacktrace --console=plain)

echo "Running Android JVM unit tests..."
"$GRADLE" "${GRADLE_BUILD_ARGS[@]}" testDebugUnitTest

echo "Summarizing Android JVM unit-test results..."
python3 - <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

results_dir = Path("app/build/test-results/testDebugUnitTest")
reports = sorted(results_dir.glob("TEST-*.xml"))
if not reports:
    raise SystemExit(f"No JUnit XML reports found in {results_dir}.")

totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
suite_count = 0
for report in reports:
    try:
        root = ET.parse(report).getroot()
    except (OSError, ET.ParseError) as error:
        raise SystemExit(f"Could not parse JVM test report {report}: {error}") from error

    suites = [root] if root.tag.rsplit("}", 1)[-1] == "testsuite" else [
        node for node in root.iter() if node.tag.rsplit("}", 1)[-1] == "testsuite"
    ]
    if not suites:
        raise SystemExit(f"No testsuite entries found in JVM test report {report}.")

    for suite in suites:
        suite_count += 1
        for key in totals:
            try:
                totals[key] += int(suite.attrib.get(key, "0"))
            except ValueError as error:
                raise SystemExit(f"Invalid {key} count in JVM test report {report}.") from error

if totals["tests"] <= 0:
    raise SystemExit("Gradle produced JUnit reports but no JVM test cases were recorded.")

print(
    "JVM unit tests: "
    f"{totals['tests']} executed; {totals['failures']} failures; "
    f"{totals['errors']} errors; {totals['skipped']} skipped; "
    f"{suite_count} test suites across {len(reports)} XML reports."
)
if totals["failures"] or totals["errors"]:
    raise SystemExit("JVM unit-test report contains failures or errors.")
PY

echo "Building universal and ABI-specific APKs..."
"$GRADLE" "${GRADLE_BUILD_ARGS[@]}" \
  -PnexoVersionCode="$VERSION_CODE" \
  -PnexoVersionName="$VERSION_NAME" \
  clean assembleDebug

OUTPUT_DIR="app/build/outputs/apk/debug"
APKSIGNER="$(find "$ANDROID_HOME/build-tools" -type f -name apksigner -perm -u+x 2>/dev/null | sort -V | tail -n 1)"
if [[ -z "$APKSIGNER" ]]; then
  echo "Android apksigner was not found; cannot verify the release signature." >&2
  exit 1
fi
for APK in "$OUTPUT_DIR/app-universal-debug.apk" "$OUTPUT_DIR"/app-*-debug.apk; do
  [[ -s "$APK" ]] || continue
  APK_FINGERPRINT="$("$APKSIGNER" verify --print-certs "$APK" 2>/dev/null | awk '/certificate SHA-256 digest:/ {sub(/^.*certificate SHA-256 digest:[[:space:]]*/, ""); print; exit}' | tr -d ':' | tr '[:upper:]' '[:lower:]')"
  if [[ -z "$KEY_FINGERPRINT" || "$APK_FINGERPRINT" != "$KEY_FINGERPRINT" ]]; then
    echo "APK signature mismatch for $APK; refusing to publish an update." >&2
    exit 1
  fi
done

RELEASE_DIR="release-apks"
ARTIFACT_DIR="artifacts"
mkdir -p "$RELEASE_DIR" "$ARTIFACT_DIR"
test -s "$OUTPUT_DIR/app-universal-debug.apk"
cp "$OUTPUT_DIR/app-universal-debug.apk" "$ARTIFACT_DIR/nexo-universal-debug.apk"

python3 - <<'PY' > apk-variants.json
import hashlib, json, os
abis = ["arm64-v8a", "armeabi-v7a", "x86", "x86_64"]
variants = []
for abi in abis:
    source = f"app/build/outputs/apk/debug/app-{abi}-debug.apk"
    if not os.path.isfile(source) or os.path.getsize(source) <= 0:
        raise SystemExit(f"Missing ABI APK: {source}")
    size = os.path.getsize(source)
    if size > 49_000_000:
        raise SystemExit(f"{abi} APK is {size} bytes and exceeds the 49 MB publication limit.")
    target = f"release-apks/nexo-{abi}.apk"
    with open(source, "rb") as src, open(target, "wb") as dst:
        while chunk := src.read(1024 * 1024):
            dst.write(chunk)
    digest = hashlib.sha256(open(target, "rb").read()).hexdigest()
    variants.append({"abi": abi, "sha256": digest, "size_bytes": size})
print(json.dumps(variants, separators=(",", ":")))
PY

if [[ -n "${NEXO_APPWRITE_API_KEY:-}" ]]; then
  echo "Publishing the verified NEXO ABI APKs to Appwrite..."
  NEXO_APPWRITE_ENDPOINT="${NEXO_APPWRITE_ENDPOINT:-https://sgp.cloud.appwrite.io/v1}" \
  NEXO_APPWRITE_PROJECT_ID="${NEXO_APPWRITE_PROJECT_ID:-6b2763a8000a2cf88760}" \
  python3 ci/publish_appwrite_release.py \
    --apk-dir "$RELEASE_DIR" \
    --version-code "$VERSION_CODE" \
    --version-name "$VERSION_NAME" \
    --build-sha "$BUILD_SHA" \
    --build-number "${GITHUB_RUN_NUMBER:-0}" \
    --run-id "${GITHUB_RUN_ID:-codespaces-$BUILD_SHA}" \
    --run-attempt "${GITHUB_RUN_ATTEMPT:-1}" \
    --release-notes "$(git log -1 --pretty=%s | cut -c1-300)"
else
  echo "APK build and signing checks completed; Appwrite publication was skipped."
  echo "Set the Codespaces secret NEXO_APPWRITE_API_KEY to enable release uploads."
  echo "No APKs were uploaded to Supabase or Appwrite."
fi

echo
echo "NEXO APK build workflow completed."
echo "Open NEXO > Settings > App updates > Check now after a release is published."

