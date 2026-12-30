# P27.05 · Recorder state and rows

Isolated draft for 5318a2b. One serialized writer supplies only committed speech, speaker changes and
foreign notices. Use one selector per selected episode. Discard it on restore and replay confirmed
reveals with increasing sequence numbers across all takes, starting at zero or higher. Retain the
exact handle returned by start through stop. A stopped or foreign handle cannot publish to a new take.
The host must retire old writers and reject stale selection before dispatch.

Only an immediate call from the current serialized director may use speaking(take, contact).
For queued speech retain the take and the exact RecorderState object from scheduling. Pass both to
speaking(take, contact, expected). Use the same guard with a null contact for an explicit clear.
Equal values after a clear, reveal, marker or new take do not identify the original state. A second
speaker waits for the active line to finish or clear. A foreign spoken row must name that speaker.
A player's row carries mine and a null speaker. Resolve the local contact separately at the live host.
An invalid row consumes no sequence. Never use a rejected callback to construct a screen frame.

Use reveal(take, seq, row) only for immediate, serialized delivery. A delayed reveal must pass
the exact speaking state captured when the line was authorized as the fourth argument. A notice
preserves speech but changes that state, even at the same offset. Reconfirm the original line,
take and selection before scheduling a fresh delivery against the new state. Never substitute
the latest state into a stale callback. A rejected reveal leaves the sequence available.

Read recorder and recordingRows(thread) together at the changed callback. The second argument names
the one changed list, or null for a state change alone. The host queues any new command until delivery
returns. If delivery throws, reread both selectors. A failed start returns to idle because the caller
never received its handle. Other changes stay committed. A lost speaker reply leaves the delivered
state available for a newly authorized reveal. Do not replay the speaker command or use its earlier
state to reveal. The callback may bind the committed state to a new screen frame before returning.
Check focus before accepting gestures on a bound frame, even when the reply is lost. Losing
focus retires the frame without undoing the committed speaker. A notice can replace the
speaker snapshot without changing its value. Reread both selectors, confirm the active line
and schedule its reveal against that new snapshot using the original sequence and interval.
Speaker changes never advance elapsed time.
A notice preserves the current speaker and takes only a context and offset alongside its sequence.
A thread with nonempty prior rows cannot reopen until the session defines distinct recording identities.

RecordingRows.kt is the inherited row definition. This check uses it in place of the P27.16 row double,
and uses only the P27.16 kernel ID double. The selector consumes resolved data without importing the
inherited director queue. Adapting the real session, earlier episode history, P27.03 offsets, P27.06
speech and P27.17 search remains open. No Android, title or device checks. P07.03, P09.24, P25.25,
P26.01, Book 1 GO and all existing holds stand.

Run from the archive root with JDK 21 and LIB set to the absolute directory of existing jars.
The second compiler invocation builds recorder consumers against engine bytecode.

```bash
bash proposals/book2/D/P27.05/check.sh
```
