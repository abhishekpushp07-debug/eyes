#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
base=${BASE:-"$here"}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
engine="$root/engine/src/main/kotlin/studio/engine"
model="$root/script/model/src/main/kotlin/studio/script/model"
# Extract the actual declaration bodies for a bare JVM without the serialization plugin.
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|ThreadId\)$/p' \
    -e '/^public sealed interface OpContext {/,/^}/ { /@/!p; }' "$model/ir/Op.kt" > "$out/OpContext.kt"
sed -n -e '/^package /p' -e '/^import studio.script.model.ir.OpContext$/p' -e '/^public typealias Ctx =/p' \
    "$engine/world/World.kt" > "$out/Ctx.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.world.Ctx$/p' -e '/^import studio.kernel.ContactId$/p' \
    -e '/^public enum class NoticeKind /p' -e '/^public data class Notice(/,/^)/ { /@/!p; }' \
    "$engine/director/Signals.kt" > "$out/Notice.kt"
sources=("$here/src")
if [[ "$base" != "$here" ]]; then sources+=("$base/src"); fi
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlin-test-2.5.0.jar:$LIB/kotlin-test-junit-2.5.0.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$out"/*.kt "${sources[@]}"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.ThreadBirthTest studio.engine.ThreadDeliveryTest
