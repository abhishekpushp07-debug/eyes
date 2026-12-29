#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
host=$(realpath "$2")
compare=$(realpath "$3/surfaces/src/main/kotlin/studio/surfaces/compare")
base=$(realpath "${4:-$(dirname "$0")/../..}")
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/row-layer.XXXXXXXX")
out=$(realpath "$out")
trap 'rm -rf "$out"' EXIT
java=(java -Xmx460m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1
    -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp=$(printf '%s:' "$host"/lib/*.jar "$host"/plain/*.jar)
plugin="$host/kotlinc/kotlin-compose-compiler-plugin-embeddable-2.5.0.jar"
[[ $(git hash-object "$compare/CompareAnswer.kt") == 26a2b8e8314c37b1eb78c5751a450874545d6a95 ]]
[[ $(git hash-object "$compare/CompareState.kt") == aff27de9b86fbd4d45c1cd8cac149011aa0a30c2 ]]
[[ $(git hash-object "$compare/CompareSurface.kt") == f30a4d8869cbcd1241a7f76d3e260d69b87d0c4e ]]
# Expose the unchanged divider in a temporary fixture. Leave out theme and frame hosts.
awk '
    /^import studio.ui.kit.Studio/ {next}
    /^\/\*\* Pass the shared zoom/ {skip=1}
    /^private fun Modifier.divider/ {skip=0}
    /^private fun DrawScope.drawComparison/ {exit}
    !skip {print}
' "$compare/CompareSurface.kt" > "$out/Divider.kt"
echo 'internal fun Modifier.testDivider(wipe: Wipe) = divider(wipe, "wipe")' >> "$out/Divider.kt"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -Xexplicit-api=strict -Xplugin="$plugin" -classpath "${cp%:}" \
    "$compare"/Compare{Answer,State}.kt "$out/Divider.kt" "$base"/P32.01/{,android/}src/main/kotlin \
    ../surfaces/src/main/kotlin src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -Drobolectric.offline=true -Drobolectric.dependency.dir="$host/sdk" -Drobolectric.graphicsMode=NATIVE \
    -cp "$out/test.jar:${cp%:}" org.junit.runner.JUnitCore studio.surfaces.PictureRowLayerTest
