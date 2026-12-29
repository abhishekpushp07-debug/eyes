# P48.12 · Clip strip, steps and zoom

Isolated Kotlin/JVM contract. From the checkpoint root with JDK 17+, existing Kotlin 2.5.0,
coroutines 1.11.0 and JUnit 4.13.2 jars in `lib/` and a fresh output directory, run

```sh
bash K/P48.12/run.sh lib build-clip-strip "$REF/ui/phone/src/main/kotlin/studio/ui/phone/media/ZoomGeometry.kt"
```

Use `proposals/book2/K` in a checkout. REF is the Book 1 reference at
`5318a2bce38e7d2a08aaed51390d89613e977155`. The runner verifies the shared geometry
file used by P19.05. Disposable Compose state delegates, Surface and AssetId signatures
stand in for Android types. Only the test imports the internal P48.05 FrameClock.
The scratch module can see that oracle. A split Gradle build must move this timing
comparison to a shared verification fixture or supply public reference values.

- Give P48.11 a route-scoped VideoEngine that delegates open to the shared engine
  once and constructs StepControls with the returned playback before returning it.
  StepControls borrows that handle. Read drawFrame after stepping. Only the viewer
  closes playback. Discard both together. Production route wiring remains open.
- Draw the strip from one packed image. Pass the viewer's drawFrame result to drawLine.
  During a drag use this draw-only line for a still preview. Send the final pointer
  coordinate through drag before lift. Commit via StepControls.seek when ready or let
  the host defer that exact request. Keep the line until the matching frame arrives.
  Cancel on interruption or another control taking over. No decoder opens for the strip.
- On press call hold and tick immediately. Repeat tick while held. Release on lift,
  cancellation or teardown. Only the label uses completed hundredths.
- Pass oriented source and viewport pixels to ClipZoom. Apply scale relative to fit and
  offset about the viewport centre. Small sources can stay below fit. The shared photo
  geometry anchors the pinch where the image bounds permit. Pan clamps at the edges.

The flow check covers the P48.11 viewer and fake playback during drag. Actual composition
and layout counts, pointer timing, rendering one strip bitmap, preview decoding, real
seek completion, accessibility and the SHOT set at rest, dragging and with a kept stretch
remain open. The named forms and gestures references were unavailable at the pin.

Keep P48.11, P17.20 and P19.05 open. Preserve level 0, 2D stills, CAST-01, LOG_ROW,
the F0 minor and translation decisions, P25.25, Book 1 GO, approved immutable P26.01,
P26.25, independent P35 and P42 reviews, P42.25 GO and P50 owner GO. Neither JVM check
nor SHOT receives acceptance credit.
