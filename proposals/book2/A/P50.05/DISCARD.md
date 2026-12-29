# P50.05 · An installation discarded while the shell is away

Use the existing HALF_DOWNLOAD / KILL coordinates. At two of four bytes the first file is verified.
The surviving transport installs the second file while the shell is absent, then pins its disposal.
Reject the snapshot taken between those events. Throw on the first removal scan, replace the shell again
and demand a new local receipt bound to the same original transfer and time. A still-present tree blocks
settlement. Check the retry just before and at the one-second limit, stale approvals and the retired
terminal, then compare both retained files to a control with the same disposal and no replacements.

This is a synthetic JVM shell handover. It uses J's coordinator, transport policy, receipts and storage
with D's access decision. The writer, approvals, monotonic time, room, link, catalogue and packs are fixtures.
No process kill, store callback, device, film, new seed, story input, arrival or route hash is proved.
Keep P50.02, P25.05, P13.16, P14.24, P48.21 and the chapter and owner holds open. Keep J45 evidence separate.

Use JDK 21 and Bash. Set OUT to empty scratch, LIB to the existing compiler jars, A to this directory,
MATRIX to its src/test/kotlin/studio/app/InterruptionMatrix.kt, J to proposals/book2/J and D to
P39.02/services/core/src/main/kotlin/studio/services/core/access under proposals/book2/D.
Use A c43bcc6a5e449b808751de171f94c22f29d2cd44, J 2c30e8fa84923fa1df4bcebaa81dfe21e4666f43
and D ac9c73d4e4b0905b0a1273293ad15794978be931. As in J's tests, compile the internal Play draft
beside each fixture. The app has no Play dependency.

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
  "$MATRIX" "$A/discard/app/src/test" "$J"/P43.06/services/play/src/main
"${jvm[@]}" -cp "$OUT/test.jar:$cp" org.junit.runner.JUnitCore studio.app.InstalledDiscardTest
```
