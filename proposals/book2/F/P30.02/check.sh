#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
extra=()
tests=()
if [[ -n ${SERIAL_PLUGIN:-} ]]; then
    extra=("-Xplugin=$SERIAL_PLUGIN" "$here/check")
    tests=(studio.script.compiler.PlaceWireTest)
fi
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$root"/script/model/src/main/kotlin/studio/script/model/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$here/script" "${extra[@]}"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.model.PlacesTest studio.script.compiler.PlacesBindingTest "${tests[@]}"
