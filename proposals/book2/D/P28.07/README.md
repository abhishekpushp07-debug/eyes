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

Keep the original writer until the director settles the change. If `advance` returns
null, call `reconcile()` on that writer after reacquiring the independent director
selection. The writer computes the old position, exact next binding and expected
silent revision before the write. It makes the change available for reconciliation
only after the journal returns a Boolean, including false for a lost reply.
An exception or process death before return leaves no pending change. The writer
accepts the new speaker only once, while the original selector still shows the exact old position and
the complete selected receipt and binding agree. It neither reveals again nor
writes another revision. Missing facts or replacement leave playback on hold.
A new writer reconstructed from either save has no pending change to reconcile.

Run `bash verify.sh`. Lose the write reply after storing L3 at 59,975 ms. The old
selector still shows L2's speaker. Reconcile after 90 seconds, gain on the original
voice reservation and sample 25 ms later. L3 alone appears at 1:00 with 500 active
ms and one connect cue in total. At the same tick, a stale L2 selection or a
different audio occurrence, mapping, receipt or selector position must hold.
This covers interrupted publication on a retained serial writer. Death of that
writer still requires independently persisted director facts.
