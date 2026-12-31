#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?pinned technical reference root}" && pwd)
check=$here/../P49.15
sha256sum -c - <<CHECK
5ee660e9f14d49c84e0aada5b298a688b4d09f76d56fd9469664c7889fe60b88  $check/run.sh
d17bd7154a90ab957555d5d8e68a6f38a3f387a48e1e45971ce5fc4048105609  $check/script/cli/src/main/kotlin/studio/script/cli/Check.kt
fa6328da9a739a6babc206e5d6cc19a13b3395d52a836cf01c34132ff5f170b4  $check/script/cli/src/main/kotlin/studio/script/cli/RevisionCheck.kt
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
    "$here"/script/cli/src/main/kotlin/studio/script/cli/{Handoff,BuilderHandoff}.kt
"${compile[@]}" -classpath "$out/cli:$path:$jars" -Xfriend-paths="$out/cli,$friends" -d "$out/test" \
    "$here/script/cli/src/test/kotlin/studio/script/cli/HandoffTest.kt"
"${jvm[@]}" -cp "$out/test:$out/cli:$path:$jars" org.junit.runner.JUnitCore studio.script.cli.HandoffTest
