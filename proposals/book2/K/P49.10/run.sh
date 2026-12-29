#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jars directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$here/ui/hub/src
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
printf '%s\n' 'package fixture' 'public class Host' > "$out/Host.kt"
shopt -s globstar nullglob
for variant in release debug; do
    "${compile[@]}" -Xexplicit-api=strict -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/$variant" \
        "$out/Host.kt" "$src/main"/**/*.kt "$src/$variant"/**/*.kt
done
"${compile[@]}" -classpath "$out/debug:$jars" -d "$out/tests" \
    "$here/../P49.02/script/compiler/src/main/kotlin/studio/script/compiler/incremental/"*.kt \
    "$here/../P49.08/app/src/debug/kotlin/studio/app/dev/HotReload.kt" \
    "$here/../P49.09/script/compiler/src/main/kotlin/studio/script/compiler/emit/DevSourceMap.kt" \
    "$src/testDebug/kotlin/studio/ui/hub/RehearsalStripTest.kt" "$here/verification/StripBridgeTest.kt"
"${jvm[@]}" -Dvariants="$out" -Dhub.src="$src" -cp "$out/tests:$out/debug:$jars" \
    org.junit.runner.JUnitCore studio.ui.hub.RehearsalStripTest verification.StripBridgeTest
