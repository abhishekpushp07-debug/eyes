#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
cd "$here/.."
pins=$here/verification/inputs.sha256
sha256sum -c "$pins"
mapfile -t inputs < <(awk '{print $2}' "$pins")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "$jars" -d "$out/test" \
    "${inputs[@]}" "$here/script/compiler/src/test/kotlin/studio/script/compiler/incremental/ToolTimingTest.kt" \
    "$here/verification/DraftTimingTest.kt"
"${jvm[@]}" -Djava.awt.headless=true -cp "$out/test:$jars" org.junit.runner.JUnitCore \
    studio.script.compiler.incremental.ToolTimingTest studio.script.compiler.incremental.DraftTimingTest
