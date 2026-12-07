#!/usr/bin/env bash
set -euo pipefail

ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
GRADLE_VERSION="9.5.0"
GRADLE_DISTRIBUTION_SHA256="553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746"
GRADLE_HOME="$HOME/.local/gradle/gradle-$GRADLE_VERSION"
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip"

echo "Installing system prerequisites..."
sudo apt-get update
sudo apt-get install -y --no-install-recommends coreutils curl unzip zip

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
  printf '%s  %s\\n' "$GRADLE_DISTRIBUTION_SHA256" "$TMP_DIR/gradle.zip" | sha256sum --check --status || {
    echo "Gradle $GRADLE_VERSION archive checksum verification failed." >&2
    exit 1
  }
  echo "Verified the official Gradle $GRADLE_VERSION binary distribution checksum."
  unzip -q "$TMP_DIR/gradle.zip" -d "$TMP_DIR"
  mkdir -p "$HOME/.local/gradle"
  rm -rf "$GRADLE_HOME"
  mv "$TMP_DIR/gradle-$GRADLE_VERSION" "$GRADLE_HOME"
  rm -rf "$TMP_DIR"
fi

# Resolve JAVA_HOME from the actual java executable. Some Codespaces images
# expose a stale SDKMAN "current" path to the VS Code Gradle extension.
JAVA_BIN="$(command -v java)"
if [[ -z "$JAVA_BIN" ]]; then
  echo "Java is not installed or is not on PATH." >&2
  exit 1
fi
JAVA_REAL_BIN="$(readlink -f "$JAVA_BIN")"
JAVA_HOME_RESOLVED="$(dirname "$(dirname "$JAVA_REAL_BIN")")"
if [[ ! -x "$JAVA_HOME_RESOLVED/bin/java" ]]; then
  echo "Could not resolve a valid JAVA_HOME from $JAVA_BIN ($JAVA_REAL_BIN)." >&2
  exit 1
fi
export JAVA_HOME="$JAVA_HOME_RESOLVED"

if ! grep -q 'NEXO_CODESPACES_ANDROID_ENV' "$HOME/.bashrc" 2>/dev/null; then
  {
    echo
    echo '# NEXO_CODESPACES_ANDROID_ENV'
  } >> "$HOME/.bashrc"
fi

# Refresh the NEXO environment block on every setup, including JAVA_HOME.
sed -i '/^# NEXO_CODESPACES_ANDROID_ENV$/,$d' "$HOME/.bashrc"
{
  echo
  echo '# NEXO_CODESPACES_ANDROID_ENV'
  printf 'export JAVA_HOME="%s"\n' "$JAVA_HOME_RESOLVED"
  echo 'export ANDROID_HOME="$HOME/android-sdk"'
  echo 'export ANDROID_SDK_ROOT="$ANDROID_HOME"'
  echo 'export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$HOME/.local/gradle/gradle-9.5.0/bin:$PATH"'
} >> "$HOME/.bashrc"

echo "Android SDK and Gradle setup completed."
echo "Resolved JAVA_HOME: $JAVA_HOME"
echo "Restart the VS Code window and terminal so the Gradle extension inherits the corrected environment."
