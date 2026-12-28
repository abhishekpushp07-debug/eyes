# P41.03 · Live comfort preferences

From this directory, use Kotlin 2.x with COROUTINES set to the existing kotlinx-coroutines-core-jvm JAR.

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/comfort.jar
java -cp "/tmp/comfort.jar:$COROUTINES" studio.platform.SystemComfortTestKt
```

ComfortPort accepts a flow of phone snapshots and a timeout query. A missing or invalid reading stays
absent. Public controls have defaults. The caller cancels the supplied scope when the host retires.

Use resolve for the three preference values. Use effective or observe for a live control. Raised system
contrast still requires the high-contrast palette under P41.07. Touch exploration still requires the
two-press control under P41.12. Both rules leave the original saved preference unchanged.

The checks use a synthetic phone and an unconfined coroutine scope. Android platform readings, Robolectric,
delivery within one frame and real device behavior remain unverified.
