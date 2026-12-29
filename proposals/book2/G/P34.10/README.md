# P34.10 · Stack pins

Run `bash check.sh LIB BASE CORE` with Git, JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and
Hamcrest Core 1.3. BASE is the technical checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`.
CORE is kotlinx-serialization-core-jvm 1.10.0. Use sibling P26.05, P26.08 and P31.17.
Pass the P31.17 directory as argument four if stored separately. Targets JVM 17 with warnings as errors.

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
that occurrence and a UI executor that survives dismissal. Never reuse an attempt id or file.
Pass the displayed SessionState to SessionStack.gather. Replace the provider and rebuild on each
publication. Retire the view on departure. The actor receives the original frame and a single
Input.Submit. Its target is the P26.05 SetOf of Target.Pin and Target.File, even for a partial
answer. A permitted empty answer uses Nothing. Other key types require a different mapper.

To reproduce a stale callback, capture a reading with one chip. Replace its session frame
inside the provider while pressing Find. The old reading must return no request. Pressing
Remove, Find or Send again on that reading performs no lookup or dispatch. Replacing the
frame while confirming an already displayed paper must also leave the child writer idle.
An unsuccessful rebuild during an open picker cannot transfer it to another frame.

The journal reserves Send before calling TitleSession.playFrom. A true Send action indicates
handoff. Only the actor callback can report whether the world changed. It addresses the current
journal after a remount or reopen and checks the attempt, operation number, interaction and
typed answer. It records the result before acknowledging. A refusal preserves all chips and
requires a rebuild and fresh press. An acceptance retires the attempt.

If delivery is lost, inspect SessionStack.pending without reading evidence. Call acknowledge
to finish an already recorded result. Otherwise use receipt only with the authoritative
outcome for that exact Send, then acknowledge. Never dispatch again or guess from a newer
publication. During recovery a missing answer keeps the journal locked. Parent and Send
acknowledgements cannot free a pending picker edit.

The check verifies the source blobs for Input, SessionState and TitleSession. It compiles the
Submit declaration without wire annotations, the decision gate and the playFrom forwarding
method against a recording actor in fixture. The test uses real model targets and the P26.08
file journal. Keep fixture out of production. A session callback does not prove durable storage.
Full actor and VM integration, an atomic external receipt with the story save, process death
and power loss remain open.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. The host compiles the board and stack proposals together. Keep P31.17,
P20.07, Android rendering, production picker and tray wiring, real file and writer navigation,
StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
