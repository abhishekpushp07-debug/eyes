#!/usr/bin/env bash
# kc.sh <modules...>: compiles pure modules (main and test) of the current checkout outside Gradle, errors only, in $BOOK3_KC/kc (/home/user/w/kc)
exec 8>/tmp/book3-kc.lock; flock 8  # one of these beside Gradle, or the kernel kills the daemon
cd "$(git rev-parse --show-toplevel)" || exit 1
S=${BOOK3_KC:-/home/user/w}; M=~/.gradle/caches/modules-2/files-2.1; out=$S/kc/$(basename "$PWD"); mkdir -p $out
j() { find $M -name "$1" | grep -v sources | head -1; }
K=$(j 'kotlin-compiler-embeddable-2.5.0.jar'):$(j 'kotlin-stdlib-2.5.0.jar'):$(j 'kotlin-script-runtime-2.5.0.jar'):$(j 'kotlin-reflect-*.jar'):$(j 'kotlinx-coroutines-core-jvm-1.8.0.jar'):$(j 'annotations-13.0.jar'):$(j 'kotlin-daemon-embeddable-2.5.0.jar')
P=$(j 'kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar')
L=$(find $M -name '*.jar' | grep -E 'kotlinx-(serialization-(core|json)-jvm-1.13|collections-immutable-jvm-0.5.2|coroutines-(core|test)-jvm-1.11)|/junit-4|hamcrest-core|tomlj-2.2|kotlin-test(-junit)?-2.5|kotlin-stdlib-2.5.0.jar' | grep -v sources | paste -sd:)
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
code=0
for m in "$@"; do
  for part in main test; do
    [ -d $m/src/$part/kotlin ] || continue
    d=$out/$m/$part; f=$out/$m/main; mkdir -p $d
    cp=$(find $out -maxdepth 5 -type d -name main | grep -v "^$d$" | paste -sd:):$L
    java -Xmx1500m -cp "$K" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Xplugin=$P -Xfriend-paths=$f -module-name $(basename $m) \
      -cp "$cp" -d $d $m/src/$part/kotlin 2>&1 | grep -iE "error:|^exception" | sed "s#$PWD/##" | head -20 | grep . && code=1
  done
done
echo "kc: exit $code"; exit $code
