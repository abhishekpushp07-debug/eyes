#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to an absolute directory of existing Kotlin and JUnit jars}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf '%s  %s\n' 4a7e08d086df3ac13fc041e9cd3e4ab5829cc867f05e5901621b26eaccc55790 "${SPACE:?FileSpace.kt}" \
  25de4852b2ba4fdffb994570a7ad9b4128fd16f1216327b4480f6024a4eee94e "${ATOMIC:?AtomicStore.kt}" | sha256sum -c -
sed '/^import studio.kernel/d; /^\/\*\* One automatic slot/,$d' "$ATOMIC" >"$work/AtomicFile.kt"
echo 'package kotlinx.collections.immutable' >"$work/Lists.kt"
echo 'typealias PersistentList<T> = List<T>' >>"$work/Lists.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" -d "$work/classes" engine/src/{main,test}/kotlin "$work"/*.kt "$SPACE"
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.engine.SetAsideTest
