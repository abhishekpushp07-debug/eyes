#!/usr/bin/env bash
set -eu
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
# Keep the real OptionDef constructor and properties. Exclude wire annotations and unrelated payloads.
model=script/model/src/main/kotlin/studio/script/model
sed -e '/^@file:/d' -e '/^import kotlinx/d' -e '/^import studio.script.model/d' \
    -e '/^@OptIn/d' -e '/@Serializable(with/d' -e '/@EncodeDefault/d' -e '/@SerialName/d' \
    -e 's/@Serializable *//g' -e 's/\.frozenList()/\.toList()/g' \
    "$model/ir/Interaction.kt" > "$out/Interaction.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$here/script/compiler/src" "$here/check-model.kt" "$out/Interaction.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ReceiptBindingTest
