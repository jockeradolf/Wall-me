#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle is required. Open this project in Android Studio or install Gradle 8.x." >&2
  exit 2
fi
gradle --no-daemon assembleDebug
printf '\nAPK: %s\n' "$PWD/app/build/outputs/apk/debug/app-debug.apk"
