#!/usr/bin/env bash
# Runs test classes over what Gradle has compiled in a checkout, without Gradle and without its lock, in seconds.
#   [BRK=7] run.sh <checkout> <module folder> <full class names...>      run.sh /home/user/s01-a script/compiler studio.script.compiler.WaitsForTest
# Compile first, in that checkout: bash tools/book3/p.sh :script:compiler:testClasses   (:sim and :engine tests also want compileTitles and the fixtures once)
# Always run without BRK first: when the untouched code is not green, no number after it counts.
R=$1; D=$2; shift 2; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; M=~/.gradle/caches/modules-2
LIBS=$(find $M -name '*.jar' | grep -v sources | grep -E 'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlinx-collections-immutable-jvm|checker-qual|kotlinx-coroutines-(core|test)-jvm-1.11' | paste -sd:)
CP=$(for m in $D kernel script/model script/compiler script/cli engine sim desk panel testkit; do for k in build/classes/kotlin/main build/classes/kotlin/test src/main/resources src/test/resources build/resources/main build/resources/test; do echo $R/$m/$k; done; done | paste -sd:):$LIBS
cd $R/$D || exit 1; out=$(java -Xmx1400m -cp "$CP" org.junit.runner.JUnitCore "$@" 2>&1)
sum=$(echo "$out" | grep -E '^OK|^Tests run'); echo "${BRK:-0} $([ "${sum:0:2}" = OK ] && echo GREEN || echo red) $sum $(echo "$out" | grep -oE '^[0-9]+\) [A-Za-z0-9_ ]+' | cut -d' ' -f2- | head -5 | paste -sd,)"
[ -n "$V" ] && echo "$out" | grep -A${V} -E '^[0-9]+\) ' | cut -c1-600; true
