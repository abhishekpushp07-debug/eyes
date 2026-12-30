# qcli.sh <root> "<source files>" <test classes..>: compiles the kernel of <root> and the given files of script/cli against the last build of eyes
mkdir -p ${QC:-/tmp/qc}; cp -n "$(dirname "$0")"/*.sh ${QC:-/tmp/qc}/ 2>/dev/null  # QC: a scratch folder outside the repository
[ -n "$QCLOCK" ] || { exec 9>${QC:-/tmp/qc}/qc.lock; flock 9; export QCLOCK=1; }  # one quick compile at a time, memory is short
S=${QC:-/tmp/qc}; R=$1; SRC=$2; shift 2; E=/home/user/eyes; O=$S/qcli2; mkdir -p $O
eval "$(sed -n '/^M=/,/^LIBS=/p' $S/qc.sh)"; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
c(){ out=$1; shift; rm -rf $out; java -Xmx1100m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect -nowarn -d $out "$@" 2>&1 | grep -E "error:|xception" | sed "s#$R/##"; }
B=$S/qc-w-d/model:$R/script/model/src/main/resources:$S/qc-w-d/compiler:$R/script/compiler/src/main/resources:$(for m in engine sim testkit panel script/cli; do echo $E/$m/build/classes/kotlin/main:$E/$m/build/resources/main; done | paste -sd:)
[ -n "$FAST" ] || c $S/qc-w-d/kernel -module-name kernel -cp "$LIBS" $R/kernel/src/main/kotlin
c $O/cli -module-name cli -cp "$LIBS:$S/qc-w-d/kernel:$B" $(cd $R/script/cli/src; for f in $SRC; do find $PWD -name "$f"; done)
cd $R/script/cli; java -Xmx800m -cp "$LIBS:$S/qc-w-d/kernel:$O/cli:$R/docs:$B:$R/script/compiler/src/test/fixtures" org.junit.runner.JUnitCore "$@" 2>&1 | grep -vE '^\s+at (org\.junit|java\.|jdk\.|kotlin\.)|Picked' | cut -c1-1500 | head -400
