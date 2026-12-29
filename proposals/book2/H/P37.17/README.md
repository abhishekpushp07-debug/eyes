# The second moment is ready before it is asked for

P37.17 is an isolated JVM draft for `:render:scene3d`. It uses Book 1's `TextureChoice.CAP_BYTES` directly. The production loader and renderer remain unchanged.

## Caller contract

Create one session on the renderer thread per live viewer. Supply only secondary asset IDs from validated bindings. Skip node and variant changes within the first asset. In a live pair supply the approved second object separately. It takes priority, followed by other IDs in first bound order. Caller tier, thermal, total pair memory and binding limits still apply. A stills-only viewer never starts this work.

Signal `firstFrameDrawn()` after the first object's opening state actually draws. Call `frame(atRest)` once per subsequent frame outside draw. Pass false from first contact through the end of motion. A true return requests another frame. Restart on rest. Each eligible frame considers at most one asset and advances at most one loader step. The facade must keep all work hidden, serialize uploads and prevent allocations during touch. Pausing stops new steps. Suspending work inside the native loader or an already dispatched IO read needs platform verification.

Measure the whole viewer's GPU texture bytes, including both objects, mipmaps, partial uploads and previously staged resources. Quote peak additional bytes through completion. The facade must enforce the approved absolute ceiling before every allocation, even during asynchronous work. After each step the policy checks the measured total again. That check cannot undo a transient overrun. Unknown, negative and oversized growth quotes skip speculative loading. A failed step, invalid measurement or broken reservation retires prefetch to stills.

Call `request(id)` for secondary assets. `STAGED` permits P37.04 to borrow the ready asset, preserving pose and waiting for its first frame before switching. Pin visible resources independently of `releasePreloads()` and continue charging them to `viewerBytes()`. A miss cancels prefetch and returns `BEHIND_WIPE` only after successful teardown. For this viewer the foreground loader now owns all subsequent requests. It must replan under the same cap, fall back to the pickable same-state still on failure and handle its own cancellation. `STILLS` permits no upload. Closing, trimming or losing the viewer must close both owners. A close inside a load step defers destruction until the step returns.

## Evidence and limits

The fake starts at 47,999,900 bytes. Adding 40 then 61 exceeds the limit by one byte. The second load waits for demand and a later 60-byte state fits exactly. A one-byte refund instead admits 61. Tests cover first draw, touch and rest, order, malformed measurements, cancellation at each fake stage, partial failures and reentrant close.

P37.04 state switching, P24.09 staged loader wiring, real GPU counters, wipe playback, still picking, renderer teardown and device timing remain unverified. No gate or acceptance is claimed.

## Reproduce

Run in Bash with JDK 21. Set LIB to the existing Kotlin 2.5.0 compiler, runtime and JUnit jars. Set TEXTURE to Book 1's `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt` at revision `5318a2bce38e7d2a08aaed51390d89613e977155`. Its SHA-256 is `d18f4b46280b971ded1c9cceb086d17c918a3d4ce2dbaf3be4b3d8af9516c9a3`.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" proposals/book2/H/P37.17/src "$TEXTURE"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.StatePreloadTest
```
