#!/usr/bin/env bash
mkdir -p ${QC:-/tmp/qc}; cp -n "$(dirname "$0")"/*.sh ${QC:-/tmp/qc}/ 2>/dev/null  # QC: a scratch folder outside the repository
# qsim.sh <root> <test classes..>: compiles sim (main and test) of <root> against qc-w-d and the last engine/testkit build of eyes, runs the tests
[ -n "$QCLOCK" ] || { exec 9>${QC:-/tmp/qc}/qc.lock; flock 9; export QCLOCK=1; }
S=${QC:-/tmp/qc}; W=$1; shift; R=/home/user/eyes; eval "$(sed -n '/^M=/,/^LIBS=/p' $S/qc.sh)"; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
LIBS=$LIBS:$(find $M -name "kotlinx-coroutines-core-jvm-1.11*.jar" | grep -v sources | head -1); D=$S/qc-w-d; CP=$LIBS:$D/kernel:$D/model:$D/compiler:$(for m in kernel script/model script/compiler engine testkit; do echo $R/$m/build/classes/kotlin/main:$R/$m/src/main/resources:$R/$m/build/resources/main; done | paste -sd:)
c(){ out=$1; shift; rm -rf $out; java -Xmx1300m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect -nowarn -d $out "$@" 2>&1 | grep -E "error:|xception" | head -30; [ -d $out ]; }
c $S/qsim/main -module-name sim -cp "$CP" $W/sim/src/main/kotlin || exit 1
FR=$S/qsim/main,$R/engine/build/classes/kotlin/main,$D/compiler,$D/model
c $S/qsim/test -module-name sim_test -Xfriend-paths=$FR -cp "$S/qsim/main:$CP" $W/sim/src/test/kotlin || exit 1
cd $W/sim; java -Xmx1500m -cp "$S/qsim/test:$S/qsim/main:$CP:$W/sim/src/test/resources" org.junit.runner.JUnitCore "$@" 2>&1 | grep -v "^\s*at \(org.junit\|java\|jdk\|kotlin\)\|Picked" | cut -c1-600 | head -60
