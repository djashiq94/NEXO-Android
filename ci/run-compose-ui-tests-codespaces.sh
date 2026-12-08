#!/usr/bin/env bash
set -euo pipefail

# Build and run the local Compose instrumentation suite in a headless AVD.
# This is opt-in: the regular Codespaces APK builder does not install an emulator.
# A local AVD requires usable KVM on this x86_64 Codespaces host; TCG crashed here.

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
ANDROID_HOME="$(printenv ANDROID_HOME || printf '%s' "$HOME/android-sdk")"
ANDROID_SDK_ROOT="$ANDROID_HOME"
AVD_NAME="$(printenv NEXO_COMPOSE_AVD_NAME || printf '%s' 'nexo-compose-api35')"
API_LEVEL="$(printenv NEXO_COMPOSE_API_LEVEL || printf '%s' '35')"
BOOT_TIMEOUT_SECONDS="$(printenv NEXO_EMULATOR_BOOT_TIMEOUT_SECONDS || printf '%s' '900')"

# Emulator 37.3.x changed TCG fallback behavior for x86_64 guests. Pin a stable
# release with known TCG fallback, but use KVM automatically whenever available.
PINNED_EMULATOR_VERSION="37.2.13"
PINNED_EMULATOR_BUILD="16740729"
PINNED_EMULATOR_SHA256="cbc7c3cfb83220b8a0f9c513fdab557712e74d339ec19ddffa43f23350ae9bdd"
PINNED_EMULATOR_URL="https://redirector.gvt1.com/edgedl/android/repository/emulator-linux_x64-${PINNED_EMULATOR_BUILD}.zip"

# SwiftShader is the supported CPU-only renderer for headless Linux hosts.
# Pin the Vulkan ICD too; -gpu software may select ANGLE/swangle and load X11 extensions.
export ANDROID_EMU_VK_ICD=swiftshader
export ANDROID_HOME ANDROID_SDK_ROOT

SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
AVDMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
ADB="$ANDROID_HOME/platform-tools/adb"
EMULATOR="$ANDROID_HOME/emulator/emulator"

for tool in "$SDKMANAGER" "$AVDMANAGER" "$ADB"; do
  if [[ ! -x "$tool" ]]; then
    echo "Required Android SDK tool is missing: $tool" >&2
    echo "Run .devcontainer/setup-android.sh first, then retry." >&2
    exit 1
  fi
done

if [[ ! -f "$ROOT_DIR/gradlew" ]]; then
  echo "Run this script from a NEXO repository checkout." >&2
  exit 1
fi

case "$(uname -m)" in
  x86_64|amd64) SYSTEM_IMAGE_ABI="x86_64" ;;
  aarch64|arm64)
    echo "The Android SDK Emulator does not currently provide a general Linux ARM64 host package." >&2
    echo "Use an x86_64 Codespace or the configured GitHub Actions emulator runner." >&2
    exit 1
    ;;
  *) echo "Unsupported Codespaces host architecture: $(uname -m)" >&2; exit 1 ;;
esac

SYSTEM_IMAGE="system-images;android-$API_LEVEL;google_apis;$SYSTEM_IMAGE_ABI"

# Do not modify an already available device. Gradle will run against the
# connected target(s); this path creates a disposable AVD only when none exist.
mkdir -p "$HOME/.android"
if ! "$ADB" devices | awk 'NR > 1 && $2 == "device" { found = 1 } END { exit(found ? 0 : 1) }'; then
  if [[ ! -c /dev/kvm || ! -r /dev/kvm || ! -w /dev/kvm ]]; then
    cat >&2 <<'EOF'
This Codespaces host does not expose a usable /dev/kvm device.
A software-only TCG attempt on this host was already tested and the Android
Emulator process crashed with SIGSEGV (exit status 139) before Android boot.
The local emulator helper now requires KVM instead of repeating that crash.
Run Compose instrumentation from the dedicated KVM-enabled GitHub Actions
workflow: .github/workflows/compose-ui-tests.yml
EOF
    exit 2
  fi
  echo "Installing Android platform tools and API $API_LEVEL Google APIs system image..."
  set +o pipefail
  yes | "$SDKMANAGER" --sdk_root="$ANDROID_HOME" --licenses >/dev/null
  set -o pipefail
  "$SDKMANAGER" --sdk_root="$ANDROID_HOME" \
    "platform-tools" "$SYSTEM_IMAGE"

  # Avoid sdkmanager's latest emulator because its x86_64 TCG fallback behavior changed.
  INSTALLED_EMULATOR_VERSION=""
  if [[ -f "$ANDROID_HOME/emulator/source.properties" ]]; then
    INSTALLED_EMULATOR_VERSION="$(awk -F= '$1 == "Pkg.Revision" { gsub(/[[:space:]]/, "", $2); print $2; exit }' "$ANDROID_HOME/emulator/source.properties")"
  fi
  if [[ "$INSTALLED_EMULATOR_VERSION" != "$PINNED_EMULATOR_VERSION" ]]; then
    for command_name in curl sha256sum unzip; do
      if ! command -v "$command_name" >/dev/null 2>&1; then
        echo "Required command is missing for pinned emulator installation: $command_name" >&2
        exit 1
      fi
    done
    TEMP_EMULATOR_DIR="$(mktemp -d)"
    trap 'rm -rf "$TEMP_EMULATOR_DIR"' EXIT
    EMULATOR_ARCHIVE="$TEMP_EMULATOR_DIR/emulator-linux_x64-$PINNED_EMULATOR_BUILD.zip"
    echo "Downloading Android Emulator $PINNED_EMULATOR_VERSION with known x86_64 TCG fallback..."
    curl --fail --location --retry 3 --connect-timeout 30 "$PINNED_EMULATOR_URL" --output "$EMULATOR_ARCHIVE"
    printf '%s  %s\n' "$PINNED_EMULATOR_SHA256" "$EMULATOR_ARCHIVE" | sha256sum --check
    mkdir -p "$TEMP_EMULATOR_DIR/unpacked"
    unzip -q "$EMULATOR_ARCHIVE" -d "$TEMP_EMULATOR_DIR/unpacked"
    if [[ ! -x "$TEMP_EMULATOR_DIR/unpacked/emulator/emulator" ]]; then
      echo "Pinned emulator archive did not contain the expected emulator/ directory." >&2
      find "$TEMP_EMULATOR_DIR/unpacked" -maxdepth 2 -type f | head -n 30 >&2 || true
      exit 1
    fi
    rm -rf "$ANDROID_HOME/emulator"
    mv "$TEMP_EMULATOR_DIR/unpacked/emulator" "$ANDROID_HOME/emulator"
    ACTUAL_EMULATOR_VERSION="$(awk -F= '$1 == "Pkg.Revision" { gsub(/[[:space:]]/, "", $2); print $2; exit }' "$ANDROID_HOME/emulator/source.properties")"
    if [[ "$ACTUAL_EMULATOR_VERSION" != "$PINNED_EMULATOR_VERSION" ]]; then
      echo "Pinned emulator version check failed: expected $PINNED_EMULATOR_VERSION, found $ACTUAL_EMULATOR_VERSION." >&2
      exit 1
    fi
    echo "Installed checksum-verified Android Emulator $PINNED_EMULATOR_VERSION."
    rm -rf "$TEMP_EMULATOR_DIR"
    trap - EXIT
  else
    echo "Android Emulator $PINNED_EMULATOR_VERSION is already installed."
  fi


  # Select the headless binary when the pinned emulator archive provides it.
  # The dedicated binary avoids X11/audio UI dependencies.
  if [[ -x "$ANDROID_HOME/emulator/emulator-headless" ]]; then
    EMULATOR="$ANDROID_HOME/emulator/emulator-headless"
    NO_WINDOW_ARGS=()
    echo "Using the dedicated headless Android Emulator binary."
  elif [[ -x "$ANDROID_HOME/emulator/emulator" ]]; then
    EMULATOR="$ANDROID_HOME/emulator/emulator"
    NO_WINDOW_ARGS=(-no-window)
    echo "Dedicated headless binary unavailable; checking standard emulator runtime libraries."
    if ! command -v ldd >/dev/null 2>&1; then
      echo "ldd is required to validate Android Emulator shared-library dependencies." >&2
      exit 1
    fi
    MISSING_RUNTIME_LIBS="$(ldd "$EMULATOR" 2>/dev/null | awk '/not found/ { print $1 }')"
    NEED_X11_PACKAGES=()
    if grep -qx "libX11.so.6" <<< "$MISSING_RUNTIME_LIBS"; then
      NEED_X11_PACKAGES+=(libx11-6)
    fi
    # This dependency is loaded dynamically by the emulator graphics stack,
    # so ldd on the launcher alone does not report it. The runtime log exposes
    # it as libX11-xcb.so.1 when the Debian package is absent.
    if ! ldconfig -p 2>/dev/null | grep -F "libX11-xcb.so.1" >/dev/null; then
      NEED_X11_PACKAGES+=(libx11-xcb1)
    fi
    if (( ${#NEED_X11_PACKAGES[@]} > 0 )); then
      echo "Installing missing Android Emulator X11 runtime packages: ${NEED_X11_PACKAGES[*]}"
      if [[ "$EUID" -eq 0 ]]; then
        APT_GET=(apt-get)
      else
        APT_GET=(sudo apt-get)
      fi
      "${APT_GET[@]}" update
      "${APT_GET[@]}" install -y --no-install-recommends "${NEED_X11_PACKAGES[@]}"
      MISSING_RUNTIME_LIBS="$(ldd "$EMULATOR" 2>/dev/null | awk '/not found/ { print $1 }')"
    fi
    if [[ -n "$MISSING_RUNTIME_LIBS" ]]; then
      echo "Android Emulator still has unresolved host libraries:" >&2
      printf '%s\n' "$MISSING_RUNTIME_LIBS" >&2
      echo "Install the matching Debian/Ubuntu runtime packages, then rerun this helper." >&2
      exit 1
    fi
  else
    echo "Pinned Android Emulator archive was installed, but no emulator executable was found." >&2
    exit 1
  fi

  if ! "$AVDMANAGER" list avd | grep -Fq "Name: $AVD_NAME"; then
    printf 'no\n' | "$AVDMANAGER" create avd \
      --name "$AVD_NAME" \
      --package "$SYSTEM_IMAGE" \
      --device pixel_6 \
      --force
  fi

  EMULATOR_LOG="$ROOT_DIR/build/nexo-codespaces-emulator.log"
  mkdir -p "$(dirname "$EMULATOR_LOG")"
  EMULATOR_PID=""
  cleanup() {
    if [[ -n "$EMULATOR_PID" ]] && kill -0 "$EMULATOR_PID" 2>/dev/null; then
      "$ADB" -s emulator-5554 emu kill >/dev/null 2>&1 || kill "$EMULATOR_PID" 2>/dev/null || true
      wait "$EMULATOR_PID" 2>/dev/null || true
    fi
  }
  trap cleanup EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM

  if ! "$EMULATOR" -accel-check; then
    echo "KVM device exists but Android Emulator cannot use it; refusing unsupported TCG fallback." >&2
    exit 2
  fi
  ACCEL_ARGS=(-accel auto)
  echo "KVM acceleration is available; using automatic CPU acceleration."
  echo "Starting headless $AVD_NAME on pinned Emulator $PINNED_EMULATOR_VERSION..."
  "$EMULATOR" -avd "$AVD_NAME" \
    -port 5554 \
    "${NO_WINDOW_ARGS[@]}" \
    -no-audio \
    -no-boot-anim \
    -gpu swiftshader \
    "${ACCEL_ARGS[@]}" \
    -no-snapshot-load \
    -no-snapshot-save \
    -wipe-data \
    >"$EMULATOR_LOG" 2>&1 &
  EMULATOR_PID=$!

  "$ADB" start-server >/dev/null
  echo "Waiting up to $BOOT_TIMEOUT_SECONDS seconds for Android to finish booting..."
  elapsed=0
  until [[ "$elapsed" -ge "$BOOT_TIMEOUT_SECONDS" ]]; do
    if ! kill -0 "$EMULATOR_PID" 2>/dev/null; then
      set +e
      wait "$EMULATOR_PID"
      EMULATOR_EXIT_STATUS=$?
      set -e
      EMULATOR_PID=""
      echo "Android emulator process exited before boot completed (exit status: $EMULATOR_EXIT_STATUS)." >&2
      echo "Last emulator log lines:" >&2
      tail -n 100 "$EMULATOR_LOG" >&2 || true
      exit 1
    fi
    if [[ "$("$ADB" -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]]; then
      break
    fi
    sleep 5
    elapsed=$((elapsed + 5))
  done

  if [[ "$("$ADB" -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]]; then
    echo "Android emulator did not finish booting within $BOOT_TIMEOUT_SECONDS seconds." >&2
    echo "Last emulator log lines:" >&2
    tail -n 100 "$EMULATOR_LOG" >&2 || true
    exit 1
  fi

  "$ADB" -s emulator-5554 shell settings put global window_animation_scale 0
  "$ADB" -s emulator-5554 shell settings put global transition_animation_scale 0
  "$ADB" -s emulator-5554 shell settings put global animator_duration_scale 0
  "$ADB" -s emulator-5554 shell input keyevent 82 >/dev/null 2>&1 || true
  echo "Android emulator is ready: emulator-5554"
else
  echo "An Android device is already connected; using the existing ADB target(s)."
fi

cd "$ROOT_DIR"
./gradlew connectedDebugAndroidTest --stacktrace --console=plain
