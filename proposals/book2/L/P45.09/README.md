# P45.09 · Purchase progress

Isolated title-page row. Use JDK 21 and set JARS to the existing Kotlin 2.5.0
compiler, coroutines 1.11.0 and companion jars. From the L pockets directory run

```bash
bash P45.09/check.sh
```

Resolve the pending line and each failure reason through the lexicon. Use one row per
product and title session. Capture the exact enabled offer when rendering Buy.
On an explicit press, call `pressBuy(sheet, offer)` on the sheet writer. Reading
`sheet.visible` anew in the callback can make an old button buy a different offer.
Forward a non-null attempt to the coordinator once. Deliver that attempt's store
states on the same writer. Cancellation clears the line. Only this row changes.

To reproduce the old failure, queue a press, withdraw the price, dismiss and
reopen with the same product and price. The sheet-only call submitted the new
offer. After a failed purchase, replaying the old press also submitted a fresh
retry. The test checks that a rejected press leaves both the row and the sheet
unchanged. Only the newly rendered button may consume the replacement.

Dismiss the sheet before navigation, an access change or session replacement.
The host must retire old callbacks and check the account again at dispatch.
Withdrawing an offer cannot cancel an already submitted payment.

On reopening, pass the product from the host's existing account and title marker as
`restoredPending` before the first query. Render `row` directly. A matching marker,
Pending or a matching purchase keeps confirmation visible until the coordinator
publishes verified purchase ownership. Empty snapshots, build grants and failed
queries cannot settle payment. Only feed successful publications to `ownership`.

While live, route an explicit cancellation through the original offer and the
coordinator's captured handle. A failed callback retires that handle. After restart,
capture the initial row before a cancellation request. Call `cancelPending(id, marker)`
only on authoritative cancellation for this opening after clearing the host marker.
Never translate a settlement's marker removal into cancellation. No cross-restart
cancellation transport is assumed. The tests use synthetic proofs and the fake store.

Still open are production coordination, durable recovery, cancellation transport, store
account or title changes, lexicon, installed-episode navigation, Android rendering
and both BuyProgressShots cases. P45.08 is a draft. All holds stand. Unverified.
