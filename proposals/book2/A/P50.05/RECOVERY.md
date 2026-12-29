# P50.05 · Second interruption before cleanup completes

Run two cases at each seeded half-download network drop from `HalfDownloadTest.points()`. Both stop a metered
transfer at 512 of 1,024 bytes, retire its callback and replace the owner. The cleanup client discards the
partial file and rescans. Its registration closes and a third owner takes over before receipt consumption.

- The first case checks that only the newest cleanup client consumes the original receipt once. Delayed callbacks
  cannot validate a new connection or change its metering. The fake stays idle and the file stays missing.
  A separate client must present a newer selection, predecessor completion and a fresh one-time approval.
  Old progress cannot enter the restarted transfer. Verification, rescan and consumption establish local readiness.
- The second leaves a prepared client change outstanding at the second interruption. Neither that ticket nor
  a reservation for the same file from another journal may settle the receipt. Cleanup cannot request live work.

## Reproduce

Run Bash from `proposals/book2/A/P50.05` with the existing matrix and delivery fixture at
`da5e836a6de4a1f942a1a4a6bec6941dd3f1afd7` plus this test. Set `J` to the absolute path of
`proposals/book2/J` at `71123d777dbe93d8e485b9b77470f26972cd9713`. The six production Kotlin sources
in P43.02, P43.08 and P43.09 match J30 and J32 byte for byte. Use JDK 21 and set `LIB` to the existing
compiler and test jars described in `DELIVERY.md`. Only the unchanged service probe has internal access.
The two JUnit runs separate the new cases from the existing cases.

```bash
set -eu
out=$(mktemp -d)
s=delivery/src/test/kotlin/studio
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
kc=(java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${kc[@]}" -classpath "$cp" "$J/P43.02/services/core/src/main/kotlin" \
  "$J/P43.08/services/core/src/main/kotlin" "$s/services" -d "$out/service.jar"
"${kc[@]}" -classpath "$cp" "$J/P43.09/platform/src/main/kotlin" -d "$out/platform.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$out/service.jar:$out/platform.jar"
"${kc[@]}" -classpath "$cp" src/test/kotlin/studio/app/InterruptionMatrix.kt "$s/app" \
  recovery/src/test/kotlin -d "$out/app.jar"
for test in DoubleInterruptionTest HalfDownloadTest; do
  java -cp "$out/app.jar:$cp" org.junit.runner.JUnitCore "studio.app.$test"
done
```

## Evidence limits

One serialized writer, a surviving in-memory journal and scripted transport callbacks are assumed. A missing
wake and false readiness test the service boundary only. Player navigation, real process death, durable files,
Android callbacks, input and arrival counts, all other interruptions and end hashes still need real checks.
Keep P50.02, P25.05, P13.16, P14.24 and P48.21 open, along with release, ownership, cadence, version and
selection checks. Preserve independent reviews, chapter holds, owner approval, CAST-01, LOG_ROW and 2D fallback.
