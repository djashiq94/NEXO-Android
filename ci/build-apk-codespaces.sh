#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT_DIR"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$HOME/.local/gradle/gradle-9.5.0/bin:$PATH"

# Bootstrap missing cloud-build tools automatically.
if [[ ! -x "$HOME/.local/gradle/gradle-9.5.0/bin/gradle" || ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Android build tools are incomplete; running repository setup..."
  test -f ".devcontainer/setup-android.sh"
  bash .devcontainer/setup-android.sh
fi

export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$HOME/.local/gradle/gradle-9.5.0/bin:$PATH"

GRADLE="$HOME/.local/gradle/gradle-9.5.0/bin/gradle"
if [[ ! -x "$GRADLE" ]]; then
  echo "Gradle setup did not produce $GRADLE." >&2
  exit 1
fi
if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Android SDK setup did not produce sdkmanager." >&2
  exit 1
fi

echo "Restoring the approved NEXO launcher icon resources..."
unzip -o NEXO-Android-Icon-Resources.zip -d .

# Codespaces builds are development artifacts, not release publications.
# Keep their version codes in the same date-based range used by GitHub Actions.
VERSION_DAY="$(date -u +%Y%m%d)"
VERSION_CODE="${NEXO_VERSION_CODE:-$((10#${VERSION_DAY} * 100))}"
VERSION_NAME="${NEXO_VERSION_NAME:-0.2.3+codespaces}"
if (( VERSION_CODE <= 0 || VERSION_CODE > 2100000000 )); then
  echo "Calculated Android version code is outside the supported range: $VERSION_CODE" >&2
  exit 1
fi

echo "Stopping stale Gradle daemons..."
"$GRADLE" --stop || true

# Keep Gradle + Kotlin within the memory available to a small Codespace.
GRADLE_BUILD_ARGS=(--no-daemon --max-workers=2 --stacktrace --console=plain)

echo "Running Android JVM unit tests..."
"$GRADLE" -p . "${GRADLE_BUILD_ARGS[@]}" testDebugUnitTest

echo "Building NEXO universal debug APK..."
"$GRADLE" -p . "${GRADLE_BUILD_ARGS[@]}" \
  -PnexoVersionCode="$VERSION_CODE" \
  -PnexoVersionName="$VERSION_NAME" \
  clean assembleDebug

OUTPUT_DIR="app/build/outputs/apk/debug"
mkdir -p artifacts
test -s "$OUTPUT_DIR/app-universal-debug.apk"
cp "$OUTPUT_DIR/app-universal-debug.apk" "artifacts/nexo-universal-debug.apk"

echo
echo "Codespaces development build completed."
echo "Version: $VERSION_NAME (code $VERSION_CODE)"
echo "APK: $ROOT_DIR/artifacts/nexo-universal-debug.apk"
echo "This command does not publish an in-app update. Release APKs are published by the verified GitHub Actions workflow."
ls -lh "$ROOT_DIR/artifacts/nexo-universal-debug.apk"
