#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
push=$here/tools/dev/push.sh
bash -n "$push"
if command -v shellcheck >/dev/null; then shellcheck "$push"; fi
mkdir -p "${1:-build-k3}"
tmp=$(mktemp -d "${1:-build-k3}/packs.XXXXXXXX")
tmp=$(cd "$tmp" && pwd)
trap 'rm -rf "$tmp"' EXIT
export TMPDIR="$tmp"
jvm=(-XX:-UsePerfData -Djava.io.tmpdir="$tmp" -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
jars=$(printf '%s:' lib/*.jar)
src=$here/platform/src
java "${jvm[@]}" -Xmx270m -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "${jars%:}" -d "$tmp/classes" \
    "$here/../P49.03/script/cli/src/main/kotlin/studio/script/cli/Watch.kt" \
    "$src/debug/kotlin/studio/platform/dev/DevPacks.kt" "$src/test/kotlin/studio/platform/DevPacksTest.kt" \
    "$here/verification/WatchCaptureTest.kt"
java "${jvm[@]}" -Dpush.script="$push" -Dplatform.src="$src" -Xmx100m -cp "$tmp/classes:${jars%:}" \
    org.junit.runner.JUnitCore studio.platform.DevPacksTest verification.WatchCaptureTest
