# From a source file to an answer

Proposed P48.01 route under [ADR-0022](../decisions/ADR-0022-video.md).
Use it for clip evidence. Opening films and decorative loops stay outside this route.

1. **Choose the source.** Confirm that motion matters. Record the source file's maker,
   licence, consent where needed and checksums. Keep private source records out of packs.
2. **Prepare the pictures.** Intake creates matching H.264 clips at 360 and 540 px on
   the short side, a poster and a strip with a still for every second. Reject unsafe flashes.
3. **Bind the evidence.** Link the asset to its message, file or pin. Add moving regions,
   the writer's timed words and important sounds, and descriptions of visible changes.
   Give each text row a translation key. Declare a silent clip explicitly.
4. **Check the question.** Verify both headers, provenance and release budgets. Convert
   seconds to frames once. Check tolerances, visibility, distinct options and a reachable
   answer on the strip. Send missing text back to the writer.
5. **Pack for offline play.** Keep the small clip and fallback with the episode. Put
   large clips in an optional companion. No download stands between an input and its result.
6. **Inspect a frame.** Open the viewer. Use local large video where allowed, otherwise
   small video. Pause, seek or step and keep the selected frame or interval. If decoding
   fails, use stills with words and descriptions on the same timeline.
7. **Submit the answer.** Send a moment, a stretch or a region at a moment to the engine.
   It checks the clip and frame tolerance, both endpoints for a stretch, or the named
   region and its time span. The same selection must resolve identically in both sizes
   and on stills.
