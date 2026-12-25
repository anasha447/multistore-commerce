#!/usr/bin/env bash
# Prints why a Maven test run failed, from its log. Exits 3 when Postgres or Redis for the tests never started: no test
# ran then, and running them again only takes time.
#   scripts/ci/test-failure.sh run-1.log
set -uo pipefail
log=$1
if grep -qE 'NoClassDefFoundError|ExceptionInInitializerError' "$log" &&
  grep -q 'com.ecommerce.store.Containers' "$log"; then
  echo "::error::Postgres or Redis for the tests did not start, so no test ran. The first causes in the log:"
  grep -E '^Caused by: ' "$log" | grep -v 'ExceptionInInitializerError' | cut -c1-400 | awk '!seen[$0]++' | head -8
  exit 3
fi
grep -E '^\[ERROR\]  |Expecting|but was|expected:' "$log" | head -30
echo "--- Redis"
grep -E 'Redis did not answer|Redis: State' "$log" | tail -20
exit 0
