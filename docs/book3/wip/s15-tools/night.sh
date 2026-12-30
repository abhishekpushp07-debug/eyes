#!/usr/bin/env bash
# night.sh: the unattended run of one head, from the root of a tree that nobody edits meanwhile. One Gradle at a time, nothing begins after
# 00:30 UTC. One line for each step stands in build/book3-logs/night.txt, with the log of the step at its end.
cd "$(git rev-parse --show-toplevel)" || exit 1
mkdir -p build/book3-logs; out=build/book3-logs/night.txt
stop=${STOP:-$(date -u -d 'tomorrow 00:30' +%s)}
step() {
  local name=$1; shift
  if [ "$(date -u +%s)" -ge "$stop" ]; then echo "$name: not begun, it was after the hour" >> $out; return; fi
  echo "$(date -u +%H:%M) $name: $("$@" 2>&1 | tail -1)" >> $out
}
echo "head $(git rev-parse --short HEAD), $(date -u +%F' '%H:%M) UTC" > $out
g() { bash tools/book3/g.sh --continue "$@"; }
step ':app' g :app:testDebugUnitTest
step ':apps:chat, :apps:casefile' g :apps:chat:testDebugUnitTest :apps:casefile:testDebugUnitTest
step ':surfaces' g :surfaces:testDebugUnitTest
step ':ui:phone' g :ui:phone:testDebugUnitTest
step 'the other apps and ui' g $(for m in apps/*/ ui/*/ render/*/ media media/video platform; do m=${m%/}; case $m in apps/chat|apps/casefile|ui/phone) ;; *) [ -d "$m/src/test" ] && echo ":${m//\//:}:testDebugUnitTest";; esac; done)
step 'pure' bash tools/book3/p.sh --continue test compileTitles simTitles
step 'guards' g checkGenericity checkPurity mountCheck ledgerCheck
step ':engine:apiCheck' g :engine:apiCheck
step 'style' g ktlintCheck detekt
echo "end $(date -u +%H:%M)" >> $out
