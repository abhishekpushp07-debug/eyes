#!/usr/bin/env bash
set -euo pipefail
lib="$(realpath "${1:?compiler library directory}")"
base="$(realpath "${2:-$(dirname "$0")/..}")"
work="$(realpath "${3:-$(dirname "$0")/..}")"
if [[ $# -ge 4 ]]; then search="$(realpath "$4")"; fi
dates="$(realpath "${5:-$work/P34.08}")"
if [[ $# -ge 6 ]]; then
    pinned="$(realpath "$6")"
    engine="$(realpath "${7:?pinned engine search directory}")"
    serialization="$(realpath "${8:?serialization core jar}")"
fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
sources=(
    src
    "$work/P32.22/src/main/kotlin"
    "$work/P34.01/src/main/kotlin"
    "$work/P34.03/src/main/kotlin"
    "$work/P34.05/src/main/kotlin"
    "$dates/src/main/kotlin"
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt"
    "$base/P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt"
    "$base/P32.03/surfaces/src/main/kotlin/studio/surfaces/tool/PictureRows.kt"
    "$base/P32.04/src/main/kotlin"
    "$base/P32.06/src/main/kotlin"
    "$base/P32.08/surfaces/src/main/kotlin"
    "$work/P32.11/src/main/kotlin"
)
tests=(studio.surfaces.CaseA11yTest)
if [[ $# -ge 4 ]]; then
    sources+=("$search"/{TimeSearch,SearchState,SearchSurface}.kt
        "$dates/host/src/main/kotlin/studio/surfaces/search/SearchTimeFilter.kt" host/src)
    for file in fixture/*.kt; do
        if [[ $# -lt 6 || $file != fixture/SessionState.kt ]]; then sources+=("$file"); fi
    done
    tests+=(studio.surfaces.DayPanelTest studio.surfaces.NotebookDayResultsTest studio.surfaces.NotebookSearchTest)
fi
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData)
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
if [[ $# -ge 4 ]]; then cp="$cp:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"; fi
if [[ $# -ge 6 ]]; then
    cp="$cp:$serialization"
    patch -s --fuzz=0 -o "$out/SessionSearch.kt" "$engine/SessionSearch.kt" < producer/SessionSearch.patch
    kotlin=("$pinned"/kernel/src/main/kotlin/studio/kernel/{StoryTime,SourceRef,Problem,Outcome,Ids,Fold}.kt
        "$pinned/engine/src/main/kotlin/studio/engine/search/SearchIndex.kt"
        "$engine"/{DisplayedText,EarlierMessages}.kt "$out/SessionSearch.kt"
        "$work/P34.07/"{script/model,engine}/src/main/kotlin "$dates/engine/src/main/kotlin"
        producer/fixture/engine producer/engine/src/main/kotlin)
    find "${kotlin[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/engine.sha256"
    "${compiler[@]}" -module-name engine -classpath "$cp" "${kotlin[@]}" -d "$out/engine.jar"
    sha256sum --check "$out/engine.sha256"
    cp="$cp:$out/engine.jar"
    sources+=(producer/surfaces/src/main/kotlin producer/fixture/PhoneNotebookTest.kt)
    tests+=(studio.surfaces.PhoneNotebookTest)
fi
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
"${compiler[@]}" -module-name surfaces -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${java[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check "$out/source.sha256"
