#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
core=$(realpath "${2:?serialization core jar}")
if [[ -n ${3:-} ]]; then base=$(realpath "$3"); fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
java=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
sources=(../P31.{05,07,09,10}/src/main/kotlin src bridge host/src)
tests=(studio.apps.files.PapersA11yTest studio.apps.files.DetailsReaderTest studio.apps.files.PaperReadingHostTest)
if [[ -n ${3:-} ]]; then
    model="$base/script/model/src/main/kotlin/studio/script/model"
    sources+=("$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt
        "$model"/{FrozenCollections,IdSerializers}.kt
        "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt
        ../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt
        ../{P26.07,P26.07/host,P31.15}/src/main/kotlin
        ../P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt picker/src)
    tests+=(studio.apps.files.PaperPickerTest)
fi
find ../P31.02/src/main/kotlin "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
"${compiler[@]}" -classpath "$cp" ../P31.02/src/main/kotlin -d "$out/model.jar"
"${compiler[@]}" -classpath "$out/model.jar:$cp" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$out/model.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check --quiet "$out/source.sha256"
