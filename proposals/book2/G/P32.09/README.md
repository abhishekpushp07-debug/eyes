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
Keep a single ViewingDrain(queue, clock, token) per playback. The nonblank persisted token
must identify the session, revision and queue generation. Use ordinary steps for unbound items.
Keep Playback.pump's timer, pause and recap guards. Replace its drain through duration calculation with
the following call. Supply the host's current view through visibleKey.

```kotlin
val duration = viewing.pump(
    this,
    canDrain = {
        !gated && waitMs == ZERO_MS && !midLock &&
            current.mode != DirectorMode.ENDED && current.mode != DirectorMode.WAITING_FOCUS
    },
    visible = { visibleKey() },
    instant = { current.pace == Pace.INSTANT },
    afterStep = { if (skipping && !fixed) waitMs = ZERO_MS },
    otherDelay = { minOf(nextWait(), receipts.nextDelayMs ?: Long.MAX_VALUE, presence.nextDelayMs) },
)
skipping = false
```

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
