#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
base=$(realpath "${2:?technical reference root}")
core=$(realpath "${3:?serialization core jar}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$core"
model="$base/script/model/src/main/kotlin/studio/script/model"
sources=("$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt
    "$model"/{FrozenCollections,IdSerializers}.kt
    "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt
    ../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt
    ../P31.02/src/main/kotlin)
phone=(../{P26.07,P26.07/host}/src/main/kotlin)
files=(../P31.{05,07,10}/src/main/kotlin src)
java=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
find "${sources[@]}" "${phone[@]}" "${files[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$out/model.jar"
"${compiler[@]}" -classpath "$out/model.jar:$cp" -Xexplicit-api=strict "${phone[@]}" -d "$out/phone.jar"
cp="$out/model.jar:$out/phone.jar:$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -classpath "$cp" -Xexplicit-api=strict "${files[@]}" -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.apps.files.DocWordsTest
sha256sum --check --quiet "$out/source.sha256"
