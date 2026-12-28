#!/usr/bin/env bash
set -eu
here=$(cd "$(dirname "$0")" && pwd)
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
sed -n -e '/^package /p' -e '/^public enum class ContactKind {/,/^}/p' \
    script/model/src/main/kotlin/studio/script/model/Cast.kt >"$out/ContactKind.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$here/script/model/src" "$out/ContactKind.kt"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.model.IdentityTest
