#!/usr/bin/env bash
# t1.sh <module> <TestFile...>: compiles these test files over what kc.sh compiled, and runs them
cd /home/user/w/d; m=$1; shift; out=/home/user/w/kc/d; M=~/.gradle/caches/modules-2/files-2.1
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
X=/home/user/w/one/d-t1/$m; rm -rf $X; mkdir -p $X; A=$(find $out -maxdepth 5 -type d -name main | paste -sd:); T=$out/$m/test; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
f=$(for t in "$@"; do find $m/src/test/kotlin -name "$t.kt"; done)
java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -module-name $(basename $m) -Xfriend-paths=$out/$m/main,$T -cp "$A:$T:$L" -d $X $f 2>&1 | grep -E "error:|^exception" | sed "s#$PWD/##" | head -20 | grep . && exit 1
c=$(for x in $f; do grep -q "@Test" $x && echo ${x#$m/src/test/kotlin/} | sed 's#/#.#g; s#\.kt$##'; done)
cd $m; java -Xmx1500m -cp "$X:$A:$T:$PWD/src/test/resources:$L" org.junit.runner.JUnitCore $c 2>&1 | grep -vE "^\s+at (org|java|jdk|kotlin)" | tail -${LINES_:-30}
