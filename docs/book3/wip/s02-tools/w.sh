#!/usr/bin/env bash
# w.sh <module> main|test|run [classes...]  whole module outside Gradle against $BASE. EX= extra class dirs in front.
BASE=${BASE:-/home/user/w/v}
cd ${TREE:-/home/user/w/d} || exit 1
m=$1; what=$2; shift 2; M=~/.gradle/caches/modules-2/files-2.1; O=/home/user/w/one/$(basename "$PWD"); out=$O/$m; mkdir -p $out/main $out/test build
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
B=; for x in kernel panel script/model script/compiler script/cli engine sim testkit; do
 if [ $x != $m ] && [ -d $O/$x/main/studio ]; then B=$B:$O/$x/main; fi
 for y in classes/kotlin/main resources/main; do [ -d $BASE/$x/build/$y ] && B=$B:$BASE/$x/build/$y; done; done; B=${B#:}
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
N=$(basename $(ls $BASE/$m/build/classes/kotlin/main/META-INF/*.kotlin_module) .kotlin_module)
kt() { java -Xmx${KX:-2200m} -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -module-name "$N" "$@" 2>&1 | grep -E "error:|^exception" | sed "s#$PWD/##" | head -${ERRS:-30}; return ${PIPESTATUS[0]}; }
case $what in
main) kt -cp "$B:$L" -d $out/main $m/src/main/kotlin || exit 1; echo main ok;;
test) TO=$out/part; if [ $# = 0 ]; then rm -rf $out/test $out/part; TO=$out/test; files=$m/src/test/kotlin; else files=$(for t in "$@"; do find $m/src/test/kotlin -name "$t.kt"; done); fi
  kt -Xfriend-paths=$out/main,$out/test -cp "$out/main:$out/test:$B:$L" -d $TO $files || exit 1; echo test ok;;
run) if [ $# = 0 ]; then list=$(grep -rl "@Test" $m/src/test/kotlin); else list=$(for t in "$@"; do find $m/src/test/kotlin -name "$t.kt"; done); fi
  c=$(for f in $list; do echo ${f#$m/src/test/kotlin/} | sed 's#/#.#g; s#\.kt$##'; done)
  cd $m && java -Xmx${RX:-2000m} ${JO:-} -cp "$out/part:$out/test:$out/main:$PWD/src/test/resources:$B:$L" org.junit.runner.JUnitCore $c 2>&1 | grep -vE "^\s+at (org.junit|java|jdk|kotlin)" | tail -${LINES_:-60};;
esac
