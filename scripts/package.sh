#!/usr/bin/env bash
# Builds the submission ZIP required by brief Section C2, after checking that every item is there.
#   bash scripts/package.sh <StudentID>        e.g. bash scripts/package.sh 20912345
# Writes git-log.txt, then dist/PP2026_<StudentID>_P36.zip. Nothing is built if an item is missing.
set -uo pipefail
cd "$(dirname "$0")/.."
id="${1:-}"
if ! [[ "$id" =~ ^[A-Za-z0-9]+$ ]]; then
  echo "Usage: bash scripts/package.sh <StudentID>   (letters and digits only)"; exit 1
fi
git log --stat > git-log.txt || { echo "STOPPED: git log failed; run this inside the repository."; exit 1; }

missing=0
check() { if eval "$2"; then echo "  [ok]      $1"; else echo "  [MISSING] $1"; missing=$((missing + 1)); fi; }
echo "Checking the submission (brief C2):"
check "src/ with the Prolog modules and the Java checker" '[ -f src/prolog/main.pl ] && [ -d src/java/rbac ]'
check "README.md" '[ -f README.md ]'
check "samples/ with inputs and recorded outputs" '[ -f samples/scenarios.csv ] && [ -f samples/expected-output.txt ]'
check "tests/ and tests/TEST_RESULTS.md" '[ -d tests/prolog ] && [ -f tests/TEST_RESULTS.md ]'
check "screenshots/ with at least 5 images" '[ "$(ls screenshots/*.png screenshots/*.jpg 2>/dev/null | wc -l)" -ge 5 ]'
check "report/report.pdf" '[ -f report/report.pdf ]'
check "DECLARATION.md with every Member filled in" '[ -f DECLARATION.md ] && ! grep -q "(fill in)" DECLARATION.md'
check "git-log.txt" '[ -s git-log.txt ]'
if [ "$missing" -gt 0 ]; then echo "STOPPED: $missing item(s) missing; no ZIP was built."; exit 1; fi

name="PP2026_${id}_P36"
stage="dist/$name"
rm -rf "$stage" "dist/$name.zip" && mkdir -p "$stage"
# Only files tracked by Git, plus the generated log and the report: no build output or large test data.
git ls-files | while read -r f; do mkdir -p "$stage/$(dirname "$f")"; cp "$f" "$stage/$f"; done
cp git-log.txt "$stage/"; mkdir -p "$stage/report"; cp report/report.pdf "$stage/report/"
(cd "$stage" && jar cfM "../$name.zip" .) || { echo "STOPPED: could not create the ZIP (jar comes with the JDK)."; exit 1; }
rm -rf "$stage"
echo "Built dist/$name.zip"
