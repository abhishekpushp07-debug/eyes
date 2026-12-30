#!/usr/bin/env bash
# measure.sh <commit> <name>: the whole pure run and the Android part over one commit, in the worktree eyes-check, so that the lead can go on.
S=/tmp/claude-0/s/019410762225/scratchpad; cd /home/user/eyes-check || exit 1
exec 6>/tmp/s15-check.lock; flock 6
git checkout -q --detach "$1" 6>&- || { echo "no checkout" > $S/lead/$2p.txt; exit 1; }; git log --oneline -1 > $S/lead/$2.txt
: > $S/lead/$2p.txt; : > $S/lead/$2a.txt
BOOK3_LOCK=/tmp/book3-pure-2.lock WORKERS=3 bash tools/book3/p.sh test checkPurity checkGenericity checkModuleGraph simTitles --continue > $S/lead/$2p.txt 2>&1 6>&-; echo end >> $S/lead/$2p.txt
WORKERS=2 bash tools/book3/g.sh :app:compileDebugKotlin mountCheck :app:testDebugUnitTest --tests '*PluginWiringTest' :apps:casefile:testDebugUnitTest \
  :surfaces:testDebugUnitTest --tests 'studio.surfaces.grounds.*' :ui:phone:testDebugUnitTest --tests 'studio.ui.phone.lock.*' --tests 'studio.ui.phone.shell.*' \
  --continue > $S/lead/$2a.txt 2>&1 6>&-; echo end >> $S/lead/$2a.txt
