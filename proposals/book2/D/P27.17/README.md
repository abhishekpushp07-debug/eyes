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

The serialized session writer calls P27.05 start and retains its exact Take. Before the first
row, construct one Opening with that handle, the selector and a pure read of the current
confirmed session event. Call startLive with a pure resolver returning that same Opening
until the confirmed stop has been published. Keep the opening outside both screen copies.
Both reads must be synchronous and non-reentrant.

For each confirmed reveal, marker or stop, expose one immutable Event bound to that handle.
Keep that exact event selected throughout committed(take). This call now delivers to the
selector and the index together. Do not also append or stop directly. The session supplies
the original sequence, story instant, resolved row and message ID together. The zero-based
ordinal counts all rows including markers. Supply only the foreign context and offset for
a marker, with no sender or preview. For stop, use the row count and written length.
A direct selector speaking change remains independent of search.

Reject stale events and duplicates. Discard and rebuild both projections from confirmed
history on a gap, selection change, failed delivery or uncertainty. A callback can throw
after the selector changed. A new opening never repairs the old projection. Plain start,
reveal and stop are for replay of trusted history only.

Repro in restartingAnEmptySelectorRequiresFreshOpeningAuthority. Stop an empty selector
outside the publisher and restart the same thread and place. Leave the old resolver in
place. Its old handle cannot append, adopt the new row or close the new take. A clean empty
stop through the publisher permits a fresh opening. Its hit keeps the new time, sequence
and ID. The separate P27.12, .13, .16 and .23 recorder compile also checks two equal
captions around a marker, focus loss, two reader presentations and one shared answer.

Only synthetic in-memory events are tested. The real director must validate event provenance
and order, retain the opening through stop and queue commands outside synchronous callbacks.
Full session wiring, durability and all existing holds remain open.

## Search actions after a live stop

On confirmed stop retire the P27.12 frame. Resolve the finished hit from the selected index
and construct SearchPlayback on the writer with the current Question, if any. Retain that
opening through replacement. Supply a pure read of the current question. A different question
instance, even with an identical ID, cannot authorize answers on that opening. A real retry
requires a new host-authorized opening. Withdraw the old one first.

Bind the search action to resultMenu(view). It requires the current screen, selected entry and
cursor at that entry's offset. The regular row menu remains available for deliberate taps on
other captions. Never choose a target from the highlighted tick.

Repro in liveStopAndRestoredResultUseTheExactCaptionAcrossAnArrivalAndALostAnswer. Stop two
identical captions around an arrival at 250 ms. Restore the first hit and lose its answer reply.
Replace the question with a fresh object under the same ID and restore the second copy. Only
the original first message was submitted. The copy offers save only. The last tick still points
at the second message. Run verify.sh above for this isolated JVM route. The synthetic stop
callback stands in for performed dispatch. Existing prerequisites and holds remain open.

## Selection during final confirmation

After delivering a row or a stop, recheck the selected opening on both
sides of the confirmation read. The reader can switch to an equal-looking
opening and still return the original event. Keep the old publisher
retired in that case. The selector can already have changed. Discard both
projections and rebuild from confirmed history. Never retry from a save.

Run verify.sh as above. RecordingIndexTest switches openings during the
second read for a row and a stop. Neither a new search hit nor a finished
destination is published. An independent opening still records normally.
