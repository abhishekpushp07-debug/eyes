#!/usr/bin/env bash
# The run of round seventeen, unattended. Each part writes its own file; what a part says last stands in r17.txt.   r17.sh <commit>
S=/tmp/claude-0/s/504804402993/scratchpad; T=$S/T; K=/home/user/keeper; cd $K || exit 1
rm -f /tmp/round17-android.done; over() { [ -e /tmp/round17-android.done ] || touch /tmp/round17-android.done; }; trap over EXIT
say() { echo "$(date -u +%T) $*" >> $S/r17.txt; }
last() { cp "$(ls -t $K/build/book3-logs/*.log | head -1)" $S/r17-$1.log; }
[ -z "$(git status --short --untracked-files=no)" ] || { say "the tree is not clean, nothing ran"; exit 1; }
git checkout -q --detach "$1" || exit 1; say "START on $(git rev-parse --short HEAD)"
bash $T/guards.sh $K > $S/r17-guards.txt 2>&1; last guards; say "guards, seams, API, all test sources, APK: $(grep -m1 '^exit' $S/r17-guards.txt)"
cp app/build/outputs/apk/debug/app-debug.apk $S/apk/r17.apk 2>/dev/null
WAIT=2400 python3 $T/android.py $S/r17a :app :surfaces :apps:chat :ui:phone :apps:files :apps:evidence :apps:calls :apps:social :apps:photos :apps:casefile :apps:ledger :ui:kit :ui:hub :ui:settings :ui:testkit :media :media:video :platform :render:fx :render:scene3d > $S/r17-android.txt 2>&1
say "android: $(grep -c ' tests in ' $S/r17-android.txt) modules, $(grep -oE '[0-9]+ tests in' $S/r17-android.txt | awk '{n+=$1}END{print n+0}') tests, $(grep -c '^  RED' $S/r17-android.txt) red"
STUDIO_WALL_CLOCK=1 WORKERS=3 tools/book3/g.sh :surfaces:testDebugUnitTest --tests '*StrandsTest' --rerun > $S/r17-strands.txt 2>&1; last strands
say "StrandsTest, others beside it: $(ps -eo args | grep -cE '^bash tools/book3/[gp]\.sh'): $(tail -1 $S/r17-strands.txt)"
over; say "the examiner may begin (/tmp/round17-android.done); the pure run goes on beside him"
BOOK3_LOCK=/tmp/book3-pure-0.lock EXTRA="compileTitles simTitles" bash $T/pure.sh $K > $S/r17-pure.txt 2>&1; last pure; say "pure: $(head -1 $S/r17-pure.txt)"
WORKERS=3 tools/book3/g.sh --continue ktlintCheck > $S/r17-ktlint.txt 2>&1; last ktlint; say "ktlintCheck: $(tail -1 $S/r17-ktlint.txt)"
WORKERS=3 tools/book3/g.sh --continue ledgerCheck > $S/r17-ledger.txt 2>&1; last ledger; say "ledgerCheck: $(tail -1 $S/r17-ledger.txt)"
cd /home/user/keeper-brk && git checkout -- build-logic/convention/src/main docs/book3/marks.csv && python3 $S/ktbreak.py > $S/ktbreak.txt 2>&1; say "breaks of LedgerCheckTask: $(grep -c "^RED" $S/ktbreak.txt) noticed, $(grep -c "^LIVES" $S/ktbreak.txt) live"
cd $K && [ -z "$(git status --short --untracked-files=no)" ] && python3 $S/break161.py && SIDE=2 python3 $S/run161.py none s9 s10 p1 p2 p3 p4 p5 p6 p7 p8 > $S/run161-rest.txt 2>&1; git -C $K checkout -- apps/chat/src/main
say "the other ten breaks of 161: $(grep -c "^RED" $S/run161-rest.txt) noticed, $(grep -c "^LIVES" $S/run161-rest.txt) live"
say "DONE"
