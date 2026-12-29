#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 3 || $1 != --fake ]]; then
    echo "usage: bash loop-timing.sh --fake JAR_DIRECTORY FRESH_OUTPUT" >&2
    exit 2
fi
base=$(cd "$(dirname "$0")/../../.." && pwd)
lib=$(cd "$2" && pwd)
mkdir "$3"
out=$(cd "$3" && pwd)
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx320m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" \
    "$base/P49.02/script/compiler/src/main/kotlin/studio/script/compiler/incremental/"*.kt \
    "$base/P49.03/script/cli/src/main/kotlin/studio/script/cli/Watch.kt" \
    "$base/P49.07/platform/src/debug/kotlin/studio/platform/dev/DevPacks.kt" \
    "$base/P49.08/app/src/debug/kotlin/studio/app/dev/HotReload.kt" \
    "$base/P49.17/app/src/debug/kotlin/studio/app/dev/ReloadOwner.kt" \
    "$base/P49.17/app/src/test/kotlin/studio/app/AuthoringLoopTest.kt"
"${jvm[@]}" -Dstudio.fakePush="$base/P49.07/tools/dev/push.sh" -cp "$out/classes:${jars%:}" \
    org.junit.runner.JUnitCore studio.app.AuthoringLoopTest
cat "$out/loop.csv"
