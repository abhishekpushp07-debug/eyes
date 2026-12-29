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

Only internal builds supply the synchronous, nonthrowing and non-reentrant logger.
Use the same clock sample as the receiver. Log milliseconds alone, zero for early
and saturated at Long.MAX_VALUE. Keep delivery and diagnostic callbacks separate.
Only the settings page queries the localized line and system button destination.
App-wide denial takes precedence over the channel. No permission prompt.
The live.md fragment is for the support section of P39.01.

Run `LIB="$PWD/lib" bash proposals/book2/D/P39.20/verify.sh` from the packet root
with JDK 21 and pinned Kotlin 2.5.0 and JUnit 4.13.2 jars. Seven synthetic cases
exercise P39.04, .07, .08 and .14 in one test compilation. Nine .08 and six .14
regressions run too. The test host admits one title with a permissive fake budget.
Use P39.08 receiveDue and the retained P39.06 budget for simultaneous wakes.

The manifest check is open. Set MERGED_MANIFEST to the absolute path of actual
merged release XML for the additional check. No generated or substitute manifest.
Production integration, durable reconciliation, actual permissions and settings,
Android lifecycle, alarm delivery and device evidence remain open. Keep CAST-01,
LOG_ROW, 2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01 and
P35.25 GO. No ledger, acceptance or release evidence.
