#!/usr/bin/env bash
# Full :app unit-test suite with one automatic rerun of failed test classes.
#
# Under heavy load (4 workers), a few Compose UI tests sometimes time out while
# waiting for the app to go idle; which ones changes from run to run, and they
# pass when run alone. This script runs the whole suite, then reruns each failed
# class on its own. Only a class that fails again counts as a real failure.
#
# Usage: tools/full-suite.sh [workers]     (default 4)
# Known timing-sensitive classes: tools/known-flaky.txt (marked on rerun; add a class there once you have seen
# it pass alone twice).
# Exit code: 0 = all green (possibly after rerun), 1 = real failures, 2 = build error.
set -u
cd "$(dirname "$0")/.."
WORKERS="${1:-4}"
RESULTS=app/build/test-results/testGeneralDebugUnitTest

./gradlew --max-workers="$WORKERS" -q --continue testGeneralDebugUnitTest
first=$?

if [ ! -d "$RESULTS" ]; then echo "No test results – build error."; exit 2; fi

# Classes with a <failure> or <error> in their JUnit XML.
failed=$(grep -l -E '<failure|<error' "$RESULTS"/*.xml 2>/dev/null \
  | sed -E 's#.*/TEST-(.*)\.xml#\1#' | sort -u)
total=$(grep -h -o 'tests="[0-9]*"' "$RESULTS"/*.xml | grep -o '[0-9]*' | paste -sd+ | bc)

if [ -z "$failed" ]; then
  if [ "$first" -ne 0 ]; then echo "Gradle failed without test failures – build error."; exit 2; fi
  echo "ALL GREEN: $total tests, first run."; exit 0
fi

echo "First run: $(echo "$failed" | wc -l) class(es) failed of $total tests – rerunning alone:"
echo "$failed" | sed 's/^/  /'
# The rerun overwrites the results: keep the first failure, so its cause can still be read.
KEEP=app/build/first-run-failures; rm -rf "$KEEP"; mkdir -p "$KEEP"
for c in $failed; do
  cp "$RESULTS/TEST-$c.xml" "$KEEP/" && grep -m1 -oE '<(failure|error) message="[^"]{0,200}' "$KEEP/TEST-$c.xml" | sed "s/^/  $c: /"
done
real=""
for c in $failed; do
  if ./gradlew --max-workers=1 -q testGeneralDebugUnitTest --tests "$c" >/dev/null 2>&1; then
    if grep -qx "$c" tools/known-flaky.txt 2>/dev/null; then echo "  passed alone: $c (known flaky)"; else echo "  passed alone: $c (NEW – not in tools/known-flaky.txt, worth a look)"; fi
  else
    echo "  FAILED AGAIN: $c"; real="$real $c"
  fi
done

if [ -z "$real" ]; then echo "ALL GREEN: $total tests (load timeouts passed on rerun)."; exit 0; fi
echo "REAL FAILURES:$real"; exit 1
