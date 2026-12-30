# Gathering an unordered set

Run `bash check.sh /path/to/compiler-libs` with Kotlin 2.5.0, JUnit 4.13.2, Hamcrest 1.3 and JDK 21.
The runner compiles JVM 17 sources with warnings treated as errors.

For the mounted JVM picker, run `bash P26.08/check.sh LIB .` from the shared draft directory.
The second argument locates P31.17 and P34.10. The runner verifies the four Kotlin sources in
`host/sources.sha256` before compiling. It uses the existing synthetic paper fixture and runs
four PickerReplacementTest cases alongside the standalone suite.

Run `bash P26.08/check.sh LIB . BASE` to add five SessionPickerTest cases and two
CancelledInventoryTest cases. BASE is the
technical checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`. The runner checks the
additional draft and base hashes in host/session. It compiles SessionStack and StackSave
with the pinned session decision gate, state getter, forwarding method and relevant
input and target declarations. P34.10 supplies its recording actor and synthetic view.
This covers the JVM session adapter. It does not run the full actor, serialization or Android.

CancelledInventoryTest cancels a recording actor callback after refusal. Only the matching
saved receipt and acknowledgement release the writer. Interrupt the next Find or Send lookup
with CancellationException. The cancelled lookup must propagate the exception and retire all
actions from that reading. A retained Send cannot dispatch again. Rebuild and press Find anew.

An equal frame replaces the session publication while checking a pin. That claim must
decline without a reservation. Reinstall the provider before rebuilding on the next frame.
Replace the frame and view again with a file pending. Only the exact terminal result and
acknowledgement permit a new inventory. A locked director still prevents that inventory.
After a fresh reading, a bare board Find retained from the pending edit must stay inert.
For a journal, bind only the Find callback from the current mounted reading.

The first panel dismisses itself during its eligibility check. Its declined claim leaves the
same Find available. A second panel reserves a file, then a new frame and provider take over.
Acceptance and refusal each run with a successful acknowledgement and with a temporary loss
of the journal directory during acknowledgement. Neither an early parent acknowledgement nor
the terminal receipt alone permits a lookup. After settlement, even an equal reinstall requires
a new reading and a fresh press. These tests exercise StackBoard and StackPin on the JVM.

Keep one GatherBoard on the UI thread for a live attempt, including provider changes. Supply only public
set sizes. Include zero only when an empty answer is legal. Map stable, immutable evidence keys to the
host's message, pin, row and file targets. The host maps the two answer variants to SetOf and Nothing.

- Reserve an installation with prepare before scheduling it. Use install with that same ticket and a
  synchronous provider of currently revealed eligible keys. Replace on every evidence change, including
  an equal replacement. On every board, prepare retires the previous provider immediately.
  When a lookup prepares a successor, stop accessing the old list, including its iterator. Neither
  a late null nor stale rows can revoke that successor or open Find on its behalf.
  If the current provider or its iterator throws CancellationException, rebuild before retrying.
  The interrupted reading and its open request expire, even if hasNext or next replaced the
  reader before throwing. The replacement reader can rebuild using the current provider.
  A prepared ticket and an equal reinstall both survive cancellation of the old iterator.
  Without cancellation, a reader change during hasNext stops iteration before next and
  preserves the open request.
  A replacement scheduled while an edit is pending remains installable after settlement. Until then
  no reading or retained Find can use the previous inventory. A later prepare supersedes that ticket.
  A null result from the installed provider or depart permanently closes the board.
- Construct ReadingA11y on attachment. The newest instance on this board immediately retires the old
  one. A late dispose only releases its own attachment. Each gather replaces its previous reading.
  Supply localized labels and counts. Wire Find, Remove and Send to the returned callbacks.
- A fresh Find opens one roaming request if there is space. A second Find leaves the open request
  intact and skips the provider. A remount alone leaves that request open.
  Offer a new Use action on the new attachment. Use checks ownership, the request and the unique
  visible key again at press time. Provider replacement outside an edit expires the request.
- Cancel with the exact request, even during a provider lookup. The interrupted lookup cannot
  reserve a child. A null result still closes the current installation. If the same provider was
  reinstalled during the lookup, the old result cannot close that new installation. Rebuild the
  reading and require another Find press. Cancellation never settles a reserved edit.
- Keep the exact beginRemove ticket with the writer. While its outcome is unknown, no Find, chip edit,
  board publication or submission can read the provider. Unrelated navigation stays with the host.
  Settle from the terminal receipt. Refusal preserves the chip and success drops it. The new state
  uses the latest provider on the next explicit action. Either outcome requires a fresh Find press
  when space is available. No blocked action is queued.
- For an asynchronous picker, supply the same Writer to both surfaces for the entire attempt. Call
  ReadingA11y.beginUse only on a confirmed press. The picker must call the eligibility check inline
  and reserve its fresh child only when that check succeeds. The check expires when the callback
  returns or throws, even if the same Find request is still open. The board checks the reader and
  request before and after lookup. Dispatch only the returned child.
  Use receive(child, committed) for its exact terminal receipt. A parent acknowledgement cannot
  provide this result. The board records the receipt, applies the chip change, retires old actions
  and then acknowledges the writer. An unknown result stays pending through replacement of the reader
  or provider. Dismissing the picker and disposing the reader in either order leaves that child
  reserved. After acknowledgement, rebuild the reading and wait for a fresh Find press. Even
  reinstalling an equal provider expires a completed reading. The P34.10 host uses StackPin.
- Submit returns false only for a definite refusal. A thrown callback means the outcome is unknown.
  Keep the attempt locked and reconcile with the writer.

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

## Final Send on the same journal

Use the existing ReadingA11y.gather or StackBoard.View.gather callback. The callback receives
the validated SetOf or Nothing. Read journal.submission inside the callback and retain that exact
attempt and sequence number with the external write. The journal saves this identity and the
ordered chip keys before invoking the callback. A failed reservation closes the board and skips
dispatch. No edit can be outstanding at the same time.

For a definite synchronous outcome, return true for acceptance or false for refusal. The journal
records and acknowledges it before returning. Acceptance replaces the image with a closed attempt
and no chips. A refusal preserves the chips. Rebuild and require a fresh press to try again.

For asynchronous delivery, return `journal.handoff { id -> ... }` from the Send handler and
start the actor operation inside that block. True now means the operation was handed off.
Only the actor result supplies acceptance or refusal, even if it arrives inline. Post that
result to the journal owner on the UI thread. Record and acknowledge it using the same id
as below. A retained callback must address the current owner after reopening. Never call
handoff during recovery. A failed or missing callback leaves the Send reserved.

If the callback throws, the result is lost, or a later journal write fails, keep the same file.
On this owner or after reopen, journal.submission identifies the unresolved Send. First try
acknowledgeSubmission(id) to finish a stored outcome. If no outcome is stored, obtain it from
the external writer, call submissionReceipt(id, accepted), then acknowledgeSubmission(id).
Only a matching identity can finish that Send. Neither a parent acknowledgement nor an edit
receipt can settle it. Never redispatch on recovery. If the writer cannot say whether it wrote,
leave the board locked. The file cannot prove an external write occurred.

If the board departs while Send is reserved, its visible chips are cleared. Recover the exact
answer with journal.submissionKeys(id) on the open journal. A valid empty list represents Nothing.
Null means that this owner has no such pending Send. Never substitute an empty answer for null.
The keys remain read-only through receipt and expire on acknowledgement or owner close.
Run the standalone check to reproduce departure with two keys, a refusal, reopen and acknowledgement.

The reader accepts gather-1 edit images. All saves use gather-2, including pending Send, its two
terminal outcomes and the closed attempt. Use a single owner version after upgrade.
PickerJournalTest exercises both outcomes for edits and Send across reopens, old handles and
identities, failed writes, malformed or foreign images, format upgrade and overlapping ownership.
It counts zero evidence reads until rebuilding and one more on the fresh press.

## Live tray

Use one GatherTray(journal) per open journal. Call replace with a synchronous provider of the
accepted kinds and currently revealed items, replacing it on every projection change. Supply
stable ids unique within each kind, including the conversation for a message. Resolve shared
papers once. Pin and file keys match StackBoard. Blank or ambiguous entries have no action.

The projection may borrow both collections for the current lookup. A remount or replacement
during read, iterator creation, hasNext, next or accepted-kind lookup stops further collection
access and prevents publication. A remount alone keeps an open roaming request. A replacement
expires it. An interrupted press reserves nothing. A Find refused during an edit is never queued,
even if the parent acknowledges before the child receipt. Rebuild and press again after settlement.

Mount a new tray.View on attachment. Call rebuild with a localized unavailable label, count and
Send handler. A withdrawn chip remains removable with that neutral label and disables Send.
The handler receives the exact saved Send identity and the validated answer. Only a completed
current reading permits journal Find. Pass its fresh request to choices. Each confirmed
choice.begin checks the live key and label before returning a reserved child. Dispatch and
reconcile as above. Rebuild after acknowledgement, including after a refusal or reopen.

This JVM experiment uses blocking file I/O and an advisory lock on a filesystem supporting atomic
replacement. It does not exercise Android process death, power loss or a production transaction with
the external writer. The hosted P34.10 picker shares this journal. Production evidence projection,
target mapping, picker and navigation wiring, rendering, the PhoneSmall four-slot screenshot with
three filled and TalkBack remain open.
P25.25, owner GO, immutable approved P26.01 and downstream chapter holds remain in effect.
