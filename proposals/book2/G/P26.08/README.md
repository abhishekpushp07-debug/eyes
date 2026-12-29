# Gathering an unordered set

Run `bash check.sh /path/to/compiler-libs` with Kotlin 2.5.0, JUnit 4.13.2, Hamcrest 1.3 and JDK 21.
The runner compiles JVM 17 sources with warnings treated as errors.

Keep one GatherBoard on the UI thread for a live attempt, including provider changes. Supply only public
set sizes. Include zero only when an empty answer is legal. Map stable, immutable evidence keys to the
host's message, pin, row and file targets. The host maps the two answer variants to SetOf and Nothing.

- Reserve an installation with prepare before scheduling it. Use install with that same ticket and a
  synchronous provider of currently revealed eligible keys. Replace on every evidence change, including
  an equal replacement. A null result or depart permanently closes the board.
- Construct ReadingA11y on attachment. The newest instance on this board immediately retires the old
  one. A late dispose only releases its own attachment. Each gather replaces its previous reading.
  Supply localized labels and counts. Wire Find, Remove and Send to the returned callbacks.
- A fresh Find opens one roaming request if there is space. A remount alone leaves that request open.
  Offer a new Use action on the new attachment. Use checks ownership, the request and the unique
  visible key again at press time. Provider replacement outside an edit expires the request.
- Keep the exact beginRemove ticket with the writer. While its outcome is unknown, no Find, chip edit,
  board publication or submission can read the provider. Unrelated navigation stays with the host.
  Settle from the terminal receipt. Refusal preserves the chip and success drops it. The new state
  uses the latest provider on the next explicit action. Either outcome requires a fresh Find press
  when space is available. No blocked action is queued.
- For an asynchronous picker, supply the same Writer to both surfaces for the entire attempt. Call
  ReadingA11y.beginUse only on a confirmed press. The picker must call the eligibility check inline
  and reserve its fresh child only when that check succeeds. Dispatch only the returned child.
  Use receive(child, committed) for its exact terminal receipt. A parent acknowledgement cannot
  provide this result. The board records the receipt, applies the chip change, retires old actions
  and then acknowledges the writer. An unknown result stays pending through replacement of the reader
  or provider. Rebuild the reading after settlement. The P34.10 host exercises this with StackPin.
- Submit returns false only for a definite refusal. If the call throws, reconcile the write with the
  host before replacing the attempt.

## File-backed picker experiment

Use PickerJournal(path, attempt, sizes) on a single serialized test host with one existing private
directory per run. Pass a distinct attempt identity and file for each question occurrence. Use
stable, opaque string keys. The binary format uses modified UTF strings up to 65,535 encoded bytes.
Close the old owner before reopening. Keep the lock file in place across handoffs.

1. Install the source on journal.board and mount ReadingA11y. On a confirmed picker press, call
   beginUse with the current request. The callback checks eligibility synchronously, then returns
   a fresh, never-reused child object. Keep the callback free of writes. Immediate add and attach
   are disabled here. A second check rejects an intervening edit, remount or provider change.
2. Dispatch only a child returned by beginUse or beginRemove. Before returning it, the writer saves
   the attempt, next edit number, ordered chip keys, edit kind and key together. It syncs a temporary
   file and atomically replaces the image in the same directory. A failed reservation closes the
   owner and returns no dispatchable child. Reopen from the last complete image.
3. Deliver the exact terminal result to board.receive. To simulate losing the UI callback, call
   journal.receipt first and close. The stored result alone keeps Find locked. A failed receipt
   write leaves the chip unchanged. A failed acknowledgement leaves the child reserved. Retry
   board.reconcile with that exact child to finish acknowledgement without applying the edit twice.
4. On reopen, journal.outstanding identifies the newly bound handle for a pending edit. Use
   board.checkpoint(child).id to match its durable attempt and edit number to the writer. Never
   redispatch or infer an outcome. Call board.reconcile to recover an existing receipt, otherwise
   wait for the matching outcome. After acknowledgement the image retains the settled chips and
   last edit number. Rebuild the reading, then require a new Find press. Never replay input.

PickerJournalTest exercises both outcomes for each edit across three reopens, old and parent handles,
failed writes, malformed or foreign images and overlapping ownership. It counts zero evidence reads
until rebuilding and one more on the fresh press. GatherBoardTest retains the earlier synthetic cases.

This JVM experiment uses blocking file I/O and an advisory lock on a filesystem supporting atomic
replacement. It does not exercise Android process death, power loss, a production transaction with
the external writer, or persistence of final answer submission. The host must retire a completed
attempt. P34.10 still uses its in-memory writer. Shared target mapping, actual picker and navigation
wiring, rendering, the PhoneSmall four-slot screenshot with three filled and TalkBack remain open.
P25.25, owner GO, immutable approved P26.01 and downstream chapter holds remain in effect.
