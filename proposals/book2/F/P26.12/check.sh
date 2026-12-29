#!/usr/bin/env bash
set -eu
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
compiler=script/compiler/src/main/kotlin/studio/script/compiler
sed -n -e '/^package /p' -e '/^public enum class Option/p' "$compiler/parse/OptionParser.kt" > "$out/Options.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef,Split,FlagExpr,StoryTime}.kt "$compiler/ast/Ast.kt" "$out/Options.kt" \
    "$here/script/compiler/src" "${BIRTH:-$here/../P29.06}/src/main/kotlin/studio/engine/query/ThreadBirth.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.DeliverBindingTest
