#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
compiler=script/compiler/src/main/kotlin/studio/script/compiler
model=script/model/src/main/kotlin/studio/script/model
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
sed -n '/^package /p; /^import kotlinx.serialization.json.Json[APO]/p; /^import studio.kernel.SourceRef/p;
        /^public class BindingBlock /,/^}/p' "$compiler/bind/BindingFile.kt" > "$out/BindingBlock.kt"
fixture=proposals/book2/F/P29.18/check/isolated
cp=$(printf '%s:' "$LIB"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp$SERIAL" -d "$out/classes" \
    "$out/BindingBlock.kt" "$fixture"/{Json,TomlSource}.kt \
    kernel/src/main/kotlin/studio/kernel/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$compiler"/{ast/Ast,lex/RawLine,parse/HeaderParser,parse/OptionParser}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt \
    "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    "$READING/$model/ir/ReadingTargets.kt" "$here/script/compiler/src"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore studio.script.compiler.ReadingBindingTest
