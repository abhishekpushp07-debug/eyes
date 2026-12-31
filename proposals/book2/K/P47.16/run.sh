#!/usr/bin/env bash
set -euo pipefail
lib=$(cd "${1:?existing compiler and test jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
cd "$(dirname "$0")"
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
memory=../P47.05/platform/src/main/kotlin/studio/platform/memory
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "$jars" -d "$out/classes" \
    benchmark/src/androidTest/kotlin/studio/benchmark/StressBenchmark.kt \
    "$out/DeviceTier.kt" "$memory"/{Pool,MemoryBudget}.kt \
    ../P47.10/apps/files/src/main/kotlin/studio/apps/files/doc/PageBudget.kt \
    ../P47.15/tools/stress/StressWorkload.kt \
    verification/StressBenchmarkTest.kt verification/PairedStress.kt
"${jvm[@]}" -cp "$out/classes:$jars" org.junit.runner.JUnitCore studio.benchmark.StressBenchmarkTest
export STRESS_PLAN_CLASSPATH="$out/classes:$lib/kotlin-stdlib-2.5.0.jar"
script=tools/device/bench-stress.sh
bash -n "$script"
bash "$script" --dry-run > "$out/plan.txt"
reject() {
    local status=0
    bash "$script" "$@" > "$out/rejected.txt" 2>&1 || status=$?
    [[ $status == 2 ]]
    grep -Fxq 'usage: bench-stress.sh --dry-run' "$out/rejected.txt"
}
reject
reject --live
reject --dry-run extra
grep -Fxq 'Lite lighter chatP95LimitNs=16600000' "$out/plan.txt"
grep -Fxq 'Mid standard chatP95LimitNs=unscored' "$out/plan.txt"
[[ $(grep -c '^stress' "$out/plan.txt") == 6 ]]

"${jvm[@]}" -cp "$out/classes:$jars" studio.benchmark.PairedStressKt > "$out/paired.txt"
device="$PWD/../P47.22/tools/device"
PYTHONPATH="$device:$device/tests" python3 -B verification/test_paired_stress.py "$out/paired.txt" -v
