# P39.20 · Phones that lose alarms

Partial JVM proposal. A single retained writer serializes lifecycle, clock and alarm
events. Supply foreground on every entry before processing pending alarms, even on
a repeated entry, and background on departure. Reconcile each independently
authorized selection through P39.14 foreground. Its clear callback removes the gate
and calls P39.08 opened to cancel both the alarm and the notice. A current wake
while visible takes the same path. An early wake renews its registration through
the same P39.08 instance only if reconciliation kept that exact alarm. No
foreground post or episode start.

Retain the original pack, row, replay, interval, wake, occurrence and receipts
outside both restorable copies. A restore gets a fresh Visit on that same owner.
Hold both copies unchanged on unknown selection or ownership. Current checks the
authorized alarm and revision. A broadcast alone grants nothing. Recheck at the
budget and before delivery. Reconcile any ambiguous outcome before proceeding.

Keep a single ArrivalLink per issued alarm outside both saves. Resolve from the
independently authorized occurrence, the P39.14 journal and its fresh Wake, the
writer's retained P39.08 registration and the exact current P39.06 budget slot.
Compare the full selected key and pending record in the host before resolution.
The system may drop its alarm while the writer retains the registration. A quiet
shift updates the budget and registration together, leaving the gate deadline
unchanged. A deadline replacement retires the old slot and issues a fresh ID
and link. Use a single clock sample per event. Mirror other rearming operations
through RetainedBudget.rearmArrival before resolution.

Run release only within the current charged budget callback. Its current callback
must return a synchronous, non-reentrant snapshot, with no delivery or other
external effects. Recheck the selected wake there and commit the coordinator
spend before passing to the P39.08 release. Keep the attempt retired on any
uncertainty. A missed wake needs no release to clear on foreground. Missing
authority must never reseed either writer.

Only internal builds supply the synchronous, nonthrowing and non-reentrant logger.
Use the same clock sample as the receiver. Log milliseconds alone, zero for early
and saturated at Long.MAX_VALUE. Keep delivery and diagnostic callbacks separate.
Only the settings page queries the localized line and system button destination.
App-wide denial takes precedence over the channel. No permission prompt.
The live.md fragment is for the support section of P39.01.

Run `LIB="$PWD/lib" bash proposals/book2/D/P39.20/verify.sh` from the packet root
with JDK 21 and pinned Kotlin 2.5.0 and JUnit 4.13.2 jars. Seven foreground cases use a fake
budget. Six additional recovery cases combine P39.04, .06, .07, .08 and .14
using the retained budget and a synthetic journal. Nine .08 and eleven .14
regressions run too. The isolated test compiler joins internals in one JVM.
This harness handles one title. Use P39.08 receiveDue and P39.06 fireDue for
simultaneous wakes. Real process death and durable writer recovery are open.

The manifest check is open. Set MERGED_MANIFEST to the absolute path of actual
merged release XML for the additional check. No generated or substitute manifest.
Production integration, durable reconciliation, actual permissions and settings,
Android lifecycle, alarm delivery and device evidence remain open. Keep CAST-01,
LOG_ROW, 2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01 and
P35.25 GO. No ledger, acceptance or release evidence.
