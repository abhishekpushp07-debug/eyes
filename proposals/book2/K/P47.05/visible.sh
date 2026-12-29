#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
h=${3:?H proposals directory}
texture=${4:?Pinned TextureChoice.kt}
extra=()
tests=()
if [[ -n ${5:-} ]]; then
    extra+=("$h/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt" "$5/src"
        "$root"/harness/{PairAllocation,PairPressure,ClosingViewer,ClosingPreload}Test.kt)
    tests+=(studio.apps.evidence.ObjectPairTest PairAllocationTest PairPressureTest ClosingViewerTest ClosingPreloadTest)
fi
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx260m -Djava.io.tmpdir="$out")
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out/DeviceTier.kt" "$root/platform/src" \
    "$texture" "$h"/P37.{04,17}/src "$h/P37.16/src/main" "$h/P37.17/checks" \
    "$root"/harness/{PreloadRefund,VisiblePin}Test.kt "${extra[@]}"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.platform.MemoryBudgetTest \
    studio.render.scene3d.{ObjectStates,StatePreload,PreloadPressure}Test PreloadRefundTest VisiblePinTest "${tests[@]}"
