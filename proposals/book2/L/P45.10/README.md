# P45.10 · Purchase coordinator · isolated proposal

From the directory containing the L pockets use JDK 21 and JARS set to the existing
Kotlin 2.5.0, coroutines, JUnit and Hamcrest jars. Services and app compile separately.

```bash
OUT=$(mktemp -d)
set -eu
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
    java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P45.0{3,4}/services/core/src/main -d "$OUT/services.jar"
cp="$OUT/services.jar:$cp"
compile P45.10/app/src -d "$OUT/app.jar"
java -Djava.io.tmpdir="$OUT" -cp "$OUT/app.jar:$cp" org.junit.runner.JUnitCore studio.app.PurchaseCoordinatorTest
```

Create one coordinator per store session on the service writer. Use refresh at startup,
foreground and restore. Capture `begin(id)` once for a new press, before opening the
sheet. A null result means the session has retired. Pass that exact handle to
`update(attempt, state)` on every callback. A callback alone cannot grant access.
Only a complete store query may do so.
The host owns a durable, session-scoped pending indicator. Publication replaces a snapshot.
Retire the coordinator and its account-scoped storage on account change.

Require an independent verifier for the full purchased row including token, account,
package, product, state and signed proof. Disk verification remains mandatory. The
acknowledged callback must read authoritative status for that exact row from the query.
The fake uses its persistent set across host restarts. P45.04 lacks this field and
pending history. Do not infer acknowledgement from the grant on disk. A real adapter
needs authoritative status and idempotent calls to handle interrupted responses.

Twenty-three tests use synthetic data, isolated fake accounts and five injected stops. An already
cancelled caller cannot add or clear pending state or start a store query. A failed
acknowledgement leaves a verified grant on disk for retry and publishes nothing.
The late-reply test suspends ownership and acknowledgement, then cancels the caller
or replaces the session before delivering success, unavailability or an I/O exception.
In all 12 cases the original pending marker survives and no late response publishes.
Cancellation propagates and retired sessions return Rejected even for failed replies.
Two refreshes on a fresh host recover the original account with one acknowledgement.

One more test loses the reply after the store accepts the acknowledgement. A second
account starts a pending payment for the same product. On return to the original
account the host cancels the retry while checking its session, after looking up the
confirmed acknowledgement. Check cancellation on both sides of the session callback.
Both accounts keep their own markers. Two later refreshes clear only the original
marker and publish its grant without a second acknowledgement.

The unsupported-account test settles the exact pending payment, then gives the host
an empty account with a newer format header. Both the purchase callback and a reopened
host verify the receipt and reject settlement. The file and waiting marker survive
unchanged. No acknowledgement or publication occurs. The fixture then supplies the
same empty account in a compatible format. The next two refreshes produce one durable
grant and one acknowledgement, then clear the marker. This exercises the P45.03 guard.
The coordinator does not convert or replace an unsupported file. Migration remains open.

Once every row in an ownership response verifies, the original press can no
longer cancel a payment that the store reports as paid. This holds even when
the account format blocks the write or acknowledgement is unavailable. The
marker stays until settlement succeeds. The test exercises both failures
after a purchase callback and after a foreground refresh. Late events for the
same press cannot delete the marker or start another query. Two refreshes
after recovery produce one acknowledgement. A callback alone cannot retire
a pending press as paid, and a refused query cannot grant access.

The two-row settlement test retires the session during the first or last receipt check,
planning, commit, the first acknowledgement lookup, the first marker clear or publication.
Retirement during verification must stop the next verifier and the removal plan before
either runs. Keep the disk verifier pure and non-reentrant. A committed replacement and
its finish decision stay together on the writer. Retirement stops the next callback and
returns Rejected. Work already performed by the retiring callback stays in effect.
In particular, the host must scope publication to its own session. Two refreshes on
a fresh host recover both rows with exactly one acknowledgement per token in total.

To reproduce the stale event, start a press, replace its coordinator, and deliver
the old Pending to the new coordinator. Then mark a new press pending and deliver
the old Cancelled. Routing by product alone used to set and then erase the marker.
Both captured events now return Rejected without a query or publication. A newer
press for the same product, explicit cancellation, a terminal Failed event or
verified purchase in a complete query retires the prior handle. A failed ownership query preserves
the pending marker and its handle. Retirement inside the marker callback also
stops the next query.

To reproduce the separate cancellation bug, report Pending on one press, replace
the coordinator while keeping the account's marker, and cancel a new press for
that product before it reports Pending. Previously that erased the older marker
even while the store was unavailable. A cancellation now retires its own press
and clears only a marker that press set. The same rule holds on the original
host. A later verified purchase clears the marker after acknowledgement.
Closing a sheet does not cancel a pending payment.

A failed Pending write does not claim an older marker. Replay Pending on the
same live handle to retry. If a Cancelled clear throws before or after deletion,
only Cancelled may retry on that handle. A new press supersedes the retry.
The host must make both marker writes idempotent. A verified purchase retires the press
even if marker cleanup then fails. Refresh retries cleanup
before publication without repeating a confirmed acknowledgement.
A thrown write may already be on disk. Test with and without a pre-existing marker,
first on the same host and then across replacement. An unconfirmed Pending write
cannot claim the marker. A cancellation for that press or for a new press after
replacement leaves the marker in place even when the query fails. An empty query
also preserves it. Only a verified settlement clears it in this fixture. The fake's
payment handle is a test control. A product flag cannot identify a payment across restart.

Use `update(id, state)` only for an inline collector tied to one coordinator.
Forward Launching when starting another inline flow. It resets the collector's
claim to the marker without deleting the marker.
Never route delayed events through this overload or mint a handle on delivery.
Keep P45.12's session binding permanently retired even on returning to the same
account. Restore the pending marker and refresh on restart. The handle is local
to the live coordinator and cannot identify a payment across process death.

Every proof is checked before a single atomic replacement. Omitting the planner permits
verified additions but rejects unexplained losses. An installed planner returns null
to reject the entire query, even if it contains only additions. An empty RemovalPlan
explicitly accepts zero losses. For a complete, authoritative query only, pass a pure
P45.11 planner bound to this session and the original playthrough. Install its decision
in memory with a nonthrowing committed callback on the writer.

The refusal test settles a synthetic pending payment against a readable empty file.
The denied refresh preserves the file, marker and prior publication. On the same host
an accepted empty plan commits before acknowledgement and clears the marker once.
A cancellation inside a declining planner still propagates to the caller.
P45.11's earlier account-switch fixture retains its test-only exception. A mixed
adapter can now return null when its reasons fail to explain the exact missing set.

For the joint check set D and J as in P45.11. From the L pockets directory run
`bash P45.11/check.sh` with script SHA-256
`4a524798afbb133d447139e5eae40f1d190c04587e495d347ca8bfbe688c7bf6`.
This runs the 23 coordinator tests, six reconciliation tests and two standalone suites.

Keep real account switching and concurrent host callbacks, pending expiry, three-day retry scheduling,
real lifecycle, billing, P45.05–07, production P45.11–12 wiring and all holds open.
No real payment, network or signing. Unverified.
