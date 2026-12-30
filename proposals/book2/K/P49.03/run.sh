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
compiler="$here/../P49.02/script/compiler/src"
compile() {
    java "${jvm[@]}" -Xmx270m -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -Werror -no-reflect -no-stdlib -jvm-target 17 "$@"
}
# The compiler test fixture exposes only plain values to the independently compiled CLI.
compile -module-name cache -classpath "${jars%:}" -d "$tmp/cache" \
    "$compiler/main/kotlin/studio/script/compiler/incremental/"*.kt \
    "$compiler/test/kotlin/studio/script/compiler/CompileCacheTest.kt"
compile -module-name watch -classpath "$tmp/cache:${jars%:}" -d "$tmp/watch" \
    "$src/main/kotlin/studio/script/cli/Watch.kt" \
    "$src/test/kotlin/studio/script/cli/WatchTest.kt"
java "${jvm[@]}" -Xmx100m -cp "$tmp/watch:$tmp/cache:${jars%:}" org.junit.runner.JUnitCore \
    studio.script.cli.WatchTest
