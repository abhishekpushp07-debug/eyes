# P46.06 · Local file queue

Isolated JVM proposal. Run in Bash from the archive root with JARS pointing to the installed
Kotlin 2.5.0 jars. The queue test halts child JVMs with status 79 between sync and atomic
replacement during append and retry cancellation. Its temporary directory is under build/l3.

```sh
set -eu
p=proposals/book2/L
out=build/l3
mkdir -p "$out"
compiler() {
  java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -cp "$JARS/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror "$@"
}
compiler -classpath "$JARS/kotlin-stdlib-2.5.0.jar" "$p"/P46.04/fixtures \
  "$p"/P46.{02,04,05}/services/core/src/main "$p"/P46.06/services/core/src -d "$out/core.jar"
java -cp "$out/core.jar:$JARS/*" studio.services.core.BatchQueueTest
```

The snapshot is at most 262,144 bytes including the checksum, framing and deletion references.
It holds at most 200 pending bodies across both purposes. Their ages must be below seven days.
A sent reference survives withdrawal, occupies 25 bytes and expires at 30 days. References take
precedence over unsent bodies when space is tight. An append returns false if it cannot fit even
after evicting all older bodies. The fake clock uses nonnegative day numbers. Retention assumes a
trusted day. On rollback, preserve deletion references and drop future-dated bodies. Expiry runs
on access. No clock, networking or background service is started by the queue.

The test wires AppConsentStore directly to clear and compares the file byte for byte after withdrawal.
It also checks a stale reference after re-grant, duplicate and oversized inputs, the three limits,
and corrupted data. Bad framing or a bad checksum discards the entire snapshot with one local
fault signal. Unrecoverable corruption can lose deletion references. The checksum does not
authenticate data.

The duplicate-ID test joins two synthetic queue snapshots and recomputes their checksum.
A usage body may precede its own reservation. Any other repeated ID raises one fault for the
snapshot and loses all bodies under that ID. Unrelated rows survive. Keep at most one existing
deletion reference per ID, using its latest recorded day. A repair never invents a reference or
refreshes its date. Reopening the rewritten file must raise no further fault. An unrelated
reference and a genuine reservation cannot be distinguished if they have the same ID and shape.
Writers must continue to generate fresh IDs.

P10.04, P46.05 and upstream holds remain open. The JVM disk implementation is a test adapter.
Production must provide bounded reads, cleanup of abandoned staging files, durable atomic replacement,
and a local fault signal without payloads. File failures must leave sending disabled and retry pending
purges. Keep the final consent check, body lookup and admission on one writer. Use only validated,
encoded bodies. This proposal includes no sender or deletion transport.

On a validation rejection, discard only the matching purpose and batch without saving a sent ID.
For an explicit deletion, clearPending removes both queues in one replacement. Call forget only
after confirmation, with the exact sent references covered by that response. Other references survive.

In an app supporting deletion use the three-argument constructor with a live deletion flag.
The two-argument overload is for callers without deletion. The guarded queue rejects appends
and hides both pending lists and selected bodies during recovery. Cleanup and sent references
remain accessible. Use the same writer for flag updates, final lookup and dispatch.

A usage reservation stores a body-free deletion reference before a possible send. The bound
budgets an extra 25 bytes per usage body including its reservation. The reference can outlive an
expired or withdrawn body. Retry refreshes its day without extending the body's lifetime.
Remembered IDs include uncertain attempts and do not prove receipt. A first rejection may
retire its reservation. A rejection on retry cannot rule out a previous delivery.

For synchronous admission use selectUsage, reserveUsage(selection) and usageBody(selection)
on one app-scoped queue. Only the opaque selection and grant cross the gate. Removing a
selected entry invalidates its selection even if identical bytes and the ID return. Call
`cancelUsage` only before dispatch. It removes a first reservation or restores the previous
day of that exact retry reference, even after withdrawal. Expired references stay gone.
Unrelated edits preserve the selection. No generation is serialized.

A day 10 timeout expires on day 40 even after a cancelled day 11 retry. If the process dies
before cancellation commits, the day 11 reservation survives until day 41 because a restart
cannot rule out dispatch. Neither a retry nor a successful reply moves its date backwards.
Keep IDs unique across writers and restarts. Reopening a queue invalidates this protocol
unless the old sender is stopped first. Never write through a second instance.

Settle a usage reply with `finishUsage(selection, accepted)` on that writer. One edit removes
only the selected body and updates only its original reservation. Success refreshes that
reference to the reply day even after withdrawal or body expiry. A first rejection removes
the reference. A rejection on retry keeps it. Replaced or deleted references stay untouched.
Do not settle a delayed usage reply with the ID-only `accepted` or `discard` methods.

Use withDeletionSelection on that same queue for synchronous deletion. The selection only
shrinks. Each successful edit drops expired, removed or replaced references from it.
Even a same-day reservation retry with identical bytes replaces the original reference.
Intersect the acknowledgement with the live selection before calling forget. Leave the
selection on return or failure. A new trigger selects the references still on disk.

At startup P46.15 calls `selectCrashes()` once on the same writer. Each selection
identifies one pending diagnostic. `reserveCrash` replaces that exact body with its
deletion reference and returns the bytes only after commit. Removal, expiry or a
replacement invalidates the selection, even if identical bytes return under the same ID.
Check `currentCrash` immediately before dispatch. Pass that selection to `finishCrash`
once. A refusal retires only its own reference. A new startup invalidates old selections.
Keep production IDs unique. No selection is written to the file.

Wrap each synchronous transport call in `withPost` on this same writer. While any call is
outstanding, `withDeletionSelection` returns false without submitting IDs. The marker
and references survive for the next trigger. Only the count is process-local. After an
interruption the collector must still serialize late writes against deletion.

After reading a reserved body or reference, sample the send conditions again.
On the same writer, currentUsage and ownsCrash then check object identity
without reading storage or the clock. Neither replaces a storage or expiry
check. The test replaces a reservation under the same ID, clears a body
and reopens the file. No old selection transfers to the replacement.

A usage selection carries the body's original write day across the gate. Call
`freshUsage` after the final window and before the exact grant and reservation
checks. It samples the day once without reading the file. Widening before
subtraction rejects a rollback even from Int.MAX_VALUE to Int.MIN_VALUE.
Only cancellation tolerates a still-negative clock. In that case it discards
the selected unsent body and undoes only its own reservation, preserving
unrelated rows and the date of any earlier uncertain delivery. Expiry of those
other rows resumes on the next valid day. A nonnegative rollback still drops
future bodies. The production clock must supply trusted nonnegative days.

On this single writer, a synthetic day read may itself replace a selection.
To reproduce, select and reserve one usage body. In the callback for the
settlement clock, clear the body and reference, enqueue identical bytes under
the same ID, and select and reserve the new entry. Finish the old attempt.
The replacement must still own its body and reference. A late cancellation
or an old read must leave it intact too. BatchQueueTest.clockReplacement also
repeats the comparison for reserving and refusing a diagnostic, and for
acknowledging a deletion after the caller copied the selected IDs. Storage
must remain single-writer and non-reentrant through atomic replacement.

Use a fresh selection for each attempt. A successful reservation consumes its ticket,
even if cancelled. Reentering reserveUsage with that ticket on the day callback must
yield a single reservation. A nested selection or claim takes precedence over an
outer selection still waiting for the date. The same rule protects a nested diagnostic
startup. A cancelled first attempt leaves no reference. An uncertain retry keeps
the date of the earlier attempt.

The pending flag is a pure, immediate read on this writer. Recheck it after the day
callback. Track a completed purge separately for each purpose, including an empty
purge, so a pending append cannot restore withdrawn bytes after the marker clears.
An unrelated diagnostic purge must leave usage eligible. These markers are local
to this queue instance. A failed file write still requires host recovery. Keep
storage and fault reporting non-reentrant throughout each snapshot operation.

To reproduce an interrupted cancellation, run BatchQueueTest.interruptedRollback via
the test main above. Reserve on day 11 with or without a day 10 timeout. Throw an
IOException after syncing the staged cancellation, before moving it. Stop that writer.
A new writer on day 12 discards staging, treats both attempts as uncertain and
ignores the old ticket. Withdraw usage, cancel the day 12 retry and verify that the
diagnostic remains. The deletion ID survives day 40 and expires on day 41.
