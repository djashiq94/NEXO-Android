#!/usr/bin/env bash
set -euo pipefail
set +x

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
REPO="djashiq94/NEXO-Android"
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

source "$ROOT_DIR/ci/ensure-gh.sh"
export PATH="$HOME/.local/bin:$PATH"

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
MANIFEST_URL="https://ruerfdxpbywfyqtgzopi.supabase.co/storage/v1/object/public/nexo-app-updates/latest.json"
LATEST_VERSION_CODE=0
LATEST_MANIFEST="$(mktemp)"
trap 'rm -f "$LATEST_MANIFEST"' EXIT

HTTP_STATUS="$(curl --silent --show-error --location --output "$LATEST_MANIFEST" --write-out '%{http_code}' \
  "$MANIFEST_URL?nocache=$(date +%s)")"
if [[ "$HTTP_STATUS" == "200" ]]; then
  LATEST_VERSION_CODE="$(python3 -c 'import json,sys; print(int(json.load(open(sys.argv[1])).get("version_code", 0)) )' "$LATEST_MANIFEST")"
elif [[ "$HTTP_STATUS" != "404" ]]; then
  echo "Could not read the current NEXO update manifest (HTTP $HTTP_STATUS)." >&2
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
  trap 'rm -f "$LATEST_MANIFEST" "$EXPECTED_KEYSTORE"' EXIT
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

echo "Checking GitHub identity, shared signing secrets and repository access..."
if ! env -u GH_TOKEN -u GITHUB_TOKEN gh auth status --hostname github.com >/dev/null 2>&1; then
  echo "A stored GitHub CLI login with repo,codespace scopes is required." >&2
  echo "Run bash ci/sync-debug-signing-key.sh to complete the one-time setup." >&2
  exit 1
fi
# Verify secret metadata through the REST API. Older gh releases can render
# secret-list output differently, so parsing the human-readable table is brittle.
# These GET endpoints return metadata only; GitHub never reveals the secret value.
if ! env -u GH_TOKEN -u GITHUB_TOKEN gh api "repos/$REPO/actions/secrets/NEXO_DEBUG_KEYSTORE_BASE64" \
    | python3 -c 'import json,sys; d=json.load(sys.stdin); sys.exit(0 if d.get("name") == "NEXO_DEBUG_KEYSTORE_BASE64" else 1)'; then
  echo "GitHub Actions signing secret NEXO_DEBUG_KEYSTORE_BASE64 could not be verified." >&2
  echo "The secret may be missing, or the GitHub token may lack repository secret read access." >&2
  echo "Run bash ci/sync-debug-signing-key.sh only if the secret is actually absent." >&2
  exit 1
fi
if ! env -u GH_TOKEN -u GITHUB_TOKEN gh api "user/codespaces/secrets/NEXO_DEBUG_KEYSTORE_BASE64" \
    | python3 -c 'import json,sys; d=json.load(sys.stdin); sys.exit(0 if d.get("name") == "NEXO_DEBUG_KEYSTORE_BASE64" else 1)'; then
  echo "The Codespaces user secret NEXO_DEBUG_KEYSTORE_BASE64 could not be verified." >&2
  echo "The secret may be missing, or the GitHub token may lack Codespaces secret read access." >&2
  echo "Run bash ci/sync-debug-signing-key.sh only if the secret is actually absent." >&2
  exit 1
fi
if [[ -s "$SYNC_MARKER" && "$(cat "$SYNC_MARKER")" != "$KEY_FINGERPRINT" ]]; then
  echo "The local signing key differs from the key previously synchronized to GitHub." >&2
  exit 1
fi
printf '%s\n' "$KEY_FINGERPRINT" > "$SYNC_MARKER"
chmod 600 "$SYNC_MARKER"
GITHUB_TOKEN="$(env -u GH_TOKEN -u GITHUB_TOKEN gh auth token)"
if [[ -z "$GITHUB_TOKEN" ]]; then
  echo "GitHub CLI did not return an authenticated token." >&2
  exit 1
fi

SUPABASE_URL="https://ruerfdxpbywfyqtgzopi.supabase.co"
SUPABASE_PUBLISHABLE_KEY="sb_publishable_gJ-hFFeg5VaKAU6dFUn_GQ_JuUFbHvK"
APK_VARIANTS_JSON="$(cat apk-variants.json)"
export BUILD_SHA VERSION_CODE APK_VARIANTS_JSON
PREPARE_JSON="$(python3 -c 'import json,os; print(json.dumps({"action":"prepare_codespaces","build_sha":os.environ["BUILD_SHA"],"version_code":int(os.environ["VERSION_CODE"]),"variants":json.loads(os.environ["APK_VARIANTS_JSON"])}))')"
PREPARE_RESPONSE="$(curl --fail --silent --show-error --retry 2 \
  -X POST "$SUPABASE_URL/functions/v1/nexo-app-update-publisher" \
  -H "apikey: $SUPABASE_PUBLISHABLE_KEY" \
  -H "x-github-actions-token: $GITHUB_TOKEN" \
  -H "Content-Type: application/json" \
  --data "$PREPARE_JSON")"

python3 - "$PREPARE_RESPONSE" <<'PY'
import json, subprocess, sys
response = json.loads(sys.argv[1])
variants = response.get("variants", [])
if len(variants) != 4:
    raise SystemExit("Publisher did not return four ABI upload URLs.")
for variant in variants:
    abi = variant["abi"]
    url = variant["apk_upload_url"]
    path = f"release-apks/nexo-{abi}.apk"
    subprocess.run([
        "curl", "--fail", "--silent", "--show-error", "--retry", "2",
        "-X", "PUT", url,
        "-H", "Content-Type: application/vnd.android.package-archive",
        "-H", "Cache-Control: max-age=31536000, immutable",
        "-H", "x-upsert: true",
        "--data-binary", f"@{path}"
    ], check=True)
    print(f"Uploaded {abi} APK ({variant['size_bytes']} bytes).")
PY

export PREPARE_RESPONSE RELEASE_NOTES VERSION_NAME
PUBLISHED_VARIANTS_JSON="$(python3 -c 'import json,os,sys; r=json.loads(os.environ["PREPARE_RESPONSE"]); print(json.dumps([{"abi":v["abi"],"apk_url":v["apk_public_url"],"apk_sha256":v["sha256"],"apk_size_bytes":v["size_bytes"]} for v in r["variants"]],separators=(",",":")))' )"
PRIMARY_VARIANT_JSON="$(python3 -c 'import json,sys; print(json.dumps(next(v for v in json.loads(sys.argv[1]) if v["abi"]=="arm64-v8a")))' "$PUBLISHED_VARIANTS_JSON")"
MANIFEST_JSON="$(python3 - "$BUILD_SHA" "$VERSION_CODE" "$VERSION_NAME" "$RELEASE_NOTES" "$PUBLISHED_VARIANTS_JSON" "$PRIMARY_VARIANT_JSON" <<'PY'
import datetime, json, sys
build_sha, version_code, version_name, notes, variants_json, primary_json = sys.argv[1:]
variants = json.loads(variants_json)
primary = json.loads(primary_json)
manifest = {
    "package_name": "com.nexo.community",
    "version_code": int(version_code),
    "version_name": version_name,
    "build_number": 0,
    "build_sha": build_sha,
    "apk_url": primary["apk_url"],
    "apk_sha256": primary["apk_sha256"],
    "apk_size_bytes": primary["apk_size_bytes"],
    "apk_variants": variants,
    "release_notes": notes,
    "published_at": datetime.datetime.now(datetime.timezone.utc).isoformat().replace("+00:00", "Z"),
}
print(json.dumps(manifest, separators=(",", ":")))
PY
)"
PUBLISH_JSON="$(python3 -c 'import json,os,sys; print(json.dumps({"action":"publish_codespaces","build_sha":os.environ["BUILD_SHA"],"version_code":int(os.environ["VERSION_CODE"]),"variants":json.loads(os.environ["APK_VARIANTS_JSON"]),"manifest":json.loads(sys.argv[1])}))' "$MANIFEST_JSON")"
PUBLISH_RESPONSE="$(curl --fail --silent --show-error --retry 2 \
  -X POST "$SUPABASE_URL/functions/v1/nexo-app-update-publisher" \
  -H "apikey: $SUPABASE_PUBLISHABLE_KEY" \
  -H "x-github-actions-token: $GITHUB_TOKEN" \
  -H "Content-Type: application/json" \
  --data "$PUBLISH_JSON")"
MANIFEST_UPLOAD_URL="$(python3 -c 'import json,sys; print(json.load(sys.stdin)["manifest_upload_url"])' <<< "$PUBLISH_RESPONSE")"

printf '%s' "$MANIFEST_JSON" | curl --fail --silent --show-error --retry 2 \
  -X PUT "$MANIFEST_UPLOAD_URL" \
  -H "Content-Type: application/json" \
  -H "Cache-Control: max-age=60" \
  -H "x-upsert: true" \
  --data-binary @-

curl --fail --silent --show-error "$MANIFEST_URL?nocache=$(date +%s)" \
  | python3 -c 'import json,sys,os; m=json.load(sys.stdin); assert m["version_code"] == int(os.environ["VERSION_CODE"]); assert len(m["apk_variants"]) == 4; print("Published and verified NEXO update", m["version_name"], "with", len(m["apk_variants"]), "ABI APKs")'

echo
echo "NEXO APK build and in-app update publication completed."
echo "Installed app data is preserved by Android update installation when the signing certificate matches."
echo "Open NEXO > Settings > App updates > Check now."
ls -lh "$ARTIFACT_DIR/nexo-universal-debug.apk"
