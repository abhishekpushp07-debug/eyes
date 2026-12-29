# P34.10 · Stack pins

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Uses sibling P31.17. Targets JVM 17 with warnings as errors.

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

On a confirmed press call picker.begin(shown). Dispatch only a non-null child's choice and keep
that exact child outside the UI. Call writer.record(child, committed) on the terminal receipt,
then writer.acknowledge(child) after applying it. An early acknowledgement has no effect. Use choose
only when the callback returns a definitive immediate result. If it throws, reconcile the writer's
pendingAttachment with the authoritative state. Never infer refusal or retry on an unknown result.

Keep Find and chip state with the board owner. Reserve the board's fresh child removal ticket
with writer.reserve(ticket) before the edit. Refuse Find before lookup while revision is null.
Apply the ticket's recorded result to the board, retaining the chip on refusal and dropping it on
success, then acknowledge. Neither outcome replays input. Capture only fresh actions after rebuilding.
This UI guard trusts a single writer, fresh tickets and truthful terminal results. It cannot
recover lost receipts or persist edits.

To reproduce, expand a picker, tap a file and retain the returned child. Acknowledge before its
receipt and remount the stack with the same writer. The picker offers nothing. Record a refusal
and acknowledge. Only a rebuilt picker and a fresh file press can start the next attachment.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. Keep P31.17, P20.07, Android rendering, picker and tray wiring,
actual file and writer navigation, StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
