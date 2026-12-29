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
breaks, with the time included only when visible. Preserve reader offsets.

Apply gapMs only to presentation. Supply existing normal and fast gaps. Slow
uses 1.5 times normal rounded up. Three wider spacing steps add eighths of
measured line height. Cover the text area with an opaque base and place
blur, gradients, glass and texture inside the optional decoration pass.

## Host check

Keep host/ outside the hub module. A host that sees platform and hub can
collect `store.observeReadingControls(entry, type, width, phone, title)`
on the display owner, replacing the collection on width, title or entry change.
Alternatively call `store.readingControls(entry, type, width, sample)` with
the current session sample. The one store owner saves only the edited key.
The test uses synthetic metrics and the existing coroutines JVM jar.

```sh
kotlinc host/*.kt ReadingComfort.kt ../P41.04/SettingRow.kt ../P41.05/ScaledType.kt \
  ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt ../P41.03/SystemComfort.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/read-host.jar
java -cp "/tmp/read-host.jar:$COROUTINES" studio.ui.hub.ReadingBindingsTestKt
```

The test reopens four settings, changes phone scale, bold and contrast,
then restores caption inheritance. Unrelated title edits and updates after
cancellation produce no extra previews. Live host wiring, Android screenshots
and device review remain open. The six JVM renders use synthetic messages.
