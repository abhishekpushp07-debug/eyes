#!/usr/bin/env bash
# desk.sh <dir with titles/> <args>: the desk from the classes in $DCP or of the last Gradle build
QC=/tmp/claude-0/s/586396668877/scratchpad/qb; E=/home/user/eyes
S=/home/user/s01-b/docs/book3/wip/s01-quick; eval "$(sed -n '/^M=/,/^LIBS=/p' $S/qc.sh)"
LIBS=$LIBS:$(find $M -name "kotlinx-coroutines-core-jvm-1.11*.jar" | grep -v sources | head -1)
CP=$DCP:$(for m in kernel script/model script/compiler engine sim testkit desk; do echo $E/$m/build/classes/kotlin/main:$E/$m/build/resources/main:$E/$m/src/main/resources; done | paste -sd:)
cd $1; shift; exec java -Xmx700m -Djava.awt.headless=true $JOPT -cp "$CP:$LIBS" studio.desk.MainKt "$@"
