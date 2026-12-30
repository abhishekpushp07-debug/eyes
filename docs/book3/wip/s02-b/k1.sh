#!/usr/bin/env bash
# k1.sh <module> <test|main> <file...>: compiles single files on top of what kc.sh made
cd $S/b/t18; S=$S; M=$HOME/.gradle/caches/modules-2/files-2.1; out=$S/kc/t18; m=$1; part=$2; shift 2
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
cp=$(find $out -maxdepth 5 -type d \( -name main -o -name test \) | paste -sd:):$(find . -path '*/build/classes/kotlin/main' -type d | grep -v '/build/book3' | paste -sd:):$L
java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -Xfriend-paths=$out/$m/main,$out/$m/test -module-name $(basename $m) -cp "$cp" -d $out/$m/$part "$@" 2>&1 | grep -E "error:|^exception" | head
