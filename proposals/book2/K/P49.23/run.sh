#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?pinned technical reference root}" && pwd)
check=$here/../P49.15
sha256sum -c - <<CHECK
01509e766c60a37a9cd278b267c0c34a80f555d3c8045f5f0a35bb6e58fe98d5  $check/run.sh
d17bd7154a90ab957555d5d8e68a6f38a3f387a48e1e45971ce5fc4048105609  $check/script/cli/src/main/kotlin/studio/script/cli/Check.kt
69ac80dd6ad5024ea50f73694ce1e08ad57cd609b649a9526107fd8df0c4d52b  $check/script/cli/src/main/kotlin/studio/script/cli/RevisionCheck.kt
5930cfe4c1b90767b04c88e4d172ef83cd16bb938455211dc302b1a1d2be9209  $check/script/cli/src/test/kotlin/studio/script/cli/CheckTest.kt
CHECK
parent=$out/preflight
bash "$check/run.sh" "$lib" "$parent" "$ref"
path=$parent/report:$parent/diff/model:$parent/diff/check:$parent/cli
friends=$parent/diff/check,$parent/cli
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
std=$lib/kotlin-stdlib-2.5.0.jar
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compile[@]}" -Xexplicit-api=strict -classpath "$std:$path" -Xfriend-paths="$friends" -d "$out/cli" \
    "$here"/script/cli/src/main/kotlin/studio/script/cli/{Handoff,BuilderHandoff,WriterHandoff}.kt
"${compile[@]}" -classpath "$out/cli:$path:$jars" -Xfriend-paths="$out/cli,$friends" -d "$out/test" \
    "$here/script/cli/src/test/kotlin/studio/script/cli/HandoffTest.kt"
"${jvm[@]}" -cp "$out/test:$out/cli:$path:$jars" org.junit.runner.JUnitCore studio.script.cli.HandoffTest
