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

Use one Picker per question and projection and invoke choose on the current instance. Filter the
stack before offering it. Supply the live eligibility check to Picker and call dismiss on close.
A replacement picker retires the previous one. After eligibility, choose rechecks the exact
panel, picker and choice before dispatch. P20.09 still owns single-tap confirmation.
Only an expanded picker accepting files offers its individual papers. Keep whole pin and file
targets distinct even for identical ids. Offer exhibits as separate file targets in source order,
deduplicating shared files across stacks in the host. Keep Find with the board owner. Refuse it
before lookup during removal. Both terminal outcomes require a fresh press with no replay.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. Keep P31.17, P20.07, Android rendering, picker and tray wiring,
actual file and writer navigation, StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
