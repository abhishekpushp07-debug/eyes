#!/bin/bash
# The plain tests and the breaks of rest.py in one build. `touch /tmp/s14/c2/stop` ends it after the break that is running.
S=/tmp/s14/c2; set -f
SHOTS=1 PLAN=$S/rest.py $S/run.sh $(cat $S/plainlist) --tests *MutantRunTest :surfaces:recordShots --tests *ObjectionShotsTest --tests *StatementPageTest --tests *PlaceChooserTest --continue -I /tmp/s14/heap.init.gradle.kts
