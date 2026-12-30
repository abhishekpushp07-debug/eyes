# P27.12 · Recording, live

Isolated presentation logic. Keep one LiveRecording per independently authorized take and
its one stop occurrence on the serial writer, outside both restorable copies. Reuse it when
reopening. Never reconstruct a fresh permit from saved state. On restart, missing authority
or ambiguous delivery hold for independent reconciliation. This proposal has no durable store.

Supply current as a pure synchronous read. Return null when the selector stops, selection or
row identity is uncertain, or an interaction expired. Publish a fresh Frame for each change,
including pause, resume and navigation. Never reselect an old Frame. Give it the selector's
immutable rows and only the current line's authorized endpoint and active reveal interval.
The host excludes pauses from active time. Without an endpoint hold at the committed offset.
Read timeMs during draw for the large clock under the place. Pass its result to the list.
Use the phone meter above the captions. Resolve the exact active line separately as in P27.10.

Construct a Frame only for publication. Construction supersedes every older frame on this take.
After a null or foreign selection, publish a fresh frame before returning. Bind the current frame,
director take and resolved row when scheduling each speech callback. LiveRecording.speaking checks
that frame and the callback contact before asking the selector to publish against the captured
state. Supply the authorized local contact for player lines. Starting publication suspends the
old frame and consumes it even if the publisher throws or returns no state. While the writer binds
a new frame, a synchronous draw or gesture cannot sample a partial selection or discard that frame.
After delivery, reconcile the selected frame with the committed selector state and active line.
If focus briefly returns to the starting frame, a late reply cannot replace a newer frame
issued inside the callback. Keep its original start and active duration. The writer checks
focus as delivery ends, including a missing or throwing reply. An absent, foreign or unreadable
selection retires both frames before any queued gesture can act. If both delivery and the
focus read throw, delivery remains the primary failure. A still-selected committed preview
survives a lost reply. Recheck its state, rows and active line before continuing. After focus
loss issue a fresh authorized frame. Publish any returned preview as a unit. Read its caption
and timing together. On reveal, verify the row and replace the preview with
the committed snapshot. For delayed delivery pass the frame's
exact state to the selector. A marker may change that state at the same offset during speech.
Reconfirm the active line before rescheduling its delivery and carry forward its original interval.
If a queued draw encounters an unreadable selection, it propagates the error and retires the
issued frame. Reselecting that frame cannot authorize a press. When a notice reply is lost,
read the committed state and rows again. Keep an exact still-selected preview, or issue a fresh
one after confirming focus and the active line. The last displayed time survives either path.
Never derive speaker or row identity from offset, contact alone or the active delivery clock.

Draw stop from frame one. INERT asks for a short silent shake. BLOCKED suppresses input.
Only map a still-open recorder stop to AWAITING_RECORDER_STOP or NUDGED_RECORDER_STOP.
Consume takePulse once. Capture the exact Frame when binding a gesture. The writer must
check the deadline, focus, selection, occurrence and durable spend before issuing Act.
No performed stop means leave it inert until the selector ends. There is no start action.

Run with existing pinned jars, Bash and JDK 21.

```bash
LIB=/absolute/path/to/lib bash proposals/book2/D/P27.12/verify.sh
```

Twenty synthetic unit cases and twelve cross-module routes. The routes alone use internal
selector, director and caption APIs. Kernel IDs and pacing are doubles. P27.10, P27.11 and
P27.09 remain prerequisites. Real performed binding, Android rendering and SHOT early,
mid-line and waiting remain open. No formal JVM or SHOT pass. Preserve P25.25, Book 1 owner
GO, approved immutable P26.01, later gates, CAST-01, LOG_ROW and level-zero 2D fallback.
