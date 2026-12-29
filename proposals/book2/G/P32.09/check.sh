#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
clock="$base/kernel/src/main/kotlin/studio/kernel/WallClock.kt"
sleeper="$base/engine/src/main/kotlin/studio/engine/director/Sleeper.kt"
[[ $(git hash-object "$clock") == 4a8ee1d33a4f11a1c89fb74fcefff1347de59f9b ]]
[[ $(git hash-object "$sleeper") == 378c5288677d5c017173231796fdd1c42e371016 ]]
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
bash host/prepare.sh "$base" "$out"
cp="$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$clock" "$sleeper" script/model/src/main/kotlin engine/src/main/kotlin \
    engine/src/test/kotlin "$out/Playback.kt" host/PlaybackWaitTest.kt -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.engine.AwaitViewTest studio.engine.director.PlaybackWaitTest
