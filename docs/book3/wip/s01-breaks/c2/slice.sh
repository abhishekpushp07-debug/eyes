#!/usr/bin/env bash
# slice.sh <from> <to>: only while no build runs, up to 3 GB
pgrep -f tools/book3/g.sh >/dev/null && { echo "a build is on"; exit 3; }
CP=$(bash /tmp/claude-0/s/586396668877/scratchpad/c2/cp.sh); cd /home/user/s01-c/sim; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
nice java -Xmx3g -cp "$CP" /tmp/claude-0/s/586396668877/scratchpad/c2/Seeds.java $1 $2 2>&1 | tee -a /tmp/claude-0/s/586396668877/scratchpad/c2/seeds.log
