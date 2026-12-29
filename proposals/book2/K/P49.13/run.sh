#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compile[@]}" -Xexplicit-api=strict -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/compiler" \
    "$here/script/compiler/src/main/kotlin/studio/script/compiler/assist/BindDraft.kt"
"${compile[@]}" -classpath "$out/compiler:$jars" -d "$out/check" \
    "$here/script/cli/src/main/kotlin/studio/script/cli/BindSuggest.kt" \
    "$here/script/compiler/src/test/kotlin/studio/script/compiler/BindDraftTest.kt" \
    "$here/script/cli/src/test/kotlin/studio/script/cli/BindSuggestTest.kt"
"${jvm[@]}" -cp "$out/check:$out/compiler:$jars" org.junit.runner.JUnitCore \
    studio.script.compiler.BindDraftTest studio.script.cli.BindSuggestTest
