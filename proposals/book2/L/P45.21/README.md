# P45.21 · Purchase failure drill

From the L pockets directory, set JARS to the existing Kotlin 2.5.0, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest 1.3 jars. Set D to D P39.02 and J to J54 proposals/book2/J.
Use absolute paths, Bash and JDK 21 on a filesystem with stable non-null file keys.

```bash
bash P45.21/check.sh
```

For the focused case, run `bash P45.21/check.sh --replacement`. Replace the handler
after the first click but before its launch. Offer the same product at the same
display price. Only the fresh click may reach the fake store. Replay the old launch
through failed queries, a complete empty query and settlement. Expect two admitted
presses, one launch, one durable grant and one acknowledgement.

For the four interruptions run `bash P45.21/check.sh --interrupted`. Follow the
same replacement sequence until the fake has settled the exact pending payment.
At this boundary the fake reports ownership but the grant file is still empty.
Refresh to write the grant. Stop once just before the fake accepts acknowledgement
and, in a separate run, just after it accepts but before the caller sees success.
The last two interruptions occur after the fake replies, just before clearing
the pending marker or just after it clears, before publication. In each case
the original session is still current. A late Pending, Cancelled or Purchased
callback must be rejected without a query or marker change.

Replace the session and coordinator. Reconstruct the row from the actual retained
product. With a marker the row waits for publication. Without a marker the row
uses the reverified local grant to offer delivery immediately. Replay the retired
handlers and try an offline refresh. The same grant must remain on disk without
publication, a row change or a fresh store launch.

Reconnect and refresh twice. The first case needs two call attempts in total,
the other cases each need one. Each has exactly one accepted acknowledgement,
one launch from two admissions and a delivery row on the new host. Check verified
grant bytes and file identity from the first acknowledgement attempt onward.
Both cleanup interruptions issue three clear requests. The other runs issue two.
Each removes one marker. The fake retains authoritative status for the exact token.
This drill keeps the marker in memory. P45.17 separately counts physical file
deletions. A real adapter still needs
durable markers, authoritative acknowledgement status and idempotent retry.

The full run also covers 3,120 seeded cases and 21 separate refund histories.
The first longest recovery took five attempts at seed 45210626. An interruption after
details was followed by three offline queries, an unavailable buy and a successful retry.

The runner includes P45.17's interface tests. The drill uses the P45.10 coordinator,
P45.04 fake and P45.03 on-disk store with synthetic rows. Seeds begin at 45210000.
Each of five calls (details, buy, ownership query and two token acknowledgements) gets
each of the six store failures at each of thirteen interruption points. The eight histories
toggle retained and refunded prior purchases and a second payment settled from pending.
One writer acts for one unchanged synthetic account. Only a confirmed missing prior
purchase in this fixture permits an explicit refund decision.

An interruption discards the host. The fake, grant file and test observations survive.
Only an uncharged attempt may be retried by the scripted buyer. If an interruption or
failure prevents reaching the other event, retry until both have occurred. The error
cut interrupts the failure response itself. Every other cut interrupts a successful step.
After restart the seed schedules zero to three offline queries. Count recovery attempts
from that restart through the first successful publication, including the offline queries
and any outstanding injected failure. An extra successful refresh must be idempotent.

A separate reader checks exact proof pairs. Each acknowledgement checks the receipt
on disk before the call, including rejected attempts. After the first grant the same
file must remain in place across retries and the stability refresh. Every run compares
disk, publication and result against a fresh complete query. P45.17 separately exercises
a rejected synthetic proof.

`revokedWhilePartlyAcknowledged` runs 21 separate histories outside the seeded count.
To reproduce the smallest case, buy A and B, commit both and lose A's successful
acknowledgement response. Revoke A while the host is gone. An unavailable query
must leave both grants intact. A complete query removes A. Interrupt immediately
after that commit, then restart offline again. Only B survives and needs acknowledgement.
The other cases revoke B or both, or interrupt after each of the six failures on B's
acknowledgement. A complete empty result removes both grants. The drill compares
the exact call history across all hosts because revocation also clears the fake's
acknowledgement. A final refresh must neither replace the file nor acknowledge again.

No real signature, store, account, process death, mid-write
kill, power loss or device claim. This isolated JVM compilation combines app and
services tests. Keep the actual module graph, integration, all gates and holds open.
Unverified.
