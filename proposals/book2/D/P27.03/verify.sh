#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=${1:-$(mktemp -d)}
if [[ $# -eq 0 ]]; then trap 'rm -rf -- "$out"' EXIT; fi
cp=$(printf '%s:' "${LIB:?}"/*.jar)
recorder=${RECORDER_CLASSES:-"$out/recorder"}
if [[ -z ${RECORDER_CLASSES:-} ]]; then
    # Keep the unchanged recorder compiler output until the test-only bridge has run.
    export RECORDER_CLASSES="$recorder"
    (cd ../P27.19 && sed -e '/^cd /d' -e '/^trap /d' -e 's/^out=.*/out="$RECORDER_CLASSES"/' \
        -e '/^".*JUnitCore/,$d' verify.sh | bash)
fi
dependencies="$recorder/engine:$recorder/app:${cp%:}"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx384m)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -Werror -jvm-target 17 -cp "$dependencies" \
    -Xfriend-paths="$recorder/engine,$recorder/app" -d "$out" \
    ../P27.02/fixtures/{Annotations,Manifest}.kt \
    ../P27.02/script/model/src/main/kotlin/studio/script/model/Recordings.kt \
    ../P27.04/script/model/src/main ../P27.17/engine/src/test ../P27.18/script/compiler/src/test script/compiler/src playback
"${jvm[@]}" -cp "$out:$dependencies" org.junit.runner.JUnitCore \
    studio.engine.RecordingIndexTest \
    studio.script.compiler.{RecordingResolverTest,RecordingAudioBindingTest,ResolvedPlaybackTest} \
    studio.script.compiler.{DivergentPlaybackTest,LengthPlaybackTest,IndexedPlaybackTest}
