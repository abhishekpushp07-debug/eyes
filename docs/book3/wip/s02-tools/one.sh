#!/usr/bin/env bash
# one.sh <module> <TestFile...>: compiles main of one pure module and only these test files, and runs them. About a minute, no Gradle.
#   Everything else comes compiled from the last Gradle run in $BASE (its classes and its title packs), so it is right only for a module nobody below it changed.
#   MAIN=0 leaves main as it was compiled last.
BASE=${BASE:-/home/user/w/v}; exec 8>/tmp/book3-one.lock; flock 8  # one compiler at a time beside Gradle, or the kernel ends the daemon
cd "$(git rev-parse --show-toplevel)" || exit 1
m=$1; shift; M=~/.gradle/caches/modules-2/files-2.1; out=/home/user/w/one/$(basename "$PWD")/$m; mkdir -p $out/main $out/test build
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
B=$(ls -d $BASE/{kernel,script/model,script/compiler,script/cli,engine,sim,testkit}/build/{classes/kotlin/main,resources/main} 2>/dev/null | paste -sd:)
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
kt() { java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -module-name "$(basename $(ls $BASE/$m/build/classes/kotlin/main/META-INF/*.kotlin_module) .kotlin_module)" "$@" 2>&1 | grep -E "error:|^exception" | sed "s#$PWD/##" | head -20; return ${PIPESTATUS[0]}; }
[ "$MAIN" = 0 ] || kt -cp "$B:$L" -d $out/main $m/src/main/kotlin || exit 1
files=$(for t in "$@"; do find $m/src/test/kotlin -name "$t.kt"; done)
T=$BASE/$m/build/classes/kotlin/test
kt -Xfriend-paths=$out/main,$T -cp "$out/main:$B:$T:$L" -d $out/test $files || exit 1
[ -e build/titles/three ] || { rm -rf build/titles; cp -r $BASE/build/titles build/titles; }  # a copy: Gradle writes into it
c=$(for f in $files; do grep -q "@Test" $f && echo ${f#$m/src/test/kotlin/} | sed 's#/#.#g; s#\.kt$##'; done)
cd $m && java -Xmx1500m -cp "$out/test:$out/main:$PWD/src/test/resources:$B:$T:$BASE/$m/build/resources/test:$L" org.junit.runner.JUnitCore $c 2>&1 | grep -vE "^\s+at (org.junit|java|jdk|kotlin)" | tail -${LINES_:-40}
