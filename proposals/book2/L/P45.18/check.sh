#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to existing Kotlin 2.5.0 jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData)
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" P45.0{3,4}/services/core/src/main P45.18/{services/core/src,build-logic,fixtures} -d "$out/price.jar"
java "${vm[@]}" -cp "$out/price.jar:$cp" NoPricesTest P45.18
java "${vm[@]}" -cp "$out/price.jar:$cp" studio.services.core.PriceRuleTest
