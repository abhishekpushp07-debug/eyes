#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing jar directory}
d=${D_SOURCES:?Point D_SOURCES to the four D sources by basename}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
# Semantics and presenter share the same draft hub module.
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
    -jvm-target 17 -classpath "$cp" -d "$work/classes" "$d"/{AccessPolicy,EpisodeAccess,LiveChoice,WaitingRow}.kt \
    ../P43.0{2,7}/services/core/src/main/kotlin ../P43.11/ui/hub/src/main/kotlin ui/hub/src/{main,test}/kotlin
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.ui.hub.DeliveryA11yTest
