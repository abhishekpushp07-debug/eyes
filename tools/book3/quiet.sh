#!/usr/bin/env bash
# The tests that measure time, with no other build of this computer beside them (decision 25: measured alone, never raised)
# and by the clock on the wall (decision 45: elsewhere two of them count the time of their own thread).
#   tools/book3/quiet.sh            all four limits         tools/book3/quiet.sh :engine:test --tests '*LoaderTest'
cd "$(git rev-parse --show-toplevel)" || exit 1
exec 7>/tmp/book3-join.lock 8>/tmp/book3-gradle.lock; flock 7; flock 8
for _ in $(seq 1 24); do [ "$(cut -d. -f1 /proc/loadavg)" -lt 3 ] && break; sleep 5; done
echo "load $(cut -d' ' -f1 /proc/loadavg)"
export BOOK3_LOCK=/tmp/book3-quiet.lock STUDIO_PURE=1 STUDIO_WALL_CLOCK=1
if [ $# -gt 0 ]; then tools/book3/g.sh "$@" --rerun; exit; fi
tools/book3/g.sh :engine:test --tests '*LoaderTest' --tests '*HistoryTest' --tests '*SearchBudgetTest' --rerun; one=$?
tools/book3/g.sh :script:compiler:test --tests '*PackBudgetTest' --rerun; exit $((one | $?))
