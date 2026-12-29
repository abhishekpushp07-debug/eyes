#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
compiler="$root/script/compiler/src/main/kotlin/studio/script/compiler"
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -n -e '/^package /p' -e '/^public enum class Option/p' "$compiler/parse/OptionParser.kt" > "$out/Options.kt"
sed -n -e '/^package /p' -e '/^public enum class AttentionMode {/,/^}/p' "$model/TitleManifest.kt" > "$out/Mode.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$compiler/ast/Ast.kt" "$out"/*.kt \
    "$here/../P30.02/script/model/src/main" "$here/../P30.03/script/compiler/src/main" "$here/engine" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.SceneRunTest check.SceneBindingRunTest
