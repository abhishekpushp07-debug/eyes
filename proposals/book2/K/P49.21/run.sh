#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")/.." && pwd)
lib=$(cd "${1:?existing jars}" && pwd)
mkdir "${2:?fresh output}"
out=$(cd "$2" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compile[@]}" -Xexplicit-api=strict -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/sim" \
    "$base/P49.21/sim/src/main"
"${compile[@]}" -classpath "$out/sim:${jars%:}" -d "$out/test" \
    "$base/P49.03/script/cli/src/main" "$base/P49.05/sim/src/main" \
    "$base/P49.21/sim/src/test" "$base/P49.21/verification"
"${jvm[@]}" -cp "$out/test:$out/sim:${jars%:}" org.junit.runner.JUnitCore \
    studio.sim.ReachOnSaveTest verification.ReachWatchTest
