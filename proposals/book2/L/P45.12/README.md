# P45.12 · A new phone

From the L pockets directory use Bash and JDK 21. Set D to D27 P39.02, J to
J38 proposals/book2/J and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest jars. Use absolute paths.

```bash
bash P45.12/check.sh
```

Keep one RestorePurchases.Sessions on the service writer. Call replace before
building a coordinator for each store session, including a return to the same
account. Pass session::current to P45.10 and to RestorePurchases.start with
coordinator::refresh. Start independently of cloud saves or local playback.
Use session.retire on departure. A delayed retirement cannot close a newer
session. The fixed-session overload requires cancellation before replacement.

Offer and settings call restore on the same instance. Report purchased() only
on success. An unavailable store leaves cached ownership intact. Removing a
purchase requires an explicit reason from the same complete query. A hidden
older purchase cannot be silently erased by a new catalogue. A retired first
callback is suppressed and a retired manual request returns Rejected.

Keep storage account-scoped. An acknowledgement may already have reached the
store before replacement. Reopen the account file and check token status with
the store. Never copy ownership or a finish exception into progress. The host
must retire P45.11's playthrough and policy on exit, save or profile replacement.
The session guard neither cancels transport nor persists a playthrough.

The five synthetic service tests include a separate progress file at Episode 4.
Four app tests use P45.10 and P45.11. During a suspended acknowledgement, the
old pass is refunded, a new pass is on disk and an internal grant is excluded
from the purchase count. A second account stays empty. Returning to the first
uses fresh ownership. The original finish exception cannot open a new playthrough.

Keep real billing, proof verification, catalogue migration, durable finish recovery,
P44.11 cloud installation and save integrity, lifecycle, UI wiring and all gates
open. Isolated JVM evidence only. Unverified.
