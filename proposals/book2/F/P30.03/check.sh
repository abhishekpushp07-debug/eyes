#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
compiler="$root/script/compiler/src/main/kotlin/studio/script/compiler"
sed -n -e "/^package /p" -e "/^public enum class Option/p" "$compiler/parse/OptionParser.kt" > "$out/Options.kt"
sed -n -e "/^package /p" -e "/^import studio.kernel.*Id$/p" -e "/^public sealed interface Context {/,/^}/p" "$compiler/resolve/ContextResolver.kt" > "$out/Context.kt"
{ echo "package studio.script.compiler.bind"; echo "import studio.kernel.*"; sed -n "/^internal fun invalid(/,\$p" "$compiler/bind/BindingFile.kt"; } > "$out/Invalid.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime}.kt \
    "$root"/script/model/src/main/kotlin/studio/script/model/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt \
    "$compiler/ast/Ast.kt" "$out"/*.kt "$compiler/bind/Anchors.kt" "$here/check" "$here/../P30.02/script/model/src/main" "$here/script"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.SceneBindingTest check.SceneAnchorsTest
