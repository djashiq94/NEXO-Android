#!/usr/bin/env bash
# Appcircle free-tier build for NEXO Android.
# Run as an Appcircle Custom Script step after Git Clone.
set -euo pipefail

REPO_DIR="${AC_REPOSITORY_DIR:-$(pwd)}"
OUTPUT_DIR="${AC_OUTPUT_DIR:-$REPO_DIR/appcircle-artifacts}"
BUILD_NUMBER="${AC_BUILD_NUMBER:-1}"

cd "$REPO_DIR"
chmod +x ./gradlew

# Appcircle's Android Linux pool provides the Android build environment.
# Keep this workflow within the Starter plan's 30-minute per-build limit.
./gradlew --no-daemon \
  -PnexoVersionCode="$BUILD_NUMBER" \
  -PnexoVersionName="0.2.3+$BUILD_NUMBER" \
  clean testArm64V8aDebugUnitTest assembleArm64V8aDebug assembleArmeabiV7aDebug assembleX86_64Debug assembleX86Debug

# Retain the Deno security unit gate from the existing GitHub workflow.
if ! command -v deno >/dev/null 2>&1; then
  curl -fsSL https://deno.land/install.sh | sh -s -- -y
  export DENO_INSTALL="${DENO_INSTALL:-$HOME/.deno}"
  export PATH="$DENO_INSTALL/bin:$PATH"
fi
deno test supabase/functions/nexo-call-session/security_test.ts

APK_DIR="$REPO_DIR/app/build/outputs/apk"
mkdir -p "$OUTPUT_DIR"

for ABI in arm64-v8a armeabi-v7a x86_64 x86; do
  case "$ABI" in
    arm64-v8a) FLAVOR="arm64V8a" ;;
    armeabi-v7a) FLAVOR="armeabiV7a" ;;
    x86_64) FLAVOR="x86_64" ;;
    x86) FLAVOR="x86" ;;
  esac
  APK="$APK_DIR/$FLAVOR/debug/app-$FLAVOR-debug.apk"
  test -s "$APK"
  SIZE="$(stat -c%s "$APK")"
  if (( SIZE <= 0 || SIZE > 49000000 )); then
    echo "$ABI APK is outside the 49 MB publication limit: $SIZE bytes" >&2
    exit 1
  fi
  cp "$APK" "$OUTPUT_DIR/nexo-$ABI.apk"
done

echo "NEXO Appcircle build completed with all four ABI APKs. Artifacts are in: $OUTPUT_DIR"
ls -lh "$OUTPUT_DIR"/*.apk
