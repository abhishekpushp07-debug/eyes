#!/usr/bin/env bash
# Builds and tests ONLY the pure modules, without Google's Maven and without the Android SDK. Same Kotlin, same sources, same warnings.
#   tools/book3/pure.sh :engine:test --tests 'studio.engine.SpanRunTest'     tools/book3/pure.sh lint
# It is not the gate: no module graph, mount, purity, seam or API check runs here.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
p=build/pure; mkdir -p $p build/book3-logs ~/.gradle/init.d
cp -u tools/book3/central-mirror.init.gradle.kts ~/.gradle/init.d/ 2>/dev/null
cp tools/book3/pure/*.kts $p/ || exit 1
log=build/book3-logs/pure-$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -p $p --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |^w: |FAILED$|\.kts?:[0-9]+:[0-9]+|^\* What went wrong' "$log" | cut -c1-260 | head -45
echo "exit $code · $(grep -oE 'PURE [0-9].*' "$log" | tr '\n' ' ') · log $log"; exit $code
