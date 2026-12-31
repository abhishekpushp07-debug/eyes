#!/usr/bin/env bash
# qdesk.sh <root> <test classes..>: desk main and test of <root> against qc-w-d, qsim/main and the last engine/testkit
export QC=/tmp/claude-0/s/586396668877/scratchpad/qb; S=$QC; W=$1; shift; R=/home/user/eyes
[ -n "$QCLOCK" ] || { exec 9>$QC/qc.lock; flock 9; export QCLOCK=1; }
eval "$(sed -n '/^M=/,/^LIBS=/p' $S/qc.sh)"; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
LIBS=$LIBS:$(find $M -name "kotlinx-coroutines-core-jvm-1.11*.jar" | grep -v sources | head -1); D=$S/qc-w-d
CP=$LIBS:$S/qsim/main:$D/kernel:$D/model:$D/compiler:$(for m in kernel script/model script/compiler engine testkit sim; do echo $R/$m/build/classes/kotlin/main:$W/$m/src/main/resources:$R/$m/build/resources/main; done | paste -sd:)
c(){ out=$1; shift; rm -rf $out; java -Xmx1000m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect -nowarn -d $out "$@" 2>&1 | grep -E "error:|xception" | head -30; [ -d $out ]; }
[ -n "$RUNONLY" ] || { c $S/qdesk/main -module-name desk -cp "$CP" $W/desk/src/main/kotlin || exit 1
c $S/qdesk/test -module-name desk_test -Xfriend-paths=$S/qdesk/main,$S/qsim/main,$D/compiler,$D/model -cp "$S/qdesk/main:$CP" $W/desk/src/test/kotlin || exit 1; }
cd $W/desk; java -Xmx1000m $JOPT -cp "$S/qdesk/test:$S/qdesk/main:$W/desk/src/main/resources:$W/desk/src/test/resources:$CP" org.junit.runner.JUnitCore "$@" 2>&1 | grep -v "^\s*at \(org.junit\|java\|jdk\|kotlin\)\|Picked" | cut -c1-600 | head -${LINES_MAX:-60}
