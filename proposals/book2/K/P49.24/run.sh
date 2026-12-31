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
5f493a7c17ae450d95221cf478948acac10d620616c3424b6a935cd871fb62dc  P49.14/run.sh
1724fa8678616b212d6c65ebb1b23c594165a755f63434027b4d09ff7cf71f80  P49.14/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt
d0ce669ed45e5ce544e3b5202b909331322e5889e54ea39fb2d68c006ec3f015  P49.14/script/cli/src/test/kotlin/studio/script/cli/DiffSinceTest.kt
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
