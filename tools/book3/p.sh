#!/usr/bin/env bash
# Like g.sh, for the modules without Android only: works while dl.google.com is closed.
#   tools/book3/p.sh :engine:test --tests 'studio.engine.WorldTest'      also: detekt ktlintCheck checkPurity checkGenericity simTitles
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -p tools/book3/pure --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$log" | cut -c1-260 | head -40
echo "exit $code · log $log"; exit $code
