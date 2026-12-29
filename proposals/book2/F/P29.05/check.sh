#!/usr/bin/env bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
src=proposals/book2/F
model=script/model/src/main/kotlin/studio/script/model
# Use P29.04's extraction of the pinned Contact, TypingProfile and ContactKind declarations.
awk '
    /^@file:|^package |^import kotlinx|^import studio.kernel.(AssetId|ContactId)$/ { print }
    /^@Serializable$/ { block++ }
    /^private fun ValidationScope/ { exit }
    block >= 2 { print }
' "$model/Cast.kt" >"$out/Contact.kt"
grep '^private const val ' "$model/Cast.kt" >>"$out/Contact.kt"
# Keep the pinned thread declarations and frozen members. Classification requires the unrelated vocabulary.
sed '/^public object ThreadNames/,$d; /^import studio.kernel.\(Checked\|Problem\|ProblemCode\|Severity\)$/d' \
    "$model/Threads.kt" >"$out/Threads.kt"
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -cp "$cp" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$model"/{IdSerializers,FrozenCollections}.kt "$out"/{Contact,Threads}.kt \
    "$src/P29.03/src/main/kotlin/studio/apps/chat/skin/ServiceSender.kt" \
    "$src/P29.04/script/model/src/main/kotlin/studio/script/model/Identity.kt" \
    "$src/P29.06/src/main/kotlin/studio/engine/query/ThreadBirth.kt" "$src/P29.05/src"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.apps.chat.UnsavedContactTest
