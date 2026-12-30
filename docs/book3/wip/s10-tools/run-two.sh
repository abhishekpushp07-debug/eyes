#!/usr/bin/env bash
# tools/book3/p.sh for four agents on one computer: two builds at a time instead of one, and only the lines that matter.
# Same tasks, same checks. two.sh :engine:test --tests 'studio.engine.X' ...    Prints failures, findings and the count of tests.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/$(date +%H%M%S)-$$.log; start=$SECONDS
# Two builds in one checkout take the classes from under each other. The second one waits here.
exec 7>build/.one-build.lock; flock 7
while :; do for slot in 1 2; do exec 9>/tmp/book3-slot$slot.lock; flock -n 9 && { [ $slot = 1 ] || [ $(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo) -gt 4500 ]; } && break 2; exec 9>&-; done; sleep 1; done
queued=$((SECONDS-start)); touch build/.started
# Our own build processes grow for hours. When nobody builds and memory is short, begin with fresh ones. Only what this
# checkout started is stopped, and it is written down. Everybody else's idle ones end by themselves after ten minutes.
other=$((3-slot)); exec 8>/tmp/book3-slot$other.lock
if [ $(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo) -lt 9000 ] && flock -n 8; then
  for p in $(pgrep -f 'GradleDaemon|kotlin-build-tools-compat'); do
    tr '\0' '\n' </proc/$p/environ 2>/dev/null | grep -qE "^PWD=$root(/|\$)" && kill $p && echo "$(date +%H:%M:%S) $root stopped its idle build process $p" >>/tmp/claude-0/s/740346111633/scratchpad/stopped.log
  done; sleep 2
fi
exec 8>&-
# The real settings since the first round of the join, the older side build before it.
if grep -q STUDIO_PURE settings.gradle.kts; then export STUDIO_PURE=1; way=("-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8" -Dorg.gradle.daemon.idletimeout=600000); else way=(-p tools/book3/pure); fi
./gradlew "${way[@]}" --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&- 7>&-; code=$?
exec 9>&-
[ $code = 0 ] || { grep -nE '^e: |^w: | FAILED$|Error: |Exception: |^> .*failed|What went wrong' "$log" | cut -c1-260 | sort -u -t: -k1,1n | head -30
  grep -oE '[a-zA-Z0-9/._-]+\.kts?:[0-9]+:[0-9]+: .*' "$log" | grep -v '^e:' | sed "s#$root/##" | sort -u | cut -c1-200 | head -60; }
find . -path '*/build/test-results/test/*.xml' -newer build/.started -print0 2>/dev/null | xargs -0 -r grep -hoE '<testsuite [^>]*' \
  | awk '{for(i=1;i<=NF;i++){split($i,a,"\"");if($i~/^tests=/)t+=a[2];if($i~/^(failures|errors)=/)f+=a[2];if($i~/^skipped=/)s+=a[2]}} END{if(t)print "tests run now: " t " · failed " f+0 " · skipped " s+0}'
echo "exit $code · waited ${queued}s · took $((SECONDS-start-queued))s · log $log"; exit $code
