#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
surfaces="${SURFACES_ROOT:-$root}/surfaces/src/main/kotlin/studio/surfaces"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
{
    echo 'package studio.script.model.ir'
    echo 'import studio.kernel.AssetId'
    echo 'public sealed interface Target {'
    sed -n '/public data class Hotspot(/,/^    ) : Target$/p' \
        "$root/script/model/src/main/kotlin/studio/script/model/ir/Target.kt"
    echo '}'
} > "$out/Target.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
model="$root/script/model/src/main/kotlin/studio/script/model"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$out/Target.kt" \
    "$surfaces"/{card/DecisionSheet,card/HeavyChoice,compare/CompareAnswer,compare/CompareState}.kt \
    "$here/../P30.02/script/model/src/main" "$here"/../P30.{06,07,09,10,15}/ui/phone/src/main \
    "$here"/../P30.{12,13}/surfaces/src/main "$here/../P30.13/check" "$here/ui" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.ScenesA11yTest check.ScenePointListTest
