#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -n -e '/^package /p' -e '/^public enum class AttentionMode {/,/^}/p' "$model/TitleManifest.kt" > "$out/Mode.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$out/Mode.kt" \
    "$here/../P30.02/script/model/src/main" \
    "$here/../P30.06/ui/phone/src/main" "$here/../P30.07/ui/phone/src/main" \
    "$here/../P30.09/ui/phone/src/main" "$here/ui"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.AwaySceneTest
