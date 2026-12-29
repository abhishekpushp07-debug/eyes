#!/usr/bin/env bash
# Run at the checkout root. The README lists the local toolchain and D source.
set -euo pipefail
h=proposals/book2/H
p=$h/P38.21
lib=${LIB:-$PWD/lib}
call=${CALL_AUDIO:-pinned/proposals/book2/D/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt}
echo "66c23492e4b3e0a89f429a19d33801d64591259c223ff15f3e2680c760172349  $call" | sha256sum --check
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
# Read the proposal's data class without serialization-only imports and annotations.
sed -n '/^package /p; /^import studio.kernel.AssetId$/p; /^public data class SpokenMarks(/,$p' \
  "$h/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt" > "$tmp/SpokenMarks.kt"
cp="$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/kotlin-stdlib-2.5.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$tmp/out" \
  "$p/checks" "$tmp/SpokenMarks.kt" "$call" "$h/P38.09/src/main" "$h/P38.13/src/main" "$p/src/test/kotlin"
java -cp "$tmp/out:$cp" org.junit.runner.JUnitCore studio.media.AudioTimelineGoldenTest
