# Conversation deadline

Use JDK 21, GNU patch and set LIB to the Kotlin 2.5.0 embeddable compiler and runtime jars, kotlinx-coroutines-core-jvm, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3. With the technical tree at 5318a2bce38e7d2a08aaed51390d89613e977155 and the F proposal overlay, run `bash proposals/book2/F/P29.12/check.sh`. The host fixture compiles the P29.11 owner with the same two VM input declarations as its check. It uses an in-memory store. The chat source keeps engine internals out of its API.

Attach one strip per non-null wait. Read titleLabel in the title's label slot, and sample a monotonic clock only inside the hairline draw callback. Paint one hairline under the header or in the travelling question bar with the normal or alert colour. Anchor on entry and on pause or resume. After owner checkpoints at 20% and 10% remaining, request the returned tick once. A late sample crossing both boundaries coalesces them. Saves, reattachment, draw, deliberate pass and expiry are silent. Reduced motion rounds the visible remainder up to the next tenth.

Keep one DeadlineSlot per playback host. On a successful director claim, call replace with the saved occurrence and wait fields before exposing the new owner. Even a reclaim of the same occurrence retires the old view silently. Keep the returned strip as the source for this claim. Capture it for timer and close callbacks.

At each authoritative navigation, lock or visibility change, call `slot.route(source)` synchronously. This immediately unmounts the prior surface. Capture the returned route **before** queuing any view work. In that work, call `route.present(occurrence, interaction, site)` once. Use the routed occurrence and the visible interaction index, or null when locked, unrevealed or hidden. The check uses the pinned QuestionBar.visible rule with its Compose annotation removed. A late publication cannot replace a newer surface or clear it with an old lock. A hidden or cancelled route cannot be reused.

Read titleLabel and draw from the returned surface. After synchronous speech or any reentrant callback, recheck `surface.isMounted(source)` before handing either site to the host. Check `surface.isCurrent(source)` before exposing or invoking a header reply action. The travelling bar stays passive. Dispose the route if cancelled before publication, or dispose its surface on unmount. Neither operation affects a newer route. A clock callback that changes routes invalidates the queued draw. Navigation preserves the timer and its progress.

Use `slot.isPresented(source)` for progress feedback on either mounted site. It becomes false immediately when a new route is captured, even before a delayed lock or navigation is published. Only the header may submit replies.

The isolated check applies `check/SessionControls.patch` to temporary copies of ChatPlayback, LiveConversation, SessionControls and OptionTray. LiveConversation observes the playback's timed binding and rebuilds the projection on a new frame or binding. Disposal retires that tray. A queued action cannot follow a new binding, route or tray. An ordinary question still uses playFrom.

Key the frame collection by SessionControls and the deadline collection by its sender.
Both change on playback replacement and on a new foreground visit. A replacement can
reuse the session and mount while paused, with the old frame still visible during a save
or replies held pending confirmation. Resume from both current values before projecting
the first tray. Delayed updates from the paused visit belong to its old collections.
Keep one visit flow per playback and lifecycle pair. Disposing its observer clears only
that flow and invalidates any queued press even if the old session and timer remain live.

## Publishing and retiring replies

On the serial UI writer capture `previous = playback.deadline.value`, the exact session frame
and the foreground visit before preparing a route. Use `slot.Replies(source, surface, run, exit, post)`
for a timed question, including a paused surface with a null run. Only ordinary questions publish
null replies. A passive bar can show progress but cannot submit a choice.

Call `playback.publishReplies(previous, frame, replies, resumed)` before exposing a prepared
surface. Supply the captured visit's passive foreground predicate. A timed press reads it
on both the UI and mailbox threads. Use a thread-safe token such as identity against a
StateFlow value. Never read an Android lifecycle from the mailbox. A fresh read of the latest
visit could revive an older press. The provider checks the frame, playback, surface and run,
atomically exchanges the captured publication and checks again after synchronous observers.
Each successful exchange has a fresh identity, even on the same frame. A failed postcheck
leaves replies held unless a newer provider already took over. On refusal discard only the
projection and route prepared by that attempt. An older route cannot dispose a newer one.

During a P35.23 timed return, withdraw old gestures and keep the destination hidden. After
anchoring the original timer's exact restarted run, use
`playback.holdReplies(previous, frame, source, run, resumed)` for the host confirmation.
Return its Boolean to the return presenter. A hold exposes neither timed nor ordinary controls.
Only a successful final press permits a fresh publication. Keep the hold on rejection and let
the presenter pause only its own run. The return host owns its single cue. Progress alone never
changes the reply flow.

On playback teardown call `playback.retireReplies(expected)` with the exact publication and
retire the captured strip silently. This permanently closes the provider, including ordinary
controls. A stale teardown cannot withdraw a successor. Routine lock or navigation instead
withdraws the route and retains a timed binding or a hold until reattachment.

A resumed owner starts with a visit token. Registering its observer can replay ON_RESUME
synchronously. Keep that first token so a press on the first frame works. Pause or disposal
clears the token. A later resume allocates a fresh one even if the frame, publication and
timer run are unchanged. Key the collection by the visit flow and its current token.
When a route change redraws the tray ahead of the collector, the new collection starts
with the current token. A delayed delivery from the old collection cannot keep the
previous tray on screen or disable the first fresh press. A paused owner has no controls.
The mailbox checks both the controls visit and the publication's visit, plus the coroutine
scope. Only the UI reads the Android lifecycle. A late acknowledgement still closes
a committed wait once but cannot start a flight on another visit.

To reproduce the registration bug, mount an already resumed owner, replay ON_RESUME during
addObserver, then pick physical option zero before rendering again. The first tray must
work and the next render must retain the controls. In the separate pause case, queue that
tap, pause, acknowledge an equal save and resume before dispatch. Only a fresh tap may win.
The provider remains fixed in this check to isolate lifecycle invalidation from route changes.

For the delayed-collection case, queue a press, pause the owner, acknowledge an equal save,
queue a travelling bar and return to a new header before the bar publishes. Keep the old
collection delayed through the next render. The late bar and old press must do nothing.
A new press at 39,999 ms chooses physical zero. At 40,000 ms the owner instead commits a
timeout with no selected line. Release the collector and check for one observer and the
same fresh controls. Repeat a paused render with an ordinary question.

The actor-side proposal in `check/SerialDeadline.kt` posts directly to the session mailbox. The mailbox retains ownership of a successful post, including its discard callback. A failed post releases the pending tap immediately. On the serial turn, the visible frame, current publisher frame, director controls, mounted tray, route, interaction and timer run must all still match. The isolated SessionPublication patch checks held writes even when the replacement has no inputs. A same-count save can copy an equal frame while StateFlow retains the visible instance. Accept that copy only with the original visible instance, identical view and equal current data. A newer step can be waiting for a save while the player sees an older frame. That older tap cannot spend the wait.

The owner arbitrates at dispatch time. Only a committed manual choice fetches the selected line. A refused choice can still close by timeout. A refused timeout keeps a zero-length wait. Explicit pass uses letTimePass. Manual physical zero stays Choose. Both marked timeout zero and legacy skip reach the VM as Timeout, which only the VM resolves.

SessionControls acknowledges closure on the UI dispatcher. Only the matching pending token can return the exact chosen line to the sender once. A silent reply has no ready line. Retiring a tray after a commit prevents a flight without losing the exit. Committed closes outside the reply path use close with the captured strip and standard exit. Teardown and replacement retire silently.

The JVM check compiles the pinned ChatPlayback with the patch and fixture director. It omits the Compose annotation and unrelated proofs. TitleSession forwards state and playFrom on a reduced constructor. Four cases drive the pinned SessionActor command loop and save callback as extensions on a reduced actor. Other cases advance the real mailbox manually. The publication, save health, focus, reveal and option predicates use selected pinned code. The P29.11 timer drives a synthetic store.

The JVM check executes the patched rememberSessionControls body and extracts the two
LiveConversation collectors. ReplyMount supplies a synthetic lifecycle, keyed memory,
an effect applied after render and delayed StateFlow updates. Replace playback on
the same resumed owner and deliver the previous frame and deadline in either order.
Also mount a paused replacement on the same session during a held zero-input save and,
separately, after a successful reply hold. Queue a press before replacement and deliver
it while paused. On resume check the first frame and binding before delivering the paused
updates. Only the new tray can act at 39,999 ms or expire at 40,000 ms. One observer remains
until disposal. The fixture models a sender per controls instance for a fixed host and thread.
In a separate case the provider sees a pause and a new visit before the controls observer
or timer has received either event. Rebinding with the previous visit fails twice while
the frame and publication stay unchanged. Dispatch the queued tap, republish for the new
visit, submit a fresh tap and then deliver the old refusal. Only the fresh tap spends time.
The pinned reader also receives a stale save failure after a successful recovery and
publication. The current tray stays usable.
It does not emulate the Android scheduler.
The fixture uses ordinary lists and fields in place of persistent collections and Compose
state. The remaining LiveConversation layout stays a patch check. Boot, scheduling, frame data, body lookup,
IO, idle decision acceptance and the host that supplies a binding remain synthetic.
Production host wiring, real Android mounting, recomposition, SHOT, haptics, assistive
technology, durable writes and VM branch effects remain unverified.


For P29.24's optional lifecycle check, run `bash proposals/book2/F/P29.12/check.sh --provider DIR`
with ROOT pointing to the technical source tree. DIR must be a new directory. Compile its
top-level Kotlin files alongside that check's existing Input, OptionView, QuestionBar, timer,
strip and kernel sources. This mode stages the reduced provider only. Run the ordinary check
separately for the strip, draw-command and binding tests.
