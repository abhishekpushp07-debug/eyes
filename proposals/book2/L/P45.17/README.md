# P45.17 · Purchase interface boundaries

Use Bash, JDK 21 and a scratch filesystem with stable non-null file keys.
From the directory containing the L pockets, set D to the absolute path
of D45 P39.02, J to J54 proposals/book2/J and
JARS to the existing Kotlin 2.5.0 compiler, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest jars.
Use P45.04 with `FakeStore.forSession`.

```bash
bash P45.17/check.sh
```

Twenty-eight isolated JUnit checks join the draft offer, progress, coordinator, disk ownership,
restore, access, revocation and delivery models. The suite uses one synthetic account, one
pass, two neutral units and an exact fixture match for proof verification. The first unit
is preinstalled. Only the second can be fetched. It has one four-byte file. The test marks
its exact version verified after the scripted verification event, rescan and consumption.
When ownership covers the unit, the aggregated access answer must also match J54's whole
chapter answer. No transport status or byte count can replace that local marker.

A fresh host supplies the stored product to P45.09 before startup. The row itself
blocks another offer. There is no separate waiting flag. A retired session rejects
requests before querying. Failed and empty queries leave a pending payment untouched.
Reopening both before and after settlement exercises these boundaries. Seven queries
including startup yield one acknowledgement and one fetch on three successful paid
replies. A bad proof leaves the row pending with no access.

The host captures one P45.10 handle before launching the store and binds its callback
to the original offer. Three additional checks exercise the live host.

- Fail ownership queries from launch through Pending, then settle the same payment.
- Deliver a Purchased callback without a verified settlement during a query outage.
  An explicit cancellation still clears the marker and the row during that outage.
- Cancel a pending payment, start a second one and replay the first callbacks.
  The retired handle cannot query, clear or replace the marker. Only the second
  fake payment can settle.

Two checks inject marker I/O failures on that writer. Interrupt a cancellation
before or just after deletion. The host keeps the waiting row and refuses a new
offer while the clear is unconfirmed. Delayed callbacks cannot release the row.
Once the same cancellation retries the clear successfully, the offer can reopen
even if the following ownership query fails. The second check writes Pending and
then throws. A cancellation cannot claim the surviving marker. An empty refresh
on a new host leaves the row quiet. The exact fake payment still settles, fetching
the unit once and acknowledging once without another press.

Four more checks exercise replacement and cancellation. To reproduce the stale row,
buy pending, reopen, revoke the fake payment, call only P45.09's `cancelPending`
with the opening row, then reopen again. The row had returned to Offer but the
old marker brought back the waiting line. The test host now captures the opening
row and the still-running fake's exact pending attempt. On the same writer an
explicit cancellation verifies both and the current session, revokes the pending
entry, deletes the marker and only then resets the row. This survives reopening
while ownership queries are unavailable. A retired opening, another press or a
settlement before refresh invalidates that cancellation. An empty query cannot
cancel anything. Separately, replacing the host during Launching leaves the
scripted outcome untouched because each host uses its own P45.04 binding.

Seven further checks replace the host around a marker failure.

- Revoke the fake payment, then interrupt cancellation before or after deletion.
  Each cut replaces the host once inside the failing write or once on return.
  The retired callback returns Rejected. A current caller gets Error. Offline
  and empty queries cannot identify an orphaned marker. Keep that row quiet.
  With no marker and no payment, allow a fresh press. The retired callbacks
  cannot query, clear its marker or settle it with the old payment handle.
- Fail the Pending write before any marker reaches disk. The still-running
  fake provides its exact pending handle. This blocks a duplicate press while
  ownership queries fail. It cannot authorize cancellation without a matching
  opening marker. The original handle can settle once.
- Settle a pending purchase and fail marker clearing on either side of deletion
  after acknowledgement. Replay the original callbacks before and after host
  replacement. With a surviving marker the row waits for successful publication.
  Without one the reopened row uses reverified local ownership immediately.
  Store queries fail while the synthetic delivery channel remains available.
  Two successful refreshes leave one launch, one acknowledgement, one fetch,
  one physical deletion and unchanged grant bytes and file key. Repeated
  idempotent clear requests do not count as extra deletions.

Two checks interrupt `cancelRestored` after the fake revokes its exact payment.
The same marker writer now counts and interrupts both cancellation paths.
An I/O failure before deletion leaves a marker with no payment. A failure
just after deletion leaves neither. Both leave the original row waiting.
Reopen offline, then return a complete empty result. The orphan still blocks
another press. Only the marker-free opening allows a new one. Replay the old
callbacks and restored cancellation before and after that press. Only its new
payment can settle. Three clear requests remove two distinct markers in total.

The fake alone supplies live payment identity and acknowledgement status.
Reading a verified local grant never records or implies acknowledgement.
No coordinator handle crosses recreation. The unfinished clear is known only
on the live host. Real cancellation after restart, marker recovery across
interrupted writes, payment identity and expiry remain open.

A second install has separate storage and no progress. The refund cases first assert
P45.10's rejection of missing purchases without a removal plan. A separate, successful, complete empty query
then exercises P45.11 explicitly. Production reconciliation and atomic publication remain
open. A failed query alone never authorizes removal. Never use the test's constant account
or file assumptions in a real session.

This compiles as a single test module to access J54's internal fake. The progress bytes are local
completion ordinals only. The surface assertion checks a model call and sheet visibility.
Keep the real module graph, coordinator lifecycle, cryptographic verification, engine
selection, delivery channel, P45.16, P44.20, actual saves, twin world hashes, Compose
observation and the full PurchaseUiTest open. All gates and holds remain. Unverified.
