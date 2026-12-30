#!/usr/bin/env bash
# q.sh main|test|run <classes> : :sim of this checkout without Gradle, against the classes in cp/
S=/tmp/claude-0/s/586396668877/scratchpad/c; R=/home/user/s01-c
M=~/.gradle/caches/modules-2; j(){ find $M -name "$1" | grep -v sources | sort | tail -1; }
KC=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-2.*.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar')
PL=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
LIBS=$(find $M -name '*.jar' | grep -v sources | grep -E 'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlin-test-junit-2.5|kotlinx-collections-immutable-jvm|checker-qual|kotlinx-coroutines-(core|test)-jvm-1.1' | paste -sd:)
CP=$LIBS:$S/cp/kernel:$S/cp/model:$S/cp/compiler:$S/cp/engine:$S/cp/testkit
c(){ out=$1; cp=$2; shift 2; rm -rf $out; mkdir -p $out; nice java -Xmx1300m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect "${X[@]}" -cp "$cp" -d $out "$@" 2>&1 | grep -E "error:|xception" | sed "s#$R/##"; [ ${PIPESTATUS[0]} = 0 ]; }
case $1 in
main) X=(-module-name sim); c $S/cp/sim$V "$CP" $R/sim/src/main/kotlin && echo main ok;;
test) X=(-module-name sim_test -Xfriend-paths=$S/cp/sim); c $S/cp/simtest$V "$CP:$S/cp/sim$V" $R/sim/src/test/kotlin && echo test ok;;
run) shift; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; cd $R/sim; nice java -Xmx${HEAP:-2500m} -cp "$CP:$S/cp/sim$V:$S/cp/simtest$V:$R/sim/src/test/resources" org.junit.runner.JUnitCore "$@" 2>&1 | grep -vE '^\s+at (org\.junit|java\.|jdk\.|kotlin\.)' | cut -c1-600 | head -${LINES_MAX:-80};;
one) shift; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; cd $R/sim; nice java -Xmx${HEAP:-1000m} -cp "$CP:$S/cp/sim$V:$S/cp/simtest$V:$R/sim/src/test/resources:$S/run" $S/run/One.java "$@" 2>&1 | cut -c1-700 | head -${LINES_MAX:-80};;
prof) shift; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; cd $R/sim; java -Xmx${HEAP:-1000m} $JF -cp "$CP:$S/cp/sim$V" $S/run/Prof.java "$@" 2>&1 | cut -c1-700 | head -${LINES_MAX:-80};;
esac
