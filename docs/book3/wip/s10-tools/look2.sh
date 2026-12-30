#!/usr/bin/env bash
# S14's look.sh through our two slots.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/look-$(date +%H%M%S)-$$.log
while :; do for slot in 1 2; do exec 9>/tmp/book3-slot$slot.lock; flock -n 9 && { [ $slot = 1 ] || [ $(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo) -gt 4500 ]; } && break 2; exec 9>&-; done; sleep 1; done
./gradlew -p tools/book3/compose --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
exec 9>&-
grep -nE '^e: |^w: .*(apps/calls|media/video|ui/phone)| FAILED$|Error: |Exception: |What went wrong' "$log" | sed "s#file://$root/##" | cut -c1-260 | head -30
echo "exit $code · log $log"; exit $code
