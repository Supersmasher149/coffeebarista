#!/usr/bin/env bash
# Runs the gametests headlessly and fails unless every required test passed.
#
# `./gradlew runGameTestServer` exits successfully even when tests fail, so this
# reads its log for "All N required tests passed" and prints the failing test
# lines when that is missing.
#
# Usage: tools/ci/gametests.sh [log-file]   (default: build/gametests.log)
# Needs a JDK that can run the Gradle wrapper (25 or older) as JAVA_HOME or on PATH.
set -uo pipefail

cd "$(dirname "$0")/../.."
log="${1:-build/gametests.log}"
mkdir -p "$(dirname "$log")"

./gradlew runGameTestServer --console=plain 2>&1 | tee "$log"
gradle_status=${PIPESTATUS[0]}

if [ "$gradle_status" -ne 0 ]; then
  echo "::error::runGameTestServer itself failed (exit $gradle_status)"
  exit "$gradle_status"
fi

if grep -Eq 'All [0-9]+ required tests passed' "$log"; then
  grep -E 'All [0-9]+ required tests passed' "$log"
  exit 0
fi

echo "::error::Gametests did not all pass"
echo "---- failing test lines ----"
grep -E 'required tests failed|(^|[^a-zA-Z])(FAIL|failed)([^a-zA-Z]|$)|Test .* failed|GameTestException|Exception' "$log" | head -100
echo "----------------------------"
echo "(full log: $log)"
exit 1
