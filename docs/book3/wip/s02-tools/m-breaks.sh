#!/bin/bash
S=/tmp/claude-0/s/083595511374/scratchpad; BASE=/home/user/w/v; cd /home/user/w/m; M=~/.gradle/caches/modules-2/files-2.1; m=script/compiler
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|antlr4-runtime|checker-qual|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
B=$(ls -d $BASE/{kernel,script/model,script/compiler,script/cli,engine,sim,testkit}/build/{classes/kotlin/main,resources/main} 2>/dev/null | paste -sd:); T=$BASE/$m/build/classes/kotlin/test
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=; N=$(basename $(ls $BASE/$m/build/classes/kotlin/main/META-INF/*.kotlin_module) .kotlin_module)
kt() { java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -module-name $N "$@" 2>&1 | grep -E "error:|^exception" | head; return ${PIPESTATUS[0]}; }
C="PhoneRig PastedTextTest WhatTheRefusalSaysTest SameOnBothPhonesTest PhoneOwnerTest PhoneClockTest SameMessagesTest PhoneFileAttackTest PhoneCutAttackTest PhoneDateAttackTest SameAttackTest LexerTest EventGrammarTest PhoneGuardsTest FlashbackFormsTest PhoneMinutesTest PhoneScriptTest"
mkdir -p $S/w3/brk/main $S/w3/brk/test
kt -cp "$B:$L" -d $S/w3/brk/main $S/w3/brk/src || exit 1
kt -Xfriend-paths=$S/w3/brk/main,$T -cp "$S/w3/brk/main:$B:$T:$L" -d $S/w3/brk/test $(for t in $C; do find $m/src/test/kotlin -name $t.kt; done) || exit 1
cls=$(for t in $C; do [ $t = PhoneRig ] || echo studio.script.compiler.$t; done)
cd $m
while IFS=$'\t' read -r id what; do
  r=$(java -Xmx1000m -Dbrk=$id -cp "$S/w3/brk/test:$S/w3/brk/main:$PWD/src/test/resources:$B:$T:$BASE/$m/build/resources/test:$L" org.junit.runner.JUnitCore $cls 2>&1 </dev/null | grep -E '^[0-9]+\) ' | sed 's/^[0-9]*) //; s/studio.script.compiler.//' | head -3 | tr '\n' ' ')
  echo "$id | $what | ${r:-NOBODY}"
done < <(printf 'none\tnothing broken\n'; cat $S/w3/brk/ids)
