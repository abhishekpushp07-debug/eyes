# P48.15 · Answering inside a clip

Run with JDK 17+, existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars,
fresh directories and the P48.13 reference. In a checkout use proposals/book2/K.

```sh
bash K/P48.13/run.sh lib build-targets /path/to/reference
bash K/P48.15/run.sh lib build-answer build-targets/model
```

The runner uses the projected model, P48.03 API and fake with a scratch Surface, and
P48.11/.12 viewer, strip and step controls. No compiler, engine or surfaces imports.

- Retain one ClipQuestion for the displayed form of the current question, clip and revision.
  Keep the P21.07 prompt and options with the host. Call enter once per visit on the
  UI thread. Capture its returned ClipAnswer in callbacks, never a mutable current reference.
  Call leave immediately on cover, seek start or withdrawal of display rights, even without
  a redraw. Resume present only after authorization and a fresh presentation. Call retire
  on disconnect and depart on the outgoing bar when the attempt ends. A replacement visit
  retires its predecessor and keeps only committed handles. Cancel callbacks should only
  cancel the bar. If cancellation causes a synchronous redraw, the new preview
  owns the confirmation even when it presents the same frame and still.
- Supply present with the displayed timeline frame and playback state before gestures.
  In 2D use that same timeline even when the still is nearby. Hit test visible regions
  in normalized picture coordinates independent of options. A leave, interruption or new
  touch during a hit test invalidates its result, even on return to the same frame. A
  redraw alone preserves it. Send the last drag before lift. Use cancel on interruption.
  To check a drag, pause on frame 13 of 100 and drag the end handle to cell 71.
  Read the handles in the synchronous bar cancellation redraw. The end must already
  show 71. The saved stretch stays unchanged until lift. Cancelling the drag restores it.
  The host plays the inclusive range on request. To reproduce the cancellation case,
  mark frames 8 and 13, request playback and present paused frame 13 again inside
  the bar's cancel callback. Only the fresh preview can confirm. The old request
  must never start playback, even if the new presentation immediately leaves.
  Also try covering the viewer during cancellation, before any new presentation.
  Call leave on that cover even when the poster is already up. This stops the pending
  play without cancelling the bar twice. Dismissal alone cannot start it. Present the
  paused frame again and make a new request to play the original range.
- Pass the shared P32.11 bar's cancel callback. Supply the current preview identity to
  that bar and call confirmed only from its send callback after a live question check.
  The bar owns retry tap, 400 ms hold, two presses, haptics and one-shot dispatch.

Isolated JVM cases exercise selection, cancellation and a synthetic sender. P48.12/.14,
P21.07, P32.11, real routing, geometry, interval playback and three SHOT states remain
open. No JVM or SHOT acceptance. Retain level 0, 2D stills, CAST-01, LOG_ROW, P25.25,
Book 1 owner GO, approved immutable P26.01, P26.25, independent P35 and P42 reviews,
P42.25 GO and P50 owner GO.
