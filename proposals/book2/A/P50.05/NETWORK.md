# P50.05 · A dropped second file

Run the existing HALF_DOWNLOAD / NETWORK_DROP trials with fresh interrupted and uninterrupted installations.
The first file stays verified. Drop the callback link halfway through the second file at one of two bytes,
when the chapter is at 75%. A press during cleanup cannot spend mobile data on recovery. Require fresh
consent, reject a late callback from the first transfer, then withhold access even at full progress while the
reported generation points to a missing installation. Compare the two retained files byte for byte.

This exercises J's coordinator, disk receipts, policy, fake transfer, network callbacks, manifest verifier,
generation markers and D's access decision. The writer, available space, selection, inspector and two-byte
packs are synthetic. Only the core fixture accesses the internal fake. J's own regression fixture separately
compiles with the P43.06 source. No production store, media, reference hash, arrival, kill or screen proof.
These trials add no seeds. Keep P50.02, P25.05, P13.16, P14.24, P48.21 and all chapter and owner holds open.

Use Bash and JDK 21. Set absolute paths to an empty scratch OUT, existing compiler jars LIB, this directory A,
A's src/test/kotlin/studio/app/InterruptionMatrix.kt as MATRIX, J's proposals/book2/J as J
and D's P39.02/services/core/src/main/kotlin/studio/services/core/access as D. Inputs are from
A 8fe5d613e7518441319afdea3d0031b00c44f9c0, J 8a76215f05968fdf313b52e509b9d70c5aee4894
and D eac44bdea7d57d001d797c65632d449ec9229fac.

```bash
set -euo pipefail
mkdir -p "$OUT"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$OUT")
kc=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
base="$cp"
"${kc[@]}" -cp "$cp" -d "$OUT/core.jar" "$D"/{EpisodeAccess,AccessPolicy}.kt "$J"/P43.{02,07,08,14}/services/core/src/main
"${kc[@]}" -cp "$cp" -d "$OUT/platform.jar" "$J"/P43.{05,09,10}/platform/src/main
cp="$OUT/core.jar:$OUT/platform.jar:$cp"
"${kc[@]}" -cp "$cp" -d "$OUT/app.jar" "$J"/P43.16/app/src/main
cp="$OUT/app.jar:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$OUT/app.jar" -d "$OUT/regression.jar" \
  "$J"/P43.16/app/src/test "$J"/P43.06/services/play/src/main
"${jvm[@]}" -cp "$OUT/regression.jar:$cp" org.junit.runner.JUnitCore studio.app.DeliveryCoordinatorTest
"${kc[@]}" -cp "$OUT/core.jar:$base" -Xfriend-paths="$OUT/core.jar" -d "$OUT/fixture.jar" \
  "$A/network/services/core/src/test"
"${kc[@]}" -cp "$OUT/fixture.jar:$cp" -Xfriend-paths="$OUT/app.jar" -d "$OUT/test.jar" \
  "$MATRIX" "$A/network/app/src/test"
"${jvm[@]}" -cp "$OUT/test.jar:$OUT/fixture.jar:$cp" org.junit.runner.JUnitCore studio.app.NetworkDeliveryTest
```
