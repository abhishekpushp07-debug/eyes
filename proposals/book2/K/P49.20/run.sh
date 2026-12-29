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
    "$base/P49.20/build-logic/convention/src/main" "$base/P49.20/app/src/test"
"${jvm[@]}" -Djava.awt.headless=true -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.app.dev.StoryboardTest
