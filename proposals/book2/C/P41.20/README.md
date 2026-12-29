# P41.20 · Waiting for the reader

Run here with Kotlin 2.x and the existing coroutines JVM jar.

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt ../P41.03/SystemComfort.kt \
  -cp "$COROUTINES" -include-runtime -d /tmp/patient.jar
java -cp "/tmp/patient.jar:$COROUTINES" studio.ui.phone.PatientTransientsTestKt \
  $(find ../P41.* -name '*.kt' ! -name '*Test.kt' | sort)
```

Use one lifetime for each presentation. Pass the original item to a shade
or conversation retention callback before rendering. Reuse the existing store's
entry by identity. Supply monotonic milliseconds and both current banner focus
and contact levels at each event and scheduled check. Schedule the next check
after nextCheckMs, or wait for a release if it is null and still visible.
An overdue banner disappears on release. Closing a lifetime retires its timer.

P41.12 HoldTwin already owns its fuse timeout. Use the phone recommendation
there directly. For an already armed P32.11 final control without a timer,
supply only the owner's cancellation action to armedTimeout. Close that lifetime
on confirmation, cancellation, rebinding or departure. Never add another
two-press state machine or change story clocks.

The JVM run scans supplied P41 proposal sources for Toast references and toast
calls, with positive fixtures. The integrated application scan, actual shade and
conversation retention, Compose dispatch, owner bindings and device tests remain open.
