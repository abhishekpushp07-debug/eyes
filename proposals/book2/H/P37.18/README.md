# An object in the conversation

P37.18 is an isolated JVM draft for `:apps:evidence`. Use the same binding for the row, board tile, picker, notification and full header. Supply authorized states and still IDs in binding order. Use a single null-ID state for an unlabelled Book 1 model. The image slot resolves only the first still of the first state. A missing entry returns null. Keep the ordinary pin detail and unavailable-image treatment in that case. Never reveal another angle as a substitute.

Pass the ordinary image slot for the current pack and size. The JVM test uses the P36.05 draft with synthetic P36.04 bytes. Production card code depends on neither the compiler nor a renderer.

For lists, implement `SharedHost`. Read settings and device availability through `canTurn`. Supply the current pack's ready pin, state and first-still combinations in `availableOrigins`. Use an empty set while availability is unknown. Each lookup requires an exact match, including a null state. A single-pin `Host` may still include its own item check in `canTurn`. Only show the turn glyph while `showTurnGlyph` is true. Rebind on capability changes. A card bound without the glyph opens stills until rebound.

Use one binder per navigation host on the UI thread. Keep the image slot and availability lookups free of navigation and pack changes. `open()` routes to pin detail and replaces the previous View action even for the same pin. The action runs once. On return from the viewer or stills, reopen the detail for a fresh action. Call `dismissDetail()` when leaving the active detail and `replacePack()` before swapping packs. The latter retires old cards even when the next pack reuses their IDs. Rebind visible cards after replacement.

Use the pin, state and still IDs for the transition and opening pose. View rechecks capability. A host that declines a launch releases partial resources first and returns false. The card requests stills at the same origin only if the detail remains active. The host owns teardown of a running viewer.

Fifteen synthetic card tests cover forty first-frame previews with zero viewer calls, inventory refresh, detail before View, list reuse, lost capability, disabled 3D, failed starts, broken decodes, invalid bindings, duplicate taps and cancellation. The separate P37.14 test exercises a caller requiring both slots live. With two 32-byte slots and four staging bytes, a simulated peak of 109,999,999 bytes admits both. At 110,000,000 the caller releases the first slot before fallback. This is a JVM fixture with synthetic shared usage. All pair limits remain in P37.14.

CAST-01 and the 2D fallback stay in force. Real P37.05 state selection, P20.04 and P20.08 surfaces, pack inventory, P36.05 platform loading, icon drawing, Book 1 transitions and row/tile/full SHOT checks with and without the glyph remain open. No model, production integration or gate is approved.

## Reproduce

Run in Bash from the proposal checkout root with JDK 21 and LIB pointing to the existing Kotlin 2.5.0 compiler, runtime and JUnit jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
p=proposals/book2/H
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -classpath "$cp" -d "$out" "$p/P37.18/src" "$p/P37.18/checks" "$p/P36.05/src/main" \
  "$p/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt" "$p/P37.14/src/main" \
  "$p/P36.04/src/main/kotlin/studio/script/compiler/assets/MicroPreview.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectPinCardTest \
  studio.apps.evidence.PairFallbackTest
```
