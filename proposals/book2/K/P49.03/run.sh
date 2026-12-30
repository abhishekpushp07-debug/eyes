#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
mkdir -p build/k3
tmp=$(mktemp -d "$PWD/build/k3/watch.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
export TMPDIR="$tmp"
jvm=(-XX:-UsePerfData -Djava.io.tmpdir="$tmp" -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
jars=$(printf '%s:' lib/*.jar)
src="$here/script/cli/src"
compiler="$here/../P49.02/script/compiler/src/main/kotlin/studio/script/compiler/incremental"
java "${jvm[@]}" -Xmx270m -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "${jars%:}" -d "$tmp/classes" \
    "$compiler/CompileCache.kt" "$compiler/InputHashes.kt" \
    "$src/main/kotlin/studio/script/cli/Watch.kt" \
    "$src/test/kotlin/studio/script/cli/WatchTest.kt"
java "${jvm[@]}" -Xmx100m -cp "$tmp/classes:${jars%:}" org.junit.runner.JUnitCore \
    studio.script.cli.WatchTest
