#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -n -e '/^package /p' -e '/^public enum class AttentionMode {/,/^}/p' "$model/TitleManifest.kt" > "$out/Mode.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime}.kt "$out/Mode.kt" \
    "$here/../P30.04/engine/src/main" "$here/engine"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore studio.engine.AwayQueueTest
