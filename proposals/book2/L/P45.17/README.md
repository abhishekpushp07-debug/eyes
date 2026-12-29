# P45.17 · Purchase interface boundaries

Use Bash and JDK 21. From the directory containing the L pockets, set D to the absolute path
of D P39.02, J to J40 proposals/book2/J and
JARS to the existing Kotlin 2.5.0 compiler, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest jars.

```bash
bash P45.17/check.sh
```

Thirteen isolated JUnit checks join the draft offer, progress, coordinator, disk ownership,
restore, access, revocation and delivery models. The suite uses one synthetic account, one
pass, two neutral units and an exact fixture match for proof verification. The first unit
is preinstalled. Only the second can be fetched. It has one four-byte file. The test marks
its exact version verified after the scripted verification event, rescan and consumption.
When ownership covers the unit, the aggregated access answer must also match J40's whole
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

The fake uses revoke to drop the pending entry before an explicit cancellation.
A real cancellation source after restart, marker recovery and expiry remain open.
No in-memory handle crosses process death.

A second install has separate storage and no progress. The refund cases first assert
P45.10's rejection of missing purchases without a removal plan. A separate, successful, complete empty query
then exercises P45.11 explicitly. Production reconciliation and atomic publication remain
open. A failed query alone never authorizes removal. Never use the test's constant account
or file assumptions in a real session.

This compiles as a single test module to access J40's internal fake. The markers are local
completion ordinals only. The surface assertion checks a model call and sheet visibility.
Keep the real module graph, coordinator lifecycle, cryptographic verification, engine
selection, delivery channel, P45.16, P44.20, actual saves, twin world hashes, Compose
observation and the full PurchaseUiTest open. All gates and holds remain. Unverified.
