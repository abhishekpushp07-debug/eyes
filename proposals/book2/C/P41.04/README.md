# P41.04 · Settings in sections

From this directory with Kotlin 2.x, a JDK with fonts and COROUTINES pointing to
the existing kotlinx-coroutines-core-jvm JAR, run

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt ../P41.05/*.kt -classpath "$COROUTINES" -include-runtime -d /tmp/home.jar
for test in SettingsHomeTestKt SettingsHomeShotsTestKt; do
  java -Djava.awt.headless=true -cp "/tmp/home.jar:$COROUTINES" studio.ui.hub.$test
done
```

Pass one settings writer, the active title if any, a lifecycle scope and the opener.
Collect view, expose each row's spoken text and activate action, and use back for navigation.
Pass applySession to update the running presentation. The size control cycles in 25% steps.
A title caption edit stays local. Phone requirements leave the saved choice intact.
Cancel the scope on retirement. Production code uses the shared P41.05 scale function.
The JVM tests also reuse P41.05 test font measurements.

The host supplies linked rows for time, guidance, delivery, language and about. Only time
has a synthetic linked fixture. Those modules own their edits and persistence.
Checks use an unconfined scope and six in-memory JVM layouts with a 320 dp scroll surface.
Actual hub and shade routes, density updates within a frame, platform services, Android
screenshots and assistive technology remain unverified.
