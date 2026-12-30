#!/bin/bash
# The plain tests and the breaks of rest.py in one build. Copy all s14-c-* without the prefix into /tmp/s14/c2, `git worktree add --detach
# /tmp/s14/c2/tree`, ready.sh, then this. `touch /tmp/s14/c2/stop` ends it after the break that is running.
S=/tmp/s14/c2; set -f
SHOTS=1 PLAN=$S/rest.py $S/run.sh $(cat $S/plainlist) --tests *MutantRunTest :surfaces:recordShots --tests *ObjectionShotsTest --tests *StatementPageTest --tests *PlaceChooserTest --continue
