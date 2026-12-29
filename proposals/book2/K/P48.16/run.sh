#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
targets=$(cd "${3:?Pass the output directory from P48.13}" && pwd)
media=$(cd "${4:?Pass the media output directory from P48.15}" && pwd)
viewer=$root/../P48.11/apps/evidence/src/main/kotlin/studio/apps/evidence/clip
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
# Only the verification fixture uses P48.13 engine internals.
cp="$media:$targets/model:$targets/engine:$cp"
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -Xfriend-paths="$targets/engine" -d "$out/classes" \
    "$viewer/ClipViewerState.kt" "$root/apps/evidence/src" "$root/verification"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.evidence.ClipPinTest verification.ClipPinProofTest
