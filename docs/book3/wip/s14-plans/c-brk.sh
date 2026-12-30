#!/bin/bash
# brk.sh <plan>: the plan is on; runs it, and with APP some tests of the app beside it
C=/tmp/claude-0/s/037798797309/scratchpad/c; cd /home/user/s14-c; M=${MOD:-surfaces}; extra=()
[ -n "$APP" ] && { extra=(:app:testDebugUnitTest); for t in $APP; do extra+=(--tests "$t"); done; }
tools/book3/g.sh -I docs/book3/wip/s14-heap.init.gradle.kts --continue :$M:testDebugUnitTest --tests '*MutantRunTest' "${extra[@]}" > $C/brk-$1.log 2>&1
grep -E '^exit|^e: |^[0-9]+:e:' $C/brk-$1.log | cut -c1-300
python3 $C/brk.py report $C/$1.py
