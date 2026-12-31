#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
decoder=${3:?H P36.17 SizedDecode.kt at 8d50f3e9}
kernel=${4:?Technical reference Hash.kt at 5318a2bc}
verify() {
    local sum
    sum=$(sha256sum < "$2")
    if [[ ${sum%% *} != "$1" ]]; then
        printf 'Unexpected input %s\n' "$2" >&2
        exit 2
    fi
}
verify aade71d12d43742bf4e44932a137c2aec442554d211f4f4a56ed5d0acaa9680f "$decoder"
verify 52505351318c192ed77c73275c7f56d11299fec9f12d6df216f5849c95b1a691 "$kernel"
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/media/src"
# P47.02 public enum only. The JVM runner never samples a device.
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/Tier.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx280m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out/Tier.kt" \
    "$kernel" "$decoder" \
    "$src/main/kotlin/studio/media/image/TierBuckets.kt" \
    "$src/test/kotlin/studio/media/TierBucketsTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.media.TierBucketsTest
