#!/usr/bin/env bash
# Every Python test of Book 3 (the [TOOL] checks). S11 runs it at every join.   tools/book3/tooltests.sh [part of a name]
cd "$(git rev-parse --show-toplevel)" || exit 1
# One of them takes 2 GB for a minute: so they wait their turn like a build.
exec 9>"${BOOK3_LOCK:-/tmp/book3-gradle.lock}"; flock 9
red=0; count=0
for file in $(git ls-files --cached --others --exclude-standard 'tools/*test_*.py' | grep -F -- "${1:-}"); do
  # Book 1's own tests of tools/ run in its workflow. The ones that Book 3 has added or changed run here.
  [ -n "${1:-}" ] || ! git diff --quiet ebf49261a -- "$file" 2>/dev/null || git ls-files --others --exclude-standard "$file" | grep -q . || continue
  # Two kinds need a module that this computer may not have: Blender's own and the one that draws paper.
  lack=""; grep -q '^import bpy' "$file" && ! python3 -c 'import bpy' 2>/dev/null && lack="Blender: python3 -m pip install bpy"
  [[ $file = tools/assets/paper/* ]] && ! python3 -c 'import skia' 2>/dev/null && lack="skia: python3 -m pip install skia-python, apt-get install libegl1 libgl1"
  [ -z "$lack" ] || { echo "NOT RUN $file · needs $lack"; count=$((count + 1)); continue; }
  out=$(cd "$(dirname "$file")" && python3 "$(basename "$file")" 2>&1); code=$?; count=$((count + 1))
  echo "$([ $code = 0 ] && echo green || echo RED) $file · $(grep -m1 -oE 'Ran [0-9]+ tests?' <<<"$out" || echo 'no test ran')"
  grep -qE 'Ran [1-9]' <<<"$out" && [ $code = 0 ] || { red=1; tail -15 <<<"$out"; }
done
[ $count -gt 0 ] || { echo "no test file"; exit 1; }
exit $red
