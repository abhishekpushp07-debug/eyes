#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to existing Kotlin and JUnit jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
  java -XX:-UsePerfData -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx256m -cp "$JARS/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P46.04/fixtures P46.{02,04,05,06,20}/services/core/src/main -d "$out/core.jar"
cp="$out/core.jar:$cp"
compile P46.03/ui/hub/src/main P46.21/ui/hub/src/main -d "$out/ui.jar"
cp="$out/ui.jar:$cp"
compile P46.08/services/net/src/main P46.21/ui/hub/src/test -d "$out/test.jar"
java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.ui.hub.PrivacySectionTest
