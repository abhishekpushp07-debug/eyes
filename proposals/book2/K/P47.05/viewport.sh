#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
decoder=${3:?H P36.17 SizedDecode.kt at cdd34c24}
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
verify d1a97409a1309c5fd66aa0d88ef2ba2d3726854b03e267b25dcf2963c08bbdea "$decoder"
verify 52505351318c192ed77c73275c7f56d11299fec9f12d6df216f5849c95b1a691 "$kernel"
verify ecc9fa37d1304a1db907d120f579f01f9a66b88071b0188ebc75db15eb949a24 \
    "$buckets/main/kotlin/studio/media/image/TierBuckets.kt"
verify 2c697b709223bdcffa7468323bff4f9b391038c4dc23ddd059a38dbc460d35dd \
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
