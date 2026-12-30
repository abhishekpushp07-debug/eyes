# P27.19 · Playing a recording that has sound

JVM proposal for 5318a2b. P27.16, P27.18, P19.08, P23.01, P25.25, P26.01 and Book 1 GO remain prerequisites.

Use one serialized Selection outside both restorable copies. Build a fresh Track.finished(entries, durationMs) from validated rows and pass the same entry objects to one RecordingView. The host must independently match the asset and never regenerate authorization from a save. Pass a fresh handle per select(track, clip), with no aliasing behind handles. Keep the session bounded as it remembers handles. The current grant can be claimed once. On a rejected view binding the caller still owns the player and must close it.

Selection starts without focus. Route current focus to Selection.focus and resume explicitly after loss or hiding. Replacing or withdrawing closes the previous player or releases an unused handle. Before releasing any handle, the host pauses active playback and requires a synchronous
`VoiceClip.confirmSilence()` acknowledgement for that handle, including pending fades.
Return false for unknown or pending silence. A failed pause, confirmation or release during
retirement propagates and blocks further selection. Never retry an ambiguous operation.
A distinct unused replacement is retired separately. On mute, withdraw before switching to the silent clock. Constructing a muted player alone ignores the grant and leaves it with the host. Dispose silent players separately.

For live playback supply a director reveal callback and queue hurryAction() for the current line. Call frame() on display frames for clip or clock playback. The clip stops at the exclusive end. The 40 ms fade is provisional. Synthetic checks assume trusted synchronous controls. Deliver visibility changes from the screen owner outside clip callbacks. Never recursively hide the screen or pause from a position getter. Repeated loss of the same focus state is safe. A position read that triggers a newer
sample or a seek discards the old return value. The regression cases seek to 5000 ms
during an end sample and hand off to a new live line at 5200 ms during a frame. Real output, bus arbitration, recovery, rendering and performed stops remain open.

For timed muted playback use `RecordingPlayback(track, clockMs = clock)` with an optional trailing
live reveal callback. Supply a synchronous non-reentrant monotonic millisecond clock on the same
writer as the view. Pass the player alone to the view. The P27.16 note about manually supplying
muted deltas still applies to the original constructor. The clock constructor accepts no grant or
manual elapsed deltas. Use `visible(false)` on departure and resume explicitly after returning.
A delayed frame or pause stops at the next live mark. Only the director can reveal the row or
begin the next line. The muted clock never takes audio focus.

Run from the archive root with JDK 21 and LIB pointing to the existing Kotlin and JUnit jars.
This compiles P27.05 against the P27.16 kernel ID double, then compiles recorder code separately
against those engine classes. The duplicate row fixture is excluded. All inputs are synthetic.
Title and Android behavior, device output, CAST-01, LOG_ROW, the 2D fallback and chapter holds
remain open or unchanged.

```bash
bash proposals/book2/D/P27.05/check.sh
```

A queued hurry belongs to one live play interval. Discard it on pause, loss of focus
or hiding the screen. After explicit resume bind a fresh action even on the same line.
An action captured after focus loss, hiding or explicit pause is inert. A natural end mark
leaves the active line with the director. Direct hurry remains a synchronous director input.

## Replacing a finished voice screen

Use one serialized Selection for the voice bus. For each authorized take retain a unique
Track.finished and one selection.Finished(occurrence, track, openQuestion, submit) outside
both screen copies. The host verifies the asset and assigns a never-reused occurrence ID.
Keep the same question opening across replacements. A local cursor supplies no authority.

1. Call selection.select(track, freshClip) and pass that grant to finished.replace(grant).
   A grant from another selection or for a different track cannot bind, even for equal rows.
2. Before leaving, call finished.save(view). It samples the clip once and closes the view.
   The existing silence and release checks apply. A failed retirement publishes no checkpoint
   and blocks further grants. Keep the previous independent checkpoint for reconciliation.
3. After fresh authorization use selection.select with a new, unaliased handle for that track.
   Call finished.replace(newGrant, copy) to compare a copy or omit the copy to use the independent
   checkpoint. A mismatch leaves the grant unused. The accepted clip seeks while paused.
   Route focus through selection.focus and require explicit play. Hiding time never advances a clip.
4. Call finished.withdraw() to revoke that screen owner. Call selection.withdraw() to retire any
   outstanding grant before leaving the bus. Never withdraw a successor for an old screen.

The JVM cases use synthetic clips only. They cover a 5200 ms restore, exact tapped message,
two stale copies, foreign grants, unconfirmed silence, failed seek and replacement during seek.
The P27.16 verify.sh command also runs these cases without a device.

## Search seek failure and switching sound off

On a failed voice seek, discard the screen. The player closes, attempts to silence and release
the clip and propagates the failure. Do not save the displayed offset or trust its menus.
A failed stop blocks subsequent voice and muted replacements on this owner.

For a planned transition, call finished.save(view), then selection.withdraw() while still
owning that grant. After confirmed shutdown call finished.replaceMuted(copy) { monotonicMs() }.
The P27.16 silent cursor starts paused at the same checkpoint with the same message selection.
On unmute save the silent view, acquire a fresh grant and call finished.replace(grant, copy).
Keep the authorized take and question outside both copies. Withdraw the finished screen
before changing takes. Validate the hit and target against current history before submitting.

Run from the checkpoint root using the pinned source tree and existing jars.

```bash
BASE="$PWD/tech" LIB="$PWD/lib" bash proposals/book2/D/P27.19/verify.sh
```

## Search selection across a question lookup

For a search result, build one `selection.searchResult(occurrence, hit, resolve, openQuestion, submit)`.
Return if the opening is stale and the result is null. Use the owner's track for the independently authorized voice grant. For silent playback,
withdraw any voice grant before calling replaceMuted. Tied spoken rows can only use silent playback.
If a tied track is offered a voice grant, replace returns null without claiming it. The host still
owns the grant and must withdraw it. Tap hit.selectedRow on first open. Preserve that exact message
when presenting a result menu even when the highlighted tick belongs to a later row.

Resolve the never-reused occurrence on the serialized writer with a pure synchronous read of the
current search index and result. Return null on uncertainty. A requery can return a new result for
the same immutable row list and row number. Rebuilt history and a different hit both retire the
owner, including during question resolution or a restore seek. An answer requires the original
question object. A retry needs a new authorized opening. Still withdraw the owner on every actual
selection change and revalidate the message and answer at the host write.

MarkedHitTest compiles synthetic P27.18 branch groups and indexes the selected full branch with
P27.17 and its Target double. A separate silent history has coincident offsets. The recorder
consumer compiles separately. The producer combines compiler and engine drafts for this fixture
only. Real asset and script resolution, bus, session and UI wiring, durable recovery, prerequisite
gates and existing holds remain open. No integration or ledger change.

## Keeping a marked answer tied to one question

Have the session writer return the same Question instance while that opening is live.
Return null when it closes. A different object, even with the same ID, is a new
opening. Once the result observes either change it permanently removes Answer from
this take's menus. The recording, cursor and Save action remain available while
the history and hit still match. Withdraw the owner on a real selection change.
Use a fresh authorized search result for a new attempt.

The menu claims the opening before handing the exact message to the writer. Treat a
lost submission reply as unknown. Check the writer's committed result independently
before issuing a fresh attempt. Neither of the local copies can authorize a retry.
The host must still invalidate an opening that changes between reads, keep the claim
outside the screen and validate the opening at the actual write. This in-memory
fixture proves request behavior only.

## Withdrawing during a start or hurry fade

Withdrawal closes the cursor immediately. If a synchronous start or fade is still in
progress, wait for the outermost command to return before confirming silence and
releasing its grant. A start that finishes after withdrawal needs a pause first.
Keep the voice path reserved throughout. A pending fade fails the silence check
and blocks both replacement and reuse. Do not retry an uncertain release.

The shared JVM fixture uses the P28.12 VoicePath and CallAudio with synthetic
output. Run this directory's verify.sh from the checkpoint root as above. Keep
output and withdrawal on one writer. Wait for the command to unwind before
selecting another clip or resuming a waiting call with fresh focus.

Focus loss inside start pauses the cursor at its requested mark. Pause the clip
only after its start completes, once even if withdrawal follows the loss.
A new focus gain still requires explicit resume and a fresh hurry action.

## Paused seek and the following call

Keep the original voice grant through a synchronous seek, even when a callback
withdraws a paused cursor. A replacement can be reserved during restore but
cannot claim the path until the old seek and silence check finish. A withdrawn
cursor ignores further seeks and play. If both seek and silence confirmation
fail, the seek error retains the confirmation error as a suppressed failure.

A lost reply blocks reuse of that selection. Only an independent host observation
of silence for the exact outstanding grant can free the shared path. The shared
fixture models that observation separately and replays a late release after the
call connects. The recorder never retries the stop or accepts a stale reply.

When the old stop loses confirmation during restore, the reserved successor stays
unclaimable. Withdraw the selection to retire that unused handle exactly once on
its own silence check. This does not release the original grant or clear the
selection's uncertainty. Never alias the two handles.

## Withdrawing during pause or live completion

Ordinary pause, focus loss and live completion keep the grant through the clip's
synchronous pause. An in-flight pause rejects replay, seek, nested line control
and checkpoint publication. Withdrawal closes the cursor immediately. After
pause returns, confirm silence on the same handle before releasing it. The
withdrawn line cannot reveal. A following call needs its own grant and focus.

A thrown pause closes the cursor and quarantines the selection, even if the
clip appears quiet. Do not issue another pause or release from a saved cursor.
Both muted and voice replacement require separate host reconciliation after
an uncertain stop. The synthetic fixture checks pending and committed output,
including a lost reply and a late release while the next call is active.

## Binding a voiced branch

Have the serialized host verify the selected thread, branch and asset independently.
Keep one VoicePath instance per authorized take outside screen copies. Give it to
Track or Track.finished and retain that very instance as immutable clip metadata.
The voicePath getter must be a plain, non-reentrant field read with no side effects.
A missing path, sibling path or newly constructed copy with equal labels fails
selection before spending the handle or retiring the current grant. The caller
still owns a rejected handle. Never rebuild the path from saved labels.

Plain clips and plain tracks remain paired for the existing host fixtures. Never
strip a path for that interface. The authority comes from the host. This check
cannot verify the bytes in the clip. Reuse the approved track to replace a screen,
and get a fresh clip for that path. Even a matching branch cannot clear a failed
silence check. The P27.03 playback bridge tests synthetic branches and real grants.

## A voiced search result from a written index

Retain the original written track on the host-approved VoicePath.
Pass that exact track and its marked projection to searchResult. The
writer checks the original caption objects, targets and duration before
opening a question. A sibling path on the same projected rows or a copy
of the original track cannot establish this pairing. Keep the approved
projection outside saves. Only the host verifies clip bytes and marks.

From D run the recorder checks. With both drafts present, run the
joined IndexedPlaybackTest suite to exercise the twin switches below.

```bash
BASE="$PWD/tech" LIB="$PWD/lib" bash proposals/book2/D/P27.19/verify.sh
BASE="$PWD/tech" LIB="$PWD/lib" bash proposals/book2/D/P27.03/verify.sh
```

The duplicate hit stays on the second message at 5000 ms after a pause,
reselection and mute. A tied notice has no action. The index keeps its
one-second written duration. Actual media and interface checks remain open.

## A different take during transport

A tap can seek the active clip without replacing the screen. Recheck the
selected hit on both sides of that seek. During save, check again as soon
as the final position arrives, before pausing or releasing the handle.
Release can synchronously restore the old result. Once a different history
is observed the old screen owner stays retired, even if both saved copies
still match its previous checkpoint. Ordinary display frames skip that
extra lookup.

Use the existing serialized host and a fresh search for the selected take.
Its original written track and approved VoicePath still own the grant.
Callbacks on the old screen cannot answer a question with the same ID or
claim the new clip. The index resolver must read the current selection
independently. A change hidden entirely within one callback needs host
invalidation because the recorder cannot observe it.

## Failed position read at save

If a final sample throws, discard the screen owner before stopping the
clip. The getter may have changed the selected take. A stop callback
may restore the old hit, and neither earlier copy can certify it. Keep
the original failure and attach any separate stop failure to it. After
confirmed silence the host can withdraw the old grant and make a fresh
lookup. A lost stop reply still blocks the selection for reconciliation.

## Speaker refusal and a focus change during hurry

Use the exact director take and selector snapshot to publish a speaker.
If publication is refused, check that the selector and its rows still match
that snapshot. Never bind audio to a refused preview. A missing reply can
also follow a committed change, so reconcile with the selector first.

A queued hurry belongs to its original play interval through the end of
the fade. Losing focus during the fade cancels that reveal, even if focus
returns before the fade ends. The line stays paused at its sampled position
under the director. If the take still owns the line, resume explicitly
and bind a new action. Direct hurry remains synchronous director input.
For a different take, retire the old handle and issue a new grant even
when the labels and marks match. Give the replacement focus and call play.

Block a second start from the final position sample through the cut.
If the fade reply is lost, keep that handle reserved. A late reply during
the next speaker selection cannot restart the old mark. Retire the old
grant and confirm silence before a replacement plays. Keep the original
fade error if a deferred stop also fails. A failed confirmation leaves
the voice selection blocked for host reconciliation.

Run the synthetic handoff cases with the selector, live screen and playback
from the checkpoint root. The joined fixture uses the P27.16 kernel IDs.

```bash
LIB="$PWD/jvm" bash proposals/book2/D/P27.19/check-handoff.sh
```

A real voice bus, performed script, device and chapter approval remain open.
