# P46.13 · Why the app last stopped

Synthetic JVM draft. From the archive root on JDK 21 with JARS set to the directory
of existing Kotlin 2.5.0 jars, run

```sh
set -e
mkdir -p build/l3
stdlib="$JARS/kotlin-stdlib-2.5.0.jar"
java -Djava.io.tmpdir="$PWD/build/l3" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$stdlib" proposals/book2/L/P46.13/platform/src -d build/l3/exit.jar
java -cp "build/l3/exit.jar:$stdlib" studio.platform.ExitReasonsTest
```

Use the interval after the previous read through this read, inclusive of the upper bound.
An empty history suppresses fallback. Null means the system lacks history support and the
caller may supply the local guard crash time. Keep a failed read retryable without advancing
the cursor. Only the UTC epoch day reaches the records. User closures and updates count
separately. Only ANRs retain frames, at most eight Java method names from the main thread
within a 65,536-character trace prefix. Bound input before decoding in the platform adapter.

Keep readExits local and independent of consent. For a local Diagnostics selection only,
capture the exact P46.02 Diagnostics grant and a trusted millisecond cutoff after grant
or deletion in DiagnosticsWindow. Exclude the cutoff itself, including guard crashes.
Never reconstruct the cutoff from a day. Without reliable continuity, skip selection.
On the single writer, return the live grant or null and the live window or null.
Retire the window before deletion, withdrawal or profile changes. Keep it null while
blocked. Install a fresh window after recovery even when the same grant survives.
A null read discards the selection. Consume immediately and never replay these
records as new incidents. The 15 checks cover retirement before and during reads,
both history sources, cursor precedence, rollback and an invalid cutoff.

StopReason is a synthetic normalization. The exact marker "per-app memory limit exceeded"
is a fixture for the description-only path on LowMemory and Other. Real reason mapping,
description variants, trace access and platform limits still need verification. These local
records have not passed P46.14 scrubbing and must never be sent directly.

P46.01 and P13.15 remain open, as do the Android adapter, real guard and startup wiring,
durable read cursor, late-arriving entries and clock changes, and the required Robolectric
shadow-history check. No permissions or network.
