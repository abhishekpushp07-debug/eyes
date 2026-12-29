# P27.17 · Recordings can be searched and cited

JVM proposal for 5318a2bce38e7d2a08aaed51390d89613e977155. One serialized director owns the index for the selected episode. Send only committed reveals with increasing sequence numbers. A take belongs to one opening. Close it before delivering off-record narration. On restore or replacement discard the old projection and rebuild from confirmed revealed history. Ignore late publishers, including ones for an identical thread and place.

P21 search supplies folding, filters and ranking. The story instant belongs to the item. Its recording offset is only a label. The literal message prefix and optional minute select exactly one revealed line, producing the same full folded message payload as a chat binding. Compiler uniqueness over the complete script and VM target matching still belong to their existing owners. Notification markers have no postings.

The pinned chat binder folds the whole selected text without checking for an empty fragment here. This proposal also holds any line whose full folded text is empty. The line remains visible in time searches and yields no target. Verify this extra guard with the binder owner. An empty fragment can match other messages on the same thread. This proposal does not authorize answers.

The synthetic time sample measures 100 warm, selective queries over 5,000 short rows. Actual season cost, the 10 ms acceptance check, real selector and session integration, the pack codec, mixed-source search and title checks remain open. Preserve P27.05, P21.01, P21.02, P08.10, P25.25, P26.01 and Book 1 GO.

## Opening a finished search result

Pass the exact host message ID for each committed spoken row and the written length in milliseconds
on confirmed stop. Notification markers discard any supplied ID. An absent length, a length shorter
than the last offset, or missing, blank or duplicate spoken IDs leave the take searchable but hold
playback. A stop still ends the take. Later narration cannot enter it.

Resolve a hit through playback on the current index. It checks the original speech instance, then
locates its sequence in the immutable completed rows. Rebuilding the index invalidates old hits.
Use the selected row for actions. With tied offsets the P27.16 scrubber highlights the last tick,
even when the exact search result points to an earlier caption. Opening seeks while paused. The
written tail is preserved and a subsequent play from the end returns to zero.

Keep one SearchPlayback on the serial writer per authorized search opening, outside both screen
copies. Give it a never-reused occurrence ID. Resolve that ID against the current selection and
the current index on each call. Return null on uncertainty. A second query may yield a fresh
destination for the same immutable take and row. An equal transcript from a rebuilt index or a
different hit at the same offset retires the owner. Withdraw it before a selection change.

Call replace() to open, save(view) before replacement and replace(copy) to confirm the paused
cursor against the writer's checkpoint. Retain one Question per real opening across restores.
Treat a lost answer reply as claimed. Only the host may issue a fresh retry. Reads must be
synchronous and non-reentrant. Revalidate the exact target and folded answer before writing.

From the checkpoint root with JDK 21, set BASE to the pinned source root and LIB to the existing
Kotlin and JUnit jar directory. The script uses P27.05 rows, a test-only Target.Message double
and a synthetic producer. It compiles the P27.16 consumer separately without friend access.

```bash
bash proposals/book2/D/P27.17/verify.sh
```

Only in-memory, silent playback requests are tested. Durable recovery, real submissions, UI,
SHOT and title checks remain open. Keep CAST-01, LOG_ROW, 2D fallback and all existing holds.

## Live selector and search

On the serialized writer, call startLive just after the P27.05 start succeeds and before its
first row. Its pure callback resolves the same independently authorized opening, including its
confirmed stop, or returns null. A change of selector retires this projection. The director
owns the opening and metadata, outside both views. Revoke an empty take too if its selector is
reused. Never derive authority from a thread, place, restored screen or speech preview.

Call committed once per selector append, before the next append, with the zero-based ordinal,
sequence, story instant and message ID from that same confirmed event. The selector supplies
the exact row. Include markers in the ordinal. Search runs during focus loss independently of
announcements. After selector stop call index stop before opening another take. Discard and
rebuild from confirmed history on a missed append, selection change or uncertain result.
Plain start and reveal are for replay of trusted history only.

The JVM repro sends one line, repeats its delivery with a higher sequence, then commits an
identical second line. Only the two committed rows are searchable. The separate recorder
compile uses P27.12, P27.13, P27.16 and P27.23 with the engine fixture. It also checks a marker,
two reader presentations after focus loss and a shared question claim. Full session wiring,
durability and all existing holds remain open.
