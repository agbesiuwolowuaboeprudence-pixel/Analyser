#!/usr/bin/env bash
# Builds and runs the Java access checker (needs JDK 17+).
#   ./scripts/rbac.sh test [-v]                     run the tests (-v lists every test)
#   ./scripts/rbac.sh <policy-file> <command> ...   e.g. samples/scenarios.csv can ama approve grades_csm281
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf build && mkdir -p build/classes build/test-classes
javac -d build/classes src/java/rbac/*.java
if [ "${1:-}" = "test" ]; then
  shift
  javac -cp build/classes -d build/test-classes tests/java/rbac/*.java
  java -cp build/classes:build/test-classes rbac.JavaTests "$@"
else
  java -cp build/classes rbac.Main "$@"
fi
