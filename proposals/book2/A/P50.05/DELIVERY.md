# P50.05 · Network loss halfway through a transfer

Two tests run at each of the three half-download network-loss points selected by the existing interruption matrix. Both observe 512 of 1,024 bytes through the actual J30 fake port and check that verification fails at the midpoint.

- Loss on an unmetered connection withdraws the attempt. Retired callbacks cannot change the replacement's metered link. No work starts during cleanup.
- Replacing the app owner over the surviving service journal invalidates its client and one-time mobile approval. Drain the original receipt, install a fresh client, reject a repeated epoch and require predecessor completion. Neither a closed registration nor an old connection token can validate the new link.

Both traces check exact stop, discard, rescan and single consumption. The cancelled file returns to missing. A fresh permitted attempt starts from pending and rejects an old progress event. A full byte count still needs explicit verification, rescan and consumption before local readiness.

## Reproduce

Use Bash, JDK 21 and the existing Kotlin 2.5.0 compiler jars, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest Core 1.3 in `LIB`. Run from this P50.05 directory. Set `J` to the absolute path to `proposals/book2/J` at `80a3e41b5cd627fdffd6b22f6280d6cf494edea3`. The existing `src/test/kotlin/studio/app/InterruptionMatrix.kt` is the unchanged A input from `1cf92e9a907fb828cc7dd5709eec35ccd75275c8`.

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
"${kc[@]}" -classpath "$cp" src/test/kotlin/studio/app/InterruptionMatrix.kt "$s/app" -d "$out/app.jar"
java -cp "$out/app.jar:$cp" org.junit.runner.JUnitCore studio.app.HalfDownloadTest
```

The service test fixture alone compiles with J's internal fake and journal. The app and platform compile separately without friend access. The probe scripts events and reads observations. It supplies no selection, consent or recovery policy. Keep this source set separate from the original standalone matrix.

## Still open

One serialized writer and a surviving in-memory journal are assumed. These six JVM cases do not measure process death, a durable restore, network registration on Android, real files, or player state. A local ready result cannot authorize play. Recheck release, ownership, cadence, chapter, version and current selection. P50.02, P25.05, P13.16, P14.24 and P48.21 remain prerequisites. The full interruption run, player input and arrival counts, route hashes and device evidence remain open.
