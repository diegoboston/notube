#!/usr/bin/env bash
# Compile :app debug Kotlin and run JVM unit tests.
set -euo pipefail

ENV_SH="${ANDROID_BUILD_ENV:-$HOME/tmp/android-build/env.sh}"
if [[ ! -f "$ENV_SH" ]]; then
  echo "Missing build env: $ENV_SH" >&2
  echo "Install JDK/SDK/Gradle under ~/tmp/android-build and create env.sh first." >&2
  exit 1
fi

# shellcheck disable=SC1090
source "$ENV_SH"

ROOT="$(cd "$(dirname "$0")/../../../.." && pwd)"
cd "$ROOT"

exec ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest "$@"
