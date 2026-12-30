# Waiting for a visible target

Run `bash check.sh LIB BASE` with JDK 21, Kotlin 2.5.0 compiler/runtime jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB.

Install one wait on the staged queue head. Match the visible pin detail or picture by the same pin key.
Before each focus or lifecycle change advance by the preceding active interval. Pause before background focus loss.
Resume with current visibility. Reschedule after every event using delayMs, with null meaning paused.
If canReveal succeeds, consume the head and discard its wait in the same director turn, presenting the arrival
without switching context. Pass INSTANT as true. Ignore callbacks from retired waits by object identity.
Persist Saved with the queue and session identity. Reconstruct the cue from the verified stage on restore.

This is a virtual-time reducer. Director wiring, journal codec, actual focus reporting and rendering remain open.

ViewWait owns one mailbox entry for an Int item sequence. Use a monotonic millisecond clock.
Start with the current view and pump immediately. After each view or pace change pump with the
new values. Pause before focus loss, resume with a fresh view and pump. Cancel the previous
sleeper on pause, replacement or pump. Schedule the returned Wake, then post it back to its
originating entry. Pump on that callback only when accept returns true. Retire on queue discard.
Checkpoint under the same lock as the queue. Restored entries start paused. The reveal callback
must consume the checked head synchronously. It may safely reenter after retirement.

BASE supplies the existing WallClock and Sleeper from 5318a2bce38e7d2a08aaed51390d89613e977155.
Include the engine's coroutines core JVM 1.11.0 jar in LIB. Call ViewWait.schedule in the
director mailbox with the session scope, its monotonic clock, a dedicated ClockSleeper,
the existing unlimited mailbox, and live head, visibility and pace getters. Supply a mismatch
when the queue is empty. Do not run two timers through a shared ClockSleeper. Schedule on
entry, focus and pace changes and after resume. Pause and retire cancel the attached job.
Even after the sleeper returns the mailbox checks identity and elapsed time before reveal.
No direct changes to Playback, the journal codec or the Android lifecycle are included.

Playback queue adapter (isolated). For a verified stage, replace just the final
queue.add { revealItem(event, reply) } in enqueueItem with
queue.add(ViewingStep<Playback>(item.seq, cue) { revealItem(event, reply) }).
Keep a single ViewingDrain(queue, clock, token, ::interrupt) per playback. The nonblank persisted token
must identify the session, revision and queue generation. Use ordinary steps for unbound items.
Keep Playback.pump's timer and pause guard. Replace the local gated declaration through duration calculation with
the body in host/ViewPump.kt.inc. Supply the host's current view through visibleKey.


Keep the Long.MAX_VALUE return guard and existing timer identity check. The next ordinary deadline
may change during a command. A receipt or presence wake must never consume a waiting reveal.
Interrupt and pump again on focus and pace changes. Use this single director timer instead of
also calling ViewWait.schedule. Pause before backgrounding. Resume with fresh visibility before
pumping. Capture together with the queue. Restore against its rebuilt front step before any pump,
rejecting a false return. The host still owns cue resolution, queue reconstruction and serialization.
Tests exercise the receiver-lambda deque and a virtual clock, not a complete Playback instance.

Pump on focus changes even while a host gate blocks delivery. An existing wait tracks
continuous visibility and active fallback time through the gate. A newly queued step
starts only when reachable. If a receipt and settle were due together, leaving the
target before that deadline resets only settle. The receipt can wake the host on time.

The gate is queried before **each** step. A command can close it synchronously,
even at instant pace. A cached value from pump entry would deliver the next item early.

The same check command also compiles the pinned Playback interrupt and elapse methods
and timer portion of pump with this insertion. Supply the unmodified Playback.kt in BASE.
The fixture substitutes virtual host fields, a receipt map and an unlimited mailbox.
It exercises a queued stale wake, equal deadlines, pause and restore onto a rebuilt queue.
No complete director, receipt creation or serialized journal is exercised.

Recap suppresses delivery after each command. During an ungated recap, still pass focus
changes to the active wait but preserve the host's early return before scheduling or
resetting skip. A concurrent host gate continues to service ordinary deadlines.

In the existing mailbox wake, inside the wake === timer check, replace elapse(duration)
with elapse(viewing.wakeElapsed(started, duration)). The scheduled duration can differ
from the elapsed interval when the mailbox drains late or a sleeper compensates drift.
With a reached viewing step, use the same monotonic time basis as interrupt and focus.
Without one, preserve ordinary timer behavior. As before, interrupt before mutating the
active queue. For backgrounding call viewing.pause() first so the drain owns the interrupt.
Supply Receipts.kt from the same BASE. The fixture compiles
its nextDelayMs and elapse bodies, using synthetic countdowns and a local receipt map.

Use viewing.selectSleeper(sleeper) for the single launched job. It preserves ordinary
pacing and waits directly during a view because the monotonic clock already includes
drift. A separate compensating ClockSleeper still shortens the next view deadline when
focus interrupts before mailbox delivery. A 1000 ms delivery that returns at 1016 ms
leaves 84 ms to a read at 1100 ms. Sleeping for 68 ms adds an unnecessary wake.
The fixture injects a raw virtual wait for view time and keeps ordinary pacing separate.

Select a fresh sleeper in the mailbox before launching each timer job. A view timer
counts time queued for dispatch toward the deadline. If already due, the job posts
the usual identity-checked mailbox wake without another delay. No reveal happens on
the dispatch thread. Ordinary waits retain the host's existing pacing.

Use started = viewing.timerStart() in Playback.pump after the no-deadline guard.
For a reached view, both the sleeper and Playback use the time sampled when computing
the delay. This includes setup time before launch in both receipt and focus accounting.
The interrupted recap test inserts 150 ms of setup and 150 ms of dispatcher delay.
Both deadlines land at 2900 ms. Unbound timers still sample the clock at launch.

On a visibility command, call viewing.visibilityChanged(newKey)
as soon as the view changes, before receipt processing or other work in the same turn.
Then pump as usual. See the visible setter in the host fixture. If focus leaves at
1999 ms and the gate opens before a delayed pump at 2050 ms, the old pin must not
satisfy a 2000 ms settle. The original fallback remains due at 20000 ms.

Pass Playback's synchronous interrupt function to the drain. A visibility report
during a reached view records focus before interrupting its timer. Pause also
records the boundary before retiring any queued receipt wake. Pump after each
command. The registrationAndBackground test enters a pin during a receipt wait,
then pauses with both obsolete wakes queued. On resume the pin needs 500 ms
and the receipt still needs 2000 ms. The host fixture exercises the pinned
mailbox timer methods. Android lifecycle registration remains open.

The interrupt callback takes an optional pause timestamp. Pass that exact sample
through the host interrupt to elapse, even if cancelling a sleeper runs slow
synchronous cleanup. Other interrupts retain the normal running clock. The
fixture adapts the pinned interrupt signature and elapsed sample in prepare.sh.
For a 1900 ms pause, 2100 ms receipt and 500 ms cancellation, resume with
100 ms to settle and 200 ms to delivery. No background delivery is allowed.

Retire and account for the interrupted job before calling cancel. A synchronous
cancellation hook can report focus loss and re-enter interrupt. It must find
no old timer. The focus-loss regression pauses at 1900 ms, reports a hidden
pin after another 500 ms inside cancellation, and resumes elsewhere. Delivery
still takes 200 active ms and the arrival remains on its original fallback.
