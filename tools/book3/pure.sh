#!/usr/bin/env bash
# Builds and tests the pure modules without Android and without dl.google.com. Same words as g.sh:
#   tools/book3/pure.sh :engine:test --tests 'studio.engine.CaseFileTest'
# A pass here is a real compile and a real run, but the whole build with its lint and seam checks stays the judge.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=build/book3-logs/pure-$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -p tools/book3/pure --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$log" | cut -c1-260 | head -40
echo "exit $code · $(grep -cE ' PASSED$' "$log") passed lines · log $log"; exit $code
