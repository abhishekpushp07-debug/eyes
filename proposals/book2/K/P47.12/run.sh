#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass a directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
# Pure projections of P47.02, P37.16 and the legacy UI labels for P23.20.
cat > "$out/Signals.kt" <<'KOTLIN'
package studio.platform.device
public enum class DeviceTier { Lite, Floor, Mid, Reference }
public fun DeviceTier.effectsTier(batterySaver: Boolean): DeviceTier {
    if (!batterySaver) return this
    return when (this) {
        DeviceTier.Lite -> DeviceTier.Lite
        DeviceTier.Floor -> DeviceTier.Lite
        DeviceTier.Mid -> DeviceTier.Floor
        DeviceTier.Reference -> DeviceTier.Mid
    }
}
public fun interface ThermalSignal {
    public enum class Level { NORMAL, LIGHT, THROTTLED }
    public fun current(): Level?
}
KOTLIN
printf '%s\n' 'package studio.ui.kit.effects' \
    'public enum class DeviceTier { LOW, STANDARD, HIGH }' > "$out/UiTier.kt"
src="$root/render/fx/src"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "${jars%:}" -d "$out/classes" "$out/Signals.kt" "$out/UiTier.kt" \
    "${3:?Pass the Book 1 Governor.kt path}" \
    "$root/../P47.05/platform/src/main/kotlin/studio/platform/memory/Pool.kt" \
    "$src/main/kotlin/studio/render/fx/governor/GovernorV2.kt" \
    "$src/test/kotlin/studio/render/fx/GovernorV2Test.kt"
"${jvm[@]}" -cp "$out/classes:${jars%:}" org.junit.runner.JUnitCore studio.render.fx.GovernorV2Test
