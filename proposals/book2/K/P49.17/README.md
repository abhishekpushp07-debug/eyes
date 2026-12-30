# P49.17 · The loop, timed

From the checkpoint root run `bash K/P49.17/tools/dev/loop-timing.sh --fake lib build-loop`.
In a checkout use `proposals/book2/K` in place of `K`. Use JDK 17+, Bash 5, GNU coreutils,
cmp and the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. Use a fresh output directory.

The timed JVM test saves three successive edits to temporary synthetic opcodes. P49.03 observes real file
events with a 150 ms quiet interval. P49.02 caches identity lowering. P49.07 pushes into a fake
folder and checks the selected snapshot. P49.08 receives the immutable result. The wording
changes with the same world hash, insertion stays hidden after the current row, and an altered
result stops replay before input two. A separate finished replay follows both recorded decisions. It updates all finished rows on a full fit,
including the insertion hidden by the live cursor. Divergence keeps the previous accepted list intact.
An untimed check also changes the unreachable wording to distinguish retention from a fresh read.
This uses a synthetic journal and in-memory rows. Durable P35.08 history and a real engine remain open.

The timed edits run through app/src/debug ReloadOwner with no outstanding audio. Supply one
serialized debug owner with the observer's changed callback, the same live selection callback
and a loader for the accepted immutable snapshot. Selection must be synchronous. Only setAttached may
reenter the owner. Freeze the playback journal during a handoff.
The owner commits the active session, history and notice together. These trials have no
intervening player input. Use a new owner at a fresh session boundary after draining the old one.

For an outgoing recording or reader request, call bindOutput once and retain that request's
listener through cancellation. Report TERMINAL for its actual outcome and DRAINED only after
the sink closes and all accepted buffers including the fade retire. They can arrive in either
order. Returning from cut, a timeout or a temporarily empty queue supplies neither.
A cut or status read may lose its reply with an IOException.
Keep any inline signal and wait for the original listener or another attachment probe.
Do not repeat a possibly queued cut. Other exceptions propagate.
Preserve the original listener for late signals. Missing evidence holds the redraw.

Call setAttached(false) on surface departure. Keep the same owner through reattachment.
Call setAttached(true) to reconcile before publishing any waiting row. The optional status
callback must return evidence for that exact output request, even after a replacement is
selected. Return an empty set on uncertainty. Serialize attachment changes and reports
on the owner thread. If the surface detaches and returns inside a status read, reconcile
the same unresolved request once more before publishing. Further changes during that second
read wait for a callback or the next external reconciliation. A repeated true alone does
not schedule another read. If the surface leaves and returns inside the final selection read,
check the pin once more before publishing. Only a stable read can drop the pending edit.
Ignore a missing pin from a departing surface. A newer edit staged while detached
supersedes the deferred one. Keep the previous row and history together until the new pin is stable.
A second interruption defers the edit until the next external reconciliation. The host must
send setAttached(true) after the surface settles.

Four untimed tests cover those handoffs. A late callback cannot complete a newer request.
An identical reinstall during drain discards a staged redraw without reviving its marker.
A newer checked edit can replace the waiting redraw with one cut for the old output.
When the cut reports both signals synchronously then loses the grant, nothing is applied.

Six further untimed JVM tests exercise withdrawal. The serialized owner installs a complete P49.07
snapshot before folder reads and checks the exact P49.03 prepare through the P49.08 redraw.
Voiding that prepare and preparing the same bytes again during load must discard the redraw.
A late install for the old prepare cannot replace the new one. Evict on every folder withdrawal.
Reinstalling identical bytes during observation permits a fresh attempt at an unannounced
marker. Reinstalling during reload invalidates the redraw and leaves the announced marker spent.

A save during the final marker read or the history callback evicts the installation before
debounce. A failed compile keeps the last good packs and the exact pending prepare. It cannot
authorize a read or redraw. A successful retry can advance the compiler to generation 2
while generation 1 remains pending. The retry cannot install or redraw. Once the fake
authority explicitly voids the original undispatched attempt, a fresh save of those same
bytes delivers generation 3 once and preserves the world hash.

The fake owner also checks the pending prepare when the grant changes. Losing the grant
during the final marker read retires generation 3 even if the marker is missing and the
observer returns early. Restoring the old grant cannot reinstall it. The exact attempt
remains pending until independently voided. A fresh save then announces generation 4 once.

The output loop.csv measures monotonic nanoseconds from file close through watch, compile,
fake push, observer and redraw assignment. No pixel, cable, actual mini, engine, history visibility,
release exclusion, Android or device evidence. DEV remains pending-device. A future authorized
phone run needs isolated edits, the phone recording and a common timestamp reference for save
and first changed pixel. Record all three latencies and check the two second wording target.

The joint JVM compilation uses fake independent epochs and explicitly voids each undispatched
attempt. Keep real F0 enrollment before reads and H3 independent authority and receiver recovery.
Actual host, sink, transport and Gradle module adapters remain open.
Preserve P49.03/.07/.08, P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01,
2D and level 0. No formal acceptance.

When the final selection check detaches the surface, hold both row and history until
reattachment and check the selection again. The second status probe can complete the
outgoing request without authorizing a detached redraw.

### Offline recording review

Use Bash 5 and run `bash tools/dev/frame-window-test.sh` from this pocket.
For a future authorized recording, manually identify two consecutive frames for each
edit. The first still shows the previous state and the second shows the expected change.
Align their timestamps with file close in one monotonic clock domain with known origin.
Do not mix phone and host clocks or use unaligned timestamps. Prepare a private CSV
with header `edit,save_ns,unchanged_ns,changed_ns` and rows word, insert, option in order.
Use unsigned canonical decimal integers of at most 18 digits, relative to the same origin.
Run `bash tools/dev/frame-window.sh path/to/measurements.csv`. The interval excludes its
lower endpoint and includes its upper endpoint. A wording interval straddling two seconds
is uncertain. The other edits have no timing threshold. Clock alignment, frame choice,
pixel content and the edit outcomes require separate evidence. This calculator does
not capture, verify or publish a device recording.

A failed final selection read leaves the last visible row and history intact.
If the departing surface fails after a synchronous return, spend the same single
retry on the new surface. Otherwise retry on the next attachment notification. Only a stable read can publish the
same installation or permanently discard a superseded edit. No background retry.

If a newer installation overtakes a deferred redraw, retire the deferred edit
before replay. An I/O failure during replay leaves the visible session intact.
Only a fresh accepted change may start another replay. The fake loop checks
this after two interrupted final reads and a lost selection after loading.

If selection is unavailable before the folder observer accepts a marker, leave
the current output playing and the visible row and history untouched. The next
notification can retry the same marker. A successful retry still waits for both
terminal and drain signals before replacing the visible session.

A status provider may lose contact while its signal set is being read. Retain
each signal already delivered. A partial read cannot substitute for a missing
drain. The original listener can finish the handoff after a newer marker retries
without cutting the same request twice.

An unsuccessful or duplicate observation cannot by itself retry a deferred
redraw. Keep the visible row and history unchanged until an explicit attachment
check, actual drain or a new accepted redraw. A drain or attachment delivered
inside observation still counts and is reconciled once the callback returns.
