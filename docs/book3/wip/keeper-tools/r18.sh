#!/usr/bin/env bash
# The run of round eighteen, unattended. What a part says last stands in r18.txt.   r18.sh <commit>
S=/tmp/claude-0/s/504804402993/scratchpad; T=$S/T; K=/home/user/keeper; cd $K || exit 1
over() { [ -e /tmp/round18-android.done ] || touch /tmp/round18-android.done; }; trap over EXIT; rm -f /tmp/round18-android.done $S/r18.txt
say() { echo "$(date -u +%T) $*" >> $S/r18.txt; }
last() { cp "$(ls -t $K/build/book3-logs/*.log | head -1)" $S/r18-$1.log; }
[ -z "$(git status --short --untracked-files=no)" ] || { say "the tree is not clean, nothing ran"; exit 1; }
git checkout -q --detach "$1" || exit 1; say "START on $(git rev-parse --short HEAD)"
bash $T/guards.sh $K > $S/r18-guards.txt 2>&1; last guards; say "guards, seams, API, all test sources, APK: $(grep -m1 '^exit' $S/r18-guards.txt)"
cp app/build/outputs/apk/debug/app-debug.apk $S/apk/r18.apk 2>/dev/null
STUDIO_WALL_CLOCK=1 WORKERS=3 tools/book3/g.sh :surfaces:testDebugUnitTest --tests '*StrandsTest' --rerun > $S/r18-strands.txt 2>&1; last strands
say "StrandsTest: $(tail -1 $S/r18-strands.txt)"; mkdir -p $S/strands; cp surfaces/build/test-results/testDebugUnitTest/TEST-*StrandsTest.xml $S/strands/
WAIT=2400 python3 $T/android.py $S/r18a :app :surfaces :apps:chat :ui:phone :apps:files :apps:evidence :apps:calls :apps:social :apps:photos :apps:casefile :apps:ledger :ui:kit :ui:hub :ui:settings :ui:testkit :media :media:video :platform :render:fx :render:scene3d > $S/r18-android.txt 2>&1
say "android: $(grep -c ' tests in ' $S/r18-android.txt) modules, $(grep -oE '[0-9]+ tests in' $S/r18-android.txt | awk '{n+=$1}END{print n+0}') tests, $(grep -c '^  RED' $S/r18-android.txt) red"
cp $S/strands/TEST-*StrandsTest.xml surfaces/build/test-results/testDebugUnitTest/   # the clocks are measured alone, on the same commit
over
BOOK3_LOCK=/tmp/book3-pure-0.lock EXTRA="compileTitles simTitles" bash $T/pure.sh $K > $S/r18-pure.txt 2>&1; last pure; say "pure: $(head -1 $S/r18-pure.txt)"
WORKERS=2 tools/book3/p.sh :build-logic:convention:test > $S/r18-conv.txt 2>&1; last conv; say "convention: $(tail -1 $S/r18-conv.txt)"
WORKERS=3 tools/book3/g.sh --continue ktlintCheck > $S/r18-ktlint.txt 2>&1; last ktlint; say "ktlintCheck: $(tail -1 $S/r18-ktlint.txt)"
WORKERS=3 tools/book3/g.sh --continue ledgerCheck > $S/r18-ledger.txt 2>&1; last ledger; say "ledgerCheck: $(tail -1 $S/r18-ledger.txt)"
say "DONE"
