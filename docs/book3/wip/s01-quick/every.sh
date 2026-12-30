#!/usr/bin/env bash
# All breaks of a checkout in one process, in seconds instead of minutes.   every.sh <checkout> <module folder> 1-14,20 <class names, short is enough>
# The breaks are switches `studio.kernel.Brk.on(n)`, see breaker.md; compile first. What a class keeps between two tests can hide a break:
# try a GREEN one once more alone, with run.sh.
R=$1; D=$2; N=$3; shift 3; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; M=~/.gradle/caches/modules-2; H=$(cd "$(dirname "$0")" && pwd)
LIBS=$(find $M -name '*.jar' | grep -v sources | grep -E 'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlinx-collections-immutable-jvm|checker-qual|kotlinx-coroutines-(core|test)-jvm-1.11' | paste -sd:)
CP=$(for m in $D kernel script/model script/compiler script/cli engine sim desk panel testkit; do for k in build/classes/kotlin/main build/classes/kotlin/test src/main/resources src/test/resources build/resources/main build/resources/test; do echo $R/$m/$k; done; done | paste -sd:):$LIBS
O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; javac -d $O -cp "$CP" $H/brk/studio/kernel/Brk.java $H/brk/Every.java || exit 1
for c in "$@"; do f=$(find $R/$D/src/test -name "$c.kt" | head -1); [ -n "$f" ] || { echo "no class $c"; exit 1; }; T="$T $(sed -n 's/^package //p' $f).$c"; done
cd $R/$D && java -Xmx${HEAP:-1400m} -cp "$O:$CP" Every "$N" $T
