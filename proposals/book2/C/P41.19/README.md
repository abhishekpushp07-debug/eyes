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
on the display owner. Cancel before switching width, title or committed entry,
including rollback and reader restart. A cancelled observer cannot save edits.
Use the guarded rows from home or the observer for actions. The synchronous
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
Twelve restored previews span four surfaces at three widths, including a
fitted cluster, blank lines and a wrapped time at 2×. The six in-memory
conversation renders use synthetic messages. Actual notebook selection,
live host wiring, Android screenshots and device review remain open.
