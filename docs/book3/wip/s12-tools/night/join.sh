#!/usr/bin/env bash
cd /home/user/eyes || exit 1
S=/tmp/claude-0/s/175609544146/scratchpad; out=build/book3-whole; mkdir -p $out; rm -f $out/*; sum=$out/summary.txt
echo "head $(git rev-parse --short=9 HEAD), $(git status --short | wc -l) files changed" | tee -a $sum
step() { local n=$1 w=$2; shift 2; touch $out/$n.start; local a=$(date +%s)
  WORKERS=$w tools/book3/g.sh "$@" --continue > $out/$n.txt 2>&1; local c=$?
  { echo "== $n: exit $c, $(( ($(date +%s)-a)/60 )) min with waiting, ended $(date -u +%H:%M) UTC, $(tail -1 $out/$n.txt)"
    python3 $S/sum.py $n $out/$n.start
    l=$(grep -o 'build/book3-logs/[^ ]*log' $out/$n.txt | tail -1); [ $c = 0 ] || grep -E "^> Task .*FAILED|^e: |^Execution failed|daemon disappeared|forbidden title word" "$l" | cut -c1-240 | head -25
  } | tee -a $sum; return $c; }
step mine 2 :app:testDebugUnitTest --tests '*P67WiringTest' || exit 1
step pure 2 :kernel:test :script:model:test :script:compiler:test :script:cli:test :engine:test :sim:test :testkit:test compileTitles apiCheck
step phone 1 :ui:phone:testDebugUnitTest
step surfaces 1 :surfaces:testDebugUnitTest
step app 1 :app:testDebugUnitTest
step apps 1 :apps:evidence:testDebugUnitTest :apps:files:testDebugUnitTest checkGenericity checkPurity mountCheck
echo "ALL STEPS ENDED $(date -u +%H:%M) UTC" | tee -a $sum
