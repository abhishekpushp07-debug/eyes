#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
audio="$root/media/src/main/kotlin/studio/media/audio"
model="$root/script/model/src/main/kotlin/studio/script/model"
settings="$root/platform/src/main/kotlin/studio/platform/Settings.kt"
# Compile the complete mixer with only its volume fields, without persistence or director dependencies.
{
    sed -n -E '/^package /p; /^private const val FULL /p; /^public data class Settings\(/p;
        /^    val (interfaceVolume|voiceVolume|ambienceVolume|soundEnabled):/p' "$settings"
    echo ')'
} > "$out/Settings.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$audio"/{Bus,BedPlayer,AudioEngine}.kt "$out/Settings.kt" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$here/../P30.02/script/model/src/main" \
    "$here/media" "$here/check"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore studio.media.PlaceBedsTest check.PlaceAmbientTest
