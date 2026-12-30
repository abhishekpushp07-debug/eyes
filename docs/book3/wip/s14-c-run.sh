#!/bin/bash
# [PLAN=file] [SHOTS=1] run.sh <gradle args>: on refs/c2/ready in a tree of its own. With PLAN all its breaks run too, one after another.
S=/tmp/s14/c2; T=$S/tree
exec 7>$S/tree.lock; flock 7
exec 8>/tmp/book3-gradle.lock; flock 8
cd $T; C=$(git rev-parse refs/c2/ready)
git checkout -q --force --detach $C && git clean -fdq -e local.properties
grep -qs sdk.dir local.properties || cp /home/user/eyes-c/local.properties .
echo "$(date +%T) start $C $PLAN $*" >> $S/state
[ -n "$PLAN" ] && { rm -f $S/mutants.txt $S/keep.json $S/stop; python3 $S/mut.py on $PLAN || exit 1; }
BOOK3_LOCK=$S/own.lock tools/book3/g.sh "$@" 7>&- 8>&-; code=$?
[ -n "$PLAN" ] && { python3 $S/mut.py off $PLAN; cp $S/mutants.txt $S/mutants.$(basename $PLAN .py).txt; python3 $S/mut.py report $PLAN; }
[ -n "$SHOTS" ] && { mkdir -p $S/shots; (cd surfaces/src/test/snapshots && git status --short . | awk '{print $2}' | xargs -r -n1 basename | xargs -r cp -t $S/shots); }
echo "$(date +%T) end $code" >> $S/state
exit $code
