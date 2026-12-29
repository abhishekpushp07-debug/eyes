#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?Kotlin library directory}")
host=$(realpath "${2:?offline Android host directory}")
kernel=$(realpath "${3:?studio/kernel source directory}")
drafts=$(realpath "${4:-$(dirname "$0")/../..}")
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/photo-controls.XXXXXXXX")
out=$(realpath "$out")
trap 'rm -rf "$out"' EXIT
java=(java -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1
    -XX:-UsePerfData -Djava.io.tmpdir="$out")
cp=$(printf '%s:' "$host"/lib/*.jar "$host"/plain/*.jar)
plugin="$host/kotlinc/kotlin-compose-compiler-plugin-embeddable-2.5.0.jar"
"${java[@]}" -Xmx280m -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -Xplugin="$plugin" -classpath "${cp%:}" "$kernel"/{StoryTime,Problem,Outcome,SourceRef,Ids,Fold}.kt \
    "$drafts"/P26.10/src/main/kotlin "$drafts"/P32.01/{,android/}src/main/kotlin \
    ../fixture/{Item,LexKeys,Lexicon,Media,MessageTime,Origin,Query,Session,Viewer}.kt \
    ../apps/chat/src/main/kotlin src/main/kotlin src/test/kotlin -d "$out/test.jar"
"${java[@]}" -Xmx256m -Drobolectric.offline=true -Drobolectric.dependency.dir="$host/sdk" -Drobolectric.graphicsMode=NATIVE \
    -cp "$out/test.jar:${cp%:}" org.junit.runner.JUnitCore studio.apps.chat.media.PhotoControlsTest
