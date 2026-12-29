#!/usr/bin/env bash
# ktlint and detekt over the Kotlin files this branch changed, in seconds. Pass --fix to let ktlint repair the layout first.
# Rules that need every type run only in the full `detekt` task: do that before a JOIN.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
base=$(git merge-base HEAD origin/book3/joined)
mapfile -t files < <({ git diff --name-only --diff-filter=d "$base" -- '*.kt'; git ls-files -o --exclude-standard -- '*.kt'; } | sort -u)
[ ${#files[@]} = 0 ] && { echo "lint: nothing changed"; exit 0; }
jar() { find ~/.gradle/caches/modules-2 -name "$1" | head -1; }
kt=$(jar 'ktlint-cli-*-all.jar'); dt=$(jar 'detekt-cli-*-all.jar')
own=$(find tools/book3/pure/logic/build/libs build-logic/convention/build/libs -name '*.jar' 2>/dev/null | head -1)
[ -n "$kt" ] && [ -n "$dt" ] && [ -n "$own" ] || { echo "lint: run 'tools/book3/p.sh ktlintCheck detekt' once to fetch the tools"; exit 1; }
run() { java "$@" 2>&1 | grep -v 'Picked up\|WARN com.pinterest'; return "${PIPESTATUS[0]}"; }
[ "$1" = --fix ] && run -cp "$kt" com.pinterest.ktlint.Main --format --editorconfig=.editorconfig "${files[@]}" >/dev/null
run -cp "$kt" com.pinterest.ktlint.Main --editorconfig=.editorconfig "${files[@]}" | grep '\.kt:' | sed "s|$root/||" | head -12; a=${PIPESTATUS[0]}
list=$(IFS=,; echo "${files[*]}")
run -jar "$dt" --config config/detekt/detekt.yml --jvm-target 17 --plugins "$own" --input "$list" | grep '\.kt:' | sed "s|$root/||" | head -12; b=${PIPESTATUS[0]}
echo "lint: ${#files[@]} files, ktlint $a, detekt $b"; [ "$a$b" = 00 ]
