#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT/app/build/outputs/apk/release/app-release-unsigned.apk"
KEYSTORE="$HOME/.aura-signing/aura-release.jks"
ALIAS="aura_release"

if [ ! -f "$APK" ]; then
  echo "Unsigned release APK not found. Build it first with: ./gradlew :app:assembleRelease"
  exit 2
fi
if [ ! -f "$KEYSTORE" ]; then
  echo "Keystore not found. Run termux/create-signing-key.sh first."
  exit 2
fi
if ! command -v apksigner >/dev/null 2>&1 || ! command -v zipalign >/dev/null 2>&1; then
  echo "Install Termux-native signing tools: pkg install apksigner zipalign"
  exit 2
fi

mkdir -p "$ROOT/dist"
ALIGNED="$ROOT/dist/AURA-v0.1.1-aligned.apk"
SIGNED="$ROOT/dist/AURA-v0.1.1-release.apk"
zipalign -f -p 4 "$APK" "$ALIGNED"
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-key-alias "$ALIAS" \
  --out "$SIGNED" \
  "$ALIGNED"
apksigner verify --verbose --print-certs "$SIGNED"
sha256sum "$SIGNED" > "$SIGNED.sha256"
rm -f "$ALIGNED"
echo "Signed APK: $SIGNED"
