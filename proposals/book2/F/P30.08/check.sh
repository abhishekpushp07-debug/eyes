#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
compiler="$root/script/compiler/src/main/kotlin/studio/script/compiler"
sed -n -e "/^package /p" -e "/^public enum class Option/p" "$compiler/parse/OptionParser.kt" > "$out/Options.kt"
sed -n -e "/^package /p" -e "/^import studio.kernel.*Id$/p" -e "/^public sealed interface Context {/,/^}/p" "$compiler/resolve/ContextResolver.kt" > "$out/Context.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Slug,Fold,Hash,FlagExpr,StoryTime,Split}.kt \
    "$compiler/ast/Ast.kt" "$out/Options.kt" "$out/Context.kt" "$compiler/sem/Beats.kt" \
    "$here/../P26.12/script/compiler/src/main" "$here/script" "$here/check"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.HeardSpeechTest
