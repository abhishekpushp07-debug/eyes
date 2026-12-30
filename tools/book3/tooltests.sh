#!/usr/bin/env bash
# Every Python test of Book 3 (the [TOOL] checks), one process for each file, four at once. S11 runs it at every join.   tools/book3/tooltests.sh [part of a name]
cd "$(git rev-parse --show-toplevel)" || exit 1
one() { # file, whether a name was asked for: prints one line, exit 1 when red
  # Two kinds need a module that this computer may not have: Blender's own and the one that draws paper.
  local file=$1 lack="" out code
  grep -q '^import bpy' "$file" && ! python3 -c 'import bpy' 2>/dev/null && lack="Blender: python3 -m pip install bpy"
  [[ $file = tools/assets/paper/* ]] && ! python3 -c 'import skia' 2>/dev/null && lack="skia: python3 -m pip install skia-python, apt-get install libegl1 libgl1"
  [ -z "$lack" ] || { echo "NOT RUN $file · needs $lack"; return 0; }
  out=$(cd "$(dirname "$file")" && python3 "$(basename "$file")" 2>&1); code=$?
  grep -qE 'Ran [1-9]' <<<"$out" || code=1
  echo "$([ $code = 0 ] && echo green || echo RED) $file · $(grep -m1 -oE 'Ran [0-9]+ tests? in [0-9.]+s' <<<"$out" || echo 'no test ran')$([ $code = 0 ] || echo; [ $code = 0 ] || tail -15 <<<"$out")"
  return $code
}
[ "${1:-}" != --one ] || { one "$2"; exit; }
# One of them takes 2 GB for a minute: so they wait their turn like a build.
exec 9>"${BOOK3_LOCK:-/tmp/book3-gradle.lock}"; flock 9
files=$(for file in $(git ls-files --cached --others --exclude-standard 'tools/*test_*.py' | grep -F -- "${1:-}"); do
  # Book 1's own tests of tools/ run in its workflow. The ones that Book 3 has added or changed run here.
  [ -n "${1:-}" ] || ! git diff --quiet ebf49261a -- "$file" 2>/dev/null || git ls-files --others --exclude-standard "$file" | grep -q . || continue
  echo "$file"
done)
[ -n "$files" ] || { echo "no test file"; exit 1; }
xargs -P4 -n1 bash tools/book3/tooltests.sh --one <<<"$files"
