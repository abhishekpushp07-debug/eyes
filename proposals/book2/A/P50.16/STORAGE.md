# P50.16 · Local beta storage

Use one serial writer off the UI thread. Supply the trusted beta flag and an existing, dedicated app-private directory excluded from backup and sync. Isolate profiles and recording sessions by directory. Reserve the names below for this store. Keep the directory and its ancestors stable and trusted. Use the same six methods as PlaytestLogII. Only completed elapsed times and trusted nonnegative event codes belong here. Never pass names, identifiers, raw records or story lines. Numeric provenance still needs host verification.

Open with `PlaytestStore.open(isBeta, directory)`. Null means unavailable. A second writer cannot use the same directory while the first holds playtest.lock. Close the writer on departure or profile change. Closing retires its handle and keeps the committed file for a fresh beta open. Use `PlaytestStore.erase(isBeta, directory)` only on an explicit local reset while closed. The empty lock file remains. Clean up any independent exports separately.

Each accepted event rewrites the snapshot in O(n) time and space, capped at 4,096 events. The private playtest.bin contains a big-endian version 1, CRC32 and the canonical UTF-8 numeric log. CRC32 detects accidental damage only. Writes force playtest.pending before an atomic same-directory replacement. The next open discards that temporary file. A bad version, checksum, size, row or malformed encoding blocks recovery. Invalid events and overflow retire the handle and attempt to commit an invalid marker. Reset explicitly after such a failure.

A write failure also retires the handle. Stop recording and flag the gap. Reopening restores only the last committed snapshot. It may predate a rejected event or failed write, even a failed invalid marker. Never infer a complete day or automatically replay the last event. An abrupt process exit and a lost write acknowledgement can leave a committed event. This proposal has no stable event IDs, retry deduplication, directory sync or power-loss guarantee.

Export to a separate private temporary directory only after an explicit request. No export occurs on open, record, snapshot, close or reset. Changes invalidate prior feedback consent. Retire the old form and supply a fresh revision before presenting any new snapshot. No route, consent or survey data is restored.

## Reproduce

From this proposal at P50.16 with sibling P50.17, set LIB to the absolute path of the existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3 jars. Use JDK 21 on a local filesystem supporting locks, symbolic links and atomic moves.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" ../P50.17/src -d build/hub.jar
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "build/hub.jar:$CP" src storage/src -d build/app.jar
java -cp "build/app.jar:build/hub.jar:$CP" org.junit.runner.JUnitCore \
  studio.app.PlaytestStoreTest studio.app.PlaytestLogIITest studio.ui.hub.BetaFeedbackTest
```

## Open evidence

Only synthetic JVM inputs. One test starts a separate JVM that exits without an application close callback. This exercises process recovery on the host. At b5af3568 the version catalogue lists Android minSdk 26. Verify java.nio.file behavior, lock and rename support, variant wiring, private directory selection, backup exclusion and I/O cost on device. The existing hub dependency remains conditional on the full app. Keep the solo variant independent. An isolated class-reference scan cannot establish zero sends through the outbound gate.

Retain P50.14, P25.20, P35.25, P40.25 and P50.16 before P50.17. Keep Book 1 GO, P26.01, chapter reviews, CAST-01, LOG_ROW, 2D fallback and all owner holds. The six-page sheet, physical playtest, decision and date remain pending. No signing, integration or release evidence.
