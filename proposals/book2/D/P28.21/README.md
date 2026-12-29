# P28.21 · Call focus and recovery

Partial synthetic JVM proposal. From this folder run `bash verify.sh` on JDK 21 with LIB pointing to the pinned Kotlin 2.5.0 and JUnit 4.13.2 jars. The script includes neighboring incoming, connected, lapse, reply and accessibility regressions. BoundRecoveryTest is a cross-module harness only. It binds the P28.09 graph, gives P28.06 the actual duration and original option indices, then drives P28.12 ring and haptic requests. The five supported deadlines each exercise decline, timeout, message and answer. No compiler dependency belongs in the app.

## Fresh writer

The serial authority selects one occurrence, opening, offer and original timeout index independently of both display saves. For a timed choice supply the original zero-based indices as decimal option IDs, including the separate timeout target. Untimed choices stay held. Only an independently authorized initial or quiescent receipt may be Paused. Rebuild the selector from ordered facts and match the exact frame. Call `recover` once per fresh writer with that key, saved frame, journal and monotonic millisecond clock. Never use a save to create authority or call `authorize` as a recovery fallback.

The journal and clock adapters are synchronous, nonthrowing and nonreentrant. Return null for an unknown selection, false for a rejected or uncertain write and a negative clock sample for unavailable time. The journal must atomically compare the entire selected receipt and advance its revision. The visit claims it before playing. Pass one tick or gesture to `sample`, open a message with Message and confirm separately. Loss samples the final active interval, closes the sheet, requests silence, then checkpoints Paused. Discard the writer. A fresh visit starts a new cycle while the original ring timer keeps the elapsed prefix. Connected recovery checks the original speaker, line and elapsed time. The director owns outgoing MoveOn.

Only a successful transition to Spent after confirmed silence permits submission. A lost reply never permits retry. If the clock regresses, authority disappears, silence fails or a write is uncertain, stop and reconcile independently. An Active record left by an abrupt kill needs external confirmation of prior silence and a current checkpoint before another Paused grant. Use `recoverAfterDeath` on a fresh writer only after an independent supervisor has irrevocably fenced the old process and silenced its audio. DeathJournal must report that exact stopped revision, including the last committed active time, or null. Never mirror selected() as proof. The first successful gain atomically advances the selected Active revision without an intermediate unlock. Competing visits and stale certificates cannot gain. Resume the committed frame, discard any sheet and restart ring audio from the beginning of a cycle. Time since the last committed sample cannot be inferred from wall time.

The JVM journal is in memory. Disk durability, real process fencing, Android focus and process-death delivery, real sound and vibration, P23.07 and P14.20 remain open.

## Retained writer

For unchanged in-process hosts the director supplies active deltas to `Focus.advance` and withdraws before changing segment. A newly revealed line retires the old listener. Request fresh focus after each loss or line change. The message sheet alone may submit its option. Keep sampling while it is open. Timeout wins an exact tie. A stale sheet spends no time. The independent writer and grant must outlive both restored views.

Audio callbacks are synchronous, nonthrowing and nonreentrant. A null frame requests silence. Return true only after confirmed silence. A rejected start must leave silence. Keep the same selected audio occurrence across focus changes. The device script is pending. Preserve P25.25, Book 1 owner GO, approved immutable P26.01 and all later holds.

## Recovered actions

On the same serial writer, check `visit.matches(host, key)` against the independently selected
key before presenting or dispatching actions. Retain the non-null `visit.reply` identity for
each open sheet. Before confirming or cancelling, require the very same identity. Never persist
it. Cancellation commits elapsed active time and timeout wins a tie. A missing or changed
receipt disables actions. Keep the host tick and focus-loss handling running independently.

For an independently authorized performed end, check the live prompt and the exact writer
selector with `host.owns(selector)`. Call `visit.finishConnected(host, key)` before submission.
It samples the final interval once, stops audio and compares the full active receipt when
writing Spent. Only true permits dispatch. On an uncertain result reconcile externally.
Neither a restored line nor an active visit supplies a performed-end prompt.

An incoming press, confirmed message or timeout retains the final sampled frame across withdrawal.
The writer requests silence, compares the entire active receipt and writes that frame as Spent
before dispatch. A changed option or failed stop holds the input. The synthetic clock checks
8,999 and 9,000 active milliseconds on a nine-second choice, including two rolled-back views.

## Cold recovery with an indexed P28.10 message

Set `Key.directReply = true` on the original writer before issuing the first receipt for an
indexed reply. Keep this key through every checkpoint. The journal comparison rejects a
restored key with the flag removed. The default preserves older unindexed controls and their
accessibility probes. It provides no direct-message verification.

Implement `ReplyJournal` on the same serial journal as the focus receipt. For abrupt death
also implement `DeathJournal`. Keep the immutable P28.10 `CallReplies.Line` outside screen
saves and return it from `original`. Independently resolve that option from the current
selection, direct caller thread and exact label equal to the effective say text in `resolve`.
Return null on uncertainty. Both lookups must remain available through the terminal write.
The display save and receipt store neither text nor a thread. Persist no sheet or gesture.

Recover and gain once. Keep sampling and handling loss even if lookup fails. On a fresh
message press use `visit.openReply()`, then read `sheet.text` for each render. Use only
`sheet.choose()` and `sheet.cancel()` for that sheet. The older Message, confirm and cancel
paths cannot act on this binding. Never call `CallReplies.authorize` a second time.
One spent receipt allows at most one submission. If the lookup changes during silence or the
terminal write is uncertain, reconcile outside the visit. Delivery still requires the exact
committed caller line and declined row from P28.10.

Reproduce with `bash verify.sh`. In `coldReplyRequiresAnotherGestureAndUsesTheOriginalIndexOnlyOnce`,
open at 3,000 ms, lose focus at 3,500 ms, wait 90 seconds and restore from two copies.
Only one gains. Reopen and confirm at 8,999 ms to submit option 2 once. A separate certified
death case confirms at 9,000 ms and sends Timeout. All journals, receipts, selection changes
and audio requests here are synthetic. The typed sheet still needs Android and accessibility
wiring. No device run or durable recovery claim.

## Covered reply at the deadline

Keep the focus clock running while the reply covers the controls, including when its direct
mapping disappears. A missing label makes confirmation inert. The next tick or focus loss
uses at most the unspent ring budget, even if the callback arrives late. After silence and
the terminal write, dispatch only if the selector still rings for that opening. A replacement
from the same caller cannot receive the previous input.

Run `bash verify.sh` with the pinned jars. In BoundRecoveryTest, restore 3,500 active ms of a
nine-second choice and open the sheet at 8,999 ms using P28.23. Remove the binding. Sample
at the deadline or lose focus 137 ms late. Both paths must stop the P28.12 fake tone and
vibration and send one Timeout at 9,000 active ms. The maximum clock sample must do the same.
Device timing, real audio and vibration remain unverified.

## Replacing a call during an acknowledged write

Re-read the entire selected receipt after each successful compare and replace. Losing the
selection or finding a different revision closes that visit, even if the caller, question
and elapsed time are unchanged. A positive return from the storage adapter confirms that
the write happened. It cannot establish which occurrence still owns focus or a submission.

An active claim must still match after audio starts. On replacement, the old listener asks
its own media occurrence to stop and leaves the new receipt alone. Keep these reads and
effects synchronous on the one writer. A stored but unconfirmed terminal decision remains
spent. Do not retry it. Storage durability and the device run remain open.

## Moving from a recovered line

The director calls `visit.pauseConnected(host, key)` on its serial writer before
advancing the revealed line. This samples the last active interval, retires focus,
confirms silence and compares the full Active receipt. Use only the returned Paused
receipt for the next compare and replace. On null, hold and reconcile independently.
Reading back an identical pause cannot confirm a lost acknowledgement.

Run `bash verify.sh`. At 850 elapsed ms and 350 active ms, gain then pause 150 ms
later. Expect one stop before revision 2 at 1,000 elapsed and 500 active ms.
A rejected stop or a stored pause whose acknowledgement was lost returns no receipt.
