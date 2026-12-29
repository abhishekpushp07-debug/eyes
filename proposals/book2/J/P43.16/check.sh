#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing jars}
d=${D_SOURCES:?Set D_SOURCES to the pinned access sources}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$tmp")
kc=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$tmp/core.jar" "$d"/{EpisodeAccess,AccessPolicy}.kt ../P43.{02,07,08,14}/services/core/src/main
"${kc[@]}" -cp "$cp" -d "$tmp/platform.jar" ../P43.{05,09,10}/platform/src/main
cp="$tmp/core.jar:$tmp/platform.jar:$cp"
"${kc[@]}" -cp "$cp" -d "$tmp/app.jar" app/src/{main,test} ../P43.06/services/play/src/main
"${jvm[@]}" -cp "$tmp/app.jar:$cp" org.junit.runner.JUnitCore studio.app.DeliveryCoordinatorTest
