#!/usr/bin/env bash
# Formats and checks only the Kotlin files this branch changed, Android ones too, in seconds and without Gradle's lock.
# The full `detekt ktlintCheck` still decides; this is the quick look while you write.   tools/book3/lint.sh [files]
cd "$(git rev-parse --show-toplevel)" || exit 1
jar() { find ~/.gradle/caches/modules-2 -name "$1" 2>/dev/null | head -1; }
detekt=$(jar 'detekt-cli-*-all.jar'); ktlint=$(jar 'ktlint-cli-*-all.jar'); rules=$(ls -t tools/book3/pure/logic/build/libs/*.jar 2>/dev/null | head -1)
[ -n "$detekt" ] && [ -n "$ktlint" ] && [ -n "$rules" ] || { echo "run once: tools/book3/p.sh detekt ktlintCheck"; exit 1; }
[ "$1" = --fix ] && shift   # it always repairs the layout
files=("$@")
if [ $# = 0 ]; then
  mapfile -t files < <({ git diff --name-only --diff-filter=d "$(git merge-base HEAD "${LINT_BASE:-origin/book3/joined}")"; git ls-files -o --exclude-standard; } | grep -E '\.kt$' | grep -vE '^(tools|build-logic)/' | sort -u)
fi
[ ${#files[@]} = 0 ] && { echo "no Kotlin file changed"; exit 0; }
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
classes=$(find . -path '*/build/classes/kotlin/main' -type d | paste -sd:); libs=$(find ~/.gradle/caches/modules-2 -name '*.jar' | grep -E 'kotlinx|junit|tomlj|kotlin-test' | paste -sd:)
java -Xmx1g -cp "$ktlint" com.pinterest.ktlint.Main -F --editorconfig=.editorconfig "${files[@]}" 2>&1 | grep -E '\.kt:[0-9]+' ; a=${PIPESTATUS[0]}
java -Xmx1g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$(IFS=,; echo "${files[*]}")" --config config/detekt/detekt.yml \
  --jvm-target 17 --plugins "$rules" --classpath "$detekt:$classes:$libs" 2>&1 | grep -E '^/.*\.kt:[0-9]+|^Exception' | sed "s#$PWD/##"; b=${PIPESTATUS[0]}
echo "lint: ${#files[@]} files · ktlint $a · detekt $b"; [ "$a$b" = 00 ]
