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

## Reopening an unfinished chip edit

For process recovery, supply a Journal backed by the same sole writer. Bind each live child handle
to its attempt and a positive edit number never reused in that attempt. Persist checkpoint(child)
atomically with the reservation before dispatch. Retain the original key order, edit kind and item.
Only the writer can persist a terminal result. Keep the reservation until the board acknowledges
that exact child. Acknowledge must be safe to retry. A failed acknowledgement leaves Find locked
and a retry through reconcile(child) does not apply the chip or record the receipt twice.

On cold start, the writer verifies its stored image, retires old handles and rebinds only the
outstanding child. Call restore(saved, child) on a fresh board for the same question before installing
its current provider and mounting a reader. Reject a failed restore and keep the writer held.
Call reconcile(child) to recover a recorded result. An unknown outcome waits for the exact terminal
callback. Neither query the evidence nor redispatch the edit to guess the result. After settlement,
rebuild and require a new Find press. A departed attempt can drain its own writer without restoring UI.

To reproduce, run the four cold tests in GatherBoardTest. They write a synthetic pre-edit image to
a temporary file, reopen with a fresh child, reject foreign identities and early acknowledgement,
replace the source, and recover both outcomes for a removal and an attachment. Check zero provider
reads before the fresh reading, then one for the reading and one for the press.

The bridge to the shared target model, persistence, navigation, rendering and PhoneSmall four-slot
screenshot with three filled remain open. The fixture uses a local binary round trip and a simulated
writer. Production journal storage, atomicity, process death, Android and TalkBack remain unverified.
