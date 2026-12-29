#!/usr/bin/env bash
# One Gradle build at a time for the whole crew; the log goes to a file, only the first failure is printed.
#   tools/book3/g.sh :engine:test --tests 'studio.engine.HandOverTest'
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$log" | cut -c1-260 | head -40
echo "exit $code · $(grep -cE ' PASSED$' "$log") passed lines · log $log"; exit $code
