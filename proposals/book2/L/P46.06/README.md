# P46.06 · Local file queue

Isolated JVM proposal. Run from the directory containing the pockets with KC set to the local Kotlin
distribution. The test creates and removes a unique directory under build/l3. A child JVM exits with
code 79 after syncing a staging file and before replacing the old snapshot. The parent verifies restart.

```sh
mkdir -p build/l3
"$KC/bin/kotlinc" P46.02/services/core/src/main P46.04/fixtures P46.04/services/core/src/main \
  P46.05/services/core/src/main P46.06/services/core/src -d build/l3/06.jar &&
java -cp "build/l3/06.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.BatchQueueTest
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
and corrupted data. A checksum detects accidental damage. A damaged snapshot is discarded with
one local fault signal and no bytes returned. Unrecoverable corruption can lose deletion references.
The checksum does not authenticate data.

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
