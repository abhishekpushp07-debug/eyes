# P33.13 · A decision on a fuse

Run in this directory with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/fuse-choice.jar
java -cp /tmp/fuse-choice.jar studio.surfaces.FuseChoiceTestKt
java -cp /tmp/fuse-choice.jar studio.surfaces.FuseChoiceShotsTestKt
```

Retain one FuseChoice per open prompt. Pass the labels in script order and the
lexicon's pass label. A Choose index is zero-based. The selected director owns
the question deadline. Supply its remaining and total budget in matching units,
including any span cap and allowance exactly once. Age is foreground milliseconds
since presentation, independent of that allowance. Under Untimed keep a positive
remaining budget until deliberate expiry. Skip presentation if already expired.

Call bind(reader) on presentation, return, replacement or screen reader change.
Capture its Host in the callbacks. Call Host.pause on departure. For every
selected director sample call Host.update, including when there is no touch or
the gesture was rejected. Re-read rows on a change to or from Untimed.
Send down(id, row, sample) and up(id, row, sample) with the actual contact id,
hit row and fresh foreground sample at each event. Call cancel(id) on a drag,
interruption or release outside the rows. Only the first accepted contact
counts. An early down stays blocked even on a late release. The gate opens at
600 ms, or 1,200 ms with a screen reader. The release must match the same
contact, row and host. Expiry wins a tie.

Reserve tap for an explicit completed semantics or confirmation action on the
selected owner. A down at 700 ms followed by replacement at 900 ms and release
at 1,000 ms cannot choose even if the caller supplies the new row by mistake.
A non-null exit closes the rows once. Route it through the standard sheet exit
and the director's original decision. If the director already expired the
prompt, retire the host and handle that receipt once.

Draw the returned fraction across the top of the sheet or scene options in the
line callback. The model emits no numeric text. The pass row replaces the line
in Untimed. Synthetic frame commands cover both positions. Actual decision sheet
wiring, durable restoration, accessibility confirmation, Android SHOT
and the host's time-policy and decision processing remain open.

When the controller itself changes, the lifecycle writer can call replace()
once on the current sheet. First send the final foreground sample through
Host.update and handle any expiry. For a pause call Host.pause before transfer.
Even across repeated replacements the paused sheet stays empty, draws no
line and ignores input and expiry. After the recap, resume notice and heading,
restore the director on the new time base. Call bind() or supply the new
reader setting only when the same prompt is still pending. A foreground
replacement remains active. The successor keeps the saved prompt age,
exact ratio, mode and reader gate. Age comes from the director, never
from time since reconstruction. A fresh down is required. Discard external
confirmation state. A closed or already transferred sheet returns null.
This is an in-memory transfer. The director remains the authority on expiry.
