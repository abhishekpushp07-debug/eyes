# P45.12 · A new phone

From the L pockets directory use Bash and JDK 21. Set D to D35 P39.02, J to
J44 proposals/book2/J and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest jars. Use absolute paths.

```bash
bash P45.12/check.sh
```

Keep one RestorePurchases.Sessions on the service writer. For each new store
session, including a return to the same account, call `sessions.replace(::leave)`
before building its coordinator. Bind the hook to that account's host. On exit,
`leave` must synchronously retire the active P45.11 playthrough and discard its
policy without throwing. A host with no play can use `replace()`. Retiring a
session or replacing it runs its hook once. Reentrant replacement wins. A
delayed retirement cannot close a newer session.

Pass session::current to P45.10 and to RestorePurchases.start with
coordinator::refresh. Start independently of cloud saves or local playback.
Use session.retire on departure. Reuse the binding when recreating just the
coordinator. The fixed-session overload requires cancellation before replacement.

Offer and settings call restore on the same instance. Report purchased() only
on success. An unavailable store leaves cached ownership intact. Removing a
purchase requires an explicit reason from the same complete query. A hidden
older purchase cannot be silently erased by a new catalogue. A retired first
callback is suppressed and a retired manual request returns Rejected.

Keep storage account-scoped. An acknowledgement may already have reached the
store before replacement. Reopen the account file and check token status with
the store. Never copy ownership or a finish exception into progress. Before
replacing a save or profile, call the host's `leave` directly. A purchase
refresh alone preserves play. The session guard neither cancels transport nor
persists a playthrough.

The six synthetic service tests include separate progress at Episode 4 and
replacement from inside a retirement hook. Six app tests use P45.10 and P45.11.
To reproduce the stale callback, pause acknowledgement after a refund commits,
retain the original play and policy, then switch accounts. Checking a fresh
playthrough alone misses the bug. With the previous unbound `sessions.replace()`
the captured pair still gives Ready. With `sessions.replace(play::retire)` the
same callback needs the pass immediately, on return and after acknowledgement.
The new purchase stays on disk and the purchase count excludes an internal grant.

Two tests change the host inside P45.10 publication. Replacing progress during
a manual refresh closes both captured policies and preserves the purchase result.
Replacing the account during the first query suppresses that result and keeps
the original progress bytes. The synthetic save contains only progress.

Keep real billing, proof verification, catalogue migration, durable finish recovery,
P44.11 cloud installation and save integrity, lifecycle, UI wiring and all gates
open. Isolated JVM evidence only. Unverified.
