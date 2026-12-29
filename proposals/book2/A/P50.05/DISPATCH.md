# P50.05 · A metered download interrupted at half

Reuse the three HALF_DOWNLOAD network drops at seed 5005 (episodes 2, 4 and 5).
A22 used a core transfer probe. These checks exercise the app's P43.16 coordinator,
P43.09 callbacks and the disk-backed dispatch and installation receipts. Each trial
compares retained bytes with an uninterrupted control in a separate temporary directory.

Drop the link after one of two bytes. Drain exactly the accepted attempt and delete the
partial file. Reopen the dispatch journal, replay a consumed press, withhold permission
and displace a press with an identical selection. Only the current approved request can
restart. It transfers both bytes from the beginning. Reaching
100% cannot unlock access. Verify the manifest and installed generation exactly once,
then reopen the installation and read the retained bytes.

## Reproduce

Run Bash under proposals/book2/A/P50.05 at 652dcd56403188e17d0e11ca3b126796e30c3fb0
with this addition. Set J to proposals/book2/J at 0e3e089d964ee528d8e0294f3ecd77f8d3d278d3
and D to the P39.02 access sources pinned by J P43.15. Use JDK 21 and set LIB to the
existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest Core 1.3 jars.

```bash
set -eu
out=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
j=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx384m -Djava.io.tmpdir="$out")
kc=("${j[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${kc[@]}" -cp "$cp" -d "$out/core" "$D"/{EpisodeAccess,AccessPolicy}.kt "$J"/P43.{02,07,08,14}/services/core/src/main
"${kc[@]}" -cp "$cp" -d "$out/platform" "$J"/P43.{05,09,10}/platform/src/main
cp="$out/core:$out/platform:$cp"
"${kc[@]}" -cp "$cp" -d "$out/app" "$J"/P43.16/app/src/{main,test} \
  src/test/kotlin/studio/app/InterruptionMatrix.kt dispatch/src/test
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.DispatchInterruptionTest
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.DeliveryCoordinatorTest
```

Synthetic transport, memory-only attempt identity, simulated link and shell replacement,
two-byte payload and test inspector. No real process death, transport durability, Android
or store claim. No engine arrivals, route hashes, new seeded points, full matrix or mini proof.
Keep P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW, level-zero 2D fallback,
independent review, chapter holds and owner gates open.
