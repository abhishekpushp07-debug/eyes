# P47.06 · Under the system's own limit

Isolated JVM proposal for `:platform`. Retains H25's overlay and one-version policy.
Twenty checks cover the local decision, scan completeness, interrupted updates and pressure.

After the first frame, use one serialized owner. Supply the most recent checkpoint and
read the entire interval from its exclusive boundary through the new inclusive boundary.
P46.13 must classify memory-limit exits and their producing versions independently.
Duplicate observations within one read share an equivalence label. Never join batches,
persist their labels or turn them into event IDs. Drain the read and require the source
to confirm the exact request under current authority, even after two qualifying exits.

Two distinct exits in one complete read can lock the version. To count another singleton
on a later start, the source must attest to the exact saved history and uninterrupted
coverage. A Separation excludes every previous contributor in a later day window.
SameDay requires independent local evidence of either a new event after the cursor or
a replay already covered by it. Its temporary bounds must agree with the request and
stay on the cursor's UTC day. Clock values, labels and day-only diagnostic rows cannot
establish that fact. A reset, rebase or coverage gap invalidates the proof. Restore
coverage before comparing again. The elapsed limit of 86,400,000 ms applies only to
the comparison. Do not truncate the startup read.

Use applyStartup for committed decisions. Unsupported means the complete read cannot
settle a possible second exit. Null means stale or missing confirmation or a failed
transaction. On either result or interruption reload the committed state, retain its
same-version forceLighter decision and retry from its boundary with a fresh request.
Never advance past an ambiguous observation. Raw onStart overloads are fixture helpers.

The store must condition each replacement on the exact prior snapshot. Save history,
the boundary and the pending notice together. Consume a pending notice and append it to
the internal log in the same transaction. A retry can recover a pending notice without
a second read at the same boundary. A later clean retry still honors the first exit.
Upgrades retire the old policy. Return the Start to the session without logging it again.

The tests use a synthetic source and an in-memory transaction callback. Real P46.13
authority, durable atomic storage, startup wiring, the internal log, UI and phone
rehearsal remain open. Preserve P47.05, P46.13, P25.25, owner GO, the approved immutable
P26.01 and the P42.25 GO hold. No integration, ledger or acceptance credit.

With JDK 17+, Kotlin 2.5.0 and JUnit 4.13.2 jars under `lib/`, run
`bash K/P47.06/run.sh lib build-limit` from the staging root. The output directory must be
new. A temporary four-tier enum stands in for P47.02. Optional third argument locates P47.05.
