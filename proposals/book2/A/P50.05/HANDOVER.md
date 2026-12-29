# P50.05 · A fold between download and verification

Use the existing HALF_DOWNLOAD / FOLD cases. Two versions of one file both have generation 1.
Leave the earlier version pending. Fold at one of two bytes on the current version.
Let its original transfer finish while the host is absent. The replacement rejects a partial or
reordered binding and spends the press made before binding. It accepts the full list via bindPending.

Withdraw that writer after the local marker write and before transport verification. The marker
and retained copy are readable. Access still returns null and both original charges remain pending.
Even with an identical pending list the retired writer cannot acknowledge either version. A fresh
owner binds both rows, resolves the selected file using its marker, and separately verifies the
earlier version. Compare both histories with an uninterrupted control. Expect two starts, one per
version, two inspections, no redispatch and no foreground rotation until both verdicts settle.

The writer checks current owner and the complete ordered transport snapshot on each observation.
The authority change is injected on a single serialized writer. The transport survives. The only
operations under test are selection, download, binding and verification. Disposal remains on J47
with DISCARD.md and the earlier network case remains on J45 with NETWORK.md. No Android fold,
real process loss, store, title, player input, arrival, new seed or route reference is established.
Keep P50.02, P25.05, P13.16, P14.24, P48.21, chapter and owner holds open.

## Reproduce

Use JDK 21 and Bash. Set OUT to empty scratch, LIB to the existing Kotlin 2.5.0 compiler jars,
A to this directory and MATRIX to its src/test/kotlin/studio/app/InterruptionMatrix.kt
from A aff5294580ebe41201d51452aa545840fe47c094. Set J to proposals/book2/J at
4d3408c2eec30306c830296ae7e103e34c655342 and D to
proposals/book2/D/P39.02/services/core/src/main/kotlin/studio/services/core/access at
f426fadc2f2246fdc37a2b205c55025f14fea87d. Compile internal transport policy in tests only.

```bash
set -euo pipefail
mkdir -p "$OUT"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$OUT")
kc=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$OUT/core.jar" "$D"/{EpisodeAccess,AccessPolicy}.kt "$J"/P43.{02,07,08,14}/services/core/src/main
"${kc[@]}" -cp "$cp" -d "$OUT/platform.jar" "$J"/P43.{05,09,10}/platform/src/main
cp="$OUT/core.jar:$OUT/platform.jar:$cp"
"${kc[@]}" -cp "$cp" -d "$OUT/app.jar" "$J"/P43.16/app/src/main
cp="$OUT/app.jar:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$OUT/app.jar" -d "$OUT/regression.jar" \
  "$J"/P43.16/app/src/test "$J"/P43.06/services/play/src/{main,test}
for suite in studio.app.DeliveryCoordinatorTest studio.services.play.PlayAssetDeliveryTest; do
  echo "$suite"
  "${jvm[@]}" -cp "$OUT/regression.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
"${kc[@]}" -cp "$cp" -Xfriend-paths="$OUT/app.jar" -d "$OUT/test.jar" \
  "$MATRIX" "$A/handover/app/src/test" "$J"/P43.06/services/play/src/main
echo studio.app.FoldedVerificationTest
"${jvm[@]}" -cp "$OUT/test.jar:$cp" org.junit.runner.JUnitCore studio.app.FoldedVerificationTest
```
