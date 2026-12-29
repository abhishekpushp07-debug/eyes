# P50.05 · Cold return at half a download

Use J51 for this adapter only. DISCARD.md (J47) and HANDOVER.md (J48) retain their own source pins.
The existing HALF_DOWNLOAD / KILL rows select episodes 2, 4 and 5. Each runs two JVM cases.

1. Leave version 1 pending. Finish version 2 off shell, reject partial and reversed bindings and replace
   the storage owner after writing the marker. The same transport writer still owes both verdicts.
   Withhold the generation, then restore it and lose settlement publication after exact confirmation.
   A cold reader cannot infer settlement from the marker or the remaining row. Supply a separate positive
   confirmation. A later physical generation requires its own evidence. Check the inspection order and
   require another press to fetch the extra file.
2. While version 2 is half downloaded, pin the discard of version 1. Rebind inside the removal scan as
   mobile consent is withdrawn. Withhold the result, keep the charge and queue one stop for the exact
   replacement. Replace the shell before delivering that stop. Reject the wrong client, old terminal,
   occupied scan, changed terminal time, duplicate stop and stale approval. Only a new press starts try 2.

ReceiptHandover runs on one serialized writer. Each reopen replaces the shell client, selection, dispatch
reader and settlement reader. Each request builds fresh pack readers. The policy, local marker and receipt
files, access decision and transport reservations use the pinned proposals. The synthetic transport,
physical inventory, delayed stop queue and independent positive confirmations survive in the harness.
The two-byte units and inspector are fixtures. Real process loss, production recovery, Find, Android,
elapsed time, campaign, player inputs, arrivals and route hashes remain untested. P50.02, P25.05, P13.16,
P14.24, P48.21 and all chapter and owner gates stay open.

## Reproduce

1. Use JDK 21 and Bash. Set OUT to an empty scratch directory and LIB to the existing Kotlin 2.5.0,
   coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars.
2. Set A to this P50.05 directory and MATRIX to its src/test/kotlin/studio/app/InterruptionMatrix.kt
   from A 9a74568b2ff23e0d03d9e7d64e466b295913540a. Set J to proposals/book2/J at
   09916a239eb69bc3b414071b17ebcccf212d1098. Set D to
   proposals/book2/D/P39.02/services/core/src/main/kotlin/studio/services/core/access at
   0c34d772b8791ee53c3a9b6959d7aebf8ed0ff95. Use absolute paths.
3. Run the following. Expect 68 upstream checks (48 coordinator, 20 transport), then 6 adapter checks.
   Keep the internal Play source in tests only.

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
"${jvm[@]}" -cp "$OUT/regression.jar:$cp" org.junit.runner.JUnitCore studio.app.DeliveryCoordinatorTest \
  studio.services.play.PlayAssetDeliveryTest
"${kc[@]}" -cp "$cp" -Xfriend-paths="$OUT/app.jar" -d "$OUT/test.jar" \
  "$MATRIX" "$A/receipts/app/src/test" "$J"/P43.06/services/play/src/main
"${jvm[@]}" -cp "$OUT/test.jar:$cp" org.junit.runner.JUnitCore studio.app.ColdReceiptTest
```
