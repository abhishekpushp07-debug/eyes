#!/usr/bin/env bash
# five slices of 1,000 made-up seasons, one after the other, each in a JVM of its own
CP=$(bash /tmp/claude-0/s/586396668877/scratchpad/c2/cp.sh); cd /home/user/s01-c/sim; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
for n in 0 1000 2000 3000 4000; do
  nice java -Xmx3g -cp "$CP" /tmp/claude-0/s/586396668877/scratchpad/c2/Seeds.java $n $((n+1000)) 2>&1
  echo "exit $? of slice $n"
done
