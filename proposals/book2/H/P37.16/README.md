# Heat

P37.16 is an isolated JVM draft. Keep one serialized guard across viewer lifetimes. Feed monotonic milliseconds on every status or governor change, including while closed, and call `update` at gesture end. Close before opening a fresh host.

Supply `ThermalSignal` from the platform. Normal, light and moderate-or-worse match the P23.20 categories. If absent or unreadable the guard uses steps lost from the governor's tier ceiling. Zero is normal, one limits rendering and two or more select stills. Missing observation history cannot prove continuous cooling.

The synchronous host must avoid reentry and respect existing tier and memory limits. Apply the stricter of these and the requested ceilings. Set `liveAllowed` false for a stills-only open. Keep the nearest same-state still and its picks ready, and allow release of partial allocations. The guard defers changes during gestures and never restores live rendering before a fresh open after 60,000 cool milliseconds.

## Live memory

Set `Host.budget` to the host's inclusive byte limit, a current usage counter and an upper bound on additional bytes at the requested scale. Include the fallback still and any old buffers in usage. Include staging and replacement buffers that overlap in peak growth. Leave `budget` null only for a host that enforces its own limits, as the P37.21 pair fixture does.

The guard samples before opening or resizing. A missing, invalid or excessive reading skips the live call. A successful call must also leave usage within the quoted peak. A failed check selects the still and releases any attempted or existing renderer once. The host must still enforce the quote at allocation time. A later measurement cannot prevent a transient overrun.

Keep the same budget throughout an open viewer. Call `update` after memory changes as well as on thermal and gesture events. While live, the guard checks current usage against the inclusive limit. A resize already performs that check during admission. A later overrun or unreadable counter selects the still even if heat is unchanged. During a gesture this decision waits for lift and takes priority over a pending resize, even if usage recovers first. Only a fresh viewer retries, subject to its own budget and the existing thermal cooldown.

The JVM fixture holds 12 pixel bytes while allocating 8 replacement bytes. A 20-byte limit permits the resize. At 19 bytes, the guard waits for gesture end and switches directly to the still. This measures array payloads only. The platform must account for overhead and native memory.

If opening or resizing the renderer runs out of memory, the guard switches to the ready still and releases the renderer once. Both callbacks must complete without throwing or allocating new buffers. The viewer stays on stills until closed. A fresh viewer must still meet the current heat and memory limits.

Two JVM tests inject `OutOfMemoryError` from `Host.live` during initial acquisition and during a deferred resize at gesture end. They exercise fallback order and lifetime without exhausting the heap.

Three further tests cover growth to 20 then 21 bytes after opening, a transient overrun during a gesture, and missing, negative or throwing live counters. All three reproduced the missing fallback before the fix.

If reading the thermal signal throws `OutOfMemoryError`, the guard also treats this as memory pressure.
Opening skips live allocation. An existing viewer switches to the ready still immediately or at gesture end
and releases once. A fresh open clears the pressure decision and checks again. The governor still tracks
heat during the failed reading, so a fresh open cannot bypass the cool minute.

Three injected signal failures reproduced an escaping error on open, at rest and during a gesture.
A fourth test verifies that an unrelated `AssertionError` still propagates.

Forward the global memory owner's one-shot stills decision to `update` as `requestStills`
for the active viewer. A trim may already have removed the excess before this signal arrives.
At rest the guard shows the still and releases the renderer once. During a gesture it remembers
the decision through lift, even if later readings fit. This also applies to hosts that enforce
their own limits. For a new open, check admission again and set `liveAllowed` accordingly.

The class has 25 synthetic JVM tests. Ignoring `requestStills` leaves one viewer live after lift
and resizes a second viewer instead of releasing it. The separate P37.17 pressure fixture checks
the one-shot signal from an actual draft budget owner with an outstanding preload.

Android signal and lifecycle wiring, real governor and renderer integration, device heat and frame measurements remain open.

## Reproduce

From the repository root in Bash with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler, runtime and test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" proposals/book2/H/P37.16/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.ThermalGuardTest
```
