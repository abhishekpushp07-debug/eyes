#!/usr/bin/env bash
# The pure modules on a computer without dl.google.com: compile and JVM tests, nothing Android.
#   tools/book3/lane.sh :script:model:test --tests 'studio.script.model.seal.*'
#   tools/book3/lane.sh :panel:test :engine:test --tests X   a filter belongs to the task before it, so give one task a call
#   tools/book3/lane.sh fmt             ktlint --format over the same files
#   tools/book3/lane.sh lint            ktlint and detekt over the Kotlin files changed since the join
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
mkdir -p build/book3-logs ~/.gradle/init.d; log=build/book3-logs/lane-$(date +%H%M%S)-$$.log
cp tools/book3/central-mirror.init.gradle.kts ~/.gradle/init.d/
format=""; [ "$1" = fmt ] && { format="-Pformat=1"; set -- lint; }
if [ "$1" = lint ]; then
  files=$( (git diff --name-only --diff-filter=d "$(git merge-base HEAD origin/book3/joined)"; git ls-files -o --exclude-standard) | grep -E '\.kts?$' | grep -v '^tools/' | sort -u | paste -sd,)
  [ -n "$files" ] || { echo "nothing to lint"; exit 0; }
  set -- ktlint ${format:-detekt --continue} "-Plint=$files"
fi
exec 9>/tmp/book3-gradle.lock; flock 9
./gradlew -p tools/book3/lane --console=plain --max-workers=3 "$@" >"$log" 2>&1 9>&-; code=$?
if [ $code != 0 ]; then
  grep -aE '\[[A-Z][A-Za-z]+\]$|\(standard:' "$log" | sed "s|$root/||" | cut -c1-240 | head -40 | grep . ||
    grep -vaE '^Picked up|PASSED$|^$' "$log" | grep -aE -A12 '^e: |> .* FAILED$|^\* What went wrong' | cut -c1-240 | head -40
fi
echo "exit $code · $(grep -cE ' PASSED$' "$log") passed lines · log $log"; exit $code
