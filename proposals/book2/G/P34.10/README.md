# P34.10 · Stack pins

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Uses sibling P31.17. Targets JVM 17 with warnings as errors.

Use one visible PaperPin board per content revision and size. Render each source miniature once
and fan them in binding order. Return Art with that fan and the same miniatures keyed by file.
Return null on a partial render to allow retry. PaperPin caches every non-null image, so a malformed
set of keys hides the card and detail until the board is replaced. Draw the fan with stackSize and
the exact script caption. Rebuild StackPin on restore even when reusing a cached board.
Capture the displayed Detail for each action and invoke open or pin on the current StackPin.
Each visit issues fresh details bound to the resolved file, page and line.

Use one Picker per question and projection and invoke choose on the current instance. Filter the
stack before offering it and recheck each target at dispatch. Retire old instances when replaced.
Only an expanded picker accepting files offers its individual papers. Keep whole pin and file
targets distinct even for identical ids. Offer exhibits as separate file targets in source order,
deduplicating shared files across stacks in the host. Preserve the existing Find and return rules.

A writer-provided fresh id and the selected paper's exact anchor create a line pin request.
The existing writer owns uniqueness, persistence and settlement. An early acknowledgement never
releases it. No stack contents change.

Synthetic JVM states only. Keep P31.17, P20.07, Android rendering, picker and tray wiring,
actual file and writer navigation, StackPinShots, P25.25, owner GO and the approved immutable
P26.01 baseline open.
