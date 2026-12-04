#!/usr/bin/env bash
set -euo pipefail

ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
GRADLE_VERSION="9.5.0"
GRADLE_HOME="$HOME/.local/gradle/gradle-$GRADLE_VERSION"
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip"

echo "Installing system prerequisites..."
sudo apt-get update
sudo apt-get install -y --no-install-recommends curl unzip zip

mkdir -p "$ANDROID_HOME/cmdline-tools" "$HOME/.local/gradle"

if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
  echo "Installing Android command-line tools..."
  TMP_DIR="$(mktemp -d)"
  curl -fsSL "$CMDLINE_TOOLS_URL" -o "$TMP_DIR/commandlinetools.zip"
  unzip -q "$TMP_DIR/commandlinetools.zip" -d "$TMP_DIR/unpacked"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$TMP_DIR/unpacked/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  rm -rf "$TMP_DIR"
fi

SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
export ANDROID_HOME
export ANDROID_SDK_ROOT="$ANDROID_HOME"

echo "Accepting Android SDK licenses..."
set +o pipefail
yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses
set -o pipefail

echo "Installing NEXO Android SDK packages..."
"$SDKMANAGER" --sdk_root="$ANDROID_HOME" \
  "platform-tools" \
  "platforms;android-37.0" \
  "build-tools;37.0.0"

if [[ ! -x "$GRADLE_HOME/bin/gradle" ]]; then
  echo "Installing Gradle $GRADLE_VERSION..."
  TMP_DIR="$(mktemp -d)"
  curl -fsSL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$TMP_DIR/gradle.zip"
  unzip -q "$TMP_DIR/gradle.zip" -d "$TMP_DIR"
  mkdir -p "$HOME/.local/gradle"
  rm -rf "$GRADLE_HOME"
  mv "$TMP_DIR/gradle-$GRADLE_VERSION" "$GRADLE_HOME"
  rm -rf "$TMP_DIR"
fi

if ! grep -q 'NEXO_CODESPACES_ANDROID_ENV' "$HOME/.bashrc" 2>/dev/null; then
  {
    echo
    echo '# NEXO_CODESPACES_ANDROID_ENV'
    echo 'export ANDROID_HOME="$HOME/android-sdk"'
    echo 'export ANDROID_SDK_ROOT="$ANDROID_HOME"'
    echo 'export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$HOME/.local/gradle/gradle-9.5.0/bin:$PATH"'
  } >> "$HOME/.bashrc"
fi

echo "Android SDK and Gradle setup completed."
echo "Restart the terminal or run: source ~/.bashrc"
