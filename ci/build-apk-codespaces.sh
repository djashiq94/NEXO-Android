#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$HOME/.local/gradle/gradle-9.5.0/bin:$PATH"

if [[ ! -x "$HOME/.local/gradle/gradle-9.5.0/bin/gradle" ]]; then
  echo "Gradle is not installed. Run: bash .devcontainer/setup-android.sh"
  exit 1
fi

if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Android SDK is not installed. Run: bash .devcontainer/setup-android.sh"
  exit 1
fi

echo "Restoring the approved NEXO launcher icon resources..."
unzip -o NEXO-Android-Icon-Resources.zip -d .

VERSION_CODE="${NEXO_VERSION_CODE:-$(date +%s)}"
VERSION_NAME="${NEXO_VERSION_NAME:-0.2.3+codespaces}"

echo "Running Android JVM unit tests..."
gradle -p . testDebugUnitTest --stacktrace --console=plain

echo "Building NEXO debug APK..."
gradle -p . -PnexoVersionCode="$VERSION_CODE" -PnexoVersionName="$VERSION_NAME" clean assembleDebug --stacktrace --console=plain

OUTPUT_DIR="app/build/outputs/apk/debug"
mkdir -p artifacts
test -s "$OUTPUT_DIR/app-universal-debug.apk"
cp "$OUTPUT_DIR/app-universal-debug.apk" "artifacts/nexo-universal-debug.apk"

echo
echo "Build completed."
echo "APK: $ROOT_DIR/artifacts/nexo-universal-debug.apk"
ls -lh "$ROOT_DIR/artifacts/nexo-universal-debug.apk"
