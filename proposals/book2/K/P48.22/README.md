# P48.22 · Descriptions and tap controls

Isolated JVM draft. From the extracted checkpoint run with fresh output paths, JDK 17+ and
the existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars.

```sh
bash K/P48.13/run.sh lib build-targets /path/to/reference
bash K/P48.22/run.sh lib build-access build-targets/model /path/to/reference
```

In a checkout use proposals/book2/K. Use technical pin 5318a2bce38e7d2a08aaed51390d89613e977155.
The runner checks ZoomGeometry and uses scratch Surface and Compose state cells. It compiles
the P48.03 fake and geometry, then the .11/.12/.15/.22 viewer, then tests. Only verification
projects a film menu onto .21. Keep that host fixture outside the Android module graph.

Supply one serialized visit, one validated frame count, matching StepControls and ClipZoom,
writer rows in frame order, neutral localized names, visible picture points and the ordinary
picture hit test. Reject incomplete or ambiguous names at intake. The projection hides blank
and colliding names and out-of-bounds rows. It cannot judge whether a name gives a clue away.
Keep P48.10 speech and sound captions visible through the viewer, including the 2D fallback.
An open description pauses and seeks. Rebuild buttons after a change, on timeout and whenever
presentation changes. Pass the presented timeline frame, never a seek request or a still index.

Use this confirmation control with touch exploration or the two-press setting. The host owns
the monotonic clock, recommended timeout, bar checks and dispatch through ClipAnswer.confirmed.
Pass twins::cancel when entering a question. Close the old projection when leaving its visit.
Use the same ClipQuestion for a replacement visit. Its enter call retires the old answer
before its cancellation callback returns. The menu reads that visit's retirement flag,
including during presentation, navigation and label lookup. A draw interrupted by a new
visit stops requesting labels, instants and named points from the old host and returns null.
A lazy description or point list may switch visits while returning its size or an item.
The viewer checks the visit after each read, including the last. This also applies when a
region hit triggered the draw. The old hit cannot change the new ring, even if both visits
have the same frame and the outgoing surface has yet to close.
Only committed stretch handles carry into a new visit. A pending drag or confirmation expires.
For deferred delivery, pass the host queue as ClipTwins' dispatch argument. Schedule the
supplied action intact on the same serialized owner. The second press checks the timeout.
An ordinary redraw preserves the pending action. A cover, new attempt, edit, departure or
replacement visit cancels it, even during dispatch. If dispatch throws, its undelivered
callback becomes inert and the failure propagates. An attempt started inside that call
remains valid. Delivery consumes the attempt before calling confirm, so a sender can
navigate without allowing the same callback to send again. Perform
the live question check and ClipAnswer.confirmed synchronously there. Deferring the raw preview
beyond that call would lose the guard, particularly when a new attempt uses the same preview.
The tap tests compare the resulting targets to P48.15, including stills and stale callbacks.
Named fixture actions model the reader. Neither a Compose semantics tree nor TalkBack was run.

Bind one menu per surface. Activating a button consumes the menu before dispatch. Call
described.block() once as each cover or withdrawal starts, before the next redraw. Keep its
returned dismissal with that occurrence. Call it when that cover ends. Repeated dismissals
are harmless. The menu stays empty until all covers end. Blocking immediately cancels the bar,
retained controls and any menu under construction, including during playback, and calls
answer.leave(). A cover during presentation or departure retires the pending menu or move,
even if dismissed immediately. A replacement during label lookup leaves only the new menu usable.

Dismissal alone never restores the menu. For immediate draws call buttons on a fresh authorized
presentation, including fallback or a return to the same frame. For a delayed draw call
queueButtons(displayed, state) when scheduling and enqueue the returned callback. On delivery,
publish a non-null result immediately. Null means discard the draw and leave the host untouched.
A cover, close, action or newer draw retires pending work. A callback can publish only once.
A move discards a draw queued before the press. If cancellation queues a replacement during
departure, that draw survives and the move stops. Retained presses cannot discard that draw.
Requesting interval playback through P48.15 also cancels the bar. A draw queued before
that cancellation cannot present the old paused frame inside the callback or during playback.
To reproduce, mark 13 through 68 and queue a draw at 68. Start playback and deliver the draw.
It must return null. The old From button could otherwise change the start to 68 while playing.
A cancellation during label lookup also stops the draw. A fresh presentation of the paused
frame can still replace a play request and supply a new menu. The host must withdraw any draw
scheduled after cancellation if playback starts before delivery. Keep using block() for covers.
Queuing a redraw during a lazy read stops the old traversal on that read, even on the same visit.
The interrupted direct call returns no controls. Keep the newer draw queued. If a cover intervenes,
discard both draws and schedule a fresh presentation after dismissal. The reader must select
the point and arm it again, even when the same timeline frame and fallback still are showing.
A fresh draw inside cancellation can bind Arm immediately after dismissal. Use the
matching P48.15 preview guard. A replacement missing its descriptions can still step
and confirm on the strip. Its missing descriptions remain an intake defect.
Keep scheduling, delivery and input serialized. Delaying a direct buttons call loses this protection.
A rebind during a press's clock read retires that press. A completed arm on the same preview
keeps its original deadline through a redraw. Expiry offers Arm again. Close the visit before
changing question or content. The host owns these notifications.

The film fixture projects P48.21's title-bound Host and FilmSave. To reproduce the old failure,
start a replay and defer a call to controls. Restore the visit and publish Resume. Calling the
deferred method now binds Skip to the replacement and consumes its menu. Instead schedule
the result of queueControls() and deliver it once. ClipActions.queue checks the request before
reading any labels and after binding. Discard null without clearing the displayed controls.
A newer draw supersedes pending work. Until a replacement publishes or the host invalidates
the menu, displayed buttons remain usable even when a draw schedules its own replacement.
A press cancels any waiting or in-progress draw before dispatch.

Invalidate on replacement, exit delivery and every call or background transition, even between
renders. Wait for both blockers to clear, then offer Skip first and Resume second. A changed
or missing edition closes a saved replay with its return to title still pending. Offer Replay
only after delivery and with verified media. A new replay starts at zero.

In this fixture, save() checkpoints a live visit without consuming a displayed button.
Use restore() to replace a gate on the same owner. Use handoff() to move the visit to a
new owner. Saving and constructing a second route without retiring the first used to let
both routes deliver RETURN_TO_TITLE. A handoff takes a fresh save, retires the old route
and its buttons and draws, then opens the replacement with a copy of both active blockers.
A retired route cannot save, replace, navigate or publish. Drop a null draw. Read controls
and request a handoff only on the live route. Never give navigation the raw gate.

For a delayed exit, enqueue the result of queueExit(). A route can survive several
explicit replays. A retained route method used to take the next replay's return to
title when it ran late. Each request now captures one gate and runs once. Restore,
Replay and handoff retire old requests. A refused request leaves the menu and any
pending exit untouched. If blocked, schedule a fresh request after both interruptions
clear. Navigate only on a non-null result. An ordinary save keeps the request valid.

For a delayed sample, read `val report = route.position` at registration and pass
that callback to the queue. Reading the property inside the delayed action would
target the next visit. Each read binds one sample to the current gate and stretch
of uninterrupted playback. Even a refused sample spends its callback. Skip, Replay,
restore, handoff and interruptions retire pending samples. After Resume register
fresh callbacks. A save or redraw keeps them valid. Immediate `route.position(ms)`
calls still use P48.21's playing, range and forward-progress checks.

For completion, register the callback returned by `route.queueCompletion()` when
playback starts. Looking up the gate on delivery could close a later Replay.
Even a bound `film::ended` could close the same visit after an interruption and
Resume. Like a position sample, a completion belongs to one uninterrupted stretch
of playback. Register again after Resume. Only a current completion closes the
film and retires the menu and pending draw. Deliver the exit through `queueExit()`.

This is a serialized in-memory verification host. Production must enforce one live owner,
supply current interruptions on restart and persist the latest title record and delivery.
Stale records, crashes, durable navigation and Android lifecycle wiring remain open.

Actual film traversal, timed captions, guidance, time policy, host wiring, device and screenshot
checks remain open. Preserve P48.15/.21, P41.09/.11/.12/.16, P40.05, level 0, CAST-01,
LOG_ROW, 2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01, P26.25,
independent P35 and P42 reviews, P42.25 GO and P50 owner GO. No formal acceptance.
