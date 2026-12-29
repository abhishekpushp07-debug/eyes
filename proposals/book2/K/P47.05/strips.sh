#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
src="$root/platform/src"
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx300m -Djava.io.tmpdir="$out")
printf '%s\n' 'package studio.platform.device' \
    'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$out/DeviceTier.kt"
sources=("$out/DeviceTier.kt" "$src" "${3:?P37.13 directory}/src/main/kotlin" "$root/harness/StripTest.kt")
tests=(studio.platform.MemoryBudgetTest StripTest)
if [[ -n ${4:-} ]]; then
    clip="$4/P48.03/media/video/src/main/kotlin/studio/media/video"
    lease="$4/P48.04/media/video/src"
    printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
    printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
    sources+=("$out/Surface.kt" "$out/AssetId.kt" "$clip"/{api,fake}/*.kt "$lease"/main/kotlin
        "$lease/test/kotlin/studio/media/video/DecoderLeaseTest.kt" "$root/harness/SharedPicturesTest.kt")
    tests+=(SharedPicturesTest studio.media.video.DecoderLeaseTest)
fi
if [[ -n ${5:-} ]]; then
    viewer="$5/src/main/kotlin/studio/apps/evidence/object/ObjectPair.kt"
    # H P37.21 observes array requests before the loader runs. Instrument only the scratch copy.
    awk '
        /private fun allocate\(bytes: Long\): ByteArray\? = try \{/ {
            print "        lateinit var beforeAllocate: (Long, Long) -> Unit"
            hooks++
        }
        /^[[:space:]]*ByteArray\(bytes.toInt\(\)\)$/ {
            print "            beforeAllocate(bytes, reserved)"
            sites++
        }
        { print }
        END { if (hooks != 1 || sites != 1) { print "Unexpected viewer allocation path" > "/dev/stderr"; exit 1 } }
    ' "$viewer" > "$out/ObjectPair.kt"
    sources+=("$out/ObjectPair.kt" "$root/harness/PairAllocationTest.kt")
    tests+=(PairAllocationTest)
fi
"${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$jars" -d "$out/classes" "${sources[@]}"
"${jvm[@]}" -cp "$out/classes:$jars" org.junit.runner.JUnitCore "${tests[@]}"
