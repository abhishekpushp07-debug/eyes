Run `bash check.sh LIB` with Kotlin 2.5 compiler libraries, JUnit 4.13.2 and Hamcrest 1.3.
For each episode supply resolved stage anchors with block::get and span facts at the post-item boundary.
The schedule gives minimum dark milliseconds per anchor. Use elapsed monotonic time and a fresh wake.
StageSleep is an isolated engine consumer. Supply a successful schedule only. Use one instance per
playback. Check canReveal before every reveal, including hurry and resume. Call afterItem synchronously
after each reveal. For a returned opening, start sleep without a new notice and pass the same opening
to dark on the first fully dark frame. Call wake only for a fresh press, using the event timestamp
on the same nonnegative monotonic clock. Only success permits the next reveal. Rebuild on replay.
The JVM harness compiles the two drafts together to exercise the boundary without introducing a
compiler dependency in the engine. Real director wiring, default reader support, motion, sound, notifications,
module integration and original fixture verification remain open.

Run `bash linked.sh LIB BASE` with the same jars plus Tomlj 2.2.0,
kotlinx serialization core and JSON JVM 1.13.0 and the technical checkout
5318a2bce38e7d2a08aaed51390d89613e977155. The runner patches a temporary
copy only. A stage with `lock = true` and `settle = 1.2501` fails in the
default reader. The opt-in readWithStageLocks accepts these TOML types,
rejects quoted lookalikes and leaves ordinary readers unchanged. Pass all
resolved blocks through episode before using the schedule. The test supplies
a synthetic outcome, starts darkness at 90 ms and requires a fresh wake at
1341 ms or later. Seconds use the parsed TOML number, subject to its floating
point precision. This patch targets the reference alone. Combining reader
extensions and resolving live stage anchors remain separate work.

The linked suite also exercises LockStageBinding.resolve against the reference AST.
Pass all items from one episode, its opt-in binding file, exact post-reveal
boundaries by SourceRef and { grammar.classify(it).kind }. Use CLEAR only when
the timeline proves a safe continuation on every applicable route. An absent
boundary refuses the lock. Mark terminal routes even before the physical end.
Use event("prefix") for a unique narration event. The proposed opt-in selector
outcome("prefix") targets one option's outcome text across that episode.
Selectors require nonblank prefixes without embedded quotes or newlines.
For example, use at = 'outcome("rig")' with lock = true on an episode with
two outcomes left and right. Only revealing right at its Option.ref starts
sleep. Reusing the prompt ref or leaving out the option boundary is unsafe.
The earlier draft lacks resolve and cannot compile ResolvedLocksTest.

This is a lock-only pass. Keep ordinary stage validation separate. Do not
send the new selector through the default choice fallback. Linking grammar,
timeline facts, mixed stage fields, outcome dispatch and the real director
still needs compiler and engine work. Tests supply synthetic facts.

Outcome locks require two inputs from the same lowered episode. Supply the
complete set of OutcomeExit frames per Option.ref independently of the
boundary lookup. Each frame names the unique parent Choice.ref, zero-based
option ordinal, last emitted outcome op index and main PC after that outcome.
A matching Ask normally resumes at the next PC. Late answers preserve the
unrelated PC and retries restore the current PC. Include every reachable
return, including retries. Empty outcomes have no frame and cannot lock.
For each frame supply the worst boundary across all paths reaching it.
Only narration uses the plain SourceRef boundary map.

To reproduce, run the linked suite above. Give option 1 a normal return at
4, a retry at 3 and a late return at 9 inside a deadline. A single CLEAR
by source used to permit the lock. The late deadline now rejects the whole
schedule with BIND_LOCK_SPAN. Removing the retry fact also rejects it.
The caller still has to prove the frame inventory complete and dispatch
the option ref only after its last op. These tests do not run a live VM.

Keep the late deadline in the boundary table but omit its frame from the
exit inventory. Previously the normal and retry frames alone could authorize
the lock. The two inputs must now agree exactly for the selected choice and
option, including the final op index. Any mismatch yields BIND_LOCK_BOUNDARY
and an empty schedule. Other options remain independent. Omissions shared
by both inputs still require detection at the lowering source.

Use LockStageBinding.resolveLowered for emitted programs. Pass the same
episode's ordered AST, main ops and interactions, plus independent boundary
facts. It derives the final op from OptionDef.outcome and matches Ask
positions by lowering order. The lower-level resolve alone cannot detect
a shared omission. Run linked.sh as above. In omittedLateStopRevokesEarlierNarration,
Ask 3 opens an optional answer until PC 10. Drop PC 9 from both old inputs
and the old resolver accepts two locks. The new entry point demands the
missing fact and returns BIND_LOCK_BOUNDARY without either lock.

This conservative check requires every PC after an optional Ask up to
exclusive expiry, even if some PCs never block. Retryable options require
both retry and advance since timeout or proof exhaustion may advance.
Missing proof can therefore reject a safe program. Never invent CLEAR
facts to fill gaps. Verified program structure, actual path analysis,
timeline generation and dispatch after the final op remain separate.

Fresh live steps can use programLocks().outcomes. Keep OutcomePoint in
script model, OutcomeDelivery in the VM and QueueOutcomes in the director.
Pass the same episode's validated addresses to StageSleep. In executeNext
save the cursor immediately before execute(op). After a successful live
dispatch append any OutcomeDelivery.completed(before, world.cursor, emits.size)
to this step's ordered list. History grouping excludes active frames. No
frame or option identity can be recovered from the final world alone.

Use schedule on a fresh step. The event callback queues playback and its
completion marker. The barrier callback queues an action that invokes begin
once and starts sleep. The input callback queues the composer. Never invoke
these actions while building the queue. Stop draining whenever canReveal
is false, including Instant. Run linked.sh with the reference World.kt at
the same pin. The suite extracts its unmodified cursor declarations.

Repro in lateOutcomeEndsBeforeAnotherPreviewOrComposer. A late reply at PC 9
emits Hold and narration before a preview in the same step. Gating at step
end exposes the preview. The barrier at count 2 blocks it and the composer
until a new wake 125 ms after dark. The fixture supplies dispatch cursors
and queue actions. Restored progress,
live director wiring and timeline analysis are still open.

### Executing the VM boundary

Run `bash vm.sh LIB BASE` with the same Kotlin 2.5.0 and serialization
plugin, immutable JVM 0.5.2, JUnit 4.13.2 and the technical checkout at
5318a2bce38e7d2a08aaed51390d89613e977155. The runner checks each input
blob and patches a temporary copy. Only the seed preview formatter and
session-only answer check are trimmed from the selected files. No mock VM.

Reproduce with cardCompletesAfterBothItemsBeforeSuffixAndSend. Choose
the reply. Closed, Hold, Pill and CardEarned precede a main-program Hold
and a waiting Send. Recording the first item puts the lock before the
card. Recording at the end of the step lets the next Hold through.
Step.deliveries carries the successful return at emit count four into
the queue test. No completion is published on a failed final op or a
private replay. A later fault retains an earlier successful return.

## Restoring an outcome

Run bash vm.sh LIB TECH with the same pinned sources and the coroutines
runtime on the classpath. RestoreTest uses the real DirectorSnapshot with
Snapshot.patch applied. Save at count four with both card items visible.
Restore before a wake and the suffix must wait for fresh darkness and a
new press. Save after a successful wake at the same count and the suffix
must run exactly once. An already visible card at count three still needs
the barrier. Never count elapsedHoldMs toward darkness.

OutcomePlayback is a per-step queue adapter. Supply a validated snapshot,
the journal position of the replayed input and its matching step. Visit
skipped events for context, enqueue actions for unplayed events, then add
input last. Drain only while canReveal. Capture on the same event loop.
Discard both queue and adapter on replacement. A receipt is needed only
at the boundary. Null receipts keep the prior JSON shape. Older strict
readers require a version migration before consuming an active receipt.

Production Playback wiring, save migration, animation, audio and mounted
notification behavior remain open. These tests use a FIFO harness.

### Wake provenance
Pass TitlePack.contentHash and EpisodePack.header.contentHash from the
currently installed packs validated by TitlePack.decode and PackCodec.V1.
Never use saved hashes, structure alone or an unchecked header. A wake is
scoped to those two hashes and the complete outcome delay map in canonical
order. Reproduce by accepting a zero-delay wake, saving before the next
event, then restoring the same point at 4000 ms. The old adapter skipped
the new barrier. RestoreTest now requires fresh darkness and a new wake.
Missing revision on a prior draft receipt also re-locks. The caller must
still validate the replay and its visible prefix before constructing the
adapter. This draft does not upgrade saves or change the save format.

### Isolated director replay
Run `bash playback.sh LIB BASE` with the same arguments as vm.sh. The
runner pins additional director sources and omits unused day-break,
interaction and incoming-message projections in the temporary copy.
At completed emit 4 with two visible items, ordinary playback drained
straight into the suffix. With stagedStep, pump must stay at 4 through
124 ms of a 125 ms lock, then accept one fresh wake. Save immediately
and replay the source with trailing bookmarks before draining again.

Use the validated replay source step and its journal together. Pass
OutcomeStage for each staged step, including initial restore. SessionActor
already omits live bookmark callbacks. Report actual darkness with the
opening token, then submit stageWake on a fresh press. Use a new loop on
replacement. This patch exercises Playback and RevealLoop in scratch.
SessionActor wiring, mounted callbacks, migration and product gates remain open.

## Admission across the session and reveal mailboxes

Run `bash actor.sh /path/to/jars /path/to/reference` with the same reference
as playback.sh. The test compiles the pinned Navigation and MountedControls
predicates, VM, journal and patched reveal loop. Writer is a single-writer
test fixture, not a running SessionActor. No mounted code is patched.

Choose an option with a timed hold and then a second question. With no
new visible rows the unmounted input predicate accepts a second choice
during HOLDING. The VM can compute it before the first wake token exists.
An unchecked post could replace the outcome owning that token. A closed
loop can also refuse the post. Both cases must leave the current journal
and world unchanged. Retry the second choice after the wake.

For an isolated staged session, await beginStagedStep on a fresh loop with
the validated replay step, journal, recap and attended draft. Keep the gate
in the initial state. For a live non-bookmark step, derive the candidate
journal and world as one immutable row. Supply a nonblocking, nonthrowing
compare-and-set to stagedStep. It runs under the playback lock. Never call
session code or do I/O inside it. False leaves presentation untouched.
Cancellation before dispatch discards the request. After the swap, authority
survives cancellation even if the caller never receives the reply. Recover
from the committed row before retrying. Serialize replacement on that writer.
Keep bookmarks outside the queue. Boot and live traffic must use one path.

To reproduce the split, delay the writer continuation after the mailbox
accepts the first choice, then cancel it. Previously the timed hold could
play with an empty journal. The tests also close at commit, close during
capture and replay a flushed journal in a fresh loop. Ordinary posts cannot
replace a staged outcome. An ordinary caller that has already advanced its
own journal cannot be repaired by this guard. The fixture assumes validated
inputs. Real actor ownership, index publication, disk transaction and save
migration remain open.

### Retrying a staged send

To reproduce, begin a one-line instant composer. Let automatic send fire
and tap twice, or use two manual taps. Pause before dispatching the single
reserved request. Clearing the composer before admission would lose the
line on refusal. In this draft call retainStagedSend before staged boot and
use one StageSender per loop. Reserve synchronously from the director send
callback against that owner's row. Queue the returned request once. Discard
it if posting fails. Submit on the serialized writer. Never replay a raw tap
on another row. Retire the writer before replacing the session.

The staged tap cancels its timer but keeps the line. Only an admitted step
replaces it. Resume after refusal and tap afresh. A duplicate can return
false even after success. Recover from the authoritative row if the reply
is lost, without sending again. The tests also inject an early request in
darkness and cancel a caller after publication. Temporary journal readback
is a fixture. Real file indexing, persistence, session mailbox, mounted
input validation and replacement orchestration are outside this draft.

actor.sh takes exactly two paths and runs StageAdmissionTest. playback.sh
takes the same two paths for PlaybackTest or two further arguments for an
extra source directory and one explicit JUnit class. Extra classes are
rejected. Run the two suites separately.

To reproduce, let instant auto-send reserve a line, pause, refuse the
request, resume and leave the composer. Returning without a tap used to
post a second request. A retained attempt now waits for a manual tap.
Leaving also invalidates a pending send, even on a return to the same
line. Only a fresh tap can replace that reservation. The next line gets
its own automatic send even if its text is identical. See the five
refocus cases, including a round trip entirely during pause, in StageAdmissionTest.

For a staged restart, reproduce with instant auto-send, pause and refuse
the send, then reopen the same replay point with auto-send enabled.
Previously the restored line posted itself. StageSender.handoff retires
one writer under the playback checkpoint lock. Use its row and screen
together, never a row sampled before the cut. A retained attempt saves
manualSendAt at the last non-bookmark position. Call retainStagedSend
before beginStagedStep. A different position is refused. Only a new
tap submits the line. A committed step clears that restriction even if
the next line is identical. See the two restart cases in StageAdmissionTest.

This requires a trusted same-version replay of the matching journal,
episode and branch. Position alone cannot authenticate the pair.
The optional snapshot field is for isolated testing only. Older strict
readers may reject it. No production save migration, disk durability,
mounted input or ordinary session actor adoption is implied.
