#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

if [ -z "${PREFIX:-}" ] || [[ "${PREFIX}" != *com.termux* ]]; then
  echo "Run this script inside Termux (not a regular Linux shell)."
  exit 1
fi

pkg update -y
pkg upgrade -y
pkg install -y git curl wget unzip zip openjdk-21 android-sdk aapt2 d8 apksigner zipalign rust clang make

mkdir -p "$HOME/storage/shared" 2>/dev/null || true

echo
echo "Base Termux tools installed. Next:"
echo "  1) Put/extract the AURA project under ~/AURA-v0.1 (not /sdcard)."
echo "  2) Run termux/check-env.sh and confirm the Android SDK Platform 36 is installed."
echo "  3) Read docs/TERMUX.md."
