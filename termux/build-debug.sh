#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

ARCH="$(uname -m)"
if [ "$ARCH" != "aarch64" ]; then
  echo "This Termux Android build helper requires 64-bit ARM (aarch64)."
  echo "Detected: $ARCH. This device's 32-bit Termux cannot run the required Android SDK build tools."
  echo "Use the GitHub Actions workflow to build the universal APK instead."
  exit 3
fi

if [ -z "${ANDROID_HOME:-}" ]; then
  if [ -d "${PREFIX:-/nonexistent}/opt/android-sdk" ]; then
    export ANDROID_HOME="$PREFIX/opt/android-sdk"
  else
    export ANDROID_HOME="$HOME/Android/Sdk"
  fi
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"

if [ ! -d "$ANDROID_HOME/platforms/android-36" ]; then
  echo "Missing Android SDK platform: $ANDROID_HOME/platforms/android-36"
  echo "Install Android SDK Platform 36 first, or build on your PC with Android Studio."
  exit 2
fi

GRADLE_BIN="$ROOT/gradlew"
if [ ! -x "$GRADLE_BIN" ]; then
  chmod +x "$GRADLE_BIN"
fi

AAPT_ARGS=()
AAPT_BIN="${PREFIX:-/nonexistent}/bin/aapt2"
if [ ! -x "$AAPT_BIN" ] && [ -x "$ANDROID_HOME/build-tools/36.0.0/aapt2" ]; then
  AAPT_BIN="$ANDROID_HOME/build-tools/36.0.0/aapt2"
fi
if [ -x "$AAPT_BIN" ]; then
  AAPT_ARGS+=("-Pandroid.aapt2FromMavenOverride=$AAPT_BIN")
fi

# Keep memory use bounded on phones. For low-RAM devices, a full Android build may still be unstable.
mkdir -p "$HOME/tmp"
export TMPDIR="$HOME/tmp"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Xmx1536m -Djava.io.tmpdir=$TMPDIR"
"$GRADLE_BIN" --no-daemon --max-workers=2 "${AAPT_ARGS[@]}" :app:assembleDebug

APK="$ROOT/app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK" ]; then
  mkdir -p "$ROOT/dist"
  cp "$APK" "$ROOT/dist/AURA-v0.1.1-universal-debug.apk"
  echo "Build finished: $ROOT/dist/AURA-v0.1.1-universal-debug.apk"
else
  echo "Gradle finished but APK was not found at expected path."
  exit 3
fi
