#!/usr/bin/env bash
# Run at checkout root with the existing jars and pinned D input.
set -euo pipefail
h=proposals/book2/H
p=$h/P38.23
lib=${LIB:-lib}
call=${CALL_AUDIO:-pinned/proposals/book2/D/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt}
echo "66c23492e4b3e0a89f429a19d33801d64591259c223ff15f3e2680c760172349  $call" | sha256sum --check
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
cp="$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/kotlin-stdlib-2.5.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
compile=(java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*"
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
# Compile hub independently. Only the joint test fixture can access the media table.
"${compile[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$tmp/hub" "$p/ui/hub/src/debug"
"${compile[@]}" -classpath "$cp:$tmp/hub" -Xfriend-paths="$tmp/hub" -d "$tmp/tests" \
  "$p/ui/hub/src/testDebug" "$p/checks" "$h/P38.21/checks/"{Band,Focus}.kt "$h/P38.09/src/main" "$call"
java -cp "$tmp/hub:$tmp/tests:$cp" org.junit.runner.JUnitCore studio.ui.hub.{SoundDesk,SoundDeskMix}Test
