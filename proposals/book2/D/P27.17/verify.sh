#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx208m)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -no-stdlib -no-reflect -Werror -jvm-target 17)
"${compiler[@]}" -cp "${cp%:}" -d "$out/engine" \
    "${BASE:?}/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef,StoryTime,Fold}.kt \
    "$BASE/engine/src/main/kotlin/studio/engine/search"/{SearchIndex,Query,Rank}.kt \
    ../P27.05/engine/src/main/kotlin/studio/engine/query/RecordingRows.kt fixtures engine
"${jvm[@]}" -cp "$out/engine:$cp" org.junit.runner.JUnitCore studio.engine.RecordingIndexTest
"${compiler[@]}" -cp "$out/engine:${cp%:}" -d "$out/app" ../P27.16/apps/recorder/src/main playback
"${jvm[@]}" -cp "$out/app:$out/engine:$cp" org.junit.runner.JUnitCore studio.apps.recorder.SearchPlaybackTest
