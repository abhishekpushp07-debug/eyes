# P41.10 · Clocks without hurry

From this directory with Kotlin 2.x, a JDK and COROUTINES set to the existing
kotlinx-coroutines-core-jvm JAR, run

```sh
kotlinc ../P33.04/RealtimeRun.kt ../P33.05/SpanClock.kt ../P41.09/TimePolicy.kt \
  ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt *.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/unhurried.jar
java -cp "/tmp/unhurried.jar:$COROUTINES" studio.ui.phone.UnhurriedClocksTestKt
java -cp "/tmp/unhurried.jar:$COROUTINES" studio.ui.phone.UnhurriedClocksShotsTestKt
```

The cross-module settingsAndActions test belongs in the app host test suite.
Keep the phone module test source set free of platform imports. This isolated
JVM run compiles the draft host and both projections together.

At the app boundary supply Settings with typed read and write callbacks.
The JVM test host maps P41.02 ClockTiming to the identically named director
policy. Phone code has no platform import. On the serialized owner, off the
drawing thread, call restore at attachment before starting ticks. For a shade
edit sample foreground time once, use shade and read fresh projections.
A failed write leaves the old policy in force. Reopen storage after an uncertain
result. Only the ephemeral preview omits Settings.

Apply the same sample to the selected director and independent countdowns.
Use one P33.04 fuse for the embedded strip. Its Pass goes to passQuestion
on the same host and item. Independent Pass goes to that countdown's letPass.
Route permitted incoming controls through the current call owner, including
message confirmation. Supply a pass label only for an authored silence exit.
Keep null controls hidden. Use the same strip for the header and travel bar.
Null surfaces remove their slot. A null hairline or pulse stops all animation.
Timed durations are already scaled. Draw them directly without showing seconds.

For an evening retain SpanClock and supply the matching visit and cue total.
Build the steps on committed events and policy changes. Render one mark per
beat with the localized count as one description. Only supply nextBeat when
a step is available. Step sends letPass to advance one tied group.

Use each fresh surface description and buttons together. The same localized
label names each visible and accessible control. Reject blank or ambiguous
names at binding. Supply selected as a live occurrence and step check, retire
it on replacement and recheck it in the writer on send. A policy edit retires
old buttons even if it quickly returns to the same policy. Nested presses in
one group cannot send another action before the current one returns.

The test pauses an 18-second call with eight seconds left, reopens Untimed
after an interrupted write, and uses the question, step and ring actions.
These are synthetic JVM projections. Real app wiring, Android accessibility
nodes, pixel capture and the three production SHOT checks remain open.
