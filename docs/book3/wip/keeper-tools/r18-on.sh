#!/usr/bin/env bash
# Goes on with the run of round eighteen from the first step that has no result in r18.txt, on the same commit.   r18-on.sh
S=/tmp/claude-0/s/504804402993/scratchpad; T=$S/T; K=/home/user/keeper; cd $K || exit 1
pgrep -f 'r18\.sh' > /dev/null && { echo "r18.sh still runs: nothing to do"; exit 0; }
over() { [ -e /tmp/round18-android.done ] || touch /tmp/round18-android.done; }; trap over EXIT
say() { echo "$(date -u +%T) $*" >> $S/r18.txt; }
last() { cp "$(ls -t $K/build/book3-logs/*.log | head -1)" $S/r18-$1.log; }
open() { ! grep -qE "^[0-9:]{8} $1:" $S/r18.txt; }
[ "$(git rev-parse --short HEAD)" = "$(awk '/START on/{print $4}' $S/r18.txt | tail -1)" ] && [ -z "$(git status --short --untracked-files=no)" ] || { echo "the tree is not on the commit of the run, or not clean"; exit 1; }
say "GOES ON"
if open "guards, seams, API, all test sources, APK"; then bash $T/guards.sh $K > $S/r18-guards.txt 2>&1; last guards; say "guards, seams, API, all test sources, APK: $(grep -m1 '^exit' $S/r18-guards.txt)"; cp app/build/outputs/apk/debug/app-debug.apk $S/apk/r18.apk; fi
if open StrandsTest; then STUDIO_WALL_CLOCK=1 WORKERS=3 tools/book3/g.sh :surfaces:testDebugUnitTest --tests '*StrandsTest' --rerun > $S/r18-strands.txt 2>&1; last strands; say "StrandsTest: $(tail -1 $S/r18-strands.txt)"; mkdir -p $S/strands; cp surfaces/build/test-results/testDebugUnitTest/TEST-*StrandsTest.xml $S/strands/; fi
if open android; then
  left=(); for m in :app :surfaces :apps:chat :ui:phone :apps:files :apps:evidence :apps:calls :apps:social :apps:photos :apps:casefile :apps:ledger :ui:kit :ui:hub :ui:settings :ui:testkit :media :media:video :platform :render:fx :render:scene3d; do grep -q "^$m: .* tests in " $S/r18-android.txt 2>/dev/null || left+=($m); done
  [ ${#left[@]} -eq 0 ] || WAIT=2400 python3 $T/android.py $S/r18a "${left[@]}" >> $S/r18-android.txt 2>&1
  say "android: $(grep -c ' tests in ' $S/r18-android.txt) modules, $(grep -oE '[0-9]+ tests in' $S/r18-android.txt | awk '{n+=$1}END{print n+0}') tests, $(grep -c '^  RED' $S/r18-android.txt) red"
fi
cp $S/strands/TEST-*StrandsTest.xml surfaces/build/test-results/testDebugUnitTest/; over
if open pure; then BOOK3_LOCK=/tmp/book3-pure-0.lock EXTRA="compileTitles simTitles" bash $T/pure.sh $K > $S/r18-pure.txt 2>&1; last pure; say "pure: $(head -1 $S/r18-pure.txt)"; fi
if open convention; then WORKERS=2 tools/book3/p.sh :build-logic:convention:test > $S/r18-conv.txt 2>&1; last conv; say "convention: $(tail -1 $S/r18-conv.txt)"; fi
if open ktlintCheck; then WORKERS=3 tools/book3/g.sh --continue ktlintCheck > $S/r18-ktlint.txt 2>&1; last ktlint; say "ktlintCheck: $(tail -1 $S/r18-ktlint.txt)"; fi
if open ledgerCheck; then WORKERS=3 tools/book3/g.sh --continue ledgerCheck > $S/r18-ledger.txt 2>&1; last ledger; say "ledgerCheck: $(tail -1 $S/r18-ledger.txt)"; fi
say "DONE"
