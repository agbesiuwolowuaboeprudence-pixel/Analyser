#!/usr/bin/env bash
# Builds and runs the Java access checker (needs JDK 17+).
#   bash scripts/rbac.sh test [-v]                     run the tests (-v lists every test)
#   bash scripts/rbac.sh bench samples/large.csv       time 200 queries on the large policy
#   bash scripts/rbac.sh <policy-file> <command> ...   e.g. samples/scenarios.csv can ama approve grades_csm281
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf build && mkdir -p build/classes build/test-classes
javac -d build/classes src/java/rbac/*.java
if [ "${1:-}" = "test" ] || [ "${1:-}" = "bench" ]; then
  main=rbac.JavaTests; [ "$1" = "bench" ] && main=rbac.Benchmark
  shift
  sep=:; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) sep=';' ;; esac   # Java on Windows (Git Bash) needs ;
  javac -cp build/classes -d build/test-classes tests/java/rbac/*.java
  java -cp "build/classes${sep}build/test-classes" "$main" "$@"
else
  java -cp build/classes rbac.Main "$@"
fi
