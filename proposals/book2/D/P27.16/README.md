# P27.16 · A finished recording

JVM proposal for 5318a2b. P27.11, P27.10, P21.06, P25.25, P26.01 and Book 1 GO remain prerequisites. SHOT and integration are open.

A single cursor supports both the silent player and the optional P27.19 player. A marker has no target. The host supplies resolved rows with exact message identities, a fresh Question instance per opening and a synchronous submission callback. The view attaches once to a compatible transport. A transport that reports closure also invalidates queued menus. Close the view on disposal. The serial host owns any search and evidence writes. These checks exercise requests only.

For automatic silent timing pass a nonnegative monotonic millisecond clock as `clockMs`.
Use a synchronous, non-reentrant read on the screen writer. Call `scrubber.frame()` on
display frames and `pause()` on departure. Resume explicitly with `play()`. Pausing
or seeking accounts for the time since the last frame. Reaching the written end
pauses before applying a simultaneous seek. Duplicate and older samples add no time.
An attached scrubber belongs to one view. Close on replacement and discard old controls.

Use a single time source. Without a clock, supply active deltas with `advanceBy(ms)`
as before. A supplied player owns its timing. The P27.19 muted player accepts
active deltas or its own clock. The default `frame()` supplies zero elapsed time for sampling a clip.
These tests use synthetic times only. Platform lifecycle and audio wiring remain open.

## Silent playback after screen replacement

Keep one RecordingView.Selection per authorized finished take and one Question instance per
search opening outside both local copies. Supply a never-reused occurrence ID, committed rows
in order, and unique message IDs on one thread. A retry with the same question ID gets a new
instance only when the host authorizes that retry. Claim the answer before submission. If the
reply is lost, reconcile independently. A local copy cannot grant another attempt.

Only the trusted serial writer calls replace, replacePlayback, save and withdraw. Start with replace(). For planned
replacement, call save(view) to settle the active interval and retire that view before replacing it.
Use replace(copy) to confirm the local occurrence, paused position and exact tapped target against
the independent checkpoint. A mismatch returns null and leaves the current screen alone. Without
a copy, replace() reopens the latest retained checkpoint and discards uncommitted progress.
Both paths revoke the old controls and stay paused until play. Call withdraw() before changing
selection. A withdrawn take cannot reopen.

Bind row actions to the exact entry from the rendered view. At tied offsets selected may be the
first row even though highlighted is the last. A marker has neither a target nor a tick. If the
cursor moved away, save discards the tap. The host must still resolve and validate the requested
message against its selected history before writing.

## Restoring a paused transport

The same checkpoint can restore a host-supplied player through replacePlayback. The host checks
the take and media grant. Only after the checkpoint matches does the view ask for a fresh paused
transport. A failed attachment or seek closes that transport. The host retains responsibility
for any grant that was never acquired. During a change, a nested save or replacement returns null.
Withdrawal is final. On save the last frame samples the position, then close retires the player.
Commit the checkpoint only after close succeeds. On ambiguous shutdown stop using that media owner
and reconcile separately. The P27.19 host supplies the voice-specific checks.

This exercises cold screen replacement in memory. Process recovery, durable authority, and real
search and evidence writes remain open. Keep CAST-01,
LOG_ROW, level-zero 2D fallback and all existing holds. No integration or ledger change.

Run from the checkpoint root with Bash, JDK 21 and the nine existing Kotlin and JUnit jars.
This uses P27.05 production row sources and the isolated kernel ID double. The P27.16 row
double stays available to older standalone checks. All data is synthetic.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P27.16/verify.sh
```
