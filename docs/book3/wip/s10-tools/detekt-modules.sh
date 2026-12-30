#!/usr/bin/env bash
# detekt over the Kotlin files changed since a commit, one module after the other, without Gradle: over all modules at once it hung.
#   s11-detekt-modules.sh <commit>          in a tree that has been compiled; a line for each module, its findings below it
cd "$(git rev-parse --show-toplevel)" || exit 1
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
detekt=$(find ~/.gradle/caches/modules-2 -name 'detekt-cli-*-all.jar' | head -1); rules=build-logic/convention/build/libs/convention.jar
classes=$(find . -path '*/build/classes/kotlin/main' -type d | paste -sd:); libs=$(find ~/.gradle/caches/modules-2 -name '*.jar' | grep -E 'kotlinx|junit|tomlj|kotlin-test' | paste -sd:)
git diff --name-only --diff-filter=d "$1" HEAD | grep '\.kt$' | grep -vE '^(tools|build-logic)/' | sed -E 's#/src/.*##' | sort | uniq -c | while read -r n module; do
  files=$(git diff --name-only --diff-filter=d "$1" HEAD -- "$module/src" | grep '\.kt$' | paste -sd,)
  said=$(timeout 900 java -Xmx2g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$files" --config config/detekt/detekt.yml --jvm-target 17 --plugins "$rules" --classpath "$detekt:$classes:$libs" 2>&1); code=$?
  echo "$module: $n files, exit $code, $(grep -cE '^/.*\.kt:[0-9]+' <<<"$said") findings"
  grep -E '^/.*\.kt:[0-9]+|^Exception|OutOfMemory' <<<"$said" | sed "s#$PWD/##" | cut -c1-260
done
