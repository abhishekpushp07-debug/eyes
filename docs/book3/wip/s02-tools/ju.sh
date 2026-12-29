#!/usr/bin/env bash
# ju.sh <module> <class...>: runs test classes on what kc.sh compiled
cd "$(git rev-parse --show-toplevel)" || exit 1
S=/tmp/claude-0/s/235108069651/scratchpad; M=~/.gradle/caches/modules-2/files-2.1; out=$S/kc/$(basename "$PWD"); m=$1; shift
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
cp=$PWD/$m/src/test/resources:$PWD/$m/src/main/resources:$(find $out -maxdepth 5 -type d \( -name main -o -name test \) | paste -sd:):$L
cd $m; java -Xmx1500m -cp "$cp" org.junit.runner.JUnitCore "$@" 2>&1 | grep -vE "^\s+at (org.junit|java|jdk|kotlin)" 
