#!/usr/bin/env bash
# Runs data generation (./gradlew runData) and fails if it changed, added or removed anything under
# src/generated/resources, which is committed so a build never needs runData. After changing a provider in src/datagen,
# run this (or runData) and commit the result. It compares with the tree as it was before the run, so it works on
# uncommitted work too.
#
#   JAVA_HOME=~/.gradle/jdks/jdk-25.0.5.1+2 tools/ci/datagen.sh
set -euo pipefail
cd "$(dirname "$0")/../.."

before=$(mktemp -d)
trap 'rm -rf "$before"' EXIT
mkdir -p src/generated/resources
cp -r src/generated/resources/. "$before"

./gradlew runData

# .cache is the generator's own bookkeeping and is not committed
if ! diff -r -x .cache "$before" src/generated/resources > "$before.diff"; then
  echo "runData changed the generated data. Commit what it wrote:" >&2
  cat "$before.diff" >&2
  rm -f "$before.diff"
  exit 1
fi
rm -f "$before.diff"
echo "runData left src/generated/resources unchanged"
