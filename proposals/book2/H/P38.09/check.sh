#!/usr/bin/env bash
# Run from the checkout root. See docs/book2/mix.md for pinned inputs.
set -euo pipefail
lib=${LIB:-lib}
ref=${REF:-ref}
call=${CALL_AUDIO:-proposals/book2/D/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt}
echo "66c23492e4b3e0a89f429a19d33801d64591259c223ff15f3e2680c760172349  $call" | sha256sum --check
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
# Compile the actual band declaration without the Android Compose state holder.
sed -n '/^package /p; /^public enum class Band /p' "$ref/TensionState.kt" > "$tmp/Band.kt"
cp="$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/kotlin-stdlib-2.5.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$tmp/out" \
    "$ref"/{Bus,FocusPolicy,BedPlayer}.kt "$tmp/Band.kt" "$call" proposals/book2/H/P38.09/src
java -cp "$tmp/out:$cp" org.junit.runner.JUnitCore studio.media.MixTableTest
