#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
decoder=${3:?Pass the H P36.17 SizedDecode.kt path}
expected=35e167e25b7d4db5b3cee1a076e4d1d6abca384a1a7022667e8ae68d75c80fef
actual=$(sha256sum < "$decoder")
if [[ ${actual%% *} != "$expected" ]]; then
    echo 'Expected H P36.17 SizedDecode.kt at 856d8137.' >&2
    exit 2
fi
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
    "$decoder" \
    "$src/main/kotlin/studio/media/image/TierBuckets.kt" \
    "$src/test/kotlin/studio/media/TierBucketsTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.media.TierBucketsTest
