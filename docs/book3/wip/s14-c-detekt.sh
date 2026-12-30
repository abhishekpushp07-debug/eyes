#!/bin/bash
cd /home/user/eyes-c
S=/tmp/claude-0/s/194188558966/scratchpad/c
jar() { find ~/.gradle/caches/modules-2 -name "$1" 2>/dev/null | head -1; }
detekt=$(jar 'detekt-cli-*-all.jar'); rules=$S/tree/build-logic/convention/build/libs/convention.jar
mapfile -t files < <({ git diff --name-only --diff-filter=d HEAD; git ls-files -o --exclude-standard; [ -n "$1" ] && git diff --name-only $1 HEAD; } | grep -E '\.kt$' | sort -u)
classes=$(find $S/tree -path '*/build/*' -type d \( -path '*/classes/kotlin/main' -o -path '*tmp/kotlin-classes/debug' -o -path '*built_in_kotlinc*classes' \) | paste -sd:); libs=$(find ~/.gradle/caches/modules-2 -name '*.jar' | grep -E 'kotlinx|junit|tomlj|kotlin-test' | paste -sd:)
java -Xmx1g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$(IFS=,; echo "${files[*]}")" --config config/detekt/detekt.yml --jvm-target 17 --plugins "$rules" --classpath "$detekt:$classes:$libs" 2>&1 | grep -E '^/.*\.kt:[0-9]+|^Exception' | sed "s#$PWD/##"
echo "detekt ${PIPESTATUS[0]} on ${#files[@]} files"
