#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to the existing Kotlin and coroutine jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -XX:-UsePerfData -Xmx192m -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:+UseSerialGC \
  -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -cp "$cp" \
  P45.03/services/core/src/main P45.04/services/core/src -d "$out/store.jar"
java -XX:-UsePerfData -cp "$out/store.jar:$cp" studio.services.core.FakeStoreTest
