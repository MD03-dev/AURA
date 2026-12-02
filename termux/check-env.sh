#!/data/data/com.termux/files/usr/bin/bash
set -u
printf '%s\n' "== AURA / Termux environment check =="
printf 'Architecture: '; uname -m
printf 'Android: '; getprop ro.build.version.release 2>/dev/null || echo unknown
printf 'Android CPU ABI: '; getprop ro.product.cpu.abi 2>/dev/null || echo unknown
printf 'Android ABI list: '; getprop ro.product.cpu.abilist 2>/dev/null || echo unknown
printf 'Termux package architecture: '; dpkg --print-architecture 2>/dev/null || echo unknown
printf 'Termux prefix: %s\n' "${PREFIX:-not-set}"
printf 'Java: '; java -version 2>&1 | head -n 1 || true
printf 'Gradle: '; if [ -x "$(dirname "$0")/../gradlew" ]; then echo 'project bootstrap available'; else echo 'missing'; fi
printf 'aapt2: '; command -v aapt2 || echo 'not installed'
printf 'Available storage: '; df -h "$HOME" 2>/dev/null | tail -n 1 || echo unknown
printf 'Memory: '; free -h 2>/dev/null | awk 'NR==2 {print $2 " total, " $7 " available"}' || echo unknown
SDK_PATH="${ANDROID_HOME:-${PREFIX:-/nonexistent}/opt/android-sdk}"
printf 'ANDROID_HOME candidate: %s\n' "$SDK_PATH"
if [ -d "$SDK_PATH" ]; then
  [ -d "$SDK_PATH/platforms/android-36" ] && echo 'Android platform 36: found' || echo 'Android platform 36: MISSING'
  if [ -d "$SDK_PATH/build-tools/36.0.0" ]; then echo 'Build tools 36.0.0: found'; else echo 'Build tools 36.0.0: MISSING'; fi
else
  echo 'Android SDK directory: MISSING'
fi
if [ "$(uname -m)" != "aarch64" ]; then
  echo 'BUILD NOTE: use GitHub Actions; the Termux environment is not 64-bit ARM.'
fi
