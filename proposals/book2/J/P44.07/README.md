# P44.07 · Local copies before a swap

Use a private directory for one title and one owner under the session writer.
Call `retain` with the exact verified outgoing bytes before replacing a local
save. If it throws, stop. Refresh `list` on entry. The latest three copies
remain, including those exactly thirty days old. Equal dates use write order.
A clock earlier than a recorded date suspends use pending reconciliation.
Only scan on a trusted clock. A forward jump can expire old copies.

Bind a restore press to the exact row and visit. Supply the saved local
revision, title page, player, original selection, closed session and current
host in one synchronous validity check. Retire it permanently on change.
The verifier must replay the original bytes against the exact title. The
installer must check identity and revision under the same exclusive writer
and commit or throw. Keep local bytes immutable throughout. No auto-restore
or transfer is exposed. A stale row after refresh cannot act.

Run from here with JDK 21, the existing jars in P44.04 and the checkout at
`5318a2bce38e7d2a08aaed51390d89613e977155`.

```bash
export ATOMIC="$CHECKOUT/engine/src/main/kotlin/studio/engine/save/AtomicStore.kt"
export SPACE="$CHECKOUT/engine/src/main/kotlin/studio/engine/session/FileSpace.kt"
JARS=/absolute/path/to/jars bash check.sh
```

The script checks both hashes, extracts Book 1 AtomicFile unchanged and uses
FileSpace with a temporary read-only List alias. Five tests use a memory
directory, synthetic bytes and callbacks. The automatic slot and codec are
excluded. A new copy can temporarily exceed the limit before pruning. Each
file commits independently. On an exception retire the writer, reconcile the
slot and retained copies before any further scan, then reopen. Four committed
copies block cold scans before even expired entries can be removed. Fewer
copies cannot rule out a pending swap. P44.03, P10.04 storage integration,
P10.14 session intents, verification, crash recovery and device durability
are open.
