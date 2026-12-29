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
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-reflect -no-stdlib -jvm-target 17 -classpath "$jars" -d "$out/classes" \
    benchmark/src/androidTest/kotlin/studio/benchmark/BaselineProfileBook2.kt verification/ProfilePlanTest.kt
"${jvm[@]}" -cp "$out/classes:$jars" org.junit.runner.JUnitCore studio.benchmark.ProfilePlanTest
export PROFILE_PLAN_CLASSPATH="$out/classes:$lib/kotlin-stdlib-2.5.0.jar"
script=tools/device/profiles.sh
bash -n "$script"
bash "$script" --dry-run > "$out/plan.txt"
grep -Fxq 'Startup HUB_WITH_SERVICES' "$out/plan.txt"
[[ $(grep -c '^Startup ' "$out/plan.txt") == 1 ]]
[[ $(grep -c '^Baseline ' "$out/plan.txt") == 25 ]]
for mode in WITH WITHOUT; do
    [[ $(grep -c "^$mode profileColdMs " "$out/plan.txt") == 10 ]]
    [[ $(grep -c "^$mode profileFirstOpenMs " "$out/plan.txt") == 24 ]]
done
reject() {
    local status=0
    bash "$script" "$@" > "$out/rejected.txt" 2>&1 || status=$?
    [[ $status == 2 ]]
    grep -Fxq 'usage: profiles.sh --dry-run' "$out/rejected.txt"
}
reject
reject --live
reject --dry-run extra
