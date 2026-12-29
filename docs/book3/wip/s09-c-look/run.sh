#!/bin/bash
# run.sh <gradle args>: one build, then the failures of every module written since
cd /home/user/w/c; now=$(date +%s)
bash build/droid.sh "$@" -x compileTitles --continue > build/look/out.txt 2>&1; tail -1 build/look/out.txt
grep -hE '^e: ' $(ls -t build/book3-logs/droid-*.log | head -1) | sed 's#file:///home/user/w/c/##' | cut -c1-300 | head -12
for m in apps/social apps/chat; do echo "== $m"; python3 build/look/red.py $m $now | cut -c1-${WIDE:-420}; done
