# P39.14 · When the hour comes

Partial JVM proposal for the app. One serialized host owns the selected checkpoint, exact next
episode key, occurrence, record and receipts outside both restorable copies. Issue an Occurrence
only at a trusted new finish. Keep its initial interval even after a clock rollback. Only this
writer through the coordinator may change its fields. Return null from current on uncertainty.
Issue a new Visit on restore, keep the same retained occurrence and invalidate old gestures.
Never reconstruct authority from a save, notification, alarm or equal record.

Supply P39.04 nextOpen for the initial end and explicit hour edits, and effectiveEnd for the cap.
Use foreground on entry or a clock change. Pass openNow for a free exit or turning live off.
A true result means state changed or a handoff was attempted. A changed hour can keep the same
alarm time but change how the next clock shift is capped. No notification controls story access.

Use synchronous writer callbacks. Schedule replaces the gate and the title's alarm, mapping
each new Wake identity to a fresh increasing platform ID. Use the adjusted interval if the
deadline has moved before the original start. Resolve an alarm to its exact retained Wake.
Dispatch once through the platform budget, which owns quiet shifts. Clear removes the gate,
alarm and notification. A start still requires a fresh eligible handover and independent
one-use grant. Reconcile ambiguous schedule, dispatch and clear results before proceeding.
A spent dispatch proves an attempt only. Never replay it after a lost reply.

For restart, the independent writer seeds Receipt(key) once at a trusted finish, never on
a missing read. The immutable key includes a never-reused occurrence ID. Obtain authorized
from fresh pack, handover, checkpoint and policy selection. Obtain Journal.selected separately
from the protected writer. Neither input may come from either save. A missing or mismatched
input holds. The four-argument Occurrence constructor is only for in-memory fresh finishes.

Journal.replace must compare the entire prior receipt and selection, commit atomically outside
both saves and acknowledge only after persistence. A failed or ambiguous write retires the
handle. Recover from the writer before acting again. Treat a lost reply after a committed
spend as spent, even if dispatch never ran. A restored Wake has fresh identity. Reconcile
the retained platform alarm ID, gate, notice and budget independently before linking that wake.
Reconcile cleanup against actual state. Neither recovery nor a receipt grants launch or re-post.

The five recovery tests use a synthetic compare-and-replace journal and fresh handles.
The six existing tests use a retained owner. The app has no direct services dependency.
Real compiler-bound lines, durable storage, writer recovery, app wiring and Android remain open.
Keep P39.05, P39.07, P39.08, P39.11 and P39.13 dependencies, P25.25, Book 1 owner GO,
approved immutable P26.01 and P35.25 GO. No ledger or acceptance evidence.

Run from here with Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
bash verify.sh
```

## Deadline recheck

Run `bash check-deadline.sh` with the same six environment variables and pinned
inputs as ../P39.11/check-delivery.sh (LIB, KERNEL, FACTS, A20, A21 and J).
This single JVM test module uses the same temporary public EpisodeKey fixture.
The adapter under deadline/src/test can see P39.05 internals only in this harness.
The app source uses callbacks. No new production dependency.

On explicit play or the exact row's OpenNow, use the protected gate writer. A
refresh, alarm or notification spend grants no play. Match the selected occurrence,
page observation and deadlines. A pending gate with a closed arrival or changed
hour holds for writer reconciliation. Once P39.05 commits the clear, call
eligibleAfterClear to retire the alarm and requery the actual handover and local
delivery before spending the independent release. Supply immutable snapshots,
including pack manifest and completion sets. Retire identities on any change.
Revalidate checkpoint, target, revision, pack and completion. A missing pack
leaves the gate cleared for a later explicit retry. Never release an already
completed target. A failed spend holds. Reconcile a lost reply outside both saves.

The six deadline tests use synthetic A handovers and J delivery policy. The host must
serialize callbacks, bind the journals to one checkpoint, and reconcile stale gate
or alarm state before retry. Device, disk, process recovery and all earlier holds remain open.
