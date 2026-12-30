#!/usr/bin/env bash
# q.sh main|test : :sim of this checkout without Gradle, into c2/cp/{sim,simtest}, against the classes Gradle made
S=/tmp/claude-0/s/586396668877/scratchpad/c2; R=/home/user/s01-c
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
M=~/.gradle/caches/modules-2; j(){ find $M -name "$1" | grep -v sources | sort | tail -1; }
KC=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-2.*.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar')
PL=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
CP=$(bash $S/cp.sh)
c(){ out=$1; cp=$2; shift 2; rm -rf $out; mkdir -p $out; nice java -Xmx1500m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect "${X[@]}" -cp "$cp" -d $out "$@" 2>&1 | grep -E "error:|warning:|xception" | sed "s#$R/##"; [ ${PIPESTATUS[0]} = 0 ]; }
case $1 in
main) X=(-module-name sim); c $S/cp/sim "$CP" $R/sim/src/main/kotlin && echo main ok;;
test) X=(-module-name sim_test -Xfriend-paths=$S/cp/sim); c $S/cp/simtest "$S/cp/sim:$CP" $R/sim/src/test/kotlin && echo test ok;;
esac
