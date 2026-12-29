#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
if [[ $# -gt 1 ]]; then
    base=$(realpath "${2:?technical reference root}")
    core=$(realpath "${3:?serialization core jar}")
fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar"
modelSources=()
sources=(src/main/kotlin)
consumers=(src/test/kotlin)
tests=(studio.ui.phone.WordPickerStateTest)
if [[ $# -gt 1 ]]; then
    cp="$cp:$core"
    model="$base/script/model/src/main/kotlin/studio/script/model"
    modelSources=("$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt
        "$model"/{FrozenCollections,IdSerializers}.kt
        "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt
        ../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt)
    sources+=(host/src/main/kotlin)
    consumers+=(host/src/test/kotlin)
    tests+=(studio.ui.phone.WordConfirmationTest)
fi
java=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
find "${modelSources[@]}" "${sources[@]}" "${consumers[@]}" -name '*.kt' -print0 |
    sort -z | xargs -0 sha256sum > "$out/source.sha256"
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
if [[ ${#modelSources[@]} -gt 0 ]]; then
    "${compiler[@]}" -classpath "$cp" "${modelSources[@]}" -d "$out/model.jar"
    cp="$out/model.jar:$cp"
fi
"${compiler[@]}" -classpath "$cp" -Xexplicit-api=strict "${sources[@]}" -d "$out/picker.jar"
cp="$out/picker.jar:$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -classpath "$cp" "${consumers[@]}" -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check --quiet "$out/source.sha256"
