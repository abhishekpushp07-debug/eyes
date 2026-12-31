#!/usr/bin/env bash
# q.sh <what: "compiler" "sim" "desk" ...> -- classes : quick compile of /home/user/s01-c parts over the compiled classes of /home/user/eyes, output in $S/q
S=/tmp/claude-0/s/821254206980/scratchpad; W=/home/user/s01-c; E=/home/user/eyes; O=$S/q; mkdir -p $O
exec 8>$O/lock; flock 8
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
M=~/.gradle/caches/modules-2; j(){ find $M -name "$1" | grep -v sources | sort | tail -1; }
KC=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-2.4.21.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar')
PL=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
LIBS=$(find $M -name '*.jar' | grep -v sources | grep -E 'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlinx-collections-immutable-jvm|checker-qual|kotlinx-coroutines-(core|test)-jvm-1.11' | paste -sd:)
MODS="kernel script/model script/compiler engine testkit sim desk panel"
cls(){ m=$1; k=$2; n=${m//\//_}; if [ -d $O/$n-$k ]; then echo $O/$n-$k; else echo $E/$m/build/classes/kotlin/$k; fi; }
main(){ for m in $MODS; do cls $m main; echo $W/$m/src/main/resources; done | paste -sd:; }
comp(){ m=$1; k=$2; n=${m//\//_}; src=$W/$m/src/$k/kotlin; tmp=$O/$n-$k.new; rm -rf $tmp
  fr=$(for x in $MODS; do cls $x main; done | paste -sd,)
  name=$(basename $m); [ $k = test ] && name=${name}_test
  java -Xmx2200m -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Xplugin=$PL -jvm-target 17 -no-stdlib -no-reflect -nowarn -module-name $name -Xfriend-paths=$fr -cp "$(main):$LIBS" -d $tmp $src 2>&1 | grep -E "error:|xception" | sed "s#$W/##" | cut -c1-300 | head -30
  [ -d $tmp ] && { rm -rf $O/$n-$k; mv $tmp $O/$n-$k; echo "ok $m $k"; } || { echo "FAILED $m $k"; exit 1; }; }
while [ $# -gt 0 ] && [ "$1" != -- ]; do comp ${1%:*} ${1#*:} || exit 1; shift; done
shift; [ $# = 0 ] && exit 0
D=$1; shift; cd $W/$D
CP=$(cls $D test):$W/$D/src/test/resources:$(main):$(for m in $MODS; do echo $E/$m/build/resources/main; done | paste -sd:):$(for m in $MODS; do cls $m test; done | paste -sd:):$LIBS
out=$(java -Xmx1500m $JOPT -cp "$CP" org.junit.runner.JUnitCore "$@" 2>&1)
echo "$out" | grep -vE '^\s+at (org\.junit|java\.|jdk\.|kotlin\.)|^Picked' | cut -c1-${W_:-700} | head -${N:-60}
