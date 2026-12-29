#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
kernel=$(realpath "${2:?kernel source directory}")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
jvm=(java -Xmx300m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Djava.io.tmpdir="$out")
compile=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
cp="$lib/kotlin-stdlib-2.5.0.jar"
"${compile[@]}" -classpath "$cp" "$kernel"/{Ids,StoryTime,SourceRef,Problem,Outcome}.kt fixture -d "$out/fixture.jar"
cp="$out/fixture.jar:$cp"
"${compile[@]}" -classpath "$cp" engine/src/main/kotlin -d "$out/engine.jar"
cp="$out/engine.jar:$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
cp="$cp:$lib/kotlin-test-2.5.0.jar:$lib/kotlin-test-junit-2.5.0.jar"
"${compile[@]}" -classpath "$cp" ui/phone/src/main/kotlin ui/phone/src/test/kotlin -d "$out/phone.jar"
"${jvm[@]}" -cp "$out/phone.jar:$cp" org.junit.runner.JUnitCore studio.ui.phone.AppInfoPageTest
