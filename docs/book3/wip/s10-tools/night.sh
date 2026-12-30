#!/usr/bin/env bash
# The unattended run of S10 on the pushed head. One Gradle at a time, nothing begins after 00:30 UTC.   night.sh <clean tree>
cd "$1" || exit 1
out=$PWD/build/night; mkdir -p "$out"; log=$out/night.txt
late=$(date -u -d "${LATE:-2026-12-31 00:30}" +%s)
echo "head $(git rev-parse --short HEAD), $(git status --short | wc -l) files changed, begun $(date -u +%H:%M) UTC" > "$log"
step() { # <name> <kind: g or p> <sum task> <sum modules> <gradle args...>
  local name=$1 kind=$2 task=$3 mods=$4; shift 4
  [ "$(date -u +%s)" -ge "$late" ] && { echo "== $name: not begun, it is late" >> "$log"; return; }
  echo "== $name begins $(date -u +%H:%M)" >> "$log"
  bash tools/book3/$kind.sh "$@" --continue > "$out/$name.txt" 2>&1
  tail -1 "$out/$name.txt" | cut -c1-300 >> "$log"
  grep -hE '^e: |^. What went wrong' -A2 "$(ls -t build/book3-logs/*.log | head -1)" | cut -c1-240 | head -12 >> "$log"
  [ "$mods" != - ] && python3 /home/user/s10-t/sum.py . "$task" $mods | cut -c1-600 >> "$log"
  echo "== $name ends $(date -u +%H:%M)" >> "$log"
}
step app g testDebugUnitTest app :app:testDebugUnitTest
step pure p test "engine sim script/model script/compiler" :engine:test :sim:test :script:model:test :script:compiler:test compileTitles simTitles
step calls g testDebugUnitTest "apps/calls ui/phone" :apps:calls:testDebugUnitTest :ui:phone:testDebugUnitTest
step media g testDebugUnitTest "media apps/chat" :media:testDebugUnitTest :apps:chat:testDebugUnitTest
step replay p test engine :engine:test --tests '*ReplayerTest' --rerun
step guards g - - checkPurity checkGenericity mountCheck ktlintCheck
if [ "$(date -u +%s)" -lt "$late" ]; then
  echo "== detekt per module begins $(date -u +%H:%M)" >> "$log"
  bash docs/book3/wip/s10-tools/detekt-modules.sh f531ea60f >> "$log" 2>&1
fi
echo "over $(date -u +%H:%M)" >> "$log"
