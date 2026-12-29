#!/usr/bin/env bash
set -euo pipefail
here="$(realpath "$(dirname "$0")")"
lib="$(realpath "${1:-$here/../../lib}")"
if [[ $# -gt 1 ]]; then
    base=$(realpath "${2:?technical reference root}")
    core=$(realpath "${3:?serialization core jar}")
fi
cd "$here"
out="${OUT:-$PWD/build}"
mkdir -p "$out"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sources=(src ../P26.08/src/main/kotlin ../P26.10/src/main/kotlin)
tests=(studio.surfaces.GatherFocusHostTest studio.surfaces.ReadingA11yTest)
if [[ $# -gt 1 ]]; then
    cp="$cp:$core"
    model="$base/script/model/src/main/kotlin/studio/script/model"
    sources+=("$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt
        "$model"/{FrozenCollections,IdSerializers}.kt
        "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt
        ../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt
        ../P26.07/src/main/kotlin ../P26.07/host/src/main/kotlin host/src)
    tests+=(studio.surfaces.WordReadingTest)
fi
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
"${java[@]}" -version
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check "$out/source.sha256"
