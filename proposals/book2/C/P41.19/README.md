# P41.19 · Reading comfort

From here with Kotlin 2.x, a JDK with fonts and the existing coroutines JVM jar run

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt ../P41.04/SettingRow.kt ../P41.05/ScaledType.kt \
  ../P41.05/ScaledTypeShotsTest.kt -classpath "$COROUTINES" -include-runtime -d /tmp/read.jar
for test in ReadingComfortTestKt ReadingComfortShotsTestKt; do
  java -Djava.awt.headless=true -cp "/tmp/read.jar:$COROUTINES" studio.ui.hub.$test
done
```

Use P41.04 linked Reading rows with a timed multiline sample beside each control.
Apply edits against the latest preferences, rebuild controls and pass the current
session sample for resolved scale, bold and contrast. Present each conversation
line, caption, reader run or notebook entry with its original target and any
available localized time. Keep P31.10 reader selection and source offsets unchanged.
Apply gapMs only to presentation. Supply existing normal and fast gaps. Slow uses
1.5 times normal rounded up. Three wider spacing steps add eighths of measured
line height. Cover the text area with an opaque base and place blur, gradients,
glass and texture inside the optional decoration pass.

The tests reopen existing type and contrast preferences. The four new choices
need registration in the sealed P41.02 settings schema. Their persistence, live
surface wiring, Android screenshots and device review remain open. The six
in-memory JVM renders use a synthetic conversation.
