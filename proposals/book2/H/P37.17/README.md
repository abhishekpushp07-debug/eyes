# The second moment is ready before it is asked for

P37.17 is an isolated JVM draft for `:render:scene3d`. It uses Book 1's `TextureChoice.CAP_BYTES` directly. The production loader and renderer remain unchanged.

## Caller contract

Create one session on the renderer thread per live viewer. Supply only secondary asset IDs from validated bindings. Skip node and variant changes within the first asset. In a live pair supply the approved second object separately. It takes priority, followed by other IDs in first bound order. Caller tier, thermal, total pair memory and binding limits still apply. A stills-only viewer never starts this work.

Signal `firstFrameDrawn()` after the first object's opening state actually draws. Call `frame(atRest)` once per subsequent frame outside draw. Pass false from first contact through the end of motion. A true return requests another frame. Restart on rest. Each eligible frame considers at most one asset and advances at most one loader step. The facade must keep all work hidden, serialize uploads and prevent allocations during touch. Pausing stops new steps. Suspending work inside the native loader or an already dispatched IO read needs platform verification.

Measure the whole viewer's GPU texture bytes, including both objects, mipmaps, partial uploads and previously staged resources. Quote peak additional bytes through completion. The facade must enforce the approved absolute ceiling before every allocation, even during asynchronous work. After each step the policy checks the measured total again. That check cannot undo a transient overrun. Unknown, negative and oversized growth quotes skip speculative loading. A failed step, invalid measurement or broken reservation retires prefetch to stills.

For texture-backed loading give one `StatePreload` exclusive control of one `PlannedFacade`. Never call its pumps independently. A quote can exist for a skipped asset. Supply device caps and tier, whole-viewer measurement and a description of all new texture allocations in upload order. Include the actual provider format when the provider chooses the encoding. Add simultaneous temporary texture bytes in `overlapBytes`. Return null for unknown inputs. Description must perform no uploads.

Book 1's `TextureChoice.plan` checks the copied layout and selects formats and filtering. The session measures again before the first pump. If usage grew during planning, it cancels. Each upload step borrows the same read-only layout and plan. Honor both its additional peak and the absolute viewer ceiling. Recheck the ceiling at allocation time. Return `READY` only when staging has ended. The release callback owns loader teardown. A successful release must leave the facade reusable with measurements available.

Call `request(id)` for secondary assets. Keep the pickable still for the requested state available throughout.

- `STAGED` lets P37.04 borrow a ready asset. Preserve the pose and wait for its first frame before switching. Pin visible resources independently of `releasePreloads()` and keep charging them to `viewerBytes()`.
- `BEHIND_WIPE` means prefetch has stopped. Once the wipe covers the view, call `wipeFrame(id, atRest)` on the same session once per covered frame until it returns `STAGED` or `STILLS`. At rest the session measures and plans again after releasing hidden assets. It uses the same peak and per-step checks. A different bound request releases the old work before starting another. Drop obsolete callbacks when replacing a wipe.
- `STILLS` permits no upload. If the fresh demand plan still cannot fit, the session retires to stills. Close on trim, loss or viewer exit. A close inside a step defers destruction until that step returns.

Call `cancelDemand()` when switching back to the primary asset or abandoning a wipe. This releases partial or staged demand work once and leaves the session idle until the next request. Unrelated speculative work continues. Cancelling an outstanding demand from inside its loader callback retires the session to stills. P37.04 must match the request identity before forwarding wipe or first-frame callbacks. An asset ID alone cannot distinguish two successive requests for the same asset.

If a facade call runs out of memory, the session retires to stills. It attempts to release hidden work once. A failure during release leaves the session closed. The host still owns final renderer teardown.

## Evidence and limits

The fake starts at 47,999,900 bytes. Adding 40 then 61 exceeds the limit by one byte. The second load waits for demand and a later 60-byte state fits exactly. A one-byte refund instead admits 61. Tests cover first draw, touch and rest, order, malformed measurements, cancellation at each fake stage, partial failures and reentrant close.

The JVM tests include a pair of 5 × 3 textures with three mip levels. Book 1 charges 32 bytes for ETC2 RGB and 64 for provider-selected ETC2 RGBA. Four temporary bytes fit exactly. Five defer the state and allow a smaller one through. Other cases cover planning drift, mutable input lists, lost measurements at handoff and a one-byte breach of the active reservation while still below the global cap.

The demand tests also cover a fresh 96-byte plan with four pinned bytes, rejection one byte over, touch and resume, replacement, close, a failed read, lost measurement and reservation breach. Cancellation tests exercise zero, one and two completed steps, a fresh quote on retry, unaffected speculative loads, reentrant cancellation and failed teardown.

The fake throws `OutOfMemoryError` while describing a second asset, after starting a covered upload and after clearing the eviction counters. These cases check the stills route and release attempts. They do not establish recovery under actual heap exhaustion or native resource reclamation when teardown fails.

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

## Shared memory pressure check

`checks/PreloadPressureTest.kt` pairs the isolated drafts with K's P47.05 memory owner.
Keep this fixture outside the renderer module. It serializes callbacks for overlapping
lifetimes and uses synthetic byte counts. The primary state leaves 12 texture bytes free.

- With 20 global bytes free, a cancelled worker still holds nine. The 12-byte preload is
  refused before upload. Releasing the worker cannot restart the retired session.
- An eight-byte worker leaves exactly 12. A late reading finds one extra evictable byte.
  Critical pressure trims it, but the global check still requests stills once. P37.16
  remembers the decision until lift. Closing the preload then frees exactly 12 bytes.
- An injected upload allocation failure and an offline meter leave the owner holding
  the 12-byte reservation. After cleanup and meter repair the owner retries the refund.
  A second release frees nothing. The worker can grow by 12 bytes and no more.

Use the same Bash session as above. Set K to the directory containing P47.05 at
`3c42175fcdd4a4c3765902d6da95a278ff8d82f2`. The enum mirrors K's JVM harness.
This checks reservation accounting only. Actual thread handoff, native cleanup and
platform pressure callbacks remain open.

```bash
p=proposals/book2/H
memory="$K/P47.05/platform/src/main/kotlin/studio/platform/memory"
printf '%s\n' 'package studio.platform.device' 'public enum class DeviceTier { Lite, Floor, Mid, Reference }' \
  > "$out/DeviceTier.kt"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out/pressure" \
  "$out/DeviceTier.kt" "$memory"/{MemoryBudget,Pool}.kt "$TEXTURE" "$p"/P37.{16,17}/src/main "$p/P37.17/checks"
java -cp "$out/pressure:$cp" org.junit.runner.JUnitCore studio.render.scene3d.PreloadPressureTest
```
