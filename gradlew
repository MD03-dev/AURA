#!/usr/bin/env bash
# Lightweight Gradle bootstrap for this source bundle; avoids requiring a wrapper JAR.
set -euo pipefail
VERSION="9.6.0"
if [ -n "${GRADLE_USER_HOME:-}" ]; then BASE="$GRADLE_USER_HOME/aura-wrapper"; else BASE="$HOME/.gradle/aura-wrapper"; fi
GRADLE_HOME="$BASE/gradle-$VERSION"
if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  mkdir -p "$BASE"
  ARCHIVE="$BASE/gradle-$VERSION-bin.zip"
  echo "Downloading Gradle $VERSION ..."
  curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ARCHIVE"
  unzip -q -o "$ARCHIVE" -d "$BASE"
  rm -f "$ARCHIVE"
fi
exec "$GRADLE_HOME/bin/gradle" "$@"
