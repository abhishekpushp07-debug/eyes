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
retire the visit. Block every subsequent hour edit while pending, including after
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

## Own pace during an interrupted hour edit

The settings commit callback passes the new values to Visit.commitOwnPace.
An OwnJournal can supersede the exact retained hour edit, including a pending
one. Compare the previous receipt, full authorized occurrence and prior edit
atomically. Advance the preference revision, store OwnEdit, clear the hour edit,
its sample and pending flag, and retire both visits as one writer operation.
Retain the own-pace receipt for recovery. Never reconstruct it from either save.
A lost reply requires fresh visits and another read of this independent writer.

The isolated app draft in hour/src/main consumes this typed edit through
P39.14. Its gate reader checks the full key and unspent release. Its installation
reader checks actual alarm and notification ownership. Null holds. The writer
must compare the gate receipt and edit again on clear. Only publish Ready
after reconciliation confirms cleanup. On explicit play use the same state
reader and recheck handover and delivery. Keep all callbacks serialized.

Run check-hour.sh as above. It compiles core, UI and app separately. Only the
test harness can reach the gate internals. The app compiles against the UI
without core or engine on its classpath. The suite includes verify.sh tests.

Minimal case in OpeningRecoveryTest. Finish at 18:00 UTC, move the clock back
one minute, change 08:30 to 09:30 and drop the alarm replacement. Select own
pace and lose the reply. Recover at 17:58. The old edit cannot reopen the wait.
A lost explicit play reply followed by restoring both older copies still gives
one release. Repeat with a new occurrence at the same hour on the same title.
The previous edit cannot clear that gate or cancel its alarm. Synthetic receipts
and effects only. Durable storage, Android, device, SHOT and prior holds remain open.

## Interrupted own-pace cleanup of a shifted arrival

Retain OwnPaceCleanup with the exact OwnEdit outside both display copies. Bind
its target at the trusted schedule or shift, before the edit. The full selected
P39.14 key includes occurrence, title, episode, finish and original deadline.
The registration adds its ID, actual alarm deadline and revision. The shifted
alarm may differ from the original deadline. Never infer a target from a pair
of matching projections at recovery time.

Under one serial writer, supply cleanup.effects(edit) to OwnPaceConsumer.
Read the independently authorized key, P39.06 budget projection, P39.08
registration, actual installation and notification ownership. Every report,
including confirmed absence, names its exact registration. Return null on
unavailable or inconsistent observations. Never substitute an empty slot.
These checks run before closing the arrival or clearing the gate.

In the coordinator's clear callback call cleanup.clear with the current visit
and the same consumer's state reader. Each effect must compare its exact owner
atomically before mutation. Use P39.20 ArrivalLink.cancel to retire delivery
and withdraw the confirmed budget grant. If the reply is lost after withdrawal,
read all owners again. Only an independently confirmed withdrawal permits the
remaining platform cancellation. A new same-title wait revokes this authority.
Use P39.08 opened only for a confirmed installed alarm. A remaining notification
alone requires the corresponding exact notifier dismissal. Confirm both absent
before Ready. Cleanup never grants play. The release stays spent outside both
saves even if the explicit play reply is lost.

Run check-hour.sh with the same LIB and BASE, optionally with RESULT_DIR set to
a new absolute scratch path for a reviewer. The synthetic clock moves a late
08:30 wake at 22:15 to 07:00 UTC. Interrupt after withdrawal, restore the writer
on a fresh visit, then withhold independent confirmation before and after alarm
cancellation. A replacement or foreign registration must survive. The harness
models receipts and platform observations in memory. Process durability,
real Android effects, screenshots and prior dependencies and holds remain open.

## Conflicting removal reports

During withdrawal or cancellation retain each exact report of absence for
the current target outside both saves. A missing or foreign report cannot
confirm removal. A matching absence on either side of a registration and
installation conflict blocks another alarm cancellation. Keep the wait
closed and hold play until both agree on absence. Treat withdrawal and
notification dismissal independently. An old positive report cannot undo
progress. Never infer readiness from a single report.

To reproduce, run check-hour.sh. In OpeningRecoveryTest remove the shifted
07:00 alarm, delay clearing its registration and leave the notification up.
Roll the clock back, deliver the late alarm, enter the foreground and replay
the old matching alarm reports. Expect no duplicate cancellation or dispatch.
Confirm registration removal and dismiss only the remaining notification.
One explicit play succeeds. A second play holds. Repeat with the old budget
after a lost withdrawal reply and with a dismissed notification reported as
present. These are serial, in-memory JVM checks. All prior holds remain open.

## Interrupted dispatch

Retain one OwnPaceCleanup.Owner across foreground, receiver and visit changes.
Read the authorized occurrence, grant, registration, device and post directly.
Compare every slot with the report before observing progress and again under
the shared claim. Nested callbacks hold. A missing key never authorizes work.

Reserve the exact removal before calling the host. Return Dispatch.Rejected
only if nothing was issued. Dispatch.Unconfirmed or a throw can precede any
retained mutation. Preserve the reservation until the direct read confirms
the matching withdrawal, both alarm absences or the separate post dismissal.
An interrupted combined removal also needs proof that its post is gone.
Dispatch.Completed certifies a finished synchronous operation. After such
an alarm removal a confirmed residual post can be dismissed separately.
A false or uncertain response must never count as a definite rejection.

A new independently authorized occurrence can supersede that reservation.
Its key cannot roll back, even when title, episode and deadline match. The
same occurrence needs the independent retirement receipt described below.
The settings and gate writers remain separate. Check the retained gate before
play and spend it before revealing. Never issue play from a cleanup callback.

Run check-hour.sh with the inputs above. In OpeningRecoveryTest decline a
withdrawal before dispatch, then accept it and delay the mutation. Roll back
the clock and deliver a late alarm. Confirm the original command and expect
one withdrawal and one cancellation. Also interrupt a combined removal and
a separate dismissal, lose the play reply and try both old saves against a
later authorized occurrence. Only the new selection may release again.

## Delayed removal and acknowledgment

Pass the exact Owner.Removal issued at dispatch to the host. Execute a withdrawal,
alarm removal or independent dismissal inside its mutate block. To acknowledge
a cleared installation use its cleared block separately. Both run under the same
writer claim. Each checks the authorized occurrence and every retained slot,
including the registration ID, deadline and revision. Neither the dispatch
reply nor agreement on the title and due time confers fresh authority.
A withdrawal still allows a changed post flag on that exact registration.
A callback cannot consume another registration, even on the same occurrence.

Owner.remove holds the monitor through dispatch. Run on that writer synchronously
or queue the command and return Unconfirmed. Never wait for a callback on a
different thread from inside dispatch. Serialize selection, replacement and
retained writes on this owner. The independent issuer must retire the old grant
and install a new registration on replacement, even if both saves roll back.

Run check-hour.sh. Delay a withdrawal, a title-indexed alarm cancellation or
a dismissal through a new wait at the same 07:00 UTC deadline. Also complete
the old mutation before replacement and delay only its acknowledgment. Try
both older saves. The new installation, post, grant and waiting gate survive.
The fresh explicit own-pace edit cleans up once. Only explicit play releases
the new occurrence once. A separate live control spends the fresh grant once.
The tests share an in-memory budget, alarm and notifier across both waits.
No durable, multi-process, Android or device verification. Earlier holds remain.

## Early rearm with an outstanding removal

Keep the same Owner and OwnPaceCleanup across both restored visits. An early
alarm can advance the registration revision without changing the key, ID or
deadline. Leave the old removal reserved until the independent dispatcher
has permanently retired that exact command. Supply its Retirement through
the Owner's separate reader. A save, matching reports or the revision alone
cannot issue it. The dispatcher must never revive the old command. Read the
receipt synchronously under the writer claim.

Every step must be an immediate successor. When the alarm rearms twice
before retirement, the dispatcher must preserve the first rearm's direct
reading outside both saves. Pass the ordered intervening readings in the
retirement receipt, with the final registration in next. Require the exact
command and one reading for every intermediate revision. Each must name
the same authorized occurrence, ID and deadline, preserve budget presence,
show the matching registered and installed alarm and identify its post
slot. Read the final revision directly before and after the receipt. Any
gap, duplicate, mismatch or unknown holds without consuming the command.
Only then retire the command and continue the same cleanup step. A withdrawn
grant stays absent. A delayed removal or acknowledgment cannot run again.

Run check-hour.sh. Interrupt withdrawal or alarm cancellation, roll back the
clock and fire the shifted alarm early. Restore both saves before the receipt
and after a lost explicit play reply. Try a different command for the same
registration and change the post during the receipt read. Only the matching
receipt permits cleanup. Verify one release and no delivery. A separate
owner check replays an old absence after a previously valid removal.

Repeat with two early wakes before the first retirement. Withhold the
middle reading, repeat it or substitute a stale or incomplete reading.
Recovery stays held. Supply the complete receipt and verify one cleanup
and one explicit release. Then authorize another occurrence at the same
hour. Replay both old saves and the delayed callback. The fresh gate,
grant, installation and post survive until a new edit and explicit play.

The dispatcher and retained slots here are in memory. Process recovery,
Android effects, device, SHOT and all prior holds remain open.

## Another wake before the next removal

An accepted retirement clears the pending command. Keep its accepted
registration and budget presence on the same owner outside both saves.
If the alarm fires early again before the next removal, the dispatcher
must supply a separate Rearm from that registration to its immediate
successor. The previous retirement cannot authorize this step. Validate
the occurrence, ID, deadline, grant presence, both alarm slots and post
ownership. Read the retained slots again after the dispatcher returns.
A missing record, gap or changed reading leaves cleanup held.

Run check-hour.sh. In OpeningRecoveryTest roll back the synthetic clock
once more after consumer.state() accepts retirement. Try the live and
edited saves, delayed callbacks and a record for another occurrence at
the same hour. Only the independent matching record resumes cleanup.
Verify one withdrawal, cancellation, dismissal and explicit release
despite a lost reply. A later authorized wait at that hour keeps its
own grant and gate until its own edit and explicit play.

## A lost removal reply after rearming

Run the same check-hour.sh suite. OpeningRecoveryTest loses the first
withdrawal or cancellation reply after the third early wake. Restoring
either copy and replaying old dispatcher records must leave the command
pending. A newly selected occurrence can proceed only when all four
retained slots identify its own registration. An absent slot with a
matching registration is evidence of absence. A missing reading is not.
The tests use an independent in-memory owner and a synthetic clock.
Process recovery and actual platform delivery remain unverified.

## The old completion arrives during a new cleanup

Run check-hour.sh and inspect the four overlapping cases in OpeningRecoveryTest.
Lose a withdrawal, alarm cancellation or residual post dismissal reply, or
defer just the acknowledgment. Authorize another occurrence of the same
title and episode. Give its cleanup registration the same ID, deadline and
revision. The shared synthetic host binds each physical alarm to its own key
at scheduling. The actual budget and alarm issuers still advance their IDs.

Interrupt the matching new removal. Restore both former saves and run the
old callback while the new command is pending and again just before the new
acknowledgment. The old callback cannot change the installation or complete
the new removal. Finish the new command, request play explicitly and lose
its reply. Restoring either old save still yields one release in total and
no notification. These checks use one independent in-memory writer. Durable
recovery, Android effects, SHOT, device and previous holds remain open.

## Declined removal followed by an early wake

A definite rejection issues no command. If the alarm was installed, keep
the verified registration and budget presence outside both saves. Accept
only a separate dispatcher Rearm to its immediate successor. Recheck the
retained slots after that read. A missing receipt, changed observation or
another occurrence at the same deadline holds the retry. A rejection that
returns after a newer reservation cannot clear that reservation. A throw
or uncertain reply still requires independent confirmation or retirement.

Run check-hour.sh. In OpeningRecoveryTest decline a fresh withdrawal or
alarm cancellation, roll the clock back and rearm at the same deadline.
Replay the former occurrence's callback before and during the retry, then
again after a lost play reply. Both old saves remain stale. The new
occurrence withdraws once and removes the alarm and post once. Only
explicit play spends its release. The nested rejection case also keeps the
newer pending command live. These are serial, synthetic JVM checks only.

## A second early wake while the retry is uncertain

The dispatcher must retire the exact outstanding retry before the owner
can adopt the next alarm revision. Replaying the first Rearm or substituting
a command for the same registration cannot do this. If the retry ran,
read the retained budget under the same claim even when the mutation
throws. A verified withdrawal stays absent at every following revision.
A missing or inconsistent reading blocks adoption. A failed read cannot
replace the original withdrawal exception.

Run check-hour.sh. OpeningRecoveryTest advances to a separately authorized
occurrence at the same deadline, declines its first removal and accepts a
Rearm. Delay its retry, then wake early a second time before the mutation
or after a successful withdrawal whose reply was lost. Try both old saves,
the old callbacks, an unrelated command and a changing post. Only the
direct matching retirement permits cleanup. The new installation loses
one alarm and one post. Losing the explicit play reply and replaying both
saves leaves one release and no delivery. The tests use a serial in-memory
dispatcher. Real storage, Android delivery, UI, device and SHOT remain open.

## A missing withdrawal observation

If the owner misses the read after withdrawal, the next alarm cannot
establish what happened to the old grant. The dispatcher must retire
the exact pending command. Its ordered record must start with the
original registration after withdrawal, while that alarm is still
installed. The authorized occurrence, ID, deadline, revision, alarm
slots and post ownership must agree. The grant must be absent there,
at every intervening wake and at the directly checked final wake.
A failed read can be recovered this way. A partial reading or a changed
owner is conflicting evidence and cannot be replaced by this record.

Run check-hour.sh. OpeningRecoveryTest misses the read on a separately
authorized replacement, once with a lost withdrawal reply. Roll back the
clock and wake the alarm early. Replay both earlier saves and the old
callback. A substitute command, incomplete history or later registration
cannot prove the earlier withdrawal. The exact record permits the one
remaining alarm and post removal. Only explicit play releases the new
occurrence, once even after a lost play reply. A second case checks
every revision across two wakes. The dispatcher and clock are synthetic.
Durable state, Android, device, UI, SHOT and all prior holds remain open.

## A later alarm during the dispatcher read

Keep the same Owner outside both restorable copies. The dispatcher can
observe another early alarm while returning a retirement or ordinary
rearm record. Read the retained slots after either lookup, including
a missing, mismatched or throwing reply. Preserve the original exception
if that read also fails. A complete newer reading invalidates earlier
revisions of that exact registration. It cannot grant cleanup or play.

For a Rearm spanning multiple wakes, supply the dispatcher's ordered
readings strictly between previous and next. Check every revision,
grant, alarm and post slot, then confirm the final reading directly.
An outstanding command still needs its own Retirement. When its
withdrawal could not be read, that record must also prove withdrawal
on the original registration. A different authorized occurrence keeps
its own independent release even at the same deadline.

Run check-hour.sh. Interrupt a retirement and an ordinary rearm, then
restore the earlier reports and both saved copies. Expect no removal
or release from a stale receipt. Complete the ordered history, lose
the explicit play reply and retry. Expect one release for that wait
and none for the next until its own explicit play. The dispatcher and
storage are in-memory JVM fixtures. All device and formal holds remain.

## A missing direct read after a later wake

Run check-hour.sh and inspect doubleFailureCannotRestoreAnEarlierAlarm,
doubleFailureCannotReuseAnEarlierGrant and missingReadAfterDispatcherFailureHoldsTheEarlierAlarm.
After retirement, shift the synthetic clock back one minute and wake
again during the ordinary rearm lookup. Throw from the dispatcher, then
throw or return no retained reading. Preserve the dispatcher error and
attach a distinct read error once. Restore both earlier saves, the old
report and receipt, then replay the delayed callbacks. None may cancel
the alarm, spend a grant or release the episode.

Even a successful dispatcher lookup followed by an unavailable direct
reading leaves that revision uncertain. An identical reply cannot prove
there was no intervening wake. Hold that revision and earlier ones for
the same occurrence, registration ID and deadline. Resume on a later
directly verified alarm with complete ordered dispatcher evidence.
Without a later wake, the same revision remains held. A separately
authorized new occurrence can proceed with its own edit and release.
Lose the original play reply and replay both saves to verify one release
per explicit play on each occurrence. This serial JVM model supplies no
durability, production recovery, device, UI or formal acceptance evidence.
