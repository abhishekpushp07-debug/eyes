# P39.21 · Live settings

Partial synthetic JVM section for one selected title. Issue a Visit only while the
original pack, row, replay, policy, selected checkpoint and independent occurrence
agree. Supply the chosen opening or the approved default after an own-pace choice.
Retire the visit on every edit, navigation, policy change and restore. On uncertainty
return null, leave both copies untouched and reconcile before reissuing authority.

On restore validate the full occurrence key with the P39.14 journal first. Require
the selection title and occurrence ID to match that exact coordinator key. Pass
Visit.recover the independently selected title, never-reused occurrence ID and
preference revision, plus the current receipt from the settings writer. Neither
input may come from a display save. Bind the per-title preferences to the selected
occurrence without resetting them when a new episode starts. A settled occurrence
still identifies the selection. Rebuild the visit using fresh system observations
even when the values are equal. Keep the writer's revision monotonic and hold on
exhaustion. A stale or missing receipt cannot create a new preference or gate.

A synchronous serial writer rechecks the visit and current receipt before committing
one changed control. For an hour edit, pass P39.04 nextOpen from the original finish to
P39.14 foreground. For own pace pass openNow and cancel the gate, alarm and notification.
Preserve any closed or spent occurrence outside both restorable copies. Never mint a
wait on switching live back on. An uncertain result consumes the gesture and requires
reconciliation of both writers and pending effects. Settings changes never grant launch
or alter the engine handover.

Only on the settings page, map the localized line, button and typed destination from
P39.20 settings to Disabled. App denial takes precedence over a disabled arrivals
channel. A null result hides the button. The platform host opens the corresponding
system screen on openSystemSettings and supplies a fresh visit on return. A stale or
repeated press cannot navigate. Opening a system screen never requests permission.
Hold on unknown system flags. Only an explicit change from Nothing to enabled while
MayAsk can request permission. Consume that request on the installation writer before
dispatch. Story consent allows an offer only. Each night still needs its own choice.
Hide the control on a null storyHint.

Use current delivery policy at the budget and again before posting. Disabled, own
pace and ungranted permission suppress delivery. Use Display.main with the separate
public projection for Title. Never send disabled explanations to the notifier.
The budget charges before the coordinator spends, and a lost reply never retries.
Reconcile a skipped notification through foreground. The episode remains accessible.

From the packet root run `LIB="$PWD/lib" bash proposals/book2/D/P39.21/verify.sh` with
JDK 21 and existing Kotlin 2.5.0 and JUnit 4.13.2 jars. Core and UI compile separately.
Only the synthetic tests combine internal app and platform drafts. Fourteen settings
cases and nine choice regressions use synthetic time or data. The single-title UTC
harness uses independent in-memory receipts, fresh P39.14 owners and two old copies.
It exercises ordinary delivery times only. Real disk recovery, simultaneous wakes,
quiet shifts, current policy reads in the background and cross-writer reconciliation
still require the production host.

P39.10, P39.14, P13.12, real lexicon and UI, both SHOT variants, Android permission,
system screens and device proof remain open. Preserve CAST-01, LOG_ROW, level-zero
2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01 and P35.25 GO.
No integration, ledger, acceptance or release evidence.

## Interrupted hour edits

For a running live wait, route the opening control through Visit.commitOpening
under the serial settings writer. Pass the writer's clock reading. Only the
visit recovered against that same receipt may propose the single field change.
HourJournal.replace must atomically check the exact previous receipt, independent
selection, full authorized occurrence and no pending change. Commit the new
selection, receipt, edit, pending flag and earliest clock sample from the gate,
arrival and edit together outside both saves. On a failed or lost response
retire the visit. Block every subsequent write while pending, including after
a restart. Recover from the writer even if the control still shows its old value.

The synthetic host in hour/src/test uses P39.05 and P39.14 internals in one JVM
test module. The UI has no reference to either. Bind the writer's sample to
the full original key and exact edit. Keep the original finish, time zone and
day boundary fixed. Preserve the original interval for P39.05 rollback limits.
For an edited wait expose only the projection returned by reconcileOpening.
Its actual opening may be earlier or later than the original ceiling. Use it
before publishing a waiting row, accepting a wake or requesting play. Hold
on a null result. Do not route edited waits directly to the original deadline
path. Recheck the actual installation and the current receipt before settling.
HourJournal.settled compares the entire edit and selection atomically and
clears only the pending flag. Retain the last edit and its sample for this wait.

An hour already reached at edit time, whether old or new, stays open across
rollback. A clock reduction after that edit cannot retroactively expire it.
A closed arrival may still have a stale alarm. Require confirmed removal for
the exact key. Unknown or foreign mappings hold. Dispatching a notification
does not authorize an episode. Only an explicit play or current row exit after
verified cleanup can call P39.14 requestEpisode with a fresh selection. A
spent release never retries. Reconcile focus, alarm and budget ownership
separately in a production host.

Run from the packet root with LIB and BASE absolute paths to the existing
compiler jars and the pinned synthetic fixtures. Alternatively supply KERNEL,
FACTS, A20, A21 and J as for P39.14/check-deadline.sh.

```bash
LIB="$PWD/lib" BASE="$PWD/tech" bash proposals/book2/D/P39.21/check-hour.sh
```

To reproduce, finish at 18:00 UTC, commit 08:30 to 07:15 and lose the edit
reply before updating the alarm. Restore and attempt 09:30. That edit holds
until the first change has installed and verified 07:15. Also try 07:15
at 07:16, then restart with a clock at 07:14. The gate remains open. These
are in-memory interruption tests. No durable writer, OS alarms, SHOT, device,
real delivery or integration evidence. The earlier holds still apply.
