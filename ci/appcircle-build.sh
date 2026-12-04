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
  clean testDebugUnitTest assembleDebug

# Retain the Deno security unit gate from the existing GitHub workflow.
if ! command -v deno >/dev/null 2>&1; then
  curl -fsSL https://deno.land/install.sh | sh -s -- -y
  export DENO_INSTALL="${DENO_INSTALL:-$HOME/.deno}"
  export PATH="$DENO_INSTALL/bin:$PATH"
fi
deno test supabase/functions/nexo-call-session/security_test.ts

APK_DIR="$REPO_DIR/app/build/outputs/apk/debug"
mkdir -p "$OUTPUT_DIR"

for ABI in arm64-v8a armeabi-v7a x86 x86_64; do
  APK="$APK_DIR/app-$ABI-debug.apk"
  test -s "$APK"
  cp "$APK" "$OUTPUT_DIR/nexo-$ABI.apk"
done

UNIVERSAL_APK="$APK_DIR/app-universal-debug.apk"
if [[ -s "$UNIVERSAL_APK" ]]; then
  cp "$UNIVERSAL_APK" "$OUTPUT_DIR/nexo-universal-debug.apk"
fi

echo "NEXO Appcircle build completed. Artifacts are in: $OUTPUT_DIR"
ls -lh "$OUTPUT_DIR"/*.apk
