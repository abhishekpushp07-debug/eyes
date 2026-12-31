#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
decoder=${3:?H P36.17 SizedDecode.kt at 8d50f3e9}
kernel=${4:?Technical reference Hash.kt at 5318a2bc}
buckets="$root/../P47.04/media/src"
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
verify f697d2b8dbb023da84e572568bc9c98e9b87522aa2a500852ee9b2499de18f9f \
    "$buckets/main/kotlin/studio/media/image/TierBuckets.kt"
verify 0821b46de93fc8786ada03e882c70155a1352320bf3c9862ebe966d88669a4fa \
    "$buckets/test/kotlin/studio/media/TierBucketsTest.kt"
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/Tier.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx210m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out/Tier.kt" "$kernel" "$decoder" "$root/platform/src" \
    "$buckets/main/kotlin/studio/media/image/TierBuckets.kt" "$buckets/test/kotlin/studio/media/TierBucketsTest.kt" \
    "$root/harness/ViewportPressureTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.platform.MemoryBudgetTest studio.media.TierBucketsTest ViewportPressureTest
