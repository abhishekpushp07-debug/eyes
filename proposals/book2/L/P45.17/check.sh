#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${D:?set D to D45 P39.02}" "${J:?set J to J54 proposals/book2/J}" "${JARS:?set JARS to existing jars}"
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData "-Djava.io.tmpdir=$build")
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" "$D/services/core/src/main" "$J"/P43.0{2,7,8}/services/core/src/main \
  P45.{03,04,07,11,12}/services/core/src/main P45.0{8,9}/ui/hub/src/main \
  P45.10/app/src/main P45.17/app/src/test -d "$build/boundary.jar"
java "${vm[@]}" -cp "$build/boundary.jar:$cp" org.junit.runner.JUnitCore \
  studio.app.PurchaseUiBoundaryTest
