#!/data/data/com.termux/files/usr/bin/bash
set -u
printf '%s\n' "== AURA / Termux environment check =="
printf 'Architecture: '; uname -m
printf 'Android: '; getprop ro.build.version.release 2>/dev/null || echo unknown
printf 'Termux prefix: %s\n' "${PREFIX:-not-set}"
printf 'Java: '; java -version 2>&1 | head -n 1 || true
printf 'Gradle: '; if [ -x "$(dirname "$0")/../gradlew" ]; then echo 'project bootstrap available'; else echo 'missing'; fi
printf 'aapt2: '; command -v aapt2 || echo 'not installed'
SDK_PATH="${ANDROID_HOME:-${PREFIX:-/nonexistent}/opt/android-sdk}"
printf 'ANDROID_HOME candidate: %s\n' "$SDK_PATH"
if [ -n "$SDK_PATH" ]; then
  [ -d "$SDK_PATH/platforms/android-36" ] && echo 'Android platform 36: found' || echo 'Android platform 36: MISSING'
  if [ -d "$SDK_PATH/build-tools/36.0.0" ] || [ -d "$SDK_PATH/build-tools/36.1.0" ]; then echo 'Build tools 36.x: found'; else echo 'Build tools 36.x: MISSING'; fi
fi
if [ "$(uname -m)" != "aarch64" ]; then
  echo 'WARNING: this Termux helper expects ARM64 (aarch64).'
fi
