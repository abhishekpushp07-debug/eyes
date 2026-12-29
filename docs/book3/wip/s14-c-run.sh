#!/bin/bash
# run.sh <gradle args>: runs on a snapshot of my worktree in a tree of its own, so that I can go on writing.
# PLAN=<file>: with all breaks of the plan in it, one after another.
S=/tmp/claude-0/s/194188558966/scratchpad/c; T=$S/tree
cd /home/user/eyes-c
snap(){ export GIT_INDEX_FILE=$(mktemp -u $S/idx.XXXX); git read-tree HEAD; git add -A; t=$(git write-tree); rm -f $GIT_INDEX_FILE; unset GIT_INDEX_FILE; git commit-tree $t -p HEAD -m snap; }
C=$(snap)
exec 7>$S/tree.lock; flock 7
exec 8>/tmp/book3-gradle.lock; flock 8
git -C $T checkout -q --force --detach $C && git -C $T clean -fdq -e local.properties
grep -qs sdk.dir $T/local.properties || cp local.properties $T/
echo "$(date +%T) start $C $*" >> $S/state
cd $T
if [ -n "$PLAN" ]; then rm -f $S/mutants.txt; python3 $S/mut.py on $PLAN || exit 1; set -- :surfaces:testDebugUnitTest --tests studio.surfaces.MutantRunTest; fi
BOOK3_LOCK=$S/own.lock tools/book3/g.sh "$@" 7>&- 8>&-; code=$?
if [ -n "$PLAN" ]; then python3 $S/mut.py off $PLAN; cp $S/mutants.txt $S/mutants.$(basename $PLAN .py).txt; python3 $S/mut.py report $PLAN; fi
if [ -n "$SHOTS" ]; then mkdir -p $S/shots; (cd surfaces/src/test/snapshots && git status --short . | awk "{print \$2}" | xargs -r -n1 basename | xargs -r cp -t $S/shots); fi
echo "$(date +%T) end $code" >> $S/state
exit $code
