#!/usr/bin/env bash
# One Android build at a time for the crew, bounded in memory. Not committed.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/droid-$(date +%H%M%S).log; touch "$log.start"
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew --console=plain --max-workers=3 "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8" -Pkotlin.daemon.jvmargs=-Xmx2560m "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A14 -m12 '^e: |FAILED$|^\* What went wrong' "$log" | sed "s#file://$root/##" | cut -c1-240 | head -50
find . -path '*/build/test-results/*' -name 'TEST-*.xml' -newer "$log.start" -exec grep -ho '<testsuite [^>]*errors="[0-9]*"' {} + | cut -c1-200
rm -f "$log.start"; echo "exit $code · log $log"; exit $code
