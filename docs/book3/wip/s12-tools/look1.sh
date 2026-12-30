#!/usr/bin/env bash
# Compose without Android: type-checks the real sources for the desktop and draws them. See tools/book3/compose/README.md.
#   tools/book3/look.sh :surfaces:compileKotlin          tools/book3/look.sh :surfaces:test --tests "*CrossShotsTest" -Pout=/tmp/pictures
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs; log=$root/build/book3-logs/$(date +%H%M%S)-$$.log
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -Dorg.gradle.daemon.idletimeout=180000 -p tools/book3/compose --console=plain --max-workers=1 "$@" >"$log" 2>&1 9>&-; code=$?
[ $code = 0 ] || grep -nE -m30 '^e: |FAILED$|^\* What went wrong' "$log" | sed "s#file://$root/##" | cut -c1-260
# Warnings are errors in the real build: show those of the files this branch changed.
grep -E '^w: ' "$log" | sed "s#file://$root/##" | grep -F "$({ git diff --name-only origin/book3/joined; git ls-files -o --exclude-standard; } | grep -E '\.kt$' | grep -v '^tools/'; echo '~nothing~')" | cut -c1-260 | head -20
echo "exit $code · log $log"; exit $code
