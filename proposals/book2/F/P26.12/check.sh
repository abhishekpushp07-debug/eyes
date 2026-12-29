#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
compiler=script/compiler/src/main/kotlin/studio/script/compiler
sed -n -e '/^package /p' -e '/^public enum class Option/p' "$compiler/parse/OptionParser.kt" > "$out/Options.kt"
patch -s -o "$out/patched" "$compiler/bind/BindingFile.kt" < "$here/BindingFile.patch"
# Keep the pinned registry, recursive validator and BindingBlock. Bypass file I/O.
sed -e '/^import kotlinx.serialization/d' -e '/^import studio.script.compiler.read/d' \
    -e '/^        public fun read(/,/^        private fun validate(/{ /private fun validate(/!d; }' \
    -e 's/private fun validate(/internal fun validate(/' "$out/patched" > "$out/BindingFile.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Split,FlagExpr,StoryTime}.kt "$compiler/ast/Ast.kt" "$out"/*.kt "$here/check" \
    "$here/script/compiler/src/test" "$here/script/compiler/src/main/kotlin/studio/script/compiler/bind/DeliverBinding.kt" "${BIRTH:-$here/../P29.06}/src/main/kotlin/studio/engine/query/ThreadBirth.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.DeliverBindingTest studio.script.compiler.bind.DeliveryTableTest
