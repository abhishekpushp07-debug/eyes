#!/usr/bin/env bash
# ktlint, detekt and our own rules on the files this branch changed, in seconds. The whole-tree tasks stay the proof before a JOIN.
#   tools/book3/lint.sh            every changed .kt file       tools/book3/lint.sh -F     lets ktlint repair the layout first
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
files=$( (git diff --name-only --diff-filter=d "$(git merge-base HEAD origin/book3/joined)" -- '*.kt'; git ls-files -o --exclude-standard -- '*.kt') | sort -u)
[ -n "$files" ] || { echo "lint: nothing changed"; exit 0; }
jar() { find ~/.gradle/caches/modules-2 -name "$1" | head -1; }
java="java -Xmx1g"; code=0
$java -cp "$(jar 'ktlint-cli-*-all.jar')" com.pinterest.ktlint.Main --editorconfig=.editorconfig $1 $files 2>/dev/null | cut -c1-240 | head -30
[ "${PIPESTATUS[0]}" = 0 ] || code=1
libs=$(find */build/classes/kotlin */*/build/classes/kotlin -maxdepth 1 -mindepth 1 -type d 2>/dev/null | tr '\n' ':')
libs=$libs$(find ~/.gradle/caches/modules-2 \( -name 'kotlinx-*.jar' -o -name 'junit-4*.jar' -o -name 'kotlin-test*.jar' \) ! -name '*sources*' | tr '\n' ':')
rules=$(find tools/book3/pure/logic/build/libs build-logic/convention/build/libs -name '*.jar' 2>/dev/null | head -1)
cli=$(jar 'detekt-cli-*-all.jar')
$java -cp "$cli" io.gitlab.arturbosch.detekt.cli.Main --config config/detekt/detekt.yml --jvm-target 17 ${rules:+--plugins "$rules"} \
  --classpath "$cli:$libs" --input "$(echo $files | tr ' ' ',')" 2>&1 | grep -E '\.kt:[0-9]+' | cut -c1-240 | head -30
[ "${PIPESTATUS[0]}" = 0 ] || code=1
echo "lint: $(echo "$files" | wc -l) files, exit $code"; exit $code
