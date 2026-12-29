#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${D:?set D to D41 P39.02}" "${J:?set J to J50 proposals/book2/J}" "${JARS:?set JARS to existing jars}"
if [[ $# -gt 1 || ( $# == 1 && $1 != --replacement && $1 != --interrupted ) ]]; then
  echo "Usage: bash P45.21/check.sh [--replacement|--interrupted]" >&2
  exit 2
fi
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
vm=(-Xmx192m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:-UsePerfData)
java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-reflect -no-stdlib -Werror \
  -cp "$cp" "$D/services/core/src/main" "$J"/P43.0{2,7,8}/services/core/src/main \
  P45.{03,04,07,11,12}/services/core/src/main P45.0{8,9}/ui/hub/src/main \
  P45.10/app/src/main P45.17/app/src/test P45.19/fixtures P45.19/services/core/src/main \
  P45.21/services/core/src/test -d "$out/drill.jar"
run=(java "${vm[@]}" -Djava.io.tmpdir="$out" -cp "$out/drill.jar:$cp")
if [[ $# == 1 ]]; then
  method=offerReplacedBeforeDeferredLaunch
  if [[ $1 == --interrupted ]]; then method=interruptedAfterReplacementSettles; fi
  cat > "$out/Replacement.java" <<'JAVA'
import org.junit.runner.*;
import studio.services.core.PurchaseDrillTest;
class Replacement {
    public static void main(String[] args) {
        var result = new JUnitCore().run(Request.method(PurchaseDrillTest.class, args[0]));
        for (var failure : result.getFailures()) System.err.print(failure.getTrace());
        if (!result.wasSuccessful() || result.getRunCount() != 1) System.exit(1);
        System.out.println("OK (1 test) " + args[0]);
    }
}
JAVA
  "${run[@]}" "$out/Replacement.java" "$method"
else
  "${run[@]}" org.junit.runner.JUnitCore studio.app.PurchaseUiBoundaryTest studio.services.core.PurchaseDrillTest
fi
