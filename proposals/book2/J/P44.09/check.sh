#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Point JARS at the existing Kotlin and JUnit jars}
kernel=${KERNEL:?Point KERNEL at kernel/src/main/kotlin/studio/kernel}
codec=${CODEC:?Point CODEC at engine/src/main/kotlin/studio/engine/save/SaveCodec.kt}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf '%s  %s\n' 354807417434b153463e843039bdeec1f14afdb4ddba88052c3a6394837b9e06 "$codec" \
    465ba92d50d321f9c21e83e11bebe3c730deaae2887afdababbb9492d42c266c "$kernel/Versions.kt" | sha256sum -c -
# Keep envelope checks intact. Substitute only the synthetic payload and omit encoding and notice pruning.
sed -e '/^import studio.script.model.CanonicalJson$/d' -e '/^    public fun encode(/,/^$/d' \
    -e '/^    \/\*\* Only the next row/,/^    \/\*\* Validate the same envelope/d' \
    -e 's/\.trimUnreachableNotices()//g' "$codec" > "$work/SaveCodec.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
src=src/main/kotlin
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" -d "$work/classes" "$kernel"/{Ids,Outcome,Problem,SourceRef,Versions}.kt \
    "../P43.09/platform/$src" "../P44.03/engine/$src" ../P44.{02,04,05,06,21}/services/core/"$src" \
    "$work/SaveCodec.kt" ../P44.06/fixture/Payload.kt "app/$src" app/src/test/kotlin
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.app.SyncCoordinatorTest
