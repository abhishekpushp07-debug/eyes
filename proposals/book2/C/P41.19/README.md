# P41.19 · Reading comfort

Run from this folder with Kotlin 2.x and a JDK with fonts. Hub uses the
Reading rows and kit production code. The two tests share local font metrics.

```sh
kotlinc *.kt ../P41.04/SettingRow.kt ../P41.05/ScaledType.kt -include-runtime -d /tmp/read.jar
for test in ReadingComfortTestKt ReadingComfortShotsTestKt; do
  java -Djava.awt.headless=true -cp /tmp/read.jar studio.ui.hub.$test
done
```

Pair each row with its preview. Present each conversation line, caption,
reader run or notebook entry with the original target and localized time.
Use `spoken` as one label for the whole block. A narrow display can wrap
a time across lines. The spoken label keeps the original spacing and line
breaks, with the time included only when visible. Use `forEachLine` to draw at
the measured baseline with each line's `drawScale`. It reports a UTF-16 start
in the unchanged entry, or -1 for each part of a visible time. Keep selection
and focus on the original source and offset when reflow moves the line.

Apply gapMs only to presentation. Supply existing normal and fast gaps. Slow
uses 1.5 times normal rounded up. Three wider spacing steps add eighths of
measured line height. Cover the text area with an opaque base and place
blur, gradients, glass and texture inside the optional decoration pass.

## Host check

Keep host/ and P41.04 SettingsHome.kt outside the hub module. Attach
the four controls to SettingsHome with the same store and sample.

```kotlin
readingRows = { sample -> readingControls(entry, type, width, sample).map { it.row } }
```

For the active page, collect `store.observeReadingControls(entry, type, width, phone, title)`
on the display owner. Cancel before switching display, width, title or committed
entry, including rollback and reader restart. Use a new ScaledType for a new
density even at equal width because its measurements belong to the old display.
A cancelled observer cannot save edits. Before the next frame arrives, a row
also rejects edits if the effective phone sample or reading preferences changed.
Activating a row retires that frame immediately, even if another edit undoes
the change before redraw. A failed write with no saved revision allows retry.
An unrelated title edit leaves the displayed reading controls usable.
For home actions, pass the exact screen and row to `home.activate(screen, row)`.
For an observed page, use the controls from the current frame. The synchronous
readingControls helper alone does not track the lifetime of a screen.
One writer saves only the edited key.
The host test uses the kit JVM font fixture and the existing coroutines jar.

```sh
kotlinc host/*.kt ReadingComfort.kt ../P41.04/SettingRow.kt ../P41.04/SettingsHome.kt \
  ../P41.05/ScaledType.kt ../P41.05/ScaledTypeShotsTest.kt \
  ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt ../P41.03/SystemComfort.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/read-host.jar
java -cp "/tmp/read-host.jar:$COROUTINES" studio.ui.hub.ReadingBindingsTestKt
```

The test reopens four settings, changes phone scale, bold and contrast,
then restores caption inheritance. Synthetic page replacements check source
identity, visible and spoken text, and stale actions after cancellation.
A queued display test changes phone settings before redraw, saves one edit
and replaces the display at equal width and twice the density. It checks
the rewrapped text and time offsets, saved file and twelve stale actions.
It then interrupts a save, retries it and undoes it before the next frame.
The test switches between two titles with opposite caption settings, changes
density at the same width and returns with a fresh reading sample. It checks
that a new edit persists alongside both overrides.
Twelve restored previews span four surfaces at three widths, including a
fitted cluster, blank lines and a wrapped time at 2×. The six in-memory
conversation renders use synthetic messages. Actual notebook selection,
live host wiring, Android screenshots and device review remain open.

## Reader run offsets

Use the P31.10 ReaderLine as the entry source. In the joint host, call
`row.forEachReadingRun(normalGapMs, fastGapMs, time) { index, entry -> … }`.
Measure each entry in its own slot at the original run index. Keep dividers
from row.runs even for empty cells. The helper omits empty text and counts
each tab between cells or field parts when computing the UTF-16 sourceStart.
Repeated text remains at its own position. forEachLine reports offsets in
the whole source and -1 for a timestamp. Other surfaces still start at zero.

The host/reader test runs against the unmodified G reader and scan page.
Compile it in a joint JVM test module with the host check above, adding
the following sources and the G47 serialization core jar to the classpath.
Keep internal reader types out of hub production.

- P31.02 Document.kt and P31.05 DocTemplates.kt
- P31.07 ScanLines.kt and ScanPage.kt
- P31.10 ReaderView.kt and host/reader/*.kt

Run studio.apps.files.doc.ReaderOffsetsTestKt on the same classpath.
This checks source addressing through mark-word dispatch on a synthetic
two-page document. Android layout and live selector wiring remain open.

## Reflow with a live word selection

Retain the same DocWords picker during display-only reflow. For each
forEachReadingRun plan call `words.forEachHighlight(plan, mark, mounted)`
with the exact preview. Supply a side-effect-free predicate checking both
the display job and the current layout identity. The default assumes a
synchronous draw with a fixed display. Each inclusive UTF-16 range belongs
to one wrapped line. Blank lines advance the offset without drawing ink.
The original phrase keeps every tab and line break.

Cancel the old observer and close its PaperReadingHost before attaching a
replacement. Reopen settings and remeasure with the new phone sample.
Use the P31.23 row as the spoken node. Selection alone cannot establish
accessibility focus. With unknown focus across roots, stop the old input
and require fresh traversal. A new source publication, even with identical
text, requires a new WordConfirmation.Source and fresh controls.

For the check above add host/reader/selection/*.kt, G P31.05, P31.09,
P31.15, P31.23 and P31.23/host main sources, plus the technical, P26.05
and P26.07 inputs in G P31.15/check.sh. Add P41.16 ScreenReaderRobot.kt
to the joint test only. Run studio.apps.files.doc.ReaderSelectionTestKt.
At G 78728a3, the synthetic register keeps its selection through bold,
1.5× to 2× scale, a new display and a return to 1.5×. It rejects a
split combining sequence and a split surrogate. Token spans come from
whitespace runs validated by the writer. Live measurement, screen-reader
focus, Android rendering and app wiring remain open.
