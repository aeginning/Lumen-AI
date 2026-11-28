#!/usr/bin/env bash
set -euo pipefail

if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle 9.6.0 is required. Install Gradle or open this project in Android Studio." >&2
  exit 1
fi

VERSION_LINE="$(gradle --version | grep -m1 '^Gradle ' || true)"
if [[ "$VERSION_LINE" != "Gradle 9.6.0" ]]; then
  echo "Expected Gradle 9.6.0, found: ${VERSION_LINE:-unknown}" >&2
  exit 1
fi

gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest
