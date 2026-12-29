#!/usr/bin/env bash
set -eu
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
model=script/model/src/main/kotlin/studio/script/model
# Compile the pinned Contact and its defaults without pulling in cast-wide validation.
awk '
    /^@file:|^package |^import kotlinx|^import studio.kernel.(AssetId|ContactId)$/ { print }
    /^@Serializable$/ { block++ }
    /^private fun ValidationScope/ { exit }
    block >= 2 { print }
' "$model/Cast.kt" >"$out/Contact.kt"
grep '^private const val ' "$model/Cast.kt" >>"$out/Contact.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$here/script/model/src" "$model"/{IdSerializers,FrozenCollections}.kt "$out/Contact.kt"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.model.IdentityTest
