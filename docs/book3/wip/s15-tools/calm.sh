#!/usr/bin/env bash
# calm.sh <gradle args>: one run with every build lock of the crew held, so that nothing of ours runs beside it.
cd /home/user/eyes || exit 1
exec 5>/tmp/book3-pure-0.lock 6>/tmp/book3-pure-1.lock 7>/tmp/book3-gradle.lock
flock 5; flock 6; flock 7
for i in $(seq 1 30); do [ "$(ps -eo args | grep -c "[G]radleWorkerMain")" = 0 ] && break; sleep 2; done
echo "alone since $(date +%T), load $(cut -d' ' -f1 /proc/loadavg)"
BOOK3_LOCK=/tmp/book3-quiet.lock bash tools/book3/p.sh "$@" 5>&- 6>&- 7>&-
echo "end $(date +%T)"
