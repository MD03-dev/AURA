#!/usr/bin/env bash
# Lightweight Gradle bootstrap for this source bundle; avoids requiring a wrapper JAR.
set -euo pipefail
VERSION="9.6.0"
EXPECTED_SHA256="bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01"
if [ -n "${GRADLE_USER_HOME:-}" ]; then BASE="$GRADLE_USER_HOME/aura-wrapper"; else BASE="$HOME/.gradle/aura-wrapper"; fi
GRADLE_HOME="$BASE/gradle-$VERSION"
if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  mkdir -p "$BASE"
  ARCHIVE="$BASE/gradle-$VERSION-bin.zip"
  echo "Downloading Gradle $VERSION ..."
  curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ARCHIVE"
  ACTUAL_SHA256="$(sha256sum "$ARCHIVE" | awk '{print $1}')"
  if [ "$ACTUAL_SHA256" != "$EXPECTED_SHA256" ]; then
    rm -f "$ARCHIVE"
    echo "Gradle checksum mismatch; refusing to extract an unverified distribution." >&2
    exit 4
  fi
  unzip -q -o "$ARCHIVE" -d "$BASE"
  rm -f "$ARCHIVE"
fi
exec "$GRADLE_HOME/bin/gradle" "$@"
