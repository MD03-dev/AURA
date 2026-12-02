#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

if [ -z "${PREFIX:-}" ] || [[ "${PREFIX}" != *com.termux* ]]; then
  echo "Run this script inside Termux (not a regular Linux shell)."
  exit 1
fi

pkg update -y
pkg upgrade -y
# Keep the base install small, especially on low-storage 32-bit devices.
pkg install -y git curl wget unzip zip coreutils

if [ "$(uname -m)" = "aarch64" ]; then
  pkg install -y openjdk-21 rust clang make android-sdk aapt2 d8 apksigner zipalign
else
  echo "Skipping JDK, native build tools and Android SDK: this Termux environment is not aarch64."
  echo "Use GitHub Actions for APK builds; install Rust separately only if you need local Rust tests."
fi

mkdir -p "$HOME/storage/shared" 2>/dev/null || true

echo
echo "Base Termux tools installed. Next:"
echo "  1) Keep the AURA project under ~/AURA-v0.1 (not /sdcard)."
echo "  2) Run termux/check-env.sh."
echo "  3) On 32-bit Termux, use the GitHub Actions APK workflow."
echo "  4) Read docs/TERMUX.md."
