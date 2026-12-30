#!/usr/bin/env bash
mkdir -p ${QC:-/tmp/qc}; cp -n "$(dirname "$0")"/*.sh ${QC:-/tmp/qc}/ 2>/dev/null  # QC: a scratch folder outside the repository
[ -n "$QCLOCK" ] || { exec 9>${QC:-/tmp/qc}/qc.lock; flock 9; export QCLOCK=1; }  # one quick compile at a time, memory is short
# quick compile without Gradle: qc.sh <root> ; compiles :script:model main, :script:compiler main + test, can run junit classes
R=$1; shift; O=${QC:-/tmp/qc}/qc-$(basename $R); mkdir -p $O
M=~/.gradle/caches/modules-2; j(){ find $M -name "$1" | grep -v sources | sort | tail -1; }
KC=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-2.4.21.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar')
PL=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
LIBS=$(find $M -name '*.jar' | grep -v sources | grep -E 'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlin-test-junit-2.5|kotlinx-collections-immutable-jvm|checker-qual' | paste -sd:)
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
c(){ out=$1; cp=$2; shift 2; rm -rf $out; mkdir -p $out; java -Xmx1200m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect "${X[@]}" -cp "$cp" -d $out "$@" 2>&1 | grep -E "error:|warning: |xception" | sed "s#$R/##"; [ ${PIPESTATUS[0]} = 0 ]; }
K=$O/kernel; MO=$O/model; C=$O/compiler; T=$O/test; E=/home/user/eyes; TK=$O/testkit:$E/testkit/build/classes/kotlin/main:$E/engine/build/classes/kotlin/main:$E/sim/build/classes/kotlin/main
X=(-module-name kernel); [ -n "$FAST" ] && [ -d $K/studio ] || c $K "$LIBS" $R/kernel/src/main/kotlin || exit 1
X=(-module-name model); [ -n "$FAST" ] && [ -d $MO/studio ] || c $MO "$LIBS:$K" $R/script/model/src/main/kotlin || exit 1
X=(-module-name compiler); [ -n "$TESTONLY" ] || c $C "$LIBS:$K:$MO" $R/script/compiler/src/main/kotlin || exit 1
echo "main ok"
[ $# = 0 ] && exit 0
X=(-module-name testkit); [ -n "$FAST" ] && [ -d $O/testkit/studio ] || c $O/testkit "$LIBS:$K:$MO" $(grep -rL kotlinx.coroutines $R/testkit/src/main/kotlin) || echo "testkit of the last build"
[ -n "$SAMETEST" ] || { X=(-module-name compiler_test -Xfriend-paths=$C); c $T "$LIBS:$K:$MO:$C:$TK" $R/script/compiler/src/test/kotlin || exit 1; }
echo "test ok"
cd $R/script/compiler; java -Xmx1500m -Dstudio.pages=$O -cp "$LIBS:$K:$MO:$C:$T:$TK:$R/script/compiler/src/test/resources:$R/script/compiler/src/main/resources:$R/script/model/src/main/resources:$R/kernel/src/main/resources" org.junit.runner.JUnitCore "$@" 2>&1 | grep -vE '^\s+at (org\.junit|java\.|jdk\.|kotlin\.)' | cut -c1-300 | head -${LINES_MAX:-60}
