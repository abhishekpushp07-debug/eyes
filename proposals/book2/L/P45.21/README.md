# P45.21 · Purchase failure drill

From the L pockets directory, set JARS to the existing Kotlin 2.5.0, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest 1.3 jars. Set D to D22 P39.02 at dc6a02a0329817ec3ca7da5bb31c2ac69b95d1e2 and J to J34 proposals/book2/J.
Use absolute paths, Bash and JDK 21 on a filesystem with stable non-null file keys.

```bash
bash P45.21/check.sh
```

The isolated run passed nine JUnit tests with 3,120 cases and zero invariant violations.
The first longest recovery took five attempts at seed 45210626. An interruption after
details was followed by three offline queries, an unavailable buy and a successful retry.

The runner includes P45.17's eight interface tests. The drill uses the P45.10 coordinator,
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
a rejected synthetic proof. No real signature, store, account, process death, mid-write
kill, power loss or device claim. This isolated JVM compilation combines app and
services tests. Keep the actual module graph, integration, all gates and holds open.
Unverified.
