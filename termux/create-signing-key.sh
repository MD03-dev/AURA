#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$HOME/.aura-signing"
mkdir -p "$DEST"
chmod 700 "$DEST"
KEYSTORE="$DEST/aura-release.jks"
if [ -f "$KEYSTORE" ]; then
  echo "Keystore already exists: $KEYSTORE"
  echo "Back it up securely. Do not overwrite it if you have already released an APK."
  exit 1
fi
keytool -genkeypair -v \
  -keystore "$KEYSTORE" \
  -alias aura_release \
  -keyalg RSA -keysize 3072 -validity 10000
chmod 600 "$KEYSTORE"
echo
echo "Signing key created at: $KEYSTORE"
echo "IMPORTANT: Back up this file and its passwords in a secure place. Never commit it to GitHub."
