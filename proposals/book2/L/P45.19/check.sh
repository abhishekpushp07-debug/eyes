#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${JARS:?set JARS to existing Kotlin and test jars}" "${J:?set J to J49 proposals/book2/J}"
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData)
java "${vm[@]}" -Djava.io.tmpdir="$build" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-reflect -no-stdlib -Werror -cp "$cp" P45.{03,04,12}/services/core/src/main \
  P45.0{8,9}/ui/hub/src/main P45.10/app/src/main \
  P45.19/fixtures P45.19/services/core/src -d "$build/pay.jar"
java "${vm[@]}" -Djava.io.tmpdir="$build" -cp "$build/pay.jar:$cp" org.junit.runner.JUnitCore \
  studio.services.core.OutboundPayTest
awk -F'|' '/^\|/ && ++n>2 {gsub(/ /,"",$2);print $2}' "$J/P44.01/docs/book2/outbound.md" > "$build/j"
awk -F'|' '/^\|/ && ++n>2 {gsub(/ /,"",$2);print $2}' P45.01/docs/book2/outbound.md > "$build/l"
echo Purchase >> "$build/j"
diff -u "$build/j" "$build/l"
awk -F'[{}]' '/^enum class OutboundKind / {gsub(/ /,"",$2);gsub(/,/,"\n",$2);print $2}' \
  P45.19/services/core/src/main/kotlin/studio/services/core/outbound/OutboundPay.kt > "$build/kinds"
diff -u "$build/l" "$build/kinds"
