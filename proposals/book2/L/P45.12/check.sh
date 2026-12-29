#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${D:?set D to D35 P39.02}" "${J:?set J to J44 proposals/book2/J}" "${JARS:?set JARS to existing jars}"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
    java -Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:-UsePerfData \
      -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -cp "$cp" "$@"
}
compile "$D/services/core/src/main" "$J"/P43.0{2,7,8}/services/core/src/main \
  P45.{03,04,07,11}/services/core/src/main P45.12/services/core/src -d "$out/services.jar"
cp="$out/services.jar:$cp"
compile P45.10/app/src/main P45.12/app/src/test -d "$out/app.jar"
java -XX:-UsePerfData -Xmx96m -Djava.io.tmpdir="$out" -cp "$out/app.jar:$cp" org.junit.runner.JUnitCore \
  studio.services.core.RestorePurchasesTest studio.app.RestoreSessionTest
