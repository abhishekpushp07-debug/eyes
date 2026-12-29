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

Share one StackPin.Writer across all Panel instances of a board, including remounts and replacement
owners. Use the default Panel only on an isolated stack. Rebuild Picker for each question, projection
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

For the board use one StackBoard per attempt. Install the revealed Choice keys on its GatherBoard.
Create a new View on each remount and use its reader for gather. Keep one displayed slot per pin id.
A fresh Find press returns the request for View.Picker. Confirm with picker.begin(shown) and dispatch
only a non-null child. A Remove press reserves its own child on the same writer. Keep that child
outside the view. For both operations, deliver the terminal result only to board.receive(child,
committed). This path owns record and acknowledge. Calling them directly would bypass the board.

Find stops before lookup while a child is pending. An early parent acknowledgement cannot unlock
the writer. A refusal preserves the chips, a successful removal drops one and a successful attachment
adds one. Neither outcome replays input. Rebuild the reading and require a fresh Find press.
This UI guard trusts a single writer, fresh tickets and truthful terminal results. It cannot
recover lost receipts or persist edits.

To reproduce, expand a picker, tap a file and retain the returned child. Acknowledge before its
receipt and remount the stack with the same writer. The picker offers nothing. Record a refusal
and acknowledge. Only a rebuilt picker and a fresh file press can start the next attachment.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. The host compiles the board and stack proposals together. Keep P31.17,
P20.07, Android rendering, production picker and tray wiring, real file and writer navigation,
StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
