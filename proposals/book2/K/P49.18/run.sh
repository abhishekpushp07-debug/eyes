#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")/.." && pwd)
lib=$(cd "${1:?existing jars}" && pwd)
mkdir "${2:?fresh output}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$base/P49.03/script/cli/src/main/kotlin/studio/script/cli/Watch.kt" \
    "$base/P49.18/script/compiler/src/"{main,test}
runner=("${jvm[@]}" -Dstudio.pockets="$base" -cp "$out/classes:${jars%:}")
suite=studio.script.compiler.diag.DiagnosticsCatalogTest
"${runner[@]}" "${suite}Kt" > "$out/diagnostics.md"
if [[ ${3-} == --generate ]]; then exit 0; fi
"${runner[@]}" org.junit.runner.JUnitCore "$suite"
