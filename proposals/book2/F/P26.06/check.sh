#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
compiler=script/compiler/src/main/kotlin/studio/script/compiler
model=script/model/src/main/kotlin/studio/script/model
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
patch --batch --fuzz=0 -o "$out/BindingFile.kt" "$compiler/bind/BindingFile.kt" < "$here/BindingFile.patch"
cat > "$out/InfoTarget.kt" <<'KT'
package studio.script.model.ir
data class InfoTarget(val thread: studio.kernel.ThreadId, val row: String) : Target
KT
printf '%s\n' 'package studio.script.compiler.sem' 'enum class ResolveMode { COMMIT, RETRY, PATIENCE, OPTIONAL }' > "$out/Mode.kt"
fixture=proposals/book2/F/P29.18/check/isolated
if [[ -n "${TOML_CP:-}" ]]; then
    reader=("$compiler/read/TomlSource.kt")
else
    sed -e 's/^class JsonPrimitive(val content: String, val isString: Boolean)/data class JsonPrimitive(val content: String, val isString: Boolean = true)/' \
        "$fixture/Json.kt" > "$out/Json.kt"
    cat >> "$out/Json.kt" <<'KT'
fun JsonPrimitive(value: Boolean) = JsonPrimitive(value.toString(), false)
val JsonPrimitive.intOrNull get() = content.toIntOrNull()
val JsonPrimitive.doubleOrNull get() = content.toDoubleOrNull()
val JsonPrimitive.booleanOrNull get() = content.toBooleanStrictOrNull()
KT
    sed -e 's/val data: JsonObject) {/val data: JsonObject, val lines: Map<String, Int>) {\n    fun line(key: String) = lines[key] ?: 1/' \
        -e 's/TomlSource(data)/TomlSource(data, fixtureLines(path))/' \
        -e 's/str(item).encode()/(str(item).lower() if isinstance(item, bool) else str(item)).encode()/' \
        "$fixture/TomlSource.kt" > "$out/TomlSource.kt"
    reader=("$out/Json.kt" "$out/TomlSource.kt" "$here/check-fixture.kt")
fi
cp=$(printf '%s:' "$LIB"/*.jar)
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp$SERIAL:${TOML_CP:-}" -d "$out/classes" \
    "$compiler/bind/Anchors.kt" "$here/check-anchors.kt" "$here/check-season.kt" "$out/Mode.kt" "$here/check-choice.kt" "$out/InfoTarget.kt" \
    "$compiler"/bind/{Interaction,Clock,Target,Compare,Cross}Binding.kt \
    "$out/BindingFile.kt" "${reader[@]}" \
    kernel/src/main/kotlin/studio/kernel/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$compiler"/{ast/Ast,lex/RawLine,parse/HeaderParser,parse/OptionParser}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt \
    "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    "$READING/$model/ir/ReadingTargets.kt" "$here/script/compiler/src"
java -cp "$out/classes:$cp$SERIAL:${TOML_CP:-}" org.junit.runner.JUnitCore \
    studio.script.compiler.ReadingBindingTest studio.script.compiler.ReadingDispatchTest
