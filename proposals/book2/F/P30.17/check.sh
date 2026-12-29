#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
audio="$root/media/src/main/kotlin/studio/media/audio"
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -n -e '/^package /p' -e '/^internal interface AudioEngine {/,/^}/p' "$audio/AudioEngine.kt" > "$out/AudioEngine.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$audio"/{Bus,BedPlayer}.kt "$out/AudioEngine.kt" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$here/../P30.02/script/model/src/main" \
    "$here/media" "$here/check"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore studio.media.PlaceBedsTest check.PlaceAmbientTest
