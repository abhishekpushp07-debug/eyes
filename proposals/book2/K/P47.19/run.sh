#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jars directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
script="$root/tools/device/battery.sh"
/bin/sh -n "$script"
bash -n "$script"
/bin/sh "$script" --dry-run > "$out/plan.txt"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx250m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$root"/verification/*.kt
"${jvm[@]}" -Dbattery.script="$script" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore \
    studio.verification.BatteryPlanTest
