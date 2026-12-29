#!/usr/bin/env bash
# One Gradle build at a time for the whole crew; the log goes to a file, only the first failure and the test count are printed.
#   tools/book3/g.sh :engine:test --tests 'studio.engine.HandOverTest'
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
SDK=${STUDIO_SDK:-/opt/android-sdk}
# Until this computer has the Android SDK only :kernel :script:* :engine :sim :testkit and build-logic are built (settings.gradle.kts).
if ! grep -qs "^sdk.dir=" local.properties; then
  if [ -d "$SDK/platforms" ]; then echo "sdk.dir=$SDK" >> local.properties; else export STUDIO_PURE=1; fi
fi
mkdir -p build/book3-logs; log=build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>"${BOOK3_LOCK:-/tmp/book3-gradle.lock}"; flock 9
: > "$log.start"
# The computer has 15 GB. With the 4 GB of gradle.properties the kernel ended nine builds in two hours. With equal arguments every build shares
# one Kotlin daemon, and one real build fits beside one pure one.
./gradlew --console=plain --max-workers=${WORKERS:-3} "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8" -Pkotlin.daemon.jvmargs=-Xmx2560m "$@" >"$log" 2>&1 9>&-; code=$?
grep -q 'daemon disappeared' "$log" && echo "The kernel ended this build for want of memory: nothing was tested. Run it again."
[ $code = 0 ] || grep -nE -A25 -m1 '^e: |FAILED$|^\* What went wrong' "$log" | cut -c1-260 | head -40
# Only results written by this run. Nothing written means every test task was up to date: say so instead of claiming a number.
ran=$(find . -path '*/build/test-results/*' -name 'TEST-*.xml' -newer "$log.start" -exec grep -h -m1 '<testsuite ' {} + |
  awk 'function n(k,  m){m=k"=\"[0-9]+";if(match($0,m)){return substr($0,RSTART+length(k)+2,RLENGTH-length(k)-2)}return 0}
       {t+=n("tests");f+=n("failures")+n("errors");s+=n("skipped")}END{if(NR)printf "%d tests, %d failed, %d skipped",t,f,s;else printf "no test ran"}')
rm -f "$log.start"
echo "exit $code · $ran${STUDIO_PURE:+ · pure modules only} · log $log"; exit $code
