# P28.07 · Outgoing and connected calls

Partial synthetic JVM proposal. The serial writer supplies a live selector, already revealed rows, localized labels and a single retained EndControl. Authorize only from a current performed prompt. Withdraw on replacement or fallback and detach on navigation or pause. The active call and original opening must still match at submission. Missing authority holds. The writer consumes the grant before invoking the receiver. Recreating the issuer from either save would lose that guarantee.

Use `attachWriter` for a recovered end action that advances the final active interval before
submission. Supply the identical writer selector. An equal restored view would fall behind on
that tick. ConnectedCallTest exercises rejection of that copy and one end after the tick.

P28.06 and P27.10 remain prerequisites. No durable recovery, real speech component, shell, engine append or SHOT evidence. Retain P25.25, Book 1 GO and P26.01 holds.

## Returning to the connected line

Keep one original ConnectedSelection outside both projections. The director supplies
the P28.21 key, the selected P28.12 audio occurrence and bed, and the exact committed
caption and optional voice for the revealed line. Supply the same selection on a fresh
read. Return null if it is missing. A saved line ID cannot authorize another line.
An explicitly unvoiced caption still renders. A connected call without speech has
neither a saved line ID nor a speaker and can play its bed alone.

Use a fresh ConnectedReturn per visit. Restore the selected facts, call recover with
the matching checkpoint, then gain. Render screen only for the live visit. On focus
loss call visit.loss() and display the paused state. After gain the director must
invalidate the host by calling visit.loss() before replacing the line, mapping or
selection. A render alone cannot stop an existing mix. Keep the original media
occurrence selected across a pause. Retire it when the call ends.

From this folder use JDK 21 and LIB set to the pinned Kotlin 2.5.0, coroutines and
JUnit 4.13.2 jar directory. The command compiles the engine and calls separately,
then links the cross-module adapter and tests to the drafts for this probe only.

```bash
bash verify.sh
```

ConnectedReturnTest starts at 59,800 ms on L2. Advance 150 ms, lose focus, and skip
90 seconds. Restore two copies. Only one starts L2, retaining its voice reservation
and omitting a second connect cue. Another 50 active ms displays 1:00. A missing
mapping must hold without sound. Replacement during output must silence the old
line and leave the new receipt intact. These fake outputs test line identity and
timing requests. Audible offset, process persistence, Android focus and SHOT remain open.

## From one revealed line to the next

On the serial writer, call `advance(visit) { ... }` while the original director
selection is still current. Inside the callback publish the next committed line
to the independent lookup. Keep the same opening, media occurrence and bed.
The callback runs only after an acknowledged silent pause. A distinct line ID
is required, even when the words, speaker, clip and timestamp repeat. The new
receipt retains elapsed and active time. Use the returned writer with the new
frame, then gain focus. On null, hold and reconcile the selection and receipt
independently. Never replay an uncertain reveal or manufacture a new grant.

Run `bash verify.sh`. In ConnectedReturnTest gain L2 at 59,800 ms, then reveal
L3 at the same tick with identical words, speaker and clip. The fake output must
show one connect, silence, then the clip again without a blip. Deliver old focus,
tick and loss callbacks. L3 must remain active on the original reservation, with
1:00 on screen after 200 more active ms. A separate speaker change waits 90
seconds before returning, without adding that gap to the call.

## When the new speaker was stored but the reply was lost

If the original writer survives, call `reconcile()` after an uncertain move. A false
reply or a storage exception during that move returns null. Cancellation propagates.
The writer exposes the pending change only after the write unwinds. Reconciliation
checks the selected silent revision, original opening and position, and exact live
binding before publishing the speaker once. A throw before storage leaves the old
receipt selected and cannot authorize the move. Never repeat the reveal or write.

## When the writer is lost

At the reveal, the independent director retains a single `ConnectedReturn.Reveal`
with the acknowledged pause, original selection, exact next binding and observed
voice grant. Keep this record outside the writer and both screens. Never rebuild
it from the moved receipt. Only the audio supervisor can issue a `Fence` after
excluding the old writer and confirming silent output for that pause. It identifies
the same media host, occurrence, path and independently observed grant. Without
either record, hold. Keep the original media session alive through this recovery.

Rebuild a fresh selector from ordered director facts through the last active tick
and make a fresh writer using the exact original selection object retained by
the director. An equal copy cannot spend the reveal. If the original is lost,
hold for independent authorization. Sample the fence before
`reveal.resume(writer, fence)`. The live journal and director lookups run on the
serial host and must return null on uncertainty. The reservation must still match
after both reads. Only one writer can use this reveal, even during a nested read.
A successful return publishes the selected speaker in silence. Recover the matching
frame and gain normally. A replacement grant or changed mapping holds.

Run `bash verify.sh`. In ConnectedReturnTest store L3 at 59,975 ms, throw after
the write and discard the writer. After a 90-second gap, resume from the independent
records. L3 alone appears. Another 25 active ms and a new reveal show L4 at 1:00
and 500 active ms, with one connect cue in total. Replacing the grant during a
lookup must leave the selector on the old speaker. These checks model writer loss
only. Durable director storage, real host fencing and device recovery remain open.

## When the voice reservation disappears too

A paused incoming call may lose its media host as well as its writer. Keep the
old selector at the last acknowledged position. Check `holdsVoice` on the
selected host before revealing and before writing. Both reconciliation paths
repeat the ownership check after the journal and director reads. Even a real
grant observed on another voice path cannot stand in for the selected call.
A missing reservation cannot be reacquired from either screen or from a receipt.

After independent confirmation of silence, retire the old occurrence. Only the
director can issue a new key, new media occurrence, exact revealed binding and
matching receipt. Rebuild a separate selector from its ordered facts. Select the
new media occurrence, then recover and gain through the usual single-writer path.
This is a new call occurrence with its own connect cue. Never attach a new media
occurrence to the old key to repair a lost reservation.

Run `bash verify.sh`. Lose the writer after storing incoming L3 at 59,975 ms,
withdraw the old media occurrence and wait 90 seconds. The old selector stays
at L2. With a separately issued occurrence, two equal saved frames compete.
Only one starts L3. Old callbacks cannot stop it. After 25 active ms it shows
1:00 with 500 active ms. Other cases release the grant during a journal read,
before reveal or while publishing a pending move. All output and authority in
this drill are synthetic. No restart or device recovery is implied.

## Replacing a connected writer during focus loss

Use a separate P28.12 listener for each connected focus interval. Never
route a delayed ring callback to the supervisor's unscoped pause on an
answered call. Retire ring listeners before the connected segment. A stale
connected callback may request silence only for its own listener.

A normal paused frame still uses `recover`. If an active writer disappears,
fence it and confirm silence independently. Keep the selected voice grant.
Have the P28.21 DeathJournal certify that exact stopped Active receipt.
Rebuild a fresh selector from director facts and call `recoverAfterDeath`
with a matching frame. Recheck the certificate on gain. Neither an older
revision nor the matching words, speaker and timer can certify silence.
A lost binding during the last active write stops playback. Keep that
committed revision held until its own stop is confirmed.

Run `bash verify.sh`. Replace an incoming writer on L2 at 59,800 ms. Two
copies request focus. One claims revision 2. Deliver the old callbacks
and remove the binding while writing revision 3 at 59,975 ms. Only a
certificate for revision 3 permits the next claim. After 90 seconds away
and 25 more active ms the screen shows 1:00 with 500 active ms. The fake
mix has one connect cue in total. Persistent storage, actual supervisor
fencing, Android focus, sound and SHOT evidence remain open.

## Answering a performed ring

The director keeps a `RingSelection` with the authorized performed offer,
opening, occurrence number and P28.12 media occurrence. Neither saved
frame can supply it. Call `recover` with the current selector, journal,
media host, saved frame, clock and live director lookup. A visit can
claim the silent ring only after the last director lookup confirms the
binding and the media host confirms the incoming direction. Retain its
own listener through loss. An old callback can stop only that listener.
Choice and reply rings still use the P28.10 and P28.21 controls.

On answer, P28.21 stops the ring. Recheck the receipt, director and media
selection, then retire the silent incoming ring before writing Spent.
Confirm that same retired occurrence after the write, before submitting
the input. A lost reply leaves the ring retired. Hold for independent
reconciliation and never replay an uncertain answer. Wait for the
director to commit the spoken line. Keep the same
occurrence number, opening and media occurrence. Drop the offer and open
a separate connected receipt and selection. The connected clock starts
at the revealed position. Time spent ringing or waiting for focus does
not advance the line.

After a writer disappears, first fence it and confirm ring silence on
the supervisor. Use `afterDeath = true` only with a DeathJournal certifying
the exact stopped Active receipt. A changed certificate, selection or
media host before the claim holds. A lost binding after Spent prevents
submission and replay.

Run `bash verify.sh`. Queue a loss at 17,975 active ms and answer. Deliver
the loss after the first connected gain. Only one connect cue plays and
the screen reaches 0:01 after 1,000 connected ms. A second test fences
the original writer, restarts its ring and answers at 17,999 ms. Even
its outstanding loss cannot silence the answer. At exactly 18,000 ms
the performed fallback wins once. All timing and output are synthetic.

## Recording owns the path at answer

A recording can take the idle voice path after Spent and before the
connected writer gains focus. Keep the committed line and occurrence.
If the first gain fails, its visit is consumed. Confirm the newly paused
receipt. Releasing the recording does not start playback. Recover from
that receipt with a fresh writer and request focus again. Neither saved
copy can provide the grant, retire a recording or restart the ring.

Run `bash verify.sh`. Answer at 17,975 active ms, reserve the path for a
recording and deny first gain. After 90 seconds, release the recording
and gain with one of two recovered copies. The saved line still starts at
zero. After 999 connected ms it reads 0:00, then 0:01 at 1,000 ms. The
mix shows one ring, one stop and one connect. A second case tries to
restart the ring during Spent confirmation. A third loses the write
reply while a recording holds the path. Neither can revive the ring.

## When the recording leaves before the director decides

Keep a retired ring silent even after the voice path is free. If the
Spent write returns false or throws, submit nothing. Cancellation still
propagates. Never reconstruct a decision from the spent frame. The
director must independently confirm what happened and, if appropriate,
publish the connected facts, a fresh selection and a paused receipt.
Retain that exact selection object across lookups. Replacing it with an
equal object invalidates the old writer.

Only a fresh visit can claim that receipt. Inside `listenSelected`, check
the selected line and the entire Active receipt, including this writer's
revision. Recheck both after output. A restored controller can resume
the same approved line and reservation after a confirmed pause.

Run `bash verify.sh`. In ConnectedReturnTest lose the Spent reply at
17,975 ms. Release the recording and wait 90 seconds. Deliver both
copies' gain, answer and loss before the director decides. The output
must contain only the ring and its single stop. No answer is retried.
After independent confirmation, play 250 ms, pause for 90 seconds,
replace the controller and play 750 ms. Expect 0:01 and one connect cue.
The director and journal are synthetic. Durable reconciliation remains open.

## Withdrawal during the first connected gain

Publishing a voice reservation can synchronously notify an observer. Pass
the same live selection and Active receipt check to `listenSelected` for
both reads. Do not cache the result. A withdrawal at publication must
prevent the bed, connect cue and first line. The rejected visit may pause
only its own revision. A newer receipt stays untouched. The failed grant
is spent, so retire its occurrence. Wait for the director to supply a new
occurrence, selection and matching receipt before requesting fresh focus.

Run `bash verify.sh`. In ConnectedReturnTest lose the Spent reply at
17,975 ms while a recording holds the path. Release it and wait 90 seconds
for the director's decision. At the first call reservation, a synchronous
observer withdraws selection and a new recording takes the released path.
Expect one ring, one stop, no submission and no line. Deliver old losses
and gains. The replacement recording keeps its grant. After its release
and another 90 seconds, two copies compete for a new director decision.
Only one starts the line. After 1,000 active ms the timer reads 0:01
with exactly one connect. The separate acknowledged-answer case still
submits one answer when a recording blocks the first gain.

For the late-success control, dismiss the media selection while Spent
is being stored. Give a recording the voice path. Return success after
90 seconds while the director still reports the old ring. The writer
must confirm the retired media occurrence too. Neither copy may submit,
start output or release the recording. The delay uses a synthetic clock
inside the serial store callback. The real host and storage remain open.

## Replacing a listener on a held grant

A connected reservation survives focus loss. Check that the listener slot
is still free after reading the director and before claiming a paused or
certified stopped receipt. A new listener may already be using this same
occurrence. Require the selected grant and silent host again before
revealing a line, storing the move or publishing the next speaker. If a
replacement interrupts publication, reconcile the stored move only after
the supervisor confirms silence. Never repeat the reveal.

For delayed speech retain the exact writer, visit, observed grant and
non-null Active receipt from `writer.speechReceipt(visit, grant)`. Compare
that complete receipt again immediately before starting or stopping a
line. An unrelated visit, different grant or unvoiced line has no speech
receipt. Never substitute a newer visit for the captured one.

Run `bash verify.sh`. Replace a listener while reading the director on a
delayed gain, first after a pause and then after a certified stop. Both
receipts remain unchanged. A replacement during reveal must prevent a
move. A replacement during reconciliation leaves the written speaker
pending until silence. Confirm one connect and the original grant.

Restoring approval after a withdrawn first grant must leave the paused
revision untouched. The previous reservation was consumed. Only a new
director occurrence may start the line. A busy path that never granted
the call still permits a fresh attempt.

## Replacing an interval inside confirmation

Capture the Active receipt for the gain. After the director lookup,
read the journal again and require that exact revision and selection
before starting output. A later writer can own an identical frame.
The media host separately checks that no new pause occurred inside
the confirmation. A failed comparison cannot restore the old writer.
The final journal read must return a live snapshot. As with the atomic
write, the host must serialize director changes with that snapshot.

Run `bash verify.sh`. During confirmation, certify the interrupted
writer stopped and let its replacement gain and lose focus on the same
tick. The replacement leaves revision 5 paused. A fresh gain alone
may write revision 6 and play. Deliver all earlier losses, gains and
ticks, verify the original grant and one connect, then charge only the
next 200 active ms. A separate check changes only the Active revision.

## A tick during a line

A screen can still be visible after its receipt has changed. The serial
writer may refresh the expected receipt of an already playing line only
after its own visit samples an accepted tick. Read it again through that
same writer, visit and grant. Keep the original receipt on queued starts
and cuts. Do not refresh those when a line advances or focus returns.
A deferred natural drain must check the playing line's current receipt.
The voice grant can survive every one of these transitions.

Run `bash verify.sh`. A tick inside the last director read rejects that
screen snapshot. The next read succeeds at revision 2. A gain and loss
on the same tick before reveal leave revision 4 paused without revealing.
Only the fresh visit can claim 5. A superseded move cannot publish its
speaker even if the saved line remains identical. The final journal read
must be a serialized snapshot of the selected store. Real clip delivery
and durable ownership remain open.

## A delayed stop after two ticks

Retain the first receipt on a queued cut even when its reply goes missing.
Only the completion of that same playing line may follow the continuing
visit's confirmed ticks. A delayed confirmation of silence cannot issue
a second stop or release the call's grant. Check the selected opening,
speaker and elapsed time again after the final journal read. A speaker
can change on the same tick while the revision and grant still match.

Run `bash verify.sh`. Answer an incoming ring and sample 1 ms and 999 ms.
The writer rejects queued stops for revisions 4 and 5. A speaker change
during the final read also rejects 6. Another test changes the speaker
at 1:00 during a screen read, then restores the confirmed speaker and
renews focus. Old receipts cannot stop that listener. Only the supervisor
ends the reservation. A separate first-gain check prevents a stale line
from reaching output. These JVM checks use fake requests and a synthetic
journal. Clip drain confirmation and actual playback remain host duties.
