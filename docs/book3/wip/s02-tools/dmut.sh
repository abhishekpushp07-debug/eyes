#!/usr/bin/env bash
# run.sh <ids|file> <classes...>: after `dmut.py`; COMPILE=1 compiles the broken main first
cd /home/user/w/d; K0=/home/user/w/kc/d; M=~/.gradle/caches/modules-2/files-2.1; O=/home/user/w/mut-d
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
B=$(ls -d $K0/{kernel,script/model,script/compiler,script/cli,testkit}/main 2>/dev/null | paste -sd:)
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
if [ "$COMPILE" = 1 ]; then exec 8>/tmp/book3-kc.lock; flock 8; rm -rf $O/main; java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -module-name engine -cp "$B:$L" -d $O/main $O/kotlin 2>&1 | grep -E "error:|^exception" | head -20; exec 8>&-; fi
ids=$1; shift; c=""; for t in "$@"; do f=$(find engine/src/test/kotlin -name "$t.kt" | head -1); c="$c $(echo ${f#engine/src/test/kotlin/} | sed 's#/#.#g; s#\.kt$##')"; done
cd engine; java -Xmx1500m -cp "$O/main:/home/user/w/one/d-t1/engine:$K0/engine/test:$PWD/src/test/resources:$B:$L" $O/Mut.java $ids $c 2>/dev/null
