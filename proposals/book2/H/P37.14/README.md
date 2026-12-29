# Two objects under one light

P37.14 is an isolated JVM draft. Feed the same longest-side span in pixels to frames and pick. The first frame is upper. Use the declared spans to draw at one scale and hit-test the supplied frame before a Mid swap. Stills are ranked by angular distance in the requested state, then stable ID.

## Viewer contract

Give one serialized session a single lazy `Viewer` for both sides. The host supplies a measured `Usage` before each visible refresh, after opening either slot and after releasing a slot. Exclude unrelated pre-pair memory. Charge stills and the rig once in `shared` and report each live slot's exclusive positive bytes separately. Empty slots report zero. Each side's `liveBytes` is a preflight estimate. A still-only side leaves it null.

The strict decimal ceiling is **109,999,999 added bytes**, replacing H27's provisional MiB interpretation of 110 MB. The host must bound peak growth including staging by the allowance passed to `open` or reject the request. Measured retained bytes govern the next admission. A Mid swap releases and verifies the old slot before acquiring the next. A failed or partial open, stale release, missing measurement or budget breach retires the entire rig. `useStills()` handles loss or trim and keeps poses and picks available. `close()` ends the session. The viewer's close must release partial allocations without throwing. Host calls are synchronous and must not reenter the session.

Seventeen synthetic tests cover the original camera, tier, scale and picking cases plus open, reuse, swap, trim, partial failure, stale release, retained growth, malformed-peer isolation, displayed-frame picks and teardown. With 65,000,000 and 40,000,000 live bytes the two views fit at 4,999,999 shared bytes. At 5,000,000 the second admission is refused or an already over-budget pair drops to stills. Fake counters exercise policy only. Detecting a post-open breach cannot undo a transient peak.

Book 1 compare binding, real renderer and memory counters, device checks and the linked and Mid SHOT checks remain open. P37.13 supplies the temporary P37.02 ViewPose declaration. Omit that fixture with the shared API.

## Reproduce

Run from the repository root with JDK 21 and LIB pointing to the Kotlin 2.5.0 embeddable compiler, its runtime and the test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
src=proposals/book2/H/P37.14/src
pose=proposals/book2/H/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -classpath "$cp" -d "$out" "$src" "$pose"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectPairTest
```
