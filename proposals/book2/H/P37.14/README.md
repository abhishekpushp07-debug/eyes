# Two objects under one light

P37.14 is an isolated JVM draft. Feed the same longest-side span in pixels to frames and pick. The first frame is upper. Use the declared spans to draw at one scale and hit-test the supplied frame before a Mid swap. Stills are ranked by angular distance in the requested state, then stable ID.

## Viewer contract

Give one serialized session a single lazy `Viewer` for both sides. The host supplies a measured `Usage` before each visible refresh, after opening either slot and after releasing a slot. Exclude unrelated pre-pair memory. Charge stills and the rig once in `shared` and report each live slot's exclusive positive bytes separately. Empty slots report zero. Each side's `liveBytes` is a preflight estimate. A still-only side leaves it null.

The strict decimal ceiling is **109,999,999 added bytes**. Before allocating, the host must supply `peakGrowth(side, asset)` for the current rig. Include every increase in retained bytes, including new shared allocations, and the maximum overlapping temporary bytes for opening that slot. Unknown, malformed or oversized bounds skip admission. A Mid swap checks feasibility first, releases and verifies the old slot, then asks again because the rig may have changed.

`open` receives only the approved total. The host must enforce that limit before each allocation or reject the open. Staging must be gone when it returns. Reconcile the measured increases in each pool against the retained bound, without netting off refunds elsewhere. The next admission uses measured usage. An invalid post-release quote, failed or partial open, stale release, missing measurement or budget breach retires the entire rig. `useStills()` handles loss or trim and keeps poses and picks available. `close()` ends the session. Viewer close must release partial allocations without throwing. Host calls are synchronous and must not reenter the session.

Twenty-one synthetic tests cover cameras, tiers, scale, picking, admission, reuse, swap, trim, partial failure, malformed peers and teardown. With 65,000,000 and 40,000,000 live bytes and 1,000,000 staging bytes for the second open, both views fit at 3,999,999 shared bytes. At 4,000,000 the second open never runs. A test also shrinks the shared pool by a byte while a slot exceeds its quote by a byte. Fake counters exercise policy only. Detecting a post-open breach cannot undo a transient peak.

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
