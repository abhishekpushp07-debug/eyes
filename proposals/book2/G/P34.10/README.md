# P34.10 · Stack pins

Run `bash check.sh LIB BASE CORE` with Git, JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and
Hamcrest Core 1.3 with kotlinx-coroutines-core-jvm 1.11.0. BASE is the technical checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`.
CORE is kotlinx-serialization-core-jvm 1.10.0. Use sibling P26.05, P26.08 and P31.17.
Pass the P31.17 directory as argument four if stored separately. Argument five defaults to BASE.
For a split technical checkout pass the root containing SessionSave, Autosave, WallClock and SaveCodec
there. All eight session, save and input sources are checked by blob identity. Target JVM 17 with warnings as errors.

Use one visible PaperPin board per content revision and size. Render each source miniature once
and fan them in binding order. Return Art with that fan and the same miniatures keyed by file.
Return null on a partial render to allow retry. PaperPin caches every non-null image, so a malformed
set of keys hides the card and detail until the board is replaced. Draw the fan with stackSize and
the exact script caption. Retain one StackPin.Panel per displayed stack slot on the UI thread.
Call panel.clear() before reading a replacement or leaving. Pass the same panel to each
StackPin on restore even when reusing a cached board. The default panel is for a fixed visit.
Capture the displayed Detail for open and pin. Each visit issues fresh details bound to
the resolved file, page and line. Even callbacks addressed to the old receiver are retired.

For standalone use, share one StackPin.Writer across all Panel instances, including remounts and
replacement owners. Use the default Panel only on an isolated stack. Rebuild Picker for each question, projection
and settled edit. Supply the live eligibility check and dismiss on close. After eligibility, begin
rechecks the exact panel, picker, choice and writer revision. P20.09 still owns confirmation.
Only an expanded picker accepting files offers its individual papers. Keep whole pin and file
targets distinct even for identical ids. Offer exhibits as separate file targets in source order,
deduplicating shared files across stacks in the host.

For an isolated picker, on a confirmed press call picker.begin(shown). Dispatch only a non-null child's choice and keep
that exact child outside the UI. Call writer.record(child, committed) on the terminal receipt,
then writer.acknowledge(child) after applying it. An early acknowledgement has no effect. Use choose
only when the callback returns a definitive immediate result. If it throws, reconcile the writer's
pendingAttachment with the authoritative state. Never infer refusal or retry on an unknown result.

## Gather board

Keep one StackBoard(journal) per open P26.08 PickerJournal and one private file and stable attempt
identity per question occurrence. The board, hosted picker and semantic Remove share that journal.
The picker only validates the displayed option. GatherBoard reserves and saves the exact child
before returning it for dispatch. The hosted path never creates a standalone StackPin.Writer.

1. Install a synchronous provider of currently revealed, eligible keys on stack.board. Use
   StackBoard.key for each Choice. Whole pins and individual files have distinct prefixes even
   when their ids match. Use the current projection to map the keys to labels and submission targets.
2. Create stack.View() on each mount. Call view.gather for the reading. A fresh Find press
   supplies a request for view.Picker. Keep one displayed slot per pin id. Dispose the old view
   and discard its displayed choices. A retained callback cannot submit them.
3. On confirmation, call picker.begin(shown). Dispatch only the returned child, retaining
   board.checkpoint(child).id with the external operation. Do the same for a Remove child.
   Parent dismissal and acknowledgement are separate from this operation. Never forward
   a parent acknowledgement as a child result.
4. Deliver a known outcome to board.receive(child, committed). For delayed delivery, including
   after closing and reopening the journal, stack.receipt(id, committed) checks the exact attempt
   and edit number. This records the result only. Pass the current journal.outstanding child
   to board.reconcile to apply the result and acknowledge it. Never redispatch on reopen.
   Without a stored outcome, wait for the writer. A failed acknowledgement keeps the child
   reserved. Retry reconciliation with the same handle on that owner.
5. During either edit, Find performs no lookup. A refusal keeps the chips, a successful removal
   drops one and a successful attachment adds one. Rebuild the reading after acknowledgement.
   Require a new press. Nothing queues or replays a blocked press.

StackBoardTest closes and reopens twice for both outcomes of each edit. It checks stale handles,
foreign ids, zero provider reads until rebuild and an unavailable directory during acknowledgement.
The JVM experiment uses blocking file I/O and same-directory atomic replacement.

## Sending a stack selection

For a Gather question restricted to pins and files, keep one SessionStack per question occurrence.
Supply TitleSession, the interaction index, a lookup of the currently open PickerJournal for
that occurrence and a reservation callback owned by the external save writer. Keep both writers
alive across view dismissal. Never reuse an attempt id or file.
Pass the displayed SessionState to SessionStack.gather. Replace the provider and rebuild on each
publication. Retire the view on departure. The actor receives the original frame and a single
Input.Submit. Its target is the P26.05 SetOf of Target.Pin and Target.File, even for a partial
answer. A permitted empty answer uses Nothing. Other key types require a different mapper.

To reproduce a stale callback, capture a reading with one chip. Replace its session frame
inside the provider while pressing Find. The old reading must return no request. Pressing
Remove, Find or Send again on that reading performs no lookup or dispatch. Replacing the
frame while confirming an already displayed paper must also leave the child writer idle.
An unsuccessful rebuild during an open picker cannot transfer it to another frame.

## Saving and reconciling Send

The journal reserves Send before TitleSession.playFrom. A true press reports handoff.
The external writer receives the original Send in reserve and returns a completion function.
Keep that reservation with the actor operation. The completion reports whether the world
changed. It can arrive before the save finishes and cannot release the journal.

Use one trusted writer and one bounded private slot. The following experiment wraps a synthetic
checkpoint and its result in one image. It assigns no production save tag.

1. On the actor, call StackSave.Writer.capture once with the run, the revision assigned to this
   operation, the reservation, the original Submit, the definitive outcome and both journals.
   Assign a fresh nonnegative revision even on refusal or a view-only change. Acceptance requires
   the intact prefix followed by one P26.05 Choose for this interaction, including option zero.
   An explicit refusal requires the unchanged prefix. An absent answer stays pending.
2. On one serial save worker call offer with the run, revision, checkpoint and trusted decoder.
   Offer the operation's own snapshot or a later one. A newer offer can replace an unwritten one
   only if it preserves the last verified journal as a prefix. Call install with the latest
   offered revision and the same private slot. On I/O failure retry that write. A successful
   atomic replacement retires the writer. Keep the slot intact until the journal records its
   receipt. Before replacing the run or slot owner, retire the old writer on the same worker.
   Retirement alone never settles the submission. The direct image helper tests an isolated
   checkpoint with no later inputs.
3. On completion or reopen, inspect SessionStack.pending without reading evidence. First try
   acknowledge(send) to finish any previously recorded outcome. Otherwise run StackSave.read
   on the installed slot with that pending Send and the same decoder. It compares the attempt,
   operation number, interaction and complete typed selection and verifies the saved reference.
   The private stack-2 envelope retains the original answer position and outcome alongside
   the installed input count. A later matching choice cannot reverse a refusal. Its CRC checks
   accidental damage. The writer, storage and decoder must be trusted. An old stack-1 image
   leaves the submission pending. No production format changes or migration are proposed.
4. Deliver a non-null result to receipt on the UI thread, then acknowledge the same Send.
   These operations resolve the current journal after reopening. A refusal preserves the
   chips and requires a fresh reading and press. Acceptance retires the question. A failed
   acknowledgement retries only that acknowledgement. Do not replay the Send. Neither parent
   dismissal nor Send acknowledgement releases an outstanding picker edit.

To reproduce the gap, dispatch once, deliver the actor callback and leave a prepared image
outside the slot. Reopen the journal. Find and Send remain unavailable with zero evidence
reads. Install the exact image, record the result, reopen again and acknowledge once.
SessionStackTest also checks a lost callback, stale and duplicate outcomes, changed prefixes,
wrong typed answers, every truncated length and a single-byte change at every position.

## Checkpoint ownership across host replacement

Create one StackSlot for the session's private path on its single storage owner. Retain it
across all host changes. Use the following path instead of the direct writer experiment above.

1. Reserve one Operation with the original run and Send during handoff. Keep it with the
   actor while retiring the UI. A competing reservation must wait until reconciliation.
   On the actor, call record with the original input, both journals, the definitive result
   and a synchronous callback to save the actor's current checkpoint. The callback runs
   once after validation, outside the slot lock, even when a refusal published no frame.
   In capture, check operation.needsCheckpoint(run, state.journal.inputs) before suppressing
   duplicate snapshots. Treat this first offer as input. An interrupted capture can retry
   with the same journal. Once a ticket exists, ordinary deduplication applies again.
   Never set replacement to force a write.
2. Call capture once per offered session revision. Supply an encoder that closes over that
   exact immutable checkpoint, including view progress. The IO worker runs ticket.install
   and may retry it on failure. This syncs a temporary file and checks ownership again at
   the atomic rename. A newer offer supersedes the ticket even when the journal is identical.
   A divergent journal, run change or replacement cannot take over this slot. Delay those
   changes until the old operation is settled.
3. Reopen the same picker journal and use the new host for operation.reconcile. It requires
   the latest offered image to be installed and verifies it again before recording and
   acknowledging the exact Send. Only this path may acknowledge a submission owned by the
   slot. A parent acknowledgement or an early actor callback leaves the operation reserved.
   Rebuild and press again after a refusal. Pending Find never touches the provider.

To reproduce, run the check above. In SessionStackTest, dispatch one paper, offer progress
1 then 2 before the worker starts and remount. Flush once. Offer a later choice with progress
3 then 4 and replace the host before flushing again. Reconciliation must wait for progress 4,
with one actor dispatch and zero additional evidence reads. The other cases force an IO retry
after refusal, supersede a ticket inside decoding, change the offer during reconciliation
and inject a corrupt compressed payload. To check the unchanged case, start the fixture with
a saved checkpoint at progress 8. The same frame produces no write until a definitive refusal.
Check one installed receipt at progress 8 after remount, then no write on an identical frame.
A second case interrupts capture and makes the journal directory unavailable during acknowledgement.
The original operation remains reserved through both failures.

The check inserts the pinned SessionActor.save and SessionSave.capture bodies into a temporary
fixture. The temporary capture body checks the receipt before deduplication and input scheduling
and replaces Revision construction to bind each ticket at offer time. It runs the pinned
Autosave worker, SaveCodec.envelope and SaveCodec.checked with synthetic
journal and progress bytes, episode, retry policy and director. The recording actor supplies
the definitive result in these tests. The fixture can restore its previous snapshot from an
existing synthetic payload. Keep this experimental file separate from any production slot.

The JVM check also compiles
Choose and Submit without wire annotations, the decision gate and the playFrom forwarding
method against a recording actor. The test uses real target declarations, the P26.08 file
journal, synthetic choice checkpoints and same-directory atomic replacement. No production
slot is read or written. Keep fixture out of production. Full actor and VM integration,
generated save serializers, production slot integration, scheduling, process death and power loss remain open.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. The host compiles the board and stack proposals together. Keep P31.17,
P20.07, Android rendering, production picker and tray wiring, real file and writer navigation,
StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
