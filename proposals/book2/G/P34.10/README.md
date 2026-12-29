# P34.10 · Stack pins

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Uses sibling P26.08 and P31.17. Pass the P31.17 directory as argument two if stored separately.
Targets JVM 17 with warnings as errors.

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
The JVM experiment uses blocking file I/O and same-directory atomic replacement. Android process
death, power loss, production transaction boundaries and durable final submission remain open.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. The host compiles the board and stack proposals together. Keep P31.17,
P20.07, Android rendering, production picker and tray wiring, real file and writer navigation,
StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
