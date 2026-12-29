# P45.07 · Ownership and delivery

Use Bash and JDK 21. Set D to D39 P39.02, J to J48 proposals/book2/J and
JARS to the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and
Hamcrest 1.3 jars. Use absolute paths. From the L pockets directory run

```bash
bash P45.07/check.sh
```

Use the five-argument access overload on every read. Supply a current authorized selection,
whole-chapter delivery state and fresh P45.03 snapshot read off the UI path. Retain P45.02
declaration order when several passes apply. Any one opens the chapter. The first is the
proposed offer. Unknown rows stay closed. No store call or price is needed.

Bind AccessReads to the exact P45.12 session via `session::current` and
load that account's local file on a background dispatcher. Keep one binding
per selection on the service writer. Begin refresh on that writer before
dispatching the disk read. A newer refresh supersedes the old one, even if
the newer read fails. Recompute the row from the current selection after
the read. Use the same verified ownership for the row and for delivery.
A false return means discard the result. Cancellation and read errors
propagate without publishing.

Publish synchronously on the writer. Do not suspend, switch sessions or
retain the supplied ownership in this callback. Use the two-argument
select with increasing epochs, after filtering release. A stale denial
can stop newer work even when its epoch would be rejected by the owner.
Rescan and drain withdrawn operations through that owner. The raw access
and select overloads have no lifetime guard of their own.

Retire the binding before changing ownership or replacing the selection,
profile, save or pack. Withdraw old work on departure. Create a new binding
even when returning to the same account. For P45.11 pass the exact current
play and policy to the decision only. Retire play on completion or replacement.
A refund can preserve the right to finish the installed chapter. It cannot
grant a download. A purchase refresh alone must not retire play.

These are isolated synthetic JVM checks. Actual lifecycle wiring, selection
authority, production receipt verification and timing, P45.06, UI, durable
recovery, integration and all gates remain open. Unverified.
