#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
std=$lib/kotlin-stdlib-2.5.0.jar
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compile[@]}" -Xexplicit-api=strict -classpath "$std" -d "$out/report" \
    "$here/../P49.12/script/compiler/src/main/kotlin/studio/script/compiler/report/PaceReport.kt"
"${compile[@]}" -Xexplicit-api=strict -classpath "$out/report:$std" -d "$out/cli" \
    "$here/script/cli/src/main/kotlin/studio/script/cli/Check.kt"
"${compile[@]}" -classpath "$out/report:$out/cli:$jars" -Xfriend-paths="$out/cli" -d "$out/test" \
    "$here/script/cli/src/test/kotlin/studio/script/cli/CheckTest.kt"
"${jvm[@]}" -cp "$out/test:$out/cli:$out/report:$jars" org.junit.runner.JUnitCore studio.script.cli.CheckTest
