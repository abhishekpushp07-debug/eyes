# Accessible messenger actions

Use one P29.12 `DeadlineSlot` per serial playback host. After claiming a revealed wait, construct
`MessengersA11y.Deadline` with the slot, saved occurrence, interaction and wait fields. This calls
`slot.replace` once. Use the binding's `strip` for both the header and travelling bar. The host
supplies localized words using the displayed closing time or a timed-question phrase for a
seconds-only wait. Keep the existing skip action separate. Option zero is an ordinary choice.

On navigation, lock, unlock or a change to projected rows, including tried state, construct
`binding.Publication(occurrence, visibleInteraction, site, rows)` on the serial host. Supply only
the routed, revealed interaction and its projected `OptionView` rows in display order. Use a null
interaction when hidden, locked or when the phone's travelling question bar is absent.

Construction withdraws prior gestures immediately and captures one route and one snapshot.
Queue only the captured publication's `present()`. For a mounted reply provider, capture the
playback publication, visible frame, foreground visit and timer run before preparing the route.
Use `present { header -> ... }` to publish the P29.12 replies for that exact header. Return the
provider's result. Rows and speech wait for acceptance. A rejection, exception, run change or
replacement withdraws only the proposed surface. The passive bar never calls this callback.
Recheck the captured publication, foreground visit and frame on the serial owner before spending
an action. A visible frame can still be waiting for a newer save.
Call `dispose()` on cancellation or unmount. A speech callback may navigate or finish the wait
synchronously. After speech, publication checks the exact surface again, including the passive bar.
A remount at the same time, even for the same question, leaves only the new surface usable.
Read the binding's current actions after publication and draw through the surface.

## Returning through the lock

Before presenting a committed return, create one `binding.PhoneReturn(visibleRoute, publish)`
on the serial owner. This withdraws outstanding gestures immediately. In the P30.11 open callback
call `opened` with the full destination, including its app. Ask the existing navigation owner to
open it. For a silent return, pass the restored route and keep the existing stack. Call
`afterNavigation()` once the navigation call returns and after each subsequent shell update.
A selection can precede unlock, and the director may still hold a scene.

When a mounted provider or ordinary recap owns the destination, pass its identity check as
the second argument to `opened`. It must succeed at registration. A failed registration leaves
the hold closed until a fresh return takes over. A registered owner may be temporarily hidden
behind a lock and retry on unlock. Keep checking the original owner by identity so a replacement
cannot take over its callback, even when the same app and thread become visible again.
For an ordinary page, create the recap with `ResumeAccess.pageReturn` and compare its current
`playing` presenter with the captured presenter by identity. Call `suspendPlay` on explicit
withdrawal. Read the owner before and after reading the route, since a synchronous navigation
callback can change the page visit. A fresh visit needs a new binding.PhoneReturn and recap.
Only that recap can hand off to the timed warning. The shell keeps the original cue.

With P35.23 `PageReturns`, bind the ordinary recap synchronously inside the selected page's
open callback after the shell commits the page. The offer expires when the callback returns.
If navigation queues behind a lock and binding fails, discard that offer. A later shell update
can commit the route but cannot bind the expired offer. A fresh selection must bind its own recap.
An equal route and even the same shell visit can belong to a replacement recap. Keep the
captured presenter check through the final route read. A silent return can cancel the old
presenter during that read. Complete the replacement recap before requesting its warning.

Keep the same selection through the warning. Inside the `PhoneReturn` publication callback,
capture `val selected = ::stillSelected` and `val foreground = access.current`. Supply
`{ foreground() && selected() }` to both `AccessibleTimedReturn.deadline` and `holdReplies`.
This lets the warning reject a late speech completion or a retained Continue button when a
silent return replaces the recap without changing the shell visit or the saved wait.
The selection also tracks the original navigation and live wait. A new navigation or timer
claim invalidates the old check even before the recap changes. A warning hold on the same
navigation keeps the check valid through confirmation. Release each warning hold before
taking the next. An overlapping hold withdraws the old Continue even on the same recap.
Capture the original playing presenter in `opened`, never a mutable reference to the latest page.

On withdrawal, call that navigation's `PhoneReturn.dispose()` before cancelling its warning.
In the `PageReturns` cancellation callback, use the selection and warning belonging to the
departing presenter. A delayed `opened` cannot consult a disposed presenter. If the presenter
check itself replaces the selection, the old navigation discards its result. A shell update
delivered inside that check cannot publish the departing page. The owner becomes available
again only if that selection still owns the wait when the check returns. Disposal leaves the
lock held until a new selection can publish.
During Continue the timed presenter can refuse cancellation while selecting a host. Disposing
the selection lets confirmation reject the losing run even if the recap is still playing.
It leaves the lock closed. Late or repeated disposal cannot release or revoke a newer return.
A warning created inside a held-replies observer can capture a provisional provider. If an
earlier confirmation rolls it back, discard that warning on refusal. Keep the new timer claim
and require fresh speech and a fresh press against the current provider.

Read `visibleRoute` synchronously from that playback’s committed shell state. Return null for a
locked page, active scene, modal or inactive playback. On the first exact match, `publish`
captures a fresh projection for the current page. Use the header for the question’s own thread
and a passive travelling bar elsewhere if available. Continue the ordinary hidden publication
on later locks and retire the binding on playback replacement. A newer hold, expiry or
replacement makes a delayed release inert. Suspending an active run also revokes pending
navigation. Capture a fresh `PhoneReturn` before allowing the next run to publish. The first
activation of a suspended question can still follow an earlier route selection.
Reserve `holdForReturn()` for an open callback
that already guarantees a visible destination.

Only the shell stages the stack and requests the combined cue. Never request another cue at
unlock or speech. The hold leaves the timer lifecycle unchanged. A real-time wait can start
only after the away span ends.

Use the ordinary option list, expose “Let the time pass” separately and disable tried rows with `Action.enabled`.
Submit each original `index` even when labels repeat or visible order differs. An empty projection
still exposes pass. The travelling bar stays passive. Read `binding.actions` after each transition.
Retained gestures check the same mount again at dispatch. Navigation preserves the wait's speech
and tick boundaries. Changes during pause take effect on the next active run.

On the serial owner thread, call `anchor` with the latest remaining time and run after entry, pause and resume. Supply a null run while paused. Feed committed progress at half, one fifth and one tenth remaining to `checkpoint`. Use its returned tick once. Draw has no side effects.

Opening, half and last fifth share one speech cursor. A fresh wait announces its closing time on
the first visible active frame, even if the clock has advanced. It skips reminders already reached
on that frame. While locked, between mounts or after disposal, continue feeding committed progress.
The binding silently consumes reminders and ticks crossed while hidden. A lock during speech also
withdraws any further reminder and tick from that checkpoint. Surface visibility never pauses
the timer on its own. Restore with the same slot and set `restored` to suppress elapsed announcements,
including the opening. Replacing the strip silently retires the former source even when restoring
the same occurrence. On teardown call `retire()` without an exit.

Deliver each action synchronously to the current owner with the captured run. Return the result of `choose` or `letTimePass`. Natural expiry belongs to the timer. If the owner stops with a pending wait, anchor it suspended until lifecycle retry. Retire with the standard exit once the owner clears the wait. A synchronous publication or lifecycle callback cannot submit a nested decision. Acceptance disables replacement gestures too. A refused choice can be retried through the current surface. A refused timeout at zero leaves no actions. Passing adds no haptic or separate return cue.

Use only masked display text for the sender. Speak each Unicode decimal digit separately and each run of mask symbols (`xX*•●…#×∗`) as one localized hidden group. Bind a closed P29.07 bubble to the current tap handler. Both glass and flat tint have a button until open. Use the chat row’s actual receipt enum for tick words.

## Replacing a paused playback

For a paused timed question, keep the shell's route selection separate from the P35.23 warning.
On suspension, pause the current run at the observed sample. Cancel any unfinished warning,
discard outstanding speech and buttons, then claim the exact saved revision. Restore silently in
the same slot. Use the new binding's `holdForReturn` with `AccessibleTimedReturn.deadline`.
Capture `ResumeAccess.current` once per foreground visit. Read the run from the captured timer
and return its remaining time only while the selected receipt and saved wait agree.

Restart the original timer and return its exact run before invoking observers. In `confirm`,
anchor the restored strip and call `playback.holdReplies` with the captured publication, frame,
strip, run and foreground visit. This keeps the tray hidden until a fresh header is accepted.
If restart or confirmation is refused, discard the closed visit. If a replacement wins,
pause only the run captured for that attempt. Start a fresh warning for the replacement.
After a successful press, publish fresh rows only for the visible destination.
The shell's combined cue remains consumed across playback replacement.

## Reproduce

From the repository root with JDK 21 and `LIB` pointing to the Kotlin 2.5.0 embeddable compiler and runtime, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3, run `bash proposals/book2/F/P29.24/check.sh`.

The isolated host compiles the P29.07 bubble, P29.11 timer, P29.12 slot, routes, strip and tray
acknowledgement, kernel clock, VM Choose and Timeout declarations, OptionView and receipt constants.
It uses the phone's QuestionBar visibility rule with the Compose annotation removed. The fixture
supplies synthetic projections and an in-memory store. The mini episode, P16.24 integration,
durable recovery, live session publication, VM routing, Compose semantics and device screen reader
checks remain open.

To include the isolated return check, set `SERIAL` to the existing kotlinx-serialization-core-jvm
1.10.0 jar and run `bash proposals/book2/F/P29.24/check.sh --return`. This uses the P30.05
queue, P30.10 shell and P30.11 presenter with their existing scene sources. It extracts the
same AttentionMode, Arrival and NoticeGroup declarations as P30.11. A synthetic reminder yields
one accepted notice targeting the held question. The timer starts after the away span ends.
The fixture counts requests at the host boundary. Hardware delivery remains unverified.


The same command runs `ShellReturnTest` with the shell’s SessionNavigation, ShellController,
withDirector, PhoneReducer, saved stack restoration and NotifyCues resolution. It extracts
the host declarations without Compose, Android tracing or logging. ShellFixture supplies
in-memory session frames, state delegates, lists and focus data. The cue override type is
an unused placeholder. The test counts the combined request and checks the resolved sound
and haptic. Live actor collection, Android state observation and device output remain open.

For the lifecycle check add GNU patch and the cached coroutines-core-jvm 1.11.0 jar.
Set `A_ROOT` to the separate `proposals/book2/A` directory at A42
`fa5e6ff8bbdd25a686800b3d5207dfea63007a1a`. Include the P29.12 `--provider` harness.
Run
`bash proposals/book2/F/P29.24/check.sh --lifecycle` from the repository root.
It includes both earlier suites and adds the phone's P35.05, P35.15 and P35.23 presenters
only to the isolated JVM check.

To reproduce a stale mount, queue either surface and start playback before presenting it.
During its opening announcement, pause and restore the same occurrence on the same slot.
The first publication returns null. A fresh warning and player press unlock a new projection.
Other checks interrupt the warning or replace a blocked or newly active restart.
A delayed half announcement crossing the last fifth also verifies one combined shell cue,
silent restoration and a single expiry. The store, speech delivery and clock are synthetic.

To reproduce the delayed route failure, pause and resume at the same sample while reading a
selected destination. The old route must stay closed even with an identical receipt. For the
save case, hold a new step while a visible tray posts a reply, then relock. A stale save
acknowledgement cannot publish the step. After the current acknowledgement, restore from the
same slot at half time and complete a fresh warning. Only the current header can choose zero.
The first later reminder occurs at the last fifth. The shell requests one combined cue in total.

In the page withdrawal test, push a child and immediately go back, or suspend the ordinary
presenter without leaving the thread. The old selection cannot release the warning. After
a fresh recap, complete one timed warning and let time pass. The saved reply is one Timeout.
A separate test withdraws the playback provider while the shell still shows the same route.

The equal-route check selects a P30.11 lock row through A42 `PageReturns`, delays the
publication behind a lock and selects the identical page silently during the unlocked route
read. The shell visit stays the same. The old callback cannot release the hold. After one
new warning, a pass at the restart sample commits one Timeout even if the gesture is repeated.
The shell requests a single cue. A second check queues `SessionNavigation.open` behind a lock.
The expired bind still returns null after unlock. A later silent selection opens the same page,
but its playing recap cannot release the original callback. The current selection survives
another lock and unlock, delivers one warning and accepts a single pass.

The warning replacement check pauses a mounted reply at the same clock sample and retains
its pass action. Select the same page silently while the warning is being read, then repeat
with Continue already offered. The cancellation callback attempts the old completion or press.
Both leave the receipt and provider unchanged. The old pass still fails after the new header
mounts. Only the fresh pass commits a timeout, with a single combined cue across both visits.

Run the same lifecycle command to reproduce a delayed open. Replace the page silently before
its `opened` arrives or from inside the visible-route getter. Repeat from the owner check
at registration and on either side of the route read. Each of those checks delivers a shell
update before replacement and returns its stale positive answer afterward. In the cancellation
callback, dispose the old selection and try a late open that fails if it reads the presenter.
Complete the replacement recap and advance its warning to Continue before returning from the
page lookup. Disposing the old selection again leaves that button intact. One press and one
pass commit a single timeout with one shell cue. Another check disposes the selected page
before cancelling speech or an offered Continue. Neither late callback can start the timer.

The confirmation check replaces the selection in a synchronous observer of the held replies
after Continue restarts the timer. Claim the same saved wait either there or after the losing
run pauses. In both cases the ordinary recap is still playing when the old selection expires.
The replacement needs fresh speech and a fresh press. Its run survives the old confirmation's
return, and a repeated pass commits one timeout without another cue.

The lifecycle check uses the pinned ResumeAccess body with A42 lifecycle substitutes. P29.12
supplies patched playback, selection and mailbox sources. The command reader and save callback
run on a reduced actor. The shell and session frames are synthetic. Semantic decisions use the
serial test host's synchronous guard. The tray uses the mailbox. No disk IO, production actor
startup, Compose mounting, actual speech or hardware output is exercised.
