#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
kernel=$(realpath "${2:?studio/kernel source directory}")
details=$(realpath "${3:?P26.10 draft directory}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$kernel"/{StoryTime,Problem,Outcome,SourceRef,Ids,Fold}.kt \
    "$details/src/main/kotlin" fixture apps/chat/src/main/kotlin apps/chat/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.PhotoTimesTest studio.apps.chat.PhotoTimesShotsTest studio.apps.chat.media.ShutterTimesTest
