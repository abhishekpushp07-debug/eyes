#!/bin/bash
# t.sh <gradle args>: runs and prints little; tries again when the daemon was killed
cd /home/user/eyes-c; export WORKERS=1
S=/tmp/claude-0/s/489738367138/scratchpad
rm -rf surfaces/build/test-results/testDebugUnitTest surfaces/build/test-results/recordShots
for i in 1 2 3; do
  bash tools/book3/g.sh "$@" > $S/g.txt 2>&1
  grep -q "daemon disappeared" $S/g.txt || break
  echo "daemon killed, again"; sleep 20
done
grep -nE "e: |exit|FAILED" $S/g.txt | sed 's/file:.*timeline.//' | cut -c1-260 | head -${N:-40}
python3 $S/f.py ${W:-300}
