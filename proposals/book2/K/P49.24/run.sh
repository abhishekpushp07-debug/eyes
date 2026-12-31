#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
ref=$(cd "${3:?pinned technical reference root}" && pwd)
cd "$here/.."
pins=$here/verification/inputs.sha256
sha256sum -c "$pins"
sha256sum -c - <<CHECK
3e47e5e1e74b66c84e6fc688873b069102095aa693ab6b26b4a5e72f69e40858  P49.14/run.sh
6c000fde06bb8041c967d7f9615d82b2ad2649bc909235d5213f45668736f0fb  P49.14/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt
9aef90d298d151f9f143d74d5a4fc5c7e321edd0199da834a8fa48db0ffd4175  P49.14/script/cli/src/test/kotlin/studio/script/cli/DiffSinceTest.kt
154a49951422e7fbbf203e3435093b61f9e9aa9c094e84b08ae8ef00d0e2f345  P49.23/script/cli/src/main/kotlin/studio/script/cli/Handoff.kt
CHECK
bash P49.14/run.sh "$lib" "$out/diff" "$ref"
path=$out/diff/model:$out/diff/check:$jars
mapfile -t inputs < <(awk '{print $2}' "$pins")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "$path" -Xfriend-paths="$out/diff/check" -d "$out/test" \
    "${inputs[@]}" "$here/script/compiler/src/test/kotlin/studio/script/compiler/incremental/ToolTimingTest.kt" \
    "$here/verification/DraftTimingTest.kt"
"${jvm[@]}" -Djava.awt.headless=true -cp "$out/test:$path" org.junit.runner.JUnitCore \
    studio.script.compiler.incremental.ToolTimingTest studio.script.compiler.incremental.DraftTimingTest
