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
sed -n -e '/^package /p' -e '/^import studio.kernel.*Id$/p' -e '/^public sealed interface Context {/,/^}/p' \
    "$compiler/resolve/ContextResolver.kt" > "$out/Context.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime,Split}.kt \
    "$model"/{IdSerializers,FrozenCollections,ir/IrSerializers}.kt "$compiler"/{ast/Ast,sem/Beats}.kt "$out"/*.kt \
    "$here/../P26.12/script/compiler/src/main" "$here/../P30.02/script/model/src/main" \
    "$here/../P30.06/ui/phone/src/main" "$here/../P30.08/script/compiler/src/main" \
    "$here/../P30.08/check"/{Model,Grammar}.kt "$here/ui" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpokenLineTest check.HeardLineTest
