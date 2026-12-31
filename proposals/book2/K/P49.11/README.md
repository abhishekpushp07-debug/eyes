# P49.11 · Inspector

From the checkpoint root run `bash K/P49.11/run.sh lib build-inspector`. Use
`proposals/book2/K/P49.11/run.sh` in the checkout. Supply JDK 17+, the existing Kotlin
2.5.0 and JUnit 4.13.2 jars and a fresh output directory.

Use ui/phone/src/debug and testDebug only. The app handles the P49.10 Inspect request
by calling bind with its enabled flag. Bind again on every scene, mode or selection
change and retire the old surface. Discard panels on a new tap, close or lost selection.
Select one immutable live occurrence before reading anything. Retire it permanently
on loss or edit. Even identical bytes need a new identity. Keep calls and callbacks
serialized and non-reentrant under the session owner.

A queued copy can still carry an old panel after a mode switch. Check the live
surface's selection even when that panel cannot match. The surface retires on loss
or replacement before it can forward a later story tap or write a different panel.
An already retired surface does no work. With an unchanged selection a mismatched
panel has no effect on the current one.

Check the selection before a tap or copy and after each callback, including a missing
item, an unsuccessful resolution or a completed write. A changed or missing selection
retires this surface even if the reader later returns. A callback or selector failure
also retires it. After a failed callback observe selection once, then propagate the
failure. If both throw, preserve the callback failure unless only that failure is an
IOException. Suppress the other distinct failure. Never retry a lost reply. A returned
clipboard write still counts as sent if selection changed during it. Rebind to a fresh
selection and require a new gesture. The host remains responsible for changes between
observations and for discarding the visible overlay when a binding retires.

Route each tap once through the bound surface. Only its story callback may invoke the
normal P13.04 action. Null means no panel to render. Never fall through to a second
story handler. In inspection mode missing metadata consumes the tap. Do not include
this overlay in goldens. Option results and destinations are private spoilers.

Use unique occurrence keys for hit testing and binder results. Supply checked immutable
details, normalized outlines, authored option order and candidate anchors from the same
pinned parser revision. Map zero-based instructions through the matching P49.09 side
file. A missing line stays unknown. On explicit copy, resolve each candidate in order
and write only the first one with exactly one match for this target. No proof means
no clipboard write. Preserve F0 enrollment before reads and H3 independent recovery.
No marker, tap or inspection result grants save, dispatch or recovery authority.

Synthetic JVM contract only. The tests use a small in-memory map and binder, a clipboard
list and a single callback for normal actions. Real mini, parser and resolver, map
delivery, hit testing, region drawing, panels, Android clipboard, variant wiring and
independent beta and release exclusion remain open. The Book 2 skills reference was
unavailable in the supplied pin. No formal acceptance.

Keep P49.09, P49.10, P13.04, P25.25, Book 1 GO, immutable approved P26.01, P26.25,
independent P35/P42 review, P42.25 GO, P50 owner GO, CAST-01, LOG_ROW, level 0 and
2D stills.
