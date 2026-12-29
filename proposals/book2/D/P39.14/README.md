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

The fifteen deadline tests use synthetic A handovers and J delivery policy.
Together with eleven coordinator and recovery tests and four delivery row
controls, check-deadline.sh runs 30 JVM tests. The host must serialize callbacks
and bind the journals to one checkpoint. Device, disk, process recovery and all
earlier holds remain open.

### Clock rollback and recovery

Use the same check-deadline.sh command. For a minimal reproduction, set a gate
at 0 for 100, request play at -40, then retry at 59 and 60. Previously the gate
moved to 60 but the wake stayed at 100 and the next request held indefinitely.
The writer now commits the earlier cap to both receipts and verifies the replacement
alarm before reporting Waiting. The request at 59 waits. At 60 a fresh request
can release once, subject to the same handover and delivery checks.

Match the original interval and nominal hour before combining caps. On restart,
either journal may already have the shorter deadline. Preserve that earlier
sample even if time has advanced again. A missing replacement or a stale alarm
identity requires repair. A spent notification never schedules again. A changed
hour, including one that happens to produce the same due time, requires separate
settings reconciliation, even after an interrupted gate clear. Keep the
independent gate clear and release checks.

Supply alarm from the writer's actual installed alarm mapping for this title.
Null means confirmed absent. Hold the request on an uncertain read. Map each
restored wake only after checking the installed platform ID. In this path schedule
replaces the alarm for the already committed gate and must preserve its original
interval. Verify alarm removal after clear before release. A closed receipt with
a stale installed alarm holds until the writer explicitly reconciles cleanup
before retry. These tests use an in-memory mapping and fresh handles. They do
not exercise OS delivery or prove durability.

### Own pace during an interrupted hour edit

Under the same serialized writer, commit the new own-pace revision independently
of both display saves. Supersede the pending hour edit atomically and retire the old
visit before any alarm dispatch. Call reconcileOwnPace before publishing the new page
and on recovery. Its read must confirm that exact own-pace edit, an unspent matching
gate receipt, and actual alarm and notification state for the independently selected
key. Return null on uncertainty. clearGate compares the selected edit and full gate
receipt, removes only the wait and leaves the release unspent. clear cancels both
platform effects for that occurrence. All callbacks are synchronous.

A closed arrival can still have a stale alarm or a posted notification. Recheck both
even after a lost reply. For explicit play supply the same current own-pace read to
the test adapter in deadline/src/test. Return null from current on any uncertainty
about the selected pace. A confirmed own-pace read invalidates an older live page.
The actual settings and gate writer bindings remain outside this synthetic harness.
No automatic play on a settings action.

Run check-deadline.sh as above. To reproduce, set a wait at 0 for 100, move the
clock to -40, edit the end to 200 and lose the alarm replacement. The record now
says 160 and the alarm still says 100. Switch to own pace and restore. Both clear
without a dispatch or release. Retry at -100 and play explicitly once. Also fire
at 100 before switching and drop cancellation with no alarm installed. Play holds
until the posted notice is gone. After a lost play reply neither old display can
release the same occurrence. The suite adds seven cases to the thirty above.
